package com.example.ui

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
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
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.material3.FilterChip
import com.example.data.AppCustomizationConfig
import com.example.data.BankAccount
import com.example.data.BankAccountCatalog
import com.example.data.CustomizationCatalog
import com.example.data.CustomizationRepository
import com.example.data.DiabetesSlotCatalog
import com.example.data.Household
import com.example.data.PrivacyScope
import com.example.data.ThemePresetInfo
import com.example.data.UserProfile
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.LocalOrganicCardRadius
import java.util.UUID

/**
 * Modular, extensible step identifier for the Guided 5-Step Welcome Flow.
 * Future Omni updates can inject optional blocks into any existing step via [extraBlocksByStep]
 * without increasing the page count.
 */
enum class OnboardingStepId {
    IDENTITY,
    VISUAL_THEME,
    SOLO_OR_FAMILY,
    ROUTINE_MODULES,
    FINAL_TOUCH
}

data class OnboardingStepSpec(
    val id: OnboardingStepId,
    val stepBadge: String,
    val isOptional: Boolean
)

private data class OnboardingVisualChoice(
    val id: String,
    val title: String,
    val subtitle: String,
    val targetMode: String,
    val presetId: String,
    val previewBgHex: Long,
    val previewCardHex: Long,
    val previewTextHex: Long,
    val previewAccentHex: Long
)

/**
 * Fun, conversational 5-Step Guided Onboarding (1 question at a time, ~30 seconds).
 * Supports live theme switching, per-member module chips synced to members/{uid},
 * automatic skipping/protection of the family step when already linked to an active family,
 * and safe replay mode ("✨ Rever Boas-Vindas (Onboarding)") from the Profile.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModularProfileOnboardingScreen(
    config: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    userProfile: UserProfile? = null,
    household: Household? = null,
    userEmail: String? = null,
    isReplayMode: Boolean = false,
    extraBlocksByStep: Map<OnboardingStepId, List<@Composable () -> Unit>> = emptyMap(),
    onFinishOnboarding: () -> Unit,
    onUpdateProfileIdentity: (displayName: String, memberColorHex: Long) -> Unit = { _, _ -> },
    onUpdateAvatarBase64: (String) -> Unit = {},
    onChangeThemeMode: (String) -> Unit = {},
    onSyncMemberThemeProfilesToCloud: () -> Unit = {},
    onJoinHousehold: (code: String, familyName: String) -> Unit = { _, _ -> },
    onCreateNewFamily: (familyName: String, customInviteCode: String) -> Unit = { _, _ -> },
    onSaveBaseIncomeBrl: (Double) -> Unit = {},
    onSyncPregnancyConfigToCloud: (dppDate: String, comparisonMode: String) -> Unit = { _, _ -> },
    onSyncBabyIdentityToCloud: (babyName: String, babyGender: String) -> Unit = { _, _ -> },
    onSyncMemberHealthSettingsToCloud: (Map<String, Boolean>) -> Unit = {},
    onSyncGeminiApiKeyToCloud: (String) -> Unit = {},
    onSaveBankAccount: (BankAccount) -> Unit = {},
    onSavePriceSearchCity: (String) -> Unit = {}
) {
    val cardRadius = LocalOrganicCardRadius.current
    val triggerFeedback = rememberOmniFeedback()

    val initialFirstName = remember(config.profileName, userProfile?.displayName, userEmail) {
        val rawCandidate = config.profileName.takeIf {
            it.isNotBlank() && !it.equals("Você", ignoreCase = true) && !it.equals("VO", ignoreCase = true)
        } ?: userProfile?.displayName?.takeIf {
            it.isNotBlank() && !it.equals("Você", ignoreCase = true) && !it.equals("VO", ignoreCase = true)
        } ?: userEmail?.substringBefore("@")?.replaceFirstChar { it.uppercase() }.orEmpty()

        rawCandidate.trim().split(" ").firstOrNull()?.takeIf { it.isNotBlank() } ?: "Você"
    }

    var nameDraft by rememberSaveable { mutableStateOf(initialFirstName) }
    val friendlyName = remember(nameDraft) {
        nameDraft.trim().ifBlank { initialFirstName }.split(" ").firstOrNull().orEmpty().ifBlank { "Você" }
    }

    // Detect if the user is already linked to an active shared family (e.g. FAM_OMNI2448 or household with >1 members)
    val activeHouseholdId = household?.householdId?.takeIf { it.isNotBlank() }
        ?: userProfile?.householdId.orEmpty()
    val activeUid = userProfile?.uid.orEmpty()
    val defaultSoloCode = remember(activeUid) {
        val suffix = activeUid.replace(Regex("[^a-zA-Z0-9]"), "").take(8).uppercase()
        "FAM_${suffix.ifBlank { "OMNI01" }}"
    }
    val isAlreadyLinkedToActiveFamily = remember(activeHouseholdId, household?.members?.size, defaultSoloCode) {
        activeHouseholdId == "FAM_OMNI2448" ||
            (household?.members?.size ?: 0) > 1 ||
            (activeHouseholdId.isNotBlank() &&
                activeHouseholdId != "FAM_PADRAO" &&
                activeHouseholdId != "FAM_OMNI_LOCAL" &&
                activeHouseholdId != defaultSoloCode)
    }

    // Build modular step list: automatically skip Step 3 on initial onboarding if already linked to an active family
    val activeSteps = remember(isAlreadyLinkedToActiveFamily, isReplayMode) {
        buildList {
            add(OnboardingStepSpec(OnboardingStepId.IDENTITY, "1. Identidade", isOptional = false))
            add(OnboardingStepSpec(OnboardingStepId.VISUAL_THEME, "2. Seu Visual", isOptional = true))
            if (!isAlreadyLinkedToActiveFamily || isReplayMode) {
                add(OnboardingStepSpec(OnboardingStepId.SOLO_OR_FAMILY, "3. Sua Casa", isOptional = true))
            }
            add(OnboardingStepSpec(OnboardingStepId.ROUTINE_MODULES, "Rotina & Saúde", isOptional = true))
            add(OnboardingStepSpec(OnboardingStepId.FINAL_TOUCH, "Toque Final", isOptional = true))
        }
    }

    var currentStepIndex by rememberSaveable { mutableIntStateOf(0) }
    val safeStepIndex = currentStepIndex.coerceIn(0, activeSteps.lastIndex)
    val currentStep = activeSteps[safeStepIndex]

    val progressFraction by animateFloatAsState(
        targetValue = (safeStepIndex + 1).toFloat() / activeSteps.size.toFloat(),
        animationSpec = tween(durationMillis = 280),
        label = "onboarding_progress"
    )

    // Step 3 local state (Solo / Create Family / Invite Code)
    var selectedHouseMode by rememberSaveable { mutableStateOf("SOLO") } // "SOLO", "CREATE", "INVITE"
    var newFamilyNameDraft by rememberSaveable(friendlyName) {
        mutableStateOf("Casa de $friendlyName")
    }
    var inviteCodeDraft by rememberSaveable { mutableStateOf("") }

    // Step 4 local state (inline pregnancy fields when Gestação is checked)
    var dppDraft by rememberSaveable(config.pregnancyDppDate) {
        mutableStateOf(config.pregnancyDppDate)
    }
    var babyNameDraft by rememberSaveable(config.babyName) {
        mutableStateOf(config.babyName)
    }
    var babyGenderDraft by rememberSaveable(config.babyGender) {
        mutableStateOf(
            when (config.babyGender.trim().uppercase()) {
                "MENINO", "MENINA", "SURPRESA" -> config.babyGender.trim().uppercase()
                else -> "SURPRESA"
            }
        )
    }

    // Step 5 local state (optional base income for 60/20/20 guide + optional primary bank)
    var baseIncomeDraft by rememberSaveable(household?.monthlyIncomeBrl) {
        val currentIncome = household?.monthlyIncomeBrl ?: 0.0
        mutableStateOf(
            if (currentIncome > 0.0) {
                if (currentIncome % 1.0 == 0.0) currentIncome.toLong().toString() else currentIncome.toString()
            } else {
                ""
            }
        )
    }
    var selectedPrimaryBankName by rememberSaveable { mutableStateOf("") }
    var primaryBankInitialBalanceDraft by rememberSaveable { mutableStateOf("") }
    var priceSearchCityDraft by rememberSaveable(config.priceSearchCity, household?.priceSearchCity) {
        mutableStateOf(
            household?.priceSearchCity?.takeIf { it.isNotBlank() }
                ?: config.priceSearchCity.ifBlank { "Rio de Janeiro - RJ" }
        )
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            val saved = customizationRepo.saveProfilePhotoFromUri(uri)
            if (saved) {
                val base64 = customizationRepo.configFlow.value.profileAvatarBase64
                if (base64.isNotBlank()) {
                    onUpdateAvatarBase64(base64)
                }
                triggerFeedback("Foto de perfil atualizada!")
            }
        }
    }

    val commitIdentityIfNeeded = {
        val clean = nameDraft.trim().ifBlank { initialFirstName }
        if (clean.isNotBlank()) {
            customizationRepo.updateProfileIdentity(clean, config.profileColorHex)
            onUpdateProfileIdentity(clean, config.profileColorHex)
        }
    }

    val completeAndEnterOmni = {
        commitIdentityIfNeeded()

        // Apply Step 3 choice only if not already protected in an active family
        if (!isAlreadyLinkedToActiveFamily && !isReplayMode) {
            when (selectedHouseMode) {
                "CREATE" -> {
                    val famName = newFamilyNameDraft.trim().ifBlank { "Casa de $friendlyName" }
                    onCreateNewFamily(famName, "")
                }
                "INVITE" -> {
                    val code = inviteCodeDraft.trim().uppercase()
                    if (code.isNotBlank()) {
                        onJoinHousehold(code, "Família Omni")
                    }
                }
            }
        }

        // Apply Step 5 optional base income if user entered a valid value
        val parsedIncome = baseIncomeDraft
            .replace("R$", "")
            .replace(" ", "")
            .replace(".", "")
            .replace(",", ".")
            .trim()
            .toDoubleOrNull()
        if (parsedIncome != null && parsedIncome >= 0.0) {
            onSaveBaseIncomeBrl(parsedIncome)
        }

        // Apply Step 5 optional primary bank account if selected
        val chosenBankName = selectedPrimaryBankName.trim()
        if (chosenBankName.isNotBlank()) {
            val preset = BankAccountCatalog.presetInstitutions.firstOrNull {
                it.first.equals(chosenBankName, ignoreCase = true)
            }
            val initBalance = parseSignedBrlInput(primaryBankInitialBalanceDraft) ?: 0.0
            val alreadyExists = household?.bankAccounts.orEmpty().any {
                it.name.equals(chosenBankName, ignoreCase = true)
            }
            if (!alreadyExists) {
                val resolvedColor = preset?.third ?: 0xFF820AD1
                val resolvedEmoji = preset?.second ?: "🏦"
                onSaveBankAccount(
                    BankAccount(
                        id = "acc_onb_${UUID.randomUUID().toString().take(8)}",
                        name = chosenBankName,
                        institution = chosenBankName,
                        institutionColorHex = resolvedColor,
                        colorHex = resolvedColor,
                        iconEmoji = resolvedEmoji,
                        emoji = resolvedEmoji,
                        initialBalanceBrl = initBalance,
                        currentBalanceBrl = initBalance,
                        privacyScope = PrivacyScope.FAMILY
                    )
                )
            }
        }

        val cleanPriceCity = priceSearchCityDraft.trim().ifBlank { "Rio de Janeiro - RJ" }
        customizationRepo.updatePriceSearchCity(cleanPriceCity)
        onSavePriceSearchCity(cleanPriceCity)

        customizationRepo.completeModularOnboarding()
        onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
        onSyncMemberThemeProfilesToCloud()
        triggerFeedback("Tudo pronto, $friendlyName! Bem-vindo(a) ao Omni!")
        onFinishOnboarding()
    }

    val goNextStep = {
        if (currentStep.id == OnboardingStepId.IDENTITY) {
            commitIdentityIfNeeded()
        }
        if (safeStepIndex < activeSteps.lastIndex) {
            currentStepIndex = safeStepIndex + 1
        } else {
            completeAndEnterOmni()
        }
    }

    val goPreviousStep = {
        if (safeStepIndex > 0) {
            currentStepIndex = safeStepIndex - 1
        } else if (isReplayMode) {
            onFinishOnboarding()
        }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("modular_profile_onboarding_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // =================================================================
            // TOP HEADER: Thin Progress Bar + Back Button + Step Pill + Skip
            // =================================================================
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LinearProgressIndicator(
                    progress = { progressFraction },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(6.dp)
                        .clip(RoundedCornerShape(50))
                        .testTag("onboarding_top_progress_bar"),
                    color = MaterialTheme.colorScheme.primary,
                    trackColor = MaterialTheme.colorScheme.surfaceVariant,
                    strokeCap = StrokeCap.Round
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    if (safeStepIndex > 0 || isReplayMode) {
                        TextButton(
                            onClick = goPreviousStep,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("onboarding_back_btn")
                        ) {
                            Icon(
                                imageVector = if (safeStepIndex == 0 && isReplayMode) {
                                    Icons.Default.Close
                                } else {
                                    Icons.AutoMirrored.Filled.ArrowBack
                                },
                                contentDescription = "Voltar",
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (safeStepIndex == 0 && isReplayMode) "Fechar" else "Voltar",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(72.dp))
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "Passo ${safeStepIndex + 1} de ${activeSteps.size}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    if (currentStep.isOptional && safeStepIndex < activeSteps.lastIndex) {
                        TextButton(
                            onClick = goNextStep,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("onboarding_skip_step_btn")
                        ) {
                            Text(
                                text = "Pular",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else if (safeStepIndex == activeSteps.lastIndex) {
                        TextButton(
                            onClick = completeAndEnterOmni,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("onboarding_top_skip_all_btn")
                        ) {
                            Text(
                                text = "Pular",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Spacer(modifier = Modifier.width(64.dp))
                    }
                }
            }

            // =================================================================
            // CENTER ANIMATED STEP CONTENT (1 Question per Screen)
            // =================================================================
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                AnimatedContent(
                    targetState = currentStep.id,
                    transitionSpec = {
                        val forward = targetState.ordinal >= initialState.ordinal
                        if (forward) {
                            (slideInHorizontally(tween(260)) { it / 3 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(220)) { -it / 3 } + fadeOut(tween(180)))
                        } else {
                            (slideInHorizontally(tween(260)) { -it / 3 } + fadeIn(tween(220))) togetherWith
                                (slideOutHorizontally(tween(220)) { it / 3 } + fadeOut(tween(180)))
                        }
                    },
                    label = "onboarding_step_animated_content"
                ) { stepId ->
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        when (stepId) {
                            // -------------------------------------------------
                            // PASSO 1: IDENTIDADE
                            // -------------------------------------------------
                            OnboardingStepId.IDENTITY -> {
                                item {
                                    OnboardingQuestionHeader(
                                        emojiBadge = "👋",
                                        question = "E aí! Como a gente pode te chamar?",
                                        subtitle = "Seu nome aparece na agenda, no mural e nas boas-vindas do dia."
                                    )
                                }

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
                                                .padding(20.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(16.dp)
                                        ) {
                                            ProfileAvatarBadge(
                                                profileName = nameDraft.ifBlank { "Omni" },
                                                profileColorHex = config.profileColorHex,
                                                profilePhotoPath = config.profilePhotoPath,
                                                profilePhotoVersion = config.profilePhotoVersion,
                                                profileAvatarBase64 = config.profileAvatarBase64.ifBlank {
                                                    userProfile?.avatarBase64.orEmpty()
                                                },
                                                size = 84.dp,
                                                onClick = {
                                                    photoPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                testTag = "onboarding_avatar_badge"
                                            )

                                            FilledTonalButton(
                                                onClick = {
                                                    photoPickerLauncher.launch(
                                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                    )
                                                },
                                                shape = RoundedCornerShape(50),
                                                modifier = Modifier.testTag("onboarding_pick_photo_btn")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.AddAPhoto,
                                                    contentDescription = null,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Text(
                                                    text = if (config.profileAvatarBase64.isNotBlank() || config.profilePhotoPath.isNotBlank()) {
                                                        "Trocar foto (opcional)"
                                                    } else {
                                                        "Escolher foto ou avatar (opcional)"
                                                    },
                                                    fontWeight = FontWeight.Bold
                                                )
                                            }

                                            OutlinedTextField(
                                                value = nameDraft,
                                                onValueChange = { nameDraft = it },
                                                label = { Text("Como você prefere ser chamado(a)?") },
                                                placeholder = { Text("Ex.: Marcus, Amor, Mãe...") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(18.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("onboarding_name_input")
                                            )

                                            Column(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Text(
                                                    text = "Sua cor de destaque na Agenda (opcional):",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                                FlowRow(
                                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    CustomizationCatalog.memberAgendaColors.take(8).forEach { (colorName, hex) ->
                                                        val swatchColor = Color(hex.toInt())
                                                        val isSelected = config.profileColorHex == hex
                                                        Box(
                                                            modifier = Modifier
                                                                .size(34.dp)
                                                                .clip(CircleShape)
                                                                .background(swatchColor)
                                                                .border(
                                                                    width = if (isSelected) 3.dp else 1.dp,
                                                                    color = if (isSelected) {
                                                                        MaterialTheme.colorScheme.onSurface
                                                                    } else {
                                                                        swatchColor.copy(alpha = 0.4f)
                                                                    },
                                                                    shape = CircleShape
                                                                )
                                                                .clickable {
                                                                    val clean = nameDraft.trim().ifBlank { initialFirstName }
                                                                    customizationRepo.updateProfileIdentity(clean, hex)
                                                                    onUpdateProfileIdentity(clean, hex)
                                                                    triggerFeedback("Cor $colorName selecionada!")
                                                                },
                                                            contentAlignment = Alignment.Center
                                                        ) {
                                                            if (isSelected) {
                                                                Icon(
                                                                    imageVector = Icons.Default.Check,
                                                                    contentDescription = colorName,
                                                                    tint = Color.White,
                                                                    modifier = Modifier.size(16.dp)
                                                                )
                                                            }
                                                        }
                                                    }

                                                    Surface(
                                                        shape = RoundedCornerShape(12.dp),
                                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                                                        modifier = Modifier.fillMaxWidth()
                                                    ) {
                                                        Text(
                                                            text = "💉 O Calendário de Vacinas do Bebê com IA (O que tomar e Quando tomar) fica pronto em Saúde → Consultas & Vacinas.",
                                                            style = MaterialTheme.typography.labelSmall,
                                                            color = MaterialTheme.colorScheme.primary,
                                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // -------------------------------------------------
                            // PASSO 2: VISUAL & TEMA COM PRÉVIA AO VIVO
                            // -------------------------------------------------
                            OnboardingStepId.VISUAL_THEME -> {
                                item {
                                    OnboardingQuestionHeader(
                                        emojiBadge = "🎨",
                                        question = "Prazer, $friendlyName! Qual visual combina mais com você?",
                                        subtitle = "Toque em qualquer cartão para sentir o visual mudando AO VIVO agora mesmo:"
                                    )
                                }

                                val visualChoices = listOf(
                                    OnboardingVisualChoice(
                                        id = "AMOLED_PURO",
                                        title = "Preto Puro AMOLED",
                                        subtitle = "Fundo 100% preto (#000000) com cartões #0D0D0D e menta vibrante",
                                        targetMode = "AMOLED",
                                        presetId = "AMOLED_PURO",
                                        previewBgHex = 0xFF000000,
                                        previewCardHex = 0xFF0D0D0D,
                                        previewTextHex = 0xFFF9FAFB,
                                        previewAccentHex = 0xFF10B981
                                    ),
                                    OnboardingVisualChoice(
                                        id = "STRUCTURED_DARK",
                                        title = "Escuro Clássico",
                                        subtitle = "Carvão suave (#121214), cartões grafite e destaque coral/esmeralda",
                                        targetMode = "DARK",
                                        presetId = "STRUCTURED_DARK",
                                        previewBgHex = 0xFF121214,
                                        previewCardHex = 0xFF1C1E24,
                                        previewTextHex = 0xFFF8FAFC,
                                        previewAccentHex = 0xFF34D399
                                    ),
                                    OnboardingVisualChoice(
                                        id = "AMOLED_RED_BLACK",
                                        title = "Vermelho & Preto",
                                        subtitle = "Contraste noturno marcante com vermelho rubi e carmim",
                                        targetMode = "AMOLED",
                                        presetId = "AMOLED_RED_BLACK",
                                        previewBgHex = 0xFF000000,
                                        previewCardHex = 0xFF120B0D,
                                        previewTextHex = 0xFFFFFFFF,
                                        previewAccentHex = 0xFFEF4444
                                    ),
                                    OnboardingVisualChoice(
                                        id = "FOREST_NIGHT",
                                        title = "Verde Casa",
                                        subtitle = "Tons acolhedores de natureza, verde folha e turquesa",
                                        targetMode = "DARK",
                                        presetId = "FOREST_NIGHT",
                                        previewBgHex = 0xFF0A1614,
                                        previewCardHex = 0xFF0D2628,
                                        previewTextHex = 0xFFECFDF5,
                                        previewAccentHex = 0xFF34D399
                                    ),
                                    OnboardingVisualChoice(
                                        id = "EMERALD_GOLD",
                                        title = "Claro Suave",
                                        subtitle = "Fundo gelo limpo (#F6F7FB), cartões brancos e leitura leve",
                                        targetMode = "LIGHT",
                                        presetId = "EMERALD_GOLD",
                                        previewBgHex = 0xFFF6F7FB,
                                        previewCardHex = 0xFFFFFFFF,
                                        previewTextHex = 0xFF0F172A,
                                        previewAccentHex = 0xFF118D5F
                                    )
                                )

                                items(visualChoices.size) { idx ->
                                    val choice = visualChoices[idx]
                                    val activeProfile = config.profileForMode(config.themeMode)
                                    val isSelected = config.themeMode.equals(choice.targetMode, ignoreCase = true) &&
                                        activeProfile.presetId.equals(choice.presetId, ignoreCase = true)

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(cardRadius))
                                            .clickable {
                                                val preset = CustomizationCatalog.presets.firstOrNull {
                                                    it.id == choice.presetId
                                                }
                                                if (preset != null) {
                                                    customizationRepo.applyPresetToMode(choice.targetMode, preset)
                                                }
                                                // Also keep complementary mode presets aligned for Red & Black / Verde Casa
                                                if (choice.id == "AMOLED_RED_BLACK") {
                                                    CustomizationCatalog.presets.firstOrNull { it.id == "DARK_RED_BLACK" }
                                                        ?.let { customizationRepo.applyPresetToMode("DARK", it) }
                                                } else if (choice.id == "FOREST_NIGHT") {
                                                    CustomizationCatalog.presets.firstOrNull { it.id == "VERDE_CASA_LIGHT" }
                                                        ?.let { customizationRepo.applyPresetToMode("LIGHT", it) }
                                                    CustomizationCatalog.presets.firstOrNull { it.id == "AMOLED_VERDE_CASA" }
                                                        ?.let { customizationRepo.applyPresetToMode("AMOLED", it) }
                                                }
                                                customizationRepo.updateThemeMode(choice.targetMode)
                                                onChangeThemeMode(choice.targetMode)
                                                onSyncMemberThemeProfilesToCloud()
                                                triggerFeedback("Visual '${choice.title}' aplicado ao vivo!")
                                            }
                                            .testTag("onboarding_theme_card_${choice.id}"),
                                        shape = RoundedCornerShape(cardRadius),
                                        border = BorderStroke(
                                            width = if (isSelected) 2.5.dp else 1.dp,
                                            color = if (isSelected) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            }
                                        ),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            }
                                        )
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                                        ) {
                                            // Mini live palette preview badge
                                            Box(
                                                modifier = Modifier
                                                    .size(52.dp)
                                                    .clip(RoundedCornerShape(16.dp))
                                                    .background(Color(choice.previewBgHex.toInt()))
                                                    .border(
                                                        1.dp,
                                                        Color(choice.previewAccentHex.toInt()).copy(alpha = 0.7f),
                                                        RoundedCornerShape(16.dp)
                                                    ),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(32.dp)
                                                        .clip(RoundedCornerShape(10.dp))
                                                        .background(Color(choice.previewCardHex.toInt())),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Box(
                                                        modifier = Modifier
                                                            .size(14.dp)
                                                            .clip(CircleShape)
                                                            .background(Color(choice.previewAccentHex.toInt()))
                                                    )
                                                }
                                            }

                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = choice.title,
                                                    style = MaterialTheme.typography.titleMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                                Text(
                                                    text = choice.subtitle,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                                )
                                            }

                                            if (isSelected) {
                                                Icon(
                                                    imageVector = Icons.Default.CheckCircle,
                                                    contentDescription = "Selecionado",
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(24.dp)
                                                )
                                            }
                                        }
                                    }
                                }

                                item {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Palette,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Relaxa, depois dá pra personalizar cada cor no Perfil.",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.SemiBold,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }

                            // -------------------------------------------------
                            // PASSO 3: SOLO OU EM CONJUNTO
                            // -------------------------------------------------
                            OnboardingStepId.SOLO_OR_FAMILY -> {
                                item {
                                    OnboardingQuestionHeader(
                                        emojiBadge = "🏡",
                                        question = "Vai tocar a rotina no modo solo ou dividir a casa com alguém?",
                                        subtitle = "Escolha como quer organizar sua casa no Omni:"
                                    )
                                }

                                if (isAlreadyLinkedToActiveFamily) {
                                    item {
                                        Surface(
                                            shape = RoundedCornerShape(cardRadius),
                                            color = IncomeEmerald.copy(alpha = 0.14f),
                                            border = BorderStroke(1.5.dp, IncomeEmerald.copy(alpha = 0.6f)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("onboarding_active_family_protected_banner")
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(18.dp),
                                                verticalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Row(
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.Lock,
                                                        contentDescription = null,
                                                        tint = IncomeEmerald,
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                    Text(
                                                        text = "Família Atual Protegida: ${household?.name ?: "Família Vaz"} ($activeHouseholdId)",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.ExtraBold,
                                                        color = IncomeEmerald
                                                    )
                                                }
                                                Text(
                                                    text = "Você já está vinculado(a) à família ativa $activeHouseholdId (${household?.members?.size ?: 1} membro(s)). No modo revisão, sua conexão com a família está blindada para não haver risco de sair por acidente.",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }

                                val houseOptions = listOf(
                                    Triple(
                                        "SOLO",
                                        "Só eu por enquanto",
                                        "Vou organizar minha rotina, saúde, notas e finanças no meu próprio ritmo."
                                    ),
                                    Triple(
                                        "CREATE",
                                        "Criar minha casa/família",
                                        "Quero criar um espaço compartilhado e convidar quem mora comigo."
                                    ),
                                    Triple(
                                        "INVITE",
                                        "Tenho um código de convite",
                                        "Alguém da minha casa já criou a família e me passou o código."
                                    )
                                )

                                items(houseOptions.size) { idx ->
                                    val (modeKey, title, desc) = houseOptions[idx]
                                    val isSelected = selectedHouseMode == modeKey
                                    val iconVec = when (modeKey) {
                                        "CREATE" -> Icons.Default.Home
                                        "INVITE" -> Icons.Default.GroupAdd
                                        else -> Icons.Default.Person
                                    }

                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clip(RoundedCornerShape(cardRadius))
                                            .clickable(enabled = !isAlreadyLinkedToActiveFamily) {
                                                selectedHouseMode = modeKey
                                            }
                                            .testTag("onboarding_house_mode_$modeKey"),
                                        shape = RoundedCornerShape(cardRadius),
                                        border = BorderStroke(
                                            width = if (isSelected && !isAlreadyLinkedToActiveFamily) 2.5.dp else 1.dp,
                                            color = if (isSelected && !isAlreadyLinkedToActiveFamily) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
                                            }
                                        ),
                                        colors = CardDefaults.cardColors(
                                            containerColor = if (isSelected && !isAlreadyLinkedToActiveFamily) {
                                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
                                            } else {
                                                MaterialTheme.colorScheme.surface
                                            }
                                        )
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(16.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(44.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(
                                                        imageVector = iconVec,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary,
                                                        modifier = Modifier.size(22.dp)
                                                    )
                                                }
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = title,
                                                        style = MaterialTheme.typography.titleMedium,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                    Text(
                                                        text = desc,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                if (isSelected && !isAlreadyLinkedToActiveFamily) {
                                                    Icon(
                                                        imageVector = Icons.Default.CheckCircle,
                                                        contentDescription = null,
                                                        tint = MaterialTheme.colorScheme.primary
                                                    )
                                                }
                                            }

                                            AnimatedVisibility(
                                                visible = isSelected && modeKey == "CREATE" && !isAlreadyLinkedToActiveFamily
                                            ) {
                                                OutlinedTextField(
                                                    value = newFamilyNameDraft,
                                                    onValueChange = { newFamilyNameDraft = it },
                                                    label = { Text("Nome da sua casa ou família") },
                                                    placeholder = { Text("Ex.: Casa de $friendlyName") },
                                                    singleLine = true,
                                                    shape = RoundedCornerShape(16.dp),
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("onboarding_create_family_name_input")
                                                )
                                            }

                                            AnimatedVisibility(
                                                visible = isSelected && modeKey == "INVITE" && !isAlreadyLinkedToActiveFamily
                                            ) {
                                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                                    OutlinedTextField(
                                                        value = inviteCodeDraft,
                                                        onValueChange = {
                                                            inviteCodeDraft = it.uppercase().filter { ch ->
                                                                ch.isLetterOrDigit() || ch == '_' || ch == '-'
                                                            }
                                                        },
                                                        label = { Text("Código de convite da família") },
                                                        placeholder = { Text("Ex.: FAM_OMNI2448") },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(16.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("onboarding_invite_code_input")
                                                    )
                                                    if (inviteCodeDraft.isNotBlank()) {
                                                        FilledTonalButton(
                                                            onClick = {
                                                                onJoinHousehold(inviteCodeDraft.trim(), "Família Omni")
                                                                triggerFeedback("Conectando à família ${inviteCodeDraft.trim()}...")
                                                            },
                                                            shape = RoundedCornerShape(50),
                                                            modifier = Modifier.fillMaxWidth()
                                                        ) {
                                                            Text("Conectar com código agora", fontWeight = FontWeight.Bold)
                                                        }
                                                    }
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            // -------------------------------------------------
                            // PASSO 4: MÓDULOS DA ROTINA (INDEPENDENTE POR MEMBRO)
                            // -------------------------------------------------
                            OnboardingStepId.ROUTINE_MODULES -> {
                                item {
                                    OnboardingQuestionHeader(
                                        emojiBadge = "⚡",
                                        question = "O que faz parte do seu dia a dia hoje, $friendlyName?",
                                        subtitle = "Marca só o que fizer sentido pra você (fica salvo de forma independente no seu perfil):"
                                    )
                                }

                                item {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        // 1. Gestação (+ revelação suave inline de DPP e Nome/Gênero do bebê)
                                        OnboardingRoutineModuleToggleCard(
                                            emojiLabel = "🤰 Gestação",
                                            subtitle = "Acompanhamento semanal do bebê, DPP e contagem afetuosa no seu celular",
                                            selected = config.pregnancyEnabled,
                                            onToggle = {
                                                val next = !config.pregnancyEnabled
                                                customizationRepo.updatePregnancyModule(
                                                    enabled = next,
                                                    dppDate = dppDraft,
                                                    babyName = babyNameDraft,
                                                    babyGender = babyGenderDraft
                                                )
                                                onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                                                onSyncMemberThemeProfilesToCloud()
                                            },
                                            testTag = "onboarding_chip_pregnancy"
                                        ) {
                                            AnimatedVisibility(visible = config.pregnancyEnabled) {
                                                Column(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(top = 10.dp),
                                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                                ) {
                                                    MaskedDateTextField(
                                                        dateValue = dppDraft,
                                                        onDateValueChange = { formatted, _ ->
                                                            dppDraft = formatted
                                                            customizationRepo.updatePregnancyModule(
                                                                enabled = true,
                                                                dppDate = formatted,
                                                                babyName = babyNameDraft,
                                                                babyGender = babyGenderDraft
                                                            )
                                                            if (formatted.length == 10) {
                                                                onSyncPregnancyConfigToCloud(
                                                                    formatted,
                                                                    config.pregnancyComparisonMode.ifBlank { "TODOS" }
                                                                )
                                                            }
                                                        },
                                                        label = "Data Prevista do Parto - DPP (opcional)",
                                                        placeholder = "DD/MM/AAAA",
                                                        modifier = Modifier.fillMaxWidth(),
                                                        testTag = "onboarding_pregnancy_dpp_input"
                                                    )

                                                    OutlinedTextField(
                                                        value = babyNameDraft,
                                                        onValueChange = { newName ->
                                                            babyNameDraft = newName
                                                            customizationRepo.updateBabyIdentity(newName, babyGenderDraft)
                                                            onSyncBabyIdentityToCloud(newName.trim(), babyGenderDraft)
                                                        },
                                                        label = { Text("Nome do Bebê (opcional)") },
                                                        placeholder = { Text("Ex.: Aurora, Gael...") },
                                                        singleLine = true,
                                                        shape = RoundedCornerShape(16.dp),
                                                        modifier = Modifier
                                                            .fillMaxWidth()
                                                            .testTag("onboarding_baby_name_input")
                                                    )

                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        listOf(
                                                            "MENINO" to "👦 Menino",
                                                            "MENINA" to "👧 Menina",
                                                            "SURPRESA" to "✨ Surpresa"
                                                        ).forEach { (genderKey, genderLabel) ->
                                                            FilterChip(
                                                                selected = babyGenderDraft == genderKey,
                                                                onClick = {
                                                                    babyGenderDraft = genderKey
                                                                    customizationRepo.updateBabyIdentity(babyNameDraft, genderKey)
                                                                    onSyncBabyIdentityToCloud(babyNameDraft.trim(), genderKey)
                                                                },
                                                                label = {
                                                                    Text(
                                                                        text = genderLabel,
                                                                        fontWeight = if (babyGenderDraft == genderKey) FontWeight.ExtraBold else FontWeight.Medium,
                                                                        maxLines = 1,
                                                                        softWrap = false
                                                                    )
                                                                },
                                                                shape = RoundedCornerShape(50),
                                                                modifier = Modifier.testTag("onboarding_baby_gender_$genderKey")
                                                            )
                                                        }
                                                    }
                                                }
                                            }
                                        }

                                        // 3. Glicemia / Insulina
                                        OnboardingRoutineModuleToggleCard(
                                            emojiLabel = "🩸 Glicemia / Insulina",
                                            subtitle = "Medições de glicemia, doses de insulina e timer pós-refeição",
                                            selected = config.diabetesEnabled,
                                            onToggle = {
                                                val next = !config.diabetesEnabled
                                                customizationRepo.updateDiabetesModule(enabled = next)
                                                onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                                                onSyncMemberThemeProfilesToCloud()
                                            },
                                            testTag = "onboarding_chip_diabetes"
                                        )

                                        // 4. Pressão Arterial
                                        OnboardingRoutineModuleToggleCard(
                                            emojiLabel = "❤️ Pressão Arterial",
                                            subtitle = "Registro rápido de pressão sistólica/diastólica e pulso",
                                            selected = config.bloodPressureEnabled,
                                            onToggle = {
                                                val next = !config.bloodPressureEnabled
                                                customizationRepo.updateBloodPressureModule(enabled = next)
                                                onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                                                onSyncMemberThemeProfilesToCloud()
                                            },
                                            testTag = "onboarding_chip_blood_pressure"
                                        )

                                        // 5. Modo Dia Difícil (Dores/Fadiga)
                                        OnboardingRoutineModuleToggleCard(
                                            emojiLabel = "😮‍💨 Modo Dia Difícil (Dores/Fadiga)",
                                            subtitle = "Libera o botão de acolhimento na Agenda para focar só no essencial em dias pesados",
                                            selected = config.chronicPainFatigueEnabled,
                                            onToggle = {
                                                val next = !config.chronicPainFatigueEnabled
                                                customizationRepo.updateChronicPainFatigueModule(next)
                                                onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                                                onSyncMemberThemeProfilesToCloud()
                                            },
                                            testTag = "onboarding_chip_hard_day_mode"
                                        )

                                        // 6. Investimentos & Patrimônio (opcional)
                                        OnboardingRoutineModuleToggleCard(
                                            emojiLabel = "📈 Investimentos",
                                            subtitle = "Carteira de ativos, saldo na corretora, dividendos e simulador Bola de Neve",
                                            selected = config.investmentsEnabled,
                                            onToggle = {
                                                val next = !config.investmentsEnabled
                                                customizationRepo.updateInvestmentsModule(next)
                                                onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                                                onSyncMemberThemeProfilesToCloud()
                                            },
                                            testTag = "onboarding_chip_investments"
                                        )
                                    }
                                }
                            }

                            // -------------------------------------------------
                            // PASSO 5: TOQUE FINAL (HUB & FINANÇAS)
                            // -------------------------------------------------
                            OnboardingStepId.FINAL_TOUCH -> {
                                item {
                                    OnboardingQuestionHeader(
                                        emojiBadge = "✨",
                                        question = "Última rapidinha pra deixar o Omni com a sua cara:",
                                        subtitle = "Dois ajustes leves pro seu Hub e pro seu planejamento 60/20/20:"
                                    )
                                }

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
                                                .padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.SpaceBetween
                                            ) {
                                                Column(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .padding(end = 12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Text(
                                                        text = "🌤️ Quer uma Mensagem Diária positiva no topo do Hub?",
                                                        style = MaterialTheme.typography.titleSmall,
                                                        fontWeight = FontWeight.ExtraBold
                                                    )
                                                    Text(
                                                        text = "Uma frase curtinha e acolhedora logo abaixo da saudação do dia.",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                                Switch(
                                                    checked = config.threeShiftQuotesEnabled,
                                                    onCheckedChange = { enabled ->
                                                        customizationRepo.updateDiaryAndSupportModules(
                                                            threeShiftQuotesEnabled = enabled
                                                        )
                                                        onSyncMemberHealthSettingsToCloud(
                                                            customizationRepo.currentMemberHealthSettingsMap()
                                                        )
                                                        onSyncMemberThemeProfilesToCloud()
                                                    },
                                                    modifier = Modifier.testTag("onboarding_daily_quote_switch")
                                                )
                                            }
                                        }
                                    }
                                }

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
                                                .padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "📊 Quer colocar uma Renda Base só pra guiar seu plano 60/20/20?",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = "Relaxa, ela nunca entra como dinheiro em conta! Serve apenas como referência visual pros seus 60% Essenciais, 20% Estilo de Vida e 20% Futuro.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            OutlinedTextField(
                                                value = baseIncomeDraft,
                                                onValueChange = { raw ->
                                                    baseIncomeDraft = raw.filter { it.isDigit() || it == ',' || it == '.' }
                                                },
                                                label = { Text("Renda Base Mensal em R$ (opcional)") },
                                                placeholder = { Text("Ex.: 5000") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("onboarding_base_income_input")
                                            )
                                        }
                                    }
                                }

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
                                                .padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            Text(
                                                text = "🏦 Qual seu banco ou carteira principal? (opcional)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = "Selecione um banco para já criar sua primeira conta real em Finanças.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            androidx.compose.foundation.layout.FlowRow(
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                verticalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                BankAccountCatalog.presetInstitutions.take(7).forEach { (pName, pEmoji, _) ->
                                                    val isSelected = selectedPrimaryBankName == pName
                                                    FilterChip(
                                                        selected = isSelected,
                                                        onClick = {
                                                            selectedPrimaryBankName = if (isSelected) "" else pName
                                                        },
                                                        label = {
                                                            Text(
                                                                text = "$pEmoji $pName",
                                                                fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                                                maxLines = 1,
                                                                softWrap = false
                                                            )
                                                        },
                                                        shape = RoundedCornerShape(50)
                                                    )
                                                }
                                            }
                                            if (selectedPrimaryBankName.isNotBlank()) {
                                                SignedCurrencyAmountField(
                                                    value = primaryBankInitialBalanceDraft,
                                                    onValueChange = { primaryBankInitialBalanceDraft = it },
                                                    label = "Saldo atual em $selectedPrimaryBankName (R$ - opcional)",
                                                    allowNegative = true,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .testTag("onboarding_primary_bank_balance_input")
                                                )
                                            }
                                        }
                                    }
                                }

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
                                                .padding(18.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Text(
                                                text = "📍 Cidade / Bairro para pesquisar preços (opcional)",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = "Usado só quando você tocar em cotar preços na Lista de Compras.",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                            OutlinedTextField(
                                                value = priceSearchCityDraft,
                                                onValueChange = { priceSearchCityDraft = it.take(80) },
                                                label = { Text("Cidade / Bairro") },
                                                placeholder = { Text("Rio de Janeiro - RJ") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(16.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("onboarding_price_search_city_input")
                                            )
                                        }
                                    }
                                }

                                item {
                                    Surface(
                                        shape = RoundedCornerShape(16.dp),
                                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "💡 Fica tranquilo(a), $friendlyName: tudo isso pode ser alterado quando você quiser lá no Perfil.",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.padding(14.dp)
                                        )
                                    }
                                }
                            }
                        }

                        // Pluggable extension slots for future updates without adding pages
                        val extraBlocks = extraBlocksByStep[stepId].orEmpty()
                        items(extraBlocks.size) { blockIdx ->
                            extraBlocks[blockIdx]()
                        }
                    }
                }
            }

            // =================================================================
            // BOTTOM ACTION BAR: Next / "Bora pro Omni!" + "Pular e entrar"
            // =================================================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (safeStepIndex < activeSteps.lastIndex) {
                    Button(
                        onClick = goNextStep,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("onboarding_next_step_btn")
                    ) {
                        Text(
                            text = "Continuar",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                } else {
                    Button(
                        onClick = completeAndEnterOmni,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(54.dp)
                            .testTag("finish_modular_onboarding_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.CheckCircle,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Bora pro Omni!",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                    }

                    TextButton(
                        onClick = completeAndEnterOmni,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("skip_and_enter_onboarding_btn")
                    ) {
                        Text(
                            text = "Pular e entrar",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OnboardingQuestionHeader(
    emojiBadge: String,
    question: String,
    subtitle: String
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Text(
                        text = emojiBadge,
                        style = MaterialTheme.typography.headlineSmall
                    )
                }
            }
            Text(
                text = question,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.ExtraBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun OnboardingRoutineModuleToggleCard(
    emojiLabel: String,
    subtitle: String,
    selected: Boolean,
    onToggle: () -> Unit,
    testTag: String,
    expandedContent: (@Composable () -> Unit)? = null
) {
    val cardRadius = LocalOrganicCardRadius.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(cardRadius))
            .clickable { onToggle() }
            .testTag(testTag),
        shape = RoundedCornerShape(cardRadius),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)
            }
        ),
        colors = CardDefaults.cardColors(
            containerColor = if (selected) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surface
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .padding(end = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Text(
                        text = emojiLabel,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            if (selected) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant
                            }
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    if (selected) {
                        Icon(
                            imageVector = Icons.Default.Check,
                            contentDescription = "Ativo",
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }

            if (expandedContent != null) {
                expandedContent()
            }
        }
    }
}

/**
 * Reusable Modular Profile & Health Modules Editor
 * Used inside Section 3 of the Profile & Settings Screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModularProfileEditorContent(
    config: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    onSyncPregnancyConfigToCloud: (dppDate: String, comparisonMode: String) -> Unit = { _, _ -> },
    onSyncBabyIdentityToCloud: (babyName: String, babyGender: String) -> Unit = { _, _ -> },
    onSyncMemberHealthSettingsToCloud: (Map<String, Boolean>) -> Unit = {},
    onSyncGeminiApiKeyToCloud: (String) -> Unit = {},
    onReplayGuidedOnboarding: (() -> Unit)? = null,
    showGeminiApiKeyBlock: Boolean = true
) {
    var dppInput by remember(config.pregnancyDppDate) { mutableStateOf(config.pregnancyDppDate) }
    var babyNameInput by remember(config.babyName) { mutableStateOf(config.babyName) }
    var babyGenderInput by remember(config.babyGender) {
        mutableStateOf(
            when (config.babyGender.trim().uppercase()) {
                "MENINO", "MENINA", "SURPRESA" -> config.babyGender.trim().uppercase()
                else -> "SURPRESA"
            }
        )
    }
    var bpReminderInput by remember(config.bloodPressureReminderTime) {
        mutableStateOf(config.bloodPressureReminderTime)
    }
    var geminiApiKeyInput by remember(config.geminiApiKey) {
        mutableStateOf(config.geminiApiKey)
    }
    var showGeminiKeyPlain by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // =====================================================================
        // 1. MÓDULOS DE SAÚDE (Água, Gestação, Diabetes/Glicemia, Pressão, Dores/Fadiga)
        // =====================================================================
        ModularBlockCard(
            title = "Módulos de Saúde",
            subtitle = "Ative apenas os acompanhamentos que fazem sentido para você",
            icon = Icons.Default.MonitorHeart,
            accentColor = ExpenseCoral
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                // 1.1 Gestação (pede Data Prevista do Parto - DPP + Nome e Sexo do Bebê)
                HealthModuleSwitchCard(
                    title = "Gestação",
                    subtitle = "Visibilidade independente no seu celular • DPP, nome e sexo do bebê sincronizados na família",
                    icon = Icons.Default.ChildCare,
                    checked = config.pregnancyEnabled,
                    onCheckedChange = { enabled ->
                        customizationRepo.updatePregnancyModule(
                            enabled = enabled,
                            dppDate = dppInput,
                            babyName = babyNameInput,
                            babyGender = babyGenderInput
                        )
                        onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                    },
                    switchTestTag = "switch_pregnancy_module"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        MaskedDateTextField(
                            dateValue = dppInput,
                            onDateValueChange = { formatted, _ ->
                                dppInput = formatted
                                customizationRepo.updatePregnancyModule(
                                    enabled = config.pregnancyEnabled,
                                    dppDate = formatted,
                                    babyName = babyNameInput,
                                    babyGender = babyGenderInput
                                )
                                if (formatted.length == 10) {
                                    onSyncPregnancyConfigToCloud(formatted, config.pregnancyComparisonMode.ifBlank { "TODOS" })
                                }
                            },
                            label = "Data Prevista do Parto - DPP (DD/MM/AAAA)",
                            placeholder = "Ex: 15/05/2027",
                            modifier = Modifier.fillMaxWidth(),
                            testTag = "pregnancy_dpp_input"
                        )

                        OutlinedTextField(
                            value = babyNameInput,
                            onValueChange = { newName ->
                                babyNameInput = newName
                                customizationRepo.updateBabyIdentity(newName, babyGenderInput)
                                onSyncBabyIdentityToCloud(newName.trim(), babyGenderInput)
                            },
                            label = { Text("Nome do Bebê (opcional)") },
                            placeholder = { Text("Ex.: Aurora, Gael...") },
                            singleLine = true,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_pregnancy_baby_name_input")
                        )

                        Text(
                            text = "Sexo do Bebê (concordância nos textos):",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "MENINO" to "👦 Menino",
                                "MENINA" to "👧 Menina",
                                "SURPRESA" to "✨ Surpresa"
                            ).forEach { (key, label) ->
                                FilterChip(
                                    selected = babyGenderInput == key,
                                    onClick = {
                                        babyGenderInput = key
                                        customizationRepo.updateBabyIdentity(babyNameInput, key)
                                        onSyncBabyIdentityToCloud(babyNameInput.trim(), key)
                                    },
                                    label = {
                                        Text(
                                            text = label,
                                            fontWeight = if (babyGenderInput == key) FontWeight.ExtraBold else FontWeight.Medium
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("profile_baby_gender_chip_$key")
                                )
                            }
                        }
                    }
                }

                // 1.2 Diabetes / Glicemia (escolher horários/slots de medição)
                HealthModuleSwitchCard(
                    title = "Diabetes / Glicemia",
                    subtitle = "Visibilidade independente por membro • Desativar oculta glicemia, insulina e timer 1h",
                    icon = Icons.Default.Favorite,
                    checked = config.diabetesEnabled,
                    onCheckedChange = { enabled ->
                        customizationRepo.updateDiabetesModule(enabled = enabled)
                        onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                    },
                    switchTestTag = "switch_diabetes_module"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = "Toque nos horários/slots de medição que você utiliza:",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            DiabetesSlotCatalog.allSlots.forEach { slot ->
                                val selected = slot in config.diabetesSlots
                                FilterChip(
                                    selected = selected,
                                    onClick = { customizationRepo.toggleDiabetesSlot(slot) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                        }
                                    } else null,
                                    label = { Text(slot) },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("diabetes_slot_$slot")
                                )
                            }
                        }
                    }
                }

                // 1.3 Pressão Arterial (lembrete diário estritamente opcional)
                HealthModuleSwitchCard(
                    title = "Pressão Arterial",
                    subtitle = "Visibilidade independente por membro • Lembrete diário opcional",
                    icon = Icons.Default.MonitorHeart,
                    checked = config.bloodPressureEnabled,
                    onCheckedChange = { enabled ->
                        customizationRepo.updateBloodPressureModule(
                            enabled = enabled,
                            reminderEnabled = if (enabled) config.bloodPressureReminderEnabled else false,
                            reminderTime = bpReminderInput
                        )
                        onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                    },
                    switchTestTag = "switch_blood_pressure_module"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 2.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Lembrete diário para aferição",
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Text(
                                    text = if (config.bloodPressureReminderEnabled && bpReminderInput.isNotBlank()) {
                                        "Alarme ativo às $bpReminderInput"
                                    } else if (config.bloodPressureReminderEnabled) {
                                        "Escolha ou digite um horário (HH:mm) abaixo"
                                    } else {
                                        "Desativado — nenhum alarme de pressão será disparado"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = config.bloodPressureReminderEnabled,
                                onCheckedChange = { reminderOn ->
                                    customizationRepo.updateBloodPressureModule(
                                        enabled = config.bloodPressureEnabled,
                                        reminderEnabled = reminderOn,
                                        reminderTime = bpReminderInput
                                    )
                                    onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                                },
                                modifier = Modifier.testTag("switch_bp_daily_reminder")
                            )
                        }

                        AnimatedVisibility(visible = config.bloodPressureReminderEnabled) {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedTextField(
                                    value = bpReminderInput,
                                    onValueChange = {
                                        bpReminderInput = it
                                        customizationRepo.updateBloodPressureModule(
                                            enabled = config.bloodPressureEnabled,
                                            reminderEnabled = config.bloodPressureReminderEnabled,
                                            reminderTime = it
                                        )
                                    },
                                    label = { Text("Horário do Lembrete (ex: 21:30)") },
                                    singleLine = true,
                                    shape = RoundedCornerShape(16.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("bp_reminder_time_input")
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        "08:00 (Ao acordar)",
                                        "14:00 (Tarde)",
                                        "21:30 (Antes de dormir)"
                                    ).forEach { presetBp ->
                                        FilterChip(
                                            selected = bpReminderInput == presetBp,
                                            onClick = {
                                                bpReminderInput = presetBp
                                                customizationRepo.updateBloodPressureModule(
                                                    enabled = config.bloodPressureEnabled,
                                                    reminderEnabled = config.bloodPressureReminderEnabled,
                                                    reminderTime = presetBp
                                                )
                                            },
                                            label = { Text(presetBp) },
                                            shape = RoundedCornerShape(50)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                // 1.4 Dores Físicas / Fadiga (ativa o botão "Modo Dia Difícil" e a opção "Tarefa Essencial / Inegociável")
                HealthModuleSwitchCard(
                    title = "Dores Físicas / Fadiga",
                    subtitle = "Visibilidade independente por membro • Habilita o botão \"Modo Dia Difícil\" e tarefas essenciais na Agenda",
                    icon = Icons.Default.Healing,
                    checked = config.chronicPainFatigueEnabled,
                    onCheckedChange = { enabled ->
                        customizationRepo.updateChronicPainFatigueModule(enabled)
                        onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                    },
                    switchTestTag = "switch_pain_fatigue_module"
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Com este módulo ativo, você terá o botão \"Modo Dia Difícil\" no topo da Agenda e a opção de marcar tarefas como essenciais/inegociáveis.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // =====================================================================
        // 2. DIÁRIO E ACOLHIMENTO (Humor por hora, Mensagem Diária, Carta IA)
        // =====================================================================
        ModularBlockCard(
            title = "Diário e Acolhimento",
            subtitle = "Recursos de bem-estar emocional e mensagens de apoio",
            icon = Icons.Default.AutoAwesome,
            accentColor = IncomeEmerald
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SimpleToggleRow(
                    title = "Humor por hora",
                    subtitle = "Registre como está se sentindo ao longo dos turnos do dia",
                    checked = config.hourlyMoodEnabled,
                    onCheckedChange = {
                        customizationRepo.updateDiaryAndSupportModules(hourlyMoodEnabled = it)
                    },
                    testTag = "switch_hourly_mood"
                )
                SimpleToggleRow(
                    title = "Mensagem Diária",
                    subtitle = "Frase inspiradora diária exibida no Hub da Família",
                    checked = config.threeShiftQuotesEnabled,
                    onCheckedChange = {
                        customizationRepo.updateDiaryAndSupportModules(threeShiftQuotesEnabled = it)
                        onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                    },
                    testTag = "switch_three_shift_quotes"
                )
                SimpleToggleRow(
                    title = "Carta de Apoio por IA",
                    subtitle = "Receba uma carta personalizada de encorajamento em dias intensos",
                    checked = config.aiSupportLetterEnabled,
                    onCheckedChange = {
                        customizationRepo.updateDiaryAndSupportModules(aiSupportLetterEnabled = it)
                    },
                    testTag = "switch_ai_support_letter"
                )
                SimpleToggleRow(
                    title = "Proteger Diário Privado com Biometria / PIN",
                    subtitle = "Exige impressão digital, rosto ou PIN sempre que abrir a aba Diário (desativado por padrão)",
                    checked = config.diaryBiometricLockEnabled,
                    onCheckedChange = {
                        customizationRepo.updateDiaryBiometricLock(enabled = it)
                    },
                    testTag = "switch_diary_biometric_lock"
                )
                AnimatedVisibility(visible = config.diaryBiometricLockEnabled) {
                    val savedPin = config.diaryBackupPin.ifBlank { "1234" }
                    var isPinVerified by remember { mutableStateOf(false) }
                    var showVerifyCurrentPinDialog by remember { mutableStateOf(false) }
                    var currentPinAttempt by remember { mutableStateOf("") }
                    var currentPinError by remember { mutableStateOf(false) }
                    var newPinDraft by remember(savedPin) { mutableStateOf("") }

                    if (showVerifyCurrentPinDialog) {
                        androidx.compose.material3.AlertDialog(
                            onDismissRequest = {
                                showVerifyCurrentPinDialog = false
                                currentPinAttempt = ""
                                currentPinError = false
                            },
                            title = {
                                Text("Confirmar PIN Atual", fontWeight = FontWeight.Bold)
                            },
                            text = {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(
                                        text = "Digite o PIN atual do Diário Privado para autorizar a visualização ou alteração do código:",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    OutlinedTextField(
                                        value = currentPinAttempt,
                                        onValueChange = { raw ->
                                            currentPinAttempt = raw.filter { it.isDigit() }.take(6)
                                            currentPinError = false
                                        },
                                        label = { Text("PIN Atual") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.NumberPassword
                                        ),
                                        isError = currentPinError,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("verify_current_diary_pin_input")
                                    )
                                    if (currentPinError) {
                                        Text(
                                            text = "PIN incorreto. Tente novamente.",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            },
                            confirmButton = {
                                Button(
                                    onClick = {
                                        if (currentPinAttempt == savedPin) {
                                            isPinVerified = true
                                            newPinDraft = ""
                                            showVerifyCurrentPinDialog = false
                                            currentPinAttempt = ""
                                            currentPinError = false
                                        } else {
                                            currentPinError = true
                                        }
                                    },
                                    modifier = Modifier.testTag("confirm_verify_current_diary_pin_btn")
                                ) {
                                    Text("Validar PIN")
                                }
                            },
                            dismissButton = {
                                TextButton(
                                    onClick = {
                                        showVerifyCurrentPinDialog = false
                                        currentPinAttempt = ""
                                        currentPinError = false
                                    }
                                ) {
                                    Text("Cancelar")
                                }
                            }
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "🔒 Biometria do aparelho (digital / facial / bloqueio de tela) ativa. O PIN de segurança fica protegido e mascarado:",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            if (!isPinVerified) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column {
                                        Text(
                                            text = "PIN Configurado: ••••",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "Valide o PIN atual para alterar",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    OutlinedButton(
                                        onClick = {
                                            currentPinAttempt = ""
                                            currentPinError = false
                                            showVerifyCurrentPinDialog = true
                                        },
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.testTag("btn_unlock_pin_change")
                                    ) {
                                        Text("Alterar PIN")
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    OutlinedTextField(
                                        value = newPinDraft,
                                        onValueChange = { raw ->
                                            newPinDraft = raw.filter { it.isDigit() }.take(6)
                                        },
                                        label = { Text("Novo PIN (4 a 6 dígitos)") },
                                        singleLine = true,
                                        visualTransformation = PasswordVisualTransformation(),
                                        keyboardOptions = KeyboardOptions(
                                            keyboardType = KeyboardType.NumberPassword
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("input_diary_backup_pin")
                                    )
                                    Button(
                                        onClick = {
                                            if (newPinDraft.length >= 4) {
                                                customizationRepo.updateDiaryBiometricLock(
                                                    enabled = true,
                                                    backupPin = newPinDraft
                                                )
                                                isPinVerified = false
                                                newPinDraft = ""
                                            }
                                        },
                                        enabled = newPinDraft.length >= 4,
                                        shape = RoundedCornerShape(50),
                                        modifier = Modifier.testTag("save_new_diary_pin_btn")
                                    ) {
                                        Text("Salvar PIN")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // =====================================================================
        // 2.5. FINANÇAS & INVESTIMENTOS (OPCIONAL POR MEMBRO)
        // =====================================================================
        ModularBlockCard(
            title = "Investimentos & Patrimônio",
            subtitle = "Módulo opcional dentro de Finanças para ações, FIIs, renda fixa e dividendos",
            icon = Icons.Default.AutoAwesome,
            accentColor = MaterialTheme.colorScheme.primary
        ) {
            SimpleToggleRow(
                title = "Módulo de Investimentos",
                subtitle = "Destaca sua carteira, saldo da corretora, proventos e simulador Bola de Neve",
                checked = config.investmentsEnabled,
                onCheckedChange = { enabled ->
                    customizationRepo.updateInvestmentsModule(enabled)
                    onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                },
                testTag = "switch_investments_module"
            )
        }

        // =====================================================================
        // 3. INTELIGÊNCIA ARTIFICIAL (GEMINI) — CHAVE API GEMINI SOB DEMANDA
        // =====================================================================
        if (showGeminiApiKeyBlock) {
            ModularBlockCard(
                title = "Inteligência Artificial (Gemini)",
                subtitle = "Chave API Gemini usada exclusivamente sob demanda em exames/ultrassons e na Carta de Apoio (${com.example.data.GeminiMedicalExtractor.GEMINI_MODEL})",
                icon = Icons.Default.Key,
                accentColor = MaterialTheme.colorScheme.primary
            ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "A IA nunca roda em segundo plano. A chave fica salva com segurança na sua conta/família para leitura sob demanda de exames, ultrassons, pedidos, receitas e cartas de apoio.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = geminiApiKeyInput,
                        onValueChange = { geminiApiKeyInput = it.trim() },
                        label = { Text("Chave API Gemini (AIza...)") },
                        placeholder = { Text("Cole sua chave Gemini API aqui") },
                        singleLine = true,
                        visualTransformation = if (showGeminiKeyPlain) {
                            VisualTransformation.None
                        } else {
                            PasswordVisualTransformation()
                        },
                        trailingIcon = {
                            IconButton(onClick = { showGeminiKeyPlain = !showGeminiKeyPlain }) {
                                Icon(
                                    imageVector = if (showGeminiKeyPlain) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                    contentDescription = if (showGeminiKeyPlain) "Ocultar chave" else "Mostrar chave"
                                )
                            }
                        },
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("profile_gemini_api_key_input")
                    )

                    Button(
                        onClick = {
                            val cleanKey = geminiApiKeyInput.trim()
                            customizationRepo.updateGeminiApiKey(cleanKey)
                            onSyncGeminiApiKeyToCloud(cleanKey)
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("save_profile_gemini_api_key_btn")
                    ) {
                        Text("Salvar", fontWeight = FontWeight.Bold)
                    }
                }

                if (config.geminiApiKey.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IncomeEmerald.copy(alpha = 0.14f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "✓ Chave API Gemini configurada (${config.geminiApiKey.take(6)}••••••) • Pronta para ${com.example.data.GeminiMedicalExtractor.GEMINI_MODEL} sob demanda",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = IncomeEmerald,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                }
            }
        }
        }

        if (onReplayGuidedOnboarding != null) {
            OutlinedButton(
                onClick = onReplayGuidedOnboarding,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("section3_replay_onboarding_btn")
            ) {
                Text(
                    text = "✨ Rever Boas-Vindas (Onboarding)",
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

@Composable
private fun ModularBlockCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    content: @Composable () -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(accentColor.copy(alpha = 0.16f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = accentColor,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            content()
        }
    }
}

@Composable
private fun HealthModuleSwitchCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    switchTestTag: String,
    expandedContent: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = if (checked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.32f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.32f)
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = if (checked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Switch(
                    checked = checked,
                    onCheckedChange = onCheckedChange,
                    modifier = Modifier.testTag(switchTestTag)
                )
            }

            AnimatedVisibility(visible = checked) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp)
                ) {
                    expandedContent()
                }
            }
        }
    }
}

@Composable
private fun SimpleToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (checked) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f)
        } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f)
        },
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier
                    .weight(1f)
                    .padding(end = 10.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.testTag(testTag)
            )
        }
    }
}
