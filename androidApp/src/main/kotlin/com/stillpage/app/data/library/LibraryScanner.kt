package com.stillpage.app.data.library

import com.stillpage.core.domain.FileAccessError
import com.stillpage.core.domain.FileAccessResult
import com.stillpage.core.domain.LibraryProject
import com.stillpage.core.domain.LibraryProjectParser
import com.stillpage.core.domain.ProjectFileAccess
import com.stillpage.app.data.file.describeFileAccessError

/** 扫描结果：成功解析的项目 + 被跳过的问题目录。 */
data class LibraryScanResult(
    val projects: List<LibraryProject>,
    val problems: List<String>,
)

/**
 * 扫描小说库根目录，读取各项目目录下的 `project.json`（SP-0303，SP-0403 改为接口访问）。
 *
 * 只读：不创建、不修改、不删除任何文件。
 * 单个项目损坏时跳过并记录问题，不影响其他项目展示。
 */
class LibraryScanner(private val access: ProjectFileAccess) {

    fun scan(): LibraryScanResult {
        val projects = mutableListOf<LibraryProject>()
        val problems = mutableListOf<String>()

        val rootEntries = when (val result = access.list("")) {
            is FileAccessResult.Success -> result.value
            is FileAccessResult.Failure -> {
                return LibraryScanResult(
                    projects = emptyList(),
                    problems = listOf("读取库根失败：${describeFileAccessError(result.error)}"),
                )
            }
        }

        for (entry in rootEntries.filter { it.isDirectory }) {
            val folder = entry.path.substringAfterLast('/')
            val projectJsonPath = "${entry.path}/project.json"
            val json = when (val result = access.readText(projectJsonPath)) {
                is FileAccessResult.Success -> result.value
                is FileAccessResult.Failure -> {
                    // 没有 project.json 的目录不是项目，安静跳过。
                    if (result.error is FileAccessError.NotFound) continue
                    problems += "$folder：${describeFileAccessError(result.error)}"
                    continue
                }
            }
            try {
                projects += LibraryProjectParser.parse(folder, json)
            } catch (error: Exception) {
                problems += "$folder：${error.message ?: "无法解析 project.json"}"
            }
        }

        return LibraryScanResult(
            projects = projects.sortedBy { it.title },
            problems = problems,
        )
    }
}
