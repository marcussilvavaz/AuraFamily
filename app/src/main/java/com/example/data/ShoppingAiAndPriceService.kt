package com.example.data

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale
import java.util.UUID

data class ShoppingPriceQuote(
    val itemId: String,
    val itemTitle: String,
    val quotedPriceBrl: Double,
    val storeName: String = "",
    val offerUrl: String = "",
    val isEstimateWithoutWebSearch: Boolean = false
)

sealed interface PriceQuoteOutcome {
    data class Success(
        val quotes: Map<String, ShoppingPriceQuote>,
        val usedWebSearch: Boolean,
        val summaryNote: String = ""
    ) : PriceQuoteOutcome

    data class GroundingBillingOrQuotaError(
        val message: String,
        val statusCode: Int
    ) : PriceQuoteOutcome

    data class Error(
        val message: String
    ) : PriceQuoteOutcome
}

data class ReceiptExtractedItem(
    val id: String = "rc_" + UUID.randomUUID().toString().take(8),
    val productName: String = "",
    val quantity: String = "1 un",
    val unitPriceBrl: Double = 0.0,
    val totalPriceBrl: Double = 0.0,
    val category: String = ShoppingCategoryCatalog.MERCADO,
    val selected: Boolean = true
)

data class ReceiptExtractionResult(
    val storeName: String = "",
    val dateBr: String = DateCalendarUtils.formatEpochDayPt(DateCalendarUtils.todayEpochDay()),
    val dateEpochDay: Long = DateCalendarUtils.todayEpochDay(),
    val totalAmountBrl: Double = 0.0,
    val items: List<ReceiptExtractedItem> = emptyList()
)

object ShoppingAiAndPriceService {

    fun buildGoogleShoppingUrl(
        itemTitle: String,
        cityNeighborhood: String = ""
    ): String {
        val cleanTitle = itemTitle.trim().ifBlank { "supermercado" }
        val cleanCity = cityNeighborhood.trim()
        val query = if (cleanCity.isNotBlank()) "$cleanTitle $cleanCity" else cleanTitle
        val encoded = URLEncoder.encode(query, "UTF-8")
        return "https://www.google.com/search?tbm=shop&q=$encoded"
    }

    suspend fun quoteShoppingItems(
        context: Context,
        items: List<FamilyMuralItem>,
        cityNeighborhood: String,
        useGoogleSearchGrounding: Boolean = true
    ): PriceQuoteOutcome = withContext(Dispatchers.IO) {
        val targetItems = items.filter { it.title.isNotBlank() && !it.isNote }
        if (targetItems.isEmpty()) {
            return@withContext PriceQuoteOutcome.Error("Nenhum item na lista de compras para cotar.")
        }
        val apiKey = GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context).trim()
        if (apiKey.isBlank()) {
            return@withContext PriceQuoteOutcome.GroundingBillingOrQuotaError(
                message = "Configure sua chave da API Gemini no Perfil (ou Secrets) para pesquisar preços com IA. Enquanto isso, você pode abrir a busca gratuita no Google Shopping.",
                statusCode = 0
            )
        }
        quoteShoppingItemsWithClient(
            apiKey = apiKey,
            targetItems = targetItems,
            cityNeighborhood = cityNeighborhood,
            useGoogleSearchGrounding = useGoogleSearchGrounding,
            allowAutoFallbackWithoutGrounding = true,
            generateFn = { key, body ->
                GeminiResilientClient.generateContent(
                    apiKey = key,
                    requestJsonBody = body,
                    tier = GeminiTaskTier.FAST
                )
            }
        )
    }

    internal suspend fun quoteShoppingItemsWithClient(
        apiKey: String,
        targetItems: List<FamilyMuralItem>,
        cityNeighborhood: String,
        useGoogleSearchGrounding: Boolean,
        allowAutoFallbackWithoutGrounding: Boolean = true,
        autoFallbackFromGrounding: Boolean = false,
        generateFn: suspend (apiKey: String, requestJsonBody: String) -> GeminiResilientClient.GeminiHttpResult
    ): PriceQuoteOutcome = withContext(Dispatchers.IO) {
        val resolvedCity = cityNeighborhood.trim().ifBlank { "Rio de Janeiro - RJ" }
        val itemsJsonLines = targetItems.joinToString("\n") { item ->
            val cleanCat = ShoppingCategoryCatalog.normalizeCategory(item.category)
            """- {"id":"${item.id}","title":"${item.title.replace("\"", "'")}","quantity":"${item.quantity.ifBlank { "1 un" }}","category":"$cleanCat"}"""
        }

        val prompt = if (useGoogleSearchGrounding) {
            """
                Você é um assistente de compras doméstico no Brasil.
                Pesquise usando o Google Search preços reais e atuais (em Reais - BRL) em supermercados, hortifrútis, açougues, farmácias ou redes que atendam ou entreguem na região: "$resolvedCity".
                Analise TODOS os itens abaixo em uma única resposta e informe o preço UNITÁRIO mais representativo encontrado (em reais, número decimal positivo):

                ITENS:
                $itemsJsonLines

                IMPORTANTE SOBRE O FORMATO DA RESPOSTA:
                Responda APENAS com um objeto JSON válido (sem explicações antes ou depois) exatamente nesta estrutura:
                {
                  "quotes": [
                    {
                      "id": "mesmo id enviado acima",
                      "title": "nome do item",
                      "unitPriceBrl": 12.90,
                      "storeName": "Nome da loja/mercado/farmácia encontrada (ex: Guanabara, Zona Sul, Drogasil, Amazon)",
                      "offerUrl": "URL da oferta encontrada ou vazio"
                    }
                  ]
                }
                Regras:
                1) Retorne exatamente 1 entrada para cada item informado usando o mesmo "id".
                2) "unitPriceBrl" deve ser o valor numérico unitário em BRL (ex: 8.49), nunca texto.
                3) Priorize preços reais de varejistas brasileiros relevantes para "$resolvedCity".
            """.trimIndent()
        } else {
            """
                Você é um especialista em preços de varejo no Brasil.
                Estime preços unitários médios atuais de supermercado/farmácia no Brasil para a região "$resolvedCity" (modo estimativa offline de referência, sem busca web ao vivo).
                Para cada item abaixo, retorne uma estimativa realista em BRL:

                ITENS:
                $itemsJsonLines

                Retorne JSON válido exatamente no formato:
                {
                  "quotes": [
                    {
                      "id": "mesmo id enviado acima",
                      "title": "nome do item",
                      "unitPriceBrl": 12.90,
                      "storeName": "Média regional ($resolvedCity)",
                      "offerUrl": ""
                    }
                  ]
                }
            """.trimIndent()
        }

        try {
            val partsArray = JSONArray().put(JSONObject().put("text", prompt))
            val contentsArray = JSONArray().put(JSONObject().put("parts", partsArray))
            val generationConfig = JSONObject()
                .put("temperature", if (useGoogleSearchGrounding) 0.1 else 0.25)
                .put("maxOutputTokens", GeminiResilientClient.MIN_OUTPUT_TOKENS)
            // REGRA CRITICA: Nunca combinar responseMimeType = "application/json" com tools: [{"google_search": {}}]
            if (!useGoogleSearchGrounding) {
                generationConfig.put("responseMimeType", "application/json")
            }

            val bodyJson = JSONObject()
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)
            if (useGoogleSearchGrounding) {
                val toolsArray = JSONArray().put(
                    JSONObject().put("google_search", JSONObject())
                )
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
                    return@withContext PriceQuoteOutcome.Error(httpResult.userFriendlyErrorMessage)
                }

                val lowerErr = (httpResult.errorBody + " " + httpResult.rawErrorMessage).lowercase(Locale.ROOT)
                val isGroundingToolOrBillingIssue = useGoogleSearchGrounding &&
                    httpResult.statusCode in setOf(400, 403, 429) && (
                        lowerErr.contains("google_search") ||
                            lowerErr.contains("grounding") ||
                            lowerErr.contains("tool") ||
                            lowerErr.contains("billing") ||
                            lowerErr.contains("search") ||
                            lowerErr.contains("quota") ||
                            lowerErr.contains("permission")
                        )

                if (isGroundingToolOrBillingIssue && allowAutoFallbackWithoutGrounding) {
                    return@withContext quoteShoppingItemsWithClient(
                        apiKey = apiKey,
                        targetItems = targetItems,
                        cityNeighborhood = resolvedCity,
                        useGoogleSearchGrounding = false,
                        allowAutoFallbackWithoutGrounding = false,
                        autoFallbackFromGrounding = true,
                        generateFn = generateFn
                    )
                }

                return@withContext if (isGroundingToolOrBillingIssue) {
                    PriceQuoteOutcome.GroundingBillingOrQuotaError(
                        message = httpResult.userFriendlyErrorMessage,
                        statusCode = httpResult.statusCode
                    )
                } else {
                    PriceQuoteOutcome.Error(
                        httpResult.userFriendlyErrorMessage.ifBlank { GeminiResilientClient.FRIENDLY_HIGH_DEMAND_MESSAGE_PT }
                    )
                }
            }

            val quotesMap = parseQuotesResponse(
                responseText = httpResult.responseBody,
                requestedItems = targetItems,
                isEstimateWithoutWebSearch = !useGoogleSearchGrounding,
                fallbackRegionLabel = resolvedCity
            )
            if (quotesMap.isEmpty()) {
                if (useGoogleSearchGrounding && allowAutoFallbackWithoutGrounding) {
                    return@withContext quoteShoppingItemsWithClient(
                        apiKey = apiKey,
                        targetItems = targetItems,
                        cityNeighborhood = resolvedCity,
                        useGoogleSearchGrounding = false,
                        allowAutoFallbackWithoutGrounding = false,
                        autoFallbackFromGrounding = true,
                        generateFn = generateFn
                    )
                }
                return@withContext if (useGoogleSearchGrounding) {
                    PriceQuoteOutcome.GroundingBillingOrQuotaError(
                        message = "A busca retornou dados incompletos para estes itens. Você pode abrir o Google Shopping gratuito ou gerar uma estimativa de referência.",
                        statusCode = httpResult.statusCode
                    )
                } else {
                    PriceQuoteOutcome.Error("Não foi possível interpretar os preços estimados pela IA.")
                }
            }

            PriceQuoteOutcome.Success(
                quotes = quotesMap,
                usedWebSearch = useGoogleSearchGrounding,
                summaryNote = when {
                    useGoogleSearchGrounding -> "Cotação ao vivo em $resolvedCity (${quotesMap.size} item(ns))"
                    autoFallbackFromGrounding -> "Busca web indisponível no plano atual • Estimativa IA em $resolvedCity (${quotesMap.size} item(ns))"
                    else -> "Estimativa IA sem busca web em $resolvedCity (${quotesMap.size} item(ns))"
                }
            )
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (_: Exception) {
            PriceQuoteOutcome.Error(GeminiResilientClient.FRIENDLY_HIGH_DEMAND_MESSAGE_PT)
        }
    }

    suspend fun analyzeFiscalReceipt(
        context: Context,
        page: StagedDocumentPage
    ): Result<ReceiptExtractionResult> = withContext(Dispatchers.IO) {
        runCatching {
            val apiKey = GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context).trim()
            require(apiKey.isNotBlank()) {
                "Configure sua chave da API Gemini no Perfil para fazer a leitura automática de cupons fiscais."
            }

            val todayBr = DateCalendarUtils.formatEpochDayPt(DateCalendarUtils.todayEpochDay())
            val canonicalList = ShoppingCategoryCatalog.canonicalAisles.joinToString(", ")
            val prompt = """
                Você é um especialista em OCR de cupons fiscais e notas fiscais do varejo brasileiro (NFC-e / SAT / Cupom Fiscal).
                Leia cuidadosamente a foto deste cupom fiscal e extraia:
                - Nome do estabelecimento (storeName)
                - Data da compra no formato DD/MM/AAAA (se ilegível, use $todayBr)
                - Valor total pago do cupom em BRL (totalAmountBrl)
                - Todos os itens comprados, expandindo abreviações comuns de cupom fiscal para nomes legíveis em português (ex: "LEITE INT ITAMBE 1L" -> "Leite Integral Itambé 1L", "BANANA PRATA KG" -> "Banana Prata")
                - Quantidade legível ("1 un", "2x", "1,2 kg", etc.)
                - Preço UNITÁRIO em BRL ("unitPriceBrl") e total do item ("totalPriceBrl")
                - Categoria mais adequada dentre: $canonicalList

                Retorne SOMENTE JSON válido neste formato exato:
                {
                  "storeName": "Nome do Mercado / Farmácia",
                  "dateBr": "DD/MM/AAAA",
                  "totalAmountBrl": 148.90,
                  "items": [
                    {
                      "productName": "Nome legível do produto",
                      "quantity": "1 un",
                      "unitPriceBrl": 6.49,
                      "totalPriceBrl": 6.49,
                      "category": "Mercado / Mercearia"
                    }
                  ]
                }
            """.trimIndent()

            val partsArray = JSONArray()
                .put(JSONObject().put("text", prompt))
                .put(
                    JSONObject().put(
                        "inline_data",
                        JSONObject()
                            .put("mime_type", "image/jpeg")
                            .put("data", page.base64Jpeg)
                    )
                )
            val contentsArray = JSONArray().put(JSONObject().put("parts", partsArray))
            val generationConfig = JSONObject()
                .put("temperature", 0.1)
                .put("maxOutputTokens", 8192)
                .put("responseMimeType", "application/json")

            val requestBody = JSONObject()
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)
                .toString()

            val httpResult = GeminiResilientClient.generateContent(
                apiKey = apiKey,
                requestJsonBody = requestBody,
                tier = GeminiTaskTier.FAST
            )
            if (!httpResult.isSuccess) {
                throw IllegalStateException(httpResult.userFriendlyErrorMessage)
            }

            parseReceiptResponse(httpResult.responseBody)
        }
    }

    private data class GroundingWebLink(
        val uri: String,
        val title: String
    )

    private fun extractCandidateText(root: JSONObject): String {
        val raw = root.toString()
        return GeminiResilientClient.extractVisibleResponseTextOnly(raw)
            .ifBlank { GeminiResilientClient.extractResponseText(raw) }
    }

    private fun extractGroundingLinks(root: JSONObject): List<GroundingWebLink> {
        val candidate = root.optJSONArray("candidates")?.optJSONObject(0) ?: return emptyList()
        val groundingMeta = candidate.optJSONObject("groundingMetadata") ?: return emptyList()
        val chunks = groundingMeta.optJSONArray("groundingChunks") ?: return emptyList()
        return buildList {
            for (i in 0 until chunks.length()) {
                val web = chunks.optJSONObject(i)?.optJSONObject("web") ?: continue
                val uri = web.optString("uri", "").trim()
                val title = web.optString("title", "").trim()
                if (uri.startsWith("http://") || uri.startsWith("https://")) {
                    add(GroundingWebLink(uri = uri, title = title))
                }
            }
        }
    }

    private fun stripMarkdownCodeFences(raw: String): String {
        var text = raw.trim()
        if (text.startsWith("```")) {
            val firstNewline = text.indexOf('\n')
            if (firstNewline >= 0) {
                text = text.substring(firstNewline + 1)
            }
            if (text.endsWith("```")) {
                text = text.removeSuffix("```")
            }
        }
        return text.trim()
    }

    private fun extractJsonObjectOrArray(rawText: String): Any? {
        val cleaned = stripMarkdownCodeFences(rawText)
        runCatching { return JSONObject(cleaned) }
        runCatching { return JSONArray(cleaned) }

        val firstObj = cleaned.indexOf('{')
        val lastObj = cleaned.lastIndexOf('}')
        if (firstObj >= 0 && lastObj > firstObj) {
            runCatching { return JSONObject(cleaned.substring(firstObj, lastObj + 1)) }
        }
        val firstArr = cleaned.indexOf('[')
        val lastArr = cleaned.lastIndexOf(']')
        if (firstArr >= 0 && lastArr > firstArr) {
            runCatching { return JSONArray(cleaned.substring(firstArr, lastArr + 1)) }
        }
        return null
    }

    private fun parseQuotesResponse(
        responseText: String,
        requestedItems: List<FamilyMuralItem>,
        isEstimateWithoutWebSearch: Boolean,
        fallbackRegionLabel: String
    ): Map<String, ShoppingPriceQuote> {
        val root = JSONObject(responseText)
        val rawText = extractCandidateText(root)
        if (rawText.isBlank()) return emptyMap()
        val groundingLinks = extractGroundingLinks(root)

        val parsedJson = extractJsonObjectOrArray(rawText) ?: return emptyMap()
        val quotesArray: JSONArray = when (parsedJson) {
            is JSONObject -> parsedJson.optJSONArray("quotes")
                ?: parsedJson.optJSONArray("items")
                ?: return emptyMap()
            is JSONArray -> parsedJson
            else -> return emptyMap()
        }

        val itemsById = requestedItems.associateBy { it.id }
        val result = linkedMapOf<String, ShoppingPriceQuote>()

        for (i in 0 until quotesArray.length()) {
            val obj = quotesArray.optJSONObject(i) ?: continue
            val rawId = obj.optString("id", "").trim()
            val rawTitle = obj.optString("title", obj.optString("name", "")).trim()
            val matchedItem = itemsById[rawId]
                ?: requestedItems.firstOrNull {
                    rawTitle.isNotBlank() && PriceHistoryCatalog.doProductNamesMatch(it.title, rawTitle)
                }
                ?: requestedItems.getOrNull(i)
                ?: continue

            val rawPrice = parseFlexibleDecimal(obj.opt("unitPriceBrl") ?: obj.opt("priceBrl") ?: obj.opt("price"))
            if (rawPrice <= 0.0) continue

            val roundedPrice = Math.round(rawPrice * 100.0) / 100.0
            val rawStore = obj.optString("storeName", obj.optString("store", "")).trim()
            val rawUrl = obj.optString("offerUrl", obj.optString("url", "")).trim()
                .takeIf { it.startsWith("http://") || it.startsWith("https://") }
                .orEmpty()

            val matchedGroundingLink = groundingLinks.firstOrNull { link ->
                (rawStore.isNotBlank() && (
                    link.title.contains(rawStore, ignoreCase = true) ||
                        link.uri.contains(rawStore.replace(" ", ""), ignoreCase = true)
                    )) || link.title.contains(matchedItem.title.split(" ").firstOrNull().orEmpty(), ignoreCase = true)
            } ?: groundingLinks.getOrNull(i) ?: groundingLinks.firstOrNull()

            val resolvedUrl = when {
                isEstimateWithoutWebSearch -> ""
                rawUrl.isNotBlank() && !rawUrl.contains("example.com", ignoreCase = true) -> rawUrl
                matchedGroundingLink != null -> matchedGroundingLink.uri
                else -> ""
            }
            val resolvedStore = rawStore.ifBlank {
                if (isEstimateWithoutWebSearch) {
                    "Estimativa ($fallbackRegionLabel)"
                } else {
                    matchedGroundingLink?.title?.take(48).orEmpty().ifBlank { "Oferta Web" }
                }
            }.take(80)

            result[matchedItem.id] = ShoppingPriceQuote(
                itemId = matchedItem.id,
                itemTitle = matchedItem.title,
                quotedPriceBrl = roundedPrice,
                storeName = resolvedStore,
                offerUrl = resolvedUrl,
                isEstimateWithoutWebSearch = isEstimateWithoutWebSearch
            )
        }
        return result
    }

    private fun parseReceiptResponse(responseText: String): ReceiptExtractionResult {
        val root = JSONObject(responseText)
        val rawText = extractCandidateText(root)
        val jsonObj = (extractJsonObjectOrArray(rawText) as? JSONObject)
            ?: throw IllegalStateException("Não foi possível ler os itens deste cupom fiscal.")

        val storeName = jsonObj.optString("storeName", "").trim().take(80)
        val rawDateBr = jsonObj.optString("dateBr", "").trim()
        val resolvedEpoch = DateCalendarUtils.parseIsoOrBrDateToEpochDay(rawDateBr)
            ?: DateCalendarUtils.todayEpochDay()
        val resolvedDateBr = DateCalendarUtils.formatEpochDayPt(resolvedEpoch)
        val parsedTotal = parseFlexibleDecimal(jsonObj.opt("totalAmountBrl"))

        val arr = jsonObj.optJSONArray("items") ?: JSONArray()
        val items = buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("productName", obj.optString("title", "")).trim().take(120)
                if (name.isBlank()) continue
                val qty = obj.optString("quantity", "1 un").trim().ifBlank { "1 un" }.take(24)
                val unitPrice = parseFlexibleDecimal(obj.opt("unitPriceBrl"))
                val totalPrice = parseFlexibleDecimal(obj.opt("totalPriceBrl"))
                val resolvedUnit = when {
                    unitPrice > 0.0 -> unitPrice
                    totalPrice > 0.0 -> totalPrice / ShoppingCategoryCatalog.estimatedQuantityMultiplier(qty)
                    else -> 0.0
                }
                if (resolvedUnit <= 0.0) continue
                val resolvedLineTotal = if (totalPrice > 0.0) totalPrice else resolvedUnit
                val cat = ShoppingCategoryCatalog.normalizeCategory(
                    obj.optString("category", ShoppingCategoryCatalog.MERCADO)
                )
                add(
                    ReceiptExtractedItem(
                        id = "rc_${i}_" + UUID.randomUUID().toString().take(6),
                        productName = name,
                        quantity = qty,
                        unitPriceBrl = Math.round(resolvedUnit * 100.0) / 100.0,
                        totalPriceBrl = Math.round(resolvedLineTotal * 100.0) / 100.0,
                        category = cat,
                        selected = true
                    )
                )
            }
        }

        val computedTotal = if (parsedTotal > 0.0) {
            Math.round(parsedTotal * 100.0) / 100.0
        } else {
            Math.round(items.sumOf { it.totalPriceBrl } * 100.0) / 100.0
        }

        return ReceiptExtractionResult(
            storeName = storeName.ifBlank { "Estabelecimento" },
            dateBr = resolvedDateBr,
            dateEpochDay = resolvedEpoch,
            totalAmountBrl = computedTotal,
            items = items
        )
    }

    private fun parseFlexibleDecimal(raw: Any?): Double {
        return when (raw) {
            is Number -> raw.toDouble().takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
            is String -> {
                val clean = raw.replace("R$", "", ignoreCase = true)
                    .replace(" ", "")
                    .trim()
                val normalized = if (clean.contains(",") && clean.contains(".")) {
                    clean.replace(".", "").replace(",", ".")
                } else {
                    clean.replace(",", ".")
                }
                normalized.toDoubleOrNull()?.takeIf { !it.isNaN() && it > 0.0 } ?: 0.0
            }
            else -> 0.0
        }
    }

}
