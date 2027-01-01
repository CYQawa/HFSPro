package com.cyq.awa.hfspro.domain

import android.util.Log
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.InputStreamReader
import java.io.OutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets

/** 读取 logcat 与崩溃缓冲区，命令与原项目一致；支持写入文件或 SAF 输出流。 */
object LogHelper {
    private const val TAG = "LogcatReader"

    fun dumpLogToFile(outputFile: File) {
        runCatching {
            outputFile.outputStream().bufferedWriter(StandardCharsets.UTF_8).use { writer ->
                writer.write(readLogcat(listOf("logcat", "-d", "-v", "time"), "Failed to dump logcat"))
            }
        }.onFailure { Log.e(TAG, "Failed to dump logcat", it) }
    }

    fun dumpCrashLogToFile(outputFile: File) {
        runCatching {
            outputFile.outputStream().bufferedWriter(StandardCharsets.UTF_8).use { writer ->
                writer.write(
                    readLogcat(
                        listOf("logcat", "-b", "crash", "-d", "-v", "time"),
                        "Failed to dump crash log",
                    ),
                )
            }
        }.onFailure { Log.e(TAG, "Failed to dump crash log", it) }
    }

    /** 把 logcat 与 crash 缓冲区合并写入输出流，供 SAF 选择保存位置时使用。 */
    fun writeAllLogs(outputStream: OutputStream) {
        val writer = BufferedWriter(OutputStreamWriter(outputStream, StandardCharsets.UTF_8))
        writer.use { out ->
            out.write("===== logcat =====\n")
            out.write(readLogcat(listOf("logcat", "-d", "-v", "time"), "Failed to dump logcat"))
            out.write("\n\n===== crash log =====\n")
            out.write(
                readLogcat(
                    listOf("logcat", "-b", "crash", "-d", "-v", "time"),
                    "Failed to dump crash log",
                ),
            )
            out.flush()
        }
    }

    private fun readLogcat(command: List<String>, errorMessage: String): String {
        val builder = StringBuilder()
        var process: Process? = null
        var reader: BufferedReader? = null
        try {
            process = ProcessBuilder(command).start()
            reader = BufferedReader(InputStreamReader(process.inputStream, StandardCharsets.UTF_8))
            var line = reader.readLine()
            while (line != null) {
                builder.append(line).append('\n')
                line = reader.readLine()
            }
            val exitCode = process.waitFor()
            if (exitCode != 0) {
                Log.e(TAG, "${command.joinToString(" ")} exited with error code: $exitCode")
            }
        } catch (e: Exception) {
            Log.e(TAG, errorMessage, e)
            builder.append("读取日志失败: ").append(e.message ?: e.javaClass.simpleName).append('\n')
        } finally {
            try {
                reader?.close()
            } catch (_: Exception) {
            }
            process?.destroy()
        }
        return builder.toString()
    }
}
