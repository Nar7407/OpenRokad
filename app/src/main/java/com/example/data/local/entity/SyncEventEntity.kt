package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Canonical Unified Event-Sourced Sync Outbox Schema.
 * Matches Supabase `sync_events` & Web Dexie.js outbox 1:1 with shop_id isolation
 * and multi-user actor attribution (`actor_email`, `actor_role`).
 */
@Entity(
    tableName = "sync_outbox",
    indices = [
        Index(value = ["updated_at"]),
        Index(value = ["entity_type", "entity_id"]),
        Index(value = ["shop_id"]),
        Index(value = ["user_id"]),
        Index(value = ["synced_remote"])
    ]
)
data class SyncEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "shop_id")
    val shopId: String = "default-co",

    @ColumnInfo(name = "entity_type")
    val entityType: String,

    @ColumnInfo(name = "entity_id")
    val entityId: String,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "device_id")
    val deviceId: String,

    @ColumnInfo(name = "user_id")
    val userId: String = "local",

    @ColumnInfo(name = "actor_email")
    val actorEmail: String = "",

    @ColumnInfo(name = "actor_role")
    val actorRole: String = "OWNER",

    @ColumnInfo(name = "is_deleted")
    val isDeleted: Boolean = false,

    @ColumnInfo(name = "payload")
    val payload: String,

    @ColumnInfo(name = "synced_remote")
    val syncedRemote: Boolean = false
)

@Serializable
data class SyncEventDto(
    @SerialName("id") val id: String,
    @SerialName("shop_id") val shopId: String = "",
    @SerialName("entity_type") val entityType: String,
    @SerialName("entity_id") val entityId: String = "",
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("device_id") val deviceId: String,
    @SerialName("user_id") val userId: String = "",
    @SerialName("actor_email") val actorEmail: String = "",
    @SerialName("actor_role") val actorRole: String = "OWNER",
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("payload") val payload: String
) {
    val resolvedEntityId: String get() = entityId.ifBlank { id }
}

fun SyncEventEntity.toDto(overrideShopId: String = shopId): SyncEventDto = SyncEventDto(
    id = id,
    shopId = overrideShopId.ifBlank { shopId },
    entityType = entityType,
    entityId = entityId.ifBlank { id },
    updatedAt = updatedAt,
    deviceId = deviceId,
    userId = userId,
    actorEmail = actorEmail,
    actorRole = actorRole,
    isDeleted = isDeleted,
    payload = payload
)

fun SyncEventDto.toEntity(syncedRemote: Boolean = true): SyncEventEntity = SyncEventEntity(
    id = id,
    shopId = shopId.ifBlank { "default-co" },
    entityType = entityType,
    entityId = resolvedEntityId,
    updatedAt = updatedAt,
    deviceId = deviceId,
    userId = userId.ifBlank { "local" },
    actorEmail = actorEmail,
    actorRole = actorRole.ifBlank { "OWNER" },
    isDeleted = isDeleted,
    payload = payload,
    syncedRemote = syncedRemote
)

object SyncEntityTypes {
    const val COMPANY = "COMPANY"
    const val PARTY = "PARTY"
    const val ITEM = "ITEM"
    const val GODOWN_STOCK = "GODOWN_STOCK"
    const val BOM_RECIPE = "BOM_RECIPE"
    const val ROKAD_ENTRY = "ROKAD_ENTRY"
    const val INVOICE = "INVOICE"
    const val JOURNAL_ENTRY = "JOURNAL_ENTRY"
    const val REMINDER_TODO = "REMINDER_TODO"
    const val STAFF_PAYROLL = "STAFF_PAYROLL"
    const val PARTY_ITEM_RATE = "PARTY_ITEM_RATE"
}
