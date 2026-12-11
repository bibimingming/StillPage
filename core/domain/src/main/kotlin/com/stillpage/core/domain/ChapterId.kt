package com.stillpage.core.domain

import java.util.UUID

/**
 * 章节的稳定身份。
 *
 * 约束来源：docs/PRODUCT_ARCHITECTURE.md 第 6.3 节
 * - 每个项目、卷、章节必须有稳定且唯一的 ID。
 * - 章节 ID 不得由章节标题或文件名生成。
 *
 * 因此本类型只提供两种获得方式：
 * 1. [generate]：生成全新的随机 ID；
 * 2. [fromPersisted]：从项目文件中保存的值还原。
 *
 * 故意不提供任何基于标题或文件名的构造方式，避免调用方把可变信息当作身份。
 * 本类型暂不负责序列化格式，项目文件字段在数据模型冻结后再实现。
 */
@JvmInline
value class ChapterId private constructor(val value: String) {

    companion object {
        private val UUID_PATTERN =
            Regex("^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$")

        /** 生成一个新的、与本机无关的随机 ID。 */
        fun generate(): ChapterId = ChapterId(UUID.randomUUID().toString())

        /**
         * 从已持久化的值还原 ID。
         *
         * @throws IllegalArgumentException 当值不是合法的 ID 格式时抛出，
         * 避免把标题、文件名或空值误当作章节身份。
         */
        fun fromPersisted(raw: String): ChapterId {
            require(UUID_PATTERN.matches(raw)) { "非法的章节 ID：$raw" }
            return ChapterId(raw)
        }
    }
}
