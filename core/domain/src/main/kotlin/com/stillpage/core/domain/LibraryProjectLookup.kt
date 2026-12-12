package com.stillpage.core.domain

/**
 * 按稳定项目 ID 查找作品（SP-0305）。
 *
 * 查找不依赖目录名：项目文件夹改名或被移动到库内其他位置后，
 * 只要 project.json 中的 project_id 不变，仍可找到。
 */
object LibraryProjectLookup {

    fun find(projects: List<LibraryProject>, projectId: ProjectId): LibraryProject? =
        projects.firstOrNull { it.projectId == projectId }
}
