package com.example.data

import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.example.ui.RefinedVoiceCommandResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.util.Locale

enum class OmniAssistantClassificationMode {
    ACTION,
    QUESTION
}

data class OmniAssistantTaskDraft(
    val title: String,
    val epochDay: Long,
    val hour: Int = 10,
    val minute: Int = 0,
    val category: String = "Rotina",
    val isEssential: Boolean = true
)

data class OmniAssistantSecondaryAction(
    val shoppingItemsToAdd: List<String> = emptyList(),
    val shoppingCategory: String = ShoppingCategoryCatalog.MERCADO,
    val extraTasksToSave: List<OmniAssistantTaskDraft> = emptyList()
) {
    val hasAnySecondaryAction: Boolean
        get() = shoppingItemsToAdd.isNotEmpty() || extraTasksToSave.isNotEmpty()
}

data class OmniAssistantConversationTurn(
    val userText: String,
    val assistantReply: String,
    val mode: OmniAssistantClassificationMode = OmniAssistantClassificationMode.QUESTION
)

data class OmniAssistantEvaluation(
    val mode: OmniAssistantClassificationMode,
    val questionAnswerPt: String = "",
    val modelUsed: String = "Local Instantâneo",
    val primaryAction: RefinedVoiceCommandResult? = null,
    val secondaryAction: OmniAssistantSecondaryAction = OmniAssistantSecondaryAction()
)

/**
 * Snapshot enxuto e 100% seguro em memória para o Assistente Omni responder perguntas
 * sobre Finanças, Agenda, Lista de Compras, Recados e Saúde.
 *
 * TRAVA DE PRIVACIDADE: NUNCA inclui nem referencia qualquer conteúdo do Diário Privado.
 */
data class OmniAssistantDataSnapshot(
    val referenceEpochDay: Long,
    val todayDateBr: String,
    val currentYearMonth: String,
    val todayExpensesTotalBrl: Double,
    val todayExpenseItems: List<String>,
    val monthExpensesTotalBrl: Double,
    val monthIncomeTotalBrl: Double,
    val totalBankBalanceBrl: Double,
    val freeMonthBalanceBrl: Double,
    val openCreditInvoiceBrl: Double,
    val expensesByCategoryBrl: Map<String, Double>,
    val largestMonthExpenseTitle: String,
    val largestMonthExpenseAmountBrl: Double,
    val largestMonthExpenseCategory: String,
    val upcomingBillsNextDays: List<String>,
    val todayTasks: List<String>,
    val tomorrowTasks: List<String>,
    val pendingShoppingItems: List<String>,
    val checkedShoppingItems: List<String>,
    val importantFamilyNotes: List<String>,
    val latestGlucoseSummary: String = "",
    val latestBloodPressureSummary: String = "",
    val todayWaterSummary: String = "",
    val pendingVaccinesCount: Int = 0
) {
    fun toCompactPromptContext(): String {
        val todayExpList = if (todayExpenseItems.isEmpty()) "Nenhum gasto hoje" else todayExpenseItems.take(8).joinToString("; ")
        val catBreakdown = if (expensesByCategoryBrl.isEmpty()) {
            "Sem gastos categorizados no mês"
        } else {
            expensesByCategoryBrl.entries
                .sortedByDescending { it.value }
                .take(8)
                .joinToString("; ") { "${it.key}: ${formatCurrencyBrl(it.value)}" }
        }
        val largestDesc = if (largestMonthExpenseAmountBrl > 0.0) {
            "$largestMonthExpenseTitle (${formatCurrencyBrl(largestMonthExpenseAmountBrl)} em $largestMonthExpenseCategory)"
        } else {
            "Nenhuma despesa registrada no mês"
        }
        val billsText = if (upcomingBillsNextDays.isEmpty()) "Nenhuma conta vencendo nos próximos 7 dias" else upcomingBillsNextDays.take(8).joinToString("; ")
        val todayTasksText = if (todayTasks.isEmpty()) "Nenhum compromisso pendente hoje" else todayTasks.take(8).joinToString("; ")
        val tomorrowTasksText = if (tomorrowTasks.isEmpty()) "Nenhum compromisso para amanhã" else tomorrowTasks.take(8).joinToString("; ")
        val shoppingText = if (pendingShoppingItems.isEmpty()) "Lista de compras sem itens pendentes" else pendingShoppingItems.take(15).joinToString(", ")
        val notesText = if (importantFamilyNotes.isEmpty()) "Sem recados fixados" else importantFamilyNotes.take(5).joinToString("; ")
        val healthLines = buildList {
            if (latestGlucoseSummary.isNotBlank()) add("- Última glicemia registrada: $latestGlucoseSummary")
            if (latestBloodPressureSummary.isNotBlank()) add("- Última pressão arterial registrada: $latestBloodPressureSummary")
            if (todayWaterSummary.isNotBlank()) add("- Consumo de água hoje: $todayWaterSummary")
            if (pendingVaccinesCount > 0) add("- Vacinas pendentes na caderneta: $pendingVaccinesCount")
        }.joinToString("\n")
        val healthSection = if (healthLines.isNotBlank()) "\n$healthLines" else ""

        return """
            [RESUMO ATUAL DO APP OMNI - DATA HOJE: $todayDateBr ($currentYearMonth)]
            - Gastos de hoje ($todayDateBr): ${formatCurrencyBrl(todayExpensesTotalBrl)} ($todayExpList)
            - Total de despesas no mês ($currentYearMonth): ${formatCurrencyBrl(monthExpensesTotalBrl)}
            - Total de receitas no mês ($currentYearMonth): ${formatCurrencyBrl(monthIncomeTotalBrl)}
            - Saldo livre do mês (Receitas - Despesas): ${formatCurrencyBrl(freeMonthBalanceBrl)}
            - Saldo total atual em contas bancárias: ${formatCurrencyBrl(totalBankBalanceBrl)}
            - Fatura de cartão aberta no mês: ${formatCurrencyBrl(openCreditInvoiceBrl)}
            - Gastos por categoria no mês: $catBreakdown
            - Maior despesa do mês: $largestDesc
            - Contas/boletos vencendo nos próximos dias: $billsText
            - Agenda de hoje: $todayTasksText
            - Agenda de amanhã: $tomorrowTasksText
            - O que falta na Lista de Compras (${pendingShoppingItems.size} pendentes): $shoppingText
            - Itens já marcados no carrinho: ${checkedShoppingItems.size}
            - Recados da família: $notesText$healthSection
        """.trimIndent()
    }

    companion object {
        fun buildFromAppState(
            referenceEpochDay: Long = DateCalendarUtils.todayEpochDay(),
            transactions: List<FinanceTransaction> = emptyList(),
            bankAccounts: List<BankAccount> = emptyList(),
            subscriptions: List<SubscriptionBill> = emptyList(),
            tasks: List<TaskItem> = emptyList(),
            muralItems: List<FamilyMuralItem> = emptyList(),
            householdBaseIncomeBrl: Double = 0.0,
            healthState: HealthModuleState? = null
        ): OmniAssistantDataSnapshot {
            val todayBr = DateCalendarUtils.formatEpochDayPt(referenceEpochDay)
            val currentYm = DateCalendarUtils.yearMonthFromEpochDay(referenceEpochDay)
            val todayLocalDate = runCatching { LocalDate.ofEpochDay(referenceEpochDay) }.getOrElse { LocalDate.now() }
            val currentDayOfMonth = todayLocalDate.dayOfMonth

            val todayExpenseTxs = transactions.filter {
                it.type == "EXPENSE" && it.dateEpochDay == referenceEpochDay
            }
            val todayExpensesTotal = todayExpenseTxs.sumOf { it.amountBrl }
            val todayExpenseStrings = todayExpenseTxs.map {
                "${it.title}: ${formatCurrencyBrl(it.amountBrl)} (${it.category})"
            }

            val monthExpenseTxs = transactions.filter {
                it.type == "EXPENSE" && (it.yearMonth == currentYm || DateCalendarUtils.yearMonthFromEpochDay(it.dateEpochDay) == currentYm)
            }
            val monthIncomeTxs = transactions.filter {
                it.type == "INCOME" && (it.yearMonth == currentYm || DateCalendarUtils.yearMonthFromEpochDay(it.dateEpochDay) == currentYm)
            }

            val monthExpensesTotal = monthExpenseTxs.sumOf { it.amountBrl }
            val rawMonthIncome = monthIncomeTxs.sumOf { it.amountBrl }
            val effectiveMonthIncome = if (rawMonthIncome > 0.0) rawMonthIncome else householdBaseIncomeBrl.coerceAtLeast(0.0)

            val reconciledAccounts: List<BankAccount> = if (bankAccounts.isNotEmpty()) {
                BankAccountCatalog.calculateCurrentBalances(bankAccounts, transactions, currentYm)
            } else {
                emptyList()
            }
            val totalBankBalance = reconciledAccounts.sumOf { it.currentBalanceBrl }
            val openCreditInvoice = reconciledAccounts.sumOf { it.openInvoiceBrl }
            val freeMonthBalance = if (effectiveMonthIncome > 0.0 || monthExpensesTotal > 0.0) {
                effectiveMonthIncome - monthExpensesTotal
            } else {
                totalBankBalance
            }

            val categoryMap = monthExpenseTxs
                .groupBy { it.category.ifBlank { "Outros" } }
                .mapValues { (_, list) -> list.sumOf { it.amountBrl } }

            val largestExpense = monthExpenseTxs.maxByOrNull { it.amountBrl }

            // Contas fixas vencendo nos próximos 7 dias + tarefas financeiras/pendentes nos próximos 7 dias
            val upcomingBills = mutableListOf<String>()
            subscriptions
                .filter { it.active && it.lastPostedYearMonth != currentYm }
                .forEach { sub ->
                    val dueDay = sub.dueDayOfMonth.toInt().coerceIn(1, 31)
                    val diffDays = dueDay - currentDayOfMonth
                    if (diffDays in -1..7) {
                        val whenLabel = when (diffDays) {
                            -1 -> "venceu ontem (dia $dueDay)"
                            0 -> "vence hoje (dia $dueDay)"
                            1 -> "vence amanhã (dia $dueDay)"
                            else -> "vence dia $dueDay (em $diffDays dias)"
                        }
                        upcomingBills.add("${sub.title} (${formatCurrencyBrl(sub.amountBrl)}, $whenLabel)")
                    }
                }
            tasks
                .filter {
                    !it.isCompletedOnDate(it.dateEpochDay) &&
                        it.dateEpochDay in referenceEpochDay..(referenceEpochDay + 7L) &&
                        (it.estimatedCostBrl > 0.0 || it.category.equals("Contas", ignoreCase = true) || it.category.equals("Finanças", ignoreCase = true))
                }
                .sortedBy { it.dateEpochDay }
                .forEach { t ->
                    val dateLabel = when (t.dateEpochDay) {
                        referenceEpochDay -> "hoje"
                        referenceEpochDay + 1L -> "amanhã"
                        else -> DateCalendarUtils.formatEpochDayPt(t.dateEpochDay)
                    }
                    val costSuffix = if (t.estimatedCostBrl > 0.0) " - ${formatCurrencyBrl(t.estimatedCostBrl)}" else ""
                    upcomingBills.add("${t.title}$costSuffix ($dateLabel)")
                }

            val todayTaskItems = tasks
                .filter { it.occursOnEpochDay(referenceEpochDay) && !it.isCompletedOnDate(referenceEpochDay) }
                .sortedWith(compareBy<TaskItem> { it.alarmHour }.thenBy { it.alarmMinute })
                .map { t ->
                    val timeStr = String.format(Locale.US, "%02d:%02d", t.alarmHour, t.alarmMinute)
                    val locSuffix = t.location.trim().takeIf { it.isNotBlank() }?.let { " @ $it" }.orEmpty()
                    "$timeStr - ${t.title}$locSuffix"
                }

            val tomorrowEpoch = referenceEpochDay + 1L
            val tomorrowTaskItems = tasks
                .filter { it.occursOnEpochDay(tomorrowEpoch) && !it.isCompletedOnDate(tomorrowEpoch) }
                .sortedWith(compareBy<TaskItem> { it.alarmHour }.thenBy { it.alarmMinute })
                .map { t ->
                    val timeStr = String.format(Locale.US, "%02d:%02d", t.alarmHour, t.alarmMinute)
                    val locSuffix = t.location.trim().takeIf { it.isNotBlank() }?.let { " @ $it" }.orEmpty()
                    "$timeStr - ${t.title}$locSuffix"
                }

            val shoppingPending = muralItems
                .filter { !it.isNote && !it.done && it.title.isNotBlank() }
                .map { item ->
                    val qty = item.quantity.trim().takeIf { it.isNotBlank() && it != "1 un" }?.let { " ($it)" }.orEmpty()
                    "${item.title}$qty"
                }

            val shoppingChecked = muralItems
                .filter { !it.isNote && it.done && it.title.isNotBlank() }
                .map { it.title }

            val familyNotes = muralItems
                .filter { it.isNote && !it.done && it.title.isNotBlank() }
                .sortedByDescending { it.pinned }
                .map { it.title }

            val todayIso = todayLocalDate.toString()
            val latestGlucoseText = healthState?.glucoseRecords
                ?.maxByOrNull { it.createdAtMillis }
                ?.let { g ->
                    val slotLabel = g.slot.ifBlank { "Medição" }
                    val timeLabel = g.timeHHmm.takeIf { it.isNotBlank() }?.let { " às $it" }.orEmpty()
                    "${g.valueMgDl} mg/dL ($slotLabel em ${g.dateIso}$timeLabel)"
                }.orEmpty()

            val latestBpText = healthState?.bloodPressureRecords
                ?.maxByOrNull { it.createdAtMillis }
                ?.let { bp ->
                    val timeLabel = bp.timeHHmm.takeIf { it.isNotBlank() }?.let { " às $it" }.orEmpty()
                    "${bp.formattedValue()} • Pulso ${bp.pulseBpm} bpm (${bp.statusLabel()} em ${bp.dateIso}$timeLabel)"
                }.orEmpty()

            val waterTracker = healthState?.trackers?.firstOrNull { tracker ->
                tracker.id.contains("water", ignoreCase = true) ||
                    tracker.title.contains("água", ignoreCase = true) ||
                    tracker.title.contains("agua", ignoreCase = true)
            }
            val todayWaterText = if (waterTracker != null) {
                val progress = healthState.progressForTracker(todayIso, waterTracker.id)
                "$progress/${waterTracker.targetValue} ${waterTracker.unit}".trim()
            } else ""

            val pendingVaccines = healthState?.babyVaccines
                ?.count { it.status == BabyVaccineStatus.PENDING }
                ?: 0

            return OmniAssistantDataSnapshot(
                referenceEpochDay = referenceEpochDay,
                todayDateBr = todayBr,
                currentYearMonth = currentYm,
                todayExpensesTotalBrl = todayExpensesTotal,
                todayExpenseItems = todayExpenseStrings,
                monthExpensesTotalBrl = monthExpensesTotal,
                monthIncomeTotalBrl = effectiveMonthIncome,
                totalBankBalanceBrl = totalBankBalance,
                freeMonthBalanceBrl = freeMonthBalance,
                openCreditInvoiceBrl = openCreditInvoice,
                expensesByCategoryBrl = categoryMap,
                largestMonthExpenseTitle = largestExpense?.title.orEmpty(),
                largestMonthExpenseAmountBrl = largestExpense?.amountBrl ?: 0.0,
                largestMonthExpenseCategory = largestExpense?.category.orEmpty(),
                upcomingBillsNextDays = upcomingBills.distinct(),
                todayTasks = todayTaskItems,
                tomorrowTasks = tomorrowTaskItems,
                pendingShoppingItems = shoppingPending,
                checkedShoppingItems = shoppingChecked,
                importantFamilyNotes = familyNotes,
                latestGlucoseSummary = latestGlucoseText,
                latestBloodPressureSummary = latestBpText,
                todayWaterSummary = todayWaterText,
                pendingVaccinesCount = pendingVaccines
            )
        }
    }
}

/**
 * Motor do Microfone Universal / Assistente Omni.
 * Classifica automaticamente se a fala/texto do usuário é uma PERGUNTA sobre os dados do app
 * ou uma AÇÃO (incluindo múltiplas ações na mesma frase), utilizando `GeminiTaskTier.FAST`
 * (`gemini-4-hydrogen` + cascata com cooldown) e fallback determinístico offline.
 */
object OmniUniversalAssistantEngine {

    private fun normalizePt(raw: String): String {
        val nfd = java.text.Normalizer.normalize(raw.trim(), java.text.Normalizer.Form.NFD)
        return Regex("\\p{InCombiningDiacriticalMarks}+").replace(nfd, "").lowercase(Locale.ROOT)
    }

    /**
     * Expands short contextual follow-up questions (e.g., "E só em alimentação?", "E amanhã?",
     * "E no mês?", "E contas vencendo?") using recent in-session conversation turns.
     */
    fun resolveFollowUpQuestion(
        rawQuestion: String,
        conversationHistory: List<OmniAssistantConversationTurn> = emptyList()
    ): String {
        val trimmed = rawQuestion.trim()
        if (trimmed.isBlank() || conversationHistory.isEmpty()) return trimmed
        val norm = normalizePt(trimmed)
        val looksLikeShortFollowUp = norm.startsWith("e ") ||
            norm.startsWith("mas e ") ||
            norm.startsWith("so em ") ||
            norm.startsWith("so com ") ||
            norm == "amanha" ||
            norm == "amanha?" ||
            norm == "e amanha" ||
            norm == "e amanha?"
        if (!looksLikeShortFollowUp) return trimmed

        val lastUserNorm = normalizePt(conversationHistory.last().userText)
        val stripped = norm
            .removePrefix("mas ")
            .removePrefix("e ")
            .replace("?", "")
            .trim()

        if (stripped == "amanha" || stripped == "para amanha" || stripped == "de amanha") {
            return "O que tem na agenda amanhã?"
        }
        if (stripped == "no mes" || stripped == "neste mes" || stripped == "esse mes" || stripped == "do mes") {
            return "Quanto eu gastei neste mês?"
        }
        if (stripped == "hoje" || stripped == "de hoje") {
            return if (lastUserNorm.contains("agenda") || lastUserNorm.contains("compromisso") || lastUserNorm.contains("tarefa")) {
                "O que tem na agenda hoje?"
            } else {
                "Quanto eu gastei hoje?"
            }
        }

        val categoryMatch = Regex("""^(?:so\s+)?(?:em|com|na|no|de)\s+(.+)$""").find(stripped)
        if (categoryMatch != null) {
            val rawStripped = trimmed
                .replace(Regex("""^(?:mas\s+)?e\s+""", RegexOption.IGNORE_CASE), "")
                .replace("?", "")
                .trim()
            val rawCatMatch = Regex("""^(?:s[oó]\s+)?(?:em|com|na|no|de)\s+(.+)$""", RegexOption.IGNORE_CASE).find(rawStripped)
            val catTerm = (rawCatMatch?.groupValues?.getOrNull(1) ?: categoryMatch.groupValues[1]).trim()
            if (catTerm.isNotBlank() &&
                (lastUserNorm.contains("gast") || lastUserNorm.contains("despes") || lastUserNorm.contains("saldo") || lastUserNorm.contains("financ"))
            ) {
                return "Quanto eu gastei com $catTerm?"
            }
        }

        return trimmed
    }

    fun isQuestionPhrase(
        rawTranscript: String,
        conversationHistory: List<OmniAssistantConversationTurn> = emptyList()
    ): Boolean {
        val trimmed = rawTranscript.trim()
        if (trimmed.isEmpty()) return false
        val norm = normalizePt(trimmed)

        // Se começa com verbo explícito de criação/ação sem ponto de interrogação, é AÇÃO
        val explicitActionPrefixes = listOf(
            "adicionar ", "adicione ", "coloca ", "colocar ", "incluir ", "inclui ",
            "comprei ", "paguei ", "recebi ", "lembrar de ", "me lembra de ",
            "criar tarefa", "cria tarefa", "agendar ", "anota ", "anotar "
        )
        if (!trimmed.endsWith("?") && explicitActionPrefixes.any { norm.startsWith(it) }) {
            return false
        }

        if (trimmed.endsWith("?")) return true

        if (conversationHistory.isNotEmpty() &&
            (norm.startsWith("e ") || norm.startsWith("mas e ") || norm.startsWith("so em ") || norm.startsWith("so com "))
        ) {
            return true
        }

        val questionPhrases = listOf(
            "quanto eu gastei",
            "quanto gastei",
            "quanto ja gastei",
            "gastos de hoje",
            "gastos em ",
            "gastos com ",
            "meus gastos",
            "qual meu saldo",
            "qual o meu saldo",
            "qual e o meu saldo",
            "saldo livre",
            "quanto tenho de saldo",
            "tenho conta vencendo",
            "tem conta vencendo",
            "contas vencendo",
            "contas fixas",
            "quais contas vencem",
            "boletos vencendo",
            "o que tem hoje",
            "o que tem na agenda",
            "o que tenho hoje",
            "o que tem amanha",
            "minha agenda de hoje",
            "compromissos de hoje",
            "o que falta na lista",
            "o que falta comprar",
            "o que tem na lista de compras",
            "qual minha maior despesa",
            "qual meu maior gasto",
            "maior despesa do mes",
            "maior gasto do mes",
            "como estao minhas financas",
            "resumo financeiro",
            "minha glicemia",
            "ultima glicemia",
            "minha pressao",
            "ultima pressao",
            "quanta agua",
            "quanto de agua",
            "consumo de agua",
            "vacinas pendentes",
            "resumo de saude",
            "como esta minha saude",
            "quais recados",
            "tem algum recado",
            "recados da familia",
            "recados ativos"
        )
        return questionPhrases.any { norm.contains(it) }
    }

    /**
     * Responde perguntas sobre os dados do app em português natural e direto usando o snapshot,
     * sem inventar valores que não existam. Suporta acompanhamento de contexto de conversa.
     */
    fun answerQuestionFromSnapshotOffline(
        question: String,
        snapshot: OmniAssistantDataSnapshot,
        conversationHistory: List<OmniAssistantConversationTurn> = emptyList()
    ): String {
        val resolvedQuestion = resolveFollowUpQuestion(question, conversationHistory)
        val norm = normalizePt(resolvedQuestion)

        // 0) Saúde: Glicemia, Pressão Arterial, Água, Vacinas ou Resumo de Saúde
        if (norm.contains("glicemia") || norm.contains("insulina")) {
            return if (snapshot.latestGlucoseSummary.isNotBlank()) {
                "Sua última glicemia registrada foi ${snapshot.latestGlucoseSummary}."
            } else {
                "Ainda não há nenhuma medição de glicemia registrada no módulo de Saúde."
            }
        }
        if (norm.contains("pressao") || norm.contains("pulso") || norm.contains("bpm")) {
            return if (snapshot.latestBloodPressureSummary.isNotBlank()) {
                "Sua última pressão arterial registrada foi ${snapshot.latestBloodPressureSummary}."
            } else {
                "Ainda não há nenhuma medição de pressão arterial registrada no módulo de Saúde."
            }
        }
        if (norm.contains("agua") || norm.contains("hidratacao")) {
            return if (snapshot.todayWaterSummary.isNotBlank()) {
                "Hoje (${snapshot.todayDateBr}) seu progresso de água está em ${snapshot.todayWaterSummary}."
            } else {
                "O controle diário de água não está ativo ou ainda não tem registro hoje."
            }
        }
        if (norm.contains("vacina")) {
            return if (snapshot.pendingVaccinesCount > 0) {
                "Há ${snapshot.pendingVaccinesCount} vacina(s) pendente(s) na caderneta do módulo de Saúde."
            } else {
                "Não há vacinas pendentes registradas na caderneta no momento."
            }
        }
        if (norm.contains("saude")) {
            val parts = buildList {
                if (snapshot.latestGlucoseSummary.isNotBlank()) add("última glicemia em ${snapshot.latestGlucoseSummary}")
                if (snapshot.latestBloodPressureSummary.isNotBlank()) add("pressão em ${snapshot.latestBloodPressureSummary}")
                if (snapshot.todayWaterSummary.isNotBlank()) add("água hoje em ${snapshot.todayWaterSummary}")
                if (snapshot.pendingVaccinesCount > 0) add("${snapshot.pendingVaccinesCount} vacina(s) pendente(s)")
            }
            return if (parts.isNotEmpty()) {
                "Resumo de Saúde: ${parts.joinToString("; ")}."
            } else {
                "Ainda não há medições recentes registradas no módulo de Saúde."
            }
        }

        // 0b) Recados da família
        if (norm.contains("recado")) {
            return if (snapshot.importantFamilyNotes.isNotEmpty()) {
                "Você tem ${snapshot.importantFamilyNotes.size} recado(s) ativo(s): ${snapshot.importantFamilyNotes.take(5).joinToString("; ")}."
            } else {
                "Não há nenhum recado ativo no momento."
            }
        }

        // 1) Maior despesa do mês
        if (norm.contains("maior despesa") || norm.contains("maior gasto")) {
            return if (snapshot.largestMonthExpenseAmountBrl > 0.0) {
                "Sua maior despesa deste mês foi ${snapshot.largestMonthExpenseTitle}, no valor de ${formatCurrencyBrl(snapshot.largestMonthExpenseAmountBrl)} na categoria ${snapshot.largestMonthExpenseCategory}. No total do mês, você acumula ${formatCurrencyBrl(snapshot.monthExpensesTotalBrl)} em gastos."
            } else {
                "Você ainda não tem despesas registradas neste mês (${snapshot.currentYearMonth})."
            }
        }

        // 2) Quanto gastei com/em [categoria / item específico]
        if ((norm.contains("quanto gastei com ") || norm.contains("quanto eu gastei com ") ||
                norm.contains("quanto gastei em ") || norm.contains("quanto eu gastei em ") ||
                norm.contains("gastos com ") || norm.contains("gastos em ")) &&
            !norm.contains("hoje")
        ) {
            val targetTerm = norm
                .substringAfter("gastei com ", "")
                .ifBlank { norm.substringAfter("gastei em ", "") }
                .ifBlank { norm.substringAfter("gastos com ", "") }
                .ifBlank { norm.substringAfter("gastos em ", "") }
                .replace("?", "")
                .replace("neste mes", "")
                .replace("nesse mes", "")
                .replace("no mes", "")
                .trim()

            if (targetTerm.isNotBlank()) {
                val matchedEntry = snapshot.expensesByCategoryBrl.entries.firstOrNull { (cat, _) ->
                    val catNorm = PriceHistoryCatalog.normalizeProductKey(cat)
                    catNorm.contains(targetTerm) || targetTerm.contains(catNorm)
                }
                return if (matchedEntry != null && matchedEntry.value > 0.0) {
                    "Neste mês, você gastou ${formatCurrencyBrl(matchedEntry.value)} na categoria ${matchedEntry.key}."
                } else {
                    "Não encontrei gastos registrados com \"$targetTerm\" neste mês. Seus gastos totais no mês somam ${formatCurrencyBrl(snapshot.monthExpensesTotalBrl)}."
                }
            }
        }

        // 3) Gastos de hoje
        if (norm.contains("gastos de hoje") || (norm.contains("gastei") && norm.contains("hoje"))) {
            return if (snapshot.todayExpensesTotalBrl > 0.0) {
                val itemsSummary = snapshot.todayExpenseItems.take(4).joinToString(", ")
                "Hoje (${snapshot.todayDateBr}) você gastou ${formatCurrencyBrl(snapshot.todayExpensesTotalBrl)}. Lançamentos de hoje: $itemsSummary."
            } else {
                "Hoje (${snapshot.todayDateBr}) você ainda não tem nenhum gasto registrado. No acumulado do mês, as despesas somam ${formatCurrencyBrl(snapshot.monthExpensesTotalBrl)}."
            }
        }

        // 4) Saldo livre / Saldo em contas
        if (norm.contains("saldo livre") || norm.contains("meu saldo") || norm.contains("quanto tenho")) {
            val invoicePart = if (snapshot.openCreditInvoiceBrl > 0.0) {
                " Sua fatura de cartão aberta está em ${formatCurrencyBrl(snapshot.openCreditInvoiceBrl)}."
            } else ""
            return "Seu saldo livre do mês está em ${formatCurrencyBrl(snapshot.freeMonthBalanceBrl)} (receitas de ${formatCurrencyBrl(snapshot.monthIncomeTotalBrl)} menos despesas de ${formatCurrencyBrl(snapshot.monthExpensesTotalBrl)}). O saldo total nas contas bancárias é de ${formatCurrencyBrl(snapshot.totalBankBalanceBrl)}.$invoicePart"
        }

        // 5) Contas vencendo nos próximos dias
        if ((norm.contains("conta") || norm.contains("boleto") || norm.contains("fixa")) &&
            (norm.contains("venc") || norm.contains("proximos dias") || norm.contains("pagar") || norm.contains("fixa"))
        ) {
            return if (snapshot.upcomingBillsNextDays.isNotEmpty()) {
                "Você tem ${snapshot.upcomingBillsNextDays.size} conta(s) nos próximos dias: ${snapshot.upcomingBillsNextDays.take(5).joinToString("; ")}."
            } else {
                "Você não tem nenhuma conta fixa ou boleto pendente vencendo nos próximos 7 dias."
            }
        }

        // 6) Lista de compras ("O que falta na lista de compras?")
        if (norm.contains("lista de compras") || norm.contains("falta comprar") || norm.contains("falta na lista") || norm.contains("mercado")) {
            return if (snapshot.pendingShoppingItems.isNotEmpty()) {
                val listPreview = snapshot.pendingShoppingItems.take(8).joinToString(", ")
                val extraCount = (snapshot.pendingShoppingItems.size - 8).coerceAtLeast(0)
                val extraSuffix = if (extraCount > 0) " e mais $extraCount item(ns)" else ""
                "Faltam ${snapshot.pendingShoppingItems.size} item(ns) na sua Lista de Compras: $listPreview$extraSuffix."
            } else if (snapshot.checkedShoppingItems.isNotEmpty()) {
                "Não há itens pendentes para comprar! Todos os ${snapshot.checkedShoppingItems.size} item(ns) da lista já estão marcados no carrinho."
            } else {
                "Sua Lista de Compras está vazia no momento."
            }
        }

        // 7) Agenda de hoje / amanhã ("O que tem hoje?", "O que tem na agenda hoje/amanhã?")
        if (norm.contains("agenda") || norm.contains("o que tem hoje") || norm.contains("o que tenho hoje") || norm.contains("compromisso") || norm.contains("amanha")) {
            val asksTomorrowOnly = norm.contains("amanha") && !norm.contains("hoje")
            if (asksTomorrowOnly) {
                return if (snapshot.tomorrowTasks.isNotEmpty()) {
                    "Para amanhã você tem ${snapshot.tomorrowTasks.size} compromisso(s): ${snapshot.tomorrowTasks.take(5).joinToString("; ")}."
                } else {
                    "Você não tem compromissos agendados para amanhã."
                }
            }
            val todayPart = if (snapshot.todayTasks.isNotEmpty()) {
                "Hoje (${snapshot.todayDateBr}) você tem ${snapshot.todayTasks.size} tarefa(s) pendente(s): ${snapshot.todayTasks.take(5).joinToString("; ")}."
            } else {
                "Hoje (${snapshot.todayDateBr}) você está com a agenda livre, sem tarefas pendentes."
            }
            val tomorrowPart = if (snapshot.tomorrowTasks.isNotEmpty()) {
                " Para amanhã há ${snapshot.tomorrowTasks.size} compromisso(s): ${snapshot.tomorrowTasks.take(3).joinToString("; ")}."
            } else ""
            return "$todayPart$tomorrowPart"
        }

        // 8) Quanto gastei neste mês / Resumo geral
        if (norm.contains("gastei") || norm.contains("mes") || norm.contains("financas") || norm.contains("resumo")) {
            val topCat = snapshot.expensesByCategoryBrl.entries.maxByOrNull { it.value }
            val topCatSuffix = if (topCat != null && topCat.value > 0.0) {
                " A categoria com maior gasto é ${topCat.key} (${formatCurrencyBrl(topCat.value)})."
            } else ""
            return "Neste mês (${snapshot.currentYearMonth}), você gastou ${formatCurrencyBrl(snapshot.monthExpensesTotalBrl)} e seu saldo livre está em ${formatCurrencyBrl(snapshot.freeMonthBalanceBrl)}.$topCatSuffix"
        }

        // Fallback honesto com resumo real do dia
        return "Hoje (${snapshot.todayDateBr}) seus gastos somam ${formatCurrencyBrl(snapshot.todayExpensesTotalBrl)}, o saldo livre do mês é ${formatCurrencyBrl(snapshot.freeMonthBalanceBrl)}, há ${snapshot.todayTasks.size} tarefa(s) pendente(s) na agenda de hoje e ${snapshot.pendingShoppingItems.size} item(ns) na Lista de Compras."
    }

    /**
     * Detecta ações secundárias quando o usuário combina múltiplas intenções diferentes na mesma fala
     * (ex.: "Gastei 30 na padaria e coloca leite e café na lista de compras" ou
     * "Coloca arroz e feijão na lista de compras e cria tarefa para ligar pro médico amanhã").
     */
    fun extractMultiActionSecondary(
        rawTranscript: String,
        primaryIsShopping: Boolean,
        referenceEpochDay: Long
    ): OmniAssistantSecondaryAction {
        val clean = rawTranscript.trim()
        if (clean.isBlank()) return OmniAssistantSecondaryAction()

        var extraShopping = emptyList<String>()
        var extraTasks = emptyList<OmniAssistantTaskDraft>()

        // Caso 1: A ação principal NÃO é lista de compras, mas a frase contém "e coloca/adiciona X na lista de compras"
        if (!primaryIsShopping) {
            val shopRegex = Regex("(?i)\\b(?:e\\s+)?(?:coloca|colocar|adiciona|adicionar|inclui|incluir)\\s+(.+?)\\s+(?:na\\s+lista\\s+de\\s+compras|na\\s+lista\\s+do\\s+mercado|no\\s+mercado)\\b")
            val match = shopRegex.find(clean)
            if (match != null) {
                val itemsRaw = match.groupValues[1]
                extraShopping = itemsRaw
                    .split(Regex("(?i)(,|\\s+e\\s+)"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
            }
        }

        // Caso 2: A frase tem lista de compras E também pede para criar tarefa / lembrar de algo
        val taskRegex = Regex("(?i)\\b(?:e\\s+)?(?:cria(?:r)?\\s+tarefa\\s+(?:para\\s+)?|me\\s+lembra(?:r)?\\s+de\\s+|lembrar\\s+de\\s+)(.+)$")
        val taskMatch = taskRegex.find(clean)
        if (taskMatch != null && primaryIsShopping) {
            val taskPhrase = taskMatch.groupValues[1].trim()
            if (taskPhrase.isNotBlank()) {
                val parsedTask = VoiceCommandInterpreter.parseTranscript("Lembrar de $taskPhrase", referenceEpochDay)
                extraTasks = listOf(
                    OmniAssistantTaskDraft(
                        title = parsedTask.taskTitle.ifBlank { taskPhrase },
                        epochDay = parsedTask.taskEpochDay,
                        hour = parsedTask.taskHour,
                        minute = parsedTask.taskMinute,
                        category = parsedTask.taskCategory.ifBlank { "Rotina" },
                        isEssential = parsedTask.taskIsEssential
                    )
                )
            }
        }

        return OmniAssistantSecondaryAction(
            shoppingItemsToAdd = extraShopping,
            shoppingCategory = ShoppingCategoryCatalog.MERCADO,
            extraTasksToSave = extraTasks
        )
    }

    /**
     * Avalia qualquer fala ou texto no Microfone Universal usando `GeminiTaskTier.FAST`
     * (`gemini-4-hydrogen` + cascata com cooldown) quando houver chave Gemini configurada,
     * ou responde/interpreta instantaneamente offline.
     */
    suspend fun evaluateUniversalInput(
        context: Context,
        transcript: String,
        snapshot: OmniAssistantDataSnapshot,
        availableAccounts: List<BankAccount>,
        referenceEpochDay: Long = DateCalendarUtils.todayEpochDay(),
        apiKeyOverride: String? = null,
        conversationHistory: List<OmniAssistantConversationTurn> = emptyList()
    ): OmniAssistantEvaluation = withContext(Dispatchers.IO) {
        val cleanTranscript = transcript.trim()
        if (cleanTranscript.isEmpty()) {
            return@withContext OmniAssistantEvaluation(
                mode = OmniAssistantClassificationMode.QUESTION,
                questionAnswerPt = "Fale ou digite uma pergunta (como \"Quanto gastei hoje?\") ou um comando (como \"Gastei 30 reais na padaria\")."
            )
        }

        val apiKey = (apiKeyOverride ?: runCatching {
            CustomizationRepository(context).getEffectiveGeminiApiKey()
        }.getOrDefault("")).trim()

        val localIsQuestion = isQuestionPhrase(cleanTranscript, conversationHistory)

        // Se não houver chave Gemini configurada, usa o motor determinístico instantâneo
        if (GeminiResilientClient.isPlaceholderOrBlankKey(apiKey)) {
            if (localIsQuestion) {
                return@withContext OmniAssistantEvaluation(
                    mode = OmniAssistantClassificationMode.QUESTION,
                    questionAnswerPt = answerQuestionFromSnapshotOffline(cleanTranscript, snapshot, conversationHistory),
                    modelUsed = "Local Instantâneo"
                )
            } else {
                val lower = cleanTranscript.lowercase(Locale.ROOT)
                val isShopping = lower.contains("lista de compras") ||
                    lower.contains("na lista do mercado") ||
                    ((lower.startsWith("adicionar ") || lower.startsWith("coloca ") || lower.startsWith("colocar ")) &&
                        (lower.contains("compras") || lower.contains("mercado") || lower.contains("lista")))
                val secondary = extractMultiActionSecondary(cleanTranscript, isShopping, referenceEpochDay)
                return@withContext OmniAssistantEvaluation(
                    mode = OmniAssistantClassificationMode.ACTION,
                    modelUsed = "Local Instantâneo",
                    primaryAction = null,
                    secondaryAction = secondary
                )
            }
        }

        // Com chave Gemini configurada: usa GeminiTaskTier.FAST (gemini-4-hydrogen + cascata)
        runCatching {
            val todayBr = DateCalendarUtils.formatEpochDayPt(referenceEpochDay)
            val accountsList = availableAccounts.joinToString(", ") { "${it.name} (${it.institution})" }
            val baseline = VoiceCommandInterpreter.parseTranscript(cleanTranscript, referenceEpochDay)
            val recentContextBlock = if (conversationHistory.isNotEmpty()) {
                val turnsText = conversationHistory.takeLast(4).joinToString("\n") { turn ->
                    "- Usuário: \"${turn.userText}\" -> Assistente: \"${turn.assistantReply}\""
                }
                "\n[HISTÓRICO RECENTE DESTA SESSÃO DE VOZ]\n$turnsText\n"
            } else ""

            val prompt = """
                Você é o Assistente Universal do aplicativo familiar Omni em português do Brasil (pt-BR).
                Sua tarefa é classificar a frase do usuário em "QUESTION" (pergunta sobre os dados do usuário no app, incluindo perguntas curtas de continuação como "E só em alimentação?" ou "E amanhã?") ou "ACTION" (comando para registrar gasto, receita, item na lista de compras, tarefa/lembrete, recado ou nota, incluindo múltiplas ações na mesma frase).

                ${snapshot.toCompactPromptContext()}$recentContextBlock
                Contas bancárias cadastradas: [$accountsList].

                Frase do usuário:
                "$cleanTranscript"

                REGRAS CRÍTICAS:
                1. Se o usuário estiver PERGUNTANDO algo sobre os dados dele (ex: quanto gastou hoje/mês/categoria, saldo livre, contas vencendo, agenda de hoje/amanhã, lista de compras, recados, saúde/glicemia/pressão/água/vacinas ou continuação da pergunta anterior):
                   - Defina "mode": "QUESTION".
                   - Escreva em "answerPtBr" uma resposta direta, simpática e natural em português do Brasil (2 a 3 frases curtas, ideal para leitura rápida e para ser ouvida em voz alta via TTS).
                   - Use APENAS os números e itens reais presentes no resumo acima. Se uma informação não estiver registrada no resumo, diga com honestidade que não há registros para aquilo — NUNCA invente valores.
                2. Se o usuário estiver pedindo uma AÇÃO ou MÚLTIPLAS AÇÕES (ex: registrar compra/gasto, receita, adicionar itens na lista de compras, criar tarefa/lembrete):
                   - Defina "mode": "ACTION".
                   - Se falar de gasto JÁ REALIZADO ("Comprei", "Gastei", "Paguei"), classifique "intent": "EXPENSE" com "expenseIsPending": false.
                   - Se houver múltiplos gastos na mesma frase, coloque todos em "expenseItems".
                   - Se a frase pedir para adicionar itens na lista de compras, separe os produtos por vírgula em "shoppingItems" (ex: ["Arroz", "Feijão"]).
                   - Se a frase combinar uma ação principal COM itens extras de compra ou uma tarefa extra na mesma frase, preencha também "additionalShoppingItems" e/ou "additionalTaskTitle".

                Retorne EXCLUSIVAMENTE um objeto JSON válido (sem markdown):
                {
                  "mode": "QUESTION | ACTION",
                  "answerPtBr": "Resposta clara em pt-BR se mode for QUESTION, ou vazio se ACTION",
                  "intent": "EXPENSE | INCOME | TASK | DIARY",
                  "sendToShoppingListOrMural": false,
                  "privacyScope": "PERSONAL | FAMILY",
                  "accountHint": "",
                  "expenseIsPending": false,
                  "expenseItems": [
                    { "title": "Descrição", "amountBrl": 0.0, "category": "Alimentação" }
                  ],
                  "incomeTitle": "Salário",
                  "incomeAmountBrl": 0.0,
                  "incomeCategory": "Salário",
                  "incomeIsRecurring": false,
                  "taskTitle": "",
                  "taskDateBr": "$todayBr",
                  "taskHour": 10,
                  "taskMinute": 0,
                  "taskCategory": "Rotina",
                  "taskIsEssential": true,
                  "shoppingItems": [],
                  "additionalShoppingItems": [],
                  "additionalTaskTitle": "",
                  "diaryMoodId": "FOCUSED",
                  "diarySymptoms": ["Sem dores"],
                  "diaryFreeText": ""
                }
            """.trimIndent()

            val partsArray = JSONArray().put(JSONObject().put("text", prompt))
            val contentsArray = JSONArray().put(JSONObject().put("parts", partsArray))
            val generationConfig = JSONObject()
                .put("temperature", 0.15)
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
                throw IllegalStateException("Resposta JSON incompleta da IA.")
            }
            val obj = JSONObject(cleanJson.substring(firstBrace, lastBrace + 1))
            val modeStr = obj.optString("mode", if (localIsQuestion) "QUESTION" else "ACTION").uppercase(Locale.ROOT)

            if (modeStr == "QUESTION") {
                val aiAnswer = obj.optString("answerPtBr", "").trim()
                    .ifBlank { answerQuestionFromSnapshotOffline(cleanTranscript, snapshot, conversationHistory) }
                return@runCatching OmniAssistantEvaluation(
                    mode = OmniAssistantClassificationMode.QUESTION,
                    questionAnswerPt = aiAnswer,
                    modelUsed = httpResult.modelUsed
                )
            }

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

            val shoppingListFromAi = buildList {
                val arr = obj.optJSONArray("shoppingItems") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "").trim()
                    if (item.isNotBlank()) add(item)
                }
            }
            val additionalShoppingFromAi = buildList {
                val arr = obj.optJSONArray("additionalShoppingItems") ?: JSONArray()
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i, "").trim()
                    if (item.isNotBlank()) add(item)
                }
            }

            val sendToShopping = obj.optBoolean("sendToShoppingListOrMural", false) ||
                (resolvedIntent == VoiceIntentType.TASK && shoppingListFromAi.isNotEmpty())
            val resolvedTaskTitle = if (sendToShopping && shoppingListFromAi.isNotEmpty()) {
                shoppingListFromAi.joinToString(", ")
            } else {
                obj.optString("taskTitle", baseline.taskTitle).trim().ifBlank { baseline.taskTitle }
            }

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

            val refinedAction = RefinedVoiceCommandResult(
                detectedIntent = if (sendToShopping) VoiceIntentType.TASK else resolvedIntent,
                sendToShoppingListOrMural = sendToShopping,
                privacyScope = if (sendToShopping || obj.optString("privacyScope", "").equals("FAMILY", ignoreCase = true)) {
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
                taskTitle = resolvedTaskTitle,
                taskEpochDay = taskEpoch,
                taskHour = obj.optInt("taskHour", baseline.taskHour).coerceIn(0, 23),
                taskMinute = obj.optInt("taskMinute", baseline.taskMinute).coerceIn(0, 59),
                taskCategory = if (sendToShopping) "Mercado" else obj.optString("taskCategory", baseline.taskCategory).trim().ifBlank { baseline.taskCategory },
                taskIsEssential = obj.optBoolean("taskIsEssential", baseline.taskIsEssential),
                diaryMoodId = obj.optString("diaryMoodId", baseline.diaryMoodId).trim().ifBlank { baseline.diaryMoodId },
                diarySymptoms = symptomsList,
                diaryFreeText = obj.optString("diaryFreeText", baseline.diaryFreeText).trim().ifBlank { baseline.diaryFreeText },
                modelUsed = httpResult.modelUsed
            )

            val extraTaskTitle = obj.optString("additionalTaskTitle", "").trim()
            val fallbackSecondary = extractMultiActionSecondary(cleanTranscript, sendToShopping, referenceEpochDay)
            val combinedExtraShopping = (additionalShoppingFromAi +
                (if (!sendToShopping) shoppingListFromAi else emptyList()) +
                fallbackSecondary.shoppingItemsToAdd).distinct()
            val combinedExtraTasks = if (extraTaskTitle.isNotBlank()) {
                listOf(
                    OmniAssistantTaskDraft(
                        title = extraTaskTitle,
                        epochDay = taskEpoch,
                        hour = refinedAction.taskHour,
                        minute = refinedAction.taskMinute
                    )
                )
            } else {
                fallbackSecondary.extraTasksToSave
            }

            OmniAssistantEvaluation(
                mode = OmniAssistantClassificationMode.ACTION,
                modelUsed = httpResult.modelUsed,
                primaryAction = refinedAction,
                secondaryAction = OmniAssistantSecondaryAction(
                    shoppingItemsToAdd = combinedExtraShopping,
                    shoppingCategory = ShoppingCategoryCatalog.MERCADO,
                    extraTasksToSave = combinedExtraTasks
                )
            )
        }.getOrElse {
            if (localIsQuestion) {
                OmniAssistantEvaluation(
                    mode = OmniAssistantClassificationMode.QUESTION,
                    questionAnswerPt = answerQuestionFromSnapshotOffline(cleanTranscript, snapshot),
                    modelUsed = "Local Instantâneo"
                )
            } else {
                val lower = cleanTranscript.lowercase(Locale.ROOT)
                val isShopping = lower.contains("lista de compras") || lower.contains("na lista do mercado")
                OmniAssistantEvaluation(
                    mode = OmniAssistantClassificationMode.ACTION,
                    modelUsed = "Local Instantâneo",
                    primaryAction = null,
                    secondaryAction = extractMultiActionSecondary(cleanTranscript, isShopping, referenceEpochDay)
                )
            }
        }
    }
}

data class VoiceSpeechErrorDecision(
    val shouldRetry: Boolean,
    val retryDelayMs: Long,
    val friendlyStatusPt: String,
    val newConsecutiveClientBusyCount: Int,
    val preserveCapturedText: Boolean = true
)

/**
 * Política compartilhada e testável para tornar o SpeechRecognizer tolerante a pausas naturais
 * de raciocínio/valores, acumular texto parcial/final sem cortes e aplicar backoff seguro em erros.
 */
object VoiceSpeechToleranceHelper {
    const val COMPLETE_SILENCE_LENGTH_MS: Long = 2800L
    const val POSSIBLY_COMPLETE_SILENCE_LENGTH_MS: Long = 2200L
    const val MINIMUM_SPEECH_LENGTH_MS: Long = 1200L

    const val SILENCE_TIMEOUT_RETRY_DELAY_MS: Long = 160L
    const val CLIENT_OR_BUSY_RETRY_BACKOFF_MS: Long = 250L
    const val MAX_CONSECUTIVE_CLIENT_BUSY_RETRIES: Int = 6

    fun applyTolerantSpeechExtras(
        intent: Intent,
        maxResults: Int = 3
    ): Intent {
        return intent.apply {
            putExtra(
                RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
            )
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "pt-BR")
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, maxResults)
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS,
                COMPLETE_SILENCE_LENGTH_MS
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS,
                POSSIBLY_COMPLETE_SILENCE_LENGTH_MS
            )
            putExtra(
                RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS,
                MINIMUM_SPEECH_LENGTH_MS
            )
        }
    }

    /**
     * Acumula texto parcial ou final reconhecido preservando o trecho já capturado anteriormente
     * e limpando espaços extras sem cortar nem duplicar sobreposições de palavras.
     */
    fun mergeSpeechSegment(
        accumulatedPrefix: String,
        incomingSegment: String
    ): String {
        val cleanPrefix = accumulatedPrefix.replace(Regex("\\s+"), " ").trim()
        val cleanIncoming = incomingSegment.replace(Regex("\\s+"), " ").trim()

        if (cleanIncoming.isEmpty()) return cleanPrefix
        if (cleanPrefix.isEmpty()) return cleanIncoming

        if (cleanIncoming.startsWith(cleanPrefix, ignoreCase = true)) {
            return cleanIncoming
        }
        if (cleanPrefix.endsWith(cleanIncoming, ignoreCase = true)) {
            return cleanPrefix
        }

        val prefixWords = cleanPrefix.split(" ")
        val incomingWords = cleanIncoming.split(" ")
        val maxOverlap = minOf(4, prefixWords.size, incomingWords.size)
        for (k in maxOverlap downTo 1) {
            val prefixTail = prefixWords.takeLast(k).joinToString(" ")
            val incomingHead = incomingWords.take(k).joinToString(" ")
            if (prefixTail.equals(incomingHead, ignoreCase = true)) {
                val remainder = incomingWords.drop(k).joinToString(" ")
                return if (remainder.isBlank()) cleanPrefix else "$cleanPrefix $remainder"
            }
        }

        return "$cleanPrefix $cleanIncoming"
    }

    fun decideOnSpeechError(
        errorCode: Int,
        keepListeningLoopActive: Boolean,
        isManualTypingActive: Boolean,
        isDisposed: Boolean,
        consecutiveClientBusyErrors: Int,
        capturedTextSoFar: String
    ): VoiceSpeechErrorDecision {
        val hasCapturedText = capturedTextSoFar.trim().isNotEmpty()

        if (!keepListeningLoopActive || isManualTypingActive || isDisposed) {
            val pausedMsg = if (isManualTypingActive) {
                "⌨️ Escuta pausada para digitação manual."
            } else {
                "Microfone aguardando. Toque para falar novamente ou digite abaixo."
            }
            return VoiceSpeechErrorDecision(
                shouldRetry = false,
                retryDelayMs = 0L,
                friendlyStatusPt = pausedMsg,
                newConsecutiveClientBusyCount = 0
            )
        }

        return when (errorCode) {
            SpeechRecognizer.ERROR_NO_MATCH,
            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> {
                val msg = if (hasCapturedText) {
                    "🎙️ Mantive o que você já falou. Pode continuar ou toque no microfone para parar."
                } else {
                    "🎙️ Ainda estou ouvindo... fale no seu tempo ou toque no microfone para parar."
                }
                VoiceSpeechErrorDecision(
                    shouldRetry = true,
                    retryDelayMs = SILENCE_TIMEOUT_RETRY_DELAY_MS,
                    friendlyStatusPt = msg,
                    newConsecutiveClientBusyCount = 0
                )
            }

            SpeechRecognizer.ERROR_CLIENT,
            SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> {
                val nextCount = consecutiveClientBusyErrors + 1
                if (nextCount <= MAX_CONSECUTIVE_CLIENT_BUSY_RETRIES) {
                    VoiceSpeechErrorDecision(
                        shouldRetry = true,
                        retryDelayMs = CLIENT_OR_BUSY_RETRY_BACKOFF_MS,
                        friendlyStatusPt = if (hasCapturedText) {
                            "🎙️ Mantendo sua fala e reativando o microfone..."
                        } else {
                            "🎙️ Reativando microfone..."
                        },
                        newConsecutiveClientBusyCount = nextCount
                    )
                } else {
                    VoiceSpeechErrorDecision(
                        shouldRetry = false,
                        retryDelayMs = 0L,
                        friendlyStatusPt = "Microfone ocupado no momento. Toque para falar novamente ou digite abaixo.",
                        newConsecutiveClientBusyCount = 0
                    )
                }
            }

            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> {
                VoiceSpeechErrorDecision(
                    shouldRetry = false,
                    retryDelayMs = 0L,
                    friendlyStatusPt = "Permissão de áudio necessária. Libere o microfone ou digite abaixo.",
                    newConsecutiveClientBusyCount = 0
                )
            }

            else -> {
                val msg = if (hasCapturedText) {
                    "Mantive o texto já capturado. Toque no microfone para continuar ou revise abaixo."
                } else {
                    "Microfone aguardando. Toque para falar novamente ou digite abaixo."
                }
                VoiceSpeechErrorDecision(
                    shouldRetry = false,
                    retryDelayMs = 0L,
                    friendlyStatusPt = msg,
                    newConsecutiveClientBusyCount = 0
                )
            }
        }
    }

    fun extractShoppingListItemsFromTranscript(rawTranscript: String): String {
        val clean = rawTranscript.replace(Regex("\\s+"), " ").trim()
        if (clean.isBlank()) return ""
        val withoutSecondaryTask = clean.replace(
            Regex("(?i)\\b(?:e\\s+)?(?:cria(?:r)?\\s+tarefa\\s+(?:para\\s+)?|me\\s+lembra(?:r)?\\s+de\\s+|lembrar\\s+de\\s+).+$"),
            ""
        )
        val stripped = withoutSecondaryTask
            .replace(
                Regex("(?i)^(?:preciso\\s+comprar|quero\\s+comprar|vamos\\s+comprar|comprar|adicionar|adicione|coloca|coloque|colocar|inclui|incluir|bota|botar|acrescenta|acrescentar)\\b\\s*"),
                ""
            )
            .replace(
                Regex("(?i)\\b(?:na\\s+lista\\s+de\\s+compras|na\\s+lista\\s+do\\s+mercado|no\\s+mural\\s+da\\s+fam[ií]lia|no\\s+mural|na\\s+lista|lista\\s+de\\s+compras|no\\s+mercado|na\\s+feira)\\b"),
                ""
            )
            .replace(Regex("\\s+"), " ")
            .trim()
            .trim(',', '.', ';', '-', ':')
        return stripped
    }
}

