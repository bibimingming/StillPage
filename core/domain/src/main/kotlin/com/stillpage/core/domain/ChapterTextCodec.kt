package com.stillpage.core.domain

import java.nio.ByteBuffer
import java.nio.charset.CharacterCodingException
import java.nio.charset.CodingErrorAction

/**
 * 章节正文编码策略（SP-0404）。
 *
 * 写入：UTF-8 无 BOM。
 * 读取：去除 UTF-8 BOM；严格解码，遇到非法 UTF-8 字节返回编码错误，
 * 不静默替换为乱码（GBK 等编码的转换属于导入功能）。
 */
object ChapterTextCodec {

    private val UTF8_BOM = byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte())

    fun encode(text: String): ByteArray = text.toByteArray(Charsets.UTF_8)

    fun decode(bytes: ByteArray): ChapterTextResult {
        val content = if (startsWithBom(bytes)) bytes.copyOfRange(UTF8_BOM.size, bytes.size) else bytes
        return try {
            val decoder = Charsets.UTF_8.newDecoder()
                .onMalformedInput(CodingErrorAction.REPORT)
                .onUnmappableCharacter(CodingErrorAction.REPORT)
            val text = decoder.decode(ByteBuffer.wrap(content)).toString()
            ChapterTextResult.Success(text)
        } catch (error: CharacterCodingException) {
            ChapterTextResult.Failure(
                ChapterTextError.EncodingError(
                    "正文不是有效的 UTF-8，可能是 GBK 等编码；请使用导入功能转换",
                ),
            )
        }
    }

    private fun startsWithBom(bytes: ByteArray): Boolean =
        bytes.size >= UTF8_BOM.size &&
            bytes[0] == UTF8_BOM[0] &&
            bytes[1] == UTF8_BOM[1] &&
            bytes[2] == UTF8_BOM[2]
}
