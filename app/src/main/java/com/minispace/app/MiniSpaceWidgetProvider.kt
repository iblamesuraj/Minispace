package com.minispace.app

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.appwidget.GlanceAppWidgetManager
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter

class MiniSpaceGlanceWidget : GlanceAppWidget() {
    override suspend fun provideGlance(context: android.content.Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val selectedId = context.getSharedPreferences("widget_instances", android.content.Context.MODE_PRIVATE)
            .getLong("item_$appWidgetId", 0L)
        val selectedWidget = if (selectedId == 0L) null else
            MiniSpaceDatabase.get(context).widgetDao().observeAll().first().firstOrNull { it.id == selectedId }

        provideContent {
            val now = LocalDateTime.now()
            val selectedData = selectedWidget?.data.orEmpty()
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .background(ColorProvider(Color(0xFF10132B)))
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(18.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
                horizontalAlignment = Alignment.Horizontal.Start
            ) {
                Text(
                    text = selectedWidget?.title ?: now.format(DateTimeFormatter.ofPattern("HH:mm")),
                    style = TextStyle(color = ColorProvider(Color.White), fontSize = 27.sp)
                )
                Spacer(GlanceModifier.height(4.dp))
                Text(
                    text = when (selectedWidget?.type) {
                        "clock" -> now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))
                        "notes" -> selectedData.ifBlank { "Tap to write a note" }.take(90)
                        "gallery" -> "${selectedData.split("|").count(String::isNotBlank)} selected photos"
                        "video" -> if (selectedData.isBlank()) "Select a local video" else "Tap to play this video"
                        "youtube" -> "Tap to open this YouTube video"
                        "music" -> "${selectedData.split("|").count(String::isNotBlank)} selected tracks"
                        "browser" -> "Tap to search or browse"
                        "shortcut" -> "Tap to open this app"
                        else -> now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))
                    },
                    style = TextStyle(color = ColorProvider(Color(0xFFB7C7FF)), fontSize = 13.sp)
                )
                Row(modifier = GlanceModifier.padding(top = 12.dp)) {
                    Text("✦", style = TextStyle(color = ColorProvider(Color(0xFF51D6FF)), fontSize = 18.sp))
                    Text(
                        text = " MiniSpace  ·  ${selectedWidget?.let { widgetTypeLabel(it.type) } ?: "Clock"}",
                        style = TextStyle(color = ColorProvider(Color.White), fontSize = 13.sp)
                    )
                }
            }
        }
    }
}

class MiniSpaceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MiniSpaceGlanceWidget()
}

suspend fun refreshMiniSpaceWidgets(context: android.content.Context) {
    val manager = GlanceAppWidgetManager(context)
    val widget = MiniSpaceGlanceWidget()
    manager.getGlanceIds(MiniSpaceGlanceWidget::class.java).forEach { widget.update(context, it) }
}

private fun widgetTypeLabel(type: String): String = when (type) {
    "youtube" -> "YouTube"
    "video" -> "Local video"
    "music" -> "Music"
    "gallery" -> "Gallery"
    "browser" -> "Browser"
    "clock" -> "Clock"
    "notes" -> "Notes"
    "shortcut" -> "App shortcut"
    else -> "Dashboard"
}
