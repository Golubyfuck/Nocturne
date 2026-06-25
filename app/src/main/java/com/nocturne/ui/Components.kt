package com.nocturne.ui

import android.net.Uri
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nocturne.data.Track

/** Album-art thumbnail with a neutral gradient placeholder. Accepts Uri, File or any Coil model. */
@Composable
fun ArtThumb(model: Any?, size: Dp, corner: Dp) {
    Box(Modifier.size(size).clip(RoundedCornerShape(corner)).background(Brush.linearGradient(ArtGradient))) {
        if (model != null) {
            AsyncImage(model = model, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        }
    }
}

/** Animated "now playing" equalizer bars. Bars bounce on a sine curve while playing, freeze when paused. */
@Composable
fun PlayingBars(playing: Boolean, modifier: Modifier = Modifier, color: Color = Color.White) {
    val trans = rememberInfiniteTransition(label = "eq")
    val durations = intArrayOf(620, 470, 700, 540)
    val mins = floatArrayOf(0.30f, 0.50f, 0.25f, 0.42f)
    Row(modifier.height(18.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(2.5.dp)) {
        for (i in 0 until 4) {
            val anim by trans.animateFloat(
                initialValue = mins[i],
                targetValue = 1f,
                animationSpec = infiniteRepeatable(tween(durations[i], easing = SineEasing), RepeatMode.Reverse),
                label = "bar$i",
            )
            val frac = if (playing) anim else 0.35f
            Box(Modifier.width(3.dp).fillMaxHeight(frac).clip(RoundedCornerShape(2.dp)).background(color))
        }
    }
}

/** A single track row: art + title/artist, with an animated indicator when it's the current track. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun TrackRow(
    track: Track,
    active: Boolean,
    playing: Boolean,
    art: Any? = track.albumArtUri,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
) {
    val haptics = rememberHaptics()
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .combinedClickable(
                onClick = {
                    haptics.light()
                    onClick()
                },
                onLongClick = onLongClick?.let { lc -> { haptics.strong(); lc() } },
            )
            .padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtThumb(art, 50.dp, 9.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(
                track.title,
                color = Color.White,
                fontSize = 15.sp,
                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(track.artist, color = TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Spacer(Modifier.width(10.dp))
        if (active) {
            PlayingBars(playing, Modifier.padding(end = 2.dp))
        } else {
            Text(fmtTime(track.durationMs), color = TextFaint, fontSize = 12.sp)
        }
    }
}
