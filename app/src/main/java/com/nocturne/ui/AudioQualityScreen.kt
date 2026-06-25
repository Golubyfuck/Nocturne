package com.nocturne.ui

import android.Manifest
import android.annotation.SuppressLint
import android.bluetooth.BluetoothA2dp
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import kotlinx.coroutines.delay

@Composable
fun AudioQualityScreen(vm: PlayerViewModel) {
    val s = LocalStrings.current
    val context = LocalContext.current
    val format = vm.currentFormat
    val cur = vm.current

    // Re-read the output device every second — system audio routing changes don't push
    // a Compose state update, so we poll while the tab is visible.
    var output by remember { mutableStateOf(describeOutput(context)) }
    var codecName by remember { mutableStateOf<String?>(null) }
    val btPermissionNeeded = Build.VERSION.SDK_INT >= 31 &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
    var btPermissionGranted by remember { mutableStateOf(!btPermissionNeeded) }
    val btPermissionLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        btPermissionGranted = granted
    }
    LaunchedEffect(Unit) {
        while (true) {
            output = describeOutput(context)
            if (output.isBluetooth && btPermissionGranted) {
                readBluetoothCodec(context) { codecName = it }
            } else if (!output.isBluetooth) {
                codecName = null
            }
            delay(1500)
        }
    }

    Column(
        Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 22.dp),
    ) {
        Text(s.audioQualityTitle, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(top = 16.dp, bottom = 16.dp))

        // ---- Current track ----
        Card {
            SectionTitle(s.currentSong)
            if (cur == null) {
                Text(s.noTrackPlaying, color = TextFaint, fontSize = 14.sp, modifier = Modifier.padding(vertical = 8.dp))
            } else {
                Text(cur.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(cur.artist, color = TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.padding(bottom = 12.dp))
                InfoRow(s.format, prettyMime(format?.sampleMimeType ?: format?.containerMimeType))
                InfoRow(s.bitrate, prettyBitrate(format?.bitrate ?: Format.NO_VALUE))
                InfoRow(s.sampleRate, prettySampleRate(format?.sampleRate ?: Format.NO_VALUE))
                InfoRow(s.channels, prettyChannels(format?.channelCount ?: Format.NO_VALUE))
            }
        }
        Spacer(Modifier.height(14.dp))

        // ---- Output ----
        Card {
            SectionTitle(s.output)
            Text(output.device, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.SemiBold)
            output.detail?.let {
                Text(it, color = TextDim, fontSize = 12.sp, modifier = Modifier.padding(top = 4.dp))
            }
            if (output.isBluetooth) {
                Spacer(Modifier.height(8.dp))
                if (btPermissionNeeded && !btPermissionGranted) {
                    Text(
                        "Grant Bluetooth permission to read the active codec",
                        color = TextDim, fontSize = 12.sp,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { btPermissionLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT) }
                            .padding(vertical = 8.dp, horizontal = 4.dp),
                    )
                } else {
                    InfoRow(s.bluetoothCodec, codecName ?: s.codecUnknown)
                }
            }
        }

        Spacer(Modifier.height(40.dp))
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
    Text(text, color = TextDim, fontSize = 11.sp, letterSpacing = 1.4.sp, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(bottom = 8.dp))
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, color = TextDim, fontSize = 13.sp, modifier = Modifier.width(110.dp))
        Text(value, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.Medium)
    }
}

private data class OutputState(val device: String, val detail: String?, val isBluetooth: Boolean)

private fun describeOutput(context: Context): OutputState {
    val am = context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    // API 23+: list output devices and pick the most relevant active sink.
    val devices = runCatching { am.getDevices(AudioManager.GET_DEVICES_OUTPUTS) }.getOrNull().orEmpty()
    // Priority: Bluetooth A2DP > BLE audio > USB > wired headset > built-in speaker > earpiece > other.
    val priority = listOf(
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP,
        if (Build.VERSION.SDK_INT >= 31) AudioDeviceInfo.TYPE_BLE_HEADSET else -1,
        if (Build.VERSION.SDK_INT >= 31) AudioDeviceInfo.TYPE_BLE_SPEAKER else -1,
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO,
        AudioDeviceInfo.TYPE_USB_HEADSET,
        AudioDeviceInfo.TYPE_USB_DEVICE,
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES,
        AudioDeviceInfo.TYPE_WIRED_HEADSET,
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER,
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE,
    )
    val active = devices.minByOrNull { priority.indexOf(it.type).takeIf { i -> i >= 0 } ?: Int.MAX_VALUE }
    val type = active?.type
    val name = active?.productName?.toString().orEmpty()
    val isBt = type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || type == AudioDeviceInfo.TYPE_BLUETOOTH_SCO ||
        (Build.VERSION.SDK_INT >= 31 && (type == AudioDeviceInfo.TYPE_BLE_HEADSET || type == AudioDeviceInfo.TYPE_BLE_SPEAKER))
    val label = when (type) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth A2DP"
        AudioDeviceInfo.TYPE_BLUETOOTH_SCO -> "Bluetooth SCO"
        AudioDeviceInfo.TYPE_USB_HEADSET -> "USB headset"
        AudioDeviceInfo.TYPE_USB_DEVICE -> "USB"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES -> "Wired headphones"
        AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Wired headset"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Built-in speaker"
        AudioDeviceInfo.TYPE_BUILTIN_EARPIECE -> "Built-in earpiece"
        else -> if (Build.VERSION.SDK_INT >= 31) {
            when (type) {
                AudioDeviceInfo.TYPE_BLE_HEADSET -> "BLE headset"
                AudioDeviceInfo.TYPE_BLE_SPEAKER -> "BLE speaker"
                else -> "Built-in speaker"
            }
        } else "Built-in speaker"
    }
    val detail = name.takeIf { it.isNotBlank() && it != label }
    return OutputState(device = label, detail = detail, isBluetooth = isBt)
}

private fun prettyMime(mime: String?): String {
    if (mime.isNullOrBlank()) return "—"
    return when (mime.lowercase()) {
        MimeTypes.AUDIO_MPEG -> "MP3"
        MimeTypes.AUDIO_AAC, "audio/mp4a-latm" -> "AAC"
        MimeTypes.AUDIO_FLAC -> "FLAC"
        MimeTypes.AUDIO_OPUS -> "Opus"
        MimeTypes.AUDIO_OGG -> "OGG"
        MimeTypes.AUDIO_VORBIS -> "Vorbis"
        MimeTypes.AUDIO_ALAC -> "ALAC"
        MimeTypes.AUDIO_AC3 -> "AC-3"
        MimeTypes.AUDIO_E_AC3 -> "E-AC-3"
        MimeTypes.AUDIO_WAV -> "WAV"
        else -> mime.removePrefix("audio/").uppercase()
    }
}

private fun prettyBitrate(bps: Int): String {
    if (bps <= 0 || bps == Format.NO_VALUE) return "—"
    val kbps = bps / 1000
    return if (kbps >= 1000) "%.1f Mbps".format(kbps / 1000f) else "$kbps kbps"
}

private fun prettySampleRate(hz: Int): String {
    if (hz <= 0 || hz == Format.NO_VALUE) return "—"
    return "%.1f kHz".format(hz / 1000f)
}

private fun prettyChannels(n: Int): String = when (n) {
    -1, Format.NO_VALUE, 0 -> "—"
    1 -> "Mono"
    2 -> "Stereo"
    else -> "$n channels"
}

/**
 * Asynchronously probe BluetoothA2dp for the active codec. The `getCodecStatus` method is
 * a hidden / SystemApi on most builds, so we use reflection — many manufacturer ROMs still
 * leave it callable from user apps with BLUETOOTH_CONNECT, even though it's not in the
 * published SDK. Falls back to null if the device or ROM blocks access.
 */
@SuppressLint("MissingPermission")
private fun readBluetoothCodec(context: Context, onResult: (String?) -> Unit) {
    val bm = context.getSystemService(BluetoothManager::class.java) ?: return onResult(null)
    val adapter = bm.adapter ?: return onResult(null)
    val listener = object : BluetoothProfile.ServiceListener {
        override fun onServiceConnected(profile: Int, proxy: BluetoothProfile) {
            if (profile != BluetoothProfile.A2DP) return
            val a2dp = proxy as BluetoothA2dp
            val name = runCatching {
                val device = a2dp.connectedDevices.firstOrNull() ?: return@runCatching null
                val getCodecStatus = BluetoothA2dp::class.java.getMethod(
                    "getCodecStatus",
                    android.bluetooth.BluetoothDevice::class.java,
                )
                val status = getCodecStatus.invoke(a2dp, device) ?: return@runCatching null
                val codecConfig = status.javaClass.getMethod("getCodecConfig").invoke(status)
                    ?: return@runCatching null
                val codecType = codecConfig.javaClass.getMethod("getCodecType").invoke(codecConfig) as? Int
                    ?: return@runCatching null
                btCodecName(codecType)
            }.getOrNull()
            onResult(name)
            runCatching { adapter.closeProfileProxy(BluetoothProfile.A2DP, a2dp) }
        }
        override fun onServiceDisconnected(profile: Int) { /* nothing */ }
    }
    val ok = runCatching { adapter.getProfileProxy(context, listener, BluetoothProfile.A2DP) }.getOrDefault(false)
    if (!ok) onResult(null)
}

/**
 * Map BluetoothCodecConfig.SOURCE_CODEC_TYPE_* (SystemApi constants, so we hard-code) to
 * a display name. Values track the framework constants on API 29+.
 */
@Suppress("MagicNumber")
private fun btCodecName(type: Int): String = when (type) {
    0 -> "SBC"
    1 -> "AAC"
    2 -> "aptX"
    3 -> "aptX HD"
    4 -> "LDAC"
    5 -> "LC3"
    6 -> "Opus"
    else -> "Codec $type"
}

