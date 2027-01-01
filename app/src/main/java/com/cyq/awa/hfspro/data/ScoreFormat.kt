package com.cyq.awa.hfspro.data

import java.util.Locale

/**
 * 分数/满分展示格式化，行为与原项目一致：
 * 整数不带 `.0`，小数最多两位并去掉尾随 0，NaN/Infinity 兜底为 "0"。
 */
object ScoreFormat {
    fun format(value: Double): String {
        if (value.isNaN() || value.isInfinite()) return "0"
        if (value == Math.rint(value) && kotlin.math.abs(value) < 1e15) {
            return value.toLong().toString()
        }
        var text = String.format(Locale.US, "%.2f", value)
        while (text.endsWith("0")) text = text.dropLast(1)
        if (text.endsWith(".")) text = text.dropLast(1)
        return text
    }
}
