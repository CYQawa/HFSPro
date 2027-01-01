package com.cyq.awa.hfspro.domain

import android.content.Context
import com.cyq.awa.hfspro.data.ApiClient
import com.cyq.awa.hfspro.data.ApiService
import com.cyq.awa.hfspro.data.GitHubRelease

data class UpdateInfo(
    val currentVersion: String,
    val latestVersion: String,
    val release: GitHubRelease,
    val cleanBody: String,
    val directLink: String,
) {
    val apkAssetUrl: String?
        get() = release.assets?.firstOrNull { it.name?.endsWith(".apk") == true }?.downloadUrl
}

/** GitHub Release 更新检查。版本比较、忽略版本和更新说明解析与原项目一致。 */
object UpdateChecker {
    private const val PREFS_NAME = "update_prefs"
    private const val KEY_IGNORED_VERSION = "ignored_version"
    private const val OWNER = "CYQawa"
    private const val REPO = "HFSPro"
    private val directLinkPattern = Regex("\\[直链\\](https?://[^\\[\\]]+)\\[直链\\]")

    fun currentVersionName(context: Context): String {
        return try {
            context.packageManager.getPackageInfo(context.packageName, 0).versionName ?: ""
        } catch (_: Exception) {
            ""
        }
    }

    suspend fun check(context: Context, service: ApiService = ApiClient.gitHubService): UpdateInfo? {
        val response = service.checkLatestRelease(OWNER, REPO)
        if (!response.isSuccessful) return null
        val release = response.body() ?: return null
        val latest = release.tagName ?: return null
        val current = currentVersionName(context)
        val ignored = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_IGNORED_VERSION, "").orEmpty()

        val hasNewer = compareVersions(latest, current) > 0
        val notIgnored = ignored.isEmpty() || compareVersions(latest, ignored) > 0
        if (!hasNewer || !notIgnored) return null

        val (cleanBody, directLink) = parseBody(release.body)
        return UpdateInfo(
            currentVersion = current,
            latestVersion = latest,
            release = release,
            cleanBody = cleanBody,
            directLink = directLink,
        )
    }

    fun ignore(context: Context, versionTag: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_IGNORED_VERSION, versionTag)
            .apply()
    }

    fun parseBody(rawBody: String?): Pair<String, String> {
        var cleanBody = rawBody ?: "暂无更新说明"
        val match = directLinkPattern.find(cleanBody)
        val directLink = match?.groupValues?.getOrNull(1).orEmpty()
        if (match != null) {
            cleanBody = cleanBody.replace("[直链]$directLink[直链]", "").trim()
        }
        if (cleanBody.isBlank()) cleanBody = "暂无更新说明"
        return cleanBody to directLink
    }

    fun compareVersions(v1: String?, v2: String?): Int {
        val parts1 = normalizeVersion(v1).split(".")
        val parts2 = normalizeVersion(v2).split(".")
        val maxLength = maxOf(parts1.size, parts2.size)
        for (i in 0 until maxLength) {
            val num1 = if (i < parts1.size) parseVersionPart(parts1[i]) else 0
            val num2 = if (i < parts2.size) parseVersionPart(parts2[i]) else 0
            if (num1 != num2) return num1 - num2
        }
        return 0
    }

    private fun normalizeVersion(version: String?): String {
        if (version == null) return "0"
        var text = version.trim()
        if (text.startsWith("v") || text.startsWith("V")) text = text.substring(1).trim()
        return if (text.isEmpty()) "0" else text
    }

    private fun parseVersionPart(part: String?): Int {
        if (part == null) return 0
        val digits = part.replace(Regex("[^0-9].*$"), "")
        return digits.toIntOrNull() ?: 0
    }
}
