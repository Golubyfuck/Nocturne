# Nocturne ProGuard / R8 rules.
#
# We rely on R8 default behaviour for most things; this file only carries the keep rules that
# our reflection / framework callbacks need so a release build doesn't break at runtime.

# --- Compose ---
# Compose's compiler plugin emits @Composable functions that R8 sometimes flags as unused;
# the default rules in proguard-android-optimize.txt already cover most of it, but make
# absolutely sure no Composable class is dropped silently.
-keepclassmembers class * {
    @androidx.compose.runtime.Composable <methods>;
}

# --- Media3 / ExoPlayer ---
# ExoPlayer ships its own consumer-rules.pro; we leave it to those. Just don't strip our
# own custom AudioProcessor which is referenced via reflection by the renderers factory.
-keep class com.nocturne.audio.DspAudioProcessor { *; }

# --- Bluetooth A2DP codec lookup (reflection) ---
# We reflect on BluetoothA2dp#getCodecStatus on the Audio Check screen. Don't have R8 rename
# anything in that hidden API.
-keep class android.bluetooth.BluetoothA2dp { *; }
-keep class android.bluetooth.BluetoothCodecStatus { *; }
-keep class android.bluetooth.BluetoothCodecConfig { *; }

# --- Visualizer FFT (system API) ---
-keep class android.media.audiofx.Visualizer { *; }

# --- Crash reporter ---
# We capture stack traces by walking causes; make sure exception names survive.
-keepattributes Exceptions, InnerClasses, Signature, EnclosingMethod

# --- App entry points (manifest references) ---
-keep class com.nocturne.MainActivity { *; }
-keep class com.nocturne.PlaybackService { *; }
-keep class com.nocturne.widget.PlayerWidgetProvider { *; }

# --- JSON serialisation in stores ---
# We use org.json, which is built into Android — no rules needed. SharedPreferences-backed
# settings classes are touched by name in places, so keep them.
-keep class com.nocturne.data.SettingsStore { *; }
-keep class com.nocturne.data.ProfileStore { *; }
-keep class com.nocturne.data.PlaylistsStore { *; }
-keep class com.nocturne.data.WidgetState { *; }
