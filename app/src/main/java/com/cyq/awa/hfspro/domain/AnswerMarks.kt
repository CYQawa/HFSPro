package com.cyq.awa.hfspro.domain

import com.cyq.awa.hfspro.data.AnswerPictureData
import com.cyq.awa.hfspro.data.MarkInfo
import com.cyq.awa.hfspro.data.QuestionItem
import com.cyq.awa.hfspro.data.ScoreFormat
import java.net.URLDecoder
import java.util.Locale

/**
 * 答题卡标注生成算法，严格沿用原项目：
 * - 每张答题卡对应一个标注列表；
 * - 第一张答题卡左上角写入总分、主观分、客观分；
 * - 客观题按选项坐标画框，第一次遇到错选项时在其右侧写出正确答案；
 * - 主观题按缩放 URL 里的 `x_..,y_..,w_..,h_..` 归组到对应答题卡，同一区域多题合并显示得分。
 */
object AnswerMarks {
    private val coordinatePattern = Regex("x_(\\d+),y_(\\d+),w_(\\d+),h_(\\d+)")

    fun build(data: AnswerPictureData?): List<List<MarkInfo>> {
        if (data == null) return emptyList()
        val urls = data.url
        if (urls.isNullOrEmpty()) return emptyList()

        val sheetCount = urls.size
        val marksPerSheet = MutableList(sheetCount) { mutableListOf<MarkInfo>() }
        val regionQuestionsPerSheet = MutableList(sheetCount) { linkedMapOf<String, MutableList<QuestionItem>>() }

        val questions = data.questions ?: return marksPerSheet

        var subjectiveScore = 0.0
        var objectiveScore = 0.0
        for (q in questions) {
            if (q.type == 1) subjectiveScore += q.score
            else if (q.type == 2) objectiveScore += q.score
        }
        if (marksPerSheet.isNotEmpty()) {
            val first = marksPerSheet[0]
            val x = 20f
            val y = 100f
            val lineHeight = 80f
            first.add(MarkInfo(x, y, 0f, 0f, 0, null, 2, "总分:" + ScoreFormat.format(data.score)))
            first.add(MarkInfo(x, y + lineHeight, 0f, 0f, 0, null, 2, "主观:" + ScoreFormat.format(subjectiveScore)))
            first.add(MarkInfo(x, y + 2 * lineHeight, 0f, 0f, 0, null, 2, "客观:" + ScoreFormat.format(objectiveScore)))
        }

        for (q in questions) {
            when (q.type) {
                2 -> {
                    val options = q.answerOption ?: continue
                    var answerShown = false
                    for (opt in options) {
                        val idx = opt.index
                        if (idx !in 0 until sheetCount) continue
                        val x = opt.x?.toFloatOrNull() ?: continue
                        val y = opt.y?.toFloatOrNull() ?: continue
                        val w = opt.w?.toFloatOrNull() ?: continue
                        val h = opt.h?.toFloatOrNull() ?: continue
                        marksPerSheet[idx].add(MarkInfo(x, y, w, h, opt.right, opt.option))
                        if (!answerShown && opt.right == 0) {
                            answerShown = true
                            val correctAnswer = q.answer
                            if (!correctAnswer.isNullOrEmpty()) {
                                marksPerSheet[idx].add(
                                    MarkInfo(
                                        x = x + w + 8f,
                                        y = y + h / 2f + 20f,
                                        w = 0f,
                                        h = 0f,
                                        right = 0,
                                        option = null,
                                        type = 3,
                                        content = correctAnswer,
                                    ),
                                )
                            }
                        }
                    }
                }

                1 -> {
                    val qUrls = q.url ?: continue
                    for (qUrl in qUrls) {
                        val baseUrl = extractBaseUrl(qUrl)
                        val idx = findSheetIndex(baseUrl, urls)
                        if (idx < 0) continue
                        val coords = parseCoordinates(qUrl) ?: continue
                        val key = String.format(
                            Locale.US,
                            "%.2f_%.2f_%.2f_%.2f",
                            coords[0], coords[1], coords[2], coords[3],
                        )
                        regionQuestionsPerSheet[idx].getOrPut(key) { mutableListOf() }.add(q)
                    }
                }
            }
        }

        for (sheetIdx in 0 until sheetCount) {
            for ((_, qList) in regionQuestionsPerSheet[sheetIdx]) {
                if (qList.isEmpty()) continue
                val firstQ = qList[0]
                val firstUrl = firstQ.url?.firstOrNull()
                val coords = firstUrl?.let { parseCoordinates(it) }
                val x = coords?.getOrNull(0) ?: 0f
                val y = coords?.getOrNull(1) ?: 0f
                val w = coords?.getOrNull(2) ?: 0f
                val h = coords?.getOrNull(3) ?: 0f
                if (w == 0f || h == 0f) continue

                marksPerSheet[sheetIdx].add(MarkInfo(x, y, w, h, 0, null, 1, null))

                var totalScoreRegion = 0.0
                var totalManfenRegion = 0.0
                val scoresText = StringBuilder()
                for ((i, qi) in qList.withIndex()) {
                    totalScoreRegion += qi.score
                    totalManfenRegion += qi.manfen
                    if (i > 0) scoresText.append(",")
                    scoresText.append(ScoreFormat.format(qi.score))
                }
                val text = if (qList.size == 1) {
                    ScoreFormat.format(totalScoreRegion) + "分/" + ScoreFormat.format(totalManfenRegion) + "分"
                } else {
                    String.format(
                        "%s分/%s分 (小题分:%s)",
                        ScoreFormat.format(totalScoreRegion),
                        ScoreFormat.format(totalManfenRegion),
                        scoresText.toString(),
                    )
                }
                marksPerSheet[sheetIdx].add(
                    MarkInfo(
                        x = x + 10f,
                        y = y + 35f,
                        w = 0f,
                        h = 0f,
                        right = 0,
                        option = null,
                        type = 2,
                        content = text,
                    ),
                )
            }
        }
        return marksPerSheet
    }

    private fun extractBaseUrl(fullUrl: String): String {
        val queryIdx = fullUrl.indexOf('?')
        val noQuery = if (queryIdx > 0) fullUrl.substring(0, queryIdx) else fullUrl
        val atIdx = noQuery.indexOf("%40")
        return if (atIdx > 0) noQuery.substring(0, atIdx) else noQuery
    }

    private fun parseCoordinates(fullUrl: String): FloatArray? {
        return try {
            val atIdx = fullUrl.indexOf("%40")
            if (atIdx < 0) return null
            val queryIdx = fullUrl.indexOf('?')
            val cropPart = if (queryIdx > atIdx) fullUrl.substring(atIdx, queryIdx) else fullUrl.substring(atIdx)
            val decoded = URLDecoder.decode(cropPart, "UTF-8")
            val matcher = coordinatePattern.find(decoded) ?: return null
            floatArrayOf(
                matcher.groupValues[1].toFloat(),
                matcher.groupValues[2].toFloat(),
                matcher.groupValues[3].toFloat(),
                matcher.groupValues[4].toFloat(),
            )
        } catch (_: Exception) {
            null
        }
    }

    private fun findSheetIndex(baseUrl: String, sheetUrls: List<String>): Int {
        for (i in sheetUrls.indices) {
            val sheetUrl = sheetUrls[i]
            val sheetBase = if (sheetUrl.contains("?")) sheetUrl.substring(0, sheetUrl.indexOf("?")) else sheetUrl
            if (sheetBase == baseUrl) return i
        }
        return -1
    }
}
