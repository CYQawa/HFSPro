package com.cyq.awa.hfspro.data

import okhttp3.Interceptor
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.X509TrustManager

/**
 * Retrofit/OkHttp 客户端。请求地址、请求头、强校验行为均与原项目保持一致：
 * GitHub API 与登录接口不带 token，其余接口在本地存在 token 时附加 `hfs-token`。
 */
object ApiClient {
    private const val BASE_URL = "https://hfs-be.yunxiao.com/"
    private const val GITHUB_API_URL = "https://api.github.com/"

    // 与原项目一致：调试标志为 true 时忽略系统证书校验
    private const val DEBUG_MODE = true

    private val tokenInterceptor = Interceptor { chain ->
        val original = chain.request()
        val host = original.url.host
        val path = original.url.encodedPath

        val builder = original.newBuilder()
            .header("Content-Type", "application/json")
            .header("Accept", "application/json")

        if (host != "api.github.com" && path != "/v2/users/sessions") {
            val token = DatabaseManager.getToken()
            if (!token.isNullOrEmpty()) builder.header("hfs-token", token)
        }
        chain.proceed(builder.build())
    }

    private fun trustAllManager(): X509TrustManager = object : X509TrustManager {
        override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
        override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
    }

    private fun unsafeClient(): OkHttpClient {
        return try {
            val trustManager = trustAllManager()
            val sslContext = SSLContext.getInstance("SSL")
            sslContext.init(null, arrayOf<javax.net.ssl.TrustManager>(trustManager), SecureRandom())
            OkHttpClient.Builder()
                .sslSocketFactory(sslContext.socketFactory, trustManager)
                .hostnameVerifier { _, _ -> true }
                .addInterceptor(tokenInterceptor)
                .build()
        } catch (e: Exception) {
            throw RuntimeException(e)
        }
    }

    private fun safeClient(): OkHttpClient =
        OkHttpClient.Builder()
            .connectTimeout(30, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(30, TimeUnit.SECONDS)
            .addInterceptor(tokenInterceptor)
            .build()

    private val retrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(if (DEBUG_MODE) unsafeClient() else safeClient())
            .addConverterFactory(GsonConverterFactory.create(LenientGson.get()))
            .build()
    }

    private val githubRetrofit: Retrofit by lazy {
        Retrofit.Builder()
            .baseUrl(GITHUB_API_URL)
            .client(safeClient())
            .addConverterFactory(GsonConverterFactory.create(LenientGson.get()))
            .build()
    }

    val authService: ApiService by lazy { retrofit.create(ApiService::class.java) }
    val gitHubService: ApiService by lazy { githubRetrofit.create(ApiService::class.java) }
}
