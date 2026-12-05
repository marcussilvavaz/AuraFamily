package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.data.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.time.YearMonth
import java.util.Locale

private fun formatProjectionCurrency(amount: Double, hideValues: Boolean = false): String {
    if (hideValues) return "R$ ••••"
    return String.format(Locale("pt", "BR"), "R$ %,.2f", amount)
}

private fun formatShortYearMonthPtBr(yearMonth: String): String {
    val parts = yearMonth.split("-")
    val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
    val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
    val shortMonth = when (month) {
        1 -> "Jan"
        2 -> "Fev"
        3 -> "Mar"
        4 -> "Abr"
        5 -> "Mai"
        6 -> "Jun"
        7 -> "Jul"
        8 -> "Ago"
        9 -> "Set"
        10 -> "Out"
        11 -> "Nov"
        12 -> "Dez"
        else -> "Mês"
    }
    return "$shortMonth $year"
}

/**
 * Topo Ultra-Compacto de Finanças (1 linha fina de controle abaixo das sub-abas):
 * - Esquerda: seletor compacto de mês (‹ Nov 2026 ›)
 * - Direita: chip discreto de escopo (Tudo ▾ — escondido automaticamente em modo Solo / 1 membro)
 *   + ícone ⋯ (contendo "Exportar Mês PDF/CSV" e "Importar Extrato/Pix IA").
 */
@Composable
fun FinanceUltraCompactTopBar(
    selectedYearMonth: String,
    onShiftMonth: (Int) -> Unit,
    selectedScope: String,
    onSelectScope: (String) -> Unit,
    isSoloHousehold: Boolean,
    onOpenExportMonth: () -> Unit,
    onOpenAiImport: (() -> Unit)? = null,
    onOpenAnalyzeMonthWithAi: (() -> Unit)? = null
) {
    var showScopeMenu by remember { mutableStateOf(false) }
    var showMoreMenu by remember { mutableStateOf(false) }
    val shortMonthLabel = remember(selectedYearMonth) { formatShortYearMonthPtBr(selectedYearMonth) }

    val scopeLabel = when (selectedScope) {
        PrivacyScope.FAMILY -> "Familiar"
        PrivacyScope.PERSONAL -> "Individual"
        else -> "Tudo"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        // Esquerda: seletor compacto de mês (‹ Nov 2026 ›)
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = { onShiftMonth(-1) },
                modifier = Modifier
                    .size(34.dp)
                    .testTag("prev_month_button")
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronLeft,
                    contentDescription = "Mês anterior",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            ) {
                Text(
                    text = shortMonthLabel,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
            IconButton(
                onClick = { onShiftMonth(1) },
                modifier = Modifier
                    .size(34.dp)
                    .testTag("next_month_button")
            ) {
                Icon(
                    imageVector = Icons.Default.ChevronRight,
                    contentDescription = "Próximo mês",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Direita: chip discreto de escopo (Tudo ▾) + ícone ⋯
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (!isSoloHousehold) {
                Box {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (selectedScope == "ALL") {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
                        } else {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { showScopeMenu = true }
                            .testTag("finance_scope_dropdown_chip")
                    ) {
                        Text(
                            text = "$scopeLabel ▾",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedScope == "ALL") {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    DropdownMenu(
                        expanded = showScopeMenu,
                        onDismissRequest = { showScopeMenu = false }
                    ) {
                        listOf(
                            "ALL" to "Tudo",
                            PrivacyScope.FAMILY to "Familiar",
                            PrivacyScope.PERSONAL to "Individual"
                        ).forEach { (key, label) ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = label,
                                        fontWeight = if (selectedScope == key) FontWeight.ExtraBold else FontWeight.Medium,
                                        color = if (selectedScope == key) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                                    )
                                },
                                onClick = {
                                    showScopeMenu = false
                                    onSelectScope(key)
                                }
                            )
                        }
                    }
                }
            }

            Box {
                IconButton(
                    onClick = { showMoreMenu = true },
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("export_month_pdf_csv_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "Mais ações do mês",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                DropdownMenu(
                    expanded = showMoreMenu,
                    onDismissRequest = { showMoreMenu = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text("Exportar Mês PDF/CSV", fontWeight = FontWeight.SemiBold)
                        },
                        leadingIcon = {
                            Icon(Icons.Default.PictureAsPdf, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        },
                        onClick = {
                            showMoreMenu = false
                            onOpenExportMonth()
                        }
                    )
                    if (onOpenAiImport != null) {
                        DropdownMenuItem(
                            text = {
                                Text("Importar Extrato/Pix IA", fontWeight = FontWeight.SemiBold)
                            },
                            leadingIcon = {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF6366F1))
                            },
                            onClick = {
                                showMoreMenu = false
                                onOpenAiImport()
                            }
                        )
                    }
                    if (onOpenAnalyzeMonthWithAi != null) {
                        DropdownMenuItem(
                            text = {
                                Text("Analisar Mês com IA ✨", fontWeight = FontWeight.SemiBold)
                            },
                            leadingIcon = {
                                Icon(Icons.Default.AutoAwesome, contentDescription = null, tint = Color(0xFF10B981))
                            },
                            onClick = {
                                showMoreMenu = false
                                onOpenAnalyzeMonthWithAi()
                            },
                            modifier = Modifier.testTag("analyze_month_ai_menu_item")
                        )
                    }
                }
            }
        }
    }
}

/**
 * Card "📈 Projeção dos Próximos 6 Meses":
 * Recolhida em 1 linha compacta por padrão (initiallyExpanded = false), sem subtítulo óbvio.
 */
@Composable
fun SixMonthProjectionCard(
    projections: List<MonthlyProjectionSummary>,
    hideValues: Boolean = false,
    initiallyExpanded: Boolean = false,
    collapsible: Boolean = true
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    var selectedMonthSummary by remember { mutableStateOf<MonthlyProjectionSummary?>(null) }

    val maxMonthTotal = remember(projections) {
        projections.maxOfOrNull { it.totalCommittedBrl }?.coerceAtLeast(1.0) ?: 1.0
    }
    val sixMonthGrandTotal = remember(projections) {
        projections.sumOf { it.totalCommittedBrl }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        border = androidx.compose.foundation.BorderStroke(
            1.dp,
            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .let { mod ->
                        if (collapsible) mod.clickable { expanded = !expanded } else mod
                    },
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "📈 Projeção dos Próximos 6 Meses",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.weight(1f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = Color(0xFF6366F1).copy(alpha = 0.12f)
                    ) {
                        Text(
                            text = formatProjectionCurrency(sixMonthGrandTotal, hideValues),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF6366F1)
                        )
                    }
                    if (collapsible) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Expandir projeção",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = !collapsible || expanded) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    projections.forEach { month ->
                        val ratio = (month.totalCommittedBrl / maxMonthTotal).toFloat().coerceIn(0.04f, 1f)
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable { selectedMonthSummary = month },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 9.dp),
                                verticalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = month.monthLabelPt,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "• ${month.items.size} itens",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Text(
                                        text = formatProjectionCurrency(month.totalCommittedBrl, hideValues),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (month.totalCommittedBrl > 0.0) Color(0xFF4F46E5) else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }

                                LinearProgressIndicator(
                                    progress = { if (month.totalCommittedBrl <= 0.0) 0f else ratio },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(5.dp)
                                        .clip(RoundedCornerShape(3.dp)),
                                    color = Color(0xFF6366F1),
                                    trackColor = MaterialTheme.colorScheme.surfaceVariant
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    if (month.creditInstallmentsBrl > 0.0) {
                                        Text(
                                            text = "💳 ${formatProjectionCurrency(month.creditInstallmentsBrl, hideValues)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = Color(0xFFF59E0B)
                                        )
                                    }
                                    if (month.recurringBillsBrl > 0.0) {
                                        Text(
                                            text = "🔁 ${formatProjectionCurrency(month.recurringBillsBrl, hideValues)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = Color(0xFF0EA5E9)
                                        )
                                    }
                                    if (month.loanInstallmentsBrl > 0.0) {
                                        Text(
                                            text = "🤝 ${formatProjectionCurrency(month.loanInstallmentsBrl, hideValues)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = Color(0xFFEC4899)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    selectedMonthSummary?.let { month ->
        AlertDialog(
            onDismissRequest = { selectedMonthSummary = null },
            title = {
                Column {
                    Text(
                        text = "Previsão de ${month.monthLabelPt}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Total previsto: ${formatProjectionCurrency(month.totalCommittedBrl, hideValues)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color(0xFF6366F1),
                        fontWeight = FontWeight.Bold
                    )
                }
            },
            text = {
                if (month.items.isEmpty()) {
                    Text(
                        text = "Nenhum compromisso futuro registrado para este mês.",
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(month.items) { item ->
                            val badgeColor = when (item.sourceType) {
                                "CREDIT_INSTALLMENT" -> Color(0xFFF59E0B)
                                "LOAN_INSTALLMENT" -> Color(0xFFEC4899)
                                else -> Color(0xFF0EA5E9)
                            }
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = item.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = badgeColor
                                        )
                                    }
                                    Text(
                                        text = formatProjectionCurrency(item.amountBrl, hideValues),
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { selectedMonthSummary = null }) {
                    Text("Fechar")
                }
            }
        )
    }
}

/**
 * Compact AI Import Bar for Camera / Gallery Print / PDF Statement or Boleto.
 * Runs Gemini ("gemini-4-hydrogen", maxOutputTokens = 8192) strictly on user tap.
 */
@Composable
fun FinanceAiImportBar(
    label: String = "🤖 Ler Comprovante, Boleto ou PDF (IA)",
    compact: Boolean = false,
    onResult: (FinanceAiExtractionResult) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isAnalyzing by remember { mutableStateOf(false) }
    var pendingCameraFile by remember { mutableStateOf<File?>(null) }

    fun analyzePages(pages: List<StagedDocumentPage>, isPdfSource: Boolean = false) {
        if (pages.isEmpty()) {
            Toast.makeText(context, "Não foi possível processar o arquivo selecionado.", Toast.LENGTH_SHORT).show()
            return
        }
        isAnalyzing = true
        scope.launch {
            val result = GeminiFinanceExtractor.analyzeFinancePages(
                context = context,
                pages = pages,
                isPdfSource = isPdfSource
            )
            isAnalyzing = false
            result.onSuccess { extracted ->
                onResult(extracted)
            }.onFailure { err ->
                Toast.makeText(
                    context,
                    err.localizedMessage ?: "Falha ao analisar documento com IA.",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { success ->
        val file = pendingCameraFile
        if (success && file != null && file.exists()) {
            isAnalyzing = true
            scope.launch {
                val page = withContext(Dispatchers.IO) {
                    MedicalDocumentImageProcessor.processImageFile(file, 0)
                }
                if (page != null) {
                    analyzePages(listOf(page))
                } else {
                    isAnalyzing = false
                    Toast.makeText(context, "Erro ao processar foto da câmera.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    fun launchCameraCapture() {
        try {
            val dir = File(context.cacheDir, "camera_captures").apply { mkdirs() }
            val photoFile = File(dir, "fin_ai_${System.currentTimeMillis()}.jpg")
            pendingCameraFile = photoFile
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", photoFile)
            takePictureLauncher.launch(uri)
        } catch (e: Exception) {
            Toast.makeText(context, "Erro ao abrir câmera: ${e.localizedMessage}", Toast.LENGTH_SHORT).show()
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            launchCameraCapture()
        } else {
            Toast.makeText(context, "Permissão de câmera necessária para fotografar comprovante.", Toast.LENGTH_SHORT).show()
        }
    }

    val pickImageLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetContent()
    ) { uri: Uri? ->
        if (uri != null) {
            isAnalyzing = true
            scope.launch {
                val page = withContext(Dispatchers.IO) {
                    MedicalDocumentImageProcessor.processImageUri(context, uri, 0).getOrNull()
                }
                if (page != null) {
                    analyzePages(listOf(page))
                } else {
                    isAnalyzing = false
                    Toast.makeText(context, "Não foi possível ler a imagem selecionada.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    val pickPdfLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) {
            isAnalyzing = true
            scope.launch {
                val pages = withContext(Dispatchers.IO) {
                    MedicalDocumentImageProcessor.renderPdfUriToPages(context, uri, maxPages = 10)
                }
                if (pages.isNotEmpty()) {
                    analyzePages(pages, isPdfSource = true)
                } else {
                    isAnalyzing = false
                    Toast.makeText(context, "Não foi possível renderizar o PDF selecionado.", Toast.LENGTH_SHORT).show()
                }
            }
        }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF6366F1).copy(alpha = 0.10f),
        border = androidx.compose.foundation.BorderStroke(1.dp, Color(0xFF6366F1).copy(alpha = 0.30f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color(0xFF6366F1)
                )
                if (isAnalyzing) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(14.dp),
                            strokeWidth = 2.dp,
                            color = Color(0xFF6366F1)
                        )
                        Text(
                            text = "Analisando...",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF6366F1)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) ==
                            PackageManager.PERMISSION_GRANTED
                        ) {
                            launchCameraCapture()
                        } else {
                            cameraPermissionLauncher.launch(Manifest.permission.CAMERA)
                        }
                    },
                    enabled = !isAnalyzing,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.CameraAlt, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (compact) "Câmera" else "📷 Foto", style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = { pickImageLauncher.launch("image/*") },
                    enabled = !isAnalyzing,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text(if (compact) "Print" else "🖼️ Print/Img", style = MaterialTheme.typography.labelSmall)
                }

                OutlinedButton(
                    onClick = { pickPdfLauncher.launch(arrayOf("application/pdf")) },
                    enabled = !isAnalyzing,
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp)
                ) {
                    Icon(Icons.Default.PictureAsPdf, contentDescription = null, modifier = Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("📄 PDF", style = MaterialTheme.typography.labelSmall)
                }
            }
        }
    }
}

/**
 * Review modal for importing multiple transactions extracted from a PDF bank statement or credit card invoice.
 * Automatically flags and unchecks obvious duplicates.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BatchStatementImportReviewDialog(
    items: List<ExtractedStatementItem>,
    institutionHint: String,
    bankAccounts: List<BankAccount>,
    defaultAccountId: String,
    existingTransactions: List<FinanceTransaction>,
    onDismiss: () -> Unit,
    onConfirmImport: (targetAccount: BankAccount, selectedItems: List<ExtractedStatementItem>) -> Unit
) {
    val accounts = remember(bankAccounts) {
        BankAccountCatalog.ensureDefaultAccounts(bankAccounts)
    }
    var selectedAccountId by remember(defaultAccountId, accounts) {
        mutableStateOf(
            accounts.firstOrNull { it.id == defaultAccountId }?.id
                ?: accounts.firstOrNull {
                    institutionHint.isNotBlank() &&
                        (it.name.contains(institutionHint, ignoreCase = true) ||
                            it.institution.contains(institutionHint, ignoreCase = true))
                }?.id
                ?: accounts.first().id
        )
    }

    val duplicateIds = remember(items, existingTransactions) {
        items.filter { GeminiFinanceExtractor.isLikelyDuplicate(it, existingTransactions) }
            .map { it.id }
            .toSet()
    }

    val checkedMap = remember(items, duplicateIds) {
        mutableStateMapOf<String, Boolean>().apply {
            items.forEach { item ->
                put(item.id, item.id !in duplicateIds)
            }
        }
    }

    val selectedItems = items.filter { checkedMap[it.id] == true }
    val selectedTotal = selectedItems.sumOf { it.amountBrl }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Column {
                Text(
                    text = "🤖 Revisar Importação de Extrato / Fatura",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                Text(
                    text = "${selectedItems.size} de ${items.size} lançamentos selecionados (${formatProjectionCurrency(selectedTotal)})",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6366F1),
                    fontWeight = FontWeight.Bold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Conta ou Cartão de Destino:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    accounts.take(4).forEach { acc ->
                        FilterChip(
                            selected = selectedAccountId == acc.id,
                            onClick = { selectedAccountId = acc.id },
                            label = {
                                Text(
                                    text = "${acc.iconEmoji} ${acc.name}",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = { items.forEach { checkedMap[it.id] = true } },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("Marcar todos", style = MaterialTheme.typography.labelSmall)
                    }
                    TextButton(
                        onClick = { items.forEach { checkedMap[it.id] = false } },
                        contentPadding = PaddingValues(horizontal = 6.dp, vertical = 2.dp)
                    ) {
                        Text("Desmarcar todos", style = MaterialTheme.typography.labelSmall)
                    }
                }

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 340.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(items, key = { it.id }) { item ->
                        val isChecked = checkedMap[item.id] == true
                        val isDup = item.id in duplicateIds
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { checkedMap[item.id] = !isChecked },
                            shape = RoundedCornerShape(10.dp),
                            color = if (isChecked) {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.2f)
                            }
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = isChecked,
                                    onCheckedChange = { checkedMap[item.id] = it }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = item.description,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        Text(
                                            text = "${item.dateBr} • ${item.suggestedCategory}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        if (isDup) {
                                            Text(
                                                text = "⚠️ Possível duplicado",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFF59E0B),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                                Text(
                                    text = (if (item.type == "INCOME") "+ " else "- ") +
                                        formatProjectionCurrency(item.amountBrl),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (item.type == "INCOME") Color(0xFF10B981) else Color(0xFFEF4444)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val targetAcc = accounts.firstOrNull { it.id == selectedAccountId } ?: accounts.first()
                    onConfirmImport(targetAcc, selectedItems)
                },
                enabled = selectedItems.isNotEmpty()
            ) {
                Text("Importar (${selectedItems.size})")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

/**
 * Dialog for exporting the Monthly Financial Report in PDF or CSV and opening/sharing via FileProvider.
 */
@Composable
fun MonthlyExportDialog(
    yearMonth: YearMonth,
    household: Household,
    transactions: List<FinanceTransaction>,
    subscriptions: List<SubscriptionBill>,
    savingsGoals: List<SavingsGoal>,
    loans: List<LoanRecord>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var exportedFile by remember { mutableStateOf<File?>(null) }
    var exportedMimeType by remember { mutableStateOf("application/pdf") }
    var exportedFormatLabel by remember { mutableStateOf("PDF") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    val monthNamesPt = listOf(
        "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
        "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro"
    )
    val monthLabel = "${monthNamesPt[yearMonth.monthValue - 1]} ${yearMonth.year}"

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (exportedFile == null) "📄 Exportar Mês ($monthLabel)" else "✅ Relatório $exportedFormatLabel Pronto",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            val readyFile = exportedFile
            if (readyFile == null) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Escolha o formato para exportar o fechamento financeiro de $monthLabel:",
                        style = MaterialTheme.typography.bodySmall
                    )
                    Button(
                        onClick = {
                            errorMessage = null
                            FinanceMonthlyReportExporter.exportMonthPdf(
                                context = context,
                                yearMonth = yearMonth,
                                household = household,
                                transactions = transactions,
                                subscriptions = subscriptions,
                                savingsGoals = savingsGoals,
                                loans = loans
                            ).onSuccess { file ->
                                exportedFile = file
                                exportedMimeType = "application/pdf"
                                exportedFormatLabel = "PDF"
                            }.onFailure { err ->
                                errorMessage = err.localizedMessage ?: "Falha ao gerar PDF."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.PictureAsPdf, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Gerar Relatório Completo (.PDF)")
                    }

                    OutlinedButton(
                        onClick = {
                            errorMessage = null
                            FinanceMonthlyReportExporter.exportMonthCsv(
                                context = context,
                                yearMonth = yearMonth,
                                transactions = transactions
                            ).onSuccess { file ->
                                exportedFile = file
                                exportedMimeType = "text/csv"
                                exportedFormatLabel = "CSV"
                            }.onFailure { err ->
                                errorMessage = err.localizedMessage ?: "Falha ao gerar CSV."
                            }
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.TableChart, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Exportar Extrato Planilha (.CSV)")
                    }

                    errorMessage?.let { msg ->
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Arquivo gerado com sucesso: ${readyFile.name}",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Button(
                        onClick = {
                            FinanceMonthlyReportExporter.openOrShareExportedFile(
                                context = context,
                                file = readyFile,
                                mimeType = exportedMimeType,
                                chooserTitle = "Compartilhar ${readyFile.name}",
                                preferDirectView = false,
                                onError = { Toast.makeText(context, it, Toast.LENGTH_SHORT).show() }
                            )
                        },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("📤 Abrir / Compartilhar")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

/**
 * Reusable 1-tap copy bar for Barcode (`digitableLine`) and Pix (`pixCode`).
 * When both exist on the same bill, displays BOTH independent buttons side-by-side.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BillCodesCopyBar(
    digitableLine: String,
    pixCode: String,
    modifier: Modifier = Modifier
) {
    val cleanBarcode = digitableLine.trim()
    val cleanPix = pixCode.trim()
    if (cleanBarcode.isEmpty() && cleanPix.isEmpty()) return

    val clipboardManager = LocalClipboardManager.current
    val context = LocalContext.current

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (cleanBarcode.isNotEmpty()) {
                FilledTonalButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(cleanBarcode))
                        Toast.makeText(context, "Código de Barras copiado!", Toast.LENGTH_SHORT).show()
                    },
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("copy_barcode_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.ContentCopy,
                        contentDescription = "Copiar Código de Barras",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Copiar Código de Barras",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (cleanPix.isNotEmpty()) {
                FilledTonalButton(
                    onClick = {
                        clipboardManager.setText(AnnotatedString(cleanPix))
                        Toast.makeText(context, "Código Pix copiado!", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.filledTonalButtonColors(
                        containerColor = Color(0xFF10B981).copy(alpha = 0.16f),
                        contentColor = Color(0xFF059669)
                    ),
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                    modifier = Modifier.testTag("copy_pix_code_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.QrCode2,
                        contentDescription = "Copiar Pix",
                        modifier = Modifier.size(14.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text(
                        text = "Copiar Pix",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

/**
 * On-demand Monthly Financial Analysis Modal powered by GeminiTaskTier.COMPLEX (`gemini-4-neon`).
 */
@Composable
fun MonthlyFinanceAiAnalysisDialog(
    yearMonth: String,
    scopeLabel: String,
    transactions: List<FinanceTransaction>,
    subscriptions: List<SubscriptionBill>,
    bankAccounts: List<BankAccount>,
    loans: List<LoanRecord>,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isLoading by remember { mutableStateOf(true) }
    var analysisResult by remember { mutableStateOf<MonthlyFinanceAiAnalysisResult?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var retryTick by remember { mutableIntStateOf(0) }

    LaunchedEffect(yearMonth, scopeLabel, retryTick) {
        isLoading = true
        errorMessage = null
        val res = GeminiFinanceExtractor.analyzeMonthlyFinancesWithAi(
            context = context,
            yearMonth = yearMonth,
            scopeLabel = scopeLabel,
            transactions = transactions,
            subscriptions = subscriptions,
            bankAccounts = bankAccounts,
            loans = loans
        )
        isLoading = false
        res.onSuccess { analysisResult = it }
            .onFailure { err -> errorMessage = err.localizedMessage ?: "Não foi possível gerar a análise do mês." }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.AutoAwesome,
                    contentDescription = null,
                    tint = Color(0xFF10B981)
                )
                Column {
                    Text(
                        text = "Análise do Mês com IA ✨",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${formatShortYearMonthPtBr(yearMonth)} • Escopo: $scopeLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        },
        text = {
            when {
                isLoading -> {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = Color(0xFF10B981))
                        Text(
                            text = "Analisando gastos reais, fatura aberta, parcelas futuras e regra 60/20/20...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                errorMessage != null -> {
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = errorMessage.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                        OutlinedButton(
                            onClick = { retryTick++ },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Tentar novamente")
                        }
                    }
                }
                analysisResult != null -> {
                    val data = analysisResult!!
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = Color(0xFF10B981).copy(alpha = 0.12f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = data.headline,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = Color(0xFF059669)
                                )
                                Text(
                                    text = "Gasto Real: ${formatProjectionCurrency(data.realSpentBrl)} • Fatura Aberta: ${formatProjectionCurrency(data.openCreditInvoiceBrl)} • Parcelas Futuras: ${formatProjectionCurrency(data.futureInstallmentsBrl)} • Saldo Livre: ${formatProjectionCurrency(data.freeRealBalanceBrl)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        data.insights.forEachIndexed { idx, insight ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.Top
                                ) {
                                    Text(
                                        text = "${idx + 1}.",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = Color(0xFF6366F1)
                                    )
                                    Text(
                                        text = insight,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

/**
 * Compact modal displayed while Omni reads an incoming shared PDF, image, or text from Android's Share menu.
 */
@Composable
fun SharedBillProcessingDialog(
    statusMessage: String = "Lendo fatura/comprovante compartilhado..."
) {
    AlertDialog(
        onDismissRequest = {},
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CircularProgressIndicator(
                    modifier = Modifier.size(22.dp),
                    strokeWidth = 2.5.dp,
                    color = Color(0xFF10B981)
                )
                Text(
                    text = "Compartilhar → Omni",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("shared_bill_processing_dialog"),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Extraindo valor, vencimento, Código de Barras e Pix automaticamente para salvar em Finanças.",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {}
    )
}

/**
 * Confirmation bottom sheet / modal shown immediately after a shared invoice, boleto, or receipt
 * is automatically saved in Finanças. Includes 1-tap actions:
 * - Copiar Pix (when captured)
 * - Copiar Código de Barras (when captured)
 * - Editar (opens AddTransactionDialog to adjust account/category/etc.)
 * - Desfazer (deletes the newly created transaction in 1 tap)
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun SharedBillAutoSavedConfirmationSheet(
    summary: AutoSavedSharedBillSummary,
    onEdit: () -> Unit,
    onUndo: () -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val clipboard = LocalClipboardManager.current
    val formattedDate = remember(summary.dateEpochDay) {
        DateCalendarUtils.formatEpochDayPt(summary.dateEpochDay)
    }
    val statusBadgeLabel = when {
        summary.type == "INCOME" -> "Receita Recebida ✓"
        summary.isPendingBill || !summary.isPaid -> "⏳ Pendente (Ainda vou pagar)"
        else -> "✅ Pago / Comprovante"
    }
    val statusBadgeColor = when {
        summary.type == "INCOME" -> Color(0xFF10B981)
        summary.isPendingBill || !summary.isPaid -> Color(0xFFF59E0B)
        else -> Color(0xFF10B981)
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
                .testTag("shared_bill_autosaved_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0xFF10B981).copy(alpha = 0.16f)
                ) {
                    Icon(
                        imageVector = Icons.Default.CheckCircle,
                        contentDescription = null,
                        tint = Color(0xFF10B981),
                        modifier = Modifier
                            .padding(8.dp)
                            .size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Salvo automaticamente em Finanças ✓",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = Color(0xFF059669)
                    )
                    Text(
                        text = if (summary.accountName.isNotBlank()) {
                            "Conta vinculada: ${summary.accountName} • ${summary.category}"
                        } else {
                            "Categoria: ${summary.category}"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = summary.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = formatProjectionCurrency(summary.amountBrl),
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (summary.type == "INCOME") Color(0xFF10B981) else MaterialTheme.colorScheme.primary
                        )
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = statusBadgeColor.copy(alpha = 0.15f)
                        ) {
                            Text(
                                text = statusBadgeLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = statusBadgeColor,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface
                        ) {
                            Text(
                                text = if (summary.isPendingBill) "📅 Vencimento: $formattedDate" else "📅 Data: $formattedDate",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }
                }
            }

            if (summary.pixCode.isNotBlank() || summary.digitableLine.isNotBlank()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (summary.pixCode.isNotBlank()) {
                        Button(
                            onClick = {
                                clipboard.setText(AnnotatedString(summary.pixCode.trim()))
                                Toast.makeText(
                                    context,
                                    "Código Pix copiado para a área de transferência!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0D9488)),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shared_bill_copy_pix_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCode2,
                                contentDescription = "Copiar Pix",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copiar Pix", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (summary.digitableLine.isNotBlank()) {
                        FilledTonalButton(
                            onClick = {
                                clipboard.setText(AnnotatedString(summary.digitableLine.trim()))
                                Toast.makeText(
                                    context,
                                    "Código de barras copiado para a área de transferência!",
                                    Toast.LENGTH_SHORT
                                ).show()
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("shared_bill_copy_barcode_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = "Copiar Código de Barras",
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copiar Código de Barras", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEdit,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shared_bill_edit_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar lançamento",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Editar", fontWeight = FontWeight.Bold)
                }

                OutlinedButton(
                    onClick = onUndo,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("shared_bill_undo_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Undo,
                        contentDescription = "Desfazer lançamento",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Desfazer", fontWeight = FontWeight.Bold)
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("shared_bill_done_btn")
                ) {
                    Text("Concluir", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}


