package com.levelupirl.data.coach

import com.anthropic.client.okhttp.AnthropicOkHttpClient
import com.anthropic.errors.AnthropicServiceException
import com.anthropic.errors.AnthropicIoException
import com.anthropic.errors.PermissionDeniedException
import com.anthropic.errors.UnauthorizedException
import com.anthropic.errors.RateLimitException
import com.anthropic.models.beta.AnthropicBeta
import com.anthropic.models.beta.messages.BetaStopReason
import com.anthropic.models.beta.messages.MessageCreateParams
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.time.Duration

/** Bring-your-own-key providers. The default models can be changed in settings. */
enum class AiProvider(val label: String, val defaultModel: String, val keyHint: String) {
    CLAUDE("Claude (Anthropic)", "claude-opus-5-5", "sk-ant-…"),
    OPENAI("OpenAI", "gpt-5-mini", "sk-…"),
    GEMINI("Google Gemini", "gemini-2.5-flash", "AIza…"),
}

class AiException(message: String) : Exception(message)

/** One text completion: a system prompt plus one user message. */
interface LlmClient {
    suspend fun complete(system: String, prompt: String): String
}

object LlmClients {
    fun create(provider: AiProvider, apiKey: String, model: String): LlmClient {
        val m = model.ifBlank { provider.defaultModel }
        return when (provider) {
            AiProvider.CLAUDE -> ClaudeClient(apiKey, m)
            AiProvider.OPENAI -> OpenAiClient(apiKey, m)
            AiProvider.GEMINI -> GeminiClient(apiKey, m)
        }
    }
}

/** Claude through the official Anthropic Java SDK, with server-side refusal fallbacks. */
class ClaudeClient(
    private val apiKey: String,
    private val model: String,
    private val baseUrl: String? = null,
) : LlmClient {
    override suspend fun complete(system: String, prompt: String): String = withContext(Dispatchers.IO) {
        val client = AnthropicOkHttpClient.builder()
            .apiKey(apiKey)
            .timeout(Duration.ofMinutes(3))
            .apply { baseUrl?.let { baseUrl(it) } }
            .build()
        try {
            val params = MessageCreateParams.builder()
                .model(model)
                .maxTokens(16000L)
                .system(system)
                .addUserMessage(prompt)
                .fallbacksDefault()
                .addBeta(AnthropicBeta.SERVER_SIDE_FALLBACK_2026_07_01)
                .build()
            val response = client.beta().messages().create(params)
            if (response.stopReason().orElse(null) == BetaStopReason.REFUSAL) {
                throw AiException("Claude declined this request. Try rephrasing your topic.")
            }
            response.content().mapNotNull { it.text().orElse(null)?.text() }.joinToString("").trim()
                .ifBlank { throw AiException("Claude returned an empty answer.") }
        } catch (e: UnauthorizedException) {
            throw AiException("Claude rejected the API key. Check it in AI settings.")
        } catch (e: PermissionDeniedException) {
            throw AiException("This API key can't use model $model. Pick another model in AI settings.")
        } catch (e: RateLimitException) {
            throw AiException("Claude's rate limit was reached. Try again in a minute.")
        } catch (e: AnthropicServiceException) {
            throw AiException("Claude error ${e.statusCode()}: ${e.message?.take(160)}")
        } catch (e: AnthropicIoException) {
            throw AiException("Couldn't reach Claude. Check your internet connection.")
        } finally {
            client.close()
        }
    }
}

/** Plain HTTPS JSON POST used by the non-Anthropic providers. */
internal fun postJson(url: String, headers: Map<String, String>, body: JSONObject): JSONObject {
    val connection = URL(url).openConnection() as HttpURLConnection
    try {
        connection.requestMethod = "POST"
        connection.connectTimeout = 15_000
        connection.readTimeout = 180_000
        connection.doOutput = true
        connection.setRequestProperty("Content-Type", "application/json")
        headers.forEach { (k, v) -> connection.setRequestProperty(k, v) }
        connection.outputStream.use { it.write(body.toString().toByteArray()) }
        val code = connection.responseCode
        val text = (if (code in 200..299) connection.inputStream else connection.errorStream)
            ?.bufferedReader()?.use { it.readText() }.orEmpty()
        if (code == 401 || code == 403) throw AiException("The provider rejected the API key. Check it in AI settings.")
        if (code == 429) throw AiException("Rate limit reached. Try again in a minute.")
        if (code !in 200..299) throw AiException("Provider error $code: ${text.take(160)}")
        return JSONObject(text)
    } finally {
        connection.disconnect()
    }
}

class OpenAiClient(private val apiKey: String, private val model: String, private val baseUrl: String = "https://api.openai.com") : LlmClient {
    override suspend fun complete(system: String, prompt: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("model", model)
            .put(
                "messages",
                JSONArray()
                    .put(JSONObject().put("role", "system").put("content", system))
                    .put(JSONObject().put("role", "user").put("content", prompt)),
            )
        val json = postJson("$baseUrl/v1/chat/completions", mapOf("Authorization" to "Bearer $apiKey"), body)
        parseOpenAi(json)
    }

    companion object {
        fun parseOpenAi(json: JSONObject): String =
            json.optJSONArray("choices")?.optJSONObject(0)?.optJSONObject("message")?.optString("content").orEmpty().trim()
                .ifBlank { throw AiException("OpenAI returned an empty answer.") }
    }
}

class GeminiClient(private val apiKey: String, private val model: String, private val baseUrl: String = "https://generativelanguage.googleapis.com") : LlmClient {
    override suspend fun complete(system: String, prompt: String): String = withContext(Dispatchers.IO) {
        val body = JSONObject()
            .put("systemInstruction", JSONObject().put("parts", JSONArray().put(JSONObject().put("text", system))))
            .put("contents", JSONArray().put(JSONObject().put("role", "user").put("parts", JSONArray().put(JSONObject().put("text", prompt)))))
        val json = postJson("$baseUrl/v1beta/models/$model:generateContent", mapOf("x-goog-api-key" to apiKey), body)
        parseGemini(json)
    }

    companion object {
        fun parseGemini(json: JSONObject): String {
            val parts = json.optJSONArray("candidates")?.optJSONObject(0)?.optJSONObject("content")?.optJSONArray("parts")
            return (0 until (parts?.length() ?: 0)).joinToString("") { parts!!.optJSONObject(it).optString("text") }.trim()
                .ifBlank { throw AiException("Gemini returned an empty answer.") }
        }
    }
}
