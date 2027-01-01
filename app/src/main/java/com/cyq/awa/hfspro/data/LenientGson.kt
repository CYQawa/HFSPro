package com.cyq.awa.hfspro.data

import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.google.gson.JsonDeserializationContext
import com.google.gson.JsonDeserializer
import com.google.gson.JsonElement
import com.google.gson.JsonPrimitive
import java.lang.reflect.Type
import java.util.Locale

/**
 * 宽容的数字/布尔解析器，逐行复刻原 Java 版本的语义。
 *
 * 服务端同一个字段可能返回 749.96、\"179\"、\"**\" 或 null；这里统一接管基本类型与包装类型：
 * 数字原样解析，int/long 四舍五入；字符串去掉空白、千分位、百分号和结尾的“分”；
 * 占位符按 0 处理；包装类型遇到 null 保持 null；布尔兼容 0/1 与 yes/y/t。
 */
object LenientGson {
    private val instance: Gson by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        GsonBuilder()
            .registerTypeAdapter(Int::class.javaPrimitiveType!!, NumberAdapter(Kind.INT, true))
            .registerTypeAdapter(Int::class.javaObjectType, NumberAdapter(Kind.INT, false))
            .registerTypeAdapter(Long::class.javaPrimitiveType!!, NumberAdapter(Kind.LONG, true))
            .registerTypeAdapter(Long::class.javaObjectType, NumberAdapter(Kind.LONG, false))
            .registerTypeAdapter(Double::class.javaPrimitiveType!!, NumberAdapter(Kind.DOUBLE, true))
            .registerTypeAdapter(Double::class.javaObjectType, NumberAdapter(Kind.DOUBLE, false))
            .registerTypeAdapter(Float::class.javaPrimitiveType!!, NumberAdapter(Kind.FLOAT, true))
            .registerTypeAdapter(Float::class.javaObjectType, NumberAdapter(Kind.FLOAT, false))
            .registerTypeAdapter(Boolean::class.javaPrimitiveType!!, BooleanAdapter(true))
            .registerTypeAdapter(Boolean::class.javaObjectType, BooleanAdapter(false))
            .create()
    }

    fun get(): Gson = instance

    private enum class Kind { INT, LONG, DOUBLE, FLOAT }

    private fun asDouble(json: JsonElement?): Double {
        if (json == null || json.isJsonNull) return 0.0
        if (!json.isJsonPrimitive) return 0.0
        val primitive: JsonPrimitive = json.asJsonPrimitive
        if (primitive.isNumber) {
            return try {
                primitive.asDouble
            } catch (_: NumberFormatException) {
                0.0
            }
        }
        if (primitive.isBoolean) return if (primitive.asBoolean) 1.0 else 0.0

        var text = primitive.asString.trim()
        if (text.isEmpty() || isPlaceholder(text)) return 0.0
        text = text.replace(",", "").replace("%", "").trim()
        if (text.endsWith("分")) text = text.dropLast(1).trim()
        return try {
            text.toDouble()
        } catch (_: NumberFormatException) {
            0.0
        }
    }

    private fun isPlaceholder(text: String): Boolean =
        text == "**" || text == "*" || text == "-" || text == "--" ||
            text.equals("null", ignoreCase = true) || text.equals("N/A", ignoreCase = true)

    private class NumberAdapter(private val kind: Kind, private val primitive: Boolean) : JsonDeserializer<Any> {
        override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Any? {
            if (json == null || json.isJsonNull) return if (primitive) zero() else null
            val value = asDouble(json)
            return when (kind) {
                Kind.INT -> Math.round(value).toInt()
                Kind.LONG -> Math.round(value)
                Kind.FLOAT -> value.toFloat()
                Kind.DOUBLE -> value
            }
        }

        private fun zero(): Any = when (kind) {
            Kind.INT -> 0
            Kind.LONG -> 0L
            Kind.FLOAT -> 0f
            Kind.DOUBLE -> 0.0
        }
    }

    private class BooleanAdapter(private val primitive: Boolean) : JsonDeserializer<Any> {
        override fun deserialize(json: JsonElement?, typeOfT: Type?, context: JsonDeserializationContext?): Any? {
            if (json == null || json.isJsonNull) return if (primitive) false else null
            if (!json.isJsonPrimitive) return if (primitive) false else null
            val value = json.asJsonPrimitive
            if (value.isBoolean) return value.asBoolean
            if (value.isNumber) return value.asDouble != 0.0
            val text = value.asString.trim().lowercase(Locale.US)
            if (text.isEmpty()) return if (primitive) false else null
            return text == "1" || text == "true" || text == "yes" || text == "y" || text == "t"
        }
    }
}
