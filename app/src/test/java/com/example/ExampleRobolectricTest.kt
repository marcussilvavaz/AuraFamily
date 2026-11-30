package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import kotlinx.coroutines.runBlocking
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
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
}
