package com.amplify.shared

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class AmplifyUiState(
    val signedIn: Boolean = false,
    val session: AuthSession? = null,
    val profile: UserProfile = UserProfile(),
    val quickPicks: List<MediaCard> = SampleCatalog.quickPicks,
    val jumpBackIn: List<MediaCard> = SampleCatalog.jumpBackIn,
    val madeForYou: List<MediaCard> = SampleCatalog.madeForYou,
    val searchResults: List<TrackItem> = emptyList(),
    val searchQuery: String = "",
    val searching: Boolean = false,
    val devices: List<ConnectDevice> = emptyList(),
    val playback: PlaybackState = PlaybackState(),
    val jam: JamState = JamState(),
    val destination: AppDestination = AppDestination.HOME,
    val tvPairingCode: String = SpotifyAuth.generatePairingCode(),
    val novaAutomixMode: Int = 1,
    val message: String? = null,
    val loading: Boolean = false,
)

class AmplifyAppState(private val context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CrashGuard.coroutineHandler)
    private val api = SpotifyApi()

    private val _ui = MutableStateFlow(AmplifyUiState())
    val ui: StateFlow<AmplifyUiState> = _ui.asStateFlow()

    init {
        val saved = SpotifyAuth.loadSession(appContext)
        if (saved != null) {
            _ui.update { it.copy(signedIn = true, session = saved) }
            refreshAll()
        }
    }

    fun navigate(dest: AppDestination) {
        _ui.update { it.copy(destination = dest) }
        if (dest == AppDestination.SETTINGS || dest == AppDestination.EQUALIZER) {
            refreshDevices()
        }
    }

    fun clearMessage() {
        _ui.update { it.copy(message = null) }
    }

    fun toast(text: String) {
        _ui.update { it.copy(message = text) }
    }

    fun setNovaAutomix(mode: Int) {
        val labels = listOf("Off", "Filter Sweep", "Bass Handoff", "Vocal Safe", "Echo Out")
        val clamped = mode.coerceIn(0, labels.lastIndex)
        _ui.update { it.copy(novaAutomixMode = clamped, message = "Nova Automix: ${labels[clamped]}") }
    }

    fun regeneratePairingCode() {
        _ui.update { it.copy(tvPairingCode = SpotifyAuth.generatePairingCode()) }
    }

    fun onOAuthCallback(code: String, state: String?) {
        scope.launch {
            _ui.update { it.copy(loading = true, message = "Signing in with Spotify…") }
            SpotifyAuth.exchangeCode(appContext, code, state)
                .onSuccess { session ->
                    _ui.update { it.copy(signedIn = true, session = session, loading = false, message = "Signed in to Spotify!") }
                    refreshAll()
                }
                .onFailure { err ->
                    _ui.update { it.copy(loading = false, message = err.message ?: "Sign-in failed") }
                }
        }
    }

    fun signInWithToken(token: String) {
        val clean = token.trim()
        if (clean.isBlank()) {
            toast("Please enter a valid Spotify token.")
            return
        }
        val session = AuthSession(accessToken = clean, expiresAtMs = System.currentTimeMillis() + 3600_000L)
        SpotifyAuth.saveSession(appContext, session)
        _ui.update { it.copy(signedIn = true, session = session, message = "Connected to Spotify!") }
        refreshAll()
    }

    fun signOut() {
        SpotifyAuth.signOut(appContext)
        _ui.update {
            AmplifyUiState(
                tvPairingCode = SpotifyAuth.generatePairingCode(),
                message = "Signed out.",
            )
        }
    }

    private suspend fun validToken(): String? {
        val current = _ui.value.session ?: return null
        if (!current.isExpired) return current.accessToken
        val refreshed = SpotifyAuth.refresh(appContext, current).getOrNull() ?: return current.accessToken
        _ui.update { it.copy(session = refreshed) }
        return refreshed.accessToken
    }

    fun refreshAll() {
        scope.launch {
            val token = validToken() ?: return@launch
            _ui.update { it.copy(loading = true) }
            api.fetchProfile(token).onSuccess { p -> _ui.update { it.copy(profile = p) } }
            api.fetchPlaylists(token, 12).onSuccess { lists ->
                if (lists.isNotEmpty()) {
                    _ui.update { st ->
                        val liked = st.quickPicks.firstOrNull { it.isLikedCard } ?: SampleCatalog.quickPicks.first()
                        st.copy(
                            quickPicks = listOf(liked) + lists.take(3),
                            madeForYou = if (lists.size > 3) lists.drop(3).take(6) else lists.take(6),
                        )
                    }
                }
            }
            api.fetchRecentlyPlayed(token, 10).onSuccess { recent ->
                if (recent.isNotEmpty()) _ui.update { it.copy(jumpBackIn = recent) }
            }
            api.fetchPlayback(token).onSuccess { pb ->
                if (pb != null) _ui.update { it.copy(playback = pb) }
            }
            api.fetchDevices(token).onSuccess { devs ->
                _ui.update { it.copy(devices = devs) }
            }
            _ui.update { it.copy(loading = false) }
        }
    }

    fun refreshDevices() {
        scope.launch {
            val token = validToken() ?: return@launch
            api.fetchDevices(token)
                .onSuccess { devs -> _ui.update { it.copy(devices = devs) } }
                .onFailure { toast(friendlyError(it)) }
        }
    }

    fun search(query: String) {
        _ui.update { it.copy(searchQuery = query) }
        if (query.trim().length < 2) return
        scope.launch {
            val token = validToken()
            if (token == null) {
                toast("Sign in with Spotify to search catalog.")
                return@launch
            }
            _ui.update { it.copy(searching = true) }
            api.searchTracks(token, query)
                .onSuccess { results -> _ui.update { it.copy(searchResults = results, searching = false) } }
                .onFailure { err -> _ui.update { it.copy(searching = false, message = friendlyError(err)) } }
        }
    }

    fun togglePlayPause() {
        scope.launch {
            val token = validToken()
            if (token == null) {
                _ui.update { it.copy(playback = it.playback.copy(isPlaying = !it.playback.isPlaying)) }
                return@launch
            }
            val nowPlaying = _ui.value.playback.isPlaying
            api.togglePlayPause(token, nowPlaying)
                .onSuccess { _ui.update { it.copy(playback = it.playback.copy(isPlaying = !nowPlaying)) } }
                .onFailure { toast(friendlyError(it)) }
        }
    }

    fun playItem(uri: String, title: String, subtitle: String, imageUrl: String? = null) {
        _ui.update {
            it.copy(playback = it.playback.copy(trackTitle = title, artistName = subtitle, albumArtUrl = imageUrl, trackUri = uri, isPlaying = true))
        }
        scope.launch {
            val token = validToken() ?: return@launch
            val deviceId = _ui.value.devices.firstOrNull { it.isActive }?.id ?: _ui.value.devices.firstOrNull()?.id
            api.playUri(token, uri, deviceId)
                .onFailure { toast(friendlyError(it)) }
        }
    }

    fun skipNext() {
        scope.launch {
            val token = validToken() ?: return@launch
            api.skipNext(token).onSuccess { refreshAll() }.onFailure { toast(friendlyError(it)) }
        }
    }

    fun skipPrevious() {
        scope.launch {
            val token = validToken() ?: return@launch
            api.skipPrevious(token).onSuccess { refreshAll() }.onFailure { toast(friendlyError(it)) }
        }
    }

    fun transferToDevice(device: ConnectDevice) {
        scope.launch {
            val token = validToken() ?: return@launch
            api.transferPlayback(token, device.id, true)
                .onSuccess {
                    toast("Switched playback to ${device.name}")
                    refreshDevices()
                }
                .onFailure { toast(friendlyError(it)) }
        }
    }

    fun setVolume(percent: Int) {
        val clamped = percent.coerceIn(0, 100)
        _ui.update { it.copy(playback = it.playback.copy(volumePercent = clamped)) }
        scope.launch {
            val token = validToken() ?: return@launch
            api.setVolume(token, clamped).onFailure { /* Ignore rapid slider throttle errors */ }
        }
    }

    fun startJam() {
        val profile = _ui.value.profile
        if (!_ui.value.signedIn) {
            toast("Sign in with Spotify first to start a Jam.")
            return
        }
        if (!profile.isPremium) {
            // Respect Spotify's real Premium requirement honestly!
            _ui.update {
                it.copy(
                    jam = it.jam.copy(
                        requiresPremiumNotice = true,
                        statusMessage = "Hosting a Spotify Jam requires Spotify Premium. You can still join a friend's Jam link in control-only mode.",
                    ),
                    message = "Hosting a Spotify Jam requires Spotify Premium.",
                )
            }
            return
        }
        scope.launch {
            val token = validToken() ?: return@launch
            val deviceId = _ui.value.devices.firstOrNull { it.isActive }?.id
                ?: _ui.value.devices.firstOrNull()?.id
                ?: "amplify-android"
            _ui.update { it.copy(jam = it.jam.copy(busy = true, statusMessage = "Starting Jam…")) }
            api.startSpotifyJam(token, deviceId)
                .onSuccess { started ->
                    val me = JamMember(profile.id.ifBlank { "me" }, profile.displayName, isHost = true, canControl = true)
                    _ui.update { it.copy(jam = started.copy(members = listOf(me), busy = false), message = "Jam started! Share code ${started.joinCode}") }
                }
                .onFailure { err ->
                    _ui.update {
                        it.copy(
                            jam = it.jam.copy(
                                busy = false,
                                requiresPremiumNotice = (err as? SpotifyApiException)?.code == 403,
                                statusMessage = friendlyError(err),
                            ),
                            message = friendlyError(err),
                        )
                    }
                }
        }
    }

    fun joinJam(linkOrCode: String) {
        val clean = linkOrCode.trim()
        if (clean.isBlank()) {
            toast("Paste a Jam invite link or room code.")
            return
        }
        val code = clean.substringAfterLast("/").take(12).uppercase()
        val isFree = !_ui.value.profile.isPremium
        val me = JamMember(
            id = _ui.value.profile.id.ifBlank { "guest" },
            displayName = _ui.value.profile.displayName,
            isHost = false,
            canControl = true,
        )
        _ui.update {
            it.copy(
                jam = JamState(
                    active = true,
                    sessionId = code,
                    joinCode = code,
                    inviteUrl = if (clean.startsWith("http")) clean else "https://open.spotify.com/socialsession/$code",
                    isHost = false,
                    mode = if (isFree) "CONTROL_ONLY" else "LISTEN_ALONG",
                    members = listOf(me),
                    requiresPremiumNotice = isFree,
                    statusMessage = if (isFree) "Joined Jam ($code) in control-only mode (Free plan)" else "Joined Jam ($code)",
                ),
                message = "Joined Jam $code",
            )
        }
    }

    fun leaveJam() {
        _ui.update { it.copy(jam = JamState(), message = "Left Jam session") }
    }

    private fun friendlyError(err: Throwable): String {
        val apiErr = err as? SpotifyApiException
        return when (apiErr?.code) {
            401 -> "Session expired. Please sign in again."
            403 -> "Spotify Premium is required for this playback action."
            404 -> "No active Spotify device found. Open Spotify or pick a device under Connect."
            429 -> "Spotify rate limit reached. Try again in a moment."
            else -> err.message?.take(120) ?: "Network error. Check your connection."
        }
    }
}
