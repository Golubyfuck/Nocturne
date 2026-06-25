package com.nocturne.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonChecked
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import coil.compose.AsyncImage
import com.nocturne.data.LyricOfHour
import com.nocturne.data.Track
import com.nocturne.data.Vibe
import com.nocturne.data.vibeOf

@Composable
fun Home(vm: PlayerViewModel, onOpenNowPlaying: () -> Unit) {
    val s = LocalStrings.current
    val haptics = rememberHaptics()
    val ctx = LocalContext.current
    // Greeting priority: user-customised text > random pick from the solo pool (no name) >
    // random pick from the with-name pool (gets the name appended on the line below).
    val nameless = remember(s, vm.customGreeting) {
        if (vm.customGreeting.isNotBlank()) true
        else (System.nanoTime() % 2L == 0L)
    }
    val greetingNoName = remember(s, vm.customGreeting) {
        when {
            vm.customGreeting.isNotBlank() -> vm.customGreeting
            else -> s.welcomeMessagesSolo.random()
        }
    }
    val greetingWithName = remember(s) { s.welcomeMessages.random() }
    val name = vm.profile.name.trim().ifBlank { s.anonymousListener }
    var showSearch by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    val lyric = remember(vm.tracks) { LyricOfHour.pickOrCached(ctx) }

    // In landscape we drop the outer verticalScroll because the right column needs to scroll
    // on its own; in portrait the entire screen scrolls together.
    val landscapeNow = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
    val outerMod = Modifier
        .fillMaxSize()
        .statusBarsPadding()
        .then(if (landscapeNow) Modifier else Modifier.verticalScroll(rememberScrollState()))
    Column(outerMod) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            AnimatedContent(
                targetState = showSearch,
                transitionSpec = {
                    val enter = if (targetState) {
                        slideInHorizontally(tween(200, easing = SineEasing)) { it } + fadeIn(tween(200, easing = SineEasing))
                    } else {
                        slideInHorizontally(tween(200, easing = SineEasing)) { -it / 2 } + fadeIn(tween(200, easing = SineEasing))
                    }
                    val exit = if (targetState) {
                        slideOutHorizontally(tween(200, easing = SineEasing)) { -it / 2 } + fadeOut(tween(200, easing = SineEasing))
                    } else {
                        slideOutHorizontally(tween(200, easing = SineEasing)) { it } + fadeOut(tween(200, easing = SineEasing))
                    }
                    enter togetherWith exit
                },
                modifier = Modifier.weight(1f),
                label = "topslot",
            ) { searching ->
                if (!searching) {
                    Column {
                        if (nameless) {
                            // Standalone greeting — show one big line, no name below.
                            Text(
                                greetingNoName,
                                color = Color.White,
                                fontSize = 26.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(start = 22.dp, top = 22.dp),
                            )
                        } else {
                            Text(
                                "$greetingWithName,",
                                color = TextDim,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(start = 22.dp, top = 18.dp),
                            )
                            Text(
                                name,
                                color = Color.White,
                                fontSize = 30.sp,
                                fontWeight = FontWeight.ExtraBold,
                                modifier = Modifier.padding(start = 22.dp, top = 2.dp),
                            )
                        }
                    }
                } else {
                    OutlinedTextField(
                        value = query,
                        onValueChange = { query = it },
                        singleLine = true,
                        placeholder = { Text(s.searchHint, color = TextFaint, fontSize = 14.sp) },
                        leadingIcon = { Icon(Icons.Rounded.Search, null, tint = TextDim) },
                        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        shape = RoundedCornerShape(24.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0x55FFFFFF),
                            unfocusedBorderColor = Color(0x22FFFFFF),
                            focusedContainerColor = Color(0x12FFFFFF),
                            unfocusedContainerColor = Color(0x0DFFFFFF),
                            cursorColor = Color.White,
                        ),
                        // The icon buttons next to us use padding(top=22, size=46) which puts
                        // their visual centre at row-top + 45 dp. Match that with the field's
                        // own top padding so the search icon and the X icon line up.
                        modifier = Modifier.fillMaxWidth().padding(start = 18.dp, top = 17.dp),
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Focus mode toggle: when on, the bottom bar disappears, library/account tabs
                // are hidden, and the chrome dims so you can stare at the player.
                Box(
                    Modifier
                        .padding(top = 22.dp, start = 8.dp)
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(if (vm.focusMode) Color.White else Color(0x14FFFFFF))
                        .clickable {
                            haptics.medium()
                            vm.toggleFocusMode()
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (vm.focusMode) Icons.Rounded.RadioButtonChecked else Icons.Rounded.RadioButtonUnchecked,
                        contentDescription = s.focusMode,
                        tint = if (vm.focusMode) Color(0xFF111111) else Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
                Box(
                    Modifier
                        .padding(end = 18.dp, top = 22.dp, start = 8.dp)
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(Color(0x14FFFFFF))
                        .clickable {
                            haptics.light()
                            showSearch = !showSearch
                            if (!showSearch) query = ""
                        },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        if (showSearch) Icons.Rounded.Close else Icons.Rounded.Search,
                        contentDescription = if (showSearch) s.close else s.searchHint,
                        tint = Color.White,
                        modifier = Modifier.size(22.dp),
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = showSearch,
            enter = fadeIn(tween(200, easing = SineEasing)),
            exit = fadeOut(tween(200, easing = SineEasing)),
        ) {
            val filtered by remember(vm.tracks, query) {
                derivedStateOf {
                    val q = query.trim().lowercase()
                    if (q.isEmpty()) emptyList()
                    else vm.tracks.filter {
                        it.title.lowercase().contains(q) ||
                            it.artist.lowercase().contains(q) ||
                            it.album.lowercase().contains(q)
                    }.take(60)
                }
            }
            Column(Modifier.fillMaxWidth()) {
                if (query.isNotBlank() && filtered.isEmpty()) {
                    Text(
                        s.noResults, color = TextFaint, fontSize = 13.sp,
                        modifier = Modifier.padding(horizontal = 22.dp, vertical = 12.dp),
                    )
                }
                if (filtered.isNotEmpty()) {
                    val curId = vm.current?.id
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
                    ) {
                        itemsIndexed(filtered, key = { _, t -> t.id }) { i, t ->
                            TrackRow(
                                track = t,
                                active = t.id == curId,
                                playing = vm.isPlaying,
                                art = vm.artFor(t),
                                onClick = {
                                    vm.playQueue(filtered, i)
                                    onOpenNowPlaying()
                                },
                            )
                        }
                    }
                }
            }
        }

        // ---- Aurora + play button ----
        val isLandscape = LocalConfiguration.current.orientation == android.content.res.Configuration.ORIENTATION_LANDSCAPE
        val auroraBoxHeight = if (isLandscape) 280.dp else 520.dp
        val auroraSize = if (isLandscape) 240.dp else 420.dp
        // Helper composable: aurora + play button stack — used twice (portrait inline, landscape
        // as the fixed left half).
        val auroraPlay: @Composable () -> Unit = {
            Box(
                Modifier.fillMaxWidth().height(auroraBoxHeight),
                contentAlignment = Alignment.Center,
            ) {
                Aurora(
                    modifier = Modifier
                        .size(auroraSize)
                        .blur(if (isLandscape) 48.dp else 64.dp, BlurredEdgeTreatment.Unbounded),
                )
                Box(
                    Modifier
                        .size(if (isLandscape) 170.dp else 220.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(Color(0x40FFFFFF), Color(0x00FFFFFF)),
                            ),
                        ),
                )
                PlayHero(
                    isPlaying = vm.isPlaying,
                    onClick = {
                        haptics.thump()
                        if (vm.tracks.isNotEmpty()) {
                            if (!vm.shuffle) vm.toggleShuffle()
                            vm.playQueue(vm.tracks.shuffled(), 0)
                            onOpenNowPlaying()
                        }
                    },
                )
            }
        }
        // Helper composable: the stack of moods/lyric/recent/liked sections. In portrait this
        // flows directly under the aurora; in landscape it's the right column that scrolls
        // independently while the aurora stays put on the left.
        val bottomSections: @Composable ColumnScope.() -> Unit = {
            SectionLabel(s.moods)
            MoodsRow(vm, onOpenNowPlaying)
            if (lyric != null) {
                SectionLabel(s.lyricOfTheHour)
                LyricCard(line = lyric.first, source = lyric.second)
            }
            // "Jump back in" surfaces a fresh shuffle of 12 tracks every time the Home tab
            // composes, so the row feels alive instead of being the same first 12 forever.
            val recent = remember(vm.tracks) {
                if (vm.tracks.isEmpty()) emptyList()
                else vm.tracks.shuffled().take(12)
            }
            if (recent.isEmpty()) {
                SectionLabel(s.homeRecent)
                TrackListSkeleton(rows = 3)
            } else {
                SectionLabel(s.homeRecent)
                CardRow(items = recent, vm = vm, onOpenNowPlaying = onOpenNowPlaying, queue = vm.tracks)
            }
            val likedIds = vm.likedIds
            val liked = remember(vm.tracks, likedIds) { vm.tracks.filter { it.id in likedIds }.take(12) }
            if (liked.isNotEmpty()) {
                SectionLabel(s.homeFavorites)
                CardRow(items = liked, vm = vm, onOpenNowPlaying = onOpenNowPlaying, queue = liked)
            }
            Spacer(Modifier.height(40.dp))
        }

        if (isLandscape) {
            // Side-by-side: aurora pinned left, sections scroll on the right.
            Row(Modifier.fillMaxWidth().weight(1f)) {
                Box(Modifier.weight(0.45f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                    auroraPlay()
                }
                Column(
                    Modifier
                        .weight(0.55f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                ) { bottomSections() }
            }
        } else {
            auroraPlay()
            bottomSections()
        }
    }
}

/**
 * Bare triangle play indicator with a soft halo behind it. No circular background — the icon
 * itself IS the button shape. Subtle breathing pulse while music is playing; press scales the
 * icon down momentarily for a tactile feel.
 */
@Composable
private fun PlayHero(isPlaying: Boolean, onClick: () -> Unit) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val trans = rememberInfiniteTransition(label = "playhero")
    val breathe by trans.animateFloat(
        initialValue = 0.96f,
        targetValue = 1.04f,
        animationSpec = infiniteRepeatable(tween(2200, easing = SineEasing), RepeatMode.Reverse),
        label = "breathe",
    )
    val pulseScale = if (isPlaying) breathe else 1f
    val pressScale by animateFloatAsState(if (pressed) 0.9f else 1f, tween(200, easing = SineEasing), label = "press")
    Box(contentAlignment = Alignment.Center) {
        Box(
            Modifier
                .size((130 * pulseScale).dp)
                .scale(pulseScale)
                .clip(CircleShape)
                .background(
                    Brush.radialGradient(
                        listOf(Color(0x66FFFFFF), Color(0x00FFFFFF)),
                    ),
                ),
        )
        Box(
            Modifier
                .size(140.dp)
                .scale(pressScale)
                .clickable(interactionSource = interaction, indication = null) { onClick() },
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(120.dp),
            )
        }
    }
}

@Composable
private fun LyricCard(line: String, source: String) {
    Row(
        Modifier
            .padding(horizontal = 22.dp)
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(
                Brush.linearGradient(listOf(Color(0x227A2BFF), Color(0x1100E5C0))),
            )
            .padding(16.dp),
        verticalAlignment = Alignment.Top,
    ) {
        Icon(
            Icons.Rounded.FormatQuote,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(22.dp),
        )
        Spacer(Modifier.width(10.dp))
        Column {
            Text(
                "“$line”",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.Medium,
            )
            Spacer(Modifier.height(4.dp))
            Text(source, color = TextDim, fontSize = 12.sp)
        }
    }
}

@Composable
private fun MoodsRow(vm: PlayerViewModel, onOpenNowPlaying: () -> Unit) {
    val s = LocalStrings.current
    val haptics = rememberHaptics()
    data class Mood(val key: String, val vibe: Vibe, val accent: Color)
    val moods = listOf(
        Mood(s.moodHighEnergy, Vibe.HighEnergy, Color(0xFFFF3D81)),
        Mood(s.moodUpbeat, Vibe.Upbeat, Color(0xFFFFD93D)),
        Mood(s.moodSmooth, Vibe.Smooth, Color(0xFFAE60FF)),
        Mood(s.moodCalm, Vibe.Calm, Color(0xFF00E5C0)),
        Mood(s.moodFocusVibe, Vibe.Focus, Color(0xFF7A2BFF)),
        Mood(s.moodDark, Vibe.Dark, Color(0xFF222233)),
    )
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        items(moods) { m ->
            Box(
                Modifier
                    .clip(RoundedCornerShape(18.dp))
                    .background(m.accent.copy(alpha = 0.85f))
                    .clickable {
                        haptics.medium()
                        val matches = vm.tracks.filter { vibeOf(it.genre) == m.vibe }
                        if (matches.isNotEmpty()) {
                            if (!vm.shuffle) vm.toggleShuffle()
                            vm.playQueue(matches.shuffled(), 0)
                            onOpenNowPlaying()
                        }
                    }
                    .padding(horizontal = 18.dp, vertical = 12.dp),
            ) {
                Text(
                    m.key,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                )
            }
        }
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        color = Color.White,
        fontSize = 19.sp,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(start = 22.dp, top = 22.dp, bottom = 10.dp),
    )
}

@Composable
private fun CardRow(items: List<Track>, vm: PlayerViewModel, onOpenNowPlaying: () -> Unit, queue: List<Track>) {
    val haptics = rememberHaptics()
    LazyRow(
        contentPadding = PaddingValues(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        items(items, key = { it.id }) { t ->
            val art = vm.artFor(t)
            Column(
                Modifier
                    .width(150.dp)
                    .clip(RoundedCornerShape(18.dp))
                    // Glass-morphism: translucent surface + hairline border. Real backdrop
                    // blur isn't free in Compose, so we lean on a low-alpha gradient instead.
                    .background(
                        Brush.verticalGradient(listOf(Color(0x1FFFFFFF), Color(0x0AFFFFFF))),
                    )
                    .border(1.dp, Color(0x22FFFFFF), RoundedCornerShape(18.dp))
                    .clickable {
                        haptics.light()
                        val i = queue.indexOfFirst { it.id == t.id }.coerceAtLeast(0)
                        vm.playQueue(queue, i)
                        onOpenNowPlaying()
                    }
                    .padding(8.dp),
            ) {
                Box(
                    Modifier
                        .size(138.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Brush.linearGradient(ArtGradient)),
                ) {
                    if (art != null) {
                        AsyncImage(
                            model = art,
                            contentDescription = null,
                            modifier = Modifier.fillMaxSize(),
                            contentScale = ContentScale.Crop,
                        )
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text(
                    t.title,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    t.artist,
                    color = TextDim,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

