package com.amplify.music

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.browser.customtabs.CustomTabColorSchemeParams
import androidx.browser.customtabs.CustomTabsIntent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Logout
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Snackbar
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.amplify.shared.AmplifyAppState
import com.amplify.shared.AmplifyLogoMark
import com.amplify.shared.AmplifyTheme
import com.amplify.shared.AmplifyUiState
import com.amplify.shared.AppDestination
import com.amplify.shared.CrashGuard
import com.amplify.shared.MediaCard

// Authentic Spotify Android dark palette (with Amplify electric blue accent)
private object SpotColors {
    val Bg = Color(0xFF121212)
    val Tile = Color(0xFF282828)
    val MiniBg = Color(0xFF242424)
    val SheetBg = Color(0xFF1E1E1E)
    val ChipInactive = Color(0xFF2A2A2A)
    val Accent = Color(0xFF1DB9FF)
    val Text = Color(0xFFFFFFFF)
    val Subtext = Color(0xFFB3B3B3)
    val Faint = Color(0xFF727272)
    val LikedGrad = Brush.linearGradient(listOf(Color(0xFF450AF5), Color(0xFFC4EFD9)))
}

class MainActivity : ComponentActivity() {
    private lateinit var appState: AmplifyAppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashGuard.install(this)
        appState = AmplifyAppState(this)
        setContent {
            AmplifyTheme {
                SpotifyStyleMobileRoot(appState)
            }
        }
    }
}

private fun openSpotifyCustomTab(context: Context, url: String) {
    runCatching {
        val colors = CustomTabColorSchemeParams.Builder()
            .setToolbarColor(0xFF121212.toInt())
            .build()
        val intent = CustomTabsIntent.Builder()
            .setDefaultColorSchemeParams(colors)
            .setShowTitle(true)
            .build()
        intent.launchUrl(context, Uri.parse(url))
    }.onFailure {
        runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url))) }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SpotifyStyleMobileRoot(appState: AmplifyAppState) {
    val ui by appState.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var showNowPlaying by remember { mutableStateOf(false) }
    var showConnectSheet by remember { mutableStateOf(false) }
    var browseAsGuest by remember { mutableStateOf(false) }

    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            appState.clearMessage()
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(SpotColors.Bg)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        // First screen matches real Spotify Android: clean login screen before Home
        if (!ui.signedIn && !browseAsGuest) {
            SpotifyWelcomeLoginScreen(
                ui = ui,
                appState = appState,
                onSkipForNow = { browseAsGuest = true },
            )
        } else {
            Box(modifier = Modifier.fillMaxSize()) {
                Column(modifier = Modifier.fillMaxSize()) {
                    Box(modifier = Modifier.weight(1f)) {
                        when (ui.destination) {
                            AppDestination.HOME -> SpotifyHomeScreen(
                                ui = ui,
                                appState = appState,
                                onAvatarClick = { appState.navigate(AppDestination.SETTINGS) },
                                onSignInClick = { browseAsGuest = false },
                            )
                            AppDestination.SEARCH -> SpotifySearchScreen(ui, appState)
                            AppDestination.LIBRARY -> SpotifyLibraryScreen(
                                ui = ui,
                                appState = appState,
                                onAvatarClick = { appState.navigate(AppDestination.SETTINGS) },
                            )
                            AppDestination.DISCOVER, AppDestination.EQUALIZER -> SpotifyJamScreen(
                                ui = ui,
                                appState = appState,
                                onOpenConnect = { showConnectSheet = true },
                                onSignInClick = { browseAsGuest = false },
                            )
                            AppDestination.SETTINGS -> SpotifySettingsScreen(
                                ui = ui,
                                appState = appState,
                                onSignInClick = { browseAsGuest = false },
                            )
                        }
                    }

                    // Bottom Mini Player + Nav stacked cleanly (exact Spotify Android layout)
                    SpotifyMiniPlayer(
                        ui = ui,
                        onOpenFull = { showNowPlaying = true },
                        onOpenConnect = { showConnectSheet = true },
                        onTogglePlay = appState::togglePlayPause,
                    )
                    SpotifyBottomNav(
                        active = ui.destination,
                        onSelect = appState::navigate,
                    )
                }
            }
        }

        if (showNowPlaying) {
            ModalBottomSheet(
                onDismissRequest = { showNowPlaying = false },
                containerColor = SpotColors.Bg,
                dragHandle = null,
            ) {
                SpotifyNowPlayingSheet(
                    ui = ui,
                    appState = appState,
                    onClose = { showNowPlaying = false },
                    onOpenConnect = { showConnectSheet = true },
                )
            }
        }

        if (showConnectSheet) {
            ModalBottomSheet(
                onDismissRequest = { showConnectSheet = false },
                containerColor = SpotColors.SheetBg,
            ) {
                SpotifyConnectSheet(ui = ui, appState = appState)
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = if (ui.signedIn || browseAsGuest) 130.dp else 20.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = Color(0xFF333333),
                contentColor = Color.White,
            )
        }
    }
}

/**
 * Clean Spotify-style entry screen. Tapping "Log in" launches Spotify's real
 * `accounts.spotify.com` "Welcome back" page in Chrome Custom Tabs (Email, Phone,
 * Google, Facebook, Apple, Sign up + reCAPTCHA) with zero Client ID needed.
 */
@Composable
private fun SpotifyWelcomeLoginScreen(
    ui: AmplifyUiState,
    appState: AmplifyAppState,
    onSkipForNow: () -> Unit,
) {
    val context = LocalContext.current

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.SpaceBetween,
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(listOf(Color(0xFF212121), SpotColors.Bg, SpotColors.Bg))
            )
            .padding(horizontal = 28.dp, vertical = 32.dp),
    ) {
        Spacer(Modifier.height(48.dp))

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            AmplifyLogoMark(size = 64.dp)
            Spacer(Modifier.height(26.dp))
            Text(
                text = "Millions of songs.\nFree on Amplify.",
                color = SpotColors.Text,
                fontSize = 31.sp,
                lineHeight = 36.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
            )
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            if (ui.loginInProgress) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .background(Color(0xFF1F1F1F))
                        .padding(18.dp),
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                        CircularProgressIndicator(color = SpotColors.Accent, modifier = Modifier.size(28.dp), strokeWidth = 3.dp)
                        Spacer(Modifier.height(12.dp))
                        Text(ui.loginStatus.ifBlank { "Finish signing in on Spotify…" }, color = SpotColors.Text, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
                        ui.activeDeviceCode?.let { dc ->
                            Spacer(Modifier.height(8.dp))
                            Text("Pairing code: ${dc.userCode}", color = SpotColors.Accent, fontSize = 20.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp)
                            Spacer(Modifier.height(8.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                OutlinedButton(onClick = { openSpotifyCustomTab(context, dc.verificationUriComplete.ifBlank { dc.verificationUri }) }) {
                                    Text("Reopen Spotify", color = Color.White)
                                }
                                TextButton(onClick = {
                                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                    cm.setPrimaryClip(ClipData.newPlainText("Amplify Code", dc.userCode))
                                    appState.toast("Code copied")
                                }) {
                                    Icon(Icons.Rounded.ContentCopy, contentDescription = null, tint = SpotColors.Subtext, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(4.dp))
                                    Text("Copy", color = SpotColors.Subtext)
                                }
                            }
                        }
                        TextButton(onClick = appState::cancelSpotifyLogin) {
                            Text("Cancel", color = SpotColors.Subtext)
                        }
                    }
                }
            } else {
                Button(
                    onClick = {
                        appState.beginSpotifyLogin { url ->
                            openSpotifyCustomTab(context, url)
                        }
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SpotColors.Accent),
                    shape = RoundedCornerShape(30.dp),
                    modifier = Modifier.fillMaxWidth().height(52.dp),
                ) {
                    Text("Log in with Spotify", color = Color.Black, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                }

                if (ui.loginStatus.isNotBlank()) {
                    Text(ui.loginStatus, color = Color(0xFFFF6B9E), fontSize = 13.sp, textAlign = TextAlign.Center)
                }

                TextButton(onClick = onSkipForNow) {
                    Text("Explore without signing in", color = SpotColors.Subtext, fontSize = 14.sp, fontWeight = FontWeight.Medium)
                }
            }

            Text(
                "Opens official accounts.spotify.com sign-in (Email, Phone, Google, Facebook, Apple).",
                color = SpotColors.Faint,
                fontSize = 11.sp,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun SpotifyHomeScreen(
    ui: AmplifyUiState,
    appState: AmplifyAppState,
    onAvatarClick: () -> Unit,
    onSignInClick: () -> Unit,
) {
    var selectedChip by remember { mutableStateOf("All") }
    val chips = listOf("All", "Music", "Podcasts")

    LazyColumn(
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
        modifier = Modifier.fillMaxSize().background(SpotColors.Bg),
    ) {
        // Authentic Spotify Android top bar: Avatar circle + pill chips
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 14.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(34.dp)
                        .clip(CircleShape)
                        .background(if (ui.signedIn) SpotColors.Accent else Color(0xFF535353))
                        .clickable(onClick = onAvatarClick),
                ) {
                    Text(
                        text = if (ui.signedIn) ui.profile.displayName.take(1).uppercase() else "A",
                        color = Color.Black,
                        fontWeight = FontWeight.Bold,
                        fontSize = 15.sp,
                    )
                }
                chips.forEach { label ->
                    val active = selectedChip == label
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(20.dp))
                            .background(if (active) SpotColors.Accent else SpotColors.ChipInactive)
                            .clickable { selectedChip = label }
                            .padding(horizontal = 15.dp, vertical = 7.dp),
                    ) {
                        Text(label, color = if (active) Color.Black else Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium)
                    }
                }
                Spacer(Modifier.weight(1f))
                if (!ui.signedIn) {
                    Text(
                        "Log in",
                        color = SpotColors.Accent,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.clickable(onClick = onSignInClick).padding(horizontal = 4.dp),
                    )
                }
            }
        }

        // Exact Spotify Android 2-column horizontal mini tiles (56dp height, 4dp radius)
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.padding(horizontal = 16.dp),
            ) {
                ui.quickPicks.take(8).chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { card ->
                            SpotifyQuickTile(
                                card = card,
                                modifier = Modifier.weight(1f),
                                onClick = { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) },
                            )
                        }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
        }

        // Shelves
        item {
            Text(
                "Jump back in",
                color = SpotColors.Text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(ui.jumpBackIn, key = { it.id }) { card ->
                    SpotifyShelfCard(card) { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) }
                }
            }
        }

        item {
            Text(
                "Made for ${if (ui.signedIn) ui.profile.displayName else "you"}",
                color = SpotColors.Text,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
        }
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                items(ui.madeForYou, key = { it.id }) { card ->
                    SpotifyShelfCard(card) { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) }
                }
            }
        }
    }
}

@Composable
private fun SpotifyQuickTile(card: MediaCard, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(56.dp)
            .clip(RoundedCornerShape(4.dp))
            .background(SpotColors.Tile)
            .clickable(onClick = onClick)
            .padding(end = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(56.dp)
                .background(if (card.isLikedCard) SpotColors.LikedGrad else Brush.linearGradient(listOf(Color(card.accentHex), Color(0xFF1F1F1F)))),
        ) {
            if (!card.imageUrl.isNullOrBlank()) {
                AsyncImage(model = card.imageUrl, contentDescription = card.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else if (card.isLikedCard) {
                Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(22.dp))
            } else {
                Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.7f), modifier = Modifier.size(22.dp))
            }
        }
        Spacer(Modifier.width(9.dp))
        Text(card.title, color = SpotColors.Text, fontSize = 12.5.sp, fontWeight = FontWeight.Bold, maxLines = 2, lineHeight = 15.sp, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SpotifyShelfCard(card: MediaCard, onClick: () -> Unit) {
    Column(modifier = Modifier.width(148.dp).clickable(onClick = onClick)) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .background(Color(0xFF282828)),
        ) {
            if (!card.imageUrl.isNullOrBlank()) {
                AsyncImage(model = card.imageUrl, contentDescription = card.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                AmplifyLogoMark(size = 44.dp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(card.title, color = SpotColors.Text, fontSize = 13.5.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(card.subtitle, color = SpotColors.Subtext, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SpotifySearchScreen(ui: AmplifyUiState, appState: AmplifyAppState) {
    val categories = remember {
        listOf(
            "Music" to Color(0xFFDC148C),
            "Podcasts" to Color(0xFF006450),
            "Made For You" to Color(0xFF1E3264),
            "New Releases" to Color(0xFFE8115B),
            "Hip-Hop" to Color(0xFFBA5D07),
            "Pop" to Color(0xFF148A08),
            "Electronic" to Color(0xFF0D73EC),
            "Chill" to Color(0xFF503750),
            "Workout" to Color(0xFF777777),
            "Focus" to Color(0xFF477D95),
        )
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize().background(SpotColors.Bg),
    ) {
        item {
            Text("Search", color = SpotColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        item {
            // Iconic solid white rounded search bar from Spotify Android
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .clip(RoundedCornerShape(6.dp))
                    .background(Color.White)
                    .padding(horizontal = 12.dp),
            ) {
                Icon(Icons.Rounded.Search, contentDescription = null, tint = Color.Black, modifier = Modifier.size(22.dp))
                Spacer(Modifier.width(10.dp))
                Box(modifier = Modifier.weight(1f)) {
                    if (ui.searchQuery.isEmpty()) {
                        Text("What do you want to listen to?", color = Color(0xFF535353), fontSize = 15.sp, fontWeight = FontWeight.Medium)
                    }
                    BasicTextField(
                        value = ui.searchQuery,
                        onValueChange = appState::search,
                        singleLine = true,
                        textStyle = TextStyle(color = Color.Black, fontSize = 15.sp, fontWeight = FontWeight.Medium),
                        cursorBrush = SolidColor(Color.Black),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        if (ui.searchQuery.trim().length < 2) {
            item {
                Text("Browse all", color = SpotColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Bold)
            }
            items(categories.chunked(2)) { pair ->
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                    pair.forEach { (title, color) ->
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .height(92.dp)
                                .clip(RoundedCornerShape(6.dp))
                                .background(color)
                                .clickable { appState.search(title) }
                                .padding(12.dp),
                        ) {
                            Text(title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(ui.searchResults, key = { it.id }) { t ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { appState.playItem(t.uri, t.title, t.artist, t.imageUrl) }
                        .padding(vertical = 6.dp),
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.size(48.dp).background(SpotColors.Tile),
                    ) {
                        if (!t.imageUrl.isNullOrBlank()) {
                            AsyncImage(model = t.imageUrl, contentDescription = t.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = SpotColors.Subtext)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.title, color = SpotColors.Text, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Song • ${t.artist}", color = SpotColors.Subtext, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Rounded.MoreVert, contentDescription = null, tint = SpotColors.Subtext)
                }
            }
        }
    }
}

@Composable
private fun SpotifyLibraryScreen(
    ui: AmplifyUiState,
    appState: AmplifyAppState,
    onAvatarClick: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().background(SpotColors.Bg),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.size(34.dp).clip(CircleShape).background(SpotColors.Accent).clickable(onClick = onAvatarClick),
                ) {
                    Text(if (ui.signedIn) ui.profile.displayName.take(1).uppercase() else "A", color = Color.Black, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.width(12.dp))
                Text("Your Library", color = SpotColors.Text, fontSize = 23.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                IconButton(onClick = { appState.navigate(AppDestination.SEARCH) }) {
                    Icon(Icons.Rounded.Search, contentDescription = "Search", tint = Color.White)
                }
                IconButton(onClick = appState::refreshAll) {
                    Icon(Icons.Rounded.Add, contentDescription = "Refresh", tint = Color.White)
                }
            }
        }
        item {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Playlists", "Artists", "Albums").forEach { chip ->
                    Box(
                        modifier = Modifier.clip(RoundedCornerShape(20.dp)).background(SpotColors.ChipInactive).padding(horizontal = 14.dp, vertical = 7.dp),
                    ) {
                        Text(chip, color = Color.White, fontSize = 13.sp)
                    }
                }
            }
        }
        items((ui.quickPicks + ui.madeForYou).distinctBy { it.id }, key = { "lib_${it.id}" }) { card ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clickable { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) }.padding(vertical = 4.dp),
            ) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .size(64.dp)
                        .background(if (card.isLikedCard) SpotColors.LikedGrad else Brush.linearGradient(listOf(Color(card.accentHex), SpotColors.Tile))),
                ) {
                    if (!card.imageUrl.isNullOrBlank()) {
                        AsyncImage(model = card.imageUrl, contentDescription = card.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                    } else if (card.isLikedCard) {
                        Icon(Icons.Rounded.Favorite, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp))
                    } else {
                        Icon(Icons.Rounded.MusicNote, contentDescription = null, tint = Color.White.copy(alpha = 0.7f))
                    }
                }
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(card.title, color = SpotColors.Text, fontSize = 16.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(if (card.isLikedCard) "Playlist • Liked Songs" else "Playlist • ${card.subtitle}", color = SpotColors.Subtext, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

@Composable
private fun SpotifyJamScreen(
    ui: AmplifyUiState,
    appState: AmplifyAppState,
    onOpenConnect: () -> Unit,
    onSignInClick: () -> Unit,
) {
    var joinInput by remember { mutableStateOf("") }
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize().background(SpotColors.Bg),
    ) {
        item { Text("Jam & Connect", color = SpotColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SpotColors.Tile).padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Group, contentDescription = null, tint = SpotColors.Accent)
                    Spacer(Modifier.width(8.dp))
                    Text("Jam", color = SpotColors.Text, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Text(
                    if (ui.profile.isPremium) "Listen together in real time with friends."
                    else "Hosting a native Spotify Jam requires Spotify Premium. You can still join a friend's Jam link in control-only mode.",
                    color = SpotColors.Subtext,
                    fontSize = 13.sp,
                )
                if (ui.jam.active) {
                    Text("Code: ${ui.jam.joinCode} · ${ui.jam.mode}", color = SpotColors.Accent, fontWeight = FontWeight.Bold)
                    OutlinedButton(onClick = appState::leaveJam, modifier = Modifier.fillMaxWidth()) {
                        Text("Leave Jam", color = Color(0xFFFF6B9E))
                    }
                } else {
                    Button(
                        onClick = { if (!ui.signedIn) onSignInClick() else appState.startJam() },
                        colors = ButtonDefaults.buttonColors(containerColor = SpotColors.Accent),
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(if (!ui.signedIn) "Log in to Start Jam" else "Start a Jam", color = Color.Black, fontWeight = FontWeight.Bold)
                    }
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it },
                        label = { Text("Join with link or code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    OutlinedButton(
                        onClick = { appState.joinJam(joinInput) },
                        enabled = joinInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) { Text("Join Jam", color = Color.White) }
                }
            }
        }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SpotColors.Tile).clickable(onClick = onOpenConnect).padding(16.dp),
            ) {
                Icon(Icons.Rounded.Cast, contentDescription = null, tint = SpotColors.Accent)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text("Connect to a device", color = SpotColors.Text, fontWeight = FontWeight.Bold)
                    Text(ui.playback.deviceName, color = SpotColors.Subtext, fontSize = 13.sp)
                }
                Text("Open", color = SpotColors.Accent, fontWeight = FontWeight.Bold, fontSize = 13.sp)
            }
        }
    }
}

@Composable
private fun SpotifySettingsScreen(
    ui: AmplifyUiState,
    appState: AmplifyAppState,
    onSignInClick: () -> Unit,
) {
    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        modifier = Modifier.fillMaxSize().background(SpotColors.Bg),
    ) {
        item { Text("Settings", color = SpotColors.Text, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SpotColors.Tile).padding(16.dp),
            ) {
                AmplifyLogoMark(size = 42.dp)
                Spacer(Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(if (ui.signedIn) ui.profile.displayName else "Not signed in", color = SpotColors.Text, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                    Text(if (ui.signedIn) "Spotify ${ui.profile.product.uppercase()}" else "Sign in with your Spotify account", color = SpotColors.Subtext, fontSize = 13.sp)
                }
                if (ui.signedIn) {
                    IconButton(onClick = appState::signOut) {
                        Icon(Icons.Rounded.Logout, contentDescription = "Sign out", tint = SpotColors.Subtext)
                    }
                } else {
                    TextButton(onClick = onSignInClick) { Text("Log in", color = SpotColors.Accent, fontWeight = FontWeight.Bold) }
                }
            }
        }
        item {
            Column(
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).background(SpotColors.Tile).padding(16.dp),
            ) {
                Text("About", color = SpotColors.Text, fontWeight = FontWeight.Bold, fontSize = 15.sp)
                Text("Amplify 0.10.6 · 32-bit & 64-bit Android", color = SpotColors.Subtext, fontSize = 13.sp)
                Text("github.com/akshit552/Amplify/releases", color = SpotColors.Accent, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun SpotifyMiniPlayer(
    ui: AmplifyUiState,
    onOpenFull: () -> Unit,
    onOpenConnect: () -> Unit,
    onTogglePlay: () -> Unit,
) {
    val progress = (ui.playback.progressMs.toFloat() / ui.playback.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f)
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 8.dp)
            .clip(RoundedCornerShape(6.dp))
            .background(SpotColors.MiniBg)
            .clickable(onClick = onOpenFull),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth().height(56.dp).padding(start = 8.dp, end = 6.dp),
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(40.dp).clip(RoundedCornerShape(4.dp)).background(SpotColors.Tile),
            ) {
                if (!ui.playback.albumArtUrl.isNullOrBlank()) {
                    AsyncImage(model = ui.playback.albumArtUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                } else {
                    AmplifyLogoMark(size = 24.dp)
                }
            }
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(ui.playback.trackTitle, color = SpotColors.Text, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ui.playback.artistName, color = SpotColors.Subtext, fontSize = 11.5.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            IconButton(onClick = onOpenConnect, modifier = Modifier.size(36.dp)) {
                Icon(Icons.Rounded.Cast, contentDescription = "Devices", tint = if (ui.devices.any { it.isActive }) SpotColors.Accent else SpotColors.Subtext, modifier = Modifier.size(20.dp))
            }
            IconButton(onClick = onTogglePlay, modifier = Modifier.size(36.dp)) {
                Icon(if (ui.playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = Color.White, modifier = Modifier.size(26.dp))
            }
        }
        // Thin Spotify-style bottom progress line
        Box(modifier = Modifier.fillMaxWidth().height(2.dp).background(Color(0x33FFFFFF))) {
            Box(modifier = Modifier.fillMaxWidth(progress.coerceAtLeast(0.08f)).height(2.dp).background(Color.White))
        }
    }
}

@Composable
private fun SpotifyNowPlayingSheet(
    ui: AmplifyUiState,
    appState: AmplifyAppState,
    onClose: () -> Unit,
    onOpenConnect: () -> Unit,
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xFF282828), SpotColors.Bg)))
            .padding(horizontal = 24.dp, vertical = 16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onClose) {
                Icon(Icons.Rounded.KeyboardArrowDown, contentDescription = "Close", tint = Color.White, modifier = Modifier.size(30.dp))
            }
            Text("NOW PLAYING", color = SpotColors.Subtext, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), textAlign = TextAlign.Center)
            Spacer(Modifier.size(48.dp))
        }
        Spacer(Modifier.height(16.dp))
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.fillMaxWidth().aspectRatio(1f).clip(RoundedCornerShape(8.dp)).background(SpotColors.Tile),
        ) {
            if (!ui.playback.albumArtUrl.isNullOrBlank()) {
                AsyncImage(model = ui.playback.albumArtUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                AmplifyLogoMark(size = 86.dp)
            }
        }
        Spacer(Modifier.height(24.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.weight(1f)) {
                Text(ui.playback.trackTitle, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(ui.playback.artistName, color = SpotColors.Subtext, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.Favorite, contentDescription = "Like", tint = SpotColors.Accent, modifier = Modifier.size(26.dp))
        }
        Spacer(Modifier.height(14.dp))
        Slider(
            value = (ui.playback.progressMs.toFloat() / ui.playback.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f),
            onValueChange = {},
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color(0x44FFFFFF)),
        )
        Spacer(Modifier.height(8.dp))
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth(),
        ) {
            IconButton(onClick = {}) { Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", tint = SpotColors.Subtext) }
            IconButton(onClick = appState::skipPrevious) { Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = Color.White, modifier = Modifier.size(38.dp)) }
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.size(64.dp).clip(CircleShape).background(Color.White).clickable(onClick = appState::togglePlayPause),
            ) {
                Icon(if (ui.playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = Color.Black, modifier = Modifier.size(34.dp))
            }
            IconButton(onClick = appState::skipNext) { Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = Color.White, modifier = Modifier.size(38.dp)) }
            IconButton(onClick = {}) { Icon(Icons.Rounded.Repeat, contentDescription = "Repeat", tint = SpotColors.Subtext) }
        }
        Spacer(Modifier.height(12.dp))
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            IconButton(onClick = onOpenConnect) { Icon(Icons.Rounded.Cast, contentDescription = "Connect", tint = SpotColors.Accent) }
            Text(ui.playback.deviceName, color = SpotColors.Subtext, fontSize = 12.sp)
        }
        Spacer(Modifier.height(16.dp))
    }
}

@Composable
private fun SpotifyConnectSheet(ui: AmplifyUiState, appState: AmplifyAppState) {
    Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Text("Connect", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            TextButton(onClick = appState::refreshDevices) { Text("Refresh", color = SpotColors.Accent) }
        }
        HorizontalDivider(color = Color(0x22FFFFFF))
        Spacer(Modifier.height(10.dp))
        if (ui.devices.isEmpty()) {
            Text("No Spotify Connect devices found. Open Spotify or Amplify Desktop.", color = SpotColors.Subtext, fontSize = 14.sp, modifier = Modifier.padding(vertical = 12.dp))
        } else {
            ui.devices.forEach { dev ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.fillMaxWidth().clickable { appState.transferToDevice(dev) }.padding(vertical = 12.dp),
                ) {
                    Icon(Icons.Rounded.Speaker, contentDescription = null, tint = if (dev.isActive) SpotColors.Accent else SpotColors.Subtext)
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(dev.name, color = if (dev.isActive) SpotColors.Accent else Color.White, fontWeight = FontWeight.SemiBold)
                        Text(dev.type, color = SpotColors.Subtext, fontSize = 12.sp)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        Text("Volume: ${ui.playback.volumePercent}%", color = SpotColors.Subtext, fontSize = 12.sp)
        Slider(
            value = ui.playback.volumePercent.toFloat(),
            onValueChange = { appState.setVolume(it.toInt()) },
            valueRange = 0f..100f,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = SpotColors.Accent),
        )
        Spacer(Modifier.height(20.dp))
    }
}

@Composable
private fun SpotifyBottomNav(active: AppDestination, onSelect: (AppDestination) -> Unit) {
    val items = listOf(
        Triple(AppDestination.HOME, Icons.Rounded.Home to Icons.Outlined.Home, "Home"),
        Triple(AppDestination.SEARCH, Icons.Rounded.Search to Icons.Outlined.Search, "Search"),
        Triple(AppDestination.LIBRARY, Icons.Rounded.LibraryMusic to Icons.Outlined.LibraryMusic, "Your Library"),
        Triple(AppDestination.EQUALIZER, Icons.Rounded.Group to Icons.Rounded.Group, "Jam"),
    )
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
            .fillMaxWidth()
            .background(Brush.verticalGradient(listOf(Color(0xCC121212), Color(0xFF0A0A0A))))
            .padding(vertical = 8.dp),
    ) {
        items.forEach { (dest, icons, label) ->
            val selected = active == dest
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.clickable { onSelect(dest) }.padding(horizontal = 12.dp, vertical = 2.dp),
            ) {
                Icon(
                    if (selected) icons.first else icons.second,
                    contentDescription = label,
                    tint = if (selected) Color.White else SpotColors.Subtext,
                    modifier = Modifier.size(24.dp),
                )
                Text(label, color = if (selected) Color.White else SpotColors.Subtext, fontSize = 10.5.sp)
            }
        }
    }
}
