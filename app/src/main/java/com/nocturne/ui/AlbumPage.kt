package com.nocturne.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nocturne.data.AlbumInfo
import com.nocturne.data.AlbumRepo
import com.nocturne.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Album page: big cover, album-colored backdrop, a "more"-expandable blurb, and art-less song rows. */
@Composable
fun AlbumPage(vm: PlayerViewModel, album: String, artist: String, tracks: List<Track>, onBack: () -> Unit, onOpenNowPlaying: () -> Unit) {
    val context = LocalContext.current
    val str = LocalStrings.current
    val localArt = remember(tracks) { tracks.firstOrNull { it.albumArtUri != null }?.albumArtUri }
    var info by remember(album, artist) { mutableStateOf<AlbumInfo?>(null) }
    var loading by remember(album, artist) { mutableStateOf(true) }
    var bulkAddOpen by remember { mutableStateOf(false) }
    val trackIds = remember(tracks) { tracks.map { it.id } }
    val albumLiked = remember(vm.likedIds, trackIds) { trackIds.isNotEmpty() && trackIds.all { it in vm.likedIds } }
    LaunchedEffect(album, artist) {
        val cached = withContext(Dispatchers.IO) { AlbumRepo.cached(context, album, artist) }
        if (cached != null) {
            info = cached
            loading = false
        } else {
            loading = true
            info = withContext(Dispatchers.IO) { AlbumRepo.fetch(context, album, artist, needCover = localArt == null) }
            loading = false
        }
    }
    val cover: Any? = localArt ?: info?.coverPath?.let { File(it) }
    val curId = vm.current?.id
    var expanded by remember(album) { mutableStateOf(false) }

    Box(Modifier.fillMaxSize().background(Bg0)) {
        if (cover != null) {
            AsyncImage(cover, null, Modifier.fillMaxSize().blur(80.dp).alpha(0.45f), contentScale = ContentScale.Crop)
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0x66000000), Color(0xCC08080C), Bg0))))

        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Column(Modifier.fillMaxWidth().statusBarsPadding().padding(top = 48.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Box(Modifier.size(220.dp).clip(RoundedCornerShape(18.dp)).background(Brush.linearGradient(ArtGradient))) {
                        if (cover != null) AsyncImage(cover, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                    }
                    Spacer(Modifier.height(16.dp))
                    Text(album, color = Color.White, fontSize = 24.sp, fontWeight = FontWeight.ExtraBold, maxLines = 2, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(horizontal = 22.dp))
                    Text(artist, color = TextDim, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(top = 2.dp))
                    Spacer(Modifier.height(10.dp))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            if (albumLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            str.likeAlbum,
                            tint = if (albumLiked) Color(0xFFFF5C8A) else Color.White,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0x18FFFFFF))
                                .clickable {
                                    if (albumLiked) {
                                        for (id in trackIds) vm.toggleLike(id) // already-liked → unlike toggles them off
                                    } else {
                                        vm.addAllToPlaylist(com.nocturne.data.PlaylistsStore.LIKED_ID, trackIds)
                                    }
                                }
                                .padding(10.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Icon(
                            Icons.AutoMirrored.Rounded.PlaylistAdd, str.addAlbumToPlaylist,
                            tint = Color.White,
                            modifier = Modifier
                                .size(44.dp)
                                .clip(CircleShape)
                                .background(Color(0x18FFFFFF))
                                .clickable { bulkAddOpen = true }
                                .padding(10.dp),
                        )
                    }
                    val desc = info?.description
                    if (!desc.isNullOrBlank()) {
                        ExpandableInfo(desc, expanded) { expanded = !expanded }
                    }
                    Spacer(Modifier.height(8.dp))
                }
            }
            itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
                AlbumSongRow(i + 1, t, active = t.id == curId, playing = vm.isPlaying) {
                    vm.playQueue(tracks, i)
                    onOpenNowPlaying()
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }

        Icon(
            Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White,
            modifier = Modifier.statusBarsPadding().padding(8.dp).size(38.dp).clip(CircleShape).background(Color(0x55000000)).clickable { onBack() }.padding(7.dp),
        )
        if (loading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth().statusBarsPadding(), color = Color.White, trackColor = Color(0x33FFFFFF))
        }
    }
    if (bulkAddOpen) {
        AddTracksToPlaylistDialog(vm = vm, trackIds = trackIds, onDismiss = { bulkAddOpen = false })
    }
}

@Composable
private fun AlbumSongRow(number: Int, t: Track, active: Boolean, playing: Boolean, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onClick() }.padding(horizontal = 22.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("$number", color = TextFaint, fontSize = 14.sp, modifier = Modifier.width(28.dp))
        Text(
            t.title, color = Color.White, fontSize = 15.sp,
            fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(10.dp))
        if (active) PlayingBars(playing) else Text(fmtTime(t.durationMs), color = TextFaint, fontSize = 12.sp)
    }
}

/** Truncated info with a "more"/"less" toggle revealing the full article. */
@Composable
fun ExpandableInfo(text: String, expanded: Boolean, onToggle: () -> Unit) {
    Column(Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp)) {
        Text(
            text,
            color = TextDim,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            maxLines = if (expanded) Int.MAX_VALUE else 3,
            overflow = TextOverflow.Ellipsis,
        )
        Text(
            if (expanded) "less" else "more",
            color = Color.White,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 6.dp)
                .clip(RoundedCornerShape(6.dp))
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { onToggle() }
                .padding(vertical = 2.dp),
        )
    }
}
