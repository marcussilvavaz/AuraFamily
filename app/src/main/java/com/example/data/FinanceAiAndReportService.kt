package com.example.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedReader
import java.io.File
import java.io.FileOutputStream
import java.io.InputStreamReader
import java.io.OutputStreamWriter
import java.net.HttpURLConnection
import java.net.URL
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.abs
import kotlin.math.roundToInt

data class ExtractedSingleReceipt(
    val documentKind: String = "PIX", // "PIX" | "BOLETO" | "COMPRA" | "TRANSFERENCIA"
    val transactionType: String = "EXPENSE", // "EXPENSE" | "INCOME"
    val title: String = "",
    val merchantOrPayee: String = "",
    val amountBrl: Double = 0.0,
    val dateBr: String = "",
    val dateEpochDay: Long = LocalDate.now().toEpochDay(),
    val dueDateBr: String = "",
    val dueDateEpochDay: Long = LocalDate.now().toEpochDay(),
    val digitableLine: String = "",
    val suggestedCategory: String = "Outros",
    val paymentMethod: String = "PIX", // "PIX" | "DEBIT" | "CREDIT" | "CASH"
    val isCreditCard: Boolean = false,
    val installmentCount: Int = 1,
    val isFutureBoleto: Boolean = false,
    val summaryPt: String = ""
)

data class ExtractedStatementItem(
    val id: String = UUID.randomUUID().toString(),
    val dateBr: String = "",
    val dateEpochDay: Long = LocalDate.now().toEpochDay(),
    val description: String = "",
    val amountBrl: Double = 0.0,
    val type: String = "EXPENSE", // "EXPENSE" | "INCOME"
    val paymentMethod: String = "DEBIT", // "PIX" | "DEBIT" | "CREDIT" | "CASH"
    val isCreditCard: Boolean = false,
    val installmentCount: Int = 1,
    val installmentIndex: Int = 1,
    val suggestedCategory: String = "Outros"
)

data class FinanceAiExtractionResult(
    val mode: String = "SINGLE_RECEIPT", // "SINGLE_RECEIPT" | "MULTI_STATEMENT"
    val institutionHint: String = "",
    val singleReceipt: ExtractedSingleReceipt? = null,
    val statementItems: List<ExtractedStatementItem> = emptyList()
)

object GeminiFinanceExtractor {

    private val VALID_CATEGORIES = listOf(
        "Moradia", "Supermercado", "Contas Fixas", "Saúde & Farmácia",
        "Transporte", "Educação", "Lazer", "Salário / Renda",
        "Investimentos", "Empréstimos", "Outros"
    )

    fun parseBrDateToEpochDay(dateBr: String, fallbackEpochDay: Long = LocalDate.now().toEpochDay()): Long {
        val cleaned = dateBr.trim()
        if (cleaned.isBlank()) return fallbackEpochDay
        val formats = listOf("dd/MM/yyyy", "d/M/yyyy", "yyyy-MM-dd", "dd-MM-yyyy", "dd/MM/yy")
        for (pattern in formats) {
            try {
                val parsed = LocalDate.parse(cleaned, DateTimeFormatter.ofPattern(pattern))
                return parsed.toEpochDay()
            } catch (_: Exception) {
            }
        }
        // Try dd/MM without year -> assume current year
        val parts = cleaned.split("/", "-")
        if (parts.size == 2) {
            val day = parts[0].toIntOrNull()
            val month = parts[1].toIntOrNull()
            if (day != null && month != null && day in 1..31 && month in 1..12) {
                return try {
                    LocalDate.of(LocalDate.now().year, month, day).toEpochDay()
                } catch (_: Exception) {
                    fallbackEpochDay
                }
            }
        }
        return fallbackEpochDay
    }

    fun normalizeCategory(raw: String): String {
        val trimmed = raw.trim()
        val exact = VALID_CATEGORIES.firstOrNull { it.equals(trimmed, ignoreCase = true) }
        if (exact != null) return exact
        val lower = trimmed.lowercase(Locale("pt", "BR"))
        return when {
            lower.contains("mercado") || lower.contains("aliment") || lower.contains("padaria") || lower.contains("ifood") || lower.contains("restaurante") -> "Supermercado"
            lower.contains("moradia") || lower.contains("aluguel") || lower.contains("condom") -> "Moradia"
            lower.contains("luz") || lower.contains("energia") || lower.contains("água") || lower.contains("internet") || lower.contains("telefone") || lower.contains("fixa") || lower.contains("assinatura") -> "Contas Fixas"
            lower.contains("saúde") || lower.contains("saude") || lower.contains("farm") || lower.contains("drogaria") || lower.contains("médic") || lower.contains("hospital") -> "Saúde & Farmácia"
            lower.contains("uber") || lower.contains("99") || lower.contains("combust") || lower.contains("posto") || lower.contains("transporte") || lower.contains("estacionamento") -> "Transporte"
            lower.contains("escola") || lower.contains("faculdade") || lower.contains("curso") || lower.contains("educa") -> "Educação"
            lower.contains("lazer") || lower.contains("cinema") || lower.contains("viagem") || lower.contains("streaming") -> "Lazer"
            lower.contains("salário") || lower.contains("salario") || lower.contains("renda") || lower.contains("receb") -> "Salário / Renda"
            lower.contains("invest") || lower.contains("cdb") || lower.contains("tesouro") -> "Investimentos"
            lower.contains("emprést") || lower.contains("emprest") || lower.contains("financiamento") -> "Empréstimos"
            else -> "Outros"
        }
    }

    fun isLikelyDuplicate(
        item: ExtractedStatementItem,
        existingTransactions: List<FinanceTransaction>
    ): Boolean {
        val normTitle = item.description.trim().lowercase(Locale("pt", "BR"))
        return existingTransactions.any { tx ->
            val sameAmount = abs(tx.amountBrl - item.amountBrl) < 0.02
            val closeDate = abs(tx.dateEpochDay - item.dateEpochDay) <= 2L
            val txTitle = tx.title.trim().lowercase(Locale("pt", "BR"))
            val similarTitle = normTitle.isNotBlank() && txTitle.isNotBlank() &&
                (txTitle.contains(normTitle.take(8)) || normTitle.contains(txTitle.take(8)))
            sameAmount && (closeDate || similarTitle)
        }
    }

    /**
     * Analyzes 1..10 pages (receipts, Pix, boletos, screenshots, or PDF statements/invoices)
     * strictly on user tap via Gemini ("gemini-4-hydrogen", maxOutputTokens = 8192).
     */
    suspend fun analyzeFinancePages(
        context: Context,
        pages: List<StagedDocumentPage>,
        apiKeyOverride: String? = null
    ): Result<FinanceAiExtractionResult> = withContext(Dispatchers.IO) {
        try {
            val apiKey = (apiKeyOverride?.takeIf { it.isNotBlank() }
                ?: GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context)).trim()

            if (apiKey.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Configure sua chave da API Gemini no Hub ou em Configurações para usar a leitura inteligente de comprovantes e faturas.")
                )
            }
            if (pages.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Nenhuma imagem ou página de PDF selecionada para análise.")
                )
            }

            val todayStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            val endpoint =
                "https://generativelanguage.googleapis.com/v1beta/models/${GeminiMedicalExtractor.GEMINI_MODEL}:generateContent?key=$apiKey"

            val systemPrompt = """
                Você é um extrator financeiro de alta precisão para o aplicativo familiar brasileiro Omni.
                Data de referência (hoje): $todayStr.
                Analise as imagens anexadas, que podem ser:
                1) Um comprovante único (Pix, transferência, TED, recibo de maquininha/compra) ou um Boleto Bancário / conta de consumo (água, luz, internet, condomínio).
                2) Um extrato bancário ou fatura de cartão de crédito (PDF ou print contendo múltiplos lançamentos).

                Retorne EXCLUSIVAMENTE um JSON válido com a seguinte estrutura:
                {
                  "mode": "SINGLE_RECEIPT ou MULTI_STATEMENT",
                  "institutionHint": "Nome do banco/emissor identificado (ex: Nubank, Itaú, Inter, Bradesco, Santander, Caixa, C6) ou vazio",
                  "singleReceipt": {
                    "documentKind": "PIX | BOLETO | COMPRA | TRANSFERENCIA",
                    "transactionType": "EXPENSE | INCOME",
                    "title": "Descrição curta e clara para o extrato (ex: Pix para Maria Silva / Conta de Energia Enel / Supermercado Pão de Açúcar)",
                    "merchantOrPayee": "Nome do recebedor, estabelecimento ou beneficiário",
                    "amountBrl": 125.50,
                    "dateBr": "DD/MM/AAAA",
                    "dueDateBr": "DD/MM/AAAA (se for boleto/fatura com vencimento)",
                    "digitableLine": "Linha digitável ou código copia-e-cola se visível, senão vazio",
                    "suggestedCategory": "Uma entre: Moradia, Supermercado, Contas Fixas, Saúde & Farmácia, Transporte, Educação, Lazer, Salário / Renda, Investimentos, Empréstimos, Outros",
                    "paymentMethod": "PIX | DEBIT | CREDIT | CASH",
                    "isCreditCard": false,
                    "installmentCount": 1,
                    "isFutureBoleto": false,
                    "summaryPt": "Resumo curto em 1 frase"
                  },
                  "statementItems": [
                    {
                      "dateBr": "DD/MM/AAAA",
                      "description": "Nome limpo do estabelecimento ou lançamento",
                      "amountBrl": 49.90,
                      "type": "EXPENSE | INCOME",
                      "paymentMethod": "PIX | DEBIT | CREDIT | CASH",
                      "isCreditCard": false,
                      "installmentCount": 1,
                      "installmentIndex": 1,
                      "suggestedCategory": "Uma das categorias válidas acima"
                    }
                  ]
                }

                Regras importantes:
                - Se o documento for um comprovante único ou um boleto único, use "mode": "SINGLE_RECEIPT" e preencha "singleReceipt".
                - Se for um boleto a vencer ou conta para pagamento (não um comprovante já pago), marque "documentKind": "BOLETO" e "isFutureBoleto": true.
                - Se o documento for um extrato bancário ou fatura de cartão de crédito com 2 ou mais lançamentos listados, use "mode": "MULTI_STATEMENT" e preencha "statementItems" com todos os lançamentos legíveis (ignore linhas de "Saldo anterior", "Saldo do dia" ou "Total da fatura" para não duplicar).
                - Em faturas de cartão de crédito, marque "isCreditCard": true e "paymentMethod": "CREDIT", e extraia "installmentCount" e "installmentIndex" se houver indicação de parcela (ex: "02/06" -> installmentIndex = 2, installmentCount = 6).
                - Converta valores monetários brasileiros (ex: "R$ 1.234,56") para número decimal padrão JSON (1234.56) sempre positivo.
            """.trimIndent()

            val partsArray = JSONArray().apply {
                put(JSONObject().put("text", systemPrompt))
                pages.take(10).forEach { page ->
                    put(
                        JSONObject().put(
                            "inline_data",
                            JSONObject()
                                .put("mime_type", "image/jpeg")
                                .put("data", page.base64Jpeg)
                        )
                    )
                }
            }

            val payload = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put("parts", partsArray)
                    )
                )
                put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.1)
                        .put("maxOutputTokens", 8192)
                        .put("responseMimeType", "application/json")
                )
            }

            val conn = (URL(endpoint).openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                connectTimeout = 30_000
                readTimeout = 60_000
                doOutput = true
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
            }

            OutputStreamWriter(conn.outputStream, StandardCharsets.UTF_8).use { writer ->
                writer.write(payload.toString())
                writer.flush()
            }

            val code = conn.responseCode
            val stream = if (code in 200..299) conn.inputStream else conn.errorStream
            val responseText = BufferedReader(InputStreamReader(stream, StandardCharsets.UTF_8)).use {
                it.readText()
            }

            if (code !in 200..299) {
                return@withContext Result.failure(
                    IllegalStateException("Erro na API Gemini ($code): ${responseText.take(240)}")
                )
            }

            val root = JSONObject(responseText)
            val rawText = root.optJSONArray("candidates")
                ?.optJSONObject(0)
                ?.optJSONObject("content")
                ?.optJSONArray("parts")
                ?.optJSONObject(0)
                ?.optString("text")
                ?.trim()
                .orEmpty()

            if (rawText.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("A IA não retornou dados legíveis para o documento enviado.")
                )
            }

            val cleanJson = rawText
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()

            val parsed = JSONObject(cleanJson)
            val mode = parsed.optString("mode", "SINGLE_RECEIPT").uppercase(Locale.ROOT)
            val institutionHint = parsed.optString("institutionHint", "").trim()

            val singleObj = parsed.optJSONObject("singleReceipt")
            val todayEpoch = LocalDate.now().toEpochDay()
            val singleReceipt = if (singleObj != null) {
                val docKind = singleObj.optString("documentKind", "PIX").uppercase(Locale.ROOT)
                val txType = singleObj.optString("transactionType", "EXPENSE").uppercase(Locale.ROOT)
                val merchant = singleObj.optString("merchantOrPayee", "").trim()
                val rawTitle = singleObj.optString("title", "").trim()
                val finalTitle = when {
                    rawTitle.isNotBlank() -> rawTitle
                    merchant.isNotBlank() -> merchant
                    docKind == "BOLETO" -> "Boleto"
                    else -> "Comprovante"
                }
                val dateBr = singleObj.optString("dateBr", todayStr).trim()
                val dueDateBr = singleObj.optString("dueDateBr", dateBr).trim()
                val dateEpoch = parseBrDateToEpochDay(dateBr, todayEpoch)
                val dueEpoch = parseBrDateToEpochDay(dueDateBr, dateEpoch)
                val isCredit = singleObj.optBoolean("isCreditCard", false) ||
                    singleObj.optString("paymentMethod", "").equals("CREDIT", ignoreCase = true)
                val pm = when {
                    isCredit -> "CREDIT"
                    else -> singleObj.optString("paymentMethod", "PIX").uppercase(Locale.ROOT)
                        .takeIf { it in listOf("PIX", "DEBIT", "CREDIT", "CASH") } ?: "PIX"
                }
                ExtractedSingleReceipt(
                    documentKind = docKind,
                    transactionType = if (txType == "INCOME") "INCOME" else "EXPENSE",
                    title = finalTitle,
                    merchantOrPayee = merchant,
                    amountBrl = abs(singleObj.optDouble("amountBrl", 0.0)),
                    dateBr = dateBr.ifBlank { todayStr },
                    dateEpochDay = dateEpoch,
                    dueDateBr = dueDateBr.ifBlank { dateBr.ifBlank { todayStr } },
                    dueDateEpochDay = dueEpoch,
                    digitableLine = singleObj.optString("digitableLine", "").trim(),
                    suggestedCategory = normalizeCategory(singleObj.optString("suggestedCategory", "Outros")),
                    paymentMethod = pm,
                    isCreditCard = isCredit,
                    installmentCount = singleObj.optInt("installmentCount", 1).coerceIn(1, 24),
                    isFutureBoleto = singleObj.optBoolean("isFutureBoleto", docKind == "BOLETO"),
                    summaryPt = singleObj.optString("summaryPt", "").trim()
                )
            } else null

            val itemsArr = parsed.optJSONArray("statementItems") ?: JSONArray()
            val statementItems = mutableListOf<ExtractedStatementItem>()
            for (i in 0 until itemsArr.length()) {
                val itemObj = itemsArr.optJSONObject(i) ?: continue
                val amount = abs(itemObj.optDouble("amountBrl", 0.0))
                val desc = itemObj.optString("description", "").trim()
                if (amount <= 0.0 || desc.isBlank()) continue
                val dateBr = itemObj.optString("dateBr", todayStr).trim()
                val dateEpoch = parseBrDateToEpochDay(dateBr, todayEpoch)
                val isCredit = itemObj.optBoolean("isCreditCard", false) ||
                    itemObj.optString("paymentMethod", "").equals("CREDIT", ignoreCase = true)
                val pm = when {
                    isCredit -> "CREDIT"
                    else -> itemObj.optString("paymentMethod", "DEBIT").uppercase(Locale.ROOT)
                        .takeIf { it in listOf("PIX", "DEBIT", "CREDIT", "CASH") } ?: "DEBIT"
                }
                val instCount = itemObj.optInt("installmentCount", 1).coerceIn(1, 24)
                val instIdx = itemObj.optInt("installmentIndex", 1).coerceIn(1, instCount)
                val finalDesc = if (instCount > 1 && !desc.contains("/$instCount")) {
                    "$desc ($instIdx/$instCount)"
                } else {
                    desc
                }
                statementItems.add(
                    ExtractedStatementItem(
                        dateBr = dateBr.ifBlank {
                            LocalDate.ofEpochDay(dateEpoch).format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
                        },
                        dateEpochDay = dateEpoch,
                        description = finalDesc,
                        amountBrl = amount,
                        type = if (itemObj.optString("type", "EXPENSE").equals("INCOME", ignoreCase = true)) "INCOME" else "EXPENSE",
                        paymentMethod = pm,
                        isCreditCard = isCredit,
                        installmentCount = instCount,
                        installmentIndex = instIdx,
                        suggestedCategory = normalizeCategory(itemObj.optString("suggestedCategory", "Outros"))
                    )
                )
            }

            val resolvedMode = when {
                mode == "MULTI_STATEMENT" && statementItems.isNotEmpty() -> "MULTI_STATEMENT"
                statementItems.size >= 2 && (singleReceipt == null || singleReceipt.amountBrl <= 0.0) -> "MULTI_STATEMENT"
                else -> "SINGLE_RECEIPT"
            }

            Result.success(
                FinanceAiExtractionResult(
                    mode = resolvedMode,
                    institutionHint = institutionHint,
                    singleReceipt = singleReceipt,
                    statementItems = statementItems
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

object FinanceMonthlyReportExporter {

    private fun formatCurrencyBr(amount: Double): String {
        return String.format(Locale("pt", "BR"), "R$ %,.2f", amount)
    }

    fun exportMonthCsv(
        context: Context,
        yearMonth: YearMonth,
        transactions: List<FinanceTransaction>
    ): Result<File> {
        return try {
            val monthTx = transactions
                .filter { YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) == yearMonth }
                .sortedByDescending { it.dateEpochDay }

            val fileName = "Extrato_Omni_${yearMonth}.csv"
            val outFile = File(context.filesDir, fileName)
            val dateFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")

            FileOutputStream(outFile).use { fos ->
                // UTF-8 BOM for Excel compatibility
                fos.write(byteArrayOf(0xEF.toByte(), 0xBB.toByte(), 0xBF.toByte()))
                OutputStreamWriter(fos, StandardCharsets.UTF_8).use { writer ->
                    writer.write("Data;Descricao;Categoria;Conta_Cartao;Forma_Pagamento;Tipo;Status;Recorrente;Valor_BRL\n")
                    for (tx in monthTx) {
                        val dateStr = try {
                            LocalDate.ofEpochDay(tx.dateEpochDay).format(dateFormatter)
                        } catch (_: Exception) {
                            ""
                        }
                        val cleanTitle = tx.title.replace(";", ",").replace("\n", " ").trim()
                        val cleanCat = tx.category.replace(";", ",").trim()
                        val cleanBank = tx.accountName.ifBlank { "Carteira / Geral" }.replace(";", ",").trim()
                        val paymentLabel = tx.paymentMethodLabelPt
                        val typeLabel = when (tx.type) {
                            "INCOME" -> "Entrada"
                            "TRANSFER" -> "Transferencia"
                            else -> "Saida"
                        }
                        val statusLabel = if (tx.isPaid) "Liquidado" else "Fatura/Pendente"
                        val recurringLabel = if (tx.isRecurring) "Sim" else "Nao"
                        val amountStr = String.format(Locale("pt", "BR"), "%.2f", tx.amountBrl)
                        writer.write("$dateStr;$cleanTitle;$cleanCat;$cleanBank;$paymentLabel;$typeLabel;$statusLabel;$recurringLabel;$amountStr\n")
                    }
                    writer.flush()
                }
            }
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exportMonthPdf(
        context: Context,
        yearMonth: YearMonth,
        household: Household,
        transactions: List<FinanceTransaction>,
        subscriptions: List<SubscriptionBill>,
        savingsGoals: List<SavingsGoal>,
        loans: List<LoanRecord>
    ): Result<File> {
        return try {
            val monthTx = transactions
                .filter { YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) == yearMonth }
                .sortedByDescending { it.dateEpochDay }

            val prevMonth = yearMonth.minusMonths(1)
            val prevMonthExpenses = transactions
                .filter {
                    YearMonth.from(LocalDate.ofEpochDay(it.dateEpochDay)) == prevMonth &&
                        it.type == "EXPENSE"
                }
                .sumOf { it.amountBrl }

            val monthInflows = monthTx.filter { it.type == "INCOME" && it.isPaid }.sumOf { it.amountBrl }
            val monthOutflowsPaid = monthTx.filter { it.type == "EXPENSE" && it.isPaid }.sumOf { it.amountBrl }
            val monthCreditOpen = monthTx.filter { it.type == "EXPENSE" && it.isCreditCard && !it.isPaid }.sumOf { it.amountBrl }
            val monthTotalExpenses = monthTx.filter { it.type == "EXPENSE" }.sumOf { it.amountBrl }

            val activeSubsTotal = subscriptions.filter { it.active }.sumOf { it.amountBrl }
            val freeRealBalance = monthInflows - monthOutflowsPaid - monthCreditOpen

            val categoryTotals = monthTx
                .filter { it.type == "EXPENSE" }
                .groupBy { it.category.ifBlank { "Outros" } }
                .mapValues { (_, list) -> list.sumOf { it.amountBrl } }
                .entries
                .sortedByDescending { it.value }

            val accounts = BankAccountCatalog.calculateCurrentBalances(
                BankAccountCatalog.ensureDefaultAccounts(household.bankAccounts),
                transactions,
                yearMonth.toString()
            )
            val payableLoans = loans.filter { !it.isSettled && it.role == "PAYABLE" }
            val receivableLoans = loans.filter { !it.isSettled && it.role == "RECEIVABLE" }

            val pdfDoc = PdfDocument()
            val pageWidth = 595
            val pageHeight = 842
            var pageNumber = 1
            var pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
            var page = pdfDoc.startPage(pageInfo)
            var canvas: Canvas = page.canvas
            var y = 42f

            val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(15, 23, 42)
                textSize = 18f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val subTitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(71, 85, 105)
                textSize = 11f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val sectionPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(30, 58, 138)
                textSize = 13f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyBoldPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(15, 23, 42)
                textSize = 10.5f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            }
            val bodyPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(51, 65, 85)
                textSize = 10f
                typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            }
            val cardBgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(241, 245, 249)
                style = Paint.Style.FILL
            }
            val dividerPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = AndroidColor.rgb(226, 232, 240)
                strokeWidth = 1f
            }

            fun startNewPageIfNeeded(requiredHeight: Float) {
                if (y + requiredHeight > pageHeight - 40f) {
                    pdfDoc.finishPage(page)
                    pageNumber++
                    pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNumber).create()
                    page = pdfDoc.startPage(pageInfo)
                    canvas = page.canvas
                    y = 42f
                }
            }

            val monthNamesPt = listOf(
                "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
                "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
            )
            val monthLabel = "${monthNamesPt[yearMonth.monthValue - 1]} de ${yearMonth.year}"

            // Header
            canvas.drawText("Relatório Financeiro Mensal — ${household.name}", 36f, y, titlePaint)
            y += 18f
            canvas.drawText(
                "Competência: $monthLabel  •  Gerado em ${LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))}",
                36f,
                y,
                subTitlePaint
            )
            y += 16f
            canvas.drawLine(36f, y, pageWidth - 36f, y, dividerPaint)
            y += 18f

            // Summary Box
            val summaryBox = RectF(36f, y, pageWidth - 36f, y + 84f)
            canvas.drawRoundRect(summaryBox, 8f, 8f, cardBgPaint)
            canvas.drawText("1. Resumo de Fluxo de Caixa do Mês", 48f, y + 20f, sectionPaint)
            canvas.drawText("Entradas Liquidadas: ${formatCurrencyBr(monthInflows)}", 48f, y + 40f, bodyBoldPaint)
            canvas.drawText("Saídas Liquidadas (Pix/Débito/Dinheiro): ${formatCurrencyBr(monthOutflowsPaid)}", 48f, y + 56f, bodyPaint)
            canvas.drawText("Faturas de Cartão do Mês (Aberto): ${formatCurrencyBr(monthCreditOpen)}", 48f, y + 72f, bodyPaint)

            canvas.drawText("Saldo Livre Real do Mês:", 320f, y + 40f, bodyBoldPaint)
            canvas.drawText(formatCurrencyBr(freeRealBalance), 460f, y + 40f, bodyBoldPaint)
            canvas.drawText("Contas Fixas Ativas: ${formatCurrencyBr(activeSubsTotal)}", 320f, y + 56f, bodyPaint)

            if (prevMonthExpenses > 0.0) {
                val diffPct = ((monthTotalExpenses - prevMonthExpenses) / prevMonthExpenses) * 100.0
                val sign = if (diffPct >= 0) "+" else ""
                canvas.drawText(
                    String.format(Locale("pt", "BR"), "Vs. mês anterior: %s%.1f%%", sign, diffPct),
                    320f,
                    y + 72f,
                    bodyPaint
                )
            }
            y += 102f

            // Section 2: Expenses by Category
            startNewPageIfNeeded(90f)
            canvas.drawText("2. Gastos por Categoria ($monthLabel)", 36f, y, sectionPaint)
            y += 16f
            if (categoryTotals.isEmpty()) {
                canvas.drawText("Nenhuma despesa registrada neste mês.", 44f, y, bodyPaint)
                y += 18f
            } else {
                val totalExp = monthTotalExpenses.coerceAtLeast(0.01)
                for ((cat, value) in categoryTotals) {
                    startNewPageIfNeeded(18f)
                    val pct = ((value / totalExp) * 100.0).roundToInt()
                    canvas.drawText("• $cat", 44f, y, bodyBoldPaint)
                    canvas.drawText("${formatCurrencyBr(value)} ($pct%)", 380f, y, bodyPaint)
                    y += 15f
                }
                y += 8f
            }

            // Section 3: Accounts & Credit Card Invoices
            startNewPageIfNeeded(90f)
            canvas.drawText("3. Contas Bancárias, Carteira e Faturas de Cartão", 36f, y, sectionPaint)
            y += 16f
            for (acc in accounts) {
                startNewPageIfNeeded(32f)
                val curInv = BankAccountCatalog.openInvoiceForMonthBrl(acc.id, yearMonth.toString(), transactions)
                val futInv = BankAccountCatalog.totalFutureInvoicesBrl(acc.id, yearMonth.toString(), transactions)
                if (acc.isCashOrWallet()) {
                    canvas.drawText(
                        "• ${acc.name} (Sem crédito/fatura) — Saldo disponível: ${formatCurrencyBr(acc.currentBalanceBrl)}",
                        44f,
                        y,
                        bodyBoldPaint
                    )
                    y += 16f
                } else {
                    canvas.drawText(
                        "• ${acc.name} (${acc.institution}) — Saldo Conta: ${formatCurrencyBr(acc.currentBalanceBrl)}",
                        44f,
                        y,
                        bodyBoldPaint
                    )
                    y += 14f
                    canvas.drawText(
                        "   Fatura Atual: ${formatCurrencyBr(curInv)}  |  Parcelas Futuras: ${formatCurrencyBr(futInv)}  |  Limite: ${formatCurrencyBr(acc.creditLimitBrl)} (${acc.creditLimitUsagePercent}%)",
                        44f,
                        y,
                        bodyPaint
                    )
                    y += 16f
                }
            }
            y += 6f

            // Section 4: Loans & Goals
            startNewPageIfNeeded(80f)
            canvas.drawText("4. Posição de Empréstimos e Metas / Caixinhas", 36f, y, sectionPaint)
            y += 16f
            val totalPayableRemaining = payableLoans.sumOf { it.remainingAmountBrl }
            val totalReceivableRemaining = receivableLoans.sumOf { it.remainingAmountBrl }
            canvas.drawText(
                "• Empréstimos A Pagar (${payableLoans.size} ativos): Saldo Devedor Total ${formatCurrencyBr(totalPayableRemaining)}",
                44f,
                y,
                bodyPaint
            )
            y += 15f
            canvas.drawText(
                "• Empréstimos A Receber (${receivableLoans.size} ativos): Saldo a Receber Total ${formatCurrencyBr(totalReceivableRemaining)}",
                44f,
                y,
                bodyPaint
            )
            y += 15f
            if (savingsGoals.isNotEmpty()) {
                for (goal in savingsGoals.take(6)) {
                    startNewPageIfNeeded(16f)
                    val linkedInfo = if (goal.purposeOrInstitution.isNotBlank()) " [${goal.purposeOrInstitution}]" else ""
                    canvas.drawText(
                        "• Meta ${goal.title}$linkedInfo: ${formatCurrencyBr(goal.currentAmountBrl)} de ${formatCurrencyBr(goal.targetAmountBrl)} (Falta ${formatCurrencyBr(goal.remainingAmountBrl)})",
                        44f,
                        y,
                        bodyPaint
                    )
                    y += 15f
                }
            }
            y += 10f

            // Section 5: Statement Table
            startNewPageIfNeeded(70f)
            canvas.drawText("5. Extrato de Lançamentos do Mês (${monthTx.size} itens)", 36f, y, sectionPaint)
            y += 16f
            val dateFmt = DateTimeFormatter.ofPattern("dd/MM/yyyy")
            for (tx in monthTx.take(65)) {
                startNewPageIfNeeded(18f)
                val dStr = try {
                    LocalDate.ofEpochDay(tx.dateEpochDay).format(dateFmt)
                } catch (_: Exception) {
                    ""
                }
                val sign = when (tx.type) {
                    "INCOME" -> "+"
                    "TRANSFER" -> "⇄"
                    else -> "-"
                }
                val recTag = if (tx.isRecurring) " [Recorrente]" else ""
                val lineLeft = "$dStr  •  ${tx.title.take(34)}$recTag"
                val lineMid = "${tx.category.take(16)} (${tx.paymentMethodLabelPt})"
                val lineRight = "$sign ${formatCurrencyBr(tx.amountBrl)}"
                canvas.drawText(lineLeft, 44f, y, bodyBoldPaint)
                canvas.drawText(lineMid, 290f, y, bodyPaint)
                canvas.drawText(lineRight, 465f, y, bodyBoldPaint)
                y += 15f
            }

            pdfDoc.finishPage(page)
            val fileName = "Relatorio_Financas_${yearMonth}.pdf"
            val outFile = File(context.filesDir, fileName)
            FileOutputStream(outFile).use { fos ->
                pdfDoc.writeTo(fos)
            }
            pdfDoc.close()
            Result.success(outFile)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openOrShareExportedFile(
        context: Context,
        file: File,
        mimeType: String,
        chooserTitle: String,
        preferDirectView: Boolean = false,
        onError: (String) -> Unit = {}
    ) {
        try {
            val authority = "${context.packageName}.fileprovider"
            val uri = FileProvider.getUriForFile(context, authority, file)
            if (preferDirectView) {
                val viewIntent = Intent(Intent.ACTION_VIEW).apply {
                    setDataAndType(uri, mimeType)
                    clipData = ClipData.newRawUri(file.name, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                if (viewIntent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(viewIntent)
                    return
                }
            }
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = mimeType
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, file.name)
                clipData = ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val chooser = Intent.createChooser(shareIntent, chooserTitle).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
        } catch (e: Exception) {
            onError("Não foi possível abrir ou compartilhar o arquivo: ${e.localizedMessage ?: "erro desconhecido"}")
        }
    }
}
