package com.example.ui

import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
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
import com.example.ui.theme.*
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
fun SavingsReportsScreen(
    selectedYearMonth: String,
    household: Household,
    transactions: List<FinanceTransaction>,
    subscriptions: List<SubscriptionBill> = emptyList(),
    savingsGoals: List<SavingsGoal>,
    loans: List<LoanRecord> = emptyList(),
    currencyRates: CurrencyRatesState = CurrencyRatesState(),
    onSaveBudgetPlan: (String, Double, Int, Int, Int) -> Unit,
    onAddSavingsGoal: (
        title: String,
        targetAmountBrl: Double,
        currentAmountBrl: Double,
        incomePercentage: Int,
        category: String,
        targetYearMonth: String,
        purposeOrInstitution: String,
        linkedAccountId: String,
        linkedAccountName: String,
        monthlyTargetContributionBrl: Double
    ) -> Unit,
    onUpdateSavingsGoal: (
        existing: SavingsGoal,
        title: String,
        targetAmountBrl: Double,
        currentAmountBrl: Double,
        incomePercentage: Int,
        category: String,
        targetYearMonth: String,
        purposeOrInstitution: String,
        linkedAccountId: String,
        linkedAccountName: String,
        monthlyTargetContributionBrl: Double
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onContributeGoal: (SavingsGoal, Double, Boolean) -> Unit,
    onDeleteGoal: (String) -> Unit,
    onAddSubscription: (
        title: String,
        amountOriginal: Double,
        currency: String,
        category: String,
        budgetBucket: String,
        dueDayOfMonth: Int,
        reminderDaysBefore: Int,
        autoPostEnabled: Boolean,
        privacyScope: String,
        syncDueDayToCalendar: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _ -> },
    onUpdateSubscription: (
        existing: SubscriptionBill,
        title: String,
        amountOriginal: Double,
        currency: String,
        category: String,
        budgetBucket: String,
        dueDayOfMonth: Int,
        reminderDaysBefore: Int,
        autoPostEnabled: Boolean,
        privacyScope: String,
        syncDueDayToCalendar: Boolean
    ) -> Unit = { _, _, _, _, _, _, _, _, _, _, _ -> },
    onPostSubscriptionNow: (SubscriptionBill) -> Unit = {},
    onAutoPostAllSubscriptions: () -> Unit = {},
    onDeleteSubscription: (String) -> Unit = {},
    onSaveLoan: (LoanRecord) -> Unit = {},
    onDeleteLoan: (String) -> Unit = {},
    onRegisterLoanPayment: (LoanRecord, Double, Long, String, String, String) -> Unit = { _, _, _, _, _, _ -> },
    onUpdateCategoryBudget: (String, Double) -> Unit = { _, _ -> },
    onAddCustomCategory: (String) -> Unit = {}
) {
    val cardRadius = LocalOrganicCardRadius.current
    val hideValues = LocalFinancePrivacyHideValues.current
    val triggerFeedback = rememberOmniFeedback()

    var scopeFilter by remember { mutableStateOf("ALL") } // ALL, FAMILY, PERSONAL
    var loanSubTab by remember { mutableStateOf("A_PAGAR") } // A_PAGAR vs A_RECEBER
    var showSettledLoansHistory by remember { mutableStateOf(false) }

    var showBudgetConfigDialog by remember { mutableStateOf(false) }
    var showAddGoalDialog by remember { mutableStateOf(false) }
    var editingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var contributingGoal by remember { mutableStateOf<SavingsGoal?>(null) }
    var deletingGoal by remember { mutableStateOf<SavingsGoal?>(null) }

    var showSubscriptionDialog by remember { mutableStateOf(false) }
    var editingSubscription by remember { mutableStateOf<SubscriptionBill?>(null) }
    var deletingSubscription by remember { mutableStateOf<SubscriptionBill?>(null) }

    var showLoanEditorDialog by remember { mutableStateOf(false) }
    var editingLoan by remember { mutableStateOf<LoanRecord?>(null) }
    var payingLoan by remember { mutableStateOf<LoanRecord?>(null) }
    var deletingLoan by remember { mutableStateOf<LoanRecord?>(null) }

    val calculatedAccounts = remember(household.bankAccounts, transactions, selectedYearMonth) {
        BankAccountCatalog.calculateCurrentBalances(household.bankAccounts, transactions, selectedYearMonth)
    }

    val filteredSubscriptions = remember(subscriptions, scopeFilter) {
        subscriptions.filter { sub ->
            when (scopeFilter) {
                PrivacyScope.FAMILY -> sub.privacyScope != PrivacyScope.PERSONAL
                PrivacyScope.PERSONAL -> sub.privacyScope == PrivacyScope.PERSONAL
                else -> true
            }
        }
    }

    val filteredLoans = remember(loans, scopeFilter) {
        loans.filter { loan ->
            when (scopeFilter) {
                PrivacyScope.FAMILY -> loan.privacyScope != PrivacyScope.PERSONAL
                PrivacyScope.PERSONAL -> loan.privacyScope == PrivacyScope.PERSONAL
                else -> true
            }
        }
    }

    val totalRemainingPayableBrl = remember(filteredLoans) {
        filteredLoans.filter { it.type == "A_PAGAR" && !it.isSettled }.sumOf { it.remainingAmountBrl }
    }
    val totalRemainingReceivableBrl = remember(filteredLoans) {
        filteredLoans.filter { it.type == "A_RECEBER" && !it.isSettled }.sumOf { it.remainingAmountBrl }
    }

    val activeLoansForTab = remember(filteredLoans, loanSubTab) {
        filteredLoans.filter { it.type == loanSubTab && !it.isSettled }
    }
    val settledLoansForTab = remember(filteredLoans, loanSubTab) {
        filteredLoans.filter { it.type == loanSubTab && it.isSettled }
    }

    // Renda Base EXCLUSIVA para o Plano 60/20/20
    val baseIncomeBrl = household.monthlyIncomeBrl.coerceAtLeast(0.0)
    val monthExpenses = remember(transactions, selectedYearMonth, scopeFilter) {
        transactions.filter { tx ->
            tx.yearMonth == selectedYearMonth &&
                tx.type == "EXPENSE" &&
                tx.budgetBucket != "TRANSFER" &&
                when (scopeFilter) {
                    PrivacyScope.FAMILY -> tx.privacyScope != PrivacyScope.PERSONAL
                    PrivacyScope.PERSONAL -> tx.privacyScope == PrivacyScope.PERSONAL
                    else -> true
                }
        }
    }
    val needsSpent = remember(monthExpenses) { monthExpenses.filter { it.budgetBucket == "NEEDS" }.sumOf { it.amountBrl } }
    val wantsSpent = remember(monthExpenses) { monthExpenses.filter { it.budgetBucket == "WANTS" }.sumOf { it.amountBrl } }
    val savingsSpent = remember(monthExpenses) { monthExpenses.filter { it.budgetBucket == "SAVINGS" }.sumOf { it.amountBrl } }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("savings_reports_list"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // 1. Cabeçalho + Filtro de Escopo Simétrico (Tudo | Familiar | Individual)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Contas Fixas, Empréstimos & Metas",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "ALL" to "Tudo",
                        PrivacyScope.FAMILY to "👨‍👩‍👧‍👦 Familiar",
                        PrivacyScope.PERSONAL to "🔒 Individual"
                    ).forEach { (key, label) ->
                        FilterChip(
                            selected = scopeFilter == key,
                            onClick = { scopeFilter = key },
                            label = { Text(label, fontWeight = if (scopeFilter == key) FontWeight.Bold else FontWeight.Medium) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }
        }

        // 2. SEÇÃO: EMPRÉSTIMOS & FINANCIAMENTOS (A Pagar e A Receber)
        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("loans_section_card"),
                shape = RoundedCornerShape(cardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "🤝 Empréstimos & Financiamentos",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Separados do Saldo em Contas até o pagamento ou recebimento efetivo",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(
                            onClick = {
                                editingLoan = null
                                showLoanEditorDialog = true
                            },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("add_new_loan_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Novo Empréstimo", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }

                    // Cards de Resumo Separados: Total Restante a Pagar | Total Restante a Receber
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = ExpenseCoral.copy(alpha = 0.11f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { loanSubTab = "A_PAGAR" }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Total Restante a Pagar",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatNonBreakingBrl(totalRemainingPayableBrl, hideValues),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = ExpenseCoral
                                )
                            }
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = IncomeEmerald.copy(alpha = 0.11f),
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { loanSubTab = "A_RECEBER" }
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Text(
                                    text = "Total Restante a Receber",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = formatNonBreakingBrl(totalRemainingReceivableBrl, hideValues),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = IncomeEmerald
                                )
                            }
                        }
                    }

                    // Sub-abas: A Pagar (Peguei) | A Receber (Emprestei)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilterChip(
                            selected = loanSubTab == "A_PAGAR",
                            onClick = { loanSubTab = "A_PAGAR" },
                            label = {
                                val count = filteredLoans.count { it.type == "A_PAGAR" && !it.isSettled }
                                Text("📉 A Pagar • Peguei ($count)", fontWeight = FontWeight.Bold)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("loan_subtab_payable")
                        )
                        FilterChip(
                            selected = loanSubTab == "A_RECEBER",
                            onClick = { loanSubTab = "A_RECEBER" },
                            label = {
                                val count = filteredLoans.count { it.type == "A_RECEBER" && !it.isSettled }
                                Text("📈 A Receber • Emprestei ($count)", fontWeight = FontWeight.Bold)
                            },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("loan_subtab_receivable")
                        )
                    }

                    if (activeLoansForTab.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (loanSubTab == "A_PAGAR") {
                                    "Nenhum empréstimo ou financiamento 'A Pagar' ativo no momento."
                                } else {
                                    "Nenhum empréstimo 'A Receber' ativo no momento."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        activeLoansForTab.forEach { loan ->
                            LoanRecordCard(
                                loan = loan,
                                hideValues = hideValues,
                                onPayOrReceive = { payingLoan = loan },
                                onEdit = {
                                    editingLoan = loan
                                    showLoanEditorDialog = true
                                },
                                onDelete = { deletingLoan = loan }
                            )
                        }
                    }

                    // Histórico recolhível de QUITADOS
                    if (settledLoansForTab.isNotEmpty()) {
                        TextButton(
                            onClick = { showSettledLoansHistory = !showSettledLoansHistory },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = if (showSettledLoansHistory) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (showSettledLoansHistory) {
                                    "Ocultar Histórico de Quitados (${settledLoansForTab.size})"
                                } else {
                                    "Ver Histórico de Quitados (${settledLoansForTab.size})"
                                },
                                fontWeight = FontWeight.Bold
                            )
                        }
                        AnimatedVisibility(visible = showSettledLoansHistory) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                settledLoansForTab.forEach { loan ->
                                    LoanRecordCard(
                                        loan = loan,
                                        hideValues = hideValues,
                                        onPayOrReceive = { payingLoan = loan },
                                        onEdit = {
                                            editingLoan = loan
                                            showLoanEditorDialog = true
                                        },
                                        onDelete = { deletingLoan = loan }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 3. SEÇÃO: CONTAS FIXAS A VENCER (Custos Mensais & Assinaturas)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📅 Contas Fixas a Vencer (${filteredSubscriptions.size})",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Aluguel, luz, internet, condomínio e assinaturas sincronizadas com a Agenda",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (filteredSubscriptions.any { it.active && it.lastPostedYearMonth != selectedYearMonth }) {
                                OutlinedButton(
                                    onClick = {
                                        onAutoPostAllSubscriptions()
                                        triggerFeedback("Contas fixas lançadas no mês!")
                                    },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text("Lançar Todas", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                }
                            }
                            FilledTonalButton(
                                onClick = {
                                    editingSubscription = null
                                    showSubscriptionDialog = true
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier.testTag("add_fixed_bill_btn")
                            ) {
                                Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Nova Fixa", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }

        if (filteredSubscriptions.isNotEmpty()) {
            items(filteredSubscriptions, key = { "sub_${it.id}" }) { sub ->
                SubscriptionBillCard(
                    subscription = sub,
                    selectedYearMonth = selectedYearMonth,
                    onPostForMonth = {
                        onPostSubscriptionNow(sub)
                        triggerFeedback("${sub.title} lançada no mês!")
                    },
                    onEdit = {
                        editingSubscription = sub
                        showSubscriptionDialog = true
                    },
                    onDelete = { deletingSubscription = sub }
                )
            }
        }

        // 4. SEÇÃO: METAS PERSONALIZADAS DA FAMÍLIA
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "🎯 Metas Financeiras da Família (${savingsGoals.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Reserva de emergência, viagens, reformas e sonhos",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                FilledTonalButton(
                    onClick = {
                        editingGoal = null
                        showAddGoalDialog = true
                    },
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("open_add_goal_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Nova Meta", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                }
            }
        }

        if (savingsGoals.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(cardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Text(
                        text = "Nenhuma meta cadastrada ainda. Toque em 'Nova Meta' para começar a poupar com progresso visual.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(18.dp)
                    )
                }
            }
        } else {
            items(savingsGoals, key = { "goal_${it.id}" }) { goal ->
                SavingsGoalItemCard(
                    goal = goal,
                    hideValues = hideValues,
                    onContribute = { contributingGoal = goal },
                    onEdit = {
                        editingGoal = goal
                        showAddGoalDialog = true
                    },
                    onDelete = { deletingGoal = goal }
                )
            }
        }

        // 5. SEÇÃO: PLANO 60/20/20 (Renda Base EXCLUSIVA como referência de planejamento)
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cardRadius),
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "📊 Parâmetros do Plano ${household.needsPercentage}/${household.wantsPercentage}/${household.savingsPercentage}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (baseIncomeBrl > 0.0) {
                                    "Renda Base de referência: ${formatNonBreakingBrl(baseIncomeBrl, hideValues)} (exclusiva para planejamento)"
                                } else {
                                    "Toque em Configurar para definir a Renda Base de referência do Plano 60/20/20"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(onClick = { showBudgetConfigDialog = true }) {
                            Icon(Icons.Default.Tune, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Configurar")
                        }
                    }

                    BudgetBucketProgressBar(
                        title = "Necessidades (${household.needsPercentage}%)",
                        subtitle = "Essenciais do mês",
                        spentBrl = needsSpent,
                        targetBrl = baseIncomeBrl * (household.needsPercentage / 100.0),
                        color = NeedsBlue,
                        hideValues = hideValues
                    )
                    BudgetBucketProgressBar(
                        title = "Desejos & Lazer (${household.wantsPercentage}%)",
                        subtitle = "Qualidade de vida e lazer",
                        spentBrl = wantsSpent,
                        targetBrl = baseIncomeBrl * (household.wantsPercentage / 100.0),
                        color = WantsAmber,
                        hideValues = hideValues
                    )
                    BudgetBucketProgressBar(
                        title = "Metas & Reserva (${household.savingsPercentage}%)",
                        subtitle = "Investimentos e objetivos",
                        spentBrl = savingsSpent,
                        targetBrl = baseIncomeBrl * (household.savingsPercentage / 100.0),
                        color = SavingsGold,
                        hideValues = hideValues
                    )
                }
            }
        }
    }

    // DIALOGS
    if (showBudgetConfigDialog) {
        BudgetPlanEditorDialog(
            currentIncomeBrl = household.monthlyIncomeBrl,
            currentNeeds = household.needsPercentage.toInt(),
            currentWants = household.wantsPercentage.toInt(),
            currentSavings = household.savingsPercentage.toInt(),
            onDismiss = { showBudgetConfigDialog = false },
            onSave = { inc, n, w, s ->
                onSaveBudgetPlan(household.name, inc, n, w, s)
                showBudgetConfigDialog = false
            }
        )
    }

    if (showSubscriptionDialog) {
        val existingSub = editingSubscription
        AddSubscriptionDialog(
            initialSubscription = existingSub,
            currencyRates = currencyRates,
            onDismiss = {
                showSubscriptionDialog = false
                editingSubscription = null
            },
            onSave = { title, amountOrig, currency, category, bucket, dueDay, reminderDays, autoPost, privacyScope, syncToAgenda ->
                if (existingSub == null) {
                    onAddSubscription(
                        title,
                        amountOrig,
                        currency,
                        category,
                        bucket,
                        dueDay,
                        reminderDays,
                        autoPost,
                        privacyScope,
                        syncToAgenda
                    )
                } else {
                    onUpdateSubscription(
                        existingSub,
                        title,
                        amountOrig,
                        currency,
                        category,
                        bucket,
                        dueDay,
                        reminderDays,
                        autoPost,
                        privacyScope,
                        syncToAgenda
                    )
                }
                showSubscriptionDialog = false
                editingSubscription = null
            }
        )
    }

    deletingSubscription?.let { sub ->
        OmniConfirmDeleteDialog(
            title = "Excluir Conta Fixa",
            message = "Deseja remover '${sub.title}'?",
            onConfirm = {
                onDeleteSubscription(sub.id)
                deletingSubscription = null
            },
            onDismiss = { deletingSubscription = null }
        )
    }

    if (showLoanEditorDialog) {
        LoanEditorDialog(
            initialLoan = editingLoan,
            defaultType = loanSubTab,
            bankAccounts = calculatedAccounts,
            onDismiss = {
                showLoanEditorDialog = false
                editingLoan = null
            },
            onSave = { loan ->
                onSaveLoan(loan)
                showLoanEditorDialog = false
                editingLoan = null
            }
        )
    }

    payingLoan?.let { loan ->
        RegisterLoanPaymentDialog(
            loan = loan,
            bankAccounts = calculatedAccounts,
            onDismiss = { payingLoan = null },
            onConfirm = { amountBrl, account, notes ->
                onRegisterLoanPayment(
                    loan,
                    amountBrl,
                    DateCalendarUtils.todayEpochDay(),
                    account.id,
                    account.name,
                    notes
                )
                payingLoan = null
            }
        )
    }

    deletingLoan?.let { loan ->
        OmniConfirmDeleteDialog(
            title = "Excluir Empréstimo",
            message = "Deseja remover '${loan.title}'?",
            onConfirm = {
                onDeleteLoan(loan.id)
                deletingLoan = null
            },
            onDismiss = { deletingLoan = null }
        )
    }

    if (showAddGoalDialog) {
        val existing = editingGoal
        SavingsGoalEditorDialog(
            initialGoal = existing,
            defaultYearMonth = selectedYearMonth,
            bankAccounts = calculatedAccounts,
            onDismiss = {
                showAddGoalDialog = false
                editingGoal = null
            },
            onSave = { title, target, current, pct, cat, ym, purposeOrInst, linkedAccId, linkedAccName, monthlyPaceBrl ->
                if (existing == null) {
                    onAddSavingsGoal(
                        title,
                        target,
                        current,
                        pct,
                        cat,
                        ym,
                        purposeOrInst,
                        linkedAccId,
                        linkedAccName,
                        monthlyPaceBrl
                    )
                } else {
                    onUpdateSavingsGoal(
                        existing,
                        title,
                        target,
                        current,
                        pct,
                        cat,
                        ym,
                        purposeOrInst,
                        linkedAccId,
                        linkedAccName,
                        monthlyPaceBrl
                    )
                }
                showAddGoalDialog = false
                editingGoal = null
            }
        )
    }

    contributingGoal?.let { goal ->
        ContributeGoalDialog(
            goal = goal,
            onDismiss = { contributingGoal = null },
            onConfirm = { amount, recordInMonth ->
                onContributeGoal(goal, amount, recordInMonth)
                contributingGoal = null
            }
        )
    }

    deletingGoal?.let { goal ->
        OmniConfirmDeleteDialog(
            title = "Excluir Meta",
            message = "Deseja excluir a meta '${goal.title}'?",
            onConfirm = {
                onDeleteGoal(goal.id)
                deletingGoal = null
            },
            onDismiss = { deletingGoal = null }
        )
    }
}

@Composable
private fun LoanRecordCard(
    loan: LoanRecord,
    hideValues: Boolean,
    onPayOrReceive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val isReceivable = loan.type == "A_RECEBER"
    val accent = if (isReceivable) IncomeEmerald else ExpenseCoral
    val progress = loan.progressFraction

    Surface(
        shape = RoundedCornerShape(16.dp),
        color = accent.copy(alpha = 0.08f),
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, accent.copy(alpha = 0.28f), RoundedCornerShape(16.dp))
            .testTag("loan_card_${loan.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = loan.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (loan.isSettled) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = IncomeEmerald.copy(alpha = 0.18f)
                            ) {
                                Text(
                                    text = "QUITADO ✓",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = IncomeEmerald,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    val counterpartyPart = loan.counterpartyName.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
                    val instPart = if (loan.installmentCount > 0) {
                        "Parcelas: ${loan.paidInstallments}/${loan.installmentCount} (${formatNonBreakingBrl(loan.estimatedInstallmentBrl, hideValues)}/mês)"
                    } else {
                        "Pagamento único / avulso"
                    }
                    Text(
                        text = "Vence dia ${loan.dueDayOfMonth}$counterpartyPart • $instPart",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (loan.privacyScope == PrivacyScope.PERSONAL) "🔒 Individual" else "👨‍👩‍👧‍👦 Familiar",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "Restante: ${formatNonBreakingBrl(loan.remainingAmountBrl, hideValues)}",
                        style = MaterialTheme.typography.bodyMedium,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (loan.isSettled) IncomeEmerald else accent
                    )
                    Text(
                        text = "Pago: ${formatNonBreakingBrl(loan.paidAmountBrl, hideValues)} / ${formatNonBreakingBrl(loan.effectiveTotalBrl, hideValues)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(7.dp)
                    .clip(RoundedCornerShape(50)),
                color = if (loan.isSettled) IncomeEmerald else accent,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${(progress * 100).roundToInt()}% concluído",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!loan.isSettled) {
                        FilledTonalButton(
                            onClick = onPayOrReceive,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("loan_action_btn_${loan.id}")
                        ) {
                            Text(
                                text = if (isReceivable) "Registrar Recebimento" else "Pagar Parcela / Amortizar",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar empréstimo", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Excluir empréstimo",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LoanEditorDialog(
    initialLoan: LoanRecord?,
    defaultType: String,
    bankAccounts: List<BankAccount>,
    onDismiss: () -> Unit,
    onSave: (LoanRecord) -> Unit
) {
    var type by remember(initialLoan, defaultType) { mutableStateOf(initialLoan?.type ?: defaultType) }
    var title by remember(initialLoan) { mutableStateOf(initialLoan?.title ?: "") }
    var counterparty by remember(initialLoan) { mutableStateOf(initialLoan?.counterpartyName ?: "") }
    var principalText by remember(initialLoan) {
        mutableStateOf(
            if (initialLoan != null && initialLoan.principalAmountBrl > 0.0) {
                String.format(Locale.US, "%.2f", initialLoan.principalAmountBrl).replace('.', ',')
            } else ""
        )
    }
    var totalFinalText by remember(initialLoan) {
        mutableStateOf(
            if (initialLoan != null && initialLoan.effectiveTotalBrl > 0.0) {
                String.format(Locale.US, "%.2f", initialLoan.effectiveTotalBrl).replace('.', ',')
            } else ""
        )
    }
    var installmentsText by remember(initialLoan) {
        mutableStateOf((initialLoan?.installmentCount ?: 12).toString())
    }
    var paidAmountText by remember(initialLoan) {
        mutableStateOf(
            if (initialLoan != null && initialLoan.paidAmountBrl > 0.0) {
                String.format(Locale.US, "%.2f", initialLoan.paidAmountBrl).replace('.', ',')
            } else "0,00"
        )
    }
    var dueDayText by remember(initialLoan) {
        mutableStateOf((initialLoan?.dueDayOfMonth ?: 10).toString())
    }
    var privacyScope by remember(initialLoan) {
        mutableStateOf(initialLoan?.privacyScope ?: PrivacyScope.FAMILY)
    }
    var reminderEnabled by remember(initialLoan) {
        mutableStateOf(initialLoan?.reminderEnabled ?: true)
    }
    var notes by remember(initialLoan) { mutableStateOf(initialLoan?.notes ?: "") }
    val firstAcc = bankAccounts.firstOrNull()
    var defaultAccountId by remember(initialLoan, bankAccounts) {
        mutableStateOf(initialLoan?.defaultAccountId?.ifBlank { firstAcc?.id.orEmpty() } ?: firstAcc?.id.orEmpty())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialLoan == null) "Novo Empréstimo / Financiamento" else "Editar Empréstimo",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = type == "A_PAGAR",
                        onClick = { type = "A_PAGAR" },
                        label = { Text("📉 A Pagar (Peguei)", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = type == "A_RECEBER",
                        onClick = { type = "A_RECEBER" },
                        label = { Text("📈 A Receber (Emprestei)", fontWeight = FontWeight.Bold) },
                        modifier = Modifier.weight(1f)
                    )
                }

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = {
                        Text(
                            if (type == "A_PAGAR") "Descrição (Ex: Financiamento Carro, Empréstimo)"
                            else "Descrição (Ex: Empréstimo para Irmão)"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = counterparty,
                    onValueChange = { counterparty = it },
                    label = {
                        Text(
                            if (type == "A_PAGAR") "Banco / Pessoa Credora (Ex: Itaú, familiar)"
                            else "Quem vai te pagar? (Nome da pessoa)"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SignedCurrencyAmountField(
                        value = principalText,
                        onValueChange = {
                            principalText = it
                            if (totalFinalText.isBlank()) totalFinalText = it
                        },
                        label = "Valor Principal (R$)",
                        allowNegative = false,
                        modifier = Modifier.weight(1f)
                    )
                    SignedCurrencyAmountField(
                        value = totalFinalText,
                        onValueChange = { totalFinalText = it },
                        label = "Total Final c/ Juros (R$)",
                        allowNegative = false,
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = installmentsText,
                        onValueChange = { installmentsText = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Nº Parcelas (0=Avulso)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = dueDayText,
                        onValueChange = { dueDayText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Dia Vencimento (1-31)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        modifier = Modifier.weight(1f)
                    )
                }

                SignedCurrencyAmountField(
                    value = paidAmountText,
                    onValueChange = { paidAmountText = it },
                    label = if (type == "A_PAGAR") "Valor Já Pago Anteriormente (R$)" else "Valor Já Recebido Anteriormente (R$)",
                    allowNegative = false,
                    modifier = Modifier.fillMaxWidth()
                )

                if (bankAccounts.isNotEmpty()) {
                    Text(
                        text = "Conta Bancária Padrão",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        bankAccounts.forEach { acc ->
                            FilterChip(
                                selected = defaultAccountId == acc.id,
                                onClick = { defaultAccountId = acc.id },
                                label = { Text("${acc.iconEmoji} ${acc.name}") }
                            )
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = privacyScope == PrivacyScope.FAMILY,
                        onClick = { privacyScope = PrivacyScope.FAMILY },
                        label = { Text("👨‍👩‍👧‍👦 Familiar") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = privacyScope == PrivacyScope.PERSONAL,
                        onClick = { privacyScope = PrivacyScope.PERSONAL },
                        label = { Text("🔒 Individual") },
                        modifier = Modifier.weight(1f)
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⏰ Alarme de lembrete no dia do vencimento",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold
                    )
                    Switch(checked = reminderEnabled, onCheckedChange = { reminderEnabled = it })
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observações (Opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val principal = (parseSignedBrlInput(principalText) ?: 0.0).coerceAtLeast(0.0)
            val totalFinal = (parseSignedBrlInput(totalFinalText) ?: principal).coerceAtLeast(principal)
            val canSave = title.isNotBlank() && totalFinal > 0.0
            Button(
                onClick = {
                    val paidBrl = (parseSignedBrlInput(paidAmountText) ?: 0.0).coerceIn(0.0, totalFinal)
                    val instCount = (installmentsText.toIntOrNull() ?: 1).coerceIn(0, 360)
                    val dueDay = (dueDayText.toIntOrNull() ?: 10).coerceIn(1, 31)
                    val selectedAcc = bankAccounts.firstOrNull { it.id == defaultAccountId }
                    onSave(
                        LoanRecord(
                            id = initialLoan?.id ?: "loan_${UUID.randomUUID().toString().take(8)}",
                            householdId = initialLoan?.householdId.orEmpty(),
                            title = title.trim(),
                            counterpartyName = counterparty.trim(),
                            type = type,
                            principalAmountBrl = if (principal > 0.0) principal else totalFinal,
                            totalFinalAmountBrl = totalFinal,
                            installmentCount = instCount,
                            paidInstallments = initialLoan?.paidInstallments ?: 0,
                            paidAmountBrl = paidBrl,
                            dueDayOfMonth = dueDay,
                            defaultAccountId = selectedAcc?.id.orEmpty(),
                            defaultAccountName = selectedAcc?.name.orEmpty(),
                            privacyScope = privacyScope,
                            reminderEnabled = reminderEnabled,
                            notes = notes.trim(),
                            lastPaidYearMonth = initialLoan?.lastPaidYearMonth.orEmpty(),
                            paymentHistory = initialLoan?.paymentHistory.orEmpty()
                        )
                    )
                },
                enabled = canSave
            ) {
                Text("Salvar Empréstimo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun RegisterLoanPaymentDialog(
    loan: LoanRecord,
    bankAccounts: List<BankAccount>,
    onDismiss: () -> Unit,
    onConfirm: (amountBrl: Double, account: BankAccount, notes: String) -> Unit
) {
    val isReceivable = loan.type == "A_RECEBER"
    val defaultAmount = loan.estimatedInstallmentBrl.coerceAtMost(loan.remainingAmountBrl)
    var amountText by remember(defaultAmount) {
        mutableStateOf(String.format(Locale.US, "%.2f", defaultAmount).replace('.', ','))
    }
    var notes by remember { mutableStateOf("") }
    val candidates = remember(bankAccounts) {
        bankAccounts.ifEmpty {
            listOf(BankAccount(id = "acc_nubank", name = "Conta Principal", institution = "Banco", iconEmoji = "🏦"))
        }
    }
    var selectedAccount by remember(candidates, loan.defaultAccountId) {
        mutableStateOf(
            candidates.firstOrNull { it.id == loan.defaultAccountId } ?: candidates.first()
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (isReceivable) "💰 Registrar Recebimento • ${loan.title}" else "🏦 Pagar Parcela / Amortizar • ${loan.title}",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Saldo restante: ${formatNonBreakingBrl(loan.remainingAmountBrl)}. Você pode registrar o valor da parcela sugerida, um pagamento parcial ou a quitação total.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = false,
                        onClick = {
                            amountText = String.format(Locale.US, "%.2f", defaultAmount).replace('.', ',')
                        },
                        label = { Text("Parcela (${formatNonBreakingBrl(defaultAmount)})") }
                    )
                    FilterChip(
                        selected = false,
                        onClick = {
                            amountText = String.format(Locale.US, "%.2f", loan.remainingAmountBrl).replace('.', ',')
                        },
                        label = { Text("Quitar Tudo") }
                    )
                }

                SignedCurrencyAmountField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = if (isReceivable) "Valor Recebido (R$)" else "Valor a Pagar / Amortizar (R$)",
                    allowNegative = false,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = if (isReceivable) "Creditar em qual conta / carteira?" else "Debitar de qual conta / carteira?",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    candidates.forEach { acc ->
                        FilterChip(
                            selected = selectedAccount.id == acc.id,
                            onClick = { selectedAccount = acc },
                            label = { Text("${acc.iconEmoji} ${acc.name} (${formatNonBreakingBrl(acc.currentBalanceBrl)})") }
                        )
                    }
                }

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Observação (Opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            val parsed = (parseSignedBrlInput(amountText) ?: 0.0).coerceAtLeast(0.0)
            Button(
                onClick = {
                    if (parsed > 0.0) {
                        onConfirm(parsed, selectedAccount, notes)
                    }
                },
                enabled = parsed > 0.0
            ) {
                Text(if (isReceivable) "Confirmar Recebimento" else "Confirmar Pagamento")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavingsGoalItemCard(
    goal: SavingsGoal,
    hideValues: Boolean,
    onContribute: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current
    val progress = goal.progressFraction
    val remaining = goal.remainingAmountBrl
    val estMonths = goal.estimatedMonthsToComplete()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_goal_card_${goal.id}"),
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    val linkedSubtitle = buildList {
                        add(goal.category)
                        if (goal.purposeOrInstitution.isNotBlank()) add("📦 ${goal.purposeOrInstitution}")
                        if (goal.linkedAccountName.isNotBlank()) add("🏦 ${goal.linkedAccountName}")
                        add("Meta: ${DateCalendarUtils.formatYearMonthDisplay(goal.targetYearMonth)}")
                    }.joinToString(" • ")
                    Text(
                        text = linkedSubtitle,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${formatNonBreakingBrl(goal.currentAmountBrl, hideValues)} / ${formatNonBreakingBrl(goal.targetAmountBrl, hideValues)}",
                        style = MaterialTheme.typography.labelLarge,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = if (remaining <= 0.0) "Meta concluída! 🎉" else "Falta: ${formatNonBreakingBrl(remaining, hideValues)}",
                        style = MaterialTheme.typography.labelSmall,
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.Bold,
                        color = if (remaining <= 0.0) IncomeEmerald else WantsAmber
                    )
                }
            }

            LinearProgressIndicator(
                progress = { progress },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(8.dp)
                    .clip(RoundedCornerShape(50)),
                color = IncomeEmerald,
                trackColor = MaterialTheme.colorScheme.surfaceVariant
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "${(progress * 100).roundToInt()}% atingido",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = IncomeEmerald
                    )
                    if (remaining > 0.0 && estMonths != null && estMonths > 0) {
                        Text(
                            text = "⏱️ Estimativa: ~$estMonths mês(es) no ritmo de ${formatNonBreakingBrl(goal.effectiveMonthlyPaceBrl(), hideValues)}/mês",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTonalButton(
                        onClick = onContribute,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                    ) {
                        Text("+ Aportar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    IconButton(onClick = onEdit, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Default.Edit, contentDescription = "Editar meta", modifier = Modifier.size(16.dp))
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(32.dp)) {
                        Icon(
                            Icons.Default.DeleteOutline,
                            contentDescription = "Excluir meta",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SavingsGoalEditorDialog(
    initialGoal: SavingsGoal?,
    defaultYearMonth: String,
    bankAccounts: List<BankAccount> = emptyList(),
    onDismiss: () -> Unit,
    onSave: (
        title: String,
        targetAmountBrl: Double,
        currentAmountBrl: Double,
        incomePercentage: Int,
        category: String,
        targetYearMonth: String,
        purposeOrInstitution: String,
        linkedAccountId: String,
        linkedAccountName: String,
        monthlyTargetContributionBrl: Double
    ) -> Unit
) {
    var title by remember(initialGoal) { mutableStateOf(initialGoal?.title ?: "") }
    var targetText by remember(initialGoal) {
        mutableStateOf(
            if (initialGoal != null) String.format(Locale.US, "%.2f", initialGoal.targetAmountBrl).replace('.', ',')
            else ""
        )
    }
    var currentText by remember(initialGoal) {
        mutableStateOf(
            if (initialGoal != null) String.format(Locale.US, "%.2f", initialGoal.currentAmountBrl).replace('.', ',')
            else "0,00"
        )
    }
    var category by remember(initialGoal) { mutableStateOf(initialGoal?.category ?: "Reserva") }
    var targetYm by remember(initialGoal) { mutableStateOf(initialGoal?.targetYearMonth ?: defaultYearMonth) }
    var purposeOrInstitution by remember(initialGoal) {
        mutableStateOf(initialGoal?.purposeOrInstitution ?: "")
    }
    var linkedAccountId by remember(initialGoal) {
        mutableStateOf(initialGoal?.linkedAccountId ?: "")
    }
    var monthlyContributionText by remember(initialGoal) {
        mutableStateOf(
            if (initialGoal != null && initialGoal.monthlyTargetContributionBrl > 0.0) {
                String.format(Locale.US, "%.2f", initialGoal.monthlyTargetContributionBrl).replace('.', ',')
            } else ""
        )
    }

    val targetVal = (parseSignedBrlInput(targetText) ?: 0.0).coerceAtLeast(0.0)
    val currentVal = (parseSignedBrlInput(currentText) ?: 0.0).coerceAtLeast(0.0)
    val monthlyPaceVal = (parseSignedBrlInput(monthlyContributionText) ?: 0.0).coerceAtLeast(0.0)
    val remainingPreview = (targetVal - currentVal).coerceAtLeast(0.0)
    val estMonthsPreview = if (remainingPreview > 0.0 && monthlyPaceVal > 0.0) {
        kotlin.math.ceil(remainingPreview / monthlyPaceVal).toInt().coerceAtLeast(1)
    } else null

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                text = if (initialGoal == null) "Nova Meta / Caixinha" else "Editar Meta / Caixinha",
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Nome da Meta (Ex: Reserva de Emergência, Viagem)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = purposeOrInstitution,
                    onValueChange = { purposeOrInstitution = it },
                    label = { Text("Caixinha / Aplicação / Finalidade (Ex: Caixinha Nubank, CDB 100% CDI)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (bankAccounts.isNotEmpty()) {
                    Text(
                        text = "Vincular a uma Conta / Banco (opcional):",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = linkedAccountId.isBlank(),
                            onClick = { linkedAccountId = "" },
                            label = { Text("Sem vínculo") }
                        )
                        bankAccounts.forEach { acc ->
                            FilterChip(
                                selected = linkedAccountId == acc.id,
                                onClick = { linkedAccountId = acc.id },
                                label = { Text("${acc.iconEmoji} ${acc.name}") }
                            )
                        }
                    }
                }
                SignedCurrencyAmountField(
                    value = targetText,
                    onValueChange = { targetText = it },
                    label = "Valor Alvo da Meta (R$)",
                    allowNegative = false,
                    modifier = Modifier.fillMaxWidth()
                )
                SignedCurrencyAmountField(
                    value = currentText,
                    onValueChange = { currentText = it },
                    label = "Valor Já Guardado (R$)",
                    allowNegative = false,
                    modifier = Modifier.fillMaxWidth()
                )
                SignedCurrencyAmountField(
                    value = monthlyContributionText,
                    onValueChange = { monthlyContributionText = it },
                    label = "Ritmo de Aporte Mensal Planejado (R$ / mês)",
                    allowNegative = false,
                    supportingText = if (estMonthsPreview != null) {
                        "Falta ${formatNonBreakingBrl(remainingPreview)} • Conclusão estimada em ~$estMonthsPreview mês(es)."
                    } else {
                        "Informe quanto pretende guardar por mês para calcular o tempo estimado."
                    },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = category,
                    onValueChange = { category = it },
                    label = { Text("Categoria (Ex: Reserva, Imóvel, Educação, Caixinha)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    if (title.isNotBlank() && targetVal > 0.0) {
                        val linkedAccName = bankAccounts.firstOrNull { it.id == linkedAccountId }?.name.orEmpty()
                        onSave(
                            title.trim(),
                            targetVal,
                            currentVal,
                            10,
                            category.trim().ifBlank { "Reserva" },
                            targetYm,
                            purposeOrInstitution.trim(),
                            linkedAccountId,
                            linkedAccName,
                            monthlyPaceVal
                        )
                    }
                },
                enabled = title.isNotBlank() && targetVal > 0.0
            ) {
                Text("Salvar Meta")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ContributeGoalDialog(
    goal: SavingsGoal,
    onDismiss: () -> Unit,
    onConfirm: (Double, Boolean) -> Unit
) {
    var amountText by remember { mutableStateOf("") }
    var recordInMonth by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aportar em ${goal.title}", fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SignedCurrencyAmountField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = "Valor do Aporte (R$)",
                    allowNegative = false,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Registrar também no Extrato do mês (bloco 20% Metas)?",
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(checked = recordInMonth, onCheckedChange = { recordInMonth = it })
                }
            }
        },
        confirmButton = {
            val parsed = (parseSignedBrlInput(amountText) ?: 0.0).coerceAtLeast(0.0)
            Button(
                onClick = { if (parsed > 0.0) onConfirm(parsed, recordInMonth) },
                enabled = parsed > 0.0
            ) {
                Text("Confirmar Aporte")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
