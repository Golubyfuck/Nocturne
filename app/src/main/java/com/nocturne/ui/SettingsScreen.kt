package com.nocturne.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocturne.audio.AUDIO_FREQS
import com.nocturne.audio.EqBand
import com.nocturne.data.EqPresets

private val GRAPHIC_FREQS = EqPresets.Bands

private fun freqLabel(hz: Double): String = if (hz >= 1000) "${(hz / 1000).toInt()}k" else "${hz.toInt()}"

@Composable
fun SettingsScreen(vm: PlayerViewModel) {
    val str = LocalStrings.current
    val landscape = isLandscape()
    // Helper blocks so the same content composes into a single column in portrait or two
    // columns in landscape.
    val leftBlocks: @Composable ColumnScope.() -> Unit = {
        PresetsCard(vm); Spacer(Modifier.padding(8.dp))
        CustomPresetsCard(vm); Spacer(Modifier.padding(8.dp))
        MacrosCard(vm); Spacer(Modifier.padding(8.dp))
        AbCompareCard(vm); Spacer(Modifier.padding(8.dp))
        CrossfadeCard(vm); Spacer(Modifier.padding(8.dp))
        MonoMixBlock(vm); Spacer(Modifier.padding(8.dp))
    }
    val rightBlocks: @Composable ColumnScope.() -> Unit = {
        EqualizerBlock(vm); Spacer(Modifier.padding(8.dp))
        HearingBlock(vm); Spacer(Modifier.padding(30.dp))
    }

    if (landscape) {
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text(
                str.soundTitle,
                color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold,
                modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 12.dp),
            )
            Row(Modifier.fillMaxWidth().fillMaxHeight()) {
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 22.dp, end = 11.dp),
                ) { leftBlocks() }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 11.dp, end = 22.dp),
                ) { rightBlocks() }
            }
        }
        return
    }

    Column(Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(horizontal = 22.dp)) {
        Text(str.soundTitle, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 16.dp))
        leftBlocks()
        rightBlocks()
    }
}

@Composable
private fun MonoMixBlock(vm: PlayerViewModel) {
    val str = LocalStrings.current
    val s = vm.dspSettings
    SectionHeader(str.monoMix, s.monoMix) { vm.setMonoMix(it) }
    Text(str.monoMixDesc, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 12.dp))
}

@Composable
private fun EqualizerBlock(vm: PlayerViewModel) {
    val str = LocalStrings.current
    val s = vm.dspSettings
    SectionHeader(str.equalizer, s.eqEnabled) { vm.setEqEnabled(it) }
    Labeled("${str.preamp} ${fmtDb(s.preampDB)}") {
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
}

@Composable
private fun HearingBlock(vm: PlayerViewModel) {
    val str = LocalStrings.current
    val s = vm.dspSettings
    SectionHeader(str.hearingCompensator, s.hearing.enabled) { vm.setHearingEnabled(it) }
    Text(str.hearingDescription, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))
    Row(Modifier.fillMaxWidth().padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(str.strength, color = TextDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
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
        Text(str.left, color = TextFaint, fontSize = 11.sp, modifier = Modifier.weight(1f))
        Spacer(Modifier.width(12.dp))
        Text(str.right, color = TextFaint, fontSize = 11.sp, modifier = Modifier.weight(1f))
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
}

@Composable
private fun PresetsCard(vm: PlayerViewModel) {
    val str = LocalStrings.current
    Card {
        SectionTitle(str.eqPresets)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            items(EqPresets.Builtin) { p ->
                val matches = vm.currentEqGains() == p.gains
                Chip(p.name, matches) { vm.applyEqPresetGains(p.gains) }
            }
        }
    }
}

@Composable
private fun CustomPresetsCard(vm: PlayerViewModel) {
    val str = LocalStrings.current
    var showSaveDialog by remember { mutableStateOf(false) }
    var newName by remember { mutableStateOf("") }
    val presets = vm.customPresets()
    Card {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth().padding(bottom = 10.dp)) {
            Text(str.customPresets, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
            Button(onClick = { newName = ""; showSaveDialog = true }) { Text(str.savePreset) }
        }
        if (presets.isEmpty()) {
            Text("—", color = TextFaint, fontSize = 13.sp)
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(presets.keys.toList()) { name ->
                    val gains = presets[name] ?: return@items
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Chip(name, vm.currentEqGains() == gains) { vm.applyEqPresetGains(gains) }
                        Spacer(Modifier.width(4.dp))
                        Text(
                            "×", color = TextDim, fontSize = 16.sp,
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { vm.deleteCustomPreset(name) }
                                .padding(horizontal = 6.dp, vertical = 2.dp),
                        )
                    }
                }
            }
        }
    }
    if (showSaveDialog) {
        AlertDialog(
            onDismissRequest = { showSaveDialog = false },
            containerColor = Color(0xFF14141A),
            title = { Text(str.savePreset, color = Color.White, fontWeight = FontWeight.Bold) },
            text = {
                OutlinedTextField(
                    value = newName, onValueChange = { newName = it.take(24) },
                    singleLine = true,
                    placeholder = { Text(str.presetName, color = TextFaint) },
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color.White,
                        unfocusedBorderColor = Color(0x33FFFFFF),
                        focusedContainerColor = Color(0x0DFFFFFF),
                        unfocusedContainerColor = Color(0x0DFFFFFF),
                        cursorColor = Color.White,
                    ),
                )
            },
            confirmButton = {
                TextButton(onClick = { vm.saveCustomPreset(newName); showSaveDialog = false }) { Text(str.savePreset, color = Color.White) }
            },
            dismissButton = { TextButton(onClick = { showSaveDialog = false }) { Text(str.cancel, color = TextDim) } },
        )
    }
}

@Composable
private fun MacrosCard(vm: PlayerViewModel) {
    val str = LocalStrings.current
    // Bass = average of 60+150 Hz bands; Treble = average of 6k+15k Hz bands.
    val cur = vm.currentEqGains()
    val bass = ((cur[0] + cur[1]) / 2.0).toFloat()
    val treble = ((cur[5] + cur[6]) / 2.0).toFloat()
    Card {
        SectionTitle("${str.bass} / ${str.treble}")
        Text("${str.bass}: ${fmtDb(bass.toDouble())}", color = TextDim, fontSize = 12.sp)
        Slider(
            value = bass, valueRange = -12f..12f,
            onValueChange = { v ->
                val g = cur.toMutableList()
                g[0] = v.toDouble(); g[1] = v.toDouble()
                vm.applyEqPresetGains(g)
            },
            colors = whiteSlider(),
        )
        Spacer(Modifier.padding(4.dp))
        Text("${str.treble}: ${fmtDb(treble.toDouble())}", color = TextDim, fontSize = 12.sp)
        Slider(
            value = treble, valueRange = -12f..12f,
            onValueChange = { v ->
                val g = cur.toMutableList()
                g[5] = v.toDouble(); g[6] = v.toDouble()
                vm.applyEqPresetGains(g)
            },
            colors = whiteSlider(),
        )
    }
}

@Composable
private fun CrossfadeCard(vm: PlayerViewModel) {
    val str = LocalStrings.current
    Card {
        SectionTitle(str.crossfade)
        Text(str.crossfadeDesc, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        val cur = vm.crossfadeSec
        Slider(
            value = cur.toFloat(),
            onValueChange = { vm.applyCrossfadeSec(it.toInt()) },
            valueRange = 0f..8f,
            steps = 7,
            colors = whiteSlider(),
        )
        Text(
            if (cur == 0) str.crossfadeOff else str.crossfadeSec.format(cur),
            color = TextDim, fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun AbCompareCard(vm: PlayerViewModel) {
    val str = LocalStrings.current
    val active = vm.abPrevious != null
    Card {
        SectionTitle(str.abCompare)
        Text(if (active) str.abComparing else str.abComparingDesc, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        Button(onClick = { vm.toggleAbCompare() }) {
            Text(if (active) "A" else "B")
        }
    }
}

@Composable
private fun Card(content: @Composable () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0x12FFFFFF))
            .padding(16.dp),
    ) { content() }
}

@Composable
private fun SectionTitle(text: String) {
    Text(text, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 10.dp))
}

@Composable
private fun Chip(label: String, active: Boolean, onClick: () -> Unit) {
    val bg = if (active) Color.White else Color(0x18FFFFFF)
    val fg = if (active) Color(0xFF111111) else Color.White
    Text(
        label,
        color = fg, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 14.dp, vertical = 8.dp),
    )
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
