package com.incitus.domain

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.provider.MediaStore
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class ShareCardStorageTest {
    private val context: Context = InstrumentationRegistry.getInstrumentation().targetContext
    private val directory get() = File(context.cacheDir, "shared")
    private lateinit var bitmap: Bitmap
    private var existingFiles = emptySet<String>()
    private var existingImages = emptySet<Long>()

    @Before fun setUp() {
        bitmap = Bitmap.createBitmap(24, 24, Bitmap.Config.ARGB_8888)
        existingFiles = directory.listFiles()?.map { it.name }?.toSet().orEmpty()
        existingImages = ownGalleryImages()
    }

    @After fun tearDown() {
        if (!bitmap.isRecycled) bitmap.recycle()
        directory.listFiles()?.filter { it.name !in existingFiles }?.forEach { it.delete() }
        (ownGalleryImages() - existingImages).forEach { id ->
            context.contentResolver.delete(
                Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id.toString()), null, null
            )
        }
    }

    @Test fun parallel_cache_writes_are_unique_and_keep_at_most_five_valid_images() = runTest {
        val uris = List(12) { async { ShareCardRenderer.saveToCache(context, bitmap) } }.awaitAll()
        assertEquals(12, uris.toSet().size)
        val files = directory.listFiles()?.filter { it.name.startsWith("incitus_") && it.extension == "png" }.orEmpty()
        assertEquals(5, files.size)
        files.forEach { file ->
            val image = BitmapFactory.decodeFile(file.absolutePath)
            assertEquals(24, image.width)
            assertEquals(24, image.height)
            image.recycle()
        }
    }

    @Test fun cache_uri_is_readable_through_the_configured_file_provider() = runTest {
        val uri = ShareCardRenderer.saveToCache(context, bitmap)
        assertEquals("content", uri.scheme)
        context.contentResolver.openInputStream(uri).use { stream ->
            val image = BitmapFactory.decodeStream(stream)
            assertEquals(24, image.width)
            image.recycle()
        }
    }

    @Test fun failed_cache_encoding_leaves_no_partial_file_and_preserves_existing_images() = runTest {
        val before = directory.listFiles()?.map { it.name }?.toSet().orEmpty()
        bitmap.recycle()
        assertTrue(runCatching { ShareCardRenderer.saveToCache(context, bitmap) }.isFailure)
        assertEquals(before, directory.listFiles()?.map { it.name }?.toSet().orEmpty())
    }

    @Test fun flattened_card_replaces_transparent_corners_with_opaque_black() {
        // 全透明底图模拟圆角裁剪后的四角:导出前 alpha=0,查看器会把它填成白色。
        assertEquals("fixture must start fully transparent", 0, bitmap.getPixel(0, 0) ushr 24)
        val flattened = ShareCardRenderer.flattenOntoOpaqueBlack(bitmap)
        for (corner in listOf(0 to 0, 23 to 0, 0 to 23, 23 to 23)) {
            val pixel = flattened.getPixel(corner.first, corner.second)
            assertEquals("corner $corner must be fully opaque", 0xFF, pixel ushr 24)
            assertEquals("corner $corner must be black", 0x000000, pixel and 0xFFFFFF)
        }
        flattened.recycle()
    }

    @Test fun gallery_image_is_published_and_readable() = runTest {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        assertTrue(ShareCardRenderer.saveToGallery(context, bitmap))
        val added = ownGalleryImages() - existingImages
        assertEquals(1, added.size)
        val uri = Uri.withAppendedPath(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, added.single().toString())
        context.contentResolver.query(uri, arrayOf(MediaStore.Images.Media.IS_PENDING), null, null, null).use { cursor ->
            assertTrue(cursor!!.moveToFirst())
            assertEquals(0, cursor.getInt(0))
        }
        context.contentResolver.openInputStream(uri).use { stream ->
            val image = BitmapFactory.decodeStream(stream)
            assertEquals(24, image.width)
            image.recycle()
        }
    }

    @Test fun failed_gallery_encoding_removes_the_pending_row() = runTest {
        assumeTrue(Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
        bitmap.recycle()
        assertFalse(ShareCardRenderer.saveToGallery(context, bitmap))
        assertEquals(existingImages, ownGalleryImages())
    }

    private fun ownGalleryImages(): Set<Long> {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) return emptySet()
        return buildSet {
            context.contentResolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                arrayOf(MediaStore.Images.Media._ID),
                "${MediaStore.Images.Media.RELATIVE_PATH} = ?",
                arrayOf("Pictures/INCITUS/"), null
            ).use { cursor ->
                while (cursor != null && cursor.moveToNext()) add(cursor.getLong(0))
            }
        }
    }
}
