package com.nocturne.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocturne.data.Track

/** The tab that lists every song on the device, with a search box on top. */
@Composable
fun SongsScreen(vm: PlayerViewModel, onOpenNowPlaying: () -> Unit) {
    val s = LocalStrings.current
    var query by remember { mutableStateOf("") }
    var contextTrack by remember { mutableStateOf<Track?>(null) }
    // Case-insensitive substring match across title/artist/album. Recomputes only when the
    // query or the library changes; key on length first to avoid re-filtering on identical input.
    val filtered by remember(vm.tracks, query) {
        derivedStateOf {
            val q = query.trim().lowercase()
            if (q.isEmpty()) vm.tracks
            else vm.tracks.filter {
                it.title.lowercase().contains(q) ||
                    it.artist.lowercase().contains(q) ||
                    it.album.lowercase().contains(q)
            }
        }
    }
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(
            s.songsTitle,
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 6.dp),
        )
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
            modifier = Modifier.fillMaxWidth().padding(horizontal = 18.dp, vertical = 6.dp),
        )

        if (vm.tracks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(s.noMusicFound, color = TextFaint, fontSize = 15.sp)
            }
        } else if (filtered.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(s.noResults, color = TextFaint, fontSize = 14.sp)
            }
        } else {
            val curId = vm.current?.id
            LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                itemsIndexed(filtered, key = { _, t -> t.id }) { i, t ->
                    TrackRow(
                        track = t,
                        active = t.id == curId,
                        playing = vm.isPlaying,
                        art = vm.artFor(t),
                        onLongClick = { contextTrack = t },
                        onClick = {
                            vm.playQueue(filtered, i)
                            onOpenNowPlaying()
                        },
                    )
                }
            }
        }
    }
    contextTrack?.let {
        TrackContextSheetPublic(vm, it, currentPlaylistId = null) { contextTrack = null }
    }
}
