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
import androidx.compose.ui.platform.LocalContext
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

/**
 * Card "📈 Projeção dos Próximos 6 Meses":
 * Displays month-by-month future commitments (credit card installments + recurring fixed bills/expenses + payable loans)
 * with clean horizontal bars and a tap-to-inspect monthly breakdown modal.
 */
@Composable
fun SixMonthProjectionCard(
    projections: List<MonthlyProjectionSummary>,
    hideValues: Boolean = false,
    initiallyExpanded: Boolean = true,
    collapsible: Boolean = false
) {
    var expanded by remember { mutableStateOf(initiallyExpanded) }
    var selectedMonthSummary by remember { mutableStateOf<MonthlyProjectionSummary?>(null) }

    val maxMonthTotal = remember(projections) {
        projections.maxOfOrNull { it.totalCommittedBrl }?.coerceAtLeast(1.0) ?: 1.0
    }
    val sixMonthGrandTotal = remember(projections) {
        projections.sumOf { it.totalCommittedBrl }
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📈 Projeção dos Próximos 6 Meses",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Parcelas de cartão + contas fixas/recorrentes + empréstimos a pagar",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = Color(0xFF6366F1).copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = formatProjectionCurrency(sixMonthGrandTotal, hideValues),
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = Color(0xFF6366F1)
                        )
                    }
                    if (collapsible) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = "Expandir projeção",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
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
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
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
                                        .height(6.dp)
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
                                            text = "💳 Cartão: ${formatProjectionCurrency(month.creditInstallmentsBrl, hideValues)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = Color(0xFFF59E0B)
                                        )
                                    }
                                    if (month.recurringBillsBrl > 0.0) {
                                        Text(
                                            text = "🔁 Fixas: ${formatProjectionCurrency(month.recurringBillsBrl, hideValues)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = Color(0xFF0EA5E9)
                                        )
                                    }
                                    if (month.loanInstallmentsBrl > 0.0) {
                                        Text(
                                            text = "🤝 Emprést.: ${formatProjectionCurrency(month.loanInstallmentsBrl, hideValues)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 10.sp,
                                            color = Color(0xFFEC4899)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Text(
                        text = "💡 Toque em qualquer mês para ver os lançamentos que compõem a previsão.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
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

    fun analyzePages(pages: List<StagedDocumentPage>) {
        if (pages.isEmpty()) {
            Toast.makeText(context, "Não foi possível processar o arquivo selecionado.", Toast.LENGTH_SHORT).show()
            return
        }
        isAnalyzing = true
        scope.launch {
            val result = GeminiFinanceExtractor.analyzeFinancePages(context, pages)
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
                    analyzePages(pages)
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
