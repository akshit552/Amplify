package com.amplify.shared

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Safe Spotify Web API, Spotify Connect & Jam protocol wrapper.
 * Respects Spotify's official Premium requirements — never bypasses entitlement checks.
 */
class SpotifyApi {
    private val jsonType = "application/json; charset=utf-8".toMediaType()
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(15, TimeUnit.SECONDS)
        .build()

    private fun getJson(url: String, token: String): JSONObject {
        val req = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
            .header("Accept", "application/json")
            .get()
            .build()
        client.newCall(req).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (resp.code == 204 || raw.isBlank()) return JSONObject()
            if (!resp.isSuccessful) {
                val msg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                throw SpotifyApiException(resp.code, msg.ifBlank { "HTTP ${resp.code}" })
            }
            return JSONObject(raw)
        }
    }

    private fun sendAction(method: String, url: String, token: String, bodyJson: String? = null) {
        val reqBody = (bodyJson ?: "{}").toRequestBody(jsonType)
        val builder = Request.Builder()
            .url(url)
            .header("Authorization", "Bearer $token")
        when (method.uppercase()) {
            "PUT" -> builder.put(if (bodyJson != null) reqBody else "".toRequestBody(null))
            "POST" -> builder.post(if (bodyJson != null) reqBody else "".toRequestBody(null))
            "DELETE" -> builder.delete(if (bodyJson != null) reqBody else null)
        }
        client.newCall(builder.build()).execute().use { resp ->
            if (!resp.isSuccessful && resp.code != 204) {
                val raw = resp.body?.string().orEmpty()
                val msg = runCatching {
                    JSONObject(raw).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                throw SpotifyApiException(resp.code, msg.ifBlank { "HTTP ${resp.code}" })
            }
        }
    }

    suspend fun fetchProfile(token: String): Result<UserProfile> = withContext(Dispatchers.IO) {
        runCatching {
            val j = getJson("https://api.spotify.com/v1/me", token)
            val imgs = j.optJSONArray("images")
            val img = imgs?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
            UserProfile(
                id = j.optString("id"),
                displayName = j.optString("display_name").ifBlank { j.optString("id", "Listener") },
                email = j.optString("email"),
                product = j.optString("product", "free"),
                imageUrl = img,
            )
        }
    }

    suspend fun fetchPlaylists(token: String, limit: Int = 16): Result<List<MediaCard>> = withContext(Dispatchers.IO) {
        runCatching {
            val j = getJson("https://api.spotify.com/v1/me/playlists?limit=$limit", token)
            val items = j.optJSONArray("items") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val o = items.optJSONObject(i) ?: continue
                    val img = o.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                    val total = o.optJSONObject("tracks")?.optInt("total", 0) ?: 0
                    val owner = o.optJSONObject("owner")?.optString("display_name").orEmpty()
                    add(
                        MediaCard(
                            id = o.optString("id"),
                            uri = o.optString("uri"),
                            title = o.optString("name", "Playlist"),
                            subtitle = if (owner.isNotBlank()) owner else "$total songs",
                            imageUrl = img,
                        )
                    )
                }
            }
        }
    }

    suspend fun fetchRecentlyPlayed(token: String, limit: Int = 12): Result<List<MediaCard>> = withContext(Dispatchers.IO) {
        runCatching {
            val j = getJson("https://api.spotify.com/v1/me/player/recently-played?limit=$limit", token)
            val items = j.optJSONArray("items") ?: return@runCatching emptyList()
            val seen = mutableSetOf<String>()
            buildList {
                for (i in 0 until items.length()) {
                    val track = items.optJSONObject(i)?.optJSONObject("track") ?: continue
                    val id = track.optString("id")
                    if (id.isBlank() || !seen.add(id)) continue
                    val artist = firstArtist(track.optJSONArray("artists"))
                    val img = track.optJSONObject("album")?.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                    add(
                        MediaCard(
                            id = id,
                            uri = track.optString("uri"),
                            title = track.optString("name", "Track"),
                            subtitle = artist,
                            imageUrl = img,
                        )
                    )
                }
            }
        }
    }

    suspend fun searchTracks(token: String, query: String): Result<List<TrackItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val q = URLEncoder.encode(query.trim(), "UTF-8")
            val j = getJson("https://api.spotify.com/v1/search?q=$q&type=track&limit=20", token)
            val items = j.optJSONObject("tracks")?.optJSONArray("items") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until items.length()) {
                    val t = items.optJSONObject(i) ?: continue
                    val img = t.optJSONObject("album")?.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
                    add(
                        TrackItem(
                            id = t.optString("id"),
                            uri = t.optString("uri"),
                            title = t.optString("name", "Track"),
                            artist = firstArtist(t.optJSONArray("artists")),
                            album = t.optJSONObject("album")?.optString("name").orEmpty(),
                            durationMs = t.optLong("duration_ms", 0L),
                            imageUrl = img,
                        )
                    )
                }
            }
        }
    }

    suspend fun fetchDevices(token: String): Result<List<ConnectDevice>> = withContext(Dispatchers.IO) {
        runCatching {
            val j = getJson("https://api.spotify.com/v1/me/player/devices", token)
            val arr = j.optJSONArray("devices") ?: return@runCatching emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val d = arr.optJSONObject(i) ?: continue
                    add(
                        ConnectDevice(
                            id = d.optString("id"),
                            name = d.optString("name", "Spotify Device"),
                            type = d.optString("type", "Speaker"),
                            isActive = d.optBoolean("is_active", false),
                            isRestricted = d.optBoolean("is_restricted", false),
                            volumePercent = d.optInt("volume_percent", 50).coerceIn(0, 100),
                        )
                    )
                }
            }
        }
    }

    suspend fun fetchPlayback(token: String): Result<PlaybackState?> = withContext(Dispatchers.IO) {
        runCatching {
            val j = getJson("https://api.spotify.com/v1/me/player", token)
            if (j.length() == 0) return@runCatching null
            val item = j.optJSONObject("item") ?: return@runCatching null
            val device = j.optJSONObject("device")
            val img = item.optJSONObject("album")?.optJSONArray("images")?.optJSONObject(0)?.optString("url")?.takeIf { it.isNotBlank() }
            PlaybackState(
                isPlaying = j.optBoolean("is_playing", false),
                trackTitle = item.optString("name", "Track"),
                artistName = firstArtist(item.optJSONArray("artists")),
                albumArtUrl = img,
                trackUri = item.optString("uri"),
                progressMs = j.optLong("progress_ms", 0L),
                durationMs = item.optLong("duration_ms", 1L).coerceAtLeast(1L),
                volumePercent = device?.optInt("volume_percent", 75)?.coerceIn(0, 100) ?: 75,
                shuffleState = j.optBoolean("shuffle_state", false),
                repeatState = j.optString("repeat_state", "off"),
                deviceName = device?.optString("name", "Active Device") ?: "Active Device",
                deviceId = device?.optString("id").orEmpty(),
            )
        }
    }

    suspend fun transferPlayback(token: String, deviceId: String, play: Boolean = true): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject().put("device_ids", JSONArray().put(deviceId)).put("play", play).toString()
                sendAction("PUT", "https://api.spotify.com/v1/me/player", token, payload)
            }
        }

    suspend fun togglePlayPause(token: String, currentlyPlaying: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val endpoint = if (currentlyPlaying) "pause" else "play"
                sendAction("PUT", "https://api.spotify.com/v1/me/player/$endpoint", token)
            }
        }

    suspend fun playUri(token: String, uri: String, deviceId: String? = null): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val devQuery = if (!deviceId.isNullOrBlank()) "?device_id=${URLEncoder.encode(deviceId, "UTF-8")}" else ""
                val payload = if (uri.startsWith("spotify:track:")) {
                    JSONObject().put("uris", JSONArray().put(uri)).toString()
                } else {
                    JSONObject().put("context_uri", uri).toString()
                }
                sendAction("PUT", "https://api.spotify.com/v1/me/player/play$devQuery", token, payload)
            }
        }

    suspend fun skipNext(token: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { sendAction("POST", "https://api.spotify.com/v1/me/player/next", token) }
    }

    suspend fun skipPrevious(token: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching { sendAction("POST", "https://api.spotify.com/v1/me/player/previous", token) }
    }

    suspend fun setVolume(token: String, percent: Int): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val v = percent.coerceIn(0, 100)
            sendAction("PUT", "https://api.spotify.com/v1/me/player/volume?volume_percent=$v", token)
        }
    }

    suspend fun addToQueue(token: String, trackUri: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val u = URLEncoder.encode(trackUri, "UTF-8")
            sendAction("POST", "https://api.spotify.com/v1/me/player/queue?uri=$u", token)
        }
    }

    /**
     * Attempts Spotify social-connect Jam creation when an active Premium Connect device exists.
     */
    suspend fun startSpotifyJam(token: String, localDeviceId: String): Result<JamState> =
        withContext(Dispatchers.IO) {
            runCatching {
                val payload = JSONObject()
                    .put("local_device_id", localDeviceId)
                    .put("session_type", "REMOTE_V2")
                    .toString()
                val req = Request.Builder()
                    .url("https://spclient.wg.spotify.com/social-connect/v2/sessions/current_or_new")
                    .header("Authorization", "Bearer $token")
                    .header("Accept", "application/json")
                    .post(payload.toRequestBody(jsonType))
                    .build()
                client.newCall(req).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (resp.code == 403 || resp.code == 401) {
                        throw SpotifyApiException(resp.code, "Spotify Premium is required to host a native Jam.")
                    }
                    if (!resp.isSuccessful) {
                        throw SpotifyApiException(resp.code, "Couldn't start Spotify Jam (HTTP ${resp.code}).")
                    }
                    val j = JSONObject(raw.ifBlank { "{}" })
                    val sessionId = j.optString("session_id").ifBlank { j.optString("id", "jam-${System.currentTimeMillis() % 99999}") }
                    val joinToken = j.optString("join_session_token").ifBlank { sessionId.take(6).uppercase() }
                    val invite = j.optString("join_session_uri").ifBlank { "https://open.spotify.com/socialsession/$joinToken" }
                    JamState(
                        active = true,
                        sessionId = sessionId,
                        joinCode = joinToken.take(8).uppercase(),
                        inviteUrl = invite,
                        isHost = true,
                        mode = "HOST",
                        statusMessage = "Live Jam active",
                    )
                }
            }
        }

    private fun firstArtist(artists: JSONArray?): String {
        if (artists == null || artists.length() == 0) return "Unknown Artist"
        return buildList {
            for (i in 0 until artists.length()) {
                val name = artists.optJSONObject(i)?.optString("name").orEmpty()
                if (name.isNotBlank()) add(name)
            }
        }.joinToString(", ").ifBlank { "Unknown Artist" }
    }
}

class SpotifyApiException(val code: Int, message: String) : Exception(message)
