package com.nocturne.ui

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.nocturne.data.Track

private data class Grp(val key: String, val subtitle: String, val art: Uri?, val tracks: List<Track>)
private data class Cat(val name: String, val icon: ImageVector, val groups: List<Grp>)

/** The "Library" tab — browse by Albums / Artists / Genres, drilling down to songs. */
@Composable
fun LibraryScreen(vm: PlayerViewModel, onOpenNowPlaying: () -> Unit) {
    val cats = remember(vm.tracks) { buildCategories(vm.tracks) }
    var cat by remember { mutableStateOf<Cat?>(null) }
    var grp by remember { mutableStateOf<Grp?>(null) }

    var albumFromArtist by remember { mutableStateOf<Grp?>(null) }

    BackHandler(enabled = cat != null || albumFromArtist != null) {
        when {
            albumFromArtist != null -> albumFromArtist = null
            grp != null -> grp = null
            else -> cat = null
        }
    }

    val openAlbum: (String, String, List<Track>) -> Unit = { album, artist, ts ->
        albumFromArtist = Grp(album, artist, ts.firstOrNull { it.albumArtUri != null }?.albumArtUri, ts)
    }

    val fa = albumFromArtist
    val selected = grp
    when {
        fa != null ->
            AlbumPage(vm, fa.key, fa.subtitle, fa.tracks, onBack = { albumFromArtist = null }, onOpenNowPlaying = onOpenNowPlaying)
        cat?.name == "Albums" && selected != null ->
            AlbumPage(vm, selected.key, selected.subtitle, selected.tracks, onBack = { grp = null }, onOpenNowPlaying = onOpenNowPlaying)
        cat?.name == "Artists" && selected != null ->
            ArtistPage(vm, selected.key, selected.tracks, onBack = { grp = null }, onOpenNowPlaying = onOpenNowPlaying, onOpenAlbum = openAlbum)
        else -> {
            // Capture nullable nav state into locals so the LazyColumn content lambdas (which
            // Compose may re-evaluate on a later snapshot, after the state flips to null) never
            // dereference live nullable state — that race was the Albums-drill-down NPE.
            val currentCat = cat
            Column(Modifier.fillMaxSize().statusBarsPadding()) {
                when {
                    currentCat == null -> {
                        ScreenTitle("Library")
                        if (cats.isEmpty()) {
                            EmptyMsg("No music found on this device")
                        } else {
                            LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                                items(cats, key = { it.name }) { c ->
                                    CategoryRow(c.icon, c.name, "${c.groups.size} ${c.name.lowercase()}") { cat = c; grp = null }
                                }
                            }
                        }
                    }
                    selected == null -> {
                        BackHeader(currentCat.name) { cat = null }
                        val groups = currentCat.groups
                        LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                            items(groups, key = { it.key }) { g ->
                                GroupRow(g) { grp = g }
                            }
                        }
                    }
                    else -> {
                        BackHeader(selected.key) { grp = null }
                        val curId = vm.current?.id
                        val songs = selected.tracks
                        LazyColumn(contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)) {
                            itemsIndexed(songs, key = { _, t -> t.id }) { i, t ->
                                TrackRow(t, active = t.id == curId, playing = vm.isPlaying) {
                                    vm.playQueue(songs, i)
                                    onOpenNowPlaying()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun buildCategories(tracks: List<Track>): List<Cat> {
    if (tracks.isEmpty()) return emptyList()
    val out = ArrayList<Cat>()
    out.add(Cat("Albums", Icons.Rounded.Album, albumGroups(tracks)))
    out.add(Cat("Artists", Icons.Rounded.Person, artistGroups(tracks)))
    val genres = genreGroups(tracks)
    if (genres.isNotEmpty()) out.add(Cat("Genres", Icons.Rounded.Category, genres))
    return out
}

private fun albumGroups(tracks: List<Track>): List<Grp> =
    tracks.groupBy { it.album.ifBlank { "Unknown Album" } }
        .map { (k, v) -> Grp(k, v.firstOrNull()?.artist ?: "", v.firstOrNull { it.albumArtUri != null }?.albumArtUri, v) }
        .sortedBy { it.key.lowercase() }

private fun artistGroups(tracks: List<Track>): List<Grp> {
    val map = LinkedHashMap<String, MutableList<Track>>()
    for (t in tracks) for (a in artistsOf(t)) map.getOrPut(a) { mutableListOf() }.add(t)
    return map.map { (k, v) ->
        Grp(k, plural(v.size), v.firstOrNull { it.albumArtUri != null }?.albumArtUri, v.distinctBy { it.id }.sortedBy { it.title.lowercase() })
    }.sortedBy { it.key.lowercase() }
}

private val FEAT_SPLIT = Regex("""(?i)\b(?:feat\.?|ft\.?|featuring)\b""")
private val FEAT_CAPTURE = Regex("""(?i)\b(?:feat\.?|ft\.?|featuring)\b\s+([^()\[\]]+)""")
private val FEAT_SEP = Regex("""\s*(?:,|&|;|/)\s*|\s+x\s+""")

/** Primary artist plus any "feat./ft./featuring" names parsed from the title or artist field. */
private fun artistsOf(t: Track): List<String> {
    val out = LinkedHashSet<String>()
    val primary = t.artist.split(FEAT_SPLIT)[0].trim()
    if (primary.isNotBlank()) out.add(primary)
    featNames(t.artist).forEach { out.add(it) }
    featNames(t.title).forEach { out.add(it) }
    if (out.isEmpty()) out.add(t.artist.ifBlank { "Unknown Artist" })
    return out.toList()
}

private fun featNames(s: String): List<String> {
    val m = FEAT_CAPTURE.find(s) ?: return emptyList()
    return m.groupValues[1].split(FEAT_SEP).map { it.trim().trim('(', ')', '[', ']') }.filter { it.isNotBlank() }
}

private fun genreGroups(tracks: List<Track>): List<Grp> =
    tracks.filter { it.genre.isNotBlank() }.groupBy { it.genre }
        .map { (k, v) -> Grp(k, plural(v.size), v.firstOrNull { it.albumArtUri != null }?.albumArtUri, v.sortedBy { it.title.lowercase() }) }
        .sortedBy { it.key.lowercase() }

private fun plural(n: Int) = "$n song${if (n == 1) "" else "s"}"

@Composable
private fun ScreenTitle(text: String) {
    Text(text, color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(start = 22.dp, top = 16.dp, bottom = 10.dp))
}

@Composable
private fun BackHeader(title: String, onBack: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(start = 8.dp, end = 16.dp, top = 12.dp, bottom = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(
            Icons.AutoMirrored.Rounded.ArrowBack, "Back", tint = Color.White,
            modifier = Modifier.size(38.dp).clip(CircleShape).clickable { onBack() }.padding(7.dp),
        )
        Spacer(Modifier.width(6.dp))
        Text(title, color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Text(text, color = TextFaint, fontSize = 15.sp)
    }
}
