package com.example.widget

import android.os.Bundle
import android.view.WindowManager
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import com.example.alarm.AlarmScheduler
import com.example.data.AuraFirestoreRepository
import com.example.data.BankAccountCatalog
import com.example.data.CustomizationRepository
import com.example.data.DateCalendarUtils
import com.example.data.DiabetesSlotCatalog
import com.example.data.HealthRepository
import com.example.data.InsulinSiteCatalog
import com.example.data.LocalOfflineStore
import com.example.data.MuralImportanceLevel
import com.example.data.OmniBackupAndMigrationManager
import com.example.data.PrivacyScope
import com.example.data.formatCurrencyBrl
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/**
 * Compact floating translucent Dialog Activity launched directly from Home Screen Widgets:
 * - MODE_GLUCOSE: Quick glycemia log with 6 official period chips + optional 1h timer.
 * - MODE_INSULIN: Quick insulin dose log with type presets & automatic injection-site rotation.
 * - MODE_NEW_TASK: Quick Agenda task creation synced to Firestore & AlarmScheduler.
 * - MODE_NEW_EXPENSE: Quick expense log against real BankAccounts synced to Firestore.
 * - MODE_FAMILY_MURAL: Quick Shopping item or pinned Family Mural note synced to Firestore.
 */
class QuickGlucoseWidgetDialogActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.setSoftInputMode(
            WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_VISIBLE or
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
        )

        val dialogMode = intent?.getStringExtra(EXTRA_DIALOG_MODE) ?: MODE_GLUCOSE
        val initialSlot = DiabetesSlotCatalog.normalizeSlot(
            intent?.getStringExtra(EXTRA_PRESELECTED_SLOT) ?: DiabetesSlotCatalog.JEJUM
        )

        val appContext = applicationContext
        val healthRepo = HealthRepository(appContext)
        val localStore = LocalOfflineStore(appContext)
        val cloudRepo = AuraFirestoreRepository(appContext)
        val customizationConfig = CustomizationRepository(appContext).configFlow.value
        val household = localStore.householdFlow.value
        val loggedMember = localStore.resolveLoggedMemberBadge()

        val rawMembers = household.membersWithAssignedColors(
            fallbackProfileName = customizationConfig.profileName.takeUnless {
                it.equals("Você", ignoreCase = true)
            } ?: loggedMember.displayName,
            fallbackProfileColorHex = customizationConfig.profileColorHex
        ).filter { it.displayName.isNotBlank() && !it.displayName.equals("Você", ignoreCase = true) }

        val familyMembers = rawMembers.ifEmpty { listOf(loggedMember) }
        val defaultMember = familyMembers.firstOrNull {
            it.userId == loggedMember.userId ||
                it.displayName.equals(loggedMember.displayName, ignoreCase = true)
        } ?: familyMembers.first()

        val houseId = localStore.userProfileFlow.value.householdId
            .ifBlank { household.householdId }
            .ifBlank { AuraFirestoreRepository.OFFICIAL_HOUSEHOLD_ID }

        val lastInsulin = healthRepo.stateFlow.value.latestInsulinForMember(
            activeMemberId = defaultMember.userId,
            activeMemberName = defaultMember.displayName
        ) ?: healthRepo.stateFlow.value.insulinRecords.firstOrNull()
        val suggestedSite = InsulinSiteCatalog.suggestNextSite(lastInsulin?.site)

        setContent {
            val isDark = androidx.compose.foundation.isSystemInDarkTheme()
            val scheme = if (isDark) darkColorScheme() else lightColorScheme()
            var isSaving by remember { mutableStateOf(false) }

            MaterialTheme(colorScheme = scheme) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(MaterialTheme.colorScheme.scrim.copy(alpha = 0.45f))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            if (!isSaving) finish()
                        }
                        .padding(horizontal = 18.dp, vertical = 20.dp),
                    contentAlignment = Alignment.Center
                ) {
                    when (dialogMode) {
                        MODE_INSULIN -> {
                            QuickInsulinFloatingCard(
                                familyMembers = familyMembers,
                                defaultMember = defaultMember,
                                suggestedSite = suggestedSite,
                                lastInsulinType = lastInsulin?.insulinType,
                                isSaving = isSaving,
                                onDismiss = { finish() },
                                onSaveInsulin = { insulinType, doseUnits, site, notes, memberId, memberName ->
                                    isSaving = true
                                    healthRepo.addInsulinRecord(
                                        dateEpochDay = DateCalendarUtils.todayEpochDay(),
                                        timeHHmm = DateCalendarUtils.currentTimeHHmm(),
                                        insulinType = insulinType,
                                        doseUnits = doseUnits,
                                        site = site,
                                        notes = notes,
                                        memberId = memberId,
                                        memberName = memberName
                                    )
                                    OmniHomeWidgetProvider.requestUpdate(appContext)
                                    Toast.makeText(
                                        appContext,
                                        "💉 ${insulinType.substringBefore(" (")} $doseUnits UI ($site • $memberName) salvo!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    finish()
                                }
                            )
                        }

                        MODE_NEW_TASK -> {
                            QuickNewTaskFloatingCard(
                                familyMembers = familyMembers,
                                isSaving = isSaving,
                                onDismiss = { finish() },
                                onSaveTask = { title, dateEpochDay, hour, minute, alarmEnabled, category, assignee ->
                                    isSaving = true
                                    lifecycleScope.launch {
                                        val assignedId = assignee?.userId.orEmpty()
                                        val assignedName = assignee?.displayName ?: "Família"
                                        val assignedColor = assignee?.colorHex ?: loggedMember.colorHex
                                        val assignedEmoji = assignee?.avatarEmoji ?: "🌿"

                                        val result = withContext(Dispatchers.IO) {
                                            val res = cloudRepo.addTask(
                                                householdId = houseId,
                                                title = title,
                                                notes = "",
                                                category = category,
                                                priority = "MEDIUM",
                                                dateEpochDay = dateEpochDay,
                                                alarmHour = hour,
                                                alarmMinute = minute,
                                                alarmEnabled = alarmEnabled,
                                                privacyScope = PrivacyScope.FAMILY,
                                                assignedMemberId = assignedId,
                                                assignedMemberName = assignedName,
                                                assignedMemberColorHex = assignedColor,
                                                assignedMemberEmoji = assignedEmoji,
                                                createdByName = loggedMember.displayName,
                                                createdByColorHex = loggedMember.colorHex
                                            )
                                            val taskId = res.getOrNull()
                                            if (!taskId.isNullOrBlank() && alarmEnabled) {
                                                AlarmScheduler.scheduleTaskAlarm(
                                                    context = appContext,
                                                    taskId = taskId,
                                                    title = title,
                                                    category = category,
                                                    dateEpochDay = dateEpochDay,
                                                    hour = hour,
                                                    minute = minute
                                                )
                                            }
                                            if (res.isSuccess && FirebaseAuth.getInstance().currentUser != null) {
                                                runCatching {
                                                    cloudRepo.pullFullHouseholdSnapshotToLocal(
                                                        householdId = houseId,
                                                        profile = localStore.userProfileFlow.value
                                                    )
                                                }
                                            }
                                            res
                                        }
                                        OmniHomeWidgetProvider.requestUpdate(appContext)
                                        if (result.isSuccess) {
                                            Toast.makeText(
                                                appContext,
                                                "📅 Tarefa '$title' salva na Agenda!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            finish()
                                        } else {
                                            isSaving = false
                                            Toast.makeText(
                                                appContext,
                                                result.exceptionOrNull()?.message ?: "Erro ao salvar tarefa.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            )
                        }

                        MODE_NEW_EXPENSE -> {
                            val currentUid = FirebaseAuth.getInstance().currentUser?.uid
                                ?: localStore.userProfileFlow.value.uid.ifBlank { localStore.userProfileFlow.value.userId }
                            val computedWidgetAccounts = remember(household.bankAccounts, localStore.transactionsFlow.value, currentUid) {
                                val visibleAccs = com.example.data.FinanceScopeResolver.filterVisibleAccounts(
                                    household.bankAccounts,
                                    currentUid
                                )
                                val visibleTxs = com.example.data.FinanceScopeResolver.filterVisibleTransactions(
                                    transactions = localStore.transactionsFlow.value,
                                    accounts = household.bankAccounts,
                                    currentUserId = currentUid
                                )
                                BankAccountCatalog.calculateCurrentBalances(
                                    accounts = visibleAccs,
                                    transactions = visibleTxs,
                                    currentYearMonth = DateCalendarUtils.currentYearMonth()
                                )
                            }
                            val hideWidgetBalances = remember {
                                OmniBackupAndMigrationManager.isWidgetFinanceBalanceHidden(appContext)
                            }
                            QuickNewExpenseFloatingCard(
                                bankAccounts = computedWidgetAccounts,
                                familyMembers = familyMembers,
                                defaultMember = defaultMember,
                                isSaving = isSaving,
                                hideBalances = hideWidgetBalances,
                                onDismiss = { finish() },
                                onSaveExpense = { amountBrl, title, category, account, paidByMember, schedulePending ->
                                    isSaving = true
                                    lifecycleScope.launch {
                                        val bucket = when (category) {
                                            "Lazer" -> "WANTS"
                                            "Outros" -> "WANTS"
                                            else -> "NEEDS"
                                        }
                                        val resolvedScope = com.example.data.FinanceScopeResolver.resolveTransactionScope(
                                            requestedScope = PrivacyScope.FAMILY,
                                            accountId = account?.id.orEmpty(),
                                            destinationAccountId = "",
                                            accounts = household.bankAccounts
                                        )
                                        val result = withContext(Dispatchers.IO) {
                                            val res = cloudRepo.addTransaction(
                                                householdId = houseId,
                                                title = title,
                                                amountOriginal = amountBrl,
                                                currency = "BRL",
                                                exchangeRateToBrl = 1.0,
                                                type = "EXPENSE",
                                                budgetBucket = bucket,
                                                category = category,
                                                dateEpochDay = DateCalendarUtils.todayEpochDay(),
                                                createdByName = loggedMember.displayName,
                                                createdByColorHex = loggedMember.colorHex,
                                                createdByEmoji = loggedMember.avatarEmoji,
                                                privacyScope = resolvedScope,
                                                responsibleMemberId = paidByMember.userId,
                                                responsibleMemberName = paidByMember.displayName,
                                                responsibleMemberColorHex = paidByMember.colorHex,
                                                responsibleMemberEmoji = paidByMember.avatarEmoji,
                                                generateCalendarTask = schedulePending,
                                                accountId = account?.id.orEmpty(),
                                                accountName = account?.name.orEmpty(),
                                                isCreditCard = false,
                                                isPaid = !schedulePending,
                                                knownAccounts = household.bankAccounts
                                            )
                                            if (res.isSuccess && FirebaseAuth.getInstance().currentUser != null) {
                                                runCatching {
                                                    cloudRepo.pullFullHouseholdSnapshotToLocal(
                                                        householdId = houseId,
                                                        profile = localStore.userProfileFlow.value
                                                    )
                                                }
                                            }
                                            res
                                        }
                                        OmniHomeWidgetProvider.requestUpdate(appContext)
                                        if (result.isSuccess) {
                                            val accountNote = account?.let { " em ${it.name}" }.orEmpty()
                                            Toast.makeText(
                                                appContext,
                                                "💳 ${formatCurrencyBrl(amountBrl)}$accountNote registrado!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            finish()
                                        } else {
                                            isSaving = false
                                            Toast.makeText(
                                                appContext,
                                                result.exceptionOrNull()?.message ?: "Erro ao registrar gasto.",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                        }
                                    }
                                }
                            )
                        }

                        MODE_FAMILY_MURAL -> {
                            QuickFamilyMuralFloatingCard(
                                author = defaultMember,
                                isSaving = isSaving,
                                onDismiss = { finish() },
                                onSaveItem = { title, isNote, category, importanceLevel, pinned, dueDateBr, dueTimeHHmm, alarmEnabled, authorName, authorColorHex ->
                                    isSaving = true
                                    lifecycleScope.launch {
                                        val added = withContext(Dispatchers.IO) {
                                            val item = OmniBackupAndMigrationManager.addFamilyMuralItem(
                                                context = appContext,
                                                title = title,
                                                category = category,
                                                addedBy = authorName,
                                                addedByColorHex = authorColorHex,
                                                pinned = pinned,
                                                isNote = isNote,
                                                importanceLevel = importanceLevel,
                                                dueDateBr = dueDateBr,
                                                dueTimeHHmm = dueTimeHHmm,
                                                alarmEnabled = alarmEnabled
                                            )
                                            if (item != null && item.isNote && item.alarmEnabled && item.dueDateBr.isNotBlank()) {
                                                AlarmScheduler.scheduleMuralNoteAlarm(
                                                    context = appContext,
                                                    noteId = item.id,
                                                    title = item.title,
                                                    importanceLabel = MuralImportanceLevel.labelPt(item.importanceLevel),
                                                    dueDateBr = item.dueDateBr,
                                                    dueTimeHHmm = item.dueTimeHHmm.ifBlank { "09:00" }
                                                )
                                            }
                                            if (item != null && FirebaseAuth.getInstance().currentUser != null) {
                                                val allItems = OmniBackupAndMigrationManager.getFamilyMuralItems(appContext)
                                                runCatching {
                                                    cloudRepo.syncHouseholdMuralItems(houseId, allItems)
                                                }
                                            }
                                            item
                                        }
                                        OmniHomeWidgetProvider.requestUpdate(appContext)
                                        if (added != null) {
                                            val label = if (isNote) "Mural da Família" else "Lista da Família"
                                            Toast.makeText(
                                                appContext,
                                                "✓ '$title' adicionado em $label!",
                                                Toast.LENGTH_SHORT
                                            ).show()
                                            finish()
                                        } else {
                                            isSaving = false
                                        }
                                    }
                                }
                            )
                        }

                        else -> {
                            QuickGlucoseFloatingCard(
                                initialSlot = initialSlot,
                                familyMembers = familyMembers,
                                defaultMember = defaultMember,
                                isSaving = isSaving,
                                onDismiss = { finish() },
                                onSaveGlucose = { mgDl, slot, contextTag, notes, memberId, memberName, start1hTimer ->
                                    isSaving = true
                                    healthRepo.addGlucoseRecord(
                                        dateEpochDay = DateCalendarUtils.todayEpochDay(),
                                        timeHHmm = DateCalendarUtils.currentTimeHHmm(),
                                        slot = slot,
                                        valueMgDl = mgDl,
                                        contextTag = contextTag,
                                        notes = notes,
                                        privacyScope = PrivacyScope.FAMILY,
                                        memberId = memberId,
                                        memberName = memberName
                                    )
                                    healthRepo.dismissPostMealTimerAlert()
                                    if (start1hTimer) {
                                        val postSlot = DiabetesSlotCatalog.postMealSlotForPreMeal(slot)
                                        healthRepo.startPostMealTimer(postSlot, 3600)
                                        AlarmScheduler.schedulePostMealGlucoseAlarm(
                                            context = appContext,
                                            triggerAtMillis = System.currentTimeMillis() + 3600_000L,
                                            mealLabel = postSlot
                                        )
                                    }
                                    OmniHomeWidgetProvider.requestUpdate(appContext)
                                    Toast.makeText(
                                        appContext,
                                        "🩸 $mgDl mg/dL ($slot • $memberName) salvo!",
                                        Toast.LENGTH_SHORT
                                    ).show()
                                    finish()
                                }
                            )
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_DIALOG_MODE = "extra_omni_widget_dialog_mode"
        const val EXTRA_PRESELECTED_SLOT = "extra_omni_widget_preselected_slot"
        const val MODE_GLUCOSE = "GLUCOSE"
        const val MODE_INSULIN = "INSULIN"
        const val MODE_NEW_TASK = "NEW_TASK"
        const val MODE_NEW_EXPENSE = "NEW_EXPENSE"
        const val MODE_FAMILY_MURAL = "FAMILY_MURAL"
    }
}
