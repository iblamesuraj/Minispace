package com.minispace.app

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.Button
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.LocalSize
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.ExperimentalGlanceApi
import androidx.glance.appwidget.action.actionStartActivity as actionStartActivityWithIntent
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import kotlin.math.max
import kotlin.math.min

internal object WidgetInstanceConfig {
    const val LEGACY_PREFERENCES = "widget_instances"

    fun key(appWidgetId: Int) = "item_$appWidgetId"
}

@OptIn(ExperimentalGlanceApi::class)
class MiniSpaceGlanceWidget : GlanceAppWidget() {
    override val sizeMode: SizeMode = SizeMode.Exact

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val appWidgetId = GlanceAppWidgetManager(context).getAppWidgetId(id)
        val configDao = MiniSpaceDatabase.get(context).homeWidgetConfigDao()
        val databaseConfig = configDao.getForAppWidget(appWidgetId)
        val legacyPreferences = context.getSharedPreferences(
            WidgetInstanceConfig.LEGACY_PREFERENCES,
            Context.MODE_PRIVATE
        )
        val hasLegacyConfig = legacyPreferences.contains(WidgetInstanceConfig.key(appWidgetId))
        val selectedId = databaseConfig?.dashboardWidgetId
            ?: if (hasLegacyConfig) {
                val legacyId = legacyPreferences.getLong(WidgetInstanceConfig.key(appWidgetId), -1L)
                if (legacyId >= 0L) {
                    configDao.save(HomeWidgetConfig(appWidgetId, legacyId))
                }
                legacyId
            } else {
                -1L
            }
        val hasSelection = databaseConfig != null || hasLegacyConfig
        val selectedWidget =
            if (selectedId > 0) MiniSpaceDatabase.get(context).widgetDao().getById(selectedId) else null
        val isDigitalClock = hasSelection && selectedId == 0L
        val savedCardMissing = hasSelection && selectedId > 0 && selectedWidget == null
        val thumbnail = if (selectedWidget?.type == WidgetTypes.LOCAL_VIDEO && selectedWidget.data.isNotBlank()) {
            readVideoThumbnail(context, selectedWidget.data)
        } else {
            null
        }

        provideContent {
            val now = LocalDateTime.now()
            val size = LocalSize.current
            val selectedData = selectedWidget?.data.orEmpty()
            val title = when {
                savedCardMissing -> "Widget needs setup"
                selectedWidget?.type == "clock" -> now.format(DateTimeFormatter.ofPattern("HH:mm"))
                isDigitalClock -> now.format(DateTimeFormatter.ofPattern("HH:mm"))
                else -> selectedWidget?.title ?: "MiniSpace"
            }
            val subtitle = when {
                savedCardMissing -> "Saved card not found. Reconfigure this home-screen widget."
                selectedWidget?.type == "clock" || isDigitalClock ->
                    now.format(DateTimeFormatter.ofPattern("EEEE, d MMMM"))
                selectedWidget?.type == "notes" ->
                    selectedData.ifBlank { "Tap to write a note" }.take(90)
                selectedWidget?.type == "gallery" ->
                    "${selectedData.split("|").count(String::isNotBlank)} selected photos"
                selectedWidget?.type == WidgetTypes.LOCAL_VIDEO && selectedData.isBlank() ->
                    "Select a local video in MiniSpace"
                selectedWidget?.type == WidgetTypes.LOCAL_VIDEO && thumbnail == null ->
                    "Video unavailable · choose another file"
                selectedWidget?.type == WidgetTypes.LOCAL_VIDEO ->
                    "Your local video"
                selectedWidget?.type == "youtube" -> "Tap to open this YouTube video"
                selectedWidget?.type == "music" ->
                    "${selectedData.split("|").count(String::isNotBlank)} selected tracks"
                selectedWidget?.type == "browser" -> "Tap to search or browse"
                selectedWidget?.type == "shortcut" -> "Tap to open this app"
                selectedWidget == null && !isDigitalClock -> "Choose a saved MiniSpace card"
                else -> "MiniSpace home widget"
            }

            Column(
                modifier = GlanceModifier.fillMaxSize()
                    .background(ColorProvider(Color(0xFF10132B)))
                    .clickable(actionStartActivity<MainActivity>())
                    .padding(12.dp),
                verticalAlignment = Alignment.Vertical.CenterVertically,
                horizontalAlignment = Alignment.Horizontal.Start
            ) {
                Text(
                    text = title,
                    style = TextStyle(color = ColorProvider(Color.White), fontSize = 20.sp),
                    maxLines = 1
                )
                Spacer(GlanceModifier.height(3.dp))
                Text(
                    text = subtitle,
                    style = TextStyle(color = ColorProvider(Color(0xFFB7C7FF)), fontSize = 12.sp),
                    maxLines = 2
                )
                if (selectedWidget?.type == WidgetTypes.LOCAL_VIDEO) {
                    if (thumbnail != null) {
                        val imageHeight = videoImageHeight(size.width.value, size.height.value, thumbnail, selectedWidget.videoAspectMode)
                        val image = cropForWidget(thumbnail, size.width.value / max(1f, imageHeight), selectedWidget.videoAspectMode)
                        Image(
                            provider = ImageProvider(image),
                            contentDescription = "Video thumbnail",
                            contentScale = if (selectedWidget.videoAspectMode == "fit" ||
                                selectedWidget.videoAspectMode == "original"
                            ) ContentScale.Fit else ContentScale.FillBounds,
                            modifier = GlanceModifier.fillMaxWidth().height(imageHeight.dp)
                                .padding(top = 5.dp)
                        )
                    }
                    if (selectedData.isNotBlank()) {
                        val playIntent = Intent(context, MainActivity::class.java)
                            .putExtra(MainActivity.EXTRA_WIDGET_VIDEO_URI, selectedData)
                        Button(
                            text = "▶  Play video",
                            onClick = actionStartActivityWithIntent(playIntent),
                            modifier = GlanceModifier.padding(top = 4.dp)
                        )
                    }
                } else if (selectedWidget?.type == "gallery" && selectedData.isNotBlank()) {
                    val imageUri = selectedData.substringBefore("|")
                    val photo = readImageThumbnail(context, imageUri)
                    if (photo != null) {
                        Image(
                            provider = ImageProvider(photo),
                            contentDescription = "Selected photo",
                            contentScale = ContentScale.Crop,
                            modifier = GlanceModifier.fillMaxWidth()
                                .height((size.height.value - 62f).coerceIn(36f, 220f).dp)
                                .padding(top = 5.dp)
                        )
                    }
                }
                if (selectedWidget?.type !in setOf(WidgetTypes.LOCAL_VIDEO, "gallery")) {
                    Row(modifier = GlanceModifier.padding(top = 8.dp)) {
                        Text("✦", style = TextStyle(color = ColorProvider(Color(0xFF51D6FF)), fontSize = 16.sp))
                        Text(
                            text = " MiniSpace  ·  ${
                                when {
                                    savedCardMissing -> "Card unavailable"
                                    isDigitalClock -> "Clock"
                                    selectedWidget != null -> widgetTypeLabel(selectedWidget.type)
                                    else -> "No selection"
                                }
                            }",
                            style = TextStyle(color = ColorProvider(Color.White), fontSize = 12.sp)
                        )
                    }
                }
            }
        }
    }
}

class MiniSpaceWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = MiniSpaceGlanceWidget()
}

suspend fun refreshMiniSpaceWidgets(context: Context) {
    val manager = GlanceAppWidgetManager(context)
    val widget = MiniSpaceGlanceWidget()
    manager.getGlanceIds(MiniSpaceGlanceWidget::class.java).forEach { widget.update(context, it) }
}

private fun readVideoThumbnail(context: Context, uri: String): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(context, Uri.parse(uri))
        retriever.getFrameAtTime(0)?.let { frame ->
            val largestDimension = max(frame.width, frame.height)
            if (largestDimension <= 720) frame else {
                val ratio = 720f / largestDimension
                Bitmap.createScaledBitmap(frame, (frame.width * ratio).toInt(), (frame.height * ratio).toInt(), true)
                    .also { if (it !== frame) frame.recycle() }
            }
        }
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

private fun readImageThumbnail(context: Context, uri: String): Bitmap? {
    return try {
        context.contentResolver.openInputStream(Uri.parse(uri))?.use { input ->
            val source = BitmapFactory.decodeStream(input) ?: return@use null
            val largestDimension = max(source.width, source.height)
            if (largestDimension <= 720) source else {
                val ratio = 720f / largestDimension
                Bitmap.createScaledBitmap(source, (source.width * ratio).toInt(), (source.height * ratio).toInt(), true)
                    .also { if (it !== source) source.recycle() }
            }
        }
    } catch (_: java.io.IOException) {
        null
    } catch (_: SecurityException) {
        null
    } catch (_: IllegalArgumentException) {
        null
    }
}

private fun videoImageHeight(widgetWidth: Float, widgetHeight: Float, bitmap: Bitmap, mode: String): Float {
    val maxHeight = (widgetHeight - 60f).coerceIn(36f, 220f)
    if (mode != "original") return maxHeight
    val sourceRatio = bitmap.width.toFloat() / bitmap.height
    return min(maxHeight, widgetWidth / sourceRatio).coerceAtLeast(32f)
}

private fun cropForWidget(bitmap: Bitmap, targetRatio: Float, mode: String): Bitmap {
    if (mode == "fit" || mode == "original") return bitmap
    val sourceRatio = bitmap.width.toFloat() / bitmap.height
    val cropWidth: Int
    val cropHeight: Int
    val left: Int
    val top: Int
    if (sourceRatio > targetRatio) {
        cropHeight = bitmap.height
        cropWidth = (cropHeight * targetRatio).toInt().coerceIn(1, bitmap.width)
        left = if (mode == "fill") 0 else (bitmap.width - cropWidth) / 2
        top = 0
    } else {
        cropWidth = bitmap.width
        cropHeight = (cropWidth / targetRatio).toInt().coerceIn(1, bitmap.height)
        left = 0
        val cropFromTop = mode == "fill"
        top = if (cropFromTop) 0 else (bitmap.height - cropHeight) / 2
    }
    return Bitmap.createBitmap(bitmap, left, top, cropWidth, cropHeight)
}

private fun widgetTypeLabel(type: String): String = when (type) {
    "youtube" -> "YouTube"
    WidgetTypes.LOCAL_VIDEO -> "Local video"
    "music" -> "Music"
    "gallery" -> "Gallery"
    "browser" -> "Browser"
    "clock" -> "Clock"
    "notes" -> "Notes"
    "shortcut" -> "App shortcut"
    else -> "Dashboard"
}
