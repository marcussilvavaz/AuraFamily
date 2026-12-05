package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.data.BankAccount
import com.example.data.BankAccountCatalog
import com.example.data.CustomizationRepository
import com.example.data.DateCalendarUtils
import com.example.data.GeminiResilientClient
import com.example.data.GeminiTaskTier
import com.example.data.ParsedVoiceExpenseItem
import com.example.data.PrivacyScope
import com.example.data.PrivateDiaryCatalog
import com.example.data.VoiceCommandInterpreter
import com.example.data.VoiceIntentType
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.LocalTime
import java.util.Locale

data class EditableVoiceExpenseDraft(
    val id: String,
    val title: String,
    val amountInput: String,
    val category: String
)

/**
 * Único Botão Flutuante Inteligente (Toque curto = Criar; Segurar = Comando de Voz).
 */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun SmartOmniFloatingActionButton(
    onShortTapCreate: () -> Unit = {},
    onOpenVoiceCommandSheet: (startListeningImmediately: Boolean) -> Unit = {},
    onQuickAddClick: () -> Unit = onShortTapCreate,
    onVoiceLongPress: (startListeningImmediately: Boolean) -> Unit = onOpenVoiceCommandSheet,
    onPermissionDeniedMessage: (String) -> Unit = {},
    accentColor: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { isGranted ->
        if (isGranted) {
            onVoiceLongPress(true)
        } else {
            onPermissionDeniedMessage(
                "Permissão de microfone não concedida. Você ainda pode usar o comando de voz digitando no painel."
            )
            onVoiceLongPress(false)
        }
    }

    val triggerVoice = {
        val hasPermission = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (hasPermission) {
            onVoiceLongPress(true)
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    Surface(
        shape = CircleShape,
        color = accentColor,
        contentColor = Color(0xFF0F172A),
        shadowElevation = 8.dp,
        tonalElevation = 6.dp,
        modifier = modifier
            .size(58.dp)
            .clip(CircleShape)
            .combinedClickable(
                onClick = onQuickAddClick,
                onLongClick = triggerVoice
            )
            .testTag("global_voice_mic_fab")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Default.Add,
                contentDescription = "Toque para Criar ou Segure para Comando de Voz",
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(6.dp)
                    .size(18.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF0F172A).copy(alpha = 0.85f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Mic,
                    contentDescription = "Segure para Voz",
                    tint = accentColor,
                    modifier = Modifier.size(11.dp)
                )
            }
        }
    }
}

@Composable
fun GlobalVoiceMicFab(
    onOpenVoiceCommandSheet: (startListeningImmediately: Boolean) -> Unit,
    onPermissionDeniedMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    SmartOmniFloatingActionButton(
        onShortTapCreate = { onOpenVoiceCommandSheet(true) },
        onOpenVoiceCommandSheet = onOpenVoiceCommandSheet,
        onPermissionDeniedMessage = onPermissionDeniedMessage,
        modifier = modifier
    )
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun GlobalVoiceCommandBottomSheet(
    referenceEpochDay: Long,
    startListeningImmediately: Boolean,
    bankAccounts: List<BankAccount> = emptyList(),
    onDismiss: () -> Unit,
    onSaveExpense: (
        title: String,
        amountBrl: Double,
        category: String,
        privacyScope: String,
        accountId: String,
        accountName: String
    ) -> Unit,
    onSavePendingExpenseTask: (
        title: String,
        amountBrl: Double,
        category: String,
        epochDay: Long,
        hour: Int,
        minute: Int,
        privacyScope: String,
        accountName: String
    ) -> Unit = { _, _, _, _, _, _, _, _ -> },
    onSaveIncome: (
        title: String,
        amountBrl: Double,
        category: String,
        privacyScope: String,
        accountId: String,
        accountName: String,
        isRecurring: Boolean
    ) -> Unit,
    onSaveTask: (
        title: String,
        epochDay: Long,
        hour: Int,
        minute: Int,
        category: String,
        isEssential: Boolean,
        privacyScope: String
    ) -> Unit,
    onSaveDiaryEntry: (
        epochDay: Long,
        hour: Int,
        minute: Int,
        moodId: String,
        symptomTags: List<String>,
        freeText: String
    ) -> Unit,
    onSaveMuralItems: (items: List<String>, category: String) -> Unit = { _, _ -> },
    firstVisitTipsRefreshTrigger: Int = 0,
    onOpenGuide: (com.example.data.OmniGuideCategory) -> Unit = {}
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val availableAccounts = remember(bankAccounts) {
        bankAccounts.ifEmpty { BankAccountCatalog.defaultAccounts() }
    }

    var isListening by remember { mutableStateOf(false) }
    var isManualTypingActive by remember { mutableStateOf(false) }
    var isRefiningWithAi by remember { mutableStateOf(false) }
    val coroutineScope = rememberCoroutineScope()
    val hasConfiguredGeminiKey = remember(context) {
        runCatching {
            !GeminiResilientClient.isPlaceholderOrBlankKey(
                CustomizationRepository(context).getEffectiveGeminiApiKey()
            )
        }.getOrDefault(false)
    }
    var recognizerStatusText by remember {
        mutableStateOf("Toque no microfone para falar em português (pt-BR) ou digite abaixo.")
    }
    var transcriptText by remember { mutableStateOf("") }

    // Parsed / Editable Confirmation State
    var selectedIntent by remember { mutableStateOf(VoiceIntentType.EXPENSE) }
    var privacyScope by remember { mutableStateOf(PrivacyScope.PERSONAL) }
    var selectedAccountId by remember(availableAccounts) {
        mutableStateOf(availableAccounts.firstOrNull()?.id ?: "")
    }

    // Expense pre-filled states (supports 1 or multiple items detected in the same phrase)
    val expenseDrafts = remember {
        mutableStateListOf(
            EditableVoiceExpenseDraft(
                id = "exp_0",
                title = "Farmácia",
                amountInput = "45.00",
                category = "Farmácia"
            )
        )
    }
    var expenseIsPending by remember { mutableStateOf(false) }
    var expensePendingEpochDay by remember { mutableLongStateOf(referenceEpochDay) }
    var expensePendingHour by remember {
        val nowHour = LocalTime.now().hour
        mutableIntStateOf(if (nowHour >= 9) (nowHour + 1).coerceIn(10, 21) else 9)
    }
    var expensePendingMinute by remember { mutableIntStateOf(0) }

    // Income pre-filled states
    var incomeTitle by remember { mutableStateOf("Salário") }
    var incomeAmountInput by remember { mutableStateOf("1500.00") }
    var incomeCategory by remember { mutableStateOf("Salário") }
    var incomeIsRecurring by remember { mutableStateOf(false) }

    // Task pre-filled states
    var taskTitle by remember { mutableStateOf("Pagar a conta de luz") }
    var taskEpochDay by remember { mutableLongStateOf(referenceEpochDay + 1L) }
    var taskHour by remember { mutableIntStateOf(10) }
    var taskMinute by remember { mutableIntStateOf(0) }
    var taskCategory by remember { mutableStateOf("Contas") }
    var taskIsEssential by remember { mutableStateOf(true) }
    var sendTaskToFamilyMural by remember { mutableStateOf(false) }

    // Diary pre-filled states
    var diaryMoodId by remember { mutableStateOf("FOCUSED") }
    val diarySymptoms = remember { mutableStateListOf("Sem dores", "Boa disposição") }
    var diaryFreeText by remember { mutableStateOf("Hoje acordei bem disposto, sem dor de cabeça") }

    fun applyParsedTranscript(raw: String) {
        transcriptText = raw
        if (raw.isBlank()) return
        val lower = raw.lowercase()
        val isMuralShoppingCommand = lower.contains("lista de compras") ||
            lower.contains("mural da família") ||
            lower.contains("no mural") ||
            lower.contains("na lista do mercado") ||
            (lower.startsWith("adicionar ") && (lower.contains("compras") || lower.contains("mercado") || lower.contains("lista")))

        val parsed = VoiceCommandInterpreter.parseTranscript(raw, referenceEpochDay)
        selectedIntent = if (isMuralShoppingCommand) VoiceIntentType.TASK else parsed.detectedIntent
        sendTaskToFamilyMural = isMuralShoppingCommand
        privacyScope = if (isMuralShoppingCommand) PrivacyScope.FAMILY else parsed.privacyScope

        expenseDrafts.clear()
        val parsedItems = parsed.expenseItems.ifEmpty {
            listOf(
                com.example.data.ParsedVoiceExpenseItem(
                    title = parsed.expenseTitle,
                    amountBrl = parsed.expenseAmountBrl,
                    category = parsed.expenseCategory
                )
            )
        }
        parsedItems.forEachIndexed { index, item ->
            expenseDrafts.add(
                EditableVoiceExpenseDraft(
                    id = "exp_${index}_${System.nanoTime()}",
                    title = item.title,
                    amountInput = if (item.amountBrl > 0.0) {
                        String.format(Locale.US, "%.2f", item.amountBrl)
                    } else {
                        ""
                    },
                    category = item.category
                )
            )
        }
        expenseIsPending = parsed.expenseIsPending
        expensePendingEpochDay = parsed.expensePendingEpochDay
        expensePendingHour = parsed.expensePendingHour
        expensePendingMinute = parsed.expensePendingMinute

        incomeTitle = parsed.incomeTitle
        incomeAmountInput = if (parsed.incomeAmountBrl > 0.0) {
            String.format(Locale.US, "%.2f", parsed.incomeAmountBrl)
        } else {
            ""
        }
        incomeCategory = parsed.incomeCategory
        incomeIsRecurring = parsed.incomeIsRecurring

        if (parsed.detectedBankHint.isNotBlank()) {
            val matchedAcc = availableAccounts.firstOrNull { acc ->
                acc.name.contains(parsed.detectedBankHint, ignoreCase = true) ||
                    acc.institution.contains(parsed.detectedBankHint, ignoreCase = true)
            }
            if (matchedAcc != null) {
                selectedAccountId = matchedAcc.id
            }
        }

        taskTitle = if (isMuralShoppingCommand) {
            raw.replace(Regex("(?i)(adicionar|colocar|incluir|na lista de compras|na lista do mercado|no mural da família|no mural|na lista)"), "")
                .trim()
                .ifBlank { parsed.taskTitle }
        } else {
            parsed.taskTitle
        }
        taskEpochDay = parsed.taskEpochDay
        taskHour = parsed.taskHour
        taskMinute = parsed.taskMinute
        taskCategory = if (isMuralShoppingCommand) "Mercado" else parsed.taskCategory
        taskIsEssential = parsed.taskIsEssential

        diaryMoodId = parsed.diaryMoodId
        diarySymptoms.clear()
        diarySymptoms.addAll(parsed.diarySymptoms)
        diaryFreeText = parsed.diaryFreeText
    }

    val speechRecognizer = remember(context) {
        runCatching {
            if (SpeechRecognizer.isRecognitionAvailable(context)) {
                SpeechRecognizer.createSpeechRecognizer(context)
            } else {
                null
            }
        }.getOrNull()
    }

    fun stopSpeechListening(forManualTyping: Boolean = false) {
        val wasListening = isListening
        if (forManualTyping) {
            isManualTypingActive = true
        }
        isListening = false
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        }
        if (forManualTyping && wasListening) {
            recognizerStatusText = "⌨️ Escuta pausada para digitação manual."
        }
    }

    fun startSpeechListening() {
        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPerm) {
            recognizerStatusText = "Permissão de áudio pendente. Digite ou toque em um comando rápido abaixo."
            return
        }

        val recognizer = speechRecognizer
        if (recognizer == null) {
            recognizerStatusText = "Serviço de voz nativo indisponível neste dispositivo/emulador. Digite ou use os exemplos abaixo."
            return
        }

        isManualTypingActive = false
        runCatching {
            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "pt-BR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
            }
            isListening = true
            recognizerStatusText = "🎙️ Ouvindo em português (pt-BR)... Fale seu comando agora."
            recognizer.startListening(intent)
        }.onFailure {
            isListening = false
            recognizerStatusText = "Não foi possível iniciar a captura de áudio. Use o campo abaixo."
        }
    }

    DisposableEffect(speechRecognizer) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (isManualTypingActive) return
                isListening = true
                recognizerStatusText = "🎙️ Microfone pronto! Pode falar (Despesa, Receita, Tarefa ou Diário)..."
            }

            override fun onBeginningOfSpeech() {
                if (isManualTypingActive) return
                isListening = true
                recognizerStatusText = "🎙️ Capturando sua voz..."
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (isManualTypingActive) {
                    isListening = false
                    return
                }
                isListening = false
                recognizerStatusText = "Processando comando de voz..."
            }

            override fun onError(error: Int) {
                isListening = false
                if (!isManualTypingActive) {
                    recognizerStatusText = "Microfone aguardando. Toque para falar novamente ou digite abaixo."
                }
            }

            override fun onResults(results: Bundle?) {
                if (isManualTypingActive) {
                    isListening = false
                    return
                }
                isListening = false
                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull().orEmpty()
                if (best.isNotBlank()) {
                    applyParsedTranscript(best)
                    recognizerStatusText = "✅ Comando interpretado! Revise os campos pré-preenchidos e toque em Salvar."
                } else {
                    recognizerStatusText = "Nenhuma fala detectada. Tente novamente ou digite no campo abaixo."
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (isManualTypingActive || !isListening) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                if (partial.isNotBlank()) {
                    applyParsedTranscript(partial)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }

        speechRecognizer?.setRecognitionListener(listener)
        if (startListeningImmediately) {
            startSpeechListening()
        }

        onDispose {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            stopSpeechListening()
            onDismiss()
        },
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header + Live Microphone Toggle Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "🎙️ Comando de Voz Inteligente",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .clickable {
                                    stopSpeechListening()
                                    onDismiss()
                                    onOpenGuide(com.example.data.OmniGuideCategory.AGENDA_VOICE)
                                }
                                .testTag("voice_sheet_help_btn")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = "?",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                    Text(
                        text = recognizerStatusText,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (isListening) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        fontWeight = if (isListening) FontWeight.Bold else FontWeight.Normal
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                val micBg by animateColorAsState(
                    targetValue = if (isListening) {
                        MaterialTheme.colorScheme.error
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    label = "micPulseColor"
                )

                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(micBg)
                        .clickable {
                            if (isListening) {
                                stopSpeechListening()
                            } else {
                                startSpeechListening()
                            }
                        }
                        .testTag("btn_toggle_voice_listening"),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isListening) Icons.Default.MicOff else Icons.Default.Mic,
                        contentDescription = if (isListening) "Parar escuta" else "Falar comando",
                        tint = Color.White,
                        modifier = Modifier.size(26.dp)
                    )
                }
            }

            OmniFirstVisitTipBanner(
                tipId = com.example.data.OmniFirstVisitTipId.VOICE_COMMAND,
                refreshTrigger = firstVisitTipsRefreshTrigger,
                onOpenGuide = { cat ->
                    stopSpeechListening()
                    onDismiss()
                    onOpenGuide(cat)
                }
            )

            // Quick voice preset chips
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Exemplos rápidos (toque para preencher e testar a classificação):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf(
                        "💸 \"Comprei 20 reais de pão na padaria hoje\"" to "Comprei 20 reais de pão na padaria hoje",
                        "🧾 \"Compra na padaria de 23 e outra no mercado de 32\"" to "Compra na padaria de 23 e outra no mercado de 32",
                        "💰 \"Recebi 1500 reais de salário no Nubank\"" to "Recebi 1500 reais de salário no Nubank",
                        "🛒 \"Adicionar leite e pão na lista de compras\"" to "Adicionar leite e pão na lista de compras",
                        "📅 \"Lembrar de pagar a conta de luz amanhã às 10h\"" to "Lembrar de pagar a conta de luz amanhã às 10h",
                        "📔 \"Hoje acordei bem disposto, sem dor de cabeça\"" to "Hoje acordei bem disposto, sem dor de cabeça"
                    ).forEachIndexed { idx, (label, samplePhrase) ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                            modifier = Modifier
                                .clickable {
                                    stopSpeechListening(forManualTyping = true)
                                    applyParsedTranscript(samplePhrase)
                                    recognizerStatusText = "✅ Exemplo aplicado e classificado automaticamente!"
                                }
                                .testTag("voice_sample_chip_$idx")
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }

            // Transcript field (editable in real time; focusing or typing immediately stops SpeechRecognizer)
            OutlinedTextField(
                value = transcriptText,
                onValueChange = {
                    stopSpeechListening(forManualTyping = true)
                    applyParsedTranscript(it)
                },
                label = { Text("Fala capturada / Comando (pt-BR)") },
                placeholder = { Text("Ex.: Comprei 20 reais de pão na padaria ou 2 gastos na mesma frase...") },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            stopSpeechListening(forManualTyping = true)
                        }
                    }
                    .testTag("input_voice_transcript")
            )

            // Chip opcional "Refinar com IA ✨" (exibido quando há texto e chave Gemini configurada)
            if (transcriptText.isNotBlank() && hasConfiguredGeminiKey) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AssistChip(
                        onClick = {
                            if (isRefiningWithAi) return@AssistChip
                            stopSpeechListening(forManualTyping = true)
                            isRefiningWithAi = true
                            recognizerStatusText = "✨ Refinando interpretação multi-intenção com IA (Neon)..."
                            coroutineScope.launch {
                                val res = VoiceCommandAiRefiner.refineTranscriptWithAi(
                                    context = context,
                                    transcript = transcriptText,
                                    availableAccounts = availableAccounts,
                                    referenceEpochDay = referenceEpochDay
                                )
                                isRefiningWithAi = false
                                res.onSuccess { refined ->
                                    selectedIntent = refined.detectedIntent
                                    sendTaskToFamilyMural = refined.sendToShoppingListOrMural
                                    privacyScope = refined.privacyScope
                                    if (refined.matchedAccountId.isNotBlank()) {
                                        selectedAccountId = refined.matchedAccountId
                                    }
                                    if (refined.expenseItems.isNotEmpty()) {
                                        expenseDrafts.clear()
                                        refined.expenseItems.forEachIndexed { index, item ->
                                            expenseDrafts.add(
                                                EditableVoiceExpenseDraft(
                                                    id = "exp_ai_${index}_${System.nanoTime()}",
                                                    title = item.title,
                                                    amountInput = String.format(Locale.US, "%.2f", item.amountBrl),
                                                    category = item.category
                                                )
                                            )
                                        }
                                    }
                                    // Regra crítica: gasto já realizado ("Comprei", "Paguei", "Gastei") debita APENAS em Finanças (expenseIsPending = false)
                                    expenseIsPending = refined.expenseIsPending
                                    expensePendingEpochDay = refined.expensePendingEpochDay
                                    expensePendingHour = refined.expensePendingHour
                                    expensePendingMinute = refined.expensePendingMinute

                                    if (refined.incomeTitle.isNotBlank()) {
                                        incomeTitle = refined.incomeTitle
                                    }
                                    if (refined.incomeAmountBrl > 0.0) {
                                        incomeAmountInput = String.format(Locale.US, "%.2f", refined.incomeAmountBrl)
                                    }
                                    incomeCategory = refined.incomeCategory
                                    incomeIsRecurring = refined.incomeIsRecurring

                                    if (refined.taskTitle.isNotBlank()) {
                                        taskTitle = refined.taskTitle
                                    }
                                    taskEpochDay = refined.taskEpochDay
                                    taskHour = refined.taskHour
                                    taskMinute = refined.taskMinute
                                    taskCategory = refined.taskCategory
                                    taskIsEssential = refined.taskIsEssential

                                    diaryMoodId = refined.diaryMoodId
                                    if (refined.diarySymptoms.isNotEmpty()) {
                                        diarySymptoms.clear()
                                        diarySymptoms.addAll(refined.diarySymptoms)
                                    }
                                    if (refined.diaryFreeText.isNotBlank()) {
                                        diaryFreeText = refined.diaryFreeText
                                    }
                                    recognizerStatusText = "✨ Comando refinado com IA (${refined.modelUsed})! Revise e confirme."
                                }.onFailure { err ->
                                    recognizerStatusText = err.localizedMessage ?: "Mantida a interpretação instantânea offline."
                                }
                            }
                        },
                        enabled = !isRefiningWithAi,
                        leadingIcon = {
                            if (isRefiningWithAi) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp
                                )
                            } else {
                                Icon(
                                    imageVector = Icons.Default.AutoAwesome,
                                    contentDescription = "Refinar com IA",
                                    tint = Color(0xFF6366F1),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = if (isRefiningWithAi) "Refinando..." else "Refinar com IA ✨",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        modifier = Modifier.testTag("voice_refine_with_ai_chip")
                    )
                }
            }

            HorizontalDivider()

            // Intent Type Selector (4 short, clean destination chips that never truncate)
            Text(
                text = "Classificação Automática (toque se quiser alterar o destino):",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                VoiceIntentType.entries.forEach { type ->
                    val isSelected = selectedIntent == type
                    val chipBg = if (isSelected) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                    }
                    val chipBorder = if (isSelected) {
                        MaterialTheme.colorScheme.primary
                    } else {
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = chipBg,
                        modifier = Modifier
                            .weight(1f)
                            .border(
                                width = if (isSelected) 1.5.dp else 1.dp,
                                color = chipBorder,
                                shape = RoundedCornerShape(14.dp)
                            )
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { selectedIntent = type }
                            .testTag("voice_intent_chip_${type.name}")
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 4.dp, vertical = 8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = type.emoji,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = type.label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (isSelected) FontWeight.ExtraBold else FontWeight.SemiBold,
                                color = if (isSelected) {
                                    MaterialTheme.colorScheme.onPrimaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onSurfaceVariant
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Visible,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                }
            }

            // Dynamic Pre-filled Form based on detected/selected Intent
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    when (selectedIntent) {
                        VoiceIntentType.EXPENSE -> {
                            val isMultiExpense = expenseDrafts.size > 1
                            Text(
                                text = if (isMultiExpense) {
                                    "💸 ${expenseDrafts.size} Despesas Detectadas (revise cada item)"
                                } else {
                                    "💸 Revisar Nova Despesa Financeira"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )

                            expenseDrafts.forEachIndexed { idx, draft ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = if (isMultiExpense) {
                                        MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
                                    } else {
                                        Color.Transparent
                                    },
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Column(
                                        modifier = Modifier.padding(if (isMultiExpense) 10.dp else 0.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        if (isMultiExpense) {
                                            Row(
                                                modifier = Modifier.fillMaxWidth(),
                                                horizontalArrangement = Arrangement.SpaceBetween,
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Text(
                                                    text = "Lançamento #${idx + 1}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.ExtraBold,
                                                    color = MaterialTheme.colorScheme.primary
                                                )
                                                IconButton(
                                                    onClick = {
                                                        if (expenseDrafts.size > 1) {
                                                            expenseDrafts.removeAt(idx)
                                                        }
                                                    },
                                                    modifier = Modifier.size(28.dp)
                                                ) {
                                                    Icon(
                                                        imageVector = Icons.Default.DeleteOutline,
                                                        contentDescription = "Remover item",
                                                        tint = MaterialTheme.colorScheme.error,
                                                        modifier = Modifier.size(18.dp)
                                                    )
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = draft.title,
                                            onValueChange = { newTitle ->
                                                stopSpeechListening(forManualTyping = true)
                                                expenseDrafts[idx] = draft.copy(title = newTitle)
                                            },
                                            label = { Text("Descrição da Despesa") },
                                            singleLine = true,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .onFocusChanged {
                                                    if (it.isFocused) stopSpeechListening(forManualTyping = true)
                                                }
                                        )
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = draft.amountInput,
                                                onValueChange = { newAmt ->
                                                    stopSpeechListening(forManualTyping = true)
                                                    expenseDrafts[idx] = draft.copy(amountInput = newAmt)
                                                },
                                                label = { Text("Valor (R$)") },
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .onFocusChanged {
                                                        if (it.isFocused) stopSpeechListening(forManualTyping = true)
                                                    }
                                            )
                                            OutlinedTextField(
                                                value = draft.category,
                                                onValueChange = { newCat ->
                                                    stopSpeechListening(forManualTyping = true)
                                                    expenseDrafts[idx] = draft.copy(category = newCat)
                                                },
                                                label = { Text("Categoria") },
                                                singleLine = true,
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .onFocusChanged {
                                                        if (it.isFocused) stopSpeechListening(forManualTyping = true)
                                                    }
                                            )
                                        }
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .horizontalScroll(rememberScrollState())
                                                .padding(horizontal = 4.dp),
                                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            listOf(
                                                "Farmácia",
                                                "Alimentação",
                                                "Exames",
                                                "Consultas",
                                                "Moradia",
                                                "Transporte",
                                                "Lazer",
                                                "Outros"
                                            ).forEach { cat ->
                                                FilterChip(
                                                    selected = draft.category.equals(cat, ignoreCase = true),
                                                    onClick = {
                                                        expenseDrafts[idx] = draft.copy(category = cat)
                                                    },
                                                    label = { Text(cat) }
                                                )
                                            }
                                        }
                                    }
                                }
                            }

                            TextButton(
                                onClick = {
                                    stopSpeechListening(forManualTyping = true)
                                    expenseDrafts.add(
                                        EditableVoiceExpenseDraft(
                                            id = "exp_${expenseDrafts.size}_${System.nanoTime()}",
                                            title = "",
                                            amountInput = "",
                                            category = "Outros"
                                        )
                                    )
                                },
                                modifier = Modifier.testTag("btn_add_another_voice_expense")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Add,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Adicionar outro gasto nesta confirmação",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold
                                )
                            }

                            Text(
                                text = "Conta Bancária de saída:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableAccounts.forEach { acc ->
                                    FilterChip(
                                        selected = selectedAccountId == acc.id,
                                        onClick = { selectedAccountId = acc.id },
                                        label = { Text("${acc.iconEmoji} ${acc.name}") }
                                    )
                                }
                            }

                            // Optional switch (OFF by default): "Ainda vou pagar (agendar na Agenda)"
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.7f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = "Ainda vou pagar (agendar na Agenda)",
                                                style = MaterialTheme.typography.bodySmall,
                                                fontWeight = FontWeight.ExtraBold
                                            )
                                            Text(
                                                text = if (expenseIsPending) {
                                                    "Salva como conta pendente na Agenda sem debitar o saldo agora."
                                                } else {
                                                    "Gasto já realizado: debita apenas em Finanças (sem tarefa/alarme na Agenda)."
                                                },
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Switch(
                                            checked = expenseIsPending,
                                            onCheckedChange = { expenseIsPending = it },
                                            modifier = Modifier.testTag("switch_voice_expense_pending")
                                        )
                                    }

                                    AnimatedVisibility(visible = expenseIsPending) {
                                        val todayEpoch = remember { LocalDate.now().toEpochDay() }
                                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .horizontalScroll(rememberScrollState()),
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                FilterChip(
                                                    selected = expensePendingEpochDay == todayEpoch,
                                                    onClick = {
                                                        expensePendingEpochDay = todayEpoch
                                                        val nowHour = LocalTime.now().hour
                                                        if (expensePendingHour <= nowHour) {
                                                            expensePendingHour = (nowHour + 1).coerceIn(10, 21)
                                                            expensePendingMinute = 0
                                                        }
                                                    },
                                                    label = { Text("Hoje") }
                                                )
                                                FilterChip(
                                                    selected = expensePendingEpochDay == todayEpoch + 1L,
                                                    onClick = { expensePendingEpochDay = todayEpoch + 1L },
                                                    label = { Text("Amanhã") }
                                                )
                                                FilterChip(
                                                    selected = expensePendingHour == 10 && expensePendingMinute == 0,
                                                    onClick = {
                                                        expensePendingHour = 10
                                                        expensePendingMinute = 0
                                                    },
                                                    label = { Text("10:00") }
                                                )
                                                FilterChip(
                                                    selected = expensePendingHour == 14 && expensePendingMinute == 0,
                                                    onClick = {
                                                        expensePendingHour = 14
                                                        expensePendingMinute = 0
                                                    },
                                                    label = { Text("14:00") }
                                                )
                                                FilterChip(
                                                    selected = expensePendingHour == 18 && expensePendingMinute == 0,
                                                    onClick = {
                                                        expensePendingHour = 18
                                                        expensePendingMinute = 0
                                                    },
                                                    label = { Text("18:00") }
                                                )
                                            }
                                            Text(
                                                text = "Lembrete na Agenda: ${DateCalendarUtils.formatEpochDayPt(expensePendingEpochDay)} às ${String.format(Locale.US, "%02d:%02d", expensePendingHour, expensePendingMinute)}",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        VoiceIntentType.INCOME -> {
                            Text(
                                text = "💰 Revisar Nova Receita / Entrada Financeira",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color(0xFF0E7C5B)
                            )
                            OutlinedTextField(
                                value = incomeTitle,
                                onValueChange = {
                                    stopSpeechListening(forManualTyping = true)
                                    incomeTitle = it
                                },
                                label = { Text("Descrição da Receita") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged {
                                        if (it.isFocused) stopSpeechListening(forManualTyping = true)
                                    }
                                    .testTag("voice_income_title_input")
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                OutlinedTextField(
                                    value = incomeAmountInput,
                                    onValueChange = {
                                        stopSpeechListening(forManualTyping = true)
                                        incomeAmountInput = it
                                    },
                                    label = { Text("Valor Recebido (R$)") },
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .onFocusChanged {
                                            if (it.isFocused) stopSpeechListening(forManualTyping = true)
                                        }
                                        .testTag("voice_income_amount_input")
                                )
                                OutlinedTextField(
                                    value = incomeCategory,
                                    onValueChange = {
                                        stopSpeechListening(forManualTyping = true)
                                        incomeCategory = it
                                    },
                                    label = { Text("Categoria") },
                                    singleLine = true,
                                    modifier = Modifier
                                        .weight(1f)
                                        .onFocusChanged {
                                            if (it.isFocused) stopSpeechListening(forManualTyping = true)
                                        }
                                )
                            }

                            Text(
                                text = "Categoria de Receita:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                listOf("Salário", "Extra", "Vendas", "Reembolso", "Outros").forEach { cat ->
                                    FilterChip(
                                        selected = incomeCategory.equals(cat, ignoreCase = true),
                                        onClick = { incomeCategory = cat },
                                        label = { Text(cat) }
                                    )
                                }
                            }

                            Text(
                                text = "Conta Bancária de destino (onde o dinheiro entrou):",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState())
                                    .padding(horizontal = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                availableAccounts.forEach { acc ->
                                    FilterChip(
                                        selected = selectedAccountId == acc.id,
                                        onClick = { selectedAccountId = acc.id },
                                        label = { Text("${acc.iconEmoji} ${acc.name}") }
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Receita Fixa / Recorrente mensal",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Switch(
                                    checked = incomeIsRecurring,
                                    onCheckedChange = { incomeIsRecurring = it }
                                )
                            }
                        }

                        VoiceIntentType.TASK -> {
                            val todayEpoch = remember { LocalDate.now().toEpochDay() }
                            Text(
                                text = if (sendTaskToFamilyMural) "🛒 Adicionar ao Mural da Família / Lista de Compras" else "📅 Revisar Tarefa / Lembrete na Agenda",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "Enviar para o Mural / Lista de Compras",
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                Switch(
                                    checked = sendTaskToFamilyMural,
                                    onCheckedChange = { sendTaskToFamilyMural = it }
                                )
                            }
                            OutlinedTextField(
                                value = taskTitle,
                                onValueChange = {
                                    stopSpeechListening(forManualTyping = true)
                                    taskTitle = it
                                },
                                label = { Text(if (sendTaskToFamilyMural) "Itens (separe por 'e' ou vírgula)" else "Título da Tarefa") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged {
                                        if (it.isFocused) stopSpeechListening(forManualTyping = true)
                                    }
                            )
                            if (!sendTaskToFamilyMural) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = taskEpochDay == todayEpoch,
                                        onClick = { taskEpochDay = todayEpoch },
                                        label = { Text("Hoje", maxLines = 1, softWrap = false) }
                                    )
                                    FilterChip(
                                        selected = taskEpochDay == todayEpoch + 1L,
                                        onClick = { taskEpochDay = todayEpoch + 1L },
                                        label = { Text("Amanhã", maxLines = 1, softWrap = false) }
                                    )
                                    FilterChip(
                                        selected = taskHour == 10 && taskMinute == 0,
                                        onClick = {
                                            taskHour = 10
                                            taskMinute = 0
                                        },
                                        label = { Text("10:00", maxLines = 1, softWrap = false) }
                                    )
                                    FilterChip(
                                        selected = taskHour == 14 && taskMinute == 0,
                                        onClick = {
                                            taskHour = 14
                                            taskMinute = 0
                                        },
                                        label = { Text("14:00", maxLines = 1, softWrap = false) }
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = "Horário: ${String.format(Locale.US, "%02d:%02d", taskHour, taskMinute)} • Categoria: $taskCategory",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text("Essencial", style = MaterialTheme.typography.labelSmall)
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Switch(
                                            checked = taskIsEssential,
                                            onCheckedChange = { taskIsEssential = it }
                                        )
                                    }
                                }
                            }
                        }

                        VoiceIntentType.DIARY -> {
                            Text(
                                text = "📔 Revisar Entrada no Diário Privado",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "Humor detectado:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PrivateDiaryCatalog.moodOptions.forEach { mood ->
                                    val isSel = diaryMoodId == mood.id
                                    FilterChip(
                                        selected = isSel,
                                        onClick = { diaryMoodId = mood.id },
                                        label = { Text("${mood.emoji} ${mood.label}") }
                                    )
                                }
                            }
                            Text(
                                text = "Sintomas / Sensações detectadas:",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                PrivateDiaryCatalog.defaultSymptomTags.take(7).forEach { sym ->
                                    val isSel = diarySymptoms.contains(sym)
                                    FilterChip(
                                        selected = isSel,
                                        onClick = {
                                            if (isSel) diarySymptoms.remove(sym) else diarySymptoms.add(sym)
                                        },
                                        label = { Text(sym) }
                                    )
                                }
                            }
                            OutlinedTextField(
                                value = diaryFreeText,
                                onValueChange = {
                                    stopSpeechListening(forManualTyping = true)
                                    diaryFreeText = it
                                },
                                label = { Text("Relato no Diário") },
                                minLines = 2,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .onFocusChanged {
                                        if (it.isFocused) stopSpeechListening(forManualTyping = true)
                                    }
                            )
                        }
                    }

                    // Scope selector for Expense, Income & Task
                    if (selectedIntent != VoiceIntentType.DIARY) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Escopo:",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                            FilterChip(
                                selected = privacyScope == PrivacyScope.PERSONAL,
                                onClick = { privacyScope = PrivacyScope.PERSONAL },
                                label = { Text("👤 Individual") }
                            )
                            FilterChip(
                                selected = privacyScope == PrivacyScope.FAMILY,
                                onClick = { privacyScope = PrivacyScope.FAMILY },
                                label = { Text("👨‍👩‍👧 Familiar") }
                            )
                        }
                    }
                }
            }

            // Confirm & Save Button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        stopSpeechListening()
                        onDismiss()
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.weight(1f)
                ) {
                    Text("Cancelar")
                }

                Button(
                    onClick = {
                        stopSpeechListening()
                        val chosenAcc = availableAccounts.firstOrNull { it.id == selectedAccountId }
                            ?: availableAccounts.firstOrNull()
                        val accId = chosenAcc?.id.orEmpty()
                        val accName = chosenAcc?.name ?: "Conta Principal"

                        when (selectedIntent) {
                            VoiceIntentType.EXPENSE -> {
                                val itemsToSave = expenseDrafts.ifEmpty {
                                    listOf(
                                        EditableVoiceExpenseDraft(
                                            id = "exp_fallback",
                                            title = "Despesa por Voz",
                                            amountInput = "45.00",
                                            category = "Outros"
                                        )
                                    )
                                }
                                itemsToSave.forEach { draft ->
                                    val cleanTitle = draft.title.trim().ifBlank { "Despesa por Voz" }
                                    val amount = (draft.amountInput.replace(",", ".").toDoubleOrNull() ?: 45.0)
                                        .coerceAtLeast(0.01)
                                    val cleanCategory = draft.category.trim().ifBlank { "Outros" }
                                    if (expenseIsPending) {
                                        onSavePendingExpenseTask(
                                            cleanTitle,
                                            amount,
                                            cleanCategory,
                                            expensePendingEpochDay,
                                            expensePendingHour,
                                            expensePendingMinute,
                                            privacyScope,
                                            accName
                                        )
                                    } else {
                                        onSaveExpense(
                                            cleanTitle,
                                            amount,
                                            cleanCategory,
                                            privacyScope,
                                            accId,
                                            accName
                                        )
                                    }
                                }
                            }

                            VoiceIntentType.INCOME -> {
                                val amount = incomeAmountInput.replace(",", ".").toDoubleOrNull() ?: 100.0
                                onSaveIncome(
                                    incomeTitle.ifBlank { "Receita por Voz" },
                                    amount.coerceAtLeast(0.01),
                                    incomeCategory.ifBlank { "Salário" },
                                    privacyScope,
                                    accId,
                                    accName,
                                    incomeIsRecurring
                                )
                            }

                            VoiceIntentType.TASK -> {
                                if (sendTaskToFamilyMural) {
                                    val splitItems = taskTitle
                                        .split(Regex("(?i)(,|\\s+e\\s+)"))
                                        .map { it.trim() }
                                        .filter { it.isNotEmpty() }
                                        .ifEmpty { listOf(taskTitle.ifBlank { "Item de Compra" }) }
                                    onSaveMuralItems(splitItems, taskCategory.ifBlank { "Mercado" })
                                } else {
                                    onSaveTask(
                                        taskTitle.ifBlank { "Lembrete por Voz" },
                                        taskEpochDay,
                                        taskHour,
                                        taskMinute,
                                        taskCategory.ifBlank { "Família" },
                                        taskIsEssential,
                                        privacyScope
                                    )
                                }
                            }

                            VoiceIntentType.DIARY -> {
                                val now = LocalTime.now()
                                onSaveDiaryEntry(
                                    LocalDate.now().toEpochDay(),
                                    now.hour,
                                    now.minute,
                                    diaryMoodId,
                                    diarySymptoms.toList(),
                                    diaryFreeText.ifBlank { transcriptText }
                                )
                            }
                        }
                        onDismiss()
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1.4f)
                        .testTag("btn_confirm_save_voice_command")
                ) {
                    Icon(
                        imageVector = Icons.Default.Check,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    val saveBtnLabel = if (selectedIntent == VoiceIntentType.EXPENSE && expenseDrafts.size > 1) {
                        "Confirmar (${expenseDrafts.size})"
                    } else {
                        "Confirmar e Salvar"
                    }
                    Text(
                        text = saveBtnLabel,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }
    }
}

data class RefinedVoiceCommandResult(
    val detectedIntent: VoiceIntentType,
    val sendToShoppingListOrMural: Boolean,
    val privacyScope: String,
    val matchedAccountId: String,
    val expenseItems: List<ParsedVoiceExpenseItem>,
    val expenseIsPending: Boolean,
    val expensePendingEpochDay: Long,
    val expensePendingHour: Int,
    val expensePendingMinute: Int,
    val incomeTitle: String,
    val incomeAmountBrl: Double,
    val incomeCategory: String,
    val incomeIsRecurring: Boolean,
    val taskTitle: String,
    val taskEpochDay: Long,
    val taskHour: Int,
    val taskMinute: Int,
    val taskCategory: String,
    val taskIsEssential: Boolean,
    val diaryMoodId: String,
    val diarySymptoms: List<String>,
    val diaryFreeText: String,
    val modelUsed: String
)

/**
 * Refinamento opcional de frases longas ou multi-intenção no Comando de Voz
 * usando `GeminiTaskTier.COMPLEX` (`gemini-4-neon` + cascata).
 * Preserva o parser local instantâneo como padrão e garante que gastos já pagos debitem apenas em Finanças.
 */
object VoiceCommandAiRefiner {

    suspend fun refineTranscriptWithAi(
        context: Context,
        transcript: String,
        availableAccounts: List<BankAccount>,
        referenceEpochDay: Long = DateCalendarUtils.todayEpochDay(),
        apiKeyOverride: String? = null
    ): Result<RefinedVoiceCommandResult> = withContext(Dispatchers.IO) {
        runCatching {
            val cleanTranscript = transcript.trim()
            require(cleanTranscript.isNotEmpty()) { "Digite ou fale um comando antes de refinar." }

            val apiKey = (apiKeyOverride ?: runCatching {
                CustomizationRepository(context).getEffectiveGeminiApiKey()
            }.getOrDefault("")).trim()
            if (GeminiResilientClient.isPlaceholderOrBlankKey(apiKey)) {
                throw IllegalStateException(GeminiResilientClient.FRIENDLY_MISSING_KEY_MESSAGE_PT)
            }

            val baseline = VoiceCommandInterpreter.parseTranscript(cleanTranscript, referenceEpochDay)
            val todayBr = DateCalendarUtils.formatEpochDayPt(referenceEpochDay)
            val accountsList = availableAccounts.joinToString(", ") { "${it.name} (${it.institution})" }

            val prompt = """
                Você é o motor de NLU do aplicativo familiar Omni em português do Brasil (pt-BR).
                Data de referência hoje: $todayBr.
                Contas bancárias cadastradas: [$accountsList].

                Analise a frase falada pelo usuário:
                "$cleanTranscript"

                REGRA DE OURO CRÍTICA:
                - Se a pessoa fala de uma compra ou gasto JÁ REALIZADO (ex: "Comprei", "Gastei", "Paguei", "Custou", "Fiz uma compra"), classifique como "EXPENSE" com "expenseIsPending": false (debita APENAS em Finanças, sem criar tarefa duplicada na Agenda).
                - Só marque "expenseIsPending": true se for explicitamente uma conta futura a pagar ("preciso pagar amanhã", "boleto que vence dia...").
                - Se houver múltiplos gastos na mesma frase (ex: "23 na padaria e 45 no mercado"), separe todos na lista "expenseItems".

                Retorne EXCLUSIVAMENTE um objeto JSON válido (sem markdown) neste formato:
                {
                  "intent": "EXPENSE | INCOME | TASK | DIARY",
                  "sendToShoppingListOrMural": false,
                  "privacyScope": "PERSONAL | FAMILY",
                  "accountHint": "Nome do banco citado ou vazio",
                  "expenseIsPending": false,
                  "expenseItems": [
                    {
                      "title": "Descrição limpa",
                      "amountBrl": 25.00,
                      "category": "Alimentação | Supermercado | Farmácia | Moradia | Transporte | Lazer | Saúde | Outros"
                    }
                  ],
                  "incomeTitle": "Salário",
                  "incomeAmountBrl": 0.0,
                  "incomeCategory": "Salário | Extra | Vendas | Reembolso | Outros",
                  "incomeIsRecurring": false,
                  "taskTitle": "Título da tarefa ou itens separados por vírgula",
                  "taskDateBr": "$todayBr",
                  "taskHour": 10,
                  "taskMinute": 0,
                  "taskCategory": "Rotina | Contas | Família | Saúde | Mercado",
                  "taskIsEssential": true,
                  "diaryMoodId": "FOCUSED | HAPPY | CALM | TIRED | ANXIOUS",
                  "diarySymptoms": ["Sem dores"],
                  "diaryFreeText": "Relato para o diário"
                }
            """.trimIndent()

            val partsArray = JSONArray().put(JSONObject().put("text", prompt))
            val contentsArray = JSONArray().put(JSONObject().put("parts", partsArray))
            val generationConfig = JSONObject()
                .put("temperature", 0.1)
                .put("maxOutputTokens", GeminiResilientClient.MIN_OUTPUT_TOKENS)
                .put("responseMimeType", "application/json")
            val requestBody = JSONObject()
                .put("contents", contentsArray)
                .put("generationConfig", generationConfig)
                .toString()

            val httpResult = GeminiResilientClient.generateContent(
                apiKey = apiKey,
                requestJsonBody = requestBody,
                tier = GeminiTaskTier.COMPLEX
            )
            if (!httpResult.isSuccess) {
                throw IllegalStateException(httpResult.userFriendlyErrorMessage)
            }

            val rawText = GeminiResilientClient.extractResponseText(httpResult.responseBody)
            val cleanJson = rawText.replace("```json", "").replace("```", "").trim()
            val firstBrace = cleanJson.indexOf('{')
            val lastBrace = cleanJson.lastIndexOf('}')
            if (firstBrace < 0 || lastBrace <= firstBrace) {
                throw IllegalStateException("Não foi possível interpretar o refinamento da IA.")
            }
            val obj = JSONObject(cleanJson.substring(firstBrace, lastBrace + 1))

            val intentStr = obj.optString("intent", baseline.detectedIntent.name).uppercase(Locale.ROOT)
            val resolvedIntent = runCatching { VoiceIntentType.valueOf(intentStr) }
                .getOrDefault(baseline.detectedIntent)

            val accountHint = obj.optString("accountHint", baseline.detectedBankHint).trim()
            val matchedAccId = if (accountHint.isNotBlank()) {
                availableAccounts.firstOrNull { acc ->
                    acc.name.contains(accountHint, ignoreCase = true) ||
                        acc.institution.contains(accountHint, ignoreCase = true)
                }?.id.orEmpty()
            } else ""

            val aiExpenseItems = buildList {
                val arr = obj.optJSONArray("expenseItems") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val itemObj = arr.optJSONObject(i) ?: continue
                    val title = itemObj.optString("title", "").trim()
                    val amt = itemObj.optDouble("amountBrl", 0.0)
                    val cat = itemObj.optString("category", "Outros").trim().ifBlank { "Outros" }
                    if (title.isNotBlank() && amt > 0.0) {
                        add(ParsedVoiceExpenseItem(title = title, amountBrl = amt, category = cat))
                    }
                }
            }.ifEmpty { baseline.expenseItems }

            // Garante a regra: se a frase indica gasto já pago (baseline.expenseIsPending == false e não menciona vencimento futuro), mantém false
            val aiPending = obj.optBoolean("expenseIsPending", baseline.expenseIsPending)
            val finalExpenseIsPending = baseline.expenseIsPending && aiPending

            val taskDateBr = obj.optString("taskDateBr", "").trim()
            val taskEpoch = DateCalendarUtils.parseIsoOrBrDateToEpochDay(taskDateBr) ?: baseline.taskEpochDay

            val symptomsList = buildList {
                val arr = obj.optJSONArray("diarySymptoms") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val s = arr.optString(i, "").trim()
                    if (s.isNotBlank()) add(s)
                }
            }.ifEmpty { baseline.diarySymptoms }

            RefinedVoiceCommandResult(
                detectedIntent = resolvedIntent,
                sendToShoppingListOrMural = obj.optBoolean("sendToShoppingListOrMural", false),
                privacyScope = if (obj.optString("privacyScope", "").equals("FAMILY", ignoreCase = true)) {
                    PrivacyScope.FAMILY
                } else {
                    baseline.privacyScope
                },
                matchedAccountId = matchedAccId,
                expenseItems = aiExpenseItems,
                expenseIsPending = finalExpenseIsPending,
                expensePendingEpochDay = baseline.expensePendingEpochDay,
                expensePendingHour = baseline.expensePendingHour,
                expensePendingMinute = baseline.expensePendingMinute,
                incomeTitle = obj.optString("incomeTitle", baseline.incomeTitle).trim().ifBlank { baseline.incomeTitle },
                incomeAmountBrl = obj.optDouble("incomeAmountBrl", baseline.incomeAmountBrl).takeIf { it > 0.0 } ?: baseline.incomeAmountBrl,
                incomeCategory = obj.optString("incomeCategory", baseline.incomeCategory).trim().ifBlank { baseline.incomeCategory },
                incomeIsRecurring = obj.optBoolean("incomeIsRecurring", baseline.incomeIsRecurring),
                taskTitle = obj.optString("taskTitle", baseline.taskTitle).trim().ifBlank { baseline.taskTitle },
                taskEpochDay = taskEpoch,
                taskHour = obj.optInt("taskHour", baseline.taskHour).coerceIn(0, 23),
                taskMinute = obj.optInt("taskMinute", baseline.taskMinute).coerceIn(0, 59),
                taskCategory = obj.optString("taskCategory", baseline.taskCategory).trim().ifBlank { baseline.taskCategory },
                taskIsEssential = obj.optBoolean("taskIsEssential", baseline.taskIsEssential),
                diaryMoodId = obj.optString("diaryMoodId", baseline.diaryMoodId).trim().ifBlank { baseline.diaryMoodId },
                diarySymptoms = symptomsList,
                diaryFreeText = obj.optString("diaryFreeText", baseline.diaryFreeText).trim().ifBlank { baseline.diaryFreeText },
                modelUsed = httpResult.modelUsed
            )
        }
    }
}

