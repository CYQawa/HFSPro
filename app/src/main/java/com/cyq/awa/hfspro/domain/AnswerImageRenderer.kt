package com.cyq.awa.hfspro.domain

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import com.cyq.awa.hfspro.data.MarkInfo

/**
 * 把答题卡标注绘制到原始位图上。颜色、线宽、字号与原项目保持一致：
 * 正确选项蓝色 5px 描边，错误选项红色 5px 描边，主观题区域红色 1px 描边，
 * 普通文字红色 50px，总分/主观/客观红色 80px，错误题正确答案红色 50px 假粗体。
 */
object AnswerImageRenderer {
    fun drawMarks(original: Bitmap, marks: List<MarkInfo>): Bitmap {
        val result = original.copy(Bitmap.Config.ARGB_8888, true) ?: original
        if (marks.isEmpty()) return result

        val canvas = Canvas(result)

        val correctPaint = Paint().apply {
            style = Paint.Style.STROKE
            color = Color.BLUE
            strokeWidth = 5f
        }
        val wrongPaint = Paint().apply {
            style = Paint.Style.STROKE
            color = Color.RED
            strokeWidth = 5f
        }
        val subjectiveBoxPaint = Paint().apply {
            style = Paint.Style.STROKE
            color = Color.RED
            strokeWidth = 1f
        }
        val textPaint = Paint().apply {
            color = Color.RED
            textSize = 50f
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
        }
        val largeTextPaint = Paint().apply {
            color = Color.RED
            textSize = 80f
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
        }
        val answerPaint = Paint().apply {
            color = Color.RED
            textSize = 50f
            isAntiAlias = true
            textAlign = Paint.Align.LEFT
            isFakeBoldText = true
        }

        for (mark in marks) {
            when (mark.type) {
                0 -> {
                    val paint = if (mark.right == 1) correctPaint else wrongPaint
                    canvas.drawRect(mark.x, mark.y, mark.x + mark.w, mark.y + mark.h, paint)
                }

                1 -> canvas.drawRect(mark.x, mark.y, mark.x + mark.w, mark.y + mark.h, subjectiveBoxPaint)

                2 -> {
                    val content = mark.content ?: continue
                    val paint = if (
                        content.startsWith("总分:") ||
                        content.startsWith("主观:") ||
                        content.startsWith("客观:")
                    ) largeTextPaint else textPaint
                    canvas.drawText(content, mark.x, mark.y, paint)
                }

                3 -> {
                    val content = mark.content
                    if (!content.isNullOrEmpty()) canvas.drawText(content, mark.x, mark.y, answerPaint)
                }
            }
        }
        return result
    }
}
