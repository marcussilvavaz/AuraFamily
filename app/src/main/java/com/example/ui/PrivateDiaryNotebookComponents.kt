package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.Tag
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import com.example.data.DiaryTitleCodec
import com.example.data.MoodOption
import com.example.data.PrivateDiaryCatalog
import com.example.data.PrivateDiaryEntry
import com.example.ui.theme.JetBrainsMonoFontFamily
import java.time.LocalDate
import java.time.LocalTime
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.util.Locale

private val ptBrLocale: Locale = Locale.forLanguageTag("pt-BR")

internal fun formatMonthYearPt(yearMonth: YearMonth): String {
    val fmt = DateTimeFormatter.ofPattern("MMMM yyyy", ptBrLocale)
    return yearMonth.atDay(1).format(fmt).replaceFirstChar { it.titlecase(ptBrLocale) }
}

internal fun formatDayHeaderEditorialPt(epochDay: Long): String {
    val date = LocalDate.ofEpochDay(epochDay)
    val dayStr = String.format(Locale.US, "%02d", date.dayOfMonth)
    val monthAbbr = date.format(DateTimeFormatter.ofPattern("MMM", ptBrLocale))
        .replace(".", "")
        .uppercase(ptBrLocale)
    val weekday = date.format(DateTimeFormatter.ofPattern("EEEE", ptBrLocale))
        .substringBefore("-")
        .replaceFirstChar { it.titlecase(ptBrLocale) }
    val today = LocalDate.now().toEpochDay()
    val suffix = when (epochDay) {
        today -> " • Hoje"
        today - 1L -> " • Ontem"
        else -> ""
    }
    return "$dayStr $monthAbbr • $weekday$suffix"
}

/**
 * 1. TOPO SILENCIOSO DO DIÁRIO PRIVADO
 * Barra fina com:
 * - Seletor de Mês/Ano (abre calendário mensal com pontinhos nos dias com registro)
 * - Busca (🔍)
 * - Cartas (✉️ com badge discreto)
 * - Cadeado (🔒 para trancar imediatamente + acesso discreto à config de PIN/biometria)
 */
@Composable
internal fun DiarySilentTopBar(
    selectedYearMonth: YearMonth,
    selectedFilterDayEpoch: Long?,
    isSearchOpen: Boolean,
    lettersTotalCount: Int,
    biometricLockEnabled: Boolean,
    hasSecurityConfig: Boolean,
    accentColor: Color,
    onOpenCalendar: () -> Unit,
    onClearDayFilter: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenLettersHub: () -> Unit,
    onLockOrConfigure: () -> Unit,
    onOpenSecuritySettings: () -> Unit,
    onBackFromDiary: (() -> Unit)? = null
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            modifier = Modifier.weight(1f)
        ) {
            if (onBackFromDiary != null) {
                IconButton(
                    onClick = onBackFromDiary,
                    modifier = Modifier
                        .size(34.dp)
                        .testTag("diary_top_back_btn")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Voltar do Diário",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(19.dp)
                    )
                }
            }
            Surface(
                shape = RoundedCornerShape(50),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .clickable { onOpenCalendar() }
                    .testTag("diary_month_calendar_btn")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = formatMonthYearPt(selectedYearMonth),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Icon(
                        imageVector = Icons.Default.KeyboardArrowDown,
                        contentDescription = "Abrir calendário mensal",
                        modifier = Modifier.size(18.dp),
                        tint = accentColor
                    )
                }
            }

            if (selectedFilterDayEpoch != null) {
                val d = LocalDate.ofEpochDay(selectedFilterDayEpoch)
                Surface(
                    shape = RoundedCornerShape(50),
                    color = accentColor.copy(alpha = 0.14f),
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .clickable { onClearDayFilter() }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(
                            text = String.format(Locale.US, "%02d/%02d", d.dayOfMonth, d.monthValue),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = accentColor
                        )
                        Icon(
                            imageVector = Icons.Default.Close,
                            contentDescription = "Ver o mês inteiro",
                            tint = accentColor,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onToggleSearch,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("diary_search_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Search,
                    contentDescription = "Buscar no diário",
                    tint = if (isSearchOpen) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(21.dp)
                )
            }

            IconButton(
                onClick = onOpenLettersHub,
                modifier = Modifier
                    .size(40.dp)
                    .testTag("diary_letters_btn")
            ) {
                BadgedBox(
                    badge = {
                        if (lettersTotalCount > 0) {
                            Badge(containerColor = accentColor) {
                                Text(
                                    text = if (lettersTotalCount > 9) "9+" else "$lettersTotalCount",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                ) {
                    Icon(
                        imageVector = Icons.Default.MailOutline,
                        contentDescription = "Cartas de Apoio e Cartas do Diário",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(21.dp)
                    )
                }
            }

            if (hasSecurityConfig) {
                if (biometricLockEnabled) {
                    IconButton(
                        onClick = onOpenSecuritySettings,
                        modifier = Modifier
                            .size(36.dp)
                            .testTag("btn_diary_security_settings")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Key,
                            contentDescription = "Configurar PIN e Biometria",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.8f),
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                IconButton(
                    onClick = onLockOrConfigure,
                    modifier = Modifier
                        .size(40.dp)
                        .testTag(if (biometricLockEnabled) "btn_lock_diary_now" else "btn_diary_security_settings")
                ) {
                    Icon(
                        imageVector = if (biometricLockEnabled) Icons.Default.Lock else Icons.Default.LockOpen,
                        contentDescription = if (biometricLockEnabled) "Trancar diário agora" else "Configurar bloqueio do diário",
                        tint = if (biometricLockEnabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
        }
    }
}

/**
 * 2. CONVITE IMEDIATO PARA ESCREVER ("Folha de Hoje")
 * Bloco leve tipo folha de caderno + botão discreto de microfone ao lado para ditar direto.
 */
@Composable
internal fun DiaryTodayLeafPrompt(
    todayDate: LocalDate,
    accentColor: Color,
    onOpenNewEntry: () -> Unit,
    onOpenNewEntryWithVoice: () -> Unit
) {
    val todayShort = remember(todayDate) {
        val monthShort = todayDate.format(DateTimeFormatter.ofPattern("MMM", ptBrLocale)).replace(".", "")
        "Hoje, ${todayDate.dayOfMonth} de $monthShort"
    }

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, accentColor.copy(alpha = 0.24f)),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable { onOpenNewEntry() }
            .testTag("diary_today_leaf_prompt")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = todayShort,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = accentColor
                )
                Text(
                    text = "Escreva sobre o seu dia...",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                )
            }

            IconButton(
                onClick = onOpenNewEntryWithVoice,
                modifier = Modifier
                    .size(44.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.12f))
                    .testTag("diary_today_mic_btn")
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Ditar nota no diário por voz",
                    tint = accentColor,
                    modifier = Modifier.size(21.dp)
                )
            }
        }
    }
}

/**
 * 3. ITEM EDITORIAL DO FEED DO DIÁRIO (Sem caixas pesadas — separador sutil, hora + humor + título + prévia 3-4 linhas)
 */
@Composable
internal fun DiaryEditorialEntryRow(
    entry: PrivateDiaryEntry,
    onClick: () -> Unit
) {
    val mood: MoodOption = remember(entry.moodId) { PrivateDiaryCatalog.moodById(entry.moodId) }
    val moodColor = remember(mood.colorHex) { Color(mood.colorHex.toInt()) }
    val title = remember(entry.freeText) { entry.displayTitle }
    val body = remember(entry.freeText) { entry.displayBody }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onClick() }
            .padding(vertical = 12.dp, horizontal = 4.dp)
            .testTag("diary_entry_card_${entry.id}"),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        // Line 1: Chronological time + mood emoji + soft label
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = entry.timeFormatted,
                    style = MaterialTheme.typography.labelMedium.merge(
                        TextStyle(fontFeatureSettings = "tnum")
                    ),
                    fontFamily = JetBrainsMonoFontFamily,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = "${mood.emoji} ${mood.label}",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = moodColor
                )
            }

            if (entry.symptomTags.isNotEmpty()) {
                val compactTags = entry.symptomTags.take(2).joinToString(" • ")
                val extra = if (entry.symptomTags.size > 2) " +${entry.symptomTags.size - 2}" else ""
                Text(
                    text = "$compactTags$extra",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(start = 8.dp)
                )
            }
        }

        if (title.isNotBlank()) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (body.isNotBlank()) {
            Text(
                text = body,
                style = MaterialTheme.typography.bodyMedium.copy(lineHeight = 22.sp),
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.86f),
                maxLines = 4,
                overflow = TextOverflow.Ellipsis
            )
        } else if (title.isBlank() && entry.symptomTags.isNotEmpty()) {
            Text(
                text = entry.symptomTags.joinToString(" • "),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

/**
 * 4. CALENDÁRIO MENSAL COM PONTINHOS NOS DIAS COM REGISTRO
 */
@Composable
internal fun DiaryMonthlyCalendarDialog(
    initialMonth: YearMonth,
    selectedFilterDayEpoch: Long?,
    entriesByEpochDay: Map<Long, Int>,
    accentColor: Color,
    onSelectMonthAndOptionalDay: (month: YearMonth, filterDayEpoch: Long?) -> Unit,
    onDismiss: () -> Unit
) {
    var displayedMonth by remember(initialMonth) { mutableStateOf(initialMonth) }
    val todayEpoch = remember { LocalDate.now().toEpochDay() }
    val firstOfMonth = displayedMonth.atDay(1)
    val startOffset = firstOfMonth.dayOfWeek.value % 7 // Sunday = 0
    val daysInMonth = displayedMonth.lengthOfMonth()
    val totalCells = ((startOffset + daysInMonth + 6) / 7) * 7
    val weekdayLabels = listOf("D", "S", "T", "Q", "Q", "S", "S")

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = { displayedMonth = displayedMonth.minusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowLeft, contentDescription = "Mês anterior")
                }
                Text(
                    text = formatMonthYearPt(displayedMonth),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
                IconButton(onClick = { displayedMonth = displayedMonth.plusMonths(1) }) {
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = "Próximo mês")
                }
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth()) {
                    weekdayLabels.forEach { w ->
                        Text(
                            text = w,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.weight(1f)
                        )
                    }
                }

                for (row in 0 until (totalCells / 7)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        for (col in 0..6) {
                            val cellIdx = row * 7 + col
                            val dayNum = cellIdx - startOffset + 1
                            if (dayNum !in 1..daysInMonth) {
                                Spacer(modifier = Modifier.weight(1f).aspectRatio(1f))
                            } else {
                                val cellDate = displayedMonth.atDay(dayNum)
                                val cellEpoch = cellDate.toEpochDay()
                                val hasEntries = (entriesByEpochDay[cellEpoch] ?: 0) > 0
                                val isSelected = selectedFilterDayEpoch == cellEpoch
                                val isToday = cellEpoch == todayEpoch
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .aspectRatio(1f)
                                        .clip(CircleShape)
                                        .background(
                                            when {
                                                isSelected -> accentColor
                                                isToday -> accentColor.copy(alpha = 0.14f)
                                                else -> Color.Transparent
                                            }
                                        )
                                        .clickable {
                                            onSelectMonthAndOptionalDay(displayedMonth, cellEpoch)
                                        },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Column(
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.Center
                                    ) {
                                        Text(
                                            text = "$dayNum",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = if (isSelected || isToday || hasEntries) FontWeight.Bold else FontWeight.Normal,
                                            color = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                                        )
                                        if (hasEntries) {
                                            Box(
                                                modifier = Modifier
                                                    .size(5.dp)
                                                    .clip(CircleShape)
                                                    .background(
                                                        if (isSelected) MaterialTheme.colorScheme.onPrimary else accentColor
                                                    )
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onSelectMonthAndOptionalDay(displayedMonth, null) }
            ) {
                Text("Ver mês inteiro", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(
                onClick = {
                    val today = LocalDate.now()
                    onSelectMonthAndOptionalDay(YearMonth.from(today), null)
                }
            ) {
                Text("Hoje")
            }
        }
    )
}

/**
 * 5. EDITOR EM PÁGINA CHEIA (Sem Modal Apertado)
 * - Data/hora discreta no topo + botão Salvar
 * - Campo de Título opcional
 * - Área ampla de texto livre com fonte confortável
 * - Barra fina fixa acima do teclado: Humor (emojis), Ditado por Voz (para ao digitar), Tags rápidas (#desabafo, #dia, ...)
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiaryFullScreenEditorDialog(
    initialEntry: PrivateDiaryEntry?,
    initialEpochDay: Long,
    startVoiceImmediately: Boolean,
    allCustomAndSymptomTags: List<String>,
    accentColor: Color,
    onAddCustomTag: (String) -> Unit,
    onSave: (
        existingId: String?,
        epochDay: Long,
        hour: Int,
        minute: Int,
        moodId: String,
        tags: List<String>,
        encodedFreeText: String
    ) -> Unit,
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    val nowTime = remember { LocalTime.now() }
    var epochDay by remember(initialEntry, initialEpochDay) {
        mutableLongStateOf(initialEntry?.epochDay ?: initialEpochDay)
    }
    var hour by remember(initialEntry) {
        mutableIntStateOf(initialEntry?.hour ?: nowTime.hour)
    }
    var minute by remember(initialEntry) {
        mutableIntStateOf(initialEntry?.minute ?: nowTime.minute)
    }
    var selectedMoodId by remember(initialEntry) {
        mutableStateOf(initialEntry?.moodId ?: "CALM")
    }
    val selectedTags = remember(initialEntry) {
        mutableStateListOf<String>().apply {
            if (initialEntry != null) addAll(initialEntry.symptomTags)
        }
    }
    val initialDecoded = remember(initialEntry) {
        if (initialEntry != null) DiaryTitleCodec.decode(initialEntry.freeText) else ("" to "")
    }
    var titleText by remember(initialEntry) { mutableStateOf(initialDecoded.first) }
    var bodyText by remember(initialEntry) { mutableStateOf(initialDecoded.second) }

    var showMoodStrip by remember { mutableStateOf(false) }
    var showTagsStrip by remember { mutableStateOf(false) }
    var showDateTimeDialog by remember { mutableStateOf(false) }
    var showNewTagDialog by remember { mutableStateOf(false) }
    var newTagDraft by remember { mutableStateOf("") }

    // Voice dictation state
    var isListening by remember { mutableStateOf(false) }
    var voiceStatusHint by remember { mutableStateOf<String?>(null) }
    var textBeforeListening by remember { mutableStateOf("") }

    val speechRecognizer = remember(context) {
        if (SpeechRecognizer.isRecognitionAvailable(context)) {
            runCatching { SpeechRecognizer.createSpeechRecognizer(context) }.getOrNull()
        } else null
    }

    val stopListeningNow: () -> Unit = remember(speechRecognizer) {
        {
            if (isListening) {
                isListening = false
                runCatching { speechRecognizer?.stopListening() }
                runCatching { speechRecognizer?.cancel() }
            }
        }
    }

    val startListeningInternal: () -> Unit = remember(speechRecognizer) {
        {
            val sr = speechRecognizer
            if (sr == null) {
                voiceStatusHint = "Reconhecimento de voz indisponível neste aparelho."
            } else {
                textBeforeListening = bodyText.trimEnd()
                voiceStatusHint = "Ouvindo... fale no seu tempo"
                isListening = true
                val intent = com.example.data.VoiceSpeechToleranceHelper.applyTolerantSpeechExtras(
                    intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH),
                    maxResults = 1
                )
                runCatching { sr.startListening(intent) }.onFailure {
                    isListening = false
                    voiceStatusHint = "Não foi possível iniciar o microfone."
                }
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            startListeningInternal()
        } else {
            voiceStatusHint = "Permissão de microfone necessária para ditar."
        }
    }

    val toggleVoiceDictation: () -> Unit = {
        if (isListening) {
            stopListeningNow()
            voiceStatusHint = null
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.RECORD_AUDIO
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                startListeningInternal()
            } else {
                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    DisposableEffect(speechRecognizer) {
        val sr = speechRecognizer
        sr?.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                voiceStatusHint = "Ouvindo..."
            }
            override fun onBeginningOfSpeech() {}
            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}
            override fun onEndOfSpeech() {
                isListening = false
            }
            override fun onError(error: Int) {
                isListening = false
                voiceStatusHint = when (error) {
                    SpeechRecognizer.ERROR_NO_MATCH,
                    SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                        "Pausa detectada — seu texto foi mantido. Toque no microfone para continuar."
                    else -> null
                }
            }
            override fun onResults(results: Bundle?) {
                isListening = false
                voiceStatusHint = null
                val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                if (spoken.isNotBlank()) {
                    bodyText = if (textBeforeListening.isBlank()) spoken else "$textBeforeListening $spoken"
                }
            }
            override fun onPartialResults(partialResults: Bundle?) {
                if (!isListening) return
                val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                if (partial.isNotBlank()) {
                    bodyText = if (textBeforeListening.isBlank()) partial else "$textBeforeListening $partial"
                }
            }
            override fun onEvent(eventType: Int, params: Bundle?) {}
        })
        onDispose {
            runCatching { sr?.cancel() }
            runCatching { sr?.destroy() }
        }
    }

    LaunchedEffect(startVoiceImmediately) {
        if (startVoiceImmediately) {
            toggleVoiceDictation()
        }
    }

    val dateTimeChipLabel = remember(epochDay, hour, minute) {
        val d = LocalDate.ofEpochDay(epochDay)
        val monthShort = d.format(DateTimeFormatter.ofPattern("MMM", ptBrLocale)).replace(".", "")
        "${d.dayOfMonth} de $monthShort • ${String.format(Locale.US, "%02d:%02d", hour, minute)}"
    }
    val currentMood = remember(selectedMoodId) { PrivateDiaryCatalog.moodById(selectedMoodId) }
    val allAvailableTags = remember(allCustomAndSymptomTags) {
        (PrivateDiaryCatalog.quickJournalTags + allCustomAndSymptomTags).distinct()
    }
    val canSave = titleText.isNotBlank() || bodyText.isNotBlank() || selectedTags.isNotEmpty()

    Dialog(
        onDismissRequest = {
            stopListeningNow()
            onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler {
            stopListeningNow()
            onDismiss()
        }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .imePadding()
                .testTag("diary_fullscreen_editor"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar: Back + Date/Time + Salvar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(
                        onClick = {
                            stopListeningNow()
                            onDismiss()
                        }
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Fechar editor"
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showDateTimeDialog = true }
                    ) {
                        Text(
                            text = dateTimeChipLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Button(
                        onClick = {
                            stopListeningNow()
                            val encoded = DiaryTitleCodec.encode(titleText, bodyText)
                            onSave(
                                initialEntry?.id,
                                epochDay,
                                hour,
                                minute,
                                selectedMoodId,
                                selectedTags.toList(),
                                encoded
                            )
                        },
                        enabled = canSave,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("btn_save_diary_entry")
                    ) {
                        Text("Salvar", fontWeight = FontWeight.Bold)
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                // Main Writing Page
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!voiceStatusHint.isNullOrBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "🎙️ $voiceStatusHint",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp)
                            )
                        }
                    }

                    // Optional Title Field
                    Box(modifier = Modifier.fillMaxWidth()) {
                        if (titleText.isEmpty()) {
                            Text(
                                text = "Título (opcional)",
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                            )
                        }
                        BasicTextField(
                            value = titleText,
                            onValueChange = {
                                if (isListening) stopListeningNow()
                                titleText = it.replace("\n", " ").take(120)
                            },
                            textStyle = MaterialTheme.typography.headlineSmall.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(accentColor),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("input_diary_title")
                        )
                    }

                    // Selected Tags Preview
                    if (selectedTags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            selectedTags.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = accentColor.copy(alpha = 0.12f),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(50))
                                        .clickable { selectedTags.remove(tag) }
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = tag,
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = accentColor
                                        )
                                        Icon(
                                            imageVector = Icons.Default.Close,
                                            contentDescription = "Remover tag",
                                            tint = accentColor,
                                            modifier = Modifier.size(12.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Spacious Free Text Writing Area
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(340.dp)
                    ) {
                        if (bodyText.isEmpty()) {
                            Text(
                                text = "Escreva livremente sobre o seu dia, sentimentos ou ideias...",
                                style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 26.sp),
                                color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                            )
                        }
                        BasicTextField(
                            value = bodyText,
                            onValueChange = {
                                if (isListening) {
                                    stopListeningNow()
                                    voiceStatusHint = null
                                }
                                bodyText = it
                            },
                            textStyle = MaterialTheme.typography.bodyLarge.copy(
                                lineHeight = 26.sp,
                                color = MaterialTheme.colorScheme.onSurface
                            ),
                            cursorBrush = SolidColor(accentColor),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("input_diary_free_text")
                        )
                    }
                }

                // Expandable Mood / Tags Strips right above the keyboard toolbar
                AnimatedVisibility(visible = showMoodStrip) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        PrivateDiaryCatalog.moodOptions.forEach { mood ->
                            val isSel = selectedMoodId == mood.id
                            val moodColor = Color(mood.colorHex.toInt())
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = if (isSel) moodColor.copy(alpha = 0.22f) else MaterialTheme.colorScheme.surface,
                                border = if (isSel) BorderStroke(1.5.dp, moodColor) else null,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(50))
                                    .clickable {
                                        selectedMoodId = mood.id
                                        showMoodStrip = false
                                    }
                                    .testTag("mood_chip_${mood.id}")
                            ) {
                                Text(
                                    text = "${mood.emoji} ${mood.label}",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (isSel) FontWeight.Bold else FontWeight.Medium,
                                    color = if (isSel) moodColor else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }

                AnimatedVisibility(visible = showTagsStrip) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        allAvailableTags.forEach { tag ->
                            val isSel = selectedTags.contains(tag)
                            FilterChip(
                                selected = isSel,
                                onClick = {
                                    if (isSel) selectedTags.remove(tag) else selectedTags.add(tag)
                                },
                                label = { Text(tag, style = MaterialTheme.typography.labelSmall) }
                            )
                        }
                        OutlinedButton(
                            onClick = { showNewTagDialog = true },
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            modifier = Modifier
                                .height(32.dp)
                                .testTag("btn_add_custom_symptom")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(3.dp))
                            Text("Nova tag", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f))

                // Thin Fixed Toolbar Above Keyboard: Mood | Voice Dictation | Quick Tags
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (showMoodStrip) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    showMoodStrip = !showMoodStrip
                                    if (showMoodStrip) showTagsStrip = false
                                }
                        ) {
                            Text(
                                text = "${currentMood.emoji} ${currentMood.label}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                            )
                        }

                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (showTagsStrip) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    showTagsStrip = !showTagsStrip
                                    if (showTagsStrip) showMoodStrip = false
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Default.Tag, contentDescription = null, modifier = Modifier.size(15.dp))
                                Text(
                                    text = if (selectedTags.isEmpty()) "Tags" else "Tags (${selectedTags.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = toggleVoiceDictation,
                        modifier = Modifier
                            .size(42.dp)
                            .clip(CircleShape)
                            .background(
                                if (isListening) MaterialTheme.colorScheme.error.copy(alpha = 0.18f)
                                else accentColor.copy(alpha = 0.14f)
                            )
                            .testTag("diary_editor_voice_btn")
                    ) {
                        Icon(
                            imageVector = if (isListening) Icons.Default.Stop else Icons.Default.Mic,
                            contentDescription = if (isListening) "Parar ditado" else "Ditar por voz",
                            tint = if (isListening) MaterialTheme.colorScheme.error else accentColor,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        if (showDateTimeDialog) {
            var dateDigits by remember(epochDay) { mutableStateOf(OmniDateMaskUtils.epochDayToDigits(epochDay)) }
            var hourInput by remember(hour) { mutableStateOf(String.format(Locale.US, "%02d", hour)) }
            var minInput by remember(minute) { mutableStateOf(String.format(Locale.US, "%02d", minute)) }
            AlertDialog(
                onDismissRequest = { showDateTimeDialog = false },
                title = { Text("Data e Horário", fontWeight = FontWeight.Bold) },
                text = {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        MaskedDateTextField(
                            digitsValue = dateDigits,
                            onDigitsChange = { dateDigits = it },
                            label = "Data (DD/MM/AAAA)"
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedTextField(
                                value = hourInput,
                                onValueChange = { hourInput = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text("Hora") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                            OutlinedTextField(
                                value = minInput,
                                onValueChange = { minInput = it.filter { c -> c.isDigit() }.take(2) },
                                label = { Text("Min") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                },
                confirmButton = {
                    Button(
                        onClick = {
                            OmniDateMaskUtils.digitsToEpochDayOrNull(dateDigits)?.let { epochDay = it }
                            hour = (hourInput.toIntOrNull() ?: hour).coerceIn(0, 23)
                            minute = (minInput.toIntOrNull() ?: minute).coerceIn(0, 59)
                            showDateTimeDialog = false
                        }
                    ) { Text("Aplicar") }
                },
                dismissButton = {
                    TextButton(onClick = { showDateTimeDialog = false }) { Text("Cancelar") }
                }
            )
        }

        if (showNewTagDialog) {
            AlertDialog(
                onDismissRequest = { showNewTagDialog = false },
                title = { Text("Nova Tag", fontWeight = FontWeight.Bold) },
                text = {
                    OutlinedTextField(
                        value = newTagDraft,
                        onValueChange = { newTagDraft = it.take(32) },
                        label = { Text("Nome da tag") },
                        placeholder = { Text("Ex.: #viagem, Enxaqueca, Calma...") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            val clean = newTagDraft.trim()
                            if (clean.isNotBlank()) {
                                onAddCustomTag(clean)
                                if (!selectedTags.contains(clean)) selectedTags.add(clean)
                                newTagDraft = ""
                                showNewTagDialog = false
                            }
                        }
                    ) { Text("Adicionar") }
                },
                dismissButton = {
                    TextButton(onClick = { showNewTagDialog = false }) { Text("Cancelar") }
                }
            )
        }
    }
}

/**
 * 6. MODO LEITURA LIMPO EM PÁGINA CHEIA
 * Ao tocar em um registro: leitura limpa com Editar, Excluir (2 etapas) e "Gerar Carta de Apoio IA sobre este dia".
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun DiaryFullScreenReaderDialog(
    entry: PrivateDiaryEntry,
    showAiSupportAction: Boolean,
    accentColor: Color,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    onGenerateSupportLetterForDay: () -> Unit,
    onDismiss: () -> Unit
) {
    val mood = remember(entry.moodId) { PrivateDiaryCatalog.moodById(entry.moodId) }
    val moodColor = remember(mood.colorHex) { Color(mood.colorHex.toInt()) }
    val title = remember(entry.freeText) { entry.displayTitle }
    val body = remember(entry.freeText) { entry.displayBody }
    val dateHeader = remember(entry.epochDay) { formatDayHeaderEditorialPt(entry.epochDay) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        BackHandler { onDismiss() }

        Surface(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag("diary_fullscreen_reader"),
            color = MaterialTheme.colorScheme.background
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar ao diário")
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        IconButton(
                            onClick = onEdit,
                            modifier = Modifier.testTag("edit_diary_entry_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Edit,
                                contentDescription = "Editar registro",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier.testTag("delete_diary_entry_${entry.id}")
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Excluir registro",
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 24.dp, vertical = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text(
                            text = "$dateHeader • ${entry.timeFormatted}",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = FontWeight.SemiBold
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = moodColor.copy(alpha = 0.14f)
                    ) {
                        Text(
                            text = "${mood.emoji} ${mood.label}",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.Bold,
                            color = moodColor,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                        )
                    }

                    if (title.isNotBlank()) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (body.isNotBlank()) {
                        Text(
                            text = body,
                            style = MaterialTheme.typography.bodyLarge.copy(lineHeight = 27.sp),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    if (entry.symptomTags.isNotEmpty()) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            entry.symptomTags.forEach { tag ->
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                ) {
                                    Text(
                                        text = tag,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                if (showAiSupportAction) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 20.dp, vertical = 12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onGenerateSupportLetterForDay,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("btn_reader_generate_ai_letter")
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = accentColor,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Gerar Carta de Apoio IA sobre este dia",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }
    }
}
