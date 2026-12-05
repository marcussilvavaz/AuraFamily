package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Locale

data class QuoteFetchResult(
    val updatedPricesByAssetId: Map<String, Double>,
    val updatedTickers: List<String>,
    val skippedManualCount: Int,
    val failedTickers: List<String>,
    val fromCache: Boolean,
    val statusMessage: String
)

data class DiscoveredDividendSuggestion(
    val ticker: String,
    val assetName: String,
    val dividendType: String,
    val amountPerUnitBrl: Double,
    val estimatedTotalBrl: Double,
    val exDateBr: String,
    val paymentDateBr: String,
    val notes: String = ""
)

sealed interface DividendDiscoveryOutcome {
    data class Success(
        val suggestions: List<DiscoveredDividendSuggestion>,
        val summaryNote: String
    ) : DividendDiscoveryOutcome

    data class GroundingUnavailable(
        val message: String
    ) : DividendDiscoveryOutcome

    data class Error(
        val message: String
    ) : DividendDiscoveryOutcome
}

object InvestmentMarketAndAiService {

    private const val PREFS_NAME = "omni_investments_quote_cache"
    private const val KEY_LAST_BATCH_FETCH_MS = "last_batch_quote_fetch_ms"
    private const val KEY_PRICE_MAP_JSON = "cached_prices_by_ticker_json"
    private const val CACHE_TTL_MS = 20L * 60L * 1000L // 20 minutos

    fun normalizeSymbolForYahoo(ticker: String, assetClass: String): String? {
        val clean = ticker.trim().uppercase(Locale.ROOT).replace(" ", "")
        if (clean.isBlank()) return null
        return when (InvestmentClass.normalizeClass(assetClass)) {
            InvestmentClass.RENDA_FIXA -> null
            InvestmentClass.CRIPTO -> {
                val base = clean.removeSuffix("-BRL").removeSuffix("-USD")
                "$base-BRL"
            }
            else -> {
                if (clean.endsWith(".SA")) clean else "$clean.SA"
            }
        }
    }

    /**
     * Atualiza cotações gratuitas apenas ao abrir a aba (respeitando cache de 20 min)
     * ou sob demanda quando forceRefresh = true. Nunca roda em background.
     */
    suspend fun fetchQuotesIfNeeded(
        context: Context,
        assets: List<InvestmentAsset>,
        forceRefresh: Boolean
    ): QuoteFetchResult = withContext(Dispatchers.IO) {
        val quotable = assets.filter {
            it.quantity > 0.0 &&
                !it.manualPriceOverride &&
                InvestmentClass.supportsAutoB3Quote(it.assetClass) &&
                it.ticker.isNotBlank()
        }
        val skippedManual = assets.count { it.manualPriceOverride || !InvestmentClass.supportsAutoB3Quote(it.assetClass) }
        if (quotable.isEmpty()) {
            return@withContext QuoteFetchResult(
                updatedPricesByAssetId = emptyMap(),
                updatedTickers = emptyList(),
                skippedManualCount = skippedManual,
                failedTickers = emptyList(),
                fromCache = true,
                statusMessage = "Nenhum ativo de renda variável automático para atualizar."
            )
        }

        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val now = System.currentTimeMillis()
        val lastFetch = prefs.getLong(KEY_LAST_BATCH_FETCH_MS, 0L)
        val cachedMap = readCachedTickerPrices(prefs)

        if (!forceRefresh && lastFetch > 0L && (now - lastFetch) < CACHE_TTL_MS) {
            val cachedUpdates = mutableMapOf<String, Double>()
            quotable.forEach { asset ->
                val key = asset.ticker.trim().uppercase(Locale.ROOT)
                val cachedPrice = cachedMap[key]
                if (cachedPrice != null && cachedPrice > 0.0) {
                    cachedUpdates[asset.id] = cachedPrice
                }
            }
            val minsAgo = ((now - lastFetch) / 60000L).coerceAtLeast(1L)
            return@withContext QuoteFetchResult(
                updatedPricesByAssetId = cachedUpdates,
                updatedTickers = cachedUpdates.keys.mapNotNull { id -> quotable.firstOrNull { it.id == id }?.ticker },
                skippedManualCount = skippedManual,
                failedTickers = emptyList(),
                fromCache = true,
                statusMessage = "Cotações em cache (atualizadas há ${minsAgo} min)."
            )
        }

        val fetchedByTicker = mutableMapOf<String, Double>()
        val failedTickers = mutableListOf<String>()

        val distinctPairs = quotable
            .map { it.ticker.trim().uppercase(Locale.ROOT) to InvestmentClass.normalizeClass(it.assetClass) }
            .distinctBy { it.first }

        for ((cleanTicker, assetClass) in distinctPairs) {
            val price = fetchSingleFreeQuote(cleanTicker, assetClass)
            if (price != null && price > 0.0) {
                fetchedByTicker[cleanTicker] = PortfolioMetricsEngine.round2(price)
            } else {
                failedTickers.add(cleanTicker)
            }
        }

        if (fetchedByTicker.isNotEmpty()) {
            val mergedCache = cachedMap.toMutableMap().apply { putAll(fetchedByTicker) }
            saveCachedTickerPrices(prefs, mergedCache, now)
        }

        val updatesByAssetId = mutableMapOf<String, Double>()
        val updatedTickers = mutableListOf<String>()
        quotable.forEach { asset ->
            val cleanTicker = asset.ticker.trim().uppercase(Locale.ROOT)
            val newPrice = fetchedByTicker[cleanTicker]
            if (newPrice != null && newPrice > 0.0) {
                updatesByAssetId[asset.id] = newPrice
                updatedTickers.add(cleanTicker)
            }
        }

        val msg = when {
            updatesByAssetId.isNotEmpty() && failedTickers.isEmpty() ->
                "Cotações B3/Cripto atualizadas (${updatedTickers.distinct().size} ativo(s))."
            updatesByAssetId.isNotEmpty() ->
                "Atualizado(s) ${updatedTickers.distinct().size} ativo(s); indisponível para: ${failedTickers.joinToString(", ")} (edite manualmente se desejar)."
            else ->
                "Não foi possível consultar as cotações gratuitas agora. Você pode editar o preço manualmente em qualquer ativo."
        }

        QuoteFetchResult(
            updatedPricesByAssetId = updatesByAssetId,
            updatedTickers = updatedTickers.distinct(),
            skippedManualCount = skippedManual,
            failedTickers = failedTickers,
            fromCache = false,
            statusMessage = msg
        )
    }

    private fun fetchSingleFreeQuote(cleanTicker: String, assetClass: String): Double? {
        // 1. Yahoo Finance v8 Chart endpoint (sem chave, cobre .SA e cripto -BRL)
        val yahooSymbol = normalizeSymbolForYahoo(cleanTicker, assetClass)
        if (!yahooSymbol.isNullOrBlank()) {
            val yahooPrice = queryYahooChartPrice(yahooSymbol)
            if (yahooPrice != null && yahooPrice > 0.0) return yahooPrice
        }
        // 2. Fallback Brapi free endpoint para tickers B3 sem sufixo
        if (assetClass != InvestmentClass.CRIPTO && assetClass != InvestmentClass.RENDA_FIXA) {
            val brapiPrice = queryBrapiFreePrice(cleanTicker.removeSuffix(".SA"))
            if (brapiPrice != null && brapiPrice > 0.0) return brapiPrice
        }
        return null
    }

    private fun queryYahooChartPrice(symbol: String): Double? {
        return runCatching {
            val encoded = URLEncoder.encode(symbol, "UTF-8")
            val url = URL("https://query1.finance.yahoo.com/v8/finance/chart/$encoded?interval=1d&range=1d")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("User-Agent", "Mozilla/5.0 (Android; OmniFinance)")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val root = JSONObject(body)
            val resultArr = root.optJSONObject("chart")?.optJSONArray("result") ?: return@runCatching null
            val first = resultArr.optJSONObject(0) ?: return@runCatching null
            val meta = first.optJSONObject("meta")
            val marketPrice = meta?.optDouble("regularMarketPrice", 0.0) ?: 0.0
            if (!marketPrice.isNaN() && marketPrice > 0.0) return@runCatching marketPrice
            val prevClose = meta?.optDouble("chartPreviousClose", 0.0) ?: 0.0
            if (!prevClose.isNaN() && prevClose > 0.0) prevClose else null
        }.getOrNull()
    }

    private fun queryBrapiFreePrice(b3Ticker: String): Double? {
        return runCatching {
            val encoded = URLEncoder.encode(b3Ticker.trim().uppercase(Locale.ROOT), "UTF-8")
            val url = URL("https://brapi.dev/api/quote/$encoded?fundamental=false")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 7000
                readTimeout = 7000
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            if (code !in 200..299) {
                conn.disconnect()
                return@runCatching null
            }
            val body = conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
            conn.disconnect()
            val results = JSONObject(body).optJSONArray("results") ?: return@runCatching null
            val first = results.optJSONObject(0) ?: return@runCatching null
            val price = first.optDouble("regularMarketPrice", 0.0)
            if (!price.isNaN() && price > 0.0) price else null
        }.getOrNull()
    }

    /**
     * Busca sob demanda avisos recentes/anunciados de proventos (dividendos, JCP, rendimentos FII)
     * usando a chave Gemini do Perfil + Google Search Grounding via GeminiResilientClient,
     * com fallback limpo para consulta sem busca web caso o plano não suporte `google_search`.
     * Nunca é executada em background.
     */
    suspend fun discoverAnnouncedDividendsOnDemand(
        context: Context,
        assets: List<InvestmentAsset>,
        useGoogleSearchGrounding: Boolean = true
    ): DividendDiscoveryOutcome = withContext(Dispatchers.IO) {
        val targetAssets = assets.filter {
            it.quantity > 0.0 &&
                it.ticker.isNotBlank() &&
                InvestmentClass.normalizeClass(it.assetClass) != InvestmentClass.CRIPTO &&
                InvestmentClass.normalizeClass(it.assetClass) != InvestmentClass.RENDA_FIXA
        }
        if (targetAssets.isEmpty()) {
            return@withContext DividendDiscoveryOutcome.Error(
                "Cadastre ao menos uma Ação, FII ou ETF/BDR com quantidade > 0 para buscar avisos de proventos."
            )
        }
        val apiKey = GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context).trim()
        if (apiKey.isBlank()) {
            return@withContext DividendDiscoveryOutcome.GroundingUnavailable(
                "Configure sua chave da API Gemini no Perfil para usar a busca automática com IA/Web. O cadastro manual abaixo continua disponível normalmente."
            )
        }

        discoverAnnouncedDividendsWithClient(
            apiKey = apiKey,
            targetAssets = targetAssets,
            useGoogleSearchGrounding = useGoogleSearchGrounding,
            allowFallbackWithoutGrounding = true,
            generateFn = { key, body ->
                GeminiResilientClient.generateContent(
                    apiKey = key,
                    requestJsonBody = body,
                    tier = GeminiTaskTier.FAST
                )
            }
        )
    }

    internal suspend fun discoverAnnouncedDividendsWithClient(
        apiKey: String,
        targetAssets: List<InvestmentAsset>,
        useGoogleSearchGrounding: Boolean,
        allowFallbackWithoutGrounding: Boolean = true,
        autoFallbackFromGrounding: Boolean = false,
        generateFn: suspend (apiKey: String, requestJsonBody: String) -> GeminiResilientClient.GeminiHttpResult
    ): DividendDiscoveryOutcome = withContext(Dispatchers.IO) {
        val todayBr = DateCalendarUtils.formatEpochDayPt(DateCalendarUtils.todayEpochDay())
        val portfolioLines = targetAssets.take(15).joinToString("\n") { asset ->
            "- ${asset.ticker.uppercase(Locale.ROOT)} (${asset.name.ifBlank { asset.ticker }}, classe ${asset.assetClass}, qtd=${asset.quantity})"
        }

        val prompt = if (useGoogleSearchGrounding) {
            """
                Você é um analista de mercado financeiro brasileiro (B3).
                Data de referência hoje: $todayBr.
                Pesquise no Google Search avisos de proventos (Dividendos, JCP ou Rendimentos de FIIs) anunciados recentemente, com Data-Com próxima ou com pagamento previsto a partir de hoje para os ativos abaixo da carteira:

                ATIVOS DA CARTEIRA:
                $portfolioLines

                IMPORTANTE SOBRE O FORMATO:
                Responda APENAS com um objeto JSON válido (sem markdown fora do JSON), nesta estrutura exata:
                {
                  "dividends": [
                    {
                      "ticker": "TICKER",
                      "assetName": "Nome do ativo",
                      "dividendType": "Dividendo | JCP | Rendimento FII",
                      "amountPerUnitBrl": 0.10,
                      "exDateBr": "DD/MM/AAAA",
                      "paymentDateBr": "DD/MM/AAAA",
                      "notes": "Breve observação do fato relevante/aviso"
                    }
                  ]
                }
                Regras:
                1) Inclua somente proventos reais encontrados na pesquisa web com data de pagamento futura ou deste mês/mês seguinte. Se não houver nenhum anúncio recente confirmado para um ativo, não invente valores.
                2) "amountPerUnitBrl" deve ser o valor unitário bruto em reais (número positivo).
                3) Caso não encontre proventos em aberto no momento, retorne {"dividends": []}.
            """.trimIndent()
        } else {
            """
                Você é um analista de mercado financeiro brasileiro (B3) operando no modo sem busca web ao vivo.
                Data de referência hoje: $todayBr.
                Com base no histórico recorrente típico e na periodicidade mensal/trimestral conhecida dos ativos abaixo, sugira APENAS prováveis proventos regulares previstos caso aplicável (ex.: FIIs pagadores mensais conhecidos), ou retorne lista vazia se não houver previsibilidade segura:

                ATIVOS DA CARTEIRA:
                $portfolioLines

                Responda APENAS com JSON válido nesta estrutura exata:
                {
                  "dividends": [
                    {
                      "ticker": "TICKER",
                      "assetName": "Nome do ativo",
                      "dividendType": "Dividendo | JCP | Rendimento FII",
                      "amountPerUnitBrl": 0.10,
                      "exDateBr": "DD/MM/AAAA",
                      "paymentDateBr": "DD/MM/AAAA",
                      "notes": "Estimativa de histórico sem busca web ao vivo — confirme no RI/B3"
                    }
                  ]
                }
            """.trimIndent()
        }

        try {
            val partsArray = JSONArray().put(JSONObject().put("text", prompt))
            val contentsArray = JSONArray().put(JSONObject().put("parts", partsArray))
            val generationConfig = JSONObject()
                .put("temperature", if (useGoogleSearchGrounding) 0.1 else 0.2)
                .put("maxOutputTokens", GeminiResilientClient.MIN_OUTPUT_TOKENS)
            // REGRA CRITICA: Nunca combinar responseMimeType = "application/json" com tools: [{"google_search": {}}]
            if (!useGoogleSearchGrounding) {
                generationConfig.put("responseMimeType", "application/json")
            }
            val bodyJson = JSONObject()
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)
            if (useGoogleSearchGrounding) {
                val toolsArray = JSONArray().put(JSONObject().put("google_search", JSONObject()))
                bodyJson.put("tools", toolsArray)
            }

            val httpResult = generateFn(apiKey, bodyJson.toString())
            if (!httpResult.isSuccess) {
                if (GeminiResilientClient.isDefinitiveInvalidKeyError(
                        httpResult.statusCode,
                        httpResult.errorBody,
                        httpResult.rawErrorMessage
                    )
                ) {
                    return@withContext DividendDiscoveryOutcome.Error(httpResult.userFriendlyErrorMessage)
                }

                val lowerErr = (httpResult.errorBody + " " + httpResult.rawErrorMessage).lowercase(Locale.ROOT)
                val isGroundingIssue = useGoogleSearchGrounding &&
                    httpResult.statusCode in setOf(400, 403, 429) && (
                        lowerErr.contains("grounding") ||
                            lowerErr.contains("google_search") ||
                            lowerErr.contains("tool") ||
                            lowerErr.contains("billing") ||
                            lowerErr.contains("search") ||
                            lowerErr.contains("quota") ||
                            lowerErr.contains("permission")
                        )

                if (isGroundingIssue && allowFallbackWithoutGrounding) {
                    return@withContext discoverAnnouncedDividendsWithClient(
                        apiKey = apiKey,
                        targetAssets = targetAssets,
                        useGoogleSearchGrounding = false,
                        allowFallbackWithoutGrounding = false,
                        autoFallbackFromGrounding = true,
                        generateFn = generateFn
                    )
                }

                return@withContext if (isGroundingIssue) {
                    DividendDiscoveryOutcome.GroundingUnavailable(
                        "Sua chave está no plano gratuito (Free Tier) ou sem busca Web ativa no Google AI Studio. Você pode lançar os avisos manualmente sem custo na agenda de proventos."
                    )
                } else {
                    DividendDiscoveryOutcome.Error(
                        httpResult.userFriendlyErrorMessage.ifBlank { GeminiResilientClient.FRIENDLY_HIGH_DEMAND_MESSAGE_PT }
                    )
                }
            }

            val suggestions = parseDiscoveredDividends(httpResult.responseBody, targetAssets)
            val note = when {
                suggestions.isEmpty() && autoFallbackFromGrounding ->
                    "Busca web indisponível no plano atual • Nenhum provento automático sugerido sem consulta ao vivo; lance manualmente se preferir."
                suggestions.isEmpty() ->
                    "Busca concluída: nenhum novo aviso de provento em aberto encontrado hoje para seus ativos."
                autoFallbackFromGrounding ->
                    "Busca web indisponível no plano atual • ${suggestions.size} sugestão(ões) por histórico sem web ao vivo. Confirme os valores antes de salvar."
                else ->
                    "${suggestions.size} aviso(s) encontrado(s). Confira os valores e toque em Confirmar para adicionar à sua Agenda."
            }
            DividendDiscoveryOutcome.Success(suggestions = suggestions, summaryNote = note)
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            DividendDiscoveryOutcome.Error(GeminiResilientClient.FRIENDLY_HIGH_DEMAND_MESSAGE_PT)
        }
    }

    private fun parseDiscoveredDividends(
        responseBody: String,
        targetAssets: List<InvestmentAsset>
    ): List<DiscoveredDividendSuggestion> {
        val text = GeminiResilientClient.extractResponseText(responseBody)
        if (text.isBlank()) return emptyList()
        val jsonSlice = extractJsonObjectSlice(text) ?: return emptyList()
        val root = runCatching { JSONObject(jsonSlice) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("dividends") ?: return emptyList()

        val assetByTicker = targetAssets.associateBy { it.ticker.trim().uppercase(Locale.ROOT) }
        val results = mutableListOf<DiscoveredDividendSuggestion>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val ticker = obj.optString("ticker", "").trim().uppercase(Locale.ROOT).removeSuffix(".SA")
            if (ticker.isBlank()) continue
            val matched = assetByTicker[ticker]
            val perUnit = obj.optDouble("amountPerUnitBrl", 0.0)
            if (perUnit.isNaN() || perUnit <= 0.0) continue
            val qty = matched?.quantity ?: 1.0
            val estTotal = PortfolioMetricsEngine.round2(perUnit * qty)
            results.add(
                DiscoveredDividendSuggestion(
                    ticker = ticker,
                    assetName = obj.optString("assetName", matched?.name ?: ticker).ifBlank { ticker },
                    dividendType = obj.optString("dividendType", "Dividendo").ifBlank { "Dividendo" },
                    amountPerUnitBrl = PortfolioMetricsEngine.round4(perUnit),
                    estimatedTotalBrl = estTotal,
                    exDateBr = obj.optString("exDateBr", "").trim(),
                    paymentDateBr = obj.optString("paymentDateBr", "").trim(),
                    notes = obj.optString("notes", "").trim()
                )
            )
        }
        return results
    }

    private fun extractJsonObjectSlice(raw: String): String? {
        val clean = raw.replace("```json", "").replace("```", "").trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        if (start < 0 || end <= start) return null
        return clean.substring(start, end + 1)
    }

    private fun readCachedTickerPrices(prefs: android.content.SharedPreferences): Map<String, Double> {
        val raw = prefs.getString(KEY_PRICE_MAP_JSON, null) ?: return emptyMap()
        return runCatching {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, Double>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val v = obj.optDouble(k, 0.0)
                if (!v.isNaN() && v > 0.0) result[k] = v
            }
            result
        }.getOrDefault(emptyMap())
    }

    private fun saveCachedTickerPrices(
        prefs: android.content.SharedPreferences,
        prices: Map<String, Double>,
        timestampMs: Long
    ) {
        val obj = JSONObject()
        prices.forEach { (k, v) -> obj.put(k, v) }
        prefs.edit()
            .putString(KEY_PRICE_MAP_JSON, obj.toString())
            .putLong(KEY_LAST_BATCH_FETCH_MS, timestampMs)
            .apply()
    }
}
