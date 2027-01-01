package com.amplify.shared

import android.content.Context
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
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
    val activeDeviceCode: DeviceCode? = null,
    val loginInProgress: Boolean = false,
    val loginStatus: String = "",
    val tvPairingCode: String = "",
    val novaAutomixMode: Int = 1,
    val message: String? = null,
    val loading: Boolean = false,
)

class AmplifyAppState(private val context: Context) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate + CrashGuard.coroutineHandler)
    private val api = SpotifyApi()
    private var loginPollJob: Job? = null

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

    /**
     * Starts Spotify's real OAuth 2.0 Device Auth flow (no Client ID required).
     * Invokes `onOpenUrl` with `verification_uri_complete` so Phone can open the real
     * accounts.spotify.com "Welcome back" page in Chrome Custom Tabs immediately.
     */
    fun beginSpotifyLogin(onOpenUrl: ((String) -> Unit)? = null) {
        loginPollJob?.cancel()
        loginPollJob = scope.launch {
            _ui.update { it.copy(loginInProgress = true, loginStatus = "Connecting to Spotify…") }
            val result = SpotifyAuth.startDeviceLogin()
            result.onFailure { err ->
                _ui.update {
                    it.copy(
                        loginInProgress = false,
                        loginStatus = err.message ?: "Couldn't reach Spotify. Check your internet.",
                        message = err.message,
                    )
                }
            }.onSuccess { code ->
                _ui.update {
                    it.copy(
                        activeDeviceCode = code,
                        tvPairingCode = code.userCode,
                        loginStatus = "Complete sign-in on Spotify…",
                    )
                }
                val url = code.verificationUriComplete.ifBlank { code.verificationUri }
                onOpenUrl?.invoke(url)

                var intervalMs = (code.intervalSec * 1000L).coerceAtLeast(3000L)
                val deadlineMs = System.currentTimeMillis() + code.expiresInSec * 1000L
                while (System.currentTimeMillis() < deadlineMs) {
                    delay(intervalMs)
                    val poll = SpotifyAuth.pollDeviceToken(appContext, code.deviceCode).getOrNull()
                    when (poll) {
                        is DevicePollResult.Approved -> {
                            _ui.update {
                                it.copy(
                                    signedIn = true,
                                    session = poll.session,
                                    activeDeviceCode = null,
                                    loginInProgress = false,
                                    loginStatus = "",
                                    message = "Signed in to Spotify",
                                )
                            }
                            refreshAll()
                            return@launch
                        }
                        DevicePollResult.SlowDown -> intervalMs += 5000L
                        DevicePollResult.Expired -> {
                            _ui.update { it.copy(loginInProgress = false, loginStatus = "Code expired. Tap to try again.") }
                            return@launch
                        }
                        DevicePollResult.Denied -> {
                            _ui.update { it.copy(loginInProgress = false, loginStatus = "Sign-in canceled.") }
                            return@launch
                        }
                        else -> Unit
                    }
                }
                _ui.update { it.copy(loginInProgress = false, loginStatus = "Sign-in timed out. Tap to retry.") }
            }
        }
    }

    fun cancelSpotifyLogin() {
        loginPollJob?.cancel()
        loginPollJob = null
        _ui.update { it.copy(loginInProgress = false, activeDeviceCode = null, loginStatus = "") }
    }

    fun regeneratePairingCode() {
        beginSpotifyLogin(null)
    }

    fun signInWithToken(token: String) {
        val clean = token.trim()
        if (clean.isBlank()) {
            toast("Please enter a valid Spotify token.")
            return
        }
        loginPollJob?.cancel()
        val session = AuthSession(accessToken = clean, expiresAtMs = System.currentTimeMillis() + 3600_000L)
        SpotifyAuth.saveSession(appContext, session)
        _ui.update {
            it.copy(
                signedIn = true,
                session = session,
                loginInProgress = false,
                activeDeviceCode = null,
                message = "Connected to Spotify",
            )
        }
        refreshAll()
    }

    fun signOut() {
        loginPollJob?.cancel()
        SpotifyAuth.signOut(appContext)
        _ui.update { AmplifyUiState(message = "Signed out.") }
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
            api.fetchPlaylists(token, 16).onSuccess { lists ->
                if (lists.isNotEmpty()) {
                    _ui.update { st ->
                        val liked = SampleCatalog.quickPicks.first()
                        st.copy(
                            quickPicks = (listOf(liked) + lists).take(8),
                            madeForYou = if (lists.size > 4) lists.drop(4).take(8) else lists.take(8),
                        )
                    }
                }
            }
            api.fetchRecentlyPlayed(token, 12).onSuccess { recent ->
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
            val token = validToken() ?: return@launch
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
                    toast("Playing on ${device.name}")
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
            api.setVolume(token, clamped).onFailure { }
        }
    }

    fun startJam() {
        val profile = _ui.value.profile
        if (!_ui.value.signedIn) {
            toast("Sign in with Spotify first to start a Jam.")
            return
        }
        if (!profile.isPremium) {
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
                    _ui.update { it.copy(jam = started.copy(members = listOf(me), busy = false), message = "Jam started! Code ${started.joinCode}") }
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
            toast("Paste a Jam invite link or code.")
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
                    statusMessage = if (isFree) "Joined Jam ($code) in control-only mode" else "Joined Jam ($code)",
                ),
                message = "Joined Jam $code",
            )
        }
    }

    fun leaveJam() {
        _ui.update { it.copy(jam = JamState(), message = "Left Jam") }
    }

    private fun friendlyError(err: Throwable): String {
        val apiErr = err as? SpotifyApiException
        return when (apiErr?.code) {
            401 -> "Session expired. Please sign in again."
            403 -> "Spotify Premium is required for this playback action."
            404 -> "No active Spotify device found. Open Spotify or pick a device under Connect."
            429 -> "Rate limit reached. Try again in a moment."
            else -> err.message?.take(120) ?: "Network error. Check your connection."
        }
    }
}
