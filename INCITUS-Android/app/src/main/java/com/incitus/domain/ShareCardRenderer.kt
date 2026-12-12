package com.incitus.domain

import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.MediaScannerConnection
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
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

    /**
     * 文件名时间戳精确到毫秒。
     *
     * 早期用 `yyyyMMdd_HHmmss`,同一秒内连续保存/分享会覆盖缓存文件或产生同名相册项;
     * 加上毫秒后,人工操作已不可能落在同一毫秒。
     */
    private fun timestamp(): String =
        java.text.SimpleDateFormat("yyyyMMdd_HHmmss_SSS", java.util.Locale.US)
            .format(java.util.Date())

    /** 保存到 cacheDir/shared/incitus_YYYYMMDD_HHmmss_SSS.png 并返回 content:// Uri。 */
    suspend fun saveToCache(context: Context, bitmap: Bitmap): Uri = withContext(Dispatchers.IO) {
        val dir = File(context.cacheDir, SUB_DIR).apply { if (!exists()) mkdirs() }
        pruneOldCacheFiles(dir)
        val file = File(dir, "incitus_${timestamp()}.png")
        file.outputStream().use { out ->
            check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)) {
                "Failed to encode share card PNG"
            }
        }
        FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )
    }

    private fun pruneOldCacheFiles(dir: File) {
        val existing = dir.listFiles { f -> f.isFile && f.name.endsWith(".png") }
            ?.sortedByDescending { it.lastModified() }
            ?: return
        // 为即将写入的新文件预留 1 个槽位，最多保留 MAX_CACHED_FILES 张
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
        val fileName = "incitus_${timestamp()}.png"

        runCatching {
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
                    ?: return@runCatching false
                val written = runCatching {
                    val out = resolver.openOutputStream(uri) ?: return@runCatching false
                    out.use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
                }.getOrDefault(false)

                if (!written) {
                    runCatching { resolver.delete(uri, null, null) }
                    return@runCatching false
                }

                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
                true
            } else {
                @Suppress("DEPRECATION")
                val pictures = Environment.getExternalStoragePublicDirectory(
                    Environment.DIRECTORY_PICTURES
                )
                val dir = File(pictures, "INCITUS")
                if (!dir.exists() && !dir.mkdirs()) return@runCatching false
                val file = File(dir, fileName)
                val ok = file.outputStream().use { out ->
                    bitmap.compress(Bitmap.CompressFormat.PNG, 100, out)
                }
                if (!ok) {
                    file.delete()
                    return@runCatching false
                }
                MediaScannerConnection.scanFile(
                    context,
                    arrayOf(file.absolutePath),
                    arrayOf("image/png"),
                    null
                )
                true
            }
        }.getOrDefault(false)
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
