package com.amplify.shared

import android.content.Context
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

/**
 * Handles Spotify OAuth 2.0 Authorization Code + PKCE for Android Phone (WebView/Browser)
 * and QR / pairing-code sign-in for Android TV.
 */
object SpotifyAuth {
    private const val PREFS_NAME = "amplify_auth_prefs"
    private const val KEY_ACCESS = "access_token"
    private const val KEY_REFRESH = "refresh_token"
    private const val KEY_EXPIRES = "expires_at"
    private const val KEY_CLIENT_ID = "client_id"
    private const val KEY_VERIFIER = "pkce_verifier"
    private const val KEY_STATE = "pkce_state"

    const val REDIRECT_URI = "amplify://callback"
    const val ACCOUNTS_AUTHORIZE = "https://accounts.spotify.com/authorize"
    const val ACCOUNTS_TOKEN = "https://accounts.spotify.com/api/token"
    const val DEFAULT_SCOPES =
        "user-read-private user-read-email user-read-playback-state user-modify-playback-state " +
        "user-read-currently-playing user-read-recently-played user-top-read user-library-read " +
        "user-library-modify playlist-read-private playlist-read-collaborative"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun prefs(context: Context) =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun savedClientId(context: Context): String =
        prefs(context).getString(KEY_CLIENT_ID, "")?.trim().orEmpty()

    fun saveClientId(context: Context, clientId: String) {
        prefs(context).edit().putString(KEY_CLIENT_ID, clientId.trim()).apply()
    }

    fun loadSession(context: Context): AuthSession? {
        val p = prefs(context)
        val token = p.getString(KEY_ACCESS, null)?.takeIf { it.isNotBlank() } ?: return null
        return AuthSession(
            accessToken = token,
            refreshToken = p.getString(KEY_REFRESH, "").orEmpty(),
            expiresAtMs = p.getLong(KEY_EXPIRES, 0L),
            clientId = p.getString(KEY_CLIENT_ID, "").orEmpty(),
        )
    }

    fun saveSession(context: Context, session: AuthSession) {
        prefs(context).edit()
            .putString(KEY_ACCESS, session.accessToken)
            .putString(KEY_REFRESH, session.refreshToken)
            .putLong(KEY_EXPIRES, session.expiresAtMs)
            .apply {
                if (session.clientId.isNotBlank()) putString(KEY_CLIENT_ID, session.clientId)
            }
            .apply()
    }

    fun signOut(context: Context) {
        prefs(context).edit()
            .remove(KEY_ACCESS)
            .remove(KEY_REFRESH)
            .remove(KEY_EXPIRES)
            .remove(KEY_VERIFIER)
            .remove(KEY_STATE)
            .apply()
    }

    fun generatePairingCode(): String {
        val chars = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rng = SecureRandom()
        return buildString {
            repeat(6) { append(chars[rng.nextInt(chars.length)]) }
        }
    }

    fun buildPkceAuthorizeUrl(context: Context, clientId: String): String {
        val cleanId = clientId.trim()
        saveClientId(context, cleanId)
        val verifierBytes = ByteArray(48).also { SecureRandom().nextBytes(it) }
        val verifier = Base64.encodeToString(verifierBytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        val challengeBytes = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        val challenge = Base64.encodeToString(challengeBytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)
        val stateBytes = ByteArray(12).also { SecureRandom().nextBytes(it) }
        val state = Base64.encodeToString(stateBytes, Base64.URL_SAFE or Base64.NO_PADDING or Base64.NO_WRAP)

        prefs(context).edit()
            .putString(KEY_VERIFIER, verifier)
            .putString(KEY_STATE, state)
            .apply()

        return Uri.parse(ACCOUNTS_AUTHORIZE).buildUpon()
            .appendQueryParameter("client_id", cleanId)
            .appendQueryParameter("response_type", "code")
            .appendQueryParameter("redirect_uri", REDIRECT_URI)
            .appendQueryParameter("code_challenge_method", "S256")
            .appendQueryParameter("code_challenge", challenge)
            .appendQueryParameter("state", state)
            .appendQueryParameter("scope", DEFAULT_SCOPES)
            .appendQueryParameter("show_dialog", "true")
            .build()
            .toString()
    }

    suspend fun exchangeCode(
        context: Context,
        code: String,
        returnedState: String? = null,
    ): Result<AuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            val p = prefs(context)
            val clientId = p.getString(KEY_CLIENT_ID, "").orEmpty()
            val verifier = p.getString(KEY_VERIFIER, "").orEmpty()
            val expectedState = p.getString(KEY_STATE, "").orEmpty()
            require(clientId.isNotBlank()) { "Missing Spotify Client ID." }
            require(verifier.isNotBlank()) { "Missing PKCE verifier; please retry sign-in." }
            if (!returnedState.isNullOrBlank() && expectedState.isNotBlank() && returnedState != expectedState) {
                error("Login state mismatch. Please retry sign-in.")
            }
            val body = FormBody.Builder()
                .add("client_id", clientId)
                .add("grant_type", "authorization_code")
                .add("code", code)
                .add("redirect_uri", REDIRECT_URI)
                .add("code_verifier", verifier)
                .build()
            val req = Request.Builder().url(ACCOUNTS_TOKEN).post(body).build()
            client.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    error("Spotify token exchange failed (${resp.code})")
                }
                val json = JSONObject(raw)
                val access = json.optString("access_token")
                require(access.isNotBlank()) { "Empty access token returned by Spotify." }
                val refresh = json.optString("refresh_token")
                val expiresIn = json.optLong("expires_in", 3600L)
                val session = AuthSession(
                    accessToken = access,
                    refreshToken = refresh,
                    expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
                    clientId = clientId,
                )
                saveSession(context, session)
                session
            }
        }
    }

    suspend fun refresh(context: Context, current: AuthSession): Result<AuthSession> = withContext(Dispatchers.IO) {
        runCatching {
            require(current.refreshToken.isNotBlank() && current.clientId.isNotBlank()) {
                "Session expired. Please sign in again."
            }
            val body = FormBody.Builder()
                .add("client_id", current.clientId)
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
                val expiresIn = json.optLong("expires_in", 3600L)
                val next = AuthSession(
                    accessToken = access,
                    refreshToken = refresh,
                    expiresAtMs = System.currentTimeMillis() + expiresIn * 1000L,
                    clientId = current.clientId,
                )
                saveSession(context, next)
                next
            }
        }
    }
}
