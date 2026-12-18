package com.stillpage.core.domain

/**
 * 回车自动缩进（编辑器输入行为）。
 *
 * 只在用户输入"单个换行符"时触发：若新文本相对旧文本仅在某处插入了一个 `\n`，
 * 返回应插入缩进的位置（换行符之后）；其它变化（粘贴、删除、替换、输入法多字提交）返回 null。
 */
object AutoIndent {

    /** 新段缩进：两个全角空格。 */
    const val INDENT = "\u3000\u3000"

    /**
     * 新章（正文为空）打开时的初始缩进：开启自动缩进且内容为空时返回 [INDENT]，否则 null。
     */
    fun initialIndentText(text: String, enabled: Boolean): String? =
        if (enabled && text.isEmpty()) INDENT else null

    fun indentInsertPosition(previous: String, current: String): Int? {
        if (current.length != previous.length + 1) return null
        var prefix = 0
        while (prefix < previous.length && previous[prefix] == current[prefix]) prefix++
        if (prefix >= current.length || current[prefix] != '\n') return null
        // 确认剩余部分完全一致（即仅插入这一个字符）。
        if (current.length - prefix - 1 != previous.length - prefix) return null
        if (current.substring(prefix + 1) != previous.substring(prefix)) return null
        return prefix + 1
    }
}
