package com.minispace.app

import android.appwidget.AppWidgetManager
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.launch

class WidgetConfigureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val appWidgetId = intent.getIntExtra(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        )
        setResult(RESULT_CANCELED, intent)
        if (appWidgetId == AppWidgetManager.INVALID_APPWIDGET_ID) {
            Toast.makeText(this, "Android did not provide a widget ID.", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        setContent {
            val scope = rememberCoroutineScope()
            val widgets by MiniSpaceDatabase.get(this).widgetDao().observeAll()
                .collectAsState(initial = emptyList())
            WidgetConfigScreen(widgets) { selectedId ->
                scope.launch {
                    val saved = getSharedPreferences(WidgetInstanceConfig.PREFERENCES, MODE_PRIVATE)
                        .edit()
                        .putLong(WidgetInstanceConfig.key(appWidgetId), selectedId)
                        .commit()
                    if (!saved) {
                        Toast.makeText(
                            this@WidgetConfigureActivity,
                            "Couldn't save this widget selection. Please try again.",
                            Toast.LENGTH_LONG
                        ).show()
                        return@launch
                    }
                    val glanceId = GlanceAppWidgetManager(this@WidgetConfigureActivity)
                        .getGlanceIdBy(appWidgetId)
                    MiniSpaceGlanceWidget().update(this@WidgetConfigureActivity, glanceId)
                    setResult(
                        RESULT_OK,
                        intent.putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
                    )
                    finish()
                }
            }
        }
    }
}

@Composable
private fun WidgetConfigScreen(widgets: List<DashboardWidget>, onSelect: (Long) -> Unit) {
    MaterialTheme {
        Scaffold { insets ->
            Column(
                Modifier.fillMaxSize().padding(insets).padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text("Choose your home widget", style = MaterialTheme.typography.headlineSmall)
                Text("Each launcher instance can show a different MiniSpace card.")
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    item {
                        WidgetChoice(title = "Digital clock", subtitle = "Time and date") { onSelect(0L) }
                    }
                    items(widgets, key = { it.id }) { widget ->
                        val description = when (widget.type) {
                            "clock" -> "Digital or analog clock"
                            "notes" -> widget.data.ifBlank { "Tap to write a note" }
                            "video" -> "Local video"
                            "youtube" -> "YouTube video"
                            "music" -> "Local music"
                            "gallery" -> "Photo collection"
                            "browser" -> "Web search and shortcuts"
                            "shortcut" -> "Installed app shortcut"
                            else -> "MiniSpace card"
                        }
                        WidgetChoice(title = widget.title, subtitle = description) { onSelect(widget.id) }
                    }
                }
            }
        }
    }
}

@Composable
private fun WidgetChoice(title: String, subtitle: String, onClick: () -> Unit) {
    Card(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall)
            Button(onClick = onClick, modifier = Modifier.padding(top = 8.dp)) { Text("Use this widget") }
        }
    }
}
