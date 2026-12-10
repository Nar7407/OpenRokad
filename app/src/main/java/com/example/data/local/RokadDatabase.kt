package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.data.local.dao.BomDao
import com.example.data.local.dao.CompanyDao
import com.example.data.local.dao.InvoiceDao
import com.example.data.local.dao.ItemDao
import com.example.data.local.dao.JournalDao
import com.example.data.local.dao.PartyDao
import com.example.data.local.dao.ReminderDao
import com.example.data.local.dao.RokadDao
import com.example.data.local.dao.SyncEventDao
import com.example.data.local.entity.BomRecipeEntity
import com.example.data.local.entity.CompanyEntity
import com.example.data.local.entity.GodownStockEntity
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.PartyEntity
import com.example.data.local.entity.PartyItemRateEntity
import com.example.data.local.entity.ReminderTodoEntity
import com.example.data.local.entity.RokadEntryEntity
import com.example.data.local.entity.SyncEventEntity

@Database(
    entities = [
        SyncEventEntity::class,
        CompanyEntity::class,
        PartyEntity::class,
        ItemEntity::class,
        GodownStockEntity::class,
        BomRecipeEntity::class,
        ReminderTodoEntity::class,
        RokadEntryEntity::class,
        JournalEntryEntity::class,
        InvoiceEntity::class,
        InvoiceLineEntity::class,
        PartyItemRateEntity::class
    ],
    version = 3,
    exportSchema = false
)
abstract class RokadDatabase : RoomDatabase() {
    abstract fun syncEventDao(): SyncEventDao
    abstract fun companyDao(): CompanyDao
    abstract fun partyDao(): PartyDao
    abstract fun itemDao(): ItemDao
    abstract fun bomDao(): BomDao
    abstract fun reminderDao(): ReminderDao
    abstract fun rokadDao(): RokadDao
    abstract fun invoiceDao(): InvoiceDao
    abstract fun journalDao(): JournalDao

    companion object {
        const val DATABASE_NAME = "rokad_khata_offline.db"
    }
}
