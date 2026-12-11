package com.minispace.app

import android.app.WallpaperManager
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.widget.Toast
import android.provider.OpenableColumns
import android.media.MediaMetadataRetriever
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Slider
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import coil.compose.AsyncImage
import kotlinx.coroutines.delay
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

private const val DASHBOARD_TAG = "MiniSpaceDashboard"

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val videoUri = intent.getStringExtra(EXTRA_WIDGET_VIDEO_URI)
        setContent { MiniSpaceDashboard(videoUri) }
    }

    companion object {
        const val VIDEO_URI_KEY = "video_uri"
        const val EXTRA_WIDGET_VIDEO_URI = "com.minispace.app.extra.WIDGET_VIDEO_URI"
    }
}

private data class WidgetKind(
    val id: String,
    val title: String,
    val subtitle: String,
    val icon: String
)

private val widgetKinds = listOf(
    WidgetKind("youtube", "YouTube", "Open a video from YouTube", "▶"),
    WidgetKind(WidgetTypes.LOCAL_VIDEO, "Local video", "Play a video from your phone", "▣"),
    WidgetKind("music", "Music", "Listen to selected audio", "♫"),
    WidgetKind("gallery", "Gallery", "Rotate through selected photos", "▧"),
    WidgetKind("browser", "Browser", "Search or open a website", "◎"),
    WidgetKind("clock", "Clock", "Digital clock and date", "◷"),
    WidgetKind("notes", "Notes", "Keep a note on your dashboard", "☷"),
    WidgetKind("shortcut", "App shortcut", "Open an installed app", "✦")
)

private val backdrops = listOf(
    listOf(Color(0xFF080B1B), Color(0xFF17153A)),
    listOf(Color(0xFF08151C), Color(0xFF122F40)),
    listOf(Color(0xFF1A1028), Color(0xFF311A49)),
    listOf(Color(0xFFF2F5FB), Color(0xFFE5EAF6))
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MiniSpaceDashboard(initialVideoUri: String?) {
    val context = LocalContext.current
    val database = remember { MiniSpaceDatabase.get(context) }
    val preferences = remember { MiniSpacePreferences(context) }
    val widgets by database.widgetDao().observeAll().collectAsState(initial = emptyList())
    val dark by preferences.darkTheme.collectAsState(initial = true)
    val backgroundIndex by preferences.background.collectAsState(initial = 0)
    val scope = rememberCoroutineScope()
    val colors = if (dark) darkColorScheme(
        primary = Color(0xFF78DFFF),
        secondary = Color(0xFFC09BFF),
        background = Color(0xFF080B1B),
        surface = Color(0xFF151932)
    ) else lightColorScheme(
        primary = Color(0xFF2658C8),
        secondary = Color(0xFF7049B8),
        background = Color(0xFFF2F5FB),
        surface = Color.White
    )

    var pendingWidgetId by rememberSaveable { mutableStateOf<Long?>(null) }
    var youtubeDialog by remember { mutableStateOf<Long?>(null) }
    var noteDialog by remember { mutableStateOf<DashboardWidget?>(null) }
    var shortcutDialog by remember { mutableStateOf<Long?>(null) }
    var playback by remember { mutableStateOf<PlaybackRequest?>(null) }
    var appChoices by remember { mutableStateOf(emptyList<Pair<String, String>>()) }
    var clockNow by remember { mutableStateOf(LocalDateTime.now()) }

    val openDocument = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val id = pendingWidgetId
        if (uri != null && id != null) {
            val permissionSaved = runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }.onFailure {
                Log.e(DASHBOARD_TAG, "Failed to persist access to selected video: $uri", it)
                Toast.makeText(context, "Access could not be saved. Please select the file again.", Toast.LENGTH_LONG).show()
            }.isSuccess
            if (permissionSaved) {
                scope.launch {
                    try {
                        val item = database.widgetDao().getById(id)
                            ?: error("Local video card $id no longer exists")
                        check(item.type == WidgetTypes.LOCAL_VIDEO) {
                            "Selected file was returned for a non-video card (id=$id, type=${item.type})"
                        }
                        val title = readableMediaName(context, uri)
                        check(database.widgetDao().updateContent(id, title, uri.toString()) == 1) {
                            "Local video card $id could not be updated"
                        }
                        context.getSharedPreferences("minispace", 0).edit()
                            .putString(MainActivity.VIDEO_URI_KEY, uri.toString()).apply()
                        refreshMiniSpaceWidgets(context)
                    } catch (error: Exception) {
                        Log.e(DASHBOARD_TAG, "Failed to save selected video for card $id", error)
                        Toast.makeText(context, "Couldn't save this video. Please try selecting it again.", Toast.LENGTH_LONG).show()
                    }
                }
            } else scope.launch { removeEmptyCard(database, id); refreshMiniSpaceWidgets(context) }
        } else if (id != null) {
            scope.launch { removeEmptyCard(database, id); refreshMiniSpaceWidgets(context) }
        }
        pendingWidgetId = null
    }
    val openMultiple = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        val id = pendingWidgetId
        if (id != null && uris.isNotEmpty()) {
            val permissionsSaved = uris.all { uri ->
                runCatching {
                    context.contentResolver.takePersistableUriPermission(
                        uri,
                        Intent.FLAG_GRANT_READ_URI_PERMISSION
                    )
                }.isSuccess
            }
            if (permissionsSaved) {
                scope.launch {
                    try {
                        val item = database.widgetDao().getById(id)
                            ?: error("Media card $id no longer exists")
                        val title = if (item.type == "music") readableMediaName(context, uris.first()) else item.title
                        check(database.widgetDao().updateContent(id, title, uris.joinToString("|")) == 1) {
                            "Media card $id could not be updated"
                        }
                        refreshMiniSpaceWidgets(context)
                    } catch (error: Exception) {
                        Log.e(DASHBOARD_TAG, "Failed to save selected files for card $id", error)
                        Toast.makeText(context, "Couldn't save the selected files.", Toast.LENGTH_LONG).show()
                    }
                }
            } else {
                Toast.makeText(context, "Some selected files could not be kept. Please choose them again.", Toast.LENGTH_LONG).show()
                scope.launch { removeEmptyCard(database, id); refreshMiniSpaceWidgets(context) }
            }
        } else if (id != null) {
            scope.launch { removeEmptyCard(database, id); refreshMiniSpaceWidgets(context) }
        }
        pendingWidgetId = null
    }

    LaunchedEffect(Unit) {
        while (true) {
            clockNow = LocalDateTime.now()
            delay(1_000)
        }
    }
    LaunchedEffect(initialVideoUri) {
        if (!initialVideoUri.isNullOrBlank()) {
            playback = PlaybackRequest(listOf(initialVideoUri), false)
        }
    }

    MaterialTheme(colorScheme = colors) {
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(backdrops[backgroundIndex.coerceIn(backdrops.indices)])
            )
        ) {
            Scaffold(
                containerColor = Color.Transparent,
                topBar = {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 22.dp, vertical = 16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            Modifier.size(44.dp).clip(RoundedCornerShape(15.dp))
                                .background(Brush.linearGradient(listOf(Color(0xFF13D9FF), Color(0xFF7248FF)))),
                            contentAlignment = Alignment.Center
                        ) {
                            Text("✦", color = Color.White, fontSize = 25.sp, fontWeight = FontWeight.Bold)
                        }
                        Column(Modifier.weight(1f).padding(start = 12.dp)) {
                            Text("MiniSpace", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("YOUR PERSONAL WIDGET SPACE", style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary, letterSpacing = 1.2.sp)
                        }
                        IconButton(onClick = {
                            scope.launch { preferences.setDarkTheme(!dark) }
                        }) { Icon(Icons.Default.Brightness4, contentDescription = "Toggle theme") }
                        IconButton(onClick = {
                            scope.launch { preferences.setBackground((backgroundIndex + 1) % backdrops.size) }
                        }) { Icon(Icons.Default.Palette, contentDescription = "Change background") }
                    }
                }
            ) { inset ->
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(inset),
                    contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 20.dp, end = 20.dp, bottom = 32.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    item {
                        HeroPanel(
                            now = clockNow,
                            count = widgets.size,
                            onPin = {
                                val manager = AppWidgetManager.getInstance(context)
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O &&
                                    manager.isRequestPinAppWidgetSupported
                                ) {
                                    manager.requestPinAppWidget(
                                        ComponentName(context, MiniSpaceWidgetReceiver::class.java),
                                        null,
                                        null
                                    )
                                } else {
                                    context.startActivity(Intent(Settings.ACTION_HOME_SETTINGS))
                                    Toast.makeText(context, "Add MiniSpace from your launcher's Widgets menu.", Toast.LENGTH_LONG).show()
                                }
                            },
                            onWallpaper = {
                                val chosen = context.getSharedPreferences("minispace", 0)
                                    .getString(MainActivity.VIDEO_URI_KEY, null)
                                if (chosen == null) {
                                    Toast.makeText(context, "Add a local video widget and select a video first.", Toast.LENGTH_LONG).show()
                                } else {
                                    context.startActivity(Intent(WallpaperManager.ACTION_CHANGE_LIVE_WALLPAPER).apply {
                                        putExtra(WallpaperManager.EXTRA_LIVE_WALLPAPER_COMPONENT,
                                            ComponentName(context, VideoWallpaperService::class.java))
                                    })
                                }
                            }
                        )
                    }
                    item {
                        Column {
                            Text("Build your dashboard", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Add as many cards as you need. Reorder and resize them below.",
                                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .7f))
                        }
                    }
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                            widgetKinds.chunked(2).forEach { row ->
                                Row(horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                                    row.forEach { kind ->
                                        AddWidgetTile(kind, Modifier.weight(1f)) {
                                            scope.launch {
                                                val id = try {
                                                    database.widgetDao().insert(
                                                        DashboardWidget(
                                                            type = kind.id,
                                                            title = kind.title,
                                                            orderIndex = widgets.size
                                                        )
                                                    )
                                                } catch (error: Exception) {
                                                    Log.e(DASHBOARD_TAG, "Failed to create ${kind.id} dashboard card", error)
                                                    Toast.makeText(context, "Couldn't create this widget.", Toast.LENGTH_LONG).show()
                                                    return@launch
                                                }
                                                if (id <= 0L) {
                                                    Log.e(DASHBOARD_TAG, "Room returned an invalid ID for ${kind.id}: $id")
                                                    Toast.makeText(context, "Couldn't create this widget.", Toast.LENGTH_LONG).show()
                                                    return@launch
                                                }
                                                refreshMiniSpaceWidgets(context)
                                                when (kind.id) {
                                                    WidgetTypes.LOCAL_VIDEO -> { pendingWidgetId = id; openDocument.launch(arrayOf("video/*")) }
                                                    "music" -> { pendingWidgetId = id; openMultiple.launch(arrayOf("audio/*")) }
                                                    "gallery" -> { pendingWidgetId = id; openMultiple.launch(arrayOf("image/*")) }
                                                    "youtube" -> youtubeDialog = id
                                                    "notes" -> noteDialog = DashboardWidget(id = id, type = kind.id, title = kind.title)
                                                    "shortcut" -> {
                                                        shortcutDialog = id
                                                        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
                                                        appChoices = context.packageManager.queryIntentActivities(launcher, 0)
                                                            .mapNotNull { info ->
                                                                val pkg = info.activityInfo?.packageName ?: return@mapNotNull null
                                                                pkg to info.loadLabel(context.packageManager).toString()
                                                            }.distinctBy { it.first }.sortedBy { it.second.lowercase() }
                                                    }
                                                    "browser" -> context.startActivity(Intent(context, BrowserActivity::class.java))
                                                }
                                            }
                                        }
                                    }
                                    if (row.size == 1) Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                    item {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text("Your space", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                            Text("${widgets.size} ${if (widgets.size == 1) "widget" else "widgets"}",
                                style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                    if (widgets.isEmpty()) {
                        item { EmptyPanel() }
                    } else {
                        items(widgets, key = { it.id }) { item ->
                            WidgetCard(
                                widget = item,
                                clockNow = clockNow,
                                modifier = Modifier.animateContentSize(),
                                onOpen = {
                                    when (item.type) {
                                        WidgetTypes.LOCAL_VIDEO -> if (item.data.isNotBlank()) playback = PlaybackRequest(listOf(item.data), false)
                                        "music" -> {
                                            val files = item.data.split("|").filter(String::isNotBlank)
                                            if (files.isNotEmpty()) playback = PlaybackRequest(files, true)
                                        }
                                        "gallery" -> if (item.data.isNotBlank()) {
                                            val files = item.data.split("|").filter(String::isNotBlank)
                                            scope.launch {
                                                database.widgetDao().updateContent(item.id, item.title, (files.drop(1) + files.first()).joinToString("|"))
                                                refreshMiniSpaceWidgets(context)
                                            }
                                        }
                                        "youtube" -> {
                                            val url = Uri.parse(item.data.ifBlank { "https://www.youtube.com" })
                                            context.startActivity(Intent(Intent.ACTION_VIEW, url))
                                        }
                                        "browser" -> context.startActivity(Intent(context, BrowserActivity::class.java))
                                        "notes" -> noteDialog = item
                                        "shortcut" -> {
                                            val launchIntent = context.packageManager.getLaunchIntentForPackage(item.data)
                                            if (launchIntent != null) context.startActivity(launchIntent)
                                            else Toast.makeText(context, "This app is no longer installed.", Toast.LENGTH_SHORT).show()
                                        }
                                    }
                                },
                                onResize = {
                                    scope.launch {
                                        database.widgetDao().updateSize(item.id, (item.size % 3) + 1)
                                        refreshMiniSpaceWidgets(context)
                                    }
                                },
                                onToggleClock = {
                                    scope.launch {
                                        database.widgetDao().updateContent(
                                            item.id, item.title, if (item.data == "analog") "digital" else "analog"
                                        )
                                        refreshMiniSpaceWidgets(context)
                                    }
                                },
                                onAspectModeChange = { mode ->
                                    scope.launch {
                                        database.widgetDao().updateVideoAspectMode(item.id, mode)
                                        refreshMiniSpaceWidgets(context)
                                    }
                                },
                                onChangeVideo = {
                                    pendingWidgetId = item.id
                                    openDocument.launch(arrayOf("video/*"))
                                },
                                onDelete = {
                                    scope.launch { database.widgetDao().delete(item.id); refreshMiniSpaceWidgets(context) }
                                },
                                onMove = { delta ->
                                    val index = widgets.indexOfFirst { it.id == item.id }
                                    val target = index + delta
                                    if (target in widgets.indices) {
                                        scope.launch {
                                            database.widgetDao().updateOrder(item.id, widgets[target].orderIndex)
                                            database.widgetDao().updateOrder(widgets[target].id, item.orderIndex)
                                            refreshMiniSpaceWidgets(context)
                                        }
                                    }
                                }
                            )
                        }
                    }
                    item {
                        Text("Home-screen placement and resize handles are controlled by your launcher. Add multiple MiniSpace widgets and configure each to show a saved dashboard card.",
                            style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f),
                            modifier = Modifier.padding(top = 6.dp))
                    }
                }
            }
        }
    }

    if (youtubeDialog != null) {
        EditFieldsDialog(
            title = "Add a YouTube video",
            fields = listOf("Video title", "YouTube URL"),
            initial = listOf("", ""),
            onDismiss = {
                val id = youtubeDialog
                youtubeDialog = null
                if (id != null) scope.launch {
                    if (widgets.firstOrNull { it.id == id }?.data.isNullOrBlank()) {
                        database.widgetDao().delete(id)
                        refreshMiniSpaceWidgets(context)
                    }
                }
            },
            onSave = { values ->
                val id = youtubeDialog ?: return@EditFieldsDialog
                val raw = values.getOrElse(1) { "" }.trim()
                val valid = runCatching { Uri.parse(raw).host?.contains("youtube.com") == true || Uri.parse(raw).host?.contains("youtu.be") == true }.getOrDefault(false)
                if (!valid) Toast.makeText(context, "Enter a valid YouTube link.", Toast.LENGTH_SHORT).show()
                else scope.launch {
                    database.widgetDao().updateContent(id, values.firstOrNull()?.ifBlank { "YouTube video" } ?: "YouTube video", raw)
                    refreshMiniSpaceWidgets(context)
                    youtubeDialog = null
                }
            }
        )
    }
    if (noteDialog != null) {
        val note = noteDialog!!
        EditFieldsDialog(
            title = if (note.data.isBlank()) "Create a note" else "Edit note",
            fields = listOf("Title", "Write your note"),
            initial = listOf(note.title.takeUnless { it == "Notes" } ?: "", note.data),
            onDismiss = { noteDialog = null },
            onSave = { values ->
                scope.launch {
                    database.widgetDao().updateContent(note.id, values[0].ifBlank { "Note" }, values[1])
                    refreshMiniSpaceWidgets(context)
                    noteDialog = null
                }
            }
        )
    }
    if (shortcutDialog != null) {
        fun dismissShortcut() {
            val id = shortcutDialog
            shortcutDialog = null
            if (id != null) scope.launch {
                if (widgets.firstOrNull { it.id == id }?.data.isNullOrBlank()) {
                    database.widgetDao().delete(id)
                    refreshMiniSpaceWidgets(context)
                }
            }
        }
        AlertDialog(
            onDismissRequest = ::dismissShortcut,
            title = { Text("Choose an installed app") },
            text = {
                if (appChoices.isEmpty()) Text("No launchable apps were found.")
                else LazyColumn(Modifier.height(360.dp)) {
                    items(appChoices, key = { it.first }) { (packageName, label) ->
                        TextButton(onClick = {
                            val id = shortcutDialog ?: return@TextButton
                            scope.launch {
                                database.widgetDao().updateContent(id, label, packageName)
                                refreshMiniSpaceWidgets(context)
                                shortcutDialog = null
                            }
                        }, modifier = Modifier.fillMaxWidth()) { Text(label, modifier = Modifier.weight(1f)) }
                    }
                }
            },
            confirmButton = { TextButton(onClick = ::dismissShortcut) { Text("Close") } }
        )
    }
    if (playback != null) {
        MediaDialog(request = playback!!, onDismiss = { playback = null })
    }
}

private data class PlaybackRequest(val uris: List<String>, val audio: Boolean)

private suspend fun removeEmptyCard(database: MiniSpaceDatabase, id: Long) {
    val card = database.widgetDao().getById(id) ?: return
    if (card.data.isBlank()) database.widgetDao().delete(id)
}

@Composable
private fun HeroPanel(now: LocalDateTime, count: Int, onPin: () -> Unit, onWallpaper: () -> Unit) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xCC111735))
    ) {
        Column(Modifier.padding(20.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(now.format(DateTimeFormatter.ofPattern("HH:mm")), fontSize = 42.sp, fontWeight = FontWeight.Light, color = Color.White)
                    Text(now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM")), color = Color(0xFFAAB5DF))
                }
                Box(
                    Modifier.size(72.dp).clip(CircleShape)
                        .background(Brush.linearGradient(listOf(Color(0xFF0EDBFF), Color(0xFF8F56FF)))),
                    contentAlignment = Alignment.Center
                ) { Text("✦", fontSize = 42.sp, color = Color.White) }
            }
            Spacer(Modifier.height(14.dp))
            Text("$count dashboard ${if (count == 1) "widget" else "widgets"} configured", color = Color(0xFFAAB5DF))
            Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                Button(onClick = onPin, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Add, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Add to home")
                }
                OutlinedButton(onClick = onWallpaper, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Default.Wallpaper, contentDescription = null); Spacer(Modifier.width(6.dp)); Text("Video wallpaper")
                }
            }
        }
    }
}

@Composable
private fun AddWidgetTile(kind: WidgetKind, modifier: Modifier, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = modifier.height(76.dp),
        shape = RoundedCornerShape(17.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .88f))
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 13.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(kind.icon, color = MaterialTheme.colorScheme.primary, fontSize = 22.sp)
            Column(Modifier.weight(1f).padding(start = 10.dp)) {
                Text(kind.title, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(kind.subtitle, style = MaterialTheme.typography.labelSmall, maxLines = 1, overflow = TextOverflow.Ellipsis,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = .65f))
            }
        }
    }
}

@Composable
private fun EmptyPanel() {
    Card(shape = RoundedCornerShape(22.dp), colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .74f))) {
        Column(Modifier.fillMaxWidth().padding(24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text("✦", fontSize = 36.sp, color = MaterialTheme.colorScheme.primary)
            Text("Your space is ready", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
            Text("Choose a tile above to add your first mini widget.", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .68f))
        }
    }
}

private fun readableMediaName(context: android.content.Context, uri: Uri): String {
    val displayName = runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.getString(0) else null
        }
    }.getOrNull()
    return displayName?.substringBeforeLast('.', displayName)?.ifBlank { "Audio track" } ?: "Audio track"
}

private fun readTrackTitle(context: android.content.Context, uri: String): String {
    val retriever = MediaMetadataRetriever()
    val metadataTitle = try {
        runCatching {
            retriever.setDataSource(context, Uri.parse(uri))
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
        }.getOrNull()
    } finally {
        retriever.release()
    }
    return metadataTitle?.takeIf(String::isNotBlank) ?: readableMediaName(context, Uri.parse(uri))
}

@Composable
private fun WidgetCard(
    widget: DashboardWidget,
    clockNow: LocalDateTime,
    modifier: Modifier,
    onOpen: () -> Unit,
    onResize: () -> Unit,
    onToggleClock: () -> Unit,
    onAspectModeChange: (String) -> Unit,
    onChangeVideo: () -> Unit,
    onDelete: () -> Unit,
    onMove: (Int) -> Unit
) {
    val context = LocalContext.current
    val kind = widgetKinds.first { it.id == widget.type }
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface.copy(alpha = .92f))
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.size(38.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary.copy(alpha = .14f)),
                    contentAlignment = Alignment.Center) { Text(kind.icon, color = MaterialTheme.colorScheme.primary, fontSize = 20.sp) }
                Column(Modifier.weight(1f).padding(start = 11.dp)) {
                    Text(widget.title, fontWeight = FontWeight.Bold)
                    Text(kind.title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                }
                IconButton(onClick = { onMove(-1) }) { Icon(Icons.Default.ArrowUpward, "Move up") }
                IconButton(onClick = { onMove(1) }) { Icon(Icons.Default.ArrowDownward, "Move down") }
                IconButton(onClick = onResize) {
                    Icon(if (widget.size == 3) Icons.Default.ExpandLess else Icons.Default.ExpandMore, "Change card size")
                }
                IconButton(onClick = onDelete) { Icon(Icons.Default.Delete, "Remove widget") }
            }
            Spacer(Modifier.height(12.dp))
            when (widget.type) {
                "clock" -> {
                    if (widget.data == "analog") {
                        AnalogClock(clockNow, Modifier.size(112.dp))
                    } else {
                        Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(17.dp))
                            .background(Brush.horizontalGradient(listOf(Color(0xFF1B2550), Color(0xFF30205A))))
                            .padding(18.dp)) {
                            Text(clockNow.format(DateTimeFormatter.ofPattern("HH:mm:ss")), fontSize = 32.sp, color = Color.White)
                            Text(clockNow.format(DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy")), color = Color(0xFFB7C7FF))
                        }
                    }
                    TextButton(onClick = onToggleClock) {
                        Text(if (widget.data == "analog") "Use digital face" else "Use analog face")
                    }
                }
                "notes" -> {
                    Text(widget.data.ifBlank { "Tap Edit to write your note." }, maxLines = if (widget.size == 3) 8 else 3,
                        overflow = TextOverflow.Ellipsis, color = MaterialTheme.colorScheme.onSurface.copy(alpha = .8f))
                    TextButton(onClick = onOpen) { Text(if (widget.data.isBlank()) "Create note" else "Edit note") }
                }
                "gallery" -> {
                    val files = widget.data.split("|").filter(String::isNotBlank)
                    if (files.isNotEmpty()) {
                        AsyncImage(model = files.first(), contentDescription = "Selected photo",
                            modifier = Modifier.fillMaxWidth().height(if (widget.size == 3) 240.dp else 150.dp).clip(RoundedCornerShape(15.dp)))
                        TextButton(onClick = onOpen) { Text("Next photo  ·  ${files.size} selected") }
                    } else Text("Choose photos to create a rotating gallery.")
                }
                WidgetTypes.LOCAL_VIDEO, "youtube" -> {
                    if (widget.data.isNotBlank() && widget.type == WidgetTypes.LOCAL_VIDEO) {
                        LocalMediaThumbnail(
                            mediaUri = widget.data,
                            modifier = Modifier.fillMaxWidth().height(if (widget.size == 3) 220.dp else 132.dp).clip(RoundedCornerShape(15.dp))
                        )
                    } else if (widget.type == "youtube" && widget.data.isNotBlank()) {
                        val videoId = Uri.parse(widget.data).getQueryParameter("v")
                            ?: Uri.parse(widget.data).lastPathSegment
                        if (!videoId.isNullOrBlank()) {
                            AsyncImage(model = "https://img.youtube.com/vi/$videoId/hqdefault.jpg",
                                contentDescription = "YouTube video thumbnail",
                                modifier = Modifier.fillMaxWidth().height(150.dp).clip(RoundedCornerShape(15.dp)))
                        }
                    }
                    Text(if (widget.data.isBlank()) "Select a file or add a video link to get started."
                        else if (widget.type == WidgetTypes.LOCAL_VIDEO) "Tap to play in MiniSpace" else "Tap to open in YouTube",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .72f))
                    if (widget.type == WidgetTypes.LOCAL_VIDEO) {
                        TextButton(onClick = onChangeVideo) { Text("Change video") }
                        Row(Modifier.horizontalScroll(rememberScrollState())) {
                            listOf(
                                "original" to "Original",
                                "fit" to "Fit",
                                "fill" to "Fill",
                                "crop" to "Crop"
                            ).forEach { (mode, label) ->
                                AssistChip(
                                    onClick = { onAspectModeChange(mode) },
                                    label = { Text(label) },
                                    modifier = Modifier.padding(end = 5.dp)
                                )
                            }
                        }
                    }
                    FilledTonalButton(onClick = onOpen, modifier = Modifier.padding(top = 8.dp)) {
                        Icon(Icons.Default.PlayArrow, null); Text(if (widget.type == WidgetTypes.LOCAL_VIDEO) "Play video" else "Open video")
                    }
                }
                "music" -> {
                    val count = widget.data.split("|").count(String::isNotBlank)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.MusicNote, null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(34.dp))
                        Column(Modifier.weight(1f).padding(start = 8.dp)) {
                            Text(if (count > 0) "$count selected ${if (count == 1) "track" else "tracks"}" else "No tracks selected")
                            Text("Playback and track controls", style = MaterialTheme.typography.bodySmall)
                        }
                        FilledTonalButton(onClick = onOpen) { Text("Play") }
                    }
                }
                "browser" -> {
                    Text("Search the web in MiniSpace", color = MaterialTheme.colorScheme.onSurface.copy(alpha = .8f))
                    Row(Modifier.horizontalScroll(rememberScrollState())) {
                        listOf("Google" to "https://www.google.com", "YouTube" to "https://m.youtube.com", "Wikipedia" to "https://www.wikipedia.org")
                            .forEach { (name, url) ->
                                AssistChip(
                                    onClick = {
                                        context.startActivity(Intent(context, BrowserActivity::class.java)
                                            .putExtra(BrowserActivity.EXTRA_URL, url))
                                    },
                                    label = { Text(name) },
                                    leadingIcon = { Icon(Icons.Default.Language, null) }
                                )
                            }
                    }
                    FilledTonalButton(onClick = onOpen) { Text("Open browser") }
                }
                "shortcut" -> {
                    Text(if (widget.data.isBlank()) "Choose an installed app." else "Tap to open ${widget.title}.",
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = .75f))
                    if (widget.data.isNotBlank()) FilledTonalButton(onClick = onOpen) { Text("Launch app") }
                }
            }
            TextButton(onClick = onResize) { Text("Size ${widget.size}  ·  tap to change") }
        }
    }
}

@Composable
private fun AnalogClock(now: LocalDateTime, modifier: Modifier = Modifier) {
    androidx.compose.foundation.Canvas(modifier = modifier.padding(8.dp)) {
        val center = androidx.compose.ui.geometry.Offset(size.width / 2f, size.height / 2f)
        val radius = size.minDimension * .46f
        drawCircle(Color(0xFF1B2550), radius, center)
        drawCircle(Color(0xFF78DFFF), radius, center, style = androidx.compose.ui.graphics.drawscope.Stroke(width = 3.dp.toPx()))
        repeat(12) { index ->
            val angle = Math.toRadians(index * 30.0 - 90.0)
            val outer = androidx.compose.ui.geometry.Offset(
                center.x + kotlin.math.cos(angle).toFloat() * radius * .82f,
                center.y + kotlin.math.sin(angle).toFloat() * radius * .82f
            )
            val inner = androidx.compose.ui.geometry.Offset(
                center.x + kotlin.math.cos(angle).toFloat() * radius * .72f,
                center.y + kotlin.math.sin(angle).toFloat() * radius * .72f
            )
            drawLine(Color.White, inner, outer, strokeWidth = 2.dp.toPx())
        }
        fun hand(value: Float, max: Float, length: Float, width: Float, color: Color) {
            val angle = Math.toRadians(value / max * 360.0 - 90.0)
            drawLine(
                color,
                center,
                androidx.compose.ui.geometry.Offset(
                    center.x + kotlin.math.cos(angle).toFloat() * radius * length,
                    center.y + kotlin.math.sin(angle).toFloat() * radius * length
                ),
                strokeWidth = width.dp.toPx(),
                cap = androidx.compose.ui.graphics.StrokeCap.Round
            )
        }
        hand(now.hour % 12 + now.minute / 60f, 12f, .48f, 4f, Color.White)
        hand(now.minute + now.second / 60f, 60f, .68f, 3f, Color(0xFF78DFFF))
        hand(now.second.toFloat(), 60f, .72f, 1.5f, Color(0xFFC09BFF))
        drawCircle(Color(0xFFC09BFF), radius * .06f, center)
    }
}

@Composable
private fun EditFieldsDialog(
    title: String,
    fields: List<String>,
    initial: List<String>,
    onDismiss: () -> Unit,
    onSave: (List<String>) -> Unit
) {
    val values = remember(title, initial) { initial.toMutableStateList() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                fields.forEachIndexed { index, label ->
                    OutlinedTextField(
                        value = values.getOrElse(index) { "" },
                        onValueChange = { values[index] = it },
                        label = { Text(label) },
                        modifier = Modifier.fillMaxWidth(),
                        minLines = if (label.contains("note", true)) 3 else 1
                    )
                }
            }
        },
        confirmButton = { TextButton(onClick = { onSave(values.toList()) }) { Text("Save") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
    )
}

@Composable
private fun MediaDialog(request: PlaybackRequest, onDismiss: () -> Unit) {
    val context = LocalContext.current
    val player = remember(request.uris) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItems(request.uris.map { MediaItem.fromUri(Uri.parse(it)) })
            prepare()
            playWhenReady = true
        }
    }
    var playing by remember { mutableStateOf(player.isPlaying) }
    var trackName by remember { mutableStateOf("") }
    var progress by remember { mutableFloatStateOf(0f) }
    var duration by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(player) {
        var previousIndex = -1
        while (true) {
            playing = player.isPlaying
            duration = player.duration.takeIf { it > 0 }?.toFloat() ?: 0f
            progress = player.currentPosition.toFloat()
            val index = player.currentMediaItemIndex
            if (request.audio && index in request.uris.indices && index != previousIndex) {
                trackName = withContext(Dispatchers.IO) { readTrackTitle(context, request.uris[index]) }
                previousIndex = index
            }
            delay(500)
        }
    }
    androidx.compose.runtime.DisposableEffect(player) {
        val listener = object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) { playing = isPlaying }
            override fun onPlayerError(error: androidx.media3.common.PlaybackException) {
                Toast.makeText(context, "This file is unavailable or uses an unsupported format.", Toast.LENGTH_LONG).show()
            }
        }
        player.addListener(listener)
        onDispose { player.removeListener(listener); player.release() }
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (request.audio) "MiniSpace Music" else "MiniSpace Video") },
        text = {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (!request.audio) {
                    AndroidView(
                        factory = { viewContext -> PlayerView(viewContext).apply { this.player = player; useController = true } },
                        modifier = Modifier.fillMaxWidth().aspectRatio(16f / 9f)
                    )
                } else {
                    Text(trackName.ifBlank { "Loading track…" }, modifier = Modifier.padding(12.dp))
                    Text("Track ${player.currentMediaItemIndex + 1} of ${request.uris.size}",
                        style = MaterialTheme.typography.bodySmall)
                }
                if (request.audio) {
                    Slider(
                        value = if (duration > 0) (progress / duration).coerceIn(0f, 1f) else 0f,
                        onValueChange = { if (duration > 0) player.seekTo((duration * it).toLong()) },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = { player.seekToPreviousMediaItem() }) { Text("Previous") }
                        FilledTonalButton(onClick = { if (player.isPlaying) player.pause() else player.play() }) {
                            Text(if (playing) "Pause" else "Play")
                        }
                        TextButton(onClick = { player.seekToNextMediaItem() }) { Text("Next") }
                    }
                }
            }
        },
        confirmButton = { TextButton(onClick = onDismiss) { Text("Close") } }
    )
}

@Composable
private fun LocalMediaThumbnail(mediaUri: String, modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val thumbnail by androidx.compose.runtime.produceState<android.graphics.Bitmap?>(initialValue = null, mediaUri) {
        value = withContext(Dispatchers.IO) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, Uri.parse(mediaUri))
                retriever.getFrameAtTime(0)
            } catch (_: java.io.IOException) {
                null
            } catch (_: SecurityException) {
                null
            } catch (_: IllegalArgumentException) {
                null
            } catch (_: IllegalStateException) {
                null
            } finally {
                retriever.release()
            }
        }
    }
    if (thumbnail != null) {
        Image(bitmap = thumbnail!!.asImageBitmap(), contentDescription = "Selected video thumbnail", modifier = modifier)
    } else {
        Box(
            modifier.background(Color(0xFF202846)),
            contentAlignment = Alignment.Center
        ) { Text("Video preview unavailable", color = Color.White) }
    }
}
