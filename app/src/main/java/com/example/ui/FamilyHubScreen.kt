package com.example.ui

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Map
import androidx.compose.material.icons.filled.Medication
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.filled.WaterDrop
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppCustomizationConfig
import com.example.data.BankAccountCatalog
import com.example.data.DateCalendarUtils
import com.example.data.DiabetesSlotCatalog
import com.example.data.FamilyMemberBadge
import com.example.data.FamilyMuralItem
import com.example.data.FinanceScopeResolver
import com.example.data.FinanceTransaction
import com.example.data.Household
import com.example.data.LoanRecord
import com.example.data.MuralImportanceLevel
import com.example.data.PrivacyScope
import com.example.data.SavingsGoal
import com.example.data.SubscriptionBill
import com.example.data.TaskItem
import com.example.data.UserProfile
import com.example.data.formatCurrencyBrl
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOrganicCardRadius

private data class MemberColorFilterOption(
    val label: String,
    val colorHex: Long,
    val avatarBase64: String = ""
)

private fun hubOrganicEnterTransition(): EnterTransition =
    expandVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioLowBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        expandFrom = Alignment.Top
    ) + fadeIn(
        animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
    )

private fun hubOrganicExitTransition(): ExitTransition =
    shrinkVertically(
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioNoBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        shrinkTowards = Alignment.Top
    ) + fadeOut(
        animationSpec = tween(durationMillis = 160, easing = FastOutLinearInEasing)
    )

fun formatHubRecadoPillLabel(activeNotesCount: Int): String =
    "Recado (${activeNotesCount.coerceAtLeast(0)})"

fun filterActiveHubRecados(muralItems: List<FamilyMuralItem>): List<FamilyMuralItem> =
    muralItems
        .filter { (it.isNote || it.category.equals("Recados", ignoreCase = true)) && !it.done }
        .sortedWith(
            compareByDescending<FamilyMuralItem> { it.pinned }
                .thenByDescending { MuralImportanceLevel.rank(it.importanceLevel) }
                .thenByDescending { it.createdAtEpochMs }
        )

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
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
    currentUserId: String = "",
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
    onDeleteMuralItem: (String) -> Unit = {},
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
    var showHubGlucoseModal by remember { mutableStateOf(false) }
    var hubPreselectedSlot by remember { mutableStateOf(DiabetesSlotCatalog.JEJUM) }
    var showHubInsulinModal by remember { mutableStateOf(false) }
    var showHubRecadosBottomSheet by remember { mutableStateOf(false) }

    fun isCardExpanded(cardKey: String): Boolean {
        return customizationConfig.isHubCardExpanded(cardKey, defaultExpanded = false)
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
    val financeAccentColor = remember(customizationConfig.financeColorHex) {
        Color(customizationConfig.financeColorHex.toInt())
    }
    val agendaAccentColor = remember(customizationConfig.agendaColorHex) {
        Color(customizationConfig.agendaColorHex.toInt())
    }
    val healthAccentColor = remember(customizationConfig.healthColorHex) {
        Color(customizationConfig.healthColorHex.toInt())
    }

    val activeUserId = remember(currentUserId, userProfile) {
        currentUserId.ifBlank { userProfile?.uid?.ifBlank { userProfile.userId }.orEmpty() }
    }
    var hubFinanceScope by remember { mutableStateOf("ALL") } // ALL, FAMILY, PERSONAL
    val hasMixedFinanceScopes = remember(household.bankAccounts, activeUserId) {
        val visibleAccs = FinanceScopeResolver.filterVisibleAccounts(household.bankAccounts, activeUserId)
        visibleAccs.any { it.privacyScope == PrivacyScope.PERSONAL } &&
            visibleAccs.any { it.privacyScope != PrivacyScope.PERSONAL }
    }
    LaunchedEffect(hasMixedFinanceScopes) {
        if (!hasMixedFinanceScopes && hubFinanceScope != "ALL") {
            hubFinanceScope = "ALL"
        }
    }

    // Finance metrics for selected month (no 60/20/20 base income ring in Hub)
    val scopedAllTransactions = remember(transactions, household.bankAccounts, activeUserId, hubFinanceScope) {
        FinanceScopeResolver.filterVisibleTransactions(
            transactions = transactions,
            accounts = household.bankAccounts,
            currentUserId = activeUserId,
            scopeFilter = hubFinanceScope
        )
    }
    val monthTransactions = remember(scopedAllTransactions, selectedYearMonth) {
        scopedAllTransactions.filter { it.yearMonth == selectedYearMonth }
    }
    val totalExpensesBrl = remember(monthTransactions) {
        monthTransactions.filter { it.type == "EXPENSE" && it.budgetBucket != "TRANSFER" }.sumOf { it.amountBrl }
    }
    val computedBankAccounts = remember(household.bankAccounts, scopedAllTransactions, selectedYearMonth, activeUserId, hubFinanceScope) {
        val scopedAccounts = FinanceScopeResolver.filterVisibleAccounts(
            accounts = household.bankAccounts,
            currentUserId = activeUserId,
            scopeFilter = hubFinanceScope
        )
        BankAccountCatalog.calculateCurrentBalances(scopedAccounts, scopedAllTransactions, selectedYearMonth)
    }
    val totalAccountsBalanceBrl = remember(computedBankAccounts) {
        computedBankAccounts.sumOf { it.currentBalanceBrl }
    }
    val openCreditCurrentMonthBrl = remember(computedBankAccounts) {
        computedBankAccounts.filter { !it.isCashOrWallet() }.sumOf { it.openInvoiceBrl }
    }
    val pendingSubscriptions = remember(subscriptions, selectedYearMonth, hubFinanceScope, activeUserId) {
        subscriptions
            .filter { sub ->
                val isPersonal = sub.privacyScope == PrivacyScope.PERSONAL
                val isOwner = activeUserId.isBlank() || sub.userId.isBlank() ||
                    sub.userId == activeUserId || sub.responsibleMemberId == activeUserId
                val matchesScope = when (hubFinanceScope) {
                    PrivacyScope.FAMILY -> !isPersonal
                    PrivacyScope.PERSONAL -> isPersonal && isOwner
                    else -> !isPersonal || isOwner
                }
                sub.active && sub.lastPostedYearMonth != selectedYearMonth && matchesScope
            }
            .sortedBy { it.dueDayOfMonth }
    }
    val pendingSubscriptionsMonthBrl = remember(pendingSubscriptions) {
        pendingSubscriptions.sumOf { it.amountBrl }
    }
    val pendingLoansPayableMonthBrl = remember(loans, selectedYearMonth, hubFinanceScope, activeUserId) {
        loans
            .filter { loan ->
                val isPersonal = loan.privacyScope == PrivacyScope.PERSONAL
                val isOwner = activeUserId.isBlank() || loan.createdByUserId.isBlank() ||
                    loan.createdByUserId == activeUserId
                val matchesScope = when (hubFinanceScope) {
                    PrivacyScope.FAMILY -> !isPersonal
                    PrivacyScope.PERSONAL -> isPersonal && isOwner
                    else -> !isPersonal || isOwner
                }
                (loan.type == "A_PAGAR" || loan.role == "PAYABLE") && !loan.isSettled && matchesScope
            }
            .sumOf { it.dueAmountForYearMonth(selectedYearMonth) }
    }
    val realFreeMonthlyBalanceBrl = remember(
        totalAccountsBalanceBrl,
        openCreditCurrentMonthBrl,
        pendingSubscriptionsMonthBrl,
        pendingLoansPayableMonthBrl
    ) {
        totalAccountsBalanceBrl - openCreditCurrentMonthBrl - pendingSubscriptionsMonthBrl - pendingLoansPayableMonthBrl
    }

    // Official family members
    val officialMembers = remember(household.members, profileName, profileColorHex) {
        household.membersWithAssignedColors(
            fallbackProfileName = profileName,
            fallbackProfileColorHex = profileColorHex
        )
    }
    val activeMemberBadge = remember(officialMembers, userProfile?.userId, profileName, profileColorHex) {
        officialMembers.firstOrNull {
            (userProfile?.userId?.isNotBlank() == true && it.userId == userProfile.userId) ||
                it.isCurrentUser ||
                it.displayName.equals(profileName, ignoreCase = true)
        } ?: officialMembers.firstOrNull()
            ?: FamilyMemberBadge(
                userId = userProfile?.userId.orEmpty().ifBlank { "member_primary" },
                displayName = profileName,
                colorHex = profileColorHex
            )
    }

    val memberColorOptions = remember(
        officialMembers,
        profileName,
        profileColorHex,
        customizationConfig.profileAvatarBase64,
        userProfile?.avatarBase64
    ) {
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
    val isMultiMemberFamily = memberColorOptions.size > 1

    // Agenda metrics
    val todayEpoch = remember { DateCalendarUtils.todayEpochDay() }
    val todayIso = remember { DateCalendarUtils.todayIsoDate() }
    val filteredTasksByColor = remember(tasks, selectedMemberColorFilter, isMultiMemberFamily) {
        if (!isMultiMemberFamily || selectedMemberColorFilter == null) {
            tasks
        } else {
            tasks.filter { it.assignedMemberColorHex == selectedMemberColorFilter }
        }
    }
    val todayTasks = remember(filteredTasksByColor, todayEpoch) {
        filteredTasksByColor
            .filter { !it.isInbox && it.occursOnEpochDay(todayEpoch) }
            .map { it.withCompletedForDate(todayEpoch) }
            .sortedWith(
                compareBy<TaskItem> { it.completed }
                    .thenBy { it.alarmHour }
                    .thenBy { it.alarmMinute }
            )
    }
    val upcomingTasks = remember(filteredTasksByColor, todayEpoch, selectedYearMonth) {
        filteredTasksByColor
            .filter { task ->
                !task.isInbox &&
                    !task.completed &&
                    (task.dateEpochDay > todayEpoch || task.yearMonth == selectedYearMonth)
            }
            .sortedWith(
                compareBy<TaskItem> { it.dateEpochDay }
                    .thenBy { it.alarmHour }
                    .thenBy { it.alarmMinute }
            )
    }
    val visibleHubTasks = remember(todayTasks, upcomingTasks, busyDayFocusMode) {
        val pendingToday = todayTasks.filter { !it.completed }
        val base = when {
            busyDayFocusMode -> pendingToday
            todayTasks.isNotEmpty() -> todayTasks
            else -> upcomingTasks
        }
        base.take(5)
    }
    val showingTodayHeader = todayTasks.isNotEmpty() || busyDayFocusMode

    // Shopping, Mural & Water status pills
    val muralItems = remember(household.muralItems) {
        household.muralItems.ifEmpty {
            com.example.data.OmniBackupAndMigrationManager.loadFamilyMuralItems(context)
        }
    }
    val pendingShoppingCount = remember(muralItems) {
        muralItems.count { !it.isNote && !it.category.equals("Recados", ignoreCase = true) && !it.done }
    }
    val activeMuralNotes = remember(muralItems) {
        filterActiveHubRecados(muralItems)
    }
    val urgentNotesCount = remember(activeMuralNotes) {
        activeMuralNotes.count { it.importanceLevel == MuralImportanceLevel.MUITO_IMPORTANTE }
    }
    val waterTracker = remember(healthState.trackers) {
        healthState.trackers.firstOrNull { tracker ->
            tracker.id.contains("water", ignoreCase = true) ||
                tracker.id.contains("agua", ignoreCase = true) ||
                tracker.title.contains("água", ignoreCase = true) ||
                tracker.title.contains("agua", ignoreCase = true)
        }
    }
    val waterCurrent = waterTracker?.let { healthState.progressForTracker(todayIso, it.id) } ?: 0

    // Health active summary for diabetes strip
    val latestGlucose = remember(healthState.glucoseRecords) {
        healthState.glucoseRecords.firstOrNull()
    }
    val latestInsulinBanner = remember(healthState.insulinRecords, activeMemberBadge) {
        healthState.formatLatestInsulinBanner(activeMemberBadge.userId, activeMemberBadge.displayName)
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("family_hub_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Compact Top Controls (Month + Dia Corrido + Member filters only if multi-member) + Collapsible Search
        item(key = "hub_slim_top_controls") {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    contentPadding = PaddingValues(horizontal = 2.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // Month Selector Pill
                    item(key = "hub_top_month_selector") {
                        Surface(
                            shape = organicButtonShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp)
                            ) {
                                IconButton(
                                    onClick = { onShiftMonth(-1) },
                                    modifier = Modifier
                                        .size(30.dp)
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
                                        .size(30.dp)
                                        .testTag("next_month_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                        contentDescription = "Próximo mês"
                                    )
                                }
                            }
                        }
                    }

                    // Discrete "Dia Corrido / Foco" Toggle Pill
                    item(key = "hub_top_busy_day_pill") {
                        Surface(
                            shape = organicButtonShape,
                            color = if (busyDayFocusMode) {
                                ExpenseCoral.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f)
                            },
                            border = BorderStroke(
                                width = if (busyDayFocusMode) 1.dp else 0.75.dp,
                                color = if (busyDayFocusMode) ExpenseCoral else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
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
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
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
                                    text = if (busyDayFocusMode) "Foco Ativo" else "Dia Corrido",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (busyDayFocusMode) ExpenseCoral else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    // Multi-member filter pills (hidden in Solo mode)
                    if (isMultiMemberFamily) {
                        item(key = "hub_member_filter_all") {
                            Surface(
                                shape = organicButtonShape,
                                color = if (selectedMemberColorFilter == null) hubAccentColor.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.50f),
                                border = BorderStroke(
                                    width = if (selectedMemberColorFilter == null) 1.dp else 0.75.dp,
                                    color = if (selectedMemberColorFilter == null) hubAccentColor else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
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
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                                )
                            }
                        }

                        items(
                            items = memberColorOptions,
                            key = { "hub_member_opt_${it.label}_${it.colorHex}" }
                        ) { option ->
                            val isSelected = selectedMemberColorFilter == option.colorHex
                            val memberCol = Color(option.colorHex.toInt())
                            Surface(
                                shape = organicButtonShape,
                                color = if (isSelected) memberCol.copy(alpha = 0.20f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                border = BorderStroke(
                                    width = if (isSelected) 1.5.dp else 0.75.dp,
                                    color = if (isSelected) memberCol else memberCol.copy(alpha = 0.45f)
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
                }

                // Collapsible Search Bar toggled from top header Search icon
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
                                        text = "🔍 Resultados ($totalResults)",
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
                                            text = "📅 ${t.title} (${DateCalendarUtils.formatEpochDayPt(t.dateEpochDay)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable { onOpenAgendaScreen() }
                                        )
                                    }
                                    matchedTx.forEach { tx ->
                                        Text(
                                            text = "💳 ${tx.title} • ${formatCurrencyBrl(tx.amountBrl, hideFinanceValues)}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable { onOpenFinanceScreen(0) }
                                        )
                                    }
                                    matchedMural.forEach { m ->
                                        Text(
                                            text = if (m.isNote) "📌 ${m.title}" else "🛒 ${m.title} (${m.category})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            modifier = Modifier.clickable {
                                                if (m.isNote) onOpenFamilyMuralScreen() else onOpenShoppingListScreen()
                                            }
                                        )
                                    }
                                    matchedGlucose.forEach { g ->
                                        Text(
                                            text = "🩸 ${g.valueMgDl} mg/dL (${g.slot} • ${g.dateIso})",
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

        // 2. FILEIRA HORIZONTAL DE PÍLULAS DE STATUS NO TOPO (Compras | Recados | Água)
        item(key = "hub_status_pills_row") {
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("hub_status_pills_row"),
                contentPadding = PaddingValues(horizontal = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                // Pill 1: Compras
                item(key = "pill_shopping") {
                    HubQuickStatusPill(
                        text = "🛒 $pendingShoppingCount Compras",
                        accentColor = Color(customizationConfig.diaryColorHex.toInt()),
                        highlighted = false,
                        onClick = onOpenShoppingListScreen,
                        testTag = "hub_pill_shopping"
                    )
                }

                // Pill 2: Recado (0) — abre bottom sheet rápido de recados na hora
                item(key = "pill_notes") {
                    val hasUrgent = urgentNotesCount > 0
                    HubQuickStatusPill(
                        text = formatHubRecadoPillLabel(activeMuralNotes.size),
                        accentColor = if (hasUrgent) ExpenseCoral else hubAccentColor,
                        highlighted = hasUrgent || activeMuralNotes.isNotEmpty(),
                        onClick = { showHubRecadosBottomSheet = true },
                        testTag = "hub_pill_notes"
                    )
                }

                // Pill 3: Água (somente se tracker de Água estiver ativo; toque rápido soma +1)
                if (waterTracker != null) {
                    item(key = "pill_water") {
                        val waterDone = waterCurrent >= waterTracker.targetValue
                        HubQuickStatusPill(
                            text = "💧 $waterCurrent/${waterTracker.targetValue}",
                            accentColor = if (waterDone) IncomeEmerald else healthAccentColor,
                            highlighted = waterDone,
                            onClick = {
                                onIncrementHealthTracker(todayIso, waterTracker.id, waterTracker.stepValue)
                                val nextVal = waterCurrent + waterTracker.stepValue
                                triggerFeedback("💧 Água: $nextVal/${waterTracker.targetValue} ${waterTracker.unit}")
                            },
                            testTag = "hub_pill_water"
                        )
                    }
                }
            }
        }

        // 3. MENSAGEM DIÁRIA LEVE E DISCRETA (máx 2 linhas sem moldura pesada)
        if (customizationConfig.threeShiftQuotesEnabled && diaryState != null && !busyDayFocusMode) {
            item(key = "hub_daily_quote_strip") {
                val shift = diaryState.activeShift
                val quoteAccent = Color(customizationConfig.diaryColorHex.toInt())
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.28f))
                        .clickable { onOpenDiaryScreen() }
                        .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
                        .testTag("shift_motivational_quote_card"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "${shift.emoji} ${diaryState.currentShiftQuote}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onNextShiftQuote,
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("btn_next_shift_quote")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Refresh,
                            contentDescription = "Outra mensagem",
                            tint = quoteAccent,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }

        // 4. CARD RESUMO FINANCEIRO OPCIONAL NO HUB (1 card limpo em destaque, tnum, olho de privacidade)
        if (customizationConfig.isHubFinanceVisible()) {
            item(key = "hub_finance_hero_card") {
                val nextBill = pendingSubscriptions.firstOrNull()
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable { onOpenFinanceScreen(0) }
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
                        .padding(horizontal = 18.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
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
                                text = "Saldo em Contas",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            IconButton(
                                onClick = onToggleFinancePrivacy,
                                modifier = Modifier
                                    .size(32.dp)
                                    .testTag("hub_toggle_finance_privacy_btn")
                            ) {
                                Icon(
                                    imageVector = if (hideFinanceValues) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (hideFinanceValues) "Mostrar valores financeiros" else "Ocultar valores financeiros",
                                    tint = financeAccentColor,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = financeAccentColor.copy(alpha = 0.14f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable { onOpenNewTransactionDialog() }
                                .testTag("hub_quick_add_transaction_btn")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = "Novo lançamento",
                                    tint = financeAccentColor,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = "Lançar",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = financeAccentColor,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }

                    if (hasMixedFinanceScopes) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            listOf(
                                "ALL" to "Tudo",
                                PrivacyScope.FAMILY to "Família",
                                PrivacyScope.PERSONAL to "Só Meu"
                            ).forEach { (key, label) ->
                                val selected = hubFinanceScope == key
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = if (selected) {
                                        financeAccentColor.copy(alpha = 0.16f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                                    },
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { hubFinanceScope = key }
                                        .testTag("hub_finance_scope_$key")
                                ) {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                        color = if (selected) financeAccentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }

                    Text(
                        text = formatCurrencyBrl(totalAccountsBalanceBrl, hideFinanceValues),
                        style = MaterialTheme.typography.headlineMedium.copy(
                            fontFeatureSettings = "tnum"
                        ),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (totalAccountsBalanceBrl >= 0) IncomeEmerald else ExpenseCoral,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Livre do mês",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatCurrencyBrl(realFreeMonthlyBalanceBrl, hideFinanceValues),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (realFreeMonthlyBalanceBrl >= 0) IncomeEmerald else ExpenseCoral,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.End
                        ) {
                            Text(
                                text = "Gastos do mês",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = formatCurrencyBrl(totalExpensesBrl, hideFinanceValues),
                                style = MaterialTheme.typography.titleSmall.copy(
                                    fontFeatureSettings = "tnum"
                                ),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    if (nextBill != null) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onOpenFinanceScreen(2) }
                                .padding(top = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Próxima fixa: Dia ${nextBill.dueDayOfMonth} • ${nextBill.title}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = formatCurrencyBrl(nextBill.amountBrl, hideFinanceValues),
                                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = financeAccentColor,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
            }
        }

        // 5. AGENDA DE HOJE / PRÓXIMOS COMPROMISSOS (lista limpa direto no fundo com divisores finos)
        item(key = "hub_today_agenda_section") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("smartwatch_widget_tasks"),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (showingTodayHeader) "Agenda de Hoje" else "Próximos Compromissos",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        if (busyDayFocusMode) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = ExpenseCoral.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Foco",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = ExpenseCoral,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        TextButton(
                            onClick = onOpenAgendaScreen,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp),
                            modifier = Modifier.testTag("hub_open_agenda_btn")
                        ) {
                            Text(
                                text = "Ver Agenda",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = agendaAccentColor,
                                maxLines = 1,
                                softWrap = false
                            )
                            Spacer(modifier = Modifier.width(2.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                tint = agendaAccentColor,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        IconButton(
                            onClick = onOpenNewTaskDialog,
                            modifier = Modifier
                                .size(36.dp)
                                .testTag("quick_add_task_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Add,
                                contentDescription = "Nova tarefa",
                                tint = agendaAccentColor
                            )
                        }
                    }
                }

                if (visibleHubTasks.isEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onOpenNewTaskDialog() }
                            .padding(vertical = 12.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = if (busyDayFocusMode) {
                                "Sem pendências para hoje."
                            } else {
                                "Nenhum compromisso pendente."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "+ Novo",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = agendaAccentColor
                        )
                    }
                } else {
                    Column(modifier = Modifier.fillMaxWidth()) {
                        visibleHubTasks.forEachIndexed { index, task ->
                            val taskColor = if (task.assignedMemberColorHex != 0L) {
                                Color(task.assignedMemberColorHex.toInt())
                            } else {
                                agendaAccentColor
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .minimumInteractiveComponentSize()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onToggleTask(task) }
                                    .padding(vertical = 10.dp, horizontal = 2.dp)
                                    .testTag("hub_quick_task_${task.id}"),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = if (task.completed) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                                    contentDescription = if (task.completed) "Reabrir tarefa" else "Concluir tarefa",
                                    tint = if (task.completed) IncomeEmerald else taskColor,
                                    modifier = Modifier.size(22.dp)
                                )

                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = task.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = if (task.completed) FontWeight.Normal else FontWeight.SemiBold,
                                        color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    val timeStr = if (task.alarmEnabled || task.alarmHour > 0 || task.alarmMinute > 0) {
                                        DateCalendarUtils.formatTime(task.alarmHour.toInt(), task.alarmMinute.toInt())
                                    } else {
                                        ""
                                    }
                                    val dateStr = if (task.dateEpochDay != todayEpoch) {
                                        DateCalendarUtils.formatEpochDayPt(task.dateEpochDay)
                                    } else {
                                        ""
                                    }
                                    val metaParts = buildList {
                                        if (timeStr.isNotBlank()) add(timeStr)
                                        if (dateStr.isNotBlank()) add(dateStr)
                                        if (isMultiMemberFamily && task.assignedMemberName.isNotBlank()) add(task.assignedMemberName)
                                        if (task.location.isNotBlank()) add(task.location)
                                    }
                                    if (metaParts.isNotEmpty()) {
                                        Text(
                                            text = metaParts.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }

                                if (task.location.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = agendaAccentColor.copy(alpha = 0.12f),
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(50))
                                            .clickable {
                                                val mapQuery = task.location
                                                runCatching {
                                                    val mapUri = Uri.parse("geo:0,0?q=${Uri.encode(mapQuery)}")
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, mapUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }.onFailure {
                                                    val webUri = Uri.parse("https://www.google.com/maps/search/?api=1&query=${Uri.encode(mapQuery)}")
                                                    context.startActivity(
                                                        Intent(Intent.ACTION_VIEW, webUri).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                                    )
                                                }
                                            }
                                            .testTag("hub_open_google_maps_btn")
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Map,
                                                contentDescription = "Abrir no Google Maps",
                                                tint = agendaAccentColor,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Text(
                                                text = "Mapa",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = agendaAccentColor,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }
                                }
                            }
                            if (index < visibleHubTasks.lastIndex) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // 6. BLOCOS DE SAÚDE ATIVOS (OCULTOS 100% SE DESATIVADOS PELO MEMBRO)
        if (customizationConfig.pregnancyEnabled) {
            item(key = "hub_bento_pregnancy_dpp") {
                val effectiveDppDate = household.pregnancyDppDate.ifBlank { customizationConfig.pregnancyDppDate }
                val effectiveComparisonMode = household.pregnancyComparisonMode.ifBlank {
                    customizationConfig.pregnancyComparisonMode.ifBlank { "Todos" }
                }
                val effectiveBabyName = customizationConfig.babyName.ifBlank { household.babyName }
                val effectiveBabyGender = customizationConfig.babyGender.ifBlank { household.babyGender.ifBlank { "SURPRESA" } }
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

        if (customizationConfig.diabetesEnabled) {
            item(key = "hub_compact_diabetes_strip") {
                Surface(
                    shape = RoundedCornerShape(cardRadius),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onOpenHealthScreen() }
                        .testTag("smartwatch_widget_health")
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = latestGlucose?.let {
                                        "🩸 ${it.valueMgDl} mg/dL • ${it.slot} (${it.timeHHmm})"
                                    } ?: "🩸 Glicemia & Insulina",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "💉 $latestInsulinBanner",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = "Abrir Saúde",
                                tint = healthAccentColor,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    hubPreselectedSlot = DiabetesSlotCatalog.JEJUM
                                    showHubGlucoseModal = true
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hub_expanded_add_glucose_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.WaterDrop,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "+ Medir",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                            FilledTonalButton(
                                onClick = { showHubInsulinModal = true },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("hub_expanded_add_insulin_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Medication,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "+ Insulina",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        }
                    }
                }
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

    if (showHubGlucoseModal && healthRepo != null) {
        AddGlucoseRecordDialog(
            initialEpochDay = todayEpoch,
            initialSlot = hubPreselectedSlot,
            memberName = activeMemberBadge.displayName,
            onDismiss = { showHubGlucoseModal = false },
            onSave = { dateEpochDay, timeHHmm, slot, mgDl, notes, privacyScope, autoStart1hTimer ->
                healthRepo.addGlucoseRecord(
                    dateEpochDay = dateEpochDay,
                    timeHHmm = timeHHmm,
                    slot = slot,
                    valueMgDl = mgDl,
                    notes = notes,
                    privacyScope = privacyScope,
                    memberId = activeMemberBadge.userId,
                    memberName = activeMemberBadge.displayName
                )
                healthRepo.dismissPostMealTimerAlert()
                if (autoStart1hTimer) {
                    val targetPostSlot = DiabetesSlotCatalog.postMealSlotForPreMeal(slot)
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
            activeMember = activeMemberBadge,
            familyMembers = officialMembers.ifEmpty { listOf(activeMemberBadge) },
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

    if (showHubRecadosBottomSheet) {
        HubRecadosQuickBottomSheet(
            activeNotes = activeMuralNotes,
            accentColor = hubAccentColor,
            onAddRecado = { title, importanceLevel ->
                onAddQuickMuralNote(title, importanceLevel)
                triggerFeedback("📌 Recado adicionado!")
            },
            onCompleteRecado = { noteId ->
                onToggleMuralItem(noteId)
                triggerFeedback("✅ Recado concluído!")
            },
            onDeleteRecado = { noteId ->
                onDeleteMuralItem(noteId)
                triggerFeedback("🗑️ Recado removido.")
            },
            onDismiss = { showHubRecadosBottomSheet = false }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubRecadosQuickBottomSheet(
    activeNotes: List<FamilyMuralItem>,
    accentColor: Color,
    onAddRecado: (title: String, importanceLevel: String) -> Unit,
    onCompleteRecado: (String) -> Unit,
    onDeleteRecado: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newRecadoText by remember { mutableStateOf("") }
    var selectedImportance by remember { mutableStateOf(MuralImportanceLevel.NORMAL) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp)
                .testTag("hub_recados_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📌 Recados da Família (${activeNotes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Visualize, conclua ou adicione um recado rápido na hora",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("hub_recados_sheet_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fechar recados"
                    )
                }
            }

            // Formulário rápido de novo recado
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newRecadoText,
                    onValueChange = { newRecadoText = it },
                    placeholder = { Text("Escreva um novo recado...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_recado_input")
                )
                Button(
                    onClick = {
                        val clean = newRecadoText.trim()
                        if (clean.isNotBlank()) {
                            onAddRecado(clean, selectedImportance)
                            newRecadoText = ""
                            selectedImportance = MuralImportanceLevel.NORMAL
                        }
                    },
                    enabled = newRecadoText.trim().isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("hub_recado_add_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Adicionar", fontWeight = FontWeight.Bold)
                }
            }

            // Nível de importância rápido
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    MuralImportanceLevel.NORMAL to "Normal",
                    MuralImportanceLevel.IMPORTANTE to "⚠️ Importante",
                    MuralImportanceLevel.MUITO_IMPORTANTE to "🚨 Urgente"
                ).forEach { (levelKey, label) ->
                    FilterChip(
                        selected = selectedImportance == levelKey,
                        onClick = { selectedImportance = levelKey },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selectedImportance == levelKey) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("hub_recado_importance_$levelKey")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            if (activeNotes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hub_recados_empty_state")
                ) {
                    Text(
                        text = "Nenhum recado ativo no momento. Digite acima para deixar um recado para a casa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height((activeNotes.size * 72).coerceIn(110, 320).dp)
                        .testTag("hub_recados_active_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activeNotes, key = { it.id }) { note ->
                        val isUrgent = note.importanceLevel == MuralImportanceLevel.MUITO_IMPORTANTE
                        val isImportant = note.importanceLevel == MuralImportanceLevel.IMPORTANTE
                        val noteAccent = when {
                            isUrgent -> ExpenseCoral
                            isImportant -> Color(0xFFD97706)
                            else -> accentColor
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                width = if (isUrgent) 1.dp else 0.5.dp,
                                color = if (isUrgent) ExpenseCoral.copy(alpha = 0.6f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hub_recado_item_${note.id}")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                IconButton(
                                    onClick = { onCompleteRecado(note.id) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("hub_recado_complete_${note.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = "Concluir recado",
                                        tint = IncomeEmerald,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = note.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    val metaParts = buildList {
                                        if (isUrgent) add("🚨 Urgente")
                                        else if (isImportant) add("⚠️ Importante")
                                        if (note.addedBy.isNotBlank()) add("por ${note.addedBy}")
                                    }
                                    if (metaParts.isNotEmpty()) {
                                        Text(
                                            text = metaParts.joinToString(" • "),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = noteAccent
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { onDeleteRecado(note.id) },
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("hub_recado_delete_${note.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = "Remover recado",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp)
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

@Composable
private fun HubQuickStatusPill(
    text: String,
    accentColor: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (highlighted) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (highlighted) 1.dp else 0.75.dp,
            color = if (highlighted) accentColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        tonalElevation = if (highlighted) 0.dp else 1.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlighted) accentColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
        )
    }
}
