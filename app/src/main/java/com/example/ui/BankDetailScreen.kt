package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import java.util.Locale

/**
 * Campo numérico de moeda que suporta sinal negativo ("-") em qualquer teclado Android/Samsung
 * e inclui botão rápido "+/-" para inverter positivo/negativo em 1 toque.
 */
@Composable
fun SignedCurrencyAmountField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    allowNegative: Boolean = true,
    supportingText: String? = null
) {
    val cleanFilter: (String) -> String = { raw ->
        val trimmed = raw.trim()
        val isNeg = allowNegative && trimmed.startsWith("-")
        val digitsAndDot = buildString {
            var hasSeparator = false
            for (ch in trimmed) {
                if (ch.isDigit()) {
                    append(ch)
                } else if ((ch == '.' || ch == ',') && !hasSeparator) {
                    append(',')
                    hasSeparator = true
                }
            }
        }
        if (isNeg) "-$digitsAndDot" else digitsAndDot
    }

    OutlinedTextField(
        value = value,
        onValueChange = { onValueChange(cleanFilter(it)) },
        label = { Text(label) },
        singleLine = true,
        // KeyboardType.Text ou Phone/Uri evita o bloqueio do caractere '-' em teclados Samsung
        keyboardOptions = KeyboardOptions(
            keyboardType = if (allowNegative) KeyboardType.Text else KeyboardType.Decimal
        ),
        trailingIcon = if (allowNegative) {
            {
                Surface(
                    shape = RoundedCornerShape(8.dp),
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .clickable {
                            val current = value.trim()
                            val toggled = if (current.startsWith("-")) {
                                current.removePrefix("-")
                            } else if (current.isEmpty()) {
                                "-"
                            } else {
                                "-$current"
                            }
                            onValueChange(toggled)
                        }
                        .testTag("toggle_sign_button")
                ) {
                    Text(
                        text = "+/-",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
        } else null,
        supportingText = if (!supportingText.isNullOrBlank()) {
            { Text(supportingText, style = MaterialTheme.typography.labelSmall) }
        } else null,
        modifier = modifier
    )
}

fun parseSignedBrlInput(raw: String): Double? {
    val normalized = raw.trim().replace("R$", "").replace(" ", "").replace(",", ".")
    if (normalized.isBlank() || normalized == "-" || normalized == ".") return null
    return normalized.toDoubleOrNull()
}

fun formatNonBreakingBrl(amountBrl: Double, hideValues: Boolean = false): String {
    if (hideValues) return "R$\u00A0••••"
    return formatCurrencyBrl(amountBrl, false).replace("R$ ", "R$\u00A0").replace("-R$ ", "-R$\u00A0")
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PayCreditInvoiceDialog(
    selectedYearMonth: String,
    cardAccount: BankAccount,
    allAccounts: List<BankAccount>,
    openCurrentMonthBrl: Double,
    totalOpenAllMonthsBrl: Double,
    onDismiss: () -> Unit,
    onConfirmPayInvoice: (cardAccount: BankAccount, payingAccount: BankAccount, amountBrl: Double) -> Unit
) {
    val payingCandidates = remember(allAccounts) {
        allAccounts.ifEmpty { listOf(cardAccount) }
    }
    var selectedPayingAccount by remember(payingCandidates, cardAccount) {
        mutableStateOf(
            payingCandidates.firstOrNull { it.id == cardAccount.id }
                ?: payingCandidates.first()
        )
    }
    val defaultPayAmount = if (openCurrentMonthBrl > 0.0) openCurrentMonthBrl else totalOpenAllMonthsBrl
    var isPartialMode by remember { mutableStateOf(false) }
    var amountInput by remember(defaultPayAmount) {
        mutableStateOf(if (defaultPayAmount > 0.0) String.format(Locale.US, "%.2f", defaultPayAmount).replace('.', ',') else "")
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = "💳 Pagar Fatura • ${cardAccount.name}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text("Fatura de ${DateCalendarUtils.formatYearMonthDisplay(selectedYearMonth)}:", style = MaterialTheme.typography.labelMedium)
                            Text(
                                text = formatNonBreakingBrl(openCurrentMonthBrl),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color(0xFFD97706)
                            )
                        }
                        if (totalOpenAllMonthsBrl > openCurrentMonthBrl + 0.01) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Total em aberto (Com futuras):", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = formatNonBreakingBrl(totalOpenAllMonthsBrl),
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Modalidade de Pagamento",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = !isPartialMode,
                        onClick = {
                            isPartialMode = false
                            amountInput = String.format(Locale.US, "%.2f", defaultPayAmount).replace('.', ',')
                        },
                        label = { Text("Valor Total") }
                    )
                    FilterChip(
                        selected = isPartialMode,
                        onClick = { isPartialMode = true },
                        label = { Text("Parcial / Amortizar") }
                    )
                }

                SignedCurrencyAmountField(
                    value = amountInput,
                    onValueChange = {
                        amountInput = it
                        isPartialMode = true
                        errorMsg = null
                    },
                    label = "Valor a Pagar (R$)",
                    allowNegative = false,
                    supportingText = "Debita da conta pagadora e libera o limite do cartão imediatamente.",
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Debitar de qual conta corrente / carteira?",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    payingCandidates.forEach { acc ->
                        FilterChip(
                            selected = selectedPayingAccount.id == acc.id,
                            onClick = { selectedPayingAccount = acc },
                            label = {
                                Text("${acc.iconEmoji} ${acc.name} (${formatNonBreakingBrl(acc.currentBalanceBrl)})")
                            }
                        )
                    }
                }

                errorMsg?.let { msg ->
                    Text(
                        text = msg,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val parsed = parseSignedBrlInput(amountInput) ?: 0.0
                    if (parsed <= 0.0) {
                        errorMsg = "Informe um valor maior que zero para pagar."
                        return@Button
                    }
                    onConfirmPayInvoice(cardAccount, selectedPayingAccount, parsed)
                    onDismiss()
                },
                modifier = Modifier.testTag("confirm_pay_invoice_btn")
            ) {
                Text("Confirmar Pagamento")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

/**
 * Página Dedicada e Individual do Banco / Carteira selecionado.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BankDetailScreen(
    account: BankAccount,
    allAccounts: List<BankAccount>,
    allTransactions: List<FinanceTransaction>,
    selectedYearMonth: String,
    currentUserId: String,
    hideValues: Boolean,
    onToggleHideValues: () -> Unit,
    onBack: () -> Unit,
    onSaveBankAccount: (BankAccount) -> Unit,
    onOpenFullAccountEditor: (BankAccount) -> Unit,
    onOpenNewTransactionForBank: (BankAccount) -> Unit,
    onEditTransaction: (FinanceTransaction) -> Unit,
    onRepeatTransaction: (FinanceTransaction) -> Unit = {},
    onBatchImportStatement: (BankAccount, List<ExtractedStatementItem>) -> Unit = { _, _ -> },
    onDeleteTransaction: (String) -> Unit,
    onSetCreditTransactionPaid: (FinanceTransaction, Boolean, String, String) -> Unit,
    onPayCreditCardInvoice: (String, String, String, String, String, Double) -> Unit,
    onAdjustInvoiceAmount: (String, BankAccount, Double) -> Unit
) {
    BackHandler { onBack() }

    val isCashWallet = account.isCashOrWallet()
    val isPersonalAccount = account.privacyScope == PrivacyScope.PERSONAL
    var selectedScopeFilter by remember(account.id, isPersonalAccount) {
        mutableStateOf(if (isPersonalAccount) PrivacyScope.PERSONAL else "ALL")
    } // ALL, FAMILY, PERSONAL
    val effectiveScopeFilter = if (isPersonalAccount) PrivacyScope.PERSONAL else selectedScopeFilter
    var txCategoryFilter by remember { mutableStateOf("ALL") } // ALL, PIX, DEBIT, CASH, CREDIT, TRANSFER, INCOME

    var showEditBalanceDialog by remember { mutableStateOf(false) }
    var showEditLimitDialog by remember { mutableStateOf(false) }
    var showEditInvoiceDialog by remember { mutableStateOf(false) }
    var showPayInvoiceDialog by remember { mutableStateOf(false) }
    var showAiImportBar by remember { mutableStateOf(false) }
    var pendingBatchStatementResult by remember { mutableStateOf<FinanceAiExtractionResult?>(null) }

    val visibleAllAccounts = remember(allAccounts, currentUserId) {
        FinanceScopeResolver.filterVisibleAccounts(allAccounts, currentUserId)
    }

    val scopedTransactions = remember(allTransactions, allAccounts, effectiveScopeFilter, currentUserId) {
        FinanceScopeResolver.filterVisibleTransactions(
            transactions = allTransactions,
            accounts = allAccounts,
            currentUserId = currentUserId,
            scopeFilter = effectiveScopeFilter
        )
    }

    val liveAccount = remember(account, scopedTransactions, selectedYearMonth) {
        BankAccountCatalog.calculateCurrentBalances(
            accounts = listOf(account),
            transactions = scopedTransactions,
            currentYearMonth = selectedYearMonth
        ).firstOrNull() ?: account
    }

    val futureInvoicesByMonth = remember(liveAccount.id, selectedYearMonth, scopedTransactions, isCashWallet) {
        if (isCashWallet) emptyList()
        else BankAccountCatalog.futureInvoicesByYearMonth(liveAccount.id, selectedYearMonth, scopedTransactions)
    }
    val totalFutureInvoicesBrl = remember(futureInvoicesByMonth) {
        futureInvoicesByMonth.sumOf { it.second }
    }
    val totalOpenAllMonthsBrl = remember(liveAccount.id, scopedTransactions, isCashWallet) {
        if (isCashWallet) 0.0
        else scopedTransactions
            .filter { it.accountId == liveAccount.id && it.type == "EXPENSE" && it.isCreditCard && !it.isPaid }
            .sumOf { it.amountBrl }
    }

    val bankTransactionsForMonth = remember(scopedTransactions, liveAccount.id, selectedYearMonth, txCategoryFilter) {
        scopedTransactions
            .filter { tx ->
                tx.yearMonth == selectedYearMonth &&
                    (tx.accountId == liveAccount.id || tx.destinationAccountId == liveAccount.id)
            }
            .filter { tx ->
                val pm = tx.resolvedPaymentMethod
                when (txCategoryFilter) {
                    "IMMEDIATE" -> tx.type != "TRANSFER" && !tx.isCreditCard
                    "PIX" -> pm == "PIX"
                    "DEBIT" -> pm == "DEBIT"
                    "CASH" -> pm == "CASH"
                    "CREDIT" -> tx.isCreditCard || pm == "CREDIT"
                    "TRANSFER" -> tx.type == "TRANSFER" || tx.budgetBucket == "TRANSFER" || pm == "TRANSFER"
                    "INCOME" -> tx.type == "INCOME"
                    else -> true
                }
            }
            .sortedByDescending { it.dateEpochDay }
    }

    val bankColor = Color(liveAccount.colorHex)

    if (showEditBalanceDialog) {
        var balanceText by remember(liveAccount.currentBalanceBrl) {
            mutableStateOf(String.format(Locale.US, "%.2f", liveAccount.currentBalanceBrl).replace('.', ','))
        }
        AlertDialog(
            onDismissRequest = { showEditBalanceDialog = false },
            title = {
                Text(
                    text = if (isCashWallet) "💵 Editar Saldo em Dinheiro" else "🏦 Editar Saldo da Conta Corrente",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Defina o saldo atual real de ${liveAccount.name}. Valores negativos são permitidos (ex.: cheque especial).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SignedCurrencyAmountField(
                        value = balanceText,
                        onValueChange = { balanceText = it },
                        label = if (isCashWallet) "Saldo em Dinheiro (R$)" else "Saldo Atual em Conta (R$)",
                        allowNegative = true,
                        supportingText = "Toque em '+/-' para alternar entre saldo positivo e negativo.",
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val desired = parseSignedBrlInput(balanceText) ?: 0.0
                        val netTxDelta = liveAccount.currentBalanceBrl - liveAccount.initialBalanceBrl
                        val newInitial = Math.round((desired - netTxDelta) * 100.0) / 100.0
                        onSaveBankAccount(liveAccount.copy(initialBalanceBrl = newInitial).sanitized())
                        showEditBalanceDialog = false
                    }
                ) {
                    Text("Salvar Saldo")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditBalanceDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showEditLimitDialog && !isCashWallet) {
        var limitText by remember(liveAccount.creditLimitBrl) {
            mutableStateOf(String.format(Locale.US, "%.2f", liveAccount.creditLimitBrl).replace('.', ','))
        }
        var closingText by remember(liveAccount.closingDay) { mutableStateOf(liveAccount.closingDay.toString()) }
        var dueText by remember(liveAccount.dueDay) { mutableStateOf(liveAccount.dueDay.toString()) }
        AlertDialog(
            onDismissRequest = { showEditLimitDialog = false },
            title = { Text("💳 Editar Limite e Datas do Cartão", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    SignedCurrencyAmountField(
                        value = limitText,
                        onValueChange = { limitText = it },
                        label = "Limite Total do Cartão (R$)",
                        allowNegative = false,
                        supportingText = "O limite disponível é recalculado automaticamente descontando as faturas em aberto.",
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = closingText,
                            onValueChange = { closingText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Dia Fechamento") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedTextField(
                            value = dueText,
                            onValueChange = { dueText = it.filter { c -> c.isDigit() }.take(2) },
                            label = { Text("Dia Vencimento") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val newLimit = (parseSignedBrlInput(limitText) ?: 0.0).coerceAtLeast(0.0)
                        val newClosing = (closingText.toIntOrNull() ?: liveAccount.closingDay).coerceIn(1, 31)
                        val newDue = (dueText.toIntOrNull() ?: liveAccount.dueDay).coerceIn(1, 31)
                        onSaveBankAccount(
                            liveAccount.copy(
                                creditLimitBrl = newLimit,
                                closingDay = newClosing,
                                dueDay = newDue
                            ).sanitized()
                        )
                        showEditLimitDialog = false
                    }
                ) {
                    Text("Salvar Limite")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditLimitDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showEditInvoiceDialog && !isCashWallet) {
        var invoiceText by remember(liveAccount.openInvoiceBrl) {
            mutableStateOf(String.format(Locale.US, "%.2f", liveAccount.openInvoiceBrl).replace('.', ','))
        }
        AlertDialog(
            onDismissRequest = { showEditInvoiceDialog = false },
            title = { Text("🧾 Ajustar Valor da Fatura Atual", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Ajuste o valor total em aberto da fatura de ${DateCalendarUtils.formatYearMonthDisplay(selectedYearMonth)} para ${liveAccount.name}.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    SignedCurrencyAmountField(
                        value = invoiceText,
                        onValueChange = { invoiceText = it },
                        label = "Valor da Fatura em Aberto (R$)",
                        allowNegative = false,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val desired = (parseSignedBrlInput(invoiceText) ?: 0.0).coerceAtLeast(0.0)
                        onAdjustInvoiceAmount(selectedYearMonth, liveAccount, desired)
                        showEditInvoiceDialog = false
                    }
                ) {
                    Text("Atualizar Fatura")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditInvoiceDialog = false }) { Text("Cancelar") }
            }
        )
    }

    if (showPayInvoiceDialog && !isCashWallet) {
        PayCreditInvoiceDialog(
            selectedYearMonth = selectedYearMonth,
            cardAccount = liveAccount,
            allAccounts = visibleAllAccounts,
            openCurrentMonthBrl = liveAccount.openInvoiceBrl,
            totalOpenAllMonthsBrl = totalOpenAllMonthsBrl,
            onDismiss = { showPayInvoiceDialog = false },
            onConfirmPayInvoice = { cardAcc, payingAcc, amountBrl ->
                onPayCreditCardInvoice(
                    selectedYearMonth,
                    cardAcc.id,
                    cardAcc.name,
                    payingAcc.id,
                    payingAcc.name,
                    amountBrl
                )
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("bank_detail_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Top Header Bar
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onBack,
                                modifier = Modifier.testTag("bank_detail_back_btn")
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar")
                            }
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(CircleShape)
                                    .background(bankColor.copy(alpha = 0.16f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(liveAccount.iconEmoji, style = MaterialTheme.typography.titleMedium)
                            }
                            Column {
                                Text(
                                    text = liveAccount.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${liveAccount.institution} • ${if (liveAccount.privacyScope == PrivacyScope.PERSONAL) "🔒 Individual" else "👨‍👩‍👧‍👦 Familiar"}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(onClick = onToggleHideValues) {
                                Icon(
                                    imageVector = if (hideValues) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = "Alternar visibilidade dos saldos"
                                )
                            }
                            IconButton(onClick = { onOpenFullAccountEditor(liveAccount) }) {
                                Icon(Icons.Default.Settings, contentDescription = "Configurações da Conta")
                            }
                        }
                    }

                    // Filtro de escopo simétrico: Tudo | Familiar | Individual + Botão discreto "🤖 Importar PDF / Print (IA)"
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isPersonalAccount) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                modifier = Modifier.testTag("bank_detail_personal_badge")
                            ) {
                                Text(
                                    text = "🔒 Conta Individual",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        } else {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(
                                    "ALL" to "Tudo",
                                    PrivacyScope.FAMILY to "Familiar",
                                    PrivacyScope.PERSONAL to "Individual"
                                ).forEach { (key, label) ->
                                    FilterChip(
                                        selected = selectedScopeFilter == key,
                                        onClick = { selectedScopeFilter = key },
                                        label = { Text(label, style = MaterialTheme.typography.labelSmall) }
                                    )
                                }
                            }
                        }
                        FilledTonalButton(
                            onClick = { showAiImportBar = !showAiImportBar },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("bank_detail_ai_import_btn")
                        ) {
                            Text(
                                text = "🤖 Importar PDF / Print (IA)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (showAiImportBar) {
                        FinanceAiImportBar(
                            label = "🤖 Importar Extrato PDF, Fatura ou Comprovante para ${liveAccount.name}",
                            compact = true,
                            onResult = { result ->
                                if (result.statementItems.isNotEmpty()) {
                                    pendingBatchStatementResult = result
                                } else {
                                    val rec = result.singleReceipt
                                    if (rec != null && rec.amountBrl > 0.0) {
                                        val singleItem = ExtractedStatementItem(
                                            dateBr = rec.dateBr,
                                            dateEpochDay = rec.dateEpochDay,
                                            description = rec.title,
                                            amountBrl = rec.amountBrl,
                                            type = rec.transactionType,
                                            paymentMethod = rec.paymentMethod,
                                            isCreditCard = !isCashWallet && rec.isCreditCard,
                                            installmentCount = rec.installmentCount,
                                            installmentIndex = 1,
                                            suggestedCategory = rec.suggestedCategory
                                        )
                                        pendingBatchStatementResult = result.copy(
                                            mode = "MULTI_STATEMENT",
                                            statementItems = listOf(singleItem)
                                        )
                                    }
                                }
                            }
                        )
                    }
                }
            }
        }

        // BLOCO 1: Saldo da Conta Corrente / Saldo em Dinheiro
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, bankColor.copy(alpha = 0.35f), RoundedCornerShape(18.dp)),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isCashWallet) "💵 Saldo em Dinheiro (R$)" else "🏦 Saldo da Conta Corrente",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatNonBreakingBrl(liveAccount.currentBalanceBrl, hideValues),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (liveAccount.currentBalanceBrl >= 0.0) {
                                MaterialTheme.colorScheme.onSurface
                            } else {
                                MaterialTheme.colorScheme.error
                            }
                        )
                        if (!isCashWallet) {
                            Text(
                                text = "Compras no crédito não descontam deste saldo até o pagamento da fatura.",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    FilledTonalButton(
                        onClick = { showEditBalanceDialog = true },
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("edit_checking_balance_btn")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Editar Saldo", style = MaterialTheme.typography.labelMedium)
                    }
                }
            }
        }

        // BLOCO 2: Limite do Cartão de Crédito (Oculto para Dinheiro / Carteira)
        if (!isCashWallet) {
            item {
                val limitTotal = liveAccount.creditLimitBrl.coerceAtLeast(0.0)
                val limitUsed = liveAccount.usedCreditLimitBrl.coerceAtLeast(0.0)
                val limitAvail = liveAccount.availableCreditLimitBrl
                val usageRatio = if (limitTotal > 0.0) (limitUsed / limitTotal).toFloat().coerceIn(0f, 1f) else 0f

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "💳 Limite do Cartão de Crédito",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Fecha dia ${liveAccount.closingDay} • Vence dia ${liveAccount.dueDay}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextButton(
                                onClick = { showEditLimitDialog = true },
                                modifier = Modifier.testTag("edit_credit_limit_btn")
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(15.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Editar Limite")
                            }
                        }

                        LinearProgressIndicator(
                            progress = { usageRatio },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(8.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (liveAccount.isOverLimitAlertThreshold) MaterialTheme.colorScheme.error else bankColor,
                            trackColor = MaterialTheme.colorScheme.surfaceVariant
                        )

                        if (liveAccount.isOverLimitAlertThreshold) {
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "⚠️ Alerta de Limite: Você atingiu ${liveAccount.creditLimitUsagePercent}% do limite do cartão ${liveAccount.name} (Alerta configurado em ${liveAccount.limitAlertThresholdPercent}%).",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column {
                                Text("Limite Total", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = formatNonBreakingBrl(limitTotal, hideValues),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Text("Em Uso (Faturas)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = formatNonBreakingBrl(limitUsed, hideValues),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color(0xFFD97706)
                                )
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Disponível", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(
                                    text = formatNonBreakingBrl(limitAvail, hideValues),
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (limitAvail >= 0.0) Color(0xFF0E7C5B) else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                }
            }

            // BLOCO 3: Valor da Fatura Atual
            item {
                val openNow = liveAccount.openInvoiceBrl
                val statusLabel = if (openNow > 0.009) "EM ABERTO" else "QUITADA / ZERADA"
                val statusColor = if (openNow > 0.009) Color(0xFFD97706) else Color(0xFF0E7C5B)

                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "🧾 Fatura Atual (${DateCalendarUtils.formatYearMonthDisplay(selectedYearMonth)})",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Fechamento dia ${liveAccount.closingDay} • Vencimento dia ${liveAccount.dueDay}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(8.dp),
                                color = statusColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = statusColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        Text(
                            text = formatNonBreakingBrl(openNow, hideValues),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = statusColor
                        )

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            OutlinedButton(
                                onClick = { showEditInvoiceDialog = true },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Editar Valor", maxLines = 1)
                            }
                            Button(
                                onClick = { showPayInvoiceDialog = true },
                                enabled = totalOpenAllMonthsBrl > 0.009,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("pay_bank_invoice_btn")
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Pagar Fatura", maxLines = 1)
                            }
                        }
                    }
                }
            }

            // BLOCO 4: Faturas Futuras exclusivas deste banco/cartão
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column {
                                Text(
                                    text = "📅 Faturas Futuras • ${liveAccount.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Total futuro acumulado: ${formatNonBreakingBrl(totalFutureInvoicesBrl, hideValues)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (totalFutureInvoicesBrl > 0.009) {
                                TextButton(onClick = { showPayInvoiceDialog = true }) {
                                    Text("Amortizar")
                                }
                            }
                        }

                        if (futureInvoicesByMonth.isEmpty()) {
                            Text(
                                text = "Nenhuma parcela ou fatura futura pendente para os próximos meses neste cartão.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            futureInvoicesByMonth.forEach { (ym, totalMonthBrl) ->
                                Surface(
                                    shape = RoundedCornerShape(12.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = DateCalendarUtils.formatYearMonthDisplay(ym),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        Text(
                                            text = formatNonBreakingBrl(totalMonthBrl, hideValues),
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = Color(0xFFD97706)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // BLOCO 5: Extrato Exclusivo deste Banco / Carteira
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "Extrato • ${liveAccount.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "${bankTransactionsForMonth.size} lançamento(s) em ${DateCalendarUtils.formatYearMonthDisplay(selectedYearMonth)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = { onOpenNewTransactionForBank(liveAccount) },
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Novo Lançamento", style = MaterialTheme.typography.labelMedium)
                }
            }
        }

        item {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                val filterChips = buildList {
                    add("ALL" to "Todos")
                    if (!isCashWallet) {
                        add("PIX" to "⚡ Pix")
                        add("DEBIT" to "💳 Débito")
                        add("CREDIT" to "💳 Crédito")
                    } else {
                        add("CASH" to "💵 Dinheiro/Carteira")
                    }
                    add("TRANSFER" to "🔄 Transferências")
                    add("INCOME" to "Entradas")
                }
                filterChips.forEach { (key, label) ->
                    FilterChip(
                        selected = txCategoryFilter == key,
                        onClick = { txCategoryFilter = key },
                        label = { Text(label) }
                    )
                }
            }
        }

        if (bankTransactionsForMonth.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Nenhuma movimentação registrada para ${liveAccount.name} neste mês.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(bankTransactionsForMonth, key = { it.id }) { tx ->
                TransactionItemCard(
                    tx = tx,
                    onEdit = { onEditTransaction(tx) },
                    onRepeat = { onRepeatTransaction(tx) },
                    onToggleCreditPaid = {
                        onSetCreditTransactionPaid(tx, !tx.isPaid, liveAccount.id, liveAccount.name)
                    },
                    onDelete = { onDeleteTransaction(tx.id) }
                )
            }
        }
    }

    pendingBatchStatementResult?.let { batchResult ->
        BatchStatementImportReviewDialog(
            items = batchResult.statementItems,
            institutionHint = batchResult.institutionHint,
            bankAccounts = allAccounts,
            defaultAccountId = liveAccount.id,
            existingTransactions = allTransactions,
            onDismiss = { pendingBatchStatementResult = null },
            onConfirmImport = { targetAcc, selectedItems ->
                onBatchImportStatement(targetAcc, selectedItems)
                pendingBatchStatementResult = null
                showAiImportBar = false
            }
        )
    }
}
