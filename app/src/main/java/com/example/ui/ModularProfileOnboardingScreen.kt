package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ChildCare
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Healing
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.MonitorHeart
import androidx.compose.material.icons.filled.SelfImprovement
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.example.data.AppCustomizationConfig
import com.example.data.CustomizationRepository
import com.example.data.DiabetesSlotCatalog
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.LocalOrganicCardRadius

/**
 * Full-screen First-Access Onboarding for "Meu Perfil e Módulos".
 */
@Composable
fun ModularProfileOnboardingScreen(
    config: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    onFinishOnboarding: () -> Unit,
    onSyncPregnancyConfigToCloud: (dppDate: String, comparisonMode: String) -> Unit = { _, _ -> },
    onSyncBabyIdentityToCloud: (babyName: String, babyGender: String) -> Unit = { _, _ -> },
    onSyncMemberHealthSettingsToCloud: (Map<String, Boolean>) -> Unit = {},
    onSyncGeminiApiKeyToCloud: (String) -> Unit = {}
) {
    val cardRadius = LocalOrganicCardRadius.current
    val triggerFeedback = rememberOmniFeedback()

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .testTag("modular_profile_onboarding_screen"),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(cardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(
                            Brush.verticalGradient(
                                colors = listOf(
                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                    MaterialTheme.colorScheme.surface
                                )
                            )
                        )
                        .padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.SelfImprovement,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Meu Perfil e Módulos",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Personalize seus módulos de saúde, acolhimento diário e IA",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Configure agora para moldar o Omni à sua rotina real. Você pode alterar qualquer opção depois no menu do seu Perfil.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(12.dp)
                        )
                    }
                }
            }
        }

        item {
            ModularProfileEditorContent(
                config = config,
                customizationRepo = customizationRepo,
                onSyncPregnancyConfigToCloud = onSyncPregnancyConfigToCloud,
                onSyncBabyIdentityToCloud = onSyncBabyIdentityToCloud,
                onSyncMemberHealthSettingsToCloud = onSyncMemberHealthSettingsToCloud,
                onSyncGeminiApiKeyToCloud = onSyncGeminiApiKeyToCloud
            )
        }

        item {
            Button(
                onClick = {
                    customizationRepo.completeModularOnboarding()
                    onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                    triggerFeedback("Perfil Modular salvo com sucesso!")
                    onFinishOnboarding()
                },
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
                    text = "Salvar Meu Perfil e Entrar no App",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }
        }
    }
}

/**
 * Reusable Modular Profile & Health Modules Editor
 * Used inside both First-Access Onboarding and the Profile & Settings Screen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ModularProfileEditorContent(
    config: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    onSyncPregnancyConfigToCloud: (dppDate: String, comparisonMode: String) -> Unit = { _, _ -> },
    onSyncBabyIdentityToCloud: (babyName: String, babyGender: String) -> Unit = { _, _ -> },
    onSyncMemberHealthSettingsToCloud: (Map<String, Boolean>) -> Unit = {},
    onSyncGeminiApiKeyToCloud: (String) -> Unit = {}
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
        // 1. MÓDULOS DE SAÚDE (Gestação, Diabetes/Glicemia, Pressão, Dores/Fadiga)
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

                // 1.3 Pressão Arterial (pedir horário do lembrete, ex: antes de dormir)
                HealthModuleSwitchCard(
                    title = "Pressão Arterial",
                    subtitle = "Visibilidade independente por membro • Lembrete diário para aferição",
                    icon = Icons.Default.MonitorHeart,
                    checked = config.bloodPressureEnabled,
                    onCheckedChange = { enabled ->
                        customizationRepo.updateBloodPressureModule(
                            enabled = enabled,
                            reminderTime = bpReminderInput
                        )
                        onSyncMemberHealthSettingsToCloud(customizationRepo.currentMemberHealthSettingsMap())
                    },
                    switchTestTag = "switch_blood_pressure_module"
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = bpReminderInput,
                            onValueChange = {
                                bpReminderInput = it
                                customizationRepo.updateBloodPressureModule(
                                    enabled = true,
                                    reminderTime = it
                                )
                            },
                            label = { Text("Horário do Lembrete (ex: 21:30 - Antes de dormir)") },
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
                                            enabled = true,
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
                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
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
                                androidx.compose.material3.TextButton(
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
                                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
                                            keyboardType = androidx.compose.ui.text.input.KeyboardType.NumberPassword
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
        // 3. INTELIGÊNCIA ARTIFICIAL (GEMINI) — CHAVE API GEMINI SOB DEMANDA
        // =====================================================================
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
