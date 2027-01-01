package com.amplify.shared

import androidx.compose.runtime.Immutable

@Immutable
data class AuthSession(
    val accessToken: String,
    val refreshToken: String = "",
    val expiresAtMs: Long = 0L,
    val clientId: String = "",
) {
    val isExpired: Boolean
        get() = expiresAtMs > 0L && System.currentTimeMillis() >= expiresAtMs - 60_000L
}

@Immutable
data class UserProfile(
    val id: String = "",
    val displayName: String = "Listener",
    val email: String = "",
    val product: String = "free",
    val imageUrl: String? = null,
) {
    val isPremium: Boolean
        get() = product.equals("premium", ignoreCase = true)
}

@Immutable
data class MediaCard(
    val id: String,
    val uri: String,
    val title: String,
    val subtitle: String,
    val imageUrl: String? = null,
    val accentHex: Long = 0xFF18B8FF,
    val isLikedCard: Boolean = false,
)

@Immutable
data class TrackItem(
    val id: String,
    val uri: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val durationMs: Long = 0L,
    val imageUrl: String? = null,
)

@Immutable
data class ConnectDevice(
    val id: String,
    val name: String,
    val type: String,
    val isActive: Boolean,
    val isRestricted: Boolean,
    val volumePercent: Int,
)

@Immutable
data class PlaybackState(
    val isPlaying: Boolean = false,
    val trackTitle: String = "Midnight Horizon",
    val artistName: String = "Synthwave Collective",
    val albumArtUrl: String? = null,
    val trackUri: String = "",
    val progressMs: Long = 0L,
    val durationMs: Long = 220_000L,
    val volumePercent: Int = 75,
    val shuffleState: Boolean = false,
    val repeatState: String = "off",
    val deviceName: String = "This Device",
    val deviceId: String = "",
)

@Immutable
data class JamMember(
    val id: String,
    val displayName: String,
    val isHost: Boolean = false,
    val canControl: Boolean = true,
)

@Immutable
data class JamState(
    val active: Boolean = false,
    val sessionId: String = "",
    val joinCode: String = "",
    val inviteUrl: String = "",
    val isHost: Boolean = false,
    val mode: String = "LISTEN_ALONG",
    val members: List<JamMember> = emptyList(),
    val statusMessage: String = "",
    val requiresPremiumNotice: Boolean = false,
    val busy: Boolean = false,
)

enum class AppDestination(val label: String) {
    HOME("Home"),
    SEARCH("Search"),
    LIBRARY("Library"),
    DISCOVER("Discover"),
    EQUALIZER("Automix & Jam"),
    SETTINGS("Settings"),
}

object SampleCatalog {
    val quickPicks = listOf(
        MediaCard("liked", "spotify:collection:tracks", "Liked Songs", "Your favorites", isLikedCard = true, accentHex = 0xFF6D28D9),
        MediaCard("rr", "spotify:playlist:37i9dQZEVX", "Release Radar", "Fresh picks every Friday", accentHex = 0xFF2563EB),
        MediaCard("dm1", "spotify:playlist:37i9dQZF1E", "Daily Mix 1", "Made for your mood", accentHex = 0xFF0EA5E9),
        MediaCard("lnd", "spotify:playlist:37i9dQZF1DX6", "Late Night Drive", "Atmospheric synth & bass", accentHex = 0xFF0891B2),
    )

    val jumpBackIn = listOf(
        MediaCard("np", "spotify:album:demo1", "Neon Pulse", "Synth & Chill", accentHex = 0xFF2563EB),
        MediaCard("ae", "spotify:album:demo2", "Alpine Echoes", "Ambient Focus", accentHex = 0xFF22D3EE),
        MediaCard("dh", "spotify:album:demo3", "Digital Horizons", "Electronic Mix", accentHex = 0xFF4F46E5),
        MediaCard("gh", "spotify:album:demo4", "Golden Hour", "Indie & Soul", accentHex = 0xFFF59E0B),
        MediaCard("ac", "spotify:album:demo5", "Abyssal Calm", "Deep Focus", accentHex = 0xFF0E7490),
    )

    val madeForYou = listOf(
        MediaCard("mfy1", "spotify:playlist:demo6", "Midnight Circuit", "Amplify Mix", accentHex = 0xFF06B6D4),
        MediaCard("mfy2", "spotify:playlist:demo7", "Nova Automix Radio", "Seamless transitions", accentHex = 0xFF3B82F6),
        MediaCard("mfy3", "spotify:playlist:demo8", "Quiet Frequencies", "Focus & Study", accentHex = 0xFF6366F1),
        MediaCard("mfy4", "spotify:playlist:demo9", "Horizon Beats", "Workout Energy", accentHex = 0xFF14B8A6),
        MediaCard("mfy5", "spotify:playlist:demo10", "Velvet Dusk", "Lo-Fi Chill", accentHex = 0xFF8B5CF6),
    )
}
