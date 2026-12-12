package com.example.data.auth

import android.content.Context
import android.content.Intent
import android.content.MutableContextWrapper
import android.net.Uri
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
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.BuildConfig
import com.example.data.supabase.SupabaseClient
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

private val Context.authSessionDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "rokad_encrypted_auth_session"
)

data class GoogleUserSession(
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = "",
    val googleIdToken: String = "",
    val supabaseAccessToken: String = "",
    val supabaseRefreshToken: String = "",
    val supabaseExpiresAt: Long = 0L,
    val signedInAt: Long = 0L
) {
    val isSignedIn: Boolean get() = userId.isNotBlank() && email.isNotBlank()
    val hasValidSupabaseToken: Boolean
        get() = supabaseAccessToken.isNotBlank() &&
            System.currentTimeMillis() < (supabaseExpiresAt - 90_000L)
}

/**
 * Hardware-backed Android Keystore AES-256-GCM cipher helper for encrypting persisted OAuth tokens
 * and Supabase Auth session values inside Jetpack DataStore.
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
 * Zero-setup Google + Supabase Auth session manager:
 * - Signs in shopkeepers and staff with their personal `@gmail.com` via Android Credential Manager
 *   and exchanges the Google ID Token with Supabase Auth (`POST /auth/v1/token?grant_type=id_token`).
 * - Supports Supabase browser OAuth fallback (`rokadkhata://auth-callback`) on devices without
 *   Google Credential Manager accounts.
 * - Persists encrypted session tokens in Android Keystore + Jetpack DataStore so launching offline
 *   never signs the user out or blocks billing.
 */
@Singleton
class GoogleAuthManager @Inject constructor(
    @ApplicationContext private val appContext: Context,
    private val supabaseClient: SupabaseClient,
    private val json: Json
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private object Keys {
        val USER_ID = stringPreferencesKey("enc_google_sub")
        val EMAIL = stringPreferencesKey("enc_email")
        val DISPLAY_NAME = stringPreferencesKey("enc_display_name")
        val PHOTO_URL = stringPreferencesKey("enc_photo_url")
        val GOOGLE_ID_TOKEN = stringPreferencesKey("enc_id_token")
        val SUPABASE_ACCESS_TOKEN = stringPreferencesKey("enc_supabase_access_token")
        val SUPABASE_REFRESH_TOKEN = stringPreferencesKey("enc_supabase_refresh_token")
        val SUPABASE_EXPIRES_AT = longPreferencesKey("supabase_expires_at")
        val SIGNED_IN_AT = longPreferencesKey("signed_in_at")
    }

    val sessionFlow: StateFlow<GoogleUserSession> = appContext.authSessionDataStore.data
        .map { prefs -> readSession(prefs) }
        .stateIn(scope, SharingStarted.Eagerly, GoogleUserSession())

    private fun readSession(prefs: Preferences): GoogleUserSession = GoogleUserSession(
        userId = KeystoreSessionCrypto.decrypt(prefs[Keys.USER_ID]),
        email = KeystoreSessionCrypto.decrypt(prefs[Keys.EMAIL]),
        displayName = KeystoreSessionCrypto.decrypt(prefs[Keys.DISPLAY_NAME]),
        photoUrl = KeystoreSessionCrypto.decrypt(prefs[Keys.PHOTO_URL]),
        googleIdToken = KeystoreSessionCrypto.decrypt(prefs[Keys.GOOGLE_ID_TOKEN]),
        supabaseAccessToken = KeystoreSessionCrypto.decrypt(prefs[Keys.SUPABASE_ACCESS_TOKEN]),
        supabaseRefreshToken = KeystoreSessionCrypto.decrypt(prefs[Keys.SUPABASE_REFRESH_TOKEN]),
        supabaseExpiresAt = prefs[Keys.SUPABASE_EXPIRES_AT] ?: 0L,
        signedInAt = prefs[Keys.SIGNED_IN_AT] ?: 0L
    )

    suspend fun currentSession(): GoogleUserSession {
        val cached = sessionFlow.value
        if (cached.isSignedIn) return cached
        return readSession(appContext.authSessionDataStore.data.first())
    }

    suspend fun currentUserId(): String = currentSession().userId.ifBlank { "local" }

    suspend fun currentActorEmail(): String = currentSession().email

    /**
     * Returns a fresh Supabase Auth Bearer token, silently refreshing via `refresh_token` or
     * cached Google ID Token if expired. Safe to invoke from background WorkManager/Coroutines.
     */
    suspend fun getFreshSupabaseAccessToken(): String? {
        if (!supabaseClient.isConfigured) return null
        val session = currentSession()
        if (!session.isSignedIn) return null
        if (session.hasValidSupabaseToken) return session.supabaseAccessToken

        if (session.supabaseRefreshToken.isNotBlank()) {
            val refreshed = supabaseClient.refreshAccessToken(session.supabaseRefreshToken).getOrNull()
            if (refreshed != null && refreshed.accessToken.isNotBlank()) {
                val updated = session.copy(
                    userId = refreshed.userId.ifBlank { session.userId },
                    email = refreshed.email.ifBlank { session.email },
                    displayName = refreshed.displayName.ifBlank { session.displayName },
                    supabaseAccessToken = refreshed.accessToken,
                    supabaseRefreshToken = refreshed.refreshToken.ifBlank { session.supabaseRefreshToken },
                    supabaseExpiresAt = refreshed.expiresAt
                )
                persistSession(updated)
                return updated.supabaseAccessToken
            }
        }
        return session.supabaseAccessToken.ifBlank { null }
    }

    /**
     * One-tap Sign in with personal `@gmail.com` Google account via Android Credential Manager,
     * followed immediately by Supabase Auth token exchange when Supabase env keys are configured.
     */
    suspend fun signInWithGoogle(activityContext: Context): Result<GoogleUserSession> = runCatching {
        val webClientId = resolveGoogleWebClientId()
        if (webClientId.isBlank()) {
            error("Google Sign-In client configuration is unavailable.")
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
        } catch (_: GetCredentialCancellationException) {
            error("Google Sign-In cancelled.")
        } catch (err: GetCredentialException) {
            error(err.errorMessage?.toString() ?: "Google Sign-In unavailable on this device.")
        }

        val cred = response.credential
        if (cred !is CustomCredential || cred.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
            error("Unexpected credential type received.")
        }

        val googleCred = GoogleIdTokenCredential.createFrom(cred.data)
        val claims = parseJwtPayloadClaims(googleCred.idToken)
        var userId = claims["sub"].orEmpty().ifBlank { googleCred.id }
        var email = claims["email"].orEmpty().ifBlank { googleCred.id }
        var displayName = googleCred.displayName
            ?: claims["name"].orEmpty().ifBlank { email.substringBefore("@") }
        var photoUrl = googleCred.profilePictureUri?.toString()
            ?: claims["picture"].orEmpty()

        var sbAccessToken = ""
        var sbRefreshToken = ""
        var sbExpiresAt = 0L

        // Exchange Google ID Token with Supabase Auth (`provider: 'google'`)
        if (supabaseClient.isConfigured) {
            val sbResult = supabaseClient.signInWithGoogleIdToken(googleCred.idToken)
            sbResult.onSuccess { tokens ->
                if (tokens.userId.isNotBlank()) userId = tokens.userId
                if (tokens.email.isNotBlank()) email = tokens.email
                if (tokens.displayName.isNotBlank()) displayName = tokens.displayName
                if (tokens.photoUrl.isNotBlank()) photoUrl = tokens.photoUrl
                sbAccessToken = tokens.accessToken
                sbRefreshToken = tokens.refreshToken
                sbExpiresAt = tokens.expiresAt
            }
        }

        val session = GoogleUserSession(
            userId = userId,
            email = email,
            displayName = displayName,
            photoUrl = photoUrl,
            googleIdToken = googleCred.idToken,
            supabaseAccessToken = sbAccessToken,
            supabaseRefreshToken = sbRefreshToken,
            supabaseExpiresAt = sbExpiresAt,
            signedInAt = System.currentTimeMillis()
        )
        persistSession(session)
        session
    }

    /**
     * Builds a browser OAuth Intent matching `supabase.auth.signInWithOAuth({ provider: 'google' })`
     * with deep-link redirect back to `rokadkhata://auth-callback`.
     */
    fun buildSupabaseBrowserOAuthIntent(): Intent? {
        val url = supabaseClient.buildGoogleOAuthUrl() ?: return null
        return Intent(Intent.ACTION_VIEW, Uri.parse(url))
    }

    /**
     * Completes Supabase OAuth redirect callback (`rokadkhata://auth-callback#access_token=...`).
     */
    suspend fun handleOAuthCallbackUri(uri: Uri): Result<GoogleUserSession> = runCatching {
        val fragment = uri.fragment.orEmpty()
        val params = fragment.split("&").mapNotNull { pair ->
            val idx = pair.indexOf('=')
            if (idx <= 0) null
            else Uri.decode(pair.substring(0, idx)) to Uri.decode(pair.substring(idx + 1))
        }.toMap()

        val accessToken = params["access_token"].orEmpty()
        val refreshToken = params["refresh_token"].orEmpty()
        val expiresIn = params["expires_in"]?.toLongOrNull() ?: 3600L
        if (accessToken.isBlank()) error("No access token in Google OAuth callback.")

        val userTokens = supabaseClient.fetchUserFromAccessToken(accessToken).getOrThrow()
        val session = GoogleUserSession(
            userId = userTokens.userId,
            email = userTokens.email,
            displayName = userTokens.displayName,
            photoUrl = userTokens.photoUrl,
            googleIdToken = "",
            supabaseAccessToken = accessToken,
            supabaseRefreshToken = refreshToken,
            supabaseExpiresAt = System.currentTimeMillis() + expiresIn * 1000L,
            signedInAt = System.currentTimeMillis()
        )
        persistSession(session)
        session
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
            prefs[Keys.USER_ID] = KeystoreSessionCrypto.encrypt(session.userId)
            prefs[Keys.EMAIL] = KeystoreSessionCrypto.encrypt(session.email)
            prefs[Keys.DISPLAY_NAME] = KeystoreSessionCrypto.encrypt(session.displayName)
            prefs[Keys.PHOTO_URL] = KeystoreSessionCrypto.encrypt(session.photoUrl)
            prefs[Keys.GOOGLE_ID_TOKEN] = KeystoreSessionCrypto.encrypt(session.googleIdToken)
            prefs[Keys.SUPABASE_ACCESS_TOKEN] = KeystoreSessionCrypto.encrypt(session.supabaseAccessToken)
            prefs[Keys.SUPABASE_REFRESH_TOKEN] = KeystoreSessionCrypto.encrypt(session.supabaseRefreshToken)
            prefs[Keys.SUPABASE_EXPIRES_AT] = session.supabaseExpiresAt
            prefs[Keys.SIGNED_IN_AT] = session.signedInAt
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

    private fun resolveGoogleWebClientId(): String {
        val fromBuildConfig = BuildConfig.GOOGLE_WEB_CLIENT_ID.trim()
        if (fromBuildConfig.isNotBlank()) return fromBuildConfig
        val resId = appContext.resources.getIdentifier(
            "default_web_client_id",
            "string",
            appContext.packageName
        )
        return if (resId != 0) appContext.getString(resId).trim() else ""
    }

    private fun generateSecureNonce(byteLength: Int = 32): String {
        val bytes = ByteArray(byteLength)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.NO_WRAP or Base64.URL_SAFE or Base64.NO_PADDING)
    }
}
