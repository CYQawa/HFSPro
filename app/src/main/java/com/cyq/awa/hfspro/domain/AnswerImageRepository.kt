package com.cyq.awa.hfspro.domain

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.LruCache
import com.cyq.awa.hfspro.data.MarkInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * 图片加载与相册保存。下载超时与原项目一致（连接/读取各 15 秒），
 * 保存位置为相册 `Pictures/HFSPro/HFSPro_{timestamp}.jpg`，JPEG 质量 95。
 *
 * 内存使用 LruCache，原图字节写入应用缓存目录，避免同一图片在列表滚动、
 * 原卷/答题卡切换或重新进入页面时重复请求网络。
 */
object AnswerImageRepository {
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var diskDirectory: File? = null
    private val urlLocks = ConcurrentHashMap<String, Any>()

    private val cache = object : LruCache<String, Bitmap>(memoryBudget()) {
        override fun sizeOf(key: String, value: Bitmap): Int = value.byteCount
    }

    private fun memoryBudget(): Int {
        val maxMemory = Runtime.getRuntime().maxMemory()
        return (maxMemory / 3L)
            .coerceAtMost(128L * 1024L * 1024L)
            .coerceAtLeast(16L * 1024L * 1024L)
            .toInt()
    }

    private fun rawKey(url: String) = "$url#raw"
    private fun markedKey(url: String, marks: List<MarkInfo>) = "$url#marks:${marks.hashCode()}"

    /** 初始化磁盘缓存目录，应在 Application.onCreate 中调用。 */
    fun init(cacheDirectory: File) {
        diskDirectory = File(cacheDirectory, "answer_images").apply { mkdirs() }
    }

    /**
     * 仅查询内存缓存，不触发网络或磁盘读取。
     * 界面可用它作为初始状态，缓存的图片在重新组合时直接显示，不再闪加载中。
     */
    fun cachedBitmap(url: String, marks: List<MarkInfo> = emptyList()): Bitmap? {
        val key = if (marks.isEmpty()) rawKey(url) else markedKey(url, marks)
        return cache.get(key)
    }

    /** 读取网络图片；marks 非空时绘制标注后返回。阻塞调用，仅在 IO 线程使用。 */
    suspend fun loadBitmap(url: String, marks: List<MarkInfo> = emptyList()): Bitmap = withContext(Dispatchers.IO) {
        val key = if (marks.isEmpty()) rawKey(url) else markedKey(url, marks)
        cache.get(key)?.let { return@withContext it }

        // 注意：ConcurrentHashMap.computeIfAbsent 是 API 24 的默认方法，minSdk 23 设备会抛
        // NoSuchMethodError，这里改用所有版本都支持的加锁查询。
        val lock = synchronized(urlLocks) {
            urlLocks[url] ?: Any().also { urlLocks[url] = it }
        }
        synchronized(lock) {
            cache.get(key)?.let { return@withContext it }
            if (marks.isEmpty()) {
                val raw = decodeRawBitmap(url)
                cache.put(key, raw)
                raw
            } else {
                val raw = decodeRawBitmap(url)
                val marked = AnswerImageRenderer.drawMarks(raw, marks)
                // 标注图与原图各占一份内存，标记图只缓存最终结果，原图仍可由磁盘缓存快速重建
                cache.put(key, marked)
                marked
            }
        }
    }

    private fun decodeRawBitmap(url: String): Bitmap {
        cache.get(rawKey(url))?.let { return it }
        val bytes = readRawBytes(url)
        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        if (bitmap == null) {
            diskFile(url)?.delete()
            throw IOException("图片解析失败")
        }
        return bitmap
    }

    private fun readRawBytes(url: String): ByteArray {
        val file = diskFile(url)
        if (file != null && file.exists()) {
            val cached = runCatching { file.readBytes() }.getOrNull()
            if (cached != null && cached.isNotEmpty()) return cached
            file.delete()
        }
        val bytes = fetchBytes(url)
        if (file != null) {
            try {
                file.parentFile?.mkdirs()
                val temp = File(file.parentFile, file.name + ".tmp")
                temp.writeBytes(bytes)
                if (!temp.renameTo(file)) {
                    if (file.exists()) file.delete()
                    if (!temp.renameTo(file)) temp.delete()
                }
            } catch (_: Exception) {
                // 磁盘缓存写入失败不影响本次加载
            }
        }
        return bytes
    }

    private fun diskFile(url: String): File? {
        val dir = diskDirectory ?: return null
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it) }
        return File(dir, digest)
    }

    private fun fetchBytes(url: String): ByteArray {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("服务器响应错误: ${response.code}")
            val body = response.body ?: throw IOException("服务器响应错误: 空响应")
            return body.bytes()
        }
    }

    /** 下载原图并保存到相册。 */
    suspend fun downloadOriginalToGallery(context: Context, url: String) = withContext(Dispatchers.IO) {
        val request = Request.Builder().url(url).build()
        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) throw IOException("服务器响应错误: ${response.code}")
            val body = response.body ?: throw IOException("服务器响应错误: 空响应")
            val values = buildMediaValues(context)
            val uri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
                ?: throw IOException("无法创建媒体文件条目")
            try {
                val output = context.contentResolver.openOutputStream(uri)
                    ?: throw IOException("无法打开媒体文件输出流")
                output.use { out ->
                    body.byteStream().use { input -> input.copyTo(out) }
                }
            } catch (e: Exception) {
                context.contentResolver.delete(uri, null, null)
                throw e
            }
        }
    }

    /** 下载并绘制标注，保存到相册。 */
    suspend fun downloadMarkedToGallery(context: Context, url: String, marks: List<MarkInfo>) = withContext(Dispatchers.IO) {
        val bitmap = loadBitmap(url, marks)
        saveBitmapToGallery(context, bitmap)
    }

    private fun buildMediaValues(context: Context): ContentValues {
        val fileName = "HFSPro_${System.currentTimeMillis()}.jpg"
        return ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, fileName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, Environment.DIRECTORY_PICTURES + "/HFSPro")
            } else {
                val dir = File(
                    Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES),
                    "HFSPro",
                )
                if (!dir.exists()) dir.mkdirs()
                put(MediaStore.Images.Media.DATA, File(dir, fileName).absolutePath)
            }
        }
    }

    private fun saveBitmapToGallery(context: Context, bitmap: Bitmap) {
        val values = buildMediaValues(context)
        val actualUri = context.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
            ?: throw IOException("无法创建媒体文件条目")
        try {
            val out = context.contentResolver.openOutputStream(actualUri)
                ?: throw IOException("无法打开媒体文件输出流")
            out.use { stream ->
                if (!bitmap.compress(Bitmap.CompressFormat.JPEG, 95, stream)) {
                    throw IOException("图片压缩失败")
                }
            }
        } catch (e: Exception) {
            context.contentResolver.delete(actualUri, null, null)
            throw e
        }
    }
}
