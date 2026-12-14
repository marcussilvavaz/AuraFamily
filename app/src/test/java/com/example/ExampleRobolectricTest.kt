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

    @Test
    fun `verify Insulin and Glucose ghost alarms are blocked in onReceive and purged by reconcileAndPurgeHealthAlarms`() {
        val prefs = context.getSharedPreferences("aura_customization_prefs", Context.MODE_PRIVATE)
        prefs.edit().clear().commit()

        val alarmManager = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager
        val shadowAlarmManager = Shadows.shadowOf(alarmManager)
        val notifManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val shadowNotifManager = Shadows.shadowOf(notifManager)
        Shadows.shadowOf(context.applicationContext as Application)
            .grantPermissions(Manifest.permission.POST_NOTIFICATIONS)

        val customRepo = CustomizationRepository(context)
        val healthRepo = HealthRepository(context)

        // Bind current member "uid_spouse_no_diabetes" with diabetesEnabled = false & bloodPressureEnabled = false
        customRepo.bindActiveMemberAndSyncHealthSettings(
            userId = "uid_spouse_no_diabetes",
            remoteMemberSettings = mapOf(
                "diabetesEnabled" to false,
                "bloodPressureEnabled" to false,
                "bloodPressureReminderEnabled" to false
            )
        )
        assertFalse(customRepo.healthSettingsForMember("uid_spouse_no_diabetes").diabetesEnabled)
        assertFalse(customRepo.healthSettingsForMember("uid_spouse_no_diabetes").bloodPressureEnabled)

        // 1. Simulate remote household syncing an insulin schedule from another family member ("uid_diabetic_partner")
        val partnerInsulinCfg = InsulinScheduleConfig(
            id = "inscfg_partner_0800",
            insulinType = "Basal (Lenta)",
            defaultDoseUnits = 18,
            fixedTimeHHmm = "08:00",
            alarmEnabled = true,
            memberId = "uid_diabetic_partner",
            memberName = "Carlos"
        )
        healthRepo.syncInsulinConfigsFromRemoteHousehold(listOf(partnerInsulinCfg))
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // 2. Even if a pre-existing PendingIntent for Insulin or 1h Glucose or BP 7788 fires in onReceive(),
        // it must abort silently without showing notification or rescheduling
        val staleInsulinNotifId = ("insulin_${partnerInsulinCfg.id}").hashCode()
        val staleInsulinIntent = Intent(context, TaskAndBillAlarmReceiver::class.java).apply {
            putExtra(TaskAndBillAlarmReceiver.EXTRA_NOTIFICATION_ID, staleInsulinNotifId)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_TITLE, "💉 Omni • Hora da Insulina: Basal (18 UI)")
            putExtra(TaskAndBillAlarmReceiver.EXTRA_IS_INSULIN_ALARM, true)
            putExtra(TaskAndBillAlarmReceiver.EXTRA_INSULIN_CONFIG_ID, partnerInsulinCfg.id)
        }
        val staleInsulinPi = PendingIntent.getBroadcast(
            context,
            staleInsulinNotifId,
            staleInsulinIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 60_000L, staleInsulinPi)
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)

        val receiver = TaskAndBillAlarmReceiver()
        receiver.onReceive(context, staleInsulinIntent)
        assertTrue(shadowNotifManager.allNotifications.isEmpty())
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // 3. Also test reconcileAndPurgeHealthAlarms cancelling raw PendingIntents for BP (7788), Glucose (7701), and Insulin
        val rawBpPi = PendingIntent.getBroadcast(
            context,
            TaskAndBillAlarmReceiver.BLOOD_PRESSURE_NOTIFICATION_ID,
            Intent(context, TaskAndBillAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val rawGlucosePi = PendingIntent.getBroadcast(
            context,
            TaskAndBillAlarmReceiver.POST_MEAL_GLUCOSE_NOTIFICATION_ID,
            Intent(context, TaskAndBillAlarmReceiver::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 120_000L, rawBpPi)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 120_000L, rawGlucosePi)
        alarmManager.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, System.currentTimeMillis() + 120_000L, staleInsulinPi)
        assertEquals(3, shadowAlarmManager.scheduledAlarms.size)

        AlarmScheduler.reconcileAndPurgeHealthAlarms(context)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        // 4. Even if diabetesEnabled is turned ON for "uid_spouse_no_diabetes", partner's insulin config ("uid_diabetic_partner")
        // must NOT schedule an alarm on this member's phone, whereas an insulin config owned by "uid_spouse_no_diabetes" WILL schedule!
        customRepo.updateDiabetesModule(enabled = true)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())

        val ownInsulinCfg = InsulinScheduleConfig(
            id = "inscfg_own_2200",
            insulinType = "Basal (Lenta)",
            defaultDoseUnits = 12,
            fixedTimeHHmm = "22:00",
            alarmEnabled = true,
            memberId = "uid_spouse_no_diabetes",
            memberName = "Ana"
        )
        healthRepo.syncInsulinConfigsFromRemoteHousehold(listOf(partnerInsulinCfg, ownInsulinCfg))
        assertEquals(1, shadowAlarmManager.scheduledAlarms.size)
        val scheduledReqCode = Shadows.shadowOf(shadowAlarmManager.scheduledAlarms.first().operation).requestCode
        assertEquals(("insulin_${ownInsulinCfg.id}").hashCode(), scheduledReqCode)

        // Turning diabetesEnabled OFF immediately purges the member's own insulin alarm too
        customRepo.updateDiabetesModule(enabled = false)
        assertTrue(shadowAlarmManager.scheduledAlarms.isEmpty())
    }

    @Test
    fun `verify AppUpdateManager formatReleaseNotesForUser strips VERSION_CODE and formats bullets cleanly`() {
        val rawReleaseBody = """
            VERSION_CODE:36
            Atualização oficial OTA do aplicativo Omni (v1.14.5).
            - Fim dos alarmes fantasmas de Pressão Arterial (21:30) e Insulina em aparelhos com os módulos desligados.
            * Isolamento por membro da família nos lembretes de saúde.
            • Notas reais da versão exibidas automaticamente na janela de atualização.
        """.trimIndent()

        val formatted = com.example.data.AppUpdateManager.formatReleaseNotesForUser(rawReleaseBody)
        assertFalse(formatted.contains("VERSION_CODE", ignoreCase = true))
        assertFalse(formatted.contains("Atualização oficial OTA do aplicativo Omni", ignoreCase = true))
        val lines = formatted.lines()
        assertEquals(3, lines.size)
        assertTrue(lines[0].startsWith("• Fim dos alarmes fantasmas"))
        assertTrue(lines[1].startsWith("• Isolamento por membro"))
        assertTrue(lines[2].startsWith("• Notas reais da versão"))

        // If raw body only has VERSION_CODE and the old generic phrase, it falls back to DEFAULT_RELEASE_NOTES
        val legacyOnlyBody = "VERSION_CODE:35\nAtualização oficial OTA do aplicativo Omni (Organização Familiar & Finanças)."
        val fallbackFormatted = com.example.data.AppUpdateManager.formatReleaseNotesForUser(legacyOnlyBody)
        assertEquals(com.example.data.AppReleaseMetadata.DEFAULT_RELEASE_NOTES, fallbackFormatted)
        assertFalse(fallbackFormatted.contains("VERSION_CODE"))
    }

    @Test
    fun geminiResilientClient_routesComplexStartingAtNeonAndFastStartingAtHydrogen() = kotlinx.coroutines.runBlocking {
        com.example.data.GeminiResilientClient.clearCooldownsForTesting()

        assertEquals(8, com.example.data.GeminiResilientClient.GEMINI_COMPLEX_CASCADE.size)
        assertEquals("gemini-4-neon", com.example.data.GeminiResilientClient.GEMINI_COMPLEX_CASCADE.first())
        assertEquals("gemini-4-hydrogen", com.example.data.GeminiResilientClient.GEMINI_COMPLEX_CASCADE[1])

        assertEquals(7, com.example.data.GeminiResilientClient.GEMINI_FAST_CASCADE.size)
        assertEquals("gemini-4-hydrogen", com.example.data.GeminiResilientClient.GEMINI_FAST_CASCADE.first())
        assertFalse(com.example.data.GeminiResilientClient.GEMINI_FAST_CASCADE.contains("gemini-4-neon"))

        val complexAttempted = mutableListOf<String>()
        val complexResult = com.example.data.GeminiResilientClient.generateContentInternal(
            apiKey = "AIzaSyValidTestKey_TierCheck123",
            requestJsonBody = """{"contents":[{"parts":[{"text":"Extrair exame clínico"}]}]}""",
            tier = com.example.data.GeminiTaskTier.COMPLEX,
            attemptExecutor = com.example.data.GeminiResilientClient.AttemptExecutor { _, model, _, _, _ ->
                complexAttempted.add(model)
                com.example.data.GeminiResilientClient.GeminiHttpResult(
                    isSuccess = true,
                    statusCode = 200,
                    responseBody = """{"candidates":[{"content":{"parts":[{"text":"Exame extraído com Neon"}]}}]}""",
                    usedModel = model
                )
            },
            delayBetweenModelsFn = {}
        )
        assertTrue(complexResult.isSuccess)
        assertEquals(listOf("gemini-4-neon"), complexAttempted)

        val fastAttempted = mutableListOf<String>()
        val fastResult = com.example.data.GeminiResilientClient.generateContentInternal(
            apiKey = "AIzaSyValidTestKey_TierCheck123",
            requestJsonBody = """{"contents":[{"parts":[{"text":"Cotar preço do leite"}]}]}""",
            tier = com.example.data.GeminiTaskTier.FAST,
            attemptExecutor = com.example.data.GeminiResilientClient.AttemptExecutor { _, model, _, _, _ ->
                fastAttempted.add(model)
                com.example.data.GeminiResilientClient.GeminiHttpResult(
                    isSuccess = true,
                    statusCode = 200,
                    responseBody = """{"candidates":[{"content":{"parts":[{"text":"Leite R$ 5,49"}]}}]}""",
                    usedModel = model
                )
            },
            delayBetweenModelsFn = {}
        )
        assertTrue(fastResult.isSuccess)
        assertEquals(listOf("gemini-4-hydrogen"), fastAttempted)
        assertFalse(fastAttempted.contains("gemini-4-neon"))
    }

    @Test
    fun geminiResilientClient_advancesFromNeonToHydrogenOn403_404_429_503AndAppliesCooldown() = kotlinx.coroutines.runBlocking {
        for (errorCode in listOf(403, 404, 429, 503)) {
            com.example.data.GeminiResilientClient.clearCooldownsForTesting()
            var fakeClock = 50_000L
            com.example.data.GeminiResilientClient.clockMsProvider = { fakeClock }
            val attempted = mutableListOf<String>()

            val result = com.example.data.GeminiResilientClient.generateContentInternal(
                apiKey = "AIzaSyValidTestKey_FailoverCheck123",
                requestJsonBody = """{"contents":[{"parts":[{"text":"Analisar fatura PDF"}]}]}""",
                tier = com.example.data.GeminiTaskTier.COMPLEX,
                attemptExecutor = com.example.data.GeminiResilientClient.AttemptExecutor { _, model, _, _, _ ->
                    attempted.add(model)
                    if (model == "gemini-4-neon") {
                        com.example.data.GeminiResilientClient.GeminiHttpResult(
                            isSuccess = false,
                            statusCode = errorCode,
                            errorBody = """{"error":{"code":$errorCode,"message":"Model $model error $errorCode"}}""",
                            rawErrorMessage = "Model $model error $errorCode",
                            usedModel = model,
                            isHighDemandError = errorCode == 429 || errorCode == 503
                        )
                    } else {
                        com.example.data.GeminiResilientClient.GeminiHttpResult(
                            isSuccess = true,
                            statusCode = 200,
                            responseBody = """{"candidates":[{"content":{"parts":[{"text":"Fallback ok em $model"}]}}]}""",
                            usedModel = model
                        )
                    }
                },
                delayBetweenModelsFn = { fakeClock += 350L }
            )

            assertTrue("Falha inesperada para HTTP $errorCode", result.isSuccess)
            assertEquals("gemini-4-hydrogen", result.usedModel)
            assertEquals(listOf("gemini-4-neon", "gemini-4-hydrogen"), attempted)
            assertTrue(
                "Modelo gemini-4-neon deveria entrar em cooldown após HTTP $errorCode",
                com.example.data.GeminiResilientClient.isModelInCooldown("gemini-4-neon", fakeClock + 1_000L)
            )
            if (errorCode == 403 || errorCode == 404) {
                assertTrue(
                    "HTTP $errorCode deve aplicar cooldown de 15 minutos",
                    com.example.data.GeminiResilientClient.isModelInCooldown("gemini-4-neon", fakeClock + 600_000L)
                )
            }
        }
    }

    @Test
    fun geminiResilientClient_extractsGroundingChunksAndStripsResponseMimeTypeWhenToolsPresent() {
        val rawRequestWithTools = """
            {
              "contents": [{"parts": [{"text": "Laboratório no Rio"}]}],
              "tools": [{"google_maps": {}}],
              "generationConfig": {
                "temperature": 0.2,
                "maxOutputTokens": 512,
                "responseMimeType": "application/json"
              }
            }
        """.trimIndent()

        val normalizedJson = com.example.data.GeminiResilientClient.ensureMinimumMaxOutputTokens(
            requestJsonBody = rawRequestWithTools
        )
        assertFalse(
            "responseMimeType deve ser removido automaticamente quando tools estiver presente",
            normalizedJson.contains("responseMimeType")
        )
        assertTrue(normalizedJson.contains("google_maps"))

        val rawResponseWithGrounding = """
            {
              "candidates": [
                {
                  "content": {
                    "parts": [{"text": "Laboratório Bronstein Copacabana - Av. Nossa Sra. de Copacabana, 540"}]
                  },
                  "groundingMetadata": {
                    "groundingChunks": [
                      {
                        "maps": {
                          "title": "Laboratório Bronstein - Copacabana",
                          "uri": "https://maps.google.com/?cid=123456789",
                          "placeId": "ChIJ123456789"
                        }
                      },
                      {
                        "web": {
                          "title": "Bronstein Medicina Diagnóstica",
                          "uri": "https://bronstein.com.br/unidades"
                        }
                      }
                    ]
                  }
                }
              ]
            }
        """.trimIndent()

        val chunks = com.example.data.GeminiResilientClient.extractGroundingChunks(rawResponseWithGrounding)
        assertEquals(2, chunks.size)
        assertEquals("maps", chunks[0].sourceType)
        assertEquals("Laboratório Bronstein - Copacabana", chunks[0].title)
        assertEquals("https://maps.google.com/?cid=123456789", chunks[0].uri)
        assertEquals("ChIJ123456789", chunks[0].placeId)
        assertEquals("web", chunks[1].sourceType)
        assertEquals("https://bronstein.com.br/unidades", chunks[1].uri)
    }

    @Test
    fun financeDualExtraction_extractsAndPersistsBothBarcodeAndPixAcrossPdfAndQrCode() {
        // 1. Tier resolution: multi-page or PDF uses COMPLEX (Neon), single photo uses FAST (Hydrogen)
        assertEquals(
            com.example.data.GeminiTaskTier.COMPLEX,
            com.example.data.GeminiFinanceExtractor.resolveFinanceExtractionTier(pagesCount = 1, isPdfSource = true)
        )
        assertEquals(
            com.example.data.GeminiTaskTier.COMPLEX,
            com.example.data.GeminiFinanceExtractor.resolveFinanceExtractionTier(pagesCount = 2, isPdfSource = false)
        )
        assertEquals(
            com.example.data.GeminiTaskTier.FAST,
            com.example.data.GeminiFinanceExtractor.resolveFinanceExtractionTier(pagesCount = 1, isPdfSource = false)
        )

        // 2. Local ZXing QR Code Pix decode round-trip (100% fidelity without hallucination)
        val samplePixPayload = "00020126580014br.gov.bcb.pix0136123e4567-e89b-12d3-a456-4266141740005204000053039865406149.905802BR5913ENERGIA LIGHT6014RIO DE JANEIRO62070503***63041D3D"
        val qrBitmap = com.example.data.LocalPixAndBarcodeScanner.generateQrCodeBitmap(samplePixPayload, sizePx = 320)
        val decodedLocal = com.example.data.LocalPixAndBarcodeScanner.decodeFromBitmap(qrBitmap)
        assertEquals(samplePixPayload, decodedLocal.pixCode)

        // 3. Merge AI digitableLine + local QR Code Pix so BOTH are preserved simultaneously
        val sampleDigitableLine = "83640000001149900138000910101202612050012345678"
        val merged = com.example.data.GeminiFinanceExtractor.mergeExtractedBillCodes(
            aiDigitableLineRaw = sampleDigitableLine,
            aiPixCodeRaw = "",
            localScanned = decodedLocal
        )
        assertEquals(sampleDigitableLine, merged.first)
        assertEquals(samplePixPayload, merged.second)
        assertTrue(merged.first.isNotBlank() && merged.second.isNotBlank())

        // 4. Persistence in FinanceTransaction, SubscriptionBill, and LocalOfflineStore
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        val store = com.example.data.LocalOfflineStore(context)
        val txId = store.addTransaction(
            householdId = "FAM_OMNI_LOCAL",
            title = "Conta de Luz Light",
            amountOriginal = 149.90,
            currency = "BRL",
            exchangeRateToBrl = 1.0,
            type = "EXPENSE",
            budgetBucket = "NEEDS",
            category = "Moradia",
            dateEpochDay = 20150L,
            digitableLine = merged.first,
            pixCode = merged.second
        )
        val subId = store.addSubscriptionBill(
            householdId = "FAM_OMNI_LOCAL",
            title = "Internet Fibra",
            amountOriginal = 119.90,
            currency = "BRL",
            exchangeRateToBrl = 1.0,
            category = "Contas",
            budgetBucket = "NEEDS",
            dueDayOfMonth = 10,
            reminderDaysBefore = 2,
            autoPostEnabled = false,
            syncDueDayToCalendar = false,
            digitableLine = merged.first,
            pixCode = merged.second
        )

        val reloadedStore = com.example.data.LocalOfflineStore(context)
        val loadedTx = reloadedStore.transactionsFlow.value.first { it.id == txId }
        val loadedSub = reloadedStore.subscriptionsFlow.value.first { it.id == subId }
        assertEquals(sampleDigitableLine, loadedTx.digitableLine)
        assertEquals(samplePixPayload, loadedTx.pixCode)
        assertEquals(sampleDigitableLine, loadedSub.digitableLine)
        assertEquals(samplePixPayload, loadedSub.pixCode)
    }

    @Test
    fun placesMapsAiService_fallsBackGracefullyWhenGroundingUnavailableAndGeneratesValidMapsUrl() = kotlinx.coroutines.runBlocking {
        com.example.data.GeminiResilientClient.clearCooldownsForTesting()
        val seenRequests = mutableListOf<String>()

        val result = com.example.data.PlacesMapsAiService.searchPlacesWithClient(
            apiKey = "AIzaSyValidTestKey_MapsFallback123",
            query = "Pediatra Dra. Ana",
            cityContext = "Niterói - RJ",
            generateFn = { _, bodyJson ->
                seenRequests.add(bodyJson)
                if (bodyJson.contains("google_maps") || bodyJson.contains("google_search")) {
                    // Simulate grounding tool not supported / 400 so service falls back to tier 3 text response
                    com.example.data.GeminiResilientClient.GeminiHttpResult(
                        isSuccess = false,
                        statusCode = 400,
                        errorBody = """{"error":{"code":400,"message":"Tool not supported on this endpoint"}}""",
                        rawErrorMessage = "Tool not supported on this endpoint"
                    )
                } else {
                    com.example.data.GeminiResilientClient.GeminiHttpResult(
                        isSuccess = true,
                        statusCode = 200,
                        responseBody = """{"candidates":[{"content":{"parts":[{"text":"Consultório Dra. Ana — Rua Moreira César, 229, Icaraí, Niterói - RJ"}]}}]}"""
                    )
                }
            }
        ).getOrThrow()

        assertTrue(result.suggestions.isNotEmpty())
        val firstPlace = result.suggestions.first()
        assertTrue(firstPlace.formattedAddress.contains("Icaraí") || firstPlace.formattedAddress.contains("Niterói"))
        assertTrue(
            "URL do Google Maps deve usar o formato oficial https://www.google.com/maps/search/?api=1&query=",
            firstPlace.mapsUrl.startsWith("https://www.google.com/maps/search/?api=1&query=")
        )
        assertTrue(firstPlace.mapsUrl.contains("Niter%C3%B3i") || firstPlace.mapsUrl.contains("Icara%C3%AD"))
    }

    @Test
    fun sharedFinanceIntentCapture_extractsPdfImageAndTextAndPreventsDuplicateReprocessing() {
        val samplePdfFile = java.io.File(context.cacheDir, "fatura_teste_share.pdf").apply {
            writeBytes("%PDF-1.4\n%Fake PDF invoice content for test".toByteArray(Charsets.UTF_8))
        }
        val pdfIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "application/pdf"
            putExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri.fromFile(samplePdfFile))
            putExtra(
                android.content.Intent.EXTRA_TEXT,
                "Fatura Energia R$ 189,50\n34191.79001 01043.510047 91020.150008 5 99990000018950"
            )
        }

        // 1. First extraction copies the file into cacheDir/omni_shared_fin and extracts text
        val payload = com.example.data.SharedFinanceIntentCapture.extractAndCacheFromIntent(context, pdfIntent)
        org.junit.Assert.assertNotNull(payload)
        assertTrue(payload!!.isPdfSource)
        assertEquals(1, payload.cachedFiles.size)
        assertTrue(payload.cachedFiles.first().exists())
        assertTrue(payload.sharedText.contains("189,50"))

        // 2. Re-invoking on the same Intent (e.g., screen rotation) must return null and never reprocess
        val secondAttempt = com.example.data.SharedFinanceIntentCapture.extractAndCacheFromIntent(context, pdfIntent)
        org.junit.Assert.assertNull(secondAttempt)

        // 3. Cleanup deletes the temporary cached file
        val cachedCopy = payload.cachedFiles.first()
        payload.cleanupCachedFiles()
        assertFalse(cachedCopy.exists())
        samplePdfFile.delete()

        // 4. Plain text ACTION_SEND with Pix Copia e Cola + barcode also extracts cleanly once
        val textIntent = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(
                android.content.Intent.EXTRA_TEXT,
                "Boleto Condomínio R$ 640,00\n00020126580014br.gov.bcb.pix0136123e4567-e89b-12d3-a456-4266141740005204000053039865406640.005802BR5913CONDOMINIO6009SAO PAULO62070503***6304ABCD"
            )
        }
        val textPayload = com.example.data.SharedFinanceIntentCapture.extractAndCacheFromIntent(context, textIntent)
        org.junit.Assert.assertNotNull(textPayload)
        assertTrue(textPayload!!.cachedFiles.isEmpty())
        assertTrue(textPayload.sharedText.contains("00020126"))
        org.junit.Assert.assertNull(
            com.example.data.SharedFinanceIntentCapture.extractAndCacheFromIntent(context, textIntent)
        )
    }

    @Test
    fun sharedBillDecision_autoSavesValidBillAndFallsBackToReviewOnMissingAmountOrDuplicate() {
        val samplePix = "00020126580014br.gov.bcb.pix0136123e4567-e89b-12d3-a456-4266141740005204000053039865406245.905802BR5913CLARO FIBRA6009SAO PAULO62070503***63041A2B"
        val sampleBarcode = "8467000000245900138000910101202612050012345678"

        val validExtraction = com.example.data.FinanceAiExtractionResult(
            mode = "SINGLE_RECEIPT",
            institutionHint = "Nubank",
            singleReceipt = com.example.data.ExtractedSingleReceipt(
                title = "Fatura Claro Fibra",
                amountBrl = 245.90,
                dateEpochDay = 20150L,
                dueDateEpochDay = 20165L,
                suggestedCategory = "Contas Fixas",
                paymentMethod = "BOLETO",
                isCreditCard = false,
                transactionType = "EXPENSE",
                digitableLine = sampleBarcode,
                pixCode = samplePix,
                isFutureBoleto = true,
                documentKind = "BOLETO"
            )
        )

        // 1. Valid bill with amount > 0, valid title, API key present, and no duplicates -> AUTO_SAVE
        val autoSaveEval = com.example.data.GeminiFinanceExtractor.evaluateSharedBillDecision(
            extractionResult = validExtraction,
            existingTransactions = emptyList(),
            hasValidApiKey = true
        )
        assertEquals(
            com.example.data.SharedBillAutoSaveDecision.AUTO_SAVE,
            autoSaveEval.decision
        )

        // 2. Missing amount (amountBrl <= 0) -> FALLBACK_REVIEW_MISSING_AMOUNT_OR_TITLE (never saves blindly)
        val missingAmountExtraction = validExtraction.copy(
            singleReceipt = validExtraction.singleReceipt!!.copy(amountBrl = 0.0)
        )
        val missingAmountEval = com.example.data.GeminiFinanceExtractor.evaluateSharedBillDecision(
            extractionResult = missingAmountExtraction,
            existingTransactions = emptyList(),
            hasValidApiKey = true
        )
        assertEquals(
            com.example.data.SharedBillAutoSaveDecision.FALLBACK_REVIEW_MISSING_AMOUNT_OR_TITLE,
            missingAmountEval.decision
        )
        assertTrue(missingAmountEval.fallbackReasonPt.isNotBlank())

        // 3. Duplicate transaction (same amount + same barcode/Pix OR same date + title) -> FALLBACK_REVIEW_DUPLICATE
        val existingTx = com.example.data.FinanceTransaction(
            id = "tx_existing_1",
            title = "Conta de Internet",
            amountOriginal = 245.90,
            amountBrl = 245.90,
            type = "EXPENSE",
            dateEpochDay = 20165L,
            digitableLine = sampleBarcode,
            pixCode = samplePix,
            isPaid = false
        )
        val duplicateEval = com.example.data.GeminiFinanceExtractor.evaluateSharedBillDecision(
            extractionResult = validExtraction,
            existingTransactions = listOf(existingTx),
            hasValidApiKey = true
        )
        assertEquals(
            com.example.data.SharedBillAutoSaveDecision.FALLBACK_REVIEW_DUPLICATE,
            duplicateEval.decision
        )

        // 4. Missing API key without complete deterministic data -> FALLBACK_REVIEW_MISSING_API_KEY
        val noKeyEval = com.example.data.GeminiFinanceExtractor.evaluateSharedBillDecision(
            extractionResult = null,
            existingTransactions = emptyList(),
            hasValidApiKey = false
        )
        assertEquals(
            com.example.data.SharedBillAutoSaveDecision.FALLBACK_REVIEW_MISSING_API_KEY,
            noKeyEval.decision
        )
    }

    @Test
    fun shoppingDuplicateDetector_detectsPendingAndInCartMatchesAndPreservesNonDuplicatesInVoiceBatch() {
        // 1. Normalization handles accents, uppercase, extra whitespace, and leading quantity prefixes
        assertEquals("cafe", com.example.data.ShoppingDuplicateDetector.normalizeProductName("  Café  "))
        assertEquals("cafe", com.example.data.ShoppingDuplicateDetector.normalizeProductName("2 un café"))
        assertEquals("arroz", com.example.data.ShoppingDuplicateDetector.normalizeProductName("5kg de Arroz"))

        val existingItems = listOf(
            com.example.data.FamilyMuralItem(
                id = "shop_pending_arroz",
                title = "Arroz",
                category = "Mercado",
                quantity = "5 kg",
                completed = false,
                isNote = false
            ),
            com.example.data.FamilyMuralItem(
                id = "shop_cart_cafe",
                title = "Café",
                category = "Mercado",
                quantity = "500 g",
                completed = true, // Já marcado como comprado (no carrinho)
                isNote = false
            ),
            com.example.data.FamilyMuralItem(
                id = "note_feijao",
                title = "Feijão",
                category = "Recados",
                completed = false,
                isNote = true // Recado do mural NÃO deve disparar duplicidade de compras
            )
        )

        // 2. Detects pending item ("arroz") and shows pending status label
        val arrozMatch = com.example.data.ShoppingDuplicateDetector.findExistingMatch("ARROZ", existingItems)
        org.junit.Assert.assertNotNull(arrozMatch)
        assertEquals("shop_pending_arroz", arrozMatch!!.id)
        assertTrue(
            com.example.data.ShoppingDuplicateDetector.formatExistingStatusLabelPt(arrozMatch)
                .contains("Pendente", ignoreCase = true)
        )

        // 3. Detects already checked ("no carrinho") item ("cafe") and shows in-cart status label
        val cafeMatch = com.example.data.ShoppingDuplicateDetector.findExistingMatch("cafe", existingItems)
        org.junit.Assert.assertNotNull(cafeMatch)
        assertEquals("shop_cart_cafe", cafeMatch!!.id)
        assertTrue(
            com.example.data.ShoppingDuplicateDetector.formatExistingStatusLabelPt(cafeMatch)
                .contains("no carrinho", ignoreCase = true)
        )

        // 4. Family note with same title does NOT trigger shopping duplicate
        org.junit.Assert.assertNull(
            com.example.data.ShoppingDuplicateDetector.findExistingMatch("Feijão", existingItems)
        )

        // 5. Multi-item voice batch ("Coloca arroz, feijão e café na lista") preserves "Feijão"
        //    as non-duplicate while isolating both "Arroz" (pending) and "Café" (in-cart) as duplicates
        val partition = com.example.data.ShoppingDuplicateDetector.partitionTitles(
            candidateTitles = listOf("arroz", "Feijão", "cafe"),
            existingMuralItems = existingItems,
            defaultCategory = "Mercado"
        )
        assertEquals(1, partition.nonDuplicateItems.size)
        assertEquals("Feijão", partition.nonDuplicateItems.first().first)
        assertEquals(2, partition.duplicateCandidates.size)
        assertEquals(
            setOf("shop_pending_arroz", "shop_cart_cafe"),
            partition.duplicateCandidates.map { it.existingItem.id }.toSet()
        )
    }

    @Test
    fun universalAssistantEngine_classifiesQuestionsVsActionsAnswersOfflineRespectsPrivacyAndExtractsMultiAction() {
        // 1. Question vs Action classification
        assertTrue(com.example.data.OmniUniversalAssistantEngine.isQuestionPhrase("Quanto gastei hoje?"))
        assertTrue(com.example.data.OmniUniversalAssistantEngine.isQuestionPhrase("Qual meu saldo livre"))
        assertTrue(com.example.data.OmniUniversalAssistantEngine.isQuestionPhrase("O que tem na agenda amanhã?"))
        assertTrue(com.example.data.OmniUniversalAssistantEngine.isQuestionPhrase("O que falta na lista de compras"))
        assertFalse(com.example.data.OmniUniversalAssistantEngine.isQuestionPhrase("Coloca arroz e feijão na lista de compras"))
        assertFalse(com.example.data.OmniUniversalAssistantEngine.isQuestionPhrase("Gastei 45 reais na farmácia"))
        assertFalse(com.example.data.OmniUniversalAssistantEngine.isQuestionPhrase("Lembrar de pagar internet amanhã às 10h"))

        // 2. Snapshot building & strict privacy boundary (NEVER includes Private Diary)
        val today = 20500L
        val ym = com.example.data.DateCalendarUtils.yearMonthFromEpochDay(today)
        val txs = listOf(
            com.example.data.FinanceTransaction(
                id = "tx_inc_1",
                title = "Salário",
                amountOriginal = 5000.0,
                amountBrl = 5000.0,
                type = "INCOME",
                category = "Salário",
                dateEpochDay = today - 2L,
                yearMonth = ym
            ),
            com.example.data.FinanceTransaction(
                id = "tx_exp_today",
                title = "Padaria Central",
                amountOriginal = 42.50,
                amountBrl = 42.50,
                type = "EXPENSE",
                category = "Alimentação",
                dateEpochDay = today,
                yearMonth = ym
            ),
            com.example.data.FinanceTransaction(
                id = "tx_exp_big",
                title = "Aluguel Casa",
                amountOriginal = 1800.0,
                amountBrl = 1800.0,
                type = "EXPENSE",
                category = "Moradia",
                dateEpochDay = today - 1L,
                yearMonth = ym
            )
        )
        val tasks = listOf(
            com.example.data.TaskItem(
                id = "task_today",
                title = "Consulta Pediatra",
                dateEpochDay = today,
                alarmHour = 15,
                alarmMinute = 30
            ),
            com.example.data.TaskItem(
                id = "task_tomorrow",
                title = "Buscar exames",
                dateEpochDay = today + 1L,
                alarmHour = 9,
                alarmMinute = 0
            )
        )
        val muralItems = listOf(
            com.example.data.FamilyMuralItem(id = "m1", title = "Leite", completed = false, isNote = false),
            com.example.data.FamilyMuralItem(id = "m2", title = "Pão", completed = true, isNote = false)
        )

        val snapshot = com.example.data.OmniAssistantDataSnapshot.buildFromAppState(
            referenceEpochDay = today,
            transactions = txs,
            tasks = tasks,
            muralItems = muralItems
        )
        assertEquals(42.50, snapshot.todayExpensesTotalBrl, 0.01)
        assertEquals(1842.50, snapshot.monthExpensesTotalBrl, 0.01)
        assertEquals(3157.50, snapshot.freeMonthBalanceBrl, 0.01)
        assertEquals("Aluguel Casa", snapshot.largestMonthExpenseTitle)
        assertEquals(1, snapshot.todayTasks.size)
        assertEquals(1, snapshot.tomorrowTasks.size)
        assertEquals(listOf("Leite"), snapshot.pendingShoppingItems)
        assertEquals(listOf("Pão"), snapshot.checkedShoppingItems)

        val compactPrompt = snapshot.toCompactPromptContext()
        assertFalse(
            "Snapshot do Assistente nunca deve conter ou referenciar dados do Diário Privado",
            compactPrompt.contains("diário", ignoreCase = true) || compactPrompt.contains("diary", ignoreCase = true)
        )

        // 3. Offline natural Portuguese answers
        val todaySpendAnswer = com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
            "Quanto gastei hoje?",
            snapshot
        )
        assertTrue(todaySpendAnswer.contains("42,50"))
        assertTrue(todaySpendAnswer.contains("Padaria Central"))

        val freeBalanceAnswer = com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
            "Qual meu saldo livre?",
            snapshot
        )
        assertTrue(freeBalanceAnswer.contains("3.157,50") || freeBalanceAnswer.contains("3157,50"))

        val shoppingAnswer = com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
            "O que falta na lista de compras?",
            snapshot
        )
        assertTrue(shoppingAnswer.contains("Leite"))

        val agendaAnswer = com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
            "O que tem na agenda hoje?",
            snapshot
        )
        assertTrue(agendaAnswer.contains("Consulta Pediatra"))

        // 4. Multi-action extraction (expense + shopping list in one sentence)
        val secondary = com.example.data.OmniUniversalAssistantEngine.extractMultiActionSecondary(
            rawTranscript = "Gastei 30 na padaria e coloca leite e café na lista de compras",
            primaryIsShopping = false,
            referenceEpochDay = today
        )
        assertTrue(secondary.hasAnySecondaryAction)
        assertEquals(listOf("leite", "café"), secondary.shoppingItemsToAdd)
    }

    @Test
    fun voiceSpeechToleranceHelper_appliesTolerantSilenceExtrasAndMergesSegments() {
        val intent = com.example.data.VoiceSpeechToleranceHelper.applyTolerantSpeechExtras(
            intent = android.content.Intent(android.speech.RecognizerIntent.ACTION_RECOGNIZE_SPEECH),
            maxResults = 3
        )
        assertEquals("pt-BR", intent.getStringExtra(android.speech.RecognizerIntent.EXTRA_LANGUAGE))
        assertTrue(intent.getBooleanExtra(android.speech.RecognizerIntent.EXTRA_PARTIAL_RESULTS, false))
        assertEquals(
            2800L,
            intent.getLongExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, -1L)
        )
        assertEquals(
            2200L,
            intent.getLongExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, -1L)
        )
        assertEquals(
            1200L,
            intent.getLongExtra(android.speech.RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, -1L)
        )

        // Segment merging across pauses and cumulative partial overlap
        assertEquals(
            "Gastei 35 reais na padaria",
            com.example.data.VoiceSpeechToleranceHelper.mergeSpeechSegment("Gastei 35 reais", "na padaria")
        )
        assertEquals(
            "Gastei 35 na farmácia",
            com.example.data.VoiceSpeechToleranceHelper.mergeSpeechSegment("Gastei 35", "35 na farmácia")
        )
        assertEquals(
            "Gastei 35 na farmácia hoje",
            com.example.data.VoiceSpeechToleranceHelper.mergeSpeechSegment("Gastei 35", "Gastei 35 na farmácia hoje")
        )
        assertEquals(
            "Mantido",
            com.example.data.VoiceSpeechToleranceHelper.mergeSpeechSegment("Mantido", "   ")
        )
    }

    @Test
    fun voiceSpeechToleranceHelper_handlesErrorsAndShoppingExtraction() {
        // Silence/no match keeps retrying while loop is active and preserves captured text
        val timeoutDecision = com.example.data.VoiceSpeechToleranceHelper.decideOnSpeechError(
            errorCode = android.speech.SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
            keepListeningLoopActive = true,
            isManualTypingActive = false,
            isDisposed = false,
            consecutiveClientBusyErrors = 0,
            capturedTextSoFar = "Gastei 42"
        )
        assertTrue(timeoutDecision.shouldRetry)
        assertTrue(timeoutDecision.preserveCapturedText)
        assertTrue(timeoutDecision.friendlyStatusPt.contains("Mantive", ignoreCase = true))

        // ERROR_CLIENT / ERROR_RECOGNIZER_BUSY apply ~250ms backoff up to retry limit
        val busyDecision = com.example.data.VoiceSpeechToleranceHelper.decideOnSpeechError(
            errorCode = android.speech.SpeechRecognizer.ERROR_RECOGNIZER_BUSY,
            keepListeningLoopActive = true,
            isManualTypingActive = false,
            isDisposed = false,
            consecutiveClientBusyErrors = 0,
            capturedTextSoFar = ""
        )
        assertTrue(busyDecision.shouldRetry)
        assertEquals(250L, busyDecision.retryDelayMs)
        assertEquals(1, busyDecision.newConsecutiveClientBusyCount)

        // Stop retrying if manual typing started or loop stopped
        val manualStopDecision = com.example.data.VoiceSpeechToleranceHelper.decideOnSpeechError(
            errorCode = android.speech.SpeechRecognizer.ERROR_NO_MATCH,
            keepListeningLoopActive = true,
            isManualTypingActive = true,
            isDisposed = false,
            consecutiveClientBusyErrors = 0,
            capturedTextSoFar = "Arroz"
        )
        assertFalse(manualStopDecision.shouldRetry)

        val userStopDecision = com.example.data.VoiceSpeechToleranceHelper.decideOnSpeechError(
            errorCode = android.speech.SpeechRecognizer.ERROR_NO_MATCH,
            keepListeningLoopActive = false,
            isManualTypingActive = false,
            isDisposed = false,
            consecutiveClientBusyErrors = 0,
            capturedTextSoFar = "Arroz"
        )
        assertFalse(userStopDecision.shouldRetry)

        // Shopping list item extraction from spoken phrases
        assertEquals(
            "arroz e feijão",
            com.example.data.VoiceSpeechToleranceHelper.extractShoppingListItemsFromTranscript(
                "Adicionar arroz e feijão na lista de compras"
            )
        )
        assertEquals(
            "leite e café",
            com.example.data.VoiceSpeechToleranceHelper.extractShoppingListItemsFromTranscript(
                "Coloca leite e café na lista"
            )
        )
        assertEquals(
            "pão e manteiga",
            com.example.data.VoiceSpeechToleranceHelper.extractShoppingListItemsFromTranscript(
                "Comprar pão e manteiga"
            )
        )
    }

    @Test
    fun hubRecadoPill_formatsDynamicCountAndFiltersActiveRecadosForBottomSheet() {
        // 1. Pill label always follows "Recado (N)" format
        assertEquals("Recado (0)", com.example.ui.formatHubRecadoPillLabel(0))
        assertEquals("Recado (0)", com.example.ui.formatHubRecadoPillLabel(-3))
        assertEquals("Recado (2)", com.example.ui.formatHubRecadoPillLabel(2))

        // 2. Filtering active recados excludes shopping items and completed notes, and prioritizes urgent/pinned first
        val allItems = listOf(
            com.example.data.FamilyMuralItem(
                id = "shop_1",
                title = "Arroz",
                isNote = false,
                completed = false
            ),
            com.example.data.FamilyMuralItem(
                id = "note_done",
                title = "Recado já concluído",
                isNote = true,
                completed = true
            ),
            com.example.data.FamilyMuralItem(
                id = "note_normal",
                title = "Tirar o lixo às 20h",
                isNote = true,
                completed = false,
                importanceLevel = com.example.data.MuralImportanceLevel.NORMAL,
                createdAtEpochMs = 1000L
            ),
            com.example.data.FamilyMuralItem(
                id = "note_urgent",
                title = "Chave reserva com o porteiro",
                isNote = true,
                completed = false,
                pinned = true,
                importanceLevel = com.example.data.MuralImportanceLevel.MUITO_IMPORTANTE,
                createdAtEpochMs = 500L
            )
        )

        val activeRecados = com.example.ui.filterActiveHubRecados(allItems)
        assertEquals(2, activeRecados.size)
        assertEquals("Recado (2)", com.example.ui.formatHubRecadoPillLabel(activeRecados.size))
        assertEquals("note_urgent", activeRecados.first().id)
        assertEquals("note_normal", activeRecados.last().id)

        // 3. Completing or removing recados dynamically updates the count back down to Recado (0)
        val afterComplete = com.example.ui.filterActiveHubRecados(
            allItems.map { if (it.id == "note_urgent") it.copy(completed = true) else it }
        )
        assertEquals(1, afterComplete.size)
        assertEquals("Recado (1)", com.example.ui.formatHubRecadoPillLabel(afterComplete.size))

        val afterRemoveAll = com.example.ui.filterActiveHubRecados(
            allItems.filterNot { it.id == "note_urgent" || it.id == "note_normal" }
        )
        assertEquals(0, afterRemoveAll.size)
        assertEquals("Recado (0)", com.example.ui.formatHubRecadoPillLabel(afterRemoveAll.size))
    }

    @Test
    fun hubFinanceModuleToggle_hidesAndShowsHubCardWithoutAffectingMainFinanceTab() {
        context.getSharedPreferences("aura_customization_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()

        val repo = CustomizationRepository(context)
        // Enabled by default on Hub
        assertTrue(repo.configFlow.value.isHubFinanceVisible())
        assertTrue(repo.configFlow.value.hubFinanceEnabled)

        // Turning off hides Finance card on Hub and persists across repository reload
        repo.updateHubFinanceModule(false)
        assertFalse(repo.configFlow.value.isHubFinanceVisible())
        assertFalse(repo.configFlow.value.hubFinanceEnabled)
        assertFalse(com.example.data.HubWidgetIds.BALANCE_RING in repo.configFlow.value.enabledHubWidgets)

        val reloadedOff = CustomizationRepository(context)
        assertFalse(reloadedOff.configFlow.value.isHubFinanceVisible())
        assertFalse(reloadedOff.configFlow.value.hubFinanceEnabled)

        // Turning back on via widget toggle restores visibility
        reloadedOff.toggleHubWidget(com.example.data.HubWidgetIds.BALANCE_RING, true)
        assertTrue(reloadedOff.configFlow.value.isHubFinanceVisible())
        assertTrue(reloadedOff.configFlow.value.hubFinanceEnabled)

        // Confirm MURAL_NOTES is removed from Profile Hub Widget catalog
        assertFalse(
            com.example.data.CustomizationCatalog.hubWidgets.any {
                it.id == com.example.data.HubWidgetIds.MURAL_NOTES
            }
        )
    }

    @Test
    fun topNotebookDiaryAccess_requiresPinOnlyWhenLockEnabledAndNeverBlocksOtherTabs() {
        // Lock disabled: entering Diary (subTab = 0) never requires PIN
        assertFalse(
            com.example.ui.shouldRequireDiaryLockOnEntry(
                diaryBiometricLockEnabled = false,
                isUnlockedInThisVisit = false,
                targetSubTab = 0
            )
        )

        // Lock enabled: entering Diary via top notebook icon (subTab = 0) requires PIN when not yet unlocked
        assertTrue(
            com.example.ui.shouldRequireDiaryLockOnEntry(
                diaryBiometricLockEnabled = true,
                isUnlockedInThisVisit = false,
                targetSubTab = 0
            )
        )

        // Lock enabled: after unlocking in current visit, Diary is accessible
        assertFalse(
            com.example.ui.shouldRequireDiaryLockOnEntry(
                diaryBiometricLockEnabled = true,
                isUnlockedInThisVisit = true,
                targetSubTab = 0
            )
        )

        // Lock enabled: Shopping/Mural tab (subTab = 1) is NEVER blocked by Diary PIN
        assertFalse(
            com.example.ui.shouldRequireDiaryLockOnEntry(
                diaryBiometricLockEnabled = true,
                isUnlockedInThisVisit = false,
                targetSubTab = 1
            )
        )
    }

    @Test
    fun hubWidgetOrderingAndCloudSync_respectsCustomOrderVisibilityAndRestoresFromCloud() {
        context.getSharedPreferences("aura_customization_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()

        val repo = CustomizationRepository(context)
        repo.bindActiveMemberAndSyncHealthSettings(userId = "member_marcus", remoteMemberSettings = null)

        // 1. Default body block order follows HubWidgetIds.defaultOrder: TASKS_TODAY, HEALTH_SUMMARY, BALANCE_RING
        val defaultBlocks = com.example.ui.resolveOrderedVisibleHubBlocks(repo.configFlow.value)
        assertEquals(
            listOf(
                com.example.data.HubWidgetIds.TASKS_TODAY,
                com.example.data.HubWidgetIds.HEALTH_SUMMARY,
                com.example.data.HubWidgetIds.BALANCE_RING
            ),
            defaultBlocks
        )

        // 2. Reordering moves HEALTH_SUMMARY to the top and BALANCE_RING above TASKS_TODAY
        repeat(6) {
            repo.moveHubWidget(com.example.data.HubWidgetIds.BALANCE_RING, -1)
        }
        repeat(6) {
            repo.moveHubWidget(com.example.data.HubWidgetIds.HEALTH_SUMMARY, -1)
        }
        val reorderedBlocks = com.example.ui.resolveOrderedVisibleHubBlocks(repo.configFlow.value)
        assertEquals(
            listOf(
                com.example.data.HubWidgetIds.HEALTH_SUMMARY,
                com.example.data.HubWidgetIds.BALANCE_RING,
                com.example.data.HubWidgetIds.TASKS_TODAY
            ),
            reorderedBlocks
        )

        // 3. Disabling Finance on Hub hides BALANCE_RING while keeping HEALTH_SUMMARY and TASKS_TODAY ordered
        repo.updateHubFinanceModule(false)
        assertEquals(
            listOf(
                com.example.data.HubWidgetIds.HEALTH_SUMMARY,
                com.example.data.HubWidgetIds.TASKS_TODAY
            ),
            com.example.ui.resolveOrderedVisibleHubBlocks(repo.configFlow.value)
        )

        // 4. Cloud payload exports hubFinanceEnabled, enabledHubWidgets, and hubWidgetOrder and restores cleanly
        val cloudPayload = repo.currentMemberThemeProfilesPayload()
        assertEquals(false, cloudPayload["hubFinanceEnabled"])

        context.getSharedPreferences("aura_customization_prefs", Context.MODE_PRIVATE)
            .edit().clear().commit()
        val restoredRepo = CustomizationRepository(context)
        restoredRepo.bindActiveMemberAndSyncHealthSettings(userId = "member_marcus", remoteMemberSettings = null)
        restoredRepo.syncMemberThemeProfilesFromCloud(
            userId = "member_marcus",
            remoteData = cloudPayload
        )

        assertFalse(restoredRepo.configFlow.value.hubFinanceEnabled)
        assertFalse(restoredRepo.configFlow.value.isHubFinanceVisible())
        assertEquals(
            listOf(
                com.example.data.HubWidgetIds.HEALTH_SUMMARY,
                com.example.data.HubWidgetIds.TASKS_TODAY
            ),
            com.example.ui.resolveOrderedVisibleHubBlocks(restoredRepo.configFlow.value)
        )
    }

    @Test
    fun universalAssistantEngine_resolvesContextualFollowUpsAndAnswersHealthQueriesSafely() {
        val today = 20510L
        val todayIso = com.example.data.DateCalendarUtils.formatIsoDate(today)
        val ym = com.example.data.DateCalendarUtils.yearMonthFromEpochDay(today)
        val txs = listOf(
            com.example.data.FinanceTransaction(
                id = "tx_food_1",
                title = "Supermercado",
                amountOriginal = 320.0,
                amountBrl = 320.0,
                type = "EXPENSE",
                category = "Alimentação",
                dateEpochDay = today - 1L,
                yearMonth = ym
            ),
            com.example.data.FinanceTransaction(
                id = "tx_home_1",
                title = "Condomínio",
                amountOriginal = 900.0,
                amountBrl = 900.0,
                type = "EXPENSE",
                category = "Moradia",
                dateEpochDay = today - 2L,
                yearMonth = ym
            )
        )
        val tasks = listOf(
            com.example.data.TaskItem(
                id = "t_today",
                title = "Reunião Escolar",
                dateEpochDay = today,
                alarmHour = 14,
                alarmMinute = 0
            ),
            com.example.data.TaskItem(
                id = "t_tomorrow",
                title = "Dentista",
                dateEpochDay = today + 1L,
                alarmHour = 10,
                alarmMinute = 30
            )
        )
        val healthState = com.example.data.HealthModuleState(
            glucoseRecords = listOf(
                com.example.data.GlucoseRecord(
                    id = "g1",
                    dateIso = todayIso,
                    dateEpochDay = today,
                    timeHHmm = "08:15",
                    slot = "Jejum",
                    valueMgDl = 94,
                    notes = ""
                )
            ),
            bloodPressureRecords = listOf(
                com.example.data.BloodPressureRecord(
                    id = "bp1",
                    dateIso = todayIso,
                    dateEpochDay = today,
                    timeHHmm = "09:00",
                    systolic = 118,
                    diastolic = 76,
                    pulseBpm = 68,
                    notes = ""
                )
            ),
            trackers = listOf(
                com.example.data.DailyTrackerHabit(
                    id = "water_1",
                    title = "Água",
                    emoji = "💧",
                    unit = "copos",
                    targetValue = 8
                )
            ),
            trackerProgressByDate = mapOf(
                todayIso to mapOf("water_1" to 5)
            ),
            babyVaccines = listOf(
                com.example.data.BabyVaccineRecord(
                    id = "v1",
                    name = "Pentavalente",
                    status = com.example.data.BabyVaccineStatus.PENDING
                ),
                com.example.data.BabyVaccineRecord(
                    id = "v2",
                    name = "BCG",
                    status = com.example.data.BabyVaccineStatus.TAKEN
                )
            )
        )

        val snapshot = com.example.data.OmniAssistantDataSnapshot.buildFromAppState(
            referenceEpochDay = today,
            transactions = txs,
            tasks = tasks,
            muralItems = emptyList(),
            healthState = healthState
        )

        // 1. Follow-up question after spending question ("E só em alimentação?")
        val spendingHistory = listOf(
            com.example.data.OmniAssistantConversationTurn(
                userText = "Quanto gastei este mês?",
                assistantReply = "Neste mês você gastou R$ 1.220,00."
            )
        )
        assertTrue(
            com.example.data.OmniUniversalAssistantEngine.isQuestionPhrase(
                "E só em alimentação?",
                spendingHistory
            )
        )
        val resolvedFoodFollowUp = com.example.data.OmniUniversalAssistantEngine.resolveFollowUpQuestion(
            "E só em alimentação?",
            spendingHistory
        )
        assertTrue(resolvedFoodFollowUp.contains("alimentação", ignoreCase = true))
        val foodAnswer = com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
            question = "E só em alimentação?",
            snapshot = snapshot,
            conversationHistory = spendingHistory
        )
        assertTrue(foodAnswer.contains("320,00"))

        // 2. Follow-up question after agenda question ("E amanhã?")
        val agendaHistory = listOf(
            com.example.data.OmniAssistantConversationTurn(
                userText = "O que tem na agenda hoje?",
                assistantReply = "Hoje você tem Reunião Escolar."
            )
        )
        val tomorrowAnswer = com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
            question = "E amanhã?",
            snapshot = snapshot,
            conversationHistory = agendaHistory
        )
        assertTrue(tomorrowAnswer.contains("Dentista"))

        // 3. Health queries (glucose, blood pressure, water, vaccines)
        assertTrue(
            com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
                question = "Qual minha última glicemia?",
                snapshot = snapshot
            ).contains("94 mg/dL")
        )
        assertTrue(
            com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
                question = "Como está minha pressão?",
                snapshot = snapshot
            ).contains("118/76")
        )
        assertTrue(
            com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
                question = "Quanta água bebi hoje?",
                snapshot = snapshot
            ).contains("5/8")
        )
        assertTrue(
            com.example.data.OmniUniversalAssistantEngine.answerQuestionFromSnapshotOffline(
                question = "Quantas vacinas pendentes?",
                snapshot = snapshot
            ).contains("1")
        )

        // 4. Privacy boundary: snapshot prompt context NEVER contains Private Diary references
        val promptContext = snapshot.toCompactPromptContext()
        assertFalse(promptContext.contains("diário", ignoreCase = true))
        assertFalse(promptContext.contains("diary", ignoreCase = true))
    }
}
