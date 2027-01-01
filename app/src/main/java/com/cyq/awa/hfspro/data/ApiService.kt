package com.cyq.awa.hfspro.data

import retrofit2.Response
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query

/**
 * 网络接口路径、方法与查询参数和原 Java 项目完全一致。
 */
interface ApiService {
    @POST("v2/users/sessions")
    suspend fun login(@Body request: LoginRequest): Response<ApiResponse<LoginData>>

    @GET("v3/exam/list?start=0&limit=10")
    suspend fun getExamList(): Response<ApiResponse<ExamListData>>

    @GET("v4/exam/overview")
    suspend fun getExamOverview(@Query("examId") examId: Long): Response<ApiResponse<ExamOverviewData>>

    @GET("v2/students/last-exam-overview")
    suspend fun getLastExam(): Response<ApiResponse<LastExamData>>

    @GET("v2/wrong-items/overview")
    suspend fun getMoreExamList(): Response<ApiResponse<List<MoreExamList>>>

    @GET("v3/exam/{examId}/papers/{paperid}/answer-picture")
    suspend fun getAnswerPicture(
        @Path("examId") examId: Long,
        @Path("paperid") paperId: String,
        @Query("pid") pid: String,
    ): Response<ApiResponse<AnswerPictureData>>

    @GET("repos/{owner}/{repo}/releases/latest")
    suspend fun checkLatestRelease(
        @Path("owner") owner: String,
        @Path("repo") repo: String,
    ): Response<GitHubRelease>
}
