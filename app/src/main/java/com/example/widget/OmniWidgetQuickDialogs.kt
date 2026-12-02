package com.example.widget

import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BankAccount
import com.example.data.DateCalendarUtils
import com.example.data.FamilyMemberBadge
import com.example.data.MuralImportanceLevel
import com.example.data.formatCurrencyBrl
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickNewTaskFloatingCard(
    familyMembers: List<FamilyMemberBadge>,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveTask: (
        title: String,
        dateEpochDay: Long,
        alarmHour: Int,
        alarmMinute: Int,
        alarmEnabled: Boolean,
        category: String,
        assignee: FamilyMemberBadge? // null -> Todos (Família)
    ) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current
    val todayEpoch = remember { DateCalendarUtils.todayEpochDay() }

    var titleText by remember { mutableStateOf("") }
    var dateOption by remember { mutableStateOf("HOJE") } // HOJE, AMANHA, OUTRA
    var customDateText by remember { mutableStateOf("") }
    var alarmEnabled by remember { mutableStateOf(false) }
    var timeText by remember { mutableStateOf("09:00") }
    var selectedCategory by remember { mutableStateOf("Geral") }
    var selectedAssignee by remember { mutableStateOf<FamilyMemberBadge?>(null) }

    val resolvedEpochDay: Long? = when (dateOption) {
        "HOJE" -> todayEpoch
        "AMANHA" -> todayEpoch + 1L
        else -> DateCalendarUtils.parseIsoOrBrDateToEpochDay(customDateText)
    }

    val parsedTimePair: Pair<Int, Int>? = remember(timeText) {
        val clean = timeText.trim()
        val match = Regex("""^(\d{1,2}):(\d{2})$""").matchEntire(clean)
        if (match != null) {
            val h = match.groupValues[1].toIntOrNull()
            val m = match.groupValues[2].toIntOrNull()
            if (h != null && m != null && h in 0..23 && m in 0..59) h to m else null
        } else null
    }

    val canSubmit = !isSaving &&
        titleText.trim().isNotEmpty() &&
        resolvedEpochDay != null &&
        (!alarmEnabled || parsedTimePair != null)

    LaunchedEffect(Unit) {
        delay(120L)
        runCatching {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .clickable(enabled = false) {},
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "📅 Nova Tarefa na Agenda",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text("Título da tarefa") },
                placeholder = { Text("Ex: Pagar escola, Consulta médica...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (canSubmit && resolvedEpochDay != null) {
                            val (h, m) = parsedTimePair ?: (9 to 0)
                            onSaveTask(
                                titleText.trim(),
                                resolvedEpochDay,
                                h,
                                m,
                                alarmEnabled,
                                selectedCategory,
                                selectedAssignee
                            )
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("widget_task_title_input")
            )

            Text(
                text = "Data:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                FilterChip(
                    selected = dateOption == "HOJE",
                    onClick = { dateOption = "HOJE" },
                    label = { Text("Hoje", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("widget_task_date_today")
                )
                FilterChip(
                    selected = dateOption == "AMANHA",
                    onClick = { dateOption = "AMANHA" },
                    label = { Text("Amanhã", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("widget_task_date_tomorrow")
                )
                FilterChip(
                    selected = dateOption == "OUTRA",
                    onClick = { dateOption = "OUTRA" },
                    label = { Text("Outra data", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("widget_task_date_custom")
                )
            }

            if (dateOption == "OUTRA") {
                OutlinedTextField(
                    value = customDateText,
                    onValueChange = { customDateText = it.take(10) },
                    label = { Text("Data (DD/MM/AAAA)") },
                    placeholder = { Text("Ex: 30/11/2026") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    isError = customDateText.isNotBlank() && resolvedEpochDay == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("widget_task_custom_date_input")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "⏰ Definir horário e alarme",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = alarmEnabled,
                    onCheckedChange = { alarmEnabled = it },
                    modifier = Modifier.testTag("widget_task_alarm_switch")
                )
            }

            if (alarmEnabled) {
                OutlinedTextField(
                    value = timeText,
                    onValueChange = { timeText = it.take(5) },
                    label = { Text("Horário (HH:mm)") },
                    placeholder = { Text("Ex: 14:30") },
                    singleLine = true,
                    isError = parsedTimePair == null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("widget_task_time_input")
                )
            }

            Text(
                text = "Categoria:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Geral", "Casa", "Trabalho", "Saúde", "Finanças", "Família").forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("widget_task_cat_${cat.lowercase()}")
                    )
                }
            }

            Text(
                text = "Responsável:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilterChip(
                    selected = selectedAssignee == null,
                    onClick = { selectedAssignee = null },
                    label = { Text("Todos (Família)", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("widget_task_assignee_all")
                )
                familyMembers.forEach { member ->
                    val isSel = selectedAssignee?.displayName.equals(member.displayName, ignoreCase = true)
                    FilterChip(
                        selected = isSel,
                        onClick = { selectedAssignee = member },
                        label = { Text(member.displayName, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("widget_task_assignee_${member.displayName.lowercase()}")
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_task_cancel_button")
                ) {
                    Text("Cancelar")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (canSubmit && resolvedEpochDay != null) {
                            val (h, m) = parsedTimePair ?: (9 to 0)
                            onSaveTask(
                                titleText.trim(),
                                resolvedEpochDay,
                                h,
                                m,
                                alarmEnabled,
                                selectedCategory,
                                selectedAssignee
                            )
                        }
                    },
                    enabled = canSubmit,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_task_save_button")
                ) {
                    Text(
                        if (isSaving) "Salvando..." else "Salvar Tarefa",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickNewExpenseFloatingCard(
    bankAccounts: List<BankAccount>,
    familyMembers: List<FamilyMemberBadge>,
    defaultMember: FamilyMemberBadge,
    isSaving: Boolean,
    hideBalances: Boolean = false,
    onDismiss: () -> Unit,
    onSaveExpense: (
        amountBrl: Double,
        title: String,
        category: String,
        account: BankAccount?,
        paidByMember: FamilyMemberBadge,
        schedulePendingInAgenda: Boolean
    ) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var amountText by remember { mutableStateOf("") }
    var titleText by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf("Mercado") }
    var selectedAccount by remember { mutableStateOf(bankAccounts.firstOrNull()) }
    var selectedMember by remember { mutableStateOf(defaultMember) }
    var schedulePending by remember { mutableStateOf(false) }

    val parsedAmount: Double? = remember(amountText) {
        val clean = amountText.trim().replace("R$", "").replace(" ", "").replace(",", ".")
        clean.toDoubleOrNull()?.takeIf { it > 0.0 }
    }

    val canSubmit = !isSaving && parsedAmount != null && titleText.trim().isNotEmpty()

    LaunchedEffect(Unit) {
        delay(120L)
        runCatching {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .clickable(enabled = false) {},
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "💳 Registrar Gasto Rápido",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            OutlinedTextField(
                value = amountText,
                onValueChange = { raw ->
                    amountText = raw.filter { ch -> ch.isDigit() || ch == ',' || ch == '.' }.take(12)
                },
                label = { Text("Valor (R$)") },
                placeholder = { Text("Ex: 49,90") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Decimal,
                    imeAction = ImeAction.Next
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("widget_expense_amount_input")
            )

            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = { Text("Descrição do gasto") },
                placeholder = { Text("Ex: Padaria, Farmácia, Combustível...") },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (canSubmit && parsedAmount != null) {
                            onSaveExpense(
                                parsedAmount,
                                titleText.trim(),
                                selectedCategory,
                                selectedAccount,
                                selectedMember,
                                schedulePending
                            )
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("widget_expense_title_input")
            )

            Text(
                text = "Categoria:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                listOf("Mercado", "Alimentação", "Transporte", "Farmácia", "Casa", "Lazer", "Outros").forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("widget_expense_cat_${cat.lowercase()}")
                    )
                }
            }

            Text(
                text = "Conta / Cartão:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (bankAccounts.isEmpty()) {
                Text(
                    text = "Nenhuma conta cadastrada — será salvo como gasto geral.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    bankAccounts.forEach { acc ->
                        val isSel = selectedAccount?.id == acc.id
                        FilterChip(
                            selected = isSel,
                            onClick = { selectedAccount = acc },
                            label = {
                                Text(
                                    text = "${acc.iconEmoji} ${acc.name} (${formatCurrencyBrl(acc.currentBalanceBrl, hideBalances)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            modifier = Modifier.testTag("widget_expense_acc_${acc.id}")
                        )
                    }
                    FilterChip(
                        selected = selectedAccount == null,
                        onClick = { selectedAccount = null },
                        label = { Text("Sem conta", style = MaterialTheme.typography.labelSmall) },
                        modifier = Modifier.testTag("widget_expense_acc_none")
                    )
                }
                if (selectedAccount?.privacyScope == com.example.data.PrivacyScope.PERSONAL) {
                    Text(
                        text = "🔒 Lançamento Individual automático (herdado da conta ${selectedAccount?.name})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            Text(
                text = "Pago por:",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            WidgetMemberChipRow(
                members = familyMembers,
                selectedMember = selectedMember,
                onSelect = { selectedMember = it }
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "Ainda vou pagar (agendar na Agenda)",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f)
                )
                Switch(
                    checked = schedulePending,
                    onCheckedChange = { schedulePending = it },
                    modifier = Modifier.testTag("widget_expense_pending_switch")
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_expense_cancel_button")
                ) {
                    Text("Cancelar")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (canSubmit && parsedAmount != null) {
                            onSaveExpense(
                                parsedAmount,
                                titleText.trim(),
                                selectedCategory,
                                selectedAccount,
                                selectedMember,
                                schedulePending
                            )
                        }
                    },
                    enabled = canSubmit,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_expense_save_button")
                ) {
                    Text(
                        if (isSaving) "Salvando..." else "Salvar Gasto",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun QuickFamilyMuralFloatingCard(
    author: FamilyMemberBadge,
    isSaving: Boolean,
    onDismiss: () -> Unit,
    onSaveItem: (
        title: String,
        isNote: Boolean,
        category: String,
        importanceLevel: String,
        pinned: Boolean,
        dueDateBr: String,
        dueTimeHHmm: String,
        alarmEnabled: Boolean,
        authorName: String,
        authorColorHex: Long
    ) -> Unit
) {
    val focusRequester = remember { FocusRequester() }
    val keyboardController = LocalSoftwareKeyboardController.current

    var isNote by remember { mutableStateOf(false) }
    var titleText by remember { mutableStateOf("") }
    var selectedShoppingCat by remember { mutableStateOf("Mercado") }
    var selectedImportance by remember { mutableStateOf(MuralImportanceLevel.NORMAL) }
    var pinned by remember { mutableStateOf(true) }
    var alarmEnabled by remember { mutableStateOf(false) }
    var dueDateText by remember { mutableStateOf("") }
    var dueTimeText by remember { mutableStateOf("09:00") }

    val validDateOk = !isNote || !alarmEnabled ||
        DateCalendarUtils.parseIsoOrBrDateToEpochDay(dueDateText) != null

    val canSubmit = !isSaving && titleText.trim().isNotEmpty() && validDateOk

    LaunchedEffect(Unit) {
        delay(120L)
        runCatching {
            focusRequester.requestFocus()
            keyboardController?.show()
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .widthIn(max = 440.dp)
            .clickable(enabled = false) {},
        shape = RoundedCornerShape(24.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 10.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = if (isNote) "📌 Novo Recado no Mural" else "🛒 Novo Item na Lista",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = !isNote,
                    onClick = { isNote = false },
                    label = { Text("🛒 Compras", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("widget_mural_type_shopping")
                )
                FilterChip(
                    selected = isNote,
                    onClick = { isNote = true },
                    label = { Text("📝 Recado (Mural)", style = MaterialTheme.typography.labelSmall) },
                    modifier = Modifier.testTag("widget_mural_type_note")
                )
            }

            if (!isNote) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    listOf("Mercado", "Farmácia", "Casa", "Bebê", "Pet").forEach { cat ->
                        FilterChip(
                            selected = selectedShoppingCat == cat,
                            onClick = { selectedShoppingCat = cat },
                            label = { Text(cat, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("widget_mural_cat_${cat.lowercase()}")
                        )
                    }
                }
            } else {
                Text(
                    text = "Importância:",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    MuralImportanceLevel.all.forEach { (levelCode, label) ->
                        FilterChip(
                            selected = selectedImportance == levelCode,
                            onClick = { selectedImportance = levelCode },
                            label = { Text(label, style = MaterialTheme.typography.labelSmall) },
                            modifier = Modifier.testTag("widget_mural_imp_${levelCode.lowercase()}")
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "📌 Fixar no widget da tela inicial",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = pinned,
                        onCheckedChange = { pinned = it },
                        modifier = Modifier.testTag("widget_mural_pinned_switch")
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "⏰ Lembrete com data e hora",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.weight(1f)
                    )
                    Switch(
                        checked = alarmEnabled,
                        onCheckedChange = { alarmEnabled = it },
                        modifier = Modifier.testTag("widget_mural_alarm_switch")
                    )
                }

                if (alarmEnabled) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedTextField(
                            value = dueDateText,
                            onValueChange = { dueDateText = it.take(10) },
                            label = { Text("Data (DD/MM/AAAA)") },
                            placeholder = { Text("30/11/2026") },
                            singleLine = true,
                            isError = dueDateText.isNotBlank() && !validDateOk,
                            modifier = Modifier
                                .weight(1.4f)
                                .testTag("widget_mural_date_input")
                        )
                        OutlinedTextField(
                            value = dueTimeText,
                            onValueChange = { dueTimeText = it.take(5) },
                            label = { Text("Hora") },
                            placeholder = { Text("09:00") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("widget_mural_time_input")
                        )
                    }
                }
            }

            OutlinedTextField(
                value = titleText,
                onValueChange = { titleText = it },
                label = {
                    Text(if (isNote) "Texto do recado para a família" else "Item para comprar")
                },
                placeholder = {
                    Text(if (isNote) "Ex: Ligar para o pediatra amanhã..." else "Ex: Leite, frutas, papel toalha...")
                },
                singleLine = true,
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Sentences,
                    imeAction = ImeAction.Done
                ),
                keyboardActions = KeyboardActions(
                    onDone = {
                        if (canSubmit) {
                            onSaveItem(
                                titleText.trim(),
                                isNote,
                                if (isNote) "Recados" else selectedShoppingCat,
                                selectedImportance,
                                if (isNote) pinned else false,
                                dueDateText.trim(),
                                dueTimeText.trim().ifBlank { "09:00" },
                                isNote && alarmEnabled,
                                author.displayName,
                                author.colorHex
                            )
                        }
                    }
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(focusRequester)
                    .testTag("widget_mural_title_input")
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onDismiss,
                    enabled = !isSaving,
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_mural_cancel_button")
                ) {
                    Text("Cancelar")
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = {
                        if (canSubmit) {
                            onSaveItem(
                                titleText.trim(),
                                isNote,
                                if (isNote) "Recados" else selectedShoppingCat,
                                selectedImportance,
                                if (isNote) pinned else false,
                                dueDateText.trim(),
                                dueTimeText.trim().ifBlank { "09:00" },
                                isNote && alarmEnabled,
                                author.displayName,
                                author.colorHex
                            )
                        }
                    },
                    enabled = canSubmit,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .testTag("widget_mural_save_button")
                ) {
                    Text(
                        if (isSaving) "Salvando..." else "Adicionar",
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }
    }
}
