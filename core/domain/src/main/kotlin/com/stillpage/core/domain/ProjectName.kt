package com.stillpage.core.domain

/**
 * 作品名称校验（SP-0304）。
 *
 * 名称会用于创建项目目录名，因此拒绝路径分隔符与特殊占位名；
 * 返回 null 表示合法，否则返回可直接展示给用户的原因。
 */
object ProjectName {

    const val MAX_LENGTH = 64

    fun validate(raw: String): String? {
        val name = raw.trim()
        return when {
            name.isEmpty() -> "作品名称不能为空"
            name.length > MAX_LENGTH -> "作品名称不能超过 $MAX_LENGTH 个字符"
            name.contains('/') || name.contains('\\') -> "作品名称不能包含斜杠"
            name == "." || name == ".." -> "作品名称非法"
            else -> null
        }
    }
}
