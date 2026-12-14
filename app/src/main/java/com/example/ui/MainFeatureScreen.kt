package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Book
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingCart
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.MonitorHeart
import androidx.compose.material.icons.outlined.ShoppingCart
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AppCustomizationConfig
import com.example.data.AppUpdateManager
import com.example.data.CustomizationRepository
import com.example.data.FinanceTransaction
import com.example.data.HealthRepository
import com.example.data.Household
import com.example.data.LocalOfflineStore
import com.example.data.PrivateDiaryRepository
import com.example.data.TaskItem
import com.example.data.UiState
import com.example.viewmodel.AuraViewModel
import kotlinx.coroutines.launch

private data class NavDestination(
    val index: Int,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

@Composable
fun MainFeatureScreen(
    viewModel: AuraViewModel,
    customizationConfig: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    userEmail: String?,
    onSignOut: () -> Unit,
    sharedUpdateManager: AppUpdateManager? = null,
    pendingWidgetAction: String? = null,
    onConsumeWidgetAction: () -> Unit = {},
    pendingGlucoseSlot: String? = null,
    onConsumeGlucoseSlot: () -> Unit = {},
    pendingSharedFinancePayload: com.example.data.SharedFinanceIncomingPayload? = null,
    onConsumeSharedFinancePayload: () -> Unit = {}
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val healthRepo = remember { HealthRepository(context.applicationContext) }
    val healthState by healthRepo.stateFlow.collectAsStateWithLifecycle()

    val updateManager = sharedUpdateManager ?: remember { AppUpdateManager(context.applicationContext) }
    val updateState by updateManager.uiState.collectAsStateWithLifecycle()

    // Tabs: 0 = Hub, 1 = Agenda, 2 = Finanças, 3 = Perfil & Configurações, 5 = Saúde, 6 = Diário Privado & Mural
    var currentTab by rememberSaveable { mutableIntStateOf(0) }
    // Inside Finance Screen (Tab 2): 0 = Resumo, 1 = Contas & Cartões, 2 = Metas & Fixas
    var financeSubSection by rememberSaveable { mutableIntStateOf(0) }
    var selectedBankForDetailId by rememberSaveable { mutableStateOf<String?>(null) }
    var presetTransactionAccountId by remember { mutableStateOf<String?>(null) }
    // Inside Compras & Casa Screen (Tab 6): 1 = Compras & Recados (Padrão, sem PIN), 0 = Meu Diário (Bloqueado)
    var diaryInitialSubTab by rememberSaveable { mutableIntStateOf(1) }
    // Inside Mural (Tab 6, subTab 1): 0 = Lista de Compras, 1 = Recados
    var muralInitialSubTab by rememberSaveable { mutableIntStateOf(0) }
    var hubSearchVisible by rememberSaveable { mutableStateOf(false) }
    var localStudioBanner by remember { mutableStateOf<String?>(null) }
    var lastVoiceUndoAction by remember { mutableStateOf<(() -> Unit)?>(null) }

    var showAddTaskDialog by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var presetTaskStartHour by remember { mutableIntStateOf(9) }
    var presetTaskStartMinute by remember { mutableIntStateOf(0) }
    var presetTaskDuration by remember { mutableIntStateOf(30) }
    var presetTaskIsInbox by remember { mutableStateOf(false) }
    var presetTaskScope by remember { mutableStateOf(com.example.data.PrivacyScope.FAMILY) }

    var showAddTransactionDialog by remember { mutableStateOf(false) }
    var editingTransaction by remember { mutableStateOf<FinanceTransaction?>(null) }
    var isRepeatingTransaction by remember { mutableStateOf(false) }
    var addTransactionFallbackNotice by remember { mutableStateOf<String?>(null) }
    var isProcessingSharedFinance by remember { mutableStateOf(false) }
    var sharedFinanceStatusMessage by remember {
        mutableStateOf("Lendo fatura/comprovante compartilhado...")
    }
    var autoSavedSharedBillSummary by remember {
        mutableStateOf<com.example.data.AutoSavedSharedBillSummary?>(null)
    }
    var pendingSharedBatchStatementResult by remember {
        mutableStateOf<com.example.data.FinanceAiExtractionResult?>(null)
    }
    var showModularOnboardingModal by rememberSaveable { mutableStateOf(false) }
    var showVoiceCommandSheet by remember { mutableStateOf(false) }
    var startVoiceListeningImmediately by remember { mutableStateOf(true) }
    var pendingVoiceShoppingDuplicates by remember {
        mutableStateOf<List<com.example.data.ShoppingDuplicateCandidate>>(emptyList())
    }
    var pendingVoiceAlreadySavedTitles by remember {
        mutableStateOf<List<String>>(emptyList())
    }
    var showQuickCreateChooserModal by remember { mutableStateOf(false) }
    var showOmniGuideScreen by rememberSaveable { mutableStateOf(false) }
    var guideInitialCategoryId by rememberSaveable { mutableStateOf(com.example.data.OmniGuideCategory.ALL.id) }
    var firstVisitTipsRefreshVersion by rememberSaveable { mutableIntStateOf(0) }
    var healthTargetSubTab by remember { mutableStateOf<Int?>(null) }
    var healthTargetSubTabTrigger by rememberSaveable { mutableIntStateOf(0) }
    var diarySubTabTrigger by rememberSaveable { mutableIntStateOf(0) }
    var diaryNewEntryTrigger by rememberSaveable { mutableIntStateOf(0) }
    var currentActiveDiarySubTab by rememberSaveable { mutableIntStateOf(1) }
    var previousNonDiaryTab by rememberSaveable { mutableIntStateOf(0) }
    var profileExpandSectionIndex by remember { mutableIntStateOf(0) }
    var profileExpandSectionTrigger by rememberSaveable { mutableIntStateOf(0) }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startVoiceListeningImmediately = true
            showVoiceCommandSheet = true
        } else {
            localStudioBanner = "Permissão de microfone negada. Você ainda pode digitar ou simular o comando."
            startVoiceListeningImmediately = false
            showVoiceCommandSheet = true
        }
    }

    val triggerVoiceCommandInOneTap = {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
        if (hasPerm) {
            startVoiceListeningImmediately = true
            showVoiceCommandSheet = true
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val openOmniGuide: (com.example.data.OmniGuideCategory) -> Unit = { category ->
        guideInitialCategoryId = category.id
        showOmniGuideScreen = true
    }

    val navigateFromGuideDestination: (com.example.data.OmniGuideDestination) -> Unit = { destination ->
        when (destination) {
            com.example.data.OmniGuideDestination.HUB -> {
                showOmniGuideScreen = false
                currentTab = 0
            }
            com.example.data.OmniGuideDestination.AGENDA -> {
                showOmniGuideScreen = false
                currentTab = 1
            }
            com.example.data.OmniGuideDestination.VOICE_COMMAND -> {
                showOmniGuideScreen = false
                triggerVoiceCommandInOneTap()
            }
            com.example.data.OmniGuideDestination.FINANCES_SUMMARY -> {
                showOmniGuideScreen = false
                selectedBankForDetailId = null
                financeSubSection = 0
                currentTab = 2
            }
            com.example.data.OmniGuideDestination.FINANCES_BANKS -> {
                showOmniGuideScreen = false
                selectedBankForDetailId = null
                financeSubSection = 1
                currentTab = 2
            }
            com.example.data.OmniGuideDestination.FINANCES_GOALS -> {
                showOmniGuideScreen = false
                selectedBankForDetailId = null
                financeSubSection = 2
                currentTab = 2
            }
            com.example.data.OmniGuideDestination.FINANCES_INVESTMENTS -> {
                showOmniGuideScreen = false
                customizationRepo.updateInvestmentsModule(true)
                viewModel.syncMemberHealthSettingsToCloud(
                    customizationRepo.currentMemberHealthSettingsMap()
                )
                selectedBankForDetailId = null
                financeSubSection = 3
                currentTab = 2
            }
            com.example.data.OmniGuideDestination.HEALTH_ROUTINE -> {
                showOmniGuideScreen = false
                healthTargetSubTab = 0
                healthTargetSubTabTrigger++
                currentTab = 5
            }
            com.example.data.OmniGuideDestination.HEALTH_DOCUMENTS -> {
                showOmniGuideScreen = false
                healthTargetSubTab = 1
                healthTargetSubTabTrigger++
                currentTab = 5
            }
            com.example.data.OmniGuideDestination.HEALTH_CONSULTATIONS_VACCINES -> {
                showOmniGuideScreen = false
                healthTargetSubTab = 2
                healthTargetSubTabTrigger++
                currentTab = 5
            }
            com.example.data.OmniGuideDestination.MURAL_SHOPPING -> {
                showOmniGuideScreen = false
                diaryInitialSubTab = 1
                muralInitialSubTab = 0
                diaryNewEntryTrigger = 0
                diarySubTabTrigger++
                currentTab = 6
            }
            com.example.data.OmniGuideDestination.DIARY -> {
                showOmniGuideScreen = false
                diaryInitialSubTab = 0
                diaryNewEntryTrigger = 0
                diarySubTabTrigger++
                currentTab = 6
            }
            com.example.data.OmniGuideDestination.PROFILE_GEMINI_KEY -> {
                showOmniGuideScreen = false
                profileExpandSectionIndex = 3
                profileExpandSectionTrigger++
                currentTab = 3
            }
            com.example.data.OmniGuideDestination.PROFILE_COLOR_STUDIO -> {
                showOmniGuideScreen = false
                profileExpandSectionIndex = 1
                profileExpandSectionTrigger++
                currentTab = 3
            }
            com.example.data.OmniGuideDestination.PROFILE_BACKUP -> {
                showOmniGuideScreen = false
                profileExpandSectionIndex = 7
                profileExpandSectionTrigger++
                currentTab = 3
            }
            com.example.data.OmniGuideDestination.OPEN_AI_STUDIO_WEB -> {
                val opened = com.example.data.OmniShareHelper.openGoogleAiStudioApiKeyPage(context)
                if (!opened) {
                    localStudioBanner = "Não foi possível abrir o navegador. Acesse aistudio.google.com/apikey"
                }
            }
        }
    }

    // Handle Home Screen Widget deep-link actions (Comando de Voz, + Novo Lançamento, Agenda, Glicemia, Hub)
    LaunchedEffect(pendingWidgetAction) {
        val action = pendingWidgetAction
        if (!action.isNullOrBlank()) {
            when (action) {
                com.example.widget.OmniHomeWidgetProvider.WIDGET_ACTION_OPEN_VOICE -> {
                    startVoiceListeningImmediately = true
                    showVoiceCommandSheet = true
                }
                com.example.widget.OmniHomeWidgetProvider.WIDGET_ACTION_OPEN_NEW_TRANSACTION -> {
                    currentTab = 2
                    financeSubSection = 0
                    editingTransaction = null
                    showAddTransactionDialog = true
                }
                com.example.widget.OmniHomeWidgetProvider.WIDGET_ACTION_OPEN_AGENDA -> {
                    viewModel.selectEpochDay(com.example.data.DateCalendarUtils.todayEpochDay())
                    currentTab = 1
                }
                com.example.widget.OmniHomeWidgetProvider.WIDGET_ACTION_OPEN_GLUCOSE -> {
                    currentTab = 5
                }
                com.example.widget.OmniHomeWidgetProvider.WIDGET_ACTION_OPEN_HUB -> {
                    currentTab = 0
                }
            }
            onConsumeWidgetAction()
        }
    }

    LaunchedEffect(pendingGlucoseSlot) {
        if (!pendingGlucoseSlot.isNullOrBlank()) {
            currentTab = 5
        }
    }

    // Mandatory BackHandler for secondary screens and manual onboarding modal
    if (showModularOnboardingModal) {
        BackHandler {
            showModularOnboardingModal = false
        }
    } else if (currentTab != 0) {
        BackHandler {
            currentTab = 0
        }
    }

    val isRestoringFromCloud by viewModel.isRestoringFromCloud.collectAsStateWithLifecycle()
    val selectedYearMonth by viewModel.selectedYearMonth.collectAsStateWithLifecycle()
    val selectedEpochDay by viewModel.selectedEpochDay.collectAsStateWithLifecycle()
    val statusBanner by viewModel.statusBannerMessage.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val householdState by viewModel.householdState.collectAsStateWithLifecycle()
    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val transactionsState by viewModel.transactionsState.collectAsStateWithLifecycle()
    val subscriptionsState by viewModel.subscriptionsState.collectAsStateWithLifecycle()
    val savingsGoalsState by viewModel.savingsGoalsState.collectAsStateWithLifecycle()
    val loansState by viewModel.loansState.collectAsStateWithLifecycle()
    val priceHistoryState by viewModel.priceHistoryState.collectAsStateWithLifecycle()
    val investmentsState by viewModel.investmentsState.collectAsStateWithLifecycle()
    val investmentDividendsState by viewModel.investmentDividendsState.collectAsStateWithLifecycle()
    val quoteStatusMessage by viewModel.quoteStatusMessage.collectAsStateWithLifecycle()
    val isRefreshingQuotes by viewModel.isRefreshingQuotes.collectAsStateWithLifecycle()

    val userProfile = (userProfileState as? UiState.Success)?.data
    val loadedHousehold = (householdState as? UiState.Success)?.data

    // Quando o perfil/família for restaurado da nuvem, sincroniza nome, cor, avatarBase64 e marca onboarding como concluído se já houver perfil válido na nuvem
    LaunchedEffect(userProfile?.displayName, userProfile?.memberColorHex, userProfile?.avatarBase64, loadedHousehold?.householdId) {
        val remoteName = userProfile?.displayName?.trim().orEmpty()
        if (remoteName.isNotBlank() &&
            !remoteName.equals("Você", ignoreCase = true) &&
            !remoteName.equals("VO", ignoreCase = true)
        ) {
            if (customizationConfig.profileName.isBlank() ||
                customizationConfig.profileName.equals("Você", ignoreCase = true) ||
                customizationConfig.profileName.equals("VO", ignoreCase = true)
            ) {
                customizationRepo.updateProfileIdentity(
                    name = remoteName,
                    colorHex = userProfile?.memberColorHex ?: customizationConfig.profileColorHex
                )
            }
        }
        val remoteAvatar = userProfile?.avatarBase64.orEmpty()
        if (remoteAvatar.isNotBlank() && remoteAvatar != customizationConfig.profileAvatarBase64) {
            customizationRepo.updateProfileAvatarBase64(remoteAvatar)
        }
        val activeHouseId = loadedHousehold?.householdId?.takeIf { it.isNotBlank() }
            ?: userProfile?.householdId.orEmpty()
        val resolvedMemberName = remoteName.ifBlank { customizationConfig.profileName }
        val activeUid = userProfile?.uid.orEmpty()
        if (activeUid.isNotBlank()) {
            customizationRepo.bindActiveMemberAndSyncHealthSettings(
                userId = activeUid,
                remoteMemberSettings = loadedHousehold?.memberHealthSettings?.get(activeUid)
            )
        }
        if (activeHouseId.isNotBlank()) {
            healthRepo.attachHouseholdRealtimeSync(
                householdId = activeHouseId,
                loggedUserId = activeUid,
                loggedUserName = resolvedMemberName
            )
        }
    }

    LaunchedEffect(userProfile?.uid, loadedHousehold?.memberHealthSettings) {
        val activeUid = userProfile?.uid.orEmpty()
        if (activeUid.isNotBlank()) {
            customizationRepo.bindActiveMemberAndSyncHealthSettings(
                userId = activeUid,
                remoteMemberSettings = loadedHousehold?.memberHealthSettings?.get(activeUid)
            )
        }
    }

    LaunchedEffect(loadedHousehold?.insulinConfigs, customizationConfig.diabetesEnabled) {
        val remoteConfigs = loadedHousehold?.insulinConfigs.orEmpty()
        if (remoteConfigs.isNotEmpty()) {
            healthRepo.syncInsulinConfigsFromRemoteHousehold(remoteConfigs)
        } else {
            com.example.alarm.AlarmScheduler.reconcileAndPurgeHealthAlarms(context)
        }
    }

    LaunchedEffect(
        loadedHousehold?.pregnancyDppDate,
        loadedHousehold?.pregnancyComparisonMode,
        loadedHousehold?.babyName,
        loadedHousehold?.babyGender,
        loadedHousehold?.geminiApiKey,
        loadedHousehold?.priceSearchCity
    ) {
        customizationRepo.syncSharedPregnancyDetailsFromCloud(
            dppDate = loadedHousehold?.pregnancyDppDate.orEmpty(),
            comparisonMode = loadedHousehold?.pregnancyComparisonMode.orEmpty(),
            babyName = loadedHousehold?.babyName.orEmpty(),
            babyGender = loadedHousehold?.babyGender.orEmpty()
        )
        val remoteGeminiKey = loadedHousehold?.geminiApiKey?.trim().orEmpty()
        if (remoteGeminiKey.isNotBlank() && remoteGeminiKey != customizationConfig.geminiApiKey) {
            customizationRepo.updateGeminiApiKey(remoteGeminiKey)
        }
        val remoteCity = loadedHousehold?.priceSearchCity?.trim().orEmpty()
        if (remoteCity.isNotBlank() && remoteCity != customizationConfig.priceSearchCity) {
            customizationRepo.updatePriceSearchCity(remoteCity)
        }
    }

    // FASE "NUVEM PRIMEIRO": Exibe tela de carregamento "Restaurando seus dados da nuvem..." antes de abrir onboarding ou Hub
    if (isRestoringFromCloud) {
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = MaterialTheme.colorScheme.background
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Card(
                    shape = RoundedCornerShape(24.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 420.dp)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        androidx.compose.material3.CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Restaurando seus dados da nuvem...",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "Sincronizando sua família oficial, agenda, finanças, saúde e mural no Cloud Firestore.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
        return
    }

    // PASSO 1: Exibir "Meu Perfil e Módulos" no primeiro acesso como onboarding
    if ((!customizationConfig.hasCompletedModularOnboarding && pendingWidgetAction.isNullOrBlank() && pendingSharedFinancePayload == null) || showModularOnboardingModal) {
        Column(modifier = Modifier.fillMaxSize()) {
            AppUpdateTopPillBanner(
                updateState = updateState,
                onOpenUpdateModal = { updateManager.reopenUpdateModal() },
                onClearUpgradedBanner = { updateManager.clearJustUpgradedBanner() }
            )
            Box(modifier = Modifier.weight(1f)) {
                ModularProfileOnboardingScreen(
                    config = customizationConfig,
                    customizationRepo = customizationRepo,
                    userProfile = userProfile,
                    household = loadedHousehold,
                    userEmail = userEmail,
                    isReplayMode = showModularOnboardingModal,
                    onFinishOnboarding = {
                        showModularOnboardingModal = false
                        localStudioBanner = "Boas-vindas concluídas! Seu Omni está pronto do seu jeito."
                    },
                    onUpdateProfileIdentity = { displayName, colorHex ->
                        viewModel.updateUserProfileIdentity(displayName, colorHex)
                    },
                    onUpdateAvatarBase64 = { base64 ->
                        viewModel.updateUserAvatarBase64(base64)
                    },
                    onChangeThemeMode = { mode ->
                        viewModel.setThemeMode(mode)
                    },
                    onSyncMemberThemeProfilesToCloud = {
                        viewModel.syncMemberThemeProfilesToCloud(
                            customizationRepo.currentMemberThemeProfilesPayload()
                        )
                    },
                    onJoinHousehold = { code, famName ->
                        viewModel.joinOrCreateHousehold(code, famName)
                    },
                    onCreateNewFamily = { famName, customCode ->
                        viewModel.createNewFamily(famName, customCode)
                    },
                    onSaveBaseIncomeBrl = { incomeBrl ->
                        viewModel.updateHouseholdBaseIncomeOnly(incomeBrl)
                    },
                    onSyncPregnancyConfigToCloud = { dpp, mode ->
                        viewModel.updateHouseholdPregnancyConfig(dpp, mode)
                    },
                    onSyncBabyIdentityToCloud = { bName, bGender ->
                        viewModel.updateHouseholdBabyIdentity(bName, bGender)
                    },
                    onSyncMemberHealthSettingsToCloud = { settingsMap ->
                        viewModel.syncMemberHealthSettingsToCloud(settingsMap)
                        viewModel.syncMemberThemeProfilesToCloud(
                            customizationRepo.currentMemberThemeProfilesPayload()
                        )
                    },
                    onSavePriceSearchCity = { city ->
                        viewModel.updatePriceSearchCity(context, city, showConfirmationBanner = false)
                    },
                    onSyncGeminiApiKeyToCloud = { key ->
                        viewModel.updateHouseholdGeminiApiKey(key)
                    },
                    onSaveBankAccount = { account ->
                        viewModel.saveBankAccount(account)
                    }
                )
            }
        }
        AppUpdateAvailableDialog(
            updateState = updateState,
            updateManager = updateManager,
            onShowMessage = { localStudioBanner = it }
        )
        return
    }

    val effectiveDiaryUserId = userProfile?.userId ?: LocalOfflineStore.LOCAL_USER_ID
    val diaryRepo = remember(effectiveDiaryUserId) {
        PrivateDiaryRepository(context.applicationContext, effectiveDiaryUserId)
    }
    val diaryState by diaryRepo.stateFlow.collectAsStateWithLifecycle()

    DisposableEffect(lifecycleOwner, updateManager, diaryRepo) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                updateManager.checkNow()
                diaryRepo.refreshShiftQuote(forceNewQuote = false)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    val household = (householdState as? UiState.Success)?.data
        ?: Household(
            householdId = userProfile?.householdId ?: "FAM_PADRAO",
            name = "Orçamento Familiar"
        )
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val transactions = (transactionsState as? UiState.Success)?.data.orEmpty()
    val subscriptions = (subscriptionsState as? UiState.Success)?.data.orEmpty()
    val savingsGoals = (savingsGoalsState as? UiState.Success)?.data.orEmpty()
    val loans = (loansState as? UiState.Success)?.data.orEmpty()
    val investments = (investmentsState as? UiState.Success)?.data.orEmpty()
    val investmentDividends = (investmentDividendsState as? UiState.Success)?.data.orEmpty()
    val activeUserId = userProfile?.uid?.ifBlank { userProfile.userId }.orEmpty()
    val visibleBankAccounts = remember(household.bankAccounts, activeUserId) {
        com.example.data.FinanceScopeResolver.filterVisibleAccounts(household.bankAccounts, activeUserId)
    }

    val migrationRepository = remember(context) {
        com.example.data.AuraFirestoreRepository(context.applicationContext)
    }
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()

    // Rotina automática na inicialização que varre dados antigos e mescla na família atual
    LaunchedEffect(household.householdId, tasksState is UiState.Success, transactionsState is UiState.Success) {
        val activeHouseId = household.householdId.ifBlank { userProfile?.householdId.orEmpty() }
        if (activeHouseId.isNotBlank() && tasksState is UiState.Success && transactionsState is UiState.Success) {
            val result = com.example.data.OmniBackupAndMigrationManager.autoRunStartupMigrationIfNeeded(
                context = context,
                activeHouseholdId = activeHouseId,
                currentHousehold = household,
                currentTasks = tasks,
                currentTransactions = transactions,
                repository = migrationRepository,
                healthRepo = healthRepo,
                diaryRepo = diaryRepo
            )
            if (result != null && result.totalMerged > 0) {
                localStudioBanner = result.toSummaryMessagePt(isRestore = false)
            }
        }
    }

    // Pipeline de compartilhamento externo (Android Share Target -> Finanças com salvamento automático seguro)
    LaunchedEffect(pendingSharedFinancePayload?.id) {
        val incomingPayload = pendingSharedFinancePayload ?: return@LaunchedEffect
        onConsumeSharedFinancePayload()
        showOmniGuideScreen = false
        showModularOnboardingModal = false
        selectedBankForDetailId = null
        financeSubSection = 0
        currentTab = 2
        sharedFinanceStatusMessage = "Lendo fatura/comprovante compartilhado..."
        isProcessingSharedFinance = true

        val openFallbackSingleReview: (com.example.data.ExtractedSingleReceipt?, String, String) -> Unit = { rec, institutionHint, notice ->
            val matchedAcc = visibleBankAccounts.firstOrNull { acc ->
                institutionHint.isNotBlank() && (
                    acc.name.contains(institutionHint, ignoreCase = true) ||
                        acc.institution.contains(institutionHint, ignoreCase = true)
                    )
            } ?: visibleBankAccounts.firstOrNull()
            val isPendingBill = rec != null && rec.transactionType == "EXPENSE" && (rec.isFutureBoleto || rec.documentKind == "BOLETO")
            val targetDate = when {
                rec == null -> com.example.data.DateCalendarUtils.todayEpochDay()
                isPendingBill && rec.dueDateEpochDay > 0L -> rec.dueDateEpochDay
                rec.dateEpochDay > 0L -> rec.dateEpochDay
                else -> com.example.data.DateCalendarUtils.todayEpochDay()
            }
            val effectiveCredit = rec?.isCreditCard == true && !isPendingBill
            presetTransactionAccountId = matchedAcc?.id
            isRepeatingTransaction = false
            addTransactionFallbackNotice = notice.ifBlank {
                "Revise e confirme os dados extraídos antes de salvar."
            }
            editingTransaction = FinanceTransaction(
                id = "",
                title = rec?.title.orEmpty(),
                amountOriginal = rec?.amountBrl ?: 0.0,
                amountBrl = rec?.amountBrl ?: 0.0,
                type = rec?.transactionType ?: "EXPENSE",
                budgetBucket = "NEEDS",
                category = rec?.suggestedCategory?.ifBlank { "Contas Fixas" } ?: "Contas Fixas",
                dateEpochDay = targetDate,
                privacyScope = matchedAcc?.privacyScope ?: com.example.data.PrivacyScope.FAMILY,
                generateCalendarTask = isPendingBill,
                accountId = matchedAcc?.id.orEmpty(),
                accountName = matchedAcc?.name.orEmpty(),
                isCreditCard = effectiveCredit,
                installmentCount = (rec?.installmentCount ?: 1).coerceIn(1, 24),
                isPaid = if ((rec?.transactionType ?: "EXPENSE") == "EXPENSE") (!isPendingBill && !effectiveCredit) else true,
                paymentMethod = rec?.paymentMethod?.ifBlank { if (isPendingBill) "BOLETO" else "PIX" } ?: "PIX",
                digitableLine = rec?.digitableLine.orEmpty(),
                pixCode = rec?.pixCode.orEmpty()
            )
            showAddTransactionDialog = true
        }

        try {
            val evaluation = com.example.data.GeminiFinanceExtractor.processSharedFinancePayload(
                context = context,
                payload = incomingPayload,
                existingTransactions = transactions
            )
            isProcessingSharedFinance = false

            when (evaluation.decision) {
                com.example.data.SharedBillAutoSaveDecision.AUTO_SAVE -> {
                    val rec = evaluation.receiptForSaveOrReview
                    val saveRes = viewModel.autoSaveSharedBillReceipt(
                        receipt = rec,
                        institutionHint = evaluation.institutionHint,
                        overrideMemberColorHex = customizationConfig.profileColorHex
                    )
                    saveRes.onSuccess { summary ->
                        autoSavedSharedBillSummary = summary
                    }.onFailure { err ->
                        openFallbackSingleReview(
                            rec,
                            evaluation.institutionHint,
                            err.localizedMessage ?: "Não foi possível salvar automaticamente. Confirme abaixo:"
                        )
                    }
                }
                com.example.data.SharedBillAutoSaveDecision.FALLBACK_REVIEW_MULTI_STATEMENT -> {
                    pendingSharedBatchStatementResult = evaluation.extractionResult
                }
                com.example.data.SharedBillAutoSaveDecision.FALLBACK_REVIEW_MISSING_AMOUNT_OR_TITLE,
                com.example.data.SharedBillAutoSaveDecision.FALLBACK_REVIEW_DUPLICATE,
                com.example.data.SharedBillAutoSaveDecision.FALLBACK_REVIEW_MISSING_API_KEY -> {
                    openFallbackSingleReview(
                        evaluation.receiptForSaveOrReview,
                        evaluation.institutionHint,
                        evaluation.fallbackReasonPt
                    )
                }
            }
        } catch (err: Exception) {
            isProcessingSharedFinance = false
            openFallbackSingleReview(
                null,
                "",
                err.localizedMessage ?: "Não foi possível ler todos os dados automaticamente. Preencha e confirme abaixo:"
            )
        }
    }

    // Keep repository member color synced with persisted profile color on startup
    LaunchedEffect(customizationConfig.profileName, customizationConfig.profileColorHex) {
        if (customizationConfig.profileName.isNotBlank()) {
            viewModel.updateUserProfileIdentity(
                displayName = customizationConfig.profileName,
                memberColorHex = customizationConfig.profileColorHex
            )
        }
    }

    // Keep local Mural cache & Home Widget in sync with Firestore household.muralItems
    LaunchedEffect(household.muralItems) {
        if (household.muralItems.isNotEmpty()) {
            com.example.data.OmniBackupAndMigrationManager.syncMuralItemsFromRemote(
                context = context,
                remoteItems = household.muralItems
            )
        }
    }

    // Keep Daily Morning Summary alarm updated whenever settings or items change
    LaunchedEffect(
        customizationConfig.morningSummaryEnabled,
        customizationConfig.morningSummaryHour,
        customizationConfig.morningSummaryMinute,
        tasks.size,
        subscriptions.size,
        household.muralItems.size
    ) {
        viewModel.refreshMorningSummarySchedule(
            context = context,
            enabled = customizationConfig.morningSummaryEnabled,
            hour = customizationConfig.morningSummaryHour,
            minute = customizationConfig.morningSummaryMinute
        )
    }

    // Keep Agenda tasks and Subscription bills alarms synchronized in real time when received via SnapshotListener
    LaunchedEffect(tasks, subscriptions) {
        if (tasks.isNotEmpty() || subscriptions.isNotEmpty()) {
            viewModel.syncAlarmsWithCurrentTasksAndSubscriptions(context)
        }
    }

    // Keep all health alarms (Blood Pressure, Insulin, 1h Post-Meal Glucose) strictly reconciled and purged
    LaunchedEffect(
        customizationConfig.activeMemberUserId,
        customizationConfig.bloodPressureEnabled,
        customizationConfig.bloodPressureReminderEnabled,
        customizationConfig.bloodPressureReminderTime,
        customizationConfig.diabetesEnabled,
        customizationConfig.pregnancyEnabled
    ) {
        com.example.alarm.AlarmScheduler.reconcileAndPurgeHealthAlarms(context)
    }

    // Keep Widget finance privacy mask synced
    LaunchedEffect(customizationConfig.financePrivacyHideValues) {
        com.example.data.OmniBackupAndMigrationManager.setWidgetFinanceBalanceHidden(
            context = context,
            hidden = customizationConfig.financePrivacyHideValues
        )
    }

    // Bottom Navigation Bar with 5 well-spaced tabs
    val navItems = remember {
        listOf(
            NavDestination(0, "Hub", Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_dashboard"),
            NavDestination(1, "Agenda", Icons.Filled.CalendarMonth, Icons.Outlined.CalendarMonth, "nav_tab_tasks"),
            NavDestination(5, "Saúde", Icons.Filled.MonitorHeart, Icons.Outlined.MonitorHeart, "nav_tab_health"),
            NavDestination(6, "Compras", Icons.Filled.ShoppingCart, Icons.Outlined.ShoppingCart, "nav_tab_diary"),
            NavDestination(2, "Finanças", Icons.Filled.AccountBalanceWallet, Icons.Outlined.AccountBalanceWallet, "nav_tab_finances")
        )
    }

    val activeBanner = localStudioBanner ?: statusBanner
    val activeRingingAlarm by com.example.alarm.TaskTonePreviewPlayer.activeRingingAlarmFlow.collectAsStateWithLifecycle()

    // Auto-dismiss EVERY top banner (longer window when quick Undo is available)
    LaunchedEffect(activeBanner, lastVoiceUndoAction != null) {
        if (!activeBanner.isNullOrBlank()) {
            kotlinx.coroutines.delay(if (lastVoiceUndoAction != null) 6500L else 3000L)
            localStudioBanner = null
            lastVoiceUndoAction = null
            viewModel.clearStatusBanner()
        }
    }

    // Clear top banners immediately whenever the user switches tabs or opens a modal
    LaunchedEffect(
        currentTab,
        showAddTaskDialog,
        editingTask,
        showAddTransactionDialog,
        editingTransaction,
        showModularOnboardingModal,
        showOmniGuideScreen
    ) {
        localStudioBanner = null
        lastVoiceUndoAction = null
        viewModel.clearStatusBanner()
        updateManager.clearJustUpgradedBanner()
    }
    LaunchedEffect(showVoiceCommandSheet) {
        if (showVoiceCommandSheet) {
            localStudioBanner = null
            viewModel.clearStatusBanner()
        }
    }

    val activeModuleAccentColor = when (currentTab) {
        1 -> Color(customizationConfig.agendaColorHex)
        2 -> Color(customizationConfig.financeColorHex)
        5 -> Color(customizationConfig.healthColorHex)
        6 -> Color(customizationConfig.diaryColorHex)
        else -> Color(customizationConfig.hubColorHex)
    }
    val onActiveModuleAccentColor = if (activeModuleAccentColor.luminance() > 0.55f) {
        Color(0xFF0F172A)
    } else {
        Color.White
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpandedScreen = maxWidth >= 640.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!isExpandedScreen) {
                    FloatingOrganicPillNavBar(
                        items = navItems,
                        selectedIndex = currentTab,
                        customizationConfig = customizationConfig,
                        onSelect = { tabIdx ->
                            if (tabIdx == 6) {
                                diaryInitialSubTab = 1
                                muralInitialSubTab = 0
                                diaryNewEntryTrigger = 0
                                diarySubTabTrigger++
                            }
                            currentTab = tabIdx
                        }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (isExpandedScreen) {
                    NavigationRail {
                        navItems.forEach { dest ->
                            val selected = currentTab == dest.index
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    if (dest.index == 6) {
                                        diaryInitialSubTab = 1
                                        muralInitialSubTab = 0
                                        diaryNewEntryTrigger = 0
                                        diarySubTabTrigger++
                                    }
                                    currentTab = dest.index
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = dest.label
                                    )
                                },
                                label = { Text(dest.label, maxLines = 1, softWrap = false) },
                                modifier = Modifier.testTag(dest.testTag)
                            )
                        }
                        NavigationRailItem(
                            selected = currentTab == 3,
                            onClick = { currentTab = 3 },
                            icon = {
                                ProfileAvatarBadge(
                                    profileName = customizationConfig.profileName.ifBlank { userProfile?.displayName.orEmpty() },
                                    profileColorHex = customizationConfig.profileColorHex,
                                    profilePhotoPath = customizationConfig.profilePhotoPath,
                                    profilePhotoVersion = customizationConfig.profilePhotoVersion,
                                    profileAvatarBase64 = customizationConfig.profileAvatarBase64.ifBlank { userProfile?.avatarBase64.orEmpty() },
                                    size = 26.dp,
                                    testTag = "rail_profile_avatar"
                                )
                            },
                            label = { Text("Perfil", maxLines = 1, softWrap = false) },
                            modifier = Modifier.testTag("nav_tab_family")
                        )
                    }
                }

                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (isBusy) {
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp)
                    ) {
                        AppUpdateTopPillBanner(
                            updateState = updateState,
                            onOpenUpdateModal = { updateManager.reopenUpdateModal() },
                            onClearUpgradedBanner = { updateManager.clearJustUpgradedBanner() }
                        )
                    }

                    // Slim Unified Top Header Bar on all main screens (Hub, Agenda, Saúde, Diário, Finanças)
                    // Includes Search toggle (on Hub), "+" Quick Creation button, Microphone Voice button, and Profile Chip
                    if (currentTab in listOf(0, 1, 2, 5, 6)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 760.dp)
                                .padding(horizontal = 16.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                modifier = Modifier
                                    .weight(1f)
                                    .padding(end = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = when (currentTab) {
                                        0 -> "🏠 ${household.name.ifBlank { "Omni Família" }}"
                                        1 -> "📅 Agenda & Rotina"
                                        2 -> "💳 Finanças & Cartões"
                                        5 -> if (customizationConfig.diabetesEnabled) "🩺 Saúde & Glicemia" else "🩺 Saúde"
                                        6 -> if (currentActiveDiarySubTab == 0) "🔒 Diário Privado" else "🛒 Compras & Casa"
                                        else -> "Omni"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false)
                                )
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f),
                                    modifier = Modifier
                                        .size(30.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            val category = when (currentTab) {
                                                0 -> com.example.data.OmniGuideCategory.HUB
                                                1 -> com.example.data.OmniGuideCategory.AGENDA_VOICE
                                                2 -> com.example.data.OmniGuideCategory.FINANCES
                                                5 -> com.example.data.OmniGuideCategory.HEALTH
                                                6 -> if (currentActiveDiarySubTab == 1) {
                                                    com.example.data.OmniGuideCategory.MURAL_SHOPPING
                                                } else {
                                                    com.example.data.OmniGuideCategory.DIARY
                                                }
                                                else -> com.example.data.OmniGuideCategory.ALL
                                            }
                                            openOmniGuide(category)
                                        }
                                        .testTag("top_bar_help_guide_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                            contentDescription = "Como Usar o Omni",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                // Discrete search toggle button on Hub
                                if (currentTab == 0) {
                                    Surface(
                                        shape = CircleShape,
                                        color = if (hubSearchVisible) {
                                            activeModuleAccentColor.copy(alpha = 0.22f)
                                        } else {
                                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                        },
                                        border = if (hubSearchVisible) {
                                            BorderStroke(1.dp, activeModuleAccentColor.copy(alpha = 0.6f))
                                        } else null,
                                        modifier = Modifier
                                            .size(32.dp)
                                            .clip(CircleShape)
                                            .clickable { hubSearchVisible = !hubSearchVisible }
                                            .testTag("top_bar_hub_search_btn")
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Icon(
                                                imageVector = Icons.Default.Search,
                                                contentDescription = "Buscar no Hub",
                                                tint = if (hubSearchVisible) activeModuleAccentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }

                                // Discreet small notebook icon for Private Diary (requires PIN/Biometrics only when lock is enabled)
                                val isDiaryActive = currentTab == 6 && currentActiveDiarySubTab == 0
                                val diaryIconColor = Color(customizationConfig.diaryColorHex)
                                Surface(
                                    shape = CircleShape,
                                    color = if (isDiaryActive) {
                                        diaryIconColor.copy(alpha = 0.22f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.48f)
                                    },
                                    border = if (isDiaryActive) {
                                        BorderStroke(1.dp, diaryIconColor.copy(alpha = 0.6f))
                                    } else null,
                                    modifier = Modifier
                                        .size(32.dp)
                                        .clip(CircleShape)
                                        .clickable {
                                            if (isDiaryActive) {
                                                currentTab = previousNonDiaryTab
                                                diaryInitialSubTab = 1
                                                diarySubTabTrigger++
                                            } else {
                                                if (currentTab != 6 || currentActiveDiarySubTab != 0) {
                                                    previousNonDiaryTab = currentTab
                                                }
                                                diaryInitialSubTab = 0
                                                diaryNewEntryTrigger = 0
                                                diarySubTabTrigger++
                                                currentTab = 6
                                            }
                                        }
                                        .testTag("top_bar_open_diary_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isDiaryActive) Icons.Default.Book else Icons.Outlined.Book,
                                            contentDescription = "Abrir Diário",
                                            tint = if (isDiaryActive) diaryIconColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }

                                // Circular filled "+" button in active module color -> opens Quick Create Omni modal
                                Surface(
                                    shape = CircleShape,
                                    color = activeModuleAccentColor,
                                    shadowElevation = 2.dp,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { showQuickCreateChooserModal = true }
                                        .testTag("top_bar_quick_add_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Add,
                                            contentDescription = "Criação Rápida Omni",
                                            tint = onActiveModuleAccentColor,
                                            modifier = Modifier.size(19.dp)
                                        )
                                    }
                                }

                                // Separate circular Microphone button in active module color -> 1-tap Voice Command
                                Surface(
                                    shape = CircleShape,
                                    color = activeModuleAccentColor.copy(alpha = 0.16f),
                                    border = BorderStroke(1.dp, activeModuleAccentColor.copy(alpha = 0.5f)),
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .clickable { triggerVoiceCommandInOneTap() }
                                        .testTag("top_bar_voice_command_btn")
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Default.Mic,
                                            contentDescription = "Comando de Voz Inteligente",
                                            tint = activeModuleAccentColor,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }

                                // Profile Chip & Avatar
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { currentTab = 3 }
                                        .testTag("top_bar_open_profile_btn")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Text(
                                            text = customizationConfig.profileName.ifBlank { "Perfil" }.split(" ").firstOrNull() ?: "Perfil",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                        ProfileAvatarBadge(
                                            profileName = customizationConfig.profileName.ifBlank { userProfile?.displayName.orEmpty() },
                                            profileColorHex = customizationConfig.profileColorHex,
                                            profilePhotoPath = customizationConfig.profilePhotoPath,
                                            profilePhotoVersion = customizationConfig.profilePhotoVersion,
                                            profileAvatarBase64 = customizationConfig.profileAvatarBase64.ifBlank { userProfile?.avatarBase64.orEmpty() },
                                            size = 24.dp,
                                            testTag = "top_bar_profile_avatar"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // In-App Ringing Alarm Alert Card with "Parar Alarme" & "Soneca (5 min)"
                    AnimatedVisibility(visible = activeRingingAlarm != null) {
                        activeRingingAlarm?.let { ringing ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 760.dp)
                                    .padding(horizontal = 16.dp, vertical = 8.dp)
                                    .testTag("in_app_ringing_alarm_card"),
                                shape = RoundedCornerShape(22.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.errorContainer
                                ),
                                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp)
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Text(
                                        text = "⏰ ${ringing.title}",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Text(
                                        text = ringing.message,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onErrorContainer
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        androidx.compose.material3.Button(
                                            onClick = {
                                                com.example.alarm.TaskTonePreviewPlayer.stopAllAudio(
                                                    context = context,
                                                    dismissRingingNotification = true
                                                )
                                                localStudioBanner = "⏹️ Alarme interrompido com sucesso."
                                            },
                                            colors = androidx.compose.material3.ButtonDefaults.buttonColors(
                                                containerColor = MaterialTheme.colorScheme.error,
                                                contentColor = MaterialTheme.colorScheme.onError
                                            ),
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .weight(1.2f)
                                                .testTag("btn_stop_ringing_alarm_now")
                                        ) {
                                            Text("⏹️ Parar Alarme", fontWeight = FontWeight.ExtraBold)
                                        }
                                        androidx.compose.material3.OutlinedButton(
                                            onClick = {
                                                com.example.alarm.TaskTonePreviewPlayer.stopAllAudio(
                                                    context = context,
                                                    dismissRingingNotification = true
                                                )
                                                com.example.alarm.AlarmScheduler.scheduleSnoozeAlarm(
                                                    context = context,
                                                    notificationId = ringing.notificationId,
                                                    title = ringing.title,
                                                    message = ringing.message,
                                                    soundUriString = ringing.soundUriString,
                                                    vibrate = ringing.vibrate,
                                                    isBillReminder = ringing.isBillReminder,
                                                    snoozeMinutes = 5
                                                )
                                                localStudioBanner = "💤 Soneca ativada: o alarme tocará novamente em 5 minutos."
                                            },
                                            shape = RoundedCornerShape(50),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("btn_snooze_ringing_alarm_now")
                                        ) {
                                            Text("💤 Soneca (5 min)", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    AnimatedVisibility(visible = activeBanner != null) {
                        activeBanner?.let { msg ->
                            Card(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 760.dp)
                                    .padding(horizontal = 16.dp, vertical = 8.dp),
                                shape = RoundedCornerShape(20.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = msg,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.weight(1f)
                                    )
                                    val undoHandler = lastVoiceUndoAction
                                    if (undoHandler != null) {
                                        androidx.compose.material3.TextButton(
                                            onClick = {
                                                undoHandler()
                                                lastVoiceUndoAction = null
                                                localStudioBanner = "↩️ Última ação por voz desfeita."
                                            },
                                            modifier = Modifier.testTag("btn_banner_undo_voice_action")
                                        ) {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Filled.Undo,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.size(4.dp))
                                            Text("Desfazer", fontWeight = FontWeight.Bold)
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            localStudioBanner = null
                                            lastVoiceUndoAction = null
                                            viewModel.clearStatusBanner()
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Fechar aviso"
                                        )
                                    }
                                }
                            }
                        }
                    }

                    when (currentTab) {
                        0 -> OmniFirstVisitTipBanner(
                            tipId = com.example.data.OmniFirstVisitTipId.HUB,
                            refreshTrigger = firstVisitTipsRefreshVersion,
                            onOpenGuide = openOmniGuide,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 760.dp)
                                .padding(horizontal = 16.dp)
                        )
                        2 -> if (selectedBankForDetailId == null) {
                            OmniFirstVisitTipBanner(
                                tipId = com.example.data.OmniFirstVisitTipId.FINANCES,
                                refreshTrigger = firstVisitTipsRefreshVersion,
                                onOpenGuide = openOmniGuide,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .widthIn(max = 760.dp)
                                    .padding(horizontal = 16.dp)
                            )
                        }
                        5 -> OmniFirstVisitTipBanner(
                            tipId = com.example.data.OmniFirstVisitTipId.HEALTH_DOCS,
                            refreshTrigger = firstVisitTipsRefreshVersion,
                            onOpenGuide = openOmniGuide,
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 760.dp)
                                .padding(horizontal = 16.dp)
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 760.dp)
                    ) {
                        when (currentTab) {
                            // 0: HUB DA FAMÍLIA
                            0 -> FamilyHubScreen(
                                selectedYearMonth = selectedYearMonth,
                                userProfile = userProfile,
                                household = household,
                                tasks = tasks,
                                transactions = transactions,
                                subscriptions = subscriptions,
                                savingsGoals = savingsGoals,
                                loans = loans,
                                currentUserId = activeUserId,
                                customizationConfig = customizationConfig,
                                healthState = healthState,
                                healthRepo = healthRepo,
                                diaryState = diaryState,
                                userEmail = userEmail,
                                hubSearchVisible = hubSearchVisible,
                                onDismissHubSearch = { hubSearchVisible = false },
                                onRequestGoogleLogin = onSignOut,
                                onIncrementHealthTracker = { dateIso, trackerId, step ->
                                    healthRepo.incrementTrackerProgress(dateIso, trackerId, step)
                                },
                                onNextShiftQuote = { diaryRepo.refreshShiftQuote(forceNewQuote = true) },
                                onOpenHealthScreen = { currentTab = 5 },
                                onOpenDiaryScreen = {
                                    previousNonDiaryTab = 0
                                    diaryInitialSubTab = 0
                                    diaryNewEntryTrigger = 0
                                    diarySubTabTrigger++
                                    currentTab = 6
                                },
                                onOpenFamilyMuralScreen = {
                                    diaryInitialSubTab = 1
                                    muralInitialSubTab = 1
                                    diaryNewEntryTrigger = 0
                                    diarySubTabTrigger++
                                    currentTab = 6
                                },
                                onOpenShoppingListScreen = {
                                    diaryInitialSubTab = 1
                                    muralInitialSubTab = 0
                                    diaryNewEntryTrigger = 0
                                    diarySubTabTrigger++
                                    currentTab = 6
                                },
                                onShiftMonth = { viewModel.shiftMonth(it) },
                                onToggleTask = { viewModel.toggleTaskCompletion(context, it, com.example.data.DateCalendarUtils.todayEpochDay()) },
                                onPostSubscriptionNow = { viewModel.postSingleSubscriptionNow(it) },
                                onOpenNewTaskDialog = {
                                    editingTask = null
                                    presetTaskStartHour = 9
                                    presetTaskStartMinute = 0
                                    presetTaskDuration = 30
                                    presetTaskIsInbox = false
                                    presetTaskScope = com.example.data.PrivacyScope.FAMILY
                                    showAddTaskDialog = true
                                },
                                onOpenNewTransactionDialog = {
                                    editingTransaction = null
                                    showAddTransactionDialog = true
                                },
                                onOpenAgendaScreen = { currentTab = 1 },
                                onOpenFinanceScreen = { subSec ->
                                    financeSubSection = subSec
                                    currentTab = 2
                                },
                                onOpenProfileSettings = { currentTab = 3 },
                                onToggleFinancePrivacy = {
                                    customizationRepo.toggleFinancePrivacyHideValues()
                                },
                                onToggleMuralItem = { itemId ->
                                    viewModel.toggleMuralItem(
                                        context = context,
                                        itemId = itemId,
                                        checkedBy = customizationConfig.profileName.ifBlank { "Família" },
                                        checkedByColorHex = customizationConfig.profileColorHex
                                    )
                                },
                                onDeleteMuralItem = { itemId ->
                                    viewModel.deleteMuralItem(context, itemId)
                                },
                                onAddQuickMuralItem = { title, category, quantity ->
                                    viewModel.addMuralItem(
                                        context = context,
                                        title = title,
                                        category = category,
                                        addedBy = customizationConfig.profileName.ifBlank { "Família" },
                                        addedByColorHex = customizationConfig.profileColorHex,
                                        isNote = false,
                                        quantity = quantity
                                    )
                                },
                                onAddQuickMuralNote = { title, importanceLevel ->
                                    viewModel.addMuralItem(
                                        context = context,
                                        title = title,
                                        category = "Recados",
                                        addedBy = customizationConfig.profileName.ifBlank { "Família" },
                                        addedByColorHex = customizationConfig.profileColorHex,
                                        isNote = true,
                                        pinned = importanceLevel == com.example.data.MuralImportanceLevel.MUITO_IMPORTANTE,
                                        importanceLevel = importanceLevel
                                    )
                                },
                                onAddQuickMuralNoteWithSchedule = { title, importanceLevel, dueDateBr, dueTimeHHmm, alarmEnabled ->
                                    viewModel.addMuralItem(
                                        context = context,
                                        title = title,
                                        category = "Recados",
                                        addedBy = customizationConfig.profileName.ifBlank { "Família" },
                                        addedByColorHex = customizationConfig.profileColorHex,
                                        isNote = true,
                                        pinned = importanceLevel == com.example.data.MuralImportanceLevel.MUITO_IMPORTANTE,
                                        importanceLevel = importanceLevel,
                                        dueDateBr = dueDateBr,
                                        dueTimeHHmm = dueTimeHHmm,
                                        alarmEnabled = alarmEnabled
                                    )
                                },
                                onUpdateMuralItem = { itemId, title, importanceLevel, dueDateBr, dueTimeHHmm, alarmEnabled ->
                                    viewModel.updateMuralItem(
                                        context = context,
                                        itemId = itemId
                                    ) { existing ->
                                        existing.copy(
                                            title = title,
                                            importanceLevel = importanceLevel,
                                            pinned = importanceLevel == com.example.data.MuralImportanceLevel.MUITO_IMPORTANTE || existing.pinned,
                                            dueDateBr = dueDateBr,
                                            dueTimeHHmm = dueTimeHHmm,
                                            alarmEnabled = alarmEnabled,
                                            updatedBy = customizationConfig.profileName.ifBlank { "Família" },
                                            updatedAtEpochMs = System.currentTimeMillis()
                                        )
                                    }
                                    if (alarmEnabled && dueDateBr.isNotBlank()) {
                                        com.example.alarm.AlarmScheduler.scheduleMuralNoteAlarm(
                                            context = context,
                                            noteId = itemId,
                                            title = title,
                                            importanceLabel = com.example.data.MuralImportanceLevel.labelPt(importanceLevel),
                                            dueDateBr = dueDateBr,
                                            dueTimeHHmm = dueTimeHHmm
                                        )
                                    } else {
                                        com.example.alarm.AlarmScheduler.cancelMuralNoteAlarm(context, itemId)
                                    }
                                },
                                customizationRepo = customizationRepo,
                                onSyncPregnancyConfigToCloud = { dpp, mode ->
                                    viewModel.updateHouseholdPregnancyConfig(dpp, mode)
                                },
                                onSyncBabyIdentityToCloud = { bName, bGender ->
                                    viewModel.updateHouseholdBabyIdentity(bName, bGender)
                                }
                            )

                            // 1: AGENDA & TIME BLOCKING
                            1 -> TasksCalendarScreen(
                                selectedYearMonth = selectedYearMonth,
                                selectedEpochDay = selectedEpochDay,
                                tasks = tasks,
                                subscriptions = subscriptions,
                                transactions = transactions,
                                customizationConfig = customizationConfig,
                                customizationRepo = customizationRepo,
                                household = household,
                                onShiftMonth = { viewModel.shiftMonth(it) },
                                onSelectEpochDay = { viewModel.selectEpochDay(it) },
                                onToggleTask = { viewModel.toggleTaskCompletion(context, it, selectedEpochDay) },
                                onToggleTaskEssential = { viewModel.toggleTaskEssential(it) },
                                onToggleSubtask = { task, subtaskId -> viewModel.toggleSubtaskDone(task, subtaskId) },
                                onScheduleInboxTask = { task, epochDay, hour, minute, duration ->
                                    viewModel.scheduleInboxTask(context, task, epochDay, hour, minute, duration)
                                },
                                onPostSubscriptionNow = { viewModel.postSingleSubscriptionNow(it) },
                                onPayCreditInvoiceNow = { accId, accName ->
                                    viewModel.payAllCreditForMonth(selectedYearMonth, accId, accName)
                                },
                                onUpdateSubscriptionRingtone = { bill, ringtone ->
                                    viewModel.updateSubscriptionRingtone(bill, ringtone)
                                },
                                onEditTask = { taskToEdit ->
                                    editingTask = taskToEdit
                                },
                                onDeleteTask = { viewModel.deleteTask(context, it) },
                                onOpenNewTaskDialog = {
                                    editingTask = null
                                    presetTaskStartHour = 9
                                    presetTaskStartMinute = 0
                                    presetTaskDuration = 30
                                    presetTaskIsInbox = false
                                    presetTaskScope = com.example.data.PrivacyScope.FAMILY
                                    showAddTaskDialog = true
                                },
                                onOpenNewTaskWithPreset = { startHour, startMinute, suggestedDur, isInbox, defaultScope ->
                                    editingTask = null
                                    presetTaskStartHour = startHour
                                    presetTaskStartMinute = startMinute
                                    presetTaskDuration = suggestedDur
                                    presetTaskIsInbox = isInbox
                                    presetTaskScope = defaultScope
                                    showAddTaskDialog = true
                                }
                            )

                            // 2: FINANÇAS DA FAMÍLIA (3 Abas + Página Exclusiva do Banco)
                            2 -> {
                                val selectedBankForDetail = remember(selectedBankForDetailId, visibleBankAccounts) {
                                    visibleBankAccounts.firstOrNull { it.id == selectedBankForDetailId }
                                }
                                if (selectedBankForDetail != null) {
                                    BankDetailScreen(
                                        account = selectedBankForDetail,
                                        allAccounts = visibleBankAccounts,
                                        allTransactions = transactions,
                                        selectedYearMonth = selectedYearMonth,
                                        currentUserId = activeUserId,
                                        hideValues = customizationConfig.financePrivacyHideValues,
                                        onToggleHideValues = {
                                            customizationRepo.toggleFinancePrivacyHideValues()
                                        },
                                        onBack = { selectedBankForDetailId = null },
                                        onSaveBankAccount = { viewModel.saveBankAccount(it, context) },
                                        onOpenFullAccountEditor = {
                                            selectedBankForDetailId = null
                                            financeSubSection = 1
                                        },
                                        onOpenNewTransactionForBank = { bankAcc ->
                                            editingTransaction = null
                                            isRepeatingTransaction = false
                                            presetTransactionAccountId = bankAcc.id
                                            showAddTransactionDialog = true
                                        },
                                        onEditTransaction = { tx ->
                                            editingTransaction = tx
                                            isRepeatingTransaction = false
                                        },
                                        onRepeatTransaction = { tx ->
                                            editingTransaction = tx
                                            isRepeatingTransaction = true
                                            showAddTransactionDialog = true
                                        },
                                        onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                        onSetCreditTransactionPaid = { tx, paid, accId, accName ->
                                            viewModel.setCreditTransactionPaid(tx, paid, accId, accName)
                                        },
                                        onPayCreditCardInvoice = { ym, cardId, cardName, payId, payName, amt ->
                                            viewModel.payCreditCardInvoice(ym, cardId, cardName, payId, payName, amt)
                                        },
                                        onAdjustInvoiceAmount = { ym, cardAcc, targetTotalBrl ->
                                            viewModel.adjustCreditInvoiceAmount(ym, cardAcc, targetTotalBrl)
                                        },
                                        onBatchImportStatement = { targetAcc, items ->
                                            viewModel.batchImportStatementTransactions(
                                                account = targetAcc,
                                                items = items,
                                                privacyScope = com.example.data.PrivacyScope.FAMILY,
                                                overrideMemberColorHex = customizationConfig.profileColorHex
                                            )
                                        }
                                    )
                                } else {
                                    val showInvestmentsSubTab = customizationConfig.investmentsEnabled ||
                                        investments.isNotEmpty() ||
                                        investmentDividends.isNotEmpty()
                                    LaunchedEffect(showInvestmentsSubTab) {
                                        if (!showInvestmentsSubTab && financeSubSection == 3) {
                                            financeSubSection = 0
                                        }
                                    }
                                    Column(modifier = Modifier.fillMaxSize()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 16.dp, vertical = 6.dp)
                                                .horizontalScroll(rememberScrollState()),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            val financeSubTabs = buildList {
                                                add(0 to "Resumo")
                                                add(1 to "Contas & Cartões")
                                                add(2 to "Metas & Fixas")
                                                if (showInvestmentsSubTab) {
                                                    add(3 to "📈 Investimentos")
                                                }
                                            }
                                            financeSubTabs.forEach { (idx, title) ->
                                                FilterChip(
                                                    selected = financeSubSection == idx,
                                                    onClick = { financeSubSection = idx },
                                                    label = {
                                                        Text(
                                                            text = title,
                                                            fontWeight = FontWeight.Bold,
                                                            maxLines = 1,
                                                            softWrap = false,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    },
                                                    shape = com.example.ui.theme.omniOrganicButtonShape(),
                                                    modifier = Modifier.testTag("finance_subtab_$idx")
                                                )
                                            }
                                        }

                                        Box(modifier = Modifier.weight(1f)) {
                                            when (financeSubSection) {
                                                0 -> DashboardScreen(
                                                    selectedYearMonth = selectedYearMonth,
                                                    household = household,
                                                    transactions = transactions,
                                                    subscriptions = subscriptions,
                                                    savingsGoals = savingsGoals,
                                                    loans = loans,
                                                    currentUserId = activeUserId,
                                                    onShiftMonth = { viewModel.shiftMonth(it) },
                                                    onToggleHideValues = {
                                                        customizationRepo.toggleFinancePrivacyHideValues()
                                                    },
                                                    onOpenNewTransactionDialog = {
                                                        editingTransaction = null
                                                        isRepeatingTransaction = false
                                                        presetTransactionAccountId = null
                                                        showAddTransactionDialog = true
                                                    },
                                                    onAutoPostRecurringBills = { viewModel.autoPostDueSubscriptionsForSelectedMonth() },
                                                    onOpenFinanceSubSection = { financeSubSection = it },
                                                    onSelectBankForDetail = { bankAcc ->
                                                        selectedBankForDetailId = bankAcc.id
                                                    },
                                                    onUpdateBudgetPlan = { inc, n, w, s ->
                                                        viewModel.saveHouseholdBudgetPlan(household.name, inc, n, w, s)
                                                    },
                                                    onEditTransaction = { tx ->
                                                        editingTransaction = tx
                                                        isRepeatingTransaction = false
                                                    },
                                                    onRepeatTransaction = { tx ->
                                                        editingTransaction = tx
                                                        isRepeatingTransaction = true
                                                        showAddTransactionDialog = true
                                                    },
                                                    onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                                    onSetCreditTransactionPaid = { tx, paid, accId, accName ->
                                                        viewModel.setCreditTransactionPaid(tx, paid, accId, accName)
                                                    },
                                                    onPayAllCreditForMonth = { ym, accId, accName ->
                                                        viewModel.payAllCreditForMonth(ym, accId, accName)
                                                    },
                                                    onPayCreditCardInvoice = { ym, cardId, cardName, payId, payName, amt ->
                                                        viewModel.payCreditCardInvoice(ym, cardId, cardName, payId, payName, amt)
                                                    },
                                                    onSaveBankAccount = { viewModel.saveBankAccount(it, context) },
                                                    onDeleteBankAccount = { accId, accName ->
                                                        viewModel.deleteBankAccount(accId, accName, context)
                                                    }
                                                )

                                                1 -> FinancesScreen(
                                                    selectedYearMonth = selectedYearMonth,
                                                    household = household,
                                                    bankAccounts = household.bankAccounts,
                                                    transactions = transactions,
                                                    subscriptions = subscriptions,
                                                    savingsGoals = savingsGoals,
                                                    loans = loans,
                                                    currentUserId = activeUserId,
                                                    onShiftMonth = { viewModel.shiftMonth(it) },
                                                    onOpenNewTransactionDialog = {
                                                        editingTransaction = null
                                                        isRepeatingTransaction = false
                                                        presetTransactionAccountId = null
                                                        showAddTransactionDialog = true
                                                    },
                                                    onSelectBankForDetail = { bankAcc ->
                                                        selectedBankForDetailId = bankAcc.id
                                                    },
                                                    onEditTransaction = { tx ->
                                                        editingTransaction = tx
                                                        isRepeatingTransaction = false
                                                    },
                                                    onRepeatTransaction = { tx ->
                                                        editingTransaction = tx
                                                        isRepeatingTransaction = true
                                                        showAddTransactionDialog = true
                                                    },
                                                    onDeleteTransaction = { viewModel.deleteTransaction(it) },
                                                    onSetCreditTransactionPaid = { tx, paid, accId, accName ->
                                                        viewModel.setCreditTransactionPaid(tx, paid, accId, accName)
                                                    },
                                                    onPayAllCreditForMonth = { ym, accId, accName ->
                                                        viewModel.payAllCreditForMonth(ym, accId, accName)
                                                    },
                                                    onPayCreditCardInvoice = { ym, cardId, cardName, payId, payName, amt ->
                                                        viewModel.payCreditCardInvoice(ym, cardId, cardName, payId, payName, amt)
                                                    },
                                                    onSaveBankAccount = { viewModel.saveBankAccount(it, context) },
                                                    onDeleteBankAccount = { accId, accName ->
                                                        viewModel.deleteBankAccount(accId, accName, context)
                                                    },
                                                    onAddSubscription = { title, amountOrig, currency, cat, bucket, dueDay, remDays, autoPost, privacyScope, syncToAgenda, digitableLine, pixCode ->
                                                        viewModel.createSubscriptionBill(
                                                            context = context,
                                                            title = title,
                                                            amountOriginal = amountOrig,
                                                            currency = currency,
                                                            category = cat,
                                                            budgetBucket = bucket,
                                                            dueDayOfMonth = dueDay,
                                                            reminderDaysBefore = remDays,
                                                            autoPostEnabled = autoPost,
                                                            privacyScope = privacyScope,
                                                            syncDueDayToCalendar = syncToAgenda,
                                                            overrideMemberColorHex = customizationConfig.profileColorHex,
                                                            digitableLine = digitableLine,
                                                            pixCode = pixCode
                                                        )
                                                    },
                                                    onUpdateSubscription = { existing, title, amountOrig, currency, cat, bucket, dueDay, remDays, autoPost, privacyScope, _, digitableLine, pixCode ->
                                                        viewModel.updateSubscriptionBill(
                                                            context = context,
                                                            subscriptionId = existing.id,
                                                            title = title,
                                                            amountOriginal = amountOrig,
                                                            currency = currency,
                                                            category = cat,
                                                            budgetBucket = bucket,
                                                            dueDayOfMonth = dueDay,
                                                            reminderDaysBefore = remDays,
                                                            autoPostEnabled = autoPost,
                                                            privacyScope = privacyScope,
                                                            digitableLine = digitableLine,
                                                            pixCode = pixCode
                                                        )
                                                    },
                                                    onPostSubscriptionNow = { viewModel.postSingleSubscriptionNow(it) },
                                                    onAutoPostAllSubscriptions = { viewModel.autoPostDueSubscriptionsForSelectedMonth() },
                                                    onDeleteSubscription = { viewModel.deleteSubscription(it) }
                                                )

                                                2 -> SavingsReportsScreen(
                                                    selectedYearMonth = selectedYearMonth,
                                                    household = household,
                                                    transactions = transactions,
                                                    subscriptions = subscriptions,
                                                    savingsGoals = savingsGoals,
                                                    loans = loans,
                                                    currentUserId = activeUserId,
                                                    onShiftMonth = { viewModel.shiftMonth(it) },
                                                    onOpenNewTransactionDialog = {
                                                        editingTransaction = null
                                                        isRepeatingTransaction = false
                                                        presetTransactionAccountId = null
                                                        showAddTransactionDialog = true
                                                    },
                                                    hasInvestments = investments.isNotEmpty() || investmentDividends.isNotEmpty(),
                                                    onStartInvestmentsPortfolio = {
                                                        customizationRepo.updateInvestmentsModule(true)
                                                        financeSubSection = 3
                                                    },
                                                    onSaveBudgetPlan = { name, income, needs, wants, savings ->
                                                        viewModel.saveHouseholdBudgetPlan(name, income, needs, wants, savings)
                                                    },
                                                    onAddSavingsGoal = { title, target, current, pct, cat, targetYm, purposeOrInst, linkedAccId, linkedAccName, monthlyPaceBrl ->
                                                        viewModel.createSavingsGoal(
                                                            title = title,
                                                            targetAmountBrl = target,
                                                            currentAmountBrl = current,
                                                            incomePercentage = pct,
                                                            category = cat,
                                                            targetYearMonth = targetYm,
                                                            purposeOrInstitution = purposeOrInst,
                                                            linkedAccountId = linkedAccId,
                                                            linkedAccountName = linkedAccName,
                                                            monthlyTargetContributionBrl = monthlyPaceBrl
                                                        )
                                                    },
                                                    onUpdateSavingsGoal = { existing, title, target, current, pct, cat, targetYm, purposeOrInst, linkedAccId, linkedAccName, monthlyPaceBrl ->
                                                        viewModel.updateSavingsGoal(
                                                            goalId = existing.id,
                                                            title = title,
                                                            targetAmountBrl = target,
                                                            currentAmountBrl = current,
                                                            incomePercentage = pct,
                                                            category = cat,
                                                            targetYearMonth = targetYm,
                                                            purposeOrInstitution = purposeOrInst,
                                                            linkedAccountId = linkedAccId,
                                                            linkedAccountName = linkedAccName,
                                                            monthlyTargetContributionBrl = monthlyPaceBrl
                                                        )
                                                    },
                                                    onContributeGoal = { goal, amount, recordInMonth ->
                                                        viewModel.contributeToGoal(goal, amount, recordInMonth)
                                                    },
                                                    onDeleteGoal = { viewModel.deleteSavingsGoal(it) },
                                                    onAddSubscription = { title, amountOrig, currency, cat, bucket, dueDay, remDays, autoPost, privacyScope, syncToAgenda, digitableLine, pixCode ->
                                                        viewModel.createSubscriptionBill(
                                                            context = context,
                                                            title = title,
                                                            amountOriginal = amountOrig,
                                                            currency = currency,
                                                            category = cat,
                                                            budgetBucket = bucket,
                                                            dueDayOfMonth = dueDay,
                                                            reminderDaysBefore = remDays,
                                                            autoPostEnabled = autoPost,
                                                            privacyScope = privacyScope,
                                                            syncDueDayToCalendar = syncToAgenda,
                                                            overrideMemberColorHex = customizationConfig.profileColorHex,
                                                            digitableLine = digitableLine,
                                                            pixCode = pixCode
                                                        )
                                                    },
                                                    onUpdateSubscription = { existing, title, amountOrig, currency, cat, bucket, dueDay, remDays, autoPost, privacyScope, _, digitableLine, pixCode ->
                                                        viewModel.updateSubscriptionBill(
                                                            context = context,
                                                            subscriptionId = existing.id,
                                                            title = title,
                                                            amountOriginal = amountOrig,
                                                            currency = currency,
                                                            category = cat,
                                                            budgetBucket = bucket,
                                                            dueDayOfMonth = dueDay,
                                                            reminderDaysBefore = remDays,
                                                            autoPostEnabled = autoPost,
                                                            privacyScope = privacyScope,
                                                            digitableLine = digitableLine,
                                                            pixCode = pixCode
                                                        )
                                                    },
                                                    onPostSubscriptionNow = { viewModel.postSingleSubscriptionNow(it) },
                                                    onAutoPostAllSubscriptions = { viewModel.autoPostDueSubscriptionsForSelectedMonth() },
                                                    onDeleteSubscription = { viewModel.deleteSubscription(it) },
                                                    onSaveLoan = { loan ->
                                                        viewModel.saveLoan(context, loan)
                                                    },
                                                    onDeleteLoan = { loanId ->
                                                        viewModel.deleteLoan(context, loanId)
                                                    },
                                                    onRegisterLoanPayment = { loan, amt, epoch, accId, accName, notes ->
                                                        viewModel.registerLoanPayment(context, loan, amt, epoch, accId, accName, notes)
                                                    }
                                                )

                                                else -> InvestmentsScreen(
                                                    household = household,
                                                    currentUserId = userProfile?.uid.orEmpty(),
                                                    assets = investments,
                                                    dividends = investmentDividends,
                                                    isRefreshingQuotes = isRefreshingQuotes,
                                                    quoteStatusMessage = quoteStatusMessage,
                                                    onRefreshQuotes = { force ->
                                                        viewModel.refreshPortfolioQuotes(context, force)
                                                    },
                                                    onSaveAsset = { asset, debitMode, accId, accName ->
                                                        viewModel.saveInvestmentAsset(asset, debitMode, accId, accName)
                                                    },
                                                    onContributeAsset = { asset, qty, unitPrice, fees, sourceMode, accId, accName ->
                                                        viewModel.contributeToInvestmentAsset(asset, qty, unitPrice, fees, sourceMode, accId, accName)
                                                    },
                                                    onSellAsset = { asset, qty, unitPrice, fees, destMode, accId, accName ->
                                                        viewModel.sellInvestmentAsset(asset, qty, unitPrice, fees, destMode, accId, accName)
                                                    },
                                                    onUpdateManualPrice = { asset, newPrice, manualLock ->
                                                        viewModel.updateInvestmentPriceManual(asset, newPrice, manualLock)
                                                    },
                                                    onDeleteAsset = { assetId ->
                                                        viewModel.deleteInvestmentAsset(assetId)
                                                    },
                                                    onSaveOrConfirmDividend = { dividend, isConfirming ->
                                                        viewModel.saveOrConfirmDividend(dividend, isConfirming)
                                                    },
                                                    onDeleteDividend = { dividendId ->
                                                        viewModel.deleteInvestmentDividend(dividendId)
                                                    },
                                                    onAdjustBrokerageCash = { scopeFilter, amount, isDeposit, isAbsoluteSet, accId, accName ->
                                                        viewModel.adjustBrokerageCash(scopeFilter, amount, isDeposit, isAbsoluteSet, accId, accName)
                                                    },
                                                    onUpdateClassTargets = { targets ->
                                                        viewModel.updateInvestmentClassTargets(targets)
                                                    },
                                                    onShowBannerMessage = { msg ->
                                                        localStudioBanner = msg
                                                    }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            // 3: MENU DO PERFIL & CONFIGURAÇÕES
                            3 -> FamilySettingsScreen(
                                userProfile = userProfile,
                                household = household,
                                customizationConfig = customizationConfig,
                                customizationRepo = customizationRepo,
                                userEmail = userEmail,
                                syncedItemsTotalCount = tasks.size + transactions.size + subscriptions.size + savingsGoals.size + loans.size + investments.size + investmentDividends.size + household.muralItems.size + diaryState.entries.size + healthState.glucoseRecords.size + healthState.bloodPressureRecords.size + healthState.babyVaccines.size,
                                onForceCloudSyncNow = {
                                    viewModel.forceFullCloudSyncNow(
                                        context = context,
                                        displayNameHint = customizationConfig.profileName,
                                        avatarBase64Hint = customizationConfig.profileAvatarBase64
                                    )
                                },
                                onUpdateProfileIdentity = { displayName, memberColorHex ->
                                    viewModel.updateUserProfileIdentity(displayName, memberColorHex)
                                },
                                onUpdateAvatarBase64 = { base64 ->
                                    viewModel.updateUserAvatarBase64(base64)
                                },
                                onJoinHousehold = { code, famName ->
                                    viewModel.joinOrCreateHousehold(code, famName)
                                },
                                onToggleInviteOpen = { inviteOpen ->
                                    viewModel.setHouseholdInviteOpen(inviteOpen)
                                },
                                onCreateNewFamily = { famName, customCode ->
                                    viewModel.createNewFamily(famName, customCode)
                                },
                                onSaveFamilyMember = { member ->
                                    viewModel.saveFamilyMember(member)
                                },
                                onRemoveFamilyMember = { memberId, memberName ->
                                    viewModel.removeFamilyMember(memberId, memberName)
                                },
                                onChangeThemeMode = { mode ->
                                    customizationRepo.updateThemeMode(mode)
                                    viewModel.setThemeMode(mode)
                                },
                                onSyncMemberThemeProfilesToCloud = {
                                    viewModel.syncMemberThemeProfilesToCloud(
                                        customizationRepo.currentMemberThemeProfilesPayload()
                                    )
                                },
                                updateState = updateState,
                                updateManager = updateManager,
                                onBuildFullBackupJson = {
                                    com.example.data.OmniBackupAndMigrationManager.exportFullBackupJson(
                                        context = context,
                                        household = household,
                                        tasks = tasks,
                                        transactions = transactions,
                                        subscriptions = subscriptions,
                                        savingsGoals = savingsGoals,
                                        healthState = healthState,
                                        diaryState = diaryState
                                    )
                                },
                                onRestoreBackupFromUri = { uri ->
                                    coroutineScope.launch {
                                        val activeHouseId = household.householdId.ifBlank { userProfile?.householdId ?: "FAM_PADRAO" }
                                        val res = com.example.data.OmniBackupAndMigrationManager.restoreBackupFromUri(
                                            context = context,
                                            sourceUri = uri,
                                            activeHouseholdId = activeHouseId,
                                            currentHousehold = household,
                                            currentTasks = tasks,
                                            currentTransactions = transactions,
                                            repository = migrationRepository,
                                            healthRepo = healthRepo,
                                            diaryRepo = diaryRepo
                                        )
                                        res.onSuccess { summary ->
                                            localStudioBanner = summary.toSummaryMessagePt(isRestore = true)
                                        }.onFailure { err ->
                                            localStudioBanner = "Falha ao restaurar backup: ${err.localizedMessage ?: "arquivo inválido"}"
                                        }
                                    }
                                },
                                onBackToHub = { currentTab = 0 },
                                onShowMessage = { localStudioBanner = it },
                                onSignOut = onSignOut,
                                onSyncPregnancyConfigToCloud = { dpp, mode ->
                                    viewModel.updateHouseholdPregnancyConfig(dpp, mode)
                                },
                                onSyncBabyIdentityToCloud = { bName, bGender ->
                                    viewModel.updateHouseholdBabyIdentity(bName, bGender)
                                },
                                onSyncMemberHealthSettingsToCloud = { settingsMap ->
                                    viewModel.syncMemberHealthSettingsToCloud(settingsMap)
                                    viewModel.syncMemberThemeProfilesToCloud(
                                        customizationRepo.currentMemberThemeProfilesPayload()
                                    )
                                },
                                onSyncGeminiApiKeyToCloud = { key ->
                                    viewModel.updateHouseholdGeminiApiKey(key)
                                },
                                onReplayGuidedOnboarding = {
                                    showModularOnboardingModal = true
                                },
                                onOpenGuide = openOmniGuide,
                                externalExpandSectionTrigger = profileExpandSectionTrigger,
                                externalExpandSectionIndex = profileExpandSectionIndex
                            )

                            // 5: SAÚDE (3 SUB-ABAS: Rotina, Documentos, Consultas & Dúvidas)
                            5 -> HealthModuleScreen(
                                selectedEpochDay = selectedEpochDay,
                                customizationConfig = customizationConfig,
                                customizationRepo = customizationRepo,
                                healthRepo = healthRepo,
                                onCreateHealthFinanceExpense = { title, amountBrl, category, scope ->
                                    viewModel.createTransaction(
                                        title = title,
                                        amountOriginal = amountBrl,
                                        currency = "BRL",
                                        type = "EXPENSE",
                                        budgetBucket = "NEEDS",
                                        category = category,
                                        dateEpochDay = selectedEpochDay,
                                        privacyScope = scope,
                                        generateCalendarTask = true,
                                        overrideMemberColorHex = customizationConfig.profileColorHex
                                    )
                                },
                                onShowBannerMessage = { localStudioBanner = it },
                                household = household,
                                userProfile = userProfile,
                                pendingGlucoseSlotFromNotification = pendingGlucoseSlot,
                                onConsumePendingGlucoseSlot = onConsumeGlucoseSlot,
                                onAddSupplyToMural = { supplyTitle ->
                                    viewModel.addMuralItem(
                                        context = context,
                                        title = supplyTitle,
                                        category = "Farmácia",
                                        addedBy = customizationConfig.profileName.ifBlank { userProfile?.displayName ?: "Família" },
                                        addedByColorHex = customizationConfig.profileColorHex,
                                        isNote = false,
                                        quantity = "1 cx"
                                    )
                                },
                                onSyncPregnancyConfigToCloud = { dpp, mode ->
                                    viewModel.updateHouseholdPregnancyConfig(dpp, mode)
                                },
                                onSyncBabyIdentityToCloud = { bName, bGender ->
                                    viewModel.updateHouseholdBabyIdentity(bName, bGender)
                                },
                                onSyncMemberHealthSettingsToCloud = { settingsMap ->
                                    viewModel.syncMemberHealthSettingsToCloud(settingsMap)
                                },
                                onScheduleOrderInAgenda = { docTitle, memberName, memberId, dateEpochDay, alarmHour, alarmMinute, location, notes, existingLinkedTaskId, onTaskLinked ->
                                    viewModel.scheduleOrUpdateMedicalOrderTask(
                                        context = context,
                                        docTitle = docTitle,
                                        memberName = memberName,
                                        memberId = memberId,
                                        dateEpochDay = dateEpochDay,
                                        alarmHour = alarmHour,
                                        alarmMinute = alarmMinute,
                                        location = location,
                                        notes = notes,
                                        existingLinkedTaskId = existingLinkedTaskId,
                                        onTaskLinked = onTaskLinked
                                    )
                                },
                                onMarkLinkedTaskCompleted = { taskId, completed ->
                                    viewModel.setLinkedMedicalOrderTaskCompleted(context, taskId, completed)
                                },
                                onDeleteLinkedTask = { taskId ->
                                    viewModel.deleteLinkedMedicalOrderTask(context, taskId)
                                },
                                onScheduleVaccineInAgenda = { vaccineName, doseLabel, babyDisplayLabel, dateEpochDay, alarmHour, alarmMinute, notes, existingLinkedTaskId, onTaskLinked ->
                                    viewModel.scheduleOrUpdateBabyVaccineTask(
                                        context = context,
                                        vaccineName = vaccineName,
                                        doseLabel = doseLabel,
                                        babyDisplayLabel = babyDisplayLabel,
                                        dateEpochDay = dateEpochDay,
                                        alarmHour = alarmHour,
                                        alarmMinute = alarmMinute,
                                        notes = notes,
                                        existingLinkedTaskId = existingLinkedTaskId,
                                        onTaskLinked = onTaskLinked
                                    )
                                },
                                externalHealthSubTab = healthTargetSubTab,
                                externalHealthSubTabTrigger = healthTargetSubTabTrigger
                            )

                            // 6: DIÁRIO PRIVADO (BLOQUEADO) & MURAL DA FAMÍLIA (COMPARTILHADO)
                            6 -> PrivateDiaryScreen(
                                initialEpochDay = selectedEpochDay,
                                initialSubTab = diaryInitialSubTab,
                                initialMuralSubTab = muralInitialSubTab,
                                customizationConfig = customizationConfig,
                                customizationRepo = customizationRepo,
                                diaryRepo = diaryRepo,
                                householdMuralItems = household.muralItems,
                                onAddMuralItem = { title, notes, category, isNote, pinned, quantity, importanceLevel, dueDateBr, dueTimeHHmm, alarmEnabled ->
                                    viewModel.addMuralItem(
                                        context = context,
                                        title = title,
                                        notes = notes,
                                        category = category,
                                        addedBy = customizationConfig.profileName.ifBlank { "Família" },
                                        addedByColorHex = customizationConfig.profileColorHex,
                                        isNote = isNote,
                                        pinned = pinned,
                                        quantity = quantity,
                                        importanceLevel = importanceLevel,
                                        dueDateBr = dueDateBr,
                                        dueTimeHHmm = dueTimeHHmm,
                                        alarmEnabled = alarmEnabled
                                    )
                                },
                                onUpdateMuralItem = { itemId, title, notes, category, quantity, importanceLevel, pinned, dueDateBr, dueTimeHHmm, alarmEnabled ->
                                    viewModel.updateMuralItem(
                                        context = context,
                                        itemId = itemId
                                    ) { existing ->
                                        existing.copy(
                                            title = title,
                                            notes = notes,
                                            category = category,
                                            quantity = quantity,
                                            importanceLevel = importanceLevel,
                                            pinned = pinned,
                                            dueDateBr = dueDateBr,
                                            dueTimeHHmm = dueTimeHHmm,
                                            alarmEnabled = alarmEnabled,
                                            updatedBy = customizationConfig.profileName.ifBlank { "Família" },
                                            updatedAtEpochMs = System.currentTimeMillis()
                                        )
                                    }
                                },
                                onToggleMuralItem = { itemId ->
                                    viewModel.toggleMuralItem(
                                        context = context,
                                        itemId = itemId,
                                        checkedBy = customizationConfig.profileName.ifBlank { "Família" },
                                        checkedByColorHex = customizationConfig.profileColorHex
                                    )
                                },
                                onTogglePinMuralItem = { itemId ->
                                    viewModel.togglePinMuralItem(context, itemId)
                                },
                                onClearCompletedMuralItems = { category ->
                                    viewModel.clearCompletedMuralItems(context, category)
                                },
                                onDeleteMuralItem = { itemId ->
                                    viewModel.deleteMuralItem(context, itemId)
                                },
                                priceSearchCity = loadedHousehold?.priceSearchCity?.takeIf { it.isNotBlank() }
                                    ?: customizationConfig.priceSearchCity.ifBlank { "Rio de Janeiro - RJ" },
                                priceHistory = (priceHistoryState as? UiState.Success)?.data.orEmpty(),
                                bankAccounts = visibleBankAccounts,
                                onUpdatePriceSearchCity = { city ->
                                    viewModel.updatePriceSearchCity(context, city)
                                },
                                onUpdateAlwaysUseFreePriceEstimate = { alwaysFree ->
                                    customizationRepo.updateAlwaysUseFreePriceEstimate(alwaysFree)
                                },
                                onApplyShoppingQuotes = { quotes, banner ->
                                    viewModel.applyShoppingQuotes(context, quotes, banner)
                                },
                                onMarkShoppingItemWithPaidPrice = { itemId, markCompleted, unitPricePaid, storeName ->
                                    viewModel.markShoppingItemWithPaidPrice(
                                        context = context,
                                        itemId = itemId,
                                        markCompleted = markCompleted,
                                        unitPricePaidBrl = unitPricePaid,
                                        storeName = storeName,
                                        checkedBy = customizationConfig.profileName.ifBlank { "Família" },
                                        checkedByColorHex = customizationConfig.profileColorHex
                                    )
                                },
                                onDeletePriceHistoryEntry = { entryId ->
                                    viewModel.deletePriceHistoryEntry(entryId)
                                },
                                onApplyFiscalReceiptImport = { receipt, selectedItems, saveHist, checkList, createTx, targetAcc ->
                                    viewModel.applyFiscalReceiptImport(
                                        context = context,
                                        receipt = receipt,
                                        selectedItems = selectedItems,
                                        saveToPriceHistory = saveHist,
                                        checkMatchingShoppingItems = checkList,
                                        createFinanceExpense = createTx,
                                        targetAccount = targetAcc
                                    )
                                },
                                onShowBannerMessage = { localStudioBanner = it },
                                externalSubTabTrigger = diarySubTabTrigger,
                                requestNewDiaryEntryTrigger = diaryNewEntryTrigger,
                                onConsumeNewDiaryEntryRequest = { diaryNewEntryTrigger = 0 },
                                onActiveSubTabChanged = { currentActiveDiarySubTab = it },
                                onBackFromDiary = {
                                    diaryInitialSubTab = 1
                                    muralInitialSubTab = 0
                                    diarySubTabTrigger++
                                    currentTab = previousNonDiaryTab
                                },
                                firstVisitTipsRefreshTrigger = firstVisitTipsRefreshVersion,
                                onOpenGuide = openOmniGuide
                            )
                        }
                    }
                }
            }
        }
    }

    if (showOmniGuideScreen) {
        OmniGuideScreen(
            customizationConfig = customizationConfig,
            initialCategory = com.example.data.OmniGuideCategory.fromId(guideInitialCategoryId),
            onClose = { showOmniGuideScreen = false },
            onNavigateToDestination = navigateFromGuideDestination,
            onTipsReset = { firstVisitTipsRefreshVersion++ },
            onShowMessage = { localStudioBanner = it }
        )
    }

    // Real-time In-App Update Modal Dialog
    AppUpdateAvailableDialog(
        updateState = updateState,
        updateManager = updateManager,
        onShowMessage = { localStudioBanner = it }
    )

    // Botão de Microfone no Cabeçalho -> Assistente Universal Omni (Perguntas + Ações + TTS)
    val latestTransactionsForUndo by rememberUpdatedState(transactions)
    val latestTasksForUndo by rememberUpdatedState(tasks)
    val latestMuralItemsForUndo by rememberUpdatedState(household.muralItems)
    val latestDiaryEntriesForUndo by rememberUpdatedState(diaryState.entries)

    if (showVoiceCommandSheet) {
        val assistantSnapshot = remember(
            selectedEpochDay,
            transactions,
            visibleBankAccounts,
            subscriptions,
            tasks,
            household.muralItems,
            household.monthlyIncomeBrl,
            healthState
        ) {
            // PRIVACY GUARANTEE: NEVER includes PrivateDiaryRepository / diaryState entries
            com.example.data.OmniAssistantDataSnapshot.buildFromAppState(
                referenceEpochDay = selectedEpochDay,
                transactions = transactions,
                bankAccounts = visibleBankAccounts,
                subscriptions = subscriptions,
                tasks = tasks,
                muralItems = household.muralItems,
                householdBaseIncomeBrl = household.monthlyIncomeBrl,
                healthState = healthState
            )
        }
        GlobalVoiceCommandBottomSheet(
            referenceEpochDay = selectedEpochDay,
            startListeningImmediately = startVoiceListeningImmediately,
            bankAccounts = visibleBankAccounts,
            assistantSnapshot = assistantSnapshot,
            existingMuralItems = household.muralItems,
            onUndoLastAction = lastVoiceUndoAction,
            onDismiss = { showVoiceCommandSheet = false },
            onSaveExpense = { title, amountBrl, category, privacyScope, accountId, accountName ->
                val prevIds = latestTransactionsForUndo.map { it.id }.toSet()
                viewModel.createTransaction(
                    title = title,
                    amountOriginal = amountBrl,
                    currency = "BRL",
                    type = "EXPENSE",
                    budgetBucket = "NEEDS",
                    category = category,
                    dateEpochDay = selectedEpochDay,
                    privacyScope = privacyScope,
                    generateCalendarTask = false,
                    overrideMemberColorHex = customizationConfig.profileColorHex,
                    accountId = accountId,
                    accountName = accountName
                )
                lastVoiceUndoAction = {
                    val created = latestTransactionsForUndo.filter { it.id !in prevIds }
                    created.forEach { viewModel.deleteTransaction(it.id) }
                }
                localStudioBanner = "💸 Despesa debitada de $accountName: $title (R$ ${String.format(java.util.Locale.US, "%.2f", amountBrl)})!"
            },
            onSavePendingExpenseTask = { title, amountBrl, category, epochDay, hour, minute, privacyScope, accountName ->
                val prevTaskIds = latestTasksForUndo.map { it.id }.toSet()
                val cleanBillTitle = if (title.startsWith("Pagar:", ignoreCase = true)) {
                    title.trim()
                } else {
                    "Pagar: ${title.trim()}"
                }
                val isFutureAlarm = com.example.data.DateCalendarUtils.epochMillisForAlarm(epochDay, hour, minute) > System.currentTimeMillis()
                val scopeLabel = if (privacyScope == com.example.data.PrivacyScope.PERSONAL) "Conta Individual" else "Conta Familiar"
                viewModel.createTask(
                    context = context,
                    title = cleanBillTitle,
                    notes = "$scopeLabel • Conta prevista: $accountName • Valor: R$ ${String.format(java.util.Locale.US, "%.2f", amountBrl)}",
                    category = category.ifBlank { "Finanças" },
                    priority = "HIGH",
                    dateEpochDay = epochDay,
                    alarmHour = hour,
                    alarmMinute = minute,
                    alarmEnabled = isFutureAlarm,
                    privacyScope = privacyScope,
                    estimatedCostBrl = amountBrl,
                    autoCreateExpenseOnComplete = true,
                    overrideMemberColorHex = customizationConfig.profileColorHex,
                    isEssential = true,
                    isInbox = false,
                    durationMinutes = 30,
                    iconEmoji = "💳",
                    ringtoneCategory = "CONTAS"
                )
                lastVoiceUndoAction = {
                    val created = latestTasksForUndo.filter { it.id !in prevTaskIds }
                    created.forEach { viewModel.deleteTask(context, it) }
                }
                localStudioBanner = "📅 Conta pendente agendada na Agenda: $cleanBillTitle (R$ ${String.format(java.util.Locale.US, "%.2f", amountBrl)}) sem debitar o saldo agora!"
            },
            onSaveIncome = { title, amountBrl, category, privacyScope, accountId, accountName, isRecurring ->
                val prevIds = latestTransactionsForUndo.map { it.id }.toSet()
                viewModel.createTransaction(
                    title = title,
                    amountOriginal = amountBrl,
                    currency = "BRL",
                    type = "INCOME",
                    budgetBucket = "INCOME",
                    category = category,
                    dateEpochDay = selectedEpochDay,
                    privacyScope = privacyScope,
                    generateCalendarTask = false,
                    overrideMemberColorHex = customizationConfig.profileColorHex,
                    accountId = accountId,
                    accountName = accountName,
                    isRecurring = isRecurring
                )
                lastVoiceUndoAction = {
                    val created = latestTransactionsForUndo.filter { it.id !in prevIds }
                    created.forEach { viewModel.deleteTransaction(it.id) }
                }
                localStudioBanner = "💰 Receita por voz salva: $title (+ R$ ${String.format(java.util.Locale.US, "%.2f", amountBrl)} em $category)!"
            },
            onSaveTask = { title, epochDay, hour, minute, category, isEssential, privacyScope ->
                val prevTaskIds = latestTasksForUndo.map { it.id }.toSet()
                viewModel.createTask(
                    context = context,
                    title = title,
                    notes = "Criada por Comando de Voz",
                    category = category,
                    priority = if (isEssential) "HIGH" else "MEDIUM",
                    dateEpochDay = epochDay,
                    alarmHour = hour,
                    alarmMinute = minute,
                    alarmEnabled = true,
                    privacyScope = privacyScope,
                    estimatedCostBrl = 0.0,
                    autoCreateExpenseOnComplete = false,
                    overrideMemberColorHex = customizationConfig.profileColorHex,
                    isEssential = isEssential,
                    isInbox = false,
                    durationMinutes = 30
                )
                lastVoiceUndoAction = {
                    val created = latestTasksForUndo.filter { it.id !in prevTaskIds }
                    created.forEach { viewModel.deleteTask(context, it) }
                }
                localStudioBanner = "📅 Tarefa por voz agendada: $title às ${String.format(java.util.Locale.US, "%02d:%02d", hour, minute)}!"
            },
            onSaveDiaryEntry = { epochDay, hour, minute, moodId, symptomTags, freeText ->
                val prevEntryIds = latestDiaryEntriesForUndo.map { it.id }.toSet()
                diaryRepo.addDiaryEntry(
                    epochDay = epochDay,
                    hour = hour,
                    minute = minute,
                    moodId = moodId,
                    symptomTags = symptomTags,
                    freeText = freeText
                )
                lastVoiceUndoAction = {
                    val created = latestDiaryEntriesForUndo.filter { it.id !in prevEntryIds }
                    created.forEach { diaryRepo.deleteDiaryEntry(it.id) }
                }
                localStudioBanner = "📔 Entrada por voz salva no seu Diário Privado!"
            },
            onSaveMuralItems = { items, category ->
                val prevMuralIds = latestMuralItemsForUndo.map { it.id }.toSet()
                val partition = com.example.data.ShoppingDuplicateDetector.partitionTitles(
                    candidateTitles = items,
                    existingMuralItems = latestMuralItemsForUndo,
                    defaultCategory = category
                )
                partition.nonDuplicateItems.forEach { (itemTitle, qty, cat) ->
                    viewModel.addMuralItem(
                        context = context,
                        title = itemTitle,
                        category = cat,
                        quantity = qty,
                        addedBy = customizationConfig.profileName.ifBlank { "Família" },
                        addedByColorHex = customizationConfig.profileColorHex
                    )
                }
                if (partition.nonDuplicateItems.isNotEmpty()) {
                    lastVoiceUndoAction = {
                        val created = latestMuralItemsForUndo.filter { it.id !in prevMuralIds }
                        created.forEach { viewModel.deleteMuralItem(context, it.id) }
                    }
                }
                if (partition.duplicateCandidates.isNotEmpty()) {
                    pendingVoiceAlreadySavedTitles = partition.nonDuplicateItems.map { it.first }
                    pendingVoiceShoppingDuplicates = partition.duplicateCandidates
                    if (partition.nonDuplicateItems.isNotEmpty()) {
                        localStudioBanner = "🛒 ${partition.nonDuplicateItems.size} item(ns) novo(s) salvo(s). Confirme ${partition.duplicateCandidates.size} repetido(s)."
                    }
                } else if (partition.nonDuplicateItems.isNotEmpty()) {
                    localStudioBanner = "🛒 ${partition.nonDuplicateItems.size} item(ns) adicionado(s) em Compras ($category)!"
                }
            },
            firstVisitTipsRefreshTrigger = firstVisitTipsRefreshVersion,
            onOpenGuide = openOmniGuide
        )
    }

    // Alerta de item repetido quando adicionado por Comando de Voz (lote simples ou múltiplo)
    if (pendingVoiceShoppingDuplicates.isNotEmpty()) {
        val dupCandidatesSnapshot = pendingVoiceShoppingDuplicates
        val alreadySavedSnapshot = pendingVoiceAlreadySavedTitles
        DuplicateShoppingItemConfirmDialog(
            duplicateCandidates = dupCandidatesSnapshot,
            alreadySavedBatchTitles = alreadySavedSnapshot,
            onAddAnyway = {
                val prevMuralIds = latestMuralItemsForUndo.map { it.id }.toSet()
                dupCandidatesSnapshot.forEach { cand ->
                    viewModel.addMuralItem(
                        context = context,
                        title = cand.title,
                        category = cand.category,
                        quantity = cand.quantity,
                        addedBy = customizationConfig.profileName.ifBlank { "Família" },
                        addedByColorHex = customizationConfig.profileColorHex
                    )
                }
                lastVoiceUndoAction = {
                    val created = latestMuralItemsForUndo.filter { it.id !in prevMuralIds }
                    created.forEach { viewModel.deleteMuralItem(context, it.id) }
                }
                pendingVoiceShoppingDuplicates = emptyList()
                pendingVoiceAlreadySavedTitles = emptyList()
                localStudioBanner = "🛒 ${dupCandidatesSnapshot.size} item(ns) adicionado(s) mesmo assim à Lista de Compras!"
            },
            onSkip = {
                val savedCount = alreadySavedSnapshot.size
                pendingVoiceShoppingDuplicates = emptyList()
                pendingVoiceAlreadySavedTitles = emptyList()
                localStudioBanner = if (savedCount > 0) {
                    "🛒 $savedCount item(ns) inédito(s) mantido(s); repetido(s) ignorado(s)."
                } else {
                    "👌 Item repetido não foi duplicado na lista."
                }
            }
        )
    }

    // Modal Rápido do Botão "+" no Cabeçalho Superior — Grid Clean 2 Colunas
    if (showQuickCreateChooserModal) {
        AlertDialog(
            onDismissRequest = { showQuickCreateChooserModal = false },
            title = {
                Text(
                    text = "✨ Criar rápido",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    @Composable
                    fun QuickCreateGridTile(
                        emoji: String,
                        label: String,
                        subtitle: String,
                        accentHex: Long,
                        testTagName: String,
                        onClick: () -> Unit,
                        modifier: Modifier = Modifier
                    ) {
                        val tileAccent = Color(accentHex)
                        Surface(
                            onClick = onClick,
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.42f),
                            border = BorderStroke(1.dp, tileAccent.copy(alpha = 0.28f)),
                            modifier = modifier
                                .height(82.dp)
                                .testTag(testTagName)
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(horizontal = 10.dp, vertical = 10.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = emoji,
                                    style = MaterialTheme.typography.titleLarge
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    // Row 1: Tarefa | Gasto/Receita
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickCreateGridTile(
                            emoji = "📅",
                            label = "Tarefa",
                            subtitle = "Agenda & Alarme",
                            accentHex = customizationConfig.agendaColorHex,
                            testTagName = "quick_chooser_add_task_btn",
                            onClick = {
                                showQuickCreateChooserModal = false
                                editingTask = null
                                presetTaskStartHour = 9
                                presetTaskStartMinute = 0
                                presetTaskDuration = 30
                                presetTaskIsInbox = false
                                presetTaskScope = com.example.data.PrivacyScope.FAMILY
                                showAddTaskDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickCreateGridTile(
                            emoji = "💳",
                            label = "Gasto / Receita",
                            subtitle = "Finanças",
                            accentHex = customizationConfig.financeColorHex,
                            testTagName = "quick_chooser_add_tx_btn",
                            onClick = {
                                showQuickCreateChooserModal = false
                                editingTransaction = null
                                showAddTransactionDialog = true
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 2: Item na Lista | Recado
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickCreateGridTile(
                            emoji = "🛒",
                            label = "Item na Lista",
                            subtitle = "Compras",
                            accentHex = customizationConfig.diaryColorHex,
                            testTagName = "quick_chooser_open_mural_btn",
                            onClick = {
                                showQuickCreateChooserModal = false
                                diaryInitialSubTab = 1
                                muralInitialSubTab = 0
                                diaryNewEntryTrigger = 0
                                diarySubTabTrigger++
                                currentTab = 6
                            },
                            modifier = Modifier.weight(1f)
                        )
                        QuickCreateGridTile(
                            emoji = "📌",
                            label = "Recado",
                            subtitle = "Mural da Casa",
                            accentHex = customizationConfig.diaryColorHex,
                            testTagName = "quick_chooser_open_notes_btn",
                            onClick = {
                                showQuickCreateChooserModal = false
                                diaryInitialSubTab = 1
                                muralInitialSubTab = 1
                                diaryNewEntryTrigger = 0
                                diarySubTabTrigger++
                                currentTab = 6
                            },
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Row 3: Nota no Diário (respeita PIN) | Glicemia (ou Saúde)
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuickCreateGridTile(
                            emoji = if (customizationConfig.diaryBiometricLockEnabled) "🔒" else "📔",
                            label = "Nota no Diário",
                            subtitle = if (customizationConfig.diaryBiometricLockEnabled) "Protegido por PIN" else "Caderno privado",
                            accentHex = customizationConfig.diaryColorHex,
                            testTagName = "quick_chooser_open_diary_btn",
                            onClick = {
                                showQuickCreateChooserModal = false
                                if (currentTab != 6 || currentActiveDiarySubTab != 0) {
                                    previousNonDiaryTab = currentTab
                                }
                                diaryInitialSubTab = 0
                                diarySubTabTrigger++
                                diaryNewEntryTrigger++
                                currentTab = 6
                            },
                            modifier = Modifier.weight(1f)
                        )
                        if (customizationConfig.diabetesEnabled) {
                            QuickCreateGridTile(
                                emoji = "🩸",
                                label = "Glicemia",
                                subtitle = "Insulina & Saúde",
                                accentHex = customizationConfig.healthColorHex,
                                testTagName = "quick_chooser_open_glucose_btn",
                                onClick = {
                                    showQuickCreateChooserModal = false
                                    currentTab = 5
                                },
                                modifier = Modifier.weight(1f)
                            )
                        } else {
                            QuickCreateGridTile(
                                emoji = "🩺",
                                label = "Saúde",
                                subtitle = "Rotina & Exames",
                                accentHex = customizationConfig.healthColorHex,
                                testTagName = "quick_chooser_open_health_btn",
                                onClick = {
                                    showQuickCreateChooserModal = false
                                    currentTab = 5
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }

                    // Bottom full-width Universal Voice Assistant highlight CTA
                    Surface(
                        onClick = {
                            showQuickCreateChooserModal = false
                            triggerVoiceCommandInOneTap()
                        },
                        shape = RoundedCornerShape(18.dp),
                        color = activeModuleAccentColor.copy(alpha = 0.16f),
                        border = BorderStroke(1.dp, activeModuleAccentColor.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("quick_chooser_open_voice_btn")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = activeModuleAccentColor,
                                modifier = Modifier.size(36.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Default.Mic,
                                        contentDescription = null,
                                        tint = onActiveModuleAccentColor,
                                        modifier = Modifier.size(19.dp)
                                    )
                                }
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Assistente & Voz Omni",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Pergunte seus dados ou crie falando",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = {
                androidx.compose.material3.TextButton(onClick = { showQuickCreateChooserModal = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    if (showAddTaskDialog || editingTask != null) {
        val currentEditingTask = editingTask
        AddTaskDialog(
            initialEpochDay = currentEditingTask?.dateEpochDay ?: selectedEpochDay,
            defaultProfileColorHex = customizationConfig.profileColorHex,
            initialStartHour = presetTaskStartHour,
            initialStartMinute = presetTaskStartMinute,
            initialDurationMinutes = presetTaskDuration,
            initialIsInbox = presetTaskIsInbox,
            initialPrivacyScope = presetTaskScope,
            initialTask = currentEditingTask,
            customizationConfig = customizationConfig,
            customizationRepo = customizationRepo,
            customCategories = household.customCategories,
            onAddCustomCategory = { newCat -> viewModel.addCustomCategory(newCat) },
            onDismiss = {
                showAddTaskDialog = false
                editingTask = null
            },
            onSaveTask = { title, notes, category, priority, dateEpoch, hour, min, alarmEnabled, privacyScope, estimatedCostBrl, autoCreateExpense, isEssential, isInbox, durationMinutes, iconEmoji, taskColorHex, recurrence, subtasks, ringtoneCategory, location, endDateEpochDay, recurrenceWeekdays ->
                if (currentEditingTask != null) {
                    viewModel.updateTask(
                        context = context,
                        taskId = currentEditingTask.id,
                        title = title,
                        notes = notes,
                        category = category,
                        priority = priority,
                        dateEpochDay = dateEpoch,
                        alarmHour = hour,
                        alarmMinute = min,
                        alarmEnabled = alarmEnabled,
                        privacyScope = privacyScope,
                        estimatedCostBrl = estimatedCostBrl,
                        autoCreateExpenseOnComplete = autoCreateExpense,
                        isEssential = isEssential,
                        isInbox = isInbox,
                        durationMinutes = durationMinutes,
                        iconEmoji = iconEmoji,
                        taskColorHex = taskColorHex,
                        recurrence = recurrence,
                        subtasks = subtasks,
                        ringtoneCategory = ringtoneCategory,
                        location = location,
                        endDateEpochDay = endDateEpochDay,
                        recurrenceWeekdays = recurrenceWeekdays
                    )
                } else {
                    viewModel.createTask(
                        context = context,
                        title = title,
                        notes = notes,
                        category = category,
                        priority = priority,
                        dateEpochDay = dateEpoch,
                        alarmHour = hour,
                        alarmMinute = min,
                        alarmEnabled = alarmEnabled,
                        privacyScope = privacyScope,
                        estimatedCostBrl = estimatedCostBrl,
                        autoCreateExpenseOnComplete = autoCreateExpense,
                        overrideMemberColorHex = customizationConfig.profileColorHex,
                        isEssential = isEssential,
                        isInbox = isInbox,
                        durationMinutes = durationMinutes,
                        iconEmoji = iconEmoji,
                        taskColorHex = taskColorHex,
                        recurrence = recurrence,
                        subtasks = subtasks,
                        ringtoneCategory = ringtoneCategory,
                        location = location,
                        endDateEpochDay = endDateEpochDay,
                        recurrenceWeekdays = recurrenceWeekdays
                    )
                }
            }
        )
    }

    if (showAddTransactionDialog || editingTransaction != null) {
        val currentEditingTx = editingTransaction
        val repeatingNow = isRepeatingTransaction
        AddTransactionDialog(
            initialEpochDay = if (repeatingNow) com.example.data.DateCalendarUtils.todayEpochDay() else (currentEditingTx?.dateEpochDay ?: selectedEpochDay),
            initialTransaction = currentEditingTx,
            isRepeatingTemplate = repeatingNow,
            presetAccountId = presetTransactionAccountId,
            fallbackNoticeMessage = addTransactionFallbackNotice,
            bankAccounts = visibleBankAccounts,
            existingTransactions = transactions,
            customCategories = household.customCategories,
            onAddCustomCategory = { newCat -> viewModel.addCustomCategory(newCat) },
            onPayCreditCardInvoice = { cardAcc, payingAcc, amt ->
                viewModel.payCreditCardInvoice(
                    yearMonth = selectedYearMonth,
                    cardAccountId = cardAcc.id,
                    cardAccountName = cardAcc.name,
                    payingAccountId = payingAcc.id,
                    payingAccountName = payingAcc.name,
                    amountBrl = amt
                )
            },
            onBatchImportStatement = { targetAcc, items ->
                viewModel.batchImportStatementTransactions(
                    account = targetAcc,
                    items = items,
                    privacyScope = com.example.data.PrivacyScope.FAMILY,
                    overrideMemberColorHex = customizationConfig.profileColorHex
                )
            },
            onSavePendingBoletoToAgenda = { billTitle, amountBrl, dueEpochDay, category, digitableLine, pixCode ->
                val cleanBillTitle = if (billTitle.startsWith("Pagar:", ignoreCase = true)) {
                    billTitle.trim()
                } else {
                    "Pagar: ${billTitle.trim()}"
                }
                val alarmHour = 9
                val alarmMinute = 0
                val isFutureAlarm = com.example.data.DateCalendarUtils.epochMillisForAlarm(dueEpochDay, alarmHour, alarmMinute) > System.currentTimeMillis()
                val notesBuilder = buildString {
                    append("Boleto/Conta pendente (IA) • Valor: R$ ${String.format(java.util.Locale.US, "%.2f", amountBrl)}")
                    if (digitableLine.isNotBlank()) {
                        append("\nLinha digitável: $digitableLine")
                    }
                    if (pixCode.isNotBlank()) {
                        append("\nPix Copia e Cola: $pixCode")
                    }
                }
                viewModel.createTask(
                    context = context,
                    title = cleanBillTitle,
                    notes = notesBuilder,
                    category = category.ifBlank { "Contas" },
                    priority = "HIGH",
                    dateEpochDay = dueEpochDay,
                    alarmHour = alarmHour,
                    alarmMinute = alarmMinute,
                    alarmEnabled = isFutureAlarm,
                    privacyScope = com.example.data.PrivacyScope.FAMILY,
                    estimatedCostBrl = amountBrl,
                    autoCreateExpenseOnComplete = true,
                    overrideMemberColorHex = customizationConfig.profileColorHex,
                    isEssential = true,
                    isInbox = false,
                    durationMinutes = 30,
                    iconEmoji = "📄",
                    ringtoneCategory = "CONTAS"
                )
                localStudioBanner = "📅 Boleto pendente agendado na Agenda com alarme para ${com.example.data.DateCalendarUtils.formatEpochDayPt(dueEpochDay)}!"
            },
            onDismiss = {
                showAddTransactionDialog = false
                editingTransaction = null
                isRepeatingTransaction = false
                presetTransactionAccountId = null
                addTransactionFallbackNotice = null
            },
            onSaveTransaction = { title, amountOrig, currency, type, bucket, cat, dateEpoch, privacyScope, generateCalendarTask, accountId, accountName, destinationAccountId, destinationAccountName, isRecurring, isCreditCard, installmentCount, isPaid, paymentMethod, digitableLine, pixCode ->
                if (currentEditingTx != null && currentEditingTx.id.isNotBlank() && !repeatingNow) {
                    viewModel.updateTransaction(
                        transactionId = currentEditingTx.id,
                        title = title,
                        amountOriginal = amountOrig,
                        currency = currency,
                        type = type,
                        budgetBucket = bucket,
                        category = cat,
                        dateEpochDay = dateEpoch,
                        privacyScope = privacyScope,
                        accountId = accountId,
                        accountName = accountName,
                        destinationAccountId = destinationAccountId,
                        destinationAccountName = destinationAccountName,
                        isRecurring = isRecurring,
                        isCreditCard = isCreditCard,
                        isPaid = isPaid,
                        paymentMethod = paymentMethod,
                        digitableLine = digitableLine,
                        pixCode = pixCode
                    )
                } else {
                    viewModel.createTransaction(
                        title = title,
                        amountOriginal = amountOrig,
                        currency = currency,
                        type = type,
                        budgetBucket = bucket,
                        category = cat,
                        dateEpochDay = dateEpoch,
                        privacyScope = privacyScope,
                        generateCalendarTask = generateCalendarTask,
                        overrideMemberColorHex = customizationConfig.profileColorHex,
                        accountId = accountId,
                        accountName = accountName,
                        destinationAccountId = destinationAccountId,
                        destinationAccountName = destinationAccountName,
                        isRecurring = isRecurring,
                        isCreditCard = isCreditCard,
                        installmentCount = installmentCount,
                        isPaid = isPaid,
                        paymentMethod = paymentMethod,
                        digitableLine = digitableLine,
                        pixCode = pixCode
                    )
                }
            }
        )
    }

    if (isProcessingSharedFinance) {
        SharedBillProcessingDialog(statusMessage = sharedFinanceStatusMessage)
    }

    autoSavedSharedBillSummary?.let { savedSummary ->
        SharedBillAutoSavedConfirmationSheet(
            summary = savedSummary,
            onEdit = {
                val targetTx = transactions.firstOrNull { it.id == savedSummary.transactionId && it.id.isNotBlank() }
                    ?: FinanceTransaction(
                        id = savedSummary.transactionId,
                        title = savedSummary.title,
                        amountOriginal = savedSummary.amountBrl,
                        amountBrl = savedSummary.amountBrl,
                        type = savedSummary.type,
                        budgetBucket = "NEEDS",
                        category = savedSummary.category,
                        dateEpochDay = savedSummary.dateEpochDay,
                        privacyScope = savedSummary.privacyScope,
                        accountId = savedSummary.accountId,
                        accountName = savedSummary.accountName,
                        isPaid = savedSummary.isPaid,
                        paymentMethod = savedSummary.paymentMethod,
                        digitableLine = savedSummary.digitableLine,
                        pixCode = savedSummary.pixCode
                    )
                autoSavedSharedBillSummary = null
                addTransactionFallbackNotice = null
                isRepeatingTransaction = false
                editingTransaction = targetTx
                showAddTransactionDialog = true
            },
            onUndo = {
                autoSavedSharedBillSummary = null
                viewModel.undoAutoSavedSharedBill(context, savedSummary)
            },
            onDismiss = {
                autoSavedSharedBillSummary = null
            }
        )
    }

    pendingSharedBatchStatementResult?.let { batchResult ->
        val defaultAccId = visibleBankAccounts.firstOrNull { acc ->
            batchResult.institutionHint.isNotBlank() && (
                acc.name.contains(batchResult.institutionHint, ignoreCase = true) ||
                    acc.institution.contains(batchResult.institutionHint, ignoreCase = true)
                )
        }?.id ?: visibleBankAccounts.firstOrNull()?.id.orEmpty()

        BatchStatementImportReviewDialog(
            items = batchResult.statementItems,
            institutionHint = batchResult.institutionHint,
            bankAccounts = visibleBankAccounts,
            defaultAccountId = defaultAccId,
            existingTransactions = transactions,
            onDismiss = { pendingSharedBatchStatementResult = null },
            onConfirmImport = { targetAcc, selectedItems ->
                viewModel.batchImportStatementTransactions(
                    account = targetAcc,
                    items = selectedItems,
                    privacyScope = com.example.data.PrivacyScope.FAMILY,
                    overrideMemberColorHex = customizationConfig.profileColorHex
                )
                pendingSharedBatchStatementResult = null
            }
        )
    }
}

@Composable
private fun FloatingOrganicPillNavBar(
    items: List<NavDestination>,
    selectedIndex: Int,
    customizationConfig: AppCustomizationConfig,
    onSelect: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(WindowInsets.navigationBars)
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 10.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                horizontalArrangement = Arrangement.SpaceEvenly,
                verticalAlignment = Alignment.CenterVertically
            ) {
                items.forEach { dest ->
                    val selected = selectedIndex == dest.index
                    val moduleColor = remember(dest.index, customizationConfig) {
                        when (dest.index) {
                            0 -> Color(customizationConfig.hubColorHex)
                            1 -> Color(customizationConfig.agendaColorHex)
                            5 -> Color(customizationConfig.healthColorHex)
                            6 -> Color(customizationConfig.diaryColorHex)
                            2 -> Color(customizationConfig.financeColorHex)
                            else -> Color(customizationConfig.profileColorHex)
                        }
                    }
                    val pillBg by animateColorAsState(
                        targetValue = if (selected) {
                            moduleColor.copy(alpha = 0.22f)
                        } else {
                            Color.Transparent
                        },
                        label = "navPillBg"
                    )
                    val contentColor by animateColorAsState(
                        targetValue = if (selected) {
                            moduleColor
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        label = "navPillContent"
                    )

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp)
                            .clip(RoundedCornerShape(50))
                            .background(pillBg)
                            .clickable { onSelect(dest.index) }
                            .testTag(dest.testTag),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Icon(
                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                contentDescription = dest.label,
                                tint = contentColor,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = dest.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = contentColor,
                                maxLines = 1,
                                softWrap = false,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}
