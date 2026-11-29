package com.longlove.app.sync

import android.app.Application
import android.graphics.Bitmap
import android.util.Base64
import com.longlove.app.model.Moment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.ServerSocket
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import kotlin.concurrent.thread

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = Application::class)
class WidgetStorageTest {
    private val context get() = RuntimeEnvironment.getApplication()

    @Before fun setUp() { WidgetStorage.clear(context) }
    @After fun tearDown() { WidgetStorage.clear(context) }

    private fun imageBytes(): ByteArray {
        val bitmap = Bitmap.createBitmap(16, 12, Bitmap.Config.ARGB_8888)
        return ByteArrayOutputStream().use {
            bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)
            bitmap.recycle()
            it.toByteArray()
        }
    }

    private fun moment(id: String = "one", createdAt: Long = 100L) = Moment(
        id = id, senderName = "Partner", caption = "Hello",
        imageUrl = "data:image/png;base64," + Base64.encodeToString(imageBytes(), Base64.NO_WRAP),
        createdAt = createdAt
    )

    @Test fun cachesPhotoAndSkipsUnchangedMoment() = runBlocking {
        val moment = moment()
        assertTrue(WidgetStorage.cacheMomentForWidget(context, moment))
        val snapshot = WidgetStorage.loadSnapshot(context)
        assertTrue(snapshot.hasPhoto)
        assertEquals("Partner", snapshot.senderName)
        assertNotNull(WidgetStorage.loadWidgetBitmap(context))
        assertFalse(WidgetStorage.cacheMomentForWidget(context, moment))
    }

    @Test fun failedPhotoReportsFailureAndKeepsPreviousPhoto() = runBlocking {
        WidgetStorage.cacheMomentForWidget(context, moment())
        val before = WidgetStorage.loadSnapshot(context)
        val bytes = File(before.localImagePath).readBytes()
        try {
            WidgetStorage.cacheMomentForWidget(
                context,
                Moment(id = "broken", imageUrl = "", createdAt = 200L)
            )
            fail("An unreadable photo must not be reported as a successful sync")
        } catch (_: IOException) { }
        assertEquals(before, WidgetStorage.loadSnapshot(context))
        assertArrayEquals(bytes, File(before.localImagePath).readBytes())
    }

    @Test fun clearRemovesPhotoAndMetadata() = runBlocking {
        WidgetStorage.cacheMomentForWidget(context, moment())
        val file = File(WidgetStorage.loadSnapshot(context).localImagePath)
        WidgetStorage.clear(context)
        assertFalse(file.exists())
        assertFalse(WidgetStorage.loadSnapshot(context).hasPhoto)
        assertNull(WidgetStorage.loadWidgetBitmap(context))
    }

    @Test fun delayedOlderMomentCannotReplaceNewerWidgetPhoto() = runBlocking {
        assertTrue(WidgetStorage.cacheMomentForWidget(context, moment("new", createdAt = 200L)))
        assertFalse(WidgetStorage.cacheMomentForWidget(context, moment("old", createdAt = 100L)))
        assertEquals("new", WidgetStorage.loadSnapshot(context).momentId)
    }

    @Test fun explicitHistoryPinCanSelectAnOlderMoment() = runBlocking {
        WidgetStorage.cacheMomentForWidget(context, moment("new", createdAt = 200L))
        assertTrue(
            WidgetStorage.cacheMomentForWidget(
                context,
                moment("old", createdAt = 100L),
                allowOlder = true
            )
        )
        assertEquals("old", WidgetStorage.loadSnapshot(context).momentId)
    }

    @Test fun signOutDuringDownloadCannotRestorePreviousAccountsPhoto() = runBlocking {
        val bytes = imageBytes()
        val started = CountDownLatch(1)
        val finish = CountDownLatch(1)
        ServerSocket(0).use { server ->
            server.soTimeout = 10000
            val responder = thread(isDaemon = true) {
                server.accept().use { socket ->
                    val input = socket.getInputStream().bufferedReader()
                    while (!input.readLine().isNullOrEmpty()) { }
                    started.countDown()
                    finish.await(10, TimeUnit.SECONDS)
                    socket.getOutputStream().apply {
                        write("HTTP/1.1 200 OK\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        write(bytes)
                        flush()
                    }
                }
            }
            val download = async(Dispatchers.IO) {
                WidgetStorage.cacheMomentForWidget(context, Moment(
                    id = "old-account", imageUrl = "http://127.0.0.1:${server.localPort}/photo"
                ))
            }
            try {
                assertTrue("Image request never started", started.await(10, TimeUnit.SECONDS))
                WidgetStorage.clear(context)
            } finally {
                finish.countDown()
            }
            assertFalse(download.await())
            assertFalse(WidgetStorage.loadSnapshot(context).hasPhoto)
            responder.join(1000)
        }
    }
}
