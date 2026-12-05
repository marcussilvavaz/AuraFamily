package com.example.viewmodel

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.alarm.AlarmScheduler
import com.example.data.AuraFirestoreRepository
import com.example.data.BankAccount
import com.example.data.DateCalendarUtils
import com.example.data.DividendDestinationMode
import com.example.data.DividendStatus
import com.example.data.FamilyMemberBadge
import com.example.data.FinanceScopeResolver
import com.example.data.FinanceTransaction
import com.example.data.HealthRepository
import com.example.data.Household
import com.example.data.InvestmentAsset
import com.example.data.InvestmentClass
import com.example.data.InvestmentDividendRecord
import com.example.data.InvestmentMarketAndAiService
import com.example.data.LoanRecord
import com.example.data.MedicalDocumentsRepository
import com.example.data.PortfolioMetricsEngine
import com.example.data.PriceHistoryCatalog
import com.example.data.PriceHistoryEntry
import com.example.data.PrivacyScope
import com.example.data.ReceiptExtractedItem
import com.example.data.ReceiptExtractionResult
import com.example.data.SavingsGoal
import com.example.data.ShoppingCategoryCatalog
import com.example.data.ShoppingPriceQuote
import com.example.data.SubscriptionBill
import com.example.data.SubtaskItem
import com.example.data.TaskItem
import com.example.data.TaskRecurrence
import com.example.data.UiState
import com.example.data.UserProfile
import com.example.data.formatCurrencyBrl
import com.example.data.formatCurrencyOriginal
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.util.UUID

@OptIn(ExperimentalCoroutinesApi::class)
class AuraViewModel(
    private val repository: AuraFirestoreRepository,
    private val currentUserId: String,
    private val initialDisplayName: String?
) : ViewModel() {

    private val _selectedYearMonth = MutableStateFlow(DateCalendarUtils.currentYearMonth())
    val selectedYearMonth: StateFlow<String> = _selectedYearMonth.asStateFlow()

    private val _selectedEpochDay = MutableStateFlow(DateCalendarUtils.todayEpochDay())
    val selectedEpochDay: StateFlow<Long> = _selectedEpochDay.asStateFlow()

    private val _statusBannerMessage = MutableStateFlow<String?>(null)
    val statusBannerMessage: StateFlow<String?> = _statusBannerMessage.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isProfileServerReady = MutableStateFlow(false)
    val isProfileServerReady: StateFlow<Boolean> = _isProfileServerReady.asStateFlow()

    private val _isRestoringFromCloud = MutableStateFlow(true)
    val isRestoringFromCloud: StateFlow<Boolean> = _isRestoringFromCloud.asStateFlow()

    private val _resolvedServerHouseholdId = MutableStateFlow<String?>(null)

    // 1. User Profile StateFlow
    val userProfileState: StateFlow<UiState<UserProfile?>> = repository.observeUserProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = unwrapFirestoreException(error)
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing userProfile", rootError)
            emit(UiState.Error(rootError.message ?: "Erro ao carregar perfil"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val activeHouseholdIdFlow: Flow<String> = combine(
        userProfileState,
        _isProfileServerReady,
        _resolvedServerHouseholdId
    ) { state, isReady, serverHouseId ->
        if (!isReady) {
            null
        } else {
            (state as? UiState.Success)?.data?.householdId?.takeIf { it.isNotBlank() }
                ?: serverHouseId?.takeIf { it.isNotBlank() }
        }
    }
        .filterNotNull()
        .distinctUntilChanged()

    // 2. Household StateFlow
    val householdState: StateFlow<UiState<Household?>> = activeHouseholdIdFlow
        .flatMapLatest { householdId ->
            repository.observeHousehold(householdId)
                .map<Household?, UiState<Household?>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing household", rootError)
                    emit(UiState.Error(rootError.message ?: "Erro ao carregar orçamento familiar"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // 3. Tasks StateFlow
    val tasksState: StateFlow<UiState<List<TaskItem>>> = activeHouseholdIdFlow
        .flatMapLatest { householdId ->
            repository.observeHouseholdTasks(householdId)
                .map<List<TaskItem>, UiState<List<TaskItem>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing tasks", rootError)
                    emit(UiState.Error(rootError.message ?: "Erro ao carregar tarefas"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // 4. Transactions StateFlow
    val transactionsState: StateFlow<UiState<List<FinanceTransaction>>> = activeHouseholdIdFlow
        .flatMapLatest { householdId ->
            repository.observeHouseholdTransactions(householdId)
                .map<List<FinanceTransaction>, UiState<List<FinanceTransaction>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing transactions", rootError)
                    emit(UiState.Error(rootError.message ?: "Erro ao carregar transações"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // 5. Subscriptions & Fixed Bills StateFlow
    val subscriptionsState: StateFlow<UiState<List<SubscriptionBill>>> = activeHouseholdIdFlow
        .flatMapLatest { householdId ->
            repository.observeHouseholdSubscriptions(householdId)
                .map<List<SubscriptionBill>, UiState<List<SubscriptionBill>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing subscriptions", rootError)
                    emit(UiState.Error(rootError.message ?: "Erro ao carregar assinaturas"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // 6. Savings Goals StateFlow
    val savingsGoalsState: StateFlow<UiState<List<SavingsGoal>>> = activeHouseholdIdFlow
        .flatMapLatest { householdId ->
            repository.observeHouseholdSavingsGoals(householdId)
                .map<List<SavingsGoal>, UiState<List<SavingsGoal>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing savings goals", rootError)
                    emit(UiState.Error(rootError.message ?: "Erro ao carregar metas"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // 7. Loans & Financiamentos StateFlow
    val loansState: StateFlow<UiState<List<LoanRecord>>> = activeHouseholdIdFlow
        .flatMapLatest { householdId ->
            repository.observeHouseholdLoans(householdId)
                .map<List<LoanRecord>, UiState<List<LoanRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing loans", rootError)
                    emit(UiState.Error(rootError.message ?: "Erro ao carregar empréstimos"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // 8. Price History ("Memória de Preços" da família) StateFlow
    val priceHistoryState: StateFlow<UiState<List<PriceHistoryEntry>>> = activeHouseholdIdFlow
        .flatMapLatest { householdId ->
            repository.observeHouseholdPriceHistory(householdId)
                .map<List<PriceHistoryEntry>, UiState<List<PriceHistoryEntry>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing price_history", rootError)
                    emit(UiState.Error(rootError.message ?: "Erro ao carregar histórico de preços"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    // 9. Investimentos & Proventos StateFlows
    val investmentsState: StateFlow<UiState<List<InvestmentAsset>>> = activeHouseholdIdFlow
        .flatMapLatest { householdId ->
            repository.observeHouseholdInvestments(householdId)
                .map<List<InvestmentAsset>, UiState<List<InvestmentAsset>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing investments", rootError)
                    emit(UiState.Error(rootError.message ?: "Erro ao carregar carteira de investimentos"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val investmentDividendsState: StateFlow<UiState<List<InvestmentDividendRecord>>> = activeHouseholdIdFlow
        .flatMapLatest { householdId ->
            repository.observeHouseholdInvestmentDividends(householdId)
                .map<List<InvestmentDividendRecord>, UiState<List<InvestmentDividendRecord>>> { UiState.Success(it) }
                .catch { error ->
                    val firestoreError = unwrapFirestoreException(error)
                    if (firestoreError == null && error is CancellationException) throw error
                    val rootError = firestoreError ?: error
                    Log.w(TAG, "Error observing investment_dividends", rootError)
                    emit(UiState.Error(rootError.message ?: "Erro ao carregar proventos"))
                }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _quoteStatusMessage = MutableStateFlow<String?>(null)
    val quoteStatusMessage: StateFlow<String?> = _quoteStatusMessage.asStateFlow()

    private val _isRefreshingQuotes = MutableStateFlow(false)
    val isRefreshingQuotes: StateFlow<Boolean> = _isRefreshingQuotes.asStateFlow()

    init {
        viewModelScope.launch {
            _isRestoringFromCloud.value = true
            val ensured = repository.ensureUserProfileAndHousehold(initialDisplayName).getOrNull()
            val resolvedHouseId = ensured?.householdId?.takeIf { it.isNotBlank() }
            if (!resolvedHouseId.isNullOrBlank()) {
                _resolvedServerHouseholdId.value = resolvedHouseId
            }
            _isProfileServerReady.value = true
            _isRestoringFromCloud.value = false
        }
        viewModelScope.launch {
            activeHouseholdIdFlow.collect { resolvedHouseId ->
                if (resolvedHouseId.isNotBlank()) {
                    _resolvedServerHouseholdId.value = resolvedHouseId
                    val prof = (userProfileState.value as? UiState.Success)?.data
                        ?: UserProfile(id = currentUserId, userId = currentUserId, householdId = resolvedHouseId, displayName = currentUserName())
                    runCatching {
                        repository.pullFullHouseholdSnapshotToLocal(
                            householdId = resolvedHouseId,
                            profile = prof
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            var lastMigrationKey = ""
            combine(householdState, transactionsState) { houseUi, txUi ->
                val house = (houseUi as? UiState.Success)?.data
                val txs = (txUi as? UiState.Success)?.data
                if (house != null && txs != null) house to txs else null
            }.filterNotNull().collect { (house, txs) ->
                val toMigrate = FinanceScopeResolver.findTransactionsNeedingPersonalMigration(
                    transactions = txs,
                    accounts = house.bankAccounts
                )
                if (toMigrate.isNotEmpty()) {
                    val key = "${house.householdId}:${toMigrate.map { it.id }.sorted().joinToString(",")}"
                    if (key != lastMigrationKey) {
                        lastMigrationKey = key
                        runCatching {
                            repository.migrateTransactionsForPersonalAccounts(
                                householdId = house.householdId,
                                accounts = house.bankAccounts,
                                cachedTransactions = txs
                            )
                        }
                    }
                }
            }
        }
    }

    fun clearStatusBanner() {
        _statusBannerMessage.value = null
    }

    fun selectYearMonth(yearMonth: String) {
        _selectedYearMonth.value = yearMonth
        val parts = yearMonth.split("-")
        val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
        val m = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
        val currentSelectedYm = DateCalendarUtils.yearMonthFromEpochDay(_selectedEpochDay.value)
        if (currentSelectedYm != yearMonth) {
            _selectedEpochDay.value = DateCalendarUtils.toEpochDay(y, m, 1)
        }
    }

    fun shiftMonth(delta: Int) {
        val nextYm = DateCalendarUtils.shiftYearMonth(_selectedYearMonth.value, delta)
        selectYearMonth(nextYm)
    }

    fun selectEpochDay(epochDay: Long) {
        _selectedEpochDay.value = epochDay
        val ym = DateCalendarUtils.yearMonthFromEpochDay(epochDay)
        if (ym != _selectedYearMonth.value) {
            _selectedYearMonth.value = ym
        }
    }

    private fun currentHouseholdId(): String {
        val profile = (userProfileState.value as? UiState.Success)?.data
        val loadedHouse = (householdState.value as? UiState.Success)?.data
        return profile?.householdId?.takeIf { it.isNotBlank() }
            ?: loadedHouse?.householdId?.takeIf { it.isNotBlank() }
            ?: _resolvedServerHouseholdId.value?.takeIf { it.isNotBlank() }
            ?: repository.defaultHouseholdIdForUser(currentUserId)
    }

    private fun currentHousehold(): Household? {
        return (householdState.value as? UiState.Success)?.data
    }

    private fun currentUserName(): String {
        val profile = (userProfileState.value as? UiState.Success)?.data
        return profile?.displayName?.takeIf { it.isNotBlank() }
            ?: initialDisplayName?.takeIf { it.isNotBlank() }
            ?: "Família"
    }

    private fun currentMemberColorHex(): Long {
        val profile = (userProfileState.value as? UiState.Success)?.data
        return profile?.memberColorHex?.takeIf { it != 0L } ?: 0xFF0B6E4F
    }

    fun updateUserProfileIdentity(
        displayName: String,
        memberColorHex: Long,
        avatarEmoji: String? = null,
        avatarBase64: String = ""
    ) {
        viewModelScope.launch {
            val cleanName = displayName.trim().let { raw ->
                if (raw.equals("Você", ignoreCase = true) ||
                    raw.equals("Voce", ignoreCase = true) ||
                    raw.equals("VO", ignoreCase = true)
                ) "" else raw
            }.ifBlank { currentUserName() }
            val currentEmoji = avatarEmoji?.takeIf { it.isNotBlank() }
                ?: (userProfileState.value as? UiState.Success)?.data?.avatarEmoji?.ifBlank { "🌿" }
                ?: "🌿"
            val result = repository.updateUserMemberIdentity(
                displayName = cleanName,
                memberColorHex = memberColorHex,
                avatarEmoji = currentEmoji,
                avatarBase64 = avatarBase64
            )
            result.onSuccess {
                _statusBannerMessage.value = "Perfil e cor na agenda atualizados na nuvem!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao atualizar perfil."
            }
        }
    }

    fun updateUserAvatarBase64(avatarBase64: String) {
        viewModelScope.launch {
            val result = repository.updateUserAvatarBase64(
                householdId = currentHouseholdId(),
                currentHousehold = currentHousehold(),
                avatarBase64 = avatarBase64
            )
            result.onSuccess {
                _statusBannerMessage.value = if (avatarBase64.isNotBlank()) {
                    "Foto de perfil sincronizada na nuvem!"
                } else {
                    "Foto de perfil removida."
                }
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao sincronizar foto na nuvem."
            }
        }
    }

    fun forceFullCloudSyncNow(
        context: Context,
        displayNameHint: String = "",
        avatarBase64Hint: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.forceFullCloudSyncNow(
                displayNameHint = displayNameHint.ifBlank { currentUserName() },
                avatarBase64Hint = avatarBase64Hint
            )
            _isBusy.value = false
            result.onSuccess { msg ->
                syncAlarmsWithCurrentTasksAndSubscriptions(context)
                _statusBannerMessage.value = msg
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao sincronizar com o Firestore."
            }
        }
    }

    fun syncAlarmsWithCurrentTasksAndSubscriptions(context: Context) {
        val tasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
        val subs = (subscriptionsState.value as? UiState.Success)?.data.orEmpty()
        val todayEpoch = DateCalendarUtils.todayEpochDay()
        val nowMs = System.currentTimeMillis()
        for (task in tasks) {
            val targetDate = if (task.dateEpochDay >= todayEpoch) task.dateEpochDay else todayEpoch
            val alarmMillis = DateCalendarUtils.epochMillisForAlarm(
                targetDate,
                task.alarmHour.toInt(),
                task.alarmMinute.toInt()
            )
            if (!task.isInbox && task.alarmEnabled && !task.completed &&
                (task.dateEpochDay >= todayEpoch || task.isRecurringOrMultiDay) &&
                alarmMillis > nowMs
            ) {
                AlarmScheduler.scheduleTaskAlarm(
                    context = context,
                    taskId = task.id,
                    title = task.title,
                    category = task.category,
                    dateEpochDay = targetDate,
                    hour = task.alarmHour.toInt(),
                    minute = task.alarmMinute.toInt(),
                    ringtoneCategory = task.ringtoneCategory
                )
            } else {
                AlarmScheduler.cancelTaskAlarm(context, task.id)
            }
        }
        for (sub in subs) {
            if (sub.active) {
                AlarmScheduler.scheduleSubscriptionReminder(
                    context = context,
                    subscriptionId = sub.id,
                    title = sub.title,
                    amountFormatted = formatCurrencyOriginal(sub.amountOriginal, sub.currency),
                    dueDayOfMonth = sub.dueDayOfMonth.toInt(),
                    reminderDaysBefore = sub.reminderDaysBefore.toInt(),
                    ringtoneCategory = sub.ringtoneCategory
                )
            } else {
                AlarmScheduler.cancelSubscriptionReminder(context, sub.id)
            }
        }
    }

    fun setThemeMode(themeMode: String) {
        viewModelScope.launch {
            repository.updateThemeMode(themeMode)
        }
    }

    fun setHouseholdInviteOpen(inviteOpen: Boolean) {
        viewModelScope.launch {
            val houseId = currentHouseholdId()
            val result = repository.updateHouseholdInviteOpen(houseId, inviteOpen)
            result.onSuccess {
                _statusBannerMessage.value = if (inviteOpen) {
                    "Convite aberto! Novos membros podem entrar usando o código $houseId."
                } else {
                    "Convite fechado. Apenas membros atuais podem acessar a família."
                }
            }.onFailure { err ->
                _statusBannerMessage.value = err.message ?: err.localizedMessage ?: "Não foi possível alterar o status do convite."
            }
        }
    }

    fun joinOrCreateHousehold(
        householdCode: String,
        familyName: String,
        isCreatingNewFamily: Boolean = false
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.switchOrJoinHousehold(
                newHouseholdCodeRaw = householdCode,
                familyNameRaw = familyName,
                isCreatingNewFamily = isCreatingNewFamily
            )
            _isBusy.value = false
            result.onSuccess { code ->
                _resolvedServerHouseholdId.value = code
                _statusBannerMessage.value = "Família ativa: ${familyName.ifBlank { "Família Omni" }} • Código: $code"
            }.onFailure { err ->
                _statusBannerMessage.value = err.message
                    ?: err.localizedMessage
                    ?: "Convite fechado ou código inválido. Peça para um membro da família ativar 'Aceitar novos membros' no Perfil."
            }
        }
    }

    fun createNewFamily(familyName: String, customInviteCode: String = "") {
        val generatedCode = customInviteCode.trim().uppercase().takeIf { it.isNotBlank() }
            ?: ("FAM_" + UUID.randomUUID().toString().replace("-", "").take(6).uppercase())
        val cleanName = familyName.trim().ifBlank { "Família Omni" }
        joinOrCreateHousehold(generatedCode, cleanName, isCreatingNewFamily = true)
    }

    fun saveFamilyMember(member: FamilyMemberBadge) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveFamilyMember(
                householdId = currentHouseholdId(),
                currentHousehold = currentHousehold(),
                member = member
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = "Membro \"${member.displayName}\" salvo na família!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao salvar membro da família."
            }
        }
    }

    fun removeFamilyMember(memberUserId: String, memberName: String = "Membro") {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.removeFamilyMember(
                householdId = currentHouseholdId(),
                currentHousehold = currentHousehold(),
                memberUserId = memberUserId
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = "\"$memberName\" removido da família."
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao remover membro."
            }
        }
    }

    fun saveBankAccount(account: BankAccount, context: Context? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.saveBankAccount(
                householdId = currentHouseholdId(),
                currentHousehold = currentHousehold(),
                account = account
            )
            _isBusy.value = false
            result.onSuccess { migratedCount ->
                if (context != null) {
                    AlarmScheduler.scheduleCreditCardClosingAndDueAlarms(context, account)
                }
                _statusBannerMessage.value = if (migratedCount > 0) {
                    "Conta \"${account.name}\" salva • $migratedCount lançamento(s) migrado(s) para Individual 🔒"
                } else {
                    "Conta \"${account.name}\" salva com sucesso!"
                }
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao salvar conta bancária."
            }
        }
    }

    fun deleteBankAccount(accountId: String, accountName: String = "Conta", context: Context? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            if (context != null) {
                AlarmScheduler.cancelCreditCardAlarms(context, accountId)
            }
            val result = repository.deleteBankAccount(
                householdId = currentHouseholdId(),
                currentHousehold = currentHousehold(),
                accountId = accountId
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = "Conta \"$accountName\" removida."
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao remover conta."
            }
        }
    }

    fun saveHouseholdBudgetPlan(
        name: String,
        monthlyIncomeBrl: Double,
        needsPct: Int,
        wantsPct: Int,
        savingsPct: Int
    ) {
        viewModelScope.launch {
            if (needsPct + wantsPct + savingsPct != 100) {
                _statusBannerMessage.value = "A soma das porcentagens deve ser exatamente 100%."
                return@launch
            }
            _isBusy.value = true
            val result = repository.updateHouseholdBudgetPlan(
                householdId = currentHouseholdId(),
                name = name,
                monthlyIncomeBrl = monthlyIncomeBrl,
                needsPct = needsPct,
                wantsPct = wantsPct,
                savingsPct = savingsPct
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = "Plano de economia familiar atualizado!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao atualizar orçamento."
            }
        }
    }

    fun updateHouseholdBaseIncomeOnly(monthlyIncomeBrl: Double) {
        viewModelScope.launch {
            val house = currentHousehold()
            val safeIncome = monthlyIncomeBrl.coerceAtLeast(0.0)
            val needs = (house?.needsPercentage?.toInt() ?: 60).takeIf { it in 0..100 } ?: 60
            val wants = (house?.wantsPercentage?.toInt() ?: 20).takeIf { it in 0..100 } ?: 20
            val savings = (house?.savingsPercentage?.toInt() ?: 20).takeIf { it in 0..100 } ?: 20
            val (finalNeeds, finalWants, finalSavings) = if (needs + wants + savings == 100) {
                Triple(needs, wants, savings)
            } else {
                Triple(60, 20, 20)
            }
            repository.updateHouseholdBudgetPlan(
                householdId = currentHouseholdId(),
                name = house?.name?.ifBlank { "Orçamento Familiar" } ?: "Orçamento Familiar",
                monthlyIncomeBrl = safeIncome,
                needsPct = finalNeeds,
                wantsPct = finalWants,
                savingsPct = finalSavings
            )
        }
    }

    fun createTask(
        context: Context,
        title: String,
        notes: String,
        location: String = "",
        category: String,
        priority: String,
        dateEpochDay: Long,
        endDateEpochDay: Long = 0L,
        alarmHour: Int,
        alarmMinute: Int,
        alarmEnabled: Boolean,
        privacyScope: String = PrivacyScope.FAMILY,
        estimatedCostBrl: Double = 0.0,
        autoCreateExpenseOnComplete: Boolean = false,
        overrideMemberColorHex: Long? = null,
        isEssential: Boolean = (priority == "HIGH"),
        isInbox: Boolean = false,
        durationMinutes: Int = 30,
        iconEmoji: String = "📋",
        taskColorHex: Long? = null,
        recurrence: String = TaskRecurrence.ONCE,
        recurrenceWeekdays: List<Int> = emptyList(),
        subtasks: List<SubtaskItem> = emptyList(),
        ringtoneCategory: String = "APP_DEFAULT"
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val scopeMemberName = if (privacyScope == PrivacyScope.PERSONAL) "Só Meu (${currentUserName()})" else currentUserName()
            val scopeEmoji = if (privacyScope == PrivacyScope.PERSONAL) "🔒" else "🌿"
            val memberColor = overrideMemberColorHex ?: currentMemberColorHex()
            val resolvedTaskColor = taskColorHex ?: memberColor
            val effectiveAlarmEnabled = if (isInbox) false else alarmEnabled
            val safeEndEpoch = if (endDateEpochDay >= dateEpochDay) endDateEpochDay else 0L
            val result = repository.addTask(
                householdId = currentHouseholdId(),
                title = title,
                notes = notes,
                location = location,
                category = category,
                priority = priority,
                dateEpochDay = dateEpochDay,
                endDateEpochDay = safeEndEpoch,
                alarmHour = alarmHour,
                alarmMinute = alarmMinute,
                alarmEnabled = effectiveAlarmEnabled,
                privacyScope = privacyScope,
                assignedMemberName = scopeMemberName,
                assignedMemberColorHex = memberColor,
                assignedMemberEmoji = scopeEmoji,
                createdByName = scopeMemberName,
                createdByColorHex = memberColor,
                estimatedCostBrl = estimatedCostBrl,
                autoCreateExpenseOnComplete = autoCreateExpenseOnComplete,
                isEssential = isEssential,
                isInbox = isInbox,
                durationMinutes = durationMinutes,
                iconEmoji = iconEmoji,
                taskColorHex = resolvedTaskColor,
                recurrence = recurrence,
                recurrenceWeekdays = recurrenceWeekdays,
                subtasks = subtasks,
                ringtoneCategory = ringtoneCategory
            )
            _isBusy.value = false
            result.onSuccess { taskId ->
                if (effectiveAlarmEnabled) {
                    AlarmScheduler.scheduleTaskAlarm(
                        context = context,
                        taskId = taskId,
                        title = title,
                        category = category,
                        dateEpochDay = dateEpochDay,
                        hour = alarmHour,
                        minute = alarmMinute,
                        ringtoneCategory = ringtoneCategory
                    )
                }
                com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
                val scopeBadge = if (privacyScope == PrivacyScope.PERSONAL) "Individual 🔒" else "Família 👨‍👩‍👧‍👦"
                _statusBannerMessage.value = when {
                    isInbox -> "Tarefa ($scopeBadge) salva na Inbox! Toque em '+ Agendar' quando quiser encaixá-la na Linha do Tempo."
                    estimatedCostBrl > 0.0 && autoCreateExpenseOnComplete ->
                        "Tarefa ($scopeBadge) agendada (${DateCalendarUtils.formatTime(alarmHour, alarmMinute)} • ${durationMinutes}m)! Ao concluir, ${formatCurrencyBrl(estimatedCostBrl)} será lançado nas Finanças."
                    effectiveAlarmEnabled ->
                        "Tarefa ($scopeBadge) agendada na Linha do Tempo para ${DateCalendarUtils.formatTime(alarmHour, alarmMinute)} (${durationMinutes}m)!"
                    else ->
                        "Tarefa ($scopeBadge) adicionada à Linha do Tempo!"
                }
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao salvar tarefa."
            }
        }
    }

    fun updateTask(
        context: Context,
        taskId: String,
        title: String,
        notes: String,
        location: String = "",
        category: String,
        priority: String,
        dateEpochDay: Long,
        endDateEpochDay: Long = 0L,
        alarmHour: Int,
        alarmMinute: Int,
        alarmEnabled: Boolean,
        privacyScope: String,
        estimatedCostBrl: Double,
        autoCreateExpenseOnComplete: Boolean,
        isEssential: Boolean,
        isInbox: Boolean,
        durationMinutes: Int,
        iconEmoji: String,
        taskColorHex: Long,
        recurrence: String,
        recurrenceWeekdays: List<Int> = emptyList(),
        subtasks: List<SubtaskItem>,
        ringtoneCategory: String
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val effectiveAlarmEnabled = if (isInbox) false else alarmEnabled
            val safeEndEpoch = if (endDateEpochDay >= dateEpochDay) endDateEpochDay else 0L
            val result = repository.updateTask(
                householdId = currentHouseholdId(),
                taskId = taskId,
                title = title,
                notes = notes,
                location = location,
                category = category,
                priority = priority,
                dateEpochDay = dateEpochDay,
                endDateEpochDay = safeEndEpoch,
                alarmHour = alarmHour,
                alarmMinute = alarmMinute,
                alarmEnabled = effectiveAlarmEnabled,
                privacyScope = privacyScope,
                estimatedCostBrl = estimatedCostBrl,
                autoCreateExpenseOnComplete = autoCreateExpenseOnComplete,
                isEssential = isEssential,
                isInbox = isInbox,
                durationMinutes = durationMinutes,
                iconEmoji = iconEmoji,
                taskColorHex = taskColorHex,
                recurrence = recurrence,
                recurrenceWeekdays = recurrenceWeekdays,
                subtasks = subtasks,
                ringtoneCategory = ringtoneCategory
            )
            _isBusy.value = false
            result.onSuccess {
                if (effectiveAlarmEnabled) {
                    AlarmScheduler.scheduleTaskAlarm(
                        context = context,
                        taskId = taskId,
                        title = title,
                        category = category,
                        dateEpochDay = dateEpochDay,
                        hour = alarmHour,
                        minute = alarmMinute,
                        ringtoneCategory = ringtoneCategory
                    )
                } else {
                    AlarmScheduler.cancelTaskAlarm(context, taskId)
                }
                com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
                _statusBannerMessage.value = "Tarefa \"$title\" atualizada com sucesso!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao atualizar tarefa."
            }
        }
    }

    fun toggleSubtaskDone(task: TaskItem, subtaskId: String) {
        viewModelScope.launch {
            val houseId = task.householdId.ifBlank { currentHouseholdId() }
            repository.toggleSubtaskDone(houseId, task, subtaskId)
        }
    }

    fun scheduleInboxTask(
        context: Context,
        task: TaskItem,
        dateEpochDay: Long,
        alarmHour: Int,
        alarmMinute: Int,
        durationMinutes: Int = task.durationMinutes
    ) {
        viewModelScope.launch {
            val houseId = task.householdId.ifBlank { currentHouseholdId() }
            repository.scheduleInboxTask(
                householdId = houseId,
                taskId = task.id,
                dateEpochDay = dateEpochDay,
                alarmHour = alarmHour,
                alarmMinute = alarmMinute,
                durationMinutes = durationMinutes,
                alarmEnabled = true
            ).onSuccess {
                AlarmScheduler.scheduleTaskAlarm(
                    context = context,
                    taskId = task.id,
                    title = task.title,
                    category = task.category,
                    dateEpochDay = dateEpochDay,
                    hour = alarmHour,
                    minute = alarmMinute,
                    ringtoneCategory = task.ringtoneCategory
                )
                com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
                _statusBannerMessage.value = "\"${task.title}\" movida da Inbox para a Linha do Tempo às ${DateCalendarUtils.formatTime(alarmHour, alarmMinute)}!"
            }
        }
    }

    fun updateSubscriptionRingtone(subscription: SubscriptionBill, ringtoneCategory: String) {
        viewModelScope.launch {
            val houseId = subscription.householdId.ifBlank { currentHouseholdId() }
            repository.updateSubscriptionRingtone(houseId, subscription.id, ringtoneCategory).onSuccess {
                _statusBannerMessage.value = "Som de alerta da conta \"${subscription.title}\" atualizado!"
            }
        }
    }

    fun toggleTaskEssential(task: TaskItem) {
        viewModelScope.launch {
            val houseId = task.householdId.ifBlank { currentHouseholdId() }
            val newStatus = !task.isEssential
            repository.toggleTaskEssential(houseId, task.id, newStatus).onSuccess {
                _statusBannerMessage.value = if (newStatus) {
                    "\"${task.title}\" marcada como Essencial / Inegociável ⭐ (visível no Modo Dia Difícil)."
                } else {
                    "\"${task.title}\" marcada como tarefa flexível."
                }
            }
        }
    }

    fun toggleTaskCompletion(
        context: Context,
        task: TaskItem,
        targetEpochDay: Long = _selectedEpochDay.value
    ) {
        viewModelScope.launch {
            val isCurrentlyDoneOnTargetDate = task.isCompletedOnDate(targetEpochDay)
            val newStatus = !isCurrentlyDoneOnTargetDate
            val targetDateIso = DateCalendarUtils.formatIsoDate(targetEpochDay)
            val houseId = task.householdId.ifBlank { currentHouseholdId() }
            val result = repository.toggleTaskCompleted(
                householdId = houseId,
                taskId = task.id,
                completed = newStatus,
                targetDateIso = targetDateIso,
                completedByUserId = currentUserId,
                completedByName = currentUserName(),
                taskForAutoExpense = task
            )
            result.onSuccess {
                if (newStatus) {
                    if (!task.isRecurringOrMultiDay) {
                        AlarmScheduler.cancelTaskAlarm(context, task.id)
                    }
                    if (task.autoCreateExpenseOnComplete && task.estimatedCostBrl > 0.0 && task.linkedTransactionId.isBlank()) {
                        _statusBannerMessage.value = "Check ✓ em \"${task.title}\"! Pagamento de ${formatCurrencyBrl(task.estimatedCostBrl)} lançado nas Finanças!"
                    } else {
                        val dateSuffix = if (task.isRecurringOrMultiDay) " (${DateCalendarUtils.formatEpochDayPt(targetEpochDay)})" else ""
                        _statusBannerMessage.value = "Tarefa \"${task.title}\" concluída$dateSuffix!"
                    }
                } else if (task.alarmEnabled) {
                    AlarmScheduler.scheduleTaskAlarm(
                        context = context,
                        taskId = task.id,
                        title = task.title,
                        category = task.category,
                        dateEpochDay = targetEpochDay,
                        hour = task.alarmHour.toInt(),
                        minute = task.alarmMinute.toInt(),
                        ringtoneCategory = task.ringtoneCategory
                    )
                }
                com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Não foi possível atualizar a tarefa."
            }
        }
    }

    fun deleteTask(context: Context, task: TaskItem) {
        viewModelScope.launch {
            AlarmScheduler.cancelTaskAlarm(context, task.id)
            val houseId = task.householdId.ifBlank { currentHouseholdId() }
            repository.deleteTask(houseId, task.id).onSuccess {
                com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
                _statusBannerMessage.value = "Tarefa removida."
            }
        }
    }

    fun createTransaction(
        title: String,
        amountOriginal: Double,
        currency: String,
        type: String,
        budgetBucket: String,
        category: String,
        dateEpochDay: Long,
        privacyScope: String = PrivacyScope.FAMILY,
        generateCalendarTask: Boolean = false,
        overrideMemberColorHex: Long? = null,
        accountId: String = "",
        accountName: String = "",
        destinationAccountId: String = "",
        destinationAccountName: String = "",
        isRecurring: Boolean = false,
        isCreditCard: Boolean = false,
        installmentCount: Int = 1,
        isPaid: Boolean = !isCreditCard,
        paymentMethod: String = "",
        digitableLine: String = "",
        pixCode: String = ""
    ) {
        viewModelScope.launch {
            val knownAccounts = currentHousehold()?.bankAccounts.orEmpty()
            val effectiveScope = FinanceScopeResolver.resolveTransactionScope(
                requestedScope = privacyScope,
                accountId = accountId,
                destinationAccountId = destinationAccountId,
                accounts = knownAccounts
            )
            val scopeMemberName = if (effectiveScope == PrivacyScope.PERSONAL) "Só Meu (${currentUserName()})" else currentUserName()
            val scopeEmoji = if (effectiveScope == PrivacyScope.PERSONAL) "🔒" else "🌿"
            val memberColor = overrideMemberColorHex ?: currentMemberColorHex()
            val matchedAcc = knownAccounts.firstOrNull { it.id == accountId }
            val closingDay = (matchedAcc?.closingDay ?: 25).coerceIn(1, 31)
            val (_, _, purchaseDay) = DateCalendarUtils.fromEpochDay(dateEpochDay)
            val shiftedToNextInvoice = (type == "EXPENSE" && isCreditCard && purchaseDay > closingDay)
            _isBusy.value = true
            val result = repository.addTransaction(
                householdId = currentHouseholdId(),
                title = title,
                amountOriginal = amountOriginal,
                currency = "BRL",
                exchangeRateToBrl = 1.0,
                type = type,
                budgetBucket = budgetBucket,
                category = category,
                dateEpochDay = dateEpochDay,
                createdByName = scopeMemberName,
                createdByColorHex = memberColor,
                createdByEmoji = scopeEmoji,
                privacyScope = effectiveScope,
                responsibleMemberName = scopeMemberName,
                responsibleMemberColorHex = memberColor,
                responsibleMemberEmoji = scopeEmoji,
                generateCalendarTask = generateCalendarTask,
                accountId = accountId,
                accountName = accountName,
                destinationAccountId = destinationAccountId,
                destinationAccountName = destinationAccountName,
                isRecurring = isRecurring,
                isCreditCard = isCreditCard,
                installmentCount = installmentCount,
                isPaid = isPaid,
                accountClosingDay = closingDay,
                paymentMethod = paymentMethod,
                digitableLine = digitableLine,
                pixCode = pixCode,
                knownAccounts = knownAccounts
            )
            _isBusy.value = false
            result.onSuccess {
                val scopeBadge = if (effectiveScope == PrivacyScope.PERSONAL) "Individual 🔒" else "Família 👨‍👩‍👧‍👦"
                _statusBannerMessage.value = when {
                    type == "TRANSFER" ->
                        "Transferência ($scopeBadge) de $accountName para $destinationAccountName registrada!"
                    type == "INCOME" ->
                        "Receita ($scopeBadge) creditada na conta $accountName!"
                    isCreditCard && shiftedToNextInvoice ->
                        "Compra após o fechamento (dia $closingDay): lançada na próxima fatura de $accountName (${installmentCount}x)!"
                    isCreditCard ->
                        "Compra no Crédito (${installmentCount}x) lançada na fatura de $accountName e abatida do limite disponível!"
                    generateCalendarTask ->
                        "Despesa ($scopeBadge) debitada de $accountName e criada na Agenda!"
                    else ->
                        "Despesa ($scopeBadge) debitada de $accountName!"
                }
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao registrar lançamento."
            }
        }
    }

    fun batchImportStatementTransactions(
        account: BankAccount,
        items: List<com.example.data.ExtractedStatementItem>,
        privacyScope: String = PrivacyScope.FAMILY,
        overrideMemberColorHex: Long? = null
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            val knownAccounts = currentHousehold()?.bankAccounts.orEmpty().ifEmpty { listOf(account) }
            val effectiveScope = FinanceScopeResolver.resolveTransactionScope(
                requestedScope = privacyScope,
                accountId = account.id,
                destinationAccountId = "",
                accounts = knownAccounts
            )
            val scopeMemberName = if (effectiveScope == PrivacyScope.PERSONAL) "Só Meu (${currentUserName()})" else currentUserName()
            val scopeEmoji = if (effectiveScope == PrivacyScope.PERSONAL) "🔒" else "🌿"
            val memberColor = overrideMemberColorHex ?: currentMemberColorHex()
            val closingDay = account.closingDay.coerceIn(1, 31)
            val isCashAcc = account.isCashOrWallet()
            _isBusy.value = true
            var importedCount = 0
            for (item in items) {
                val effectiveCredit = !isCashAcc && (item.isCreditCard || item.paymentMethod == "CREDIT")
                val effectivePm = when {
                    isCashAcc -> "CASH"
                    effectiveCredit -> "CREDIT"
                    else -> item.paymentMethod.ifBlank { "DEBIT" }
                }
                val res = repository.addTransaction(
                    householdId = currentHouseholdId(),
                    title = item.description,
                    amountOriginal = item.amountBrl,
                    currency = "BRL",
                    exchangeRateToBrl = 1.0,
                    type = item.type,
                    budgetBucket = "NEEDS",
                    category = item.suggestedCategory,
                    dateEpochDay = item.dateEpochDay,
                    createdByName = scopeMemberName,
                    createdByColorHex = memberColor,
                    createdByEmoji = scopeEmoji,
                    privacyScope = effectiveScope,
                    responsibleMemberName = scopeMemberName,
                    responsibleMemberColorHex = memberColor,
                    responsibleMemberEmoji = scopeEmoji,
                    generateCalendarTask = false,
                    accountId = account.id,
                    accountName = account.name,
                    destinationAccountId = "",
                    destinationAccountName = "",
                    isRecurring = false,
                    isCreditCard = effectiveCredit,
                    installmentCount = 1,
                    isPaid = !effectiveCredit,
                    accountClosingDay = closingDay,
                    paymentMethod = effectivePm,
                    digitableLine = "",
                    knownAccounts = knownAccounts
                )
                if (res.isSuccess) importedCount++
            }
            _isBusy.value = false
            _statusBannerMessage.value = "$importedCount lançamento(s) importado(s) com IA para ${account.name}!"
        }
    }

    fun updateTransaction(
        transactionId: String,
        title: String,
        amountOriginal: Double,
        currency: String,
        type: String,
        budgetBucket: String,
        category: String,
        dateEpochDay: Long,
        privacyScope: String,
        accountId: String,
        accountName: String,
        destinationAccountId: String = "",
        destinationAccountName: String = "",
        isRecurring: Boolean = false,
        isCreditCard: Boolean = false,
        isPaid: Boolean = !isCreditCard,
        paymentMethod: String = "",
        digitableLine: String = "",
        pixCode: String = ""
    ) {
        viewModelScope.launch {
            val knownAccounts = currentHousehold()?.bankAccounts.orEmpty()
            val effectiveScope = FinanceScopeResolver.resolveTransactionScope(
                requestedScope = privacyScope,
                accountId = accountId,
                destinationAccountId = destinationAccountId,
                accounts = knownAccounts
            )
            _isBusy.value = true
            val result = repository.updateTransaction(
                householdId = currentHouseholdId(),
                transactionId = transactionId,
                title = title,
                amountOriginal = amountOriginal,
                currency = "BRL",
                exchangeRateToBrl = 1.0,
                type = type,
                budgetBucket = budgetBucket,
                category = category,
                dateEpochDay = dateEpochDay,
                privacyScope = effectiveScope,
                accountId = accountId,
                accountName = accountName,
                destinationAccountId = destinationAccountId,
                destinationAccountName = destinationAccountName,
                isRecurring = isRecurring,
                isCreditCard = isCreditCard,
                isPaid = isPaid,
                paymentMethod = paymentMethod,
                digitableLine = digitableLine,
                pixCode = pixCode,
                knownAccounts = knownAccounts
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = "Lançamento \"$title\" atualizado e saldos recalculados!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao atualizar lançamento."
            }
        }
    }

    fun setCreditTransactionPaid(
        transaction: FinanceTransaction,
        isPaid: Boolean,
        overrideAccountId: String = transaction.accountId,
        overrideAccountName: String = transaction.accountName
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.setCreditTransactionPaid(
                householdId = currentHouseholdId(),
                transactionId = transaction.id,
                isPaid = isPaid,
                accountId = overrideAccountId,
                accountName = overrideAccountName
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = if (isPaid) {
                    "Parcela \"${transaction.title}\" marcada como Paga (descontada de $overrideAccountName)!"
                } else {
                    "Parcela \"${transaction.title}\" marcada como Pendente na Fatura."
                }
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao atualizar status da parcela."
            }
        }
    }

    fun payAllCreditForMonth(
        yearMonth: String,
        accountId: String,
        accountName: String
    ) {
        val allTx = (transactionsState.value as? UiState.Success)?.data.orEmpty()
        val totalOpen = allTx
            .filter {
                it.yearMonth == yearMonth &&
                    it.type == "EXPENSE" &&
                    it.isCreditCard &&
                    !it.isPaid &&
                    (accountId.isBlank() || it.accountId == accountId)
            }
            .sumOf { it.amountBrl }
        if (totalOpen <= 0.009) {
            _statusBannerMessage.value = "Nenhuma parcela de crédito pendente para pagar neste mês."
            return
        }
        payCreditCardInvoice(
            yearMonth = yearMonth,
            cardAccountId = accountId,
            cardAccountName = accountName,
            payingAccountId = accountId,
            payingAccountName = accountName,
            amountBrl = totalOpen
        )
    }

    /**
     * Paga total ou parcialmente a fatura do cartão [cardAccountId] usando o saldo da conta [payingAccountId].
     */
    fun payCreditCardInvoice(
        yearMonth: String,
        cardAccountId: String,
        cardAccountName: String,
        payingAccountId: String,
        payingAccountName: String,
        amountBrl: Double
    ) {
        viewModelScope.launch {
            val allTx = (transactionsState.value as? UiState.Success)?.data.orEmpty()
            _isBusy.value = true
            val res = repository.payCreditCardInvoice(
                householdId = currentHouseholdId(),
                yearMonth = yearMonth,
                cardAccountId = cardAccountId,
                cardAccountName = cardAccountName,
                payingAccountId = payingAccountId,
                payingAccountName = payingAccountName,
                amountBrl = amountBrl,
                allTransactions = allTx,
                createdByName = currentUserName()
            )
            _isBusy.value = false
            res.onSuccess { count ->
                val fmt = String.format(java.util.Locale("pt", "BR"), "R$ %.2f", amountBrl)
                _statusBannerMessage.value = if (count > 0) {
                    "Pagamento de fatura ($fmt) debitado de $payingAccountName e limite de $cardAccountName liberado!"
                } else {
                    "Nenhuma fatura em aberto encontrada para $cardAccountName."
                }
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao registrar pagamento da fatura."
            }
        }
    }

    /**
     * Ajusta diretamente o valor total em aberto da fatura atual do cartão [cardAccount].
     */
    fun adjustCreditInvoiceAmount(
        yearMonth: String,
        cardAccount: BankAccount,
        desiredInvoiceBrl: Double
    ) {
        viewModelScope.launch {
            val allTx = (transactionsState.value as? UiState.Success)?.data.orEmpty()
            _isBusy.value = true
            val res = repository.adjustCreditInvoiceAmount(
                householdId = currentHouseholdId(),
                yearMonth = yearMonth,
                cardAccount = cardAccount,
                desiredInvoiceBrl = desiredInvoiceBrl,
                allTransactions = allTx,
                createdByName = currentUserName()
            )
            _isBusy.value = false
            res.onSuccess {
                _statusBannerMessage.value = "Valor da fatura atual de ${cardAccount.name} atualizado!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao ajustar valor da fatura."
            }
        }
    }

    fun deleteTransaction(transactionId: String) {
        viewModelScope.launch {
            repository.deleteTransaction(currentHouseholdId(), transactionId).onSuccess {
                _statusBannerMessage.value = "Lançamento removido e saldo recalculado."
            }
        }
    }

    suspend fun autoSaveSharedBillReceipt(
        receipt: com.example.data.ExtractedSingleReceipt,
        institutionHint: String = "",
        overrideMemberColorHex: Long? = null
    ): Result<com.example.data.AutoSavedSharedBillSummary> {
        val knownAccounts = currentHousehold()?.bankAccounts.orEmpty()
        val matchedAcc = knownAccounts.firstOrNull { acc ->
            institutionHint.isNotBlank() && (
                acc.name.contains(institutionHint, ignoreCase = true) ||
                    acc.institution.contains(institutionHint, ignoreCase = true)
                )
        } ?: knownAccounts.firstOrNull()
        val targetAccId = matchedAcc?.id.orEmpty()
        val targetAccName = matchedAcc?.name.orEmpty()
        val effectiveScope = FinanceScopeResolver.resolveTransactionScope(
            requestedScope = matchedAcc?.privacyScope ?: PrivacyScope.FAMILY,
            accountId = targetAccId,
            destinationAccountId = "",
            accounts = knownAccounts
        )
        val scopeMemberName = if (effectiveScope == PrivacyScope.PERSONAL) "Só Meu (${currentUserName()})" else currentUserName()
        val scopeEmoji = if (effectiveScope == PrivacyScope.PERSONAL) "🔒" else "🌿"
        val memberColor = overrideMemberColorHex ?: currentMemberColorHex()
        val closingDay = (matchedAcc?.closingDay ?: 25).coerceIn(1, 31)
        val isPendingBill = receipt.transactionType == "EXPENSE" && (receipt.isFutureBoleto || receipt.documentKind == "BOLETO")
        val targetEpochDay = if (isPendingBill && receipt.dueDateEpochDay > 0L) {
            receipt.dueDateEpochDay
        } else {
            receipt.dateEpochDay.takeIf { it > 0L } ?: DateCalendarUtils.todayEpochDay()
        }
        val effectiveCredit = receipt.transactionType == "EXPENSE" && receipt.isCreditCard && !isPendingBill
        val effectivePaid = if (receipt.transactionType == "EXPENSE") {
            !isPendingBill && !effectiveCredit
        } else {
            true
        }
        val existingIds = ((transactionsState.value as? UiState.Success)?.data.orEmpty())
            .map { it.id }
            .toSet()

        _isBusy.value = true
        val res = repository.addTransaction(
            householdId = currentHouseholdId(),
            title = receipt.title.trim(),
            amountOriginal = receipt.amountBrl,
            currency = "BRL",
            exchangeRateToBrl = 1.0,
            type = receipt.transactionType,
            budgetBucket = "NEEDS",
            category = receipt.suggestedCategory.ifBlank { "Contas Fixas" },
            dateEpochDay = targetEpochDay,
            createdByName = scopeMemberName,
            createdByColorHex = memberColor,
            createdByEmoji = scopeEmoji,
            privacyScope = effectiveScope,
            responsibleMemberName = scopeMemberName,
            responsibleMemberColorHex = memberColor,
            responsibleMemberEmoji = scopeEmoji,
            generateCalendarTask = isPendingBill,
            accountId = targetAccId,
            accountName = targetAccName,
            destinationAccountId = "",
            destinationAccountName = "",
            isRecurring = false,
            isCreditCard = effectiveCredit,
            installmentCount = 1,
            isPaid = effectivePaid,
            accountClosingDay = closingDay,
            paymentMethod = receipt.paymentMethod.ifBlank {
                when {
                    isPendingBill -> "BOLETO"
                    effectiveCredit -> "CREDIT"
                    else -> "PIX"
                }
            },
            digitableLine = receipt.digitableLine,
            pixCode = receipt.pixCode,
            knownAccounts = knownAccounts
        )
        _isBusy.value = false

        return res.map {
            val currentList = (transactionsState.value as? UiState.Success)?.data.orEmpty()
            val createdTx = currentList.firstOrNull { it.id !in existingIds }
                ?: currentList.firstOrNull {
                    it.title.equals(receipt.title.trim(), ignoreCase = true) &&
                        kotlin.math.abs(it.amountBrl - receipt.amountBrl) < 0.01 &&
                        it.dateEpochDay == targetEpochDay
                }
            _statusBannerMessage.value = "Salvo automaticamente em Finanças ✓"
            com.example.data.AutoSavedSharedBillSummary(
                transactionId = createdTx?.id.orEmpty(),
                linkedTaskId = createdTx?.linkedTaskId.orEmpty(),
                title = receipt.title.trim(),
                amountBrl = receipt.amountBrl,
                dateEpochDay = targetEpochDay,
                dateBr = DateCalendarUtils.formatEpochDayPt(targetEpochDay),
                category = receipt.suggestedCategory.ifBlank { "Contas Fixas" },
                accountId = targetAccId,
                accountName = targetAccName,
                isPaid = effectivePaid,
                isFutureBoleto = isPendingBill,
                digitableLine = receipt.digitableLine,
                pixCode = receipt.pixCode,
                transactionType = receipt.transactionType,
                privacyScope = effectiveScope,
                paymentMethod = receipt.paymentMethod
            )
        }
    }

    fun undoAutoSavedSharedBill(
        context: Context,
        summary: com.example.data.AutoSavedSharedBillSummary
    ) {
        viewModelScope.launch {
            val houseId = currentHouseholdId()
            if (summary.transactionId.isNotBlank()) {
                repository.deleteTransaction(houseId, summary.transactionId)
            } else {
                val fallbackMatch = ((transactionsState.value as? UiState.Success)?.data.orEmpty())
                    .firstOrNull {
                        it.title.equals(summary.title, ignoreCase = true) &&
                            kotlin.math.abs(it.amountBrl - summary.amountBrl) < 0.01 &&
                            it.dateEpochDay == summary.dateEpochDay
                    }
                if (fallbackMatch != null) {
                    repository.deleteTransaction(houseId, fallbackMatch.id)
                }
            }
            if (summary.linkedTaskId.isNotBlank()) {
                AlarmScheduler.cancelTaskAlarm(context, summary.linkedTaskId)
                repository.deleteTask(houseId, summary.linkedTaskId)
            }
            com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
            _statusBannerMessage.value = "Lançamento automático desfeito."
        }
    }

    fun createSubscriptionBill(
        context: Context,
        title: String,
        amountOriginal: Double,
        currency: String,
        category: String,
        budgetBucket: String,
        dueDayOfMonth: Int,
        reminderDaysBefore: Int,
        autoPostEnabled: Boolean,
        privacyScope: String = PrivacyScope.FAMILY,
        syncDueDayToCalendar: Boolean = true,
        overrideMemberColorHex: Long? = null,
        digitableLine: String = "",
        pixCode: String = ""
    ) {
        viewModelScope.launch {
            val scopeMemberName = if (privacyScope == PrivacyScope.PERSONAL) "Só Meu (${currentUserName()})" else currentUserName()
            val scopeEmoji = if (privacyScope == PrivacyScope.PERSONAL) "🔒" else "🌿"
            val memberColor = overrideMemberColorHex ?: currentMemberColorHex()
            _isBusy.value = true
            val result = repository.addSubscriptionBill(
                householdId = currentHouseholdId(),
                title = title,
                amountOriginal = amountOriginal,
                currency = "BRL",
                exchangeRateToBrl = 1.0,
                category = category,
                budgetBucket = bucketOrDefault(budgetBucket),
                dueDayOfMonth = dueDayOfMonth,
                reminderDaysBefore = reminderDaysBefore,
                autoPostEnabled = autoPostEnabled,
                privacyScope = privacyScope,
                responsibleMemberName = scopeMemberName,
                responsibleMemberColorHex = memberColor,
                responsibleMemberEmoji = scopeEmoji,
                syncDueDayToCalendar = syncDueDayToCalendar,
                targetYearMonth = _selectedYearMonth.value,
                digitableLine = digitableLine,
                pixCode = pixCode
            )
            _isBusy.value = false
            result.onSuccess { subId ->
                AlarmScheduler.scheduleSubscriptionReminder(
                    context = context,
                    subscriptionId = subId,
                    title = title,
                    amountFormatted = formatCurrencyOriginal(amountOriginal, "BRL"),
                    dueDayOfMonth = dueDayOfMonth,
                    reminderDaysBefore = reminderDaysBefore
                )
                val scopeBadge = if (privacyScope == PrivacyScope.PERSONAL) "Individual 🔒" else "Família 👨‍👩‍👧‍👦"
                _statusBannerMessage.value = if (syncDueDayToCalendar) {
                    "Custo mensal ($scopeBadge) cadastrado e tarefa criada na Agenda com sua cor para o dia $dueDayOfMonth!"
                } else {
                    "Assinatura/Conta fixa ($scopeBadge) cadastrada com lembrete recorrente!"
                }
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao salvar conta recorrente."
            }
        }
    }

    fun updateSubscriptionBill(
        context: Context,
        subscriptionId: String,
        title: String,
        amountOriginal: Double,
        currency: String,
        category: String,
        budgetBucket: String,
        dueDayOfMonth: Int,
        reminderDaysBefore: Int,
        autoPostEnabled: Boolean,
        privacyScope: String,
        digitableLine: String = "",
        pixCode: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateSubscriptionBill(
                householdId = currentHouseholdId(),
                subscriptionId = subscriptionId,
                title = title,
                amountOriginal = amountOriginal,
                currency = "BRL",
                exchangeRateToBrl = 1.0,
                category = category,
                budgetBucket = bucketOrDefault(budgetBucket),
                dueDayOfMonth = dueDayOfMonth,
                reminderDaysBefore = reminderDaysBefore,
                autoPostEnabled = autoPostEnabled,
                privacyScope = privacyScope,
                digitableLine = digitableLine,
                pixCode = pixCode
            )
            _isBusy.value = false
            result.onSuccess {
                AlarmScheduler.scheduleSubscriptionReminder(
                    context = context,
                    subscriptionId = subscriptionId,
                    title = title,
                    amountFormatted = formatCurrencyOriginal(amountOriginal, currency),
                    dueDayOfMonth = dueDayOfMonth,
                    reminderDaysBefore = reminderDaysBefore
                )
                _statusBannerMessage.value = "Conta fixa \"$title\" atualizada!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao atualizar assinatura."
            }
        }
    }

    private fun bucketOrDefault(bucket: String): String = bucket.ifBlank { "NEEDS" }

    fun postSingleSubscriptionNow(subscription: SubscriptionBill) {
        viewModelScope.launch {
            _isBusy.value = true
            val ym = _selectedYearMonth.value
            val result = repository.postSubscriptionForMonth(
                subscription = subscription,
                yearMonth = ym,
                createdByName = currentUserName()
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = "\"${subscription.title}\" lançada nas despesas de ${DateCalendarUtils.formatYearMonthDisplay(ym)}!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao lançar assinatura."
            }
        }
    }

    fun autoPostDueSubscriptionsForSelectedMonth() {
        viewModelScope.launch {
            val subs = (subscriptionsState.value as? UiState.Success)?.data.orEmpty()
            val ym = _selectedYearMonth.value
            val pending = subs.filter { it.active && it.autoPostEnabled && it.lastPostedYearMonth != ym }
            if (pending.isEmpty()) {
                _statusBannerMessage.value = "Todas as assinaturas automáticas já foram lançadas em ${DateCalendarUtils.formatYearMonthDisplay(ym)}."
                return@launch
            }
            _isBusy.value = true
            var count = 0
            for (sub in pending) {
                val res = repository.postSubscriptionForMonth(sub, ym, currentUserName())
                if (res.isSuccess) count++
            }
            _isBusy.value = false
            _statusBannerMessage.value = "$count conta(s) fixa(s) lançada(s) automaticamente em ${DateCalendarUtils.formatYearMonthDisplay(ym)}!"
        }
    }

    fun deleteSubscription(subscriptionId: String) {
        viewModelScope.launch {
            repository.deleteSubscriptionBill(currentHouseholdId(), subscriptionId).onSuccess {
                _statusBannerMessage.value = "Assinatura removida."
            }
        }
    }

    fun createSavingsGoal(
        title: String,
        targetAmountBrl: Double,
        currentAmountBrl: Double,
        incomePercentage: Int,
        category: String,
        targetYearMonth: String,
        purposeOrInstitution: String = "",
        linkedAccountId: String = "",
        linkedAccountName: String = "",
        monthlyTargetContributionBrl: Double = 0.0
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.addSavingsGoal(
                householdId = currentHouseholdId(),
                title = title,
                targetAmountBrl = targetAmountBrl,
                currentAmountBrl = currentAmountBrl,
                incomePercentage = incomePercentage,
                category = category,
                targetYearMonth = targetYearMonth,
                purposeOrInstitution = purposeOrInstitution,
                linkedAccountId = linkedAccountId,
                linkedAccountName = linkedAccountName,
                monthlyTargetContributionBrl = monthlyTargetContributionBrl
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = "Meta \"$title\" criada!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao criar meta."
            }
        }
    }

    fun updateSavingsGoal(
        goalId: String,
        title: String,
        targetAmountBrl: Double,
        currentAmountBrl: Double,
        incomePercentage: Int,
        category: String,
        targetYearMonth: String,
        purposeOrInstitution: String = "",
        linkedAccountId: String = "",
        linkedAccountName: String = "",
        monthlyTargetContributionBrl: Double = 0.0
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.updateSavingsGoal(
                householdId = currentHouseholdId(),
                goalId = goalId,
                title = title,
                targetAmountBrl = targetAmountBrl,
                currentAmountBrl = currentAmountBrl,
                incomePercentage = incomePercentage,
                category = category,
                targetYearMonth = targetYearMonth,
                purposeOrInstitution = purposeOrInstitution,
                linkedAccountId = linkedAccountId,
                linkedAccountName = linkedAccountName,
                monthlyTargetContributionBrl = monthlyTargetContributionBrl
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = "Meta \"$title\" atualizada!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao atualizar meta."
            }
        }
    }

    fun contributeToGoal(goal: SavingsGoal, amountBrl: Double, recordInMonthlyExpenses: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.contributeToSavingsGoal(
                goal = goal,
                addedAmountBrl = amountBrl,
                recordAsExpenseInMonth = recordInMonthlyExpenses,
                createdByName = currentUserName()
            )
            _isBusy.value = false
            result.onSuccess {
                _statusBannerMessage.value = "Aporte registrado na meta \"${goal.title}\"!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao registrar aporte."
            }
        }
    }

    fun deleteSavingsGoal(goalId: String) {
        viewModelScope.launch {
            repository.deleteSavingsGoal(currentHouseholdId(), goalId).onSuccess {
                _statusBannerMessage.value = "Meta removida."
            }
        }
    }

    fun addCustomCategory(newCategory: String) {
        viewModelScope.launch {
            val clean = newCategory.trim().take(36)
            if (clean.isEmpty()) return@launch
            val currentList = currentHousehold()?.customCategories.orEmpty()
            val updated = (currentList + clean).distinct()
            repository.saveCustomCategories(currentHouseholdId(), updated).onSuccess {
                _statusBannerMessage.value = "Categoria \"$clean\" sincronizada com toda a família!"
            }
        }
    }

    fun addMuralItem(
        context: Context,
        title: String,
        category: String = "Mercado",
        notes: String = "",
        pinned: Boolean = false,
        isNote: Boolean = false,
        addedBy: String = "",
        addedByColorHex: Long = 0L,
        quantity: String = "1 un",
        importanceLevel: String = com.example.data.MuralImportanceLevel.NORMAL,
        dueDateBr: String = "",
        dueTimeHHmm: String = "",
        alarmEnabled: Boolean = false
    ) {
        viewModelScope.launch {
            val cleanTitle = title.trim()
            if (cleanTitle.isEmpty()) return@launch
            val authorName = addedBy.ifBlank { currentUserName() }
            val authorColor = if (addedByColorHex != 0L) addedByColorHex else currentMemberColorHex()
            val resolvedCategory = when {
                isNote -> "Recados"
                category.isBlank() || category.equals("Compras", ignoreCase = true) -> "Mercado"
                else -> category.trim()
            }
            val added = com.example.data.OmniBackupAndMigrationManager.addFamilyMuralItem(
                context = context,
                title = cleanTitle,
                category = resolvedCategory,
                addedBy = authorName,
                addedByColorHex = authorColor,
                notes = notes,
                pinned = pinned,
                isNote = isNote,
                quantity = quantity.ifBlank { "1 un" },
                importanceLevel = importanceLevel.ifBlank { com.example.data.MuralImportanceLevel.NORMAL },
                dueDateBr = dueDateBr,
                dueTimeHHmm = dueTimeHHmm,
                alarmEnabled = alarmEnabled
            )
            if (added != null && added.isNote && added.alarmEnabled && added.dueDateBr.isNotBlank()) {
                AlarmScheduler.scheduleMuralNoteAlarm(
                    context = context,
                    noteId = added.id,
                    title = added.title,
                    importanceLabel = com.example.data.MuralImportanceLevel.labelPt(added.importanceLevel),
                    dueDateBr = added.dueDateBr,
                    dueTimeHHmm = added.dueTimeHHmm.ifBlank { "09:00" }
                )
            }
            val allItems = com.example.data.OmniBackupAndMigrationManager.getFamilyMuralItems(context)
            repository.syncHouseholdMuralItems(currentHouseholdId(), allItems)
            _statusBannerMessage.value = if (isNote) {
                "Recado adicionado ao Mural da Família (${com.example.data.MuralImportanceLevel.labelPt(importanceLevel)})!"
            } else {
                "\"$cleanTitle\" (${quantity.ifBlank { "1 un" }}) adicionado em $resolvedCategory!"
            }
        }
    }

    fun updateMuralItem(
        context: Context,
        itemId: String,
        transform: (com.example.data.FamilyMuralItem) -> com.example.data.FamilyMuralItem
    ) {
        viewModelScope.launch {
            val updatedList = com.example.data.OmniBackupAndMigrationManager.updateFamilyMuralItem(
                context = context,
                itemId = itemId,
                updatedBy = currentUserName(),
                transform = transform
            )
            val updatedItem = updatedList.firstOrNull { it.id == itemId }
            if (updatedItem != null && updatedItem.isNote) {
                if (updatedItem.alarmEnabled && updatedItem.dueDateBr.isNotBlank() && !updatedItem.completed) {
                    AlarmScheduler.scheduleMuralNoteAlarm(
                        context = context,
                        noteId = updatedItem.id,
                        title = updatedItem.title,
                        importanceLabel = com.example.data.MuralImportanceLevel.labelPt(updatedItem.importanceLevel),
                        dueDateBr = updatedItem.dueDateBr,
                        dueTimeHHmm = updatedItem.dueTimeHHmm.ifBlank { "09:00" }
                    )
                } else {
                    AlarmScheduler.cancelMuralNoteAlarm(context, updatedItem.id)
                }
            }
            repository.syncHouseholdMuralItems(currentHouseholdId(), updatedList)
        }
    }

    fun toggleMuralItem(
        context: Context,
        itemId: String,
        checkedBy: String = "",
        checkedByColorHex: Long = 0L
    ) {
        viewModelScope.launch {
            val updated = com.example.data.OmniBackupAndMigrationManager.toggleFamilyMuralItem(
                context = context,
                itemId = itemId,
                checkedByName = checkedBy.ifBlank { currentUserName() },
                checkedByColorHex = if (checkedByColorHex != 0L) checkedByColorHex else currentMemberColorHex()
            )
            val item = updated.firstOrNull { it.id == itemId }
            if (item != null && item.isNote && item.completed) {
                AlarmScheduler.cancelMuralNoteAlarm(context, item.id)
            }
            repository.syncHouseholdMuralItems(currentHouseholdId(), updated)
        }
    }

    fun togglePinMuralItem(context: Context, itemId: String) {
        viewModelScope.launch {
            val updated = com.example.data.OmniBackupAndMigrationManager.togglePinMuralItem(
                context = context,
                itemId = itemId,
                updatedByName = currentUserName()
            )
            repository.syncHouseholdMuralItems(currentHouseholdId(), updated)
        }
    }

    fun clearCompletedMuralItems(context: Context, categoryFilter: String? = null) {
        viewModelScope.launch {
            val updated = com.example.data.OmniBackupAndMigrationManager.clearCompletedMuralItems(context, categoryFilter)
            repository.syncHouseholdMuralItems(currentHouseholdId(), updated)
            _statusBannerMessage.value = "Itens comprados limpos da lista!"
        }
    }

    fun deleteMuralItem(context: Context, itemId: String) {
        viewModelScope.launch {
            AlarmScheduler.cancelMuralNoteAlarm(context, itemId)
            val updated = com.example.data.OmniBackupAndMigrationManager.deleteFamilyMuralItem(context, itemId)
            repository.syncHouseholdMuralItems(currentHouseholdId(), updated)
        }
    }

    fun updatePriceSearchCity(
        context: Context,
        city: String,
        showConfirmationBanner: Boolean = true
    ) {
        viewModelScope.launch {
            val cleanCity = city.trim().take(80).ifBlank { "Rio de Janeiro - RJ" }
            com.example.data.CustomizationRepository(context).updatePriceSearchCity(cleanCity)
            val res = repository.updateHouseholdPriceSearchCity(currentHouseholdId(), cleanCity)
            if (showConfirmationBanner) {
                res.onSuccess {
                    _statusBannerMessage.value = "Região de pesquisa de preços atualizada: $it"
                }
            }
        }
    }

    fun applyShoppingQuotes(
        context: Context,
        quotesByItemId: Map<String, ShoppingPriceQuote>,
        summaryBanner: String? = null
    ) {
        if (quotesByItemId.isEmpty()) return
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val currentList = com.example.data.OmniBackupAndMigrationManager.getFamilyMuralItems(context)
            val updated = currentList.map { item ->
                val q = quotesByItemId[item.id]
                if (q != null && q.quotedPriceBrl > 0.0) {
                    item.copy(
                        quotedPriceBrl = q.quotedPriceBrl,
                        quotedStoreName = q.storeName.take(80),
                        quotedAtEpochMs = now,
                        quotedUrl = q.offerUrl.take(500),
                        updatedAtEpochMs = now,
                        updatedBy = currentUserName()
                    )
                } else {
                    item
                }
            }
            com.example.data.OmniBackupAndMigrationManager.saveFamilyMuralItems(context, updated, notifyWidgets = false)
            repository.syncHouseholdMuralItems(currentHouseholdId(), updated)
            if (!summaryBanner.isNullOrBlank()) {
                _statusBannerMessage.value = summaryBanner
            }
        }
    }

    fun markShoppingItemWithPaidPrice(
        context: Context,
        itemId: String,
        markCompleted: Boolean,
        unitPricePaidBrl: Double?,
        storeName: String,
        checkedBy: String = "",
        checkedByColorHex: Long = 0L
    ) {
        viewModelScope.launch {
            val now = System.currentTimeMillis()
            val todayEpoch = DateCalendarUtils.todayEpochDay()
            val todayBr = DateCalendarUtils.formatEpochDayPt(todayEpoch)
            val resolverName = checkedBy.ifBlank { currentUserName() }
            val resolverColor = if (checkedByColorHex != 0L) checkedByColorHex else currentMemberColorHex()
            val cleanPrice = unitPricePaidBrl?.takeIf { !it.isNaN() && it > 0.0 }
                ?.let { Math.round(it * 100.0) / 100.0 } ?: 0.0
            val cleanStore = storeName.trim().take(80)

            var targetItemTitle = ""
            val updatedList = com.example.data.OmniBackupAndMigrationManager.updateFamilyMuralItem(
                context = context,
                itemId = itemId,
                updatedBy = resolverName
            ) { item ->
                targetItemTitle = item.title
                item.copy(
                    completed = markCompleted,
                    checkedBy = if (markCompleted) resolverName else "",
                    checkedByColorHex = if (markCompleted) resolverColor else 0L,
                    paidUnitPriceBrl = if (cleanPrice > 0.0) cleanPrice else item.paidUnitPriceBrl,
                    paidStoreName = if (cleanPrice > 0.0 && cleanStore.isNotBlank()) cleanStore else item.paidStoreName,
                    paidAtEpochMs = if (cleanPrice > 0.0) now else item.paidAtEpochMs
                )
            }
            repository.syncHouseholdMuralItems(currentHouseholdId(), updatedList)

            if (cleanPrice > 0.0 && targetItemTitle.isNotBlank()) {
                val entry = PriceHistoryEntry(
                    id = "ph_" + UUID.randomUUID().toString().take(8),
                    householdId = currentHouseholdId(),
                    userId = currentUserId,
                    normalizedProduct = PriceHistoryCatalog.normalizeProductKey(targetItemTitle),
                    productName = targetItemTitle,
                    unitPriceBrl = cleanPrice,
                    storeName = cleanStore.ifBlank { "Compra rápida" },
                    dateEpochDay = todayEpoch,
                    dateBr = todayBr,
                    createdAtMillis = now
                )
                repository.savePriceHistoryEntry(currentHouseholdId(), entry)
                _statusBannerMessage.value = "Preço salvo: $targetItemTitle por ${formatCurrencyBrl(cleanPrice)}!"
            }
        }
    }

    fun deletePriceHistoryEntry(entryId: String) {
        if (entryId.isBlank()) return
        viewModelScope.launch {
            repository.deletePriceHistoryEntry(currentHouseholdId(), entryId).onSuccess {
                _statusBannerMessage.value = "Registro removido do histórico de preços."
            }
        }
    }

    fun applyFiscalReceiptImport(
        context: Context,
        receipt: ReceiptExtractionResult,
        selectedItems: List<ReceiptExtractedItem>,
        saveToPriceHistory: Boolean,
        checkMatchingShoppingItems: Boolean,
        createFinanceExpense: Boolean,
        targetAccount: BankAccount?
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val houseId = currentHouseholdId()
            val now = System.currentTimeMillis()
            val cleanStore = receipt.storeName.trim().ifBlank { "Mercado" }.take(80)
            val epochDay = if (receipt.dateEpochDay > 0L) receipt.dateEpochDay else DateCalendarUtils.todayEpochDay()
            val dateBr = DateCalendarUtils.formatEpochDayPt(epochDay)
            var savedPricesCount = 0
            var checkedShoppingCount = 0
            var financeAdded = false

            if (saveToPriceHistory && selectedItems.isNotEmpty()) {
                val entries = selectedItems.mapNotNull { item ->
                    val name = item.productName.trim()
                    if (name.isBlank() || item.unitPriceBrl <= 0.0) return@mapNotNull null
                    PriceHistoryEntry(
                        id = "ph_" + UUID.randomUUID().toString().take(8),
                        householdId = houseId,
                        userId = currentUserId,
                        normalizedProduct = PriceHistoryCatalog.normalizeProductKey(name),
                        productName = name,
                        unitPriceBrl = Math.round(item.unitPriceBrl * 100.0) / 100.0,
                        storeName = cleanStore,
                        dateEpochDay = epochDay,
                        dateBr = dateBr,
                        createdAtMillis = now
                    )
                }
                if (entries.isNotEmpty()) {
                    repository.savePriceHistoryBatch(houseId, entries).onSuccess {
                        savedPricesCount = it.size
                    }
                }
            }

            if (checkMatchingShoppingItems && selectedItems.isNotEmpty()) {
                val currentMural = com.example.data.OmniBackupAndMigrationManager.getFamilyMuralItems(context)
                val updatedMural = currentMural.map { mural ->
                    if (mural.isNote || mural.completed) {
                        mural
                    } else {
                        val match = selectedItems.firstOrNull { rc ->
                            PriceHistoryCatalog.doProductNamesMatch(mural.title, rc.productName)
                        }
                        if (match != null) {
                            checkedShoppingCount++
                            mural.copy(
                                completed = true,
                                checkedBy = currentUserName(),
                                checkedByColorHex = currentMemberColorHex(),
                                paidUnitPriceBrl = match.unitPriceBrl,
                                paidStoreName = cleanStore,
                                paidAtEpochMs = now,
                                updatedAtEpochMs = now,
                                updatedBy = currentUserName()
                            )
                        } else {
                            mural
                        }
                    }
                }
                if (checkedShoppingCount > 0) {
                    com.example.data.OmniBackupAndMigrationManager.saveFamilyMuralItems(context, updatedMural, notifyWidgets = false)
                    repository.syncHouseholdMuralItems(houseId, updatedMural)
                }
            }

            if (createFinanceExpense && receipt.totalAmountBrl > 0.0) {
                val knownAccounts = currentHousehold()?.bankAccounts.orEmpty()
                val visibleAccounts = FinanceScopeResolver.filterVisibleAccounts(knownAccounts, currentUserId)
                val resolvedAccount = targetAccount
                    ?: visibleAccounts.firstOrNull { it.privacyScope != PrivacyScope.PERSONAL }
                    ?: visibleAccounts.firstOrNull()
                val resolvedScope = FinanceScopeResolver.resolveTransactionScope(
                    requestedScope = PrivacyScope.FAMILY,
                    accountId = resolvedAccount?.id.orEmpty(),
                    destinationAccountId = "",
                    accounts = knownAccounts
                )
                val isCard = (resolvedAccount?.creditLimitBrl ?: 0.0) > 0.0
                val userEmoji = (userProfileState.value as? UiState.Success)?.data?.avatarEmoji?.ifBlank { "🌿" } ?: "🌿"
                val txRes = repository.addTransaction(
                    householdId = houseId,
                    title = "Compra: $cleanStore",
                    amountOriginal = receipt.totalAmountBrl,
                    currency = "BRL",
                    exchangeRateToBrl = 1.0,
                    type = "EXPENSE",
                    budgetBucket = "NEEDS",
                    category = "Mercado",
                    dateEpochDay = epochDay,
                    createdByName = currentUserName(),
                    createdByColorHex = currentMemberColorHex(),
                    createdByEmoji = userEmoji,
                    privacyScope = resolvedScope,
                    responsibleMemberId = currentUserId,
                    responsibleMemberName = currentUserName(),
                    responsibleMemberColorHex = currentMemberColorHex(),
                    responsibleMemberEmoji = userEmoji,
                    accountId = resolvedAccount?.id ?: "",
                    accountName = resolvedAccount?.name ?: "Conta Padrão",
                    isCreditCard = isCard,
                    installmentCount = 1,
                    isPaid = !isCard,
                    knownAccounts = knownAccounts
                )
                financeAdded = txRes.isSuccess
            }

            _isBusy.value = false
            val parts = mutableListOf<String>()
            if (savedPricesCount > 0) parts.add("$savedPricesCount preço(s) salvo(s)")
            if (checkedShoppingCount > 0) parts.add("$checkedShoppingCount item(ns) marcado(s)")
            if (financeAdded) parts.add("${formatCurrencyBrl(receipt.totalAmountBrl)} lançado em Finanças")
            _statusBannerMessage.value = if (parts.isNotEmpty()) {
                "Cupom ($cleanStore): ${parts.joinToString(" • ")}!"
            } else {
                "Cupom ($cleanStore) revisado."
            }
        }
    }

    fun showStatusMessage(message: String) {
        if (message.isNotBlank()) {
            _statusBannerMessage.value = message
        }
    }

    fun updateHouseholdPregnancyConfig(
        dppDate: String,
        comparisonMode: String,
        babyName: String? = null,
        babyGender: String? = null,
        showConfirmationBanner: Boolean = false
    ) {
        viewModelScope.launch {
            val result = repository.updateHouseholdPregnancyConfig(
                householdId = currentHouseholdId(),
                dppDate = dppDate,
                comparisonMode = comparisonMode,
                babyName = babyName,
                babyGender = babyGender
            )
            if (showConfirmationBanner) {
                result.onSuccess {
                    _statusBannerMessage.value = "DPP e dados da gestação sincronizados com a família!"
                }
            }
        }
    }

    fun updateHouseholdBabyIdentity(
        babyName: String,
        babyGender: String,
        showConfirmationBanner: Boolean = false
    ) {
        viewModelScope.launch {
            val result = repository.updateHouseholdBabyIdentity(
                householdId = currentHouseholdId(),
                babyName = babyName,
                babyGender = babyGender
            )
            if (showConfirmationBanner) {
                result.onSuccess {
                    _statusBannerMessage.value = "Nome e sexo do bebê sincronizados com toda a família!"
                }
            }
        }
    }

    fun updateHouseholdGeminiApiKey(
        geminiApiKey: String,
        showConfirmationBanner: Boolean = true
    ) {
        viewModelScope.launch {
            val result = repository.updateHouseholdGeminiApiKey(
                householdId = currentHouseholdId(),
                geminiApiKey = geminiApiKey
            )
            if (showConfirmationBanner) {
                result.onSuccess {
                    _statusBannerMessage.value = if (geminiApiKey.isNotBlank()) {
                        "Chave API Gemini salva e sincronizada com a família!"
                    } else {
                        "Chave API Gemini removida."
                    }
                }
            }
        }
    }

    fun syncMemberHealthSettingsToCloud(settings: Map<String, Boolean>) {
        viewModelScope.launch {
            repository.updateMemberHealthSettings(
                householdId = currentHouseholdId(),
                currentHousehold = currentHousehold(),
                memberUid = currentUserId,
                settings = settings
            )
        }
    }

    fun syncMemberThemeProfilesToCloud(themePayload: Map<String, Any>) {
        viewModelScope.launch {
            repository.updateMemberThemeProfiles(
                householdId = currentHouseholdId(),
                memberUid = currentUserId,
                themePayload = themePayload
            )
        }
    }

    fun scheduleOrUpdateMedicalOrderTask(
        context: Context,
        docTitle: String,
        memberName: String,
        memberId: String,
        dateEpochDay: Long,
        alarmHour: Int,
        alarmMinute: Int,
        location: String,
        notes: String,
        existingLinkedTaskId: String = "",
        onTaskLinked: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val houseId = currentHouseholdId()
            val house = currentHousehold()
            val matchedMember = house?.members?.firstOrNull {
                (memberId.isNotBlank() && it.userId == memberId) ||
                    it.displayName.equals(memberName, ignoreCase = true)
            }
            val memberColor = matchedMember?.colorHex?.takeIf { it != 0L } ?: currentMemberColorHex()
            val memberEmoji = matchedMember?.avatarEmoji?.ifBlank { "🩺" } ?: "🩺"
            val taskTitle = "🩺 Exame: ${docTitle.trim()} (${memberName.ifBlank { currentUserName() }})"
            val allTasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
            val existingTask = if (existingLinkedTaskId.isNotBlank()) {
                allTasks.firstOrNull { it.id == existingLinkedTaskId }
            } else null

            if (existingTask != null) {
                val updateRes = repository.updateTask(
                    householdId = houseId,
                    taskId = existingTask.id,
                    title = taskTitle,
                    notes = notes,
                    location = location,
                    category = "Saúde",
                    priority = "HIGH",
                    dateEpochDay = dateEpochDay,
                    endDateEpochDay = 0L,
                    alarmHour = alarmHour,
                    alarmMinute = alarmMinute,
                    alarmEnabled = true,
                    privacyScope = PrivacyScope.FAMILY,
                    estimatedCostBrl = existingTask.estimatedCostBrl,
                    autoCreateExpenseOnComplete = existingTask.autoCreateExpenseOnComplete,
                    isEssential = true,
                    isInbox = false,
                    durationMinutes = 45,
                    iconEmoji = "🩺",
                    taskColorHex = memberColor,
                    recurrence = TaskRecurrence.ONCE,
                    recurrenceWeekdays = emptyList(),
                    subtasks = existingTask.subtasks,
                    ringtoneCategory = "SAUDE"
                )
                updateRes.onSuccess {
                    AlarmScheduler.scheduleTaskAlarm(
                        context = context,
                        taskId = existingTask.id,
                        title = taskTitle,
                        category = "Saúde",
                        dateEpochDay = dateEpochDay,
                        hour = alarmHour,
                        minute = alarmMinute,
                        ringtoneCategory = "SAUDE"
                    )
                    com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
                    onTaskLinked(existingTask.id)
                    _statusBannerMessage.value = "Agendamento atualizado na Agenda da Família para ${DateCalendarUtils.formatEpochDayPt(dateEpochDay)} às ${DateCalendarUtils.formatTime(alarmHour, alarmMinute)}!"
                }
            } else {
                val addRes = repository.addTask(
                    householdId = houseId,
                    title = taskTitle,
                    notes = notes,
                    location = location,
                    category = "Saúde",
                    priority = "HIGH",
                    dateEpochDay = dateEpochDay,
                    endDateEpochDay = 0L,
                    alarmHour = alarmHour,
                    alarmMinute = alarmMinute,
                    alarmEnabled = true,
                    privacyScope = PrivacyScope.FAMILY,
                    assignedMemberId = matchedMember?.userId ?: memberId.ifBlank { currentUserId },
                    assignedMemberName = memberName.ifBlank { currentUserName() },
                    assignedMemberColorHex = memberColor,
                    assignedMemberEmoji = memberEmoji,
                    createdByName = currentUserName(),
                    createdByColorHex = currentMemberColorHex(),
                    isEssential = true,
                    isInbox = false,
                    durationMinutes = 45,
                    iconEmoji = "🩺",
                    taskColorHex = memberColor,
                    recurrence = TaskRecurrence.ONCE,
                    ringtoneCategory = "SAUDE"
                )
                addRes.onSuccess { newTaskId ->
                    AlarmScheduler.scheduleTaskAlarm(
                        context = context,
                        taskId = newTaskId,
                        title = taskTitle,
                        category = "Saúde",
                        dateEpochDay = dateEpochDay,
                        hour = alarmHour,
                        minute = alarmMinute,
                        ringtoneCategory = "SAUDE"
                    )
                    com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
                    onTaskLinked(newTaskId)
                    _statusBannerMessage.value = "Exame agendado na Agenda da Família para ${DateCalendarUtils.formatEpochDayPt(dateEpochDay)} às ${DateCalendarUtils.formatTime(alarmHour, alarmMinute)}!"
                }
            }
        }
    }

    fun setLinkedMedicalOrderTaskCompleted(
        context: Context,
        linkedTaskId: String,
        completed: Boolean
    ) {
        if (linkedTaskId.isBlank()) return
        viewModelScope.launch {
            val allTasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
            val task = allTasks.firstOrNull { it.id == linkedTaskId }
            val houseId = task?.householdId?.ifBlank { currentHouseholdId() } ?: currentHouseholdId()
            val targetEpoch = task?.dateEpochDay ?: DateCalendarUtils.todayEpochDay()
            repository.toggleTaskCompleted(
                householdId = houseId,
                taskId = linkedTaskId,
                completed = completed,
                targetDateIso = DateCalendarUtils.formatIsoDate(targetEpoch),
                completedByUserId = currentUserId,
                completedByName = currentUserName(),
                taskForAutoExpense = null
            ).onSuccess {
                if (completed) {
                    AlarmScheduler.cancelTaskAlarm(context, linkedTaskId)
                }
                com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
            }
        }
    }

    fun deleteLinkedMedicalOrderTask(
        context: Context,
        linkedTaskId: String
    ) {
        if (linkedTaskId.isBlank()) return
        viewModelScope.launch {
            AlarmScheduler.cancelTaskAlarm(context, linkedTaskId)
            repository.deleteTask(currentHouseholdId(), linkedTaskId).onSuccess {
                com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
            }
        }
    }

    fun refreshMorningSummarySchedule(
        context: Context,
        enabled: Boolean,
        hour: Int,
        minute: Int
    ) {
        if (!enabled) {
            AlarmScheduler.cancelMorningSummary(context)
            return
        }
        val todayEpoch = DateCalendarUtils.todayEpochDay()
        val (_, _, todayDayOfMonth) = DateCalendarUtils.fromEpochDay(todayEpoch)
        val tasksToday = (tasksState.value as? UiState.Success)?.data.orEmpty()
            .count { !it.isInbox && it.occursOnEpochDay(todayEpoch) && !it.isCompletedOnDate(todayEpoch) }
        val subsToday = (subscriptionsState.value as? UiState.Success)?.data.orEmpty()
            .count { it.active && it.dueDayOfMonth.toInt() == todayDayOfMonth }
        val cardsToday = currentHousehold()?.bankAccounts.orEmpty()
            .count { it.creditLimitBrl > 0.0 && it.dueDay == todayDayOfMonth }
        val shoppingPending = com.example.data.OmniBackupAndMigrationManager.getFamilyMuralItems(context)
            .count { item -> !item.completed && !item.isNote }

        AlarmScheduler.scheduleMorningSummary(
            context = context,
            hour = hour,
            minute = minute,
            tasksCountToday = tasksToday,
            billsDueTodayCount = subsToday + cardsToday,
            shoppingItemsPendingCount = shoppingPending
        )
    }

    private fun unwrapFirestoreException(error: Throwable): FirebaseFirestoreException? {
        return generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
    }

    // 8. Empréstimos & Financiamentos (A Pagar e A Receber)
    fun saveLoan(
        context: Context,
        loan: LoanRecord
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val knownAccounts = currentHousehold()?.bankAccounts.orEmpty()
            val resolvedLoanScope = FinanceScopeResolver.resolveTransactionScope(
                requestedScope = loan.privacyScope,
                accountId = loan.defaultAccountId,
                destinationAccountId = "",
                accounts = knownAccounts
            )
            val withUser = loan.copy(
                householdId = currentHouseholdId(),
                privacyScope = resolvedLoanScope,
                createdByUserId = loan.createdByUserId.ifBlank { currentUserId },
                createdByName = loan.createdByName.ifBlank { currentUserName() }
            )
            val result = repository.saveLoan(currentHouseholdId(), withUser)
            _isBusy.value = false
            result.onSuccess { saved ->
                if (saved.reminderEnabled && !saved.isSettled) {
                    AlarmScheduler.scheduleLoanDueAlarm(context, saved)
                } else {
                    AlarmScheduler.cancelLoanDueAlarm(context, saved.id)
                }
                _statusBannerMessage.value = "Empréstimo \"${saved.title}\" salvo e sincronizado!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao salvar empréstimo."
            }
        }
    }

    fun deleteLoan(
        context: Context,
        loanId: String
    ) {
        viewModelScope.launch {
            AlarmScheduler.cancelLoanDueAlarm(context, loanId)
            repository.deleteLoan(currentHouseholdId(), loanId).onSuccess {
                _statusBannerMessage.value = "Empréstimo removido."
            }
        }
    }

    fun registerLoanPayment(
        context: Context,
        loan: LoanRecord,
        amountBrl: Double,
        dateEpochDay: Long,
        accountId: String,
        accountName: String,
        notes: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val result = repository.registerLoanPayment(
                householdId = currentHouseholdId(),
                loan = loan,
                amountBrl = amountBrl,
                dateEpochDay = dateEpochDay,
                accountId = accountId,
                accountName = accountName,
                notes = notes,
                createdByName = currentUserName()
            )
            _isBusy.value = false
            result.onSuccess { updated ->
                if (updated.isSettled) {
                    AlarmScheduler.cancelLoanDueAlarm(context, updated.id)
                } else if (updated.reminderEnabled) {
                    AlarmScheduler.scheduleLoanDueAlarm(context, updated)
                }
                val actionLabel = if (loan.type == "A_RECEBER") "Recebimento registrado e creditado em" else "Parcela/amortização paga e debitada de"
                _statusBannerMessage.value = "$actionLabel $accountName!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Erro ao registrar movimentação do empréstimo."
            }
        }
    }

    // 9. Investimentos, Corretora, Proventos & Cotações Gratuitas
    private fun applyBrokerageCashDelta(
        scopeFilter: String,
        deltaBrl: Double
    ): Map<String, Double> {
        val house = currentHousehold()
        val currentMap = house?.brokerageCashByScope.orEmpty().toMutableMap()
        val key = PortfolioMetricsEngine.brokerageScopeKey(scopeFilter, currentUserId)
        val currentVal = (currentMap[key] ?: 0.0).coerceAtLeast(0.0)
        val nextVal = PortfolioMetricsEngine.round2((currentVal + deltaBrl).coerceAtLeast(0.0))
        currentMap[key] = nextVal
        return currentMap
    }

    fun adjustBrokerageCash(
        scopeFilter: String,
        amountBrl: Double,
        isDeposit: Boolean,
        isAbsoluteSet: Boolean = false,
        linkedAccountId: String = "",
        linkedAccountName: String = ""
    ) {
        viewModelScope.launch {
            val house = currentHousehold() ?: return@launch
            val houseId = currentHouseholdId()
            val cleanAmount = PortfolioMetricsEngine.round2(amountBrl.coerceAtLeast(0.0))
            val currentMap = house.brokerageCashByScope.toMutableMap()
            val key = PortfolioMetricsEngine.brokerageScopeKey(scopeFilter, currentUserId)
            val currentVal = (currentMap[key] ?: 0.0).coerceAtLeast(0.0)
            val nextVal = when {
                isAbsoluteSet -> cleanAmount
                isDeposit -> PortfolioMetricsEngine.round2(currentVal + cleanAmount)
                else -> PortfolioMetricsEngine.round2((currentVal - cleanAmount).coerceAtLeast(0.0))
            }
            currentMap[key] = nextVal

            repository.updateBrokerageCashAndTargets(
                householdId = houseId,
                brokerageCashByScope = currentMap,
                investmentClassTargets = house.investmentClassTargets
            ).onSuccess {
                if (!isAbsoluteSet && cleanAmount > 0.0 && linkedAccountId.isNotBlank()) {
                    val txType = if (isDeposit) "EXPENSE" else "INCOME"
                    val txBucket = if (isDeposit) "SAVINGS" else "INCOME"
                    val txTitle = if (isDeposit) "Transferência p/ Corretora" else "Resgate da Corretora"
                    repository.addTransaction(
                        householdId = houseId,
                        title = txTitle,
                        amountOriginal = cleanAmount,
                        currency = "BRL",
                        exchangeRateToBrl = 1.0,
                        type = txType,
                        budgetBucket = txBucket,
                        category = "Investimentos",
                        dateEpochDay = DateCalendarUtils.todayEpochDay(),
                        createdByName = currentUserName(),
                        privacyScope = if (scopeFilter == PrivacyScope.PERSONAL) PrivacyScope.PERSONAL else PrivacyScope.FAMILY,
                        accountId = linkedAccountId,
                        accountName = linkedAccountName.ifBlank { "Conta" },
                        isCreditCard = false,
                        installmentCount = 1,
                        isPaid = true,
                        knownAccounts = house.bankAccounts
                    )
                }
                _statusBannerMessage.value = "Saldo da corretora atualizado: ${formatCurrencyBrl(nextVal)}"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao atualizar saldo da corretora."
            }
        }
    }

    fun updateInvestmentClassTargets(targetsByClass: Map<String, Double>) {
        viewModelScope.launch {
            val house = currentHousehold() ?: return@launch
            val houseId = currentHouseholdId()
            repository.updateBrokerageCashAndTargets(
                householdId = houseId,
                brokerageCashByScope = house.brokerageCashByScope,
                investmentClassTargets = targetsByClass
            ).onSuccess {
                _statusBannerMessage.value = "Metas de alocação por classe atualizadas!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao salvar metas de alocação."
            }
        }
    }

    fun saveInvestmentAsset(
        asset: InvestmentAsset,
        debitSourceMode: String = "NONE", // "NONE", "BROKERAGE", "BANK_ACCOUNT"
        linkedAccountId: String = "",
        linkedAccountName: String = ""
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val houseId = currentHouseholdId()
            val house = currentHousehold()
            val withUser = asset.copy(
                householdId = houseId,
                userId = asset.userId.ifBlank { currentUserId },
                memberId = asset.memberId.ifBlank { currentUserId },
                memberName = asset.memberName.ifBlank { currentUserName() }
            )
            val result = repository.saveInvestmentAsset(houseId, withUser)
            _isBusy.value = false
            result.onSuccess { saved ->
                val initialCost = PortfolioMetricsEngine.round2(
                    (saved.quantity * saved.averagePriceBrl) + saved.totalFeesBrl
                )
                if (asset.id.isBlank() && initialCost > 0.0) {
                    if (debitSourceMode == DividendDestinationMode.BROKERAGE && house != null) {
                        val nextCash = applyBrokerageCashDelta(saved.privacyScope, -initialCost)
                        repository.updateBrokerageCashAndTargets(houseId, nextCash, house.investmentClassTargets)
                    } else if (debitSourceMode == DividendDestinationMode.BANK_ACCOUNT && linkedAccountId.isNotBlank()) {
                        repository.addTransaction(
                            householdId = houseId,
                            title = "Aporte ${saved.ticker}",
                            amountOriginal = initialCost,
                            currency = "BRL",
                            exchangeRateToBrl = 1.0,
                            type = "EXPENSE",
                            budgetBucket = "SAVINGS",
                            category = "Investimentos",
                            dateEpochDay = DateCalendarUtils.todayEpochDay(),
                            createdByName = currentUserName(),
                            privacyScope = saved.privacyScope,
                            accountId = linkedAccountId,
                            accountName = linkedAccountName.ifBlank { "Conta" },
                            isCreditCard = false,
                            installmentCount = 1,
                            isPaid = true,
                            knownAccounts = house?.bankAccounts.orEmpty()
                        )
                    }
                }
                _statusBannerMessage.value = "${saved.ticker} salvo na carteira!"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao salvar ativo."
            }
        }
    }

    fun contributeToInvestmentAsset(
        asset: InvestmentAsset,
        buyQuantity: Double,
        buyUnitPriceBrl: Double,
        buyFeesBrl: Double = 0.0,
        sourceMode: String = DividendDestinationMode.BROKERAGE, // "NONE", "BROKERAGE", "BANK_ACCOUNT"
        linkedAccountId: String = "",
        linkedAccountName: String = ""
    ) {
        if (buyQuantity <= 0.0 || buyUnitPriceBrl <= 0.0) return
        viewModelScope.launch {
            _isBusy.value = true
            val houseId = currentHouseholdId()
            val house = currentHousehold()
            val (nextQty, nextAvg, nextFees) = PortfolioMetricsEngine.calculateBuyWithAveragePrice(
                currentQty = asset.quantity,
                currentAvgPriceBrl = asset.averagePriceBrl,
                currentFeesBrl = asset.totalFeesBrl,
                buyQty = buyQuantity,
                buyUnitPriceBrl = buyUnitPriceBrl,
                buyFeesBrl = buyFeesBrl
            )
            val updatedAsset = asset.copy(
                quantity = nextQty,
                averagePriceBrl = nextAvg,
                totalFeesBrl = nextFees,
                currentPriceBrl = if (!asset.manualPriceOverride && asset.currentPriceBrl <= 0.0) buyUnitPriceBrl else asset.currentPriceBrl
            )
            val res = repository.saveInvestmentAsset(houseId, updatedAsset)
            _isBusy.value = false
            res.onSuccess { saved ->
                val aporteTotal = PortfolioMetricsEngine.round2((buyQuantity * buyUnitPriceBrl) + buyFeesBrl)
                if (sourceMode == DividendDestinationMode.BROKERAGE && house != null) {
                    val nextCash = applyBrokerageCashDelta(saved.privacyScope, -aporteTotal)
                    repository.updateBrokerageCashAndTargets(houseId, nextCash, house.investmentClassTargets)
                } else if (sourceMode == DividendDestinationMode.BANK_ACCOUNT && linkedAccountId.isNotBlank()) {
                    repository.addTransaction(
                        householdId = houseId,
                        title = "Aporte ${saved.ticker}",
                        amountOriginal = aporteTotal,
                        currency = "BRL",
                        exchangeRateToBrl = 1.0,
                        type = "EXPENSE",
                        budgetBucket = "SAVINGS",
                        category = "Investimentos",
                        dateEpochDay = DateCalendarUtils.todayEpochDay(),
                        createdByName = currentUserName(),
                        privacyScope = saved.privacyScope,
                        accountId = linkedAccountId,
                        accountName = linkedAccountName.ifBlank { "Conta" },
                        isCreditCard = false,
                        installmentCount = 1,
                        isPaid = true,
                        knownAccounts = house?.bankAccounts.orEmpty()
                    )
                }
                _statusBannerMessage.value = "Aporte em ${saved.ticker} registrado! Novo PM: ${formatCurrencyBrl(saved.averagePriceBrl)}"
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao registrar aporte."
            }
        }
    }

    fun sellInvestmentAsset(
        asset: InvestmentAsset,
        sellQuantity: Double,
        sellUnitPriceBrl: Double,
        sellFeesBrl: Double = 0.0,
        destinationMode: String = DividendDestinationMode.BROKERAGE, // "BROKERAGE", "BANK_ACCOUNT", "NONE"
        linkedAccountId: String = "",
        linkedAccountName: String = ""
    ) {
        if (sellQuantity <= 0.0 || sellUnitPriceBrl <= 0.0) return
        viewModelScope.launch {
            _isBusy.value = true
            val houseId = currentHouseholdId()
            val house = currentHousehold()
            val effectiveQty = sellQuantity.coerceAtMost(asset.quantity)
            val netProceeds = PortfolioMetricsEngine.round2(((effectiveQty * sellUnitPriceBrl) - sellFeesBrl).coerceAtLeast(0.0))
            val soldCost = PortfolioMetricsEngine.round2(effectiveQty * asset.averagePriceBrl)
            val profitDelta = PortfolioMetricsEngine.round2(netProceeds - soldCost)
            val remainingQty = (asset.quantity - effectiveQty).coerceAtLeast(0.0)

            val updatedAsset = asset.copy(
                quantity = if (remainingQty < 0.00001) 0.0 else remainingQty,
                realizedProfitBrl = PortfolioMetricsEngine.round2(asset.realizedProfitBrl + profitDelta),
                totalSoldProceedsBrl = PortfolioMetricsEngine.round2(asset.totalSoldProceedsBrl + netProceeds),
                totalSoldCostBrl = PortfolioMetricsEngine.round2(asset.totalSoldCostBrl + soldCost)
            )
            val res = repository.saveInvestmentAsset(houseId, updatedAsset)
            _isBusy.value = false
            res.onSuccess { saved ->
                if (destinationMode == DividendDestinationMode.BROKERAGE && house != null) {
                    val nextCash = applyBrokerageCashDelta(saved.privacyScope, netProceeds)
                    repository.updateBrokerageCashAndTargets(houseId, nextCash, house.investmentClassTargets)
                } else if (destinationMode == DividendDestinationMode.BANK_ACCOUNT && linkedAccountId.isNotBlank()) {
                    repository.addTransaction(
                        householdId = houseId,
                        title = "Resgate/Venda ${saved.ticker}",
                        amountOriginal = netProceeds,
                        currency = "BRL",
                        exchangeRateToBrl = 1.0,
                        type = "INCOME",
                        budgetBucket = "INCOME",
                        category = "Investimentos",
                        dateEpochDay = DateCalendarUtils.todayEpochDay(),
                        createdByName = currentUserName(),
                        privacyScope = saved.privacyScope,
                        accountId = linkedAccountId,
                        accountName = linkedAccountName.ifBlank { "Conta" },
                        isCreditCard = false,
                        installmentCount = 1,
                        isPaid = true,
                        knownAccounts = house?.bankAccounts.orEmpty()
                    )
                }
                val lucroPrefix = if (profitDelta >= 0) "Lucro" else "Prejuízo"
                _statusBannerMessage.value = "Venda de ${saved.ticker} registrada ($lucroPrefix: ${formatCurrencyBrl(profitDelta)})."
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao registrar venda."
            }
        }
    }

    fun updateInvestmentPriceManual(
        asset: InvestmentAsset,
        newPriceBrl: Double,
        manualOverride: Boolean = true
    ) {
        if (newPriceBrl <= 0.0) return
        viewModelScope.launch {
            val updated = asset.copy(
                currentPriceBrl = PortfolioMetricsEngine.round2(newPriceBrl),
                manualPriceOverride = manualOverride,
                lastQuoteUpdatedAtMillis = System.currentTimeMillis()
            )
            repository.saveInvestmentAsset(currentHouseholdId(), updated).onSuccess {
                _statusBannerMessage.value = "Cotação de ${updated.ticker} atualizada para ${formatCurrencyBrl(updated.currentPriceBrl)}"
            }
        }
    }

    fun deleteInvestmentAsset(assetId: String) {
        viewModelScope.launch {
            repository.deleteInvestmentAsset(currentHouseholdId(), assetId).onSuccess {
                _statusBannerMessage.value = "Ativo removido da carteira."
            }
        }
    }

    fun refreshPortfolioQuotes(context: Context, forceRefresh: Boolean) {
        if (_isRefreshingQuotes.value) return
        val currentAssets = (investmentsState.value as? UiState.Success)?.data.orEmpty()
        if (currentAssets.isEmpty()) return
        viewModelScope.launch {
            _isRefreshingQuotes.value = true
            val result = InvestmentMarketAndAiService.fetchQuotesIfNeeded(
                context = context,
                assets = currentAssets,
                forceRefresh = forceRefresh
            )
            if (result.updatedPricesByAssetId.isNotEmpty()) {
                repository.updateInvestmentAssetPricesBatch(
                    householdId = currentHouseholdId(),
                    pricesByAssetId = result.updatedPricesByAssetId,
                    updatedAtMillis = System.currentTimeMillis()
                )
            }
            _quoteStatusMessage.value = result.statusMessage
            if (forceRefresh) {
                _statusBannerMessage.value = result.statusMessage
            }
            _isRefreshingQuotes.value = false
        }
    }

    fun saveOrConfirmDividend(
        dividend: InvestmentDividendRecord,
        isConfirmingAnnounced: Boolean = false
    ) {
        viewModelScope.launch {
            _isBusy.value = true
            val houseId = currentHouseholdId()
            val house = currentHousehold()
            val cleanStatus = if (isConfirmingAnnounced) DividendStatus.RECEIVED else DividendStatus.normalize(dividend.status)
            val cleanDest = DividendDestinationMode.normalize(dividend.destinationMode)
            var linkedTxId = dividend.linkedTransactionId

            val shouldCreditBalance = cleanStatus == DividendStatus.RECEIVED &&
                (isConfirmingAnnounced || dividend.id.isBlank())

            if (shouldCreditBalance && cleanDest == DividendDestinationMode.BANK_ACCOUNT && dividend.linkedAccountId.isNotBlank()) {
                val txRes = repository.addTransaction(
                    householdId = houseId,
                    title = "${dividend.dividendType}: ${dividend.ticker}",
                    amountOriginal = dividend.totalAmountBrl,
                    currency = "BRL",
                    exchangeRateToBrl = 1.0,
                    type = "INCOME",
                    budgetBucket = "INCOME",
                    category = "Dividendos",
                    dateEpochDay = dividend.paymentDateEpochDay,
                    createdByName = currentUserName(),
                    privacyScope = dividend.privacyScope,
                    accountId = dividend.linkedAccountId,
                    accountName = dividend.linkedAccountName.ifBlank { "Conta" },
                    isCreditCard = false,
                    installmentCount = 1,
                    isPaid = true,
                    knownAccounts = house?.bankAccounts.orEmpty()
                )
                txRes.onSuccess { newTxId -> linkedTxId = newTxId }
            }

            val prepared = dividend.copy(
                householdId = houseId,
                userId = dividend.userId.ifBlank { currentUserId },
                memberId = dividend.memberId.ifBlank { currentUserId },
                memberName = dividend.memberName.ifBlank { currentUserName() },
                status = cleanStatus,
                destinationMode = cleanDest,
                linkedTransactionId = linkedTxId
            )

            val res = repository.saveInvestmentDividend(houseId, prepared)
            _isBusy.value = false
            res.onSuccess { saved ->
                if (shouldCreditBalance && cleanDest == DividendDestinationMode.BROKERAGE && house != null) {
                    val nextCash = applyBrokerageCashDelta(saved.privacyScope, saved.totalAmountBrl)
                    repository.updateBrokerageCashAndTargets(houseId, nextCash, house.investmentClassTargets)
                }
                val actionMsg = if (cleanStatus == DividendStatus.ANNOUNCED) {
                    "Provento de ${saved.ticker} adicionado à Agenda!"
                } else if (cleanDest == DividendDestinationMode.BROKERAGE) {
                    "Provento de ${saved.ticker} recebido e somado ao saldo da corretora!"
                } else {
                    "Provento de ${saved.ticker} recebido e lançado em ${saved.linkedAccountName.ifBlank { "sua conta" }}!"
                }
                _statusBannerMessage.value = actionMsg
            }.onFailure { err ->
                _statusBannerMessage.value = err.localizedMessage ?: "Falha ao salvar provento."
            }
        }
    }

    fun deleteInvestmentDividend(dividendId: String) {
        viewModelScope.launch {
            repository.deleteInvestmentDividend(currentHouseholdId(), dividendId).onSuccess {
                _statusBannerMessage.value = "Provento removido."
            }
        }
    }

    // 10. Agendamento de Vacina do Bebê na Agenda da Família
    fun scheduleOrUpdateBabyVaccineTask(
        context: Context,
        vaccineName: String,
        doseLabel: String,
        babyDisplayLabel: String,
        dateEpochDay: Long,
        alarmHour: Int,
        alarmMinute: Int,
        notes: String,
        existingLinkedTaskId: String = "",
        onTaskLinked: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            val houseId = currentHouseholdId()
            val taskTitle = "💉 Vacina ($babyDisplayLabel): ${vaccineName.trim()} - $doseLabel"
            val allTasks = (tasksState.value as? UiState.Success)?.data.orEmpty()
            val existingTask = if (existingLinkedTaskId.isNotBlank()) {
                allTasks.firstOrNull { it.id == existingLinkedTaskId }
            } else null

            if (existingTask != null) {
                repository.updateTask(
                    householdId = houseId,
                    taskId = existingTask.id,
                    title = taskTitle,
                    notes = notes,
                    location = "Posto / Clínica de Vacinação",
                    category = "Saúde",
                    priority = "HIGH",
                    dateEpochDay = dateEpochDay,
                    endDateEpochDay = 0L,
                    alarmHour = alarmHour,
                    alarmMinute = alarmMinute,
                    alarmEnabled = true,
                    privacyScope = PrivacyScope.FAMILY,
                    estimatedCostBrl = existingTask.estimatedCostBrl,
                    autoCreateExpenseOnComplete = false,
                    isEssential = true,
                    isInbox = false,
                    durationMinutes = 45,
                    iconEmoji = "💉",
                    taskColorHex = currentMemberColorHex(),
                    recurrence = TaskRecurrence.ONCE,
                    recurrenceWeekdays = emptyList(),
                    subtasks = existingTask.subtasks,
                    ringtoneCategory = "SAUDE"
                ).onSuccess {
                    AlarmScheduler.scheduleTaskAlarm(
                        context = context,
                        taskId = existingTask.id,
                        title = taskTitle,
                        category = "Saúde",
                        dateEpochDay = dateEpochDay,
                        hour = alarmHour,
                        minute = alarmMinute,
                        ringtoneCategory = "SAUDE"
                    )
                    com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
                    onTaskLinked(existingTask.id)
                    _statusBannerMessage.value = "Vacina agendada na Agenda para ${DateCalendarUtils.formatEpochDayPt(dateEpochDay)} às ${DateCalendarUtils.formatTime(alarmHour, alarmMinute)}!"
                }
            } else {
                repository.addTask(
                    householdId = houseId,
                    title = taskTitle,
                    notes = notes,
                    location = "Posto / Clínica de Vacinação",
                    category = "Saúde",
                    priority = "HIGH",
                    dateEpochDay = dateEpochDay,
                    endDateEpochDay = 0L,
                    alarmHour = alarmHour,
                    alarmMinute = alarmMinute,
                    alarmEnabled = true,
                    privacyScope = PrivacyScope.FAMILY,
                    assignedMemberId = currentUserId,
                    assignedMemberName = currentUserName(),
                    assignedMemberColorHex = currentMemberColorHex(),
                    assignedMemberEmoji = "💉",
                    createdByName = currentUserName(),
                    createdByColorHex = currentMemberColorHex(),
                    isEssential = true,
                    isInbox = false,
                    durationMinutes = 45,
                    iconEmoji = "💉",
                    taskColorHex = currentMemberColorHex(),
                    recurrence = TaskRecurrence.ONCE,
                    ringtoneCategory = "SAUDE"
                ).onSuccess { newTaskId ->
                    AlarmScheduler.scheduleTaskAlarm(
                        context = context,
                        taskId = newTaskId,
                        title = taskTitle,
                        category = "Saúde",
                        dateEpochDay = dateEpochDay,
                        hour = alarmHour,
                        minute = alarmMinute,
                        ringtoneCategory = "SAUDE"
                    )
                    com.example.widget.OmniHomeWidgetProvider.requestUpdate(context)
                    onTaskLinked(newTaskId)
                    _statusBannerMessage.value = "Vacina agendada na Agenda para ${DateCalendarUtils.formatEpochDayPt(dateEpochDay)} às ${DateCalendarUtils.formatTime(alarmHour, alarmMinute)}!"
                }
            }
        }
    }

    fun deleteLinkedBabyVaccineTask(
        context: Context,
        linkedTaskId: String
    ) {
        if (linkedTaskId.isBlank()) return
        deleteLinkedMedicalOrderTask(context, linkedTaskId)
    }

    fun detachRealtimeListeners() {
        HealthRepository.detachHouseholdRealtimeSync()
        MedicalDocumentsRepository.detachHouseholdRealtimeSync()
    }

    override fun onCleared() {
        detachRealtimeListeners()
        super.onCleared()
    }

    companion object {
        private const val TAG = "AuraViewModel"
        private const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
