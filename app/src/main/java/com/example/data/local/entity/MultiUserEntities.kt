package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.domain.model.ShopRole
import com.example.domain.model.StaffPermissions
import kotlinx.serialization.Serializable

/**
 * Local Room mirror of Supabase `shop_members` table for offline-first RBAC enforcement
 * and real-time staff permission management.
 */
@Serializable
@Entity(
    tableName = "shop_members",
    indices = [
        Index(value = ["shop_id"]),
        Index(value = ["email"])
    ]
)
data class ShopMemberEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "shop_id") val shopId: String,
    @ColumnInfo(name = "user_id") val userId: String = "",
    @ColumnInfo(name = "email") val email: String,
    @ColumnInfo(name = "display_name") val displayName: String = "",
    /** OWNER, MANAGER, ACCOUNTANT, COUNTER_OPERATOR */
    @ColumnInfo(name = "role") val role: String = ShopRole.COUNTER_OPERATOR.wireValue,
    @ColumnInfo(name = "voucher_prefix") val voucherPrefix: String = "C1",
    @ColumnInfo(name = "can_edit_bills") val canEditBills: Boolean = false,
    @ColumnInfo(name = "can_delete_bills") val canDeleteBills: Boolean = false,
    @ColumnInfo(name = "can_give_discount") val canGiveDiscount: Boolean = false,
    @ColumnInfo(name = "can_view_gst") val canViewGst: Boolean = false,
    @ColumnInfo(name = "can_view_profit") val canViewProfit: Boolean = false,
    /** ACTIVE or REVOKED */
    @ColumnInfo(name = "status") val status: String = "ACTIVE",
    @ColumnInfo(name = "updated_at") val updatedAt: Long = System.currentTimeMillis()
) {
    val parsedRole: ShopRole get() = ShopRole.fromWire(role)
    val isActive: Boolean get() = status.equals("ACTIVE", ignoreCase = true)
    val permissions: StaffPermissions
        get() = StaffPermissions(
            canEditBills = canEditBills,
            canDeleteBills = canDeleteBills,
            canGiveDiscount = canGiveDiscount,
            canViewGST = canViewGst,
            canViewProfit = canViewProfit
        )
}

/**
 * Local Room mirror of Supabase `shop_invites` table storing Owner-generated 6-character
 * single-use or multi-use staff onboarding invite codes.
 */
@Serializable
@Entity(
    tableName = "shop_invites",
    indices = [
        Index(value = ["shop_id"]),
        Index(value = ["code"])
    ]
)
data class ShopInviteEntity(
    @PrimaryKey val id: String,
    @ColumnInfo(name = "shop_id") val shopId: String,
    @ColumnInfo(name = "code") val code: String,
    /** COUNTER_OPERATOR, ACCOUNTANT, or MANAGER */
    @ColumnInfo(name = "role") val role: String = ShopRole.COUNTER_OPERATOR.wireValue,
    @ColumnInfo(name = "is_multi_use") val isMultiUse: Boolean = false,
    @ColumnInfo(name = "uses_count") val usesCount: Int = 0,
    @ColumnInfo(name = "is_active") val isActive: Boolean = true,
    @ColumnInfo(name = "created_by_email") val createdByEmail: String = "",
    @ColumnInfo(name = "created_at") val createdAt: Long = System.currentTimeMillis()
) {
    val parsedRole: ShopRole get() = ShopRole.fromWire(role)
}
