package com.nocturne.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import androidx.media3.common.Player
import coil.compose.AsyncImage
import com.nocturne.data.LyricLine
import kotlinx.coroutines.flow.first

@Composable
fun NowPlayingScreen(vm: PlayerViewModel, coverColors: CoverColors, onCollapse: () -> Unit) {
    val cur = vm.current
    val art = vm.artFor(cur)
    val str = LocalStrings.current
    val haptics = rememberHaptics()
    val swallow = remember { MutableInteractionSource() }
    var titleMenu by remember { mutableStateOf(false) }
    var showQueue by remember { mutableStateOf(false) }
    var likeCelebration by remember { mutableStateOf(0) }
    var overflowOpen by remember { mutableStateOf(false) }
    var showTagEditor by remember { mutableStateOf(false) }

    // Animate backdrop colors so they cross-fade with track changes instead of snapping.
    val topAnim by animateColorAsState(coverColors.top, tween(200, easing = SineEasing), label = "btop")
    val bottomAnim by animateColorAsState(coverColors.bottom, tween(200, easing = SineEasing), label = "bbot")
    val leftAnim by animateColorAsState(coverColors.left, tween(200, easing = SineEasing), label = "bleft")
    val rightAnim by animateColorAsState(coverColors.right, tween(200, easing = SineEasing), label = "bright")

    // Light covers flip the foreground to dark for readability.
    val onBg = if (coverColors.isLight) Color(0xFF111111) else Color.White
    val onBgDim = if (coverColors.isLight) Color(0xCC111111) else TextDim
    val onBgFaint = if (coverColors.isLight) Color(0x66111111) else TextFaint

    Box(
        Modifier
            .fillMaxSize()
            .background(Bg0)
            // Consume every tap so the library behind this overlay can't be clicked.
            .clickable(interactionSource = swallow, indication = null) {},
    ) {
        // Edge-extended backdrop: vertical gradient between top/bottom edges,
        // then a horizontal gradient layered on with low alpha for left/right.
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(topAnim, bottomAnim))))
        Box(Modifier.fillMaxSize().background(Brush.horizontalGradient(listOf(leftAnim.copy(alpha = 0.55f), Color.Transparent, rightAnim.copy(alpha = 0.55f)))))
        // Soft uniform dim ONLY when the cover is dark — keeps light covers bright as the user requested.
        if (!coverColors.isLight) {
            Box(Modifier.fillMaxSize().background(Color(0x3308080C)))
        }

        val landscape = isLandscape()
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                // Display-cutout padding inset the content away from camera notches — without
                // this the lyrics ribbon clips behind the cutout in landscape on hole-punch
                // phones.
                .displayCutoutPadding()
                .padding(horizontal = 24.dp, vertical = 10.dp),
        ) {
            // ---- Header (also a swipe-down handle to collapse) ----
            Row(
                Modifier.fillMaxWidth().swipeDownToDismiss { haptics.medium(); onCollapse() },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Rounded.KeyboardArrowDown, "Collapse", tint = onBgDim,
                    modifier = Modifier.size(32.dp).clip(CircleShape).clickable { onCollapse() }.padding(4.dp),
                )
                Spacer(Modifier.weight(1f))
                // The "PLAYING FROM LIBRARY" caption only shows in portrait — landscape needs
                // the vertical room for a bigger album cover and we'd rather drop the chrome.
                if (!landscape) {
                    Text(
                        if (vm.showLyrics) str.lyricsLabel else str.playingFromLibrary,
                        color = onBgDim, fontSize = 10.sp, letterSpacing = 1.6.sp, fontWeight = FontWeight.SemiBold,
                    )
                }
                Spacer(Modifier.weight(1f))
                Box {
                    Icon(
                        Icons.Rounded.MoreVert, "More", tint = onBgDim,
                        modifier = Modifier.size(32.dp).clip(CircleShape).clickable { overflowOpen = true }.padding(4.dp),
                    )
                    DropdownMenu(
                        expanded = overflowOpen,
                        onDismissRequest = { overflowOpen = false },
                    ) {
                        DropdownMenuItem(
                            text = { Text(str.exitPlayback) },
                            onClick = {
                                overflowOpen = false
                                vm.exitPlayback()
                                onCollapse()
                            },
                        )
                        DropdownMenuItem(
                            text = { Text(str.openTagEditor) },
                            enabled = cur != null,
                            onClick = { overflowOpen = false; showTagEditor = true },
                        )
                    }
                }
            }

            if (landscape) {
                // ---- LANDSCAPE: album/lyrics on the left, controls stack on the right ----
                var showAddSheet by remember { mutableStateOf(false) }
                val liked = cur?.let { vm.isLiked(it.id) } ?: false
                Row(Modifier.fillMaxSize().weight(1f), verticalAlignment = Alignment.Top) {
                    Box(
                        Modifier
                            .weight(0.45f)
                            .fillMaxHeight()
                            // Pull the album closer to the top and shrink the breathing room
                            // so the cover reads as bigger in landscape (per user request).
                            .padding(top = 6.dp, bottom = 6.dp)
                            .swipeDownToDismiss { haptics.medium(); onCollapse() },
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Crossfade(targetState = vm.showLyrics, animationSpec = tween(200, easing = SineEasing), label = "main-land") { lyricsOn ->
                            if (lyricsOn) {
                                LyricsView(vm, onBg, onBgDim, onBgFaint, Modifier.fillMaxSize())
                            } else if (cur == null) {
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    ShimmerBox(Modifier.size(220.dp).clip(RoundedCornerShape(10.dp)))
                                }
                            } else {
                                val breathe by animateFloatAsState(if (vm.isPlaying) 1f else 0.97f, tween(200, easing = SineEasing), label = "breathe-land")
                                AlbumPagerArea(vm = vm, art = art, breathe = breathe)
                            }
                        }
                    }
                    Spacer(Modifier.width(20.dp))
                    Column(Modifier.weight(0.55f).fillMaxHeight().padding(vertical = 6.dp)) {
                        Spacer(Modifier.height(8.dp))
                        // 1-line title in landscape so a long title can't push the seekbar /
                        // transport / bottom toggles off the visible area on shorter rows.
                        Text(
                            cur?.title ?: str.nothingPlaying,
                            color = onBg, fontSize = 22.sp, fontWeight = FontWeight.Bold,
                            maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .clickable(
                                    enabled = cur != null,
                                    indication = null,
                                    interactionSource = remember { MutableInteractionSource() },
                                ) { titleMenu = true }
                                .padding(vertical = 2.dp),
                        )
                        Text(cur?.artist ?: "", color = onBgDim, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Spacer(Modifier.weight(1f))
                        Seekbar(vm, onBg, onBgDim, onBgFaint)
                        Spacer(Modifier.height(8.dp))
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", tint = onBgDim,
                                modifier = Modifier.size(34.dp).clip(CircleShape)
                                    .clickable(enabled = cur != null) { showAddSheet = true }.padding(4.dp),
                            )
                            Icon(Icons.Rounded.SkipPrevious, "Previous", tint = onBg, modifier = Modifier.size(40.dp).clip(CircleShape).clickable { vm.prev() }.padding(4.dp))
                            PlayButton(vm.isPlaying, light = coverColors.isLight) { vm.togglePlay() }
                            Icon(Icons.Rounded.SkipNext, "Next", tint = onBg, modifier = Modifier.size(40.dp).clip(CircleShape).clickable { vm.next() }.padding(4.dp))
                            Icon(
                                if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                                tint = if (liked) Color(0xFFFF5C8A) else onBgDim,
                                modifier = Modifier.size(34.dp).clip(CircleShape)
                                    .clickable(enabled = cur != null) {
                                        cur?.let {
                                            val wasLiked = vm.isLiked(it.id)
                                            vm.toggleLike(it.id)
                                            haptics.medium()
                                            if (!wasLiked) likeCelebration += 1
                                        }
                                    }
                                    .padding(4.dp),
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Row(Modifier.fillMaxWidth().padding(bottom = 4.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                            ToggleIcon(Icons.Rounded.Shuffle, "Shuffle", vm.shuffle, onBg, onBgDim) { vm.toggleShuffle() }
                            ToggleIcon(
                                if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                                "Repeat", vm.repeatMode != Player.REPEAT_MODE_OFF,
                                onBg, onBgDim,
                            ) { vm.cycleRepeat() }
                            ToggleIcon(Icons.AutoMirrored.Rounded.QueueMusic, "Up next", showQueue, onBg, onBgDim) { showQueue = true }
                            ToggleIcon(Icons.Rounded.Lyrics, "Lyrics", vm.showLyrics, onBg, onBgDim) { vm.toggleLyrics() }
                        }
                    }
                }
                if (showAddSheet && cur != null) {
                    AddToPlaylistDialogPublic(vm = vm, track = cur, onDismiss = { showAddSheet = false })
                }
                // Skip the rest of this Column (which is the portrait layout) — landscape
                // already rendered its own seekbar/transport/toggles inside the Row above.
                return@Column
            }

            // ---- Main region: album view <-> lyrics view (sine crossfade) ----
            // Vertical drag here also collapses. Horizontal album swipe (pager inside) only
            // reacts to horizontal slop so the two coexist.
            Box(
                Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .swipeDownToDismiss { haptics.medium(); onCollapse() },
            ) {
                Crossfade(targetState = vm.showLyrics, animationSpec = tween(200, easing = SineEasing), label = "main") { lyricsOn ->
                    if (lyricsOn) {
                        Column(Modifier.fillMaxSize()) {
                            // Top mini-row above lyrics: tapping it closes the lyrics view.
                            Row(
                                Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { vm.toggleLyrics() }
                                    .padding(top = 6.dp, bottom = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(Modifier.size(54.dp).clip(RoundedCornerShape(10.dp)).background(Brush.linearGradient(ArtGradient))) {
                                    if (art != null) AsyncImage(model = art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                                }
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(cur?.title ?: "", color = onBg, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(cur?.artist ?: "", color = onBgDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                            }
                            LyricsView(vm, onBg, onBgDim, onBgFaint, Modifier.fillMaxWidth().weight(1f))
                        }
                    } else {
                        Column(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
                            Spacer(Modifier.weight(0.7f))
                            // Cold start: nothing is queued yet → show shimmer placeholders for the
                            // cover/title/artist instead of an awkward empty triangle.
                            if (cur == null) {
                                ShimmerBox(Modifier.size(280.dp).clip(RoundedCornerShape(26.dp)))
                                Spacer(Modifier.height(26.dp))
                                ShimmerRect(width = 180.dp, height = 22.dp)
                                Spacer(Modifier.height(10.dp))
                                ShimmerRect(width = 120.dp, height = 14.dp)
                                Spacer(Modifier.weight(1f))
                                return@Column
                            }
                            val breathe by animateFloatAsState(if (vm.isPlaying) 1f else 0.97f, tween(200, easing = SineEasing), label = "breathe")
                            // Three-cover horizontal swipe. Prev/next come from the player Timeline,
                            // so they reflect shuffle order. On release past 30% of the cover width,
                            // we animate the chosen neighbor to center, call next/prev (which the
                            // player accepts in shuffle order too), then snap drag back to 0 — the
                            // image source updates underneath without a visible jump.
                            AlbumPagerArea(vm = vm, art = art, breathe = breathe)
                            Spacer(Modifier.height(26.dp))
                            Text(
                                cur?.title ?: str.nothingPlaying,
                                color = onBg, fontSize = 24.sp, fontWeight = FontWeight.Bold,
                                maxLines = 1, overflow = TextOverflow.Ellipsis,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable(
                                        enabled = cur != null,
                                        indication = null,
                                        interactionSource = remember { MutableInteractionSource() },
                                    ) { titleMenu = true }
                                    .padding(vertical = 2.dp),
                            )
                            Text(cur?.artist ?: "", color = onBgDim, fontSize = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.fillMaxWidth())
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }

            // ---- Seekbar (own scope so the 250ms position tick doesn't recompose the whole screen) ----
            Seekbar(vm, onBg, onBgDim, onBgFaint)

            // ---- Transport: AddPlaylist | Prev | Play | Next | Like ----
            // Tightened so seekbar + transport sit higher on screen.
            Spacer(Modifier.height(8.dp))
            var showAddSheet by remember { mutableStateOf(false) }
            val liked = cur?.let { vm.isLiked(it.id) } ?: false
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    Icons.AutoMirrored.Rounded.PlaylistAdd, "Add to playlist", tint = onBgDim,
                    modifier = Modifier.size(36.dp).clip(CircleShape)
                        .clickable(enabled = cur != null) { showAddSheet = true }
                        .padding(4.dp),
                )
                Icon(Icons.Rounded.SkipPrevious, "Previous", tint = onBg, modifier = Modifier.size(42.dp).clip(CircleShape).clickable { vm.prev() }.padding(4.dp))
                PlayButton(vm.isPlaying, light = coverColors.isLight) { vm.togglePlay() }
                Icon(Icons.Rounded.SkipNext, "Next", tint = onBg, modifier = Modifier.size(42.dp).clip(CircleShape).clickable { vm.next() }.padding(4.dp))
                Icon(
                    if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Like",
                    tint = if (liked) Color(0xFFFF5C8A) else onBgDim,
                    modifier = Modifier.size(36.dp).clip(CircleShape)
                        .clickable(enabled = cur != null) {
                            cur?.let {
                                val wasLiked = vm.isLiked(it.id)
                                vm.toggleLike(it.id)
                                haptics.medium()
                                // Only celebrate on Like, not on Unlike.
                                if (!wasLiked) likeCelebration += 1
                            }
                        }
                        .padding(4.dp),
                )
            }
            // Widen the gap below transport so the bottom toggles drop toward the nav bar
            // while the transport itself stays higher.
            Spacer(Modifier.height(72.dp))
            if (showAddSheet && cur != null) {
                AddToPlaylistDialogPublic(vm = vm, track = cur, onDismiss = { showAddSheet = false })
            }

            // ---- Bottom bar: shuffle / repeat / up-next / lyrics ----
            Row(Modifier.fillMaxWidth().padding(bottom = 6.dp), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                ToggleIcon(Icons.Rounded.Shuffle, "Shuffle", vm.shuffle, onBg, onBgDim) { vm.toggleShuffle() }
                ToggleIcon(
                    if (vm.repeatMode == Player.REPEAT_MODE_ONE) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    "Repeat", vm.repeatMode != Player.REPEAT_MODE_OFF,
                    onBg, onBgDim,
                ) { vm.cycleRepeat() }
                ToggleIcon(Icons.AutoMirrored.Rounded.QueueMusic, "Up next", showQueue, onBg, onBgDim) { showQueue = true }
                ToggleIcon(Icons.Rounded.Lyrics, "Lyrics", vm.showLyrics, onBg, onBgDim) { vm.toggleLyrics() }
            }

            Spacer(Modifier.height(16.dp))
        }

        AnimatedVisibility(
            visible = titleMenu && cur != null,
            enter = fadeIn(tween(200, easing = SineEasing)),
            exit = fadeOut(tween(200, easing = SineEasing)),
        ) {
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0xCC000000))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { titleMenu = false },
            )
        }
        AnimatedVisibility(
            visible = titleMenu && cur != null,
            enter = slideInVertically(tween(200, easing = SineEasing)) { it / 2 } + fadeIn(tween(200, easing = SineEasing)),
            exit = slideOutVertically(tween(200, easing = SineEasing)) { it / 2 } + fadeOut(tween(200, easing = SineEasing)),
            modifier = Modifier.align(Alignment.Center),
        ) {
            if (cur != null) {
                TitleNavSheet(
                    artistName = cur.artist.ifBlank { "Unknown artist" },
                    albumName = cur.album.ifBlank { "Unknown Album" },
                    artistImage = vm.artistImageFor(cur.artist),
                    albumImage = vm.artFor(cur),
                    onArtist = {
                        titleMenu = false
                        vm.requestNavigate(NavTarget.Artist(cur.artist))
                        onCollapse()
                    },
                    onAlbum = {
                        titleMenu = false
                        vm.requestNavigate(NavTarget.Album(cur.album.ifBlank { "Unknown Album" }, cur.artist))
                        onCollapse()
                    },
                    onDismiss = { titleMenu = false },
                )
            }
        }

        AnimatedVisibility(
            visible = showQueue,
            enter = fadeIn(tween(200, easing = SineEasing)),
            exit = fadeOut(tween(200, easing = SineEasing)),
        ) {
            // Scrim swallows taps behind the sheet.
            Box(
                Modifier
                    .fillMaxSize()
                    .background(Color(0x99000000))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { showQueue = false },
            )
        }
        AnimatedVisibility(
            visible = showQueue,
            enter = slideInVertically(tween(200, easing = SineEasing)) { it } + fadeIn(tween(200, easing = SineEasing)),
            exit = slideOutVertically(tween(200, easing = SineEasing)) { it } + fadeOut(tween(200, easing = SineEasing)),
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            UpNextSheet(vm) { showQueue = false }
        }

        // Confetti burst when the user likes the current track. Sits on top of everything.
        if (likeCelebration > 0) {
            Confetti(trigger = likeCelebration, modifier = Modifier.fillMaxSize())
        }

        if (showTagEditor && cur != null) {
            TagEditorDialog(
                track = cur,
                onDismiss = { showTagEditor = false },
                onSaved = { vm.loadLibrary() },
            )
        }
    }
}

@Composable
private fun UpNextSheet(vm: PlayerViewModel, onClose: () -> Unit) {
    // Recompute when shuffle/repeat flips too so the order matches what the player will actually do.
    val items = remember(vm.queue, vm.currentIndex, vm.shuffle, vm.repeatMode) { vm.upcomingTracks() }
    val str = LocalStrings.current
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp))
            .background(Color(0xFF101015))
            .navigationBarsPadding()
            // Stop scrim clicks from passing through.
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) {},
    ) {
        // Drag handle
        Box(
            Modifier
                .padding(top = 8.dp)
                .size(width = 40.dp, height = 4.dp)
                .clip(CircleShape)
                .background(Color(0x33FFFFFF))
                .align(Alignment.CenterHorizontally),
        )
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(str.upNext, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text(
                str.close, color = TextDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onClose() }
                    .padding(horizontal = 8.dp, vertical = 4.dp),
            )
        }
        if (items.isEmpty()) {
            Box(Modifier.fillMaxWidth().height(120.dp), contentAlignment = Alignment.Center) {
                Text(str.nothingQueued, color = TextFaint, fontSize = 13.sp)
            }
        } else {
            LazyColumn(
                Modifier.fillMaxWidth().height(360.dp),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
            ) {
                items(items, key = { it.first }) { (absoluteIndex, t) ->
                    TrackRow(t, active = false, playing = false, art = vm.artFor(t)) {
                        vm.skipTo(absoluteIndex)
                        onClose()
                    }
                }
            }
        }
    }
}

/**
 * Vertical-drag detector that calls [onDismiss] once the accumulated downward distance
 * passes a threshold. Original "tap-and-pull" feel — AnimatedVisibility's slideOutVertically
 * handles the actual dismiss animation, no offset-following.
 */
private fun Modifier.swipeDownToDismiss(onDismiss: () -> Unit): Modifier = this.pointerInput(Unit) {
    var accum = 0f
    val threshold = 120f
    detectVerticalDragGestures(
        onDragStart = { accum = 0f },
        onDragEnd = { accum = 0f },
        onDragCancel = { accum = 0f },
    ) { _, dy ->
        if (accum >= threshold) return@detectVerticalDragGestures
        accum += dy
        if (accum >= threshold) onDismiss()
    }
}

/**
 * Three-page horizontal pager — page 0 = previous track (shuffle-aware via peekPrev), page 1 =
 * current, page 2 = next. When the pager settles on 0 or 2 we fire prev()/next() and snap back
 * to the centre page; the cover for that page is now the new "current" via vm.artFor.
 */
@Composable
private fun AlbumPagerArea(vm: PlayerViewModel, art: Any?, breathe: Float) {
    val haptics = rememberHaptics()
    val pagerState = rememberPagerState(initialPage = 1) { 3 }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.settledPage }
            .distinctUntilChanged()
            .filter { it != 1 }
            .collect { page ->
                haptics.medium()
                // Swipe right (page == 0) should always jump to the previous track, never
                // "rewind to the start of the current song" — that's what the dedicated
                // prev button on the transport row does.
                if (page == 0) vm.skipPreviousTrack() else vm.next()
                pagerState.scrollToPage(1)
            }
    }
    // Snap pager back to centre whenever the player advances on its own (Skip button / auto-play).
    LaunchedEffect(vm.currentIndex) {
        if (pagerState.currentPage != 1 && !pagerState.isScrollInProgress) {
            pagerState.scrollToPage(1)
        }
    }
    HorizontalPager(
        state = pagerState,
        // matchHeightConstraintsFirst flips aspectRatio's logic — when the column's height is
        // constrained (which it is in landscape) the cover sizes down to fit, rather than
        // exceeding the screen height.
        modifier = Modifier.fillMaxWidth().aspectRatio(1f, matchHeightConstraintsFirst = true).scale(breathe),
    ) { page ->
        val pageArt = when (page) {
            0 -> vm.artFor(vm.peekPrev())
            1 -> art
            else -> vm.artFor(vm.peekNext())
        }
        Box(
            Modifier
                .fillMaxSize()
                .clip(RoundedCornerShape(10.dp))
                .background(Brush.linearGradient(ArtGradient)),
        ) {
            if (pageArt != null) {
                AsyncImage(model = pageArt, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
            Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x10FFFFFF), Color.Transparent, Color(0x14000000)))))
        }
    }
}

@Composable
private fun TitleNavSheet(
    artistName: String,
    albumName: String,
    artistImage: Any?,
    albumImage: Any?,
    onArtist: () -> Unit,
    onAlbum: () -> Unit,
    onDismiss: () -> Unit,
) {
    val str = LocalStrings.current
    Column(
        Modifier
            .padding(horizontal = 24.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .background(Color(0xFF14141A))
            .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { /* swallow */ }
            .padding(22.dp),
    ) {
        Text(
            str.whereTo,
            color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 4.dp),
        )
        Text(
            str.whereToHint,
            color = TextDim, fontSize = 12.sp,
            modifier = Modifier.padding(bottom = 18.dp),
        )
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(14.dp)) {
            NavCard(
                modifier = Modifier.weight(1f),
                label = str.artistLabel,
                title = artistName,
                image = artistImage,
                placeholderShape = CircleShape,
                onClick = onArtist,
            )
            NavCard(
                modifier = Modifier.weight(1f),
                label = str.albumLabel,
                title = albumName,
                image = albumImage,
                placeholderShape = RoundedCornerShape(12.dp),
                onClick = onAlbum,
            )
        }
        Spacer(Modifier.height(18.dp))
        Text(
            str.cancel,
            color = TextDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .clip(RoundedCornerShape(8.dp))
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onDismiss() }
                .padding(horizontal = 12.dp, vertical = 6.dp),
        )
    }
}

@Composable
private fun NavCard(
    modifier: Modifier = Modifier,
    label: String,
    title: String,
    image: Any?,
    placeholderShape: androidx.compose.ui.graphics.Shape,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x18FFFFFF))
            .clickable { onClick() }
            .padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(placeholderShape)
                .background(Brush.linearGradient(ArtGradient)),
        ) {
            if (image != null) {
                AsyncImage(model = image, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(label, color = TextDim, fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold)
        Text(
            title, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(top = 2.dp),
        )
    }
}

/**
 * Drives a smooth, per-frame fraction value for the seekbar without depending on the 250 ms
 * position tick. While [playing] is true we extrapolate from the last known [anchorFrac] at
 * [anchorMs] using elapsed wall time; the bar therefore looks like it glides at frame rate
 * instead of stepping forward every quarter second. Falls back to the anchor when paused or
 * when duration is unknown so we never overshoot.
 */
@Composable
private fun produceInterpolatedFrac(
    playing: Boolean,
    anchorMs: Long,
    anchorFrac: Float,
    durMs: Long,
): Float {
    var frac by remember { mutableStateOf(anchorFrac) }
    LaunchedEffect(playing, anchorMs, anchorFrac, durMs) {
        if (!playing || durMs <= 0) {
            frac = anchorFrac
            return@LaunchedEffect
        }
        while (true) {
            androidx.compose.runtime.withFrameMillis { now ->
                val elapsed = (now - anchorMs).coerceAtLeast(0)
                val delta = elapsed.toFloat() / durMs.toFloat()
                frac = (anchorFrac + delta).coerceIn(0f, 1f)
            }
        }
    }
    return frac
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun Seekbar(vm: PlayerViewModel, onBg: Color, onBgDim: Color, onBgFaint: Color) {
    var dragging by remember { mutableStateOf<Float?>(null) }
    val dur = vm.durationMs
    // Real position fraction as reported by ExoPlayer (updated every 250 ms).
    val trueFrac = if (dur > 0) (vm.positionMs.toFloat() / dur).coerceIn(0f, 1f) else 0f
    // Frame-level interpolation: between 250 ms ticks we advance the displayed position
    // linearly assuming the player is playing. This is what makes the bar look like it
    // glides instead of stepping. On seek/rewind we animate to the new position via
    // animateFloatAsState below.
    var anchorMs by remember { mutableStateOf(System.nanoTime() / 1_000_000L) }
    var anchorFrac by remember { mutableStateOf(trueFrac) }
    LaunchedEffect(vm.positionMs, vm.isPlaying) {
        anchorMs = System.nanoTime() / 1_000_000L
        anchorFrac = trueFrac
    }
    val interpolatedFrac = produceInterpolatedFrac(
        playing = vm.isPlaying && dragging == null,
        anchorMs = anchorMs,
        anchorFrac = anchorFrac,
        durMs = dur,
    )
    // When the user releases the drag (or the player seeks), animate from where we were to
    // where we are now — gives the rewind a sweep instead of a jump.
    val targetFrac = dragging ?: interpolatedFrac
    val animatedFrac by androidx.compose.animation.core.animateFloatAsState(
        targetValue = targetFrac,
        animationSpec = if (dragging != null || vm.isPlaying) {
            // While playing or actively dragging, follow without animation — let
            // produceInterpolatedFrac do the smoothing.
            androidx.compose.animation.core.snap()
        } else {
            // Otherwise (paused, after a seek) animate over 200 ms with SineEasing.
            androidx.compose.animation.core.tween(200, easing = SineEasing)
        },
        label = "seek-anim",
    )
    val shown = animatedFrac
    val inactiveTrack = onBgFaint
    Slider(
        value = shown,
        onValueChange = { dragging = it },
        onValueChangeFinished = { dragging?.let { vm.seekTo((it * dur).toLong()) }; dragging = null },
        colors = SliderDefaults.colors(thumbColor = onBg, activeTrackColor = onBg, inactiveTrackColor = inactiveTrack),
        thumb = {
            Box(Modifier.size(20.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(12.dp).clip(CircleShape).background(onBg))
            }
        },
        track = { state ->
            val range = state.valueRange
            val pct = if (range.endInclusive > range.start)
                ((state.value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
            else 0f
            Box(Modifier.fillMaxWidth().height(20.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.fillMaxWidth().height(3.dp).clip(RoundedCornerShape(2.dp)).background(inactiveTrack)) {
                    Box(Modifier.fillMaxHeight().fillMaxWidth(pct).clip(RoundedCornerShape(2.dp)).background(onBg))
                }
            }
        },
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(fmtTime((shown * dur).toLong()), color = onBgDim, fontSize = 12.sp)
        Text(fmtTime(dur), color = onBgDim, fontSize = 12.sp)
    }
}

@Composable
private fun LyricsView(
    vm: PlayerViewModel,
    onBg: Color,
    onBgDim: Color,
    onBgFaint: Color,
    modifier: Modifier = Modifier,
) {
    // Lyrics inherit the user's chosen font family from the app theme — no per-song randomness.
    val themeFont = LocalTheme.current.font
    if (vm.lyricsLoading) {
        Box(modifier, contentAlignment = Alignment.Center) {
            CircularProgressIndicator(color = onBg, strokeWidth = 2.dp, modifier = Modifier.size(26.dp))
        }
        return
    }
    val lyrics = vm.lyrics
    if (lyrics.isEmpty()) {
        Box(modifier, contentAlignment = Alignment.Center) {
            Text(vm.lyricsMessage ?: "No lyrics found", color = onBgFaint, fontSize = 15.sp, modifier = Modifier.padding(horizontal = 32.dp))
        }
        return
    }
    if (!vm.lyricsSynced) {
        LazyColumn(modifier.fadingEdges(), contentPadding = PaddingValues(vertical = 36.dp)) {
            items(lyrics) { line ->
                Text(
                    line.text.ifBlank { " " },
                    color = onBgDim,
                    fontSize = 20.sp,
                    fontFamily = themeFont,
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
        snapshotFlow { listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset }.first { it > 0 }
        val vpH = listState.layoutInfo.viewportEndOffset - listState.layoutInfo.viewportStartOffset
        val off = ((vpH / 2) - 280).coerceAtLeast(0)
        listState.animateScrollToItem(active, -off)
    }
    LazyColumn(state = listState, modifier = modifier.fadingEdges(), contentPadding = PaddingValues(vertical = 36.dp)) {
        itemsIndexed(lyrics) { i, line ->
            val isActive = i == active
            val color by animateColorAsState(if (isActive) onBg else onBgFaint, tween(200, easing = SineEasing), label = "lyc")
            val sc by animateFloatAsState(if (isActive) 1f else 0.95f, tween(200, easing = SineEasing), label = "lys")
            Text(
                text = line.text.ifBlank { "♪" },
                color = color,
                fontSize = 21.sp,
                fontFamily = themeFont,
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
private fun PlayButton(isPlaying: Boolean, light: Boolean = false, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val scale by animateFloatAsState(if (pressed) 0.9f else 1f, tween(200, easing = SineEasing), label = "play")
    // Bare icon — no circular background — so the play button reads as a triangle by shape.
    // Tint flips for light covers so the icon stays legible.
    val iconTint = if (light) Color(0xFF111111) else Color.White
    Box(
        Modifier.size(78.dp).scale(scale)
            .clickable(interactionSource = interaction, indication = null) { onClick() },
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
            "Play/Pause",
            tint = iconTint,
            modifier = Modifier.size(72.dp),
        )
    }
}

@Composable
private fun ToggleIcon(
    icon: ImageVector,
    desc: String,
    active: Boolean,
    activeColor: Color = Color.White,
    inactiveColor: Color = TextDim,
    onClick: () -> Unit,
) {
    val tint by animateColorAsState(if (active) activeColor else inactiveColor, tween(200, easing = SineEasing), label = "toggle")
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
