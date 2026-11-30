package com.example.ui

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
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.*
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    selectedYearMonth: String,
    household: Household,
    transactions: List<FinanceTransaction>,
    subscriptions: List<SubscriptionBill>,
    savingsGoals: List<SavingsGoal>,
    loans: List<LoanRecord> = emptyList(),
    currencyRates: CurrencyRatesState,
    currentUserId: String = "",
    onToggleHideValues: () -> Unit = {},
    onShiftMonth: (Int) -> Unit,
    onRefreshRates: () -> Unit,
    onOpenNewTransactionDialog: () -> Unit = {},
    onAutoPostRecurringBills: () -> Unit = {},
    onOpenFinanceSubSection: (Int) -> Unit = {},
    onUpdateBudgetPlan: (Double, Int, Int, Int) -> Unit = { _, _, _, _ -> },
    onSaveBankAccount: (BankAccount) -> Unit = {},
    onDeleteBankAccount: (String, String) -> Unit = { _, _ -> },
    onSelectBankForDetail: (BankAccount) -> Unit = {},
    onEditTransaction: (FinanceTransaction) -> Unit = {},
    onRepeatTransaction: (FinanceTransaction) -> Unit = {},
    onDeleteTransaction: (String) -> Unit = {},
    onSetCreditTransactionPaid: (FinanceTransaction, Boolean, String, String) -> Unit = { _, _, _, _ -> },
    onPayAllCreditForMonth: (String, String, String) -> Unit = { _, _, _ -> },
    onPayCreditCardInvoice: (String, String, String, String, String, Double) -> Unit = { _, _, _, _, _, _ -> }
) {
    val hideValues = com.example.ui.theme.LocalFinancePrivacyHideValues.current
    var showBudgetEditor by remember { mutableStateOf(false) }
    var showBankAccountModal by remember { mutableStateOf(false) }
    var editingBankAccount by remember { mutableStateOf<BankAccount?>(null) }
    var showFreeBalanceBreakdownModal by remember { mutableStateOf(false) }
    var showMonthlyExportDialog by remember { mutableStateOf(false) }
    var payingInvoiceCardAccount by remember { mutableStateOf<BankAccount?>(null) }

    // Filtro de Escopo: ALL (Tudo), FAMILY (Familiar), PERSONAL (Individual)
    var selectedFinanceScopeFilter by remember { mutableStateOf("ALL") }
    var selectedStatementTypeFilter by remember { mutableStateOf("ALL") } // ALL, INCOME, PIX, DEBIT, CASH, CREDIT, TRANSFER
    var selectedStatementAccountFilter by remember { mutableStateOf("ALL") }

    val filteredAllTransactions = remember(transactions, selectedFinanceScopeFilter, currentUserId) {
        transactions.filter { tx ->
            when (selectedFinanceScopeFilter) {
                PrivacyScope.FAMILY -> tx.privacyScope != PrivacyScope.PERSONAL
                PrivacyScope.PERSONAL -> tx.privacyScope == PrivacyScope.PERSONAL &&
                    (tx.userId == currentUserId || tx.responsibleMemberId == currentUserId || currentUserId.isBlank())
                else -> true
            }
        }
    }

    val monthTx = remember(filteredAllTransactions, selectedYearMonth) {
        filteredAllTransactions.filter { it.yearMonth == selectedYearMonth }
    }

    val bankAccountsWithBalance = remember(household.bankAccounts, filteredAllTransactions, selectedYearMonth, selectedFinanceScopeFilter) {
        val scopedAccounts = household.bankAccounts.filter { acc ->
            when (selectedFinanceScopeFilter) {
                PrivacyScope.FAMILY -> acc.privacyScope != PrivacyScope.PERSONAL
                PrivacyScope.PERSONAL -> acc.privacyScope == PrivacyScope.PERSONAL
                else -> true
            }
        }.ifEmpty { household.bankAccounts }
        BankAccountCatalog.calculateCurrentBalances(scopedAccounts, filteredAllTransactions, selectedYearMonth)
    }

    // Saldo Total Consolidado em Contas Correntes e Carteiras
    val totalBankBalanceBrl = remember(bankAccountsWithBalance) {
        bankAccountsWithBalance.sumOf { it.currentBalanceBrl }
    }

    // Limites e Faturas Consolidados (excluindo Dinheiro / Carteira)
    val creditCapableAccounts = remember(bankAccountsWithBalance) {
        bankAccountsWithBalance.filter { !it.isCashOrWallet() }
    }
    val totalOpenCreditMonthBrl = remember(creditCapableAccounts) {
        creditCapableAccounts.sumOf { it.openInvoiceBrl }
    }
    val totalFutureCreditConsolidatedBrl = remember(creditCapableAccounts, filteredAllTransactions, selectedYearMonth) {
        creditCapableAccounts.sumOf { acc ->
            BankAccountCatalog.totalFutureInvoicesBrl(acc.id, selectedYearMonth, filteredAllTransactions)
        }
    }
    val totalCreditLimitBrl = remember(creditCapableAccounts) {
        creditCapableAccounts.sumOf { it.creditLimitBrl.coerceAtLeast(0.0) }
    }
    val totalAvailableCreditLimitBrl = remember(creditCapableAccounts) {
        creditCapableAccounts.sumOf { it.availableCreditLimitBrl }
    }

    // Receitas e Saídas reais do mês (Renda Base 60/20/20 NUNCA entra aqui!)
    val loggedIncomeBrl = remember(monthTx) {
        monthTx.filter { it.type == "INCOME" }.sumOf { it.amountBrl }
    }
    val immediateAndPaidExpensesBrl = remember(monthTx) {
        monthTx.filter { it.type == "EXPENSE" && it.budgetBucket != "TRANSFER" && (!it.isCreditCard || it.isPaid) }
            .sumOf { it.amountBrl }
    }
    val totalExpensesBrl = remember(monthTx) {
        monthTx.filter { it.type == "EXPENSE" && it.budgetBucket != "TRANSFER" }.sumOf { it.amountBrl }
    }
    val monthlyNetBalanceBrl = loggedIncomeBrl - immediateAndPaidExpensesBrl

    val previousYearMonth = remember(selectedYearMonth) {
        DateCalendarUtils.shiftYearMonth(selectedYearMonth, -1)
    }
    val previousMonthExpensesBrl = remember(filteredAllTransactions, previousYearMonth) {
        filteredAllTransactions
            .filter { it.yearMonth == previousYearMonth && it.type == "EXPENSE" && it.budgetBucket != "TRANSFER" }
            .sumOf { it.amountBrl }
    }

    val sixMonthProjections = remember(selectedYearMonth, filteredAllTransactions, subscriptions, loans) {
        BankAccountCatalog.buildSixMonthProjection(
            baseYearMonth = selectedYearMonth,
            transactions = filteredAllTransactions,
            subscriptions = subscriptions,
            loans = loans
        )
    }

    // Contas Fixas Pendentes do Mês
    val pendingSubscriptionsBrl = remember(subscriptions, selectedYearMonth, selectedFinanceScopeFilter) {
        subscriptions
            .filter { sub ->
                sub.active && sub.lastPostedYearMonth != selectedYearMonth &&
                    when (selectedFinanceScopeFilter) {
                        PrivacyScope.FAMILY -> sub.privacyScope != PrivacyScope.PERSONAL
                        PrivacyScope.PERSONAL -> sub.privacyScope == PrivacyScope.PERSONAL
                        else -> true
                    }
            }
            .sumOf { it.amountBrl }
    }

    // Parcelas de Empréstimos "A Pagar" pendentes no mês selecionado
    val pendingLoansMonthBrl = remember(loans, selectedYearMonth, selectedFinanceScopeFilter) {
        loans
            .filter { loan ->
                loan.type == "A_PAGAR" && !loan.isSettled &&
                    when (selectedFinanceScopeFilter) {
                        PrivacyScope.FAMILY -> loan.privacyScope != PrivacyScope.PERSONAL
                        PrivacyScope.PERSONAL -> loan.privacyScope == PrivacyScope.PERSONAL
                        else -> true
                    }
            }
            .sumOf { it.dueAmountForYearMonth(selectedYearMonth) }
    }

    // Saldo Livre Real do Mês = Saldo Total em Contas - Faturas de Cartão em Aberto do Mês - Contas Fixas Pendentes do Mês - Parcelas de Empréstimos A Pagar do Mês
    val realFreeMonthlyBalanceBrl = remember(
        totalBankBalanceBrl,
        totalOpenCreditMonthBrl,
        pendingSubscriptionsBrl,
        pendingLoansMonthBrl
    ) {
        totalBankBalanceBrl - totalOpenCreditMonthBrl - pendingSubscriptionsBrl - pendingLoansMonthBrl
    }

    // Renda Base EXCLUSIVA para o Plano 60/20/20
    val baseIncomeFor602020 = household.monthlyIncomeBrl.coerceAtLeast(0.0)
    val needsSpent = remember(monthTx) {
        monthTx.filter { it.type == "EXPENSE" && it.budgetBucket == "NEEDS" }.sumOf { it.amountBrl }
    }
    val wantsSpent = remember(monthTx) {
        monthTx.filter { it.type == "EXPENSE" && it.budgetBucket == "WANTS" }.sumOf { it.amountBrl }
    }
    val savingsSpent = remember(monthTx) {
        monthTx.filter { it.type == "EXPENSE" && it.budgetBucket == "SAVINGS" }.sumOf { it.amountBrl }
    }

    val needsTarget = baseIncomeFor602020 * (household.needsPercentage / 100.0)
    val wantsTarget = baseIncomeFor602020 * (household.wantsPercentage / 100.0)
    val savingsTarget = baseIncomeFor602020 * (household.savingsPercentage / 100.0)

    // Extrato filtrado na própria aba Resumo
    val filteredStatementTransactions = remember(
        monthTx,
        selectedStatementTypeFilter,
        selectedStatementAccountFilter
    ) {
        monthTx
            .filter { tx ->
                val pm = tx.resolvedPaymentMethod
                when (selectedStatementTypeFilter) {
                    "INCOME" -> tx.type == "INCOME"
                    "EXPENSE" -> tx.type == "EXPENSE" && !tx.isCreditCard && tx.budgetBucket != "TRANSFER"
                    "PIX" -> pm == "PIX"
                    "DEBIT" -> pm == "DEBIT"
                    "CASH" -> pm == "CASH"
                    "CREDIT" -> tx.isCreditCard || pm == "CREDIT"
                    "TRANSFER" -> tx.type == "TRANSFER" || tx.budgetBucket == "TRANSFER" || pm == "TRANSFER"
                    else -> true
                }
            }
            .filter { tx ->
                selectedStatementAccountFilter == "ALL" ||
                    tx.accountId == selectedStatementAccountFilter ||
                    tx.destinationAccountId == selectedStatementAccountFilter
            }
            .sortedByDescending { it.dateEpochDay }
    }

    if (showMonthlyExportDialog) {
        val parsedYm = try {
            java.time.YearMonth.parse(selectedYearMonth)
        } catch (_: Exception) {
            java.time.YearMonth.now()
        }
        MonthlyExportDialog(
            yearMonth = parsedYm,
            household = household,
            transactions = filteredAllTransactions,
            subscriptions = subscriptions,
            savingsGoals = savingsGoals,
            loans = loans,
            onDismiss = { showMonthlyExportDialog = false }
        )
    }

    if (showBudgetEditor) {
        BudgetPlanEditorDialog(
            currentIncomeBrl = household.monthlyIncomeBrl,
            currentNeeds = household.needsPercentage.toInt(),
            currentWants = household.wantsPercentage.toInt(),
            currentSavings = household.savingsPercentage.toInt(),
            onDismiss = { showBudgetEditor = false },
            onSave = { inc, n, w, s ->
                onUpdateBudgetPlan(inc, n, w, s)
                showBudgetEditor = false
            }
        )
    }

    if (showBankAccountModal) {
        BankAccountEditorDialog(
            initialAccount = editingBankAccount,
            onDismiss = {
                showBankAccountModal = false
                editingBankAccount = null
            },
            onSave = { acc ->
                onSaveBankAccount(acc)
                showBankAccountModal = false
                editingBankAccount = null
            }
        )
    }

    payingInvoiceCardAccount?.let { cardAcc ->
        val totalOpenAllMonths = filteredAllTransactions
            .filter { it.accountId == cardAcc.id && it.type == "EXPENSE" && it.isCreditCard && !it.isPaid }
            .sumOf { it.amountBrl }
        PayCreditInvoiceDialog(
            selectedYearMonth = selectedYearMonth,
            cardAccount = cardAcc,
            allAccounts = bankAccountsWithBalance,
            openCurrentMonthBrl = cardAcc.openInvoiceBrl,
            totalOpenAllMonthsBrl = totalOpenAllMonths,
            onDismiss = { payingInvoiceCardAccount = null },
            onConfirmPayInvoice = { card, payingAcc, amount ->
                onPayCreditCardInvoice(
                    selectedYearMonth,
                    card.id,
                    card.name,
                    payingAcc.id,
                    payingAcc.name,
                    amount
                )
            }
        )
    }

    if (showFreeBalanceBreakdownModal) {
        AlertDialog(
            onDismissRequest = { showFreeBalanceBreakdownModal = false },
            title = {
                Text(
                    text = "💡 Detalhamento • Saldo Livre Real do Mês",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Mostra quanto realmente sobra livre em caixa após descontar todos os compromissos financeiros pendentes de ${DateCalendarUtils.formatYearMonthDisplay(selectedYearMonth)}:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            BreakdownLineItem(
                                label = "(+) Saldo Total em Contas",
                                amountText = formatNonBreakingBrl(totalBankBalanceBrl, hideValues),
                                color = if (totalBankBalanceBrl >= 0.0) Color(0xFF0E7C5B) else MaterialTheme.colorScheme.error
                            )
                            BreakdownLineItem(
                                label = "(-) Faturas de Cartão em Aberto do Mês",
                                amountText = formatNonBreakingBrl(totalOpenCreditMonthBrl, hideValues),
                                color = Color(0xFFD97706)
                            )
                            BreakdownLineItem(
                                label = "(-) Contas Fixas Pendentes do Mês",
                                amountText = formatNonBreakingBrl(pendingSubscriptionsBrl, hideValues),
                                color = Color(0xFFDC2626)
                            )
                            BreakdownLineItem(
                                label = "(-) Parcelas de Empréstimos \"A Pagar\" do Mês",
                                amountText = formatNonBreakingBrl(pendingLoansMonthBrl, hideValues),
                                color = Color(0xFF7C3AED)
                            )
                            HorizontalDivider()
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "(=) Saldo Livre Real do Mês",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = formatNonBreakingBrl(realFreeMonthlyBalanceBrl, hideValues),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (realFreeMonthlyBalanceBrl >= 0.0) Color(0xFF0E7C5B) else MaterialTheme.colorScheme.error
                                )
                            }
                        }
                    }
                    Text(
                        text = "Nota: A Renda Base do Plano 60/20/20 (${formatNonBreakingBrl(baseIncomeFor602020, hideValues)}) é usada exclusivamente para planejamento e nunca é somada ao seu Saldo em Contas.",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            },
            confirmButton = {
                TextButton(onClick = { showFreeBalanceBreakdownModal = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("dashboard_lazy_column"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Seletor de Mês + Filtro de Escopo Simétrico (Tudo | Familiar | Individual)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                MonthSelectorBar(
                    selectedYearMonth = selectedYearMonth,
                    onPrevious = { onShiftMonth(-1) },
                    onNext = { onShiftMonth(1) }
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier.weight(1f, fill = false),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        listOf(
                            "ALL" to "Tudo",
                            PrivacyScope.FAMILY to "Familiar",
                            PrivacyScope.PERSONAL to "Individual"
                        ).forEach { (scopeKey, label) ->
                            FilterChip(
                                selected = selectedFinanceScopeFilter == scopeKey,
                                onClick = { selectedFinanceScopeFilter = scopeKey },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selectedFinanceScopeFilter == scopeKey) FontWeight.Bold else FontWeight.Medium,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = { showMonthlyExportDialog = true },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("export_month_pdf_csv_btn")
                    ) {
                        Text(
                            text = "📄 Exportar Mês (PDF / CSV)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // 2. Card Limpo "Saldo Total em Contas" + Visão Total Consolidada
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(22.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.linearGradient(
                                listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.10f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "SALDO TOTAL EM CONTAS • ${DateCalendarUtils.formatYearMonthDisplay(selectedYearMonth).uppercase()}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = formatNonBreakingBrl(totalBankBalanceBrl, hideValues),
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (totalBankBalanceBrl >= 0.0) {
                                    MaterialTheme.colorScheme.onSurface
                                } else {
                                    MaterialTheme.colorScheme.error
                                }
                            )
                            Text(
                                text = "Balanço do mês (Receitas - Saídas à Vista): ${formatNonBreakingBrl(monthlyNetBalanceBrl, hideValues)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            if (previousMonthExpensesBrl > 0.0) {
                                val diffPct = ((totalExpensesBrl - previousMonthExpensesBrl) / previousMonthExpensesBrl) * 100.0
                                val isLower = diffPct <= 0.0
                                val sign = if (diffPct > 0) "+" else ""
                                Text(
                                    text = String.format(
                                        Locale("pt", "BR"),
                                        "%s Gastos do mês: %s%.1f%% vs. %s (%s)",
                                        if (isLower) "📉" else "📈",
                                        sign,
                                        diffPct,
                                        DateCalendarUtils.formatYearMonthDisplay(previousYearMonth),
                                        formatNonBreakingBrl(previousMonthExpensesBrl, hideValues)
                                    ),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isLower) Color(0xFF0E7C5B) else Color(0xFFD97706)
                                )
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            IconButton(
                                onClick = onToggleHideValues,
                                modifier = Modifier.testTag("toggle_privacy_eye_btn")
                            ) {
                                Icon(
                                    imageVector = if (hideValues) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (hideValues) "Mostrar valores" else "Ocultar valores",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                            FilledTonalButton(
                                onClick = onOpenNewTransactionDialog,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier.testTag("quick_add_tx_hero")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Novo Lançamento", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // Pílulas consolidadas do mês (Receitas, Saídas à Vista, Faturas do Mês)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        SummaryStatPill(
                            label = "Receitas",
                            value = formatNonBreakingBrl(loggedIncomeBrl, hideValues),
                            icon = Icons.Default.ArrowUpward,
                            accent = Color(0xFF0E7C5B),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatPill(
                            label = "Saídas",
                            value = formatNonBreakingBrl(immediateAndPaidExpensesBrl, hideValues),
                            icon = Icons.Default.ArrowDownward,
                            accent = Color(0xFFDC2626),
                            modifier = Modifier.weight(1f)
                        )
                        SummaryStatPill(
                            label = "Faturas Mês",
                            value = formatNonBreakingBrl(totalOpenCreditMonthBrl, hideValues),
                            icon = Icons.Default.CreditCard,
                            accent = Color(0xFFD97706),
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Resumo Consolidado de Cartões e Faturas Futuras (Todos os Bancos)
                    if (creditCapableAccounts.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "💳 Consolidado de Cartões (Todos os Bancos)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    if (totalOpenCreditMonthBrl > 0.009) {
                                        val firstOpenCard = creditCapableAccounts.firstOrNull { it.openInvoiceBrl > 0.009 }
                                            ?: creditCapableAccounts.first()
                                        Text(
                                            text = "Pagar Fatura",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .clickable { payingInvoiceCardAccount = firstOpenCard }
                                                .padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Faturas Futuras: ${formatNonBreakingBrl(totalFutureCreditConsolidatedBrl, hideValues)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(
                                        text = "Limite Total: ${formatNonBreakingBrl(totalCreditLimitBrl, hideValues)} • Disponível: ${formatNonBreakingBrl(totalAvailableCreditLimitBrl, hideValues)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = Color(0xFF0E7C5B),
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. Card Clicável "Saldo Livre Real do Mês"
        item {
            val isPositiveFree = realFreeMonthlyBalanceBrl >= 0.0
            val accentFree = if (isPositiveFree) Color(0xFF0E7C5B) else MaterialTheme.colorScheme.error
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { showFreeBalanceBreakdownModal = true }
                    .testTag("real_free_balance_card"),
                shape = RoundedCornerShape(18.dp),
                colors = CardDefaults.cardColors(
                    containerColor = accentFree.copy(alpha = 0.08f)
                )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.AccountBalanceWallet,
                                contentDescription = null,
                                tint = accentFree,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "SALDO LIVRE REAL DO MÊS",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentFree
                            )
                        }
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = formatNonBreakingBrl(realFreeMonthlyBalanceBrl, hideValues),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = accentFree
                        )
                        Text(
                            text = "Saldo em Contas menos Faturas do Mês, Contas Fixas Pendentes e Empréstimos A Pagar • Toque para detalhar",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.Default.Info,
                        contentDescription = "Ver cálculo detalhado",
                        tint = accentFree
                    )
                }
            }
        }

        // 3.5. Seção Expansível "📈 Projeção dos Próximos 6 Meses"
        item {
            SixMonthProjectionCard(
                projections = sixMonthProjections,
                hideValues = hideValues,
                initiallyExpanded = false,
                collapsible = true
            )
        }

        // 4. Bancos & Carteiras (Toque em qualquer banco abre a Página Individual Dedicada)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Contas Bancárias & Carteiras",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Toque em um banco para abrir sua página exclusiva (limites, faturas futuras e extrato)",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                editingBankAccount = null
                                showBankAccountModal = true
                            },
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("add_bank_account_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Nova Conta", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        bankAccountsWithBalance.forEach { acc ->
                            val isCash = acc.isCashOrWallet()
                            val accColor = Color(acc.colorHex)
                            val futureForAcc = if (isCash) 0.0 else BankAccountCatalog.totalFutureInvoicesBrl(
                                acc.id,
                                selectedYearMonth,
                                filteredAllTransactions
                            )
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = accColor.copy(alpha = 0.09f),
                                modifier = Modifier
                                    .width(215.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .border(1.dp, accColor.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
                                    .clickable { onSelectBankForDetail(acc) }
                                    .testTag("bank_card_${acc.id}")
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(30.dp)
                                                    .clip(CircleShape)
                                                    .background(accColor.copy(alpha = 0.2f)),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Text(acc.iconEmoji, style = MaterialTheme.typography.bodyMedium)
                                            }
                                            Column {
                                                Text(
                                                    text = acc.name,
                                                    style = MaterialTheme.typography.labelLarge,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = if (acc.privacyScope == PrivacyScope.PERSONAL) "🔒 Individual" else "👨‍👩‍👧‍👦 Familiar",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }
                                        }
                                        Icon(
                                            imageVector = Icons.Default.ChevronRight,
                                            contentDescription = "Abrir página do banco",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.height(2.dp))
                                    Text(
                                        text = if (isCash) "Saldo em Dinheiro" else "Saldo em Conta",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = formatNonBreakingBrl(acc.currentBalanceBrl, hideValues),
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (acc.currentBalanceBrl >= 0.0) {
                                            MaterialTheme.colorScheme.onSurface
                                        } else {
                                            MaterialTheme.colorScheme.error
                                        }
                                    )
                                    if (!isCash) {
                                        if (acc.openInvoiceBrl > 0.009) {
                                            Text(
                                                text = "Fatura Mês: ${formatNonBreakingBrl(acc.openInvoiceBrl, hideValues)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFFD97706),
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (futureForAcc > 0.009) {
                                            Text(
                                                text = "Futuras: ${formatNonBreakingBrl(futureForAcc, hideValues)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        if (acc.creditLimitBrl > 0.0) {
                                            Text(
                                                text = "Disp.: ${formatNonBreakingBrl(acc.availableCreditLimitBrl, hideValues)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = Color(0xFF0E7C5B),
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            if (acc.isOverLimitAlertThreshold) {
                                                Text(
                                                    text = "⚠️ Limite em ${acc.creditLimitUsagePercent}%",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.error,
                                                    fontWeight = FontWeight.ExtraBold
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
        }

        // 5. Plano 60/20/20 (Usa Renda Base EXCLUSIVAMENTE como referência de planejamento)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Plano ${household.needsPercentage}/${household.wantsPercentage}/${household.savingsPercentage} (Planejamento)",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (baseIncomeFor602020 > 0.0) {
                                    "Renda Base de referência: ${formatNonBreakingBrl(baseIncomeFor602020, hideValues)} • Gasto: ${formatNonBreakingBrl(totalExpensesBrl, hideValues)}"
                                } else {
                                    "Toque em Editar para definir sua Renda Base de referência do Plano 60/20/20"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = { showBudgetEditor = true },
                            modifier = Modifier.testTag("edit_budget_plan_button")
                        ) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Editar")
                        }
                    }

                    BudgetBucketProgressBar(
                        title = "Necessidades (${household.needsPercentage}%)",
                        subtitle = "Moradia, mercado, saúde, transporte e contas essenciais",
                        spentBrl = needsSpent,
                        targetBrl = needsTarget,
                        color = Color(0xFF0E7C5B),
                        hideValues = hideValues
                    )

                    BudgetBucketProgressBar(
                        title = "Desejos & Lazer (${household.wantsPercentage}%)",
                        subtitle = "Restaurantes, lazer, compras pessoais e assinaturas",
                        spentBrl = wantsSpent,
                        targetBrl = wantsTarget,
                        color = Color(0xFFD97706),
                        hideValues = hideValues
                    )

                    BudgetBucketProgressBar(
                        title = "Metas & Reserva (${household.savingsPercentage}%)",
                        subtitle = "Poupança, investimentos e amortização de dívidas",
                        spentBrl = savingsSpent,
                        targetBrl = savingsTarget,
                        color = Color(0xFF2563EB),
                        hideValues = hideValues
                    )
                }
            }
        }

        // 6. Extrato do Mês integrado diretamente na aba "Resumo"
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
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
                                text = "Extrato • ${DateCalendarUtils.formatYearMonthDisplay(selectedYearMonth)}",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "${filteredStatementTransactions.size} lançamento(s) exibido(s)",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenNewTransactionDialog,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Novo Lançamento", style = MaterialTheme.typography.labelMedium)
                        }
                    }

                    // Filtros rápidos por forma de pagamento
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "ALL" to "Todos",
                            "PIX" to "⚡ Pix",
                            "DEBIT" to "💳 Débito",
                            "CASH" to "💵 Dinheiro/Carteira",
                            "CREDIT" to "💳 Crédito",
                            "TRANSFER" to "🔄 Transferências",
                            "INCOME" to "Receitas"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = selectedStatementTypeFilter == key,
                                onClick = { selectedStatementTypeFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }

                    // Filtro rápido por banco/carteira
                    if (bankAccountsWithBalance.size > 1) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            FilterChip(
                                selected = selectedStatementAccountFilter == "ALL",
                                onClick = { selectedStatementAccountFilter = "ALL" },
                                label = { Text("Todas as Contas") }
                            )
                            bankAccountsWithBalance.forEach { acc ->
                                FilterChip(
                                    selected = selectedStatementAccountFilter == acc.id,
                                    onClick = { selectedStatementAccountFilter = acc.id },
                                    label = { Text("${acc.iconEmoji} ${acc.name}") }
                                )
                            }
                        }
                    }
                }
            }
        }

        if (filteredStatementTransactions.isEmpty()) {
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
                            text = "Nenhum lançamento encontrado para os filtros selecionados neste mês.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        } else {
            items(filteredStatementTransactions, key = { it.id }) { tx ->
                TransactionItemCard(
                    tx = tx,
                    onEdit = { onEditTransaction(tx) },
                    onRepeat = { onRepeatTransaction(tx) },
                    onToggleCreditPaid = {
                        onSetCreditTransactionPaid(tx, !tx.isPaid, tx.accountId, tx.accountName)
                    },
                    onDelete = { onDeleteTransaction(tx.id) }
                )
            }
        }
    }
}

@Composable
private fun BreakdownLineItem(
    label: String,
    amountText: String,
    color: Color
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = amountText,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Bold,
            color = color
        )
    }
}

@Composable
fun MonthSelectorBar(
    selectedYearMonth: String,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 2.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPrevious, modifier = Modifier.testTag("prev_month_button")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mês anterior")
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(
                    Icons.Default.CalendarMonth,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Text(
                    text = DateCalendarUtils.formatYearMonthDisplay(selectedYearMonth),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
            IconButton(onClick = onNext, modifier = Modifier.testTag("next_month_button")) {
                Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próximo mês")
            }
        }
    }
}

@Composable
private fun SummaryStatPill(
    label: String,
    value: String,
    icon: ImageVector,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(accent.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(14.dp))
            }
            Column {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = value,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
fun BudgetBucketProgressBar(
    title: String,
    subtitle: String,
    spentBrl: Double,
    targetBrl: Double,
    color: Color,
    hideValues: Boolean = false
) {
    val ratio = if (targetBrl > 0.0) (spentBrl / targetBrl).toFloat().coerceIn(0f, 1.5f) else 0f
    val overBudget = targetBrl > 0.0 && spentBrl > targetBrl
    val barColor = if (overBudget) MaterialTheme.colorScheme.error else color
    val remaining = targetBrl - spentBrl

    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Bottom
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(text = subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${formatNonBreakingBrl(spentBrl, hideValues)} / ${formatNonBreakingBrl(targetBrl, hideValues)}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = if (targetBrl <= 0.0) "Defina a Renda Base"
                    else if (remaining >= 0) "Livre no bloco: ${formatNonBreakingBrl(remaining, hideValues)}"
                    else "Excedido em ${formatNonBreakingBrl(-remaining, hideValues)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (overBudget) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        LinearProgressIndicator(
            progress = { ratio.coerceIn(0f, 1f) },
            modifier = Modifier
                .fillMaxWidth()
                .height(8.dp)
                .clip(RoundedCornerShape(4.dp)),
            color = barColor,
            trackColor = barColor.copy(alpha = 0.16f)
        )
    }
}

@Composable
fun BudgetPlanEditorDialog(
    currentIncomeBrl: Double,
    currentNeeds: Int,
    currentWants: Int,
    currentSavings: Int,
    onDismiss: () -> Unit,
    onSave: (Double, Int, Int, Int) -> Unit
) {
    var incomeText by remember {
        mutableStateOf(if (currentIncomeBrl > 0.0) currentIncomeBrl.roundToInt().toString() else "")
    }
    var needs by remember { mutableIntStateOf(currentNeeds) }
    var wants by remember { mutableIntStateOf(currentWants) }
    var savings by remember { mutableIntStateOf(currentSavings) }

    val sum = needs + wants + savings

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Configurar Plano 60/20/20", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text(
                    text = "A Renda Base é usada exclusivamente como referência para planejar os blocos 60/20/20 e nunca altera o seu Saldo em Contas.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = incomeText,
                    onValueChange = { incomeText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' } },
                    label = { Text("Renda Base de Planejamento (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("budget_income_input")
                )

                Text(
                    text = "Divisão Percentual (Total: $sum%)",
                    style = MaterialTheme.typography.labelLarge,
                    color = if (sum == 100) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error,
                    fontWeight = FontWeight.Bold
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    AssistChip(
                        onClick = { needs = 60; wants = 20; savings = 20 },
                        label = { Text("60/20/20") }
                    )
                    AssistChip(
                        onClick = { needs = 50; wants = 30; savings = 20 },
                        label = { Text("50/30/20") }
                    )
                    AssistChip(
                        onClick = { needs = 70; wants = 15; savings = 15 },
                        label = { Text("70/15/15") }
                    )
                }

                Column {
                    Text("Necessidades: $needs%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = needs.toFloat(),
                        onValueChange = { needs = it.roundToInt() },
                        valueRange = 10f..85f
                    )
                }
                Column {
                    Text("Desejos & Lazer: $wants%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = wants.toFloat(),
                        onValueChange = { wants = it.roundToInt() },
                        valueRange = 5f..60f
                    )
                }
                Column {
                    Text("Metas & Reserva: $savings%", style = MaterialTheme.typography.labelMedium)
                    Slider(
                        value = savings.toFloat(),
                        onValueChange = { savings = it.roundToInt() },
                        valueRange = 5f..60f
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val inc = incomeText.replace(",", ".").toDoubleOrNull() ?: currentIncomeBrl
                    val total = (needs + wants + savings).coerceAtLeast(1)
                    val normNeeds = ((needs * 100.0) / total).roundToInt()
                    val normWants = ((wants * 100.0) / total).roundToInt()
                    val normSavings = (100 - normNeeds - normWants).coerceAtLeast(0)
                    onSave(inc, normNeeds, normWants, normSavings)
                },
                modifier = Modifier.testTag("save_budget_plan_button")
            ) {
                Text("Salvar Plano")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

fun formatBrl(amount: Double): String {
    val sign = if (amount < 0) "-" else ""
    val absVal = kotlin.math.abs(amount)
    return String.format(Locale("pt", "BR"), "%sR$ %,.2f", sign, absVal)
}

fun formatCurrencySymbol(amount: Double, currency: String): String {
    val symbol = when (currency) {
        "USD" -> "US$"
        "EUR" -> "€"
        "GBP" -> "£"
        else -> "R$"
    }
    return String.format(Locale("pt", "BR"), "%s %,.2f", symbol, amount)
}
