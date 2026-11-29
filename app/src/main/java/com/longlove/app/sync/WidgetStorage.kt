package com.longlove.app.sync

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.util.Base64
import androidx.exifinterface.media.ExifInterface
import com.longlove.app.model.Moment
import com.longlove.app.model.WidgetSnapshot
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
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

            val saved = saveSourceToScaledFile(context, moment.imageUrl, targetFile)
            if (!saved) return@withContext false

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

    fun copyUriToDemoFile(context: Context, sourceUri: Uri, momentId: String): Uri? {
        return runCatching {
            val dir = File(context.filesDir, "demo_moments").apply { mkdirs() }
            val dest = File(dir, "$momentId.jpg")
            val bytes = context.contentResolver.openInputStream(sourceUri)?.use { it.readBytes() }
                ?: return null
            if (!saveBytesAsScaledJpeg(bytes, dest)) return null
            Uri.fromFile(dest)
        }.getOrNull()
    }

    fun clear(context: Context) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE).edit().clear().apply()
        File(context.filesDir, WIDGET_IMAGE_FILENAME).delete()
    }

    private fun saveSourceToScaledFile(context: Context, imageUrl: String, targetFile: File): Boolean {
        if (imageUrl.isBlank()) return false
        return runCatching {
            val bytes = if (imageUrl.startsWith("data:image/") && imageUrl.contains("base64,")) {
                Base64.decode(imageUrl.substringAfter("base64,"), Base64.DEFAULT)
            } else if (imageUrl.startsWith("http://") || imageUrl.startsWith("https://")) {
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
                val data = connection.inputStream.use { it.readBytes() }
                connection.disconnect()
                data
            } else {
                val uri = Uri.parse(imageUrl)
                context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: File(imageUrl).takeIf { it.exists() }?.readBytes()
                    ?: return false
            }

            saveBytesAsScaledJpeg(bytes, targetFile)
        }.getOrDefault(false)
    }

    private fun saveBytesAsScaledJpeg(bytes: ByteArray, targetFile: File): Boolean {
        val orientation = runCatching {
            ExifInterface(ByteArrayInputStream(bytes)).getAttributeInt(
                ExifInterface.TAG_ORIENTATION,
                ExifInterface.ORIENTATION_NORMAL
            )
        }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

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

        val oriented = applyExifOrientation(decoded, orientation)
        if (oriented !== decoded) decoded.recycle()

        val scaled = scaleDownIfNeeded(oriented, MAX_WIDGET_DIMENSION)
        if (scaled !== oriented) oriented.recycle()

        val tempFile = File(targetFile.parentFile, "${targetFile.name}.tmp")
        FileOutputStream(tempFile).use { out ->
            scaled.compress(Bitmap.CompressFormat.JPEG, 86, out)
        }
        scaled.recycle()

        if (targetFile.exists()) targetFile.delete()
        return tempFile.renameTo(targetFile)
    }

    private fun applyExifOrientation(bitmap: Bitmap, orientation: Int): Bitmap {
        val matrix = Matrix()
        when (orientation) {
            ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
            ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
            ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
            ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.postScale(-1f, 1f)
            ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.postScale(1f, -1f)
            else -> return bitmap
        }
        return Bitmap.createBitmap(bitmap, 0, 0, bitmap.width, bitmap.height, matrix, true)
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
