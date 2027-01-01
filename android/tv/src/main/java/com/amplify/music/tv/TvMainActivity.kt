package com.amplify.music.tv

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.amplify.shared.AmplifyAppState
import com.amplify.shared.AmplifyLogoMark
import com.amplify.shared.AmplifyPalette
import com.amplify.shared.AmplifyTheme
import com.amplify.shared.AmplifyUiState
import com.amplify.shared.AnimatedWaveformBars
import com.amplify.shared.AppDestination
import com.amplify.shared.CrashGuard
import com.amplify.shared.MediaCard
import com.amplify.shared.QrCodeImage
import java.util.Calendar

class TvMainActivity : ComponentActivity() {
    private lateinit var appState: AmplifyAppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashGuard.install(this)
        appState = AmplifyAppState(this)
        setContent {
            AmplifyTheme {
                TvRoot(appState)
            }
        }
    }
}

@Composable
private fun TvRoot(appState: AmplifyAppState) {
    val ui by appState.ui.collectAsState()
    var showCodeLogin by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF060A11)),
    ) {
        // Subtle radial electric cyan ambient glow matching the TV design reference
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x30148CB8), Color(0x160B3558), Color.Transparent),
                    center = Offset(size.width * 0.42f, -size.height * 0.08f),
                    radius = size.width * 0.56f,
                ),
                center = Offset(size.width * 0.42f, -size.height * 0.08f),
                radius = size.width * 0.56f,
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x1E2563EB), Color.Transparent),
                    center = Offset(size.width * 0.88f, size.height * 0.14f),
                    radius = size.width * 0.40f,
                ),
                center = Offset(size.width * 0.88f, size.height * 0.14f),
                radius = size.width * 0.40f,
            )
        }

        if (showCodeLogin) {
            TvCodeLoginScreen(
                ui = ui,
                appState = appState,
                onDismiss = { showCodeLogin = false },
            )
        } else {
            Row(modifier = Modifier.fillMaxSize()) {
                // Left Vertical Navigation Rail (with NEW custom Amplify prism logo!)
                TvNavigationRail(
                    active = ui.destination,
                    onSelect = appState::navigate,
                )

                // Main Content Canvas
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(start = 28.dp, end = 34.dp, top = 26.dp),
                ) {
                    when (ui.destination) {
                        AppDestination.HOME -> TvHomeScreen(ui, appState) { showCodeLogin = true }
                        AppDestination.SEARCH -> TvSearchScreen(ui, appState)
                        AppDestination.LIBRARY -> TvLibraryScreen(ui, appState)
                        AppDestination.DISCOVER -> TvHomeScreen(ui, appState) { showCodeLogin = true }
                        AppDestination.EQUALIZER -> TvJamAndConnectScreen(ui, appState) { showCodeLogin = true }
                        AppDestination.SETTINGS -> TvSettingsScreen(ui, appState) { showCodeLogin = true }
                    }
                }
            }
        }

        // Subtle toast banner at bottom right
        ui.message?.let { msg ->
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(24.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE6141F2E))
                    .border(1.dp, AmplifyPalette.Cyan.copy(alpha = 0.45f), RoundedCornerShape(14.dp))
                    .clickable { appState.clearMessage() }
                    .padding(horizontal = 18.dp, vertical = 10.dp),
            ) {
                Text(msg, color = AmplifyPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun TvNavigationRail(
    active: AppDestination,
    onSelect: (AppDestination) -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .width(86.dp)
            .fillMaxHeight()
            .background(Color(0xD80A101A))
            .padding(vertical = 22.dp),
    ) {
        // Brand-new custom Amplify geometric "A" prism logo (replaces Spotify 3-arc logo!)
        AmplifyLogoMark(size = 40.dp, showBadgeBackground = false)
        Spacer(Modifier.height(6.dp))
        Text(
            text = "Amplify",
            color = AmplifyPalette.TextPrimary,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
        )

        Spacer(Modifier.height(34.dp))

        TvRailIcon(
            icon = if (active == AppDestination.HOME) Icons.Rounded.Home else Icons.Outlined.Home,
            label = "Home",
            selected = active == AppDestination.HOME,
            onClick = { onSelect(AppDestination.HOME) },
        )
        Spacer(Modifier.height(14.dp))
        TvRailIcon(
            icon = Icons.Outlined.Search,
            label = "Search",
            selected = active == AppDestination.SEARCH,
            onClick = { onSelect(AppDestination.SEARCH) },
        )
        Spacer(Modifier.height(14.dp))
        TvRailIcon(
            icon = Icons.Outlined.LibraryMusic,
            label = "Library",
            selected = active == AppDestination.LIBRARY,
            onClick = { onSelect(AppDestination.LIBRARY) },
        )
        Spacer(Modifier.height(14.dp))
        TvRailIcon(
            icon = Icons.Outlined.AutoAwesome,
            label = "Discover",
            selected = active == AppDestination.DISCOVER,
            onClick = { onSelect(AppDestination.DISCOVER) },
        )
        Spacer(Modifier.height(14.dp))
        TvRailIcon(
            icon = Icons.Outlined.GraphicEq,
            label = "Jam & EQ",
            selected = active == AppDestination.EQUALIZER,
            onClick = { onSelect(AppDestination.EQUALIZER) },
        )

        Spacer(Modifier.weight(1f))

        TvRailIcon(
            icon = Icons.Outlined.Settings,
            label = "Settings",
            selected = active == AppDestination.SETTINGS,
            onClick = { onSelect(AppDestination.SETTINGS) },
        )
    }
}

@Composable
private fun TvRailIcon(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.15f else 1f, label = "railScale")

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
    ) {
        if (selected) {
            // Glowing cyan active indicator bar on the left edge (matches reference image)
            Box(
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .width(4.dp)
                    .height(28.dp)
                    .clip(RoundedCornerShape(topEnd = 4.dp, bottomEnd = 4.dp))
                    .background(AmplifyPalette.ElectricBlue),
            )
        }
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(42.dp)
                .scale(scale)
                .clip(RoundedCornerShape(12.dp))
                .background(
                    when {
                        focused -> AmplifyPalette.ElectricBlue.copy(alpha = 0.22f)
                        else -> Color.Transparent
                    }
                )
                .border(
                    width = if (focused) 1.5.dp else 0.dp,
                    color = if (focused) AmplifyPalette.Cyan else Color.Transparent,
                    shape = RoundedCornerShape(12.dp),
                ),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = when {
                    selected || focused -> AmplifyPalette.CyanBright
                    else -> Color(0xFF94A3B8)
                },
                modifier = Modifier.size(25.dp),
            )
        }
    }
}

@Composable
private fun TvHomeScreen(
    ui: AmplifyUiState,
    appState: AmplifyAppState,
    onOpenLogin: () -> Unit,
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        verticalArrangement = Arrangement.spacedBy(22.dp),
        contentPadding = PaddingValues(bottom = 28.dp),
        modifier = Modifier.fillMaxSize(),
    ) {
        // Header Row: "Good evening" on left + floating Now Playing pill on right
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = greeting,
                    color = AmplifyPalette.TextPrimary,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                )
                if (!ui.signedIn) {
                    var btnFocused by remember { mutableStateOf(false) }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .padding(end = 12.dp)
                            .clip(RoundedCornerShape(22.dp))
                            .background(Color(0xCC162233))
                            .border(
                                if (btnFocused) 2.dp else 1.dp,
                                if (btnFocused) AmplifyPalette.CyanBright else AmplifyPalette.GlassStroke,
                                RoundedCornerShape(22.dp),
                            )
                            .onFocusChanged { btnFocused = it.isFocused }
                            .focusable()
                            .clickable(onClick = onOpenLogin)
                            .padding(horizontal = 14.dp, vertical = 9.dp),
                    ) {
                        Icon(Icons.Rounded.QrCode2, contentDescription = null, tint = AmplifyPalette.Cyan, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(7.dp))
                        Text("Sign in", color = AmplifyPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    }
                }
                TvNowPlayingPill(ui = ui, onTogglePlay = appState::togglePlayPause)
            }
        }

        // Quick-pick row: 4 horizontal rounded pill cards (Liked Songs, Release Radar, Daily Mix 1, Late Night Drive)
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                ui.quickPicks.take(4).forEach { card ->
                    TvQuickPickPill(
                        card = card,
                        modifier = Modifier.weight(1f),
                        onClick = { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) },
                    )
                }
            }
        }

        // "Jump back in" row with large square cards & glowing cyan focus border
        item {
            Text(
                text = "Jump back in",
                color = AmplifyPalette.TextPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                items(ui.jumpBackIn, key = { it.id }) { card ->
                    TvAlbumCard(
                        card = card,
                        onClick = { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) },
                    )
                }
            }
        }

        // "Made for you" row peeking below
        item {
            Text(
                text = "Made for you",
                color = AmplifyPalette.TextPrimary,
                fontSize = 21.sp,
                fontWeight = FontWeight.Bold,
            )
        }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
                items(ui.madeForYou, key = { it.id }) { card ->
                    TvAlbumCard(
                        card = card,
                        onClick = { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) },
                    )
                }
            }
        }
    }
}

@Composable
private fun TvNowPlayingPill(
    ui: AmplifyUiState,
    onTogglePlay: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .clip(RoundedCornerShape(28.dp))
            .background(Color(0xD916202E))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) AmplifyPalette.CyanBright else Color(0x2EFFFFFF),
                shape = RoundedCornerShape(28.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onTogglePlay)
            .padding(start = 8.dp, end = 16.dp, top = 7.dp, bottom = 7.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(40.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(listOf(Color(0xFF7C3AED), Color(0xFF2563EB)))),
        ) {
            if (!ui.playback.albumArtUrl.isNullOrBlank()) {
                AsyncImage(model = ui.playback.albumArtUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                AmplifyLogoMark(size = 24.dp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.width(142.dp)) {
            Text(
                text = ui.playback.trackTitle,
                color = AmplifyPalette.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = ui.playback.artistName,
                color = AmplifyPalette.TextMuted,
                fontSize = 11.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Spacer(Modifier.width(12.dp))
        AnimatedWaveformBars(
            isPlaying = ui.playback.isPlaying,
            color = AmplifyPalette.Cyan,
            modifier = Modifier.width(24.dp).height(18.dp),
        )
        Spacer(Modifier.width(12.dp))
        Icon(
            imageVector = if (ui.playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            contentDescription = "Play or Pause",
            tint = AmplifyPalette.TextPrimary,
            modifier = Modifier.size(22.dp),
        )
    }
}

@Composable
private fun TvQuickPickPill(
    card: MediaCard,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.04f else 1f, label = "pillScale")

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(62.dp)
            .scale(scale)
            .clip(RoundedCornerShape(14.dp))
            .background(if (focused) Color(0xE61C293B) else Color(0xCC131C28))
            .border(
                width = if (focused) 2.dp else 1.dp,
                color = if (focused) AmplifyPalette.CyanBright else Color(0x22FFFFFF),
                shape = RoundedCornerShape(14.dp),
            )
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick)
            .padding(horizontal = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(44.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(
                    if (card.isLikedCard) AmplifyPalette.LikedGradient
                    else Brush.linearGradient(listOf(Color(card.accentHex), Color(0xFF0F172A)))
                ),
        ) {
            if (!card.imageUrl.isNullOrBlank()) {
                AsyncImage(model = card.imageUrl, contentDescription = card.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else if (card.isLikedCard) {
                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            } else {
                AmplifyLogoMark(size = 24.dp)
            }
        }
        Spacer(Modifier.width(12.dp))
        Text(
            text = card.title,
            color = AmplifyPalette.TextPrimary,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TvAlbumCard(
    card: MediaCard,
    onClick: () -> Unit,
) {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(if (focused) 1.05f else 1f, label = "cardScale")

    Column(
        modifier = Modifier
            .width(172.dp)
            .scale(scale)
            .onFocusChanged { focused = it.isFocused }
            .focusable()
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .then(
                    if (focused) Modifier.shadow(
                        elevation = 18.dp,
                        shape = RoundedCornerShape(16.dp),
                        ambientColor = AmplifyPalette.Cyan,
                        spotColor = AmplifyPalette.ElectricBlue,
                    ) else Modifier
                )
                .clip(RoundedCornerShape(16.dp))
                .background(
                    Brush.linearGradient(
                        listOf(Color(card.accentHex).copy(alpha = 0.85f), Color(0xFF0E1624))
                    )
                )
                .border(
                    width = if (focused) 3.dp else 1.dp,
                    color = if (focused) AmplifyPalette.CyanBright else Color(0x1EFFFFFF),
                    shape = RoundedCornerShape(16.dp),
                ),
        ) {
            if (!card.imageUrl.isNullOrBlank()) {
                AsyncImage(model = card.imageUrl, contentDescription = card.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                AmplifyLogoMark(size = 56.dp)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = card.title,
            color = if (focused) Color.White else AmplifyPalette.TextPrimary,
            fontSize = 15.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            text = card.subtitle,
            color = AmplifyPalette.TextMuted,
            fontSize = 12.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun TvCodeLoginScreen(
    ui: AmplifyUiState,
    appState: AmplifyAppState,
    onDismiss: () -> Unit,
) {
    var tokenInput by remember { mutableStateOf("") }
    val pairUrl = "https://accounts.spotify.com/activate?code=${ui.tvPairingCode}"

    Box(contentAlignment = Alignment.Center, modifier = Modifier.fillMaxSize().padding(48.dp)) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(42.dp),
            modifier = Modifier
                .clip(RoundedCornerShape(26.dp))
                .background(Color(0xE80F1726))
                .border(1.5.dp, AmplifyPalette.Cyan.copy(alpha = 0.45f), RoundedCornerShape(26.dp))
                .padding(36.dp),
        ) {
            // Left: QR code
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(Color.White)
                    .padding(14.dp),
            ) {
                QrCodeImage(content = pairUrl, sizeDp = 190.dp)
            }

            // Right: Pairing code + instructions
            Column(modifier = Modifier.width(380.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    AmplifyLogoMark(size = 36.dp)
                    Spacer(Modifier.width(10.dp))
                    Text("Link Amplify TV", color = AmplifyPalette.TextPrimary, fontSize = 26.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    "Scan the QR code with your phone or enter this pairing code in Amplify Mobile to sign in without typing your password:",
                    color = AmplifyPalette.TextMuted,
                    fontSize = 14.sp,
                )
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xFF07111F))
                        .border(1.5.dp, AmplifyPalette.ElectricBlue.copy(alpha = 0.6f), RoundedCornerShape(14.dp))
                        .padding(vertical = 14.dp),
                ) {
                    Text(
                        text = ui.tvPairingCode.chunked(3).joinToString("  –  "),
                        color = AmplifyPalette.CyanBright,
                        fontSize = 32.sp,
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 4.sp,
                    )
                }
                OutlinedTextField(
                    value = tokenInput,
                    onValueChange = { tokenInput = it },
                    label = { Text("Or paste Spotify access token") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Button(
                        onClick = {
                            if (tokenInput.isNotBlank()) {
                                appState.signInWithToken(tokenInput)
                                onDismiss()
                            } else {
                                appState.regeneratePairingCode()
                            }
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmplifyPalette.ElectricBlue),
                    ) {
                        Text(if (tokenInput.isNotBlank()) "Connect" else "New Code", color = Color(0xFF041320), fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(onClick = onDismiss) {
                        Text("Back to TV", color = AmplifyPalette.TextPrimary)
                    }
                }
            }
        }
    }
}

@Composable
private fun TvSearchScreen(ui: AmplifyUiState, appState: AmplifyAppState) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
        Text("Search", color = AmplifyPalette.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        OutlinedTextField(
            value = ui.searchQuery,
            onValueChange = appState::search,
            placeholder = { Text("Search songs, artists, playlists…") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(0.75f),
        )
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ui.searchResults, key = { it.id }) { t ->
                var focused by remember { mutableStateOf(false) }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth(0.8f)
                        .clip(RoundedCornerShape(12.dp))
                        .background(if (focused) AmplifyPalette.CardSurfaceHover else AmplifyPalette.CardSurface)
                        .border(if (focused) 2.dp else 1.dp, if (focused) AmplifyPalette.CyanBright else Color.Transparent, RoundedCornerShape(12.dp))
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable { appState.playItem(t.uri, t.title, t.artist, t.imageUrl) }
                        .padding(12.dp),
                ) {
                    Text(t.title, color = AmplifyPalette.TextPrimary, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    Text(t.artist, color = AmplifyPalette.TextMuted, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun TvLibraryScreen(ui: AmplifyUiState, appState: AmplifyAppState) {
    Column(verticalArrangement = Arrangement.spacedBy(18.dp), modifier = Modifier.fillMaxSize()) {
        Text("Your Library", color = AmplifyPalette.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            items(ui.quickPicks + ui.madeForYou, key = { "tvlib_${it.id}" }) { card ->
                TvAlbumCard(card) { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) }
            }
        }
    }
}

@Composable
private fun TvJamAndConnectScreen(ui: AmplifyUiState, appState: AmplifyAppState, onOpenLogin: () -> Unit) {
    val styles = listOf("Off", "Filter Sweep", "Bass Handoff", "Vocal Safe", "Echo Out")
    Column(verticalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.fillMaxSize()) {
        Text("Jam, Connect & Automix", color = AmplifyPalette.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(20.dp), modifier = Modifier.fillMaxWidth()) {
            // Jam Box
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(AmplifyPalette.CardSurface)
                    .border(1.dp, AmplifyPalette.Cyan.copy(alpha = 0.3f), RoundedCornerShape(18.dp))
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Group, contentDescription = null, tint = AmplifyPalette.Cyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Amplify Jam", color = AmplifyPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    if (ui.profile.isPremium) "Host a live Spotify Jam right from your TV."
                    else "Hosting a Spotify Jam requires Premium. Free accounts can join via link in control-only mode.",
                    color = AmplifyPalette.TextMuted,
                    fontSize = 13.sp,
                )
                Button(
                    onClick = { if (!ui.signedIn) onOpenLogin() else appState.startJam() },
                    colors = ButtonDefaults.buttonColors(containerColor = AmplifyPalette.ElectricBlue),
                ) {
                    Text(if (ui.jam.active) "Jam Active: ${ui.jam.joinCode}" else "Start TV Jam", color = Color(0xFF041320), fontWeight = FontWeight.Bold)
                }
            }

            // Connect Devices Box
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(18.dp))
                    .background(AmplifyPalette.CardSurface)
                    .border(1.dp, AmplifyPalette.GlassStroke, RoundedCornerShape(18.dp))
                    .padding(20.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Cast, contentDescription = null, tint = AmplifyPalette.ElectricBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Connect Devices", color = AmplifyPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
                }
                if (ui.devices.isEmpty()) {
                    Text("Open Amplify Desktop or Spotify on your phone to cast here.", color = AmplifyPalette.TextMuted, fontSize = 13.sp)
                } else {
                    ui.devices.forEach { d ->
                        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.clickable { appState.transferToDevice(d) }.padding(vertical = 4.dp)) {
                            Icon(Icons.Rounded.Speaker, contentDescription = null, tint = if (d.isActive) AmplifyPalette.Cyan else AmplifyPalette.TextMuted)
                            Spacer(Modifier.width(8.dp))
                            Text(d.name, color = AmplifyPalette.TextPrimary)
                        }
                    }
                }
                OutlinedButton(onClick = appState::refreshDevices) {
                    Text("Refresh Devices", color = AmplifyPalette.Cyan)
                }
            }
        }

        // Nova Automix modes
        Text("Nova Automix", color = AmplifyPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            styles.forEachIndexed { idx, label ->
                val selected = ui.novaAutomixMode == idx
                var focused by remember { mutableStateOf(false) }
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(22.dp))
                        .background(if (selected) AmplifyPalette.ElectricBlue else AmplifyPalette.PillSurface)
                        .border(if (focused) 2.dp else 1.dp, if (focused) AmplifyPalette.CyanBright else Color.Transparent, RoundedCornerShape(22.dp))
                        .onFocusChanged { focused = it.isFocused }
                        .focusable()
                        .clickable { appState.setNovaAutomix(idx) }
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(label, color = if (selected) Color(0xFF041320) else AmplifyPalette.TextPrimary, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
private fun TvSettingsScreen(ui: AmplifyUiState, appState: AmplifyAppState, onOpenLogin: () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp), modifier = Modifier.fillMaxSize()) {
        Text("Settings", color = AmplifyPalette.TextPrimary, fontSize = 30.sp, fontWeight = FontWeight.Bold)
        Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
            Button(
                onClick = if (ui.signedIn) appState::signOut else onOpenLogin,
                colors = ButtonDefaults.buttonColors(containerColor = AmplifyPalette.ElectricBlue),
            ) {
                Text(if (ui.signedIn) "Sign Out (${ui.profile.displayName})" else "Link TV with Code / QR", color = Color(0xFF041320), fontWeight = FontWeight.Bold)
            }
        }
        Text("Amplify TV v0.10.6 · Universal 32-bit (armeabi-v7a) & 64-bit (arm64-v8a)", color = AmplifyPalette.TextMuted, fontSize = 14.sp)
        Text("Update Source: github.com/akshit552/Amplify/releases", color = AmplifyPalette.Cyan, fontSize = 13.sp)
    }
}
