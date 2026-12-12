package com.example.domain.util

import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.PartyEntity

enum class OverdueAgingFilter(val label: String, val minOverdueDays: Int) {
    ALL("All", -1),
    GT_0(">0d", 1),
    D_15("15+d", 15),
    D_30("30+d", 30),
    D_60("60+d", 60)
}

data class FifoBillAging(
    val voucherId: String,
    val voucherNumber: String,
    val voucherType: String, // SALE, OPENING, BYAJ_DEBIT, NAAM
    val billDateIso: String,
    val dueDateIso: String,
    val originalAmount: Double,
    val pendingAmount: Double,
    val ageDays: Int,
    val overdueDays: Int,
    val interestDays: Int,
    val byajAmount: Double
)

data class PartyFardiSummary(
    val party: PartyEntity,
    val areaOrRoute: String,
    val creditDays: Int,
    val effectiveMonthlyRate: Double,
    val totalReceivable: Double,
    val overdueAmount: Double,
    val maxOverdueDays: Int,
    val calculatedByaj: Double,
    val totalWithByaj: Double,
    val unpaidBills: List<FifoBillAging>
)

data class TakadaFardiKpis(
    val totalReceivable: Double = 0.0,
    val overdueAmount: Double = 0.0,
    val calculatedByaj: Double = 0.0,
    val activeFardiParties: Int = 0
)

/**
 * Deterministic FIFO Overdue Aging & Simple Byaj (Interest) Calculator Engine.
 *
 * Applies all RECEIPT (Jama) and credit entries against the oldest SALE / OPENING / BYAJ_DEBIT
 * vouchers first, computes overdue days past (billDate + creditDays), and calculates simple Byaj:
 *   byaj = pendingAmount * monthlyRate * days / (100 * 30)
 */
object TakadaByajEngine {

    private data class RawDebitItem(
        val voucherId: String,
        val voucherNumber: String,
        val voucherType: String,
        val billDateIso: String,
        val sortPriority: Int, // 0 = OPENING, 1 = SALE, 2 = BYAJ_DEBIT / NAAM
        val amount: Double
    )

    fun computeFardiReport(
        parties: List<PartyEntity>,
        invoices: List<InvoiceEntity>,
        journals: List<JournalEntryEntity>,
        asOfDateIso: String = Formatters.todayIso(),
        globalMonthlyRateOverride: Double? = null,
        applyCreditGracePeriod: Boolean = true
    ): List<PartyFardiSummary> {
        val saleInvoicesByParty = invoices
            .filter { !it.isDeleted && it.voucherType == "SALE" && !it.partyId.isNullOrBlank() && it.grandTotal > 0.01 }
            .groupBy { it.partyId!! }

        val journalsByParty = journals
            .filter { !it.isDeleted && it.accountHead == "PARTY_LEDGER" && !it.partyId.isNullOrBlank() }
            .groupBy { it.partyId!! }

        return parties
            .filter { !it.isDeleted && it.currentBalance > 0.01 }
            .mapNotNull { party ->
                computePartyFardi(
                    party = party,
                    partySaleInvoices = saleInvoicesByParty[party.id].orEmpty(),
                    partyJournals = journalsByParty[party.id].orEmpty(),
                    asOfDateIso = asOfDateIso,
                    globalMonthlyRateOverride = globalMonthlyRateOverride,
                    applyCreditGracePeriod = applyCreditGracePeriod
                )
            }
            .sortedWith(
                compareByDescending<PartyFardiSummary> { it.maxOverdueDays }
                    .thenByDescending { it.totalReceivable }
            )
    }

    fun computePartyFardi(
        party: PartyEntity,
        partySaleInvoices: List<InvoiceEntity>,
        partyJournals: List<JournalEntryEntity>,
        asOfDateIso: String = Formatters.todayIso(),
        globalMonthlyRateOverride: Double? = null,
        applyCreditGracePeriod: Boolean = true
    ): PartyFardiSummary? {
        val targetBalance = round2(party.currentBalance)
        if (targetBalance <= 0.01) return null

        val debits = mutableListOf<RawDebitItem>()
        var creditsPool = 0.0
        val saleInvoiceIds = mutableSetOf<String>()

        // 1. Collect SALE invoices as primary debit bills
        for (inv in partySaleInvoices) {
            saleInvoiceIds += inv.id
            debits += RawDebitItem(
                voucherId = inv.id,
                voucherNumber = inv.invoiceNumber.ifBlank { "BILL-${inv.id.take(6).uppercase()}" },
                voucherType = "SALE",
                billDateIso = inv.invoiceDate.ifBlank { Formatters.epochToIso(inv.timestamp) },
                sortPriority = 1,
                amount = round2(inv.grandTotal)
            )
        }

        // 2. Collect PARTY_LEDGER journal entries: RECEIPT (credit), BYAJ_DEBIT, NAAM, and non-invoice debits
        for (j in partyJournals) {
            if (j.credit > 0.01) {
                creditsPool = round2(creditsPool + j.credit)
            }
            if (j.debit > 0.01) {
                // Skip SALE debit journal if we already added the exact InvoiceEntity above
                if (j.voucherType == "SALE" && j.voucherId in saleInvoiceIds) continue
                val normalizedType = when {
                    j.voucherType == "BYAJ_DEBIT" -> "BYAJ_DEBIT"
                    j.voucherType.startsWith("OPENING") -> "OPENING"
                    j.voucherType == "SALE" -> "SALE"
                    else -> "NAAM"
                }
                val label = when (normalizedType) {
                    "BYAJ_DEBIT" -> "BYAJ-${j.voucherId.take(5).uppercase()}"
                    "OPENING" -> "OPENING BAL"
                    "SALE" -> "BILL-${j.voucherId.take(5).uppercase()}"
                    else -> "NAAM-${j.voucherId.take(5).uppercase()}"
                }
                debits += RawDebitItem(
                    voucherId = j.voucherId,
                    voucherNumber = label,
                    voucherType = normalizedType,
                    billDateIso = j.entryDate.ifBlank { Formatters.epochToIso(j.timestamp) },
                    sortPriority = if (normalizedType == "OPENING") 0 else 2,
                    amount = round2(j.debit)
                )
            }
        }

        // 3. Include explicit Opening Balance if positive and not already recorded as OPENING journal
        val earliestExistingDate = debits.minOfOrNull { it.billDateIso }
            ?: Formatters.epochToIso(party.lastTransactionAt)
        val hasOpeningJournal = debits.any { it.voucherType == "OPENING" }
        if (party.openingBalance > 0.01 && !hasOpeningJournal) {
            debits += RawDebitItem(
                voucherId = "opening_${party.id}",
                voucherNumber = "OPENING BAL",
                voucherType = "OPENING",
                billDateIso = earliestExistingDate,
                sortPriority = 0,
                amount = round2(party.openingBalance)
            )
        }

        // 4. Reconcile debit/credit pool against authoritative party.currentBalance
        val rawDebitsTotal = round2(debits.sumOf { it.amount })
        val rawNet = round2(rawDebitsTotal - creditsPool)
        val delta = round2(targetBalance - rawNet)
        if (delta > 0.01) {
            debits += RawDebitItem(
                voucherId = "opening_adj_${party.id}",
                voucherNumber = "OPENING BAL",
                voucherType = "OPENING",
                billDateIso = earliestExistingDate,
                sortPriority = 0,
                amount = delta
            )
        } else if (delta < -0.01) {
            creditsPool = round2(creditsPool + (-delta))
        }

        // 5. FIFO Allocation: oldest debits settled first by creditsPool
        val sortedDebits = debits.sortedWith(
            compareBy<RawDebitItem> { it.billDateIso }
                .thenBy { it.sortPriority }
                .thenBy { it.voucherId }
        )

        val creditDays = party.creditDaysLimit.coerceAtLeast(0)
        val effectiveRate = (globalMonthlyRateOverride ?: party.monthlyInterestRate).coerceAtLeast(0.0)
        var remainingCredit = creditsPool
        val unpaidBills = mutableListOf<FifoBillAging>()

        for (item in sortedDebits) {
            if (remainingCredit >= item.amount - 0.004) {
                remainingCredit = round2((remainingCredit - item.amount).coerceAtLeast(0.0))
                continue
            }
            val pending = round2(item.amount - remainingCredit)
            remainingCredit = 0.0
            if (pending <= 0.01) continue

            val dueDateIso = Formatters.shiftIsoDate(item.billDateIso, creditDays)
            val ageDays = Formatters.daysBetweenIso(item.billDateIso, asOfDateIso).coerceAtLeast(0)
            val overdueDays = (ageDays - creditDays).coerceAtLeast(0)
            val interestDays = if (applyCreditGracePeriod) overdueDays else ageDays
            val byaj = round2(pending * effectiveRate * interestDays / (100.0 * 30.0))

            unpaidBills += FifoBillAging(
                voucherId = item.voucherId,
                voucherNumber = item.voucherNumber,
                voucherType = item.voucherType,
                billDateIso = item.billDateIso,
                dueDateIso = dueDateIso,
                originalAmount = item.amount,
                pendingAmount = pending,
                ageDays = ageDays,
                overdueDays = overdueDays,
                interestDays = interestDays,
                byajAmount = byaj
            )
        }

        val totalReceivable = round2(unpaidBills.sumOf { it.pendingAmount })
        if (totalReceivable <= 0.01) return null

        val overdueAmount = round2(unpaidBills.filter { it.overdueDays > 0 }.sumOf { it.pendingAmount })
        val maxOverdueDays = unpaidBills.maxOfOrNull { it.overdueDays } ?: 0
        val calculatedByaj = round2(unpaidBills.sumOf { it.byajAmount })

        return PartyFardiSummary(
            party = party,
            areaOrRoute = party.cityArea.ifBlank { "Unassigned" },
            creditDays = creditDays,
            effectiveMonthlyRate = effectiveRate,
            totalReceivable = totalReceivable,
            overdueAmount = overdueAmount,
            maxOverdueDays = maxOverdueDays,
            calculatedByaj = calculatedByaj,
            totalWithByaj = round2(totalReceivable + calculatedByaj),
            unpaidBills = unpaidBills
        )
    }

    fun filterSummaries(
        summaries: List<PartyFardiSummary>,
        selectedRoute: String = "ALL",
        agingFilter: OverdueAgingFilter = OverdueAgingFilter.ALL,
        query: String = ""
    ): List<PartyFardiSummary> {
        return summaries.filter { summary ->
            val matchesRoute = selectedRoute == "ALL" || summary.areaOrRoute.equals(selectedRoute, ignoreCase = true)
            val matchesAging = when (agingFilter) {
                OverdueAgingFilter.ALL -> true
                else -> summary.maxOverdueDays >= agingFilter.minOverdueDays
            }
            val matchesQuery = query.isBlank() ||
                summary.party.name.contains(query, ignoreCase = true) ||
                summary.party.nickname.contains(query, ignoreCase = true) ||
                summary.areaOrRoute.contains(query, ignoreCase = true) ||
                summary.party.phone.contains(query, ignoreCase = true)
            matchesRoute && matchesAging && matchesQuery
        }
    }

    fun computeKpis(summaries: List<PartyFardiSummary>): TakadaFardiKpis {
        return TakadaFardiKpis(
            totalReceivable = round2(summaries.sumOf { it.totalReceivable }),
            overdueAmount = round2(summaries.sumOf { it.overdueAmount }),
            calculatedByaj = round2(summaries.sumOf { it.calculatedByaj }),
            activeFardiParties = summaries.size
        )
    }
}
