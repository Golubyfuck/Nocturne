package com.nocturne.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** The flat "List" tab — every song on the device. */
@Composable
fun SongsScreen(vm: PlayerViewModel, onOpenNowPlaying: () -> Unit) {
    Column(Modifier.fillMaxSize().statusBarsPadding()) {
        Text(
            "Songs",
            color = Color.White,
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 10.dp),
        )
        if (vm.tracks.isEmpty()) {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("No music found on this device", color = TextFaint, fontSize = 15.sp)
            }
        } else {
            val curId = vm.current?.id
            LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                itemsIndexed(vm.tracks, key = { _, t -> t.id }) { i, t ->
                    TrackRow(t, active = t.id == curId, playing = vm.isPlaying) {
                        vm.play(i)
                        onOpenNowPlaying()
                    }
                }
            }
        }
    }
}
