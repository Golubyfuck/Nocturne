package com.nocturne.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage

@Composable
fun NocturneApp(vm: PlayerViewModel) {
    val theme = themeFor(vm.themeMode, vm.accentColor, vm.fontChoice)
    CompositionLocalProvider(
        LocalStrings provides stringsFor(vm.lang),
        LocalTheme provides theme,
    ) {
        androidx.compose.material3.MaterialTheme(
            typography = androidx.compose.material3.MaterialTheme.typography.copy(
                bodyLarge = androidx.compose.material3.MaterialTheme.typography.bodyLarge.copy(fontFamily = theme.font),
                bodyMedium = androidx.compose.material3.MaterialTheme.typography.bodyMedium.copy(fontFamily = theme.font),
                bodySmall = androidx.compose.material3.MaterialTheme.typography.bodySmall.copy(fontFamily = theme.font),
                titleLarge = androidx.compose.material3.MaterialTheme.typography.titleLarge.copy(fontFamily = theme.font),
                titleMedium = androidx.compose.material3.MaterialTheme.typography.titleMedium.copy(fontFamily = theme.font),
                titleSmall = androidx.compose.material3.MaterialTheme.typography.titleSmall.copy(fontFamily = theme.font),
                labelLarge = androidx.compose.material3.MaterialTheme.typography.labelLarge.copy(fontFamily = theme.font),
                labelMedium = androidx.compose.material3.MaterialTheme.typography.labelMedium.copy(fontFamily = theme.font),
                labelSmall = androidx.compose.material3.MaterialTheme.typography.labelSmall.copy(fontFamily = theme.font),
                headlineLarge = androidx.compose.material3.MaterialTheme.typography.headlineLarge.copy(fontFamily = theme.font),
                headlineMedium = androidx.compose.material3.MaterialTheme.typography.headlineMedium.copy(fontFamily = theme.font),
                headlineSmall = androidx.compose.material3.MaterialTheme.typography.headlineSmall.copy(fontFamily = theme.font),
                displayLarge = androidx.compose.material3.MaterialTheme.typography.displayLarge.copy(fontFamily = theme.font),
                displayMedium = androidx.compose.material3.MaterialTheme.typography.displayMedium.copy(fontFamily = theme.font),
                displaySmall = androidx.compose.material3.MaterialTheme.typography.displaySmall.copy(fontFamily = theme.font),
            ),
        ) {
            NocturneAppContent(vm)
        }
    }
}

@Composable
private fun NocturneAppContent(vm: PlayerViewModel) {
    val context = LocalContext.current
    val s = LocalStrings.current
    val perm = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_AUDIO
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    var hasPerm by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, perm) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        hasPerm = granted
        if (granted) vm.loadLibrary()
    }
    LaunchedEffect(Unit) {
        if (hasPerm) vm.loadLibrary() else launcher.launch(perm)
    }

    var tab by remember { mutableIntStateOf(0) }
    var showNowPlaying by remember { mutableStateOf(false) }
    // Cover-derived tint for the mini-player and the fullscreen edge backdrop.
    var coverColors by remember { mutableStateOf(CoverColors.Empty) }
    LaunchedEffect(vm.current?.id, vm.extraCovers) {
        val model: Any? = vm.artFor(vm.current)
        coverColors = loadCoverColors(context, model) ?: CoverColors.Empty
    }

    // External navigation (e.g. from now-playing title menu) routes to the Library tab.
    // LibraryScreen reads vm.navTarget and drills in; we just need to surface that tab.
    LaunchedEffect(vm.navTarget) {
        if (vm.navTarget != null) {
            tab = 1
            showNowPlaying = false
        }
    }

    val theme = LocalTheme.current
    var showSplash by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        kotlinx.coroutines.delay(1400)
        showSplash = false
    }
    // Focus mode: smoothly desaturate the whole render. On API 31+ we use a RenderEffect
    // colour matrix (cheap, applies to all child draws); on older devices the modifier is a
    // no-op so the build still runs.
    val saturation by animateFloatAsState(
        if (vm.focusMode) 0f else 1f,
        tween(200, easing = SineEasing),
        label = "focus-saturation",
    )
    Box(
        Modifier
            .fillMaxSize()
            .background(theme.bg)
            .graphicsLayer {
                if (android.os.Build.VERSION.SDK_INT >= 31) {
                    val cm = android.graphics.ColorMatrix().apply { setSaturation(saturation) }
                    renderEffect = android.graphics.RenderEffect
                        .createColorFilterEffect(android.graphics.ColorMatrixColorFilter(cm))
                        .asComposeRenderEffect()
                }
            },
    ) {
        // While the now-playing overlay is up, swallow taps on the library/tabs behind it
        // so they can't be hit (covers the overlay's slide-in window too).
        val landscape = isLandscape()
        // The body content is shared between portrait and landscape — only the navigation
        // chrome around it swaps shape.
        val tabBody: @Composable () -> Unit = {
            if (!hasPerm) {
                PermissionPrompt { launcher.launch(perm) }
            } else {
                AnimatedContent(
                    targetState = tab,
                    transitionSpec = {
                        val forward = targetState > initialState
                        val width = 80
                        val enter = slideInHorizontally(tween(200, easing = SineEasing)) { if (forward) width else -width } +
                            fadeIn(tween(200, easing = SineEasing))
                        val exit = slideOutHorizontally(tween(200, easing = SineEasing)) { if (forward) -width else width } +
                            fadeOut(tween(200, easing = SineEasing))
                        enter togetherWith exit
                    },
                    label = "tab",
                ) { tabIndex ->
                    when (tabIndex) {
                        0 -> Home(vm) { showNowPlaying = true }
                        1 -> LibraryScreen(vm) { showNowPlaying = true }
                        2 -> SettingsScreen(vm)
                        else -> Account(vm)
                    }
                }
            }
        }
        val swallowTaps = if (showNowPlaying) {
            Modifier.pointerInput(Unit) {
                awaitPointerEventScope { while (true) { awaitPointerEvent().changes.forEach { it.consume() } } }
            }
        } else Modifier

        if (landscape) {
            // Landscape: content stack on the left, vertical nav rail on the right.
            Row(Modifier.fillMaxSize().then(swallowTaps)) {
                Column(Modifier.weight(1f).fillMaxSize()) {
                    Box(Modifier.weight(1f)) { tabBody() }
                    AnimatedVisibility(
                        visible = vm.current != null && !showNowPlaying,
                        enter = slideInVertically(tween(200, easing = SineEasing)) { it } + fadeIn(tween(200, easing = SineEasing)),
                        exit = slideOutVertically(tween(200, easing = SineEasing)) { it } + fadeOut(tween(200, easing = SineEasing)),
                    ) {
                        MiniPlayer(vm, coverColors) { showNowPlaying = true }
                    }
                }
                AnimatedVisibility(
                    visible = !vm.focusMode,
                    enter = slideInHorizontally(tween(200, easing = SineEasing)) { it } + fadeIn(tween(200, easing = SineEasing)),
                    exit = slideOutHorizontally(tween(200, easing = SineEasing)) { it } + fadeOut(tween(200, easing = SineEasing)),
                ) {
                    SideRail(tab) { tab = it }
                }
            }
        } else {
            Column(Modifier.fillMaxSize().then(swallowTaps)) {
                Box(Modifier.weight(1f)) { tabBody() }
                AnimatedVisibility(
                    visible = vm.current != null && !showNowPlaying,
                    enter = slideInVertically(tween(200, easing = SineEasing)) { it } + fadeIn(tween(200, easing = SineEasing)),
                    exit = slideOutVertically(tween(200, easing = SineEasing)) { it } + fadeOut(tween(200, easing = SineEasing)),
                ) {
                    MiniPlayer(vm, coverColors) { showNowPlaying = true }
                }
                AnimatedVisibility(
                    visible = !vm.focusMode,
                    enter = slideInVertically(tween(200, easing = SineEasing)) { it } + fadeIn(tween(200, easing = SineEasing)),
                    exit = slideOutVertically(tween(200, easing = SineEasing)) { it } + fadeOut(tween(200, easing = SineEasing)),
                ) {
                    BottomBar(tab) { tab = it }
                }
            }
        }
        AnimatedVisibility(
            visible = showNowPlaying,
            modifier = Modifier.fillMaxSize(),
            enter = slideInVertically(tween(200, easing = SineEasing)) { it } + fadeIn(tween(200, easing = SineEasing)),
            exit = slideOutVertically(tween(200, easing = SineEasing)) { it } + fadeOut(tween(200, easing = SineEasing)),
        ) {
            NowPlayingScreen(vm, coverColors) { showNowPlaying = false }
        }
        vm.playerError?.let { msg ->
            var copied by remember(msg) { mutableStateOf(false) }
            val clipboard = androidx.compose.ui.platform.LocalClipboardManager.current
            Column(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE6B00020))
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(s.playbackErrorTap, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f).clickable { vm.clearError() })
                    Text(
                        if (copied) s.copied else s.copy,
                        color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color(0x33000000))
                            .clickable {
                                clipboard.setText(androidx.compose.ui.text.AnnotatedString(msg))
                                copied = true
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                }
                Spacer(Modifier.size(6.dp))
                Text(msg, color = Color.White, fontSize = 12.sp, modifier = Modifier.clickable { vm.clearError() })
            }
        }

        if (hasPerm && !vm.enrichmentDecided) {
            EnrichmentConsentDialog(
                onAllow = { vm.setEnrichmentDecision(true) },
                onSkip = { vm.setEnrichmentDecision(false) },
            )
        }
        // Trigger the battery-optimisation prompt only after the user has actually started
        // playback once — they're more likely to grant it when they understand why.
        BatteryOptimisationPrompt(shouldShow = vm.current != null) { /* no-op */ }
        // Ask for POST_NOTIFICATIONS once at launch on Android 13+ so the playback foreground
        // notification + the download progress notification can actually appear.
        NotifPermissionPrelaunch()

        // First-launch welcome tour — sits on top of everything else and writes a "done" flag
        // when finished so subsequent launches skip it.
        var tourDone by remember { mutableStateOf(welcomeTourDone(context)) }
        if (!tourDone) {
            WelcomeTourOverlay(onDone = { tourDone = true })
        }

        // If a previous Download All session was interrupted (process death, crash, OS kill),
        // show a top banner offering to resume. Tap "Resume" → jumps to Account → Data and the
        // user can hit Download again, which will skip already-cached items quickly.
        if (hasPerm && com.nocturne.data.SettingsStore.downloadInProgress(context)) {
            var dismissed by remember { mutableStateOf(false) }
            if (!dismissed) {
                Row(
                    Modifier
                        .fillMaxWidth()
                        .align(Alignment.TopCenter)
                        .statusBarsPadding()
                        .padding(12.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(Color(0xE61F3A6E))
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        s.resumeDownloadBody,
                        color = Color.White,
                        fontSize = 13.sp,
                        modifier = Modifier.weight(1f),
                    )
                    Text(
                        s.resumeDownloadAction,
                        color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                dismissed = true
                                tab = 3
                            }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                    )
                    Text(
                        s.cancel,
                        color = TextDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable {
                                dismissed = true
                                com.nocturne.data.SettingsStore.setDownloadInProgress(context, false)
                            }
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                    )
                }
            }
        }

        // Splash overlay — covers the app briefly on launch with the aurora behind big NOCTURNE text.
        AnimatedVisibility(
            visible = showSplash,
            enter = fadeIn(tween(0)),
            exit = fadeOut(tween(200, easing = SineEasing)),
            modifier = Modifier.fillMaxSize(),
        ) {
            Box(Modifier.fillMaxSize().background(theme.bg), contentAlignment = Alignment.Center) {
                Aurora(
                    palette = theme.auroraPalette,
                    modifier = Modifier
                        .fillMaxSize()
                        .blur(80.dp, BlurredEdgeTreatment.Unbounded),
                )
                Text(
                    "NOCTURNE",
                    color = Color.White,
                    fontSize = 32.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 10.sp,
                )
            }
        }
    }
}

@Composable
private fun EnrichmentConsentDialog(onAllow: () -> Unit, onSkip: () -> Unit) {
    val s = LocalStrings.current
    AlertDialog(
        onDismissRequest = { /* must choose; do nothing */ },
        containerColor = Color(0xFF14141A),
        title = { Text(s.enrichTitle, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Text(s.enrichBody, color = TextDim, fontSize = 13.sp)
                Spacer(Modifier.size(10.dp))
                Text(s.enrichSize, color = TextDim, fontSize = 13.sp)
                Spacer(Modifier.size(10.dp))
                Text(s.enrichLocation, color = TextFaint, fontSize = 12.sp)
            }
        },
        confirmButton = { TextButton(onClick = onAllow) { Text(s.allow, color = Color.White) } },
        dismissButton = { TextButton(onClick = onSkip) { Text(s.notNow, color = TextDim) } },
    )
}

@Composable
private fun PermissionPrompt(onGrant: () -> Unit) {
    val s = LocalStrings.current
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("NOCTURNE", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 6.sp)
        Spacer(Modifier.size(16.dp))
        Text(s.permissionTagline, color = TextDim, fontSize = 15.sp)
        Spacer(Modifier.size(20.dp))
        Button(onClick = onGrant) { Text(s.grantAccess) }
    }
}

@Composable
private fun MiniPlayer(vm: PlayerViewModel, colors: CoverColors, onExpand: () -> Unit) {
    val cur = vm.current ?: return
    val art = vm.artFor(cur)
    // Tint blends the cover's dominant color with the dark base so it never fully blows out.
    val tint = colors.dominant.copy(alpha = 0.55f)
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(tint)
            .clickable { onExpand() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(ArtGradient))) {
            if (art != null) {
                AsyncImage(model = art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(cur.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(cur.artist, color = TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        val liked = vm.isLiked(cur.id)
        val haptics = rememberHaptics()
        Icon(
            if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
            "Like",
            tint = if (liked) Color(0xFFFF5C8A) else Color.White,
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(50))
                .clickable {
                    val wasLiked = vm.isLiked(cur.id)
                    vm.toggleLike(cur.id)
                    haptics.medium()
                    // Soft "got it" pulse only on Like, never on Unlike.
                    if (!wasLiked) haptics.light()
                }
                .padding(4.dp),
        )
        Spacer(Modifier.width(4.dp))
        Icon(
            if (vm.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            "Play/Pause",
            tint = Color.White,
            modifier = Modifier.size(34.dp).clip(RoundedCornerShape(50)).clickable { vm.togglePlay() }.padding(4.dp),
        )
    }
}

@Composable
private fun BottomBar(tab: Int, onSelect: (Int) -> Unit) {
    val s = LocalStrings.current
    val haptics = rememberHaptics()
    // Glass-morphism: a heavily-blurred translucent surface with a hairline top edge. The
    // outer Box lays down the blur backdrop using a wide white wash; the inner Row holds the
    // tappable items and the hairline.
    Box(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp))
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0x22FFFFFF), Color(0x12FFFFFF)),
                ),
            )
            .navigationBarsPadding(),
    ) {
        // Hairline top edge.
        Box(
            Modifier
                .fillMaxWidth()
                .height(1.dp)
                .background(Color(0x33FFFFFF)),
        )
        Row(
            Modifier.fillMaxWidth().padding(vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            BarItem(Icons.Rounded.Home, s.tabHome, tab == 0) { haptics.light(); onSelect(0) }
            BarItem(Icons.Rounded.LibraryMusic, s.tabLibrary, tab == 1) { haptics.light(); onSelect(1) }
            BarItem(Icons.Rounded.GraphicEq, s.tabSound, tab == 2) { haptics.light(); onSelect(2) }
            BarItem(Icons.Rounded.Person, s.tabAccount, tab == 3) { haptics.light(); onSelect(3) }
        }
    }
}

/**
 * Vertical navigation rail used in landscape. Same four items as [BottomBar], stacked top to
 * bottom along the left edge with the same glass surface + hairline border. Status-bar
 * padded so the topmost icon clears the camera notch.
 */
@Composable
private fun SideRail(tab: Int, onSelect: (Int) -> Unit) {
    val s = LocalStrings.current
    val haptics = rememberHaptics()
    Column(
        Modifier
            .fillMaxHeight()
            .width(72.dp)
            .clip(RoundedCornerShape(topStart = 22.dp, bottomStart = 22.dp))
            .background(
                androidx.compose.ui.graphics.Brush.verticalGradient(
                    listOf(Color(0x22FFFFFF), Color(0x12FFFFFF)),
                ),
            )
            .statusBarsPadding()
            .navigationBarsPadding()
            .padding(vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        // Hairline right edge so the rail reads as a discrete surface.
        BarItem(Icons.Rounded.Home, s.tabHome, tab == 0) { haptics.light(); onSelect(0) }
        BarItem(Icons.Rounded.LibraryMusic, s.tabLibrary, tab == 1) { haptics.light(); onSelect(1) }
        BarItem(Icons.Rounded.GraphicEq, s.tabSound, tab == 2) { haptics.light(); onSelect(2) }
        BarItem(Icons.Rounded.Person, s.tabAccount, tab == 3) { haptics.light(); onSelect(3) }
    }
}

@Composable
private fun BarItem(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val accent = LocalTheme.current.accent
    val tint by animateColorAsState(if (active) accent else TextFaint, tween(200, easing = SineEasing), label = "bar")
    Box(
        Modifier.size(56.dp).clip(RoundedCornerShape(14.dp)).clickable { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(26.dp))
    }
}
