package com.longlove.app.sync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import com.longlove.app.model.Moment
import com.longlove.app.model.WidgetSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import kotlin.math.max

object WidgetStorage {

    private const val PREFS_NAME = "longlove_widget_prefs"
    private const val KEY_MOMENT_ID = "moment_id"
    private const val KEY_SENDER_NAME = "sender_name"
    private const val KEY_CAPTION = "caption"
    private const val KEY_CREATED_AT = "created_at"
    private const val KEY_IMAGE_URL = "image_url"
    private const val KEY_LOCAL_PATH = "local_path"

    private const val WIDGET_IMAGE_FILENAME = "widget_latest.jpg"
    private const val MAX_WIDGET_DIMENSION = 800

    fun loadSnapshot(context: Context): WidgetSnapshot {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val localPath = prefs.getString(KEY_LOCAL_PATH, "").orEmpty()
        val validPath = if (localPath.isNotBlank() && File(localPath).exists()) localPath else ""
        return WidgetSnapshot(
            momentId = prefs.getString(KEY_MOMENT_ID, "").orEmpty(),
            senderName = prefs.getString(KEY_SENDER_NAME, "").orEmpty(),
            caption = prefs.getString(KEY_CAPTION, "").orEmpty(),
            createdAtMillis = prefs.getLong(KEY_CREATED_AT, 0L),
            localImagePath = validPath
        )
    }

    fun loadWidgetBitmap(context: Context): Bitmap? {
        val snapshot = loadSnapshot(context)
        if (!snapshot.hasPhoto) return null
        return runCatching {
            BitmapFactory.decodeFile(snapshot.localImagePath)
        }.getOrNull()
    }

    suspend fun cacheMomentForWidget(context: Context, moment: Moment): Boolean =
        withContext(Dispatchers.IO) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val currentId = prefs.getString(KEY_MOMENT_ID, "")
            val currentUrl = prefs.getString(KEY_IMAGE_URL, "")
            val targetFile = File(context.filesDir, WIDGET_IMAGE_FILENAME)

            if (currentId == moment.id && currentUrl == moment.imageUrl && targetFile.exists()) {
                return@withContext false
            }

            val downloaded = downloadAndSaveScaledImage(moment.imageUrl, targetFile)
            if (!downloaded) return@withContext false

            prefs.edit()
                .putString(KEY_MOMENT_ID, moment.id)
                .putString(KEY_SENDER_NAME, moment.senderName)
                .putString(KEY_CAPTION, moment.caption)
                .putLong(KEY_CREATED_AT, moment.createdAt)
                .putString(KEY_IMAGE_URL, moment.imageUrl)
                .putString(KEY_LOCAL_PATH, targetFile.absolutePath)
                .apply()

            true
        }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        File(context.filesDir, WIDGET_IMAGE_FILENAME).delete()
    }

    private fun downloadAndSaveScaledImage(imageUrl: String, targetFile: File): Boolean {
        if (imageUrl.isBlank()) return false
        return runCatching {
            val connection = (URL(imageUrl).openConnection() as HttpURLConnection).apply {
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
            }
            connection.connect()
            if (connection.responseCode !in 200..299) {
                connection.disconnect()
                return false
            }
            val bytes = connection.inputStream.use { it.readBytes() }
            connection.disconnect()

            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val maxSide = max(bounds.outWidth, bounds.outHeight)
            var sampleSize = 1
            while (maxSide / sampleSize > MAX_WIDGET_DIMENSION * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val decoded = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts)
                ?: return false

            val scaled = scaleDownIfNeeded(decoded, MAX_WIDGET_DIMENSION)
            if (scaled !== decoded) decoded.recycle()

            val tempFile = File(targetFile.parentFile, "${WIDGET_IMAGE_FILENAME}.tmp")
            FileOutputStream(tempFile).use { out ->
                scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
            }
            scaled.recycle()

            if (targetFile.exists()) targetFile.delete()
            tempFile.renameTo(targetFile)
        }.getOrDefault(false)
    }

    private fun scaleDownIfNeeded(bitmap: Bitmap, maxDimension: Int): Bitmap {
        val maxSide = max(bitmap.width, bitmap.height)
        if (maxSide <= maxDimension) return bitmap
        val ratio = maxDimension.toFloat() / maxSide.toFloat()
        val width = (bitmap.width * ratio).toInt().coerceAtLeast(1)
        val height = (bitmap.height * ratio).toInt().coerceAtLeast(1)
        return Bitmap.createScaledBitmap(bitmap, width, height, true)
    }
}

