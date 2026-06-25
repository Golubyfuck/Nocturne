package com.nocturne.ui

import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Lightweight onboarding overlay shown only on the very first launch. Three tap-to-advance
 * cards introduce the four tabs, the sound features, and the privacy stance. After the user
 * dismisses or finishes, a SharedPreference flag suppresses it forever.
 *
 * Designed to be drawn ON TOP of the main UI (overlay), so the user sees the actual aurora
 * behind it — a tiny WOW moment before they get to the real chrome.
 */
private const val PREF = "nocturne"
private const val KEY_TOUR_DONE = "welcome_tour_done"

fun welcomeTourDone(context: Context): Boolean =
    context.getSharedPreferences(PREF, Context.MODE_PRIVATE).getBoolean(KEY_TOUR_DONE, false)

fun markWelcomeTourDone(context: Context) {
    context.getSharedPreferences(PREF, Context.MODE_PRIVATE).edit().putBoolean(KEY_TOUR_DONE, true).apply()
}

@Composable
fun WelcomeTourOverlay(onDone: () -> Unit) {
    val ctx = LocalContext.current
    var step by remember { mutableIntStateOf(0) }
    var visible by remember { mutableStateOf(true) }
    val s = LocalStrings.current
    val pages = listOf(
        TourPage(s.tourTitle1, s.tourBody1),
        TourPage(s.tourTitle2, s.tourBody2),
        TourPage(s.tourTitle3, s.tourBody3),
    )
    LaunchedEffect(visible) {
        if (!visible) {
            markWelcomeTourDone(ctx)
            onDone()
        }
    }
    AnimatedVisibility(
        visible = visible,
        enter = fadeIn(tween(200, easing = SineEasing)),
        exit = fadeOut(tween(200, easing = SineEasing)),
        modifier = Modifier.fillMaxSize(),
    ) {
        val page = pages[step.coerceIn(0, pages.lastIndex)]
        Box(
            Modifier
                .fillMaxSize()
                .background(Color(0xE6020208))
                // Eat all taps so the activity behind us doesn't react.
                .clickable(indication = null, interactionSource = remember { MutableInteractionSource() }) { },
            contentAlignment = Alignment.Center,
        ) {
            Aurora(
                modifier = Modifier
                    .fillMaxSize()
                    .blur(80.dp, BlurredEdgeTreatment.Unbounded),
            )
            Column(
                Modifier
                    .statusBarsPadding()
                    .fillMaxWidth()
                    .padding(36.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    "NOCTURNE",
                    color = Color.White, fontSize = 18.sp, letterSpacing = 6.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.size(40.dp))
                Text(
                    page.title,
                    color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.ExtraBold,
                )
                Spacer(Modifier.size(16.dp))
                Text(
                    page.body,
                    color = Color(0xCCFFFFFF), fontSize = 15.sp,
                )
                Spacer(Modifier.size(40.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    for (i in pages.indices) {
                        Box(
                            Modifier
                                .size(if (i == step) 22.dp else 8.dp, 8.dp)
                                .clip(CircleShape)
                                .background(if (i == step) Color.White else Color(0x55FFFFFF)),
                        )
                    }
                }
                Spacer(Modifier.size(40.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(
                        s.tourSkip,
                        color = Color(0xCCFFFFFF), fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { visible = false }
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                    )
                    Text(
                        if (step < pages.lastIndex) s.tourNext else s.tourFinish,
                        color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier
                            .clip(RoundedCornerShape(12.dp))
                            .background(Color(0x22FFFFFF))
                            .clickable {
                                if (step < pages.lastIndex) step++ else visible = false
                            }
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    )
                }
            }
        }
    }
}

private data class TourPage(val title: String, val body: String)
