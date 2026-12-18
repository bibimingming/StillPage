package com.stillpage.app.data.fonts

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.IOException

/** 已导入的正文自定义字体（存放在应用私有目录，不写回用户小说库）。 */
data class ImportedFont(
    val fileName: String,
    val displayName: String,
    val sizeBytes: Long,
)

/**
 * 导入字体管理。
 *
 * - 只读取用户选择的字体文件并复制到应用私有 `files/fonts/`（原文件不动）；
 * - 校验大小与字体魔数（TTF / OTF / TTC），非法文件拒绝；
 * - 文件名即显示名（去扩展名）；重名自动加序号；
 * - 失败时清理半成品，不留损坏文件。
 */
object ImportedFonts {

    private const val DIR_NAME = "fonts"
    private const val MAX_SIZE_BYTES = 30L * 1024 * 1024

    fun dir(context: Context): File =
        File(context.filesDir, DIR_NAME).apply { runCatching { mkdirs() } }

    fun list(context: Context): List<ImportedFont> = dir(context).listFiles()
        ?.filter { it.isFile && it.extension.lowercase() in setOf("ttf", "otf", "ttc") }
        ?.sortedBy { it.name.lowercase() }
        ?.map { ImportedFont(it.name, it.name.substringBeforeLast('.'), it.length()) }
        .orEmpty()

    /** 返回已导入字体文件；名称非法或文件不存在时返回 null。 */
    fun file(context: Context, fileName: String): File? {
        if (fileName.isBlank() || fileName.contains('/') || fileName.contains("..")) return null
        val f = File(dir(context), fileName)
        return if (f.isFile) f else null
    }

    /**
     * 导入字体：读取 URI 内容 → 校验 → 复制到私有目录。
     * 不改动用户选择的原文件；失败时清理半成品。
     */
    fun import(context: Context, uri: Uri, displayNameHint: String? = null): Result<ImportedFont> =
        runCatching {
            val dir = dir(context)
            val rawName = displayNameHint
                ?: uri.lastPathSegment?.substringAfterLast('/')
                ?: "font"
            val baseName = sanitizeBase(rawName.substringBeforeLast('.').ifBlank { "font" })
            val temp = File(dir, ".importing_${System.currentTimeMillis()}.tmp")
            try {
                var total = 0L
                val header = ByteArray(4)
                var headerRead = 0
                val input = context.contentResolver.openInputStream(uri)
                    ?: throw IOException("无法打开所选文件")
                input.use { stream ->
                    temp.outputStream().use { out ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            val read = stream.read(buffer)
                            if (read < 0) break
                            total += read
                            if (total > MAX_SIZE_BYTES) {
                                throw IOException("字体文件过大（上限 30MB）")
                            }
                            if (headerRead < 4) {
                                val take = minOf(4 - headerRead, read)
                                System.arraycopy(buffer, 0, header, headerRead, take)
                                headerRead += take
                            }
                            out.write(buffer, 0, read)
                        }
                        out.flush()
                    }
                }
                val ext = fontExtension(header)
                    ?: throw IOException("不是有效的字体文件（仅支持 TTF / OTF / TTC）")
                var candidate = "$baseName.$ext"
                var index = 2
                while (File(dir, candidate).exists()) {
                    candidate = "$baseName ($index).$ext"
                    index++
                }
                val target = File(dir, candidate)
                if (!temp.renameTo(target)) {
                    temp.copyTo(target, overwrite = false)
                    temp.delete()
                }
                ImportedFont(candidate, candidate.substringBeforeLast('.'), target.length())
            } finally {
                if (temp.exists()) temp.delete()
            }
        }

    fun delete(context: Context, fileName: String): Boolean {
        val f = file(context, fileName) ?: return false
        return runCatching { f.delete() }.getOrDefault(false)
    }

    /** 按文件头魔数识别字体类型：TrueType / OpenType / TrueType Collection。 */
    private fun fontExtension(header: ByteArray): String? {
        if (header.size < 4) return null
        fun b(index: Int) = header[index]
        return when {
            b(0) == 0x00.toByte() && b(1) == 0x01.toByte() &&
                b(2) == 0x00.toByte() && b(3) == 0x00.toByte() -> "ttf"
            b(0) == 't'.code.toByte() && b(1) == 'r'.code.toByte() &&
                b(2) == 'u'.code.toByte() && b(3) == 'e'.code.toByte() -> "ttf"
            b(0) == 'O'.code.toByte() && b(1) == 'T'.code.toByte() &&
                b(2) == 'T'.code.toByte() && b(3) == 'O'.code.toByte() -> "otf"
            b(0) == 't'.code.toByte() && b(1) == 't'.code.toByte() &&
                b(2) == 'c'.code.toByte() && b(3) == 'f'.code.toByte() -> "ttc"
            else -> null
        }
    }

    private fun sanitizeBase(name: String): String {
        val cleaned = name
            .replace(Regex("[\\\\/:*?\"<>|\\p{Cntrl}]"), "_")
            .trim()
            .trim('.')
            .take(48)
        return cleaned.ifBlank { "font" }
    }
}
