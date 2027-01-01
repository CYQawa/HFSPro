package com.cyq.awa.hfspro.data

/** 最近考试排名的一次本地快照。 */
data class RankSnapshot(
    val examId: Long = 0L,
    val examName: String? = null,
    val examTime: Long = 0L,
    val score: Double = 0.0,
    val manfen: Double = 0.0,
    val classRank: Int = 0,
    val classStuNum: Int = 0,
    val gradeRank: Int = 0,
    val gradeStuNum: Int = 0,
    val classDefeatRatio: Double = 0.0,
    val gradeDefeatRatio: Double = 0.0,
    val scoreRaise: Double = 0.0,
    val rankRaise: Int = 0,
    val simpleLost: Double = 0.0,
    val middleLost: Double = 0.0,
    val hardLost: Double = 0.0,
    val worstSubject: String? = null,
    val papers: List<PaperOverview> = emptyList(),
    val savedAt: Long = 0L,
)
