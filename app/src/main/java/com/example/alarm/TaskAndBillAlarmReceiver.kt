package com.example.alarm

import android.Manifest
import android.app.AlarmManager
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.net.Uri
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import com.example.R
import com.example.data.CustomizationRepository
import com.example.data.DateCalendarUtils
import com.example.data.DiabetesSlotCatalog
import com.example.data.HealthRepository
import com.example.data.InsulinScheduleConfig
import com.example.data.LocalOfflineStore
import com.example.widget.OmniHomeWidgetProvider
import java.util.Locale

class OmniBootCompletedReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action == Intent.ACTION_BOOT_COMPLETED ||
            action == "android.intent.action.QUICKBOOT_POWERON" ||
            action == Intent.ACTION_MY_PACKAGE_REPLACED
        ) {
            runCatching {
                AlarmScheduler.rescheduleAllActiveAlarms(context.applicationContext)
            }
        }
    }
}

class TaskAndBillAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action
        val notificationId = intent.getIntExtra(EXTRA_NOTIFICATION_ID, 1001)

        if (action == ACTION_STOP_ALARM) {
            TaskTonePreviewPlayer.stopAllAudio(context, dismissRingingNotification = true)
            runCatching {
                NotificationManagerCompat.from(context).cancel(notificationId)
            }
            return
        }

        if (action == ACTION_SNOOZE_ALARM) {
            val title = intent.getStringExtra(EXTRA_TITLE) ?: "Lembrete Omni"
            val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "Soneca de 5 minutos concluída."
            val soundUriStr = intent.getStringExtra(EXTRA_SOUND_URI) ?: ""
            val vibrateEnabled = intent.getBooleanExtra(EXTRA_VIBRATE, true)
            val isBillReminder = intent.getBooleanExtra(EXTRA_IS_BILL, false)
            val openGlucoseSlot = intent.getStringExtra(EXTRA_OPEN_GLUCOSE_SLOT).orEmpty()
            val isInsulinAlarm = intent.getBooleanExtra(EXTRA_IS_INSULIN_ALARM, false)
            val insulinConfigId = intent.getStringExtra(EXTRA_INSULIN_CONFIG_ID).orEmpty()
            val isBloodPressureAlarm = notificationId == BLOOD_PRESSURE_NOTIFICATION_ID ||
                intent.getBooleanExtra(EXTRA_IS_BLOOD_PRESSURE_ALARM, false) ||
                title.contains("Pressão Arterial", ignoreCase = true)
            val isGlucoseAlarm = notificationId == POST_MEAL_GLUCOSE_NOTIFICATION_ID ||
                openGlucoseSlot.isNotBlank() ||
                title.contains("Medir sua Glicemia", ignoreCase = true)

            val appContext = context.applicationContext
            val customRepo = CustomizationRepository(appContext)
            val cfg = customRepo.configFlow.value
            val currentUid = AlarmScheduler.resolveCurrentAuthenticatedMemberUid(appContext, cfg)
            val currentName = AlarmScheduler.resolveCurrentAuthenticatedMemberName(appContext, cfg, currentUid)
            val healthSettings = customRepo.healthSettingsForMember(currentUid)

            if (isBloodPressureAlarm && (
                    !healthSettings.bloodPressureEnabled ||
                        !healthSettings.bloodPressureReminderEnabled ||
                        AlarmScheduler.parseBloodPressureHourMinuteOrNull(healthSettings.bloodPressureReminderTime) == null
                    )
            ) {
                TaskTonePreviewPlayer.stopAllAudio(context, dismissRingingNotification = true)
                AlarmScheduler.cancelBloodPressureDailyReminder(context)
                AlarmScheduler.cancelPendingBroadcastById(context, notificationId)
                return
            }

            if ((isInsulinAlarm || insulinConfigId.isNotBlank()) && !healthSettings.diabetesEnabled) {
                TaskTonePreviewPlayer.stopAllAudio(context, dismissRingingNotification = true)
                if (insulinConfigId.isNotBlank()) {
                    AlarmScheduler.cancelInsulinScheduleAlarm(context, insulinConfigId)
                }
                AlarmScheduler.cancelPendingBroadcastById(context, notificationId)
                return
            }

            if (isGlucoseAlarm && !healthSettings.diabetesEnabled) {
                TaskTonePreviewPlayer.stopAllAudio(context, dismissRingingNotification = true)
                AlarmScheduler.cancelPostMealGlucoseAlarm(context)
                AlarmScheduler.cancelPendingBroadcastById(context, notificationId)
                return
            }

            TaskTonePreviewPlayer.stopAllAudio(context, dismissRingingNotification = true)
            runCatching {
                NotificationManagerCompat.from(context).cancel(notificationId)
            }
            AlarmScheduler.scheduleSnoozeAlarm(
                context = context,
                notificationId = notificationId,
                title = title,
                message = message,
                soundUriString = soundUriStr,
                vibrate = vibrateEnabled,
                isBillReminder = isBillReminder,
                snoozeMinutes = 5,
                openGlucoseSlot = openGlucoseSlot
            )
            return
        }

        val title = intent.getStringExtra(EXTRA_TITLE) ?: "Lembrete Omni"
        val message = intent.getStringExtra(EXTRA_MESSAGE) ?: "Você tem uma tarefa, conta ou medição agendada para agora."
        val isBillReminder = intent.getBooleanExtra(EXTRA_IS_BILL, false)
        val openGlucoseSlot = intent.getStringExtra(EXTRA_OPEN_GLUCOSE_SLOT).orEmpty()
        val isInsulinAlarm = intent.getBooleanExtra(EXTRA_IS_INSULIN_ALARM, false) ||
            title.contains("Hora da Insulina", ignoreCase = true)
        val insulinConfigId = intent.getStringExtra(EXTRA_INSULIN_CONFIG_ID).orEmpty()
        val isBloodPressureAlarm = notificationId == BLOOD_PRESSURE_NOTIFICATION_ID ||
            intent.getBooleanExtra(EXTRA_IS_BLOOD_PRESSURE_ALARM, false) ||
            title.contains("Pressão Arterial", ignoreCase = true)
        val isGlucoseAlarm = notificationId == POST_MEAL_GLUCOSE_NOTIFICATION_ID ||
            openGlucoseSlot.isNotBlank() ||
            title.contains("Medir sua Glicemia", ignoreCase = true)

        val appContext = context.applicationContext
        val customRepo = CustomizationRepository(appContext)
        val config = customRepo.configFlow.value
        val currentUid = AlarmScheduler.resolveCurrentAuthenticatedMemberUid(appContext, config)
        val currentName = AlarmScheduler.resolveCurrentAuthenticatedMemberName(appContext, config, currentUid)
        val healthSettings = customRepo.healthSettingsForMember(currentUid)

        // KILL-SWITCH 1: Pressão Arterial
        if (isBloodPressureAlarm && (
                !healthSettings.bloodPressureEnabled ||
                    !healthSettings.bloodPressureReminderEnabled ||
                    AlarmScheduler.parseBloodPressureHourMinuteOrNull(healthSettings.bloodPressureReminderTime) == null
                )
        ) {
            TaskTonePreviewPlayer.stopAllAudio(context, dismissRingingNotification = true)
            AlarmScheduler.cancelBloodPressureDailyReminder(context)
            AlarmScheduler.cancelPendingBroadcastById(context, notificationId)
            return
        }

        // KILL-SWITCH 2: Insulina (módulo desligado, horário inexistente/desativado ou pertencente a outro membro)
        if (isInsulinAlarm || insulinConfigId.isNotBlank()) {
            val healthRepo = HealthRepository(appContext)
            val matchedConfig = healthRepo.stateFlow.value.insulinConfigs.firstOrNull { cfg ->
                (insulinConfigId.isNotBlank() && cfg.id == insulinConfigId) ||
                    ("insulin_${cfg.id}").hashCode() == notificationId
            }
            val isValidForCurrentMember = healthSettings.diabetesEnabled &&
                matchedConfig != null &&
                matchedConfig.alarmEnabled &&
                AlarmScheduler.isInsulinConfigOwnedByCurrentMember(
                    context = appContext,
                    config = matchedConfig,
                    currentUid = currentUid,
                    currentName = currentName
                )
            if (!isValidForCurrentMember) {
                TaskTonePreviewPlayer.stopAllAudio(context, dismissRingingNotification = true)
                if (insulinConfigId.isNotBlank()) {
                    AlarmScheduler.cancelInsulinScheduleAlarm(context, insulinConfigId)
                }
                matchedConfig?.let { AlarmScheduler.cancelInsulinScheduleAlarm(context, it.id) }
                AlarmScheduler.cancelPendingBroadcastById(context, notificationId)
                return
            }
        }

        // KILL-SWITCH 3: Glicemia / Cronômetro 1h Pós-Refeição
        if (isGlucoseAlarm && !healthSettings.diabetesEnabled) {
            TaskTonePreviewPlayer.stopAllAudio(context, dismissRingingNotification = true)
            AlarmScheduler.cancelPostMealGlucoseAlarm(context)
            AlarmScheduler.cancelPendingBroadcastById(context, notificationId)
            return
        }

        val soundUriStr = intent.getStringExtra(EXTRA_SOUND_URI)
            ?: if (isBillReminder) config.billReminderSoundUri else config.taskAlarmSoundUri
        val vibrateEnabled = intent.getBooleanExtra(
            EXTRA_VIBRATE,
            if (isBillReminder) config.billVibrateEnabled else config.taskVibrateEnabled
        )

        if (notificationId == POST_MEAL_GLUCOSE_NOTIFICATION_ID) {
            runCatching {
                HealthRepository(appContext).markPostMealTimerFinished()
            }
        }

        AlarmScheduler.playCustomRingtoneAndVibrate(
            context = context,
            notificationId = notificationId,
            title = title,
            message = message,
            soundUriString = soundUriStr,
            vibrate = vibrateEnabled,
            isBillReminder = isBillReminder
        )
        AlarmScheduler.showImmediateNotification(
            context = context,
            notificationId = notificationId,
            title = title,
            message = message,
            soundUriString = soundUriStr,
            vibrate = vibrateEnabled,
            isBillReminder = isBillReminder,
            openGlucoseSlot = openGlucoseSlot
        )

        // Automatically re-schedule recurring daily reminders for the next day ONLY if module & reminder remain active
        if (notificationId == 7799 && config.morningSummaryEnabled) {
            runCatching {
                AlarmScheduler.scheduleMorningSummary(
                    context = context,
                    hour = config.morningSummaryHour,
                    minute = config.morningSummaryMinute
                )
            }
        } else if (isBloodPressureAlarm && healthSettings.bloodPressureEnabled && healthSettings.bloodPressureReminderEnabled) {
            runCatching {
                AlarmScheduler.scheduleBloodPressureDailyReminder(
                    context = context,
                    enabled = true,
                    reminderTimeRaw = healthSettings.bloodPressureReminderTime,
                    reminderEnabled = true
                )
            }
        } else if ((isInsulinAlarm || insulinConfigId.isNotBlank()) && healthSettings.diabetesEnabled) {
            runCatching {
                val healthRepo = HealthRepository(appContext)
                val cfg = healthRepo.stateFlow.value.insulinConfigs.firstOrNull {
                    (insulinConfigId.isNotBlank() && it.id == insulinConfigId) ||
                        ("insulin_${it.id}").hashCode() == notificationId
                }
                if (cfg != null &&
                    cfg.alarmEnabled &&
                    AlarmScheduler.isInsulinConfigOwnedByCurrentMember(appContext, cfg, currentUid, currentName)
                ) {
                    AlarmScheduler.scheduleSingleInsulinAlarm(appContext, cfg)
                }
            }
        }
    }

    companion object {
        const val BLOOD_PRESSURE_NOTIFICATION_ID = 7788
        const val POST_MEAL_GLUCOSE_NOTIFICATION_ID = 7701
        const val ACTION_STOP_ALARM = "com.auramanager.app.ACTION_STOP_ALARM"
        const val ACTION_SNOOZE_ALARM = "com.auramanager.app.ACTION_SNOOZE_ALARM"
        const val EXTRA_TITLE = "extra_alarm_title"
        const val EXTRA_MESSAGE = "extra_alarm_message"
        const val EXTRA_NOTIFICATION_ID = "extra_notification_id"
        const val EXTRA_SOUND_URI = "extra_sound_uri"
        const val EXTRA_VIBRATE = "extra_vibrate"
        const val EXTRA_IS_BILL = "extra_is_bill"
        const val EXTRA_OPEN_GLUCOSE_SLOT = "extra_open_glucose_slot"
        const val EXTRA_IS_INSULIN_ALARM = "extra_is_insulin_alarm"
        const val EXTRA_INSULIN_CONFIG_ID = "extra_insulin_config_id"
        const val EXTRA_IS_BLOOD_PRESSURE_ALARM = "extra_is_blood_pressure_alarm"
        const val CHANNEL_ID = "aura_financas_alarms_channel"
    }
}

object AlarmScheduler {

    private fun scheduleExactOrFallback(
        alarmManager: AlarmManager,
        triggerAtMillis: Long,
        pendingIntent: PendingIntent
    ) {
        val canExact = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            runCatching { alarmManager.canScheduleExactAlarms() }.getOrDefault(false)
        } else {
            true
        }
        if (canExact) {
            try {
                alarmManager.setExactAndAllowWhileIdle(
                    AlarmManager.RTC_WAKEUP,
                    triggerAtMillis,
                    pendingIntent
                )
                return
            } catch (_: SecurityException) {
            } catch (_: Exception) {
            }
        }
        alarmManager.setAndAllowWhileIdle(
            AlarmManager.RTC_WAKEUP,
            triggerAtMillis,
            pendingIntent
        )
    }

    /**
     * Ensures the notification channel exists. Since TaskTonePreviewPlayer handles centralized
     * audio playback (so the user can stop it immediately with "Parar Alarme"), we silence
     * the channel's duplicate OS sound to prevent double-playing or un-stoppable OS ringtones,
     * while optionally creating a custom sound channel for standard notifications.
     */
    fun ensureNotificationChannel(context: Context): String {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager
                ?: return TaskAndBillAlarmReceiver.CHANNEL_ID
            val channelId = "omni_controlled_alarms_v2"
            val channel = NotificationChannel(
                channelId,
                context.getString(R.string.alarm_channel_name),
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = context.getString(R.string.alarm_channel_desc)
                // Audio is played centrally by TaskTonePreviewPlayer so "Parar Alarme" stops it immediately
                setSound(null, null)
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
            return channelId
        }
        return TaskAndBillAlarmReceiver.CHANNEL_ID
    }

    /**
     * Recreates/updates a dedicated notification channel when the user chooses a custom audio file
     * from the phone for app notifications.
     */
    fun syncCustomNotificationChannel(context: Context, soundUriString: String, soundTitle: String) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
            val channelId = "omni_custom_notif_${soundUriString.hashCode()}"
            val channel = NotificationChannel(
                channelId,
                "Notificações Omni ($soundTitle)",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Canal de notificações com áudio personalizado do Omni"
                if (soundUriString.isNotBlank()) {
                    runCatching {
                        val attrs = AudioAttributes.Builder()
                            .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                            .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                            .build()
                        setSound(Uri.parse(soundUriString), attrs)
                    }
                }
                enableVibration(true)
            }
            manager.createNotificationChannel(channel)
        }
    }

    fun playCustomRingtoneAndVibrate(
        context: Context,
        soundUriString: String,
        vibrate: Boolean,
        notificationId: Int = 1001,
        title: String = "Alarme Omni",
        message: String = "Toque em Parar Alarme para silenciar.",
        isBillReminder: Boolean = false
    ) {
        TaskTonePreviewPlayer.startRingingAlarm(
            context = context,
            notificationId = notificationId,
            title = title,
            message = message,
            soundUriString = soundUriString,
            vibrate = vibrate,
            isBillReminder = isBillReminder
        )
    }

    fun scheduleSnoozeAlarm(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        soundUriString: String,
        vibrate: Boolean,
        isBillReminder: Boolean,
        snoozeMinutes: Int = 5,
        openGlucoseSlot: String = ""
    ): Boolean {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val triggerAtMillis = System.currentTimeMillis() + (snoozeMinutes * 60_000L)
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, title)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_MESSAGE, message)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, soundUriString)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, vibrate)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, isBillReminder)
            if (openGlucoseSlot.isNotBlank()) {
                putExtra(TaskAndBillAlarmReceiver.EXTRA_OPEN_GLUCOSE_SLOT, openGlucoseSlot)
            }
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun scheduleLoanDueAlarm(
        context: Context,
        loan: com.example.data.LoanRecord
    ): Boolean {
        if (!loan.reminderEnabled || loan.isSettled) {
            cancelLoanDueAlarm(context, loan.id)
            return false
        }
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val config = CustomizationRepository(context).configFlow.value
        val notificationId = ("loan_${loan.id}").hashCode()

        val hour = loan.reminderHour.coerceIn(0, 23)
        val minute = loan.reminderMinute.coerceIn(0, 59)
        val todayEpoch = DateCalendarUtils.todayEpochDay()
        val triggerAtMillis = if (loan.effectiveInstallmentCount == 0 && loan.singleDueDateEpochDay > 0L) {
            DateCalendarUtils.epochMillisForAlarm(loan.singleDueDateEpochDay, hour, minute)
        } else {
            val (y, m, _) = DateCalendarUtils.fromEpochDay(todayEpoch)
            val maxDay = DateCalendarUtils.daysInMonth(y, m)
            val dueEpochThisMonth = DateCalendarUtils.toEpochDay(y, m, loan.dueDayOfMonth.coerceIn(1, maxDay))
            val thisMonthMillis = DateCalendarUtils.epochMillisForAlarm(dueEpochThisMonth, hour, minute)
            if (thisMonthMillis > System.currentTimeMillis()) {
                thisMonthMillis
            } else {
                val nextYm = DateCalendarUtils.shiftYearMonth(String.format(Locale.US, "%04d-%02d", y, m), 1)
                val parts = nextYm.split("-")
                val ny = parts.getOrNull(0)?.toIntOrNull() ?: y
                val nm = (parts.getOrNull(1)?.toIntOrNull() ?: m).coerceIn(1, 12)
                val nMaxDay = DateCalendarUtils.daysInMonth(ny, nm)
                val nextEpoch = DateCalendarUtils.toEpochDay(ny, nm, loan.dueDayOfMonth.coerceIn(1, nMaxDay))
                DateCalendarUtils.epochMillisForAlarm(nextEpoch, hour, minute)
            }
        }
        if (triggerAtMillis <= System.currentTimeMillis()) return false

        val isReceivable = loan.type == "A_RECEBER"
        val title = if (isReceivable) {
            "💰 Empréstimo a Receber: ${loan.title}"
        } else {
            "🏦 Parcela de Empréstimo: ${loan.title}"
        }
        val instVal = String.format(Locale.US, "R$ %.2f", loan.estimatedInstallmentBrl)
        val personPart = loan.counterpartyName.takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()
        val message = if (isReceivable) {
            "Vencimento programado ($instVal$personPart). Registre o recebimento na aba Metas & Fixas."
        } else {
            "Vencimento da parcela ($instVal$personPart). Pague ou amortize na aba Metas & Fixas."
        }

        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, title)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_MESSAGE, message)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, config.billReminderSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, config.billVibrateEnabled)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, true)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelLoanDueAlarm(context: Context, loanId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val notificationId = ("loan_$loanId").hashCode()
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun scheduleCreditCardClosingAndDueAlarms(
        context: Context,
        account: com.example.data.BankAccount
    ) {
        if (account.isCashOrWallet() || account.creditLimitBrl <= 0.0 || !account.closingDueAlarmEnabled) {
            cancelCreditCardAlarms(context, account.id)
            return
        }
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val config = CustomizationRepository(context).configFlow.value
        val todayEpoch = DateCalendarUtils.todayEpochDay()
        val (y, m, _) = DateCalendarUtils.fromEpochDay(todayEpoch)

        fun nextTriggerMillisForDay(dayOfMonth: Int, hour: Int = 9, minute: Int = 0): Long {
            val maxDayThisMonth = DateCalendarUtils.daysInMonth(y, m)
            val thisEpoch = DateCalendarUtils.toEpochDay(y, m, dayOfMonth.coerceIn(1, maxDayThisMonth))
            val thisMillis = DateCalendarUtils.epochMillisForAlarm(thisEpoch, hour, minute)
            if (thisMillis > System.currentTimeMillis()) return thisMillis
            val nextYm = DateCalendarUtils.shiftYearMonth(String.format(Locale.US, "%04d-%02d", y, m), 1)
            val parts = nextYm.split("-")
            val ny = parts.getOrNull(0)?.toIntOrNull() ?: y
            val nm = (parts.getOrNull(1)?.toIntOrNull() ?: m).coerceIn(1, 12)
            val maxDayNextMonth = DateCalendarUtils.daysInMonth(ny, nm)
            val nextEpoch = DateCalendarUtils.toEpochDay(ny, nm, dayOfMonth.coerceIn(1, maxDayNextMonth))
            return DateCalendarUtils.epochMillisForAlarm(nextEpoch, hour, minute)
        }

        // 1) Closing Day Alarm
        val closingNotifId = ("card_close_${account.id}").hashCode()
        val closingMillis = nextTriggerMillisForDay(account.closingDay.coerceIn(1, 31), 9, 0)
        val closingIntent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "💳 Fechamento de Fatura: ${account.name}")
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_MESSAGE,
                "Hoje (dia ${account.closingDay}) fecha a fatura do cartão ${account.name}. Compras após hoje entram na próxima fatura."
            )
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, closingNotifId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, config.billReminderSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, config.billVibrateEnabled)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, true)
        }
        val closingPi = PendingIntent.getBroadcast(
            context,
            closingNotifId,
            closingIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            scheduleExactOrFallback(alarmManager, closingMillis, closingPi)
        } catch (_: Exception) {
        }

        // 2) Due Day Alarm
        val dueNotifId = ("card_due_${account.id}").hashCode()
        val dueMillis = nextTriggerMillisForDay(account.dueDay.coerceIn(1, 31), 9, 0)
        val dueIntent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "⚠️ Vencimento de Fatura: ${account.name}")
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_MESSAGE,
                "A fatura do cartão ${account.name} vence hoje (dia ${account.dueDay}). Confira e registre o pagamento em Finanças."
            )
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, dueNotifId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, config.billReminderSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, config.billVibrateEnabled)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, true)
        }
        val duePi = PendingIntent.getBroadcast(
            context,
            dueNotifId,
            dueIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        try {
            scheduleExactOrFallback(alarmManager, dueMillis, duePi)
        } catch (_: Exception) {
        }
    }

    fun cancelCreditCardAlarms(context: Context, accountId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        listOf("card_close_$accountId", "card_due_$accountId").forEach { key ->
            val notifId = key.hashCode()
            val intent = Intent(context, TaskAndBillAlarmReceiver::class.java)
            val pi = PendingIntent.getBroadcast(
                context,
                notifId,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
            alarmManager.cancel(pi)
        }
    }

    fun scheduleTaskAlarm(
        context: Context,
        taskId: String,
        title: String,
        category: String,
        dateEpochDay: Long,
        hour: Int,
        minute: Int,
        ringtoneCategory: String = "APP_DEFAULT"
    ): Boolean {
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val triggerAtMillis = DateCalendarUtils.epochMillisForAlarm(dateEpochDay, hour, minute)
        val config = CustomizationRepository(context).configFlow.value
        val resolvedSoundUri = when {
            ringtoneCategory.isBlank() || ringtoneCategory == "APP_DEFAULT" -> config.taskAlarmSoundUri
            ringtoneCategory.startsWith("content://") || ringtoneCategory.startsWith("file://") || ringtoneCategory.startsWith("android.resource://") -> ringtoneCategory
            else -> "TONE:$ringtoneCategory"
        }

        val notificationId = ("task_$taskId").hashCode()
        val formattedTime = DateCalendarUtils.formatTime(hour, minute)
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "⏰ $title • $formattedTime")
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_MESSAGE,
                "Categoria: $category • Omni Agenda"
            )
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, resolvedSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, config.taskVibrateEnabled)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, false)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (triggerAtMillis <= System.currentTimeMillis()) {
            return false
        }

        return try {
            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelTaskAlarm(context: Context, taskId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val notificationId = ("task_$taskId").hashCode()
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun scheduleMuralNoteAlarm(
        context: Context,
        noteId: String,
        title: String,
        importanceLabel: String,
        dueDateBr: String,
        dueTimeHHmm: String
    ): Boolean {
        val epochDay = DateCalendarUtils.parseIsoOrBrDateToEpochDay(dueDateBr) ?: return false
        val parts = dueTimeHHmm.split(":")
        val hour = parts.getOrNull(0)?.toIntOrNull()?.coerceIn(0, 23) ?: 9
        val minute = parts.getOrNull(1)?.toIntOrNull()?.coerceIn(0, 59) ?: 0
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val triggerAtMillis = DateCalendarUtils.epochMillisForAlarm(epochDay, hour, minute)
        if (triggerAtMillis <= System.currentTimeMillis()) return false
        val config = CustomizationRepository(context).configFlow.value
        val notificationId = ("mural_note_$noteId").hashCode()
        val formattedTime = DateCalendarUtils.formatTime(hour, minute)
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "📌 $title • $formattedTime")
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_MESSAGE,
                "Recado da Família ($importanceLabel) • Omni Mural"
            )
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, config.taskAlarmSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, config.taskVibrateEnabled)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, false)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelMuralNoteAlarm(context: Context, noteId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val notificationId = ("mural_note_$noteId").hashCode()
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    private const val SCHEDULER_PREFS_NAME = "aura_alarm_scheduler_prefs"
    private const val KEY_TRACKED_INSULIN_IDS = "tracked_insulin_config_ids"

    private fun isPlaceholderIdentity(raw: String): Boolean {
        val clean = raw.trim()
        if (clean.isEmpty()) return true
        return clean.equals("local_offline_user", ignoreCase = true) ||
            clean.equals("default", ignoreCase = true) ||
            clean.equals("Você", ignoreCase = true) ||
            clean.equals("Voce", ignoreCase = true) ||
            clean.equals("VO", ignoreCase = true) ||
            clean.equals("Família Omni", ignoreCase = true) ||
            clean.equals("Membro", ignoreCase = true) ||
            clean.equals("member_admin", ignoreCase = true)
    }

    fun resolveCurrentAuthenticatedMemberUid(
        context: Context,
        config: com.example.data.AppCustomizationConfig = CustomizationRepository(context.applicationContext).configFlow.value
    ): String {
        val authUid = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        }.getOrDefault("").trim()
        if (authUid.isNotBlank()) return authUid
        if (config.activeMemberUserId.isNotBlank()) return config.activeMemberUserId.trim()
        val profileUid = runCatching {
            LocalOfflineStore(context.applicationContext).userProfileFlow.value.uid.trim()
        }.getOrDefault("")
        return profileUid
    }

    fun resolveCurrentAuthenticatedMemberName(
        context: Context,
        config: com.example.data.AppCustomizationConfig = CustomizationRepository(context.applicationContext).configFlow.value,
        currentUid: String = resolveCurrentAuthenticatedMemberUid(context, config)
    ): String {
        val authName = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.displayName.orEmpty()
        }.getOrDefault("").trim()
        if (authName.isNotBlank() && !isPlaceholderIdentity(authName)) return authName
        if (config.profileName.isNotBlank() && !isPlaceholderIdentity(config.profileName)) {
            return config.profileName.trim()
        }
        val store = runCatching { LocalOfflineStore(context.applicationContext) }.getOrNull()
        if (currentUid.isNotBlank()) {
            val badgeName = store?.householdFlow?.value?.members
                ?.firstOrNull { it.userId == currentUid }
                ?.displayName?.trim().orEmpty()
            if (badgeName.isNotBlank() && !isPlaceholderIdentity(badgeName)) return badgeName
        }
        val profileName = store?.userProfileFlow?.value?.displayName?.trim().orEmpty()
        return if (!isPlaceholderIdentity(profileName)) profileName else ""
    }

    fun isInsulinConfigOwnedByCurrentMember(
        context: Context,
        config: InsulinScheduleConfig,
        currentUid: String = resolveCurrentAuthenticatedMemberUid(context),
        currentName: String = resolveCurrentAuthenticatedMemberName(context, currentUid = currentUid)
    ): Boolean {
        val cfgUid = config.memberId.trim()
        val cfgName = config.memberName.trim()
        val hasExplicitOwnerId = cfgUid.isNotBlank() && !isPlaceholderIdentity(cfgUid)
        val hasExplicitOwnerName = cfgName.isNotBlank() && !isPlaceholderIdentity(cfgName)

        if (!hasExplicitOwnerId && !hasExplicitOwnerName) {
            return true
        }

        val cleanCurrentUid = currentUid.trim().takeIf { !isPlaceholderIdentity(it) }.orEmpty()
        val cleanCurrentName = currentName.trim().takeIf { !isPlaceholderIdentity(it) }.orEmpty()

        if (cleanCurrentUid.isNotBlank() && (
                cfgUid.equals(cleanCurrentUid, ignoreCase = true) ||
                    cfgName.equals(cleanCurrentUid, ignoreCase = true)
                )
        ) {
            return true
        }
        if (cleanCurrentName.isNotBlank() && (
                cfgName.equals(cleanCurrentName, ignoreCase = true) ||
                    cfgUid.equals(cleanCurrentName, ignoreCase = true)
                )
        ) {
            return true
        }
        return false
    }

    fun cancelPendingBroadcastById(context: Context, notificationId: Int) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let { existing ->
            alarmManager.cancel(existing)
            runCatching { existing.cancel() }
        }
    }

    private fun getTrackedInsulinConfigIds(context: Context): Set<String> {
        val prefs = context.applicationContext.getSharedPreferences(SCHEDULER_PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_TRACKED_INSULIN_IDS, emptySet())?.toSet().orEmpty()
    }

    private fun recordTrackedInsulinConfigId(context: Context, configId: String) {
        if (configId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(SCHEDULER_PREFS_NAME, Context.MODE_PRIVATE)
        val updated = getTrackedInsulinConfigIds(context).toMutableSet().apply { add(configId) }
        prefs.edit().putStringSet(KEY_TRACKED_INSULIN_IDS, updated).apply()
    }

    private fun removeTrackedInsulinConfigId(context: Context, configId: String) {
        if (configId.isBlank()) return
        val prefs = context.applicationContext.getSharedPreferences(SCHEDULER_PREFS_NAME, Context.MODE_PRIVATE)
        val current = getTrackedInsulinConfigIds(context)
        if (configId in current) {
            val updated = current.toMutableSet().apply { remove(configId) }
            prefs.edit().putStringSet(KEY_TRACKED_INSULIN_IDS, updated).apply()
        }
    }

    fun schedulePostMealGlucoseAlarm(
        context: Context,
        triggerAtMillis: Long,
        mealLabel: String
    ): Boolean {
        val customRepo = CustomizationRepository(context.applicationContext)
        val currentUid = resolveCurrentAuthenticatedMemberUid(context, customRepo.configFlow.value)
        val healthSettings = customRepo.healthSettingsForMember(currentUid)
        if (!healthSettings.diabetesEnabled || triggerAtMillis <= System.currentTimeMillis()) {
            cancelPostMealGlucoseAlarm(context)
            return false
        }
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val config = customRepo.configFlow.value
        val notificationId = TaskAndBillAlarmReceiver.POST_MEAL_GLUCOSE_NOTIFICATION_ID
        val normalizedSlot = DiabetesSlotCatalog.slotForPostMealTimer(mealLabel, 3600)
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "🩸 Omni • Hora de Medir sua Glicemia ($normalizedSlot)!")
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_MESSAGE,
                "Completou 1h pós-refeição ($normalizedSlot). Toque para registrar sua medição de glicemia agora."
            )
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, config.taskAlarmSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, true)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, false)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_OPEN_GLUCOSE_SLOT, normalizedSlot)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelPostMealGlucoseAlarm(context: Context) {
        cancelPendingBroadcastById(context, TaskAndBillAlarmReceiver.POST_MEAL_GLUCOSE_NOTIFICATION_ID)
    }

    fun syncInsulinScheduleAlarms(
        context: Context,
        configs: List<InsulinScheduleConfig>
    ) {
        val appContext = context.applicationContext
        val customRepo = CustomizationRepository(appContext)
        val appConfig = customRepo.configFlow.value
        val currentUid = resolveCurrentAuthenticatedMemberUid(appContext, appConfig)
        val currentName = resolveCurrentAuthenticatedMemberName(appContext, appConfig, currentUid)
        val healthSettings = customRepo.healthSettingsForMember(currentUid)

        val currentIds = configs.map { it.id }.toSet()
        val staleIds = getTrackedInsulinConfigIds(appContext) - currentIds
        staleIds.forEach { staleId ->
            cancelInsulinScheduleAlarm(appContext, staleId)
        }

        if (!healthSettings.diabetesEnabled) {
            configs.forEach { cfg ->
                cancelInsulinScheduleAlarm(appContext, cfg.id)
            }
            return
        }

        for (cfg in configs) {
            if (cfg.alarmEnabled && isInsulinConfigOwnedByCurrentMember(appContext, cfg, currentUid, currentName)) {
                scheduleSingleInsulinAlarm(appContext, cfg)
            } else {
                cancelInsulinScheduleAlarm(appContext, cfg.id)
            }
        }
    }

    fun scheduleSingleInsulinAlarm(
        context: Context,
        config: InsulinScheduleConfig
    ): Boolean {
        val appContext = context.applicationContext
        val customRepo = CustomizationRepository(appContext)
        val appConfig = customRepo.configFlow.value
        val currentUid = resolveCurrentAuthenticatedMemberUid(appContext, appConfig)
        val currentName = resolveCurrentAuthenticatedMemberName(appContext, appConfig, currentUid)
        val healthSettings = customRepo.healthSettingsForMember(currentUid)

        if (!healthSettings.diabetesEnabled ||
            !config.alarmEnabled ||
            !isInsulinConfigOwnedByCurrentMember(appContext, config, currentUid, currentName)
        ) {
            cancelInsulinScheduleAlarm(context, config.id)
            return false
        }
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val notificationId = ("insulin_${config.id}").hashCode()

        val todayEpoch = DateCalendarUtils.todayEpochDay()
        val hour = config.alarmHour.coerceIn(0, 23)
        val minute = config.alarmMinute.coerceIn(0, 59)
        var triggerAtMillis = DateCalendarUtils.epochMillisForAlarm(todayEpoch, hour, minute)
        if (triggerAtMillis <= System.currentTimeMillis()) {
            triggerAtMillis = DateCalendarUtils.epochMillisForAlarm(todayEpoch + 1L, hour, minute)
        }

        val timeFormatted = DateCalendarUtils.formatTime(hour, minute)
        val ownerLabel = config.memberName.ifBlank { config.memberId }
        val memberPart = ownerLabel.takeIf { it.isNotBlank() && !isPlaceholderIdentity(it) }?.let { " • $it" }.orEmpty()
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_TITLE,
                "💉 Omni • Hora da Insulina: ${config.insulinType} (${config.defaultUnits} UI)"
            )
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_MESSAGE,
                "Horário programado: $timeFormatted$memberPart. Lembre-se de alternar o local de aplicação."
            )
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, appConfig.taskAlarmSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, true)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, false)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_INSULIN_ALARM, true)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_INSULIN_CONFIG_ID, config.id)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
            recordTrackedInsulinConfigId(appContext, config.id)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelInsulinScheduleAlarm(context: Context, configId: String) {
        val notificationId = ("insulin_$configId").hashCode()
        cancelPendingBroadcastById(context, notificationId)
        removeTrackedInsulinConfigId(context, configId)
    }

    fun scheduleSubscriptionReminder(
        context: Context,
        subscriptionId: String,
        title: String,
        amountFormatted: String,
        dueDayOfMonth: Int,
        reminderDaysBefore: Int,
        ringtoneCategory: String = "CONTAS"
    ): Boolean {
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val triggerAtMillis = DateCalendarUtils.nextDueAlarmMillis(dueDayOfMonth, reminderDaysBefore)
        val config = CustomizationRepository(context).configFlow.value
        val resolvedSoundUri = when {
            ringtoneCategory.isBlank() || ringtoneCategory == "APP_DEFAULT" || ringtoneCategory == "CONTAS" -> config.billReminderSoundUri
            ringtoneCategory.startsWith("content://") || ringtoneCategory.startsWith("file://") || ringtoneCategory.startsWith("android.resource://") -> ringtoneCategory
            else -> "TONE:$ringtoneCategory"
        }

        val notificationId = ("sub_$subscriptionId").hashCode()
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "Omni • Lembrete de Conta Fixa: $title")
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_MESSAGE,
                "Valor: $amountFormatted • Vencimento todo dia $dueDayOfMonth"
            )
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, resolvedSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, config.billVibrateEnabled)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, true)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return try {
            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelSubscriptionReminder(context: Context, subscriptionId: String) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val notificationId = ("sub_$subscriptionId").hashCode()
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun parseBloodPressureHourMinuteOrNull(reminderTimeRaw: String): Pair<Int, Int>? {
        val match = Regex("""(\d{1,2}):(\d{2})""").find(reminderTimeRaw.trim()) ?: return null
        val hour = match.groupValues.getOrNull(1)?.toIntOrNull() ?: return null
        val minute = match.groupValues.getOrNull(2)?.toIntOrNull() ?: return null
        if (hour !in 0..23 || minute !in 0..59) return null
        return hour to minute
    }

    fun scheduleBloodPressureDailyReminder(
        context: Context,
        enabled: Boolean,
        reminderTimeRaw: String,
        reminderEnabled: Boolean = true
    ): Boolean {
        val parsedTime = parseBloodPressureHourMinuteOrNull(reminderTimeRaw)
        if (!enabled || !reminderEnabled || parsedTime == null) {
            cancelBloodPressureDailyReminder(context)
            return false
        }
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val config = CustomizationRepository(context).configFlow.value
        val notificationId = TaskAndBillAlarmReceiver.BLOOD_PRESSURE_NOTIFICATION_ID
        val (hour, minute) = parsedTime
        val cleanTimeLabel = reminderTimeRaw.trim()

        val todayEpoch = DateCalendarUtils.todayEpochDay()
        var triggerAtMillis = DateCalendarUtils.epochMillisForAlarm(todayEpoch, hour, minute)
        if (triggerAtMillis <= System.currentTimeMillis()) {
            triggerAtMillis = DateCalendarUtils.epochMillisForAlarm(todayEpoch + 1L, hour, minute)
        }

        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "❤️ Omni • Hora de Aferir sua Pressão Arterial")
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_MESSAGE,
                "Lembrete diário ($cleanTimeLabel). Registre sua medição sistólica/diastólica na aba Saúde."
            )
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, config.taskAlarmSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, config.taskVibrateEnabled)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, false)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BLOOD_PRESSURE_ALARM, true)
        }
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelBloodPressureDailyReminder(context: Context) {
        val notificationId = TaskAndBillAlarmReceiver.BLOOD_PRESSURE_NOTIFICATION_ID
        runCatching {
            NotificationManagerCompat.from(context).cancel(notificationId)
        }
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
        PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )?.let { existing ->
            alarmManager.cancel(existing)
            runCatching { existing.cancel() }
        }
    }

    fun rescheduleAllActiveAlarms(context: Context) {
        val appContext = context.applicationContext
        val customRepo = CustomizationRepository(appContext)
        val config = customRepo.configFlow.value
        val store = LocalOfflineStore(appContext)
        val healthRepo = HealthRepository(appContext)

        val todayEpoch = DateCalendarUtils.todayEpochDay()
        val nowMs = System.currentTimeMillis()
        val tasks = store.tasksFlow.value
        val subscriptions = store.subscriptionsFlow.value
        val household = store.householdFlow.value

        tasks.forEach { task ->
            val completedToday = task.isCompletedOnDate(todayEpoch)
            val targetEpoch = if (task.dateEpochDay >= todayEpoch) task.dateEpochDay else todayEpoch
            val alarmMillis = DateCalendarUtils.epochMillisForAlarm(
                targetEpoch,
                task.alarmHour.toInt(),
                task.alarmMinute.toInt()
            )
            if (task.alarmEnabled && !task.isInbox && !completedToday && alarmMillis > nowMs) {
                scheduleTaskAlarm(
                    context = appContext,
                    taskId = task.id,
                    title = task.title,
                    category = task.category,
                    dateEpochDay = targetEpoch,
                    hour = task.alarmHour.toInt(),
                    minute = task.alarmMinute.toInt(),
                    ringtoneCategory = task.ringtoneCategory
                )
            }
        }

        subscriptions.forEach { sub ->
            if (sub.active) {
                scheduleSubscriptionReminder(
                    context = appContext,
                    subscriptionId = sub.id,
                    title = sub.title,
                    amountFormatted = String.format(Locale.US, "R$ %.2f", sub.amountBrl),
                    dueDayOfMonth = sub.dueDayOfMonth.toInt(),
                    reminderDaysBefore = sub.reminderDaysBefore.toInt(),
                    ringtoneCategory = sub.ringtoneCategory
                )
            }
        }

        val loans = store.loansFlow.value
        loans.forEach { loan ->
            if (loan.reminderEnabled && !loan.isSettled) {
                scheduleLoanDueAlarm(appContext, loan)
            } else {
                cancelLoanDueAlarm(appContext, loan.id)
            }
        }

        household.bankAccounts.forEach { acc ->
            scheduleCreditCardClosingAndDueAlarms(appContext, acc)
        }

        if (config.morningSummaryEnabled) {
            val tasksTodayCount = tasks.count { task ->
                !task.isInbox && task.occursOnEpochDay(todayEpoch) && !task.isCompletedOnDate(todayEpoch)
            }
            val currentDayOfMonth = java.time.LocalDate.ofEpochDay(todayEpoch).dayOfMonth.toLong()
            val billsTodayCount = subscriptions.count { it.active && it.dueDayOfMonth == currentDayOfMonth } +
                loans.count { !it.isSettled && it.dueDayOfMonth.toLong() == currentDayOfMonth }
            val shoppingPendingCount = household.muralItems.count { !it.isNote && !it.done }
            scheduleMorningSummary(
                context = appContext,
                hour = config.morningSummaryHour,
                minute = config.morningSummaryMinute,
                tasksCountToday = tasksTodayCount,
                billsDueTodayCount = billsTodayCount,
                shoppingItemsPendingCount = shoppingPendingCount
            )
        } else {
            cancelMorningSummary(appContext)
        }

        reconcileAndPurgeHealthAlarms(appContext)
    }

    /**
     * Varredura ativa de limpeza (Purge Sweep) e reconciliação de alarmes de Saúde.
     * Cancela explicitamente no AlarmManager todos os PendingIntents de Pressão Arterial (7788),
     * Glicemia Pós-Refeição (7701) e Insulina que não estejam ativos ou cujos módulos estejam
     * desligados para o membro autenticado neste aparelho, reagendando APENAS alarmes válidos
     * criados pelo próprio membro com o módulo ativo.
     */
    fun reconcileAndPurgeHealthAlarms(context: Context) {
        val appContext = context.applicationContext
        val customRepo = CustomizationRepository(appContext)
        val appConfig = customRepo.configFlow.value
        val currentUid = resolveCurrentAuthenticatedMemberUid(appContext, appConfig)
        val currentName = resolveCurrentAuthenticatedMemberName(appContext, appConfig, currentUid)
        val healthSettings = customRepo.healthSettingsForMember(currentUid)
        val healthRepo = HealthRepository(appContext)
        val healthState = healthRepo.stateFlow.value

        // 1. Limpeza de requestCodes legados / fixos de Pressão Arterial
        val legacyBpRequestCodes = listOf(
            TaskAndBillAlarmReceiver.BLOOD_PRESSURE_NOTIFICATION_ID,
            ("bp_reminder").hashCode(),
            ("bp_daily").hashCode(),
            ("bp_2130").hashCode(),
            ("blood_pressure_daily").hashCode()
        )
        val hasValidBpAlarm = healthSettings.bloodPressureEnabled &&
            healthSettings.bloodPressureReminderEnabled &&
            parseBloodPressureHourMinuteOrNull(healthSettings.bloodPressureReminderTime) != null

        if (!hasValidBpAlarm) {
            cancelBloodPressureDailyReminder(appContext)
            legacyBpRequestCodes.forEach { code ->
                cancelPendingBroadcastById(appContext, code)
            }
        } else {
            legacyBpRequestCodes
                .filter { it != TaskAndBillAlarmReceiver.BLOOD_PRESSURE_NOTIFICATION_ID }
                .forEach { code -> cancelPendingBroadcastById(appContext, code) }
            scheduleBloodPressureDailyReminder(
                context = appContext,
                enabled = true,
                reminderTimeRaw = healthSettings.bloodPressureReminderTime,
                reminderEnabled = true
            )
        }

        // 2. Limpeza e reconciliação de Diabetes (Cronômetro 1h Glicemia + Horários de Insulina)
        val legacyInsulinConfigIds = listOf(
            "default",
            "basal",
            "bolus",
            "ins_default",
            "inscfg_default",
            "insulin_default",
            "ins_basal",
            "ins_bolus"
        )
        val allKnownInsulinIds = (
            healthState.insulinConfigs.map { it.id } +
                getTrackedInsulinConfigIds(appContext) +
                legacyInsulinConfigIds
            ).filter { it.isNotBlank() }.distinct()

        if (!healthSettings.diabetesEnabled) {
            cancelPostMealGlucoseAlarm(appContext)
            allKnownInsulinIds.forEach { cfgId ->
                cancelInsulinScheduleAlarm(appContext, cfgId)
            }
        } else {
            val timer = healthState.postMealTimer
            if (timer.isRunning && !timer.isPaused && timer.targetEndEpochMillis > System.currentTimeMillis()) {
                schedulePostMealGlucoseAlarm(
                    context = appContext,
                    triggerAtMillis = timer.targetEndEpochMillis,
                    mealLabel = timer.mealLabel
                )
            } else {
                cancelPostMealGlucoseAlarm(appContext)
            }

            val validCurrentIds = healthState.insulinConfigs.map { it.id }.toSet()
            (allKnownInsulinIds - validCurrentIds).forEach { staleId ->
                cancelInsulinScheduleAlarm(appContext, staleId)
            }
            for (cfg in healthState.insulinConfigs) {
                if (cfg.alarmEnabled && isInsulinConfigOwnedByCurrentMember(appContext, cfg, currentUid, currentName)) {
                    scheduleSingleInsulinAlarm(appContext, cfg)
                } else {
                    cancelInsulinScheduleAlarm(appContext, cfg.id)
                }
            }
        }
    }

    fun scheduleMorningSummary(
        context: Context,
        hour: Int,
        minute: Int,
        tasksCountToday: Int = 0,
        billsDueTodayCount: Int = 0,
        shoppingItemsPendingCount: Int = 0
    ): Boolean {
        ensureNotificationChannel(context)
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return false
        val config = CustomizationRepository(context).configFlow.value
        val notificationId = 7799

        val todayEpoch = DateCalendarUtils.todayEpochDay()
        var triggerAtMillis = DateCalendarUtils.epochMillisForAlarm(todayEpoch, hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        if (triggerAtMillis <= System.currentTimeMillis()) {
            triggerAtMillis = DateCalendarUtils.epochMillisForAlarm(todayEpoch + 1L, hour.coerceIn(0, 23), minute.coerceIn(0, 59))
        }

        val summaryParts = buildList {
            add("📋 $tasksCountToday compromisso(s) na agenda")
            add("💳 $billsDueTodayCount conta(s)/fatura(s) vencendo hoje")
            add("🛒 $shoppingItemsPendingCount item(ns) pendente(s) no Mural da Família")
        }

        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "☀️ Bom dia! Resumo Matinal Omni")
            putExtra(
                TaskAndBillAlarmReceiver.EXTRA_MESSAGE,
                summaryParts.joinToString(" • ")
            )
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, config.billReminderSoundUri)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, config.billVibrateEnabled)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, true)
        }

        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return try {
            scheduleExactOrFallback(alarmManager, triggerAtMillis, pendingIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun cancelMorningSummary(context: Context) {
        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as? AlarmManager ?: return
        val notificationId = 7799
        val intent = Intent(context, TaskAndBillAlarmReceiver::class.java)
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.cancel(pendingIntent)
    }

    fun showImmediateNotification(
        context: Context,
        notificationId: Int,
        title: String,
        message: String,
        soundUriString: String = "",
        vibrate: Boolean = true,
        isBillReminder: Boolean = false,
        openGlucoseSlot: String = ""
    ) {
        val channelId = ensureNotificationChannel(context)
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) return
        }

        val openAppIntent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (openGlucoseSlot.isNotBlank()) {
                putExtra(OmniHomeWidgetProvider.EXTRA_WIDGET_ACTION, OmniHomeWidgetProvider.WIDGET_ACTION_OPEN_GLUCOSE)
                putExtra(TaskAndBillAlarmReceiver.EXTRA_OPEN_GLUCOSE_SLOT, openGlucoseSlot)
            }
        }
        val contentPendingIntent = PendingIntent.getActivity(
            context,
            notificationId,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            action = TaskAndBillAlarmReceiver.ACTION_STOP_ALARM
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
        }
        val stopPendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 10_000,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val snoozeIntent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            action = TaskAndBillAlarmReceiver.ACTION_SNOOZE_ALARM
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, notificationId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, title)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_MESSAGE, message)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_SOUND_URI, soundUriString)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_VIBRATE, vibrate)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_BILL, isBillReminder)
            if (openGlucoseSlot.isNotBlank()) {
                putExtra(TaskAndBillAlarmReceiver.EXTRA_OPEN_GLUCOSE_SLOT, openGlucoseSlot)
            }
        }
        val snoozePendingIntent = PendingIntent.getBroadcast(
            context,
            notificationId + 20_000,
            snoozeIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_lock_idle_alarm)
            .setContentTitle(title)
            .setContentText(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setContentIntent(contentPendingIntent)
            .setDeleteIntent(stopPendingIntent)

        if (openGlucoseSlot.isNotBlank()) {
            builder.addAction(
                android.R.drawable.ic_input_add,
                "Registrar Glicemia",
                contentPendingIntent
            )
        }

        builder
            .addAction(
                android.R.drawable.ic_media_pause,
                "Parar Alarme",
                stopPendingIntent
            )
            .addAction(
                android.R.drawable.ic_popup_reminder,
                "Soneca (5 min)",
                snoozePendingIntent
            )

        if (vibrate) {
            builder.setVibrate(longArrayOf(0L, 350L, 150L, 350L))
        }

        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
        }
    }
}
