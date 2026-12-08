package com.example.flipsignal

import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

class ApiException(message: String) : Exception(message)

object Network {
    val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    fun secureUrl(base: String, path: String, query: Map<String, String> = emptyMap()): String {
        val clean = base.trim().trimEnd('/')
        val parsed = (clean + "/" + path.trimStart('/')).toHttpUrlOrNull()
            ?: throw ApiException("The provider endpoint is not a valid URL.")
        if (parsed.scheme != "https") throw ApiException("Provider endpoints must use HTTPS.")
        val builder = parsed.newBuilder()
        query.forEach { (key, value) -> builder.addQueryParameter(key, value) }
        return builder.build().toString()
    }

    fun execute(request: Request): String {
        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val detail = try {
                    val json = JSONObject(body)
                    val errors = json.optJSONArray("errors")
                    when {
                        errors != null && errors.length() > 0 -> errors.optJSONObject(0)?.optString("message").orEmpty()
                        else -> json.optString("message", json.optString("error_description", ""))
                    }
                } catch (_: Exception) { "" }
                val suffix = detail.take(180).replace(Regex("[\\r\\n\\t]"), " ")
                throw ApiException("HTTP ${response.code}" + if (suffix.isBlank()) "" else ": $suffix")
            }
            if (body.isBlank()) throw ApiException("The provider returned an empty response.")
            return body
        }
    }

    fun jsonObject(request: Request) = JSONObject(execute(request))

    fun form(url: String, fields: Map<String, String>, headers: Map<String, String> = emptyMap()): JSONObject {
        val body = FormBody.Builder().apply { fields.forEach { (k, v) -> add(k, v) } }.build()
        val request = Request.Builder().url(url).post(body).apply {
            headers.forEach { (k, v) -> addHeader(k, v) }
        }.build()
        return jsonObject(request)
    }
}

fun JSONObject.firstArray(vararg names: String): JSONArray? {
    for (name in names) {
        val direct = optJSONArray(name)
        if (direct != null) return direct
        val payload = optJSONObject("payload")
        val nested = payload?.optJSONArray(name)
        if (nested != null) return nested
    }
    return null
}

fun JSONObject.money(vararg names: String): Double {
    for (name in names) {
        if (!has(name) || isNull(name)) continue
        val value = opt(name)
        when (value) {
            is Number -> return value.toDouble()
            is String -> value.toDoubleOrNull()?.let { return it }
            is JSONObject -> {
                value.optDouble("value", Double.NaN).takeIf { !it.isNaN() }?.let { return it }
                value.optDouble("amount", Double.NaN).takeIf { !it.isNaN() }?.let { return it }
                value.optDouble("Amount", Double.NaN).takeIf { !it.isNaN() }?.let { return it }
            }
        }
    }
    return 0.0
}

fun JSONObject.text(vararg names: String): String {
    for (name in names) {
        val value = optString(name, "")
        if (value.isNotBlank() && value != "null") return value
    }
    return ""
}

fun JSONObject.currency(vararg names: String): String {
    for (name in names) {
        if (!has(name) || isNull(name)) continue
        when (val value = opt(name)) {
            is String -> if (value.isNotBlank()) return value.trim().uppercase(java.util.Locale.US)
            is JSONObject -> {
                for (key in listOf("currency", "currencyCode", "CurrencyCode", "currency_code")) {
                    val code = value.optString(key, "")
                    if (code.isNotBlank()) return code.trim().uppercase(java.util.Locale.US)
                }
            }
        }
    }
    return ""
}
