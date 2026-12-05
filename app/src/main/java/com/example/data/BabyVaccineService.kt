package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale
import java.util.UUID

object BabyVaccineStatus {
    const val PENDING = "PENDING"
    const val SCHEDULED = "SCHEDULED"
    const val TAKEN = "TAKEN"

    fun normalize(raw: String): String = when (raw.trim().uppercase(Locale.ROOT)) {
        SCHEDULED -> SCHEDULED
        TAKEN -> TAKEN
        else -> PENDING
    }

    fun labelPt(status: String): String = when (normalize(status)) {
        SCHEDULED -> "Agendada"
        TAKEN -> "Tomada"
        else -> "Pendente"
    }
}

data class BabyVaccineRecord(
    val id: String = "",
    val householdId: String = "",
    val userId: String = "",
    val name: String = "",
    val protectionInfo: String = "",
    val doseLabel: String = "Dose única",
    val recommendedAgeLabel: String = "Ao nascer",
    val recommendedAgeMonths: Int = 0,
    val expectedEpochDay: Long = 0L,
    val expectedDateBr: String = "",
    val status: String = BabyVaccineStatus.PENDING,
    val actionDateEpochDay: Long = 0L,
    val actionDateBr: String = "",
    val linkedTaskId: String = "",
    val isPediatricianExtra: Boolean = false,
    val notes: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

sealed interface BabyVaccineAiOutcome {
    data class Success(
        val vaccines: List<BabyVaccineRecord>,
        val summaryNote: String
    ) : BabyVaccineAiOutcome

    data class Error(
        val message: String
    ) : BabyVaccineAiOutcome
}

object BabyVaccineAiService {

    /**
     * Calcula data prevista da vacina a partir da data de referência (nascimento ou DPP)
     * e dos meses recomendados.
     */
    fun computeExpectedEpochDay(referenceEpochDay: Long, ageMonths: Int): Long {
        if (referenceEpochDay <= 0L) return 0L
        return runCatching {
            val baseDate = LocalDate.ofEpochDay(referenceEpochDay)
            baseDate.plusMonths(ageMonths.coerceAtLeast(0).toLong()).toEpochDay()
        }.getOrDefault(referenceEpochDay + (ageMonths.coerceAtLeast(0) * 30L))
    }

    fun resolveBabyTitleAndPronoun(babyName: String, babyGender: String): Pair<String, String> {
        val cleanName = babyName.trim()
        val normGender = CustomizationRepository.normalizeBabyGender(babyGender)
        return when {
            cleanName.isNotBlank() && normGender == "MENINA" -> "Vacinas da $cleanName" to "a $cleanName"
            cleanName.isNotBlank() && normGender == "MENINO" -> "Vacinas do $cleanName" to "o $cleanName"
            cleanName.isNotBlank() -> "Vacinas de $cleanName" to cleanName
            normGender == "MENINA" -> "Vacinas da Bebê" to "a bebê"
            normGender == "MENINO" -> "Vacinas do Bebê" to "o bebê"
            else -> "Vacinas do Bebê" to "o bebê"
        }
    }

    /**
     * Gera/sugere o calendário completo de vacinas do bebê ("O que tomar e Quando tomar")
     * usando exclusivamente a chave Gemini configurada no Perfil e o helper GeminiResilientClient
     * (100% Free Tier, SEM Google Search Grounding).
     */
    suspend fun generateScheduleWithAi(
        context: Context,
        householdId: String,
        userId: String,
        babyName: String,
        babyGender: String,
        referenceDateBr: String,
        isReferenceBirthDate: Boolean,
        existingVaccines: List<BabyVaccineRecord>
    ): BabyVaccineAiOutcome = withContext(Dispatchers.IO) {
        val apiKey = GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context).trim()
        if (apiKey.isBlank()) {
            return@withContext BabyVaccineAiOutcome.Error(
                "Configure sua chave da API Gemini no Perfil para gerar o calendário vacinal do bebê com IA. Você também pode adicionar vacinas manualmente a qualquer momento."
            )
        }

        val parsedRefEpoch = DateCalendarUtils.parseIsoOrBrDateToEpochDay(referenceDateBr)
            ?: DateCalendarUtils.todayEpochDay()
        val (_, babyRef) = resolveBabyTitleAndPronoun(babyName, babyGender)
        val dateKindLabel = if (isReferenceBirthDate) "Data de nascimento informada" else "Data prevista do parto (DPP)"
        val existingKeys = existingVaccines
            .map { "${it.name.trim().lowercase(Locale.ROOT)}_${it.doseLabel.trim().lowercase(Locale.ROOT)}" }
            .toSet()

        val prompt = """
            Você é um pediatra e especialista em imunização infantil no Brasil (PNI / SUS e Sociedade Brasileira de Pediatria - SBP).
            Gere um calendário completo e bem organizado de vacinas infantis para $babyRef ($dateKindLabel: ${DateCalendarUtils.formatEpochDayPt(parsedRefEpoch)}), do nascimento até os 18 meses de vida, respondendo de forma prática **"O que tomar"** e **"Quando tomar"**.

            Retorne SOMENTE JSON válido exatamente neste formato:
            {
              "vaccines": [
                {
                  "name": "BCG",
                  "protectionInfo": "Protege contra formas graves da tuberculose (miliar e meníngea)",
                  "doseLabel": "Dose única",
                  "recommendedAgeLabel": "Ao nascer",
                  "recommendedAgeMonths": 0,
                  "notes": "Aplicada preferencialmente ainda na maternidade"
                }
              ]
            }

            Regras importantes:
            1) Inclua todas as principais vacinas do primeiro ano e meio: BCG, Hepatite B, Pentavalente (DTP+Hib+HB - 1ª, 2ª, 3ª doses), Poliomielite VIP (1ª, 2ª, 3ª doses e reforço), Pneumocócica 10/13-valente (1ª, 2ª doses e reforço), Rotavírus (1ª e 2ª doses), Meningocócica C / ACWY (1ª, 2ª doses e reforço), Febre Amarela (9 meses), Tríplice Viral SCR (12 meses), Hepatite A (15 meses), DTP 1º reforço (15 meses), Tetraviral (15 meses) e observação de Influenza (a partir de 6 meses).
            2) "protectionInfo" deve explicar em linguagem clara para os pais contra quais doenças a vacina protege.
            3) "recommendedAgeMonths" deve ser um inteiro >= 0 (use 0 para "Ao nascer", 2 para "2 meses", 3 para "3 meses", etc.).
            4) Responda tudo em português do Brasil claro e acolhedor.
        """.trimIndent()

        try {
            val partsArray = JSONArray().put(JSONObject().put("text", prompt))
            val contentsArray = JSONArray().put(JSONObject().put("parts", partsArray))
            val generationConfig = JSONObject()
                .put("temperature", 0.2)
                .put("maxOutputTokens", 8192)
                .put("responseMimeType", "application/json")
            val bodyJson = JSONObject()
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)

            val httpResult = GeminiResilientClient.generateContent(
                apiKey = apiKey,
                requestJsonBody = bodyJson.toString(),
                tier = GeminiTaskTier.FAST
            )
            if (!httpResult.isSuccess) {
                return@withContext BabyVaccineAiOutcome.Error(httpResult.userFriendlyErrorMessage)
            }

            val parsed = parseAiVaccinesResponse(
                responseBody = httpResult.responseBody,
                householdId = householdId,
                userId = userId,
                referenceEpochDay = parsedRefEpoch,
                babyName = babyName,
                existingKeys = existingKeys
            )
            if (parsed.isEmpty()) {
                return@withContext BabyVaccineAiOutcome.Error(
                    "Não foi possível gerar novas vacinas agora (ou todas as doses sugeridas já estão no calendário)."
                )
            }
            BabyVaccineAiOutcome.Success(
                vaccines = parsed,
                summaryNote = "✨ ${parsed.size} dose(s) adicionada(s) ao calendário de vacinas!"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            BabyVaccineAiOutcome.Error(GeminiResilientClient.FRIENDLY_HIGH_DEMAND_MESSAGE_PT)
        }
    }

    private fun parseAiVaccinesResponse(
        responseBody: String,
        householdId: String,
        userId: String,
        referenceEpochDay: Long,
        babyName: String,
        existingKeys: Set<String>
    ): List<BabyVaccineRecord> {
        val text = GeminiResilientClient.extractResponseText(responseBody)
        if (text.isBlank()) return emptyList()
        val clean = text.replace("```json", "").replace("```", "").trim()
        val start = clean.indexOf('{')
        val end = clean.lastIndexOf('}')
        if (start < 0 || end <= start) return emptyList()
        val root = runCatching { JSONObject(clean.substring(start, end + 1)) }.getOrNull() ?: return emptyList()
        val arr = root.optJSONArray("vaccines") ?: return emptyList()

        val seenInBatch = existingKeys.toMutableSet()
        val created = mutableListOf<BabyVaccineRecord>()
        val now = System.currentTimeMillis()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            val name = obj.optString("name", "").trim().take(140)
            if (name.isBlank()) continue
            val doseLabel = obj.optString("doseLabel", "Dose única").trim().ifBlank { "Dose única" }.take(80)
            val key = "${name.lowercase(Locale.ROOT)}_${doseLabel.lowercase(Locale.ROOT)}"
            if (key in seenInBatch) continue
            seenInBatch.add(key)

            val ageMonths = obj.optInt("recommendedAgeMonths", 0).coerceIn(0, 240)
            val ageLabel = obj.optString("recommendedAgeLabel", if (ageMonths == 0) "Ao nascer" else "$ageMonths meses")
                .trim()
                .ifBlank { if (ageMonths == 0) "Ao nascer" else "$ageMonths meses" }
                .take(80)
            val expectedEpoch = computeExpectedEpochDay(referenceEpochDay, ageMonths)
            val expectedBr = if (expectedEpoch > 0L) DateCalendarUtils.formatEpochDayPt(expectedEpoch) else ""

            created.add(
                BabyVaccineRecord(
                    id = "vac_" + UUID.randomUUID().toString().take(8),
                    householdId = householdId,
                    userId = userId,
                    name = name,
                    protectionInfo = obj.optString("protectionInfo", "").trim().take(300),
                    doseLabel = doseLabel,
                    recommendedAgeLabel = ageLabel,
                    recommendedAgeMonths = ageMonths,
                    expectedEpochDay = expectedEpoch,
                    expectedDateBr = expectedBr,
                    status = BabyVaccineStatus.PENDING,
                    actionDateEpochDay = 0L,
                    actionDateBr = "",
                    linkedTaskId = "",
                    isPediatricianExtra = false,
                    notes = obj.optString("notes", "").trim().take(300),
                    memberName = babyName.trim(),
                    createdAtMillis = now + i
                )
            )
        }
        return created.sortedWith(
            compareBy<BabyVaccineRecord> { it.recommendedAgeMonths }
                .thenBy { it.expectedEpochDay }
                .thenBy { it.name }
        )
    }

    /**
     * Lê foto ou print da caderneta de vacinação infantil via `GeminiTaskTier.FAST` (`gemini-4-hydrogen`).
     * Executa estritamente sob demanda quando o usuário envia a imagem.
     */
    suspend fun analyzeVaccineCardWithAi(
        context: Context,
        page: StagedDocumentPage,
        householdId: String,
        userId: String,
        babyName: String,
        referenceDateBr: String,
        existingVaccines: List<BabyVaccineRecord>
    ): BabyVaccineAiOutcome = withContext(Dispatchers.IO) {
        val apiKey = GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context).trim()
        if (apiKey.isBlank()) {
            return@withContext BabyVaccineAiOutcome.Error(
                "Configure sua chave da API Gemini no Perfil para ler a caderneta de vacinação por foto."
            )
        }
        val parsedRefEpoch = DateCalendarUtils.parseIsoOrBrDateToEpochDay(referenceDateBr)
            ?: DateCalendarUtils.todayEpochDay()
        val existingKeys = existingVaccines
            .map { "${it.name.trim().lowercase(Locale.ROOT)}_${it.doseLabel.trim().lowercase(Locale.ROOT)}" }
            .toSet()

        val prompt = """
            Você é um especialista em leitura de caderneta de vacinação infantil brasileira (PNI / SBP).
            Analise a imagem da caderneta de vacinação e extraia as vacinas identificadas (aplicadas ou agendadas).
            Retorne SOMENTE JSON válido exatamente neste formato:
            {
              "vaccines": [
                {
                  "name": "Nome da vacina (ex: Pentavalente, BCG, VIP, Rotavírus)",
                  "protectionInfo": "Resumo curto do que protege",
                  "doseLabel": "1ª dose | 2ª dose | Dose única | Reforço",
                  "recommendedAgeLabel": "Ao nascer | 2 meses | 4 meses",
                  "recommendedAgeMonths": 2,
                  "notes": "Lote/data/posto se visível na caderneta"
                }
              ]
            }
        """.trimIndent()

        try {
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
                .put("temperature", 0.15)
                .put("maxOutputTokens", 8192)
                .put("responseMimeType", "application/json")
            val bodyJson = JSONObject()
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)

            val httpResult = GeminiResilientClient.generateContent(
                apiKey = apiKey,
                requestJsonBody = bodyJson.toString(),
                tier = GeminiTaskTier.FAST
            )
            if (!httpResult.isSuccess) {
                return@withContext BabyVaccineAiOutcome.Error(httpResult.userFriendlyErrorMessage)
            }
            val parsed = parseAiVaccinesResponse(
                responseBody = httpResult.responseBody,
                householdId = householdId,
                userId = userId,
                referenceEpochDay = parsedRefEpoch,
                babyName = babyName,
                existingKeys = existingKeys
            )
            if (parsed.isEmpty()) {
                return@withContext BabyVaccineAiOutcome.Error(
                    "Nenhuma nova vacina adicional identificada na imagem enviada."
                )
            }
            BabyVaccineAiOutcome.Success(
                vaccines = parsed,
                summaryNote = "✨ ${parsed.size} vacina(s) extraída(s) da caderneta!"
            )
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            BabyVaccineAiOutcome.Error(GeminiResilientClient.FRIENDLY_HIGH_DEMAND_MESSAGE_PT)
        }
    }
}

