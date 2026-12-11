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
    version = 4,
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

        val MIGRATION_3_4 = object : androidx.room.migration.Migration(3, 4) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `sync_outbox` (
                        `id` TEXT NOT NULL,
                        `entity_type` TEXT NOT NULL,
                        `entity_id` TEXT NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        `device_id` TEXT NOT NULL,
                        `user_id` TEXT NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        `payload` TEXT NOT NULL,
                        `synced_remote` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_updated_at` ON `sync_outbox` (`updated_at`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_entity_type_entity_id` ON `sync_outbox` (`entity_type`, `entity_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_user_id` ON `sync_outbox` (`user_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_synced_remote` ON `sync_outbox` (`synced_remote`)")
                db.execSQL(
                    """
                    INSERT OR IGNORE INTO `sync_outbox` (`id`, `entity_type`, `entity_id`, `updated_at`, `device_id`, `user_id`, `is_deleted`, `payload`, `synced_remote`)
                    SELECT `id`, `entity_type`, `id`, `updated_at`, `device_id`, 'local', `is_deleted`, `payload`, `synced_remote`
                    FROM `sync_events`
                    """.trimIndent()
                )
                db.execSQL("DROP TABLE IF EXISTS `sync_events`")
            }
        }
    }
}
