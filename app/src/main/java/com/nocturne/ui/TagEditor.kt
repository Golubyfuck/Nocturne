package com.nocturne.ui

import android.app.RecoverableSecurityException
import android.content.ContentValues
import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocturne.data.Track

/**
 * Edits the audio file's MediaStore record (title/artist/album/year/genre). On API 30+ we
 * request the user's permission to modify the file via [MediaStore.createWriteRequest] before
 * attempting the update; the response routes back into this composable via an
 * [IntentSenderRequest] launcher. Pre-30 we just update directly.
 *
 * Important: This updates the MediaStore index. Whether the underlying tag bytes inside the
 * audio file are rewritten depends on the device. On API 30+ Android does attempt to push the
 * tag into the file (since 11 you must hold the write request). If the file is on a system
 * partition or another app owns it the call fails and we surface [Strings.tagEditFailed].
 */
@Composable
fun TagEditorDialog(track: Track, onDismiss: () -> Unit, onSaved: () -> Unit) {
    val s = LocalStrings.current
    val ctx = LocalContext.current
    var title by remember(track.id) { mutableStateOf(track.title) }
    var artist by remember(track.id) { mutableStateOf(track.artist) }
    var album by remember(track.id) { mutableStateOf(track.album) }
    var year by remember(track.id) { mutableStateOf("") }
    var genre by remember(track.id) { mutableStateOf(track.genre) }
    var error by remember { mutableStateOf<String?>(null) }
    var pendingValues by remember { mutableStateOf<ContentValues?>(null) }

    val writeLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult(),
    ) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            val cv = pendingValues
            if (cv != null) {
                val ok = applyUpdate(ctx, track.uri, cv)
                if (ok) { onSaved(); onDismiss() } else error = s.tagEditFailed
            }
        } else {
            error = s.tagEditNeedsPermission
        }
        pendingValues = null
    }

    LaunchedEffect(track.id) {
        // Best-effort year prefill — many MediaStore records carry it but we don't surface it
        // elsewhere; querying just for the editor is fine. Empty if missing.
        year = queryYear(ctx, track.uri).takeIf { it.isNotBlank() } ?: ""
    }

    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF14141A),
        title = { Text(s.tagEditorTitle, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                Field(s.tagTitle, title, { title = it })
                Spacer(Modifier.size(8.dp))
                Field(s.tagArtist, artist, { artist = it })
                Spacer(Modifier.size(8.dp))
                Field(s.tagAlbum, album, { album = it })
                Spacer(Modifier.size(8.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(s.tagYear, year, { year = it.filter(Char::isDigit).take(4) }, modifier = Modifier.weight(1f))
                    Field(s.tagGenre, genre, { genre = it }, modifier = Modifier.weight(1.5f))
                }
                error?.let {
                    Spacer(Modifier.size(10.dp))
                    Text(it, color = Color(0xFFFF7A8A), fontSize = 12.sp)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = {
                val cv = ContentValues().apply {
                    put(MediaStore.Audio.Media.TITLE, title.trim())
                    put(MediaStore.Audio.Media.ARTIST, artist.trim())
                    put(MediaStore.Audio.Media.ALBUM, album.trim())
                    year.toIntOrNull()?.let { put(MediaStore.Audio.Media.YEAR, it) }
                }
                pendingValues = cv
                val sender = requestWritePermissionSender(ctx, track.uri)
                if (sender != null) {
                    writeLauncher.launch(IntentSenderRequest.Builder(sender).build())
                } else {
                    val ok = applyUpdate(ctx, track.uri, cv)
                    if (ok) { onSaved(); onDismiss() } else error = s.tagEditFailed
                }
            }) { Text(s.save, color = Color.White) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(s.cancel, color = TextDim) }
        },
    )
}

private fun queryYear(ctx: Context, uri: Uri): String {
    return runCatching {
        ctx.contentResolver.query(uri, arrayOf(MediaStore.Audio.Media.YEAR), null, null, null)?.use { c ->
            if (c.moveToFirst()) c.getInt(0).toString() else ""
        } ?: ""
    }.getOrDefault("")
}

private fun applyUpdate(ctx: Context, uri: Uri, cv: ContentValues): Boolean {
    return runCatching {
        ctx.contentResolver.update(uri, cv, null, null) > 0
    }.getOrDefault(false)
}

/**
 * Returns an [IntentSender] the caller should launch to ask the user for permission to modify
 * the audio file. Returns null on API < 30 (no consent dialog needed for media we can already
 * read) — the caller should then write directly.
 */
private fun requestWritePermissionSender(ctx: Context, uri: Uri): IntentSender? {
    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.R) return null
    // On 30+, an explicit consent intent makes the cross-app edit possible without throwing.
    return runCatching {
        MediaStore.createWriteRequest(ctx.contentResolver, listOf(uri)).intentSender
    }.getOrNull()
}

@Composable
private fun Field(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text(label, color = TextDim, fontSize = 12.sp) },
        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color.White,
            unfocusedBorderColor = Color(0x33FFFFFF),
            focusedContainerColor = Color(0x0DFFFFFF),
            unfocusedContainerColor = Color(0x0DFFFFFF),
            cursorColor = Color.White,
        ),
        modifier = modifier.fillMaxWidth(),
    )
}

@Composable
private fun NumberField(label: String, value: String, onChange: (String) -> Unit, modifier: Modifier = Modifier) {
    OutlinedTextField(
        value = value,
        onValueChange = onChange,
        singleLine = true,
        label = { Text(label, color = TextDim, fontSize = 12.sp) },
        textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next, keyboardType = KeyboardType.Number),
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
