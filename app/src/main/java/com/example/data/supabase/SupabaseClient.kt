package com.example.data.supabase

import com.example.BuildConfig
import com.example.data.local.entity.ShopInviteEntity
import com.example.data.local.entity.ShopMemberEntity
import com.example.data.local.entity.SyncEventDto
import com.example.domain.model.ShopRole
import com.example.domain.model.StaffPermissions
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.UUID
import javax.inject.Inject
import javax.inject.Singleton

@Serializable
data class SupabaseAuthTokens(
    val accessToken: String = "",
    val refreshToken: String = "",
    val expiresAt: Long = 0L,
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val photoUrl: String = ""
)

data class ResolvedShopMembership(
    val memberId: String,
    val shopId: String,
    val shopName: String,
    val role: ShopRole,
    val voucherPrefix: String,
    val permissions: StaffPermissions,
    val isRevoked: Boolean
)

@Serializable
private data class SupabaseGoogleIdTokenRequest(
    val provider: String = "google",
    @SerialName("id_token") val idToken: String
)

@Serializable
private data class SupabaseRefreshRequest(
    @SerialName("refresh_token") val refreshToken: String
)

@Serializable
private data class SupabaseUserObj(
    val id: String = "",
    val email: String = "",
    @SerialName("user_metadata") val userMetadata: JsonObject? = null
)

@Serializable
private data class SupabaseAuthResponse(
    @SerialName("access_token") val accessToken: String = "",
    @SerialName("refresh_token") val refreshToken: String = "",
    @SerialName("expires_in") val expiresIn: Long = 3600L,
    val user: SupabaseUserObj? = null
)

@Serializable
private data class RedeemInviteRpcRequest(
    @SerialName("p_code") val code: String,
    @SerialName("p_display_name") val displayName: String
)

class SupabaseUnauthorizedException(message: String) : Exception(message)

/**
 * Strict environment-driven Supabase client reading ONLY `BuildConfig.SUPABASE_URL` and
 * `BuildConfig.SUPABASE_ANON_KEY` (injected via Secrets Gradle Plugin from `.env`).
 * When unconfigured or offline, `isConfigured` returns false and the app stays 100% functional
 * in local Room SQLite offline mode.
 */
@Singleton
class SupabaseClient @Inject constructor(
    private val okHttpClient: OkHttpClient,
    private val json: Json
) {
    private val jsonMediaType = "application/json; charset=utf-8".toMediaType()

    val supabaseUrl: String
        get() = BuildConfig.SUPABASE_URL.trim().trimEnd('/')

    val supabaseAnonKey: String
        get() = BuildConfig.SUPABASE_ANON_KEY.trim()

    val isConfigured: Boolean
        get() {
            val url = supabaseUrl
            val key = supabaseAnonKey
            val validUrl = (url.startsWith("https://") || url.startsWith("http://")) &&
                !url.contains("YOUR_SUPABASE", ignoreCase = true) &&
                url.length >= 12
            val validKey = key.isNotBlank() && !key.startsWith("YOUR_", ignoreCase = true)
            return validUrl && validKey
        }

    fun buildGoogleOAuthUrl(redirectTo: String = OAUTH_REDIRECT_URI): String? {
        if (!isConfigured) return null
        val encodedRedirect = URLEncoder.encode(redirectTo, "UTF-8")
        return "$supabaseUrl/auth/v1/authorize?provider=google&redirect_to=$encodedRedirect"
    }

    /** Exchanges a native Android Google ID Token for a Supabase Auth JWT + Refresh Token. */
    suspend fun signInWithGoogleIdToken(googleIdToken: String): Result<SupabaseAuthTokens> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireConfigured()
                val body = json.encodeToString(SupabaseGoogleIdTokenRequest(idToken = googleIdToken))
                    .toRequestBody(jsonMediaType)
                val req = Request.Builder()
                    .url("$supabaseUrl/auth/v1/token?grant_type=id_token")
                    .header("apikey", supabaseAnonKey)
                    .header("Content-Type", "application/json")
                    .post(body)
                    .build()

                okHttpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("Supabase Google sign-in failed (HTTP ${resp.code}).")
                    }
                    parseAuthResponse(raw)
                }
            }
        }

    /** Refreshes an expired Supabase access token silently using the persisted refresh token. */
    suspend fun refreshAccessToken(refreshToken: String): Result<SupabaseAuthTokens> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireConfigured()
                if (refreshToken.isBlank()) error("Missing refresh token.")
                val body = json.encodeToString(SupabaseRefreshRequest(refreshToken = refreshToken))
                    .toRequestBody(jsonMediaType)
                val req = Request.Builder()
                    .url("$supabaseUrl/auth/v1/token?grant_type=refresh_token")
                    .header("apikey", supabaseAnonKey)
                    .header("Content-Type", "application/json")
                    .post(body)
                    .build()

                okHttpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw SupabaseUnauthorizedException("Session refresh failed (HTTP ${resp.code}).")
                    }
                    parseAuthResponse(raw)
                }
            }
        }

    /** Fetches the authenticated user's profile after browser OAuth redirect callback. */
    suspend fun fetchUserFromAccessToken(accessToken: String): Result<SupabaseAuthTokens> =
        withContext(Dispatchers.IO) {
            runCatching {
                requireConfigured()
                val req = Request.Builder()
                    .url("$supabaseUrl/auth/v1/user")
                    .header("apikey", supabaseAnonKey)
                    .header("Authorization", "Bearer $accessToken")
                    .get()
                    .build()
                okHttpClient.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Unable to verify user session (HTTP ${resp.code}).")
                    val user = json.decodeFromString<SupabaseUserObj>(raw)
                    val meta = user.userMetadata
                    SupabaseAuthTokens(
                        accessToken = accessToken,
                        refreshToken = "",
                        expiresAt = System.currentTimeMillis() + 50L * 60L * 1000L,
                        userId = user.id,
                        email = user.email,
                        displayName = meta?.get("full_name")?.jsonPrimitive?.contentOrNull
                            ?: meta?.get("name")?.jsonPrimitive?.contentOrNull
                            ?: user.email.substringBefore("@"),
                        photoUrl = meta?.get("avatar_url")?.jsonPrimitive?.contentOrNull
                            ?: meta?.get("picture")?.jsonPrimitive?.contentOrNull
                            ?: ""
                    )
                }
            }
        }

    /**
     * Queries `shop_members` (joined with `shops`) for the signed-in user's personal `@gmail.com`
     * email immediately after Google Sign-In.
     */
    suspend fun fetchMembershipsForEmail(
        accessToken: String,
        email: String
    ): Result<List<ResolvedShopMembership>> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val encodedEmail = URLEncoder.encode(email.trim().lowercase(), "UTF-8")
            val url = "$supabaseUrl/rest/v1/shop_members" +
                "?email=ilike.$encodedEmail" +
                "&select=id,shop_id,role,voucher_prefix,permissions,status,can_edit_bills,can_delete_bills,can_give_discount,can_view_gst,can_view_profit,shops(id,name)"
            val req = Request.Builder()
                .url(url)
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Failed to query shop memberships (HTTP ${resp.code}).")
                val raw = resp.body?.string().orEmpty()
                val arr = json.decodeFromString<JsonArray>(raw)
                arr.mapNotNull { elem -> parseMembershipRow(elem.jsonObject) }
            }
        }
    }

    /**
     * Zero-setup "Create My Shop (Owner)" flow:
     * Inserts a row in `shops` and a matching `OWNER` row in `shop_members`.
     */
    suspend fun createShopAsOwner(
        accessToken: String,
        userId: String,
        email: String,
        displayName: String,
        shopName: String
    ): Result<ResolvedShopMembership> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val cleanShopName = shopName.trim()
            if (cleanShopName.isBlank()) error("Shop name is required.")

            val shopId = UUID.randomUUID().toString()
            val shopBody = buildJsonObject {
                put("id", shopId)
                put("name", cleanShopName)
                put("owner_id", userId)
                put("owner_email", email.trim().lowercase())
            }.toString().toRequestBody(jsonMediaType)

            val shopReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/shops")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Prefer", "return=representation")
                .post(shopBody)
                .build()

            val createdShopId = okHttpClient.newCall(shopReq).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Could not create shop (HTTP ${resp.code}).")
                val raw = resp.body?.string().orEmpty()
                runCatching {
                    val arr = json.decodeFromString<JsonArray>(raw)
                    arr.firstOrNull()?.jsonObject?.get("id")?.jsonPrimitive?.contentOrNull ?: shopId
                }.getOrDefault(shopId)
            }

            val ownerPerms = StaffPermissions.defaultFor(ShopRole.OWNER)
            val memberId = UUID.randomUUID().toString()
            val memberBody = buildJsonObject {
                put("id", memberId)
                put("shop_id", createdShopId)
                put("user_id", userId)
                put("email", email.trim().lowercase())
                put("display_name", displayName.ifBlank { email.substringBefore("@") })
                put("role", ShopRole.OWNER.wireValue)
                put("voucher_prefix", ShopRole.OWNER.defaultVoucherPrefix)
                put("status", "ACTIVE")
                put("can_edit_bills", ownerPerms.canEditBills)
                put("can_delete_bills", ownerPerms.canDeleteBills)
                put("can_give_discount", ownerPerms.canGiveDiscount)
                put("can_view_gst", ownerPerms.canViewGST)
                put("can_view_profit", ownerPerms.canViewProfit)
                putJsonObject("permissions") {
                    put("canEditBills", ownerPerms.canEditBills)
                    put("canDeleteBills", ownerPerms.canDeleteBills)
                    put("canGiveDiscount", ownerPerms.canGiveDiscount)
                    put("canViewGST", ownerPerms.canViewGST)
                    put("canViewProfit", ownerPerms.canViewProfit)
                }
            }.toString().toRequestBody(jsonMediaType)

            val memberReq = Request.Builder()
                .url("$supabaseUrl/rest/v1/shop_members")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Prefer", "resolution=merge-duplicates,return=representation")
                .post(memberBody)
                .build()

            okHttpClient.newCall(memberReq).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Shop created, but failed to register Owner membership (HTTP ${resp.code}).")
            }

            ResolvedShopMembership(
                memberId = memberId,
                shopId = createdShopId,
                shopName = cleanShopName,
                role = ShopRole.OWNER,
                voucherPrefix = ShopRole.OWNER.defaultVoucherPrefix,
                permissions = ownerPerms,
                isRevoked = false
            )
        }
    }

    /**
     * Zero-setup "Join Shop with Owner's Code (Staff)" flow:
     * Calls `supabase.rpc('redeem_invite_code', { p_code, p_display_name })`.
     */
    suspend fun redeemInviteCode(
        accessToken: String,
        inviteCode: String,
        displayName: String
    ): Result<ResolvedShopMembership> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val cleanCode = inviteCode.trim().uppercase().replace(Regex("[^A-Z0-9]"), "")
            if (cleanCode.length != 6) error("Enter a valid 6-character invite code.")

            val body = json.encodeToString(
                RedeemInviteRpcRequest(
                    code = cleanCode,
                    displayName = displayName.trim().ifBlank { "Staff" }
                )
            ).toRequestBody(jsonMediaType)

            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/rpc/redeem_invite_code")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Content-Type", "application/json")
                .post(body)
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) {
                    val serverMsg = runCatching {
                        json.decodeFromString<JsonObject>(raw)["message"]?.jsonPrimitive?.contentOrNull
                    }.getOrNull()
                    error(serverMsg ?: "Invite code invalid, expired, or already used (HTTP ${resp.code}).")
                }

                val elem = json.decodeFromString<JsonElement>(raw)
                val obj = when (elem) {
                    is JsonArray -> elem.firstOrNull()?.jsonObject
                        ?: error("Invite redemption returned empty result.")
                    is JsonObject -> elem
                    else -> error("Unexpected response from redeem_invite_code.")
                }

                parseMembershipRow(obj) ?: error("Invalid membership payload returned by invite code.")
            }
        }
    }

    suspend fun fetchShopMembers(
        accessToken: String,
        shopId: String
    ): Result<List<ShopMemberEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val safeShop = URLEncoder.encode(shopId, "UTF-8")
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/shop_members?shop_id=eq.$safeShop&order=created_at.asc")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Failed to fetch staff list (HTTP ${resp.code}).")
                val arr = json.decodeFromString<JsonArray>(resp.body?.string().orEmpty())
                arr.mapNotNull { parseShopMemberEntity(it.jsonObject, shopId) }
            }
        }
    }

    suspend fun upsertMemberPermissions(
        accessToken: String,
        member: ShopMemberEntity
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val safeId = URLEncoder.encode(member.id, "UTF-8")
            val body = buildJsonObject {
                put("role", member.role)
                put("voucher_prefix", member.voucherPrefix)
                put("status", member.status)
                put("can_edit_bills", member.canEditBills)
                put("can_delete_bills", member.canDeleteBills)
                put("can_give_discount", member.canGiveDiscount)
                put("can_view_gst", member.canViewGst)
                put("can_view_profit", member.canViewProfit)
                putJsonObject("permissions") {
                    put("canEditBills", member.canEditBills)
                    put("canDeleteBills", member.canDeleteBills)
                    put("canGiveDiscount", member.canGiveDiscount)
                    put("canViewGST", member.canViewGst)
                    put("canViewProfit", member.canViewProfit)
                }
            }.toString().toRequestBody(jsonMediaType)

            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/shop_members?id=eq.$safeId")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .patch(body)
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Failed to update staff permissions (HTTP ${resp.code}).")
            }
        }
    }

    suspend fun fetchShopInvites(
        accessToken: String,
        shopId: String
    ): Result<List<ShopInviteEntity>> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val safeShop = URLEncoder.encode(shopId, "UTF-8")
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/shop_invites?shop_id=eq.$safeShop&order=created_at.desc")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Failed to fetch invite codes (HTTP ${resp.code}).")
                val arr = json.decodeFromString<JsonArray>(resp.body?.string().orEmpty())
                arr.mapNotNull { elem ->
                    val o = elem.jsonObject
                    val id = o["id"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    val code = o["code"]?.jsonPrimitive?.contentOrNull ?: return@mapNotNull null
                    ShopInviteEntity(
                        id = id,
                        shopId = o["shop_id"]?.jsonPrimitive?.contentOrNull ?: shopId,
                        code = code,
                        role = o["role"]?.jsonPrimitive?.contentOrNull ?: ShopRole.COUNTER_OPERATOR.wireValue,
                        isMultiUse = o["is_multi_use"]?.jsonPrimitive?.booleanOrNull ?: false,
                        usesCount = o["uses_count"]?.jsonPrimitive?.intOrNull ?: 0,
                        isActive = o["is_active"]?.jsonPrimitive?.booleanOrNull ?: true,
                        createdByEmail = o["created_by_email"]?.jsonPrimitive?.contentOrNull ?: "",
                        createdAt = System.currentTimeMillis()
                    )
                }
            }
        }
    }

    suspend fun createShopInvite(
        accessToken: String,
        invite: ShopInviteEntity
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val body = buildJsonObject {
                put("id", invite.id)
                put("shop_id", invite.shopId)
                put("code", invite.code)
                put("role", invite.role)
                put("is_multi_use", invite.isMultiUse)
                put("is_active", invite.isActive)
                put("created_by_email", invite.createdByEmail)
            }.toString().toRequestBody(jsonMediaType)

            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/shop_invites")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Prefer", "resolution=merge-duplicates")
                .post(body)
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Failed to publish invite code (HTTP ${resp.code}).")
            }
        }
    }

    suspend fun deactivateShopInvite(
        accessToken: String,
        inviteId: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val safeId = URLEncoder.encode(inviteId, "UTF-8")
            val body = buildJsonObject { put("is_active", false) }.toString().toRequestBody(jsonMediaType)
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/shop_invites?id=eq.$safeId")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .patch(body)
                .build()
            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Failed to revoke invite code (HTTP ${resp.code}).")
            }
        }
    }

    suspend fun pushSyncEvents(
        accessToken: String,
        events: List<SyncEventDto>,
        tableName: String = "sync_events"
    ): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            if (events.isEmpty()) return@runCatching 0
            val safeTable = tableName.replace(Regex("[^a-zA-Z0-9_]"), "").ifBlank { "sync_events" }
            val payload = json.encodeToString(events)
            val req = Request.Builder()
                .url("$supabaseUrl/rest/v1/$safeTable")
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .header("Prefer", "resolution=merge-duplicates")
                .post(payload.toRequestBody(jsonMediaType))
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Supabase event push failed (HTTP ${resp.code}).")
                events.size
            }
        }
    }

    suspend fun pullSyncEvents(
        accessToken: String,
        shopId: String,
        sinceTimestamp: Long,
        tableName: String = "sync_events"
    ): Result<List<SyncEventDto>> = withContext(Dispatchers.IO) {
        runCatching {
            requireConfigured()
            val safeTable = tableName.replace(Regex("[^a-zA-Z0-9_]"), "").ifBlank { "sync_events" }
            val safeShop = URLEncoder.encode(shopId, "UTF-8")
            val url = "$supabaseUrl/rest/v1/$safeTable?shop_id=eq.$safeShop&updated_at=gt.$sinceTimestamp&order=updated_at.asc&limit=500"
            val req = Request.Builder()
                .url(url)
                .header("apikey", supabaseAnonKey)
                .header("Authorization", "Bearer $accessToken")
                .get()
                .build()

            okHttpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401) throw SupabaseUnauthorizedException("Supabase session expired.")
                if (!resp.isSuccessful) error("Supabase event pull failed (HTTP ${resp.code}).")
                val raw = resp.body?.string().orEmpty()
                if (raw.isBlank()) emptyList() else json.decodeFromString<List<SyncEventDto>>(raw)
            }
        }
    }

    private fun requireConfigured() {
        if (!isConfigured) {
            error("Supabase environment keys are not configured. Running in local offline mode.")
        }
    }

    private fun parseAuthResponse(raw: String): SupabaseAuthTokens {
        val parsed = json.decodeFromString<SupabaseAuthResponse>(raw)
        val user = parsed.user
        val meta = user?.userMetadata
        val email = user?.email.orEmpty()
        val displayName = meta?.get("full_name")?.jsonPrimitive?.contentOrNull
            ?: meta?.get("name")?.jsonPrimitive?.contentOrNull
            ?: email.substringBefore("@")
        val photoUrl = meta?.get("avatar_url")?.jsonPrimitive?.contentOrNull
            ?: meta?.get("picture")?.jsonPrimitive?.contentOrNull
            ?: ""
        val expiresAt = System.currentTimeMillis() + (parsed.expiresIn.coerceAtLeast(300L) * 1000L)
        return SupabaseAuthTokens(
            accessToken = parsed.accessToken,
            refreshToken = parsed.refreshToken,
            expiresAt = expiresAt,
            userId = user?.id.orEmpty(),
            email = email,
            displayName = displayName,
            photoUrl = photoUrl
        )
    }

    private fun parseMembershipRow(obj: JsonObject): ResolvedShopMembership? {
        val shopId = obj["shop_id"]?.jsonPrimitive?.contentOrNull ?: return null
        val role = ShopRole.fromWire(obj["role"]?.jsonPrimitive?.contentOrNull)
        val defaults = StaffPermissions.defaultFor(role)
        val permsObj = obj["permissions"] as? JsonObject
        val permissions = StaffPermissions(
            canEditBills = permsObj?.get("canEditBills")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_edit_bills"]?.jsonPrimitive?.booleanOrNull ?: defaults.canEditBills,
            canDeleteBills = permsObj?.get("canDeleteBills")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_delete_bills"]?.jsonPrimitive?.booleanOrNull ?: defaults.canDeleteBills,
            canGiveDiscount = permsObj?.get("canGiveDiscount")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_give_discount"]?.jsonPrimitive?.booleanOrNull ?: defaults.canGiveDiscount,
            canViewGST = permsObj?.get("canViewGST")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_view_gst"]?.jsonPrimitive?.booleanOrNull ?: defaults.canViewGST,
            canViewProfit = permsObj?.get("canViewProfit")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_view_profit"]?.jsonPrimitive?.booleanOrNull ?: defaults.canViewProfit
        )
        val shopNested = obj["shops"] as? JsonObject
        val shopName = obj["shop_name"]?.jsonPrimitive?.contentOrNull
            ?: shopNested?.get("name")?.jsonPrimitive?.contentOrNull
            ?: ""
        val status = obj["status"]?.jsonPrimitive?.contentOrNull ?: "ACTIVE"
        return ResolvedShopMembership(
            memberId = obj["id"]?.jsonPrimitive?.contentOrNull ?: UUID.randomUUID().toString(),
            shopId = shopId,
            shopName = shopName,
            role = role,
            voucherPrefix = obj["voucher_prefix"]?.jsonPrimitive?.contentOrNull
                ?.ifBlank { role.defaultVoucherPrefix } ?: role.defaultVoucherPrefix,
            permissions = permissions,
            isRevoked = status.equals("REVOKED", ignoreCase = true)
        )
    }

    private fun parseShopMemberEntity(obj: JsonObject, fallbackShopId: String): ShopMemberEntity? {
        val id = obj["id"]?.jsonPrimitive?.contentOrNull ?: return null
        val email = obj["email"]?.jsonPrimitive?.contentOrNull ?: return null
        val role = ShopRole.fromWire(obj["role"]?.jsonPrimitive?.contentOrNull)
        val defaults = StaffPermissions.defaultFor(role)
        val permsObj = obj["permissions"] as? JsonObject
        return ShopMemberEntity(
            id = id,
            shopId = obj["shop_id"]?.jsonPrimitive?.contentOrNull ?: fallbackShopId,
            userId = obj["user_id"]?.jsonPrimitive?.contentOrNull ?: "",
            email = email,
            displayName = obj["display_name"]?.jsonPrimitive?.contentOrNull ?: email.substringBefore("@"),
            role = role.wireValue,
            voucherPrefix = obj["voucher_prefix"]?.jsonPrimitive?.contentOrNull
                ?.ifBlank { role.defaultVoucherPrefix } ?: role.defaultVoucherPrefix,
            canEditBills = permsObj?.get("canEditBills")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_edit_bills"]?.jsonPrimitive?.booleanOrNull ?: defaults.canEditBills,
            canDeleteBills = permsObj?.get("canDeleteBills")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_delete_bills"]?.jsonPrimitive?.booleanOrNull ?: defaults.canDeleteBills,
            canGiveDiscount = permsObj?.get("canGiveDiscount")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_give_discount"]?.jsonPrimitive?.booleanOrNull ?: defaults.canGiveDiscount,
            canViewGst = permsObj?.get("canViewGST")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_view_gst"]?.jsonPrimitive?.booleanOrNull ?: defaults.canViewGST,
            canViewProfit = permsObj?.get("canViewProfit")?.jsonPrimitive?.booleanOrNull
                ?: obj["can_view_profit"]?.jsonPrimitive?.booleanOrNull ?: defaults.canViewProfit,
            status = obj["status"]?.jsonPrimitive?.contentOrNull ?: "ACTIVE",
            updatedAt = System.currentTimeMillis()
        )
    }

    companion object {
        const val OAUTH_REDIRECT_URI = "rokadkhata://auth-callback"
    }
}
