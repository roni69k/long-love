package com.longlove.app.widget

import android.content.Context
import android.graphics.Bitmap
import android.text.format.DateUtils
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.action.ActionParameters
import androidx.glance.action.actionStartActivity
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.ContentScale
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.longlove.app.MainActivity
import com.longlove.app.R
import com.longlove.app.model.WidgetSnapshot
import com.longlove.app.sync.WidgetStorage
import com.longlove.app.sync.WidgetSyncWorker
import com.longlove.app.sync.WidgetUpdater
import kotlinx.coroutines.withTimeoutOrNull

class LongLoveWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val snapshot = WidgetStorage.loadSnapshot(context)
        val bitmap = WidgetStorage.loadWidgetBitmap(context)

        provideContent {
            LongLoveWidgetContent(
                snapshot = snapshot,
                bitmap = bitmap
            )
        }
    }
}

@Composable
private fun LongLoveWidgetContent(
    snapshot: WidgetSnapshot,
    bitmap: Bitmap?
) {
    Box(
        modifier = GlanceModifier
            .fillMaxSize()
            .cornerRadius(24.dp)
            .background(Color(0xDD12101C))
            .clickable(actionStartActivity<MainActivity>()),
        contentAlignment = Alignment.Center
    ) {
        if (snapshot.hasPhoto && bitmap != null) {
            Image(
                provider = ImageProvider(bitmap),
                contentDescription = "Latest moment from ${snapshot.senderName}",
                contentScale = ContentScale.Crop,
                modifier = GlanceModifier.fillMaxSize()
            )

            // Top-right translucent neon refresh button
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(10.dp),
                contentAlignment = Alignment.TopEnd
            ) {
                Box(
                    modifier = GlanceModifier
                        .size(30.dp)
                        .cornerRadius(15.dp)
                        .background(Color(0x9912101C))
                        .clickable(actionRunCallback<RefreshWidgetAction>()),
                    contentAlignment = Alignment.Center
                ) {
                    Image(
                        provider = ImageProvider(R.drawable.ic_widget_refresh),
                        contentDescription = "Refresh photo",
                        modifier = GlanceModifier.size(16.dp)
                    )
                }
            }

            // Bottom translucent glass overlay pill
            Box(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(10.dp),
                contentAlignment = Alignment.BottomStart
            ) {
                Column(
                    modifier = GlanceModifier
                        .fillMaxWidth()
                        .cornerRadius(16.dp)
                        .background(Color(0xB312101C))
                        .padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Row(
                        modifier = GlanceModifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = snapshot.senderName.ifBlank { "LongLove" },
                            style = TextStyle(
                                color = ColorProvider(Color(0xFFFFC299)),
                                fontSize = 13.sp,
                                fontWeight = FontWeight.Bold
                            ),
                            maxLines = 1
                        )
                        Spacer(modifier = GlanceModifier.width(6.dp))
                        Text(
                            text = formatRelativeTime(snapshot.createdAtMillis),
                            style = TextStyle(
                                color = ColorProvider(Color(0xCCFFFFFF)),
                                fontSize = 11.sp
                            ),
                            maxLines = 1
                        )
                    }

                    if (snapshot.caption.isNotBlank()) {
                        Spacer(modifier = GlanceModifier.height(2.dp))
                        Text(
                            text = snapshot.caption,
                            style = TextStyle(
                                color = ColorProvider(Color.White),
                                fontSize = 12.sp
                            ),
                            maxLines = 2
                        )
                    }
                }
            }
        } else {
            Column(
                modifier = GlanceModifier
                    .fillMaxSize()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "LongLove",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFFF5C77)),
                        fontSize = 17.sp,
                        fontWeight = FontWeight.Bold
                    )
                )
                Spacer(modifier = GlanceModifier.height(6.dp))
                Text(
                    text = "Tap to snap a photo or pair with your partner",
                    style = TextStyle(
                        color = ColorProvider(Color(0xCCFFFFFF)),
                        fontSize = 12.sp
                    ),
                    maxLines = 2
                )
            }
        }
    }
}

private fun formatRelativeTime(timestampMillis: Long): String {
    if (timestampMillis <= 0L) return ""
    val now = System.currentTimeMillis()
    val diff = (now - timestampMillis).coerceAtLeast(0L)
    if (diff < DateUtils.MINUTE_IN_MILLIS) return "now"
    return DateUtils.getRelativeTimeSpanString(
        timestampMillis,
        now,
        DateUtils.MINUTE_IN_MILLIS,
        DateUtils.FORMAT_ABBREV_RELATIVE
    ).toString()
}

class RefreshWidgetAction : ActionCallback {
    override suspend fun onAction(
        context: Context,
        glanceId: GlanceId,
        parameters: ActionParameters
    ) {
        // Keep a durable update queued in case the launcher stops this
        // short-lived widget callback while the direct refresh is running.
        WidgetSyncWorker.enqueueOneTime(context, expedited = true)
        runCatching {
            withTimeoutOrNull(6_000L) {
                WidgetUpdater.refreshFromRemote(context)
            }
        }
    }
}
