package com.stillpage.core.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put

/** 解码结果：已知字段 + 未识别的未来字段。 */
data class DecodedProjectMetadata(
    val metadata: ProjectMetadata,
    /** 读取时无法识别的字段，写回时必须原样保留，避免丢失未来数据。 */
    val unknownFields: Map<String, JsonElement>,
)

/**
 * 项目元数据 JSON 编解码（SP-0105 技术验证）。
 *
 * 未知字段策略：读取时把未识别字段单独取出，写回时合并回去；
 * 这样旧版本应用读取新版本项目时不会静默丢弃数据（产品规范 11.3 第 9 条）。
 */
object ProjectMetadataCodec {

    private val knownKeys = setOf("format_version", "projectId", "title", "chapters")

    private val json = Json {
        ignoreUnknownKeys = false
        encodeDefaults = true
        prettyPrint = true
    }

    fun encode(
        metadata: ProjectMetadata,
        unknownFields: Map<String, JsonElement> = emptyMap(),
    ): String {
        val knownJson = json.encodeToJsonElement(ProjectMetadata.serializer(), metadata).jsonObject
        val merged = buildJsonObject {
            for ((key, value) in knownJson) {
                put(key, value)
            }
            for ((key, value) in unknownFields) {
                if (key !in knownJson) {
                    put(key, value)
                }
            }
        }
        // 使用 Json 的 prettyPrint 输出，而不是 JsonObject.toString()（后者是紧凑格式）。
        return json.encodeToString(JsonElement.serializer(), merged)
    }

    fun decode(text: String): DecodedProjectMetadata {
        val root = json.parseToJsonElement(text).jsonObject
        val knownObject = JsonObject(root.filterKeys { it in knownKeys })
        val metadata = json.decodeFromJsonElement(ProjectMetadata.serializer(), knownObject)
        val unknown = root.filterKeys { it !in knownKeys }
        return DecodedProjectMetadata(metadata = metadata, unknownFields = unknown)
    }
}
