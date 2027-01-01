package com.amplify.shared

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class DeviceCode(
    val deviceCode: String,
    val userCode: String,
    val verificationUri: String,
    val verificationUriComplete: String,
    val expiresInSec: Long,
    val intervalSec: Long,
)

sealed class DevicePollResult {
    data object Pending : DevicePollResult()
    data object SlowDown : DevicePollResult()
    data class Approved(val session: AuthSession) : DevicePollResult()
    data object Expired : DevicePollResult()
    data object Denied : DevicePollResult()
}

/**
 * Handles Spotify OAuth 2.0 Device Authorization Flow (same flow as desktop — opens the real
 * accounts.spotify.com "Welcome back" page in Chrome Custom Tabs on Phone, or displays a live
 * scannable QR + pairing code on Android TV). No manual Client ID setup needed!
 */
object SpotifyAuth {
    private const val PREFS_NAME = "amplify_auth_prefs"
    private const val KEY_ACCESS = "access_token"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_EXPIRES = "expires_at"
    private const val KEY_CLIENT_ID = "client_id"

    const val DEFAULT_CLIENT_ID = "65b708073fc0480ea92a077233ca87bd"
    const val DEVICE_AUTHORIZE_URL = "https://accounts.spotify.com/oauth2/device/authorize"
    const val ACCOUNTS_TOKEN = "https://accounts.spotify.com/api/token"
    const val DEFAULT_SCOPES =
        "playlist-read-private playlist-modify-private playlist-modify-public " +
        "user-read-private user-read-email user-library-read user-library-modify " +
        "user-read-playback-state user-modify-playback-state user-read-recently-played " +
        "user-top-read user-follow-read user-follow-modify"

    private val formType = "application/x-www-form-urlencoded".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSession(context: Context): AuthSession? {
        val p = prefs(context)
        val token = p.getString(KEY_ACCESS, null)?.takeIf { it.isNotBlank() } ?: return null
        return AuthSession(
            accessToken = token,
            refreshToken = p.getString(KEY_REFRESH, "").orEmpty(),
            expiresAtMs = p.getLong(KEY_EXPIRES, 0L),
            clientId = p.getString(KEY_CLIENT_ID, DEFAULT_CLIENT_ID).orEmpty().ifBlank { DEFAULT_CLIENT_ID },
        )
    }

    fun saveSession(context: Context, session: AuthSession) {
        prefs(context).edit()
            .putString(KEY_ACCESS, session.accessToken)
            .putString(KEY_REFRESH, session.refreshToken)
            .putLong(KEY_EXPIRES, session.expiresAtMs)
            .putString(KEY_CLIENT_ID, session.clientId.ifBlank { DEFAULT_CLIENT_ID })
            .apply()
    }

    fun signOut(context: Context) {
        prefs(context).edit()
            .remove(KEY_ACCESS)
            .remove(KEY_REFRESH)
            .remove(KEY_EXPIRES)
            .apply()
    }

    fun generatePairingCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        return buildString { repeat(6) { append(chars[rng.nextInt(chars.length)]) } }
    }

    /**
     * Requests a real Spotify device login code + verification URL (`accounts.spotify.com`).
     */
    suspend fun startDeviceLogin(scope: String = DEFAULT_SCOPES): Result<DeviceCode> =
        withContext(Dispatchers.IO) {
            runCatching {
                val encScope = URLEncoder.encode(scope, "UTF-8")
                val body = "client_id=$DEFAULT_CLIENT_ID&scope=$encScope".toRequestBody(formType)
                val req = Request.Builder()
                    .url(DEVICE_AUTHORIZE_URL)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        error("Spotify sign-in unavailable (HTTP ${resp.code})")
                    }
                    val j = JSONObject(raw)
                    val deviceCode = j.optString("device_code")
                    require(deviceCode.isNotBlank()) { "Missing device_code from Spotify." }
                    val uri = j.optString("verification_uri").ifBlank { "https://spotify.com/pair" }
                    val complete = j.optString("verification_uri_complete").ifBlank { uri }
                    DeviceCode(
                        deviceCode = deviceCode,
                        userCode = j.optString("user_code"),
                        verificationUri = uri,
                        verificationUriComplete = complete,
                        expiresInSec = j.optLong("expires_in", 300L),
                        intervalSec = j.optLong("interval", 5L).coerceAtLeast(3L),
                    )
                }
            }
        }

    /**
     * Polls Spotify's token endpoint once for approval of `deviceCode`.
     */
    suspend fun pollDeviceToken(context: Context, deviceCode: String): Result<DevicePollResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val enc = URLEncoder.encode(deviceCode, "UTF-8")
                val body =
                    "grant_type=urn%3Aietf%3Aparams%3Aoauth%3Agrant-type%3Adevice_code&device_code=$enc&client_id=$DEFAULT_CLIENT_ID"
                        .toRequestBody(formType)
                val req = Request.Builder()
                    .url(ACCOUNTS_TOKEN)
                    .header("Content-Type", "application/x-www-form-urlencoded")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.isSuccessful) {
                        val j = JSONObject(raw)
                        val access = j.optString("access_token")
                        if (access.isBlank()) return@runCatching DevicePollResult.Pending
                        val refresh = j.optString("refresh_token")
                        val expiresIn = j.optLong("expires_in", 3600L).coerceAtLeast(60L)
                        val session = AuthSession(
                            accessToken = access,
                            refreshToken = refresh,
                            expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
                            clientId = DEFAULT_CLIENT_ID,
                        )
                        saveSession(context, session)
                        return@runCatching DevicePollResult.Approved(session)
                    }
                    val err = runCatching { JSONObject(raw).optString("error") }.getOrDefault("")
                    when (err) {
                        "authorization_pending" -> DevicePollResult.Pending
                        "slow_down" -> DevicePollResult.SlowDown
                        "expired_token" -> DevicePollResult.Expired
                        "access_denied" -> DevicePollResult.Denied
                        else -> DevicePollResult.Pending
                    }
                }
            }
        }

    suspend fun refresh(context: Context, current: AuthSession): Result<AuthSession> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(current.refreshToken.isNotBlank()) { "Session expired. Please sign in again." }
                val body = FormBody.Builder()
                    .add("client_id", current.clientId.ifBlank { DEFAULT_CLIENT_ID })
                    .add("grant_type", "refresh_token")
                    .add("refresh_token", current.refreshToken)
                    .build()
                val req = Request.Builder().url(ACCOUNTS_TOKEN).post(body).build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) error("Token refresh failed (${resp.code})")
                    val json = JSONObject(raw)
                    val access = json.optString("access_token")
                    require(access.isNotBlank()) { "Empty refreshed token." }
                    val refresh = json.optString("refresh_token").ifBlank { current.refreshToken }
                    val expiresIn = json.optLong("expires_in", 3600L).coerceAtLeast(60L)
                    val next = AuthSession(
                        accessToken = access,
                        refreshToken = refresh,
                        expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
                        clientId = current.clientId.ifBlank { DEFAULT_CLIENT_ID },
                    )
                    saveSession(context, next)
                    next
                }
            }
        }
}
