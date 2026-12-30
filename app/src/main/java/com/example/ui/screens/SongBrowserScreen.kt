package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.provider.DocumentsContract
import android.util.LruCache
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.Difficulty
import com.example.ui.theme.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject

private data class Track(val uri: String, val title: String, val artist: String, val durationMs: Long, val addedAt: Long)

private val AUDIO_EXT = setOf("mp3", "wav", "m4a", "aac", "ogg", "flac", "opus")
private val covers = LruCache<String, ImageBitmap>(60)

private fun prefs(c: Context) = c.getSharedPreferences("song_library", Context.MODE_PRIVATE)

private fun load(c: Context): List<Track> = runCatching {
    val a = JSONArray(prefs(c).getString("tracks", "[]"))
    List(a.length()) { i ->
        a.getJSONObject(i).run { Track(getString("u"), getString("t"), getString("a"), getLong("d"), getLong("n")) }
    }
}.getOrDefault(emptyList())

private fun save(c: Context, tracks: List<Track>) {
    val a = JSONArray()
    tracks.forEach { a.put(JSONObject().put("u", it.uri).put("t", it.title).put("a", it.artist).put("d", it.durationMs).put("n", it.addedAt)) }
    prefs(c).edit().putString("tracks", a.toString()).apply()
}

private fun persist(c: Context, uri: Uri) {
    runCatching { c.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
}

private fun displayName(c: Context, uri: Uri): String = runCatching {
    c.contentResolver.query(uri, arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME), null, null, null)
        ?.use { if (it.moveToFirst()) it.getString(0) else null }
}.getOrNull() ?: uri.lastPathSegment.orEmpty()

private fun readTrack(c: Context, uri: Uri): Track {
    val r = MediaMetadataRetriever()
    var title: String? = null
    var artist: String? = null
    var duration = 0L
    try {
        r.setDataSource(c, uri)
        title = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
        artist = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
        duration = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
    } catch (_: Exception) {
        // tanpa metadata: pakai nama file
    } finally {
        runCatching { r.release() }
    }
    return Track(
        uri.toString(),
        title?.takeIf { it.isNotBlank() } ?: displayName(c, uri).substringBeforeLast('.'),
        artist?.takeIf { it.isNotBlank() } ?: "Artis tidak diketahui",
        duration,
        System.currentTimeMillis(),
    )
}

/** Telusuri folder pilihan beserta subfoldernya. */
private fun scanFolder(c: Context, tree: Uri): List<Uri> {
    val found = mutableListOf<Uri>()
    val queue = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(tree)))
    val columns = arrayOf(
        DocumentsContract.Document.COLUMN_DOCUMENT_ID,
        DocumentsContract.Document.COLUMN_DISPLAY_NAME,
        DocumentsContract.Document.COLUMN_MIME_TYPE,
    )
    while (queue.isNotEmpty() && found.size < 1000) {
        val children = DocumentsContract.buildChildDocumentsUriUsingTree(tree, queue.removeFirst())
        runCatching {
            c.contentResolver.query(children, columns, null, null, null)?.use {
                while (it.moveToNext()) {
                    val id = it.getString(0)
                    val ext = it.getString(1).orEmpty().substringAfterLast('.', "").lowercase()
                    if (it.getString(2) == DocumentsContract.Document.MIME_TYPE_DIR) queue.add(id)
                    else if (ext in AUDIO_EXT) found.add(DocumentsContract.buildDocumentUriUsingTree(tree, id))
                }
            }
        }
    }
    return found
}

private fun loadCover(c: Context, uri: String): ImageBitmap? {
    covers.get(uri)?.let { return it }
    val r = MediaMetadataRetriever()
    return try {
        r.setDataSource(c, Uri.parse(uri))
        r.embeddedPicture?.let { bytes ->
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val opts = BitmapFactory.Options().apply { inSampleSize = (bounds.outWidth / 200).coerceAtLeast(1) }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)?.asImageBitmap()?.also { covers.put(uri, it) }
        }
    } catch (_: Exception) {
        null
    } finally {
        runCatching { r.release() }
    }
}

@Composable
fun SongBrowserScreen(
    difficulty: Difficulty,
    onDifficulty: (Difficulty) -> Unit,
    onPlay: (Uri) -> Unit,
    errorMessage: String?,
    onBack: () -> Unit,
    onMore: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf(load(context)) }
    var favorites by remember { mutableStateOf(prefs(context).getStringSet("fav", emptySet()).orEmpty().toSet()) }
    var tab by remember { mutableIntStateOf(0) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var selected by remember { mutableStateOf<String?>(null) }
    var scanning by remember { mutableStateOf(false) }

    fun add(source: () -> List<Uri>) {
        scope.launch {
            scanning = true
            val known = tracks.map { it.uri }.toSet()
            val fresh = withContext(Dispatchers.IO) { source().filter { it.toString() !in known }.map { readTrack(context, it) } }
            tracks = (tracks + fresh).distinctBy { it.uri }
            save(context, tracks)
            scanning = false
        }
    }
    val folderPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { tree ->
        if (tree != null) {
            persist(context, tree)
            add { scanFolder(context, tree) }
        }
    }
    val filePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        uris.forEach { persist(context, it) }
        if (uris.isNotEmpty()) add { uris }
    }

    val shown = tracks
        .filter { tab != 1 || it.uri in favorites }
        .filter { query.isBlank() || "${it.title} ${it.artist}".contains(query, ignoreCase = true) }
        .let { list -> if (tab == 2) list.sortedByDescending { it.addedAt } else list.sortedBy { it.title.lowercase() } }

    Column(
        Modifier.fillMaxSize()
            .background(Brush.verticalGradient(listOf(SkyHorizonGlow, InkNight, DeepAbyss)))
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(Icons.Rounded.ArrowBack, "Kembali", tint = WarmWhite) }
            Text("PILIH LAGU", Modifier.weight(1f).wrapContentWidth(), color = WarmWhite, style = MaterialTheme.typography.titleLarge)
            IconButton(onClick = { searching = !searching; query = "" }) { Icon(Icons.Rounded.Search, "Cari", tint = WarmWhite) }
        }
        if (searching) {
            OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Judul atau artis") })
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Semua", "♥ Favorit", "Terbaru").forEachIndexed { i, label ->
                Pill(label, tab == i, Modifier.weight(1f)) { tab = i }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Difficulty.values().forEach { d -> Pill(d.label, d == difficulty, Modifier.weight(1f)) { onDifficulty(d) } }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Pill("+ Folder", false, Modifier.weight(1f)) { if (!scanning) folderPicker.launch(null) }
            Pill("+ Lagu", false, Modifier.weight(1f)) { if (!scanning) filePicker.launch(arrayOf("audio/*", "application/ogg")) }
            Pill("Lainnya", false, Modifier.weight(1f), onMore)
        }
        if (errorMessage != null) Text(errorMessage, color = Coral, style = MaterialTheme.typography.labelMedium)
        if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth(), color = Tosca)

        LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            if (shown.isEmpty() && !scanning) {
                item { Text("Belum ada lagu di sini. Tambahkan lewat + Folder atau + Lagu.", color = SoftBlueGrey) }
            }
            items(shown, key = { it.uri }) { t ->
                TrackCard(
                    t, selected == t.uri, t.uri in favorites,
                    onSelect = { selected = t.uri },
                    onFavorite = {
                        favorites = if (t.uri in favorites) favorites - t.uri else favorites + t.uri
                        prefs(context).edit().putStringSet("fav", favorites).apply()
                    },
                    onPlay = { onPlay(Uri.parse(t.uri)) },
                )
            }
        }
        Text(
            "★  Total Lagu: ${tracks.size}",
            Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(ElevatedNavy).padding(14.dp),
            color = WarmWhite,
            style = MaterialTheme.typography.titleMedium,
        )
    }
}

@Composable
private fun Pill(text: String, active: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Text(
        text,
        modifier.clip(CircleShape)
            .background(if (active) ToscaDeep else NightIndigo)
            .border(1.dp, if (active) Tosca else ChromeDark, CircleShape)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp)
            .wrapContentWidth(),
        color = WarmWhite,
        maxLines = 1,
        style = MaterialTheme.typography.labelMedium,
    )
}

@Composable
private fun TrackCard(t: Track, selected: Boolean, favorite: Boolean, onSelect: () -> Unit, onFavorite: () -> Unit, onPlay: () -> Unit) {
    val context = LocalContext.current
    val cover by produceState(covers.get(t.uri), t.uri) { value = withContext(Dispatchers.IO) { loadCover(context, t.uri) } }
    val shape = RoundedCornerShape(18.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(NightIndigo)
            .border(if (selected) 2.5.dp else 1.dp, if (selected) LampYellow else ChromeDark, shape)
            .clickable(onClick = onSelect)
            .padding(9.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(Modifier.size(74.dp).clip(RoundedCornerShape(12.dp)).background(ToscaDeep), contentAlignment = Alignment.Center) {
            val art = cover
            if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Rounded.MusicNote, null, tint = WarmWhite)
        }
        Column(Modifier.weight(1f)) {
            Text(t.title, color = WarmWhite, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Text("- ${t.artist}", color = SoftBlueGrey, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
            val s = t.durationMs / 1000
            Text("${s / 60}:${(s % 60).toString().padStart(2, '0')}", color = LampYellow, style = MaterialTheme.typography.labelSmall)
        }
        Column(horizontalAlignment = Alignment.End) {
            IconButton(onClick = onFavorite) {
                Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorit", tint = Tosca)
            }
            Pill("PLAY", true, Modifier.width(72.dp), onPlay)
        }
    }
}
