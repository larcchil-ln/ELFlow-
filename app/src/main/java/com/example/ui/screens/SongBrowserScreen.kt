package com.example.ui.screens

import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.foundation.shape.CutCornerShape
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import com.example.model.SongRecord
import com.example.ui.components.ELFlowIconType
import com.example.ui.components.GlossyButton
import com.example.ui.components.GlossyIconButton
import com.example.ui.components.GlossyVariant
import com.example.ui.components.LocalButtonClickSfx
import com.example.ui.components.MetalStormStageCanvas
import com.example.ui.components.RecordStats
import com.example.ui.components.gradeColor
import com.example.ui.components.uriFor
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

private enum class SongTab(val label: String, val icon: ImageVector, val accent: Color) {
    SONG("Song", Icons.Rounded.MusicNote, LampYellow),
    REKOR("Rekor", Icons.Rounded.EmojiEvents, Coral),
    TERBARU("Terbaru", Icons.Rounded.NewReleases, Tosca),
    RIWAYAT("Riwayat", Icons.Rounded.History, LightningBlue),
}

@Composable
fun SongBrowserScreen(
    difficulty: Difficulty,
    onDifficulty: (Difficulty) -> Unit,
    onPlay: (Uri) -> Unit,
    errorMessage: String?,
    onBack: () -> Unit,
    records: List<SongRecord>,
    history: List<Pair<String, String>>,
    onStartTutorial: () -> Unit,
    reduceFlashes: Boolean,
    onRemove: (String) -> Unit = {},
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tracks by remember { mutableStateOf(load(context)) }
    var favorites by remember { mutableStateOf(prefs(context).getStringSet("fav", emptySet()).orEmpty().toSet()) }
    var tab by remember { mutableStateOf(SongTab.SONG) }
    var onlyFavorite by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    var searching by remember { mutableStateOf(false) }
    var scanning by remember { mutableStateOf(false) }
    var pending by remember { mutableStateOf<String?>(null) }
    var detail by remember { mutableStateOf<SongRecord?>(null) }
    var removing by remember { mutableStateOf<Track?>(null) }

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

    fun matches(text: String) = query.isBlank() || text.contains(query, ignoreCase = true)
    fun favoriteOk(uri: String?) = !onlyFavorite || uri in favorites

    val byUri = tracks.associateBy { it.uri }
    val shown = when (tab) {
        SongTab.SONG -> tracks.sortedBy { it.title.lowercase() }
        SongTab.TERBARU -> tracks.sortedByDescending { it.addedAt }
        SongTab.RIWAYAT -> history.map { (title, uri) -> byUri[uri] ?: Track(uri, title, "Pernah dimainkan", 0L, 0L) }
        SongTab.REKOR -> emptyList()
    }.filter { favoriteOk(it.uri) && matches("${it.title} ${it.artist}") }
    val shownRecords = if (tab != SongTab.REKOR) emptyList() else
        records.filter { favoriteOk(uriFor(it, history)) && matches(it.title) }

    Box(Modifier.fillMaxSize()) {
        MetalStormStageCanvas(
            cityLightProgress = 0.48f, bassPulse = 0.2f, combo = 0, overdriveActive = false,
            lightningStrength = 0f, lightningSeed = 1, reduceFlashes = reduceFlashes,
            headParallaxX = 0f, headParallaxY = 0f, timeSec = 2.4f, fretboardHorizonYFrac = 0.72f,
            showFlamesAtBottom = false, showBandAndCrowd = false, rainIntensity = 0.5f,
        )
        Column(
            Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                GlossyIconButton(ELFlowIconType.BACK, "Kembali", onBack, testTag = "songs_back_button")
                Text(
                    "PILIH LAGU", Modifier.weight(1f).wrapContentWidth(), color = WarmWhite,
                    style = MaterialTheme.typography.headlineLarge, fontFamily = MetalManiaFontFamily,
                )
                IconButton(onClick = { searching = !searching; query = "" }) { Icon(Icons.Rounded.Search, "Cari", tint = WarmWhite) }
            }
            if (searching) {
                OutlinedTextField(query, { query = it }, Modifier.fillMaxWidth(), singleLine = true, label = { Text("Judul atau artis") })
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SongTab.entries.forEach { t -> ArcadeTab(t, t == tab, Modifier.weight(1f)) { tab = t } }
            }

            val panel = CutCornerShape(topStart = 24.dp, bottomEnd = 24.dp)
            Column(
                Modifier.weight(1f).fillMaxWidth().clip(panel).background(SurfacePoster.copy(alpha = 0.9f))
                    .border(2.dp, tab.accent, panel).padding(10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(tab.label, Modifier.weight(1f).padding(start = 8.dp), color = tab.accent, style = MaterialTheme.typography.headlineMedium)
                    ToolButton(
                        if (onlyFavorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                        "Lagu favorit saja", onlyFavorite,
                    ) { onlyFavorite = !onlyFavorite }
                    ToolButton(Icons.Rounded.CreateNewFolder, "Tambah folder", false) { if (!scanning) folderPicker.launch(null) }
                    ToolButton(Icons.Rounded.Add, "Tambah lagu", false) { if (!scanning) filePicker.launch(arrayOf("audio/*", "application/ogg")) }
                }
                if (errorMessage != null) Text(errorMessage, color = Coral, style = MaterialTheme.typography.labelMedium)
                if (scanning) LinearProgressIndicator(Modifier.fillMaxWidth(), color = tab.accent)

                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (shown.isEmpty() && shownRecords.isEmpty() && !scanning) {
                        item {
                            Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                Text(
                                    when {
                                        query.isNotBlank() -> "Tidak ada lagu yang cocok."
                                        onlyFavorite -> "Belum ada favorit di sini. Ketuk hati pada lagu."
                                        tab == SongTab.REKOR -> "Belum ada rekor. Selesaikan satu lagu."
                                        tab == SongTab.RIWAYAT -> "Belum ada riwayat. Mainkan satu lagu."
                                        else -> "Panggung masih kosong. Tambahkan folder atau lagu."
                                    },
                                    color = SoftBlueGrey, textAlign = TextAlign.Center,
                                )
                                TextButton(onClick = onStartTutorial) { Text("Coba tutorial 20 detik", color = LampYellow) }
                            }
                        }
                    }
                    items(shown, key = { it.uri }) { t ->
                        TrackCard(
                            t, tab.accent, t.uri in favorites,
                            onFavorite = {
                                favorites = if (t.uri in favorites) favorites - t.uri else favorites + t.uri
                                prefs(context).edit().putStringSet("fav", favorites).apply()
                            },
                            onPlay = { pending = t.uri },
                            onDelete = { removing = t },
                        )
                    }
                    items(shownRecords) { r -> RecordCard(r) { detail = r } }
                }
            }
            val bar = CutCornerShape(12.dp)
            Text(
                "★  Total Lagu: ${tracks.size}",
                Modifier.fillMaxWidth().clip(bar).background(ElevatedNavy).border(1.5.dp, LampYellow, bar).padding(14.dp),
                color = WarmWhite, style = MaterialTheme.typography.titleMedium,
            )
        }
    }

    pending?.let { uri ->
        AlertDialog(
            onDismissRequest = { pending = null },
            containerColor = ElevatedNavy,
            title = { Text("Pilih tingkat", color = WarmWhite, style = MaterialTheme.typography.headlineMedium) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Difficulty.entries.forEach { d ->
                        GlossyButton(
                            d.label,
                            onClick = { pending = null; onDifficulty(d); onPlay(Uri.parse(uri)) },
                            modifier = Modifier.fillMaxWidth(),
                            variant = if (d == difficulty) GlossyVariant.GOLD else GlossyVariant.NIGHT,
                            minHeight = 44.dp,
                        )
                    }
                }
            },
            confirmButton = { TextButton(onClick = { pending = null }) { Text("Batal", color = SoftBlueGrey) } },
            dismissButton = { TextButton(onClick = { pending = null; onStartTutorial() }) { Text("Tutorial", color = LampYellow) } },
        )
    }

    removing?.let { t ->
        AlertDialog(
            onDismissRequest = { removing = null },
            containerColor = ElevatedNavy,
            title = { Text("Hapus dari daftar?", color = LampYellow, fontFamily = MetalManiaFontFamily) },
            text = { Text("${t.title}\n\nFile di HP tidak ikut terhapus, rekor tetap tersimpan.", color = WarmWhite) },
            confirmButton = {
                TextButton(onClick = {
                    removing = null
                    tracks = tracks.filter { it.uri != t.uri }
                    save(context, tracks)
                    favorites = favorites - t.uri
                    prefs(context).edit().putStringSet("fav", favorites).apply()
                    onRemove(t.uri)
                }) { Text("Hapus", color = Coral) }
            },
            dismissButton = { TextButton(onClick = { removing = null }) { Text("Batal", color = SoftBlueGrey) } },
        )
    }

    detail?.let { r ->
        val uri = uriFor(r, history)
        AlertDialog(
            onDismissRequest = { detail = null },
            containerColor = ElevatedNavy,
            title = { Text(r.title, color = WarmWhite, maxLines = 2, overflow = TextOverflow.Ellipsis) },
            text = { Column(Modifier.verticalScroll(rememberScrollState())) { RecordStats(r) } },
            confirmButton = {
                TextButton(
                    enabled = uri != null,
                    onClick = {
                        detail = null
                        uri?.let {
                            onDifficulty(Difficulty.entries.firstOrNull { d -> d.name == r.difficulty || d.label == r.difficulty } ?: difficulty)
                            onPlay(Uri.parse(it))
                        }
                    },
                ) { Text(if (uri != null) "Mainkan lagi" else "Pilih ulang file-nya", color = if (uri != null) LampYellow else MutedSlate) }
            },
            dismissButton = { TextButton(onClick = { detail = null }) { Text("Tutup", color = SoftBlueGrey) } },
        )
    }
}

/** Tombol arcade 3D: bibir bawah tebal, turun saat aktif. */
@Composable
private fun ArcadeTab(tab: SongTab, active: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val click = LocalButtonClickSfx.current
    val shape = CutCornerShape(topStart = 16.dp, bottomEnd = 16.dp)
    val content = if (active) DeepAbyss else WarmWhite
    Box(modifier.height(76.dp).clickable { click(); onClick() }) {
        Box(Modifier.fillMaxWidth().height(70.dp).offset(y = 6.dp).clip(shape).background(tab.accent.copy(alpha = 0.45f)))
        Column(
            Modifier.fillMaxWidth().height(70.dp).offset(y = if (active) 4.dp else 0.dp).clip(shape)
                .background(Brush.verticalGradient(if (active) listOf(WarmWhite, tab.accent) else listOf(ElevatedNavy, NightIndigo)))
                .border(2.dp, tab.accent, shape),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            Icon(tab.icon, null, Modifier.size(28.dp), tint = if (active) DeepAbyss else tab.accent)
            Text(tab.label, color = content, maxLines = 1, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable
private fun ToolButton(icon: ImageVector, label: String, active: Boolean, onClick: () -> Unit) {
    val shape = CutCornerShape(10.dp)
    Box(
        Modifier.size(48.dp).clip(shape).background(if (active) BloodRed else ElevatedNavy)
            .border(1.5.dp, ChromeMid, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Icon(icon, label, tint = WarmWhite) }
}

@Composable
private fun TrackCard(t: Track, accent: Color, favorite: Boolean, onFavorite: () -> Unit, onPlay: () -> Unit, onDelete: () -> Unit) {
    val context = LocalContext.current
    val cover by produceState(covers.get(t.uri), t.uri) { value = withContext(Dispatchers.IO) { loadCover(context, t.uri) } }
    val s = t.durationMs / 1000
    val time = if (s > 0) "${s / 60}:${(s % 60).toString().padStart(2, '0')}" else ""
    CardFrame(accent, onPlay) {
        Box(Modifier.size(84.dp).clip(CutCornerShape(12.dp)).background(ToscaDeep), contentAlignment = Alignment.Center) {
            val art = cover
            if (art != null) Image(art, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
            else Icon(Icons.Rounded.MusicNote, null, Modifier.size(36.dp), tint = accent)
        }
        Column(Modifier.weight(1f)) {
            Text(t.title, color = WarmWhite, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Text(t.artist, color = SoftBlueGrey, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.labelMedium)
            Text(time, color = LampYellow, style = MaterialTheme.typography.labelSmall)
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            IconButton(onClick = onFavorite) {
                Icon(if (favorite) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder, "Favorit", tint = Coral)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.Delete, "Hapus dari daftar", tint = SoftBlueGrey)
            }
            Icon(Icons.Rounded.PlayArrow, "Mainkan", Modifier.size(40.dp).clip(CircleShape).background(LampYellow).padding(6.dp), tint = DeepAbyss)
        }
    }
}

@Composable
private fun RecordCard(r: SongRecord, onClick: () -> Unit) {
    CardFrame(gradeColor(r.bestGrade), onClick) {
        Box(Modifier.size(84.dp).clip(CutCornerShape(12.dp)).background(ToscaDeep), contentAlignment = Alignment.Center) {
            Text(r.bestGrade, color = gradeColor(r.bestGrade), style = MaterialTheme.typography.displayMedium)
        }
        Column(Modifier.weight(1f)) {
            Text(r.title, color = WarmWhite, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.titleMedium)
            Text("${r.difficulty}, akurasi ${r.bestAccuracy}%", color = SoftBlueGrey, style = MaterialTheme.typography.labelMedium)
            Text("${r.bestScore}", color = LampYellow, style = MaterialTheme.typography.titleLarge)
        }
    }
}

@Composable
private fun CardFrame(accent: Color, onClick: () -> Unit, content: @Composable RowScope.() -> Unit) {
    val shape = CutCornerShape(topEnd = 20.dp, bottomStart = 20.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(Brush.horizontalGradient(listOf(ElevatedNavy, DeepAbyss)))
            .border(1.5.dp, accent, shape).clickable(onClick = onClick).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}
