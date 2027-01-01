package com.cyq.awa.hfspro.data

/**
 * 把网络回调里的异常翻译成用户能看懂的提示，文案与原项目保持一致。
 */
object NetworkErrors {
    fun describe(t: Throwable?): String {
        if (t == null) return "未知错误，请稍后重试"
        if (t is com.google.gson.JsonParseException || t is NumberFormatException) {
            return "数据解析失败，请稍后重试"
        }
        if (t is IllegalStateException && t.cause != null) {
            return "数据解析失败，请稍后重试"
        }
        if (t is java.io.IOException) {
            return "网络连接失败，请检查网络后重试"
        }
        val message = t.message
        if (!message.isNullOrBlank()) return "请求失败：$message"
        return "请求失败，请稍后重试"
    }
}
