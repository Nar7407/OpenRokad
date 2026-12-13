package com.example.data.service

import android.content.Context
import android.net.Uri
import android.util.Base64
import androidx.core.content.FileProvider
import com.example.data.local.RokadDatabase
import com.example.data.local.entity.SyncEventDto
import com.example.data.local.entity.toDto
import com.example.domain.repository.AccountingRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class EncryptedBackupEnvelope(
    val format: String = "ROKAD_KHATA_AES256_V1",
    val createdAt: Long = System.currentTimeMillis(),
    val eventCount: Int = 0,
    val saltBase64: String,
    val ivBase64: String,
    val cipherTextBase64: String
)

@Serializable
data class OtgTransferPack(
    val format: String = "EZY_ROKAD_OTG_SYNC_V1",
    val exportedAt: Long = System.currentTimeMillis(),
    val events: List<SyncEventDto> = emptyList()
)

data class OtgMergeReport(
    val mergedCount: Int,
    val purgedTransferredCount: Int
)

data class AutoBackupStatus(
    val snapshotCount: Int = 0,
    val latestTimestamp: Long = 0L,
    val latestEventCount: Int = 0
)

@Singleton
class BackupCryptoService @Inject constructor(
    @ApplicationContext private val context: Context,
    private val db: RokadDatabase,
    private val repository: AccountingRepository,
    private val json: Json
) {
    private val exportDir: File
        get() = File(context.cacheDir, "exports").apply { mkdirs() }

    private val autoBackupDir: File
        get() = File(context.filesDir, "auto_backups").apply { mkdirs() }

    suspend fun exportEncryptedJsonBackup(passphrase: String): Uri = withContext(Dispatchers.IO) {
        require(passphrase.length >= 4) { "Passphrase must be at least 4 characters." }
        val events = db.syncEventDao().getAllEvents().map { it.toDto() }
        val plainBytes = json.encodeToString(events).toByteArray(Charsets.UTF_8)

        val random = SecureRandom()
        val salt = ByteArray(16).also { random.nextBytes(it) }
        val iv = ByteArray(12).also { random.nextBytes(it) }
        val secretKey = deriveKey(passphrase, salt)

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val encrypted = cipher.doFinal(plainBytes)

        val envelope = EncryptedBackupEnvelope(
            eventCount = events.size,
            saltBase64 = Base64.encodeToString(salt, Base64.NO_WRAP),
            ivBase64 = Base64.encodeToString(iv, Base64.NO_WRAP),
            cipherTextBase64 = Base64.encodeToString(encrypted, Base64.NO_WRAP)
        )

        val outFile = File(exportDir, "rokad_backup_${System.currentTimeMillis()}.rokad.json")
        outFile.writeText(json.encodeToString(envelope), Charsets.UTF_8)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    suspend fun importEncryptedJsonBackup(uri: Uri, passphrase: String): Int = withContext(Dispatchers.IO) {
        val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
            ?: error("Unable to open backup file.")

        val envelope = json.decodeFromString<EncryptedBackupEnvelope>(raw)
        val salt = Base64.decode(envelope.saltBase64, Base64.NO_WRAP)
        val iv = Base64.decode(envelope.ivBase64, Base64.NO_WRAP)
        val cipherBytes = Base64.decode(envelope.cipherTextBase64, Base64.NO_WRAP)

        val secretKey = deriveKey(passphrase, salt)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(128, iv))
        val decrypted = cipher.doFinal(cipherBytes).toString(Charsets.UTF_8)

        val events = json.decodeFromString<List<SyncEventDto>>(decrypted)
        repository.applyIncomingSyncEvents(events)
    }

    /**
     * Exports a Web/Pen-Drive compatible OTG event transfer pack (`id, entity_type, updated_at, device_id, is_deleted, payload`).
     * Optionally marks exported records synced or prunes them from the outbound queue.
     */
    suspend fun exportOtgTransferPack(onlyUnsynced: Boolean = true): Uri = withContext(Dispatchers.IO) {
        val list = if (onlyUnsynced) {
            db.syncEventDao().getUnsyncedEvents().ifEmpty { db.syncEventDao().getAllEvents() }
        } else {
            db.syncEventDao().getAllEvents()
        }.map { it.toDto() }

        val pack = OtgTransferPack(events = list)
        val outFile = File(exportDir, "ezy_rokad_otg_${System.currentTimeMillis()}.otg.json")
        outFile.writeText(json.encodeToString(pack), Charsets.UTF_8)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    /**
     * Merges an incoming USB OTG / Pen-Drive / Web JSON event pack deterministically via LWW.
     * When [autoDeleteTransferred] is true, verified transferred event queue entries are pruned after merge.
     */
    suspend fun importOtgTransferPack(uri: Uri, autoDeleteTransferred: Boolean): OtgMergeReport =
        withContext(Dispatchers.IO) {
            val raw = context.contentResolver.openInputStream(uri)?.use { it.readBytes().toString(Charsets.UTF_8) }
                ?: error("Unable to read OTG transfer file.")

            val events = runCatching { json.decodeFromString<OtgTransferPack>(raw).events }
                .getOrElse { json.decodeFromString<List<SyncEventDto>>(raw) }

            val applied = repository.applyIncomingSyncEvents(events)
            var purged = 0
            if (autoDeleteTransferred && events.isNotEmpty()) {
                val ids = events.map { it.id }
                db.syncEventDao().deleteEventsByIds(ids)
                purged = ids.size
            }
            OtgMergeReport(mergedCount = applied, purgedTransferredCount = purged)
        }

    /** Silent rolling auto-backup snapshot saved inside app private files when app goes to background (keeps latest 5). */
    suspend fun performAutoBackupOnClose(): AutoBackupStatus = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        val events = db.syncEventDao().getAllEvents().map { it.toDto() }
        val pack = OtgTransferPack(exportedAt = now, events = events)
        val encoded = json.encodeToString(pack)

        val latestFile = File(autoBackupDir, "latest_auto_backup.json")
        latestFile.writeText(encoded, Charsets.UTF_8)

        val rollingFile = File(autoBackupDir, "auto_backup_$now.json")
        rollingFile.writeText(encoded, Charsets.UTF_8)

        val rollingSnapshots = autoBackupDir.listFiles { f ->
            f.isFile && f.name.startsWith("auto_backup_") && f.name.endsWith(".json")
        }?.sortedByDescending { it.lastModified() }.orEmpty()
        rollingSnapshots.drop(5).forEach { runCatching { it.delete() } }

        AutoBackupStatus(
            snapshotCount = rollingSnapshots.size.coerceAtMost(5).coerceAtLeast(1),
            latestTimestamp = now,
            latestEventCount = events.size
        )
    }

    suspend fun getAutoBackupStatus(): AutoBackupStatus = withContext(Dispatchers.IO) {
        val rollingSnapshots = autoBackupDir.listFiles { f ->
            f.isFile && f.name.startsWith("auto_backup_") && f.name.endsWith(".json")
        }?.sortedByDescending { it.lastModified() }.orEmpty()
        val latestFile = File(autoBackupDir, "latest_auto_backup.json")
        val target = if (latestFile.exists()) latestFile else rollingSnapshots.firstOrNull()
        if (target == null || !target.exists()) {
            return@withContext AutoBackupStatus()
        }
        val pack = runCatching { json.decodeFromString<OtgTransferPack>(target.readText(Charsets.UTF_8)) }.getOrNull()
        AutoBackupStatus(
            snapshotCount = rollingSnapshots.size.coerceAtLeast(1),
            latestTimestamp = pack?.exportedAt ?: target.lastModified(),
            latestEventCount = pack?.events?.size ?: 0
        )
    }

    suspend fun restoreLatestAutoBackup(): Int = withContext(Dispatchers.IO) {
        val latestFile = File(autoBackupDir, "latest_auto_backup.json")
        val target = if (latestFile.exists()) {
            latestFile
        } else {
            autoBackupDir.listFiles { f ->
                f.isFile && f.name.startsWith("auto_backup_") && f.name.endsWith(".json")
            }?.maxByOrNull { it.lastModified() }
        } ?: error("No automatic snapshot found yet.")
        val pack = json.decodeFromString<OtgTransferPack>(target.readText(Charsets.UTF_8))
        repository.applyIncomingSyncEvents(pack.events)
    }

    suspend fun exportSqliteDatabaseFile(): Uri = withContext(Dispatchers.IO) {
        runCatching {
            db.openHelper.writableDatabase.query("PRAGMA wal_checkpoint(FULL)").close()
        }
        val dbFile = context.getDatabasePath(RokadDatabase.DATABASE_NAME)
        val outFile = File(exportDir, "rokad_khata_${System.currentTimeMillis()}.db")
        dbFile.copyTo(outFile, overwrite = true)
        FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
    }

    private fun deriveKey(passphrase: String, salt: ByteArray): SecretKeySpec {
        val factory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val spec = PBEKeySpec(passphrase.toCharArray(), salt, 65536, 256)
        val keyBytes = factory.generateSecret(spec).encoded
        return SecretKeySpec(keyBytes, "AES")
    }
}
