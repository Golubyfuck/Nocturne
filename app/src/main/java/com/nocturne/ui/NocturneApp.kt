package com.nocturne.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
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
    val context = LocalContext.current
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

    Box(Modifier.fillMaxSize().background(Bg0)) {
        // While the now-playing overlay is up, swallow taps on the library/tabs behind it
        // so they can't be hit (covers the overlay's slide-in window too).
        Column(
            Modifier.fillMaxSize().then(
                if (showNowPlaying) {
                    Modifier.pointerInput(Unit) {
                        awaitPointerEventScope { while (true) { awaitPointerEvent().changes.forEach { it.consume() } } }
                    }
                } else {
                    Modifier
                },
            ),
        ) {
            Box(Modifier.weight(1f)) {
                if (!hasPerm) {
                    PermissionPrompt { launcher.launch(perm) }
                } else when (tab) {
                    0 -> SongsScreen(vm) { showNowPlaying = true }
                    1 -> LibraryScreen(vm) { showNowPlaying = true }
                    else -> SettingsScreen(vm)
                }
            }
            AnimatedVisibility(
                visible = vm.current != null && !showNowPlaying,
                enter = slideInVertically(tween(360, easing = SineEasing)) { it } + fadeIn(tween(300, easing = SineEasing)),
                exit = slideOutVertically(tween(300, easing = SineEasing)) { it } + fadeOut(tween(220, easing = SineEasing)),
            ) {
                MiniPlayer(vm) { showNowPlaying = true }
            }
            BottomBar(tab) { tab = it }
        }
        AnimatedVisibility(
            visible = showNowPlaying,
            modifier = Modifier.fillMaxSize(),
            enter = slideInVertically(tween(420, easing = SineEasing)) { it } + fadeIn(tween(300, easing = SineEasing)),
            exit = slideOutVertically(tween(360, easing = SineEasing)) { it } + fadeOut(tween(260, easing = SineEasing)),
        ) {
            NowPlayingScreen(vm) { showNowPlaying = false }
        }
        vm.playerError?.let { msg ->
            Column(
                Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(12.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(Color(0xE6B00020))
                    .clickable { vm.clearError() }
                    .heightIn(max = 380.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Text("Playback error — tap to dismiss", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                Spacer(Modifier.size(6.dp))
                Text(msg, color = Color.White, fontSize = 12.sp)
            }
        }
    }
}

@Composable
private fun PermissionPrompt(onGrant: () -> Unit) {
    Column(Modifier.fillMaxSize().padding(40.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text("NOCTURNE", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = 6.sp)
        Spacer(Modifier.size(16.dp))
        Text("Nocturne needs access to your music to play it.", color = TextDim, fontSize = 15.sp)
        Spacer(Modifier.size(20.dp))
        Button(onClick = onGrant) { Text("Grant access") }
    }
}

@Composable
private fun MiniPlayer(vm: PlayerViewModel, onExpand: () -> Unit) {
    val cur = vm.current ?: return
    Row(
        Modifier
            .fillMaxWidth()
            .padding(horizontal = 10.dp, vertical = 4.dp)
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x16FFFFFF))
            .clickable { onExpand() }
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(46.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(ArtGradient))) {
            if (cur.albumArtUri != null) {
                AsyncImage(model = cur.albumArtUri, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(cur.title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(cur.artist, color = TextDim, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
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
    Row(
        Modifier.fillMaxWidth().background(Color(0x0DFFFFFF)).navigationBarsPadding().padding(vertical = 8.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
    ) {
        BarItem(Icons.AutoMirrored.Rounded.QueueMusic, "List", tab == 0) { onSelect(0) }
        BarItem(Icons.Rounded.LibraryMusic, "Library", tab == 1) { onSelect(1) }
        BarItem(Icons.Rounded.Tune, "Settings", tab == 2) { onSelect(2) }
    }
}

@Composable
private fun BarItem(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val tint by animateColorAsState(if (active) Color.White else TextFaint, tween(300, easing = SineEasing), label = "bar")
    Column(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(horizontal = 18.dp, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Icon(icon, label, tint = tint, modifier = Modifier.size(24.dp))
        Spacer(Modifier.size(3.dp))
        Text(label, color = tint, fontSize = 11.sp)
    }
}
