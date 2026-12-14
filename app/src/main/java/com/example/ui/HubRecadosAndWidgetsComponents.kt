package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Undo
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.NotificationsNone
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
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppCustomizationConfig
import com.example.data.DateCalendarUtils
import com.example.data.FamilyMuralItem
import com.example.data.HubWidgetIds
import com.example.data.MuralImportanceLevel
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald

fun formatHubRecadoPillLabel(activeNotesCount: Int): String =
    "Recado (${activeNotesCount.coerceAtLeast(0)})"

fun filterActiveHubRecados(muralItems: List<FamilyMuralItem>): List<FamilyMuralItem> =
    muralItems
        .filter { (it.isNote || it.category.equals("Recados", ignoreCase = true)) && !it.done }
        .sortedWith(
            compareByDescending<FamilyMuralItem> { it.pinned }
                .thenByDescending { MuralImportanceLevel.rank(it.importanceLevel) }
                .thenByDescending { it.createdAtEpochMs }
        )

/**
 * Resolves the ordered list of visible primary body blocks on the Family Hub based on
 * the user's configured [AppCustomizationConfig.hubWidgetOrder],
 * [AppCustomizationConfig.enabledHubWidgets], and [AppCustomizationConfig.isHubFinanceVisible].
 */
fun resolveOrderedVisibleHubBlocks(config: AppCustomizationConfig): List<String> {
    val primaryBlocks = listOf(
        HubWidgetIds.BALANCE_RING,
        HubWidgetIds.TASKS_TODAY,
        HubWidgetIds.HEALTH_SUMMARY
    )
    val orderedCandidates = buildList {
        config.hubWidgetOrder.forEach { id ->
            if (id in primaryBlocks && id !in this) add(id)
        }
        primaryBlocks.forEach { id ->
            if (id !in this) add(id)
        }
    }
    return orderedCandidates.filter { id ->
        when (id) {
            HubWidgetIds.BALANCE_RING -> config.isHubFinanceVisible()
            HubWidgetIds.TASKS_TODAY -> HubWidgetIds.TASKS_TODAY in config.enabledHubWidgets
            HubWidgetIds.HEALTH_SUMMARY -> HubWidgetIds.HEALTH_SUMMARY in config.enabledHubWidgets
            else -> false
        }
    }
}

private enum class HubRecadoUndoType { COMPLETED, DELETED }

private data class HubRecadoUndoEntry(
    val note: FamilyMuralItem,
    val type: HubRecadoUndoType
)

private fun parseSafeHHmm(rawTime: String): String {
    val digits = rawTime.filter { it.isDigit() }
    if (digits.length < 3) return ""
    val padded = digits.padStart(4, '0').take(4)
    val h = (padded.substring(0, 2).toIntOrNull() ?: 9).coerceIn(0, 23)
    val m = (padded.substring(2, 4).toIntOrNull() ?: 0).coerceIn(0, 59)
    return DateCalendarUtils.formatTime(h, m)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HubRecadosQuickBottomSheet(
    activeNotes: List<FamilyMuralItem>,
    accentColor: Color,
    onAddRecado: (title: String, importanceLevel: String) -> Unit,
    onCompleteRecado: (String) -> Unit,
    onDeleteRecado: (String) -> Unit,
    onDismiss: () -> Unit,
    onAddRecadoWithSchedule: ((
        title: String,
        importanceLevel: String,
        dueDateBr: String,
        dueTimeHHmm: String,
        alarmEnabled: Boolean
    ) -> Unit)? = null,
    onUpdateRecado: ((
        itemId: String,
        title: String,
        importanceLevel: String,
        dueDateBr: String,
        dueTimeHHmm: String,
        alarmEnabled: Boolean
    ) -> Unit)? = null
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var newRecadoText by remember { mutableStateOf("") }
    var selectedImportance by remember { mutableStateOf(MuralImportanceLevel.NORMAL) }
    var newReminderExpanded by remember { mutableStateOf(false) }
    var newDueDateBr by remember {
        mutableStateOf(DateCalendarUtils.formatEpochDayPt(DateCalendarUtils.todayEpochDay()))
    }
    var newDueTimeInput by remember { mutableStateOf("09:00") }

    // Inline editing state
    var editingNoteId by remember { mutableStateOf<String?>(null) }
    var editTitleText by remember { mutableStateOf("") }
    var editImportance by remember { mutableStateOf(MuralImportanceLevel.NORMAL) }
    var editReminderEnabled by remember { mutableStateOf(false) }
    var editDueDateBr by remember { mutableStateOf("") }
    var editDueTimeInput by remember { mutableStateOf("") }

    // Local 1-tap Undo banner inside the sheet
    var lastUndoEntry by remember { mutableStateOf<HubRecadoUndoEntry?>(null) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 8.dp)
                .padding(bottom = 24.dp)
                .testTag("hub_recados_bottom_sheet"),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "📌 Recados da Família (${activeNotes.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Adicione, edite ou conclua recados da casa na hora",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("hub_recados_sheet_close_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Close,
                        contentDescription = "Fechar recados"
                    )
                }
            }

            // In-sheet quick Undo bar
            AnimatedVisibility(visible = lastUndoEntry != null) {
                lastUndoEntry?.let { entry ->
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("hub_recados_undo_banner")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = if (entry.type == HubRecadoUndoType.COMPLETED) {
                                    "✅ \"${entry.note.title}\" concluído"
                                } else {
                                    "🗑️ \"${entry.note.title}\" removido"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(
                                onClick = {
                                    when (entry.type) {
                                        HubRecadoUndoType.COMPLETED -> onCompleteRecado(entry.note.id)
                                        HubRecadoUndoType.DELETED -> {
                                            if (onAddRecadoWithSchedule != null) {
                                                onAddRecadoWithSchedule(
                                                    entry.note.title,
                                                    entry.note.importanceLevel,
                                                    entry.note.dueDateBr,
                                                    entry.note.dueTimeHHmm,
                                                    entry.note.alarmEnabled
                                                )
                                            } else {
                                                onAddRecado(entry.note.title, entry.note.importanceLevel)
                                            }
                                        }
                                    }
                                    lastUndoEntry = null
                                },
                                contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                modifier = Modifier.testTag("hub_recados_undo_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Undo,
                                    contentDescription = null,
                                    modifier = Modifier.size(15.dp)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                                Text("Desfazer", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }

            // Formulário rápido de novo recado
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = newRecadoText,
                    onValueChange = { newRecadoText = it },
                    placeholder = { Text("Escreva um novo recado...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("hub_recado_input")
                )
                Button(
                    onClick = {
                        val clean = newRecadoText.trim()
                        if (clean.isNotBlank()) {
                            if (newReminderExpanded && onAddRecadoWithSchedule != null) {
                                val normalizedTime = parseSafeHHmm(newDueTimeInput).ifBlank { "09:00" }
                                val normalizedDate = newDueDateBr.trim().ifBlank {
                                    DateCalendarUtils.formatEpochDayPt(DateCalendarUtils.todayEpochDay())
                                }
                                onAddRecadoWithSchedule(
                                    clean,
                                    selectedImportance,
                                    normalizedDate,
                                    normalizedTime,
                                    true
                                )
                            } else {
                                onAddRecado(clean, selectedImportance)
                            }
                            newRecadoText = ""
                            selectedImportance = MuralImportanceLevel.NORMAL
                            newReminderExpanded = false
                        }
                    },
                    enabled = newRecadoText.trim().isNotBlank(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.testTag("hub_recado_add_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Add,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Adicionar", fontWeight = FontWeight.Bold)
                }
            }

            // Nível de importância rápido + botão opcional de Lembrete (data/hora)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                listOf(
                    MuralImportanceLevel.NORMAL to "Normal",
                    MuralImportanceLevel.IMPORTANTE to "⚠️ Importante",
                    MuralImportanceLevel.MUITO_IMPORTANTE to "🚨 Urgente"
                ).forEach { (levelKey, label) ->
                    FilterChip(
                        selected = selectedImportance == levelKey,
                        onClick = { selectedImportance = levelKey },
                        label = {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (selectedImportance == levelKey) FontWeight.ExtraBold else FontWeight.Medium,
                                maxLines = 1,
                                softWrap = false
                            )
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("hub_recado_importance_$levelKey")
                    )
                }

                if (onAddRecadoWithSchedule != null) {
                    IconButton(
                        onClick = { newReminderExpanded = !newReminderExpanded },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("hub_recado_toggle_reminder_btn")
                    ) {
                        Icon(
                            imageVector = if (newReminderExpanded) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                            contentDescription = "Definir lembrete com horário",
                            tint = if (newReminderExpanded) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = newReminderExpanded && onAddRecadoWithSchedule != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = newDueDateBr,
                        onValueChange = { newDueDateBr = it.take(10) },
                        label = { Text("Data (DD/MM/AAAA)") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(1.3f)
                            .testTag("hub_recado_reminder_date_input")
                    )
                    OutlinedTextField(
                        value = newDueTimeInput,
                        onValueChange = { newDueTimeInput = it.take(5) },
                        label = { Text("Hora (HH:mm)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .weight(0.9f)
                            .testTag("hub_recado_reminder_time_input")
                    )
                }
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            if (activeNotes.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("hub_recados_empty_state")
                ) {
                    Text(
                        text = "Nenhum recado ativo no momento. Digite acima para deixar um recado para a casa.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(14.dp)
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 100.dp, max = 340.dp)
                        .testTag("hub_recados_active_list"),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(activeNotes, key = { it.id }) { note ->
                        val isEditing = editingNoteId == note.id && onUpdateRecado != null
                        val isUrgent = note.importanceLevel == MuralImportanceLevel.MUITO_IMPORTANTE
                        val isImportant = note.importanceLevel == MuralImportanceLevel.IMPORTANTE
                        val noteAccent = when {
                            isUrgent -> ExpenseCoral
                            isImportant -> Color(0xFFD97706)
                            else -> accentColor
                        }
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                            border = BorderStroke(
                                width = if (isUrgent || isEditing) 1.dp else 0.5.dp,
                                color = when {
                                    isEditing -> accentColor.copy(alpha = 0.7f)
                                    isUrgent -> ExpenseCoral.copy(alpha = 0.6f)
                                    else -> MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
                                }
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("hub_recado_item_${note.id}")
                        ) {
                            if (isEditing) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedTextField(
                                        value = editTitleText,
                                        onValueChange = { editTitleText = it },
                                        label = { Text("Editar recado") },
                                        singleLine = true,
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("hub_recado_edit_input_${note.id}")
                                    )
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        listOf(
                                            MuralImportanceLevel.NORMAL to "Normal",
                                            MuralImportanceLevel.IMPORTANTE to "⚠️ Import.",
                                            MuralImportanceLevel.MUITO_IMPORTANTE to "🚨 Urgente"
                                        ).forEach { (lvl, lbl) ->
                                            FilterChip(
                                                selected = editImportance == lvl,
                                                onClick = { editImportance = lvl },
                                                label = {
                                                    Text(
                                                        text = lbl,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        maxLines = 1,
                                                        softWrap = false
                                                    )
                                                },
                                                shape = RoundedCornerShape(50)
                                            )
                                        }
                                        IconButton(
                                            onClick = {
                                                editReminderEnabled = !editReminderEnabled
                                                if (editReminderEnabled && editDueDateBr.isBlank()) {
                                                    editDueDateBr = DateCalendarUtils.formatEpochDayPt(
                                                        DateCalendarUtils.todayEpochDay()
                                                    )
                                                    editDueTimeInput = "09:00"
                                                }
                                            },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = if (editReminderEnabled) Icons.Default.NotificationsActive else Icons.Default.NotificationsNone,
                                                contentDescription = "Alarme do recado",
                                                tint = if (editReminderEnabled) accentColor else MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    if (editReminderEnabled) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            OutlinedTextField(
                                                value = editDueDateBr,
                                                onValueChange = { editDueDateBr = it.take(10) },
                                                label = { Text("Data") },
                                                singleLine = true,
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(1.2f)
                                            )
                                            OutlinedTextField(
                                                value = editDueTimeInput,
                                                onValueChange = { editDueTimeInput = it.take(5) },
                                                label = { Text("Hora") },
                                                singleLine = true,
                                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                                shape = RoundedCornerShape(10.dp),
                                                modifier = Modifier.weight(0.9f)
                                            )
                                        }
                                    }
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.End,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        OutlinedButton(
                                            onClick = { editingNoteId = null },
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                                        ) {
                                            Text("Cancelar", style = MaterialTheme.typography.labelSmall)
                                        }
                                        Spacer(modifier = Modifier.width(8.dp))
                                        Button(
                                            onClick = {
                                                val cleanTitle = editTitleText.trim()
                                                if (cleanTitle.isNotBlank()) {
                                                    val finalDate = if (editReminderEnabled) {
                                                        editDueDateBr.trim().ifBlank {
                                                            DateCalendarUtils.formatEpochDayPt(
                                                                DateCalendarUtils.todayEpochDay()
                                                            )
                                                        }
                                                    } else ""
                                                    val finalTime = if (editReminderEnabled) {
                                                        parseSafeHHmm(editDueTimeInput).ifBlank { "09:00" }
                                                    } else ""
                                                    onUpdateRecado.invoke(
                                                        note.id,
                                                        cleanTitle,
                                                        editImportance,
                                                        finalDate,
                                                        finalTime,
                                                        editReminderEnabled
                                                    )
                                                    editingNoteId = null
                                                }
                                            },
                                            enabled = editTitleText.trim().isNotBlank(),
                                            shape = RoundedCornerShape(50),
                                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 4.dp),
                                            modifier = Modifier.testTag("hub_recado_edit_save_${note.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(15.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Salvar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                                        }
                                    }
                                }
                            } else {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    IconButton(
                                        onClick = {
                                            lastUndoEntry = HubRecadoUndoEntry(note, HubRecadoUndoType.COMPLETED)
                                            onCompleteRecado(note.id)
                                        },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("hub_recado_complete_${note.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CheckCircle,
                                            contentDescription = "Concluir recado",
                                            tint = IncomeEmerald,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = note.title,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        val metaParts = buildList {
                                            if (isUrgent) add("🚨 Urgente")
                                            else if (isImportant) add("⚠️ Importante")
                                            if (note.dueDateBr.isNotBlank()) {
                                                val timeLabel = note.dueTimeHHmm.takeIf { it.isNotBlank() }?.let { " $it" }.orEmpty()
                                                add("⏰ ${note.dueDateBr}$timeLabel")
                                            }
                                            if (note.addedBy.isNotBlank()) add("por ${note.addedBy}")
                                        }
                                        if (metaParts.isNotEmpty()) {
                                            Text(
                                                text = metaParts.joinToString(" • "),
                                                style = MaterialTheme.typography.labelSmall,
                                                color = noteAccent
                                            )
                                        }
                                    }
                                    if (onUpdateRecado != null) {
                                        IconButton(
                                            onClick = {
                                                editingNoteId = note.id
                                                editTitleText = note.title
                                                editImportance = note.importanceLevel
                                                editReminderEnabled = note.alarmEnabled || note.dueDateBr.isNotBlank()
                                                editDueDateBr = note.dueDateBr
                                                editDueTimeInput = note.dueTimeHHmm.ifBlank { "09:00" }
                                            },
                                            modifier = Modifier
                                                .size(34.dp)
                                                .testTag("hub_recado_edit_${note.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.Edit,
                                                contentDescription = "Editar recado",
                                                tint = accentColor,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }
                                    IconButton(
                                        onClick = {
                                            lastUndoEntry = HubRecadoUndoEntry(note, HubRecadoUndoType.DELETED)
                                            onDeleteRecado(note.id)
                                        },
                                        modifier = Modifier
                                            .size(34.dp)
                                            .testTag("hub_recado_delete_${note.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Remover recado",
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
    }
}

@Composable
internal fun HubQuickStatusPill(
    text: String,
    accentColor: Color,
    highlighted: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    Surface(
        shape = RoundedCornerShape(50),
        color = if (highlighted) accentColor.copy(alpha = 0.16f) else MaterialTheme.colorScheme.surface,
        border = BorderStroke(
            width = if (highlighted) 1.dp else 0.75.dp,
            color = if (highlighted) accentColor.copy(alpha = 0.65f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f)
        ),
        tonalElevation = if (highlighted) 0.dp else 1.dp,
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = FontWeight.Bold,
            color = if (highlighted) accentColor else MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.padding(horizontal = 13.dp, vertical = 9.dp)
        )
    }
}
