package com.example.data

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.IOException
import java.io.InterruptedIOException
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/**
 * Perfil de complexidade das chamadas à API Gemini:
 * - [COMPLEX]: Raciocínio clínico, documentos multi-página/PDFs, consolidação financeira mensal e
 *   refinamento multi-ação de voz. Começa em `gemini-4-neon` e faz fallback imediato para a cascata
 *   Hydrogen/Flash se a chave não tiver acesso ao Neon (403/404) ou em alta demanda (503/429).
 * - [FAST]: Respostas instantâneas, cotações com Grounding, busca de endereços (Maps), leitura de 1 foto
 *   de recibo/boleto e vacinas. Começa direto em `gemini-4-hydrogen` sem consumir cota do Neon.
 */
enum class GeminiTaskTier {
    COMPLEX,
    FAST
}

/**
 * Cliente REST centralizado e resiliente para chamadas `generateContent` da API Gemini.
 *
 * - Roteamento inteligente em 2 perfis ([GeminiTaskTier.COMPLEX] e [GeminiTaskTier.FAST]):
 *   * `GEMINI_COMPLEX_CASCADE` (8 modelos — inicia em `gemini-4-neon`)
 *   * `GEMINI_FAST_CASCADE` (7 modelos — inicia em `gemini-4-hydrogen`, não chama `gemini-4-neon`)
 * - Cooldown compartilhado em memória por modelo (`ConcurrentHashMap`):
 *   * 120s para 503/429/overloaded/quota/timeout/5xx/resposta vazia
 *   * 15min (`900_000L`) para 403/404 (modelo sem permissão/faturamento na chave atual ou não encontrado)
 *   Modelos fora de cooldown são tentados primeiro; se todos estiverem em cooldown ou falharem,
 *   os modelos em cooldown são tentados como última chance.
 * - Suporte nativo a `tools` (`google_maps` e `google_search`):
 *   * Remove automaticamente `responseMimeType = "application/json"` quando `tools` está presente no payload.
 *   * Extrai metadados estruturados `groundingChunks` (`web.title`, `web.uri`, `maps.title`, `maps.uri`, `maps.placeId`).
 * - Aborta imediatamente APENAS em erro definitivo de chave/autenticação (`API_KEY_INVALID`, HTTP 401,
 *   `"API key not valid"` ou chave vazia/placeholder `"MY_GEMINI_API_KEY"`).
 * - Garante `maxOutputTokens >= 8192` e filtra blocos `thought: true` na resposta final.
 */
object GeminiResilientClient {
    const val GEMINI_MODEL = "gemini-4-hydrogen"
    const val GEMINI_COMPLEX_MODEL = "gemini-4-neon"
    const val GEMINI_FALLBACK_MODEL = "gemini-3.8-flash"

    val GEMINI_COMPLEX_CASCADE: List<String> = listOf(
        "gemini-4-neon",
        "gemini-4-hydrogen",
        "gemini-3.8-flash",
        "gemini-3.6-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-3-flash-preview",
        "gemini-3.1-pro-preview"
    )

    val GEMINI_FAST_CASCADE: List<String> = listOf(
        "gemini-4-hydrogen",
        "gemini-3.8-flash",
        "gemini-3.6-flash",
        "gemini-3.5-flash-lite",
        "gemini-3.1-flash-lite",
        "gemini-3-flash-preview",
        "gemini-3.1-pro-preview"
    )

    val GEMINI_MODEL_CASCADE: List<String> = GEMINI_FAST_CASCADE

    const val RETRY_DELAY_MS = 350L
    const val DEFAULT_CONNECT_TIMEOUT_MS = 12_000
    const val DEFAULT_TEXT_READ_TIMEOUT_MS = 30_000
    const val DEFAULT_MEDIA_READ_TIMEOUT_MS = 45_000
    const val COOLDOWN_HIGH_DEMAND_MS = 120_000L
    const val COOLDOWN_NOT_FOUND_MS = 900_000L
    const val COOLDOWN_PERMISSION_OR_NOT_FOUND_MS = 900_000L
    const val MIN_OUTPUT_TOKENS = 8192

    const val FRIENDLY_HIGH_DEMAND_MESSAGE_PT =
        "Os servidores da IA do Google estão sobrecarregados no momento. Tente novamente em alguns instantes."
    const val FRIENDLY_INVALID_KEY_MESSAGE_PT =
        "Chave da API Gemini inválida ou expirada. Confira sua Chave API Gemini no Perfil."
    const val FRIENDLY_MISSING_KEY_MESSAGE_PT =
        "Configure sua Chave API Gemini no Perfil para usar este recurso."

    internal val modelCooldownUntilMs = ConcurrentHashMap<String, Long>()

    @Volatile
    internal var clockMsProvider: () -> Long = { System.currentTimeMillis() }

    data class GroundingChunk(
        val title: String = "",
        val webUri: String = "",
        val mapsUri: String = "",
        val placeId: String = ""
    ) {
        val bestUri: String
            get() = mapsUri.ifBlank { webUri }

        val uri: String
            get() = bestUri

        val sourceType: String
            get() = if (mapsUri.isNotBlank() || placeId.isNotBlank()) "maps" else "web"
    }

    data class GeminiHttpResult(
        val isSuccess: Boolean,
        val statusCode: Int,
        val responseBody: String = "",
        val errorBody: String = "",
        val rawErrorMessage: String = "",
        val userFriendlyErrorMessage: String = "",
        val usedModel: String = GEMINI_MODEL,
        val didFallbackRetry: Boolean = false,
        val isHighDemandError: Boolean = false,
        val attemptsCount: Int = 1,
        val triedModels: List<String> = listOf(usedModel),
        val groundingChunks: List<GroundingChunk> = emptyList()
    ) {
        val modelUsed: String
            get() = usedModel
    }

    internal fun interface AttemptExecutor {
        fun execute(
            apiKey: String,
            model: String,
            requestJsonBody: String,
            connectTimeoutMs: Int,
            readTimeoutMs: Int
        ): GeminiHttpResult
    }

    internal fun clearCooldownsForTesting() {
        modelCooldownUntilMs.clear()
        clockMsProvider = { System.currentTimeMillis() }
    }

    internal fun getCooldownUntilMs(model: String): Long = modelCooldownUntilMs[model] ?: 0L

    fun isModelInCooldown(model: String, nowMs: Long = clockMsProvider()): Boolean {
        return (modelCooldownUntilMs[model] ?: 0L) > nowMs
    }

    fun isPlaceholderOrBlankKey(apiKey: String): Boolean {
        val clean = apiKey.trim()
        return clean.isBlank() ||
            clean.equals("MY_GEMINI_API_KEY", ignoreCase = true) ||
            clean.equals("YOUR_API_KEY", ignoreCase = true) ||
            clean.equals("YOUR_GEMINI_API_KEY", ignoreCase = true) ||
            clean.startsWith("PLACEHOLDER", ignoreCase = true)
    }

    fun isDefinitiveInvalidKeyError(
        statusCode: Int,
        errorBody: String = "",
        errorMessage: String = ""
    ): Boolean {
        if (statusCode == 401) return true
        val combined = "$errorBody $errorMessage".lowercase(Locale.ROOT)
        return combined.contains("api_key_invalid") ||
            combined.contains("api key not valid") ||
            combined.contains("api key expired") ||
            combined.contains("invalid api key")
    }

    fun isHighDemandOrRateLimit(
        statusCode: Int,
        errorBody: String = "",
        errorMessage: String = ""
    ): Boolean {
        if (statusCode in setOf(408, 429, 500, 502, 503, 504)) return true
        val combined = "$errorBody $errorMessage".lowercase(Locale.ROOT)
        return combined.contains("high demand") ||
            combined.contains("overloaded") ||
            combined.contains("resource exhausted") ||
            combined.contains("quota") ||
            combined.contains("unavailable") ||
            combined.contains("try again") ||
            combined.contains("rate limit") ||
            combined.contains("too many requests") ||
            combined.contains("timeout") ||
            combined.contains("timed out")
    }

    internal fun isNotFoundError(
        statusCode: Int,
        errorBody: String = "",
        errorMessage: String = ""
    ): Boolean {
        if (statusCode == 404) return true
        val combined = "$errorBody $errorMessage".lowercase(Locale.ROOT)
        return combined.contains("not found") || combined.contains("is not supported for generatecontent")
    }

    internal fun isModelPermissionOrBillingError(
        statusCode: Int,
        errorBody: String = "",
        errorMessage: String = ""
    ): Boolean {
        if (isDefinitiveInvalidKeyError(statusCode, errorBody, errorMessage)) return false
        if (statusCode == 403) return true
        val combined = "$errorBody $errorMessage".lowercase(Locale.ROOT)
        return combined.contains("permission_denied") ||
            combined.contains("permission denied") ||
            combined.contains("billing") ||
            combined.contains("paid tier") ||
            combined.contains("not authorized to use model")
    }

    internal fun shouldAdvanceCascade(
        statusCode: Int,
        errorBody: String = "",
        errorMessage: String = "",
        isEmptyUsableResponse: Boolean = false
    ): Boolean {
        if (isDefinitiveInvalidKeyError(statusCode, errorBody, errorMessage)) {
            return false
        }
        if (isEmptyUsableResponse) return true
        if (statusCode == 0) return true
        if (statusCode in setOf(403, 404, 408, 429, 500, 502, 503, 504)) return true
        if (isHighDemandOrRateLimit(statusCode, errorBody, errorMessage)) return true
        if (isNotFoundError(statusCode, errorBody, errorMessage)) return true
        if (isModelPermissionOrBillingError(statusCode, errorBody, errorMessage)) return true

        val combined = "$errorBody $errorMessage".lowercase(Locale.ROOT)
        if (statusCode == 400) {
            return combined.contains("google_search") ||
                combined.contains("google_maps") ||
                combined.contains("grounding") ||
                combined.contains("tool") ||
                combined.contains("billing") ||
                combined.contains("model") ||
                combined.contains("not supported") ||
                combined.contains("response_mime_type") ||
                combined.contains("responsemimetype")
        }
        return false
    }

    private fun recordCooldownForFailure(
        model: String,
        statusCode: Int,
        errorBody: String,
        rawErrorMessage: String,
        isEmptyUsableResponse: Boolean,
        nowMs: Long
    ) {
        when {
            isNotFoundError(statusCode, errorBody, rawErrorMessage) ||
                isModelPermissionOrBillingError(statusCode, errorBody, rawErrorMessage) -> {
                modelCooldownUntilMs[model] = nowMs + COOLDOWN_PERMISSION_OR_NOT_FOUND_MS
            }
            isHighDemandOrRateLimit(statusCode, errorBody, rawErrorMessage) ||
                statusCode == 0 ||
                isEmptyUsableResponse -> {
                modelCooldownUntilMs[model] = nowMs + COOLDOWN_HIGH_DEMAND_MS
            }
        }
    }

    fun cascadeForTier(tier: GeminiTaskTier): List<String> {
        return when (tier) {
            GeminiTaskTier.COMPLEX -> GEMINI_COMPLEX_CASCADE
            GeminiTaskTier.FAST -> GEMINI_FAST_CASCADE
        }
    }

    internal fun buildOrderedModels(
        tier: GeminiTaskTier = GeminiTaskTier.FAST,
        primaryModel: String? = null,
        fallbackModel: String? = null,
        nowMs: Long = clockMsProvider()
    ): List<String> {
        val baseCascade = cascadeForTier(tier)
        val defaultPrimaryForFast = GEMINI_MODEL
        val defaultFallbackForFast = GEMINI_FALLBACK_MODEL

        val baseOrder = buildList {
            val customPrimary = primaryModel?.trim().orEmpty()
            val customFallback = fallbackModel?.trim().orEmpty()

            // Se o chamador especificou um primaryModel customizado (ou se for FAST padrão),
            // respeitamos a prioridade solicitada sem poluir o tier COMPLEX quando os defaults são passados.
            val useTierDefaultOrder = tier == GeminiTaskTier.COMPLEX &&
                (customPrimary.isBlank() || customPrimary == defaultPrimaryForFast || customPrimary == GEMINI_COMPLEX_MODEL) &&
                (customFallback.isBlank() || customFallback == defaultFallbackForFast)

            if (!useTierDefaultOrder) {
                if (customPrimary.isNotBlank()) add(customPrimary)
                if (customFallback.isNotBlank() && customFallback !in this) add(customFallback)
            }
            baseCascade.forEach { m ->
                if (m !in this) add(m)
            }
        }
        val ready = baseOrder.filter { (modelCooldownUntilMs[it] ?: 0L) <= nowMs }
        val cooling = baseOrder.filter { (modelCooldownUntilMs[it] ?: 0L) > nowMs }
        return ready + cooling
    }

    fun hasMultimodalAttachment(requestJsonBody: String): Boolean {
        return requestJsonBody.contains("\"inline_data\"") ||
            requestJsonBody.contains("\"inlineData\"") ||
            requestJsonBody.contains("\"file_data\"") ||
            requestJsonBody.contains("\"fileData\"")
    }

    fun resolveReadTimeoutMs(requestJsonBody: String, requestedReadTimeoutMs: Int? = null): Int {
        if (requestedReadTimeoutMs != null && requestedReadTimeoutMs > 0) {
            return requestedReadTimeoutMs
        }
        return if (hasMultimodalAttachment(requestJsonBody)) {
            DEFAULT_MEDIA_READ_TIMEOUT_MS
        } else {
            DEFAULT_TEXT_READ_TIMEOUT_MS
        }
    }

    /**
     * Garante `maxOutputTokens >= 8192` e NUNCA envia `responseMimeType = "application/json"`
     * na mesma chamada que contenha `tools` (`google_maps` ou `google_search`), evitando HTTP 400.
     */
    fun ensureMinimumMaxOutputTokens(requestJsonBody: String): String {
        return runCatching {
            val root = JSONObject(requestJsonBody)
            val hasTools = root.optJSONArray("tools")?.let { it.length() > 0 } == true
            val genConfig = root.optJSONObject("generationConfig")
            if (genConfig == null) {
                root.put("generationConfig", JSONObject().put("maxOutputTokens", MIN_OUTPUT_TOKENS))
                return@runCatching root.toString()
            }
            val currentMax = genConfig.optInt("maxOutputTokens", 0)
            if (currentMax < MIN_OUTPUT_TOKENS) {
                genConfig.put("maxOutputTokens", MIN_OUTPUT_TOKENS)
            }
            if (hasTools) {
                genConfig.remove("responseMimeType")
                genConfig.remove("response_mime_type")
            }
            root.put("generationConfig", genConfig)
            root.toString()
        }.getOrDefault(requestJsonBody)
    }

    fun extractGeminiErrorMessage(errBody: String, statusCode: Int): String {
        return runCatching {
            val msg = JSONObject(errBody).optJSONObject("error")?.optString("message").orEmpty().trim()
            msg.ifBlank { "Falha na comunicação com a API Gemini ($statusCode)" }
        }.getOrDefault("Falha na comunicação com a API Gemini ($statusCode)")
    }

    /**
     * Extrai os metadados de Grounding (`google_search` e `google_maps`) de
     * `candidates[0].groundingMetadata.groundingChunks`.
     */
    fun extractGroundingChunks(responseBody: String): List<GroundingChunk> {
        if (responseBody.isBlank()) return emptyList()
        return runCatching {
            val root = JSONObject(responseBody)
            val candidates = root.optJSONArray("candidates") ?: return emptyList()
            if (candidates.length() == 0) return emptyList()
            val candidate0 = candidates.optJSONObject(0) ?: return emptyList()
            val metadata = candidate0.optJSONObject("groundingMetadata")
                ?: candidate0.optJSONObject("grounding_metadata")
                ?: return emptyList()
            val chunksArr = metadata.optJSONArray("groundingChunks")
                ?: metadata.optJSONArray("grounding_chunks")
                ?: return emptyList()

            buildList {
                for (i in 0 until chunksArr.length()) {
                    val chunkObj = chunksArr.optJSONObject(i) ?: continue
                    val webObj = chunkObj.optJSONObject("web")
                    val mapsObj = chunkObj.optJSONObject("maps")
                        ?: chunkObj.optJSONObject("retrievedContext")

                    val title = listOf(
                        mapsObj?.optString("title").orEmpty().trim(),
                        webObj?.optString("title").orEmpty().trim()
                    ).firstOrNull { it.isNotBlank() }.orEmpty()

                    val webUri = webObj?.optString("uri").orEmpty().trim()
                    val mapsUri = mapsObj?.optString("uri").orEmpty().trim()
                    val placeId = mapsObj?.optString("placeId").orEmpty().trim()
                        .ifBlank { mapsObj?.optString("place_id").orEmpty().trim() }

                    if (title.isNotBlank() || webUri.isNotBlank() || mapsUri.isNotBlank() || placeId.isNotBlank()) {
                        add(
                            GroundingChunk(
                                title = title,
                                webUri = webUri,
                                mapsUri = mapsUri,
                                placeId = placeId
                            )
                        )
                    }
                }
            }
        }.getOrDefault(emptyList())
    }

    /**
     * Extrai APENAS blocos de texto visível (ignorando blocos `thought: true`).
     * Usado para validar se uma resposta HTTP 200 possui conteúdo final utilizável.
     */
    fun extractVisibleResponseTextOnly(responseBody: String): String {
        if (responseBody.isBlank()) return ""
        return runCatching {
            val root = JSONObject(responseBody)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: return ""
            buildString {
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
        }.getOrDefault("")
    }

    fun extractResponseText(responseBody: String): String {
        if (responseBody.isBlank()) return ""
        val visible = extractVisibleResponseTextOnly(responseBody)
        if (visible.isNotBlank()) return visible
        return runCatching {
            val root = JSONObject(responseBody)
            val candidates = root.optJSONArray("candidates") ?: return ""
            if (candidates.length() == 0) return ""
            val parts = candidates.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?: return ""
            (0 until parts.length())
                .reversed()
                .asSequence()
                .mapNotNull { idx -> parts.optJSONObject(idx)?.optString("text", "")?.trim() }
                .firstOrNull { it.isNotBlank() }
                .orEmpty()
        }.getOrDefault("")
    }

    fun toFriendlyPortugueseError(
        statusCode: Int,
        errorBody: String,
        rawErrorMessage: String
    ): String {
        if (isDefinitiveInvalidKeyError(statusCode, errorBody, rawErrorMessage)) {
            return FRIENDLY_INVALID_KEY_MESSAGE_PT
        }
        if (isHighDemandOrRateLimit(statusCode, errorBody, rawErrorMessage)) {
            return FRIENDLY_HIGH_DEMAND_MESSAGE_PT
        }
        val lower = "$errorBody $rawErrorMessage".lowercase(Locale.ROOT)
        return when {
            statusCode == 403 || lower.contains("permission_denied") || lower.contains("permission denied") ->
                "Sem permissão para acessar este recurso da API Gemini. Verifique sua chave ou faturamento."
            statusCode == 404 || lower.contains("not found") ->
                FRIENDLY_HIGH_DEMAND_MESSAGE_PT
            statusCode == 400 ->
                "Não foi possível processar o pedido na API Gemini. Verifique os dados enviados e tente novamente."
            statusCode >= 500 ->
                FRIENDLY_HIGH_DEMAND_MESSAGE_PT
            rawErrorMessage.isNotBlank() && !looksLikeRawEnglishError(rawErrorMessage) ->
                rawErrorMessage
            else ->
                FRIENDLY_HIGH_DEMAND_MESSAGE_PT
        }
    }

    private fun looksLikeRawEnglishError(message: String): Boolean {
        val lower = message.lowercase(Locale.ROOT)
        return lower.contains("high demand") ||
            lower.contains("overloaded") ||
            lower.contains("quota") ||
            lower.contains("resource exhausted") ||
            lower.contains("internal error") ||
            lower.contains("unavailable") ||
            lower.contains("try again") ||
            lower.contains("not found") ||
            lower.contains("bad request") ||
            lower.contains("permission") ||
            lower.contains("invalid argument") ||
            lower.contains("timed out") ||
            lower.contains("timeout") ||
            lower.startsWith("{")
    }

    suspend fun generateContent(
        apiKey: String,
        requestJsonBody: String,
        tier: GeminiTaskTier = GeminiTaskTier.FAST,
        primaryModel: String = if (tier == GeminiTaskTier.COMPLEX) GEMINI_COMPLEX_MODEL else GEMINI_MODEL,
        fallbackModel: String = if (tier == GeminiTaskTier.COMPLEX) GEMINI_MODEL else GEMINI_FALLBACK_MODEL,
        connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int? = null
    ): GeminiHttpResult = generateContentInternal(
        apiKey = apiKey,
        requestJsonBody = requestJsonBody,
        tier = tier,
        primaryModel = primaryModel,
        fallbackModel = fallbackModel,
        connectTimeoutMs = connectTimeoutMs,
        readTimeoutMs = readTimeoutMs,
        attemptExecutor = defaultHttpAttemptExecutor,
        delayBetweenModelsFn = { delay(RETRY_DELAY_MS) }
    )

    internal suspend fun generateContentInternal(
        apiKey: String,
        requestJsonBody: String,
        tier: GeminiTaskTier = GeminiTaskTier.FAST,
        primaryModel: String = if (tier == GeminiTaskTier.COMPLEX) GEMINI_COMPLEX_MODEL else GEMINI_MODEL,
        fallbackModel: String = if (tier == GeminiTaskTier.COMPLEX) GEMINI_MODEL else GEMINI_FALLBACK_MODEL,
        connectTimeoutMs: Int = DEFAULT_CONNECT_TIMEOUT_MS,
        readTimeoutMs: Int? = null,
        attemptExecutor: AttemptExecutor,
        delayBetweenModelsFn: suspend () -> Unit = { delay(RETRY_DELAY_MS) }
    ): GeminiHttpResult = withContext(Dispatchers.IO) {
        val cleanKey = apiKey.trim()
        if (isPlaceholderOrBlankKey(cleanKey)) {
            return@withContext GeminiHttpResult(
                isSuccess = false,
                statusCode = 401,
                rawErrorMessage = "Chave da API Gemini não configurada.",
                userFriendlyErrorMessage = FRIENDLY_MISSING_KEY_MESSAGE_PT,
                usedModel = primaryModel,
                attemptsCount = 0,
                triedModels = emptyList()
            )
        }

        val normalizedBody = ensureMinimumMaxOutputTokens(requestJsonBody)
        val effectiveReadTimeout = resolveReadTimeoutMs(normalizedBody, readTimeoutMs)
        val modelsToTry = buildOrderedModels(
            tier = tier,
            primaryModel = primaryModel,
            fallbackModel = fallbackModel,
            nowMs = clockMsProvider()
        )

        val triedModels = mutableListOf<String>()
        var lastFailure: GeminiHttpResult? = null
        var sawHighDemandFailure = false

        for ((index, model) in modelsToTry.withIndex()) {
            if (index > 0) {
                delayBetweenModelsFn()
            }
            triedModels.add(model)

            val rawAttempt = try {
                attemptExecutor.execute(
                    apiKey = cleanKey,
                    model = model,
                    requestJsonBody = normalizedBody,
                    connectTimeoutMs = connectTimeoutMs,
                    readTimeoutMs = effectiveReadTimeout
                )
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
            } catch (e: InterruptedIOException) {
                GeminiHttpResult(
                    isSuccess = false,
                    statusCode = 504,
                    rawErrorMessage = e.localizedMessage ?: "InterruptedIO",
                    userFriendlyErrorMessage = FRIENDLY_HIGH_DEMAND_MESSAGE_PT,
                    usedModel = model,
                    isHighDemandError = true
                )
            } catch (e: IOException) {
                val msg = e.localizedMessage.orEmpty()
                GeminiHttpResult(
                    isSuccess = false,
                    statusCode = 0,
                    rawErrorMessage = msg,
                    userFriendlyErrorMessage = FRIENDLY_HIGH_DEMAND_MESSAGE_PT,
                    usedModel = model,
                    isHighDemandError = true
                )
            } catch (e: Exception) {
                val msg = e.localizedMessage.orEmpty()
                GeminiHttpResult(
                    isSuccess = false,
                    statusCode = 0,
                    rawErrorMessage = msg,
                    userFriendlyErrorMessage = FRIENDLY_HIGH_DEMAND_MESSAGE_PT,
                    usedModel = model,
                    isHighDemandError = isHighDemandOrRateLimit(0, msg, msg)
                )
            }

            if (rawAttempt.isSuccess) {
                val visibleText = extractVisibleResponseTextOnly(rawAttempt.responseBody)
                if (visibleText.isNotBlank()) {
                    modelCooldownUntilMs.remove(model)
                    val chunks = if (rawAttempt.groundingChunks.isNotEmpty()) {
                        rawAttempt.groundingChunks
                    } else {
                        extractGroundingChunks(rawAttempt.responseBody)
                    }
                    return@withContext rawAttempt.copy(
                        usedModel = model,
                        didFallbackRetry = index > 0,
                        attemptsCount = triedModels.size,
                        triedModels = triedModels.toList(),
                        groundingChunks = chunks
                    )
                }

                // 200 OK sem texto utilizável após filtrar blocos thought: true -> avança na cascata
                val emptyResult = GeminiHttpResult(
                    isSuccess = false,
                    statusCode = rawAttempt.statusCode,
                    responseBody = rawAttempt.responseBody,
                    rawErrorMessage = "Resposta vazia sem texto utilizável após filtrar thinking tokens.",
                    userFriendlyErrorMessage = FRIENDLY_HIGH_DEMAND_MESSAGE_PT,
                    usedModel = model,
                    didFallbackRetry = index > 0,
                    isHighDemandError = true
                )
                sawHighDemandFailure = true
                recordCooldownForFailure(
                    model = model,
                    statusCode = rawAttempt.statusCode,
                    errorBody = "",
                    rawErrorMessage = emptyResult.rawErrorMessage,
                    isEmptyUsableResponse = true,
                    nowMs = clockMsProvider()
                )
                lastFailure = emptyResult
                continue
            }

            if (isDefinitiveInvalidKeyError(rawAttempt.statusCode, rawAttempt.errorBody, rawAttempt.rawErrorMessage)) {
                return@withContext rawAttempt.copy(
                    usedModel = model,
                    userFriendlyErrorMessage = FRIENDLY_INVALID_KEY_MESSAGE_PT,
                    didFallbackRetry = index > 0,
                    isHighDemandError = false,
                    attemptsCount = triedModels.size,
                    triedModels = triedModels.toList()
                )
            }

            if (rawAttempt.isHighDemandError || isHighDemandOrRateLimit(
                    rawAttempt.statusCode,
                    rawAttempt.errorBody,
                    rawAttempt.rawErrorMessage
                )
            ) {
                sawHighDemandFailure = true
            }

            recordCooldownForFailure(
                model = model,
                statusCode = rawAttempt.statusCode,
                errorBody = rawAttempt.errorBody,
                rawErrorMessage = rawAttempt.rawErrorMessage,
                isEmptyUsableResponse = false,
                nowMs = clockMsProvider()
            )
            lastFailure = rawAttempt

            val advance = shouldAdvanceCascade(
                statusCode = rawAttempt.statusCode,
                errorBody = rawAttempt.errorBody,
                errorMessage = rawAttempt.rawErrorMessage,
                isEmptyUsableResponse = false
            )
            if (!advance) {
                return@withContext rawAttempt.copy(
                    usedModel = model,
                    didFallbackRetry = index > 0,
                    attemptsCount = triedModels.size,
                    triedModels = triedModels.toList()
                )
            }
        }

        val finalFailure = lastFailure ?: GeminiHttpResult(
            isSuccess = false,
            statusCode = 503,
            rawErrorMessage = "All cascade models failed",
            userFriendlyErrorMessage = FRIENDLY_HIGH_DEMAND_MESSAGE_PT,
            usedModel = triedModels.lastOrNull() ?: primaryModel,
            isHighDemandError = true
        )
        val friendlyFinal = if (sawHighDemandFailure || finalFailure.isHighDemandError) {
            FRIENDLY_HIGH_DEMAND_MESSAGE_PT
        } else {
            finalFailure.userFriendlyErrorMessage.ifBlank { FRIENDLY_HIGH_DEMAND_MESSAGE_PT }
        }
        return@withContext finalFailure.copy(
            isSuccess = false,
            userFriendlyErrorMessage = friendlyFinal,
            didFallbackRetry = triedModels.size > 1,
            isHighDemandError = sawHighDemandFailure || finalFailure.isHighDemandError,
            attemptsCount = triedModels.size,
            triedModels = triedModels.toList()
        )
    }

    private val defaultHttpAttemptExecutor = AttemptExecutor { apiKey, model, requestJsonBody, connectTimeoutMs, readTimeoutMs ->
        executeSingleHttpAttempt(
            apiKey = apiKey,
            model = model,
            requestJsonBody = requestJsonBody,
            connectTimeoutMs = connectTimeoutMs,
            readTimeoutMs = readTimeoutMs
        )
    }

    private fun executeSingleHttpAttempt(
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
                    usedModel = model,
                    groundingChunks = extractGroundingChunks(body)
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
        } catch (e: InterruptedIOException) {
            GeminiHttpResult(
                isSuccess = false,
                statusCode = 504,
                rawErrorMessage = e.localizedMessage ?: "InterruptedIO",
                userFriendlyErrorMessage = FRIENDLY_HIGH_DEMAND_MESSAGE_PT,
                usedModel = model,
                isHighDemandError = true
            )
        } catch (e: IOException) {
            val msg = e.localizedMessage.orEmpty()
            GeminiHttpResult(
                isSuccess = false,
                statusCode = 0,
                rawErrorMessage = msg,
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
