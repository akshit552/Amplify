package com.amplify.music

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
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
import com.amplify.shared.SpotifyAuth
import java.util.Calendar

class MainActivity : ComponentActivity() {
    private lateinit var appState: AmplifyAppState

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashGuard.install(this)
        appState = AmplifyAppState(this)
        handleAuthIntent(intent)
        setContent {
            AmplifyTheme {
                MobileRoot(appState)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleAuthIntent(intent)
    }

    private fun handleAuthIntent(intent: Intent?) {
        val uri = intent?.data ?: return
        if (uri.scheme == "amplify" && uri.host == "callback") {
            val code = uri.getQueryParameter("code")
            val state = uri.getQueryParameter("state")
            if (!code.isNullOrBlank()) {
                appState.onOAuthCallback(code, state)
            }
        }
    }
}

@Composable
private fun MobileRoot(appState: AmplifyAppState) {
    val ui by appState.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var showLoginScreen by remember { mutableStateOf(false) }

    LaunchedEffect(ui.message) {
        ui.message?.let {
            snackbar.showSnackbar(it)
            appState.clearMessage()
        }
    }

    val bgBrush = remember {
        Brush.verticalGradient(
            listOf(Color(0xFF0A1B2C), AmplifyPalette.Obsidian, AmplifyPalette.Obsidian)
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(bgBrush)
            .statusBarsPadding()
            .navigationBarsPadding(),
    ) {
        if (!ui.signedIn && showLoginScreen) {
            SpotifyLoginScreen(
                onAuthCode = { code, state ->
                    showLoginScreen = false
                    appState.onOAuthCallback(code, state)
                },
                onTokenPaste = { token ->
                    showLoginScreen = false
                    appState.signInWithToken(token)
                },
                onBack = { showLoginScreen = false },
            )
        } else {
            Column(modifier = Modifier.fillMaxSize()) {
                // Content area
                Box(modifier = Modifier.weight(1f)) {
                    when (ui.destination) {
                        AppDestination.HOME -> MobileHomeScreen(ui, appState) { showLoginScreen = true }
                        AppDestination.SEARCH -> MobileSearchScreen(ui, appState)
                        AppDestination.LIBRARY -> MobileLibraryScreen(ui, appState) { showLoginScreen = true }
                        AppDestination.DISCOVER, AppDestination.EQUALIZER -> MobileJamAndAutomixScreen(ui, appState) { showLoginScreen = true }
                        AppDestination.SETTINGS -> MobileSettingsScreen(ui, appState) { showLoginScreen = true }
                    }
                }
                // Mini now-playing bar
                MiniPlayerBar(ui, appState)
                // Bottom nav bar
                MobileBottomNav(ui.destination, appState::navigate)
            }
        }

        SnackbarHost(
            hostState = snackbar,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 132.dp, start = 16.dp, end = 16.dp),
        ) { data ->
            Snackbar(
                snackbarData = data,
                containerColor = AmplifyPalette.CardSurfaceHover,
                contentColor = AmplifyPalette.TextPrimary,
            )
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun SpotifyLoginScreen(
    onAuthCode: (String, String?) -> Unit,
    onTokenPaste: (String) -> Unit,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    var clientId by remember { mutableStateOf(SpotifyAuth.savedClientId(context)) }
    var authUrl by remember { mutableStateOf<String?>(null) }
    var tokenInput by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(20.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth(),
        ) {
            AmplifyLogoMark(size = 36.dp, showBadgeBackground = true)
            Spacer(Modifier.width(12.dp))
            Text("Sign in with Spotify", color = AmplifyPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Spacer(Modifier.weight(1f))
            TextButton(onClick = onBack) { Text("Close", color = AmplifyPalette.Cyan) }
        }
        Spacer(Modifier.height(12.dp))

        if (authUrl != null) {
            // Embedded Spotify login page inside Android app
            AndroidView(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .border(1.dp, AmplifyPalette.GlassStroke, RoundedCornerShape(16.dp)),
                factory = { ctx ->
                    WebView(ctx).apply {
                        settings.javaScriptEnabled = true
                        settings.domStorageEnabled = true
                        webViewClient = object : WebViewClient() {
                            override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                                val u = request?.url ?: return false
                                if (u.scheme == "amplify" && u.host == "callback") {
                                    val code = u.getQueryParameter("code")
                                    if (!code.isNullOrBlank()) {
                                        onAuthCode(code, u.getQueryParameter("state"))
                                    }
                                    return true
                                }
                                return false
                            }
                        }
                        loadUrl(authUrl!!)
                    }
                },
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { authUrl = null },
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Change Client ID / Back", color = AmplifyPalette.TextMuted) }
        } else {
            Text(
                "Sign in directly using Spotify's official OAuth 2.0 + PKCE login page.",
                color = AmplifyPalette.TextMuted,
                fontSize = 14.sp,
            )
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = clientId,
                onValueChange = { clientId = it },
                label = { Text("Spotify App Client ID") },
                placeholder = { Text("Paste Client ID (Redirect URI: amplify://callback)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = {
                    val clean = clientId.trim()
                    if (clean.isNotBlank()) {
                        authUrl = SpotifyAuth.buildPkceAuthorizeUrl(context, clean)
                    }
                },
                enabled = clientId.isNotBlank(),
                colors = ButtonDefaults.buttonColors(containerColor = AmplifyPalette.ElectricBlue),
                modifier = Modifier.fillMaxWidth().height(50.dp),
                shape = RoundedCornerShape(14.dp),
            ) {
                Text("Open Spotify Login Page", color = Color(0xFF041320), fontWeight = FontWeight.Bold)
            }
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val clean = clientId.trim()
                    if (clean.isNotBlank()) {
                        val url = SpotifyAuth.buildPkceAuthorizeUrl(context, clean)
                        runCatching {
                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                        }
                    }
                },
                enabled = clientId.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Open in System Browser", color = AmplifyPalette.Cyan)
            }
            Spacer(Modifier.height(24.dp))
            Text("Or connect with an existing Spotify access token:", color = AmplifyPalette.TextFaint, fontSize = 12.sp)
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(
                value = tokenInput,
                onValueChange = { tokenInput = it },
                label = { Text("Access Token") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            OutlinedButton(
                onClick = { onTokenPaste(tokenInput) },
                enabled = tokenInput.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text("Connect with Token", color = AmplifyPalette.TextPrimary)
            }
        }
    }
}

@Composable
private fun MobileHomeScreen(
    ui: AmplifyUiState,
    appState: AmplifyAppState,
    onSignInClick: () -> Unit,
) {
    val greeting = remember {
        when (Calendar.getInstance().get(Calendar.HOUR_OF_DAY)) {
            in 5..11 -> "Good morning"
            in 12..17 -> "Good afternoon"
            else -> "Good evening"
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                AmplifyLogoMark(size = 36.dp, showBadgeBackground = true)
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(greeting, color = AmplifyPalette.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
                    Text(
                        if (ui.signedIn) "${ui.profile.displayName} · ${if (ui.profile.isPremium) "Premium" else "Free"}" else "Tap Sign In for live Spotify playback",
                        color = AmplifyPalette.TextMuted,
                        fontSize = 12.sp,
                    )
                }
                if (!ui.signedIn) {
                    Button(
                        onClick = onSignInClick,
                        colors = ButtonDefaults.buttonColors(containerColor = AmplifyPalette.ElectricBlue),
                        shape = RoundedCornerShape(20.dp),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
                    ) {
                        Text("Sign in", color = Color(0xFF041320), fontWeight = FontWeight.Bold)
                    }
                } else {
                    IconButton(onClick = appState::refreshAll) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh", tint = AmplifyPalette.Cyan)
                    }
                }
            }
        }

        item {
            // 2x2 quick picks
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                ui.quickPicks.chunked(2).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                        pair.forEach { card ->
                            QuickPickChip(
                                card = card,
                                modifier = Modifier.weight(1f),
                                onClick = { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) },
                            )
                        }
                    }
                }
            }
        }

        item { SectionHeader("Jump back in") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(ui.jumpBackIn, key = { it.id }) { card ->
                    AlbumSquareCard(card) { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) }
                }
            }
        }

        item { SectionHeader("Made for you") }
        item {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(ui.madeForYou, key = { it.id }) { card ->
                    AlbumSquareCard(card) { appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl) }
                }
            }
        }
    }
}

@Composable
private fun QuickPickChip(card: MediaCard, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .height(58.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(AmplifyPalette.CardSurface)
            .border(1.dp, AmplifyPalette.GlassStroke, RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(end = 10.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .size(58.dp)
                .background(
                    if (card.isLikedCard) AmplifyPalette.LikedGradient
                    else Brush.linearGradient(listOf(Color(card.accentHex), AmplifyPalette.CardSurfaceHover))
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
        Spacer(Modifier.width(10.dp))
        Text(card.title, color = AmplifyPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun AlbumSquareCard(card: MediaCard, onClick: () -> Unit) {
    Column(
        modifier = Modifier
            .width(142.dp)
            .clickable(onClick = onClick),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(Color(card.accentHex).copy(alpha = 0.7f), Color(0xFF0F172A))))
                .border(1.dp, AmplifyPalette.GlassStroke, RoundedCornerShape(14.dp)),
        ) {
            if (!card.imageUrl.isNullOrBlank()) {
                AsyncImage(model = card.imageUrl, contentDescription = card.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                AmplifyLogoMark(size = 44.dp)
            }
        }
        Spacer(Modifier.height(8.dp))
        Text(card.title, color = AmplifyPalette.TextPrimary, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(card.subtitle, color = AmplifyPalette.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SectionHeader(text: String) {
    Text(text, color = AmplifyPalette.TextPrimary, fontSize = 20.sp, fontWeight = FontWeight.Bold)
}

@Composable
private fun MobileSearchScreen(ui: AmplifyUiState, appState: AmplifyAppState) {
    Column(modifier = Modifier.fillMaxSize().padding(16.dp)) {
        Text("Search", color = AmplifyPalette.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(
            value = ui.searchQuery,
            onValueChange = appState::search,
            placeholder = { Text("Songs, artists, albums…") },
            leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = AmplifyPalette.Cyan) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.height(14.dp))
        LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            items(ui.searchResults, key = { it.id }) { t ->
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(AmplifyPalette.CardSurface)
                        .clickable { appState.playItem(t.uri, t.title, t.artist, t.imageUrl) }
                        .padding(10.dp),
                ) {
                    Box(
                        modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)).background(AmplifyPalette.CardSurfaceHover),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!t.imageUrl.isNullOrBlank()) {
                            AsyncImage(model = t.imageUrl, contentDescription = t.title, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
                        } else {
                            AmplifyLogoMark(size = 24.dp)
                        }
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(t.title, color = AmplifyPalette.TextPrimary, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t.artist, color = AmplifyPalette.TextMuted, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    Icon(Icons.Rounded.PlayArrow, contentDescription = "Play", tint = AmplifyPalette.Cyan)
                }
            }
        }
    }
}

@Composable
private fun MobileLibraryScreen(ui: AmplifyUiState, appState: AmplifyAppState, onSignIn: () -> Unit) {
    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text("Your Library", color = AmplifyPalette.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                if (!ui.signedIn) {
                    TextButton(onClick = onSignIn) { Text("Sign in", color = AmplifyPalette.Cyan) }
                }
            }
        }
        items(ui.quickPicks + ui.madeForYou, key = { "lib_${it.id}" }) { card ->
            QuickPickChip(card, Modifier.fillMaxWidth()) {
                appState.playItem(card.uri, card.title, card.subtitle, card.imageUrl)
            }
        }
    }
}

@Composable
private fun MobileJamAndAutomixScreen(ui: AmplifyUiState, appState: AmplifyAppState, onSignIn: () -> Unit) {
    var joinInput by remember { mutableStateOf("") }
    val styles = listOf("Off", "Filter Sweep", "Bass Handoff", "Vocal Safe", "Echo Out")

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        item {
            Text("Jam & Connect", color = AmplifyPalette.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold)
        }
        // Jam card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AmplifyPalette.CardSurface)
                    .border(1.dp, AmplifyPalette.Cyan.copy(alpha = 0.25f), RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.Group, contentDescription = null, tint = AmplifyPalette.Cyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Amplify Jam", color = AmplifyPalette.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(6.dp))
                Text(
                    if (ui.profile.isPremium) "Host a live Spotify Jam or join friends by link or code."
                    else "Hosting a native Spotify Jam requires Spotify Premium. You can still join a friend's Jam link in control-only mode.",
                    color = AmplifyPalette.TextMuted,
                    fontSize = 13.sp,
                )
                Spacer(Modifier.height(12.dp))
                if (ui.jam.active) {
                    Text("Active Jam · Code: ${ui.jam.joinCode}", color = AmplifyPalette.CyanBright, fontWeight = FontWeight.Bold)
                    Text("Mode: ${ui.jam.mode} · ${ui.jam.members.size} listener(s)", color = AmplifyPalette.TextMuted, fontSize = 12.sp)
                    Spacer(Modifier.height(10.dp))
                    OutlinedButton(onClick = appState::leaveJam, modifier = Modifier.fillMaxWidth()) {
                        Text("Leave Jam", color = AmplifyPalette.Error)
                    }
                } else {
                    Button(
                        onClick = { if (!ui.signedIn) onSignIn() else appState.startJam() },
                        colors = ButtonDefaults.buttonColors(containerColor = AmplifyPalette.ElectricBlue),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Text(if (!ui.signedIn) "Sign in to Start Jam" else "Start a Jam", color = Color(0xFF041320), fontWeight = FontWeight.Bold)
                    }
                    Spacer(Modifier.height(10.dp))
                    OutlinedTextField(
                        value = joinInput,
                        onValueChange = { joinInput = it },
                        label = { Text("Join Jam link or code") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    Spacer(Modifier.height(8.dp))
                    OutlinedButton(
                        onClick = { appState.joinJam(joinInput) },
                        enabled = joinInput.isNotBlank(),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text("Join Jam", color = AmplifyPalette.Cyan)
                    }
                }
            }
        }

        // Connect Devices card
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AmplifyPalette.CardSurface)
                    .border(1.dp, AmplifyPalette.GlassStroke, RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Rounded.Cast, contentDescription = null, tint = AmplifyPalette.ElectricBlue)
                    Spacer(Modifier.width(8.dp))
                    Text("Connect Devices", color = AmplifyPalette.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    TextButton(onClick = appState::refreshDevices) { Text("Scan", color = AmplifyPalette.Cyan) }
                }
                if (ui.devices.isEmpty()) {
                    Text("No active Spotify Connect devices yet. Open Spotify or Amplify Desktop.", color = AmplifyPalette.TextMuted, fontSize = 13.sp)
                } else {
                    ui.devices.forEach { dev ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(if (dev.isActive) AmplifyPalette.ElectricBlue.copy(alpha = 0.16f) else Color.Transparent)
                                .clickable { appState.transferToDevice(dev) }
                                .padding(10.dp),
                        ) {
                            Icon(Icons.Rounded.Speaker, contentDescription = null, tint = if (dev.isActive) AmplifyPalette.Cyan else AmplifyPalette.TextMuted)
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(dev.name, color = AmplifyPalette.TextPrimary, fontWeight = FontWeight.SemiBold)
                                Text(dev.type + if (dev.isActive) " · Active" else "", color = AmplifyPalette.TextMuted, fontSize = 12.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Volume: ${ui.playback.volumePercent}%", color = AmplifyPalette.TextMuted, fontSize = 12.sp)
                Slider(
                    value = ui.playback.volumePercent.toFloat(),
                    onValueChange = { appState.setVolume(it.toInt()) },
                    valueRange = 0f..100f,
                    colors = SliderDefaults.colors(thumbColor = AmplifyPalette.Cyan, activeTrackColor = AmplifyPalette.ElectricBlue),
                )
            }
        }

        // Nova Automix selector
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .background(AmplifyPalette.CardSurface)
                    .border(1.dp, AmplifyPalette.GlassStroke, RoundedCornerShape(18.dp))
                    .padding(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, tint = AmplifyPalette.Cyan)
                    Spacer(Modifier.width(8.dp))
                    Text("Nova Automix", color = AmplifyPalette.TextPrimary, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                }
                Spacer(Modifier.height(10.dp))
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(styles.indices.toList()) { idx ->
                        val selected = ui.novaAutomixMode == idx
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(20.dp))
                                .background(if (selected) AmplifyPalette.ElectricBlue else AmplifyPalette.PillSurface)
                                .clickable { appState.setNovaAutomix(idx) }
                                .padding(horizontal = 14.dp, vertical = 8.dp),
                        ) {
                            Text(
                                styles[idx],
                                color = if (selected) Color(0xFF041320) else AmplifyPalette.TextPrimary,
                                fontSize = 13.sp,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MobileSettingsScreen(ui: AmplifyUiState, appState: AmplifyAppState, onSignIn: () -> Unit) {
    val context = LocalContext.current
    val crashLog = remember { CrashGuard.readLastCrashLog(context) }

    LazyColumn(contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        item { Text("Settings", color = AmplifyPalette.TextPrimary, fontSize = 24.sp, fontWeight = FontWeight.Bold) }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AmplifyPalette.CardSurface)
                    .padding(16.dp),
            ) {
                Text("Account", color = AmplifyPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                Text(
                    if (ui.signedIn) "${ui.profile.displayName} (${ui.profile.product.uppercase()})" else "Not signed in",
                    color = AmplifyPalette.TextMuted,
                )
                Spacer(Modifier.height(10.dp))
                if (ui.signedIn) {
                    OutlinedButton(onClick = appState::signOut) { Text("Sign Out", color = AmplifyPalette.Error) }
                } else {
                    Button(
                        onClick = onSignIn,
                        colors = ButtonDefaults.buttonColors(containerColor = AmplifyPalette.ElectricBlue),
                    ) { Text("Sign in with Spotify", color = Color(0xFF041320), fontWeight = FontWeight.Bold) }
                }
            }
        }
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(16.dp))
                    .background(AmplifyPalette.CardSurface)
                    .padding(16.dp),
            ) {
                Text("About Amplify Mobile", color = AmplifyPalette.TextPrimary, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                Spacer(Modifier.height(6.dp))
                Text("Version 0.10.6 · Universal 32-bit (armeabi-v7a) & 64-bit (arm64-v8a)", color = AmplifyPalette.TextMuted, fontSize = 13.sp)
                Text("Updates: github.com/akshit552/Amplify/releases", color = AmplifyPalette.Cyan, fontSize = 12.sp)
                Spacer(Modifier.height(10.dp))
                Text("Diagnostics: ${crashLog.take(180)}", color = AmplifyPalette.TextFaint, fontSize = 11.sp)
            }
        }
    }
}

@Composable
private fun MiniPlayerBar(ui: AmplifyUiState, appState: AmplifyAppState) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 6.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(AmplifyPalette.PillSurface)
            .border(1.dp, AmplifyPalette.GlassStroke, RoundedCornerShape(16.dp))
            .padding(horizontal = 12.dp, vertical = 8.dp),
    ) {
        Box(
            contentAlignment = Alignment.Center,
            modifier = Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)).background(AmplifyPalette.CardSurfaceHover),
        ) {
            if (!ui.playback.albumArtUrl.isNullOrBlank()) {
                AsyncImage(model = ui.playback.albumArtUrl, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            } else {
                AmplifyLogoMark(size = 24.dp)
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(ui.playback.trackTitle, color = AmplifyPalette.TextPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(ui.playback.artistName, color = AmplifyPalette.TextMuted, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        AnimatedWaveformBars(isPlaying = ui.playback.isPlaying, modifier = Modifier.width(24.dp).height(18.dp))
        Spacer(Modifier.width(4.dp))
        IconButton(onClick = appState::skipPrevious, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Previous", tint = AmplifyPalette.TextMuted)
        }
        IconButton(onClick = appState::togglePlayPause, modifier = Modifier.size(36.dp).clip(CircleShape).background(AmplifyPalette.ElectricBlue.copy(alpha = 0.2f))) {
            Icon(if (ui.playback.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, contentDescription = "Play/Pause", tint = AmplifyPalette.TextPrimary)
        }
        IconButton(onClick = appState::skipNext, modifier = Modifier.size(32.dp)) {
            Icon(Icons.Rounded.SkipNext, contentDescription = "Next", tint = AmplifyPalette.TextMuted)
        }
    }
}

@Composable
private fun MobileBottomNav(active: AppDestination, onNavigate: (AppDestination) -> Unit) {
    val items = listOf(
        Triple(AppDestination.HOME, Icons.Rounded.Home, "Home"),
        Triple(AppDestination.SEARCH, Icons.Rounded.Search, "Search"),
        Triple(AppDestination.LIBRARY, Icons.Rounded.LibraryMusic, "Library"),
        Triple(AppDestination.EQUALIZER, Icons.Rounded.Group, "Jam"),
        Triple(AppDestination.SETTINGS, Icons.Rounded.Settings, "Settings"),
    )
    Row(
        horizontalArrangement = Arrangement.SpaceEvenly,
        modifier = Modifier
            .fillMaxWidth()
            .background(AmplifyPalette.RailSurface)
            .padding(vertical = 8.dp),
    ) {
        items.forEach { (dest, icon, label) ->
            val selected = active == dest
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onNavigate(dest) }
                    .padding(horizontal = 12.dp, vertical = 4.dp),
            ) {
                Icon(icon, contentDescription = label, tint = if (selected) AmplifyPalette.Cyan else AmplifyPalette.TextMuted, modifier = Modifier.size(22.dp))
                Text(label, color = if (selected) AmplifyPalette.Cyan else AmplifyPalette.TextFaint, fontSize = 10.sp)
            }
        }
    }
}
