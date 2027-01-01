package com.cyq.awa.hfspro.data

/** 本地考试列表条目。 */
data class ExamItem(
    val examId: Long,
    val name: String?,
    val time: Long,
    val isNetwork: Boolean,
)

/** 考试页里使用的学科信息（与 PaperOverview 字段一致）。 */
data class PaperItem(
    val paperId: String?,
    val pid: String?,
    val subject: String?,
    val score: Double,
    val manfen: Double,
    val weakAdvantageStatus: Int,
) {
    constructor(p: PaperOverview) : this(
        paperId = p.paperId,
        pid = p.pid,
        subject = p.subject,
        score = p.score,
        manfen = p.manfen,
        weakAdvantageStatus = p.weakAdvantageStatus,
    )
}

/** 答题卡上的一个标注。type：0 客观题选项框，1 主观题区域框，2 文本，3 错误题正确答案。 */
data class MarkInfo(
    val x: Float,
    val y: Float,
    val w: Float,
    val h: Float,
    val right: Int = 0,
    val option: String? = null,
    val type: Int = 0,
    val content: String? = null,
)
