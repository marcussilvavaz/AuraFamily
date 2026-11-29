package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddAlert
import androidx.compose.material.icons.filled.AlarmOn
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppCustomizationConfig
import com.example.data.BankAccountCatalog
import com.example.data.CurrencyRatesState
import com.example.data.CustomizationCatalog
import com.example.data.DateCalendarUtils
import com.example.data.FamilyMuralItem
import com.example.data.FinanceTransaction
import com.example.data.Household
import com.example.data.HubWidgetIds
import com.example.data.LoanRecord
import com.example.data.MuralImportanceLevel
import com.example.data.SavingsGoal
import com.example.data.SubscriptionBill
import com.example.data.TaskItem
import com.example.data.UserProfile
import com.example.data.formatCurrencyBrl
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOrganicCardRadius
import com.example.ui.theme.SavingsGold

private data class MemberColorFilterOption(
    val label: String,
    val colorHex: Long,
    val avatarBase64: String = ""
)

private val RECURRING_HOUSEHOLD_SHOPPING_ITEMS = listOf(
    "Leite" to "Mercado",
    "Pão" to "Mercado",
    "Ovos" to "Mercado",
    "Café" to "Mercado",
    "Arroz" to "Mercado",
    "Frutas" to "Mercado",
    "Detergente" to "Casa",
    "Papel Higiênico" to "Casa"
)

private fun hubOrganicEnterTransition(): EnterTransition =
    expandVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        expandFrom = Alignment.Top
    ) + fadeIn(
        animationSpec = tween(durationMillis = 240, easing = FastOutSlowInEasing)
    )

private fun hubOrganicExitTransition(): ExitTransition =
    shrinkVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        shrinkTowards = Alignment.Top
    ) + fadeOut(
        animationSpec = tween(durationMillis = 180, easing = FastOutLinearInEasing)
    )

@Composable
private fun OrganicExpandChevronBadge(
    expanded: Boolean,
    accentColor: Color,
    testTag: String? = null
) {
    val rotation by animateFloatAsState(
        targetValue = if (expanded) 180f else 0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "hubChevronRotation"
    )
    Surface(
        shape = CircleShape,
        color = accentColor.copy(alpha = if (expanded) 0.22f else 0.12f),
        modifier = Modifier
            .size(32.dp)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.ExpandMore,
                contentDescription = if (expanded) "Recolher menu" else "Expandir menu",
                tint = accentColor,
                modifier = Modifier
                    .size(20.dp)
                    .graphicsLayer { rotationZ = rotation }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilyHubScreen(
    selectedYearMonth: String,
    userProfile: UserProfile?,
    household: Household,
    tasks: List<TaskItem>,
    transactions: List<FinanceTransaction>,
    subscriptions: List<SubscriptionBill>,
    savingsGoals: List<SavingsGoal>,
    loans: List<LoanRecord> = emptyList(),
    currencyRates: CurrencyRatesState,
    customizationConfig: AppCustomizationConfig,
    healthState: com.example.data.HealthModuleState = com.example.data.HealthModuleState(),
    healthRepo: com.example.data.HealthRepository? = null,
    diaryState: com.example.data.PrivateDiaryState? = null,
    userEmail: String? = null,
    hubSearchVisible: Boolean = false,
    onDismissHubSearch: () -> Unit = {},
    onRequestGoogleLogin: () -> Unit = {},
    onShiftMonth: (Int) -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onPostSubscriptionNow: (SubscriptionBill) -> Unit,
    onIncrementHealthTracker: (dateIso: String, trackerId: String, step: Int) -> Unit = { _, _, _ -> },
    onNextShiftQuote: () -> Unit = {},
    onOpenNewTaskDialog: () -> Unit,
    onOpenNewTransactionDialog: () -> Unit,
    onOpenAgendaScreen: () -> Unit,
    onOpenHealthScreen: () -> Unit = {},
    onOpenDiaryScreen: () -> Unit = {},
    onOpenFamilyMuralScreen: () -> Unit = onOpenDiaryScreen,
    onOpenShoppingListScreen: () -> Unit = onOpenFamilyMuralScreen,
    onOpenFinanceScreen: (subSection: Int) -> Unit,
    onOpenProfileSettings: () -> Unit,
    onToggleFinancePrivacy: () -> Unit = {},
    onToggleMuralItem: (String) -> Unit = {},
    onAddQuickMuralItem: (title: String, category: String, quantity: String) -> Unit = { _, _, _ -> },
    onAddQuickMuralNote: (title: String, importanceLevel: String) -> Unit = { _, _ -> },
    customizationRepo: com.example.data.CustomizationRepository? = null,
    onSyncPregnancyConfigToCloud: (dppDate: String, comparisonMode: String) -> Unit = { _, _ -> },
    onSyncBabyIdentityToCloud: (babyName: String, babyGender: String) -> Unit = { _, _ -> }
) {
    val context = LocalContext.current
    val triggerFeedback = rememberOmniFeedback()
    val cardRadius = LocalOrganicCardRadius.current
    val hideFinanceValues = com.example.ui.theme.LocalFinancePrivacyHideValues.current
    val organicButtonShape = com.example.ui.theme.omniOrganicButtonShape()
    var showEditPregnancyDppDialog by remember { mutableStateOf(false) }

    // Helper for persisted expandable state per card on device
    fun isCardExpanded(cardKey: String): Boolean {
        return customizationConfig.isHubCardExpanded(cardKey, defaultExpanded = false)
    }

    fun toggleCardExpanded(cardKey: String) {
        val current = isCardExpanded(cardKey)
        customizationRepo?.setHubCardExpanded(cardKey, !current)
    }

    val busyDayFocusMode = customizationConfig.hubBusyDayFocusMode

    var selectedMemberColorFilter by remember { mutableStateOf<Long?>(null) }
    var globalSearchQuery by remember { mutableStateOf("") }

    val profileName = remember(customizationConfig.profileName, userProfile?.displayName, userEmail) {
        val rawCustom = customizationConfig.profileName.trim()
        val rawProfile = userProfile?.displayName?.trim().orEmpty()
        val emailPrefix = userEmail?.substringBefore("@")?.trim().orEmpty()
        when {
            rawCustom.isNotBlank() && !rawCustom.equals("Você", ignoreCase = true) && !rawCustom.equals("VO", ignoreCase = true) -> rawCustom
            rawProfile.isNotBlank() && !rawProfile.equals("Você", ignoreCase = true) && !rawProfile.equals("VO", ignoreCase = true) -> rawProfile
            emailPrefix.isNotBlank() -> emailPrefix.replaceFirstChar { it.uppercase() }
            else -> "Membro"
        }
    }
    val profileColorHex = customizationConfig.profileColorHex
    val hubAccentColor = remember(customizationConfig.hubColorHex) {
        Color(customizationConfig.hubColorHex.toInt())
    }

    // Enabled widgets in the user's chosen order
    val activeWidgetIds = remember(customizationConfig.hubWidgetOrder, customizationConfig.enabledHubWidgets) {
        customizationConfig.hubWidgetOrder.filter { it in customizationConfig.enabledHubWidgets }
    }

    // Finance metrics for the selected month (Renda Base is strictly only for 60/20/20 reference)
    val monthTransactions = remember(transactions, selectedYearMonth) {
        transactions.filter { it.yearMonth == selectedYearMonth }
    }
    val totalExpensesBrl = remember(monthTransactions) {
        monthTransactions.filter { it.type == "EXPENSE" }.sumOf { it.amountBrl }
    }
    val computedBankAccounts = remember(household.bankAccounts, transactions) {
        BankAccountCatalog.calculateCurrentBalances(household.bankAccounts, transactions)
    }
    val totalAccountsBalanceBrl = remember(computedBankAccounts) {
        computedBankAccounts.sumOf { it.currentBalanceBrl }
    }
    val openCreditCurrentMonthBrl = remember(monthTransactions) {
        monthTransactions.filter { it.type == "EXPENSE" && it.isCreditCard && !it.isPaid }.sumOf { it.amountBrl }
    }
    val pendingSubscriptionsMonthBrl = remember(subscriptions, selectedYearMonth) {
        subscriptions.filter { it.active && it.lastPostedYearMonth != selectedYearMonth }.sumOf { it.amountBrl }
    }
    val pendingLoansPayableMonthBrl = remember(loans, selectedYearMonth) {
        loans.filter { it.role == "PAYABLE" && !it.isSettled }.sumOf { it.dueAmountForYearMonth(selectedYearMonth) }
    }
    val realFreeMonthlyBalanceBrl = remember(
        totalAccountsBalanceBrl,
        openCreditCurrentMonthBrl,
        pendingSubscriptionsMonthBrl,
        pendingLoansPayableMonthBrl
    ) {
        totalAccountsBalanceBrl - openCreditCurrentMonthBrl - pendingSubscriptionsMonthBrl - pendingLoansPayableMonthBrl
    }

    val needsSpentBrl = remember(monthTransactions) {
        monthTransactions.filter { it.type == "EXPENSE" && it.budgetBucket == "NEEDS" }.sumOf { it.amountBrl }
    }
    val wantsSpentBrl = remember(monthTransactions) {
        monthTransactions.filter { it.type == "EXPENSE" && it.budgetBucket == "WANTS" }.sumOf { it.amountBrl }
    }
    val savingsSpentBrl = remember(monthTransactions) {
        monthTransactions.filter { it.type == "EXPENSE" && it.budgetBucket == "SAVINGS" }.sumOf { it.amountBrl }
    }

    // Agenda metrics
    val todayEpoch = remember { DateCalendarUtils.todayEpochDay() }
    val filteredTasksByColor = remember(tasks, selectedMemberColorFilter) {
        if (selectedMemberColorFilter == null) {
            tasks
        } else {
            tasks.filter { it.assignedMemberColorHex == selectedMemberColorFilter }
        }
    }
    val todayAndMonthTasks = remember(filteredTasksByColor, selectedYearMonth, todayEpoch) {
        filteredTasksByColor
            .filter { task ->
                (!task.isInbox && task.occursOnEpochDay(todayEpoch)) ||
                    task.yearMonth == selectedYearMonth
            }
            .map { task ->
                if (!task.isInbox && task.occursOnEpochDay(todayEpoch)) {
                    task.withCompletedForDate(todayEpoch)
                } else {
                    task
                }
            }
    }
    val monthTasks = todayAndMonthTasks
    val pendingTasks = remember(todayAndMonthTasks, todayEpoch) {
        todayAndMonthTasks
            .filter { !it.completed }
            .sortedWith(
                compareByDescending<TaskItem> { !it.isInbox && it.occursOnEpochDay(todayEpoch) }
                    .thenBy { it.dateEpochDay }
                    .thenBy { it.alarmHour }
                    .thenBy { it.alarmMinute }
            )
    }
    val todayPendingTasksAllMembers = remember(tasks, todayEpoch) {
        tasks
            .filter { !it.isInbox && it.occursOnEpochDay(todayEpoch) }
            .map { it.withCompletedForDate(todayEpoch) }
            .filter { !it.completed }
            .sortedWith(compareBy<TaskItem> { it.alarmHour }.thenBy { it.alarmMinute })
    }
    val nextAppointmentWithLocationOrAlarm = remember(todayPendingTasksAllMembers, pendingTasks) {
        todayPendingTasksAllMembers.firstOrNull { it.location.isNotBlank() || it.alarmEnabled }
            ?: pendingTasks.firstOrNull { it.location.isNotBlank() }
    }

    val completedTasksCount = remember(monthTasks) {
        monthTasks.count { it.completed }
    }
    val totalMonthTasksCount = monthTasks.size.coerceAtLeast(1)
    val tasksCompletionRatio = (completedTasksCount.toFloat() / totalMonthTasksCount.toFloat()).coerceIn(0f, 1f)

    // Bills & Subscriptions metrics
    val activeSubscriptions = remember(subscriptions) {
        subscriptions.filter { it.active }.sortedBy { it.dueDayOfMonth }
    }
    val pendingSubscriptions = remember(activeSubscriptions, selectedYearMonth) {
        activeSubscriptions.filter { it.lastPostedYearMonth != selectedYearMonth }
    }
    val paidSubscriptionsCount = (activeSubscriptions.size - pendingSubscriptions.size).coerceAtLeast(0)
    val billsPaidRatio = if (activeSubscriptions.isEmpty()) {
        1f
    } else {
        (paidSubscriptionsCount.toFloat() / activeSubscriptions.size.toFloat()).coerceIn(0f, 1f)
    }

    // Official family members
    val officialMembers = remember(household.members, profileName, profileColorHex) {
        household.membersWithAssignedColors(
            fallbackProfileName = profileName,
            fallbackProfileColorHex = profileColorHex
        )
    }

    val memberColorOptions = remember(officialMembers, profileName, profileColorHex, customizationConfig.profileAvatarBase64, userProfile?.avatarBase64) {
        val seenNames = mutableSetOf<String>()
        val seenColors = mutableSetOf<Long>()
        val result = mutableListOf<MemberColorFilterOption>()
        val myAvatar = customizationConfig.profileAvatarBase64.ifBlank { userProfile?.avatarBase64.orEmpty() }

        officialMembers.forEach { member ->
            val cleanName = member.displayName.trim()
            val normName = cleanName.lowercase()
            if (cleanName.isNotBlank() &&
                normName != "você" &&
                normName != "voce" &&
                normName != "vo" &&
                normName != "família" &&
                normName != "familia" &&
                member.colorHex != 0L &&
                seenNames.add(normName) &&
                seenColors.add(member.colorHex)
            ) {
                val resolvedAvatar = member.avatarBase64.ifBlank {
                    if (normName == profileName.trim().lowercase()) myAvatar else ""
                }
                result.add(
                    MemberColorFilterOption(
                        label = cleanName,
                        colorHex = member.colorHex,
                        avatarBase64 = resolvedAvatar
                    )
                )
            }
        }
        if (result.isEmpty() && profileName.isNotBlank() && !profileName.equals("Família", ignoreCase = true)) {
            result.add(
                MemberColorFilterOption(
                    label = profileName,
                    colorHex = profileColorHex,
                    avatarBase64 = myAvatar
                )
            )
        }
        result
    }

    val muralItems = remember(household.muralItems) {
        household.muralItems.ifEmpty {
            com.example.data.OmniBackupAndMigrationManager.loadFamilyMuralItems(context)
        }
    }

    val shoppingItems = remember(muralItems) {
        muralItems.filter { !it.isNote && !it.category.equals("Recados", ignoreCase = true) }
    }
    val muralNotes = remember(muralItems) {
        muralItems
            .filter { it.isNote || it.category.equals("Recados", ignoreCase = true) }
            .sortedWith(
                compareBy<FamilyMuralItem> { it.done }
                    .thenByDescending { it.pinned }
                    .thenByDescending { MuralImportanceLevel.weight(it.importanceLevel) }
                    .thenByDescending { it.updatedAtEpochMs }
            )
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("family_hub_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. Compact Top Filter Strip: Month Selector + Member Filter Pills + "Dia Corrido / Foco" Toggle
        item(key = "hub_slim_top_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Month Selector Pill
                    Surface(
                        shape = organicButtonShape,
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                        ) {
                            IconButton(
                                onClick = { onShiftMonth(-1) },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("prev_month_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Mês anterior"
                                )
                            }
                            Text(
                                text = DateCalendarUtils.formatYearMonthDisplay(selectedYearMonth),
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 4.dp)
                            )
                            IconButton(
                                onClick = { onShiftMonth(1) },
                                modifier = Modifier
                                    .size(28.dp)
                                    .testTag("next_month_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Próximo mês"
                                )
                            }
                        }
                    }

                    // Discrete "Dia Corrido / Foco" Toggle Pill
                    Surface(
                        shape = organicButtonShape,
                        color = if (busyDayFocusMode) {
                            ExpenseCoral.copy(alpha = 0.18f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                        },
                        border = BorderStroke(
                            width = if (busyDayFocusMode) 1.5.dp else 1.dp,
                            color = if (busyDayFocusMode) ExpenseCoral else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(organicButtonShape)
                            .clickable {
                                customizationRepo?.toggleHubBusyDayFocusMode()
                                triggerFeedback(
                                    if (!busyDayFocusMode) "Modo Dia Corrido ativado: foco no que é urgente hoje."
                                    else "Modo Dia Corrido desativado."
                                )
                            }
                            .testTag("hub_busy_day_focus_toggle")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.Bolt,
                                contentDescription = null,
                                tint = if (busyDayFocusMode) ExpenseCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = if (busyDayFocusMode) "Dia Corrido Ativo" else "Dia Corrido",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = if (busyDayFocusMode) ExpenseCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    // "Família" Filter Pill
                    Surface(
                        shape = organicButtonShape,
                        color = if (selectedMemberColorFilter == null) hubAccentColor.copy(alpha = 0.2f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        border = BorderStroke(
                            width = if (selectedMemberColorFilter == null) 1.5.dp else 1.dp,
                            color = if (selectedMemberColorFilter == null) hubAccentColor else MaterialTheme.colorScheme.outlineVariant
                        ),
                        modifier = Modifier
                            .clip(organicButtonShape)
                            .clickable { selectedMemberColorFilter = null }
                            .testTag("hub_member_avatar_filter_all")
                    ) {
                        Text(
                            text = "Família",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (selectedMemberColorFilter == null) hubAccentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }

                    // Member Filter Pills (Marcus, Nathalia, etc.)
                    memberColorOptions.forEach { option ->
                        val isSelected = selectedMemberColorFilter == option.colorHex
                        val memberCol = Color(option.colorHex.toInt())
                        Surface(
                            shape = organicButtonShape,
                            color = if (isSelected) memberCol.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            border = BorderStroke(
                                width = if (isSelected) 2.dp else 1.dp,
                                color = memberCol
                            ),
                            modifier = Modifier
                                .clip(organicButtonShape)
                                .clickable {
                                    selectedMemberColorFilter = if (isSelected) null else option.colorHex
                                }
                                .testTag("hub_member_avatar_filter_${option.label}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                ProfileAvatarBadge(
                                    profileName = option.label,
                                    profileColorHex = option.colorHex,
                                    profilePhotoPath = "",
                                    profilePhotoVersion = 0L,
                                    profileAvatarBase64 = option.avatarBase64,
                                    size = 20.dp
                                )
                                Text(
                                    text = option.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }

                // Collapsible Search Bar toggled from the top header Search icon
                AnimatedVisibility(
                    visible = hubSearchVisible || globalSearchQuery.isNotBlank(),
                    enter = hubOrganicEnterTransition(),
                    exit = hubOrganicExitTransition()
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = globalSearchQuery,
                            onValueChange = { globalSearchQuery = it },
                            placeholder = {
                                Text(
                                    "Buscar tarefas, gastos, compras, recados...",
                                    style = MaterialTheme.typography.bodySmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            leadingIcon = {
                                Icon(
                                    imageVector = Icons.Default.Search,
                                    contentDescription = "Busca Global",
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            trailingIcon = {
                                IconButton(
                                    onClick = {
                                        globalSearchQuery = ""
                                        onDismissHubSearch()
                                    }
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Fechar busca",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            },
                            singleLine = true,
                            shape = organicButtonShape,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hub_global_search_input")
                        )

                        if (globalSearchQuery.isNotBlank()) {
                            val q = globalSearchQuery.trim().lowercase()
                            val matchedTasks = tasks.filter {
                                it.title.lowercase().contains(q) || it.category.lowercase().contains(q) || it.location.lowercase().contains(q)
                            }.take(3)
                            val matchedTx = transactions.filter {
                                it.title.lowercase().contains(q) || it.category.lowercase().contains(q) || it.accountName.lowercase().contains(q)
                            }.take(3)
                            val matchedMural = muralItems.filter {
                                it.title.lowercase().contains(q) || it.category.lowercase().contains(q) || it.notes.lowercase().contains(q)
                            }.take(3)
                            val matchedGlucose = healthState.glucoseRecords.filter {
                                it.valueMgDl.toString().contains(q) || it.slot.lowercase().contains(q) || it.notes.lowercase().contains(q)
                            }.take(2)

                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("hub_global_search_results")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    val totalResults = matchedTasks.size + matchedTx.size + matchedMural.size + matchedGlucose.size
                                    Text(
                                        text = "🔍 Resultados da Busca ($totalResults)",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = hubAccentColor
                                    )
                                    if (totalResults == 0) {
                                        Text(
                                            text = "Nenhum item encontrado para \"$globalSearchQuery\".",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    matchedTasks.forEach { t ->
                                        Text(
                                            text = "📅 Tarefa: ${t.title} (${DateCalendarUtils.formatEpochDayPt(t.dateEpochDay)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable { onOpenAgendaScreen() }
                                        )
                                    }
                                    matchedTx.forEach { tx ->
                                        Text(
                                            text = "💳 Finanças: ${tx.title} • ${formatCurrencyBrl(tx.amountBrl, hideFinanceValues)} (${tx.category})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable { onOpenFinanceScreen(0) }
                                        )
                                    }
                                    matchedMural.forEach { m ->
                                        Text(
                                            text = if (m.isNote) "📌 Recado: ${m.title}" else "🛒 Compras (${m.category}): ${m.title}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable {
                                                if (m.isNote) onOpenFamilyMuralScreen() else onOpenShoppingListScreen()
                                            }
                                        )
                                    }
                                    matchedGlucose.forEach { g ->
                                        Text(
                                            text = "🩸 Glicemia: ${g.valueMgDl} mg/dL (${g.slot} • ${g.dateIso})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable { onOpenHealthScreen() }
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Next Appointment / Today Focus Banner with 1-tap Google Maps shortcut when location or urgent task exists
        if (nextAppointmentWithLocationOrAlarm != null || busyDayFocusMode) {
            item(key = "hub_next_appointment_focus_strip") {
                val appt = nextAppointmentWithLocationOrAlarm
                val urgentNotes = muralNotes.filter { !it.done && it.importanceLevel == MuralImportanceLevel.MUITO_IMPORTANTE }
                Surface(
                    shape = RoundedCornerShape(cardRadius),
                    color = if (busyDayFocusMode) ExpenseCoral.copy(alpha = 0.11f) else hubAccentColor.copy(alpha = 0.10f),
                    border = BorderStroke(
                        1.dp,
                        if (busyDayFocusMode) ExpenseCoral.copy(alpha = 0.35f) else hubAccentColor.copy(alpha = 0.28f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hub_next_appointment_card")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (appt != null) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "📍 Próximo Compromisso • ${DateCalendarUtils.formatTime(appt.alarmHour.toInt(), appt.alarmMinute.toInt())}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = if (busyDayFocusMode) ExpenseCoral else hubAccentColor
                                    )
                                    Text(
                                        text = "${appt.iconEmoji.ifBlank { "📅" }} ${appt.title}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    if (appt.location.isNotBlank()) {
                                        Text(
                                            text = appt.location,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                                val mapQuery = appt.location.ifBlank { appt.title }
                                FilledTonalButton(
                                    onClick = {
                                        runCatching {
                                            val mapUri = Uri.parse("geo:0,0?q=${Uri.encode(mapQuery)}")
                                            val mapIntent = Intent(Intent.ACTION_VIEW, mapUri).apply {
                                                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                            }
                                            context.startActivity(mapIntent)
                                        }.onFailure {
                                            val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(mapQuery)}")
                                            context.startActivity(Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("hub_open_google_maps_btn")
                                ) {
                                    Icon(imageVector = Icons.Default.Map, contentDescription = null, modifier = Modifier.size(14.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Mapa", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                }
                            }
                        }

                        if (busyDayFocusMode) {
                            Text(
                                text = "⚡ Foco de Hoje: ${todayPendingTasksAllMembers.size} tarefa(s) pendente(s)" +
                                    if (urgentNotes.isNotEmpty()) " • ${urgentNotes.size} recado(s) muito importante(s)" else "",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = ExpenseCoral
                            )
                        }
                    }
                }
            }
        }

        // 2. Mensagem Diária (somente no Hub, recolhível)
        if (customizationConfig.threeShiftQuotesEnabled && diaryState != null && !busyDayFocusMode) {
            item(key = "hub_daily_quote_card") {
                ShiftMotivationalQuoteCard(
                    diaryState = diaryState,
                    onNextQuote = onNextShiftQuote,
                    onOpenDiary = onOpenDiaryScreen,
                    collapsible = true,
                    initiallyExpanded = isCardExpanded("DAILY_QUOTE"),
                    accentOverrideHex = customizationConfig.diaryColorHex
                )
            }
        }

        // 3. Card de Gestação (DPP) Expansível no mesmo padrão dos demais cards
        val effectiveDppDate = household.pregnancyDppDate.ifBlank { customizationConfig.pregnancyDppDate }
        val effectiveComparisonMode = household.pregnancyComparisonMode.ifBlank {
            customizationConfig.pregnancyComparisonMode.ifBlank { "Todos" }
        }
        val effectiveBabyName = customizationConfig.babyName.ifBlank { household.babyName }
        val effectiveBabyGender = customizationConfig.babyGender.ifBlank { household.babyGender.ifBlank { "SURPRESA" } }
        if (customizationConfig.pregnancyEnabled) {
            item(key = "hub_bento_pregnancy_dpp") {
                OmniPregnancyHeroCard(
                    dppDateRaw = effectiveDppDate,
                    comparisonMode = effectiveComparisonMode,
                    accentColor = Color(0xFFD84B72),
                    babyName = effectiveBabyName,
                    babyGender = effectiveBabyGender,
                    expandableInHub = true,
                    initiallyExpanded = isCardExpanded("PREGNANCY_HERO"),
                    onSelectComparisonMode = { newMode ->
                        customizationRepo?.updatePregnancyComparisonMode(newMode)
                        onSyncPregnancyConfigToCloud(effectiveDppDate, newMode)
                    },
                    onOpenEditDpp = { showEditPregnancyDppDialog = true }
                )
            }
        }

        // 4. Tarefas & Alarmes + Pendências de Hoje do Casal
        if (HubWidgetIds.TASKS_TODAY in activeWidgetIds) {
            item(key = "hub_bento_tasks") {
                val isExpanded = isCardExpanded(HubWidgetIds.TASKS_TODAY)
                SmartwatchTasksWidget(
                    pendingTasks = pendingTasks,
                    todayPendingTasksAllMembers = todayPendingTasksAllMembers,
                    memberOptions = memberColorOptions,
                    completedCount = completedTasksCount,
                    totalCount = monthTasks.size,
                    progressRatio = tasksCompletionRatio,
                    moduleColorHex = customizationConfig.agendaColorHex,
                    expanded = isExpanded,
                    onToggleExpand = { toggleCardExpanded(HubWidgetIds.TASKS_TODAY) },
                    onToggleTask = onToggleTask,
                    onOpenNewTaskDialog = onOpenNewTaskDialog,
                    onOpenAgendaScreen = onOpenAgendaScreen
                )
            }
        }

        // 5. Card "Lista de Compras" Recolhível (separado do Mural de Notas)
        if (HubWidgetIds.SHOPPING_LIST in activeWidgetIds) {
            item(key = "hub_bento_shopping_list") {
                val isExpanded = isCardExpanded(HubWidgetIds.SHOPPING_LIST)
                HubCollapsibleShoppingListCard(
                    shoppingItems = shoppingItems,
                    accentColor = Color(customizationConfig.diaryColorHex.toInt()),
                    expanded = isExpanded,
                    onToggleExpand = { toggleCardExpanded(HubWidgetIds.SHOPPING_LIST) },
                    onToggleItem = onToggleMuralItem,
                    onAddShoppingItem = { title, category, quantity ->
                        onAddQuickMuralItem(title, category, quantity)
                        triggerFeedback("'$title' adicionado em $category!")
                    },
                    onOpenFullShoppingList = onOpenShoppingListScreen
                )
            }
        }

        // 6. Card "Mural / Notas da Família" Recolhível (separado da Lista de Compras)
        if (HubWidgetIds.MURAL_NOTES in activeWidgetIds) {
            item(key = "hub_bento_mural_notes") {
                val isExpanded = isCardExpanded(HubWidgetIds.MURAL_NOTES)
                HubCollapsibleMuralNotesCard(
                    notes = muralNotes,
                    accentColor = Color(customizationConfig.diaryColorHex.toInt()),
                    expanded = isExpanded,
                    onToggleExpand = { toggleCardExpanded(HubWidgetIds.MURAL_NOTES) },
                    onToggleNoteDone = onToggleMuralItem,
                    onAddQuickNote = { title, importance ->
                        onAddQuickMuralNote(title, importance)
                        triggerFeedback("Nota adicionada ao Mural!")
                    },
                    onOpenFullMuralNotes = onOpenFamilyMuralScreen
                )
            }
        }

        // 7. Card "Água" Recolhível (separado de Saúde/Glicemia)
        if (HubWidgetIds.WATER_TRACKER in activeWidgetIds) {
            item(key = "hub_bento_water_tracker") {
                val isExpanded = isCardExpanded(HubWidgetIds.WATER_TRACKER)
                HubCollapsibleWaterCard(
                    healthState = healthState,
                    expanded = isExpanded,
                    onToggleExpand = { toggleCardExpanded(HubWidgetIds.WATER_TRACKER) },
                    onIncrementWater = { dateIso, trackerId, step ->
                        onIncrementHealthTracker(dateIso, trackerId, step)
                        triggerFeedback("💧 +$step copo(s) de água registrado(s)!")
                    }
                )
            }
        }

        // 8. Card "Saúde, Glicemia & Insulina" Recolhível (Resumo enxuto quando expandido)
        if (HubWidgetIds.HEALTH_SUMMARY in activeWidgetIds) {
            item(key = "hub_bento_health") {
                val isExpanded = isCardExpanded(HubWidgetIds.HEALTH_SUMMARY)
                SmartwatchHealthWidget(
                    healthState = healthState,
                    healthRepo = healthRepo,
                    customizationConfig = customizationConfig,
                    familyMembers = officialMembers,
                    currentUserProfile = userProfile,
                    moduleColorHex = customizationConfig.healthColorHex,
                    expanded = isExpanded,
                    onToggleExpand = { toggleCardExpanded(HubWidgetIds.HEALTH_SUMMARY) },
                    onOpenHealthScreen = onOpenHealthScreen
                )
            }
        }

        // 9. 2-Column Bento Grid: "Saldo & Metas" + "Contas Fixas" (sem câmbio USD/EUR/GBP)
        item(key = "hub_bento_finance_2col") {
            val balanceExpanded = isCardExpanded(HubWidgetIds.BALANCE_RING)
            val billsExpanded = isCardExpanded(HubWidgetIds.BILLS_CURRENCY)

            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                if (!balanceExpanded && !billsExpanded) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val financeColor = Color(customizationConfig.financeColorHex.toInt())
                        // Bento Left Tile: Saldo & Metas
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, financeColor.copy(alpha = 0.25f), RoundedCornerShape(cardRadius))
                                .clickable { toggleCardExpanded(HubWidgetIds.BALANCE_RING) }
                                .testTag("smartwatch_widget_balance"),
                            shape = RoundedCornerShape(cardRadius),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = com.example.ui.theme.omniOrganicCardElevationDp(defaultDp = 2.dp)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Saldo & Metas",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    IconButton(
                                        onClick = onToggleFinancePrivacy,
                                        modifier = Modifier
                                            .size(28.dp)
                                            .testTag("hub_toggle_finance_privacy_btn")
                                    ) {
                                        Icon(
                                            imageVector = if (hideFinanceValues) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                            contentDescription = "Ocultar ou mostrar saldo",
                                            tint = financeColor,
                                            modifier = Modifier.size(17.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = formatCurrencyBrl(totalAccountsBalanceBrl, hideFinanceValues),
                                    style = MaterialTheme.typography.titleMedium,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = if (totalAccountsBalanceBrl >= 0) IncomeEmerald else ExpenseCoral,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Livre: ${formatCurrencyBrl(realFreeMonthlyBalanceBrl, hideFinanceValues)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    fontWeight = FontWeight.Bold,
                                    color = if (realFreeMonthlyBalanceBrl >= 0) IncomeEmerald else ExpenseCoral,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "Gastos: ${formatCurrencyBrl(totalExpensesBrl, hideFinanceValues)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        // Bento Right Tile: Contas Fixas (sem câmbio USD/EUR/GBP)
                        val nextBill = pendingSubscriptions.firstOrNull()
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .border(1.dp, financeColor.copy(alpha = 0.25f), RoundedCornerShape(cardRadius))
                                .clickable { toggleCardExpanded(HubWidgetIds.BILLS_CURRENCY) }
                                .testTag("smartwatch_widget_bills_currency"),
                            shape = RoundedCornerShape(cardRadius),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            elevation = CardDefaults.cardElevation(
                                defaultElevation = com.example.ui.theme.omniOrganicCardElevationDp(defaultDp = 2.dp)
                            )
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = "Contas Fixas",
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Icon(
                                        imageVector = Icons.Default.ReceiptLong,
                                        contentDescription = null,
                                        tint = financeColor,
                                        modifier = Modifier.size(17.dp)
                                    )
                                }
                                Text(
                                    text = if (nextBill != null) {
                                        "Dia ${nextBill.dueDayOfMonth} • ${nextBill.title}"
                                    } else {
                                        "Em dia (${activeSubscriptions.size})"
                                    },
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = financeColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (nextBill != null) {
                                        formatCurrencyBrl(nextBill.amountBrl, hideFinanceValues)
                                    } else {
                                        "${paidSubscriptionsCount}/${activeSubscriptions.size} lançadas"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontFamily = JetBrainsMonoFontFamily,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                } else {
                    if (HubWidgetIds.BALANCE_RING in activeWidgetIds) {
                        SmartwatchBalanceRingWidget(
                            totalAccountsBalanceBrl = totalAccountsBalanceBrl,
                            realFreeMonthlyBalanceBrl = realFreeMonthlyBalanceBrl,
                            totalExpensesBrl = totalExpensesBrl,
                            needsSpentBrl = needsSpentBrl,
                            wantsSpentBrl = wantsSpentBrl,
                            savingsSpentBrl = savingsSpentBrl,
                            household = household,
                            moduleColorHex = customizationConfig.financeColorHex,
                            expanded = balanceExpanded,
                            onToggleExpand = { toggleCardExpanded(HubWidgetIds.BALANCE_RING) },
                            onOpenNewTransactionDialog = onOpenNewTransactionDialog,
                            onOpenFinanceScreen = onOpenFinanceScreen,
                            onToggleFinancePrivacy = onToggleFinancePrivacy
                        )
                    }
                    if (HubWidgetIds.BILLS_CURRENCY in activeWidgetIds) {
                        SmartwatchBillsCurrencyWidget(
                            activeSubscriptions = activeSubscriptions,
                            pendingSubscriptions = pendingSubscriptions,
                            paidRatio = billsPaidRatio,
                            moduleColorHex = customizationConfig.financeColorHex,
                            expanded = billsExpanded,
                            onToggleExpand = { toggleCardExpanded(HubWidgetIds.BILLS_CURRENCY) },
                            onPostSubscriptionNow = onPostSubscriptionNow,
                            onOpenFinanceBills = { onOpenFinanceScreen(1) }
                        )
                    }
                }
            }
        }

        // 10. Optional Family Colors Filter Widget (if enabled in Montar Meu Hub)
        if (HubWidgetIds.FAMILY_COLORS in activeWidgetIds && !busyDayFocusMode) {
            item(key = "hub_bento_family_colors") {
                val isExpanded = isCardExpanded(HubWidgetIds.FAMILY_COLORS)
                SmartwatchFamilyColorsWidget(
                    profileName = profileName,
                    profileColorHex = profileColorHex,
                    moduleColorHex = customizationConfig.hubColorHex,
                    memberOptions = memberColorOptions,
                    selectedColorFilter = selectedMemberColorFilter,
                    tasks = tasks,
                    expanded = isExpanded,
                    onToggleExpand = { toggleCardExpanded(HubWidgetIds.FAMILY_COLORS) },
                    onSelectColorFilter = { colorHex ->
                        selectedMemberColorFilter = if (selectedMemberColorFilter == colorHex) null else colorHex
                    },
                    onOpenProfileSettings = onOpenProfileSettings
                )
            }
        }
    }

    if (showEditPregnancyDppDialog) {
        val currentDpp = household.pregnancyDppDate.ifBlank { customizationConfig.pregnancyDppDate }
        val currentMode = household.pregnancyComparisonMode.ifBlank {
            customizationConfig.pregnancyComparisonMode.ifBlank { "TODOS" }
        }
        val currentBabyName = customizationConfig.babyName.ifBlank { household.babyName }
        val currentBabyGender = customizationConfig.babyGender.ifBlank { household.babyGender.ifBlank { "SURPRESA" } }
        EditDppAndUltrasoundDialog(
            initialDppDate = currentDpp,
            initialPregnancyEnabled = customizationConfig.pregnancyEnabled,
            initialBabyName = currentBabyName,
            initialBabyGender = currentBabyGender,
            onDismiss = { showEditPregnancyDppDialog = false },
            onSave = { _, newDpp, updatedBabyName, updatedBabyGender ->
                customizationRepo?.updatePregnancyModule(
                    enabled = customizationConfig.pregnancyEnabled,
                    dppDate = newDpp,
                    comparisonMode = currentMode,
                    babyName = updatedBabyName,
                    babyGender = updatedBabyGender
                )
                onSyncPregnancyConfigToCloud(newDpp, currentMode)
                onSyncBabyIdentityToCloud(updatedBabyName, updatedBabyGender)
                showEditPregnancyDppDialog = false
            }
        )
    }
}

// ============================================================================
// SEPARATE COLLAPSIBLE CARD: LISTA DE COMPRAS
// ============================================================================
@Composable
private fun HubCollapsibleShoppingListCard(
    shoppingItems: List<FamilyMuralItem>,
    accentColor: Color,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleItem: (String) -> Unit,
    onAddShoppingItem: (title: String, category: String, quantity: String) -> Unit,
    onOpenFullShoppingList: () -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current
    val organicShape = RoundedCornerShape(cardRadius)
    val organicButtonShape = com.example.ui.theme.omniOrganicButtonShape()

    val pendingItems = remember(shoppingItems) { shoppingItems.filter { !it.done } }
    val completedCount = remember(shoppingItems) { shoppingItems.count { it.done } }

    var showInlineAdd by remember { mutableStateOf(false) }
    var itemInput by remember { mutableStateOf("") }
    var quantityInput by remember { mutableStateOf("1 un") }
    var selectedCategory by remember { mutableStateOf("Mercado") }
    val categories = remember { listOf("Mercado", "Farmácia", "Casa", "Bebê", "Pet") }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .border(1.dp, accentColor.copy(alpha = if (expanded) 0.34f else 0.16f), organicShape)
            .testTag("hub_collapsible_shopping_card"),
        shape = organicShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 4.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (expanded) 0.11f else 0.05f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            // Header Row (Collapsed shows "Você tem X itens na lista de compras")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 18.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.ShoppingCart,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Lista de Compras",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (pendingItems.isEmpty()) {
                                "Você tem 0 itens na lista de compras"
                            } else {
                                "Você tem ${pendingItems.size} ${if (pendingItems.size == 1) "item" else "itens"} na lista de compras"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OrganicExpandChevronBadge(expanded = expanded, accentColor = accentColor)
            }

            AnimatedVisibility(
                visible = expanded,
                enter = hubOrganicEnterTransition(),
                exit = hubOrganicExitTransition()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Quick Recurring Items Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "⚡ Repor:",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        RECURRING_HOUSEHOLD_SHOPPING_ITEMS.forEach { (itemName, itemCat) ->
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = accentColor.copy(alpha = 0.13f),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        onAddShoppingItem(itemName, itemCat, "1 un")
                                    }
                            ) {
                                Text(
                                    text = "+ $itemName",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }

                    // Inline "+ Adicionar item" form
                    if (showInlineAdd) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    categories.forEach { cat ->
                                        FilterChip(
                                            selected = selectedCategory == cat,
                                            onClick = { selectedCategory = cat },
                                            label = {
                                                Text(cat, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                            },
                                            shape = RoundedCornerShape(50)
                                        )
                                    }
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = itemInput,
                                        onValueChange = { itemInput = it },
                                        placeholder = { Text("Item (ex: Café)", style = MaterialTheme.typography.bodySmall) },
                                        singleLine = true,
                                        shape = organicButtonShape,
                                        modifier = Modifier.weight(1f)
                                    )
                                    OutlinedTextField(
                                        value = quantityInput,
                                        onValueChange = { quantityInput = it },
                                        placeholder = { Text("Qtd", style = MaterialTheme.typography.bodySmall) },
                                        singleLine = true,
                                        shape = organicButtonShape,
                                        modifier = Modifier.width(86.dp)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    androidx.compose.material3.TextButton(onClick = { showInlineAdd = false }) {
                                        Text("Cancelar")
                                    }
                                    Button(
                                        onClick = {
                                            if (itemInput.isNotBlank()) {
                                                onAddShoppingItem(
                                                    itemInput.trim(),
                                                    selectedCategory,
                                                    quantityInput.trim().ifBlank { "1 un" }
                                                )
                                                itemInput = ""
                                                quantityInput = "1 un"
                                                showInlineAdd = false
                                            }
                                        },
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text("Salvar Item", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    // Compact Checklist of pending items
                    if (pendingItems.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = if (completedCount > 0) {
                                    "Tudo comprado! ($completedCount no carrinho). Use '+ Adicionar item' ou os atalhos acima."
                                } else {
                                    "Lista de compras vazia. Toque em '+ Adicionar item' para começar."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        pendingItems.take(6).forEach { item ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onToggleItem(item.id) }
                                    .testTag("hub_shopping_item_${item.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = if (item.done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                            contentDescription = "Marcar item comprado",
                                            tint = accentColor,
                                            modifier = Modifier.size(19.dp)
                                        )
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        if (item.quantity.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(50),
                                                color = accentColor.copy(alpha = 0.14f)
                                            ) {
                                                Text(
                                                    text = item.quantity,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontFamily = JetBrainsMonoFontFamily,
                                                    fontWeight = FontWeight.Bold,
                                                    color = accentColor,
                                                    maxLines = 1,
                                                    softWrap = false,
                                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.category.ifBlank { "Mercado" },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showInlineAdd = !showInlineAdd },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hub_shopping_add_item_btn")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ Adicionar item", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onOpenFullShoppingList,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hub_open_shopping_list_btn")
                        ) {
                            Text("Ver Lista Completa", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SEPARATE COLLAPSIBLE CARD: MURAL / NOTAS DA FAMÍLIA
// ============================================================================
@Composable
private fun HubCollapsibleMuralNotesCard(
    notes: List<FamilyMuralItem>,
    accentColor: Color,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleNoteDone: (String) -> Unit,
    onAddQuickNote: (title: String, importanceLevel: String) -> Unit,
    onOpenFullMuralNotes: () -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current
    val organicShape = RoundedCornerShape(cardRadius)
    val organicButtonShape = com.example.ui.theme.omniOrganicButtonShape()

    val activeNotes = remember(notes) { notes.filter { !it.done } }
    val urgentNotesCount = remember(activeNotes) {
        activeNotes.count { it.importanceLevel == MuralImportanceLevel.MUITO_IMPORTANTE }
    }

    var showInlineAddNote by remember { mutableStateOf(false) }
    var noteTitleInput by remember { mutableStateOf("") }
    var selectedImportance by remember { mutableStateOf(MuralImportanceLevel.NORMAL) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .border(
                width = 1.dp,
                color = if (urgentNotesCount > 0) ExpenseCoral.copy(alpha = 0.45f) else accentColor.copy(alpha = if (expanded) 0.34f else 0.16f),
                shape = organicShape
            )
            .testTag("hub_collapsible_mural_notes_card"),
        shape = organicShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 4.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (expanded) 0.11f else 0.05f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            // Header Row (Collapsed shows "Você tem X notas")
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 18.dp, vertical = 15.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.PushPin,
                            contentDescription = null,
                            tint = accentColor,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = "Mural / Notas da Família",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (urgentNotesCount > 0) {
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = ExpenseCoral.copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = "$urgentNotesCount urgente(s)",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = ExpenseCoral,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = if (activeNotes.isEmpty()) {
                                "Você tem 0 notas no mural"
                            } else {
                                "Você tem ${activeNotes.size} ${if (activeNotes.size == 1) "nota" else "notas"}"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                OrganicExpandChevronBadge(expanded = expanded, accentColor = accentColor)
            }

            AnimatedVisibility(
                visible = expanded,
                enter = hubOrganicEnterTransition(),
                exit = hubOrganicExitTransition()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (showInlineAddNote) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    MuralImportanceLevel.all.forEach { (levelId, label) ->
                                        FilterChip(
                                            selected = selectedImportance == levelId,
                                            onClick = { selectedImportance = levelId },
                                            label = {
                                                Text(label, style = MaterialTheme.typography.labelSmall, maxLines = 1, softWrap = false)
                                            },
                                            shape = RoundedCornerShape(50)
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = noteTitleInput,
                                    onValueChange = { noteTitleInput = it },
                                    placeholder = { Text("Escreva um recado para a família...", style = MaterialTheme.typography.bodySmall) },
                                    singleLine = true,
                                    shape = organicButtonShape,
                                    modifier = Modifier.fillMaxWidth()
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.End
                                ) {
                                    androidx.compose.material3.TextButton(onClick = { showInlineAddNote = false }) {
                                        Text("Cancelar")
                                    }
                                    Button(
                                        onClick = {
                                            if (noteTitleInput.isNotBlank()) {
                                                onAddQuickNote(noteTitleInput.trim(), selectedImportance)
                                                noteTitleInput = ""
                                                selectedImportance = MuralImportanceLevel.NORMAL
                                                showInlineAddNote = false
                                            }
                                        },
                                        shape = RoundedCornerShape(50)
                                    ) {
                                        Text("Publicar Nota", fontWeight = FontWeight.Bold)
                                    }
                                }
                            }
                        }
                    }

                    if (activeNotes.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Nenhum recado pendente no mural da família.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        activeNotes.take(4).forEach { note ->
                            val sideAccentColor = when (note.importanceLevel) {
                                MuralImportanceLevel.MUITO_IMPORTANTE -> ExpenseCoral
                                MuralImportanceLevel.IMPORTANTE -> SavingsGold
                                else -> accentColor
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { onToggleNoteDone(note.id) }
                                    .testTag("hub_mural_note_${note.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 10.dp, vertical = 9.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        // Thin side border indicating importance level without painting the whole card
                                        Box(
                                            modifier = Modifier
                                                .width(4.dp)
                                                .height(28.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(sideAccentColor)
                                        )
                                        Column(modifier = Modifier.weight(1f)) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = if (note.pinned) "📌 ${note.title}" else note.title,
                                                    style = MaterialTheme.typography.bodyMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis,
                                                    modifier = Modifier.weight(1f, fill = false)
                                                )
                                                if (note.importanceLevel != MuralImportanceLevel.NORMAL) {
                                                    Surface(
                                                        shape = RoundedCornerShape(50),
                                                        color = sideAccentColor.copy(alpha = 0.16f)
                                                    ) {
                                                        Text(
                                                            text = MuralImportanceLevel.labelPt(note.importanceLevel),
                                                            style = MaterialTheme.typography.labelSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = sideAccentColor,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 1.dp)
                                                        )
                                                    }
                                                }
                                            }
                                            Text(
                                                text = "Por ${note.addedBy}" +
                                                    if (note.dueDateBr.isNotBlank()) " • Prazo: ${note.dueDateBr} ${note.dueTimeHHmm}".trim() else "",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    Icon(
                                        imageVector = Icons.Default.RadioButtonUnchecked,
                                        contentDescription = "Concluir nota",
                                        tint = sideAccentColor,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = { showInlineAddNote = !showInlineAddNote },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hub_mural_add_note_btn")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("+ Adicionar nota", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                        Button(
                            onClick = onOpenFullMuralNotes,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("hub_open_family_mural_btn")
                        ) {
                            Text("Abrir Recados", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// SEPARATE COLLAPSIBLE CARD: ÁGUA / HIDRATAÇÃO DIÁRIA
// ============================================================================
@Composable
private fun HubCollapsibleWaterCard(
    healthState: com.example.data.HealthModuleState,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onIncrementWater: (dateIso: String, trackerId: String, step: Int) -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current
    val organicShape = RoundedCornerShape(cardRadius)
    val waterColor = Color(0xFF0284C7)

    val todayEpoch = remember { DateCalendarUtils.todayEpochDay() }
    val todayIso = remember { DateCalendarUtils.formatIsoDate(todayEpoch) }
    val waterTracker = remember(healthState.trackers) {
        healthState.trackers.firstOrNull {
            it.id == "tracker_water" || it.title.contains("Água", ignoreCase = true)
        }
    }
    val trackerId = waterTracker?.id ?: "tracker_water"
    val waterTarget = (waterTracker?.targetValue ?: 8).coerceAtLeast(1)
    val waterCurrent = healthState.progressForTracker(todayIso, trackerId)
    val remainingCups = (waterTarget - waterCurrent).coerceAtLeast(0)
    val waterRatio = (waterCurrent.toFloat() / waterTarget.toFloat()).coerceIn(0f, 1f)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize()
            .border(1.dp, waterColor.copy(alpha = if (expanded) 0.36f else 0.18f), organicShape)
            .testTag("hub_collapsible_water_card"),
        shape = organicShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 4.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            waterColor.copy(alpha = if (expanded) 0.12f else 0.06f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(waterColor.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Default.WaterDrop,
                            contentDescription = null,
                            tint = waterColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Água",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (remainingCups > 0) {
                                "$waterCurrent/$waterTarget copos • Faltam $remainingCups ${if (remainingCups == 1) "copo" else "copos"}"
                            } else {
                                "$waterCurrent/$waterTarget copos • Meta concluída ✓"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = if (remainingCups == 0) IncomeEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = { onIncrementWater(todayIso, trackerId, 1) },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("hub_water_plus_one_btn")
                    ) {
                        Text("+1 copo", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.ExtraBold, maxLines = 1, softWrap = false)
                    }
                    OrganicExpandChevronBadge(expanded = expanded, accentColor = waterColor)
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = hubOrganicEnterTransition(),
                exit = hubOrganicExitTransition()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    LinearProgressIndicator(
                        progress = { waterRatio },
                        color = if (remainingCups == 0) IncomeEmerald else waterColor,
                        trackColor = waterColor.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(50))
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onIncrementWater(todayIso, trackerId, 1) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("💧 +1 Copo (250ml)", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                        FilledTonalButton(
                            onClick = { onIncrementWater(todayIso, trackerId, 2) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("💧 +2 Copos (500ml)", maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// WIDGET 1: TAREFAS DO DIA & PRÓXIMOS ALARMES + PENDÊNCIAS DO CASAL
// ============================================================================
@Composable
private fun SmartwatchTasksWidget(
    pendingTasks: List<TaskItem>,
    todayPendingTasksAllMembers: List<TaskItem>,
    memberOptions: List<MemberColorFilterOption>,
    completedCount: Int,
    totalCount: Int,
    progressRatio: Float,
    moduleColorHex: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onToggleTask: (TaskItem) -> Unit,
    onOpenNewTaskDialog: () -> Unit,
    onOpenAgendaScreen: () -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current
    val organicShape = RoundedCornerShape(cardRadius)
    val ringColor = remember(moduleColorHex) { Color(moduleColorHex.toInt()) }
    val nextAlarmTask = remember(pendingTasks) {
        pendingTasks.firstOrNull { it.alarmEnabled }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .border(
                width = 1.dp,
                color = ringColor.copy(alpha = if (expanded) 0.34f else 0.14f),
                shape = organicShape
            )
            .testTag("smartwatch_widget_tasks"),
        shape = organicShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 4.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ringColor.copy(alpha = if (expanded) 0.12f else 0.06f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.size(54.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 6.dp.toPx()
                            drawArc(
                                color = ringColor.copy(alpha = 0.18f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progressRatio,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "${pendingTasks.size}",
                            style = MaterialTheme.typography.titleSmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = ringColor
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Tarefas & Alarmes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (pendingTasks.isEmpty()) {
                                "Tudo concluído ($completedCount/$totalCount)"
                            } else {
                                "${pendingTasks.size} pendente(s) • $completedCount concluída(s)"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (nextAlarmTask != null) {
                            Spacer(modifier = Modifier.height(2.dp))
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(
                                    imageVector = Icons.Default.AlarmOn,
                                    contentDescription = null,
                                    tint = ringColor,
                                    modifier = Modifier.size(13.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Próx: ${DateCalendarUtils.formatTime(nextAlarmTask.alarmHour.toInt(), nextAlarmTask.alarmMinute.toInt())} • ${nextAlarmTask.title}",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ringColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                OrganicExpandChevronBadge(
                    expanded = expanded,
                    accentColor = ringColor
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = hubOrganicEnterTransition(),
                exit = hubOrganicExitTransition()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    // Simple, no-pressure panel of today's couple pending tasks
                    if (memberOptions.size >= 2) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Hoje no casal:",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    memberOptions.forEach { member ->
                                        val countForMember = todayPendingTasksAllMembers.count {
                                            it.assignedMemberColorHex == member.colorHex ||
                                                it.assignedMemberName.equals(member.label, ignoreCase = true)
                                        }
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(8.dp)
                                                    .clip(CircleShape)
                                                    .background(Color(member.colorHex.toInt()))
                                            )
                                            Text(
                                                text = "${member.label}: $countForMember",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    if (pendingTasks.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Nenhuma tarefa pendente! Toque em Nova Tarefa para agendar com sua cor do perfil.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(14.dp)
                            )
                        }
                    } else {
                        pendingTasks.take(4).forEach { task ->
                            val taskMemberColor = if (task.assignedMemberColorHex != 0L) {
                                Color(task.assignedMemberColorHex.toInt())
                            } else {
                                ringColor
                            }

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = taskMemberColor.copy(alpha = 0.12f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .border(1.dp, taskMemberColor.copy(alpha = 0.45f), RoundedCornerShape(18.dp))
                                    .clip(RoundedCornerShape(18.dp))
                                    .clickable { onToggleTask(task) }
                                    .testTag("hub_quick_task_${task.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .width(5.dp)
                                            .height(28.dp)
                                            .clip(RoundedCornerShape(50))
                                            .background(taskMemberColor)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Icon(
                                        imageVector = if (task.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                        contentDescription = "Concluir tarefa",
                                        tint = taskMemberColor,
                                        modifier = Modifier.size(20.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${task.assignedMemberName.ifBlank { "Família" }} • ${DateCalendarUtils.formatEpochDayPt(task.dateEpochDay)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = taskMemberColor,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    if (task.estimatedCostBrl > 0.0) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surface
                                        ) {
                                            Text(
                                                text = formatCurrencyBrl(task.estimatedCostBrl),
                                                style = MaterialTheme.typography.labelSmall,
                                                fontFamily = JetBrainsMonoFontFamily,
                                                fontWeight = FontWeight.Bold,
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = onOpenAgendaScreen,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Ver Agenda")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenNewTaskDialog,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_task_btn")
                        ) {
                            Icon(imageVector = Icons.Default.AddAlert, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Nova Tarefa")
                        }
                    }
                }
            }
        }
    }
}

// ============================================================================
// WIDGET 2: SALDO DISPONÍVEL & ANEL DE ECONOMIA 50/30/20
// ============================================================================
@Composable
private fun SmartwatchBalanceRingWidget(
    totalAccountsBalanceBrl: Double,
    realFreeMonthlyBalanceBrl: Double,
    totalExpensesBrl: Double,
    needsSpentBrl: Double,
    wantsSpentBrl: Double,
    savingsSpentBrl: Double,
    household: Household,
    moduleColorHex: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenNewTransactionDialog: () -> Unit,
    onOpenFinanceScreen: (Int) -> Unit,
    onToggleFinancePrivacy: () -> Unit = {}
) {
    val cardRadius = LocalOrganicCardRadius.current
    val organicShape = RoundedCornerShape(cardRadius)
    val hideFinanceValues = com.example.ui.theme.LocalFinancePrivacyHideValues.current
    val financeColor = remember(moduleColorHex) { Color(moduleColorHex.toInt()) }
    val baseReferenceIncome = household.monthlyIncomeBrl.coerceAtLeast(0.0)

    val needsTargetBrl = baseReferenceIncome * (household.needsPercentage / 100.0)
    val wantsTargetBrl = baseReferenceIncome * (household.wantsPercentage / 100.0)
    val savingsTargetBrl = baseReferenceIncome * (household.savingsPercentage / 100.0)

    val needsRatio = if (needsTargetBrl > 0.0) (needsSpentBrl / needsTargetBrl).toFloat().coerceIn(0f, 1f) else 0f
    val wantsRatio = if (wantsTargetBrl > 0.0) (wantsSpentBrl / wantsTargetBrl).toFloat().coerceIn(0f, 1f) else 0f
    val savingsRatio = if (savingsTargetBrl > 0.0) (savingsSpentBrl / savingsTargetBrl).toFloat().coerceIn(0f, 1f) else 0f

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .border(
                width = 1.dp,
                color = financeColor.copy(alpha = if (expanded) 0.34f else 0.14f),
                shape = organicShape
            )
            .testTag("smartwatch_widget_balance"),
        shape = organicShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 4.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            financeColor.copy(alpha = if (expanded) 0.12f else 0.06f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = financeColor.copy(alpha = 0.15f),
                        modifier = Modifier.size(48.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Default.ReceiptLong,
                                contentDescription = null,
                                tint = financeColor,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Saldo & Metas",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Em contas: ${formatCurrencyBrl(totalAccountsBalanceBrl, hideFinanceValues)}",
                            style = MaterialTheme.typography.titleMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (totalAccountsBalanceBrl >= 0) IncomeEmerald else ExpenseCoral
                        )
                        Text(
                            text = "Livre no mês: ${formatCurrencyBrl(realFreeMonthlyBalanceBrl, hideFinanceValues)}",
                            style = MaterialTheme.typography.labelMedium,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (realFreeMonthlyBalanceBrl >= 0) IncomeEmerald else ExpenseCoral
                        )
                        Text(
                            text = "Gastos do mês: ${formatCurrencyBrl(totalExpensesBrl, hideFinanceValues)}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                IconButton(
                    onClick = onToggleFinancePrivacy,
                    modifier = Modifier.testTag("hub_toggle_finance_privacy_expanded_btn")
                ) {
                    Icon(
                        imageVector = if (hideFinanceValues) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                        contentDescription = "Ocultar ou mostrar saldo",
                        tint = financeColor
                    )
                }

                OrganicExpandChevronBadge(
                    expanded = expanded,
                    accentColor = financeColor
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = hubOrganicEnterTransition(),
                exit = hubOrganicExitTransition()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SmartwatchBucketBar(
                        label = "Essenciais (${household.needsPercentage}%)",
                        spentBrl = needsSpentBrl,
                        targetBrl = needsTargetBrl,
                        ratio = needsRatio,
                        color = financeColor
                    )
                    SmartwatchBucketBar(
                        label = "Estilo de Vida (${household.wantsPercentage}%)",
                        spentBrl = wantsSpentBrl,
                        targetBrl = wantsTargetBrl,
                        ratio = wantsRatio,
                        color = ExpenseCoral
                    )
                    SmartwatchBucketBar(
                        label = "Economia & Metas (${household.savingsPercentage}%)",
                        spentBrl = savingsSpentBrl,
                        targetBrl = savingsTargetBrl,
                        ratio = savingsRatio,
                        color = SavingsGold
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onOpenFinanceScreen(0) },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Ver Finanças")
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        FilledTonalButton(
                            onClick = onOpenNewTransactionDialog,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("quick_add_expense_btn")
                        ) {
                            Icon(imageVector = Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Novo Lançamento")
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SmartwatchBucketBar(
    label: String,
    spentBrl: Double,
    targetBrl: Double,
    ratio: Float,
    color: Color
) {
    val hideFinanceValues = com.example.ui.theme.LocalFinancePrivacyHideValues.current
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${formatCurrencyBrl(spentBrl, hideFinanceValues)} / ${formatCurrencyBrl(targetBrl, hideFinanceValues)}",
                style = MaterialTheme.typography.labelSmall,
                fontFamily = JetBrainsMonoFontFamily
            )
        }
        LinearProgressIndicator(
            progress = { ratio },
            color = color,
            trackColor = color.copy(alpha = 0.18f),
            modifier = Modifier
                .fillMaxWidth()
                .height(7.dp)
                .clip(RoundedCornerShape(50))
        )
    }
}

// ============================================================================
// WIDGET 3: CONTAS FIXAS A VENCER NO MÊS (SEM COTAÇÕES DE CÂMBIO NO HUB)
// ============================================================================
@Composable
private fun SmartwatchBillsCurrencyWidget(
    activeSubscriptions: List<SubscriptionBill>,
    pendingSubscriptions: List<SubscriptionBill>,
    paidRatio: Float,
    moduleColorHex: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onPostSubscriptionNow: (SubscriptionBill) -> Unit,
    onOpenFinanceBills: () -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current
    val organicShape = RoundedCornerShape(cardRadius)
    val financeColor = remember(moduleColorHex) { Color(moduleColorHex.toInt()) }
    val nextBill = pendingSubscriptions.firstOrNull()

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .border(
                width = 1.dp,
                color = financeColor.copy(alpha = if (expanded) 0.34f else 0.14f),
                shape = organicShape
            )
            .testTag("smartwatch_widget_bills_currency"),
        shape = organicShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 4.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            financeColor.copy(alpha = if (expanded) 0.12f else 0.06f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.size(54.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 6.dp.toPx()
                            drawArc(
                                color = financeColor.copy(alpha = 0.22f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = financeColor,
                                startAngle = -90f,
                                sweepAngle = 360f * paidRatio,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Icon(
                            imageVector = Icons.Default.ReceiptLong,
                            contentDescription = null,
                            tint = financeColor,
                            modifier = Modifier.size(22.dp)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Contas Fixas a Vencer",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = if (nextBill != null) {
                                "Próx: ${nextBill.title} (Dia ${nextBill.dueDayOfMonth}) • ${formatCurrencyBrl(nextBill.amountBrl)}"
                            } else {
                                "Todas as ${activeSubscriptions.size} contas fixas em dia"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OrganicExpandChevronBadge(
                    expanded = expanded,
                    accentColor = financeColor
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = hubOrganicEnterTransition(),
                exit = hubOrganicExitTransition()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (pendingSubscriptions.isEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "Todas as ${activeSubscriptions.size} conta(s) recorrente(s) deste mês já foram lançadas!",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(12.dp)
                            )
                        }
                    } else {
                        pendingSubscriptions.take(3).forEach { sub ->
                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${sub.title} • Dia ${sub.dueDayOfMonth}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = formatCurrencyBrl(sub.amountBrl),
                                            style = MaterialTheme.typography.labelSmall,
                                            fontFamily = JetBrainsMonoFontFamily,
                                            color = financeColor
                                        )
                                    }
                                    FilledTonalButton(
                                        onClick = { onPostSubscriptionNow(sub) },
                                        shape = RoundedCornerShape(50),
                                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                    ) {
                                        Text("Lançar", style = MaterialTheme.typography.labelMedium)
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = onOpenFinanceBills,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Gerenciar Contas Fixas")
                    }
                }
            }
        }
    }
}

// ============================================================================
// WIDGET 4: MEMBROS DA FAMÍLIA & FILTRO POR COR DO PERFIL
// ============================================================================
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SmartwatchFamilyColorsWidget(
    profileName: String,
    profileColorHex: Long,
    moduleColorHex: Long,
    memberOptions: List<MemberColorFilterOption>,
    selectedColorFilter: Long?,
    tasks: List<TaskItem>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onSelectColorFilter: (Long) -> Unit,
    onOpenProfileSettings: () -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current
    val organicShape = RoundedCornerShape(cardRadius)
    val myColor = remember(profileColorHex) { Color(profileColorHex.toInt()) }
    val hubColor = remember(moduleColorHex) { Color(moduleColorHex.toInt()) }
    val myColorName = remember(profileColorHex) {
        CustomizationCatalog.memberAgendaColors.firstOrNull { it.second == profileColorHex }?.first
            ?: "Cor do Perfil"
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .border(
                width = 1.dp,
                color = hubColor.copy(alpha = if (expanded) 0.34f else 0.14f),
                shape = organicShape
            )
            .testTag("smartwatch_widget_family_colors"),
        shape = organicShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 4.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            hubColor.copy(alpha = if (expanded) 0.12f else 0.06f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.size(54.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 6.dp.toPx()
                            val count = memberOptions.size.coerceAtLeast(1)
                            val sweep = 360f / count
                            memberOptions.forEachIndexed { idx, opt ->
                                drawArc(
                                    color = Color(opt.colorHex.toInt()),
                                    startAngle = -90f + idx * sweep + 4f,
                                    sweepAngle = (sweep - 8f).coerceAtLeast(12f),
                                    useCenter = false,
                                    style = Stroke(width = stroke, cap = StrokeCap.Round)
                                )
                            }
                        }
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(myColor)
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Cores da Família na Agenda",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Sua cor: $myColorName ($profileName)",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            color = myColor
                        )
                    }
                }

                OrganicExpandChevronBadge(
                    expanded = expanded,
                    accentColor = hubColor
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = hubOrganicEnterTransition(),
                exit = hubOrganicExitTransition()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Toque em uma cor para filtrar as tarefas do Hub por membro da família:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        memberOptions.forEach { option ->
                            val isSelected = selectedColorFilter == option.colorHex
                            val chipColor = Color(option.colorHex.toInt())
                            val taskCount = tasks.count { it.assignedMemberColorHex == option.colorHex }

                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectColorFilter(option.colorHex) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(chipColor)
                                    )
                                },
                                label = {
                                    Text(
                                        text = "${option.label} ($taskCount)",
                                        fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                    )
                                },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }

                    FilledTonalButton(
                        onClick = onOpenProfileSettings,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Default.Person,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Mudar Minha Foto & Cor na Agenda")
                    }
                }
            }
        }
    }
}

// ============================================================================
// WIDGET 5: SAÚDE, GLICEMIA & INSULINA (RESUMO ENXUTO QUANDO EXPANDIDO)
// ============================================================================
@Composable
private fun SmartwatchHealthWidget(
    healthState: com.example.data.HealthModuleState,
    healthRepo: com.example.data.HealthRepository?,
    customizationConfig: AppCustomizationConfig,
    familyMembers: List<com.example.data.FamilyMemberBadge> = emptyList(),
    currentUserProfile: UserProfile? = null,
    moduleColorHex: Long,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onOpenHealthScreen: () -> Unit
) {
    val context = LocalContext.current
    val triggerFeedback = rememberOmniFeedback()
    val cardRadius = LocalOrganicCardRadius.current
    val organicShape = RoundedCornerShape(cardRadius)
    val todayEpoch = remember { DateCalendarUtils.todayEpochDay() }
    val todayIso = remember { DateCalendarUtils.formatIsoDate(todayEpoch) }
    val totalTrackers = healthState.trackers.size.coerceAtLeast(1)
    val completedTrackers = healthState.completedTrackersCount(todayIso)
    val progressRatio = (completedTrackers.toFloat() / totalTrackers.toFloat()).coerceIn(0f, 1f)

    val activeMember = remember(familyMembers, currentUserProfile, customizationConfig.profileName) {
        familyMembers.firstOrNull {
            (currentUserProfile != null && it.userId == currentUserProfile.uid) ||
                it.displayName.equals(customizationConfig.profileName, ignoreCase = true)
        } ?: familyMembers.firstOrNull() ?: com.example.data.FamilyMemberBadge(
            userId = currentUserProfile?.uid?.ifBlank { "marcus" } ?: "marcus",
            displayName = customizationConfig.profileName.ifBlank { "Marcus" },
            colorHex = customizationConfig.profileColorHex
        )
    }

    var showHubGlucoseModal by remember { mutableStateOf(false) }
    var hubPreselectedSlot by remember { mutableStateOf(com.example.data.DiabetesSlotCatalog.JEJUM) }
    var showHubInsulinModal by remember { mutableStateOf(false) }

    val latestGlucose = healthState.glucoseRecords.firstOrNull()
    val latestBp = healthState.bloodPressureRecords.firstOrNull()
    val latestInsulinBanner = remember(healthState.insulinRecords, activeMember) {
        healthState.formatLatestInsulinBanner(activeMember.userId, activeMember.displayName)
    }
    val ringColor = remember(moduleColorHex) { Color(moduleColorHex.toInt()) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .animateContentSize(
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioNoBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
            .border(
                width = 1.dp,
                color = ringColor.copy(alpha = if (expanded) 0.34f else 0.14f),
                shape = organicShape
            )
            .testTag("smartwatch_widget_health"),
        shape = organicShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 4.dp else 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.horizontalGradient(
                        colors = listOf(
                            ringColor.copy(alpha = if (expanded) 0.12f else 0.06f),
                            MaterialTheme.colorScheme.surface,
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onToggleExpand() }
                    .padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier.size(54.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Canvas(modifier = Modifier.fillMaxSize()) {
                            val stroke = 6.dp.toPx()
                            drawArc(
                                color = ringColor.copy(alpha = 0.18f),
                                startAngle = 0f,
                                sweepAngle = 360f,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                            drawArc(
                                color = if (completedTrackers == totalTrackers) IncomeEmerald else ringColor,
                                startAngle = -90f,
                                sweepAngle = 360f * progressRatio,
                                useCenter = false,
                                style = Stroke(width = stroke, cap = StrokeCap.Round)
                            )
                        }
                        Text(
                            text = "$completedTrackers/$totalTrackers",
                            style = MaterialTheme.typography.labelLarge,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.Bold,
                            color = if (completedTrackers == totalTrackers) IncomeEmerald else ringColor
                        )
                    }

                    Spacer(modifier = Modifier.width(14.dp))

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (customizationConfig.diabetesEnabled) {
                                "Saúde, Glicemia & Insulina"
                            } else {
                                "Saúde & Rotina"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        val enabledVitalsSummary = buildList {
                            if (customizationConfig.diabetesEnabled) {
                                add(latestGlucose?.let { "🩸 ${it.valueMgDl} mg/dL (${it.slot})" } ?: "🩸 Sem glicemia hoje")
                            }
                            if (customizationConfig.bloodPressureEnabled) {
                                add(latestBp?.let { "❤️ ${it.systolic}/${it.diastolic} mmHg" } ?: "❤️ Sem pressão")
                            }
                        }
                        Text(
                            text = if (enabledVitalsSummary.isNotEmpty()) {
                                enabledVitalsSummary.joinToString(" • ")
                            } else {
                                "Documentos médicos, consultas e rotina"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                OrganicExpandChevronBadge(
                    expanded = expanded,
                    accentColor = ringColor
                )
            }

            // Resumo Enxuto quando expandido (última glicemia, última insulina e botões rápidos + Medir / + Insulina)
            AnimatedVisibility(
                visible = expanded,
                enter = hubOrganicEnterTransition(),
                exit = hubOrganicExitTransition()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (customizationConfig.diabetesEnabled) {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = ringColor.copy(alpha = 0.10f),
                            border = BorderStroke(1.dp, ringColor.copy(alpha = 0.30f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hub_glucose_timer_expanded_card")
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = latestGlucose?.let {
                                        "🩸 Última glicemia: ${it.valueMgDl} mg/dL (${it.slot} • ${it.timeHHmm})"
                                    } ?: "🩸 Nenhuma medição de glicemia registrada hoje",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "💉 $latestInsulinBanner",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = {
                                            hubPreselectedSlot = com.example.data.DiabetesSlotCatalog.JEJUM
                                            showHubGlucoseModal = true
                                        },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hub_expanded_add_glucose_btn")
                                    ) {
                                        Text("+ Medir", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                    FilledTonalButton(
                                        onClick = { showHubInsulinModal = true },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("hub_expanded_add_insulin_btn")
                                    ) {
                                        Text("+ Insulina", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                                    }
                                }
                            }
                        }
                    }

                    Button(
                        onClick = onOpenHealthScreen,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hub_open_health_module_btn")
                    ) {
                        Text(
                            text = "Abrir Saúde & Documentos",
                            maxLines = 1,
                            softWrap = false,
                            fontWeight = FontWeight.Bold
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }

    if (showHubGlucoseModal && healthRepo != null) {
        AddGlucoseRecordDialog(
            initialEpochDay = todayEpoch,
            initialSlot = hubPreselectedSlot,
            memberName = activeMember.displayName,
            onDismiss = { showHubGlucoseModal = false },
            onSave = { dateEpochDay, timeHHmm, slot, mgDl, notes, privacyScope, autoStart1hTimer ->
                healthRepo.addGlucoseRecord(
                    dateEpochDay = dateEpochDay,
                    timeHHmm = timeHHmm,
                    slot = slot,
                    valueMgDl = mgDl,
                    notes = notes,
                    privacyScope = privacyScope,
                    memberId = activeMember.userId,
                    memberName = activeMember.displayName
                )
                healthRepo.dismissPostMealTimerAlert()
                if (autoStart1hTimer) {
                    val targetPostSlot = com.example.data.DiabetesSlotCatalog.postMealSlotForPreMeal(slot)
                    healthRepo.startPostMealTimer(targetPostSlot, 3600)
                    com.example.alarm.AlarmScheduler.schedulePostMealGlucoseAlarm(
                        context = context,
                        triggerAtMillis = System.currentTimeMillis() + 3600_000L,
                        mealLabel = targetPostSlot
                    )
                }
                showHubGlucoseModal = false
                triggerFeedback("Glicemia ($mgDl mg/dL • $slot) salva!")
            }
        )
    }

    if (showHubInsulinModal && healthRepo != null) {
        AddInsulinRecordDialog(
            initialEpochDay = todayEpoch,
            activeMember = activeMember,
            familyMembers = familyMembers.ifEmpty { listOf(activeMember) },
            healthState = healthState,
            onDismiss = { showHubInsulinModal = false },
            onSave = { dateEpochDay, timeHHmm, insType, doseUi, site, memberBadge, notes ->
                healthRepo.addInsulinRecord(
                    dateEpochDay = dateEpochDay,
                    timeHHmm = timeHHmm,
                    insulinType = insType,
                    doseUnits = doseUi,
                    site = site,
                    notes = notes,
                    memberId = memberBadge.userId,
                    memberName = memberBadge.displayName
                )
                showHubInsulinModal = false
                triggerFeedback("Insulina ($insType ${doseUi} UI • $site) registrada!")
            }
        )
    }
}
