package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.Locale

/**
 * Cliente REST centralizado e resiliente para chamadas `generateContent` da API Gemini.
 *
 * - Modelo principal: `gemini-4-hydrogen`
 * - Modelo reserva gratuito: `gemini-3.8-flash`
 * - Em picos de demanda (HTTP 503, 429 ou mensagem contendo "high demand" / "overloaded"),
 *   aguarda ~1s e realiza 1 nova tentativa automática usando `GEMINI_FALLBACK_MODEL`.
 * - Retorna mensagens amigáveis em português caso ambas as tentativas falhem.
 */
object GeminiResilientClient {
    const val GEMINI_MODEL = "gemini-4-hydrogen"
    const val GEMINI_FALLBACK_MODEL = "gemini-3.8-flash"
    const val RETRY_DELAY_MS = 1_000L

    const val FRIENDLY_HIGH_DEMAND_MESSAGE_PT =
        "Os servidores de IA estão com alta demanda agora. Tente novamente em alguns segundos."

    data class GeminiHttpResult(
        val isSuccess: Boolean,
        val statusCode: Int,
        val responseBody: String = "",
        val errorBody: String = "",
        val rawErrorMessage: String = "",
        val userFriendlyErrorMessage: String = "",
        val usedModel: String = GEMINI_MODEL,
        val didFallbackRetry: Boolean = false,
        val isHighDemandError: Boolean = false
    )

    fun isHighDemandOrRateLimit(
        statusCode: Int,
        errorBody: String = "",
        errorMessage: String = ""
    ): Boolean {
        if (statusCode == 503 || statusCode == 429) return true
        val combined = "$errorBody $errorMessage".lowercase(Locale.ROOT)
        return combined.contains("high demand") ||
            combined.contains("overloaded") ||
            combined.contains("resource exhausted") ||
            combined.contains("temporarily unavailable")
    }

    fun extractGeminiErrorMessage(errBody: String, statusCode: Int): String {
        return runCatching {
            val msg = JSONObject(errBody).optJSONObject("error")?.optString("message").orEmpty().trim()
            msg.ifBlank { "Falha na comunicação com a API Gemini ($statusCode)" }
        }.getOrDefault("Falha na comunicação com a API Gemini ($statusCode)")
    }

    fun extractResponseText(responseBody: String): String {
        if (responseBody.isBlank()) return ""
        return runCatching {
            val root = JSONObject(responseBody)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: return ""
            val visibleText = buildString {
                for (i in 0 until parts.length()) {
                    val partObj = parts.optJSONObject(i) ?: continue
                    if (partObj.optBoolean("thought", false)) continue
                    val partText = partObj.optString("text", "")
                    if (partText.isNotBlank()) {
                        if (isNotEmpty()) append('\n')
                        append(partText)
                    }
                }
            }.trim()
            if (visibleText.isNotBlank()) {
                visibleText
            } else {
                (0 until parts.length())
                    .reversed()
                    .asSequence()
                    .mapNotNull { idx -> parts.optJSONObject(idx)?.optString("text", "")?.trim() }
                    .firstOrNull { it.isNotBlank() }
                    .orEmpty()
            }
        }.getOrDefault("")
    }

    fun toFriendlyPortugueseError(
        statusCode: Int,
        errorBody: String,
        rawErrorMessage: String
    ): String {
        if (isHighDemandOrRateLimit(statusCode, errorBody, rawErrorMessage)) {
            return FRIENDLY_HIGH_DEMAND_MESSAGE_PT
        }
        val lower = "$errorBody $rawErrorMessage".lowercase(Locale.ROOT)
        return when {
            statusCode == 401 || lower.contains("api key not valid") || lower.contains("api_key_invalid") ->
                "Chave da API Gemini inválida ou expirada. Confira sua chave em Perfil."
            statusCode == 403 || lower.contains("permission_denied") || lower.contains("permission denied") ->
                "Sem permissão para acessar este recurso da API Gemini. Verifique sua chave ou faturamento."
            statusCode == 404 || lower.contains("not found") ->
                "Modelo de IA temporariamente indisponível. Tente novamente em instantes."
            statusCode == 400 ->
                "Não foi possível processar o pedido na API Gemini. Verifique os dados enviados e tente novamente."
            statusCode >= 500 ->
                FRIENDLY_HIGH_DEMAND_MESSAGE_PT
            rawErrorMessage.isNotBlank() && !looksLikeRawEnglishError(rawErrorMessage) ->
                rawErrorMessage
            else ->
                "Não foi possível concluir a análise pela IA agora. Tente novamente em alguns segundos."
        }
    }

    private fun looksLikeRawEnglishError(message: String): Boolean {
        val lower = message.lowercase(Locale.ROOT)
        return lower.contains("high demand") ||
            lower.contains("overloaded") ||
            lower.contains("quota exceeded") ||
            lower.contains("internal error") ||
            lower.contains("unavailable") ||
            lower.contains("bad request") ||
            lower.contains("permission") ||
            lower.contains("invalid argument")
    }

    suspend fun generateContent(
        apiKey: String,
        requestJsonBody: String,
        primaryModel: String = GEMINI_MODEL,
        fallbackModel: String = GEMINI_FALLBACK_MODEL,
        connectTimeoutMs: Int = 30_000,
        readTimeoutMs: Int = 60_000
    ): GeminiHttpResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (cleanKey.isBlank()) {
            return@withContext GeminiHttpResult(
                isSuccess = false,
                statusCode = 0,
                rawErrorMessage = "Chave da API Gemini não configurada.",
                userFriendlyErrorMessage = "Configure sua chave da API Gemini no Perfil para usar este recurso.",
                usedModel = primaryModel
            )
        }

        val firstAttempt = executeSingleAttempt(
            apiKey = cleanKey,
            model = primaryModel,
            requestJsonBody = requestJsonBody,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = readTimeoutMs
        )
        if (firstAttempt.isSuccess) {
            return@withContext firstAttempt
        }

        val shouldRetryWithFallback = firstAttempt.isHighDemandError &&
            fallbackModel.isNotBlank() &&
            fallbackModel != primaryModel

        if (!shouldRetryWithFallback) {
            return@withContext firstAttempt
        }

        delay(RETRY_DELAY_MS)

        val secondAttempt = executeSingleAttempt(
            apiKey = cleanKey,
            model = fallbackModel,
            requestJsonBody = requestJsonBody,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = readTimeoutMs
        )
        return@withContext secondAttempt.copy(didFallbackRetry = true)
    }

    private fun executeSingleAttempt(
        apiKey: String,
        model: String,
        requestJsonBody: String,
        connectTimeoutMs: Int,
        readTimeoutMs: Int
    ): GeminiHttpResult {
        var conn: HttpURLConnection? = null
        return try {
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/$model:generateContent?key=$apiKey"
            conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = connectTimeoutMs
                readTimeout = readTimeoutMs
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            conn.outputStream.use { os ->
                os.write(requestJsonBody.toByteArray(Charsets.UTF_8))
            }

            val statusCode = conn.responseCode
            if (statusCode in 200..299) {
                val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
                GeminiHttpResult(
                    isSuccess = true,
                    statusCode = statusCode,
                    responseBody = body,
                    usedModel = model
                )
            } else {
                val errBody = runCatching {
                    conn.errorStream?.bufferedReader(Charsets.UTF_8)?.use { it.readText() }.orEmpty()
                }.getOrDefault("")
                val rawMsg = extractGeminiErrorMessage(errBody, statusCode)
                val highDemand = isHighDemandOrRateLimit(statusCode, errBody, rawMsg)
                val friendly = toFriendlyPortugueseError(statusCode, errBody, rawMsg)
                GeminiHttpResult(
                    isSuccess = false,
                    statusCode = statusCode,
                    errorBody = errBody,
                    rawErrorMessage = rawMsg,
                    userFriendlyErrorMessage = friendly,
                    usedModel = model,
                    isHighDemandError = highDemand
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: SocketTimeoutException) {
            GeminiHttpResult(
                isSuccess = false,
                statusCode = 504,
                rawErrorMessage = e.localizedMessage ?: "Timeout",
                userFriendlyErrorMessage = FRIENDLY_HIGH_DEMAND_MESSAGE_PT,
                usedModel = model,
                isHighDemandError = true
            )
        } catch (e: Exception) {
            val msg = e.localizedMessage.orEmpty()
            val highDemand = isHighDemandOrRateLimit(0, msg, msg)
            GeminiHttpResult(
                isSuccess = false,
                statusCode = 0,
                rawErrorMessage = msg,
                userFriendlyErrorMessage = if (highDemand) {
                    FRIENDLY_HIGH_DEMAND_MESSAGE_PT
                } else {
                    "Falha de conexão ao consultar os servidores de IA. Verifique sua internet e tente novamente."
                },
                usedModel = model,
                isHighDemandError = highDemand
            )
        } finally {
            runCatching { conn?.disconnect() }
        }
    }
}
