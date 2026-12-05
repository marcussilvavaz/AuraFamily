package com.example.data

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color as AndroidColor
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.util.Base64
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.BinaryBitmap
import com.google.zxing.DecodeHintType
import com.google.zxing.MultiFormatReader
import com.google.zxing.RGBLuminanceSource
import com.google.zxing.common.GlobalHistogramBinarizer
import com.google.zxing.common.HybridBinarizer
import com.google.zxing.qrcode.QRCodeWriter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStreamWriter
import java.nio.charset.StandardCharsets
import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.EnumMap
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
    val pixCode: String = "",
    val suggestedCategory: String = "Outros",
    val paymentMethod: String = "PIX", // "PIX" | "DEBIT" | "CREDIT" | "CASH"
    val isCreditCard: Boolean = false,
    val installmentCount: Int = 1,
    val isFutureBoleto: Boolean = false,
    val summaryPt: String = ""
) {
    val barcode: String
        get() = digitableLine

    val type: String
        get() = transactionType
}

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
    val statementItems: List<ExtractedStatementItem> = emptyList(),
    val usedModel: String = ""
)

data class MonthlyFinanceAiAnalysisResult(
    val yearMonth: String,
    val headlinePt: String,
    val insights: List<String>,
    val freeRealBalanceBrl: Double,
    val realExpensesBrl: Double,
    val openCreditInvoiceBrl: Double,
    val futureInstallmentsBrl: Double,
    val usedModel: String = ""
) {
    val headline: String
        get() = headlinePt

    val realSpentBrl: Double
        get() = realExpensesBrl
}

data class ScannedBillCodes(
    val pixCode: String = "",
    val barcode: String = ""
)

/**
 * Payload intermediário seguro capturado sincronicamente em `MainActivity` (`onCreate` / `onNewIntent`)
 * quando o usuário compartilha uma fatura, boleto, extrato ou comprovante (PDF, foto, print ou texto)
 * de um app de banco/WhatsApp/e-mail para o Omni.
 *
 * Os streams `content://` são copiados imediatamente para arquivos temporários em `cacheDir`
 * antes de iniciar qualquer corrotina assíncrona, e limpos via [cleanupCachedFiles] após o processamento.
 */
data class SharedFinanceIncomingPayload(
    val id: String = UUID.randomUUID().toString(),
    val cachedFiles: List<File> = emptyList(),
    val isPdfSource: Boolean = false,
    val sharedText: String = "",
    val sourceMimeType: String = ""
) {
    val hasContent: Boolean
        get() = cachedFiles.isNotEmpty() || sharedText.isNotBlank()

    fun cleanupCachedFiles() {
        cachedFiles.forEach { file ->
            runCatching {
                if (file.exists()) {
                    file.delete()
                }
            }
        }
    }
}

enum class SharedBillAutoSaveDecision {
    AUTO_SAVE,
    FALLBACK_REVIEW_MISSING_AMOUNT_OR_TITLE,
    FALLBACK_REVIEW_DUPLICATE,
    FALLBACK_REVIEW_MISSING_API_KEY,
    FALLBACK_REVIEW_MULTI_STATEMENT
}

data class SharedBillEvaluation(
    val decision: SharedBillAutoSaveDecision,
    val receiptForSaveOrReview: ExtractedSingleReceipt,
    val statementItems: List<ExtractedStatementItem> = emptyList(),
    val institutionHint: String = "",
    val fallbackReasonPt: String = "",
    val usedModel: String = ""
) {
    val extractionResult: FinanceAiExtractionResult
        get() = FinanceAiExtractionResult(
            mode = if (statementItems.isNotEmpty()) "MULTI_STATEMENT" else "SINGLE_RECEIPT",
            institutionHint = institutionHint,
            singleReceipt = receiptForSaveOrReview,
            statementItems = statementItems,
            usedModel = usedModel
        )
}

data class AutoSavedSharedBillSummary(
    val transactionId: String,
    val linkedTaskId: String = "",
    val title: String,
    val amountBrl: Double,
    val dateEpochDay: Long,
    val dateBr: String = "",
    val category: String,
    val accountId: String,
    val accountName: String,
    val isPaid: Boolean,
    val isFutureBoleto: Boolean = false,
    val digitableLine: String,
    val pixCode: String,
    val transactionType: String = "EXPENSE",
    val privacyScope: String = PrivacyScope.FAMILY,
    val paymentMethod: String = "PIX"
) {
    val type: String
        get() = transactionType

    val isPendingBill: Boolean
        get() = isFutureBoleto || (transactionType == "EXPENSE" && !isPaid)
}

/**
 * Extrator seguro de `ACTION_SEND` e `ACTION_SEND_MULTIPLE` chamado na `MainActivity`.
 * Copia streams `content://` sincronicamente para `cacheDir/omni_shared_fin` e marca o `Intent`
 * como consumido (`EXTRA_OMNI_SHARE_CONSUMED = true`) para jamais reprocessar ao girar a tela.
 */
object SharedFinanceIntentCapture {
    const val EXTRA_OMNI_SHARE_CONSUMED = "com.auramanager.app.EXTRA_OMNI_SHARE_CONSUMED"

    fun isShareIntent(intent: Intent?): Boolean {
        if (intent == null) return false
        if (intent.getBooleanExtra(EXTRA_OMNI_SHARE_CONSUMED, false)) return false
        val action = intent.action ?: return false
        return action == Intent.ACTION_SEND || action == Intent.ACTION_SEND_MULTIPLE
    }

    fun extractAndCacheFromIntent(context: Context, intent: Intent?): SharedFinanceIncomingPayload? {
        if (!isShareIntent(intent) || intent == null) return null

        val action = intent.action.orEmpty()
        val declaredMime = intent.type?.trim()?.lowercase(Locale.ROOT).orEmpty()

        val rawText = buildString {
            val extraText = intent.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
            if (extraText.isNotBlank()) {
                append(extraText)
            } else {
                val clip = intent.clipData
                if (clip != null && clip.itemCount > 0) {
                    val clipText = clip.getItemAt(0)?.text?.toString()?.trim().orEmpty()
                    if (clipText.isNotBlank()) append(clipText)
                }
            }
        }.trim()

        val uris = mutableListOf<android.net.Uri>()
        if (action == Intent.ACTION_SEND) {
            @Suppress("DEPRECATION")
            val singleUri = intent.getParcelableExtra<android.net.Uri>(Intent.EXTRA_STREAM)
            if (singleUri != null) {
                uris.add(singleUri)
            }
        } else if (action == Intent.ACTION_SEND_MULTIPLE) {
            @Suppress("DEPRECATION")
            val multiUris = intent.getParcelableArrayListExtra<android.net.Uri>(Intent.EXTRA_STREAM)
            if (!multiUris.isNullOrEmpty()) {
                uris.addAll(multiUris.filterNotNull())
            }
        }

        val clipData = intent.clipData
        if (clipData != null) {
            for (i in 0 until clipData.itemCount) {
                val clipUri = clipData.getItemAt(i)?.uri
                if (clipUri != null && clipUri !in uris) {
                    uris.add(clipUri)
                }
            }
        }

        // Marca o Intent imediatamente como consumido e limpa extras para não reprocessar ao girar a tela
        intent.putExtra(EXTRA_OMNI_SHARE_CONSUMED, true)
        intent.action = Intent.ACTION_MAIN
        intent.removeExtra(Intent.EXTRA_STREAM)
        intent.removeExtra(Intent.EXTRA_TEXT)
        runCatching { intent.clipData = null }

        val shareCacheDir = File(context.cacheDir, "omni_shared_fin").apply { mkdirs() }
        val copiedFiles = mutableListOf<File>()
        var detectedPdf = declaredMime.contains("pdf")

        uris.take(10).forEachIndexed { idx, uri ->
            runCatching {
                val resolverMime = runCatching {
                    context.contentResolver.getType(uri)?.lowercase(Locale.ROOT).orEmpty()
                }.getOrDefault("")
                val pathHint = uri.lastPathSegment?.lowercase(Locale.ROOT).orEmpty()
                val looksPdfByMimeOrPath = resolverMime.contains("pdf") ||
                    declaredMime.contains("pdf") ||
                    pathHint.endsWith(".pdf")
                val initialExt = if (looksPdfByMimeOrPath) "pdf" else "jpg"
                val destFile = File(
                    shareCacheDir,
                    "shared_fin_${System.currentTimeMillis()}_${idx}_${UUID.randomUUID().toString().take(6)}.$initialExt"
                )
                val copiedBytes = openUriInputStream(context, uri)?.use { input ->
                    FileOutputStream(destFile).use { output ->
                        input.copyTo(output)
                    }
                } ?: 0L

                if (copiedBytes > 0L && destFile.exists() && destFile.length() > 0L) {
                    val isPdfMagic = hasPdfMagicHeader(destFile)
                    if (looksPdfByMimeOrPath || isPdfMagic) {
                        detectedPdf = true
                        val finalPdfFile = if (destFile.extension.equals("pdf", ignoreCase = true)) {
                            destFile
                        } else {
                            val renamed = File(destFile.parentFile, destFile.nameWithoutExtension + ".pdf")
                            if (destFile.renameTo(renamed)) renamed else destFile
                        }
                        copiedFiles.add(finalPdfFile)
                    } else {
                        copiedFiles.add(destFile)
                    }
                } else {
                    runCatching { destFile.delete() }
                }
            }
        }

        if (copiedFiles.isEmpty() && rawText.isBlank()) {
            return null
        }

        return SharedFinanceIncomingPayload(
            cachedFiles = copiedFiles,
            isPdfSource = detectedPdf,
            sharedText = rawText,
            sourceMimeType = declaredMime.ifBlank { if (detectedPdf) "application/pdf" else "text/plain" }
        )
    }

    private fun openUriInputStream(context: Context, uri: android.net.Uri): java.io.InputStream? {
        return runCatching {
            if (uri.scheme.equals("file", ignoreCase = true)) {
                val path = uri.path
                if (!path.isNullOrBlank()) java.io.FileInputStream(File(path)) else null
            } else {
                context.contentResolver.openInputStream(uri)
            }
        }.getOrNull()
    }

    private fun hasPdfMagicHeader(file: File): Boolean {
        return runCatching {
            if (!file.exists() || file.length() < 4L) return false
            val header = ByteArray(4)
            java.io.FileInputStream(file).use { fis ->
                val read = fis.read(header)
                read == 4 &&
                    header[0] == 0x25.toByte() && // '%'
                    header[1] == 0x50.toByte() && // 'P'
                    header[2] == 0x44.toByte() && // 'D'
                    header[3] == 0x46.toByte()    // 'F'
            }
        }.getOrDefault(false)
    }
}

/**
 * Decodificador local (100% offline, zero alucinação) de QR Code Pix (`000201...` EMVCo BR Code)
 * e códigos de barras 1D a partir de páginas renderizadas de PDF, fotos, prints ou texto de faturas/boletos.
 */
object LocalPixAndBarcodeScanner {

    fun isEmvPixPayload(raw: String): Boolean {
        val trimmed = raw.trim()
        return trimmed.startsWith("000201") &&
            (trimmed.contains("br.gov.bcb.pix", ignoreCase = true) || trimmed.length >= 36)
    }

    fun looksLikeBarcodeOrDigitableLine(raw: String): Boolean {
        val digitsOnly = raw.filter { it.isDigit() }
        return digitsOnly.length in 44..48 && !raw.trim().startsWith("000201")
    }

    /**
     * Extrai localmente (sem IA) códigos Pix Copia e Cola (`000201...` ou Chave Pix explícita)
     * e Linha Digitável de Código de Barras (44 a 48 dígitos, com ou sem pontos/espaços/hifens)
     * de um texto compartilhado via `ACTION_SEND` (`text/plain`).
     */
    fun extractFromPlainText(rawText: String): ScannedBillCodes {
        val text = rawText.trim()
        if (text.isBlank()) return ScannedBillCodes()

        var foundPix = ""
        var foundBarcode = ""

        // 1. Procura payload EMVCo Pix Copia e Cola (000201...)
        val emvRegex = Regex("""(000201[\w.\-@*:/+]{30,550})""")
        val emvMatch = emvRegex.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (emvMatch.isNotBlank() && isEmvPixPayload(emvMatch)) {
            foundPix = emvMatch
        }

        // 2. Procura Linha Digitável / Código de Barras (44 a 48 dígitos agrupados por espaços, pontos ou hifens)
        val textWithoutEmv = if (foundPix.isNotBlank()) text.replace(foundPix, " ") else text
        val candidateBarcodeRegex = Regex("""(?:\d[\d.\-\s]{42,68}\d)""")
        for (match in candidateBarcodeRegex.findAll(textWithoutEmv)) {
            val candidate = match.value.trim()
            val digitsOnly = candidate.filter { it.isDigit() }
            if (digitsOnly.length in 44..48 && !candidate.startsWith("000201")) {
                foundBarcode = digitsOnly
                break
            }
        }

        return ScannedBillCodes(
            pixCode = foundPix,
            barcode = foundBarcode
        )
    }

    /**
     * Extrai o valor em R$ diretamente do campo 54 do payload EMV Pix (`530398654LLVALOR...`)
     * ou de padrões monetários explícitos no texto (`R$ 149,90`), servindo como fallback local determinístico.
     */
    fun extractAmountBrlFromTextOrEmvPix(rawText: String, pixCode: String = ""): Double {
        val emvCandidate = pixCode.ifBlank { extractFromPlainText(rawText).pixCode }
        if (isEmvPixPayload(emvCandidate)) {
            // No padrão BR Code EMVCo, tag 53 = "986" (BRL -> "5303986") seguido opcionalmente pela tag 54 (Transaction Amount)
            val idx53 = emvCandidate.indexOf("5303986")
            if (idx53 >= 0 && idx53 + 11 <= emvCandidate.length) {
                val after53 = emvCandidate.substring(idx53 + 7)
                if (after53.startsWith("54") && after53.length >= 5) {
                    val len = after53.substring(2, 4).toIntOrNull() ?: 0
                    if (len in 1..13 && 4 + len <= after53.length) {
                        val valStr = after53.substring(4, 4 + len)
                        val parsedVal = valStr.toDoubleOrNull()
                        if (parsedVal != null && parsedVal > 0.0) {
                            return parsedVal
                        }
                    }
                }
            }
        }

        val cleanText = rawText.trim()
        if (cleanText.isNotBlank()) {
            val brlRegex = Regex("""(?:R\$\s*|valor[:\s]+R?\$?\s*)(\d{1,3}(?:\.\d{3})*,\d{2}|\d+[.,]\d{2})""", RegexOption.IGNORE_CASE)
            val match = brlRegex.find(cleanText)?.groupValues?.getOrNull(1).orEmpty()
            if (match.isNotBlank()) {
                val normalized = if (match.contains(",")) {
                    match.replace(".", "").replace(",", ".")
                } else {
                    match
                }
                val value = normalized.toDoubleOrNull() ?: 0.0
                if (value > 0.0) return value
            }
        }
        return 0.0
    }

    fun scanPages(pages: List<StagedDocumentPage>): ScannedBillCodes {
        var foundPix = ""
        var foundBarcode = ""
        for (page in pages) {
            if (page.base64Jpeg.isBlank()) continue
            val scanned = decodeFromBase64Jpeg(page.base64Jpeg)
            if (foundPix.isBlank() && scanned.pixCode.isNotBlank()) {
                foundPix = scanned.pixCode
            }
            if (foundBarcode.isBlank() && scanned.barcode.isNotBlank()) {
                foundBarcode = scanned.barcode
            }
            if (foundPix.isNotBlank() && foundBarcode.isNotBlank()) break
        }
        return ScannedBillCodes(pixCode = foundPix, barcode = foundBarcode)
    }

    fun decodeFromBase64Jpeg(base64Jpeg: String): ScannedBillCodes {
        return runCatching {
            val cleanBase64 = base64Jpeg.substringAfter("base64,", base64Jpeg).trim()
            val bytes = Base64.decode(cleanBase64, Base64.DEFAULT)
            val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return ScannedBillCodes()
            try {
                decodeFromBitmap(bitmap)
            } finally {
                // Não recicla em testes caso seja reutilizado, mas libera referência local
            }
        }.getOrDefault(ScannedBillCodes())
    }

    fun decodeFromBitmap(bitmap: Bitmap): ScannedBillCodes {
        var foundPix = ""
        var foundBarcode = ""

        val candidates = buildCandidateBitmaps(bitmap)
        for (candidate in candidates) {
            val decodedStrings = decodeAllSymbolsFromSingleBitmap(candidate)
            for (raw in decodedStrings) {
                val cleaned = raw.trim()
                if (cleaned.isBlank()) continue
                if (isEmvPixPayload(cleaned)) {
                    if (foundPix.isBlank()) foundPix = cleaned
                } else if (looksLikeBarcodeOrDigitableLine(cleaned)) {
                    if (foundBarcode.isBlank()) foundBarcode = cleaned
                } else if (cleaned.contains("br.gov.bcb.pix", ignoreCase = true) && foundPix.isBlank()) {
                    foundPix = cleaned
                }
            }
            if (foundPix.isNotBlank() && foundBarcode.isNotBlank()) break
        }
        return ScannedBillCodes(pixCode = foundPix, barcode = foundBarcode)
    }

    private fun buildCandidateBitmaps(source: Bitmap): List<Bitmap> {
        val list = mutableListOf(source)
        val w = source.width
        val h = source.height
        if (w >= 300 && h >= 300) {
            // Faturas e boletos costumam posicionar o QR Code Pix no rodapé (metade inferior) ou nos cantos inferiores
            runCatching {
                list.add(Bitmap.createBitmap(source, 0, h / 2, w, h - h / 2))
                list.add(Bitmap.createBitmap(source, 0, (h * 0.55).toInt(), w, (h * 0.45).toInt()))
                list.add(Bitmap.createBitmap(source, w / 3, h / 2, w - w / 3, h - h / 2))
                list.add(Bitmap.createBitmap(source, 0, h / 2, (w * 0.66).toInt(), h - h / 2))
                list.add(Bitmap.createBitmap(source, 0, 0, w, h / 2))
            }
        }
        return list
    }

    private fun decodeAllSymbolsFromSingleBitmap(bitmap: Bitmap): List<String> {
        val results = mutableListOf<String>()
        return runCatching {
            val width = bitmap.width
            val height = bitmap.height
            if (width <= 0 || height <= 0) return emptyList()
            val pixels = IntArray(width * height)
            bitmap.getPixels(pixels, 0, width, 0, 0, width, height)
            val source = RGBLuminanceSource(width, height, pixels)

            val qrHints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                put(DecodeHintType.TRY_HARDER, java.lang.Boolean.TRUE)
                put(DecodeHintType.POSSIBLE_FORMATS, listOf(BarcodeFormat.QR_CODE))
                put(DecodeHintType.CHARACTER_SET, "UTF-8")
            }
            val barHints = EnumMap<DecodeHintType, Any>(DecodeHintType::class.java).apply {
                put(DecodeHintType.TRY_HARDER, java.lang.Boolean.TRUE)
                put(
                    DecodeHintType.POSSIBLE_FORMATS,
                    listOf(
                        BarcodeFormat.ITF,
                        BarcodeFormat.CODE_128,
                        BarcodeFormat.CODE_39,
                        BarcodeFormat.EAN_13,
                        BarcodeFormat.QR_CODE
                    )
                )
            }

            val reader = MultiFormatReader()
            for (binarizer in listOf(HybridBinarizer(source), GlobalHistogramBinarizer(source))) {
                val binaryBitmap = BinaryBitmap(binarizer)
                runCatching {
                    val res = reader.decode(binaryBitmap, qrHints)
                    val txt = res.text?.trim().orEmpty()
                    if (txt.isNotBlank() && txt !in results) results.add(txt)
                }
                runCatching {
                    val res = reader.decode(binaryBitmap, barHints)
                    val txt = res.text?.trim().orEmpty()
                    if (txt.isNotBlank() && txt !in results) results.add(txt)
                }
            }
            results
        }.getOrDefault(results)
    }

    /**
     * Gera um Bitmap contendo um QR Code real a partir de um payload Pix (`000201...`),
     * útil para testes unitários/Robolectric e compartilhamento.
     */
    fun generateQrCodeBitmap(payload: String, sizePx: Int = 320): Bitmap {
        val matrix = QRCodeWriter().encode(payload, BarcodeFormat.QR_CODE, sizePx, sizePx)
        val bmp = Bitmap.createBitmap(sizePx, sizePx, Bitmap.Config.ARGB_8888)
        for (x in 0 until sizePx) {
            for (y in 0 until sizePx) {
                bmp.setPixel(x, y, if (matrix.get(x, y)) AndroidColor.BLACK else AndroidColor.WHITE)
            }
        }
        return bmp
    }
}

object GeminiFinanceExtractor {

    private val VALID_CATEGORIES = listOf(
        "Moradia", "Supermercado", "Contas Fixas", "Saúde & Farmácia",
        "Transporte", "Educação", "Lazer", "Salário / Renda",
        "Investimentos", "Empréstimos", "Outros"
    )

    /**
     * Determina o perfil de IA para leitura financeira:
     * - PDF ou documento com múltiplas páginas -> [GeminiTaskTier.COMPLEX] (começa em `gemini-4-neon`)
     * - Foto única ou print de recibo/boleto -> [GeminiTaskTier.FAST] (começa em `gemini-4-hydrogen`)
     */
    fun resolveFinanceExtractionTier(pagesCount: Int, isPdfSource: Boolean): GeminiTaskTier {
        return if (isPdfSource || pagesCount > 1) {
            GeminiTaskTier.COMPLEX
        } else {
            GeminiTaskTier.FAST
        }
    }

    /**
     * Combina os códigos extraídos pelo Gemini com os códigos decodificados localmente via ZXing,
     * garantindo:
     * 1) Prioridade total ao payload QR Code Pix decodificado localmente (`000201...`), sem risco de alucinação;
     * 2) Se a IA colocou um payload Pix `000201...` dentro de `digitableLine`, move-o para `pixCode`;
     * 3) Preserva AMBOS (`digitableLine` e `pixCode`) quando o boleto/fatura possui código de barras e Pix.
     */
    fun mergeExtractedBillCodes(
        aiDigitableLineRaw: String,
        aiPixCodeRaw: String,
        localScanned: ScannedBillCodes
    ): Pair<String, String> {
        val aiLine = aiDigitableLineRaw.trim()
        val aiPix = aiPixCodeRaw.trim()

        val aiLineIsActuallyPix = LocalPixAndBarcodeScanner.isEmvPixPayload(aiLine)
        val cleanAiBarcode = if (aiLineIsActuallyPix) "" else aiLine

        val finalBarcode = when {
            cleanAiBarcode.isNotBlank() -> cleanAiBarcode
            localScanned.barcode.isNotBlank() -> localScanned.barcode
            else -> ""
        }

        // Se o texto retornado pela IA parece ser um EMV Pix inventado (começa com 000201 mas não veio do leitor QR
        // e não tem o marcador oficial br.gov.bcb.pix), descartamos para evitar alucinação visual de QR Code.
        val sanitizedAiPix = when {
            aiPix.startsWith("000201") && !LocalPixAndBarcodeScanner.isEmvPixPayload(aiPix) -> ""
            else -> aiPix
        }

        val finalPix = when {
            localScanned.pixCode.isNotBlank() -> localScanned.pixCode
            sanitizedAiPix.isNotBlank() -> sanitizedAiPix
            aiLineIsActuallyPix -> aiLine
            else -> ""
        }

        return finalBarcode to finalPix
    }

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
     * Verifica se um comprovante ou fatura única ([ExtractedSingleReceipt]) já foi salvo em Finanças:
     * Considera duplicado quando há uma transação existente com o mesmo valor (`amountBrl`) E:
     * - Mesmo Código de Barras (`digitableLine` com >= 36 dígitos iguais), OU
     * - Mesmo Pix (`pixCode` idêntico), OU
     * - Mesma data/vencimento (`dateEpochDay`) E mesmo título normalizado.
     */
    fun isDuplicateSingleReceipt(
        receipt: ExtractedSingleReceipt,
        existingTransactions: List<FinanceTransaction>
    ): Boolean {
        if (receipt.amountBrl <= 0.0) return false
        val recBarcodeDigits = receipt.digitableLine.filter { it.isDigit() }
        val recPixClean = receipt.pixCode.trim()
        val recTitleNorm = receipt.title.trim()
            .removePrefix("Pagar:")
            .removePrefix("pagar:")
            .trim()
            .lowercase(Locale("pt", "BR"))
        val targetEpoch = if (receipt.isFutureBoleto && receipt.dueDateEpochDay > 0L) {
            receipt.dueDateEpochDay
        } else {
            receipt.dateEpochDay
        }

        return existingTransactions.any { tx ->
            val sameAmount = abs(tx.amountBrl - receipt.amountBrl) < 0.02
            if (!sameAmount) return@any false

            val txBarcodeDigits = tx.digitableLine.filter { it.isDigit() }
            val sameBarcode = recBarcodeDigits.length >= 36 && txBarcodeDigits == recBarcodeDigits

            val txPixClean = tx.pixCode.trim()
            val samePix = recPixClean.isNotBlank() && txPixClean == recPixClean

            val txTitleNorm = tx.title.trim()
                .removePrefix("Pagar:")
                .removePrefix("pagar:")
                .trim()
                .lowercase(Locale("pt", "BR"))
            val sameDateAndTitle = tx.dateEpochDay == targetEpoch &&
                recTitleNorm.isNotBlank() &&
                txTitleNorm.isNotBlank() &&
                (txTitleNorm == recTitleNorm ||
                    (recTitleNorm.length >= 6 && txTitleNorm.contains(recTitleNorm)) ||
                    (txTitleNorm.length >= 6 && recTitleNorm.contains(txTitleNorm)))

            sameBarcode || samePix || sameDateAndTitle
        }
    }

    /**
     * Regra de decisão de Salvamento Automático vs. Fallback Seguro para documentos/textos compartilhados:
     * - Se `extractionResult` for `MULTI_STATEMENT` com 2+ lançamentos e sem `singleReceipt` válido -> abre revisão de extrato em lote;
     * - Se houver pelo menos `amountBrl > 0` e `title` válido, chave API configurada e NÃO houver duplicata -> [SharedBillAutoSaveDecision.AUTO_SAVE];
     * - Caso contrário (valor ausente/zero, chave API ausente ou lançamento duplicado) -> NÃO salva às cegas; retorna fallback pré-preenchido preservando 100% dos códigos Pix e Código de Barras já lidos.
     */
    fun evaluateSharedBillDecision(
        extractionResult: FinanceAiExtractionResult?,
        localScannedCodes: ScannedBillCodes = ScannedBillCodes(),
        sharedText: String = "",
        existingTransactions: List<FinanceTransaction>,
        hasValidApiKey: Boolean = true
    ): SharedBillEvaluation {
        val textScanned = LocalPixAndBarcodeScanner.extractFromPlainText(sharedText)
        val combinedLocal = ScannedBillCodes(
            pixCode = localScannedCodes.pixCode.ifBlank { textScanned.pixCode },
            barcode = localScannedCodes.barcode.ifBlank { textScanned.barcode }
        )
        val localAmountFallback = LocalPixAndBarcodeScanner.extractAmountBrlFromTextOrEmvPix(
            rawText = sharedText,
            pixCode = combinedLocal.pixCode
        )

        if (extractionResult != null &&
            extractionResult.mode == "MULTI_STATEMENT" &&
            extractionResult.statementItems.isNotEmpty() &&
            (extractionResult.singleReceipt == null || extractionResult.singleReceipt.amountBrl <= 0.0)
        ) {
            val fallbackSingle = extractionResult.singleReceipt ?: ExtractedSingleReceipt(
                title = extractionResult.institutionHint.ifBlank { "Extrato Compartilhado" },
                digitableLine = combinedLocal.barcode,
                pixCode = combinedLocal.pixCode
            )
            return SharedBillEvaluation(
                decision = SharedBillAutoSaveDecision.FALLBACK_REVIEW_MULTI_STATEMENT,
                receiptForSaveOrReview = fallbackSingle,
                statementItems = extractionResult.statementItems,
                institutionHint = extractionResult.institutionHint,
                fallbackReasonPt = "Extrato com múltiplos lançamentos detectado. Confirme os itens antes de importar.",
                usedModel = extractionResult.usedModel
            )
        }

        val todayEpoch = LocalDate.now().toEpochDay()
        val todayStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        val rawSingle = extractionResult?.singleReceipt

        val (mergedBarcode, mergedPix) = mergeExtractedBillCodes(
            aiDigitableLineRaw = rawSingle?.digitableLine.orEmpty(),
            aiPixCodeRaw = rawSingle?.pixCode.orEmpty(),
            localScanned = combinedLocal
        )

        val effectiveAmount = when {
            rawSingle != null && rawSingle.amountBrl > 0.0 -> rawSingle.amountBrl
            localAmountFallback > 0.0 -> localAmountFallback
            else -> 0.0
        }

        val hasExplicitTitleFromAi = rawSingle != null &&
            rawSingle.title.trim().isNotBlank() &&
            !rawSingle.title.trim().equals("Fatura / Boleto", ignoreCase = true) &&
            !rawSingle.title.trim().equals("Boleto", ignoreCase = true) &&
            !rawSingle.title.trim().equals("Comprovante", ignoreCase = true)

        val resolvedTitle = when {
            rawSingle != null && rawSingle.title.trim().isNotBlank() -> rawSingle.title.trim()
            extractionResult?.institutionHint?.isNotBlank() == true -> "Fatura ${extractionResult.institutionHint.trim()}"
            mergedBarcode.isNotBlank() || mergedPix.isNotBlank() -> "Fatura / Boleto Compartilhado"
            else -> ""
        }

        val isPendingBoleto = rawSingle?.isFutureBoleto == true ||
            rawSingle?.documentKind == "BOLETO" ||
            (rawSingle == null && (mergedBarcode.isNotBlank() || mergedPix.isNotBlank()))

        val candidateReceipt = ExtractedSingleReceipt(
            documentKind = rawSingle?.documentKind ?: if (isPendingBoleto) "BOLETO" else "PIX",
            transactionType = rawSingle?.transactionType ?: "EXPENSE",
            title = resolvedTitle,
            merchantOrPayee = rawSingle?.merchantOrPayee ?: extractionResult?.institutionHint.orEmpty(),
            amountBrl = effectiveAmount,
            dateBr = rawSingle?.dateBr?.ifBlank { todayStr } ?: todayStr,
            dateEpochDay = rawSingle?.dateEpochDay ?: todayEpoch,
            dueDateBr = rawSingle?.dueDateBr?.ifBlank { todayStr } ?: todayStr,
            dueDateEpochDay = rawSingle?.dueDateEpochDay ?: todayEpoch,
            digitableLine = mergedBarcode,
            pixCode = mergedPix,
            suggestedCategory = rawSingle?.suggestedCategory?.ifBlank { "Contas Fixas" } ?: "Contas Fixas",
            paymentMethod = rawSingle?.paymentMethod ?: "PIX",
            isCreditCard = rawSingle?.isCreditCard ?: false,
            installmentCount = rawSingle?.installmentCount ?: 1,
            isFutureBoleto = isPendingBoleto,
            summaryPt = rawSingle?.summaryPt.orEmpty()
        )

        if (!hasValidApiKey && extractionResult == null) {
            return SharedBillEvaluation(
                decision = SharedBillAutoSaveDecision.FALLBACK_REVIEW_MISSING_API_KEY,
                receiptForSaveOrReview = candidateReceipt,
                institutionHint = extractionResult?.institutionHint.orEmpty(),
                fallbackReasonPt = "Configure sua Chave API Gemini no Perfil para leitura automática completa. Os códigos lidos localmente já estão preenchidos abaixo."
            )
        }

        val hasValidTitleForAutoSave = candidateReceipt.title.trim().isNotBlank() &&
            (hasExplicitTitleFromAi || extractionResult != null)

        if (candidateReceipt.amountBrl <= 0.0 || !hasValidTitleForAutoSave) {
            return SharedBillEvaluation(
                decision = SharedBillAutoSaveDecision.FALLBACK_REVIEW_MISSING_AMOUNT_OR_TITLE,
                receiptForSaveOrReview = candidateReceipt,
                institutionHint = extractionResult?.institutionHint.orEmpty(),
                fallbackReasonPt = "Não foi possível identificar o valor com certeza. Confira e preencha o valor abaixo (os códigos de barras/Pix já foram preenchidos).",
                usedModel = extractionResult?.usedModel.orEmpty()
            )
        }

        if (isDuplicateSingleReceipt(candidateReceipt, existingTransactions)) {
            return SharedBillEvaluation(
                decision = SharedBillAutoSaveDecision.FALLBACK_REVIEW_DUPLICATE,
                receiptForSaveOrReview = candidateReceipt,
                institutionHint = extractionResult?.institutionHint.orEmpty(),
                fallbackReasonPt = "Este documento parece já ter sido salvo em Finanças (mesmo valor e código/data). Revise caso queira salvar novamente.",
                usedModel = extractionResult?.usedModel.orEmpty()
            )
        }

        return SharedBillEvaluation(
            decision = SharedBillAutoSaveDecision.AUTO_SAVE,
            receiptForSaveOrReview = candidateReceipt,
            institutionHint = extractionResult?.institutionHint.orEmpty(),
            usedModel = extractionResult?.usedModel.orEmpty()
        )
    }

    /**
     * Analisa texto compartilhado (`ACTION_SEND` `text/plain`, como linha digitável, Pix Copia e Cola
     * ou comprovante em texto do banco/WhatsApp) usando [GeminiTaskTier.FAST] + extração local de códigos.
     */
    suspend fun analyzeSharedFinanceText(
        context: Context,
        rawText: String,
        apiKeyOverride: String? = null
    ): Result<FinanceAiExtractionResult> = withContext(Dispatchers.IO) {
        try {
            val cleanInput = rawText.trim()
            if (cleanInput.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Texto compartilhado vazio."))
            }

            val localCodes = LocalPixAndBarcodeScanner.extractFromPlainText(cleanInput)
            val localAmount = LocalPixAndBarcodeScanner.extractAmountBrlFromTextOrEmvPix(cleanInput, localCodes.pixCode)
            val apiKey = (apiKeyOverride?.takeIf { it.isNotBlank() }
                ?: GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context)).trim()

            if (GeminiResilientClient.isPlaceholderOrBlankKey(apiKey)) {
                return@withContext Result.failure(
                    IllegalStateException(GeminiResilientClient.FRIENDLY_MISSING_KEY_MESSAGE_PT)
                )
            }

            val todayStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
            val todayEpoch = LocalDate.now().toEpochDay()

            val prompt = """
                Você é um extrator financeiro de alta precisão para o aplicativo familiar brasileiro Omni.
                Data de referência (hoje): $todayStr.
                O usuário compartilhou o seguinte texto de um banco, WhatsApp ou e-mail (pode ser linha digitável de boleto, Pix Copia e Cola, aviso de vencimento ou comprovante de pagamento):
                ---
                ${cleanInput.take(4000)}
                ---

                Retorne EXCLUSIVAMENTE um JSON válido com a estrutura:
                {
                  "institutionHint": "Nome do banco/emissor identificado ou vazio",
                  "singleReceipt": {
                    "documentKind": "PIX | BOLETO | COMPRA | TRANSFERENCIA",
                    "transactionType": "EXPENSE | INCOME",
                    "title": "Descrição curta e clara (ex: Boleto Condomínio / Conta de Luz / Pix para João)",
                    "merchantOrPayee": "Nome do recebedor ou emissor",
                    "amountBrl": 0.0,
                    "dateBr": "DD/MM/AAAA",
                    "dueDateBr": "DD/MM/AAAA",
                    "digitableLine": "Linha digitável numérica completa (44 a 48 dígitos) se presente no texto, senão vazio",
                    "pixCode": "Código Pix Copia e Cola (000201...) ou Chave Pix explícita se presente no texto, senão vazio",
                    "suggestedCategory": "Uma entre: Moradia, Supermercado, Contas Fixas, Saúde & Farmácia, Transporte, Educação, Lazer, Salário / Renda, Investimentos, Empréstimos, Outros",
                    "paymentMethod": "PIX | DEBIT | CREDIT | CASH",
                    "isCreditCard": false,
                    "installmentCount": 1,
                    "isFutureBoleto": true,
                    "summaryPt": "Resumo curto em 1 frase"
                  }
                }

                Regras:
                - Se o texto for uma linha digitável de boleto, código Pix Copia e Cola para pagar ou lembrete de fatura a vencer, marque "documentKind": "BOLETO" e "isFutureBoleto": true.
                - Se o texto confirmar que o pagamento já foi realizado ("Comprovante de pagamento", "Pix enviado"), marque "isFutureBoleto": false.
                - Se o valor não estiver explícito no texto (e não puder ser lido do payload Pix), retorne "amountBrl": 0.0 sem inventar valor.
            """.trimIndent()

            val payload = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    )
                )
                put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.1)
                        .put("maxOutputTokens", 4096)
                        .put("responseMimeType", "application/json")
                )
            }

            val httpResult = GeminiResilientClient.generateContent(
                apiKey = apiKey,
                requestJsonBody = payload.toString(),
                tier = GeminiTaskTier.FAST
            )
            if (!httpResult.isSuccess) {
                return@withContext Result.failure(IllegalStateException(httpResult.userFriendlyErrorMessage))
            }

            val rawJson = GeminiResilientClient.extractResponseText(httpResult.responseBody)
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val parsed = JSONObject(rawJson)
            val institutionHint = parsed.optString("institutionHint", "").trim()
            val singleObj = parsed.optJSONObject("singleReceipt") ?: JSONObject()

            val docKind = singleObj.optString("documentKind", "BOLETO").uppercase(Locale.ROOT)
            val txType = singleObj.optString("transactionType", "EXPENSE").uppercase(Locale.ROOT)
            val merchant = singleObj.optString("merchantOrPayee", "").trim()
            val rawTitle = singleObj.optString("title", "").trim()
            val finalTitle = when {
                rawTitle.isNotBlank() -> rawTitle
                merchant.isNotBlank() -> merchant
                institutionHint.isNotBlank() -> "Fatura $institutionHint"
                else -> "Fatura / Boleto"
            }
            val dateBr = singleObj.optString("dateBr", todayStr).trim()
            val dueDateBr = singleObj.optString("dueDateBr", dateBr).trim()
            val dateEpoch = parseBrDateToEpochDay(dateBr, todayEpoch)
            val dueEpoch = parseBrDateToEpochDay(dueDateBr, dateEpoch)
            val (mergedBarcode, mergedPix) = mergeExtractedBillCodes(
                aiDigitableLineRaw = singleObj.optString("digitableLine", ""),
                aiPixCodeRaw = singleObj.optString("pixCode", ""),
                localScanned = localCodes
            )
            val aiAmount = abs(singleObj.optDouble("amountBrl", 0.0))
            val resolvedAmount = if (aiAmount > 0.0) aiAmount else localAmount

            val receipt = ExtractedSingleReceipt(
                documentKind = docKind,
                transactionType = if (txType == "INCOME") "INCOME" else "EXPENSE",
                title = finalTitle,
                merchantOrPayee = merchant,
                amountBrl = resolvedAmount,
                dateBr = dateBr.ifBlank { todayStr },
                dateEpochDay = dateEpoch,
                dueDateBr = dueDateBr.ifBlank { dateBr.ifBlank { todayStr } },
                dueDateEpochDay = dueEpoch,
                digitableLine = mergedBarcode,
                pixCode = mergedPix,
                suggestedCategory = normalizeCategory(singleObj.optString("suggestedCategory", "Contas Fixas")),
                paymentMethod = singleObj.optString("paymentMethod", "PIX").uppercase(Locale.ROOT)
                    .takeIf { it in listOf("PIX", "DEBIT", "CREDIT", "CASH") } ?: "PIX",
                isCreditCard = singleObj.optBoolean("isCreditCard", false),
                installmentCount = singleObj.optInt("installmentCount", 1).coerceIn(1, 24),
                isFutureBoleto = singleObj.optBoolean("isFutureBoleto", docKind == "BOLETO"),
                summaryPt = singleObj.optString("summaryPt", "").trim()
            )

            Result.success(
                FinanceAiExtractionResult(
                    mode = "SINGLE_RECEIPT",
                    institutionHint = institutionHint,
                    singleReceipt = receipt,
                    usedModel = httpResult.usedModel
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Pipeline completo para processar um arquivo/texto compartilhado pelo menu Compartilhar do Android:
     * 1) Renderiza PDF ou imagens do `cacheDir` em páginas `StagedDocumentPage`;
     * 2) Executa decodificação óptica local de QR Code Pix (`000201...`) e código de barras via ZXing;
     * 3) Chama a IA Gemini (`COMPLEX` para PDF/múltiplas páginas ou `FAST` para imagem única/texto) se houver chave configurada;
     * 4) Limpa obrigatoriamente os arquivos temporários do `cacheDir` no bloco `finally`;
     * 5) Retorna [SharedBillEvaluation] indicando se deve salvar automaticamente ou abrir o modal de revisão pré-preenchido.
     */
    suspend fun processSharedFinancePayload(
        context: Context,
        payload: SharedFinanceIncomingPayload,
        existingTransactions: List<FinanceTransaction>,
        apiKeyOverride: String? = null
    ): SharedBillEvaluation = withContext(Dispatchers.IO) {
        try {
            val apiKey = (apiKeyOverride?.takeIf { it.isNotBlank() }
                ?: GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context)).trim()
            val hasValidApiKey = !GeminiResilientClient.isPlaceholderOrBlankKey(apiKey)

            val stagedPages = mutableListOf<StagedDocumentPage>()
            for (file in payload.cachedFiles) {
                if (!file.exists() || file.length() == 0L) continue
                val isPdfFile = payload.isPdfSource || file.extension.equals("pdf", ignoreCase = true)
                if (isPdfFile) {
                    val pdfPages = MedicalDocumentImageProcessor.renderPdfFileToPages(
                        pdfFile = file,
                        startIndex = stagedPages.size,
                        maxPages = (10 - stagedPages.size).coerceAtLeast(1)
                    )
                    stagedPages.addAll(pdfPages)
                } else {
                    runCatching {
                        MedicalDocumentImageProcessor.processImageFile(file, stagedPages.size)
                    }.getOrNull()?.let { page ->
                        stagedPages.add(page)
                    }
                }
                if (stagedPages.size >= 10) break
            }

            val localScannedFromPages = if (stagedPages.isNotEmpty()) {
                LocalPixAndBarcodeScanner.scanPages(stagedPages)
            } else {
                ScannedBillCodes()
            }
            val localScannedFromText = LocalPixAndBarcodeScanner.extractFromPlainText(payload.sharedText)
            val combinedLocalCodes = ScannedBillCodes(
                pixCode = localScannedFromPages.pixCode.ifBlank { localScannedFromText.pixCode },
                barcode = localScannedFromPages.barcode.ifBlank { localScannedFromText.barcode }
            )

            val aiExtractionResult: FinanceAiExtractionResult? = when {
                !hasValidApiKey -> null
                stagedPages.isNotEmpty() -> {
                    analyzeFinancePages(
                        context = context,
                        pages = stagedPages,
                        apiKeyOverride = apiKey,
                        isPdfSource = payload.isPdfSource
                    ).getOrNull()
                }
                payload.sharedText.isNotBlank() -> {
                    analyzeSharedFinanceText(
                        context = context,
                        rawText = payload.sharedText,
                        apiKeyOverride = apiKey
                    ).getOrNull()
                }
                else -> null
            }

            evaluateSharedBillDecision(
                extractionResult = aiExtractionResult,
                localScannedCodes = combinedLocalCodes,
                sharedText = payload.sharedText,
                existingTransactions = existingTransactions,
                hasValidApiKey = hasValidApiKey
            )
        } finally {
            payload.cleanupCachedFiles()
        }
    }

    /**
     * Analisa 1..10 páginas (comprovantes, Pix, boletos, prints ou extratos/faturas em PDF)
     * estritamente sob toque do usuário:
     * - Usa [GeminiTaskTier.COMPLEX] (`gemini-4-neon`) para PDFs ou múltiplas páginas;
     * - Usa [GeminiTaskTier.FAST] (`gemini-4-hydrogen`) para 1 foto/print avulso;
     * - Decodifica localmente QR Codes Pix (`000201...`) e códigos de barras via ZXing para fidelidade 100%
     *   e extrai simultaneamente `digitableLine` (Código de Barras) + `pixCode` (Pix Copia e Cola / Chave Pix).
     */
    suspend fun analyzeFinancePages(
        context: Context,
        pages: List<StagedDocumentPage>,
        apiKeyOverride: String? = null,
        isPdfSource: Boolean = false
    ): Result<FinanceAiExtractionResult> = withContext(Dispatchers.IO) {
        try {
            val apiKey = (apiKeyOverride?.takeIf { it.isNotBlank() }
                ?: GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context)).trim()

            if (GeminiResilientClient.isPlaceholderOrBlankKey(apiKey)) {
                return@withContext Result.failure(
                    IllegalStateException(GeminiResilientClient.FRIENDLY_MISSING_KEY_MESSAGE_PT)
                )
            }
            if (pages.isEmpty()) {
                return@withContext Result.failure(
                    IllegalArgumentException("Nenhuma imagem ou página de PDF selecionada para análise.")
                )
            }

            // 1. Decodificação local de QR Code Pix (000201...) e código de barras nas páginas antes da chamada
            val localScannedCodes = LocalPixAndBarcodeScanner.scanPages(pages.take(10))
            val taskTier = resolveFinanceExtractionTier(pagesCount = pages.size, isPdfSource = isPdfSource)
            val todayStr = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))

            val systemPrompt = """
                Você é um extrator financeiro de alta precisão para o aplicativo familiar brasileiro Omni.
                Data de referência (hoje): $todayStr.
                Analise as imagens anexadas, que podem ser:
                1) Um comprovante único (Pix, transferência, TED, recibo de maquininha/compra) ou um Boleto Bancário / fatura / conta de consumo (água, luz, gás, internet, condomínio, plano de saúde, impostos, escola).
                2) Um extrato bancário ou fatura de cartão de crédito contendo múltiplos lançamentos.

                Retorne EXCLUSIVAMENTE um JSON válido com a seguinte estrutura:
                {
                  "mode": "SINGLE_RECEIPT ou MULTI_STATEMENT",
                  "institutionHint": "Nome do banco/emissor identificado (ex: Nubank, Itaú, Inter, Bradesco, Santander, Caixa, C6, Enel, Sabesp, Vivo, Claro) ou vazio",
                  "singleReceipt": {
                    "documentKind": "PIX | BOLETO | COMPRA | TRANSFERENCIA",
                    "transactionType": "EXPENSE | INCOME",
                    "title": "Descrição curta e clara para o extrato (ex: Conta de Energia Enel / Condomínio Residencial / Pix para Maria Silva)",
                    "merchantOrPayee": "Nome do recebedor, concessionária, estabelecimento ou beneficiário",
                    "amountBrl": 125.50,
                    "dateBr": "DD/MM/AAAA",
                    "dueDateBr": "DD/MM/AAAA (data de vencimento se for boleto/fatura/conta)",
                    "digitableLine": "Linha digitável numérica completa do código de barras do boleto/convênio (44 a 48 dígitos) se visível, senão vazio",
                    "pixCode": "Código Pix Copia e Cola textual completo (começando com 000201...) OU Chave Pix explícita impressa (CNPJ, CPF, e-mail, telefone ou EVP) se escrita em texto legível na conta, senão vazio",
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

                Regras críticas:
                - EXTRAÇÃO DUPLA (CÓDIGO DE BARRAS + PIX): Muitas faturas e boletos modernos trazem TANTO a linha digitável do código de barras QUANTO o Pix Copia e Cola / Chave Pix no mesmo documento. Se ambos estiverem presentes, preencha AMBOS os campos ("digitableLine" e "pixCode"). Nunca descarte um quando o outro existir.
                - NUNCA tente adivinhar ou inventar uma string EMV "000201..." olhando apenas para o desenho quadriculado de um QR Code se o texto "000201..." não estiver escrito por extenso (o aplicativo já possui um decodificador óptico nativo de QR Code para a imagem do QR). Extraia em "pixCode" apenas o texto "000201..." impresso ou a Chave Pix textual legível.
                - Se for um boleto a vencer ou conta para pagamento, marque "documentKind": "BOLETO" e "isFutureBoleto": true (e preencha também "singleReceipt" mesmo em faturas com resumo no topo se houver valor total, vencimento, linha digitável ou Pix).
                - Se o documento for um extrato bancário ou fatura de cartão de crédito com 2 ou mais lançamentos listados, use "mode": "MULTI_STATEMENT" e preencha "statementItems" com todos os lançamentos legíveis (ignore linhas de "Saldo anterior", "Saldo do dia" ou "Total da fatura" dentro de "statementItems" para não duplicar).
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

            val httpResult = GeminiResilientClient.generateContent(
                apiKey = apiKey,
                requestJsonBody = payload.toString(),
                tier = taskTier
            )
            if (!httpResult.isSuccess) {
                return@withContext Result.failure(
                    IllegalStateException(httpResult.userFriendlyErrorMessage)
                )
            }
            val rawText = GeminiResilientClient.extractResponseText(httpResult.responseBody)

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

                val (mergedBarcode, mergedPix) = mergeExtractedBillCodes(
                    aiDigitableLineRaw = singleObj.optString("digitableLine", ""),
                    aiPixCodeRaw = singleObj.optString("pixCode", ""),
                    localScanned = localScannedCodes
                )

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
                    digitableLine = mergedBarcode,
                    pixCode = mergedPix,
                    suggestedCategory = normalizeCategory(singleObj.optString("suggestedCategory", "Outros")),
                    paymentMethod = pm,
                    isCreditCard = isCredit,
                    installmentCount = singleObj.optInt("installmentCount", 1).coerceIn(1, 24),
                    isFutureBoleto = singleObj.optBoolean("isFutureBoleto", docKind == "BOLETO"),
                    summaryPt = singleObj.optString("summaryPt", "").trim()
                )
            } else if (localScannedCodes.pixCode.isNotBlank() || localScannedCodes.barcode.isNotBlank()) {
                ExtractedSingleReceipt(
                    documentKind = "BOLETO",
                    transactionType = "EXPENSE",
                    title = institutionHint.ifBlank { "Fatura / Boleto" },
                    merchantOrPayee = institutionHint,
                    dateBr = todayStr,
                    dateEpochDay = todayEpoch,
                    dueDateBr = todayStr,
                    dueDateEpochDay = todayEpoch,
                    digitableLine = localScannedCodes.barcode,
                    pixCode = localScannedCodes.pixCode,
                    isFutureBoleto = true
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
                    statementItems = statementItems,
                    usedModel = httpResult.usedModel
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    /**
     * Analisa o mês financeiro sob demanda ("Analisar Mês com IA ✨") usando [GeminiTaskTier.COMPLEX]
     * (iniciando em `gemini-4-neon`), gerando 3 a 4 insights objetivos sobre gastos reais, faturas futuras
     * e Saldo Livre Real, respeitando estritamente as exclusões do app (transferências, pagamentos parciais
     * de fatura e faturas de cartão quitadas/abertas).
     */
    suspend fun analyzeMonthlyFinancesWithAi(
        context: Context,
        yearMonth: String,
        scopeLabel: String,
        transactions: List<FinanceTransaction>,
        subscriptions: List<SubscriptionBill>,
        bankAccounts: List<BankAccount> = emptyList(),
        loans: List<LoanRecord> = emptyList(),
        apiKeyOverride: String? = null
    ): Result<MonthlyFinanceAiAnalysisResult> {
        val parsedYm = runCatching { YearMonth.parse(yearMonth.trim()) }.getOrElse { YearMonth.now() }
        val syntheticHousehold = Household(
            name = scopeLabel.ifBlank { "Família" },
            bankAccounts = bankAccounts
        )
        return analyzeMonthlyFinancesWithAi(
            context = context,
            yearMonth = parsedYm,
            household = syntheticHousehold,
            transactions = transactions,
            subscriptions = subscriptions,
            apiKeyOverride = apiKeyOverride
        )
    }

    suspend fun analyzeMonthlyFinancesWithAi(
        context: Context,
        yearMonth: YearMonth,
        household: Household,
        transactions: List<FinanceTransaction>,
        subscriptions: List<SubscriptionBill>,
        apiKeyOverride: String? = null
    ): Result<MonthlyFinanceAiAnalysisResult> = withContext(Dispatchers.IO) {
        try {
            val apiKey = (apiKeyOverride?.takeIf { it.isNotBlank() }
                ?: GeminiMedicalExtractor.resolveConfiguredGeminiApiKey(context)).trim()
            if (GeminiResilientClient.isPlaceholderOrBlankKey(apiKey)) {
                return@withContext Result.failure(
                    IllegalStateException(GeminiResilientClient.FRIENDLY_MISSING_KEY_MESSAGE_PT)
                )
            }

            val ymStr = yearMonth.toString()
            val monthTx = transactions.filter { tx ->
                tx.yearMonth == ymStr ||
                    runCatching { YearMonth.from(LocalDate.ofEpochDay(tx.dateEpochDay)) == yearMonth }.getOrDefault(false)
            }

            // Respeita estritamente as exclusões do app (sem transferências nem abatimento interno de fatura)
            val realExpenseTxs = monthTx.filter { tx ->
                tx.type == "EXPENSE" &&
                    tx.budgetBucket != "TRANSFER" &&
                    !tx.category.equals("Pagamento de Fatura", ignoreCase = true)
            }
            val monthInflows = monthTx
                .filter { it.type == "INCOME" && it.isPaid && it.budgetBucket != "TRANSFER" }
                .sumOf { it.amountBrl }
            val monthOutflowsPaid = realExpenseTxs
                .filter { !it.isCreditCard && it.isPaid }
                .sumOf { it.amountBrl }
            val monthCreditPaid = realExpenseTxs
                .filter { it.isCreditCard && it.isPaid }
                .sumOf { it.amountBrl }
            val monthCreditOpen = realExpenseTxs
                .filter { it.isCreditCard && !it.isPaid }
                .sumOf { it.amountBrl }

            val totalRealExpenses = monthOutflowsPaid + monthCreditPaid + monthCreditOpen
            val freeRealBalance = monthInflows - monthOutflowsPaid - monthCreditPaid - monthCreditOpen

            val futureCreditInstallments = transactions
                .filter { tx ->
                    tx.type == "EXPENSE" &&
                        tx.isCreditCard &&
                        !tx.isPaid &&
                        tx.budgetBucket != "TRANSFER" &&
                        tx.yearMonth > ymStr
                }
                .sumOf { it.amountBrl }

            val activeSubscriptionsTotal = subscriptions
                .filter { it.active }
                .sumOf { it.amountBrl }

            val topCategories = realExpenseTxs
                .groupBy { it.category.ifBlank { "Outros" } }
                .mapValues { (_, list) -> list.sumOf { it.amountBrl } }
                .entries
                .sortedByDescending { it.value }
                .take(5)
                .joinToString("; ") { (cat, v) ->
                    String.format(Locale("pt", "BR"), "%s: R$ %.2f", cat, v)
                }

            val prompt = """
                Você é um consultor financeiro executivo brasileiro analisando o fechamento/andamento do mês $ymStr da família "${household.name}" no app Omni.
                Dados consolidados reais (já filtrados sem transferências internas e sem duplicidade de pagamento de fatura):
                - Entradas liquidadas no mês: R$ ${String.format(Locale.US, "%.2f", monthInflows)}
                - Saídas à vista (Pix/Débito/Dinheiro): R$ ${String.format(Locale.US, "%.2f", monthOutflowsPaid)}
                - Faturas de cartão do mês já pagas: R$ ${String.format(Locale.US, "%.2f", monthCreditPaid)}
                - Faturas de cartão do mês em aberto: R$ ${String.format(Locale.US, "%.2f", monthCreditOpen)}
                - Gasto Real Total do Mês: R$ ${String.format(Locale.US, "%.2f", totalRealExpenses)}
                - Compromissos de parcelas futuras de cartão (próximos meses): R$ ${String.format(Locale.US, "%.2f", futureCreditInstallments)}
                - Contas fixas mensais ativas: R$ ${String.format(Locale.US, "%.2f", activeSubscriptionsTotal)}
                - Saldo Livre Real do Mês: R$ ${String.format(Locale.US, "%.2f", freeRealBalance)}
                - Principais categorias de despesa: ${topCategories.ifBlank { "Sem despesas lançadas" }}

                Retorne EXCLUSIVAMENTE um JSON válido com a estrutura:
                {
                  "headlinePt": "Resumo executivo em 1 frase curta e direta sobre o Saldo Livre Real e o ritmo do mês",
                  "insights": [
                    "Insight 1 objetivo sobre os gastos reais e a categoria de maior peso",
                    "Insight 2 objetivo sobre o impacto das faturas de cartão atuais e parcelas futuras",
                    "Insight 3 objetivo sobre o Saldo Livre Real e recomendação prática para o restante do mês",
                    "Insight 4 opcional curto sobre contas fixas ou margem de segurança"
                  ]
                }

                Regras:
                - Gere exatamente 3 ou 4 insights curtos, objetivos e práticos em português do Brasil.
                - Use valores em R$ formatados no padrão brasileiro (ex: R$ 1.250,00).
            """.trimIndent()

            val payload = JSONObject().apply {
                put(
                    "contents",
                    JSONArray().put(
                        JSONObject().put(
                            "parts",
                            JSONArray().put(JSONObject().put("text", prompt))
                        )
                    )
                )
                put(
                    "generationConfig",
                    JSONObject()
                        .put("temperature", 0.25)
                        .put("maxOutputTokens", 8192)
                        .put("responseMimeType", "application/json")
                )
            }

            val httpResult = GeminiResilientClient.generateContent(
                apiKey = apiKey,
                requestJsonBody = payload.toString(),
                tier = GeminiTaskTier.COMPLEX
            )
            if (!httpResult.isSuccess) {
                return@withContext Result.failure(
                    IllegalStateException(httpResult.userFriendlyErrorMessage)
                )
            }

            val rawText = GeminiResilientClient.extractResponseText(httpResult.responseBody)
            val cleanJson = rawText
                .removePrefix("```json")
                .removePrefix("```")
                .removeSuffix("```")
                .trim()
            val parsed = JSONObject(cleanJson)
            val headline = parsed.optString("headlinePt", "").trim()
                .ifBlank { "Análise financeira do mês $ymStr concluída." }
            val arr = parsed.optJSONArray("insights") ?: JSONArray()
            val insights = buildList {
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "").trim()
                    if (item.isNotBlank()) add(item)
                }
            }.take(4)

            Result.success(
                MonthlyFinanceAiAnalysisResult(
                    yearMonth = ymStr,
                    headlinePt = headline,
                    insights = if (insights.isNotEmpty()) insights else listOf(headline),
                    freeRealBalanceBrl = freeRealBalance,
                    realExpensesBrl = totalRealExpenses,
                    openCreditInvoiceBrl = monthCreditOpen,
                    futureInstallmentsBrl = futureCreditInstallments,
                    usedModel = httpResult.usedModel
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
            try {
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
                Result.success(outFile)
            } finally {
                runCatching { pdfDoc.close() }
            }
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
