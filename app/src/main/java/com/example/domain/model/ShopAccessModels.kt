package com.example.domain.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Four-role multi-user shop access control model synchronized across Android and Web via Supabase.
 */
enum class ShopRole(
    val wireValue: String,
    val displayLabel: String,
    val shortBadge: String,
    val defaultVoucherPrefix: String
) {
    OWNER(
        wireValue = "OWNER",
        displayLabel = "Owner",
        shortBadge = "Owner",
        defaultVoucherPrefix = "OWN"
    ),
    MANAGER(
        wireValue = "MANAGER",
        displayLabel = "Manager",
        shortBadge = "Manager",
        defaultVoucherPrefix = "MGR"
    ),
    ACCOUNTANT(
        wireValue = "ACCOUNTANT",
        displayLabel = "Accountant",
        shortBadge = "Accountant",
        defaultVoucherPrefix = "ACC"
    ),
    COUNTER_OPERATOR(
        wireValue = "COUNTER_OPERATOR",
        displayLabel = "Counter Operator",
        shortBadge = "Counter",
        defaultVoucherPrefix = "C1"
    );

    companion object {
        fun fromWire(raw: String?): ShopRole {
            return when (raw?.trim()?.uppercase()) {
                "OWNER" -> OWNER
                "MANAGER" -> MANAGER
                "ACCOUNTANT", "MUNIM" -> ACCOUNTANT
                "COUNTER_OPERATOR", "COUNTER", "STAFF" -> COUNTER_OPERATOR
                else -> OWNER
            }
        }
    }
}

@Serializable
data class StaffPermissions(
    @SerialName("canEditBills") val canEditBills: Boolean = true,
    @SerialName("canDeleteBills") val canDeleteBills: Boolean = true,
    @SerialName("canGiveDiscount") val canGiveDiscount: Boolean = true,
    @SerialName("canViewGST") val canViewGST: Boolean = true,
    @SerialName("canViewProfit") val canViewProfit: Boolean = true
) {
    companion object {
        fun defaultFor(role: ShopRole): StaffPermissions = when (role) {
            ShopRole.OWNER -> StaffPermissions(
                canEditBills = true,
                canDeleteBills = true,
                canGiveDiscount = true,
                canViewGST = true,
                canViewProfit = true
            )
            ShopRole.MANAGER -> StaffPermissions(
                canEditBills = true,
                canDeleteBills = false,
                canGiveDiscount = true,
                canViewGST = false,
                canViewProfit = false
            )
            ShopRole.ACCOUNTANT -> StaffPermissions(
                canEditBills = true,
                canDeleteBills = false,
                canGiveDiscount = true,
                canViewGST = true,
                canViewProfit = true
            )
            ShopRole.COUNTER_OPERATOR -> StaffPermissions(
                canEditBills = false,
                canDeleteBills = false,
                canGiveDiscount = false,
                canViewGST = false,
                canViewProfit = false
            )
        }
    }
}

data class EffectiveAccess(
    val role: ShopRole = ShopRole.OWNER,
    val permissions: StaffPermissions = StaffPermissions.defaultFor(ShopRole.OWNER),
    val isRevoked: Boolean = false
) {
    val isOwner: Boolean get() = role == ShopRole.OWNER && !isRevoked
    val canManageStaff: Boolean get() = role == ShopRole.OWNER && !isRevoked
    val canViewStaffList: Boolean get() = (role == ShopRole.OWNER || role == ShopRole.MANAGER) && !isRevoked
    val canAccessPurchaseMode: Boolean get() = role != ShopRole.COUNTER_OPERATOR && !isRevoked
    val canEditPurchaseRates: Boolean get() = role != ShopRole.COUNTER_OPERATOR && !isRevoked
    val canAccessGstAndFinalAc: Boolean
        get() = !isRevoked && role != ShopRole.COUNTER_OPERATOR &&
            (role == ShopRole.OWNER || role == ShopRole.ACCOUNTANT || permissions.canViewGST)
    val canViewProfitReports: Boolean
        get() = !isRevoked && role != ShopRole.COUNTER_OPERATOR &&
            (role == ShopRole.OWNER || permissions.canViewProfit)
    val canEditPostedBills: Boolean
        get() = !isRevoked && role != ShopRole.COUNTER_OPERATOR &&
            (role == ShopRole.OWNER || permissions.canEditBills)
    val canDeletePostedBills: Boolean
        get() = !isRevoked && role != ShopRole.COUNTER_OPERATOR &&
            (role == ShopRole.OWNER || permissions.canDeleteBills)
    val canGiveBillDiscount: Boolean
        get() = !isRevoked && (role == ShopRole.OWNER || permissions.canGiveDiscount)
    val canPostByaj: Boolean
        get() = !isRevoked && (role == ShopRole.OWNER || role == ShopRole.ACCOUNTANT)
    val canModifyAdminSettings: Boolean get() = role == ShopRole.OWNER && !isRevoked
}

/**
 * Explicit 4-state startup onboarding state machine:
 * - SIGNED_OUT: Unauthenticated user who has not yet chosen offline local mode -> shows Sign in with Google or Continue Offline
 * - NEEDS_SHOP_CHOICE: Signed-in user with no shop_members row -> shows Create My Shop (Owner) or Join with Owner's Code (Staff)
 * - OWNER_COMPANY_SETUP: Triggered ONLY when user explicitly taps "Create My Shop (Owner)" -> shows Company Setup modal
 * - READY: Active shop member (Owner/Manager/Accountant/Counter) or Offline Local Mode -> straight to Rokad Panna
 */
enum class StartupOnboardingState {
    SIGNED_OUT,
    NEEDS_SHOP_CHOICE,
    OWNER_COMPANY_SETUP,
    READY
}

