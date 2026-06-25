package com.nocturne.ui

import android.app.Activity
import android.content.ContentUris
import android.os.Build
import android.provider.MediaStore
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocturne.data.PlaylistsStore
import com.nocturne.data.Track

/**
 * Long-press menu for any track row: Like/Unlike, Add to playlist, and (when opened
 * from inside a user-created playlist) Remove from this playlist.
 */
@Composable
fun TrackContextSheetPublic(
    vm: PlayerViewModel,
    track: Track,
    currentPlaylistId: String?,
    onDismiss: () -> Unit,
) {
    val str = LocalStrings.current
    val context = LocalContext.current
    val liked = vm.isLiked(track.id)
    var addingTo by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    // System will display its own confirmation dialog; this launcher receives the result.
    val deleteLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            vm.loadLibrary()
            onDismiss()
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF14141A),
        title = {
            Text(track.title, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        },
        text = {
            Column {
                Text(track.artist, color = TextDim, fontSize = 13.sp, modifier = Modifier.padding(bottom = 12.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
                ActionRow(
                    icon = if (liked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    label = if (liked) str.unlikeAction else str.likeAction,
                ) {
                    vm.toggleLike(track.id)
                    onDismiss()
                }
                ActionRow(icon = Icons.AutoMirrored.Rounded.PlaylistAdd, label = str.addToPlaylist) { addingTo = true }
                if (currentPlaylistId != null && currentPlaylistId != PlaylistsStore.LIKED_ID) {
                    ActionRow(icon = Icons.Rounded.MusicNote, label = str.removeFromPlaylist) {
                        vm.removeFromPlaylist(currentPlaylistId, track.id)
                        onDismiss()
                    }
                }
                if (Build.VERSION.SDK_INT >= 30) {
                    ActionRow(icon = Icons.Rounded.Delete, label = str.deleteSong) { confirmDelete = true }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(str.close, color = Color.White) } },
    )
    if (addingTo) {
        AddToPlaylistDialogPublic(vm = vm, track = track, onDismiss = { addingTo = false; onDismiss() })
    }
    if (confirmDelete) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            containerColor = Color(0xFF14141A),
            title = { Text(str.deleteSong, color = Color.White, fontWeight = FontWeight.Bold) },
            text = { Text(str.deleteSongConfirm, color = TextDim, fontSize = 14.sp) },
            confirmButton = {
                TextButton(onClick = {
                    confirmDelete = false
                    if (Build.VERSION.SDK_INT >= 30) {
                        val uri = ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, track.id)
                        val pending = MediaStore.createDeleteRequest(context.contentResolver, listOf(uri))
                        deleteLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                    }
                }) { Text(str.delete, color = Color(0xFFFF5C8A)) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(str.cancel, color = TextDim) } },
        )
    }
}

@Composable
private fun ActionRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = Color.White, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, color = Color.White, fontSize = 15.sp)
    }
}

@Composable
fun AddToPlaylistDialogPublic(vm: PlayerViewModel, track: Track, onDismiss: () -> Unit) {
    val str = LocalStrings.current
    var creating by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF14141A),
        title = { Text(str.addToPlaylist, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                for (p in vm.playlists) {
                    val displayName = if (p.id == PlaylistsStore.LIKED_ID) str.liked else p.name
                    val already = track.id in p.trackIds
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = !already) {
                                vm.addToPlaylist(p.id, track.id)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (p.id == PlaylistsStore.LIKED_ID) Icons.Rounded.Favorite else Icons.AutoMirrored.Rounded.QueueMusic,
                            null,
                            tint = if (already) TextFaint else Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(displayName, color = if (already) TextFaint else Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text("${p.trackIds.size}", color = TextFaint, fontSize = 12.sp)
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { creating = true }
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(str.newPlaylist, color = Color.White, fontSize = 15.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(str.cancel, color = TextDim) } },
    )
    if (creating) {
        CreatePlaylistDialogPublic(
            onDismiss = { creating = false },
            onCreate = { name ->
                val id = vm.createPlaylist(name)
                vm.addToPlaylist(id, track.id)
                creating = false
                onDismiss()
            },
        )
    }
}

/** Bulk variant: pick a playlist to add all [trackIds] to (used for "add album to playlist"). */
@Composable
fun AddTracksToPlaylistDialog(vm: PlayerViewModel, trackIds: List<Long>, onDismiss: () -> Unit) {
    val str = LocalStrings.current
    var creating by remember { mutableStateOf(false) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF14141A),
        title = { Text(str.addToPlaylist, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            Column {
                for (p in vm.playlists) {
                    val displayName = if (p.id == PlaylistsStore.LIKED_ID) str.liked else p.name
                    val countMissing = trackIds.count { it !in p.trackIds }
                    Row(
                        Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(enabled = countMissing > 0) {
                                vm.addAllToPlaylist(p.id, trackIds)
                                onDismiss()
                            }
                            .padding(vertical = 12.dp, horizontal = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            if (p.id == PlaylistsStore.LIKED_ID) Icons.Rounded.Favorite else Icons.AutoMirrored.Rounded.QueueMusic,
                            null,
                            tint = if (countMissing == 0) TextFaint else Color.White,
                            modifier = Modifier.size(22.dp),
                        )
                        Spacer(Modifier.width(14.dp))
                        Text(displayName, color = if (countMissing == 0) TextFaint else Color.White, fontSize = 15.sp, modifier = Modifier.weight(1f))
                        Text(if (countMissing > 0) "+$countMissing" else "✓", color = TextFaint, fontSize = 12.sp)
                    }
                }
                Row(
                    Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable { creating = true }
                        .padding(vertical = 12.dp, horizontal = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(Icons.Rounded.Add, null, tint = Color.White, modifier = Modifier.size(22.dp))
                    Spacer(Modifier.width(14.dp))
                    Text(str.newPlaylist, color = Color.White, fontSize = 15.sp)
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text(str.cancel, color = TextDim) } },
    )
    if (creating) {
        CreatePlaylistDialogPublic(
            onDismiss = { creating = false },
            onCreate = { name ->
                val id = vm.createPlaylist(name)
                vm.addAllToPlaylist(id, trackIds)
                creating = false
                onDismiss()
            },
        )
    }
}

@Composable
fun CreatePlaylistDialogPublic(onDismiss: () -> Unit, onCreate: (String) -> Unit) {
    val str = LocalStrings.current
    var name by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = Color(0xFF14141A),
        title = { Text(str.newPlaylist, color = Color.White, fontWeight = FontWeight.Bold) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it.take(60) },
                singleLine = true,
                keyboardOptions = KeyboardOptions.Default,
                textStyle = TextStyle(color = Color.White, fontSize = 16.sp),
                placeholder = { Text(str.playlistName, color = TextFaint, fontSize = 15.sp) },
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = Color.White,
                    unfocusedBorderColor = Color(0x33FFFFFF),
                    focusedContainerColor = Color(0x0DFFFFFF),
                    unfocusedContainerColor = Color(0x0DFFFFFF),
                    cursorColor = Color.White,
                ),
                modifier = Modifier.fillMaxWidth(),
            )
        },
        confirmButton = {
            TextButton(onClick = { onCreate(name) }, enabled = name.isNotBlank()) {
                Text(str.create, color = if (name.isNotBlank()) Color.White else TextFaint)
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(str.cancel, color = TextDim) } },
    )
}
