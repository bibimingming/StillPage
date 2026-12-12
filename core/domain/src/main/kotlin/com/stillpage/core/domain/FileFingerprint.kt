package com.stillpage.core.domain

import java.security.MessageDigest

/**
 * 文件内容指纹（SP-0607）。
 *
 * 用 SHA-256 内容哈希判断正文是否在应用外被修改；不依赖文件修改时间
 * （ProjectFileAccess 未暴露 mtime）。
 */
data class FileFingerprint(val contentHash: String) {
    companion object {
        fun of(content: String): FileFingerprint = FileFingerprint(sha256(content))

        private fun sha256(content: String): String {
            val digest = MessageDigest.getInstance("SHA-256")
            val bytes = digest.digest(content.toByteArray(Charsets.UTF_8))
            return bytes.joinToString("") { byte -> "%02x".format(byte) }
        }
    }
}
