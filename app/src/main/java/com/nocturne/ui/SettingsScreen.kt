package com.nocturne.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocturne.audio.AUDIO_FREQS
import com.nocturne.audio.EqBand
import com.nocturne.data.AlbumRepo
import com.nocturne.data.ArtistRepo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val GRAPHIC_FREQS = listOf(60.0, 150.0, 400.0, 1000.0, 2400.0, 6000.0, 15000.0)

private fun freqLabel(hz: Double): String = if (hz >= 1000) "${(hz / 1000).toInt()}k" else "${hz.toInt()}"

@Composable
fun SettingsScreen(vm: PlayerViewModel) {
    val s = vm.dspSettings
    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text("Settings", color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 16.dp))

        // ---- Equalizer ----
        SectionHeader("Equalizer", s.eqEnabled) { vm.setEqEnabled(it) }
        Labeled("Preamp ${fmtDb(s.preampDB)}") {
            Slider(value = s.preampDB.toFloat(), onValueChange = { vm.setPreamp(it.toDouble()) }, valueRange = -12f..12f, colors = whiteSlider())
        }
        GRAPHIC_FREQS.forEach { f ->
            val gain = s.bands.firstOrNull { it.freq == f }?.gainDB ?: 0.0
            Labeled("${freqLabel(f)}Hz   ${fmtDb(gain)}") {
                Slider(
                    value = gain.toFloat(),
                    onValueChange = { v -> vm.setBands(buildGraphic(s.bands, f, v.toDouble())) },
                    valueRange = -12f..12f,
                    colors = whiteSlider(),
                )
            }
        }

        Spacer(Modifier.padding(8.dp))

        // ---- Hearing compensator ----
        SectionHeader("Hearing Compensator", s.hearing.enabled) { vm.setHearingEnabled(it) }
        Text(
            "Per-ear boost using the half-gain rule (clamped, limited). Set your dB of loss per ear.",
            color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp),
        )
        Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text("Strength", color = TextDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
            NumField(
                value = s.hearing.strength * 100,
                suffix = "%",
                max = 100,
                onChange = { vm.setHearingStrength((it / 100.0).coerceIn(0.0, 1.0)) },
                modifier = Modifier.width(120.dp),
            )
        }
        Row(Modifier.fillMaxWidth().padding(top = 8.dp, bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
            Spacer(Modifier.width(52.dp))
            Text("LEFT", color = TextFaint, fontSize = 11.sp, modifier = Modifier.weight(1f))
            Spacer(Modifier.width(12.dp))
            Text("RIGHT", color = TextFaint, fontSize = 11.sp, modifier = Modifier.weight(1f))
        }
        AUDIO_FREQS.forEachIndexed { i, f ->
            Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(freqLabel(f), color = TextDim, fontSize = 13.sp, modifier = Modifier.width(52.dp))
                NumField(
                    value = s.hearing.left.getOrElse(i) { 0.0 },
                    suffix = "dB",
                    max = 120,
                    onChange = { vm.setHearingLoss("left", i, it) },
                    modifier = Modifier.weight(1f),
                )
                Spacer(Modifier.width(12.dp))
                NumField(
                    value = s.hearing.right.getOrElse(i) { 0.0 },
                    suffix = "dB",
                    max = 120,
                    onChange = { vm.setHearingLoss("right", i, it) },
                    modifier = Modifier.weight(1f),
                )
            }
        }

        InfoSection(vm)
        Spacer(Modifier.padding(30.dp))
    }
}

@Composable
private fun InfoSection(vm: PlayerViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var status by remember { mutableStateOf<String?>(null) }
    var busy by remember { mutableStateOf(false) }

    Spacer(Modifier.padding(8.dp))
    Text("Artist & Album Info", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 6.dp))
    Text(
        "Download photos, covers and bios for every artist & album so they show offline, or clear the cache.",
        color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp),
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(
            enabled = !busy,
            onClick = {
                busy = true
                status = "Starting…"
                scope.launch {
                    val tracks = vm.tracks
                    val artists = tracks.map { it.artist }.filter { it.isNotBlank() && it != "Unknown artist" }.distinct()
                    val albums = tracks.groupBy { it.album.ifBlank { "Unknown Album" } }
                        .filter { it.key != "Unknown Album" }
                        .map { (album, ts) -> Triple(album, ts.first().artist, ts.any { it.albumArtUri != null }) }
                    val total = artists.size + albums.size
                    var done = 0
                    for (a in artists) {
                        status = "Downloading ${++done}/$total…"
                        withContext(Dispatchers.IO) { ArtistRepo.fetch(context, a) }
                    }
                    for ((album, artist, hasArt) in albums) {
                        status = "Downloading ${++done}/$total…"
                        withContext(Dispatchers.IO) { AlbumRepo.fetch(context, album, artist, needCover = !hasArt) }
                    }
                    status = "Downloaded info for $total items"
                    busy = false
                }
            },
        ) { Text(if (busy) "Downloading…" else "Download all") }

        Button(
            enabled = !busy,
            onClick = {
                File(context.filesDir, "artists").deleteRecursively()
                File(context.filesDir, "albums").deleteRecursively()
                status = "Cleared cached info"
            },
        ) { Text("Clear all") }
    }
    status?.let { Text(it, color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
}

private fun buildGraphic(current: List<EqBand>, freq: Double, gain: Double): List<EqBand> =
    GRAPHIC_FREQS.map { f ->
        val g = if (f == freq) gain else current.firstOrNull { it.freq == f }?.gainDB ?: 0.0
        EqBand("peak", f, g, 1.41)
    }

private fun fmtDb(db: Double): String = (if (db > 0) "+" else "") + "%.1f dB".format(db)

@Composable
private fun SectionHeader(title: String, enabled: Boolean, onToggle: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(title, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
        Switch(
            checked = enabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(checkedThumbColor = Color(0xFF111111), checkedTrackColor = Color.White, uncheckedTrackColor = Color(0x22FFFFFF)),
        )
    }
}

@Composable
private fun Labeled(label: String, content: @Composable () -> Unit) {
    Column(Modifier.padding(vertical = 2.dp)) {
        Text(label, color = TextDim, fontSize = 12.sp)
        content()
    }
}

@Composable
private fun whiteSlider() = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color(0x33FFFFFF))

/** Compact numeric (integer) entry field used for hearing-loss dB and strength %. */
@Composable
private fun NumField(value: Double, suffix: String, max: Int, onChange: (Double) -> Unit, modifier: Modifier = Modifier) {
    var text by remember { mutableStateOf(if (value <= 0.0) "" else value.toInt().toString()) }
    OutlinedTextField(
        value = text,
        onValueChange = { raw ->
            val n = raw.filter { it.isDigit() }.take(3).toIntOrNull()?.coerceAtMost(max)
            text = n?.toString() ?: ""
            onChange((n ?: 0).toDouble())
        },
        singleLine = true,
        suffix = { Text(suffix, color = TextFaint, fontSize = 11.sp) },
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.White,
            unfocusedBorderColor = Color(0x33FFFFFF),
            focusedContainerColor = Color(0x0DFFFFFF),
            unfocusedContainerColor = Color(0x0DFFFFFF),
            cursorColor = Color.White,
        ),
        modifier = modifier,
    )
}
