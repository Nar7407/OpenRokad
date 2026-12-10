package com.example.data.local.entity

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/**
 * Canonical Unified Event-Sourced Sync Schema.
 * Column names and wire DTO fields match the companion Dexie.js Web/Pen-Drive app 1:1:
 * (`id`, `entity_type`, `updated_at`, `device_id`, `is_deleted`, `payload`).
 */
@Entity(
    tableName = "sync_events",
    indices = [
        Index(value = ["updated_at"]),
        Index(value = ["entity_type"]),
        Index(value = ["synced_remote"])
    ]
)
data class SyncEventEntity(
    @PrimaryKey
    @ColumnInfo(name = "id")
    val id: String,

    @ColumnInfo(name = "entity_type")
    val entityType: String,

    @ColumnInfo(name = "updated_at")
    val updatedAt: Long,

    @ColumnInfo(name = "device_id")
    val deviceId: String,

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
    @SerialName("entity_type") val entityType: String,
    @SerialName("updated_at") val updatedAt: Long,
    @SerialName("device_id") val deviceId: String,
    @SerialName("is_deleted") val isDeleted: Boolean = false,
    @SerialName("payload") val payload: String
)

fun SyncEventEntity.toDto(): SyncEventDto = SyncEventDto(
    id = id,
    entityType = entityType,
    updatedAt = updatedAt,
    deviceId = deviceId,
    isDeleted = isDeleted,
    payload = payload
)

fun SyncEventDto.toEntity(syncedRemote: Boolean = true): SyncEventEntity = SyncEventEntity(
    id = id,
    entityType = entityType,
    updatedAt = updatedAt,
    deviceId = deviceId,
    isDeleted = isDeleted,
    payload = payload,
    syncedRemote = syncedRemote
)

object SyncEntityTypes {
    const val COMPANY = "COMPANY"
    const val PARTY = "PARTY"
    const val ITEM = "ITEM"
    const val ROKAD_ENTRY = "ROKAD_ENTRY"
    const val INVOICE = "INVOICE"
    const val JOURNAL_ENTRY = "JOURNAL_ENTRY"
    const val REMINDER_TODO = "REMINDER_TODO"
}
