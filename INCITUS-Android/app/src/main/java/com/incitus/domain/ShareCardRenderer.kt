package com.incitus.domain

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

/**
 * 分享卡片数据(F10)。
 *
 * [styleSeed] 在每次训练完成时生成一次,UI 用它派生配色 / 纹理 / 徽标,
 * 因此"每张卡片都不一样",但同一次分享不会因为重组而变来变去。
 */
data class ShareData(
    val date: String,
    val startTime: String,
    val durationSec: Int,
    val completedAll: Boolean,
    val motivation: String,
    val exerciseCount: Int = 17,
    val blockCount: Int = 4,
    val restCount: Int = 15,
    val styleSeed: Int = 0
) {
    val durationFormatted: String
        get() = WorkoutTiming.formatDuration(durationSec)

    /** 2026-10-22 -> 2026.10.22 */
    val dateDisplay: String
        get() = date.replace('-', '.')

    /** "2026.10.22 · 22:41 开始" */
    val dateTimeLine: String
        get() = "$dateDisplay · $startTime 开始"
}

object ShareMotivation {
    private val lines = listOf(
        "完成比完美更重要",
        "汗水的形状,就是坚持的形状",
        "一次训练,一次重启",
        "今天的训练,已经写进记录里",
        "专注的每一秒都算数"
    )

    fun pick(seed: Int = -1): String =
        if (seed < 0) lines.random() else lines[seed % lines.size]
}

/**
 * 分享卡片离屏渲染与分享工具(§9.5)。
 *
 * 渲染端由 `ShareCardScreen` 用 `GraphicsLayer` 抓取 Composable 像素,
 * 本对象负责落盘 + FileProvider + ACTION_SEND。
 */
object ShareCardRenderer {

    private const val SUB_DIR = "shared"
    private const val MAX_CACHED_FILES = 5

    private val cacheWriteMutex = Mutex()

    /**
     * 把圆角卡片位图压到不透明黑色底板上。
     *
     * 卡片本身用 `RoundedCornerShape` 裁剪后抓帧,所以位图四角是透明像素。PNG 会
     * 如实保留这份透明,但聊天软件与部分相册查看器会把透明像素填成白色,卡片看
     * 起来就像贴在一张白纸上。透明像素无法在所有查看器里表现一致,因此导出时显式
     * 铺黑,让圆角外部的颜色与查看器无关。
     *
     * `HARDWARE` 配置的位图只能画到硬件加速画布上,故先降级为 `ARGB_8888` 副本。
     */
    fun flattenOntoOpaqueBlack(source: Bitmap): Bitmap {
        val drawable = if (source.config == Bitmap.Config.HARDWARE) {
            source.copy(Bitmap.Config.ARGB_8888, false) ?: source
        } else {
            source
        }
        return Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888).also { out ->
            Canvas(out).apply {
                drawColor(android.graphics.Color.BLACK)
                drawBitmap(drawable, 0f, 0f, null)
            }
        }
    }

    /** 时间戳用于可读名称;缓存文件额外使用 createTempFile 保证并发唯一性。 */
    private fun timestamp(): String =
        java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS", java.util.Locale.US)
            .format(java.util.Date())

    /** 编码成功后返回 content:// Uri;写入与缓存淘汰串行,失败文件立即删除。 */
    suspend fun saveToCache(context: Context, bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        cacheWriteMutex.withLock {
            val dir = File(context.cacheDir, SUB_DIR)
            check(dir.isDirectory || dir.mkdirs()) { "Unable to create share cache directory" }
            val file = File.createTempFile("incitus_${timestamp()}_", ".png", dir)
            try {
                check(writeShareImage(
                    write = {
                        file.outputStream().use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                    },
                    discard = { file.delete() }
                )) { "Failed to encode share card PNG" }
                val uri = FileProvider.getUriForFile(
                    context, "${context.packageName}.fileprovider", file
                )
                pruneOldCacheFiles(dir, file)
                uri
            } catch (failure: Throwable) {
                file.delete()
                throw failure
            }
        }
    }

    private fun pruneOldCacheFiles(dir: File, newest: File) {
        val existing = dir.listFiles { f ->
            f != newest && f.isFile && f.name.startsWith("incitus_") && f.name.endsWith(".png")
        }?.sortedByDescending { it.lastModified() } ?: return
        existing.drop(MAX_CACHED_FILES - 1).forEach { it.delete() }
    }

    /**
     * 保存到系统相册(用户在分享页选择"存到本地"时调用)。
     *
     * Android 10+ 走 MediaStore,无需任何权限;Android 9 及以下写公共 Pictures 目录,
     * 调用方需先取得 WRITE_EXTERNAL_STORAGE。
     *
     * @return 是否保存成功
     */
    suspend fun saveToGallery(context: Context, bitmap: Bitmap): Boolean = withContext(Dispatchers.IO) {
        val fileName = "incitus_${timestamp()}_${java.util.UUID.randomUUID()}.png"

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
                    put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                    put(
                        MediaStore.Images.Media.RELATIVE_PATH,
                        "${Environment.DIRECTORY_PICTURES}/INCITUS"
                    )
                    put(MediaStore.Images.Media.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                    ?: return@withContext false
                writeShareImage(
                    write = {
                        resolver.openOutputStream(uri)?.use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        } ?: false
                    },
                    publish = {
                        values.clear()
                        values.put(MediaStore.Images.Media.IS_PENDING, 0)
                        resolver.update(uri, values, null, null) > 0
                    },
                    discard = { resolver.delete(uri, null, null) }
                )
            } else {
                @Suppress("DEPRECATION")
                val pictures = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_PICTURES
                )
                val dir = File(pictures, "INCITUS")
                if (!dir.isDirectory && !dir.mkdirs()) return@withContext false
                val file = File.createTempFile("incitus_${timestamp()}_", ".png", dir)
                val ok = writeShareImage(
                    write = {
                        file.outputStream().use { out ->
                            bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                        }
                    },
                    discard = { file.delete() }
                )
                if (!ok) return@withContext false
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    arrayOf("image/png"),
                    null
                )
                true
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (_: Exception) {
            false
        }
    }

    /**
     * Android 7+ 兼容的图片分享 Intent。
     *
     * 注意:仅靠 `EXTRA_STREAM` + `FLAG_GRANT_READ_URI_PERMISSION` 在部分机型上
     * 无法把读权限传递给选择器(系统会抛 Permission Denial),因此显式写入
     * `ClipData`,让 Uri 授权随 Intent 一起传播。
     */
    fun buildShareIntent(context: Context, uri: Uri): Intent {
        val resolver = context.contentResolver
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            clipData = ClipData.newUri(resolver, "incitus_card", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        return Intent.createChooser(send, "分享训练记录").apply {
            clipData = ClipData.newUri(resolver, "incitus_card", uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }
}
