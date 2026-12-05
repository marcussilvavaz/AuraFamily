package com.example.data

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.net.URLEncoder
import java.util.Locale

data class MapsPlaceSuggestion(
    val name: String,
    val formattedAddress: String,
    val mapsUrl: String,
    val sourceTool: String = "google_maps"
) {
    val fullDisplayLabel: String
        get() = if (formattedAddress.isNotBlank() && !formattedAddress.equals(name, ignoreCase = true)) {
            "$name — $formattedAddress"
        } else {
            name
        }
}

data class MapsPlaceSearchResult(
    val suggestions: List<MapsPlaceSuggestion>,
    val usedTool: String,
    val modelUsed: String,
    val cityContextUsed: String
)

/**
 * Busca inteligente de locais e endereços (Agenda, Consultas/Exames e Vacinas do Bebê)
 * usando `GeminiTaskTier.FAST` (`gemini-4-hydrogen` + cascata rápida) com 3 níveis de resiliência:
 * 1ª tentativa: `tools: [{"google_maps": {}}]` (sem `responseMimeType`);
 * 2ª tentativa: `tools: [{"google_search": {}}]` (sem `responseMimeType`);
 * 3ª tentativa: resposta textual na cascata `FAST` + URL oficial `https://www.google.com/maps/search/?api=1&query=...`.
 */
object PlacesMapsAiService {

    const val DEFAULT_CITY_CONTEXT = "Rio de Janeiro - RJ"

    fun resolveCityContext(context: Context, overrideCity: String? = null): String {
        val cleanOverride = overrideCity?.trim().orEmpty()
        if (cleanOverride.isNotEmpty()) return cleanOverride
        return runCatching {
            CustomizationRepository(context).configFlow.value.priceSearchCity.trim()
        }.getOrDefault("").ifBlank { DEFAULT_CITY_CONTEXT }
    }

    fun buildOfficialGoogleMapsSearchUrl(query: String, cityContext: String = DEFAULT_CITY_CONTEXT): String {
        val cleanQuery = query.trim()
        val cleanCity = cityContext.trim().ifBlank { DEFAULT_CITY_CONTEXT }
        val combined = if (cleanQuery.isBlank()) {
            cleanCity
        } else if (cleanQuery.lowercase(Locale.ROOT).contains(cleanCity.substringBefore("-").trim().lowercase(Locale.ROOT))) {
            cleanQuery
        } else {
            "$cleanQuery, $cleanCity"
        }
        val encoded = runCatching {
            URLEncoder.encode(combined, "UTF-8")
        }.getOrDefault(Uri.encode(combined))
        return "https://www.google.com/maps/search/?api=1&query=$encoded"
    }

    fun openUrlInMapsOrBrowser(context: Context, mapsUrl: String) {
        val cleanUrl = mapsUrl.trim()
        if (cleanUrl.isBlank()) return
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(cleanUrl)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Não foi possível abrir o Google Maps.", Toast.LENGTH_SHORT).show()
        }
    }

    suspend fun searchPlaces(
        context: Context,
        query: String,
        cityContextOverride: String? = null
    ): Result<MapsPlaceSearchResult> = withContext(Dispatchers.IO) {
        val cityContext = resolveCityContext(context, cityContextOverride)
        val apiKey = runCatching {
            CustomizationRepository(context).getEffectiveGeminiApiKey()
        }.getOrDefault("")
        searchPlacesWithClient(
            apiKey = apiKey,
            query = query,
            cityContext = cityContext,
            generateFn = { key, body ->
                GeminiResilientClient.generateContent(
                    apiKey = key,
                    requestJsonBody = body,
                    tier = GeminiTaskTier.FAST
                )
            }
        )
    }

    internal suspend fun searchPlacesWithClient(
        apiKey: String,
        query: String,
        cityContext: String = DEFAULT_CITY_CONTEXT,
        generateFn: suspend (apiKey: String, requestJsonBody: String) -> GeminiResilientClient.GeminiHttpResult
    ): Result<MapsPlaceSearchResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanQuery = query.trim()
            require(cleanQuery.isNotEmpty()) {
                "Digite o nome da clínica, laboratório, posto de saúde ou endereço antes de buscar."
            }
            val resolvedCity = cityContext.trim().ifBlank { DEFAULT_CITY_CONTEXT }
            val fallbackOfficialUrl = buildOfficialGoogleMapsSearchUrl(cleanQuery, resolvedCity)

            // Se a chave não estiver configurada, ainda entregamos fallback imediato contextualizado na cidade com link oficial do Google Maps
            if (GeminiResilientClient.isPlaceholderOrBlankKey(apiKey)) {
                return@runCatching MapsPlaceSearchResult(
                    suggestions = listOf(
                        MapsPlaceSuggestion(
                            name = cleanQuery,
                            formattedAddress = "$cleanQuery — $resolvedCity",
                            mapsUrl = fallbackOfficialUrl,
                            sourceTool = "fallback_url"
                        )
                    ),
                    usedTool = "fallback_url",
                    modelUsed = "local-maps-fallback",
                    cityContextUsed = resolvedCity
                )
            }

            val prompt = """
                Você é um assistente de localização e endereços no Brasil (pt-BR).
                O usuário está buscando o seguinte local na região de "$resolvedCity":
                "$cleanQuery"

                Encontre de 1 a 3 unidades/endereços reais mais relevantes para "$cleanQuery" em "$resolvedCity".
                Responda APENAS com um objeto JSON válido (sem texto extra fora do JSON) exatamente neste formato:
                {
                  "places": [
                    {
                      "name": "Nome oficial do local / unidade (ex: Laboratório Bronstein - Copacabana)",
                      "formattedAddress": "Rua, número, bairro, Cidade - UF (ex: Rua Siqueira Campos, 59 - Copacabana, Rio de Janeiro - RJ)",
                      "mapsUrl": "Link direto do Google Maps se disponível, ou vazio"
                    }
                  ]
                }
            """.trimIndent()

            // 1ª tentativa: tools: [{"google_maps": {}}] (sem responseMimeType!)
            val mapsAttemptBody = buildPlaceRequestBody(prompt = prompt, toolName = "google_maps")
            val mapsResult = generateFn(apiKey, mapsAttemptBody)
            if (mapsResult.isSuccess) {
                val parsed = parsePlaceSuggestions(
                    httpResult = mapsResult,
                    rawQuery = cleanQuery,
                    cityContext = resolvedCity,
                    sourceTool = "google_maps"
                )
                if (parsed.isNotEmpty()) {
                    return@runCatching MapsPlaceSearchResult(
                        suggestions = parsed.take(3),
                        usedTool = "google_maps",
                        modelUsed = mapsResult.modelUsed,
                        cityContextUsed = resolvedCity
                    )
                }
            } else if (GeminiResilientClient.isDefinitiveInvalidKeyError(
                    mapsResult.statusCode,
                    mapsResult.errorBody,
                    mapsResult.rawErrorMessage
                )
            ) {
                throw IllegalStateException(mapsResult.userFriendlyErrorMessage)
            }

            // 2ª tentativa: tools: [{"google_search": {}}] (sem responseMimeType!)
            val searchAttemptBody = buildPlaceRequestBody(prompt = prompt, toolName = "google_search")
            val searchResult = generateFn(apiKey, searchAttemptBody)
            if (searchResult.isSuccess) {
                val parsed = parsePlaceSuggestions(
                    httpResult = searchResult,
                    rawQuery = cleanQuery,
                    cityContext = resolvedCity,
                    sourceTool = "google_search"
                )
                if (parsed.isNotEmpty()) {
                    return@runCatching MapsPlaceSearchResult(
                        suggestions = parsed.take(3),
                        usedTool = "google_search",
                        modelUsed = searchResult.modelUsed,
                        cityContextUsed = resolvedCity
                    )
                }
            }

            // 3ª tentativa (fallback garantido): resposta textual da cascata FAST + geração da URL oficial do Google Maps
            val textAttemptBody = buildPlaceRequestBody(prompt = prompt, toolName = null)
            val textResult = generateFn(apiKey, textAttemptBody)
            if (textResult.isSuccess) {
                val parsed = parsePlaceSuggestions(
                    httpResult = textResult,
                    rawQuery = cleanQuery,
                    cityContext = resolvedCity,
                    sourceTool = "fast_text_fallback"
                )
                if (parsed.isNotEmpty()) {
                    return@runCatching MapsPlaceSearchResult(
                        suggestions = parsed.take(3),
                        usedTool = "fast_text_fallback",
                        modelUsed = textResult.modelUsed,
                        cityContextUsed = resolvedCity
                    )
                }
            }

            // Última linha de defesa: garante sempre ao menos 1 sugestão válida com URL oficial do Google Maps contextualizada na cidade
            MapsPlaceSearchResult(
                suggestions = listOf(
                    MapsPlaceSuggestion(
                        name = cleanQuery,
                        formattedAddress = "$cleanQuery — $resolvedCity",
                        mapsUrl = fallbackOfficialUrl,
                        sourceTool = "official_maps_url_fallback"
                    )
                ),
                usedTool = "official_maps_url_fallback",
                modelUsed = textResult.modelUsed.ifBlank { GeminiResilientClient.GEMINI_MODEL },
                cityContextUsed = resolvedCity
            )
        }
    }

    internal fun buildPlaceRequestBody(prompt: String, toolName: String?): String {
        val partsArray = JSONArray().put(JSONObject().put("text", prompt))
        val contentsArray = JSONArray().put(JSONObject().put("parts", partsArray))
        val generationConfig = JSONObject()
            .put("temperature", 0.15)
            .put("maxOutputTokens", GeminiResilientClient.MIN_OUTPUT_TOKENS)
        if (toolName == null) {
            generationConfig.put("responseMimeType", "application/json")
        }
        val root = JSONObject()
            .put("contents", contentsArray)
            .put("generationConfig", generationConfig)
        if (toolName != null) {
            root.put("tools", JSONArray().put(JSONObject().put(toolName, JSONObject())))
        }
        return root.toString()
    }

    internal fun parsePlaceSuggestions(
        httpResult: GeminiResilientClient.GeminiHttpResult,
        rawQuery: String,
        cityContext: String,
        sourceTool: String
    ): List<MapsPlaceSuggestion> {
        val results = mutableListOf<MapsPlaceSuggestion>()
        val groundingChunks = httpResult.groundingChunks
        val mapsChunks = groundingChunks.filter { it.sourceType == "maps" }
        val allChunks = if (mapsChunks.isNotEmpty()) mapsChunks else groundingChunks

        val text = GeminiResilientClient.extractVisibleResponseTextOnly(httpResult.responseBody)
            .ifBlank { GeminiResilientClient.extractResponseText(httpResult.responseBody) }

        val clean = text.replace("```json", "").replace("```", "").trim()
        val firstBrace = clean.indexOf('{')
        val lastBrace = clean.lastIndexOf('}')
        if (firstBrace >= 0 && lastBrace > firstBrace) {
            runCatching {
                val root = JSONObject(clean.substring(firstBrace, lastBrace + 1))
                val arr = root.optJSONArray("places") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val name = obj.optString("name", "").trim()
                    val addr = obj.optString("formattedAddress", obj.optString("address", "")).trim()
                    if (name.isEmpty() && addr.isEmpty()) continue
                    val displayName = name.ifBlank { rawQuery }
                    val displayAddr = addr.ifBlank { "$displayName, $cityContext" }
                    val rawUrl = obj.optString("mapsUrl", "").trim()
                    val chunkUrl = allChunks.getOrNull(i)?.uri.orEmpty()
                    val finalUrl = when {
                        chunkUrl.startsWith("http://") || chunkUrl.startsWith("https://") -> chunkUrl
                        rawUrl.startsWith("http://") || rawUrl.startsWith("https://") -> rawUrl
                        else -> buildOfficialGoogleMapsSearchUrl("$displayName $displayAddr", cityContext)
                    }
                    results.add(
                        MapsPlaceSuggestion(
                            name = displayName,
                            formattedAddress = displayAddr,
                            mapsUrl = finalUrl,
                            sourceTool = sourceTool
                        )
                    )
                }
            }
        }

        // Se o modelo não devolveu JSON estruturado mas devolveu groundingChunks (ex.: google_maps nativo), aproveita os chunks!
        if (results.isEmpty() && allChunks.isNotEmpty()) {
            allChunks.take(3).forEach { chunk ->
                val title = chunk.title.ifBlank { rawQuery }
                results.add(
                    MapsPlaceSuggestion(
                        name = title,
                        formattedAddress = "$title — $cityContext",
                        mapsUrl = chunk.uri.ifBlank { buildOfficialGoogleMapsSearchUrl(title, cityContext) },
                        sourceTool = sourceTool
                    )
                )
            }
        }

        // Se respondeu apenas em texto livre, extrai a primeira linha útil e gera a URL oficial do Google Maps
        if (results.isEmpty() && clean.isNotBlank() && !clean.startsWith("{")) {
            val firstLine = clean.lines()
                .map { it.trim().removePrefix("-").removePrefix("*").trim() }
                .firstOrNull { it.length >= 4 }
                .orEmpty()
            if (firstLine.isNotBlank()) {
                results.add(
                    MapsPlaceSuggestion(
                        name = rawQuery,
                        formattedAddress = firstLine.take(180),
                        mapsUrl = buildOfficialGoogleMapsSearchUrl("$rawQuery $firstLine", cityContext),
                        sourceTool = sourceTool
                    )
                )
            }
        }

        return results.distinctBy { "${it.name.lowercase(Locale.ROOT)}|${it.formattedAddress.lowercase(Locale.ROOT)}" }
    }
}

/**
 * Botão compacto "Buscar local (Maps)" + lista de 1 a 3 sugestões clicáveis para Agenda, Exames/Consultas e Vacinas do Bebê.
 */
@Composable
fun MapsPlaceSearchHelper(
    query: String,
    defaultFallbackQuery: String = "",
    cityContextOverride: String? = null,
    onSelectSuggestion: (formattedLocation: String, mapsUrl: String) -> Unit,
    modifier: Modifier = Modifier,
    buttonTestTag: String = "search_place_maps_ai_btn"
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isSearching by remember { mutableStateOf(false) }
    var suggestions by remember { mutableStateOf<List<MapsPlaceSuggestion>>(emptyList()) }
    var statusNote by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = {
                    val effectiveQuery = query.trim().ifBlank { defaultFallbackQuery.trim() }
                    if (effectiveQuery.isBlank()) {
                        Toast.makeText(
                            context,
                            "Digite o nome do local, clínica ou endereço para buscar no Maps.",
                            Toast.LENGTH_SHORT
                        ).show()
                        return@FilledTonalButton
                    }
                    isSearching = true
                    statusNote = null
                    scope.launch {
                        try {
                            val res = PlacesMapsAiService.searchPlaces(
                                context = context,
                                query = effectiveQuery,
                                cityContextOverride = cityContextOverride
                            )
                            isSearching = false
                            res.onSuccess { searchRes ->
                                suggestions = searchRes.suggestions
                                statusNote = "📍 Sugestões em ${searchRes.cityContextUsed} (toque para preencher):"
                            }.onFailure { err ->
                                statusNote = err.localizedMessage ?: "Não foi possível buscar o local agora."
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            isSearching = false
                            statusNote = e.localizedMessage ?: "Não foi possível buscar o local agora."
                        }
                    }
                },
                enabled = !isSearching,
                shape = RoundedCornerShape(50),
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                modifier = Modifier.testTag(buttonTestTag)
            ) {
                if (isSearching) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Buscando no Maps...",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Icon(
                        imageVector = Icons.Default.Map,
                        contentDescription = "Buscar local (Maps)",
                        modifier = Modifier.size(15.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Buscar local (Maps)",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }

            if (query.trim().isNotBlank()) {
                FilledTonalButton(
                    onClick = {
                        val url = PlacesMapsAiService.buildOfficialGoogleMapsSearchUrl(
                            query = query,
                            cityContext = PlacesMapsAiService.resolveCityContext(context, cityContextOverride)
                        )
                        PlacesMapsAiService.openUrlInMapsOrBrowser(context, url)
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("${buttonTestTag}_open_direct")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = "Abrir no Google Maps",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Abrir Maps",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        statusNote?.let { note ->
            Text(
                text = note,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }

        if (suggestions.isNotEmpty()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                suggestions.forEachIndexed { idx, suggestion ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = Color(0xFF0EA5E9).copy(alpha = 0.11f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable {
                                onSelectSuggestion(suggestion.fullDisplayLabel, suggestion.mapsUrl)
                            }
                            .testTag("maps_suggestion_item_$idx")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.weight(1f),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.LocationOn,
                                    contentDescription = null,
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(16.dp)
                                )
                                Column {
                                    Text(
                                        text = suggestion.name,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = suggestion.formattedAddress,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    PlacesMapsAiService.openUrlInMapsOrBrowser(context, suggestion.mapsUrl)
                                },
                                modifier = Modifier.size(30.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.OpenInNew,
                                    contentDescription = "Abrir no Google Maps",
                                    tint = Color(0xFF0284C7),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
