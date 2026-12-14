package com.example.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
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
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppCustomizationConfig
import com.example.data.AppUpdateManager
import com.example.data.AppUpdateUiState
import com.example.data.CustomizationCatalog
import com.example.data.CustomizationRepository
import com.example.data.FamilyMemberBadge
import com.example.data.GeminiMedicalExtractor
import com.example.data.Household
import com.example.data.OmniShareHelper
import com.example.data.UserProfile
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOrganicCardRadius

internal enum class ProfileSubScreen {
    ROOT,
    CLOUD_AND_UPDATE,
    COLOR_STUDIO,
    MODULES_AND_HUB,
    SOUNDS_AND_NOTIFICATIONS,
    GEMINI_API_KEY,
    FAMILY_AND_HOUSEHOLD,
    PROFILE_IDENTITY,
    BACKUP_AND_DATA
}

@Composable
internal fun ProfileSettingsSectionGroup(
    title: String,
    content: @Composable ColumnScope.() -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 6.dp)
        )
        Surface(
            shape = RoundedCornerShape(cardRadius.coerceAtMost(22.dp)),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                content = content
            )
        }
    }
}

@Composable
internal fun ProfileSettingsRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    trailingText: String? = null,
    badgeText: String? = null,
    badgeColor: Color = IncomeEmerald,
    showChevron: Boolean = true,
    trailingAction: (@Composable () -> Unit)? = null,
    onClick: () -> Unit,
    testTag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag(testTag),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(RoundedCornerShape(10.dp))
                .background(iconTint.copy(alpha = 0.14f)),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = iconTint,
                modifier = Modifier.size(19.dp)
            )
        }

        Text(
            text = title,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )

        if (!badgeText.isNullOrBlank()) {
            Surface(
                shape = RoundedCornerShape(50),
                color = badgeColor.copy(alpha = 0.15f)
            ) {
                Text(
                    text = badgeText,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeColor,
                    maxLines = 1,
                    softWrap = false,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                )
            }
        } else if (!trailingText.isNullOrBlank()) {
            Text(
                text = trailingText,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (trailingAction != null) {
            trailingAction()
        }

        if (showChevron) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                modifier = Modifier.size(20.dp)
            )
        }
    }
}

@Composable
internal fun ProfileRowDivider() {
    HorizontalDivider(
        modifier = Modifier.padding(start = 60.dp, end = 14.dp),
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
    )
}

@Composable
internal fun ProfileSubScreenContainer(
    title: String,
    onBack: () -> Unit,
    testTag: String,
    content: LazyListScope.() -> Unit
) {
    BackHandler(onBack = onBack)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag(testTag),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "subscreen_top_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                        .testTag("profile_subscreen_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar aos Ajustes"
                    )
                }
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.ExtraBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
            }
        }
        content()
    }
}

@Composable
internal fun ProfileGeminiApiKeySubScreen(
    config: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    onSyncGeminiApiKeyToCloud: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val context = LocalContext.current
    val triggerFeedback = rememberOmniFeedback()
    var geminiApiKeyInput by remember(config.geminiApiKey) {
        mutableStateOf(config.geminiApiKey)
    }
    var showGeminiKeyPlain by remember { mutableStateOf(false) }
    val hasActiveKey = config.getEffectiveGeminiApiKey().isNotBlank()

    ProfileSubScreenContainer(
        title = "Chave API Gemini (IA)",
        onBack = onBack,
        testTag = "profile_subscreen_gemini_key"
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(
                                    (if (hasActiveKey) IncomeEmerald else MaterialTheme.colorScheme.primary).copy(alpha = 0.14f)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Key,
                                contentDescription = null,
                                tint = if (hasActiveKey) IncomeEmerald else MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (hasActiveKey) "IA Gemini Ativa" else "Configurar IA Gratuita",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (hasActiveKey) IncomeEmerald else MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Modelo: ${GeminiMedicalExtractor.GEMINI_MODEL} • Uso sob demanda",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Text(
                        text = "Usada apenas sob demanda para leitura de exames, extratos/Pix, cupons, vacinas e Carta de Apoio. Sincronizada na sua família.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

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
                            .fillMaxWidth()
                            .testTag("profile_gemini_api_key_input")
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                val cleanKey = geminiApiKeyInput.trim()
                                customizationRepo.updateGeminiApiKey(cleanKey)
                                onSyncGeminiApiKeyToCloud(cleanKey)
                                triggerFeedback(
                                    if (cleanKey.isNotBlank()) "Chave API Gemini salva e sincronizada!"
                                    else "Chave API Gemini removida."
                                )
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("save_profile_gemini_api_key_btn")
                        ) {
                            Text("Salvar Chave", fontWeight = FontWeight.Bold)
                        }

                        if (config.geminiApiKey.isNotBlank()) {
                            OutlinedButton(
                                onClick = {
                                    geminiApiKeyInput = ""
                                    customizationRepo.updateGeminiApiKey("")
                                    onSyncGeminiApiKeyToCloud("")
                                    onShowMessage("Chave API removida.")
                                },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("clear_profile_gemini_api_key_btn")
                            ) {
                                Text("Limpar")
                            }
                        }
                    }

                    if (config.geminiApiKey.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = IncomeEmerald.copy(alpha = 0.14f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = "✓ Chave ativa (${config.geminiApiKey.take(6)}••••••)",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = IncomeEmerald,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    FilledTonalButton(
                        onClick = {
                            if (!OmniShareHelper.openGoogleAiStudioApiKeyPage(context)) {
                                onShowMessage("Abra aistudio.google.com/apikey no navegador para gerar sua chave.")
                            }
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("open_ai_studio_api_key_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gerar Chave Grátis no Google AI Studio", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProfileCloudAndUpdateSubScreen(
    household: Household,
    userEmail: String?,
    syncedItemsTotalCount: Int,
    updateState: AppUpdateUiState?,
    updateManager: AppUpdateManager?,
    onForceCloudSyncNow: () -> Unit,
    onEnsureBackgroundNotifications: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val triggerFeedback = rememberOmniFeedback()

    ProfileSubScreenContainer(
        title = "Nuvem & Atualizações",
        onBack = onBack,
        testTag = "profile_subscreen_cloud_update"
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = if (!userEmail.isNullOrBlank()) {
                            "Conta Google: $userEmail\nFamília: ${household.householdId} • $syncedItemsTotalCount itens sincronizados"
                        } else {
                            "Modo Local • Entre com sua conta Google para sincronizar na nuvem"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = {
                                triggerFeedback("Sincronizando dados com o Cloud Firestore...")
                                onForceCloudSyncNow()
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("force_cloud_sync_now_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Sincronizar",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }

                        FilledTonalButton(
                            onClick = onEnsureBackgroundNotifications,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("ensure_background_notifications_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Notifications,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Alarmes 2º Plano",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        if (updateState != null && updateManager != null) {
            item {
                AppUpdateControlCenterCard(
                    updateState = updateState,
                    updateManager = updateManager,
                    onShowMessage = onShowMessage
                )
            }
        }
    }
}

@Composable
internal fun ProfileModulesAndHubSubScreen(
    config: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    onSyncPregnancyConfigToCloud: (dppDate: String, comparisonMode: String) -> Unit,
    onSyncBabyIdentityToCloud: (babyName: String, babyGender: String) -> Unit,
    onSyncMemberHealthSettingsToCloud: (Map<String, Boolean>) -> Unit,
    onSyncMemberThemeProfilesToCloud: () -> Unit = {},
    onSyncGeminiApiKeyToCloud: (String) -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    ProfileSubScreenContainer(
        title = "Módulos & Meu Hub",
        onBack = onBack,
        testTag = "profile_subscreen_modules_hub"
    ) {
        item {
            ModularProfileEditorContent(
                config = config,
                customizationRepo = customizationRepo,
                onSyncPregnancyConfigToCloud = onSyncPregnancyConfigToCloud,
                onSyncBabyIdentityToCloud = onSyncBabyIdentityToCloud,
                onSyncMemberHealthSettingsToCloud = onSyncMemberHealthSettingsToCloud,
                onSyncGeminiApiKeyToCloud = onSyncGeminiApiKeyToCloud,
                onReplayGuidedOnboarding = null,
                showGeminiApiKeyBlock = false
            )
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Blocos do Hub",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )

                    val orderedIds = config.hubWidgetOrder
                    orderedIds.forEachIndexed { index, widgetId ->
                        val spec = CustomizationCatalog.hubWidgets.firstOrNull { it.id == widgetId }
                        if (spec != null) {
                            val isEnabled = if (widgetId == com.example.data.HubWidgetIds.BALANCE_RING) {
                                config.isHubFinanceVisible()
                            } else {
                                widgetId in config.enabledHubWidgets
                            }
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(vertical = 4.dp)
                                    .testTag("hub_builder_row_$widgetId"),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = spec.title,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        customizationRepo.moveHubWidget(widgetId, -1)
                                        onSyncMemberThemeProfilesToCloud()
                                    },
                                    enabled = index > 0,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("move_up_$widgetId")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowUpward,
                                        contentDescription = "Subir bloco",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        customizationRepo.moveHubWidget(widgetId, 1)
                                        onSyncMemberThemeProfilesToCloud()
                                    },
                                    enabled = index < orderedIds.lastIndex,
                                    modifier = Modifier
                                        .size(34.dp)
                                        .testTag("move_down_$widgetId")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ArrowDownward,
                                        contentDescription = "Descer bloco",
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                                Switch(
                                    checked = isEnabled,
                                    onCheckedChange = { checked ->
                                        customizationRepo.toggleHubWidget(widgetId, checked)
                                        onSyncMemberHealthSettingsToCloud(
                                            customizationRepo.currentMemberHealthSettingsMap()
                                        )
                                        onSyncMemberThemeProfilesToCloud()
                                    },
                                    modifier = Modifier.testTag("toggle_widget_$widgetId")
                                )
                            }
                            if (index < orderedIds.lastIndex) {
                                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            customizationRepo.resetHubWidgetsToDefault()
                            onSyncMemberHealthSettingsToCloud(
                                customizationRepo.currentMemberHealthSettingsMap()
                            )
                            onSyncMemberThemeProfilesToCloud()
                            onShowMessage("Blocos do Hub restaurados para o padrão!")
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reset_hub_widgets_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.RestartAlt,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Restaurar Padrão do Hub")
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileSoundsSubScreen(
    config: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    onEnsureBackgroundNotifications: () -> Unit,
    onShowMessage: (String) -> Unit,
    onBack: () -> Unit
) {
    val triggerFeedback = rememberOmniFeedback()

    ProfileSubScreenContainer(
        title = "Sons & Notificações",
        onBack = onBack,
        testTag = "profile_subscreen_sounds"
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("morning_summary_config_card")
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "☀️ Resumo Matinal Automático",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "Compromissos, contas do dia e compras pendentes.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(
                            checked = config.morningSummaryEnabled,
                            onCheckedChange = { enabled ->
                                customizationRepo.updateMorningSummaryConfig(
                                    enabled = enabled,
                                    hour = config.morningSummaryHour,
                                    minute = config.morningSummaryMinute
                                )
                                triggerFeedback(
                                    if (enabled) "Resumo Matinal ativado!" else "Resumo Matinal desativado."
                                )
                            },
                            modifier = Modifier.testTag("morning_summary_toggle")
                        )
                    }

                    if (config.morningSummaryEnabled) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(7 to 0, 7 to 30, 8 to 0, 8 to 30, 9 to 0).forEach { (h, m) ->
                                val timeLabel = String.format(java.util.Locale.getDefault(), "%02d:%02d", h, m)
                                val isSelected = config.morningSummaryHour == h && config.morningSummaryMinute == m
                                FilterChip(
                                    selected = isSelected,
                                    onClick = {
                                        customizationRepo.updateMorningSummaryConfig(
                                            enabled = true,
                                            hour = h,
                                            minute = m
                                        )
                                        triggerFeedback("Resumo Matinal agendado para $timeLabel!")
                                    },
                                    label = {
                                        Text(
                                            text = timeLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }

        item {
            OmniGlobalSoundSettingsSection(
                config = config,
                customizationRepo = customizationRepo,
                onShowMessage = onShowMessage
            )
        }

        item {
            OutlinedButton(
                onClick = onEnsureBackgroundNotifications,
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("sounds_ensure_background_notifications_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Notifications,
                    contentDescription = null,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                Text("Verificar Alarmes Exatos em 2º Plano", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ProfileIdentitySubScreen(
    nameInput: String,
    onNameInputChange: (String) -> Unit,
    selectedColorHex: Long,
    profilePhotoPath: String,
    profilePhotoVersion: Long,
    effectiveAvatarBase64: String,
    userEmail: String?,
    customizationRepo: CustomizationRepository,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onUpdateProfileIdentity: (String, Long) -> Unit,
    onBack: () -> Unit
) {
    val triggerFeedback = rememberOmniFeedback()

    ProfileSubScreenContainer(
        title = "Meu Perfil",
        onBack = onBack,
        testTag = "profile_subscreen_identity"
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ProfileAvatarBadge(
                            profileName = nameInput,
                            profileColorHex = selectedColorHex,
                            profilePhotoPath = profilePhotoPath,
                            profilePhotoVersion = profilePhotoVersion,
                            profileAvatarBase64 = effectiveAvatarBase64,
                            size = 72.dp,
                            onClick = onPickPhoto,
                            testTag = "profile_large_avatar_picker"
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = onPickPhoto,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("pick_profile_photo_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.AddAPhoto,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Escolher Foto")
                            }

                            if (profilePhotoPath.isNotBlank() || effectiveAvatarBase64.isNotBlank()) {
                                OutlinedButton(
                                    onClick = onClearPhoto,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("clear_profile_photo_btn")
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.DeleteOutline,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Remover Foto")
                                }
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = nameInput,
                            onValueChange = onNameInputChange,
                            label = { Text("Seu Nome") },
                            singleLine = true,
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_name_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val clean = nameInput.trim().takeIf {
                                    it.isNotBlank() && !it.equals("Você", ignoreCase = true)
                                } ?: userEmail?.substringBefore("@")?.takeIf { it.isNotBlank() } ?: "Membro"
                                onNameInputChange(clean)
                                customizationRepo.updateProfileIdentity(clean, selectedColorHex)
                                onUpdateProfileIdentity(clean, selectedColorHex)
                                triggerFeedback("Nome do perfil salvo!")
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("save_profile_name_btn")
                        ) {
                            Text("Salvar", fontWeight = FontWeight.Bold)
                        }
                    }

                    Text(
                        text = "Cor na Agenda:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CustomizationCatalog.memberAgendaColors.forEach { (colorName, hex) ->
                            val c = Color(hex.toInt())
                            val isSelected = selectedColorHex == hex
                            FilterChip(
                                selected = isSelected,
                                onClick = {
                                    customizationRepo.updateProfileIdentity(nameInput, hex)
                                    onUpdateProfileIdentity(nameInput, hex)
                                    triggerFeedback("Cor na Agenda alterada para $colorName!")
                                },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                    )
                                },
                                label = {
                                    Text(
                                        text = colorName,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProfileFamilySubScreen(
    household: Household,
    userProfile: UserProfile?,
    effectiveMembers: List<FamilyMemberBadge>,
    onOpenIdentity: () -> Unit,
    onToggleInviteOpen: (Boolean) -> Unit,
    onAddMember: () -> Unit,
    onEditMember: (FamilyMemberBadge) -> Unit,
    onRequestDeleteMember: (FamilyMemberBadge) -> Unit,
    onOpenCreateFamilyDialog: () -> Unit,
    onJoinHousehold: (String, String) -> Unit,
    onBack: () -> Unit
) {
    val clipboardManager = LocalClipboardManager.current
    val triggerFeedback = rememberOmniFeedback()
    var copiedFeedback by remember { mutableStateOf(false) }
    var expandAdvancedFamilyOptions by remember { mutableStateOf(false) }
    var targetCodeInput by remember { mutableStateOf("") }
    var targetFamilyNameInput by remember(household.name) { mutableStateOf(household.name) }

    ProfileSubScreenContainer(
        title = "Casa & Família",
        onBack = onBack,
        testTag = "profile_subscreen_family"
    ) {
        item {
            ProfileSettingsSectionGroup(title = "Seu Perfil na Casa") {
                ProfileSettingsRow(
                    icon = Icons.Default.Person,
                    iconTint = MaterialTheme.colorScheme.primary,
                    title = "Foto, Nome & Cor na Agenda",
                    onClick = onOpenIdentity,
                    testTag = "family_open_identity_row"
                )
            }
        }

        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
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
                                text = household.name,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Text(
                                text = household.householdId,
                                style = MaterialTheme.typography.titleLarge,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        OutlinedButton(
                            onClick = {
                                clipboardManager.setText(AnnotatedString(household.householdId))
                                copiedFeedback = true
                                triggerFeedback("Código ${household.householdId} copiado!")
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("copy_household_code_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ContentCopy,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (copiedFeedback) "Copiado!" else "Copiar")
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Convite aberto",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (household.inviteOpen) {
                                    "Familiares podem entrar com o código"
                                } else {
                                    "Fechado para novos integrantes"
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Spacer(modifier = Modifier.width(8.dp))
                        Switch(
                            checked = household.inviteOpen,
                            onCheckedChange = onToggleInviteOpen,
                            modifier = Modifier.testTag("toggle_household_invite_open_switch")
                        )
                    }

                    FilledTonalButton(
                        onClick = onAddMember,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("add_family_member_btn")
                    ) {
                        Icon(
                            imageVector = Icons.Default.GroupAdd,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Adicionar Integrante", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        // Members list
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("family_members_list_card")
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Integrantes (${effectiveMembers.size})",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )

                    effectiveMembers.forEachIndexed { index, member ->
                        val memberColor = if (member.colorHex != 0L) {
                            Color(member.colorHex.toInt())
                        } else {
                            MaterialTheme.colorScheme.primary
                        }
                        val memberBitmap = remember(member.avatarBase64) {
                            if (member.avatarBase64.isNotBlank()) {
                                runCatching {
                                    val bytes = android.util.Base64.decode(member.avatarBase64, android.util.Base64.DEFAULT)
                                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                }.getOrNull()
                            } else null
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 4.dp)
                                .testTag("family_member_row_${member.userId}"),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(38.dp)
                                        .clip(CircleShape)
                                        .background(memberColor.copy(alpha = 0.18f))
                                        .border(2.dp, memberColor, CircleShape),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (memberBitmap != null) {
                                        Image(
                                            bitmap = memberBitmap,
                                            contentDescription = member.displayName,
                                            contentScale = ContentScale.Crop,
                                            modifier = Modifier
                                                .fillMaxSize()
                                                .padding(2.dp)
                                                .clip(CircleShape)
                                        )
                                    } else {
                                        Text(
                                            text = member.avatarEmoji.ifBlank { "🧑" },
                                            style = MaterialTheme.typography.titleMedium
                                        )
                                    }
                                }
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = member.displayName,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = member.role.ifBlank { "Membro" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = memberColor,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                OutlinedButton(
                                    onClick = { onEditMember(member) },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier.testTag("edit_family_member_${member.userId}")
                                ) {
                                    Text("Editar", style = MaterialTheme.typography.labelSmall)
                                }
                                val isAdminMember = member.role.equals("ADMIN", ignoreCase = true) ||
                                    member.userId == userProfile?.userId ||
                                    member.userId == household.ownerId ||
                                    member.isCurrentUser
                                if (effectiveMembers.size > 1 && !isAdminMember) {
                                    IconButton(
                                        onClick = { onRequestDeleteMember(member) },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("delete_family_member_${member.userId}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Remover membro",
                                            tint = MaterialTheme.colorScheme.error,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                        if (index < effectiveMembers.lastIndex) {
                            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.30f))
                        }
                    }
                }
            }
        }

        // Collapsible advanced family options
        item {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(18.dp))
                    .testTag("advanced_family_options_container")
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { expandAdvancedFamilyOptions = !expandAdvancedFamilyOptions }
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (expandAdvancedFamilyOptions) {
                                "Opções avançadas de família ▲"
                            } else {
                                "Opções avançadas de família ▼"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    AnimatedVisibility(visible = expandAdvancedFamilyOptions) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 14.dp, bottom = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "Trocar ou criar uma nova família desvinculará sua sessão atual de ${household.householdId}.",
                                style = MaterialTheme.typography.bodySmall,
                                color = ExpenseCoral
                            )

                            OutlinedButton(
                                onClick = onOpenCreateFamilyDialog,
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_create_family_dialog_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.FamilyRestroom,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Criar Nova Família")
                            }

                            OutlinedTextField(
                                value = targetCodeInput,
                                onValueChange = { targetCodeInput = it.uppercase() },
                                label = { Text("Código Familiar (Ex: FAM_SILVA01)") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("join_household_code_input")
                            )

                            OutlinedTextField(
                                value = targetFamilyNameInput,
                                onValueChange = { targetFamilyNameInput = it },
                                label = { Text("Nome da Família") },
                                singleLine = true,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.fillMaxWidth()
                            )

                            Button(
                                onClick = {
                                    if (targetCodeInput.isNotBlank()) {
                                        onJoinHousehold(targetCodeInput, targetFamilyNameInput)
                                        targetCodeInput = ""
                                    }
                                },
                                enabled = targetCodeInput.isNotBlank(),
                                shape = RoundedCornerShape(50),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("join_household_submit_btn")
                            ) {
                                Text("Conectar ao Espaço Familiar", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun ProfileBackupSubScreen(
    onExportJson: () -> Unit,
    onImportJson: () -> Unit,
    onReplayGuidedOnboarding: () -> Unit,
    onBack: () -> Unit
) {
    ProfileSubScreenContainer(
        title = "Backup JSON & Dados",
        onBack = onBack,
        testTag = "profile_subscreen_backup"
    ) {
        item {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Exporte ou restaure uma cópia completa (.json) com tarefas, finanças, saúde, diário e compras.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = onExportJson,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("export_backup_json_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowUpward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Exportar JSON", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }

                        OutlinedButton(
                            onClick = onImportJson,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("restore_backup_json_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.ArrowDownward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Importar JSON", fontWeight = FontWeight.Bold, maxLines = 1, softWrap = false)
                        }
                    }

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    OutlinedButton(
                        onClick = onReplayGuidedOnboarding,
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("section7_replay_onboarding_btn")
                    ) {
                        Text(
                            text = "✨ Rever Boas-Vindas (Onboarding)",
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}
