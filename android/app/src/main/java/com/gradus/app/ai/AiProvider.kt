package com.gradus.app.ai

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

data class ProviderConfig(
    val providerName: String = "DeepSeek",
    val baseUrl: String = "https://api.deepseek.com",
    val model: String = "deepseek-flash",
    val connectTimeoutMillis: Int = 15_000,
    val readTimeoutMillis: Int = 45_000,
)

data class AiMessage(val role: String, val content: String)
data class AiCompletion(val content: String, val promptTokens: Int? = null, val completionTokens: Int? = null)

sealed interface AiStructuredOutput {
    data class ObjectValue(val value: JSONObject) : AiStructuredOutput
    data class ArrayValue(val value: JSONArray) : AiStructuredOutput
}

class AiProviderException(message: String) : Exception(message)

interface AiProvider {
    suspend fun complete(config: ProviderConfig, apiKey: String, messages: List<AiMessage>): AiCompletion
}

/** OpenAI-compatible chat completions provider. Response bodies and credentials are never logged or exposed in errors. */
class OpenAiCompatibleProvider : AiProvider {
    override suspend fun complete(config: ProviderConfig, apiKey: String, messages: List<AiMessage>): AiCompletion {
        if (apiKey.isBlank()) throw AiProviderException("请先保存 API Key。")
        val endpoint = endpoint(config.baseUrl)
        if (config.model.isBlank()) throw AiProviderException("请填写模型名称。")
        if (messages.isEmpty()) throw AiProviderException("请先输入问题。")

        return withContext(Dispatchers.IO) {
            val connection = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = config.connectTimeoutMillis.coerceIn(1_000, 60_000)
                readTimeout = config.readTimeoutMillis.coerceIn(1_000, 120_000)
                instanceFollowRedirects = false
                useCaches = false
                doOutput = true
                setRequestProperty("Authorization", "Bearer $apiKey")
                setRequestProperty("Content-Type", "application/json; charset=utf-8")
                setRequestProperty("Accept", "application/json")
            }
            val job = currentCoroutineContext().job
            val cancelWatcher = launch(start = CoroutineStart.UNDISPATCHED) {
                try {
                    awaitCancellation()
                } finally {
                    connection.disconnect()
                }
            }
            try {
                val body = JSONObject()
                    .put("model", config.model)
                    .put("messages", JSONArray().apply {
                        messages.forEach { put(JSONObject().put("role", it.role).put("content", it.content)) }
                    })
                    .put("temperature", 0.3)
                    .toString()
                connection.outputStream.use { it.write(body.toByteArray(Charsets.UTF_8)) }
                if (!job.isActive) throw CancellationException("AI 请求已取消。")

                val status = connection.responseCode
                val stream = if (status in 200..299) connection.inputStream else connection.errorStream
                val response = stream?.use(::readBounded).orEmpty()
                if (status !in 200..299) throw AiProviderException(httpError(status))
                try {
                    AiResponseParser.parse(response)
                } catch (_: Exception) {
                    throw AiProviderException("AI 服务返回的内容无法识别，请稍后重试。")
                }
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (error: AiProviderException) {
                throw error
            } catch (_: IOException) {
                if (!job.isActive) throw CancellationException("AI 请求已取消。")
                throw AiProviderException("AI 服务连接失败，请检查网络和服务地址。")
            } catch (_: Exception) {
                if (!job.isActive) throw CancellationException("AI 请求已取消。")
                throw AiProviderException("AI 请求失败，请检查设置后重试。")
            } finally {
                cancelWatcher.cancel()
                connection.disconnect()
            }
        }
    }

    private fun endpoint(baseUrl: String): String {
        val trimmed = baseUrl.trim().trimEnd('/')
        val parsed = runCatching { URL(trimmed) }.getOrNull()
            ?: throw AiProviderException("服务地址格式无效。")
        if (!parsed.protocol.equals("https", ignoreCase = true) || parsed.host.isBlank() || parsed.userInfo != null || parsed.query != null || parsed.ref != null) {
            throw AiProviderException("服务地址必须使用有效的 HTTPS 地址。")
        }
        return "$trimmed/chat/completions"
    }

    private fun httpError(status: Int): String = when (status) {
        401, 403 -> "API Key 无效或无权访问此模型（HTTP $status）。"
        404 -> "没有找到模型或接口（HTTP 404），请检查服务地址和模型名称。"
        429 -> "请求过于频繁或额度不足（HTTP 429）。"
        in 500..599 -> "AI 服务暂时不可用（HTTP $status），请稍后重试。"
        else -> "AI 请求未成功（HTTP $status）。"
    }

    private fun readBounded(input: java.io.InputStream): String {
        val output = ByteArrayOutputStream()
        val buffer = ByteArray(8_192)
        var total = 0
        while (true) {
            val count = input.read(buffer)
            if (count < 0) break
            total += count
            if (total > MAX_RESPONSE_BYTES) throw AiProviderException("AI 返回内容过大，无法处理。")
            output.write(buffer, 0, count)
        }
        return output.toString(Charsets.UTF_8.name())
    }

    private companion object { const val MAX_RESPONSE_BYTES = 1_000_000 }
}

object AiResponseParser {
    fun parse(jsonText: String): AiCompletion {
        val root = JSONObject(jsonText)
        val choices = root.optJSONArray("choices") ?: throw IllegalArgumentException("choices missing")
        if (choices.length() == 0) throw IllegalArgumentException("choices empty")
        val message = choices.optJSONObject(0)?.optJSONObject("message")
            ?: throw IllegalArgumentException("message missing")
        val content = contentText(message.opt("content")).trim()
        if (content.isEmpty()) throw IllegalArgumentException("content missing")
        val usage = root.optJSONObject("usage")
        return AiCompletion(content, usage?.nullableInt("prompt_tokens"), usage?.nullableInt("completion_tokens"))
    }

    private fun contentText(value: Any?): String = when (value) {
        is String -> value
        is JSONArray -> buildString {
            for (index in 0 until value.length()) {
                val item = value.optJSONObject(index) ?: continue
                if (item.optString("type") == "text") append(item.optString("text"))
            }
        }
        else -> ""
    }

    private fun JSONObject.nullableInt(key: String): Int? = if (has(key) && !isNull(key)) optInt(key) else null

    fun parseStructuredOutput(content: String): AiStructuredOutput? {
        val fence = 96.toChar().toString().repeat(3)
        val plain = content.trim().removePrefix(fence + "json").removePrefix(fence).removeSuffix(fence).trim()
        fun slice(open: Char, close: Char): String {
            val start = plain.indexOf(open)
            val end = plain.lastIndexOf(close)
            return if (start >= 0 && end > start) plain.substring(start, end + 1) else ""
        }
        val objectText = slice('{', '}')
        val arrayText = slice('[', ']')
        for (candidate in listOf(plain, objectText, arrayText)) {
            if (candidate.isBlank()) continue
            runCatching { JSONObject(candidate) }.getOrNull()?.let { return AiStructuredOutput.ObjectValue(it) }
            runCatching { JSONArray(candidate) }.getOrNull()?.let { return AiStructuredOutput.ArrayValue(it) }
        }
        return null
    }
}
