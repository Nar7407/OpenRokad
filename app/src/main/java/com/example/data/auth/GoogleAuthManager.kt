package com.example.data.auth

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.MutableContextWrapper
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.NoCredentialException
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import com.google.android.gms.tasks.Task
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonPrimitive
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

private val Context.authSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rokad_encrypted_auth_session"
)

data class GoogleUserSession(
    val googleSub: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val idToken: String = "",
    val driveAccessToken: String = "",
    val driveTokenExpiresAt: Long = 0L,
    val driveAuthorized: Boolean = false,
    val signedInAt: Long = 0L
) {
    val isSignedIn: Boolean get() = googleSub.isNotBlank() && email.isNotBlank()
    val hasValidDriveToken: Boolean
        get() = driveAccessToken.isNotBlank() &&
            System.currentTimeMillis() < (driveTokenExpiresAt - 120_000L)
}

sealed interface DriveAuthResult {
    data class Authorized(val accessToken: String) : DriveAuthResult
    data class NeedsConsent(val pendingIntent: PendingIntent) : DriveAuthResult
    data class Failed(val message: String) : DriveAuthResult
}

/**
 * Hardware-backed Android Keystore AES-256-GCM cipher helper for encrypting persisted OAuth tokens
 * and Google identity session values inside Jetpack DataStore.
 */
private object KeystoreSessionCrypto {
    private const val KEYSTORE_PROVIDER = "AndroidKeyStore"
    private const val KEY_ALIAS = "rokad_khata_auth_aes256_gcm"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val GCM_TAG_BITS = 128

    private fun getOrCreateKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE_PROVIDER).apply { load(null) }
        val existing = keyStore.getKey(KEY_ALIAS, null) as? SecretKey
        if (existing != null) return existing

        val spec = KeyGenParameterSpec.Builder(
            KEY_ALIAS,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE_PROVIDER)
        generator.init(spec)
        return generator.generateKey()
    }

    fun encrypt(plain: String): String {
        if (plain.isEmpty()) return ""
        return runCatching {
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
            val iv = cipher.iv
            val ciphertext = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
            val ivB64 = Base64.encodeToString(iv, Base64.NO_WRAP)
            val ctB64 = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
            "v1:$ivB64:$ctB64"
        }.getOrElse { "" }
    }

    fun decrypt(stored: String?): String {
        if (stored.isNullOrBlank()) return ""
        if (!stored.startsWith("v1:")) return ""
        return runCatching {
            val parts = stored.split(":")
            if (parts.size != 3) return ""
            val iv = Base64.decode(parts[1], Base64.NO_WRAP)
            val ct = Base64.decode(parts[2], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, getOrCreateKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
            String(cipher.doFinal(ct), Charsets.UTF_8)
        }.getOrElse { "" }
    }
}

/**
 * Native Google Sign-In (Android Credential Manager with GetGoogleIdOption) +
 * Google Drive `appDataFolder` AuthorizationClient + Keystore-encrypted offline session persistence.
 */
@Singleton
class GoogleAuthManager @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object Keys {
        val GOOGLE_SUB = stringPreferencesKey("enc_google_sub")
        val EMAIL = stringPreferencesKey("enc_email")
        val DISPLAY_NAME = stringPreferencesKey("enc_display_name")
        val PHOTO_URL = stringPreferencesKey("enc_photo_url")
        val ID_TOKEN = stringPreferencesKey("enc_id_token")
        val DRIVE_ACCESS_TOKEN = stringPreferencesKey("enc_drive_access_token")
        val DRIVE_TOKEN_EXPIRES_AT = longPreferencesKey("drive_token_expires_at")
        val DRIVE_AUTHORIZED = booleanPreferencesKey("drive_authorized")
        val SIGNED_IN_AT = longPreferencesKey("signed_in_at")
    }

    val sessionFlow: StateFlow<GoogleUserSession> = appContext.authSessionDataStore.data
        .map { prefs ->
            GoogleUserSession(
                googleSub = KeystoreSessionCrypto.decrypt(prefs[Keys.GOOGLE_SUB]),
                email = KeystoreSessionCrypto.decrypt(prefs[Keys.EMAIL]),
                displayName = KeystoreSessionCrypto.decrypt(prefs[Keys.DISPLAY_NAME]),
                photoUrl = KeystoreSessionCrypto.decrypt(prefs[Keys.PHOTO_URL]),
                idToken = KeystoreSessionCrypto.decrypt(prefs[Keys.ID_TOKEN]),
                driveAccessToken = KeystoreSessionCrypto.decrypt(prefs[Keys.DRIVE_ACCESS_TOKEN]),
                driveTokenExpiresAt = prefs[Keys.DRIVE_TOKEN_EXPIRES_AT] ?: 0L,
                driveAuthorized = prefs[Keys.DRIVE_AUTHORIZED] ?: false,
                signedInAt = prefs[Keys.SIGNED_IN_AT] ?: 0L
            )
        }
        .stateIn(scope, SharingStarted.Eagerly, GoogleUserSession())

    suspend fun currentSession(): GoogleUserSession {
        val cached = sessionFlow.value
        if (cached.isSignedIn) return cached
        val prefs = appContext.authSessionDataStore.data.first()
        return GoogleUserSession(
            googleSub = KeystoreSessionCrypto.decrypt(prefs[Keys.GOOGLE_SUB]),
            email = KeystoreSessionCrypto.decrypt(prefs[Keys.EMAIL]),
            displayName = KeystoreSessionCrypto.decrypt(prefs[Keys.DISPLAY_NAME]),
            photoUrl = KeystoreSessionCrypto.decrypt(prefs[Keys.PHOTO_URL]),
            idToken = KeystoreSessionCrypto.decrypt(prefs[Keys.ID_TOKEN]),
            driveAccessToken = KeystoreSessionCrypto.decrypt(prefs[Keys.DRIVE_ACCESS_TOKEN]),
            driveTokenExpiresAt = prefs[Keys.DRIVE_TOKEN_EXPIRES_AT] ?: 0L,
            driveAuthorized = prefs[Keys.DRIVE_AUTHORIZED] ?: false,
            signedInAt = prefs[Keys.SIGNED_IN_AT] ?: 0L
        )
    }

    suspend fun currentUserId(): String = currentSession().googleSub.ifBlank { "local" }

    fun getEffectiveWebClientId(customOverride: String = ""): String {
        val trimmed = customOverride.trim()
        if (trimmed.isNotEmpty()) return trimmed
        return BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
    }

    /**
     * One-tap Sign in with Google via Android Credential Manager (`GetGoogleIdOption`).
     * Automatically falls back to unfiltered accounts and `GetSignInWithGoogleOption` when no
     * previously authorized account exists on the device.
     */
    suspend fun signInWithGoogle(
        activityContext: Context,
        customWebClientId: String = ""
    ): Result<GoogleUserSession> = runCatching {
        val webClientId = getEffectiveWebClientId(customWebClientId)
        if (webClientId.isBlank()) {
            error("Google Sign-In is not configured (GOOGLE_WEB_CLIENT_ID is missing). Running in offline mode.")
        }

        val credentialManager = CredentialManager.create(activityContext)
        val mutableContext = MutableContextWrapper(activityContext)
        val nonce = generateSecureNonce()

        val response = try {
            val authorizedOption = GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(true)
                .setServerClientId(webClientId)
                .setAutoSelectEnabled(true)
                .setNonce(nonce)
                .build()
            credentialManager.getCredential(
                context = mutableContext,
                request = GetCredentialRequest.Builder()
                    .addCredentialOption(authorizedOption)
                    .build()
            )
        } catch (_: NoCredentialException) {
            try {
                val anyAccountOption = GetGoogleIdOption.Builder()
                    .setFilterByAuthorizedAccounts(false)
                    .setServerClientId(webClientId)
                    .setNonce(nonce)
                    .build()
                credentialManager.getCredential(
                    context = mutableContext,
                    request = GetCredentialRequest.Builder()
                        .addCredentialOption(anyAccountOption)
                        .build()
                )
            } catch (_: NoCredentialException) {
                val buttonOption = GetSignInWithGoogleOption.Builder(webClientId)
                    .setNonce(nonce)
                    .build()
                credentialManager.getCredential(
                    context = mutableContext,
                    request = GetCredentialRequest.Builder()
                        .addCredentialOption(buttonOption)
                        .build()
                )
            }
        } catch (cancel: GetCredentialCancellationException) {
            error("Google Sign-In cancelled.")
        } catch (err: GetCredentialException) {
            error(err.errorMessage?.toString() ?: "Google Sign-In failed on this device.")
        }

        val cred = response.credential
        if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            error("Unexpected credential type received.")
        }

        val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
        val claims = parseJwtPayloadClaims(googleCred.idToken)
        val googleSub = claims["sub"].orEmpty().ifBlank { googleCred.id }
        val email = claims["email"].orEmpty().ifBlank { googleCred.id }
        val displayName = googleCred.displayName
            ?: claims["name"].orEmpty().ifBlank { email.substringBefore("@") }
        val photoUrl = googleCred.profilePictureUri?.toString()
            ?: claims["picture"].orEmpty()

        val session = GoogleUserSession(
            googleSub = googleSub,
            email = email,
            displayName = displayName,
            photoUrl = photoUrl,
            idToken = googleCred.idToken,
            driveAccessToken = "",
            driveTokenExpiresAt = 0L,
            driveAuthorized = false,
            signedInAt = System.currentTimeMillis()
        )
        persistSession(session)
        session
    }

    /**
     * Authorizes least-privilege Google Drive hidden `appDataFolder` scope (`drive.appdata`).
     * If already granted, returns an immediate access token; otherwise returns a PendingIntent
     * for one-time user consent.
     */
    suspend fun requestDriveAuthorization(context: Context = appContext): DriveAuthResult =
        withContext(Dispatchers.IO) {
            runCatching {
                val request = AuthorizationRequest.builder()
                    .setRequestedScopes(listOf(Scope(DRIVE_APPDATA_SCOPE)))
                    .build()
                val result = Identity.getAuthorizationClient(context)
                    .authorize(request)
                    .awaitResult()

                if (result.hasResolution()) {
                    val pending = result.pendingIntent
                        ?: return@runCatching DriveAuthResult.Failed("Drive authorization consent unavailable.")
                    DriveAuthResult.NeedsConsent(pending)
                } else {
                    val token = result.accessToken.orEmpty()
                    if (token.isBlank()) {
                        DriveAuthResult.Failed("Google Drive access token was empty.")
                    } else {
                        saveDriveAccessToken(token)
                        DriveAuthResult.Authorized(token)
                    }
                }
            }.getOrElse { err ->
                DriveAuthResult.Failed(err.message ?: "Unable to authorize Google Drive appDataFolder.")
            }
        }

    /**
     * Completes interactive Google Drive consent after `StartIntentSenderForResult` returns.
     */
    suspend fun handleDriveConsentResult(data: Intent?): Result<String> = runCatching {
        val result = Identity.getAuthorizationClient(appContext)
            .getAuthorizationResultFromIntent(data)
        val token = result.accessToken.orEmpty()
        if (token.isBlank()) error("Google Drive authorization did not return an access token.")
        saveDriveAccessToken(token)
        token
    }

    /**
     * Obtains a fresh Drive `appDataFolder` OAuth2 access token silently without UI.
     * Safe to invoke from `WorkManager`, `NetworkCallback`, or background coroutines.
     */
    suspend fun getFreshDriveAccessTokenSilent(): String? {
        val session = currentSession()
        if (!session.isSignedIn) return null
        if (session.hasValidDriveToken) return session.driveAccessToken

        return when (val auth = requestDriveAuthorization(appContext)) {
            is DriveAuthResult.Authorized -> auth.accessToken
            else -> null
        }
    }

    suspend fun clearExpiredDriveToken() {
        appContext.authSessionDataStore.edit { prefs ->
            prefs.remove(Keys.DRIVE_ACCESS_TOKEN)
            prefs[Keys.DRIVE_TOKEN_EXPIRES_AT] = 0L
        }
    }

    suspend fun signOut(activityContext: Context = appContext) {
        runCatching {
            CredentialManager.create(activityContext)
                .clearCredentialState(ClearCredentialStateRequest())
        }
        appContext.authSessionDataStore.edit { it.clear() }
    }

    private suspend fun persistSession(session: GoogleUserSession) {
        appContext.authSessionDataStore.edit { prefs ->
            prefs[Keys.GOOGLE_SUB] = KeystoreSessionCrypto.encrypt(session.googleSub)
            prefs[Keys.EMAIL] = KeystoreSessionCrypto.encrypt(session.email)
            prefs[Keys.DISPLAY_NAME] = KeystoreSessionCrypto.encrypt(session.displayName)
            prefs[Keys.PHOTO_URL] = KeystoreSessionCrypto.encrypt(session.photoUrl)
            prefs[Keys.ID_TOKEN] = KeystoreSessionCrypto.encrypt(session.idToken)
            if (session.driveAccessToken.isNotBlank()) {
                prefs[Keys.DRIVE_ACCESS_TOKEN] = KeystoreSessionCrypto.encrypt(session.driveAccessToken)
                prefs[Keys.DRIVE_TOKEN_EXPIRES_AT] = session.driveTokenExpiresAt
                prefs[Keys.DRIVE_AUTHORIZED] = true
            }
            prefs[Keys.SIGNED_IN_AT] = session.signedInAt
        }
    }

    private suspend fun saveDriveAccessToken(accessToken: String) {
        val expiresAt = System.currentTimeMillis() + 50L * 60L * 1000L // 50 min safety window
        appContext.authSessionDataStore.edit { prefs ->
            prefs[Keys.DRIVE_ACCESS_TOKEN] = KeystoreSessionCrypto.encrypt(accessToken)
            prefs[Keys.DRIVE_TOKEN_EXPIRES_AT] = expiresAt
            prefs[Keys.DRIVE_AUTHORIZED] = true
        }
    }

    private fun parseJwtPayloadClaims(idToken: String): Map<String, String> {
        return runCatching {
            val segments = idToken.split(".")
            if (segments.size < 2) return emptyMap()
            val decodedBytes = Base64.decode(
                segments[1],
                Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING
            )
            val payloadJson = String(decodedBytes, Charsets.UTF_8)
            val obj = json.decodeFromString<JsonObject>(payloadJson)
            buildMap {
                obj["sub"]?.jsonPrimitive?.contentOrNull?.let { put("sub", it) }
                obj["email"]?.jsonPrimitive?.contentOrNull?.let { put("email", it) }
                obj["name"]?.jsonPrimitive?.contentOrNull?.let { put("name", it) }
                obj["picture"]?.jsonPrimitive?.contentOrNull?.let { put("picture", it) }
            }
        }.getOrDefault(emptyMap())
    }

    private fun generateSecureNonce(byteLength: Int = 32): String {
        val bytes = ByteArray(byteLength)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING)
    }

    companion object {
        const val DRIVE_APPDATA_SCOPE = "https://www.googleapis.com/auth/drive.appdata"
    }
}

private suspend fun <T> Task<T>.awaitResult(): T = suspendCancellableCoroutine { cont ->
    addOnSuccessListener { result ->
        if (cont.isActive) cont.resume(result)
    }
    addOnFailureListener { exc ->
        if (cont.isActive) cont.resumeWithException(exc)
    }
    addOnCanceledListener {
        if (cont.isActive) cont.cancel()
    }
}
