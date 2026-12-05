package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Alarm
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Vaccines
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BabyVaccineAiOutcome
import com.example.data.BabyVaccineAiService
import com.example.data.BabyVaccineRecord
import com.example.data.BabyVaccineStatus
import com.example.data.DateCalendarUtils
import com.example.data.HealthRepository
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.LocalOrganicCardRadius
import com.example.ui.theme.SavingsGold
import kotlinx.coroutines.launch

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BabyVaccineCalendarCard(
    householdId: String,
    userId: String,
    babyName: String,
    babyGender: String,
    pregnancyDppDate: String,
    vaccines: List<BabyVaccineRecord>,
    healthRepo: HealthRepository,
    accentColor: Color,
    onUpdatePregnancyOrBirthReferenceDate: (String) -> Unit,
    onScheduleVaccineInAgenda: (
        vaccineName: String,
        doseLabel: String,
        babyDisplayLabel: String,
        dateEpochDay: Long,
        alarmHour: Int,
        alarmMinute: Int,
        notes: String,
        existingLinkedTaskId: String,
        onTaskLinked: (String) -> Unit
    ) -> Unit,
    onMarkLinkedTaskCompleted: (String, Boolean) -> Unit,
    onDeleteLinkedTask: (String) -> Unit,
    onStatusMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cardRadius = LocalOrganicCardRadius.current

    val (calendarTitle, babyPronoun) = remember(babyName, babyGender) {
        BabyVaccineAiService.resolveBabyTitleAndPronoun(babyName, babyGender)
    }

    var referenceDateBr by remember(pregnancyDppDate) {
        mutableStateOf(
            pregnancyDppDate.ifBlank {
                DateCalendarUtils.formatEpochDayPt(DateCalendarUtils.todayEpochDay())
            }
        )
    }
    var isReferenceBirthDate by remember { mutableStateOf(false) }
    var isGeneratingAi by remember { mutableStateOf(false) }
    var aiStatusNote by remember { mutableStateOf<String?>(null) }
    var statusFilter by remember { mutableStateOf("ALL") }

    var showEditRefDateDialog by remember { mutableStateOf(false) }
    var showAddExtraDialog by remember { mutableStateOf(false) }
    var vaccineToSchedule by remember { mutableStateOf<BabyVaccineRecord?>(null) }
    var vaccineToMarkTaken by remember { mutableStateOf<BabyVaccineRecord?>(null) }

    val takenCount = remember(vaccines) { vaccines.count { it.status == BabyVaccineStatus.TAKEN } }
    val scheduledCount = remember(vaccines) { vaccines.count { it.status == BabyVaccineStatus.SCHEDULED } }
    val pendingCount = remember(vaccines) { vaccines.count { it.status == BabyVaccineStatus.PENDING } }

    val filteredVaccines = remember(vaccines, statusFilter) {
        val base = when (statusFilter) {
            BabyVaccineStatus.PENDING -> vaccines.filter { it.status == BabyVaccineStatus.PENDING }
            BabyVaccineStatus.SCHEDULED -> vaccines.filter { it.status == BabyVaccineStatus.SCHEDULED }
            BabyVaccineStatus.TAKEN -> vaccines.filter { it.status == BabyVaccineStatus.TAKEN }
            else -> vaccines
        }
        base.sortedWith(
            compareBy<BabyVaccineRecord> { it.recommendedAgeMonths }
                .thenBy { it.expectedEpochDay }
                .thenBy { it.name }
        )
    }

    Surface(
        shape = RoundedCornerShape(cardRadius),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("baby_vaccine_calendar_card")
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
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accentColor.copy(alpha = 0.14f),
                        modifier = Modifier.size(38.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Default.Vaccines,
                            contentDescription = "Calendário de Vacinas",
                            tint = accentColor,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "💉 $calendarTitle",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "O que tomar e Quando tomar (PNI/SBP)",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                IconButton(
                    onClick = { showEditRefDateDialog = true },
                    modifier = Modifier.testTag("baby_vaccine_edit_ref_date_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Editar data de nascimento ou DPP",
                        tint = accentColor
                    )
                }
            }

            // Data base e resumo
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isReferenceBirthDate) "Nascimento: $referenceDateBr" else "DPP / Base: $referenceDateBr",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                        TextButton(
                            onClick = { showEditRefDateDialog = true },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp)
                        ) {
                            Text("Alterar data", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VaccineMetricBadge(label = "Total", value = "${vaccines.size}", color = accentColor)
                        VaccineMetricBadge(label = "Tomadas", value = "$takenCount", color = IncomeEmerald)
                        VaccineMetricBadge(label = "Agendadas", value = "$scheduledCount", color = SavingsGold)
                        VaccineMetricBadge(label = "Pendentes", value = "$pendingCount", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            // Botões principais: IA + Extra do Pediatra
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = {
                        if (!isGeneratingAi) {
                            isGeneratingAi = true
                            aiStatusNote = null
                            scope.launch {
                                when (
                                    val outcome = BabyVaccineAiService.generateScheduleWithAi(
                                        context = context,
                                        householdId = householdId,
                                        userId = userId,
                                        babyName = babyName,
                                        babyGender = babyGender,
                                        referenceDateBr = referenceDateBr,
                                        isReferenceBirthDate = isReferenceBirthDate,
                                        existingVaccines = vaccines
                                    )
                                ) {
                                    is BabyVaccineAiOutcome.Success -> {
                                        healthRepo.upsertBabyVaccines(outcome.vaccines)
                                        aiStatusNote = outcome.summaryNote
                                        onStatusMessage(outcome.summaryNote)
                                    }
                                    is BabyVaccineAiOutcome.Error -> {
                                        aiStatusNote = outcome.message
                                        onStatusMessage(outcome.message)
                                    }
                                }
                                isGeneratingAi = false
                            }
                        }
                    },
                    enabled = !isGeneratingAi,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(containerColor = accentColor),
                    modifier = Modifier.testTag("baby_vaccine_generate_ai_btn")
                ) {
                    if (isGeneratingAi) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = Color.White
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Consultando IA...", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gerar / Atualizar Calendário com IA", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }

                OutlinedButton(
                    onClick = { showAddExtraDialog = true },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("baby_vaccine_add_extra_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Vacina Extra do Pediatra", fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }

            AnimatedVisibility(visible = !aiStatusNote.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = accentColor.copy(alpha = 0.10f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = aiStatusNote.orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            // Filtros de Status
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(
                    "ALL" to "Todas (${vaccines.size})",
                    BabyVaccineStatus.PENDING to "Pendentes ($pendingCount)",
                    BabyVaccineStatus.SCHEDULED to "Agendadas ($scheduledCount)",
                    BabyVaccineStatus.TAKEN to "Tomadas ($takenCount)"
                ).forEach { (key, label) ->
                    FilterChip(
                        selected = statusFilter == key,
                        onClick = { statusFilter = key },
                        label = { Text(label, fontWeight = FontWeight.Bold, maxLines = 1) },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("baby_vaccine_filter_$key")
                    )
                }
            }

            if (filteredVaccines.isEmpty()) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = if (vaccines.isEmpty()) {
                                "Nenhuma vacina cadastrada para $babyPronoun ainda."
                            } else {
                                "Nenhuma vacina neste filtro."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Toque em \"Gerar / Atualizar Calendário com IA\" para criar automaticamente o cronograma completo de imunização ou adicione manualmente uma vacina extra do pediatra.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    filteredVaccines.forEach { vaccine ->
                        BabyVaccineItemCard(
                            vaccine = vaccine,
                            accentColor = accentColor,
                            onMarkTakenClick = { vaccineToMarkTaken = vaccine },
                            onScheduleClick = { vaccineToSchedule = vaccine },
                            onResetPendingClick = {
                                if (vaccine.linkedTaskId.isNotBlank()) {
                                    onDeleteLinkedTask(vaccine.linkedTaskId)
                                }
                                healthRepo.updateBabyVaccineStatus(
                                    vaccineId = vaccine.id,
                                    status = BabyVaccineStatus.PENDING,
                                    actionDateEpochDay = 0L,
                                    actionDateBr = "",
                                    linkedTaskId = ""
                                )
                                onStatusMessage("Vacina \"${vaccine.name}\" marcada como pendente.")
                            },
                            onDeleteClick = {
                                if (vaccine.linkedTaskId.isNotBlank()) {
                                    onDeleteLinkedTask(vaccine.linkedTaskId)
                                }
                                healthRepo.deleteBabyVaccine(vaccine.id)
                                onStatusMessage("Vacina \"${vaccine.name}\" removida.")
                            }
                        )
                    }
                }
            }
        }
    }

    if (showEditRefDateDialog) {
        EditBabyReferenceDateDialog(
            initialDateBr = referenceDateBr,
            initialIsBirthDate = isReferenceBirthDate,
            onDismiss = { showEditRefDateDialog = false },
            onSave = { newDateBr, isBirth ->
                referenceDateBr = newDateBr
                isReferenceBirthDate = isBirth
                val epoch = OmniDateMaskUtils.parseBrDateToEpochDay(newDateBr)
                if (epoch != null && epoch > 0L) {
                    healthRepo.recalculateBabyVaccineExpectedDates(epoch)
                }
                if (!isBirth) {
                    onUpdatePregnancyOrBirthReferenceDate(newDateBr)
                }
                showEditRefDateDialog = false
                onStatusMessage("Data de referência atualizada e datas previstas recalculadas!")
            }
        )
    }

    if (showAddExtraDialog) {
        AddExtraBabyVaccineDialog(
            householdId = householdId,
            userId = userId,
            babyName = babyName,
            referenceDateBr = referenceDateBr,
            onDismiss = { showAddExtraDialog = false },
            onSave = { record ->
                healthRepo.saveSingleBabyVaccine(record)
                showAddExtraDialog = false
                onStatusMessage("Vacina \"${record.name}\" adicionada ao calendário!")
            }
        )
    }

    vaccineToMarkTaken?.let { target ->
        MarkVaccineTakenDialog(
            vaccine = target,
            onDismiss = { vaccineToMarkTaken = null },
            onConfirm = { takenEpoch, takenBr ->
                if (target.linkedTaskId.isNotBlank()) {
                    onMarkLinkedTaskCompleted(target.linkedTaskId, true)
                }
                healthRepo.updateBabyVaccineStatus(
                    vaccineId = target.id,
                    status = BabyVaccineStatus.TAKEN,
                    actionDateEpochDay = takenEpoch,
                    actionDateBr = takenBr
                )
                vaccineToMarkTaken = null
                onStatusMessage("✅ ${target.name} (${target.doseLabel}) marcada como tomada!")
            }
        )
    }

    vaccineToSchedule?.let { target ->
        ScheduleVaccineAgendaDialog(
            vaccine = target,
            onDismiss = { vaccineToSchedule = null },
            onConfirm = { dateEpoch, hour, minute ->
                val babyLabel = babyName.trim().ifBlank { "Bebê" }
                onScheduleVaccineInAgenda(
                    target.name,
                    target.doseLabel,
                    babyLabel,
                    dateEpoch,
                    hour,
                    minute,
                    "Quando tomar: ${target.recommendedAgeLabel}\nProteção: ${target.protectionInfo}\n${target.notes}".trim(),
                    target.linkedTaskId
                ) { linkedId ->
                    healthRepo.updateBabyVaccineStatus(
                        vaccineId = target.id,
                        status = BabyVaccineStatus.SCHEDULED,
                        actionDateEpochDay = dateEpoch,
                        actionDateBr = DateCalendarUtils.formatEpochDayPt(dateEpoch),
                        linkedTaskId = linkedId
                    )
                }
                vaccineToSchedule = null
            }
        )
    }
}

@Composable
private fun VaccineMetricBadge(label: String, value: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(50),
        color = color.copy(alpha = 0.14f)
    ) {
        Text(
            text = "$label: $value",
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = color,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun BabyVaccineItemCard(
    vaccine: BabyVaccineRecord,
    accentColor: Color,
    onMarkTakenClick: () -> Unit,
    onScheduleClick: () -> Unit,
    onResetPendingClick: () -> Unit,
    onDeleteClick: () -> Unit
) {
    val statusColor = when (vaccine.status) {
        BabyVaccineStatus.TAKEN -> IncomeEmerald
        BabyVaccineStatus.SCHEDULED -> SavingsGold
        else -> accentColor
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = statusColor.copy(alpha = 0.08f),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("baby_vaccine_item_${vaccine.id}")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accentColor.copy(alpha = 0.14f)
                        ) {
                            Text(
                                text = "Quando: ${vaccine.recommendedAgeLabel}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = accentColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (vaccine.expectedDateBr.isNotBlank()) {
                            Text(
                                text = "Prev: ${vaccine.expectedDateBr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                    Text(
                        text = "${vaccine.name} • ${vaccine.doseLabel}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (vaccine.protectionInfo.isNotBlank()) {
                        Text(
                            text = "Protege contra: ${vaccine.protectionInfo}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (vaccine.notes.isNotBlank()) {
                        Text(
                            text = vaccine.notes,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                Column(horizontalAlignment = Alignment.End) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = statusColor.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = BabyVaccineStatus.labelPt(vaccine.status),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = statusColor,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                        )
                    }
                    if (vaccine.actionDateBr.isNotBlank() && vaccine.status != BabyVaccineStatus.PENDING) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = vaccine.actionDateBr,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = statusColor
                        )
                    }
                }
            }

            HorizontalDivider(color = statusColor.copy(alpha = 0.15f))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (vaccine.status != BabyVaccineStatus.TAKEN) {
                    FilledTonalButton(
                        onClick = onMarkTakenClick,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("baby_vaccine_taken_btn_${vaccine.id}")
                    ) {
                        Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Marcar Tomada", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onScheduleClick,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        modifier = Modifier.testTag("baby_vaccine_schedule_btn_${vaccine.id}")
                    ) {
                        Icon(Icons.Default.Alarm, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = if (vaccine.status == BabyVaccineStatus.SCHEDULED) "Reagendar" else "Agendar + Alarme",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                } else {
                    TextButton(
                        onClick = onResetPendingClick,
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)
                    ) {
                        Icon(Icons.Default.Schedule, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Voltar p/ Pendente", style = MaterialTheme.typography.labelSmall)
                    }
                }
                IconButton(
                    onClick = onDeleteClick,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Default.DeleteOutline,
                        contentDescription = "Remover vacina",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun EditBabyReferenceDateDialog(
    initialDateBr: String,
    initialIsBirthDate: Boolean,
    onDismiss: () -> Unit,
    onSave: (String, Boolean) -> Unit
) {
    var dateDigits by remember { mutableStateOf(OmniDateMaskUtils.normalizeToDigits(initialDateBr)) }
    var isBirthDate by remember { mutableStateOf(initialIsBirthDate) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Data Base do Calendário", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (isBirthDate) "Usando Data de Nascimento" else "Usando DPP (Gestação)",
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "Ative se o bebê já nasceu",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = isBirthDate, onCheckedChange = { isBirthDate = it })
                }
                MaskedDateTextField(
                    value = dateDigits,
                    onValueChange = { formatted, _ -> dateDigits = OmniDateMaskUtils.normalizeToDigits(formatted) },
                    label = if (isBirthDate) "Data de Nascimento (DD/MM/AAAA)" else "Data Prevista do Parto (DPP)",
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "baby_vaccine_ref_date_input"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val formatted = OmniDateMaskUtils.formatDigitsToDdMmYyyy(dateDigits)
                    onSave(formatted, isBirthDate)
                },
                enabled = OmniDateMaskUtils.digitsToEpochDayOrNull(dateDigits) != null
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun AddExtraBabyVaccineDialog(
    householdId: String,
    userId: String,
    babyName: String,
    referenceDateBr: String,
    onDismiss: () -> Unit,
    onSave: (BabyVaccineRecord) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var doseLabel by remember { mutableStateOf("Dose única") }
    var protectionInfo by remember { mutableStateOf("") }
    var ageMonthsStr by remember { mutableStateOf("2") }
    var ageLabel by remember { mutableStateOf("") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vacina Extra do Pediatra", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome da Vacina (ex.: Meningocócica B)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("extra_vaccine_name_input")
                )
                OutlinedTextField(
                    value = doseLabel,
                    onValueChange = { doseLabel = it },
                    label = { Text("Dose (ex.: 1ª dose, Reforço)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = ageMonthsStr,
                        onValueChange = { ageMonthsStr = it.filter { ch -> ch.isDigit() }.take(3) },
                        label = { Text("Idade (meses)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = ageLabel,
                        onValueChange = { ageLabel = it },
                        label = { Text("Quando tomar") },
                        placeholder = { Text("Ex.: 3 meses") },
                        singleLine = true,
                        modifier = Modifier.weight(1.4f)
                    )
                }
                OutlinedTextField(
                    value = protectionInfo,
                    onValueChange = { protectionInfo = it },
                    label = { Text("Protege contra (opcional)") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Clínica / Posto de Saúde / Observação do pediatra") },
                    modifier = Modifier.fillMaxWidth()
                )
                com.example.data.MapsPlaceSearchHelper(
                    query = notes,
                    defaultFallbackQuery = "Clínica de Vacinação Infantil",
                    onSelectSuggestion = { formattedLocation, _ ->
                        notes = formattedLocation
                    },
                    buttonTestTag = "extra_vaccine_search_maps_btn"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val months = (ageMonthsStr.toIntOrNull() ?: 0).coerceIn(0, 240)
                    val refEpoch = DateCalendarUtils.parseIsoOrBrDateToEpochDay(referenceDateBr)
                        ?: DateCalendarUtils.todayEpochDay()
                    val expected = BabyVaccineAiService.computeExpectedEpochDay(refEpoch, months)
                    val resolvedAgeLabel = ageLabel.trim().ifBlank {
                        if (months == 0) "Ao nascer" else "$months meses"
                    }
                    onSave(
                        BabyVaccineRecord(
                            householdId = householdId,
                            userId = userId,
                            name = name.trim(),
                            protectionInfo = protectionInfo.trim(),
                            doseLabel = doseLabel.trim().ifBlank { "Dose única" },
                            recommendedAgeLabel = resolvedAgeLabel,
                            recommendedAgeMonths = months,
                            expectedEpochDay = expected,
                            expectedDateBr = DateCalendarUtils.formatEpochDayPt(expected),
                            status = BabyVaccineStatus.PENDING,
                            isPediatricianExtra = true,
                            notes = notes.trim(),
                            memberName = babyName.trim()
                        )
                    )
                },
                enabled = name.trim().isNotBlank(),
                modifier = Modifier.testTag("extra_vaccine_save_btn")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun MarkVaccineTakenDialog(
    vaccine: BabyVaccineRecord,
    onDismiss: () -> Unit,
    onConfirm: (Long, String) -> Unit
) {
    var dateDigits by remember {
        mutableStateOf(OmniDateMaskUtils.epochDayToDigits(DateCalendarUtils.todayEpochDay()))
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirmar Vacina Tomada", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${vaccine.name} (${vaccine.doseLabel})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                MaskedDateTextField(
                    value = dateDigits,
                    onValueChange = { formatted, _ -> dateDigits = OmniDateMaskUtils.normalizeToDigits(formatted) },
                    label = "Data da Aplicação (DD/MM/AAAA)",
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val epoch = OmniDateMaskUtils.digitsToEpochDayOrNull(dateDigits) ?: DateCalendarUtils.todayEpochDay()
                    onConfirm(epoch, DateCalendarUtils.formatEpochDayPt(epoch))
                }
            ) {
                Text("Confirmar Tomada")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun ScheduleVaccineAgendaDialog(
    vaccine: BabyVaccineRecord,
    onDismiss: () -> Unit,
    onConfirm: (epochDay: Long, hour: Int, minute: Int) -> Unit
) {
    val initialEpoch = if (vaccine.expectedEpochDay > 0L) vaccine.expectedEpochDay else DateCalendarUtils.todayEpochDay()
    var dateDigits by remember { mutableStateOf(OmniDateMaskUtils.epochDayToDigits(initialEpoch)) }
    var hourText by remember { mutableStateOf("09") }
    var minuteText by remember { mutableStateOf("00") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Agendar Vacina + Alarme", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "${vaccine.name} (${vaccine.doseLabel}) • ${vaccine.recommendedAgeLabel}",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                MaskedDateTextField(
                    value = dateDigits,
                    onValueChange = { formatted, _ -> dateDigits = OmniDateMaskUtils.normalizeToDigits(formatted) },
                    label = "Data na Agenda (DD/MM/AAAA)",
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = hourText,
                        onValueChange = { hourText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Hora (0-23)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = minuteText,
                        onValueChange = { minuteText = it.filter { ch -> ch.isDigit() }.take(2) },
                        label = { Text("Minuto (0-59)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                var clinicSearchQuery by remember { mutableStateOf(vaccine.notes) }
                OutlinedTextField(
                    value = clinicSearchQuery,
                    onValueChange = { clinicSearchQuery = it },
                    label = { Text("📍 Posto de Saúde / Clínica (opcional)") },
                    placeholder = { Text("Ex.: Posto de Saúde, Clínica de Vacinas...") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                com.example.data.MapsPlaceSearchHelper(
                    query = clinicSearchQuery,
                    defaultFallbackQuery = "Posto de Vacinação ${vaccine.name}",
                    onSelectSuggestion = { formattedLocation, _ ->
                        clinicSearchQuery = formattedLocation
                    },
                    buttonTestTag = "schedule_vaccine_search_maps_btn"
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val epoch = OmniDateMaskUtils.digitsToEpochDayOrNull(dateDigits) ?: initialEpoch
                    val h = (hourText.toIntOrNull() ?: 9).coerceIn(0, 23)
                    val m = (minuteText.toIntOrNull() ?: 0).coerceIn(0, 59)
                    onConfirm(epoch, h, m)
                }
            ) {
                Text("Agendar + Lembrete")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}
