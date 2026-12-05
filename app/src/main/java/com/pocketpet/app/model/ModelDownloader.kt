package com.pocketpet.app.model

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * 从 HuggingFace（含国内镜像）下载 GGUF 模型。
 *
 * - 多源自动回退：镜像连不上自动换官方源
 * - 断点续传：换源后仍从已下载位置继续
 * - SHA256 校验：可选，防止文件损坏
 * - 下载完成后 app 永久离线运行
 */
class ModelDownloader(private val context: Context) {

    data class Progress(
        val downloaded: Long,
        val total: Long,
        val percent: Int,
        val stage: String,
    )

    /**
     * 多源下载：逐个尝试 url，某个失败自动换下一个。
     *
     * @param urls 候选下载地址（按优先级排列，第一个通常是最快的国内镜像）
     * @param fileName 本地文件名
     * @param expectedSha256 可选校验值
     */
    fun download(
        urls: List<String>,
        fileName: String,
        expectedSha256: String? = null,
    ): Flow<Progress> = flow {
        val dir = File(context.filesDir, "models").also { if (!it.exists()) it.mkdirs() }
        val file = File(dir, fileName)

        // 本地已有且校验通过 → 直接用
        if (file.exists()) {
            emit(Progress(file.length(), file.length(), 100, "校验本地模型..."))
            if (expectedSha256 == null || sha256(file).equals(expectedSha256, ignoreCase = true)) {
                emit(Progress(file.length(), file.length(), 100, "模型已就绪"))
                return@flow
            }
            file.delete()
        }

        val partial = File(dir, "$fileName.part")
        var lastError = "未知错误"

        for ((index, url) in urls.withIndex()) {
            val label = sourceLabel(url)
            emit(Progress(0, 0, 0, "尝试源 ${index + 1}/${urls.size}：$label"))

            try {
                val success = downloadFrom(url, partial, fileName, expectedSha256) { p ->
                    emit(p.copy(stage = "$label · ${p.stage}"))
                }
                if (success) {
                    partial.renameTo(file)
                    emit(Progress(file.length(), file.length(), 100, "模型已就绪"))
                    return@flow
                }
            } catch (e: Exception) {
                lastError = e.message ?: e.toString()
                emit(Progress(0, 0, 0, "$label 失败：${e.message}，切换备用源"))
            }
        }

        // 抛异常让 UI 的 catch 分支恢复「重试」按钮，而不是卡在失败态
        throw IllegalStateException("全部源失败：$lastError")
    }.flowOn(Dispatchers.IO)   // 网络与文件 IO 必须离开主线程，否则 NetworkOnMainThreadException

    /**
     * 从单个源下载到 .part 文件。返回是否成功。
     */
    private suspend fun downloadFrom(
        url: String,
        partial: File,
        fileName: String,
        expectedSha256: String?,
        onProgress: suspend (Progress) -> Unit,
    ): Boolean {
        // 先用 Range=0-0 快速探测：既能拿总大小，也能验证源可达
        val probe = URL(url).openConnection() as HttpURLConnection
        probe.instanceFollowRedirects = true
        probe.connectTimeout = 12000
        probe.readTimeout = 15000
        probe.setRequestProperty("Range", "bytes=0-1023")
        probe.connect()

        val code = probe.responseCode
        if (code !in 200..299) {
            probe.disconnect()
            throw Exception("HTTP $code")
        }

        // 解析总大小：Content-Range bytes 0-0/TOTAL 或 x-linked-size
        val total = parseTotal(probe)
        probe.disconnect()

        // 断点续传：从 .part 当前长度继续
        val existing = if (partial.exists()) partial.length() else 0L
        val canResume = existing > 0 && existing < total

        val conn = URL(url).openConnection() as HttpURLConnection
        conn.instanceFollowRedirects = true
        conn.connectTimeout = 15000
        conn.readTimeout = 30000
        if (canResume) conn.setRequestProperty("Range", "bytes=$existing-")
        conn.connect()

        val responseCode = conn.responseCode
        if (responseCode !in 200..299) {
            conn.disconnect()
            throw Exception("HTTP $responseCode")
        }

        val mode = if (canResume && responseCode == 206) "rws" else "rw"
        val raf = RandomAccessFile(partial, mode)
        if (mode == "rw") raf.setLength(0) else raf.seek(existing)

        var downloaded = existing
        var lastEmit = 0L
        try {
            conn.inputStream.use { input ->
                val buf = ByteArray(64 * 1024)
                while (true) {
                    val n = input.read(buf)
                    if (n == -1) break
                    raf.write(buf, 0, n)
                    downloaded += n
                    val now = System.currentTimeMillis()
                    if (now - lastEmit > 200 || downloaded >= total) {
                        val pct = if (total > 0) (downloaded * 100 / total).toInt() else 0
                        onProgress(Progress(downloaded, total, pct, "下载模型中..."))
                        lastEmit = now
                    }
                }
            }
        } finally {
            raf.close()
            conn.disconnect()
        }

        if (total > 0 && downloaded < total) {
            throw Exception("下载不完整 $downloaded/$total")
        }

        onProgress(Progress(downloaded, total, 100, "校验中..."))
        if (expectedSha256 != null && !sha256(partial).equals(expectedSha256, ignoreCase = true)) {
            // 校验失败必须删掉 .part，否则换源后从坏数据续传，永远校验不过
            partial.delete()
            throw Exception("SHA256 校验失败，已清除损坏文件")
        }
        return true
    }

    private fun parseTotal(conn: HttpURLConnection): Long {
        conn.getHeaderField("Content-Range")?.let { range ->
            range.substringAfterLast('/').toLongOrNull()?.let { return it }
        }
        conn.getHeaderField("x-linked-size")?.toLongOrNull()?.let { return it }
        conn.getHeaderField("Content-Length")?.toLongOrNull()?.let { return it }
        return 0L
    }

    /** 从 URL 判断源名称，用于 UI 显示 */
    private fun sourceLabel(url: String): String = when {
        url.contains("modelscope.cn") -> "ModelScope 国内"
        url.contains("hf-mirror") -> "HF 国内镜像"
        url.contains("huggingface.co") -> "HuggingFace 官方"
        url.contains("gitee.com") -> "Gitee 镜像"
        else -> URL(url).host
    }

    fun modelFile(fileName: String): File = File(File(context.filesDir, "models"), fileName)

    fun modelExists(fileName: String): Boolean = modelFile(fileName).exists()

    /** 独立校验本地模型：加载前确认文件没坏，避免用损坏的 GGUF 把 native 层搞崩 */
    fun verifyModel(fileName: String, expectedSha256: String): Boolean {
        val f = modelFile(fileName)
        if (!f.exists()) return false
        return sha256(f).equals(expectedSha256, ignoreCase = true)
    }

    private fun sha256(file: File): String {
        val md = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buf = ByteArray(64 * 1024)
            while (true) {
                val n = input.read(buf)
                if (n == -1) break
                md.update(buf, 0, n)
            }
        }
        return md.digest().joinToString("") { "%02x".format(it) }
    }
}
