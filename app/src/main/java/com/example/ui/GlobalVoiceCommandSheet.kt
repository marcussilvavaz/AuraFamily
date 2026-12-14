package com.example.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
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
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import com.example.data.FamilyMuralItem
import com.example.data.GeminiResilientClient
import com.example.data.GeminiTaskTier
import com.example.data.OmniAssistantClassificationMode
import com.example.data.OmniAssistantDataSnapshot
import com.example.data.OmniAssistantSecondaryAction
import com.example.data.OmniUniversalAssistantEngine
import com.example.data.ParsedVoiceExpenseItem
import com.example.data.PrivacyScope
import com.example.data.PrivateDiaryCatalog
import com.example.data.ShoppingCategoryCatalog
import com.example.data.ShoppingDuplicateDetector
import com.example.data.VoiceCommandInterpreter
import com.example.data.VoiceIntentType
import com.example.data.VoiceSpeechToleranceHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
                "Permissão de microfone não concedida. Você ainda pode usar o Assistente Omni digitando no painel."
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
                contentDescription = "Toque para Criar ou Segure para Assistente de Voz",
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
    assistantSnapshot: OmniAssistantDataSnapshot = OmniAssistantDataSnapshot.buildFromAppState(
        referenceEpochDay = referenceEpochDay,
        bankAccounts = bankAccounts
    ),
    existingMuralItems: List<FamilyMuralItem> = emptyList(),
    onUndoLastAction: (() -> Unit)? = null,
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
    var keepListeningLoopActive by remember { mutableStateOf(false) }
    var isSheetDisposed by remember { mutableStateOf(false) }
    var voiceAccumulatedPrefix by remember { mutableStateOf("") }
    var currentUtterancePartial by remember { mutableStateOf("") }
    var consecutiveClientBusyErrors by remember { mutableIntStateOf(0) }
    var speechRestartJob by remember { mutableStateOf<Job?>(null) }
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
        mutableStateOf("Fale ou digite uma pergunta sobre seus dados ou um comando para criar.")
    }
    var transcriptText by remember { mutableStateOf("") }

    // Universal Assistant Classification Mode (QUESTION vs ACTION)
    var classificationMode by remember {
        mutableStateOf(OmniAssistantClassificationMode.ACTION)
    }
    var questionAnswerText by remember {
        mutableStateOf("")
    }
    var answerModelBadge by remember {
        mutableStateOf("Local Instantâneo")
    }
    var secondaryAction by remember {
        mutableStateOf(OmniAssistantSecondaryAction())
    }
    var lastSavedActionSummary by remember {
        mutableStateOf<String?>(null)
    }
    val conversationHistory = remember {
        mutableStateListOf<com.example.data.OmniAssistantConversationTurn>()
    }

    fun recordConversationTurn(userText: String, replyText: String) {
        val cleanUser = userText.trim()
        val cleanReply = replyText.trim()
        if (cleanUser.isBlank() || cleanReply.isBlank()) return
        val lastTurn = conversationHistory.lastOrNull()
        if (lastTurn != null && lastTurn.userText.equals(cleanUser, ignoreCase = true)) {
            conversationHistory[conversationHistory.lastIndex] = lastTurn.copy(assistantReply = cleanReply)
        } else {
            conversationHistory.add(
                com.example.data.OmniAssistantConversationTurn(
                    userText = cleanUser,
                    assistantReply = cleanReply,
                    mode = OmniAssistantClassificationMode.QUESTION
                )
            )
            while (conversationHistory.size > 6) {
                conversationHistory.removeAt(0)
            }
        }
    }

    // Native Android TTS (pt-BR) state
    var ttsEngine by remember { mutableStateOf<TextToSpeech?>(null) }
    var isTtsReady by remember { mutableStateOf(false) }
    var isTtsSpeaking by remember { mutableStateOf(false) }
    var ttsSpeedRate by remember { mutableFloatStateOf(1.0f) }
    var autoReadAnswerAloud by remember { mutableStateOf(false) }

    fun stopTtsSpeaking() {
        isTtsSpeaking = false
        runCatching {
            ttsEngine?.stop()
        }
    }

    fun speakAnswerAloud(textToSpeak: String) {
        val cleanText = textToSpeak.trim()
        if (cleanText.isBlank()) return
        val engine = ttsEngine
        if (engine == null || !isTtsReady) {
            recognizerStatusText = "Leitura em voz alta indisponível neste dispositivo. Confira a resposta em texto abaixo."
            isTtsSpeaking = false
            return
        }
        runCatching {
            engine.stop()
            engine.setSpeechRate(ttsSpeedRate)
            val utteranceId = "omni_tts_${System.nanoTime()}"
            val res = engine.speak(cleanText, TextToSpeech.QUEUE_FLUSH, null, utteranceId)
            isTtsSpeaking = (res == TextToSpeech.SUCCESS)
        }.onFailure {
            isTtsSpeaking = false
        }
    }

    DisposableEffect(context) {
        var createdTts: TextToSpeech? = null
        runCatching {
            createdTts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    runCatching {
                        val ptLocale = Locale.forLanguageTag("pt-BR")
                        val langRes = createdTts?.setLanguage(ptLocale)
                        isTtsReady = langRes != TextToSpeech.LANG_MISSING_DATA &&
                            langRes != TextToSpeech.LANG_NOT_SUPPORTED
                        createdTts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                            override fun onStart(utteranceId: String?) {
                                isTtsSpeaking = true
                            }

                            override fun onDone(utteranceId: String?) {
                                isTtsSpeaking = false
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onError(utteranceId: String?) {
                                isTtsSpeaking = false
                            }
                        })
                    }
                } else {
                    isTtsReady = false
                }
            }
            ttsEngine = createdTts
        }.onFailure {
            isTtsReady = false
        }

        onDispose {
            runCatching {
                createdTts?.stop()
                createdTts?.shutdown()
            }
            ttsEngine = null
            isTtsSpeaking = false
        }
    }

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
    var shoppingShortcutLocked by remember { mutableStateOf(false) }

    // Diary pre-filled states
    var diaryMoodId by remember { mutableStateOf("FOCUSED") }
    val diarySymptoms = remember { mutableStateListOf("Sem dores", "Boa disposição") }
    var diaryFreeText by remember { mutableStateOf("Hoje acordei bem disposto, sem dor de cabeça") }

    fun applyRefinedActionResult(refined: RefinedVoiceCommandResult) {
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
    }

    fun applyParsedTranscript(raw: String, triggerFastAiEvaluation: Boolean = false) {
        transcriptText = raw
        lastSavedActionSummary = null
        if (raw.isBlank()) {
            classificationMode = OmniAssistantClassificationMode.ACTION
            questionAnswerText = ""
            secondaryAction = OmniAssistantSecondaryAction()
            return
        }

        // 1) Instant local classification (Question vs Action, respecting short-term follow-up memory)
        val historySnapshot = conversationHistory.toList()
        val isQuestion = OmniUniversalAssistantEngine.isQuestionPhrase(raw, historySnapshot)
        if (isQuestion) {
            classificationMode = OmniAssistantClassificationMode.QUESTION
            val offlineAns = OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
                question = raw,
                snapshot = assistantSnapshot,
                conversationHistory = historySnapshot
            )
            questionAnswerText = offlineAns
            answerModelBadge = "Local Instantâneo"
            if (triggerFastAiEvaluation && !hasConfiguredGeminiKey) {
                recordConversationTurn(raw, offlineAns)
            }
            if (autoReadAnswerAloud && !triggerFastAiEvaluation) {
                speakAnswerAloud(offlineAns)
            }
        } else {
            classificationMode = OmniAssistantClassificationMode.ACTION
        }

        val lower = raw.lowercase(Locale.ROOT)
        val parsed = VoiceCommandInterpreter.parseTranscript(raw, referenceEpochDay)
        val hasNumericAmount = parsed.expenseAmountBrl > 0.0 ||
            Regex("""(?:r\$\s*)?\d{1,7}(?:[.,]\d{1,2})?\s*(?:reais|real|conto|pila)""").containsMatchIn(lower)
        val hasExplicitFinancialVerbWithAmount = hasNumericAmount &&
            (lower.contains("gastei") || lower.contains("paguei") || lower.contains("recebi") ||
                lower.contains("ganhei") || lower.contains("comprei por") || lower.contains("custou"))
        val isMuralShoppingCommand = (shoppingShortcutLocked && !isQuestion && !hasExplicitFinancialVerbWithAmount) ||
            lower.contains("lista de compras") ||
            lower.contains("mural da família") ||
            lower.contains("no mural") ||
            lower.contains("na lista do mercado") ||
            lower.contains("na lista") ||
            ((lower.startsWith("adicionar ") || lower.startsWith("adicione ") ||
                lower.startsWith("coloca ") || lower.startsWith("coloque ") || lower.startsWith("colocar ") ||
                lower.startsWith("incluir ") || lower.startsWith("inclui ") ||
                lower.startsWith("bota ") || lower.startsWith("botar ") ||
                lower.startsWith("comprar ") || lower.startsWith("preciso comprar ")) &&
                (!hasNumericAmount || lower.contains("compras") || lower.contains("mercado") || lower.contains("lista")))

        selectedIntent = if (isMuralShoppingCommand) VoiceIntentType.TASK else parsed.detectedIntent
        sendTaskToFamilyMural = isMuralShoppingCommand
        privacyScope = if (isMuralShoppingCommand) PrivacyScope.FAMILY else parsed.privacyScope

        secondaryAction = OmniUniversalAssistantEngine.extractMultiActionSecondary(
            rawTranscript = raw,
            primaryIsShopping = isMuralShoppingCommand,
            referenceEpochDay = referenceEpochDay
        )

        expenseDrafts.clear()
        val parsedItems = parsed.expenseItems.ifEmpty {
            listOf(
                ParsedVoiceExpenseItem(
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
            VoiceSpeechToleranceHelper.extractShoppingListItemsFromTranscript(raw)
                .ifBlank { parsed.taskTitle }
        } else {
            parsed.taskTitle
        }
        taskEpochDay = parsed.taskEpochDay
        taskHour = parsed.taskHour
        taskMinute = parsed.taskMinute
        taskCategory = if (isMuralShoppingCommand) ShoppingCategoryCatalog.MERCADO else parsed.taskCategory
        taskIsEssential = parsed.taskIsEssential

        diaryMoodId = parsed.diaryMoodId
        diarySymptoms.clear()
        diarySymptoms.addAll(parsed.diarySymptoms)
        diaryFreeText = parsed.diaryFreeText

        // 2) Optional fast AI evaluation via GeminiTaskTier.FAST (gemini-4-hydrogen + cascade) on final utterance or chip tap
        if (triggerFastAiEvaluation && hasConfiguredGeminiKey) {
            isRefiningWithAi = true
            recognizerStatusText = "✨ Assistente Omni analisando com IA rápida (Hydrogen)..."
            coroutineScope.launch {
                val eval = OmniUniversalAssistantEngine.evaluateUniversalInput(
                    context = context,
                    transcript = raw,
                    snapshot = assistantSnapshot,
                    availableAccounts = availableAccounts,
                    referenceEpochDay = referenceEpochDay,
                    conversationHistory = historySnapshot
                )
                isRefiningWithAi = false
                classificationMode = eval.mode
                answerModelBadge = eval.modelUsed
                if (eval.mode == OmniAssistantClassificationMode.QUESTION) {
                    questionAnswerText = eval.questionAnswerPt
                    recordConversationTurn(raw, eval.questionAnswerPt)
                    recognizerStatusText = "💬 Resposta pronta (${eval.modelUsed})!"
                    if (autoReadAnswerAloud) {
                        speakAnswerAloud(eval.questionAnswerPt)
                    }
                } else {
                    eval.primaryAction?.let { applyRefinedActionResult(it) }
                    if (eval.secondaryAction.hasAnySecondaryAction) {
                        secondaryAction = eval.secondaryAction
                    }
                    recognizerStatusText = "✅ Ação identificada (${eval.modelUsed})! Revise e confirme."
                }
            }
        } else if (triggerFastAiEvaluation && isQuestion && autoReadAnswerAloud) {
            speakAnswerAloud(questionAnswerText)
        }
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
        val wasListening = isListening || keepListeningLoopActive
        speechRestartJob?.cancel()
        speechRestartJob = null
        keepListeningLoopActive = false
        if (forManualTyping) {
            isManualTypingActive = true
        }
        isListening = false
        if (currentUtterancePartial.isNotBlank()) {
            val merged = VoiceSpeechToleranceHelper.mergeSpeechSegment(
                voiceAccumulatedPrefix,
                currentUtterancePartial
            )
            voiceAccumulatedPrefix = merged
            currentUtterancePartial = ""
            if (merged.isNotBlank() && merged != transcriptText) {
                applyParsedTranscript(merged, triggerFastAiEvaluation = false)
            }
        }
        runCatching {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        }
        if (forManualTyping && wasListening) {
            recognizerStatusText = "⌨️ Escuta pausada para digitação manual."
        }
    }

    fun launchRecognizerAttempt() {
        if (isSheetDisposed || isManualTypingActive || !keepListeningLoopActive) {
            isListening = false
            return
        }
        val recognizer = speechRecognizer
        if (recognizer == null) {
            keepListeningLoopActive = false
            isListening = false
            recognizerStatusText = "Serviço de voz nativo indisponível neste dispositivo. Digite ou use as sugestões abaixo."
            return
        }

        runCatching {
            val intent = VoiceSpeechToleranceHelper.applyTolerantSpeechExtras(
                intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH),
                maxResults = 3
            )
            isListening = true
            recognizer.startListening(intent)
        }.onFailure {
            keepListeningLoopActive = false
            isListening = false
            recognizerStatusText = "Não foi possível iniciar a captura de áudio. Use o campo abaixo."
        }
    }

    fun startSpeechListening(resetAccumulatedText: Boolean = false) {
        // Sempre interrompe qualquer fala TTS ativa ao tocar no microfone novamente
        stopTtsSpeaking()
        speechRestartJob?.cancel()
        speechRestartJob = null

        val hasPerm = ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED

        if (!hasPerm) {
            keepListeningLoopActive = false
            recognizerStatusText = "Permissão de áudio pendente. Digite ou toque em uma sugestão abaixo."
            return
        }

        if (speechRecognizer == null) {
            keepListeningLoopActive = false
            recognizerStatusText = "Serviço de voz nativo indisponível neste dispositivo. Digite ou use as sugestões abaixo."
            return
        }

        if (resetAccumulatedText ||
            (classificationMode == OmniAssistantClassificationMode.QUESTION && transcriptText.isNotBlank())
        ) {
            voiceAccumulatedPrefix = ""
            currentUtterancePartial = ""
            if (resetAccumulatedText) {
                applyParsedTranscript("")
            }
        } else if (voiceAccumulatedPrefix.isBlank() && transcriptText.isNotBlank()) {
            voiceAccumulatedPrefix = transcriptText.trim()
        }

        consecutiveClientBusyErrors = 0
        isManualTypingActive = false
        keepListeningLoopActive = true
        recognizerStatusText = if (voiceAccumulatedPrefix.isNotBlank()) {
            "🎙️ Continuando escuta... pode falar o restante."
        } else {
            "🎙️ Ouvindo... Pergunte algo ou diga o que deseja registrar."
        }
        launchRecognizerAttempt()
    }

    fun activateShoppingListShortcut() {
        stopSpeechListening(forManualTyping = true)
        stopTtsSpeaking()
        shoppingShortcutLocked = true
        classificationMode = OmniAssistantClassificationMode.ACTION
        selectedIntent = VoiceIntentType.TASK
        sendTaskToFamilyMural = true
        privacyScope = PrivacyScope.FAMILY
        taskCategory = ShoppingCategoryCatalog.MERCADO
        val existingLower = transcriptText.trim().lowercase(Locale.ROOT)
        val wasQuestionOrGreeting = OmniUniversalAssistantEngine.isQuestionPhrase(transcriptText) ||
            existingLower.startsWith("quanto ") || existingLower.startsWith("qual ")
        val extracted = if (transcriptText.isNotBlank() && !wasQuestionOrGreeting) {
            VoiceSpeechToleranceHelper.extractShoppingListItemsFromTranscript(transcriptText)
        } else {
            ""
        }
        if (wasQuestionOrGreeting) {
            transcriptText = ""
            voiceAccumulatedPrefix = ""
            currentUtterancePartial = ""
            questionAnswerText = ""
        }
        taskTitle = extracted
        recognizerStatusText = if (extracted.isNotBlank()) {
            "🛒 Lista de Compras pronta! Revise os itens ou toque em Confirmar e Salvar."
        } else {
            "🛒 Atalho Lista de Compras ativo! Digite os itens abaixo ou toque no microfone para ditar."
        }
    }

    DisposableEffect(speechRecognizer) {
        val listener = object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (isManualTypingActive || isSheetDisposed || !keepListeningLoopActive) return
                isListening = true
                consecutiveClientBusyErrors = 0
                recognizerStatusText = if (voiceAccumulatedPrefix.isNotBlank()) {
                    "🎙️ Pode continuar falando... (mantendo o que já foi dito)"
                } else {
                    "🎙️ Microfone pronto! Fale no seu tempo ou faça uma pergunta..."
                }
            }

            override fun onBeginningOfSpeech() {
                if (isManualTypingActive || isSheetDisposed || !keepListeningLoopActive) return
                isListening = true
                consecutiveClientBusyErrors = 0
                recognizerStatusText = "🎙️ Capturando sua voz..."
            }

            override fun onRmsChanged(rmsdB: Float) {}
            override fun onBufferReceived(buffer: ByteArray?) {}

            override fun onEndOfSpeech() {
                if (isManualTypingActive || isSheetDisposed) {
                    isListening = false
                    return
                }
                recognizerStatusText = "Interpretando sua fala..."
            }

            override fun onError(error: Int) {
                // Preserva qualquer texto parcial capturado antes de tratar erro ou reiniciar
                if (currentUtterancePartial.isNotBlank()) {
                    val mergedPartial = VoiceSpeechToleranceHelper.mergeSpeechSegment(
                        voiceAccumulatedPrefix,
                        currentUtterancePartial
                    )
                    voiceAccumulatedPrefix = mergedPartial
                    currentUtterancePartial = ""
                    if (mergedPartial.isNotBlank()) {
                        applyParsedTranscript(mergedPartial, triggerFastAiEvaluation = false)
                    }
                }

                val decision = VoiceSpeechToleranceHelper.decideOnSpeechError(
                    errorCode = error,
                    keepListeningLoopActive = keepListeningLoopActive,
                    isManualTypingActive = isManualTypingActive,
                    isDisposed = isSheetDisposed,
                    consecutiveClientBusyErrors = consecutiveClientBusyErrors,
                    capturedTextSoFar = voiceAccumulatedPrefix.ifBlank { transcriptText }
                )
                consecutiveClientBusyErrors = decision.newConsecutiveClientBusyCount
                recognizerStatusText = decision.friendlyStatusPt

                if (decision.shouldRetry) {
                    isListening = true
                    runCatching { speechRecognizer?.cancel() }
                    speechRestartJob?.cancel()
                    speechRestartJob = coroutineScope.launch {
                        delay(decision.retryDelayMs)
                        if (keepListeningLoopActive && !isManualTypingActive && !isSheetDisposed) {
                            launchRecognizerAttempt()
                        } else {
                            isListening = false
                        }
                    }
                } else {
                    keepListeningLoopActive = false
                    isListening = false
                }
            }

            override fun onResults(results: Bundle?) {
                if (isManualTypingActive || isSheetDisposed) {
                    keepListeningLoopActive = false
                    isListening = false
                    return
                }
                keepListeningLoopActive = false
                isListening = false
                consecutiveClientBusyErrors = 0

                val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                val best = matches?.firstOrNull().orEmpty().trim()
                val effectiveUtterance = best.ifBlank { currentUtterancePartial.trim() }
                currentUtterancePartial = ""

                if (effectiveUtterance.isNotBlank()) {
                    val accumulated = VoiceSpeechToleranceHelper.mergeSpeechSegment(
                        voiceAccumulatedPrefix,
                        effectiveUtterance
                    )
                    voiceAccumulatedPrefix = accumulated
                    applyParsedTranscript(accumulated, triggerFastAiEvaluation = true)
                    if (!hasConfiguredGeminiKey) {
                        recognizerStatusText = if (classificationMode == OmniAssistantClassificationMode.QUESTION) {
                            "💬 Pergunta respondida com os dados do app!"
                        } else {
                            "✅ Comando interpretado! Revise e toque em Salvar (ou toque no microfone para acrescentar mais)."
                        }
                    }
                } else if (voiceAccumulatedPrefix.isNotBlank()) {
                    applyParsedTranscript(voiceAccumulatedPrefix, triggerFastAiEvaluation = true)
                    recognizerStatusText = "✅ Mantive sua fala anterior. Revise e confirme ou toque para continuar."
                } else {
                    recognizerStatusText = "Nenhuma fala detectada. Tente novamente ou digite no campo abaixo."
                }
            }

            override fun onPartialResults(partialResults: Bundle?) {
                if (isManualTypingActive || isSheetDisposed || !isListening) return
                val partial = partialResults
                    ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    ?.firstOrNull()
                    .orEmpty()
                    .trim()
                if (partial.isNotBlank()) {
                    currentUtterancePartial = partial
                    val accumulatedPartial = VoiceSpeechToleranceHelper.mergeSpeechSegment(
                        voiceAccumulatedPrefix,
                        partial
                    )
                    applyParsedTranscript(accumulatedPartial, triggerFastAiEvaluation = false)
                }
            }

            override fun onEvent(eventType: Int, params: Bundle?) {}
        }

        speechRecognizer?.setRecognitionListener(listener)
        if (startListeningImmediately) {
            startSpeechListening(resetAccumulatedText = true)
        }

        onDispose {
            isSheetDisposed = true
            keepListeningLoopActive = false
            speechRestartJob?.cancel()
            speechRestartJob = null
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = {
            stopSpeechListening()
            stopTtsSpeaking()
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
                            text = "🎙️ Assistente & Voz Omni",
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
                                    stopTtsSpeaking()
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
                        contentDescription = if (isListening) "Parar escuta" else "Falar com o Assistente",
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
                    stopTtsSpeaking()
                    onDismiss()
                    onOpenGuide(cat)
                }
            )

            // Quick feedback + Undo banner right after saving an action
            AnimatedVisibility(visible = lastSavedActionSummary != null) {
                lastSavedActionSummary?.let { savedMsg ->
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = Color(0xFF0E7C5B).copy(alpha = 0.14f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("voice_saved_undo_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = Color(0xFF0E7C5B),
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = savedMsg,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.weight(1f)
                            )
                            if (onUndoLastAction != null) {
                                TextButton(
                                    onClick = {
                                        onUndoLastAction()
                                        lastSavedActionSummary = null
                                        recognizerStatusText = "↩️ Ação desfeita! Você pode ajustar ou falar outro comando."
                                    },
                                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                    modifier = Modifier.testTag("btn_voice_undo_last_action")
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Undo,
                                        contentDescription = "Desfazer",
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Desfazer", fontWeight = FontWeight.ExtraBold)
                                }
                            }
                            TextButton(
                                onClick = {
                                    stopSpeechListening()
                                    stopTtsSpeaking()
                                    onDismiss()
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("btn_voice_done_after_save")
                            ) {
                                Text("Fechar", fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // 4 Quick Shortcuts & Suggestions (always accessible at the top, including Lista de Compras)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Atalhos rápidos (toque para perguntar ou abrir):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .testTag("voice_empty_suggestions_row"),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val shoppingShortcutSelected = classificationMode == OmniAssistantClassificationMode.ACTION &&
                        selectedIntent == VoiceIntentType.TASK &&
                        sendTaskToFamilyMural
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (shoppingShortcutSelected) {
                            MaterialTheme.colorScheme.primaryContainer
                        } else {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { activateShoppingListShortcut() }
                            .testTag("voice_empty_chip_add_item")
                    ) {
                        Text(
                            text = "🛒 Lista de compras",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = if (shoppingShortcutSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSecondaryContainer
                            },
                            modifier = Modifier
                                .padding(horizontal = 12.dp, vertical = 7.dp)
                                .testTag("voice_shortcut_shopping_list_chip")
                        )
                    }

                    val quickQuestionChips = listOf(
                        Triple("Gastos de hoje", "Quanto eu gastei hoje?", "voice_empty_chip_today_expenses"),
                        Triple("Saldo livre", "Qual meu saldo livre?", "voice_empty_chip_free_balance"),
                        Triple("O que tem hoje?", "O que tem na agenda hoje?", "voice_empty_chip_today_agenda")
                    )
                    quickQuestionChips.forEachIndexed { idx, (chipLabel, phrase, tag) ->
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f),
                            modifier = Modifier
                                .clip(RoundedCornerShape(50))
                                .clickable {
                                    stopSpeechListening(forManualTyping = true)
                                    shoppingShortcutLocked = false
                                    voiceAccumulatedPrefix = phrase
                                    currentUtterancePartial = ""
                                    applyParsedTranscript(phrase, triggerFastAiEvaluation = true)
                                }
                                .testTag(tag)
                        ) {
                            Text(
                                text = chipLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 7.dp)
                                    .testTag("voice_sample_chip_$idx")
                            )
                        }
                    }
                }
            }

            // Universal Input Field (Questions or Commands in a single box)
            OutlinedTextField(
                value = transcriptText,
                onValueChange = {
                    voiceAccumulatedPrefix = it
                    currentUtterancePartial = ""
                    stopSpeechListening(forManualTyping = true)
                    applyParsedTranscript(it, triggerFastAiEvaluation = false)
                },
                label = { Text("Pergunte ou fale um comando (pt-BR)") },
                placeholder = { Text("Ex.: \"Quanto gastei hoje?\" ou \"Gastei 30 reais na padaria\"") },
                trailingIcon = {
                    if (transcriptText.isNotBlank()) {
                        TextButton(
                            onClick = {
                                stopTtsSpeaking()
                                shoppingShortcutLocked = false
                                voiceAccumulatedPrefix = ""
                                currentUtterancePartial = ""
                                applyParsedTranscript("")
                            },
                            contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp)
                        ) {
                            Text("Limpar", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                },
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { focusState ->
                        if (focusState.isFocused) {
                            stopSpeechListening(forManualTyping = true)
                        }
                    }
                    .testTag("input_voice_transcript")
            )

            // Automatic Mode Switcher + "Analisar com IA ✨" button when there is text
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    FilterChip(
                        selected = classificationMode == OmniAssistantClassificationMode.QUESTION,
                        onClick = {
                            classificationMode = OmniAssistantClassificationMode.QUESTION
                            if (questionAnswerText.isBlank() && transcriptText.isNotBlank()) {
                                questionAnswerText = OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
                                    transcriptText,
                                    assistantSnapshot
                                )
                            }
                        },
                        label = { Text("💬 Resposta", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("voice_mode_chip_QUESTION")
                    )
                    FilterChip(
                        selected = classificationMode == OmniAssistantClassificationMode.ACTION,
                        onClick = {
                            stopTtsSpeaking()
                            classificationMode = OmniAssistantClassificationMode.ACTION
                        },
                        label = { Text("⚡ Ação", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("voice_mode_chip_ACTION")
                    )
                }

                if (transcriptText.isNotBlank() && hasConfiguredGeminiKey) {
                    AssistChip(
                        onClick = {
                            if (isRefiningWithAi) return@AssistChip
                            stopSpeechListening(forManualTyping = true)
                            applyParsedTranscript(transcriptText, triggerFastAiEvaluation = true)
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
                                    contentDescription = "Analisar com IA",
                                    tint = Color(0xFF6366F1),
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        },
                        label = {
                            Text(
                                text = if (isRefiningWithAi) "Analisando..." else "Analisar com IA ✨",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold
                            )
                        },
                        modifier = Modifier.testTag("voice_refine_with_ai_chip")
                    )
                }
            }

            HorizontalDivider()

            // =========================================================================
            // MODE A: QUESTION ANSWER BOX + NATIVE TTS (pt-BR)
            // =========================================================================
            if (classificationMode == OmniAssistantClassificationMode.QUESTION) {
                val displayedAnswer = questionAnswerText.ifBlank {
                    OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
                        question = transcriptText.ifBlank { "Resumo de hoje" },
                        snapshot = assistantSnapshot,
                        conversationHistory = conversationHistory.toList()
                    )
                }

                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.38f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(18.dp)
                        )
                        .testTag("omni_assistant_answer_card")
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "✨ Resposta do Assistente Omni",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.75f)
                            ) {
                                Text(
                                    text = answerModelBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }

                        Text(
                            text = displayedAnswer,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("omni_assistant_answer_text")
                        )

                        if (conversationHistory.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "💬 Contexto ativo (${conversationHistory.size}) — pode continuar com \"E só em...?\"",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                TextButton(
                                    onClick = { conversationHistory.clear() },
                                    contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                    modifier = Modifier.testTag("btn_clear_assistant_context")
                                ) {
                                    Text(
                                        text = "Nova conversa",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        // TTS Controls Row: Ouvir / Parar + Speed 1.0x/1.25x + Quick Microphone in sequence
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Button(
                                    onClick = {
                                        if (isTtsSpeaking) {
                                            stopTtsSpeaking()
                                        } else {
                                            speakAnswerAloud(displayedAnswer)
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("btn_tts_listen_stop")
                                ) {
                                    Icon(
                                        imageVector = if (isTtsSpeaking) Icons.Default.Stop else Icons.AutoMirrored.Filled.VolumeUp,
                                        contentDescription = if (isTtsSpeaking) "Parar leitura" else "Ouvir resposta",
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(
                                        text = if (isTtsSpeaking) "Parar" else "Ouvir",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }

                                OutlinedButton(
                                    onClick = {
                                        ttsSpeedRate = if (ttsSpeedRate == 1.0f) 1.25f else 1.0f
                                        if (isTtsSpeaking) {
                                            speakAnswerAloud(displayedAnswer)
                                        }
                                    },
                                    shape = RoundedCornerShape(50),
                                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                                    modifier = Modifier
                                        .height(36.dp)
                                        .testTag("btn_tts_speed_toggle")
                                ) {
                                    Text(
                                        text = if (ttsSpeedRate == 1.0f) "1.0x" else "1.25x",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }

                            // Quick microphone button inside the answer box to speak next question/command
                            OutlinedButton(
                                onClick = {
                                    stopTtsSpeaking()
                                    startSpeechListening(resetAccumulatedText = true)
                                },
                                shape = RoundedCornerShape(50),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                modifier = Modifier
                                    .height(36.dp)
                                    .testTag("btn_answer_card_quick_mic")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Mic,
                                    contentDescription = "Falar outra pergunta ou comando",
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text(
                                    text = "Falar outra",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }

                        // Discrete optional switch: "Ler resposta em voz alta" (OFF by default)
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Ler resposta em voz alta automaticamente",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Switch(
                                checked = autoReadAnswerAloud,
                                onCheckedChange = { enabled ->
                                    autoReadAnswerAloud = enabled
                                    if (enabled && displayedAnswer.isNotBlank()) {
                                        speakAnswerAloud(displayedAnswer)
                                    } else if (!enabled) {
                                        stopTtsSpeaking()
                                    }
                                },
                                modifier = Modifier.testTag("switch_tts_auto_read")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    OutlinedButton(
                        onClick = {
                            stopSpeechListening()
                            stopTtsSpeaking()
                            onDismiss()
                        },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("Fechar")
                    }
                }
            } else {
                // =========================================================================
                // MODE B: ACTION CONFIRMATION CARD(S) + MULTI-ACTION + DUPLICATE CHECK
                // =========================================================================
                Text(
                    text = "Classificação da Ação (toque se quiser alterar o destino):",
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
                                .clickable {
                                    if (type != VoiceIntentType.TASK) {
                                        shoppingShortcutLocked = false
                                    }
                                    selectedIntent = type
                                }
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
                                    text = if (sendTaskToFamilyMural) "🛒 Adicionar à Lista de Compras (Compras & Casa)" else "📅 Revisar Tarefa / Lembrete na Agenda",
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
                                        text = "Enviar para a Lista de Compras",
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Switch(
                                        checked = sendTaskToFamilyMural,
                                        onCheckedChange = {
                                            sendTaskToFamilyMural = it
                                            shoppingShortcutLocked = it
                                        }
                                    )
                                }
                                OutlinedTextField(
                                    value = taskTitle,
                                    onValueChange = {
                                        stopSpeechListening(forManualTyping = true)
                                        taskTitle = it
                                    },
                                    label = { Text(if (sendTaskToFamilyMural) "Itens (separe por 'e' ou vírgula)" else "Título da Tarefa") },
                                    placeholder = if (sendTaskToFamilyMural) {
                                        { Text("Ex.: Leite, pão e café") }
                                    } else null,
                                    singleLine = true,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .onFocusChanged {
                                            if (it.isFocused) stopSpeechListening(forManualTyping = true)
                                        }
                                        .testTag("voice_task_or_shopping_title_input")
                                )

                                // Inline duplicate preview when adding to Shopping List
                                if (sendTaskToFamilyMural && existingMuralItems.isNotEmpty()) {
                                    val candidateList = remember(taskTitle) {
                                        taskTitle
                                            .split(Regex("(?i)(,|\\s+e\\s+)"))
                                            .map { it.trim() }
                                            .filter { it.isNotEmpty() }
                                    }
                                    val batchPartition = remember(candidateList, existingMuralItems) {
                                        ShoppingDuplicateDetector.partitionTitles(candidateList, existingMuralItems)
                                    }
                                    if (batchPartition.duplicateCandidates.isNotEmpty()) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = Color(0xFFF59E0B).copy(alpha = 0.14f),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .testTag("voice_shopping_duplicate_warning_badge")
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(10.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Default.WarningAmber,
                                                    contentDescription = null,
                                                    tint = Color(0xFFF59E0B),
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                val dupSummary = batchPartition.duplicateCandidates.joinToString("; ") { dup ->
                                                    ShoppingDuplicateDetector.formatExistingItemSummaryPt(dup.existingItem)
                                                }
                                                val nonDupNote = if (batchPartition.nonDuplicateItems.isNotEmpty()) {
                                                    " Os demais itens (${batchPartition.nonDuplicateItems.joinToString(", ") { it.first }}) serão adicionados normalmente e você poderá escolher se duplica o repetido."
                                                } else {
                                                    " Ao confirmar, você poderá escolher entre adicionar mesmo assim ou não adicionar."
                                                }
                                                Text(
                                                    text = "Item já na lista: $dupSummary.$nonDupNote",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurface
                                                )
                                            }
                                        }
                                    }
                                }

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

                        // Multi-action secondary card when the user combined multiple intentions in the same phrase
                        if (secondaryAction.hasAnySecondaryAction) {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("multi_action_secondary_card")
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "✨ Ação extra detectada na mesma fala:",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (secondaryAction.shoppingItemsToAdd.isNotEmpty()) {
                                        Text(
                                            text = "🛒 Lista de Compras: ${secondaryAction.shoppingItemsToAdd.joinToString(", ")}",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                    secondaryAction.extraTasksToSave.forEach { extraTask ->
                                        Text(
                                            text = "📅 Agenda: ${extraTask.title} (${DateCalendarUtils.formatEpochDayPt(extraTask.epochDay)})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }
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
                            stopTtsSpeaking()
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
                            stopTtsSpeaking()
                            val chosenAcc = availableAccounts.firstOrNull { it.id == selectedAccountId }
                                ?: availableAccounts.firstOrNull()
                            val accId = chosenAcc?.id.orEmpty()
                            val accName = chosenAcc?.name ?: "Conta Principal"

                            var savedDescription = ""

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
                                    savedDescription = if (itemsToSave.size > 1) {
                                        "${itemsToSave.size} despesas salvas em $accName"
                                    } else {
                                        "Despesa salva: ${itemsToSave.first().title.ifBlank { "Despesa" }}"
                                    }
                                }

                                VoiceIntentType.INCOME -> {
                                    val amount = incomeAmountInput.replace(",", ".").toDoubleOrNull() ?: 100.0
                                    val cleanIncomeTitle = incomeTitle.ifBlank { "Receita por Voz" }
                                    onSaveIncome(
                                        cleanIncomeTitle,
                                        amount.coerceAtLeast(0.01),
                                        incomeCategory.ifBlank { "Salário" },
                                        privacyScope,
                                        accId,
                                        accName,
                                        incomeIsRecurring
                                    )
                                    savedDescription = "Receita salva: $cleanIncomeTitle"
                                }

                                VoiceIntentType.TASK -> {
                                    if (sendTaskToFamilyMural) {
                                        val splitItems = taskTitle
                                            .split(Regex("(?i)(,|\\s+e\\s+)"))
                                            .map { it.trim() }
                                            .filter { it.isNotEmpty() }
                                        if (splitItems.isEmpty()) {
                                            recognizerStatusText = "Digite ou fale pelo menos um item para adicionar à Lista de Compras."
                                            return@Button
                                        }
                                        onSaveMuralItems(splitItems, taskCategory.ifBlank { ShoppingCategoryCatalog.MERCADO })
                                        savedDescription = "Lista de Compras: ${splitItems.joinToString(", ")}"
                                    } else {
                                        val cleanTaskTitle = taskTitle.ifBlank { "Lembrete por Voz" }
                                        onSaveTask(
                                            cleanTaskTitle,
                                            taskEpochDay,
                                            taskHour,
                                            taskMinute,
                                            taskCategory.ifBlank { "Família" },
                                            taskIsEssential,
                                            privacyScope
                                        )
                                        savedDescription = "Tarefa agendada: $cleanTaskTitle"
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
                                    savedDescription = "Nota salva no Diário Privado"
                                }
                            }

                            // Execute secondary multi-actions if present in the same phrase
                            if (secondaryAction.shoppingItemsToAdd.isNotEmpty() &&
                                !(selectedIntent == VoiceIntentType.TASK && sendTaskToFamilyMural)
                            ) {
                                onSaveMuralItems(
                                    secondaryAction.shoppingItemsToAdd,
                                    secondaryAction.shoppingCategory
                                )
                                savedDescription += " + ${secondaryAction.shoppingItemsToAdd.size} item(ns) na Lista"
                            }
                            if (secondaryAction.extraTasksToSave.isNotEmpty()) {
                                secondaryAction.extraTasksToSave.forEach { extraTask ->
                                    onSaveTask(
                                        extraTask.title,
                                        extraTask.epochDay,
                                        extraTask.hour,
                                        extraTask.minute,
                                        extraTask.category,
                                        extraTask.isEssential,
                                        privacyScope
                                    )
                                }
                                savedDescription += " + tarefa na Agenda"
                            }

                            lastSavedActionSummary = "✅ $savedDescription"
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
 * Refinamento de comandos por voz utilizando `GeminiTaskTier.FAST` (`gemini-4-hydrogen` + cascata).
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
                tier = GeminiTaskTier.FAST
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
