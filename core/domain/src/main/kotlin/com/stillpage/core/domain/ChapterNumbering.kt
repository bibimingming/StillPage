package com.stillpage.core.domain

/** 章节编号模式（SP-0704）。 */
enum class NumberingMode {
    /** 每个卷内从起始值重新编号。 */
    VolumeLocal,

    /** 全书连续编号。 */
    WholeBook,
}

/** 编号策略（SP-0704）。 */
data class ChapterNumberingPolicy(
    val mode: NumberingMode = NumberingMode.VolumeLocal,
    val start: Int = 1,
)

/**
 * 章节编号计算（SP-0704）。
 *
 * 编号是展示值：只由元数据计算，不写入正文、不改变 ID 或文件路径。
 */
object ChapterNumbering {

    /** 按阅读顺序返回 章节 ID → 编号。 */
    fun numbers(
        metadata: ProjectMetadata,
        policy: ChapterNumberingPolicy = ChapterNumberingPolicy(),
    ): Map<String, Int> {
        val result = mutableMapOf<String, Int>()
        val noVolume = metadata.chapters
            .filter { it.volumeId == null }
            .sortedBy { it.order }
        val volumes = metadata.volumes.sortedBy { it.order }
        var counter = policy.start

        when (policy.mode) {
            NumberingMode.WholeBook -> {
                // 按卷顺序连续编号：第一卷全部章节在前，无卷章节最后。
                volumes.forEach { volume ->
                    metadata.chapters
                        .filter { it.volumeId == volume.id }
                        .sortedBy { it.order }
                        .forEach { result[it.id] = counter++ }
                }
                noVolume.forEach { result[it.id] = counter++ }
            }

            NumberingMode.VolumeLocal -> {
                volumes.forEach { volume ->
                    counter = policy.start
                    metadata.chapters
                        .filter { it.volumeId == volume.id }
                        .sortedBy { it.order }
                        .forEach { result[it.id] = counter++ }
                }
                // 无卷章节作为独立分组，从起始值重新计数。
                counter = policy.start
                noVolume.forEach { result[it.id] = counter++ }
            }
        }
        return result
    }

    /** 展示文本，例如「第 3 章」。 */
    fun label(number: Int): String = "第 $number 章"
}
