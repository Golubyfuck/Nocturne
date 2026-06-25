package com.nocturne.ui

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * A single shimmer block — sized by the caller. The shimmer is a long horizontal gradient
 * that pans across the block forever, giving a "loading" feel without flashing the eye.
 */
@Composable
fun ShimmerBox(modifier: Modifier) {
    val trans = rememberInfiniteTransition(label = "shimmer")
    val x by trans.animateFloat(
        initialValue = -600f,
        targetValue = 1600f,
        animationSpec = infiniteRepeatable(tween(1400, easing = LinearEasing), RepeatMode.Restart),
        label = "x",
    )
    Box(
        modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Color(0x14FFFFFF))
            .background(
                Brush.linearGradient(
                    0f to Color.Transparent,
                    0.45f to Color(0x22FFFFFF),
                    0.55f to Color(0x33FFFFFF),
                    1f to Color.Transparent,
                    start = Offset(x, 0f),
                    end = Offset(x + 600f, 0f),
                ),
            ),
    )
}

/** A few stacked shimmer rows that look like a TrackRow list before it loads. */
@Composable
fun TrackListSkeleton(rows: Int = 6, modifier: Modifier = Modifier) {
    Column(modifier.padding(horizontal = 12.dp)) {
        repeat(rows) {
            Row(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                ShimmerBox(Modifier.size(50.dp))
                Spacer(Modifier.width(12.dp))
                Column {
                    ShimmerBox(Modifier.width(160.dp).height(14.dp))
                    Spacer(Modifier.height(8.dp))
                    ShimmerBox(Modifier.width(100.dp).height(11.dp))
                }
            }
        }
    }
}

/** Convenience: a single shimmer rectangle with a fixed size. */
@Composable
fun ShimmerRect(width: Dp, height: Dp, modifier: Modifier = Modifier) {
    ShimmerBox(modifier.size(width, height))
}
