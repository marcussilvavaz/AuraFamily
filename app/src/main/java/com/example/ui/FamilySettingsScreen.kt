package com.example.ui

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.isSystemInDarkTheme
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
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.HelpOutline
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FamilyRestroom
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.RestartAlt
import androidx.compose.material.icons.filled.Watch
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.AgendaLayoutMode
import com.example.data.AppCustomizationConfig
import com.example.data.AppUpdateManager
import com.example.data.AppUpdateUiState
import com.example.data.CustomizationCatalog
import com.example.data.CustomizationRepository
import com.example.data.Household
import com.example.data.OrganicVisualStyle
import com.example.data.UserProfile
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalOrganicCardRadius
import kotlinx.coroutines.launch
import java.io.File
import kotlin.math.max
import kotlin.math.min

/**
 * Reusable Profile Avatar Badge that displays the user's selected gallery photo
 * (or initials) surrounded by a ring in their chosen Family Agenda profile color.
 */
@Composable
fun ProfileAvatarBadge(
    profileName: String,
    profileColorHex: Long,
    profilePhotoPath: String,
    profilePhotoVersion: Long,
    profileAvatarBase64: String = "",
    size: Dp = 48.dp,
    onClick: (() -> Unit)? = null,
    testTag: String = "profile_avatar_badge"
) {
    val ringColor = remember(profileColorHex) {
        if (profileColorHex != 0L) Color(profileColorHex.toInt()) else Color(0xFF0B6E4F)
    }

    val imageBitmap = remember(profileAvatarBase64, profilePhotoPath, profilePhotoVersion) {
        if (profileAvatarBase64.isNotBlank()) {
            runCatching {
                val bytes = android.util.Base64.decode(profileAvatarBase64, android.util.Base64.DEFAULT)
                BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
            }.getOrNull()
        } else if (profilePhotoPath.isNotBlank()) {
            runCatching {
                val file = File(profilePhotoPath)
                if (file.exists()) {
                    BitmapFactory.decodeFile(file.absolutePath)?.asImageBitmap()
                } else {
                    null
                }
            }.getOrNull()
        } else {
            null
        }
    }

    val initials = remember(profileName) {
        val clean = profileName.trim()
        val parts = clean.split(" ").filter { it.isNotBlank() }
        when {
            clean.equals("Você", ignoreCase = true) || clean.equals("VO", ignoreCase = true) -> "OM"
            parts.size >= 2 -> "${parts[0].first().uppercaseChar()}${parts[1].first().uppercaseChar()}"
            parts.size == 1 -> parts[0].take(2).uppercase()
            else -> "OM"
        }
    }

    Box(
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(ringColor.copy(alpha = 0.18f))
            .border(2.5.dp, ringColor, CircleShape)
            .then(
                if (onClick != null) {
                    Modifier.clickable { onClick() }
                } else {
                    Modifier
                }
            )
            .testTag(testTag),
        contentAlignment = Alignment.Center
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = "Foto do perfil de $profileName",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(3.dp)
                    .clip(CircleShape)
            )
        } else {
            Text(
                text = initials,
                style = if (size >= 64.dp) {
                    MaterialTheme.typography.titleLarge
                } else {
                    MaterialTheme.typography.labelLarge
                },
                fontWeight = FontWeight.Bold,
                color = ringColor
            )
        }

        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .size(if (size >= 64.dp) 18.dp else 13.dp)
                .clip(CircleShape)
                .background(ringColor)
                .border(1.5.dp, MaterialTheme.colorScheme.surface, CircleShape)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FamilySettingsScreen(
    userProfile: UserProfile?,
    household: Household,
    customizationConfig: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    userEmail: String?,
    onUpdateProfileIdentity: (displayName: String, memberColorHex: Long) -> Unit,
    onJoinHousehold: (String, String) -> Unit,
    onToggleInviteOpen: (Boolean) -> Unit = {},
    onCreateNewFamily: (familyName: String, customInviteCode: String) -> Unit = { _, _ -> },
    onSaveFamilyMember: (com.example.data.FamilyMemberBadge) -> Unit = {},
    onRemoveFamilyMember: (memberUserId: String, memberName: String) -> Unit = { _, _ -> },
    onChangeThemeMode: (String) -> Unit,
    onSyncMemberThemeProfilesToCloud: () -> Unit = {},
    updateState: AppUpdateUiState? = null,
    updateManager: AppUpdateManager? = null,
    onBuildFullBackupJson: () -> String = { "{}" },
    onRestoreBackupFromUri: (android.net.Uri) -> Unit = {},
    syncedItemsTotalCount: Int = 0,
    onForceCloudSyncNow: () -> Unit = {},
    onUpdateAvatarBase64: (String) -> Unit = {},
    onSyncPregnancyConfigToCloud: (dppDate: String, comparisonMode: String) -> Unit = { _, _ -> },
    onSyncBabyIdentityToCloud: (babyName: String, babyGender: String) -> Unit = { _, _ -> },
    onSyncMemberHealthSettingsToCloud: (Map<String, Boolean>) -> Unit = {},
    onSyncGeminiApiKeyToCloud: (String) -> Unit = {},
    onReplayGuidedOnboarding: () -> Unit = {},
    onOpenGuide: (com.example.data.OmniGuideCategory) -> Unit = {},
    externalExpandSectionTrigger: Int = 0,
    externalExpandSectionIndex: Int = 0,
    onBackToHub: () -> Unit,
    onShowMessage: (String) -> Unit,
    onSignOut: () -> Unit
) {
    val context = LocalContext.current
    val coroutineScope = androidx.compose.runtime.rememberCoroutineScope()
    val cardRadius = LocalOrganicCardRadius.current
    val clipboardManager = LocalClipboardManager.current
    val triggerFeedback = rememberOmniFeedback()

    var nameInput by remember(customizationConfig.profileName, userProfile?.displayName, userEmail) {
        mutableStateOf(
            customizationConfig.profileName.takeIf { it.isNotBlank() && !it.equals("Você", ignoreCase = true) }
                ?: userProfile?.displayName?.takeIf { it.isNotBlank() && !it.equals("Você", ignoreCase = true) }
                ?: userEmail?.substringBefore("@")?.takeIf { it.isNotBlank() }
                ?: "Membro"
        )
    }
    val selectedColorHex = customizationConfig.profileColorHex
    val effectiveAvatarBase64 = customizationConfig.profileAvatarBase64.ifBlank {
        userProfile?.avatarBase64.orEmpty()
    }

    // Discrete top status bar state (combines Cloud Sync + App Update)
    var expandCloudAndUpdateBar by remember { mutableStateOf(false) }

    // 7 Sequential Expandable Sections (1..7)
    var expandSection1ColorStudio by remember { mutableStateOf(false) }
    var expandSection2ProfileIdentity by remember { mutableStateOf(false) }
    var expandSection3ModularProfile by remember { mutableStateOf(false) }
    var expandSection4HubBuilder by remember { mutableStateOf(false) }
    var expandSection5SoundsSettings by remember { mutableStateOf(false) }
    var expandSection6FamilySync by remember { mutableStateOf(false) }
    var expandSection7BackupAndAccount by remember { mutableStateOf(false) }

    LaunchedEffect(externalExpandSectionTrigger) {
        if (externalExpandSectionTrigger > 0) {
            when (externalExpandSectionIndex) {
                1 -> expandSection1ColorStudio = true
                3 -> expandSection3ModularProfile = true
                7 -> expandSection7BackupAndAccount = true
            }
        }
    }

    // Advanced Family Options collapsed by default to protect FAM_OMNI2448
    var expandAdvancedFamilyOptions by remember { mutableStateOf(false) }
    var showSignOutConfirmDialog by remember { mutableStateOf(false) }

    // 1-Tap Backup Export (.json) & Restore (.json)
    val createBackupDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { targetUri ->
        if (targetUri != null) {
            val jsonPayload = onBuildFullBackupJson()
            coroutineScope.launch {
                val res = com.example.data.OmniBackupAndMigrationManager.writeBackupToUri(
                    context = context,
                    targetUri = targetUri,
                    jsonContent = jsonPayload
                )
                if (res.isSuccess) {
                    triggerFeedback("Backup exportado com sucesso!")
                    onShowMessage("Arquivo de backup (.json) salvo com sucesso!")
                } else {
                    onShowMessage("Erro ao exportar backup: ${res.exceptionOrNull()?.localizedMessage ?: "falha"}")
                }
            }
        }
    }

    val openBackupDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { sourceUri ->
        if (sourceUri != null) {
            triggerFeedback("Restaurando e mesclando backup...")
            onRestoreBackupFromUri(sourceUri)
        }
    }

    var targetCodeInput by remember { mutableStateOf("") }
    var targetFamilyNameInput by remember(household.name) { mutableStateOf(household.name) }
    var copiedFeedback by remember { mutableStateOf(false) }

    // Create Family & Member Edit/Delete dialogs
    var showCreateFamilyDialog by remember { mutableStateOf(false) }
    var editingFamilyMember by remember { mutableStateOf<com.example.data.FamilyMemberBadge?>(null) }
    var showMemberEditorDialog by remember { mutableStateOf(false) }
    var deletingFamilyMember by remember { mutableStateOf<com.example.data.FamilyMemberBadge?>(null) }

    val activeTheme = customizationConfig.themeMode.takeIf { it.isNotBlank() } ?: "SYSTEM"
    val selectedMemberColor = remember(selectedColorHex) {
        Color(selectedColorHex.toInt())
    }
    val selectedColorName = remember(selectedColorHex) {
        CustomizationCatalog.memberAgendaColors.firstOrNull { it.second == selectedColorHex }?.first
            ?: "Cor Personalizada"
    }

    // Zero-permission Android Photo Picker for Profile Picture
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
                onShowMessage("Foto do perfil sincronizada com a família na nuvem!")
            } else {
                onShowMessage("Não foi possível carregar a foto selecionada.")
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("family_settings_list"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 0. Compact Top Header + Discrete Expandable Cloud & Version Bar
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
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.weight(1f)
                        ) {
                            IconButton(
                                onClick = onBackToHub,
                                modifier = Modifier
                                    .size(38.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f))
                                    .testTag("profile_back_to_hub_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                    contentDescription = "Voltar ao Hub"
                                )
                            }
                            Spacer(modifier = Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = nameInput,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${household.name} • Cor: $selectedColorName",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = selectedMemberColor,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }

                        ProfileAvatarBadge(
                            profileName = nameInput,
                            profileColorHex = selectedColorHex,
                            profilePhotoPath = customizationConfig.profilePhotoPath,
                            profilePhotoVersion = customizationConfig.profilePhotoVersion,
                            profileAvatarBase64 = effectiveAvatarBase64,
                            size = 48.dp,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            testTag = "profile_header_avatar"
                        )
                    }

                    // Discrete Expandable Bar combining Cloud Status + App Version
                    val installedVer = updateState?.localVersionName?.ifBlank { com.example.BuildConfig.VERSION_NAME }
                        ?: com.example.BuildConfig.VERSION_NAME
                    val hasUpdate = updateState?.isUpdateAvailable == true
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = if (hasUpdate) {
                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { expandCloudAndUpdateBar = !expandCloudAndUpdateBar }
                            .testTag("discrete_cloud_and_version_bar")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 9.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CloudDone,
                                        contentDescription = null,
                                        tint = IncomeEmerald,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "☁️ ${household.householdId} sincronizada • v$installedVer ✓",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                Icon(
                                    imageVector = if (expandCloudAndUpdateBar) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                    contentDescription = if (expandCloudAndUpdateBar) "Recolher status" else "Expandir status",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            AnimatedVisibility(visible = expandCloudAndUpdateBar) {
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Text(
                                        text = if (!userEmail.isNullOrBlank()) {
                                            "Conta Google: $userEmail • $syncedItemsTotalCount itens sincronizados no Cloud Firestore"
                                        } else {
                                            "Modo Local • Conecte sua conta Google para sincronizar na nuvem"
                                        },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                triggerFeedback("Sincronizando todos os dados com o Cloud Firestore...")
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
                                                text = "Sincronizar Agora",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }

                                        FilledTonalButton(
                                            onClick = {
                                                var openedSettings = false
                                                if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                                                    val alarmManager = context.getSystemService(android.content.Context.ALARM_SERVICE) as? android.app.AlarmManager
                                                    if (alarmManager != null && !alarmManager.canScheduleExactAlarms()) {
                                                        runCatching {
                                                            val intent = android.content.Intent(
                                                                android.provider.Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                                                                android.net.Uri.parse("package:${context.packageName}")
                                                            ).apply {
                                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                            context.startActivity(intent)
                                                            openedSettings = true
                                                        }
                                                    }
                                                }
                                                if (!openedSettings && android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                                    val pm = context.getSystemService(android.content.Context.POWER_SERVICE) as? android.os.PowerManager
                                                    if (pm != null && !pm.isIgnoringBatteryOptimizations(context.packageName)) {
                                                        runCatching {
                                                            val intent = android.content.Intent(
                                                                android.provider.Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                                                                android.net.Uri.parse("package:${context.packageName}")
                                                            ).apply {
                                                                addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
                                                            }
                                                            context.startActivity(intent)
                                                            openedSettings = true
                                                        }
                                                    }
                                                }
                                                com.example.alarm.AlarmScheduler.rescheduleAllActiveAlarms(context)
                                                if (openedSettings) {
                                                    onShowMessage("Autorize alarmes exatos / bateria sem restrições para notificações em 2º plano.")
                                                } else {
                                                    triggerFeedback("Notificações e alarmes exatos verificados e reagendados!")
                                                    onShowMessage("✅ Alarmes exatos e bateria sem restrição ativos!")
                                                }
                                            },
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
                                                text = "Notificações 2º Plano",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                softWrap = false
                                            )
                                        }
                                    }

                                    if (updateState != null && updateManager != null) {
                                        AppUpdateControlCenterCard(
                                            updateState = updateState,
                                            updateManager = updateManager,
                                            onShowMessage = onShowMessage
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // Discreet Permissions Notice Banner (only shows if notifications or exact alarms are disabled)
        item {
            OmniPermissionsNoticeCard(compact = false)
        }

        // Card de acesso direto à Central "Como Usar o Omni (Guia Rápido)"
        item {
            Card(
                shape = RoundedCornerShape(cardRadius),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(cardRadius))
                    .clickable { onOpenGuide(com.example.data.OmniGuideCategory.ALL) }
                    .testTag("profile_open_guide_card")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                        modifier = Modifier.size(40.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.HelpOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Como Usar o Omni (Guia Rápido)",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Busca rápida, exemplos de voz, finanças, vacinas, IA gratuita e atalhos diretos",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                        contentDescription = "Abrir guia",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }

        // Card "Compartilhar o Omni" com link oficial do GitHub Releases + Copiar link
        item {
            OmniShareAppCard(
                cardRadius = cardRadius,
                onShowMessage = onShowMessage
            )
        }

        // =========================================================================
        // 1. ESTÚDIO DE CORES, APARÊNCIA & TEMAS (3 PERFIS INDEPENDENTES: CLARO, ESCURO, AMOLED)
        // =========================================================================
        item {
            ExpandableProfileSectionCard(
                title = "1. Estúdio de Cores, Aparência & Temas",
                subtitle = "Perfis independentes para Claro, Escuro e AMOLED • Cores por módulo, fontes e cartões",
                icon = Icons.Default.Palette,
                accentColor = selectedMemberColor,
                expanded = expandSection1ColorStudio,
                onToggleExpand = { expandSection1ColorStudio = !expandSection1ColorStudio },
                testTag = "section_structured_appearance"
            ) {
                UnifiedMemberColorStudioSection(
                    config = customizationConfig,
                    customizationRepo = customizationRepo,
                    activeThemeMode = activeTheme,
                    onChangeThemeMode = { newMode ->
                        onChangeThemeMode(newMode)
                        onSyncMemberThemeProfilesToCloud()
                    },
                    onProfileMutated = {
                        onSyncMemberThemeProfilesToCloud()
                    },
                    onShowMessage = onShowMessage
                )
            }
        }

        // =========================================================================
        // 2. FOTO, NOME & COR NA AGENDA FAMILIAR
        // =========================================================================
        item {
            ExpandableProfileSectionCard(
                title = "2. Foto, Nome & Cor na Agenda Familiar",
                subtitle = "Sua foto de perfil, nome e cor das suas tarefas ($selectedColorName)",
                icon = Icons.Default.Person,
                accentColor = selectedMemberColor,
                expanded = expandSection2ProfileIdentity,
                onToggleExpand = { expandSection2ProfileIdentity = !expandSection2ProfileIdentity },
                testTag = "section_profile_identity"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        ProfileAvatarBadge(
                            profileName = nameInput,
                            profileColorHex = selectedColorHex,
                            profilePhotoPath = customizationConfig.profilePhotoPath,
                            profilePhotoVersion = customizationConfig.profilePhotoVersion,
                            profileAvatarBase64 = effectiveAvatarBase64,
                            size = 72.dp,
                            onClick = {
                                photoPickerLauncher.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            testTag = "profile_large_avatar_picker"
                        )

                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Button(
                                onClick = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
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
                                Text("Escolher Foto do Perfil")
                            }

                            if (customizationConfig.profilePhotoPath.isNotBlank() || effectiveAvatarBase64.isNotBlank()) {
                                OutlinedButton(
                                    onClick = {
                                        customizationRepo.clearProfilePhoto()
                                        onUpdateAvatarBase64("")
                                        onShowMessage("Foto removida. Usando iniciais do perfil.")
                                    },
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
                            onValueChange = { nameInput = it },
                            label = { Text("Seu Nome na Agenda Familiar") },
                            singleLine = true,
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_name_input")
                        )
                        FilledTonalButton(
                            onClick = {
                                val clean = nameInput.trim().takeIf {
                                    it.isNotBlank() && !it.equals("Você", ignoreCase = true)
                                } ?: userEmail?.substringBefore("@")?.takeIf { it.isNotBlank() } ?: "Membro"
                                nameInput = clean
                                customizationRepo.updateProfileIdentity(clean, selectedColorHex)
                                onUpdateProfileIdentity(clean, selectedColorHex)
                                triggerFeedback("Nome do perfil salvo com sucesso!")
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
                        text = "Sua Cor na Agenda Familiar:",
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
                                    triggerFeedback("Sua cor na Agenda mudou para $colorName!")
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

        // =========================================================================
        // 3. MEU PERFIL, MÓDULOS DE SAÚDE & IA (GEMINI)
        // =========================================================================
        item {
            ExpandableProfileSectionCard(
                title = "3. Meu Perfil, Módulos de Saúde & IA",
                subtitle = "Gestação, Glicemia, Pressão, Fadiga, Diário e Chave API Gemini",
                icon = Icons.Default.Person,
                accentColor = MaterialTheme.colorScheme.primary,
                expanded = expandSection3ModularProfile,
                onToggleExpand = { expandSection3ModularProfile = !expandSection3ModularProfile },
                testTag = "section_modular_profile_passo1"
            ) {
                ModularProfileEditorContent(
                    config = customizationConfig,
                    customizationRepo = customizationRepo,
                    onSyncPregnancyConfigToCloud = onSyncPregnancyConfigToCloud,
                    onSyncBabyIdentityToCloud = onSyncBabyIdentityToCloud,
                    onSyncMemberHealthSettingsToCloud = onSyncMemberHealthSettingsToCloud,
                    onSyncGeminiApiKeyToCloud = onSyncGeminiApiKeyToCloud,
                    onReplayGuidedOnboarding = onReplayGuidedOnboarding
                )
            }
        }

        // =========================================================================
        // 4. MONTAR MEU HUB
        // =========================================================================
        item {
            ExpandableProfileSectionCard(
                title = "4. Montar Meu Hub",
                subtitle = "Escolha quais cards recolhíveis aparecem no seu Hub e a ordem deles",
                icon = Icons.Default.Watch,
                accentColor = MaterialTheme.colorScheme.primary,
                expanded = expandSection4HubBuilder,
                onToggleExpand = { expandSection4HubBuilder = !expandSection4HubBuilder },
                testTag = "section_hub_builder"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Ative apenas os blocos que você quer ver no Hub da Família e use as setas para mudar a ordem:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    val orderedIds = customizationConfig.hubWidgetOrder
                    orderedIds.forEachIndexed { index, widgetId ->
                        val spec = CustomizationCatalog.hubWidgets.firstOrNull { it.id == widgetId }
                        if (spec != null) {
                            val isEnabled = widgetId in customizationConfig.enabledHubWidgets
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = if (isEnabled) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                                },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("hub_builder_row_$widgetId")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "${index + 1}. ${spec.title}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = spec.subtitle,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }

                                    IconButton(
                                        onClick = { customizationRepo.moveHubWidget(widgetId, -1) },
                                        enabled = index > 0,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("move_up_$widgetId")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowUpward,
                                            contentDescription = "Subir widget",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    IconButton(
                                        onClick = { customizationRepo.moveHubWidget(widgetId, 1) },
                                        enabled = index < orderedIds.lastIndex,
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("move_down_$widgetId")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.ArrowDownward,
                                            contentDescription = "Descer widget",
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }

                                    Switch(
                                        checked = isEnabled,
                                        onCheckedChange = { checked ->
                                            customizationRepo.toggleHubWidget(widgetId, checked)
                                        },
                                        modifier = Modifier.testTag("toggle_widget_$widgetId")
                                    )
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            customizationRepo.resetHubWidgetsToDefault()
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

        // =========================================================================
        // 5. SONS, NOTIFICAÇÕES & RESUMO MATINAL
        // =========================================================================
        item {
            ExpandableProfileSectionCard(
                title = "5. Sons, Notificações & Resumo Matinal",
                subtitle = "Resumo Matinal (${String.format(java.util.Locale.getDefault(), "%02d:%02d", customizationConfig.morningSummaryHour, customizationConfig.morningSummaryMinute)}) • Alarmes (${customizationConfig.taskAlarmSoundTitle})",
                icon = Icons.Default.Notifications,
                accentColor = MaterialTheme.colorScheme.primary,
                expanded = expandSection5SoundsSettings,
                onToggleExpand = { expandSection5SoundsSettings = !expandSection5SoundsSettings },
                testTag = "section_sounds_and_notifications"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("morning_summary_config_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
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
                                        text = "Notificação diária com compromissos do dia, contas vencendo hoje e itens pendentes da Lista de Compras.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = customizationConfig.morningSummaryEnabled,
                                    onCheckedChange = { enabled ->
                                        customizationRepo.updateMorningSummaryConfig(
                                            enabled = enabled,
                                            hour = customizationConfig.morningSummaryHour,
                                            minute = customizationConfig.morningSummaryMinute
                                        )
                                        triggerFeedback(
                                            if (enabled) "Resumo Matinal ativado!" else "Resumo Matinal desativado."
                                        )
                                    },
                                    modifier = Modifier.testTag("morning_summary_toggle")
                                )
                            }

                            if (customizationConfig.morningSummaryEnabled) {
                                Text(
                                    text = "Horário do Resumo Matinal:",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    listOf(
                                        7 to 0,
                                        7 to 30,
                                        8 to 0,
                                        8 to 30,
                                        9 to 0
                                    ).forEach { (h, m) ->
                                        val timeLabel = String.format(java.util.Locale.getDefault(), "%02d:%02d", h, m)
                                        val isSelected = customizationConfig.morningSummaryHour == h &&
                                            customizationConfig.morningSummaryMinute == m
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

                    OmniGlobalSoundSettingsSection(
                        config = customizationConfig,
                        customizationRepo = customizationRepo,
                        onShowMessage = onShowMessage
                    )
                }
            }
        }

        // =========================================================================
        // 6. GESTÃO DE FAMÍLIA & MEMBROS (COM OPÇÕES AVANÇADAS RECOLHIDAS)
        // =========================================================================
        item {
            val effectiveMembers = remember(household.members, nameInput, selectedColorHex, userProfile, effectiveAvatarBase64) {
                val realMembers = household.membersWithAssignedColors()
                if (realMembers.isNotEmpty()) {
                    realMembers
                } else {
                    listOf(
                        com.example.data.FamilyMemberBadge(
                            userId = userProfile?.uid?.ifBlank { "local_user" } ?: "local_user",
                            displayName = nameInput.ifBlank { "Membro" },
                            colorHex = selectedColorHex,
                            avatarEmoji = userProfile?.avatarEmoji ?: "🧑",
                            role = "Admin",
                            email = userEmail.orEmpty(),
                            avatarBase64 = effectiveAvatarBase64
                        )
                    )
                }
            }

            ExpandableProfileSectionCard(
                title = "6. Gestão de Família & Membros (${household.name})",
                subtitle = "${effectiveMembers.size} integrante(s) • Código: ${household.householdId}",
                icon = Icons.Default.FamilyRestroom,
                accentColor = MaterialTheme.colorScheme.tertiary,
                expanded = expandSection6FamilySync,
                onToggleExpand = { expandSection6FamilySync = !expandSection6FamilySync },
                testTag = "section_family_sync"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "FAMÍLIA OFICIAL: ${household.name.uppercase()}",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Text(
                                        text = "Código: ${household.householdId}",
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

                            // Trava de Convite (inviteOpen)
                            Surface(
                                shape = RoundedCornerShape(16.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Aceitar novos membros (Convite aberto)",
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = if (household.inviteOpen) {
                                                "Aberto: familiares com o código ${household.householdId} podem entrar"
                                            } else {
                                                "Fechado: ninguém de fora pode entrar usando o código"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (household.inviteOpen) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurfaceVariant
                                            }
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Switch(
                                        checked = household.inviteOpen,
                                        onCheckedChange = { checked ->
                                            onToggleInviteOpen(checked)
                                        },
                                        modifier = Modifier.testTag("toggle_household_invite_open_switch")
                                    )
                                }
                            }

                            FilledTonalButton(
                                onClick = {
                                    editingFamilyMember = null
                                    showMemberEditorDialog = true
                                },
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
                                Text("+ Adicionar Integrante na Família", fontWeight = FontWeight.Bold)
                            }
                        }
                    }

                    // QUEM FAZ PARTE DA FAMÍLIA (Members list)
                    Surface(
                        shape = RoundedCornerShape(22.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("family_members_list_card")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(
                                text = "👨‍👩‍👧‍👦 Quem faz parte da família (${effectiveMembers.size})",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold
                            )

                            effectiveMembers.forEach { member ->
                                val memberColor = if (member.colorHex != 0L) {
                                    Color(member.colorHex.toInt())
                                } else {
                                    MaterialTheme.colorScheme.primary
                                }
                                Surface(
                                    shape = RoundedCornerShape(16.dp),
                                    color = memberColor.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .border(1.dp, memberColor.copy(alpha = 0.4f), RoundedCornerShape(16.dp))
                                        .testTag("family_member_row_${member.userId}")
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 12.dp, vertical = 10.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            val memberBitmap = remember(member.avatarBase64) {
                                                if (member.avatarBase64.isNotBlank()) {
                                                    runCatching {
                                                        val bytes = android.util.Base64.decode(member.avatarBase64, android.util.Base64.DEFAULT)
                                                        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
                                                    }.getOrNull()
                                                } else null
                                            }
                                            Box(
                                                modifier = Modifier
                                                    .size(38.dp)
                                                    .clip(CircleShape)
                                                    .background(memberColor.copy(alpha = 0.2f))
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
                                                    text = "${member.role.ifBlank { "Membro" }} • Cor na Agenda Familiar",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = memberColor,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                            }
                                        }

                                        Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                            OutlinedButton(
                                                onClick = {
                                                    editingFamilyMember = member
                                                    showMemberEditorDialog = true
                                                },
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
                                                    onClick = { deletingFamilyMember = member },
                                                    modifier = Modifier
                                                        .size(32.dp)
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
                                }
                            }
                        }
                    }

                    // Collapsible "Opções avançadas de família ▼" to protect FAM_OMNI2448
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
                                        text = "Atenção: trocar ou criar uma nova família desvinculará sua sessão atual da família ${household.householdId}.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = ExpenseCoral
                                    )

                                    OutlinedButton(
                                        onClick = { showCreateFamilyDialog = true },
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

                                    Text(
                                        text = "Entrar em Outra Família por Código de Convite:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold
                                    )

                                    OutlinedTextField(
                                        value = targetCodeInput,
                                        onValueChange = { targetCodeInput = it.uppercase() },
                                        label = { Text("Código Familiar (Ex: FAM_SILVA01)") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("join_household_code_input")
                                    )

                                    OutlinedTextField(
                                        value = targetFamilyNameInput,
                                        onValueChange = { targetFamilyNameInput = it },
                                        label = { Text("Nome da Família") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(18.dp),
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
                                        Icon(
                                            imageVector = Icons.Default.FamilyRestroom,
                                            contentDescription = null,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Text("Conectar ao Espaço Familiar")
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        // =========================================================================
        // 7. BACKUP (.JSON) & CONTA GOOGLE (COM CONFIRMAÇÃO EM 2 ETAPAS AO SAIR)
        // =========================================================================
        item {
            ExpandableProfileSectionCard(
                title = "7. Backup (.json) & Conta",
                subtitle = "Exportar/Importar cópia completa (.json) e gerenciar sessão Google",
                icon = Icons.Default.CloudDone,
                accentColor = Color(0xFF0E7C5B),
                expanded = expandSection7BackupAndAccount,
                onToggleExpand = { expandSection7BackupAndAccount = !expandSection7BackupAndAccount },
                testTag = "profile_section_backup_and_mural"
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(
                        text = "Exporte ou restaure um arquivo completo de backup (.json) com todas as tarefas, finanças, contas fixas, saúde, diário e mural:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledTonalButton(
                            onClick = {
                                val todayStr = java.time.LocalDate.now().toString()
                                createBackupDocumentLauncher.launch("omni_backup_$todayStr.json")
                            },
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
                            onClick = {
                                openBackupDocumentLauncher.launch(arrayOf("application/json", "text/plain", "*/*"))
                            },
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

                    if (!userEmail.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = { showSignOutConfirmDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(
                                contentColor = MaterialTheme.colorScheme.error
                            ),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.5f)),
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("sign_out_btn")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.Logout,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Sair da Conta Google ($userEmail)", maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    } else {
                        Button(
                            onClick = onSignOut,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("optional_login_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.CloudDone,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Entrar com Conta Google")
                        }
                    }
                }
            }
        }

        // Discreet footer action to replay Guided Welcome Onboarding anytime without cluttering the top
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                contentAlignment = Alignment.Center
            ) {
                TextButton(
                    onClick = onReplayGuidedOnboarding,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("replay_guided_onboarding_btn")
                ) {
                    Text(
                        text = "✨ Rever Boas-Vindas (Onboarding)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }
    }

    // 2-Step Confirmation Dialog for Sign Out
    if (showSignOutConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showSignOutConfirmDialog = false },
            title = {
                Text("Sair da Conta Google?", fontWeight = FontWeight.ExtraBold)
            },
            text = {
                Text(
                    text = "Seus dados da família ${household.householdId} permanecem salvos com segurança no Cloud Firestore e serão restaurados automaticamente quando você entrar novamente.",
                    style = MaterialTheme.typography.bodySmall
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showSignOutConfirmDialog = false
                        onSignOut()
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Confirmar e Sair", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(onClick = { showSignOutConfirmDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Create New Family Dialog
    if (showCreateFamilyDialog) {
        var newFamilyName by remember { mutableStateOf("Família ${nameInput.take(15)}") }
        var customInviteCode by remember {
            val suffix = (1000..9999).random()
            mutableStateOf("FAM_OMNI$suffix")
        }
        AlertDialog(
            onDismissRequest = { showCreateFamilyDialog = false },
            title = { Text("Criar Nova Família", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Defina o nome da sua família e o código de convite para compartilhar com os integrantes:",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = newFamilyName,
                        onValueChange = { newFamilyName = it },
                        label = { Text("Nome da Família") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_family_name_input")
                    )
                    OutlinedTextField(
                        value = customInviteCode,
                        onValueChange = { customInviteCode = it.uppercase().filter { ch -> ch.isLetterOrDigit() || ch == '_' } },
                        label = { Text("Código de Convite (Identificador)") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("create_family_code_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanName = newFamilyName.trim().ifBlank { "Família Omni" }
                        val cleanCode = customInviteCode.trim().ifBlank { "FAM_OMNI01" }
                        onCreateNewFamily(cleanName, cleanCode)
                        triggerFeedback("Família '$cleanName' criada com sucesso!")
                        showCreateFamilyDialog = false
                    },
                    modifier = Modifier.testTag("confirm_create_family_btn")
                ) {
                    Text("Criar Família")
                }
            },
            dismissButton = {
                TextButton(onClick = { showCreateFamilyDialog = false }) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Add / Edit Family Member Dialog
    if (showMemberEditorDialog) {
        val initial = editingFamilyMember
        var memberName by remember(initial) { mutableStateOf(initial?.displayName ?: "") }
        var memberRole by remember(initial) { mutableStateOf(initial?.role ?: "Membro") }
        var memberEmoji by remember(initial) { mutableStateOf(initial?.avatarEmoji ?: "🧑") }
        var memberColorHex by remember(initial) {
            mutableStateOf(
                initial?.colorHex ?: CustomizationCatalog.memberAgendaColors.first().second
            )
        }

        AlertDialog(
            onDismissRequest = {
                showMemberEditorDialog = false
                editingFamilyMember = null
            },
            title = {
                Text(
                    text = if (initial == null) "Adicionar Membro da Família" else "Editar Membro da Família",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = memberName,
                        onValueChange = { memberName = it },
                        label = { Text("Nome do Integrante") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("family_member_name_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("Membro", "Admin", "Cônjuge", "Filho(a)").forEach { roleOpt ->
                            FilterChip(
                                selected = memberRole == roleOpt,
                                onClick = { memberRole = roleOpt },
                                label = { Text(roleOpt, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                    Text(
                        text = "Avatar / Emoji:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf("🧑", "👩", "👨", "🧒", "👧", "👦", "👵", "👴", "🤰").forEach { emoji ->
                            FilterChip(
                                selected = memberEmoji == emoji,
                                onClick = { memberEmoji = emoji },
                                label = { Text(emoji) }
                            )
                        }
                    }
                    Text(
                        text = "Cor do Integrante na Agenda:",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CustomizationCatalog.memberAgendaColors.take(8).forEach { (colorName, hex) ->
                            val c = Color(hex.toInt())
                            FilterChip(
                                selected = memberColorHex == hex,
                                onClick = { memberColorHex = hex },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(12.dp)
                                            .clip(CircleShape)
                                            .background(c)
                                    )
                                },
                                label = { Text(colorName, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        val cleanName = memberName.trim()
                        if (cleanName.isNotBlank()) {
                            val badge = com.example.data.FamilyMemberBadge(
                                userId = initial?.userId ?: "mem_${java.util.UUID.randomUUID().toString().take(8)}",
                                displayName = cleanName,
                                colorHex = memberColorHex,
                                avatarEmoji = memberEmoji,
                                role = memberRole
                            )
                            onSaveFamilyMember(badge)
                            triggerFeedback(
                                if (initial == null) "$cleanName adicionado(a) à família!" else "$cleanName atualizado(a)!"
                            )
                            showMemberEditorDialog = false
                            editingFamilyMember = null
                        }
                    },
                    modifier = Modifier.testTag("save_family_member_btn")
                ) {
                    Text("Salvar")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        showMemberEditorDialog = false
                        editingFamilyMember = null
                    }
                ) {
                    Text("Cancelar")
                }
            }
        )
    }

    // Delete Family Member Confirmation Dialog
    val memberToDelete = deletingFamilyMember
    if (memberToDelete != null) {
        OmniConfirmDeleteDialog(
            title = "Remover Membro da Família",
            message = "Deseja remover '${memberToDelete.displayName}' da lista de integrantes da família?",
            onConfirm = {
                onRemoveFamilyMember(memberToDelete.userId, memberToDelete.displayName)
                triggerFeedback("${memberToDelete.displayName} removido(a) da família")
                deletingFamilyMember = null
            },
            onDismiss = { deletingFamilyMember = null }
        )
    }
}

/**
 * UNIFIED COLOR STUDIO (Section 1 of Profile):
 * - 3 Independent Mode Profiles per Member: Claro (LIGHT), Escuro (DARK), AMOLED
 * - Quick Presets per mode (Preto Puro AMOLED, Vermelho & Preto, Verde Casa, Clássico, etc.)
 * - 4 Layers per mode:
 *   1) Fundo da Tela (backgroundHex)
 *   2) Cartões e Superfícies (cardHex)
 *   3) Cor das Letras e Textos (textHex)
 *   4) Cor de Destaque por Módulo (Hub, Agenda, Saúde, Diário, Finanças)
 * - Estilo Visual, Formato dos Cartões (with maxLines = 1, softWrap = false so "Super Curvo (36dp)" never wraps),
 *   Fonte do Aplicativo, Layout da Agenda, Live Preview with contrast check, and "Restaurar padrão deste modo".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UnifiedMemberColorStudioSection(
    config: AppCustomizationConfig,
    customizationRepo: CustomizationRepository,
    activeThemeMode: String,
    onChangeThemeMode: (String) -> Unit,
    onProfileMutated: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val triggerFeedback = rememberOmniFeedback()

    val resolvedCurrentMode = remember(activeThemeMode, systemDark) {
        when (activeThemeMode.uppercase()) {
            "LIGHT" -> "LIGHT"
            "DARK" -> "DARK"
            "AMOLED" -> "AMOLED"
            else -> if (systemDark) "DARK" else "LIGHT"
        }
    }

    var editingMode by remember(resolvedCurrentMode) {
        mutableStateOf(resolvedCurrentMode)
    }
    var selectedModuleIndex by remember { mutableIntStateOf(0) } // 0=Hub, 1=Agenda, 2=Saúde, 3=Diário, 4=Finanças

    val modeProfile = remember(
        editingMode,
        config.lightThemeProfile,
        config.darkThemeProfile,
        config.amoledThemeProfile
    ) {
        when (editingMode) {
            "LIGHT" -> config.lightThemeProfile
            "DARK" -> config.darkThemeProfile
            else -> config.amoledThemeProfile
        }
    }

    val editingModeLabel = when (editingMode) {
        "LIGHT" -> "Modo Claro"
        "DARK" -> "Modo Escuro"
        else -> "Modo AMOLED"
    }

    val previewBg = Color(modeProfile.backgroundHex.toInt())
    val previewCard = Color(modeProfile.cardHex.toInt())
    val previewText = Color(modeProfile.textHex.toInt())
    val previewAccent = Color(
        when (selectedModuleIndex) {
            1 -> modeProfile.agendaColorHex
            2 -> modeProfile.healthColorHex
            3 -> modeProfile.diaryColorHex
            4 -> modeProfile.financeColorHex
            else -> modeProfile.hubColorHex
        }.toInt()
    )

    val contrastRatioCardText = remember(previewCard, previewText) {
        val l1 = max(previewCard.luminance(), previewText.luminance()) + 0.05f
        val l2 = min(previewCard.luminance(), previewText.luminance()) + 0.05f
        l1 / l2
    }
    val isLowContrast = contrastRatioCardText < 2.8f

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. MODO ATIVO DO APLICATIVO (Automático / Claro / Escuro / AMOLED)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DarkMode,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "Modo Ativo no Seu Celular:",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "SYSTEM" to "Automático",
                        "LIGHT" to "☀️ Claro",
                        "DARK" to "🌙 Escuro",
                        "AMOLED" to "🖤 AMOLED"
                    ).forEach { (mode, label) ->
                        FilterChip(
                            selected = activeThemeMode == mode,
                            onClick = {
                                onChangeThemeMode(mode)
                                if (mode != "SYSTEM") {
                                    editingMode = mode
                                }
                                triggerFeedback("Modo $label ativado!")
                            },
                            label = {
                                Text(label, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("theme_chip_$mode")
                        )
                    }
                }
            }
        }

        // 2. SELETOR DE PERFIL PARA EDITAR (Claro / Escuro / AMOLED são 100% independentes!)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "Escolha qual perfil de tema deseja personalizar (cada modo salva suas próprias cores):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "LIGHT" to "☀️ Perfil Claro",
                    "DARK" to "🌙 Perfil Escuro",
                    "AMOLED" to "🖤 Perfil AMOLED"
                ).forEach { (modeKey, modeTitle) ->
                    val selected = editingMode == modeKey
                    FilterChip(
                        selected = selected,
                        onClick = {
                            editingMode = modeKey
                            if (activeThemeMode != "SYSTEM" && activeThemeMode != modeKey) {
                                onChangeThemeMode(modeKey)
                            }
                        },
                        label = {
                            Text(
                                text = modeTitle,
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = if (selected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("studio_edit_mode_tab_$modeKey")
                    )
                }
            }
        }

        // 3. PRÉVIA AO VIVO DO MODO SELECIONADO + AVISO DE CONTRASTE
        Surface(
            shape = RoundedCornerShape(modeProfile.cardCornerRadiusDp.dp),
            color = previewBg,
            border = BorderStroke(1.5.dp, previewAccent.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_live_preview_card")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Prévia ao Vivo • $editingModeLabel",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = previewText
                    )
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (isLowContrast) ExpenseCoral.copy(alpha = 0.22f) else IncomeEmerald.copy(alpha = 0.20f)
                    ) {
                        Text(
                            text = if (isLowContrast) "⚠️ Contraste baixo" else "Contraste ideal ✓",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (isLowContrast) ExpenseCoral else IncomeEmerald,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(modeProfile.cardCornerRadiusDp.dp),
                    color = previewCard,
                    border = BorderStroke(1.dp, previewText.copy(alpha = 0.14f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Cartão de Exemplo no $editingModeLabel",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = previewText
                        )
                        Text(
                            text = "As cores de fundo, cartões, textos e módulos deste modo não alteram os outros modos.",
                            style = MaterialTheme.typography.bodySmall,
                            color = previewText.copy(alpha = 0.80f)
                        )
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            listOf(
                                "Hub" to modeProfile.hubColorHex,
                                "Agenda" to modeProfile.agendaColorHex,
                                "Saúde" to modeProfile.healthColorHex,
                                "Diário" to modeProfile.diaryColorHex,
                                "Finanças" to modeProfile.financeColorHex
                            ).forEach { (modLabel, modHex) ->
                                val mc = Color(modHex.toInt())
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = mc.copy(alpha = 0.22f),
                                    border = BorderStroke(1.dp, mc)
                                ) {
                                    Text(
                                        text = modLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = previewText,
                                        maxLines = 1,
                                        softWrap = false,
                                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 3.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // 4. PRESETS RÁPIDOS DO MODO SELECIONADO
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = "✨ Presets Rápidos para $editingModeLabel:",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                CustomizationCatalog.presetsForMode(editingMode).forEach { preset ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(preset.profile.cardHex.toInt()),
                        border = BorderStroke(1.5.dp, Color(preset.profile.primaryHex.toInt())),
                        modifier = Modifier
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                customizationRepo.applyModePreset(editingMode, preset.profile)
                                onProfileMutated()
                                triggerFeedback("Preset '${preset.name}' aplicado no $editingModeLabel!")
                            }
                            .testTag("studio_preset_${preset.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = preset.name,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(preset.profile.textHex.toInt()),
                                maxLines = 1,
                                softWrap = false
                            )
                            Text(
                                text = preset.subtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color(preset.profile.textHex.toInt()).copy(alpha = 0.78f),
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        // 5. CAMADA 1: FUNDO DA TELA (backgroundHex)
        ColorSwatchLayerRow(
            title = "1. Cor de Fundo da Tela ($editingModeLabel)",
            swatches = CustomizationCatalog.backgroundSwatchesForMode(editingMode),
            selectedHex = modeProfile.backgroundHex,
            onSelectHex = { hex, name ->
                customizationRepo.updateModeBackgroundHex(editingMode, hex)
                onProfileMutated()
                triggerFeedback("Fundo '$name' aplicado no $editingModeLabel!")
            }
        )

        // 6. CAMADA 2: CARTÕES E SUPERFÍCIES (cardHex)
        ColorSwatchLayerRow(
            title = "2. Cor dos Cartões e Superfícies ($editingModeLabel)",
            swatches = CustomizationCatalog.cardSwatchesForMode(editingMode),
            selectedHex = modeProfile.cardHex,
            onSelectHex = { hex, name ->
                customizationRepo.updateModeCardHex(editingMode, hex)
                onProfileMutated()
                triggerFeedback("Cartão '$name' aplicado no $editingModeLabel!")
            }
        )

        // 7. CAMADA 3: COR DAS LETRAS E TEXTOS (textHex)
        ColorSwatchLayerRow(
            title = "3. Cor das Letras e Textos ($editingModeLabel)",
            swatches = CustomizationCatalog.textSwatchesForMode(editingMode),
            selectedHex = modeProfile.textHex,
            onSelectHex = { hex, name ->
                customizationRepo.updateModeTextHex(editingMode, hex)
                onProfileMutated()
                triggerFeedback("Cor de texto '$name' aplicada no $editingModeLabel!")
            }
        )

        // 8. CAMADA 4: COR DE DESTAQUE POR MÓDULO (Hub, Agenda, Saúde, Diário, Finanças)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "4. Cor de Destaque por Módulo ($editingModeLabel)",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf(
                        0 to "🏠 Hub",
                        1 to "📅 Agenda",
                        2 to "🩺 Saúde",
                        3 to "📔 Diário & Mural",
                        4 to "💳 Finanças"
                    ).forEach { (idx, label) ->
                        val modHex = when (idx) {
                            1 -> modeProfile.agendaColorHex
                            2 -> modeProfile.healthColorHex
                            3 -> modeProfile.diaryColorHex
                            4 -> modeProfile.financeColorHex
                            else -> modeProfile.hubColorHex
                        }
                        val mc = Color(modHex.toInt())
                        FilterChip(
                            selected = selectedModuleIndex == idx,
                            onClick = { selectedModuleIndex = idx },
                            leadingIcon = {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(mc)
                                )
                            },
                            label = {
                                Text(label, maxLines = 1, softWrap = false, fontWeight = FontWeight.Bold)
                            },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                val currentModuleHex = when (selectedModuleIndex) {
                    1 -> modeProfile.agendaColorHex
                    2 -> modeProfile.healthColorHex
                    3 -> modeProfile.diaryColorHex
                    4 -> modeProfile.financeColorHex
                    else -> modeProfile.hubColorHex
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CustomizationCatalog.structuredAppColors.forEach { (colorName, hex) ->
                        val c = Color(hex.toInt())
                        val isSelected = currentModuleHex == hex
                        FilterChip(
                            selected = isSelected,
                            onClick = {
                                customizationRepo.updateModeModuleColor(
                                    mode = editingMode,
                                    hubColorHex = if (selectedModuleIndex == 0) hex else null,
                                    agendaColorHex = if (selectedModuleIndex == 1) hex else null,
                                    healthColorHex = if (selectedModuleIndex == 2) hex else null,
                                    diaryColorHex = if (selectedModuleIndex == 3) hex else null,
                                    financeColorHex = if (selectedModuleIndex == 4) hex else null,
                                    primaryColorHex = if (selectedModuleIndex == 0) hex else null
                                )
                                onProfileMutated()
                                triggerFeedback("Cor '$colorName' aplicada!")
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

                FilledTonalButton(
                    onClick = {
                        customizationRepo.updateModeAllModuleColors(editingMode, currentModuleHex)
                        onProfileMutated()
                        triggerFeedback("Cor aplicada em todos os 5 módulos do $editingModeLabel!")
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Aplicar esta cor em todos os módulos deste modo",
                        maxLines = 1,
                        softWrap = false,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // 9. ESTILO VISUAL ORGÂNICO & FORMATO DOS CARTÕES (Sem quebrar "Super Curvo (36dp)" em 3 linhas!)
        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = "Estilo Visual & Formato dos Cartões ($editingModeLabel):",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        OrganicVisualStyle.ORGANICO_PILL to "Pílula & Fluido",
                        OrganicVisualStyle.TRANSLUCIDO_GLASS to "Translúcido",
                        OrganicVisualStyle.MINIMALISTA_ACOLHEDOR to "Suave Minimal"
                    ).forEach { (styleId, styleLabel) ->
                        FilterChip(
                            selected = modeProfile.organicVisualStyle == styleId,
                            onClick = {
                                customizationRepo.updateModeVisualStyleAndRadius(
                                    mode = editingMode,
                                    visualStyle = styleId
                                )
                                onProfileMutated()
                            },
                            label = {
                                Text(
                                    text = styleLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                Text(
                    text = "Arredondamento das Bordas:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        16 to "Suave (16dp)",
                        24 to "Equilibrado (24dp)",
                        30 to "Orgânico (30dp)",
                        36 to "Super Curvo (36dp)"
                    ).forEach { (radiusDp, radiusLabel) ->
                        FilterChip(
                            selected = modeProfile.cardCornerRadiusDp == radiusDp,
                            onClick = {
                                customizationRepo.updateModeVisualStyleAndRadius(
                                    mode = editingMode,
                                    cornerRadiusDp = radiusDp
                                )
                                onProfileMutated()
                            },
                            label = {
                                Text(
                                    text = radiusLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("studio_corner_radius_${radiusDp}dp")
                        )
                    }
                }

                Text(
                    text = "Fonte do Aplicativo ($editingModeLabel):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CustomizationCatalog.fonts.forEach { fontSpec ->
                        FilterChip(
                            selected = modeProfile.fontFamilyId == fontSpec.id,
                            onClick = {
                                customizationRepo.updateModeFontFamily(editingMode, fontSpec.id)
                                onProfileMutated()
                                triggerFeedback("Fonte '${fontSpec.name}' aplicada!")
                            },
                            label = {
                                Text(
                                    text = fontSpec.name,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                Text(
                    text = "Layout Padrão da Agenda:",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        AgendaLayoutMode.LISTA to "📋 Lista",
                        AgendaLayoutMode.BLOCOS to "⏱️ Blocos de Tempo",
                        AgendaLayoutMode.GRADE to "🗓️ Grade"
                    ).forEach { (layoutId, layoutLabel) ->
                        FilterChip(
                            selected = config.agendaLayoutMode == layoutId,
                            onClick = {
                                customizationRepo.updateAgendaLayoutMode(layoutId)
                                triggerFeedback("Layout da Agenda alterado para $layoutLabel!")
                            },
                            label = {
                                Text(
                                    text = layoutLabel,
                                    maxLines = 1,
                                    softWrap = false,
                                    fontWeight = FontWeight.Bold
                                )
                            },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }
            }
        }

        // 10. BOTÃO "RESTAURAR PADRÃO DESTE MODO"
        OutlinedButton(
            onClick = {
                customizationRepo.resetModeProfileToDefault(editingMode)
                onProfileMutated()
                triggerFeedback("Padrão do $editingModeLabel restaurado!")
                onShowMessage("Cores e estilo do $editingModeLabel restaurados para o padrão original.")
            },
            shape = RoundedCornerShape(50),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("studio_reset_current_mode_btn")
        ) {
            Icon(
                imageVector = Icons.Default.RestartAlt,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = "Restaurar padrão deste modo ($editingModeLabel)",
                maxLines = 1,
                softWrap = false,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun ColorSwatchLayerRow(
    title: String,
    swatches: List<Pair<String, Long>>,
    selectedHex: Long,
    onSelectHex: (hex: Long, name: String) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.38f),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                swatches.forEach { (name, hex) ->
                    val swatchColor = Color(hex.toInt())
                    val isSelected = selectedHex == hex
                    FilterChip(
                        selected = isSelected,
                        onClick = { onSelectHex(hex, name) },
                        leadingIcon = {
                            Box(
                                modifier = Modifier
                                    .size(14.dp)
                                    .clip(CircleShape)
                                    .background(swatchColor)
                                    .border(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.5f), CircleShape)
                            )
                        },
                        label = {
                            Text(
                                text = name,
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1,
                                softWrap = false,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.Medium
                            )
                        },
                        shape = RoundedCornerShape(50)
                    )
                }
            }
        }
    }
}

@Composable
private fun ExpandableProfileSectionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    accentColor: Color,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    testTag: String,
    content: @Composable () -> Unit
) {
    val cardRadius = LocalOrganicCardRadius.current
    val organicStyle = com.example.ui.theme.LocalOrganicVisualStyle.current
    val organicShape = RoundedCornerShape(cardRadius)
    val borderColor = when (organicStyle) {
        OrganicVisualStyle.TRANSLUCIDO_GLASS -> MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)
        OrganicVisualStyle.MINIMALISTA_ACOLHEDOR -> MaterialTheme.colorScheme.outlineVariant
        else -> accentColor.copy(alpha = if (expanded) 0.32f else 0.14f)
    }
    val elevationDp = com.example.ui.theme.omniOrganicCardElevationDp(if (expanded) 4.dp else 1.dp)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = borderColor,
                shape = organicShape
            )
            .testTag(testTag),
        shape = organicShape,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = elevationDp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    androidx.compose.ui.graphics.Brush.horizontalGradient(
                        colors = listOf(
                            accentColor.copy(alpha = if (expanded) 0.12f else 0.06f),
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
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(accentColor.copy(alpha = 0.18f)),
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
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Surface(
                    shape = CircleShape,
                    color = accentColor.copy(alpha = 0.12f),
                    modifier = Modifier.size(30.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                            contentDescription = if (expanded) "Recolher" else "Expandir",
                            tint = accentColor,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = expanded,
                enter = androidx.compose.animation.expandVertically(
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioLowBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMediumLow
                    ),
                    expandFrom = Alignment.Top
                ) + androidx.compose.animation.fadeIn(
                    animationSpec = androidx.compose.animation.core.tween(250)
                ),
                exit = androidx.compose.animation.shrinkVertically(
                    animationSpec = androidx.compose.animation.core.spring(
                        dampingRatio = androidx.compose.animation.core.Spring.DampingRatioNoBouncy,
                        stiffness = androidx.compose.animation.core.Spring.StiffnessMedium
                    ),
                    shrinkTowards = Alignment.Top
                ) + androidx.compose.animation.fadeOut(
                    animationSpec = androidx.compose.animation.core.tween(190)
                )
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 18.dp, end = 18.dp, bottom = 18.dp)
                ) {
                    content()
                }
            }
        }
    }
}
