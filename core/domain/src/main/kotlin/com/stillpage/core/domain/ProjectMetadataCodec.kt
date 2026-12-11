package com.stillpage.core.domain

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.decodeFromJsonElement
import kotlinx.serialization.json.encodeToJsonElement
import kotlinx.serialization.json.jsonObject

/** 解码结果：已知字段 + 完整原始 JSON 树（用于写回时保留未知字段）。 */
data class DecodedProjectMetadata(
    val metadata: ProjectMetadata,
    val originalTree: JsonObject,
)

/**
 * 项目元数据 JSON 编解码（格式规范 v1）。
 *
 * 未知字段策略（规范第 9 节）：
 * - 解码时保留完整原始 JSON 树；
 * - 编码时以原始树为基底，已知字段用新值覆盖；
 * - `volumes` / `chapters` 按 `id` 匹配原对象后合并，嵌套未知字段也保留；
 * - 新列表中没有的旧卷/章节不保留（避免已删除数据复活）。
 */
object ProjectMetadataCodec {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = true
    }

    fun decode(text: String): DecodedProjectMetadata {
        val root = json.parseToJsonElement(text).jsonObject
        val metadata = json.decodeFromJsonElement(ProjectMetadata.serializer(), root)
        return DecodedProjectMetadata(metadata = metadata, originalTree = root)
    }

    fun encode(metadata: ProjectMetadata, originalTree: JsonObject? = null): String {
        val known = json.encodeToJsonElement(ProjectMetadata.serializer(), metadata).jsonObject
        val merged = if (originalTree == null) known else mergeProject(originalTree, known)
        return json.encodeToString(JsonElement.serializer(), merged)
    }

    fun decodeLibrary(text: String): LibraryIndex =
        json.decodeFromJsonElement(LibraryIndex.serializer(), json.parseToJsonElement(text))

    fun encodeLibrary(index: LibraryIndex): String =
        json.encodeToString(LibraryIndex.serializer(), index)

    private fun mergeProject(original: JsonObject, updated: JsonObject): JsonObject {
        val result = original.toMutableMap()
        for ((key, value) in updated) {
            result[key] = when (key) {
                "volumes", "chapters" -> mergeIdList(original[key] as? JsonArray, value as? JsonArray)
                else -> value
            }
        }
        return JsonObject(result)
    }

    private fun mergeIdList(original: JsonArray?, updated: JsonArray?): JsonArray {
        if (updated == null) {
            return original ?: JsonArray(emptyList())
        }
        val originalById = (original ?: JsonArray(emptyList()))
            .mapNotNull { it as? JsonObject }
            .mapNotNull { element ->
                val id = (element["id"] as? JsonPrimitive)?.content
                if (id == null) null else id to element
            }
            .toMap()

        return JsonArray(
            updated.map { element ->
                val updatedObject = element as? JsonObject
                val previous = updatedObject?.let { obj ->
                    (obj["id"] as? JsonPrimitive)?.content?.let { originalById[it] }
                }
                if (updatedObject != null && previous != null) {
                    mergeObject(previous, updatedObject)
                } else {
                    element
                }
            },
        )
    }

    private fun mergeObject(original: JsonObject, updated: JsonObject): JsonObject {
        val result = original.toMutableMap()
        for ((key, value) in updated) {
            result[key] = value
        }
        return JsonObject(result)
    }
}
