package com.nocturne.ui

import android.content.Context
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.nocturne.data.AlbumRepo
import com.nocturne.data.ArtistRepo
import com.nocturne.data.LyricsRepo
import com.nocturne.data.ProfileStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun Account(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val landscape = isLandscape()
    if (landscape) {
        // Two-column landscape: profile + identity on the left, settings/data on the right.
        Column(Modifier.fillMaxSize().statusBarsPadding()) {
            Text(
                s.accountTitle,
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
                ) {
                    AvatarBlock(vm); Spacer(Modifier.size(20.dp))
                    NameField(vm); Spacer(Modifier.size(18.dp))
                    StatsCard(vm); Spacer(Modifier.size(14.dp))
                    StreakCard(vm); Spacer(Modifier.size(14.dp))
                    TopArtistsCard(vm); Spacer(Modifier.size(14.dp))
                    TopAlbumsCard(vm); Spacer(Modifier.size(14.dp))
                    YearSoFarCard(vm); Spacer(Modifier.size(40.dp))
                }
                Column(
                    Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(start = 11.dp, end = 22.dp),
                ) {
                    ThemeCard(vm); Spacer(Modifier.size(14.dp))
                    AccentCard(vm); Spacer(Modifier.size(14.dp))
                    FontCard(vm); Spacer(Modifier.size(14.dp))
                    SleepCard(vm); Spacer(Modifier.size(14.dp))
                    SafetyCard(vm); Spacer(Modifier.size(14.dp))
                    LanguageCard(vm); Spacer(Modifier.size(14.dp))
                    DataCard(vm); Spacer(Modifier.size(14.dp))
                    ListenWithMeCard(vm); Spacer(Modifier.size(14.dp))
                    CustomGreetingCard(vm); Spacer(Modifier.size(14.dp))
                    AboutCard(); Spacer(Modifier.size(40.dp))
                }
            }
        }
        return
    }
    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp),
    ) {
        Text(
            s.accountTitle,
            color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(top = 16.dp, bottom = 16.dp),
        )

        AvatarBlock(vm)
        Spacer(Modifier.size(20.dp))

        NameField(vm)
        Spacer(Modifier.size(18.dp))

        StatsCard(vm)
        Spacer(Modifier.size(14.dp))

        StreakCard(vm)
        Spacer(Modifier.size(14.dp))

        TopArtistsCard(vm)
        Spacer(Modifier.size(14.dp))

        TopAlbumsCard(vm)
        Spacer(Modifier.size(14.dp))

        YearSoFarCard(vm)
        Spacer(Modifier.size(14.dp))

        ThemeCard(vm)
        Spacer(Modifier.size(14.dp))

        AccentCard(vm)
        Spacer(Modifier.size(14.dp))

        FontCard(vm)
        Spacer(Modifier.size(14.dp))

        SleepCard(vm)
        Spacer(Modifier.size(14.dp))

        SafetyCard(vm)
        Spacer(Modifier.size(14.dp))

        LanguageCard(vm)
        Spacer(Modifier.size(14.dp))

        DataCard(vm)
        Spacer(Modifier.size(14.dp))

        ListenWithMeCard(vm)
        Spacer(Modifier.size(14.dp))

        CustomGreetingCard(vm)
        Spacer(Modifier.size(14.dp))

        AboutCard()
        Spacer(Modifier.size(40.dp))
    }
}

@Composable
private fun AvatarBlock(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val ctx = LocalContext.current
    val name = vm.profile.name.trim().ifBlank { s.anonymousListener }
    val initial = name.firstOrNull()?.uppercaseChar()?.toString() ?: "?"
    val avatarPath = vm.profile.avatarPath
    val pickLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia(),
    ) { uri: Uri? ->
        if (uri != null) {
            val copied = copyAvatarToFiles(ctx, uri)
            if (copied != null) vm.setAvatarFromCopy(copied)
        }
    }
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(
            Modifier
                .size(76.dp)
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(Color(0xFF7A2BFF), Color(0xFFFF3D81))))
                .clickable {
                    pickLauncher.launch(
                        androidx.activity.result.PickVisualMediaRequest(
                            ActivityResultContracts.PickVisualMedia.ImageOnly,
                        ),
                    )
                },
            contentAlignment = Alignment.Center,
        ) {
            if (avatarPath != null) {
                AsyncImage(
                    model = File(avatarPath),
                    contentDescription = s.avatar,
                    modifier = Modifier.fillMaxSize().clip(CircleShape),
                    contentScale = ContentScale.Crop,
                )
            } else {
                Text(initial, color = Color.White, fontSize = 32.sp, fontWeight = FontWeight.ExtraBold)
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Nocturne", color = TextDim, fontSize = 13.sp, letterSpacing = 2.sp, fontWeight = FontWeight.SemiBold)
        }
        if (avatarPath != null) {
            Text(
                s.avatarRemove, color = TextDim, fontSize = 13.sp, fontWeight = FontWeight.SemiBold,
                modifier = Modifier
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { vm.setAvatarFromCopy(null) }
                    .padding(horizontal = 10.dp, vertical = 6.dp),
            )
        }
    }
}

private fun copyAvatarToFiles(ctx: Context, uri: Uri): String? {
    return runCatching {
        val dir = File(ctx.filesDir, "profile").apply { if (!exists()) mkdirs() }
        val target = File(dir, "avatar.jpg")
        ctx.contentResolver.openInputStream(uri)?.use { input ->
            target.outputStream().use { out -> input.copyTo(out) }
        }
        target.absolutePath
    }.getOrNull()
}

@Composable
private fun NameField(vm: PlayerViewModel) {
    val s = LocalStrings.current
    var text by remember(vm.profile.name) { mutableStateOf(vm.profile.name) }
    Column {
        Text(s.accountName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.size(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(40) },
                singleLine = true,
                placeholder = { Text(s.accountNameHint, color = TextFaint, fontSize = 13.sp) },
                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0x55FFFFFF),
                    unfocusedBorderColor = Color(0x22FFFFFF),
                    focusedContainerColor = Color(0x12FFFFFF),
                    unfocusedContainerColor = Color(0x0DFFFFFF),
                    cursorColor = Color.White,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Button(onClick = { vm.setProfileName(text) }, enabled = text != vm.profile.name) {
                Text(s.saveName)
            }
        }
    }
}

@Composable
private fun StatsCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val p = vm.profile
    Card {
        SectionTitle(s.accountStats)
        StatRow(s.accountListeningTime, prettyDuration(p.totalMs, s))
        StatRow(s.accountSongsPlayed, p.songsStarted.toString())
        StatRow(s.accountSongsCompleted, p.songsCompleted.toString())
        StatRow(s.accountSessions, p.sessionsStarted.toString())
    }
}

@Composable
private fun StreakCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val today = remember { ProfileStore.todayKey() }
    val days = remember(vm.profile.dailyMinutes, today) { ProfileStore.streakDays(vm.profile, today) }
    Card {
        SectionTitle(s.streakDays.format(days))
        // Last 14 days as little bars showing relative listening minutes.
        val daysHistory = remember(vm.profile.dailyMinutes) {
            val out = ArrayList<Pair<String, Long>>(14)
            var cursor = today
            repeat(14) {
                out.add(cursor to (vm.profile.dailyMinutes[cursor] ?: 0L))
                cursor = ProfileStore.dayBefore(cursor) ?: return@repeat
            }
            out.reversed()
        }
        val maxMs = (daysHistory.maxOfOrNull { it.second } ?: 1L).coerceAtLeast(1L)
        Row(
            Modifier.fillMaxWidth().padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom,
        ) {
            for ((_, ms) in daysHistory) {
                val frac = (ms.toFloat() / maxMs.toFloat()).coerceIn(0f, 1f)
                Box(
                    Modifier
                        .width(14.dp)
                        .size(width = 14.dp, height = (4 + 40 * frac).dp)
                        .clip(RoundedCornerShape(3.dp))
                        .background(if (ms > 0) Color(0xFF00FF87) else Color(0x33FFFFFF)),
                )
            }
        }
    }
}

@Composable
private fun TopArtistsCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val top = remember(vm.profile.artistPlays) {
        vm.profile.artistPlays.entries.sortedByDescending { it.value }.take(5)
    }
    Card {
        SectionTitle(s.topArtists)
        if (top.isEmpty()) {
            Text("—", color = TextFaint, fontSize = 13.sp)
        } else {
            for ((artist, plays) in top) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(artist, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("$plays ${s.plays}", color = TextDim, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun TopAlbumsCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val top = remember(vm.profile.albumPlays) {
        vm.profile.albumPlays.entries.sortedByDescending { it.value }.take(5)
    }
    Card {
        SectionTitle(s.topAlbums)
        if (top.isEmpty()) {
            Text("—", color = TextFaint, fontSize = 13.sp)
        } else {
            for ((album, plays) in top) {
                Row(Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
                    Text(album, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                    Text("$plays ${s.plays}", color = TextDim, fontSize = 13.sp)
                }
            }
        }
    }
}

@Composable
private fun YearSoFarCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val year = remember { java.util.Calendar.getInstance().get(java.util.Calendar.YEAR) }
    val msThisYear = remember(vm.profile.dailyMinutes) {
        vm.profile.dailyMinutes.filterKeys { it.startsWith(year.toString()) }
            .values.sum()
    }
    val daysListened = remember(vm.profile.dailyMinutes) {
        vm.profile.dailyMinutes.filterKeys { it.startsWith(year.toString()) }
            .count { it.value > 0 }
    }
    Card {
        SectionTitle("${s.yearSoFar} · $year")
        StatRow(s.accountListeningTime, prettyDuration(msThisYear, s))
        StatRow(s.accountSessions, daysListened.toString())
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ThemeCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    Card {
        SectionTitle(s.themeMode)
        // FlowRow so longer translations (e.g. Russian) wrap to the next line instead of squishing.
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Chip(s.themeMono, vm.themeMode == ThemeMode.Mono) { vm.setTheme(ThemeMode.Mono) }
            Chip(s.themeAurora, vm.themeMode == ThemeMode.AuroraTheme) { vm.setTheme(ThemeMode.AuroraTheme) }
            Chip(s.themeSunset, vm.themeMode == ThemeMode.Sunset) { vm.setTheme(ThemeMode.Sunset) }
            Chip(s.themeMidnight, vm.themeMode == ThemeMode.Midnight) { vm.setTheme(ThemeMode.Midnight) }
        }
    }
}

@Composable
private fun AccentCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    // Track HSV for the picker so dragging hue without saturation/value resets is intuitive.
    val accentArgb = (vm.accentColor.value shr 32).toInt()
    val hsv = remember(accentArgb) {
        val out = FloatArray(3)
        android.graphics.Color.colorToHSV(accentArgb, out)
        floatArrayOf(out[0], out[1], out[2])
    }
    var h by remember(accentArgb) { mutableStateOf(hsv[0]) }
    var sv by remember(accentArgb) { mutableStateOf(hsv[1]) }
    var v by remember(accentArgb) { mutableStateOf(hsv[2]) }
    val live = remember(h, sv, v) {
        Color(android.graphics.Color.HSVToColor(floatArrayOf(h, sv, v)))
    }
    Card {
        SectionTitle(s.accentColor)
        // Swatch row stays for one-tap presets.
        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            items(AccentSwatches) { c ->
                val selected = c == vm.accentColor
                Box(
                    Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(c)
                        .border(width = if (selected) 3.dp else 0.dp, color = Color.White, shape = CircleShape)
                        .clickable { vm.setAccent(c) },
                )
            }
        }
        Spacer(Modifier.size(12.dp))
        // Live colour preview swatch — shows what the sliders are dialing in.
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(live)
                    .border(2.dp, Color(0x33FFFFFF), CircleShape),
            )
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(s.accentHue, color = TextDim, fontSize = 11.sp)
                Slider(
                    value = h, valueRange = 0f..360f,
                    onValueChange = { h = it },
                    onValueChangeFinished = { vm.setAccent(live) },
                    colors = androidx.compose.material3.SliderDefaults.colors(
                        thumbColor = Color.White, activeTrackColor = live, inactiveTrackColor = Color(0x33FFFFFF),
                    ),
                )
            }
        }
        Text(s.accentSaturation, color = TextDim, fontSize = 11.sp)
        Slider(
            value = sv, valueRange = 0f..1f,
            onValueChange = { sv = it },
            onValueChangeFinished = { vm.setAccent(live) },
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = Color.White, activeTrackColor = live, inactiveTrackColor = Color(0x33FFFFFF),
            ),
        )
        Text(s.accentBrightness, color = TextDim, fontSize = 11.sp)
        Slider(
            value = v, valueRange = 0f..1f,
            onValueChange = { v = it },
            onValueChangeFinished = { vm.setAccent(live) },
            colors = androidx.compose.material3.SliderDefaults.colors(
                thumbColor = Color.White, activeTrackColor = live, inactiveTrackColor = Color(0x33FFFFFF),
            ),
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FontCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    Card {
        SectionTitle(s.fontChoice)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Chip(s.fontSans, vm.fontChoice == FontChoice.Sans) { vm.setFont(FontChoice.Sans) }
            Chip(s.fontSerif, vm.fontChoice == FontChoice.Serif) { vm.setFont(FontChoice.Serif) }
            Chip(s.fontMono, vm.fontChoice == FontChoice.Mono) { vm.setFont(FontChoice.Mono) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SleepCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val options = listOf(0, 5, 10, 15, 30, 45, 60, 90)
    Card {
        SectionTitle(s.sleepTimer)
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (m in options) {
                Chip(
                    label = if (m == 0) s.sleepOff else s.sleepMin.format(m),
                    active = vm.sleepDefaultMin == m,
                ) { vm.setSleepDefault(m) }
            }
        }
    }
}

@Composable
private fun SafetyCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    Card {
        SectionTitle(s.safetyLimiter)
        Text(s.safetyLimiterDesc, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        Slider(
            value = vm.safetyLimiter,
            onValueChange = { vm.applySafetyLimiter(it) },
            valueRange = 0.1f..1f,
            colors = SliderDefaults.colors(thumbColor = Color.White, activeTrackColor = Color.White, inactiveTrackColor = Color(0x33FFFFFF)),
        )
        Text(
            "${(vm.safetyLimiter * 100).toInt()}%",
            color = TextDim, fontSize = 12.sp,
            modifier = Modifier.padding(top = 4.dp),
        )
    }
}

@Composable
private fun LanguageCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    Card {
        SectionTitle(s.accountLanguage)
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            LangChip(label = s.english, active = vm.lang == Lang.EN) { vm.setLanguage(Lang.EN) }
            LangChip(label = s.russian, active = vm.lang == Lang.RU) { vm.setLanguage(Lang.RU) }
        }
    }
}

@Composable
private fun DataCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val requestNotif = rememberNotifPermissionRequester()
    val state = vm.downloadState
    val busy = state.busy
    val paused = state.paused
    val done = state.done
    val total = state.total
    val currentItem = state.currentItem
    val status = when (state.finishedMessage) {
        "done" -> s.downloadedItems.format(total)
        "cleared" -> s.clearedCachedInfo
        else -> null
    }

    Card {
        SectionTitle(s.accountData)
        Text(s.artistAlbumInfoDesc, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 10.dp))

        if (busy || paused || total > 0) {
            LinearProgressIndicator(
                progress = { if (total > 0) done.toFloat() / total.toFloat() else 0f },
                modifier = Modifier.fillMaxWidth().padding(bottom = 6.dp),
                color = Color.White,
                trackColor = Color(0x33FFFFFF),
            )
            Row(Modifier.fillMaxWidth().padding(bottom = 4.dp)) {
                Text("$done / $total", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                if (busy) Text(s.downloading, color = TextDim, fontSize = 12.sp)
                else if (paused) Text(s.downloadPaused, color = TextDim, fontSize = 12.sp)
            }
            currentItem?.let {
                Text(it, color = TextFaint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 8.dp))
            }
        }

        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            // Start / Pause / Resume cycle on the same button. All state lives on the VM so
            // the download keeps running even when the user navigates away from Account.
            Button(
                onClick = {
                    when {
                        busy -> vm.pauseDownload()
                        paused -> requestNotif { vm.resumeDownload() }
                        else -> requestNotif { vm.startDownloadAll() }
                    }
                },
            ) {
                Text(
                    when {
                        busy -> s.downloadPause
                        paused -> s.downloadResume
                        else -> s.downloadAll
                    },
                )
            }

            Button(
                enabled = !busy,
                onClick = { vm.clearDownloadCaches() },
            ) { Text(s.clearAll) }
        }
        status?.let { Text(it, color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp)) }
    }
}

@Composable
private fun ListenWithMeCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val ctx = LocalContext.current
    var ip by remember { mutableStateOf("") }
    var hotspot by remember { mutableStateOf<com.nocturne.data.HotspotState>(com.nocturne.data.HotspotState.Idle) }
    val hotspotMgr = remember { com.nocturne.data.LocalHotspot(ctx) }
    val localIp = remember(vm.listenHosting, hotspot) { com.nocturne.data.ListenSync.localWifiIp(ctx) }
    // LocalOnlyHotspot needs NEARBY_WIFI_DEVICES on API 33+ (or ACCESS_FINE_LOCATION on older
    // versions, which is already declared with maxSdkVersion="32" in the manifest). Request it
    // lazily — the user only triggers it by tapping "Start hotspot".
    val hotspotPermission = if (android.os.Build.VERSION.SDK_INT >= 33) {
        android.Manifest.permission.NEARBY_WIFI_DEVICES
    } else {
        android.Manifest.permission.ACCESS_FINE_LOCATION
    }
    var pendingStart by remember { mutableStateOf(false) }
    val permLauncher = rememberLauncherForActivityResult(
        contract = androidx.activity.result.contract.ActivityResultContracts.RequestPermission(),
    ) { granted ->
        if (granted && pendingStart) {
            pendingStart = false
            hotspotMgr.start { st -> hotspot = st }
        } else if (!granted) {
            pendingStart = false
            hotspot = com.nocturne.data.HotspotState.Error("permission denied")
        }
    }

    Card {
        SectionTitle(s.listenWithMe)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            // Host
            Column(Modifier.weight(1f)) {
                Text(s.listenHostDesc, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                if (vm.listenHosting) {
                    Text("${s.listenAddress}: ${localIp ?: "—"}", color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Text("${s.listenConnected}: ${vm.listenPeerCount}", color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 2.dp))
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = { vm.stopHosting() }) { Text(s.listenStop) }
                } else {
                    Button(onClick = { vm.startHosting() }) { Text(s.listenHost) }
                }
            }
            // Join
            Column(Modifier.weight(1f)) {
                Text(s.listenJoinDesc, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 6.dp))
                if (vm.listenJoined) {
                    Text(s.listenConnected, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
                    Spacer(Modifier.size(8.dp))
                    Button(onClick = { vm.leaveHost() }) { Text(s.listenStop) }
                } else {
                    OutlinedTextField(
                        value = ip,
                        onValueChange = { ip = it },
                        singleLine = true,
                        placeholder = { Text(s.listenIpHint, color = TextFaint, fontSize = 12.sp) },
                        textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                        shape = RoundedCornerShape(12.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = Color(0x55FFFFFF),
                            unfocusedBorderColor = Color(0x22FFFFFF),
                            focusedContainerColor = Color(0x12FFFFFF),
                            unfocusedContainerColor = Color(0x0DFFFFFF),
                            cursorColor = Color.White,
                        ),
                    )
                    Spacer(Modifier.size(4.dp))
                    Button(onClick = { vm.joinHost(ip.trim()) }, enabled = ip.isNotBlank()) { Text(s.listenConnect) }
                }
            }
        }
        Spacer(Modifier.size(10.dp))
        // Hotspot fallback when phones aren't on the same Wi-Fi.
        Text(s.listenHotspotInfo, color = TextFaint, fontSize = 11.sp, modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val current = hotspot
            if (current is com.nocturne.data.HotspotState.Active) {
                Text("SSID: ${current.ssid}", color = Color.White, fontSize = 12.sp)
                Spacer(Modifier.size(8.dp))
                Button(onClick = { hotspotMgr.stop(); hotspot = com.nocturne.data.HotspotState.Idle }) { Text(s.listenStopHotspot) }
            } else {
                Button(onClick = {
                    val granted = androidx.core.content.ContextCompat.checkSelfPermission(
                        ctx, hotspotPermission,
                    ) == android.content.pm.PackageManager.PERMISSION_GRANTED
                    if (granted) hotspotMgr.start { st -> hotspot = st }
                    else { pendingStart = true; permLauncher.launch(hotspotPermission) }
                }) { Text(s.listenStartHotspot) }
                if (current is com.nocturne.data.HotspotState.Error) {
                    Spacer(Modifier.size(8.dp))
                    Text(current.message, color = Color(0xFFFF7A8A), fontSize = 12.sp)
                }
            }
        }
        if (hotspot is com.nocturne.data.HotspotState.Active) {
            val st = hotspot as com.nocturne.data.HotspotState.Active
            if (st.passphrase.isNotBlank()) {
                Text("Pass: ${st.passphrase}", color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
        }
    }
}

@Composable
private fun CustomGreetingCard(vm: PlayerViewModel) {
    val s = LocalStrings.current
    var text by remember(vm.customGreeting) { mutableStateOf(vm.customGreeting) }
    Card {
        SectionTitle(s.customGreeting)
        Text(s.customGreetingHint, color = TextFaint, fontSize = 12.sp, modifier = Modifier.padding(bottom = 8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            OutlinedTextField(
                value = text,
                onValueChange = { text = it.take(80) },
                singleLine = true,
                placeholder = { Text("Welcome back", color = TextFaint, fontSize = 13.sp) },
                textStyle = TextStyle(color = Color.White, fontSize = 14.sp),
                shape = RoundedCornerShape(12.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color(0x55FFFFFF),
                    unfocusedBorderColor = Color(0x22FFFFFF),
                    focusedContainerColor = Color(0x12FFFFFF),
                    unfocusedContainerColor = Color(0x0DFFFFFF),
                    cursorColor = Color.White,
                ),
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.width(10.dp))
            Button(onClick = { vm.applyCustomGreeting(text) }, enabled = text != vm.customGreeting) {
                Text(s.save)
            }
        }
    }
}

@Composable
private fun AboutCard() {
    val s = LocalStrings.current
    Card {
        SectionTitle(s.accountAbout)
        Text(s.accountAboutBody, color = TextDim, fontSize = 13.sp)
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
private fun StatRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextDim, fontSize = 13.sp, modifier = Modifier.weight(1f))
        Text(value, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold)
    }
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

@Composable
private fun LangChip(label: String, active: Boolean, onClick: () -> Unit) {
    val bg = if (active) Color.White else Color(0x18FFFFFF)
    val fg = if (active) Color(0xFF111111) else Color.White
    Text(
        label,
        color = fg, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
        modifier = Modifier
            .clip(RoundedCornerShape(20.dp))
            .background(bg)
            .clickable { onClick() }
            .padding(horizontal = 18.dp, vertical = 10.dp),
    )
}

private fun prettyDuration(ms: Long, s: Strings): String {
    val totalMin = ms / 60000
    val h = totalMin / 60
    val m = totalMin % 60
    return if (h > 0) "${h}${s.statHours} ${m}${s.statMinutes}" else "${m}${s.statMinutes}"
}
