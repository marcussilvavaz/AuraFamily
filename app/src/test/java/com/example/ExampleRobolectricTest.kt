package com.example

import android.Manifest
import android.app.AlarmManager
import android.app.Application
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import com.example.alarm.AlarmScheduler
import com.example.alarm.TaskAndBillAlarmReceiver
import com.example.data.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `verify app_name resource and Structured color catalog`() {
        val appName = context.getString(R.string.app_name)
        assertEquals("Omni", appName)
        assertTrue(CustomizationCatalog.structuredAppColors.size >= 8)
    }

    @Test
    fun `verify Structured layout modes Completo Simplificado Minimo and Daily State persistence`() {
        val repo = CustomizationRepository(context)

        // Test Layout Modes: Completo -> Simplificado -> Mínimo
        repo.updateAgendaLayoutMode(AgendaLayoutMode.SIMPLIFICADO)
        assertEquals(AgendaLayoutMode.SIMPLIFICADO, repo.configFlow.value.agendaLayoutMode)

        repo.updateAgendaLayoutMode(AgendaLayoutMode.MINIMO)
        assertEquals(AgendaLayoutMode.MINIMO, repo.configFlow.value.agendaLayoutMode)

        repo.updateAgendaLayoutMode(AgendaLayoutMode.COMPLETO)
        assertEquals(AgendaLayoutMode.COMPLETO, repo.configFlow.value.agendaLayoutMode)

        // Test Structured App Color change
        val royalBlueHex = 0xFF0077E6
        repo.updateStructuredAppColor(royalBlueHex)
        assertEquals(royalBlueHex, repo.configFlow.value.hubColorHex)
        assertEquals(royalBlueHex, repo.configFlow.value.agendaColorHex)

        // Test Daily State ("Acordei" & "Modo Dia Difícil" freezing streak)
        val dateIso = "2026-11-20"
        repo.recordWokeUp(dateIso, "06:30")
        assertEquals("06:30", repo.configFlow.value.dailyStateFor(dateIso).wokeUpAt)

        repo.toggleHardDayMode(dateIso)
        val hardDayState = repo.configFlow.value.dailyStateFor(dateIso)
        assertTrue(hardDayState.hardDayModeActive)
        assertTrue(hardDayState.streakFrozen)
    }

    @Test
    fun `verify Health Module trackers clinical records and pregnancy calculator`() {
        val healthRepo = HealthRepository(context)
        val epochDay = DateCalendarUtils.todayEpochDay()
        val dateIso = DateCalendarUtils.formatIsoDate(epochDay)

        // 1. Daily Trackers progress
        val firstTracker = healthRepo.stateFlow.value.trackers.first()
        val beforeVal = healthRepo.stateFlow.value.trackerProgressByDate[dateIso]?.get(firstTracker.id) ?: 0
        healthRepo.incrementTrackerProgress(dateIso, firstTracker.id, 1)
        val afterVal = healthRepo.stateFlow.value.trackerProgressByDate[dateIso]?.get(firstTracker.id) ?: 0
        assertTrue(afterVal > beforeVal)

        // 2. Glucose & Blood Pressure records
        healthRepo.addGlucoseRecord(
            dateEpochDay = epochDay,
            timeHHmm = "08:30",
            slot = DiabetesSlotCatalog.JEJUM,
            valueMgDl = 94,
            notes = "Medição em jejum normal",
            privacyScope = PrivacyScope.PERSONAL
        )
        val addedGlucose = healthRepo.stateFlow.value.glucoseRecords.first { it.valueMgDl == 94 }
        assertEquals(94, addedGlucose.valueMgDl)
        assertEquals("Normal (Jejum)", addedGlucose.statusLabel())

        healthRepo.addBloodPressureRecord(
            dateEpochDay = epochDay,
            timeHHmm = "21:00",
            systolic = 116,
            diastolic = 74,
            pulseBpm = 70,
            notes = "Antes de dormir",
            privacyScope = PrivacyScope.PERSONAL
        )
        val addedBp = healthRepo.stateFlow.value.bloodPressureRecords.first { it.systolic == 116 && it.diastolic == 74 }
        assertEquals(116, addedBp.systolic)
        assertEquals(74, addedBp.diastolic)
        assertEquals("Ótima / Normal", addedBp.statusLabel())

        // 3. Pregnancy Calculator
        val preg = PregnancyCalculator.calculateFromDpp("2027-03-15")
        assertTrue(preg.currentWeek in 1..42)
    }

    @Test
    fun `verify Private Diary hourly entries 3-shift quotes and AI Support Letter fallback`() = runBlocking {
        val diaryRepo = PrivateDiaryRepository(context)
        val epochDay = DateCalendarUtils.todayEpochDay()

        // 1. Shift classification (Manhã 05-11, Tarde 12-17, Noite 18-04)
        assertEquals(DayShift.MORNING, DayShift.fromHour(7))
        assertEquals(DayShift.AFTERNOON, DayShift.fromHour(14))
        assertEquals(DayShift.NIGHT, DayShift.fromHour(21))
        assertEquals(DayShift.NIGHT, DayShift.fromHour(2))

        // 2. Non-repeating consecutive shift quote rotation
        val firstQuote = diaryRepo.stateFlow.value.currentShiftQuote
        diaryRepo.refreshShiftQuote(forceNewQuote = true)
        val secondQuote = diaryRepo.stateFlow.value.currentShiftQuote
        assertNotEquals(firstQuote, secondQuote)

        // 3. Multiple hourly entries on the same day
        diaryRepo.addDiaryEntry(
            epochDay = epochDay,
            hour = 9,
            minute = 15,
            moodId = "CALM",
            symptomTags = listOf("Boa disposição", "Paz interior"),
            freeText = "Manhã produtiva e organizada."
        )
        diaryRepo.addDiaryEntry(
            epochDay = epochDay,
            hour = 18,
            minute = 45,
            moodId = "TIRED",
            symptomTags = listOf("Fadiga muscular"),
            freeText = "Fim de tarde mais cansativo."
        )
        val dayEntries = diaryRepo.stateFlow.value.entries.filter { it.epochDay == epochDay }
        assertTrue(dayEntries.size >= 2)

        // 4. Support Letter generation & saving
        val letter = diaryRepo.generatePersonalizedSupportLetter("Camila", epochDay)
        assertTrue(letter.content.isNotBlank())
        diaryRepo.saveSupportLetterToHistory(letter)
        assertTrue(diaryRepo.stateFlow.value.savedSupportLetters.any { it.id == letter.id })
    }

    @Test
    fun `verify Global Voice Command Interpreter parses Expense Task and Diary commands`() {
        // 1. Financial Expense Voice Command -> Finance Integration
        val expenseDraft = VoiceCommandInterpreter.parseTranscript("Gastei 85,50 reais na farmácia hoje")
        assertEquals(VoiceIntentType.EXPENSE, expenseDraft.detectedIntent)
        assertEquals(85.50, expenseDraft.expenseAmountBrl, 0.01)
        assertEquals("Farmácia", expenseDraft.expenseCategory)

        // 2. Agenda Task Voice Command -> Agenda Integration
        val taskDraft = VoiceCommandInterpreter.parseTranscript("Agendar tarefa reunião de planejamento às 14:30")
        assertEquals(VoiceIntentType.TASK, taskDraft.detectedIntent)
        assertEquals(14, taskDraft.taskHour)
        assertEquals(30, taskDraft.taskMinute)

        // 3. Private Diary Voice Command -> Diary Integration
        val diaryDraft = VoiceCommandInterpreter.parseTranscript("Registrar no diário que hoje estou me sentindo calmo e tranquilo")
        assertEquals(VoiceIntentType.DIARY, diaryDraft.detectedIntent)
        assertEquals("CALM", diaryDraft.diaryMoodId)
    }

    @Test
    fun `verify independent colors for 5 modules theme suggestions and organic visual styles`() {
        val repo = CustomizationRepository(context)

        // 1. Apply a curated theme suggestion and verify all 5 modules receive their preset palette
        val lavenderTheme = CustomizationCatalog.presets.first { it.id == "LAVENDER_CALM" }
        repo.applyThemePreset(lavenderTheme)
        assertEquals(lavenderTheme.hubColorHex, repo.configFlow.value.colorForModule(AppModuleId.HUB))
        assertEquals(lavenderTheme.agendaColorHex, repo.configFlow.value.colorForModule(AppModuleId.AGENDA))
        assertEquals(lavenderTheme.healthColorHex, repo.configFlow.value.colorForModule(AppModuleId.HEALTH))
        assertEquals(lavenderTheme.diaryColorHex, repo.configFlow.value.colorForModule(AppModuleId.DIARY))
        assertEquals(lavenderTheme.financeColorHex, repo.configFlow.value.colorForModule(AppModuleId.FINANCE))

        // 2. Customize each of the 5 modules independently
        repo.updateModuleColor(AppModuleId.HUB, 0xFF118D5F)
        repo.updateModuleColor(AppModuleId.AGENDA, 0xFFE88378)
        repo.updateModuleColor(AppModuleId.HEALTH, 0xFF00A896)
        repo.updateModuleColor(AppModuleId.DIARY, 0xFF8B5CF6)
        repo.updateModuleColor(AppModuleId.FINANCE, 0xFFE09F3E)

        assertEquals(0xFF118D5F, repo.configFlow.value.hubColorHex)
        assertEquals(0xFFE88378, repo.configFlow.value.agendaColorHex)
        assertEquals(0xFF00A896, repo.configFlow.value.healthColorHex)
        assertEquals(0xFF8B5CF6, repo.configFlow.value.diaryColorHex)
        assertEquals(0xFFE09F3E, repo.configFlow.value.financeColorHex)

        // 3. Switch between the 3 selectable Organic Visual Styles
        repo.updateOrganicVisualStyle(OrganicVisualStyle.TRANSLUCIDO_GLASS)
        assertEquals(OrganicVisualStyle.TRANSLUCIDO_GLASS, repo.configFlow.value.organicVisualStyle)
        assertEquals(20, repo.configFlow.value.cardCornerRadiusDp)

        repo.updateOrganicVisualStyle(OrganicVisualStyle.MINIMALISTA_ACOLHEDOR)
        assertEquals(OrganicVisualStyle.MINIMALISTA_ACOLHEDOR, repo.configFlow.value.organicVisualStyle)
        assertEquals(10, repo.configFlow.value.cardCornerRadiusDp)

        repo.updateOrganicVisualStyle(OrganicVisualStyle.ORGANICO_FLUIDO)
        assertEquals(OrganicVisualStyle.ORGANICO_FLUIDO, repo.configFlow.value.organicVisualStyle)
        assertEquals(24, repo.configFlow.value.cardCornerRadiusDp)
    }

    @Test
    fun `verify AppUpdateManager semantic version comparison and GitHub Releases Omni apk validation`() {
        // Required semantic comparison cases:
        // v1.12.15 vs 1.12.15 = false
        assertFalse(AppUpdateManager.isRemoteVersionStrictlyNewer("v1.12.15", "1.12.15"))
        // v1.12.15 vs 1.13.2 = false
        assertFalse(AppUpdateManager.isRemoteVersionStrictlyNewer("v1.12.15", "1.13.2"))
        // v1.13.2 vs 1.13.1 = true
        assertTrue(AppUpdateManager.isRemoteVersionStrictlyNewer("v1.13.2", "1.13.1"))

        // Additional edge cases (uppercase V, build suffixes, equal/older/newer versions)
        assertFalse(AppUpdateManager.isRemoteVersionStrictlyNewer("V1.13.2", "1.13.2"))
        assertFalse(AppUpdateManager.isRemoteVersionStrictlyNewer("v1.13.2-b30", "1.13.2"))
        assertTrue(AppUpdateManager.isRemoteVersionStrictlyNewer("v1.13.3", "1.13.2"))
        assertTrue(AppUpdateManager.isRemoteVersionStrictlyNewer("V2.0.0", "1.13.2"))

        // Seed a legacy URL in SharedPreferences and verify AppUpdateManager purges it on init
        val prefs = context.getSharedPreferences("aura_app_update_prefs", Context.MODE_PRIVATE)
        prefs.edit()
            .putString("custom_download_url", "https://tmpfiles.org/dl/12345/AuraFinancas-old.apk")
            .putString("last_uploaded_apk_url", "https://ais-pre-4si6mi2cx6qcf46zmdgzwc-153058406669.us-east1.run.app")
            .apply()

        val updateManager = AppUpdateManager(context)
        assertFalse(prefs.contains("custom_download_url"))
        assertFalse(prefs.contains("last_uploaded_apk_url"))
        assertEquals("", updateManager.uiState.value.customDownloadUrl)
        assertFalse(updateManager.uiState.value.canTriggerUpdate)

        // 1. Older GitHub release (v1.12.15 vs installed 1.13.2) must NOT trigger update
        val olderGitHubJson = """
            {
              "tag_name": "v1.12.15",
              "draft": false,
              "body": "Release antiga",
              "assets": [
                {
                  "name": "Omni.apk",
                  "state": "uploaded",
                  "browser_download_url": "https://github.com/marcussilvavaz/AuraFamily/releases/download/v1.12.15/Omni.apk"
                }
              ]
            }
        """.trimIndent()
        val olderRelease = AppUpdateManager.parseGitHubReleaseJson(olderGitHubJson)
        updateManager.handleRemoteReleaseForTesting(
            remote = olderRelease!!,
            installedVersionNameOverride = "1.13.2"
        )
        assertFalse(updateManager.uiState.value.isUpdateAvailable)
        assertFalse(updateManager.uiState.value.canTriggerUpdate)
        assertEquals("", updateManager.getEffectiveExternalDownloadUrl())

        // 2. Newer GitHub release without Omni.apk asset must NOT enable banner or update button
        val missingAssetJson = """
            {
              "tag_name": "v1.13.3",
              "draft": false,
              "body": "Release em processamento sem APK",
              "assets": []
            }
        """.trimIndent()
        val missingAssetRelease = AppUpdateManager.parseGitHubReleaseJson(missingAssetJson)
        updateManager.handleRemoteReleaseForTesting(
            remote = missingAssetRelease!!,
            installedVersionNameOverride = "1.13.2"
        )
        assertFalse(updateManager.uiState.value.isUpdateAvailable)
        assertFalse(updateManager.uiState.value.canTriggerUpdate)

        // 3. Strictly newer GitHub release (v1.13.2 vs installed 1.13.1) WITH valid Omni.apk asset MUST trigger update
        val newerGitHubJson = """
            {
              "tag_name": "v1.13.2",
              "draft": false,
              "body": "VERSION_CODE:30\n• Correção de atualização OTA via GitHub Releases",
              "assets": [
                {
                  "name": "Omni.apk",
                  "state": "uploaded",
                  "browser_download_url": "https://github.com/marcussilvavaz/AuraFamily/releases/download/v1.13.2/Omni.apk"
                }
              ]
            }
        """.trimIndent()
        val newerRelease = AppUpdateManager.parseGitHubReleaseJson(newerGitHubJson)
        updateManager.handleRemoteReleaseForTesting(
            remote = newerRelease!!,
            installedVersionNameOverride = "1.13.1"
        )

        val stateAfterNewer = updateManager.uiState.value
        assertTrue(stateAfterNewer.isUpdateAvailable)
        assertTrue(stateAfterNewer.canTriggerUpdate)
        assertEquals("1.13.2", stateAfterNewer.remoteRelease?.versionName)
        assertEquals(
            "https://github.com/marcussilvavaz/AuraFamily/releases/download/v1.13.2/Omni.apk",
            updateManager.getEffectiveExternalDownloadUrl()
        )

        // Snooze ("Depois") and Reopen modal
        updateManager.dismissModalForSession()
        assertTrue(updateManager.uiState.value.isModalDismissedForSession)
        assertTrue(updateManager.uiState.value.canTriggerUpdate)

        updateManager.reopenUpdateModal()
        assertFalse(updateManager.uiState.value.isModalDismissedForSession)

        // Acknowledge clears pending update cache
        updateManager.acknowledgeCurrentRevisionOnThisDevice()
        assertFalse(updateManager.uiState.value.isUpdateAvailable)
        assertFalse(updateManager.uiState.value.canTriggerUpdate)
        assertTrue(updateManager.suggestedApkFileName().endsWith(".apk"))
    }

    @Test
    fun `verify GeminiResilientClient extractResponseText skips thought parts and handles fallback`() {
        val withThoughtsJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "thought": true, "text": "Raciocínio interno secreto" },
                      { "text": "Primeira parte visível" },
                      { "text": "Segunda parte visível" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        val extracted = GeminiResilientClient.extractResponseText(withThoughtsJson)
        assertEquals("Primeira parte visível\nSegunda parte visível", extracted)
        assertFalse(extracted.contains("Raciocínio interno secreto"))

        val thoughtOnlyJson = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [
                      { "thought": true, "text": "Fallback final" }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()
        assertEquals("Fallback final", GeminiResilientClient.extractResponseText(thoughtOnlyJson))
        assertEquals("", GeminiResilientClient.extractResponseText(""))
    }

    @Test
    fun `verify GeminiResilientClient 7-model cascade advances across 503 429 404 empty and timeouts`() = runBlocking {
        GeminiResilientClient.clearCooldownsForTesting()

        // Confirm exact 7-model cascade and exclusion of discontinued/paid-only models
        assertEquals(
            listOf(
                "gemini-4-hydrogen",
                "gemini-3.8-flash",
                "gemini-3.6-flash",
                "gemini-3.5-flash-lite",
                "gemini-3.1-flash-lite",
                "gemini-3-flash-preview",
                "gemini-3.1-pro-preview"
            ),
            GeminiResilientClient.GEMINI_MODEL_CASCADE
        )
        assertFalse(GeminiResilientClient.GEMINI_MODEL_CASCADE.contains("gemini-2.5-flash"))
        assertFalse(GeminiResilientClient.GEMINI_MODEL_CASCADE.contains("gemini-2.5-pro"))
        assertFalse(GeminiResilientClient.GEMINI_MODEL_CASCADE.contains("gemini-4-carbon"))
        assertFalse(GeminiResilientClient.GEMINI_MODEL_CASCADE.contains("gemini-4-neon"))
        assertFalse(GeminiResilientClient.GEMINI_MODEL_CASCADE.contains("gemini-4-argon"))

        val calledModels = mutableListOf<String>()
        var observedConnectTimeout = 0
        var observedReadTimeout = 0
        var observedNormalizedBody = ""

        val successPayload = """{"candidates":[{"content":{"parts":[{"text":"Resposta válida do modelo 4"}]}}]}"""
        val thoughtOnlyPayload = """{"candidates":[{"content":{"parts":[{"thought":true,"text":"apenas pensamento"}]}}]}"""

        val result = GeminiResilientClient.generateContentInternal(
            apiKey = "AIzaSyValidTestKey1234567890",
            requestJsonBody = """{"contents":[{"parts":[{"text":"Olá"}]}]}""",
            attemptExecutor = { _, model, body, connectMs, readMs ->
                calledModels.add(model)
                observedConnectTimeout = connectMs
                observedReadTimeout = readMs
                observedNormalizedBody = body
                when (model) {
                    "gemini-4-hydrogen" -> GeminiResilientClient.GeminiHttpResult(
                        isSuccess = false,
                        statusCode = 503,
                        rawErrorMessage = "The model is overloaded. Please try again later.",
                        usedModel = model,
                        isHighDemandError = true
                    )
                    "gemini-3.8-flash" -> GeminiResilientClient.GeminiHttpResult(
                        isSuccess = false,
                        statusCode = 429,
                        rawErrorMessage = "Resource exhausted quota",
                        usedModel = model,
                        isHighDemandError = true
                    )
                    "gemini-3.6-flash" -> GeminiResilientClient.GeminiHttpResult(
                        isSuccess = false,
                        statusCode = 404,
                        rawErrorMessage = "Model not found",
                        usedModel = model,
                        isHighDemandError = false
                    )
                    "gemini-3.5-flash-lite" -> GeminiResilientClient.GeminiHttpResult(
                        isSuccess = true,
                        statusCode = 200,
                        responseBody = successPayload,
                        usedModel = model
                    )
                    else -> GeminiResilientClient.GeminiHttpResult(
                        isSuccess = false,
                        statusCode = 500,
                        usedModel = model
                    )
                }
            },
            delayBetweenModelsFn = {}
        )

        assertTrue(result.isSuccess)
        assertEquals("gemini-3.5-flash-lite", result.usedModel)
        assertTrue(result.didFallbackRetry)
        assertEquals(4, result.attemptsCount)
        assertEquals(
            listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.6-flash", "gemini-3.5-flash-lite"),
            calledModels
        )
        assertEquals(12_000, observedConnectTimeout)
        assertEquals(30_000, observedReadTimeout)
        assertTrue(JSONObject(observedNormalizedBody).getJSONObject("generationConfig").getInt("maxOutputTokens") >= 8192)

        // Verify empty 200 OK (thought-only) + SocketTimeoutException + 403 advance to later model + media readTimeout = 45s
        GeminiResilientClient.clearCooldownsForTesting()
        val secondCalls = mutableListOf<String>()
        var mediaReadTimeout = 0
        val secondResult = GeminiResilientClient.generateContentInternal(
            apiKey = "AIzaSyValidTestKey1234567890",
            requestJsonBody = """{"contents":[{"parts":[{"inline_data":{"mime_type":"image/jpeg","data":"abc"}}]}]}""",
            attemptExecutor = { _, model, _, _, readMs ->
                secondCalls.add(model)
                mediaReadTimeout = readMs
                when (model) {
                    "gemini-4-hydrogen" -> GeminiResilientClient.GeminiHttpResult(
                        isSuccess = true,
                        statusCode = 200,
                        responseBody = thoughtOnlyPayload,
                        usedModel = model
                    )
                    "gemini-3.8-flash" -> throw java.net.SocketTimeoutException("read timed out")
                    "gemini-3.6-flash" -> GeminiResilientClient.GeminiHttpResult(
                        isSuccess = false,
                        statusCode = 403,
                        rawErrorMessage = "Model access denied",
                        usedModel = model
                    )
                    "gemini-3.5-flash-lite" -> GeminiResilientClient.GeminiHttpResult(
                        isSuccess = true,
                        statusCode = 200,
                        responseBody = successPayload,
                        usedModel = model
                    )
                    else -> GeminiResilientClient.GeminiHttpResult(isSuccess = false, statusCode = 503, usedModel = model)
                }
            },
            delayBetweenModelsFn = {}
        )
        assertTrue(secondResult.isSuccess)
        assertEquals("gemini-3.5-flash-lite", secondResult.usedModel)
        assertEquals(45_000, mediaReadTimeout)
        assertEquals(4, secondCalls.size)

        GeminiResilientClient.clearCooldownsForTesting()
    }

    @Test
    fun `verify GeminiResilientClient aborts immediately on API_KEY_INVALID HTTP 401 and placeholder key`() = runBlocking {
        GeminiResilientClient.clearCooldownsForTesting()

        // Placeholder key aborts without invoking executor
        var executorInvoked = false
        val placeholderRes = GeminiResilientClient.generateContentInternal(
            apiKey = "MY_GEMINI_API_KEY",
            requestJsonBody = """{"contents":[]}""",
            attemptExecutor = { _, _, _, _, _ ->
                executorInvoked = true
                GeminiResilientClient.GeminiHttpResult(isSuccess = false, statusCode = 401)
            },
            delayBetweenModelsFn = {}
        )
        assertFalse(placeholderRes.isSuccess)
        assertFalse(executorInvoked)

        // API_KEY_INVALID aborts on the 1st model without touching the other 6
        val invalidKeyModels = mutableListOf<String>()
        val invalidRes = GeminiResilientClient.generateContentInternal(
            apiKey = "AIzaSyBrokenKey1234567890",
            requestJsonBody = """{"contents":[]}""",
            attemptExecutor = { _, model, _, _, _ ->
                invalidKeyModels.add(model)
                GeminiResilientClient.GeminiHttpResult(
                    isSuccess = false,
                    statusCode = 400,
                    errorBody = """{"error":{"status":"INVALID_ARGUMENT","message":"API key not valid. Please pass a valid API key.","details":[{"reason":"API_KEY_INVALID"}]}}""",
                    rawErrorMessage = "API key not valid. Please pass a valid API key.",
                    usedModel = model
                )
            },
            delayBetweenModelsFn = {}
        )
        assertFalse(invalidRes.isSuccess)
        assertEquals(listOf("gemini-4-hydrogen"), invalidKeyModels)
        assertTrue(invalidRes.userFriendlyErrorMessage.contains("Perfil", ignoreCase = true))

        // HTTP 401 also aborts on 1st model
        val unauthorizedModels = mutableListOf<String>()
        val unauthRes = GeminiResilientClient.generateContentInternal(
            apiKey = "AIzaSyBrokenKey1234567890",
            requestJsonBody = """{"contents":[]}""",
            attemptExecutor = { _, model, _, _, _ ->
                unauthorizedModels.add(model)
                GeminiResilientClient.GeminiHttpResult(
                    isSuccess = false,
                    statusCode = 401,
                    rawErrorMessage = "Unauthorized",
                    usedModel = model
                )
            },
            delayBetweenModelsFn = {}
        )
        assertFalse(unauthRes.isSuccess)
        assertEquals(listOf("gemini-4-hydrogen"), unauthorizedModels)

        GeminiResilientClient.clearCooldownsForTesting()
    }

    @Test
    fun `verify GeminiResilientClient in-memory cooldown skips overloaded models and uses them as last chance`() = runBlocking {
        GeminiResilientClient.clearCooldownsForTesting()
        var nowMs = 1_000_000L
        GeminiResilientClient.clockMsProvider = { nowMs }

        val okPayload = """{"candidates":[{"content":{"parts":[{"text":"OK"}]}}]}"""

        // Call 1: gemini-4-hydrogen fails with 503 (120s cooldown), gemini-3.8-flash succeeds
        val call1Models = mutableListOf<String>()
        val r1 = GeminiResilientClient.generateContentInternal(
            apiKey = "AIzaSyValidTestKey1234567890",
            requestJsonBody = """{"contents":[]}""",
            attemptExecutor = { _, model, _, _, _ ->
                call1Models.add(model)
                if (model == "gemini-4-hydrogen") {
                    GeminiResilientClient.GeminiHttpResult(
                        isSuccess = false,
                        statusCode = 503,
                        rawErrorMessage = "High demand",
                        usedModel = model,
                        isHighDemandError = true
                    )
                } else {
                    GeminiResilientClient.GeminiHttpResult(
                        isSuccess = true,
                        statusCode = 200,
                        responseBody = okPayload,
                        usedModel = model
                    )
                }
            },
            delayBetweenModelsFn = {}
        )
        assertTrue(r1.isSuccess)
        assertEquals("gemini-3.8-flash", r1.usedModel)
        assertTrue(GeminiResilientClient.isModelInCooldown("gemini-4-hydrogen", nowMs))

        // Call 2 (30s later, still inside 120s cooldown): skips gemini-4-hydrogen and tries gemini-3.8-flash FIRST!
        nowMs += 30_000L
        val call2Models = mutableListOf<String>()
        val r2 = GeminiResilientClient.generateContentInternal(
            apiKey = "AIzaSyValidTestKey1234567890",
            requestJsonBody = """{"contents":[]}""",
            attemptExecutor = { _, model, _, _, _ ->
                call2Models.add(model)
                GeminiResilientClient.GeminiHttpResult(
                    isSuccess = true,
                    statusCode = 200,
                    responseBody = okPayload,
                    usedModel = model
                )
            },
            delayBetweenModelsFn = {}
        )
        assertTrue(r2.isSuccess)
        assertEquals(listOf("gemini-3.8-flash"), call2Models)

        // Call 3 (still in cooldown for hydrogen): all other 6 models fail -> tries cooled-down hydrogen as LAST CHANCE and succeeds!
        val call3Models = mutableListOf<String>()
        val r3 = GeminiResilientClient.generateContentInternal(
            apiKey = "AIzaSyValidTestKey1234567890",
            requestJsonBody = """{"contents":[]}""",
            attemptExecutor = { _, model, _, _, _ ->
                call3Models.add(model)
                if (model == "gemini-4-hydrogen") {
                    GeminiResilientClient.GeminiHttpResult(
                        isSuccess = true,
                        statusCode = 200,
                        responseBody = okPayload,
                        usedModel = model
                    )
                } else {
                    GeminiResilientClient.GeminiHttpResult(
                        isSuccess = false,
                        statusCode = 503,
                        rawErrorMessage = "Overloaded",
                        usedModel = model,
                        isHighDemandError = true
                    )
                }
            },
            delayBetweenModelsFn = {}
        )
        assertTrue(r3.isSuccess)
        assertEquals("gemini-4-hydrogen", r3.usedModel)
        assertEquals("gemini-4-hydrogen", call3Models.last())
        assertEquals(7, call3Models.size)
        assertFalse(GeminiResilientClient.isModelInCooldown("gemini-4-hydrogen", nowMs))

        GeminiResilientClient.clearCooldownsForTesting()
    }

    @Test
    fun `verify Shopping and Dividends Google Search grounding cleanly falls back to non-grounding mode`() = runBlocking {
        // 1. Shopping quote fallback when google_search fails with 400 tool/grounding error
        val shopItem = FamilyMuralItem(id = "item_1", title = "Arroz 5kg", category = ShoppingCategoryCatalog.MERCADO)
        var shoppingCallCount = 0
        val shopOutcome = ShoppingAiAndPriceService.quoteShoppingItemsWithClient(
            apiKey = "AIzaSyValidTestKey1234567890",
            targetItems = listOf(shopItem),
            cityNeighborhood = "São Paulo - SP",
            useGoogleSearchGrounding = true,
            allowAutoFallbackWithoutGrounding = true
        ) { _, reqBody ->
            shoppingCallCount++
            if (reqBody.contains("google_search")) {
                GeminiResilientClient.GeminiHttpResult(
                    isSuccess = false,
                    statusCode = 400,
                    errorBody = """{"error":{"message":"Tool google_search is not supported on free billing tier"}}""",
                    rawErrorMessage = "Tool google_search is not supported on free billing tier"
                )
            } else {
                GeminiResilientClient.GeminiHttpResult(
                    isSuccess = true,
                    statusCode = 200,
                    responseBody = """{"candidates":[{"content":{"parts":[{"text":"{\"quotes\":[{\"id\":\"item_1\",\"title\":\"Arroz 5kg\",\"unitPriceBrl\":28.90,\"storeName\":\"Média regional\",\"offerUrl\":\"\"}]}"}]}}]}"""
                )
            }
        }
        assertEquals(2, shoppingCallCount)
        assertTrue(shopOutcome is PriceQuoteOutcome.Success)
        val successShop = shopOutcome as PriceQuoteOutcome.Success
        assertFalse(successShop.usedWebSearch)
        assertEquals(28.90, successShop.quotes["item_1"]?.quotedPriceBrl ?: 0.0, 0.01)

        // 2. Dividends fallback when google_search fails with 403 grounding/billing error
        val asset = InvestmentAsset(id = "a1", ticker = "MXRF11", name = "Maxi Renda", assetClass = InvestmentClass.FIIS, quantity = 100.0)
        var divCallCount = 0
        val divOutcome = InvestmentMarketAndAiService.discoverAnnouncedDividendsWithClient(
            apiKey = "AIzaSyValidTestKey1234567890",
            targetAssets = listOf(asset),
            useGoogleSearchGrounding = true,
            allowFallbackWithoutGrounding = true
        ) { _, reqBody ->
            divCallCount++
            if (reqBody.contains("google_search")) {
                GeminiResilientClient.GeminiHttpResult(
                    isSuccess = false,
                    statusCode = 403,
                    errorBody = """{"error":{"message":"Grounding with Google Search requires billing enabled"}}""",
                    rawErrorMessage = "Grounding with Google Search requires billing enabled"
                )
            } else {
                GeminiResilientClient.GeminiHttpResult(
                    isSuccess = true,
                    statusCode = 200,
                    responseBody = """{"candidates":[{"content":{"parts":[{"text":"{\"dividends\":[{\"ticker\":\"MXRF11\",\"assetName\":\"Maxi Renda\",\"dividendType\":\"Rendimento FII\",\"amountPerUnitBrl\":0.10,\"exDateBr\":\"10/12/2026\",\"paymentDateBr\":\"15/12/2026\",\"notes\":\"Mensal recorrente\"}]}"}]}}]}"""
                )
            }
        }
        assertEquals(2, divCallCount)
        assertTrue(divOutcome is DividendDiscoveryOutcome.Success)
        val successDiv = divOutcome as DividendDiscoveryOutcome.Success
        assertEquals(1, successDiv.suggestions.size)
        assertEquals("MXRF11", successDiv.suggestions.first().ticker)
    }

    @Test
    fun `verify BankAccountCatalog balances credit limits and six month projection`() {
        val nubank = BankAccount(
            id = "acc_nu",
            name = "Nubank",
            institution = "Nubank",
            initialBalanceBrl = 1000.0,
            creditLimitBrl = 2000.0,
            closingDay = 5,
            dueDay = 12
        )
        val itau = BankAccount(
            id = "acc_itau",
            name = "Itaú",
            institution = "Itaú",
            initialBalanceBrl = 500.0
        )

        val txs = listOf(
            // Income into Nubank (+500)
            FinanceTransaction(
                id = "tx_in",
                title = "Freela",
                amountOriginal = 500.0,
                amountBrl = 500.0,
                type = "INCOME",
                budgetBucket = "INCOME",
                accountId = "acc_nu",
                accountName = "Nubank",
                yearMonth = "2026-11",
                isPaid = true
            ),
            // Debit/Pix expense on Nubank (-200)
            FinanceTransaction(
                id = "tx_deb",
                title = "Mercado",
                amountOriginal = 200.0,
                amountBrl = 200.0,
                type = "EXPENSE",
                budgetBucket = "NEEDS",
                accountId = "acc_nu",
                accountName = "Nubank",
                yearMonth = "2026-11",
                isCreditCard = false,
                isPaid = true
            ),
            // Unpaid credit card installment in current month (reduces available limit, does NOT deduct cash balance)
            FinanceTransaction(
                id = "tx_cc_now",
                title = "Notebook 1/2",
                amountOriginal = 400.0,
                amountBrl = 400.0,
                type = "EXPENSE",
                budgetBucket = "WANTS",
                accountId = "acc_nu",
                accountName = "Nubank",
                yearMonth = "2026-11",
                isCreditCard = true,
                installmentCount = 2,
                installmentIndex = 1,
                isPaid = false
            ),
            // Unpaid credit card installment in next month (counts toward used limit + projection)
            FinanceTransaction(
                id = "tx_cc_next",
                title = "Notebook 2/2",
                amountOriginal = 400.0,
                amountBrl = 400.0,
                type = "EXPENSE",
                budgetBucket = "WANTS",
                accountId = "acc_nu",
                accountName = "Nubank",
                yearMonth = "2026-12",
                isCreditCard = true,
                installmentCount = 2,
                installmentIndex = 2,
                isPaid = false
            ),
            // Paid credit invoice paid from Itaú (-150 on Itaú, 0 on Nubank)
            FinanceTransaction(
                id = "tx_cc_paid",
                title = "Fatura paga",
                amountOriginal = 150.0,
                amountBrl = 150.0,
                type = "EXPENSE",
                budgetBucket = "WANTS",
                accountId = "acc_nu",
                accountName = "Nubank",
                destinationAccountId = "acc_itau",
                yearMonth = "2026-11",
                isCreditCard = true,
                isPaid = true
            ),
            // Transfer Nubank -> Itaú (300)
            FinanceTransaction(
                id = "tx_tr",
                title = "Transferência",
                amountOriginal = 300.0,
                amountBrl = 300.0,
                type = "TRANSFER",
                budgetBucket = "TRANSFER",
                accountId = "acc_nu",
                destinationAccountId = "acc_itau",
                yearMonth = "2026-11",
                isPaid = true
            )
        )

        val calculated = BankAccountCatalog.calculateCurrentBalances(
            accounts = listOf(nubank, itau),
            transactions = txs,
            currentYearMonth = "2026-11"
        )
        val calcNu = calculated.first { it.id == "acc_nu" }
        val calcItau = calculated.first { it.id == "acc_itau" }

        // Nubank: 1000 + 500 - 200 - 300 = 1000.0
        assertEquals(1000.0, calcNu.currentBalanceBrl, 0.01)
        assertEquals(800.0, calcNu.usedCreditLimitBrl, 0.01)
        assertEquals(1200.0, calcNu.availableCreditLimitBrl, 0.01)
        assertEquals(400.0, calcNu.openInvoiceBrl, 0.01)

        // Itaú: 500 - 150 + 300 = 650.0
        assertEquals(650.0, calcItau.currentBalanceBrl, 0.01)

        val subs = listOf(
            SubscriptionBill(id = "sub1", title = "Internet", amountBrl = 120.0, dueDayOfMonth = 15L, active = true)
        )
        val loans = listOf(
            LoanRecord(
                id = "ln1",
                type = "A_PAGAR",
                title = "Empréstimo Carro",
                requestedAmountBrl = 1000.0,
                installmentCount = 4,
                totalInstallments = 4,
                installmentAmountBrl = 300.0
            )
        )
        val projection = BankAccountCatalog.buildSixMonthProjection(
            baseYearMonth = "2026-11",
            transactions = txs,
            subscriptions = subs,
            loans = loans
        )
        assertEquals(6, projection.size)
        // Month +1 (2026-12): 400 (CC) + 120 (Sub) + 300 (Loan) = 820
        assertEquals("2026-12", projection.first().yearMonth)
        assertEquals(400.0, projection.first().creditInstallmentsBrl, 0.01)
        assertEquals(120.0, projection.first().recurringFixedBrl, 0.01)
        assertEquals(300.0, projection.first().loanInstallmentsBrl, 0.01)
        assertEquals(820.0, projection.first().totalProjectedBrl, 0.01)
    }

    @Test
    fun `verify LoanRecord Parcelado vs Livre calculations`() {
        val parcelado = LoanRecord(
            id = "loan_p",
            title = "Financiamento",
            requestedAmountBrl = 2000.0,
            installmentCount = 10,
            totalInstallments = 10,
            installmentAmountBrl = 250.0,
            paidAmountBrl = 250.0,
            paidInstallments = 1
        )
        assertTrue(parcelado.isInstallmentBased)
        assertEquals(2500.0, parcelado.effectiveTotalBrl, 0.01)
        assertEquals(500.0, parcelado.totalInterestCostBrl, 0.01)
        assertEquals(250.0, parcelado.estimatedInstallmentBrl, 0.01)
        assertEquals(2250.0, parcelado.remainingAmountBrl, 0.01)
        assertFalse(parcelado.isSettled)

        val livre = LoanRecord(
            id = "loan_l",
            title = "Empréstimo avulso",
            principalAmountBrl = 600.0,
            totalFinalAmountBrl = 600.0,
            installmentCount = 0,
            totalInstallments = 0,
            paidAmountBrl = 600.0
        )
        assertFalse(livre.isInstallmentBased)
        assertEquals(600.0, livre.effectiveTotalBrl, 0.01)
        assertEquals(0.0, livre.totalInterestCostBrl, 0.01)
        assertEquals(0.0, livre.remainingAmountBrl, 0.01)
        assertTrue(livre.isSettled)
    }

    @Test
    fun `verify OmniBackupAndMigrationManager exportFullBackupJson parity across all modules`() {
        val household = Household(
            householdId = "FAM_TEST",
            name = "Família Teste",
            pregnancyDppDate = "15/03/2027",
            babyName = "Lia",
            babyGender = "F",
            bankAccounts = listOf(
                BankAccount(
                    id = "acc_1",
                    name = "Inter",
                    institution = "Inter",
                    initialBalanceBrl = 1500.0,
                    creditLimitBrl = 4000.0,
                    closingDay = 5,
                    dueDay = 12,
                    limitAlertThresholdPercent = 85
                )
            ),
            brokerageCashByScope = mapOf("FAMILY" to 500.0),
            investmentClassTargets = mapOf("RENDA_FIXA" to 60.0)
        )
        val txs = listOf(
            FinanceTransaction(
                id = "tx_1",
                title = "Compra USD",
                amountOriginal = 100.0,
                currency = "USD",
                exchangeRateToBrl = 5.5,
                amountBrl = 550.0,
                type = "EXPENSE",
                category = "Viagem",
                paymentMethod = "CREDIT",
                digitableLine = "12345.67890",
                accountId = "acc_1",
                destinationAccountId = "acc_1",
                yearMonth = "2026-11"
            )
        )
        val subs = listOf(
            SubscriptionBill(id = "s_1", title = "Luz", amountBrl = 210.0, dueDayOfMonth = 18L)
        )
        val goals = listOf(
            SavingsGoal(id = "g_1", title = "Reserva", targetAmountBrl = 10000.0, currentAmountBrl = 2500.0)
        )
        val healthState = HealthModuleState(
            trackers = listOf(
                DailyTrackerHabit(id = "tr_1", title = "Água", emoji = "💧", unit = "copos", targetValue = 8)
            ),
            trackerProgressByDate = mapOf("2026-11-30" to mapOf("tr_1" to 5)),
            doctorQuestions = listOf(
                DoctorQuestionItem(id = "dq_1", questionText = "Posso tomar vitamina D?")
            )
        )
        val diaryState = PrivateDiaryState(
            savedSupportLetters = listOf(
                SupportLetterRecord(
                    id = "sl_1",
                    dateIso = "2026-11-30",
                    timeFormatted = "09:00",
                    title = "Carta IA",
                    content = "Você está indo muito bem.",
                    moodSummaryUsed = "Calmo",
                    generatedViaCloudAi = false
                )
            ),
            diaryLetters = listOf(
                DiaryLetterRecord(
                    id = "dl_1",
                    authorName = "Ana",
                    recipientLabel = "Para o Bebê",
                    dateIso = "2026-11-30",
                    timeFormatted = "10:00",
                    title = "Carta 1",
                    content = "Com carinho."
                )
            )
        )

        val jsonStr = OmniBackupAndMigrationManager.exportFullBackupJson(
            context = context,
            household = household,
            tasks = emptyList(),
            transactions = txs,
            subscriptions = subs,
            savingsGoals = goals,
            healthState = healthState,
            diaryState = diaryState,
            loans = emptyList()
        )
        val root = JSONObject(jsonStr)
        assertEquals("Omni", root.getString("appName"))
        assertEquals("Lia", root.getString("babyName"))

        val accObj = root.getJSONArray("bankAccounts").getJSONObject(0)
        assertEquals(4000.0, accObj.getDouble("creditLimitBrl"), 0.01)
        assertEquals(5, accObj.getInt("closingDay"))
        assertEquals(12, accObj.getInt("dueDay"))
        assertEquals(85, accObj.getInt("limitAlertThresholdPercent"))

        val txObj = root.getJSONArray("transactions").getJSONObject(0)
        assertEquals("USD", txObj.getString("currency"))
        assertEquals(5.5, txObj.getDouble("exchangeRateToBrl"), 0.01)
        assertEquals("CREDIT", txObj.getString("paymentMethod"))
        assertEquals("12345.67890", txObj.getString("digitableLine"))

        assertEquals(1, root.getJSONArray("subscriptions").length())
        assertEquals(1, root.getJSONArray("savingsGoals").length())
        assertEquals(1, root.getJSONArray("doctorQuestions").length())
        assertEquals(1, root.getJSONArray("trackers").length())
        assertTrue(root.getJSONObject("trackerProgressByDate").has("2026-11-30"))
        assertEquals(1, root.getJSONArray("supportLetters").length())
        assertEquals(1, root.getJSONArray("diaryLetters").length())
    }

    @Test
    fun `verify Blood Pressure reminder has no 21_30 default and cancels AlarmManager when disabled`() {
        val prefs = context.getSharedPreferences("aura_customization_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)

        // 1. Fresh state: BP disabled, reminder disabled, no 21:30 pre-populated, no scheduled alarm
        val repo = CustomizationRepository(context)
        assertFalse(repo.configFlow.value.bloodPressureEnabled)
        assertFalse(repo.configFlow.value.bloodPressureReminderEnabled)
        assertEquals("", repo.configFlow.value.bloodPressureReminderTime)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // 2. Enabling BP module alone (without explicit reminder opt-in) must NOT schedule any alarm
        repo.updateBloodPressureModule(enabled = true)
        assertTrue(repo.configFlow.value.bloodPressureEnabled)
        assertFalse(repo.configFlow.value.bloodPressureReminderEnabled)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // 3. Direct call with blank time or reminderEnabled=false must NOT fall back to 21:30
        assertFalse(
            AlarmScheduler.scheduleBloodPressureDailyReminder(
                context = context,
                enabled = true,
                reminderTimeRaw = "",
                reminderEnabled = true
            )
        )
        assertFalse(
            AlarmScheduler.scheduleBloodPressureDailyReminder(
                context = context,
                enabled = true,
                reminderTimeRaw = "21:30 (Antes de dormir)",
                reminderEnabled = false
            )
        )
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // 4. Explicit opt-in with valid time schedules alarm 7788
        repo.updateBloodPressureModule(
            enabled = true,
            reminderEnabled = true,
            reminderTime = "20:00"
        )
        assertTrue(repo.configFlow.value.bloodPressureReminderEnabled)
        assertEquals("20:00", repo.configFlow.value.bloodPressureReminderTime)
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)

        // 5. Turning reminder off cancels AlarmManager immediately even if module stays enabled
        repo.updateBloodPressureModule(
            enabled = true,
            reminderEnabled = false,
            reminderTime = "20:00"
        )
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // 6. Re-enable reminder then disable whole BP module -> cancels AlarmManager & turns reminder off
        repo.updateBloodPressureModule(
            enabled = true,
            reminderEnabled = true,
            reminderTime = "08:00 (Ao acordar)"
        )
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
        repo.updateBloodPressureModule(enabled = false)
        assertFalse(repo.configFlow.value.bloodPressureEnabled)
        assertFalse(repo.configFlow.value.bloodPressureReminderEnabled)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
    }

    @Test
    fun `verify TaskAndBillAlarmReceiver blocks BP alarm 7788 and cleans legacy 21_30 pref across members`() {
        val prefs = context.getSharedPreferences("aura_customization_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear()
            .putBoolean("bp_enabled", false)
            .putString("bp_reminder_time", "21:30 (Antes de dormir)")
            .commit()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotifManager = Shadows.shadowOf(notifManager)
        Shadows.shadowOf(context.applicationContext as Application)
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        // Simulate an old stale PendingIntent 7788 already sitting in AlarmManager
        val staleIntent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, TaskAndBillAlarmReceiver.BLOOD_PRESSURE_NOTIFICATION_ID)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "❤️ Omni • Hora de Aferir sua Pressão Arterial")
            putExtra(TaskAndBillAlarmReceiver.EXTRA_MESSAGE, "Lembrete diário (21:30 (Antes de dormir)).")
        }
        val stalePi = PendingIntent.getBroadcast(
            context,
            TaskAndBillAlarmReceiver.BLOOD_PRESSURE_NOTIFICATION_ID,
            staleIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 60_000L, stalePi)
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)

        // Initializing repo cleans legacy 21:30 pref and cancels the stale 7788 alarm immediately
        val repo = CustomizationRepository(context)
        assertFalse(repo.configFlow.value.bloodPressureEnabled)
        assertFalse(repo.configFlow.value.bloodPressureReminderEnabled)
        assertEquals("", repo.configFlow.value.bloodPressureReminderTime)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // Even if a stale broadcast arrives directly, receiver must block notification & rescheduling
        val receiver = TaskAndBillAlarmReceiver()
        receiver.onReceive(context, staleIntent)
        assertTrue(shadowNotifManager.allNotifications.isEmpty())
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // Also snooze action for BP 7788 must be blocked when disabled
        val snoozeIntent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            action = TaskAndBillAlarmReceiver.ACTION_SNOOZE_ALARM
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, TaskAndBillAlarmReceiver.BLOOD_PRESSURE_NOTIFICATION_ID)
        }
        receiver.onReceive(context, snoozeIntent)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // Member A enables BP + reminder, then switching to Member B (without BP setting) must isolate & cancel
        repo.bindActiveMemberAndSyncHealthSettings("uid_member_a", mapOf("bloodPressureEnabled" to true))
        repo.updateBloodPressureModule(enabled = true, reminderEnabled = true, reminderTime = "21:30 (Antes de dormir)")
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)

        repo.bindActiveMemberAndSyncHealthSettings("uid_member_b", emptyMap())
        assertFalse(repo.configFlow.value.bloodPressureEnabled)
        assertFalse(repo.configFlow.value.bloodPressureReminderEnabled)
        assertEquals("", repo.configFlow.value.bloodPressureReminderTime)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // Boot/rescheduleAllActiveAlarms while BP disabled must never schedule BP alarm 7788 (even if Morning Summary 7799 is active)
        AlarmScheduler.rescheduleAllActiveAlarms(context)
        val hasBpAlarmAfterBoot = shadowAlarmManager.scheduledAlarms.any { scheduled ->
            val shadowPi = Shadows.shadowOf(scheduled.operation)
            shadowPi.requestCode == TaskAndBillAlarmReceiver.BLOOD_PRESSURE_NOTIFICATION_ID ||
                shadowPi.savedIntent?.getStringExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE)
                    ?.contains("Pressão", ignoreCase = true) == true
        }
        assertFalse(hasBpAlarmAfterBoot)
    }
}
