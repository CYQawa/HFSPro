package com.cyq.awa.hfspro

import android.app.Application
import android.content.Intent
import android.os.Build
import android.os.Process
import com.cyq.awa.hfspro.data.DatabaseManager
import com.cyq.awa.hfspro.domain.AnswerImageRepository
import java.io.PrintWriter
import java.io.StringWriter
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class App : Application() {
    private var defaultHandler: Thread.UncaughtExceptionHandler? = null

    override fun onCreate() {
        super.onCreate()
        instance = this
        DatabaseManager.init(this)
        AnswerImageRepository.init(cacheDir)
        installCrashHandler()
    }

    private fun installCrashHandler() {
        defaultHandler = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            handleUncaughtException(thread, throwable)
        }
    }

    private fun handleUncaughtException(thread: Thread, throwable: Throwable) {
        try {
            val crashInfo = collectCrashInfo(throwable)
            val intent = Intent(this, CrashActivity::class.java).apply {
                putExtra("crash_info", crashInfo)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            }
            startActivity(intent)
            Thread {
                try {
                    Thread.sleep(2000)
                } catch (_: InterruptedException) {
                }
                Process.killProcess(Process.myPid())
                System.exit(1)
            }.start()
        } catch (_: Exception) {
            defaultHandler?.uncaughtException(thread, throwable)
        }
    }

    private fun collectCrashInfo(throwable: Throwable): String {
        val sb = StringBuilder()
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
        sb.append("=== 崩溃时间 ===\n").append(time).append("\n\n")

        sb.append("=== 应用信息 ===\n")
        try {
            val packageName = packageName
            sb.append("包名: ").append(packageName).append("\n")
            val packageInfo = packageManager.getPackageInfo(packageName, 0)
            val versionName = packageInfo.versionName
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                packageInfo.longVersionCode
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode.toLong()
            }
            sb.append("版本: ").append(versionName).append(" (").append(versionCode).append(")\n")
        } catch (e: Exception) {
            sb.append("获取应用信息失败: ").append(e.message).append("\n")
        }

        sb.append("\n=== 设备信息 ===\n")
        sb.append("设备型号: ").append(Build.MODEL).append("\n")
        sb.append("设备品牌: ").append(Build.BRAND).append("\n")
        sb.append("Android版本: ").append(Build.VERSION.RELEASE).append("\n")
        sb.append("SDK版本: ").append(Build.VERSION.SDK_INT).append("\n")
        sb.append("CPU架构: ").append(Build.SUPPORTED_ABIS.firstOrNull() ?: "unknown").append("\n")

        sb.append("\n=== 运行时信息 ===\n")
        val runtime = Runtime.getRuntime()
        sb.append("总内存: ").append(runtime.totalMemory() / 1024 / 1024).append("MB\n")
        sb.append("空闲内存: ").append(runtime.freeMemory() / 1024 / 1024).append("MB\n")
        sb.append("最大内存: ").append(runtime.maxMemory() / 1024 / 1024).append("MB\n")

        sb.append("\n=== 异常堆栈 ===\n")
        val sw = StringWriter()
        throwable.printStackTrace(PrintWriter(sw))
        sb.append(sw.toString())

        var rootCause = throwable
        while (rootCause.cause != null && rootCause.cause !== rootCause) {
            rootCause = rootCause.cause!!
        }
        if (rootCause !== throwable) {
            sb.append("\n=== 根本原因 ===\n")
            val rootSw = StringWriter()
            rootCause.printStackTrace(PrintWriter(rootSw))
            sb.append(rootSw.toString())
        }
        return sb.toString()
    }

    companion object {
        lateinit var instance: App
            private set
    }
}
