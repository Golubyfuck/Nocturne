package com.nocturne.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.ui.draw.BlurredEdgeTreatment
import androidx.compose.ui.draw.blur
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.automirrored.rounded.List
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocturne.data.Playlist
import com.nocturne.data.PlaylistsStore
import com.nocturne.data.Track
import java.io.File
import java.util.Locale

private data class Grp(val key: String, val subtitle: String, val art: Any?, val tracks: List<Track>)
private data class Cat(val id: String, val displayName: String, val icon: ImageVector, val groups: List<Grp>)

private const val CAT_ALL = "all"
private const val CAT_ALBUMS = "albums"
private const val CAT_ARTISTS = "artists"
private const val CAT_GENRES = "genres"
private const val CAT_PLAYLISTS = "playlists"

/** The "Library" tab — browse by Albums / Artists / Genres / Playlists, drilling down to songs. */
@Composable
fun LibraryScreen(vm: PlayerViewModel, onOpenNowPlaying: () -> Unit) {
    val str = LocalStrings.current
    val cats = remember(vm.tracks, vm.extraCovers, vm.extraArtistImages, vm.playlists, str) {
        buildCategories(vm.tracks, vm.extraCovers, vm.extraArtistImages, vm.playlists, str)
    }
    var cat by remember { mutableStateOf<Cat?>(null) }
    var grp by remember { mutableStateOf<Grp?>(null) }
    var albumFromArtist by remember { mutableStateOf<Grp?>(null) }
    var contextTrack by remember { mutableStateOf<Track?>(null) }
    var showCreatePlaylist by remember { mutableStateOf(false) }
    // Used to scope the long-press menu's "Remove from this playlist" action to the
    // current playlist when the user opened the menu from within a playlist drill-down.
    var contextPlaylistId by remember { mutableStateOf<String?>(null) }

    var query by remember { mutableStateOf("") }

    BackHandler(enabled = cat != null || albumFromArtist != null) {
        when {
            albumFromArtist != null -> albumFromArtist = null
            // "All songs" is a virtual one-group category that we drilled past on the way in;
            // back from there should leave Library entirely, not show a one-item group page.
            cat?.id == CAT_ALL -> { cat = null; grp = null }
            grp != null -> grp = null
            else -> cat = null
        }
    }

    val openAlbum: (String, String, List<Track>) -> Unit = { album, artist, ts ->
        albumFromArtist = Grp(album, artist, artFor(ts, album, artist, vm.extraCovers), ts)
    }

    // External navigation from e.g. the now-playing title menu.
    LaunchedEffect(vm.navTarget, cats) {
        val tgt = vm.navTarget ?: return@LaunchedEffect
        if (cats.isEmpty()) return@LaunchedEffect
        when (tgt) {
            is NavTarget.Artist -> {
                val artists = cats.firstOrNull { it.id == CAT_ARTISTS } ?: return@LaunchedEffect
                val match = artists.groups.firstOrNull { it.key.lowercase(Locale.ROOT) == tgt.name.lowercase(Locale.ROOT) }
                if (match != null) {
                    albumFromArtist = null
                    cat = artists
                    grp = match
                }
            }
            is NavTarget.Album -> {
                val albums = cats.firstOrNull { it.id == CAT_ALBUMS } ?: return@LaunchedEffect
                val match = albums.groups.firstOrNull { it.key.lowercase(Locale.ROOT) == tgt.name.lowercase(Locale.ROOT) }
                if (match != null) {
                    albumFromArtist = null
                    cat = albums
                    grp = match
                }
            }
        }
        vm.clearNavTarget()
    }

    val fa = albumFromArtist
    val selected = grp
    when {
        fa != null ->
            AlbumPage(vm, fa.key, fa.subtitle, fa.tracks, onBack = { albumFromArtist = null }, onOpenNowPlaying = onOpenNowPlaying)
        cat?.id == CAT_ALBUMS && selected != null ->
            AlbumPage(vm, selected.key, selected.subtitle, selected.tracks, onBack = { grp = null }, onOpenNowPlaying = onOpenNowPlaying)
        cat?.id == CAT_ARTISTS && selected != null ->
            ArtistPage(vm, selected.key, selected.tracks, onBack = { grp = null }, onOpenNowPlaying = onOpenNowPlaying, onOpenAlbum = openAlbum)
        else -> {
            val currentCat = cat
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                when {
                    currentCat == null -> {
                        // Aurora-decorated header — same effect as Home, smaller and tinted.
                        Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
                            Aurora(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .blur(60.dp, BlurredEdgeTreatment.Unbounded),
                            )
                            Text(
                                str.libraryTitle,
                                color = Color.White,
                                fontSize = 32.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                        if (cats.isEmpty()) {
                            EmptyMsg(str.noMusicFound)
                        } else {
                            // Search bar above the category list: filters categories by name
                            // and surfaces matching tracks/artists/albums as a flat result list
                            // (so users don't have to drill in to find something).
                            OutlinedTextField(
                                value = query,
                                onValueChange = { query = it.take(80) },
                                singleLine = true,
                                placeholder = { Text(str.searchHint, color = TextFaint, fontSize = 14.sp) },
                                leadingIcon = { Icon(Icons.Rounded.MusicNote, null, tint = TextDim) },
                                textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                                shape = RoundedCornerShape(20.dp),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = Color(0x55FFFFFF),
                                    unfocusedBorderColor = Color(0x22FFFFFF),
                                    focusedContainerColor = Color(0x12FFFFFF),
                                    unfocusedContainerColor = Color(0x0DFFFFFF),
                                    cursorColor = Color.White,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 18.dp, vertical = 6.dp),
                            )
                            val q = query.trim().lowercase()
                            if (q.isNotEmpty()) {
                                // Flat track-level results across the whole library.
                                val filtered = remember(vm.tracks, q) {
                                    vm.tracks.filter {
                                        it.title.lowercase().contains(q) ||
                                            it.artist.lowercase().contains(q) ||
                                            it.album.lowercase().contains(q)
                                    }.take(80)
                                }
                                if (filtered.isEmpty()) {
                                    EmptyMsg(str.noResults)
                                } else {
                                    val curId = vm.current?.id
                                    LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                                        itemsIndexed(filtered, key = { _, t -> t.id }) { i, t ->
                                            TrackRow(
                                                track = t,
                                                active = t.id == curId,
                                                playing = vm.isPlaying,
                                                art = vm.artFor(t),
                                                onClick = {
                                                    vm.playQueue(filtered, i)
                                                    onOpenNowPlaying()
                                                },
                                            )
                                        }
                                    }
                                }
                            } else {
                                LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                                    items(cats, key = { it.id }) { c ->
                                        val count = if (c.id == CAT_ALL) (c.groups.firstOrNull()?.tracks?.size ?: 0).toString() else c.groups.size.toString()
                                        CategoryRow(c.icon, c.displayName, count) {
                                            cat = c
                                            grp = if (c.id == CAT_ALL) c.groups.firstOrNull() else null
                                        }
                                    }
                                }
                            }
                        }
                    }
                    selected == null -> {
                        BackHeader(
                            title = currentCat.displayName,
                            onBack = { cat = null },
                            trailing = if (currentCat.id == CAT_PLAYLISTS) {
                                {
                                    Icon(
                                        Icons.Rounded.Add, "Create",
                                        tint = Color.White,
                                        modifier = Modifier.size(38.dp).clip(CircleShape).clickable { showCreatePlaylist = true }.padding(7.dp),
                                    )
                                }
                            } else null,
                        )
                        val groups = currentCat.groups
                        if (currentCat.id == CAT_PLAYLISTS && groups.size <= 1 && groups.firstOrNull()?.tracks.isNullOrEmpty()) {
                            // Just the empty Liked playlist — show a hint.
                            EmptyMsg(str.noPlaylists)
                        }
                        LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                            items(groups, key = { it.key }) { g ->
                                GroupRow(g) { grp = g }
                            }
                        }
                    }
                    else -> {
                        BackHeader(title = selected.key, onBack = { grp = null })
                        val curId = vm.current?.id
                        val songs = selected.tracks
                        val playlistOpen = currentCat.id == CAT_PLAYLISTS
                        // Look up the playlist id by matching its tracks list against vm.playlists.
                        val playlistId = if (playlistOpen) vm.playlists.firstOrNull { it.name == selected.key }?.id else null
                        LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                            itemsIndexed(songs, key = { _, t -> t.id }) { i, t ->
                                TrackRow(
                                    track = t,
                                    active = t.id == curId,
                                    playing = vm.isPlaying,
                                    art = vm.artFor(t),
                                    onClick = {
                                        vm.playQueue(songs, i)
                                        onOpenNowPlaying()
                                    },
                                    onLongClick = {
                                        contextPlaylistId = playlistId
                                        contextTrack = t
                                    },
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    contextTrack?.let { t ->
        TrackContextSheetPublic(
            vm = vm,
            track = t,
            currentPlaylistId = contextPlaylistId,
            onDismiss = { contextTrack = null; contextPlaylistId = null },
        )
    }
    if (showCreatePlaylist) {
        CreatePlaylistDialogPublic(
            onDismiss = { showCreatePlaylist = false },
            onCreate = { name ->
                vm.createPlaylist(name)
                showCreatePlaylist = false
            },
        )
    }
}

private fun buildCategories(
    tracks: List<Track>,
    extraCovers: Map<String, String>,
    extraArtistImages: Map<String, String>,
    playlists: List<Playlist>,
    str: Strings,
): List<Cat> {
    if (tracks.isEmpty()) return emptyList()
    val out = ArrayList<Cat>()
    // "All songs": a single virtual group containing every track. We give it a single Grp so
    // existing render code (which expects categories → groups → tracks) lights up unmodified.
    val allTracks = tracks.sortedBy { it.title.lowercase(Locale.ROOT) }
    out.add(Cat(CAT_ALL, str.allSongs, Icons.AutoMirrored.Rounded.List, listOf(
        Grp(str.allSongs, plural(allTracks.size, str), artFor(allTracks, "", "", extraCovers), allTracks),
    )))
    out.add(Cat(CAT_ALBUMS, str.albums, Icons.Rounded.Album, albumGroups(tracks, extraCovers)))
    out.add(Cat(CAT_ARTISTS, str.artists, Icons.Rounded.Person, artistGroups(tracks, extraCovers, extraArtistImages)))
    val genres = genreGroups(tracks, extraCovers, str)
    if (genres.isNotEmpty()) out.add(Cat(CAT_GENRES, str.genres, Icons.Rounded.Category, genres))
    out.add(Cat(CAT_PLAYLISTS, str.playlists, Icons.AutoMirrored.Rounded.QueueMusic, playlistGroups(tracks, playlists, extraCovers, str)))
    return out
}

private fun playlistGroups(
    tracks: List<Track>,
    playlists: List<Playlist>,
    extraCovers: Map<String, String>,
    str: Strings,
): List<Grp> {
    val byId = tracks.associateBy { it.id }
    return playlists.map { p ->
        val ts = p.trackIds.mapNotNull { byId[it] }
        val displayName = if (p.id == PlaylistsStore.LIKED_ID) str.liked else p.name
        Grp(displayName, plural(ts.size, str), artFor(ts, "", "", extraCovers), ts)
    }
}

private fun albumGroups(tracks: List<Track>, extraCovers: Map<String, String>): List<Grp> =
    tracks.groupBy { it.album.ifBlank { "Unknown Album" } }
        .map { (k, v) ->
            val artist = v.firstOrNull()?.artist ?: ""
            Grp(k, artist, artFor(v, k, artist, extraCovers), v)
        }
        .sortedBy { it.key.lowercase(Locale.ROOT) }

private fun artistGroups(
    tracks: List<Track>,
    extraCovers: Map<String, String>,
    extraArtistImages: Map<String, String>,
): List<Grp> {
    data class Entry(val track: Track, val display: String)
    val byLower = LinkedHashMap<String, MutableList<Entry>>()
    for (t in tracks) {
        for (a in artistsOf(t)) {
            byLower.getOrPut(a.lowercase(Locale.ROOT)) { mutableListOf() }.add(Entry(t, a))
        }
    }
    return byLower.map { (lower, entries) ->
        val canonical = entries.groupingBy { it.display }.eachCount().maxByOrNull { it.value }!!.key
        val ts = entries.map { it.track }.distinctBy { it.id }.sortedBy { it.title.lowercase(Locale.ROOT) }
        val art: Any? = extraArtistImages[lower]?.let { File(it) }
            ?: artFor(ts, "", canonical, extraCovers)
        Grp(canonical, plural(ts.size, EN), art, ts)
    }.sortedBy { it.key.lowercase(Locale.ROOT) }
}

private val FEAT_SPLIT = Regex("""(?i)\b(?:feat\.?|ft\.?|featuring)\b""")
private val FEAT_CAPTURE = Regex("""(?i)\b(?:feat\.?|ft\.?|featuring)\b\s+([^()\[\]]+)""")
private val FEAT_SEP = Regex("""\s*(?:,|&|;|/)\s*|\s+x\s+""")

private fun artistsOf(t: Track): List<String> {
    val out = LinkedHashSet<String>()
    val primary = t.artist.split(FEAT_SPLIT)[0].trim()
    if (primary.isNotBlank()) {
        primary.split(FEAT_SEP).map { it.trim() }.filter { it.isNotBlank() }.forEach { out.add(it) }
    }
    featNames(t.artist).forEach { out.add(it) }
    featNames(t.title).forEach { out.add(it) }
    if (out.isEmpty()) out.add(t.artist.ifBlank { "Unknown Artist" })
    return out.toList()
}

private fun featNames(s: String): List<String> {
    val m = FEAT_CAPTURE.find(s) ?: return emptyList()
    return m.groupValues[1].split(FEAT_SEP).map { it.trim().trim('(', ')', '[', ']') }.filter { it.isNotBlank() }
}

private fun genreGroups(tracks: List<Track>, extraCovers: Map<String, String>, str: Strings): List<Grp> =
    tracks.filter { it.genre.isNotBlank() }.groupBy { it.genre }
        .map { (k, v) -> Grp(k, plural(v.size, str), artFor(v, "", "", extraCovers), v.sortedBy { it.title.lowercase(Locale.ROOT) }) }
        .sortedBy { it.key.lowercase(Locale.ROOT) }

private fun plural(n: Int, str: Strings): String = if (n == 1) str.songOne else str.songMany.format(n)

private fun artFor(tracks: List<Track>, album: String, artist: String, extraCovers: Map<String, String>): Any? {
    tracks.firstOrNull { it.albumArtUri != null }?.albumArtUri?.let { return it }
    if (album.isNotBlank()) {
        extraCovers[albumKey(album, artist)]?.let { return File(it) }
    }
    for (t in tracks) {
        val key = albumKey(t.album, t.artist)
        extraCovers[key]?.let { return File(it) }
    }
    return null
}

private fun albumKey(album: String, artist: String): String =
    "${album.lowercase(Locale.ROOT).trim()}|${artist.lowercase(Locale.ROOT).trim()}"

@Composable
private fun ScreenTitle(text: String) {
    Text(text, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 10.dp))
}

@Composable
private fun BackHeader(title: String, onBack: () -> Unit, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White,
            modifier = Modifier.size(38.dp).clip(CircleShape).clickable { onBack() }.padding(7.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        trailing?.invoke()
    }
}

@Composable
private fun CategoryRow(icon: ImageVector, name: String, count: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(horizontal = 10.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, name, tint = Color.White, modifier = Modifier.size(26.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(name, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Text(count, color = TextDim, fontSize = 12.sp)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = TextFaint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun GroupRow(g: Grp, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).clickable { onClick() }.padding(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        ArtThumb(g.art, 50.dp, 9.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(g.key, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(g.subtitle, color = TextDim, fontSize = 13.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ChevronRight, null, tint = TextFaint, modifier = Modifier.size(22.dp))
    }
}

@Composable
private fun EmptyMsg(text: String) {
    Box(Modifier.fillMaxWidth().height(140.dp), contentAlignment = Alignment.Center) {
        Text(text, color = TextFaint, fontSize = 14.sp)
    }
}

