package com.nocturne.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.nocturne.data.LyricLine
import kotlinx.coroutines.flow.first

@Composable
fun NowPlayingScreen(vm: PlayerViewModel, onCollapse: () -> Unit) {
    val cur = vm.current
    val art = cur?.albumArtUri
    val swallow = remember { MutableInteractionSource() }

    Box(
        Modifier
            .fillMaxSize()
            .background(Bg0)
            // Consume every tap so the library behind this overlay can't be clicked.
            .clickable(interactionSource = swallow, indication = null) {},
    ) {
        // Blurred album-art backdrop
        Box(Modifier.fillMaxSize().scale(1.3f).background(Brush.linearGradient(ArtGradient))) {
            if (art != null) {
                AsyncImage(model = art, contentDescription = null, modifier = Modifier.fillMaxSize().blur(70.dp), contentScale = ContentScale.Crop)
            }
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x2208080C), Color(0x9908080C), Color(0xE608080C)))))

        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 24.dp, vertical = 10.dp)) {
            // ---- Header ----
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown, "Collapse", tint = TextDim,
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onCollapse() }.padding(4.dp),
                )
                Spacer(Modifier.weight(1f))
                Text(
                    if (vm.showLyrics) "LYRICS" else "PLAYING FROM LIBRARY",
                    color = TextDim, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.weight(1f))
                Spacer(Modifier.size(32.dp))
            }

            // ---- Main region: album view <-> lyrics view (sine crossfade) ----
            Box(Modifier.fillMaxWidth().weight(1f)) {
                Crossfade(targetState = vm.showLyrics, animationSpec = tween(480, easing = SineEasing), label = "main") { lyricsOn ->
                    if (lyricsOn) {
                        Column(Modifier.fillMaxSize()) {
                            Row(Modifier.fillMaxWidth().padding(top = 6.dp, bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(ArtGradient))) {
                                    if (art != null) AsyncImage(model = art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(cur?.title ?: "", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(cur?.artist ?: "", color = TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            LyricsView(vm, Modifier.fillMaxWidth().weight(1f))
                        }
                    } else {
                        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.weight(0.7f))
                            val breathe by animateFloatAsState(if (vm.isPlaying) 1f else 0.97f, tween(600, easing = SineEasing), label = "breathe")
                            Box(Modifier.fillMaxWidth().aspectRatio(1f).scale(breathe).clip(RoundedCornerShape(26.dp)).background(Brush.linearGradient(ArtGradient))) {
                                if (art != null) AsyncImage(model = art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                Box(Modifier.fillMaxSize().background(Brush.linearGradient(listOf(Color(0x33FFFFFF), Color(0x0DFFFFFF), Color.Transparent))))
                            }
                            Spacer(Modifier.height(26.dp))
                            Text(cur?.title ?: "Nothing playing", color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                            Text(cur?.artist ?: "", color = TextDim, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // ---- Seekbar (own scope so the 250ms position tick doesn't recompose the whole screen) ----
            Seekbar(vm)

            Spacer(Modifier.height(14.dp))

            // ---- Transport ----
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = Color.White, modifier = Modifier.size(42.dp).clip(CircleShape).clickable { vm.prev() }.padding(4.dp))
                PlayButton(vm.isPlaying) { vm.togglePlay() }
                Icon(Icons.Rounded.SkipNext, "Next", tint = Color.White, modifier = Modifier.size(42.dp).clip(CircleShape).clickable { vm.next() }.padding(4.dp))
            }

            Spacer(Modifier.height(20.dp))

            // ---- Bottom bar: shuffle / repeat / lyrics ----
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                ToggleIcon(Icons.Rounded.Shuffle, "Shuffle", vm.shuffle) { vm.toggleShuffle() }
                ToggleIcon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    "Repeat", vm.repeatMode != Player.REPEAT_MODE_OFF,
                ) { vm.cycleRepeat() }
                ToggleIcon(Icons.Rounded.Lyrics, "Lyrics", vm.showLyrics) { vm.toggleLyrics() }
            }

            Spacer(Modifier.height(16.dp))
        }
    }
}

@Composable
private fun Seekbar(vm: PlayerViewModel) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val dur = vm.durationMs
    val frac = if (dur > 0) (vm.positionMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
    val shown = dragging ?: frac
    Slider(
        value = shown,
        onValueChange = { dragging = it },
        onValueChangeFinished = { dragging?.let { vm.seekTo((it * dur).toLong()) }; dragging = null },
        colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color(0x38FFFFFF)),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(fmtTime((shown * dur).toLong()), color = TextDim, fontSize = 12.sp)
        Text(fmtTime(dur), color = TextDim, fontSize = 12.sp)
    }
}

@Composable
private fun LyricsView(vm: PlayerViewModel, modifier: Modifier = Modifier) {
    if (vm.lyricsLoading) {
        Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = Color.White, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
        }
        return
    }
    val lyrics = vm.lyrics
    if (lyrics.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(vm.lyricsMessage ?: "No lyrics found", color = TextFaint, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 32.dp))
        }
        return
    }
    if (!vm.lyricsSynced) {
        // Plain (unsynced) lyrics — show them statically, no karaoke wipe / auto-scroll.
        LazyColumn(modifier.fadingEdges(), contentPadding = PaddingValues(vertical = 36.dp)) {
            items(lyrics) { line ->
                Text(
                    line.text.ifBlank { " " },
                    color = Color(0xCCFFFFFF),
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Medium,
                    modifier = Modifier.fillMaxWidth().padding(vertical = 7.dp),
                )
            }
        }
        return
    }
    val active by remember(lyrics) { derivedStateOf { activeIndex(lyrics, vm.positionMs) } }
    val listState = rememberLazyListState()
    LaunchedEffect(active) {
        if (active < 0 || listState.isScrollInProgress) return@LaunchedEffect
        // Wait until the list is measured so we can actually center (viewport is 0 on first frame).
        snapshotFlow { listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset }.first { it > 0 }
        val vpH = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset
        val off = ((vpH / 2) - 90).coerceAtLeast(0)
        listState.animateScrollToItem(active, -off)
    }
    LazyColumn(state = listState, modifier = modifier.fadingEdges(), contentPadding = PaddingValues(vertical = 36.dp)) {
        itemsIndexed(lyrics) { i, line ->
            val isActive = i == active
            val color by animateColorAsState(if (isActive) Color.White else TextFaint, tween(360, easing = SineEasing), label = "lyc")
            val sc by animateFloatAsState(if (isActive) 1f else 0.95f, tween(360, easing = SineEasing), label = "lys")
            Text(
                text = line.text.ifBlank { "♪" },
                color = color,
                fontSize = 21.sp,
                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { vm.seekTo(line.timeMs) }
                    .padding(vertical = 9.dp)
                    .graphicsLayer { scaleX = sc; scaleY = sc; transformOrigin = TransformOrigin(0f, 0.5f) },
            )
        }
    }
}

@Composable
private fun PlayButton(isPlaying: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, tween(220, easing = SineEasing), label = "play")
    Box(
        Modifier.size(78.dp).scale(scale).clip(CircleShape).background(Brush.linearGradient(listOf(Color.White, Color(0xFFECECF2))))
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, "Play/Pause", tint = Color(0xFF111111), modifier = Modifier.size(34.dp))
    }
}

@Composable
private fun ToggleIcon(icon: ImageVector, desc: String, active: Boolean, onClick: () -> Unit) {
    val tint by animateColorAsState(if (active) Color.White else TextDim, tween(300, easing = SineEasing), label = "toggle")
    Icon(
        icon, desc, tint = tint,
        modifier = Modifier.size(26.dp).clip(CircleShape)
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClick() }
            .padding(2.dp),
    )
}

private fun activeIndex(lines: List<LyricLine>, pos: Long): Int {
    var idx = -1
    for (i in lines.indices) {
        if (lines[i].timeMs <= pos) idx = i else break
    }
    return idx
}
