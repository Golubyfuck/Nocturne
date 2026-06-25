package com.nocturne.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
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
import com.nocturne.data.ArtistInfo
import com.nocturne.data.ArtistRepo
import com.nocturne.data.Track
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/** Artist page: fading portrait + name, "more"-expandable bio, horizontal album shelf, then songs. */
@Composable
fun ArtistPage(
    vm: PlayerViewModel,
    name: String,
    tracks: List<Track>,
    onBack: () -> Unit,
    onOpenNowPlaying: () -> Unit,
    onOpenAlbum: (String, String, List<Track>) -> Unit,
) {
    val context = LocalContext.current
    var info by remember(name) { mutableStateOf<ArtistInfo?>(null) }
    var loading by remember(name) { mutableStateOf(true) }
    var expanded by remember(name) { mutableStateOf(false) }
    LaunchedEffect(name) {
        val cached = withContext(Dispatchers.IO) { ArtistRepo.cached(context, name) }
        if (cached != null) {
            info = cached
            loading = false
        } else {
            loading = true
            info = withContext(Dispatchers.IO) { ArtistRepo.fetch(context, name) }
            loading = false
        }
    }

    val albums = remember(tracks, vm.extraCovers) {
        tracks.groupBy { it.album.ifBlank { "Unknown Album" } }
            .map { (k, v) ->
                val art: Any? = v.firstOrNull { it.albumArtUri != null }?.albumArtUri
                    ?: v.firstNotNullOfOrNull { vm.artFor(it) }
                Triple(k, art, v)
            }
            .sortedBy { it.first.lowercase() }
    }
    val curId = vm.current?.id

    Box(Modifier.fillMaxSize().background(Bg0)) {
        LazyColumn(Modifier.fillMaxSize()) {
            item { PhotoHeader(name, info?.imagePath) }
            info?.bio?.takeIf { it.isNotBlank() }?.let { bio ->
                item { ExpandableInfo(bio, expanded) { expanded = !expanded } }
            }
            if (albums.size > 1) {
                item { SectionLabel("Albums") }
                item {
                    LazyRow(contentPadding = PaddingValues(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(albums, key = { it.first }) { (album, art, albumTracks) ->
                            AlbumCard(album, art) { onOpenAlbum(album, name, albumTracks) }
                        }
                    }
                }
            }
            item { SectionLabel("Songs") }
            itemsIndexed(tracks, key = { _, t -> t.id }) { i, t ->
                Box(Modifier.padding(horizontal = 12.dp)) {
                    TrackRow(t, active = t.id == curId, playing = vm.isPlaying, art = vm.artFor(t)) {
                        vm.playQueue(tracks, i)
                        onOpenNowPlaying()
                    }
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
}

@Composable
private fun PhotoHeader(name: String, imagePath: String?) {
    Box(Modifier.fillMaxWidth().height(380.dp)) {
        if (imagePath != null) {
            AsyncImage(model = File(imagePath), contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize().background(Brush.linearGradient(ArtGradient)))
        }
        Box(Modifier.fillMaxSize().background(Brush.verticalGradient(0f to Color.Transparent, 0.5f to Color.Transparent, 1f to Bg0)))
        Text(
            name, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold,
            maxLines = 2, overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp),
        )
    }
}

@Composable
private fun AlbumCard(album: String, art: Any?, onClick: () -> Unit) {
    Column(Modifier.width(130.dp).clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(4.dp)) {
        ArtThumb(art, 122.dp, 12.dp)
        Spacer(Modifier.height(6.dp))
        Text(album, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 22.dp, top = 14.dp, bottom = 6.dp))
}
