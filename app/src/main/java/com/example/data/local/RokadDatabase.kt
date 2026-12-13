package com.example.data.local

import androidx.room.Database
import androidx.room.RoomDatabase
import com.example.data.local.dao.BomDao
import com.example.data.local.dao.CompanyDao
import com.example.data.local.dao.HoldBillCartDao
import com.example.data.local.dao.InvoiceDao
import com.example.data.local.dao.ItemDao
import com.example.data.local.dao.JournalDao
import com.example.data.local.dao.PartyDao
import com.example.data.local.dao.ReminderDao
import com.example.data.local.dao.RokadDao
import com.example.data.local.dao.ShopInviteDao
import com.example.data.local.dao.ShopMemberDao
import com.example.data.local.dao.StaffPayrollDao
import com.example.data.local.dao.SyncEventDao
import com.example.data.local.entity.BomRecipeEntity
import com.example.data.local.entity.CompanyEntity
import com.example.data.local.entity.GodownStockEntity
import com.example.data.local.entity.HoldBillCartEntity
import com.example.data.local.entity.InvoiceEntity
import com.example.data.local.entity.InvoiceLineEntity
import com.example.data.local.entity.ItemEntity
import com.example.data.local.entity.JournalEntryEntity
import com.example.data.local.entity.PartyEntity
import com.example.data.local.entity.PartyItemRateEntity
import com.example.data.local.entity.ReminderTodoEntity
import com.example.data.local.entity.RokadEntryEntity
import com.example.data.local.entity.ShopInviteEntity
import com.example.data.local.entity.ShopMemberEntity
import com.example.data.local.entity.StaffPayrollEntity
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
        HoldBillCartEntity::class,
        PartyItemRateEntity::class,
        ShopMemberEntity::class,
        ShopInviteEntity::class,
        StaffPayrollEntity::class
    ],
    version = 9,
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
    abstract fun shopMemberDao(): ShopMemberDao
    abstract fun shopInviteDao(): ShopInviteDao
    abstract fun holdBillCartDao(): HoldBillCartDao
    abstract fun staffPayrollDao(): StaffPayrollDao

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

        val MIGRATION_4_5 = object : androidx.room.migration.Migration(4, 5) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `sync_outbox` ADD COLUMN `shop_id` TEXT NOT NULL DEFAULT 'default-co'")
                db.execSQL("ALTER TABLE `sync_outbox` ADD COLUMN `actor_email` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `sync_outbox` ADD COLUMN `actor_role` TEXT NOT NULL DEFAULT 'OWNER'")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_sync_outbox_shop_id` ON `sync_outbox` (`shop_id`)")

                db.execSQL("ALTER TABLE `rokad_entries` ADD COLUMN `actor_email` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `rokad_entries` ADD COLUMN `actor_role` TEXT NOT NULL DEFAULT 'OWNER'")

                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `actor_email` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `actor_role` TEXT NOT NULL DEFAULT 'OWNER'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shop_members` (
                        `id` TEXT NOT NULL,
                        `shop_id` TEXT NOT NULL,
                        `user_id` TEXT NOT NULL,
                        `email` TEXT NOT NULL,
                        `display_name` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `voucher_prefix` TEXT NOT NULL,
                        `can_edit_bills` INTEGER NOT NULL,
                        `can_delete_bills` INTEGER NOT NULL,
                        `can_give_discount` INTEGER NOT NULL,
                        `can_view_gst` INTEGER NOT NULL,
                        `can_view_profit` INTEGER NOT NULL,
                        `status` TEXT NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_members_shop_id` ON `shop_members` (`shop_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_members_email` ON `shop_members` (`email`)")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `shop_invites` (
                        `id` TEXT NOT NULL,
                        `shop_id` TEXT NOT NULL,
                        `code` TEXT NOT NULL,
                        `role` TEXT NOT NULL,
                        `is_multi_use` INTEGER NOT NULL,
                        `uses_count` INTEGER NOT NULL,
                        `is_active` INTEGER NOT NULL,
                        `created_by_email` TEXT NOT NULL,
                        `created_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_invites_shop_id` ON `shop_invites` (`shop_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_shop_invites_code` ON `shop_invites` (`code`)")
            }
        }

        val MIGRATION_5_6 = object : androidx.room.migration.Migration(5, 6) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `items` ADD COLUMN `wholesaleRate` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `mrp` REAL NOT NULL DEFAULT 0.0")

                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `freightAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `hamaliAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `source_voucher_id` TEXT NOT NULL DEFAULT ''")

                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `is_return_line` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `marka_remarks` TEXT NOT NULL DEFAULT ''")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `hold_bill_carts` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `slot_index` INTEGER NOT NULL,
                        `label` TEXT NOT NULL,
                        `payload_json` TEXT NOT NULL,
                        `updated_at` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_hold_bill_carts_company_id` ON `hold_bill_carts` (`company_id`)")
            }
        }

        val MIGRATION_6_7 = object : androidx.room.migration.Migration(6, 7) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `parties` ADD COLUMN `monthlyInterestRate` REAL NOT NULL DEFAULT 1.5")
            }
        }

        val MIGRATION_7_8 = object : androidx.room.migration.Migration(7, 8) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `items` ADD COLUMN `track_serials` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `is_service_item` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `is_fixed_asset` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `gst_slab_threshold` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `gst_rate_above_threshold` REAL NOT NULL DEFAULT 0.0")

                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `mandiTaxAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `brokerageAmount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `totalTransportWeight` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `created_at` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `printed_at` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `invoices` ADD COLUMN `last_edited_at` INTEGER NOT NULL DEFAULT 0")

                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `cascade_discount_expr` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `cascade_discount_amount` REAL NOT NULL DEFAULT 0.0")
                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `serial_numbers` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `is_service_line` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `is_fixed_asset_line` INTEGER NOT NULL DEFAULT 0")
                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `godown_name` TEXT NOT NULL DEFAULT 'Main Shop'")

                db.execSQL(
                    """
                    CREATE TABLE IF NOT EXISTS `staff_payroll` (
                        `id` TEXT NOT NULL,
                        `company_id` TEXT NOT NULL,
                        `staffName` TEXT NOT NULL,
                        `designation` TEXT NOT NULL,
                        `wageType` TEXT NOT NULL,
                        `baseRate` REAL NOT NULL,
                        `daysOrHoursWorked` REAL NOT NULL,
                        `overtimeAmount` REAL NOT NULL,
                        `advanceDeducted` REAL NOT NULL,
                        `netPayable` REAL NOT NULL,
                        `month_iso` TEXT NOT NULL,
                        `remarks` TEXT NOT NULL,
                        `is_posted_to_rokad` INTEGER NOT NULL,
                        `posted_rokad_id` TEXT,
                        `updated_at` INTEGER NOT NULL,
                        `device_id` TEXT NOT NULL,
                        `is_deleted` INTEGER NOT NULL,
                        PRIMARY KEY(`id`)
                    )
                    """.trimIndent()
                )
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_payroll_company_id` ON `staff_payroll` (`company_id`)")
                db.execSQL("CREATE INDEX IF NOT EXISTS `index_staff_payroll_month_iso` ON `staff_payroll` (`month_iso`)")
            }
        }

        val MIGRATION_8_9 = object : androidx.room.migration.Migration(8, 9) {
            override fun migrate(db: androidx.sqlite.db.SupportSQLiteDatabase) {
                db.execSQL("ALTER TABLE `items` ADD COLUMN `brand` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `article_no` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `color` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `footwear_group` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `size_stock_json` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `items` ADD COLUMN `pairs_per_carton` INTEGER NOT NULL DEFAULT 12")

                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `selected_size` TEXT NOT NULL DEFAULT ''")
                db.execSQL("ALTER TABLE `invoice_lines` ADD COLUMN `size_breakdown_json` TEXT NOT NULL DEFAULT ''")
            }
        }
    }
}
