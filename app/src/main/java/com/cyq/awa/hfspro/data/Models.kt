package com.cyq.awa.hfspro.data

import com.google.gson.annotations.SerializedName
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 服务端统一响应包装：code == 0 表示业务成功。 */
data class ApiResponse<T>(
    @SerializedName("code") val code: Int = 0,
    @SerializedName("msg") val msg: String? = null,
    @SerializedName("data") val data: T? = null,
) {
    val isSuccess: Boolean get() = code == 0
}

data class LoginRequest(
    @SerializedName("loginName") val loginName: String,
    @SerializedName("password") val password: String,
    @SerializedName("roleType") val roleType: Int,
    @SerializedName("loginType") val loginType: Int = 1,
    @SerializedName("rememberMe") val rememberMe: Int = 1,
)

data class LoginData(
    @SerializedName("token") val token: String? = null,
)

data class ExamListData(
    @SerializedName("list") val list: List<ExamListItem>? = null,
)

data class ExamListItem(
    @SerializedName("examId") val examId: Long = 0L,
    @SerializedName("name") val name: String? = null,
    @SerializedName("time") val time: Long = 0L,
)

data class Compare(
    @SerializedName("curGradeRank") val curGradeRank: Int? = null,
)

data class ExamOverviewData(
    @SerializedName("name") val name: String? = null,
    @SerializedName("score") val score: Double = 0.0,
    @SerializedName("time") val time: String? = null,
    @SerializedName("manfen") val manfen: Double = 0.0,
    @SerializedName("papers") val papers: List<PaperOverview>? = null,
    @SerializedName("compare") val compare: Compare? = null,
) {
    val curGradeRank: Int? get() = compare?.curGradeRank

    val timeInMillis: Long
        get() {
            val text = time?.trim().orEmpty()
            if (text.isEmpty()) return 0L
            return try {
                SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).parse(text)?.time ?: 0L
            } catch (_: Exception) {
                0L
            }
        }
}

data class PaperOverview(
    @SerializedName("paperId") val paperId: String? = null,
    @SerializedName("pid") val pid: String? = null,
    @SerializedName("subject") val subject: String? = null,
    @SerializedName("score") val score: Double = 0.0,
    @SerializedName("manfen") val manfen: Double = 0.0,
    @SerializedName("weakAdvantageStatus") val weakAdvantageStatus: Int = 0,
)

data class LastExamData(
    @SerializedName("examId") val examId: Long = 0L,
    @SerializedName("subjectNumber") val subjectNumber: Int = 0,
    @SerializedName("isManfen") val isManfen: Boolean = false,
    @SerializedName("classDefeatLevel") val classDefeatLevel: Int = 0,
    @SerializedName("gradeDefeatLevel") val gradeDefeatLevel: Int = 0,
    @SerializedName("extend") val extend: Extend? = null,
    @SerializedName("worstSubjectText") val worstSubjectText: String? = null,
    @SerializedName("simpleQuestionLostScores") val simpleQuestionLostScores: Double = 0.0,
    @SerializedName("middleQuestionLostScores") val middleQuestionLostScores: Double = 0.0,
    @SerializedName("hardQuestionLostScores") val hardQuestionLostScores: Double = 0.0,
    @SerializedName("scoreRaise") val scoreRaise: Double = 0.0,
    @SerializedName("rankRaise") val rankRaise: Int = 0,
) {
    data class Extend(
        @SerializedName("classRank") val classRank: Int = 0,
        @SerializedName("classStuNum") val classStuNum: Int = 0,
        @SerializedName("classDefeatRatio") val classDefeatRatio: Double = 0.0,
        @SerializedName("gradeRank") val gradeRank: Int = 0,
        @SerializedName("gradeStuNum") val gradeStuNum: Int = 0,
        @SerializedName("gradeDefeatRatio") val gradeDefeatRatio: Double = 0.0,
    )
}

data class MoreExamList(
    @SerializedName("examList") val examList: List<MoreExamItem>? = null,
)

data class MoreExamItem(
    @SerializedName("examName") val examName: String? = null,
    @SerializedName("examTime") val examTime: Long = 0L,
    @SerializedName("examId") val examId: String? = null,
) {
    /** 响应里的 examId 是字符串，可能包含非数字内容。 */
    fun examIdLong(): Long? = examId?.trim()?.toLongOrNull()
}

data class AnswerPictureData(
    @SerializedName("url") val url: List<String>? = null,
    @SerializedName("urlResize") val urlResize: List<String>? = null,
    @SerializedName("isExam2") val isExam2: Boolean = false,
    @SerializedName("questions") val questions: List<QuestionItem>? = null,
    @SerializedName("paperPic") val paperPic: List<String>? = null,
    @SerializedName("paperPicResize") val paperPicResize: List<String>? = null,
    @SerializedName("score") val score: Double = 0.0,
)

data class QuestionItem(
    @SerializedName("id") val id: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("manfen") val manfen: Double = 0.0,
    @SerializedName("score") val score: Double = 0.0,
    @SerializedName("type") val type: Int = 0,
    @SerializedName("myAnswer") val myAnswer: String? = null,
    @SerializedName("answerOption") val answerOption: List<AnswerOptionItem>? = null,
    @SerializedName("answer") val answer: String? = null,
    @SerializedName("trasRatio") val trasRatio: Double = 0.0,
    @SerializedName("scoreS") val scoreS: String? = null,
    @SerializedName("remark2") val remark2: List<Any>? = null,
    @SerializedName("url") val url: List<String>? = null,
)

data class AnswerOptionItem(
    @SerializedName("option") val option: String? = null,
    @SerializedName("index") val index: Int = 0,
    @SerializedName("x") val x: String? = null,
    @SerializedName("y") val y: String? = null,
    @SerializedName("w") val w: String? = null,
    @SerializedName("h") val h: String? = null,
    @SerializedName("right") val right: Int = 0,
)

data class GitHubRelease(
    @SerializedName("html_url") val htmlUrl: String? = null,
    @SerializedName("tag_name") val tagName: String? = null,
    @SerializedName("name") val name: String? = null,
    @SerializedName("body") val body: String? = null,
    @SerializedName("prerelease") val prerelease: Boolean = false,
    @SerializedName("assets") val assets: List<Asset>? = null,
) {
    data class Asset(
        @SerializedName("name") val name: String? = null,
        @SerializedName("browser_download_url") val downloadUrl: String? = null,
    )
}
