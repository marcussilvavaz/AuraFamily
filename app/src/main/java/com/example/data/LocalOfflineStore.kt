package com.example.data

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.UUID

/**
 * Local on-device reactive store used when login is disabled / bypassed for fast testing.
 * Persists tasks, transactions, subscriptions, savings goals, bank accounts, and family members in SharedPreferences.
 */
class LocalOfflineStore(context: Context) {
    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _userProfileFlow = MutableStateFlow(loadUserProfile())
    val userProfileFlow: StateFlow<UserProfile> = _userProfileFlow.asStateFlow()

    private val _householdFlow = MutableStateFlow(loadHousehold())
    val householdFlow: StateFlow<Household> = _householdFlow.asStateFlow()

    private val _tasksFlow = MutableStateFlow(loadTasks())
    val tasksFlow: StateFlow<List<TaskItem>> = _tasksFlow.asStateFlow()

    private val _transactionsFlow = MutableStateFlow(loadTransactions())
    val transactionsFlow: StateFlow<List<FinanceTransaction>> = _transactionsFlow.asStateFlow()

    private val _subscriptionsFlow = MutableStateFlow(loadSubscriptions())
    val subscriptionsFlow: StateFlow<List<SubscriptionBill>> = _subscriptionsFlow.asStateFlow()

    private val _savingsGoalsFlow = MutableStateFlow(loadSavingsGoals())
    val savingsGoalsFlow: StateFlow<List<SavingsGoal>> = _savingsGoalsFlow.asStateFlow()

    private val _loansFlow = MutableStateFlow(loadLoans())
    val loansFlow: StateFlow<List<LoanRecord>> = _loansFlow.asStateFlow()

    private val _priceHistoryFlow = MutableStateFlow(loadPriceHistory())
    val priceHistoryFlow: StateFlow<List<PriceHistoryEntry>> = _priceHistoryFlow.asStateFlow()

    private val _investmentsFlow = MutableStateFlow(loadInvestments())
    val investmentsFlow: StateFlow<List<InvestmentAsset>> = _investmentsFlow.asStateFlow()

    private val _investmentDividendsFlow = MutableStateFlow(loadInvestmentDividends())
    val investmentDividendsFlow: StateFlow<List<InvestmentDividendRecord>> = _investmentDividendsFlow.asStateFlow()

    private fun loadUserProfile(): UserProfile {
        val houseId = prefs.getString(KEY_HOUSEHOLD_ID, "FAM_OMNI_LOCAL") ?: "FAM_OMNI_LOCAL"
        val theme = prefs.getString(KEY_THEME_MODE, "SYSTEM") ?: "SYSTEM"
        val rawName = (prefs.getString(KEY_MEMBER_NAME, "") ?: "").trim()
        val displayName = rawName
            .replace("Família Aura (Modo Local)", "")
            .replace("Você (Omni)", "")
            .replace("Aura", "Omni")
            .trim()
            .let { n ->
                if (n.equals("Você", ignoreCase = true) ||
                    n.equals("Voce", ignoreCase = true) ||
                    n.equals("VO", ignoreCase = true)
                ) "" else n
            }
        val colorHex = prefs.getLong(KEY_MEMBER_COLOR_HEX, 0xFF0E7C5B)
        val emoji = prefs.getString(KEY_MEMBER_EMOJI, "🌿") ?: "🌿"
        val initials = prefs.getString(KEY_MEMBER_INITIALS, "OM") ?: "OM"
        val role = prefs.getString(KEY_MEMBER_ROLE, "ADMIN") ?: "ADMIN"
        val splitPct = prefs.getFloat(KEY_MEMBER_SPLIT_PCT, 50f).toDouble()
        val avatarBase64 = prefs.getString(KEY_MEMBER_AVATAR_BASE64, "") ?: ""
        val email = prefs.getString(KEY_MEMBER_EMAIL, "") ?: ""
        return UserProfile(
            id = LOCAL_USER_ID,
            userId = LOCAL_USER_ID,
            displayName = displayName,
            email = email,
            avatarBase64 = avatarBase64,
            householdId = houseId,
            themeMode = theme,
            baseCurrency = "BRL",
            memberColorHex = colorHex,
            avatarEmoji = emoji,
            avatarInitials = initials,
            memberRole = role,
            defaultSplitPercentage = splitPct
        )
    }

    fun updateUserMemberIdentity(
        displayName: String,
        memberColorHex: Long,
        avatarEmoji: String,
        avatarInitials: String,
        memberRole: String,
        defaultSplitPercentage: Double,
        avatarBase64: String = _userProfileFlow.value.avatarBase64,
        email: String = _userProfileFlow.value.email
    ) {
        val cleanName = displayName.trim().let { n ->
            if (n.equals("Você", ignoreCase = true) ||
                n.equals("Voce", ignoreCase = true) ||
                n.equals("VO", ignoreCase = true)
            ) "" else n
        }
        prefs.edit()
            .putString(KEY_MEMBER_NAME, cleanName)
            .putLong(KEY_MEMBER_COLOR_HEX, memberColorHex)
            .putString(KEY_MEMBER_EMOJI, avatarEmoji.ifBlank { "🌿" })
            .putString(KEY_MEMBER_INITIALS, avatarInitials.take(3).ifBlank { "OM" })
            .putString(KEY_MEMBER_ROLE, memberRole.ifBlank { "ADMIN" })
            .putFloat(KEY_MEMBER_SPLIT_PCT, defaultSplitPercentage.toFloat())
            .putString(KEY_MEMBER_AVATAR_BASE64, avatarBase64)
            .putString(KEY_MEMBER_EMAIL, email)
            .apply()
        _userProfileFlow.value = loadUserProfile()
        _householdFlow.value = loadHousehold()

        if (cleanName.isNotBlank()) {
            val updatedTasks = _tasksFlow.value.map { task ->
                if (task.userId == LOCAL_USER_ID || task.assignedMemberId == LOCAL_USER_ID || task.assignedMemberId.isBlank()) {
                    task.copy(
                        assignedMemberColorHex = memberColorHex,
                        createdByColorHex = memberColorHex,
                        assignedMemberName = if (task.privacyScope == PrivacyScope.PERSONAL) "Só Meu ($cleanName)" else cleanName
                    )
                } else {
                    task
                }
            }
            saveTasks(updatedTasks)
            _tasksFlow.value = updatedTasks
        }
    }

    private fun loadExtraMembers(ownerProfile: UserProfile): List<FamilyMemberBadge> {
        val ownerList = if (ownerProfile.displayName.isNotBlank()) {
            listOf(
                FamilyMemberBadge(
                    userId = ownerProfile.userId,
                    displayName = ownerProfile.displayName,
                    email = ownerProfile.email,
                    avatarBase64 = ownerProfile.avatarBase64,
                    colorHex = ownerProfile.memberColorHex,
                    avatarEmoji = ownerProfile.avatarEmoji,
                    role = ownerProfile.memberRole,
                    isCurrentUser = true
                )
            )
        } else {
            emptyList()
        }
        val raw = prefs.getString(KEY_FAMILY_MEMBERS_JSON, null) ?: return ownerList
        return try {
            val arr = JSONArray(raw)
            val others = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val uid = obj.optString("userId", "")
                    val rawDisp = obj.optString("displayName", "").trim()
                    if (rawDisp.equals("Você", ignoreCase = true) ||
                        rawDisp.equals("Voce", ignoreCase = true) ||
                        rawDisp.equals("VO", ignoreCase = true) ||
                        rawDisp.equals("Família", ignoreCase = true)
                    ) continue
                    if ((uid.isNotBlank() && uid != ownerProfile.userId) || rawDisp.isNotBlank()) {
                        add(
                            FamilyMemberBadge(
                                userId = uid,
                                displayName = rawDisp,
                                email = obj.optString("email", ""),
                                avatarBase64 = obj.optString("avatarBase64", ""),
                                colorHex = obj.optLong("colorHex", 0xFF2962FF),
                                avatarEmoji = obj.optString("avatarEmoji", "👤"),
                                role = obj.optString("role", "ADULT")
                            )
                        )
                    }
                }
            }
            (ownerList + others).distinctBy { it.userId.ifBlank { it.displayName.lowercase() } }
        } catch (_: Exception) {
            ownerList
        }
    }

    private fun saveExtraMembers(members: List<FamilyMemberBadge>) {
        val arr = JSONArray()
        members
            .filter {
                it.userId != LOCAL_USER_ID &&
                    it.displayName.isNotBlank() &&
                    !it.displayName.equals("Você", ignoreCase = true) &&
                    !it.displayName.equals("Voce", ignoreCase = true) &&
                    !it.displayName.equals("VO", ignoreCase = true) &&
                    !it.displayName.equals("Família", ignoreCase = true)
            }
            .distinctBy { it.userId.ifBlank { it.displayName.lowercase() } }
            .forEach { m ->
                arr.put(
                    JSONObject().apply {
                        put("userId", m.userId)
                        put("displayName", m.displayName)
                        put("email", m.email)
                        put("avatarBase64", m.avatarBase64)
                        put("colorHex", m.colorHex)
                        put("avatarEmoji", m.avatarEmoji)
                        put("role", m.role)
                    }
                )
            }
        prefs.edit().putString(KEY_FAMILY_MEMBERS_JSON, arr.toString()).apply()
    }

    fun saveFamilyMember(member: FamilyMemberBadge) {
        val current = loadExtraMembers(loadUserProfile()).toMutableList()
        if (member.userId == LOCAL_USER_ID) {
            updateUserMemberIdentity(
                displayName = member.displayName,
                memberColorHex = member.colorHex,
                avatarEmoji = member.avatarEmoji,
                avatarInitials = member.displayName.take(2).uppercase(),
                memberRole = member.role,
                defaultSplitPercentage = 50.0
            )
            return
        }
        val cleanId = member.userId.ifBlank { "mem_" + UUID.randomUUID().toString().take(8) }
        val cleanMember = member.copy(
            userId = cleanId,
            displayName = member.displayName.trim().ifBlank { "Familiar" },
            avatarEmoji = member.avatarEmoji.ifBlank { "👤" }
        )
        val idx = current.indexOfFirst { it.userId == cleanId }
        if (idx >= 0) {
            current[idx] = cleanMember
        } else {
            current.add(cleanMember)
        }
        saveExtraMembers(current)
        _householdFlow.value = loadHousehold()
    }

    fun removeFamilyMember(memberUserId: String) {
        if (memberUserId == LOCAL_USER_ID) return
        val current = loadExtraMembers(loadUserProfile()).filterNot { it.userId == memberUserId }
        saveExtraMembers(current)
        _householdFlow.value = loadHousehold()
    }

    private fun loadBankAccounts(): List<BankAccount> {
        val raw = prefs.getString(KEY_BANK_ACCOUNTS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            var dirtyCashAccount = false
            val loaded = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "")
                    if (id.isNotBlank()) {
                        val rawAcc = BankAccount(
                            id = id,
                            name = obj.optString("name", "Conta"),
                            institution = obj.optString("institution", "Outro"),
                            initialBalanceBrl = obj.optDouble("initialBalanceBrl", 0.0),
                            creditLimitBrl = obj.optDouble("creditLimitBrl", 0.0),
                            closingDay = obj.optInt("closingDay", 0),
                            dueDay = obj.optInt("dueDay", 0),
                            colorHex = obj.optLong("colorHex", 0xFF0E7C5B),
                            iconEmoji = obj.optString("iconEmoji", "🏦"),
                            limitAlertThresholdPercent = obj.optInt("limitAlertThresholdPercent", 80),
                            closingDueAlarmEnabled = obj.optBoolean("closingDueAlarmEnabled", true),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            ownerUserId = obj.optString("ownerUserId", "")
                        )
                        val sanitized = rawAcc.sanitized()
                        if (sanitized != rawAcc) dirtyCashAccount = true
                        add(sanitized)
                    }
                }
            }
            if (dirtyCashAccount) {
                saveBankAccounts(loaded)
            }
            loaded
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveBankAccounts(accounts: List<BankAccount>) {
        val arr = JSONArray()
        accounts.map { it.sanitized() }.forEach { acc ->
            arr.put(
                JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("institution", acc.institution)
                    put("initialBalanceBrl", acc.initialBalanceBrl)
                    put("creditLimitBrl", acc.creditLimitBrl)
                    put("closingDay", acc.closingDay)
                    put("dueDay", acc.dueDay)
                    put("colorHex", acc.colorHex)
                    put("iconEmoji", acc.iconEmoji)
                    put("limitAlertThresholdPercent", acc.limitAlertThresholdPercent)
                    put("closingDueAlarmEnabled", acc.closingDueAlarmEnabled)
                    put("privacyScope", acc.privacyScope)
                    put("ownerUserId", acc.ownerUserId)
                }
            )
        }
        prefs.edit().putString(KEY_BANK_ACCOUNTS_JSON, arr.toString()).apply()
    }

    fun saveBankAccount(account: BankAccount): Int {
        val current = loadBankAccounts().toMutableList()
        val cleanId = account.id.ifBlank { "acc_" + UUID.randomUUID().toString().take(8) }
        val existingAcc = current.firstOrNull { it.id == cleanId }
        val resolvedOwner = when {
            account.privacyScope != PrivacyScope.PERSONAL -> ""
            account.ownerUserId.isNotBlank() -> account.ownerUserId
            existingAcc?.ownerUserId?.isNotBlank() == true -> existingAcc.ownerUserId
            else -> loadUserProfile().userId.ifBlank { LOCAL_USER_ID }
        }
        val cleanAccount = account.copy(
            id = cleanId,
            name = account.name.trim().ifBlank { account.institution.ifBlank { "Conta" } },
            institution = account.institution.trim().ifBlank { "Banco" },
            iconEmoji = account.iconEmoji.ifBlank { "🏦" },
            ownerUserId = resolvedOwner
        ).sanitized()
        val idx = current.indexOfFirst { it.id == cleanId }
        if (idx >= 0) {
            current[idx] = cleanAccount
        } else {
            current.add(cleanAccount)
        }
        saveBankAccounts(current)
        val migratedCount = if (cleanAccount.privacyScope == PrivacyScope.PERSONAL) {
            migratePersonalAccountTransactions(current)
        } else {
            0
        }
        _householdFlow.value = loadHousehold()
        com.example.widget.OmniHomeWidgetProvider.requestUpdate(appContext)
        return migratedCount
    }

    fun migratePersonalAccountTransactions(accounts: List<BankAccount> = loadBankAccounts()): Int {
        val personalById = accounts
            .filter { it.privacyScope == PrivacyScope.PERSONAL && it.id.isNotBlank() }
            .associateBy { it.id }
        if (personalById.isEmpty()) return 0

        val currentTxs = _transactionsFlow.value
        var migrated = 0
        val updated = currentTxs.map { tx ->
            val linkedPersonalAcc = personalById[tx.accountId] ?: personalById[tx.destinationAccountId]
            if (linkedPersonalAcc != null && (tx.privacyScope != PrivacyScope.PERSONAL || tx.splitMode != SplitMode.NONE)) {
                migrated++
                val ownerUid = linkedPersonalAcc.ownerUserId.ifBlank { tx.userId.ifBlank { LOCAL_USER_ID } }
                tx.copy(
                    userId = ownerUid,
                    privacyScope = PrivacyScope.PERSONAL,
                    responsibleMemberId = ownerUid,
                    splitMode = SplitMode.NONE,
                    splitWithMemberIds = emptyList(),
                    splitSharesMap = emptyMap(),
                    splitShares = emptyList()
                )
            } else {
                tx
            }
        }
        if (migrated > 0) {
            saveTransactions(updated)
            _transactionsFlow.value = updated
        }
        return migrated
    }

    fun deleteBankAccount(accountId: String) {
        val current = loadBankAccounts().filterNot { it.id == accountId }
        saveBankAccounts(current)
        _householdFlow.value = loadHousehold()
        com.example.widget.OmniHomeWidgetProvider.requestUpdate(appContext)
    }

    private fun loadHousehold(): Household {
        val houseId = prefs.getString(KEY_HOUSEHOLD_ID, "FAM_OMNI_LOCAL") ?: "FAM_OMNI_LOCAL"
        val rawName = prefs.getString(KEY_HOUSEHOLD_NAME, "Família Omni") ?: "Família Omni"
        val name = rawName.replace("Família Aura", "Família Omni")
        val rawIncome = prefs.getFloat(KEY_MONTHLY_INCOME, 0f).toDouble()
        val income = if (rawIncome == 8500.0 && !prefs.getBoolean(KEY_USER_EDITED_BUDGET, false)) 0.0 else rawIncome
        val rawNeeds = prefs.getInt(KEY_NEEDS_PCT, 60)
        val rawWants = prefs.getInt(KEY_WANTS_PCT, 20)
        val rawSavings = prefs.getInt(KEY_SAVINGS_PCT, 20)
        val isLegacy503020 = rawNeeds == 50 && rawWants == 30 && rawSavings == 20 &&
            !prefs.getBoolean(KEY_USER_EDITED_BUDGET, false)
        val needs = (if (isLegacy503020) 60 else rawNeeds).toLong()
        val wants = (if (isLegacy503020) 20 else rawWants).toLong()
        val savings = (if (isLegacy503020) 20 else rawSavings).toLong()
        val defaultSplit = prefs.getString(KEY_DEFAULT_SPLIT_MODE, SplitMode.EQUAL) ?: SplitMode.EQUAL
        val profile = loadUserProfile()
        val budgetsRaw = prefs.getString(KEY_CATEGORY_BUDGETS_JSON, null)
        val budgetsMap = runCatching {
            if (budgetsRaw.isNullOrBlank()) emptyMap() else deserializeDoubleMap(JSONObject(budgetsRaw))
        }.getOrDefault(emptyMap())
        val customCatsRaw = prefs.getString(KEY_CUSTOM_CATEGORIES_JSON, null)
        val customCatsList = runCatching {
            if (customCatsRaw.isNullOrBlank()) emptyList() else deserializeStringList(JSONArray(customCatsRaw))
        }.getOrDefault(emptyList())
        val inviteOpen = prefs.getBoolean(KEY_INVITE_OPEN, false)
        val loadedMembers = loadExtraMembers(profile)
        val memberUids = (listOf(LOCAL_USER_ID) + loadedMembers.map { it.userId }.filter { it.isNotBlank() }).distinct()
        val dppDate = prefs.getString(KEY_PREGNANCY_DPP, "") ?: ""
        val compMode = prefs.getString(KEY_PREGNANCY_COMP_MODE, "TODOS") ?: "TODOS"
        val babyName = prefs.getString(KEY_BABY_NAME, "") ?: ""
        val babyGender = prefs.getString(KEY_BABY_GENDER, "SURPRESA") ?: "SURPRESA"
        val geminiKey = prefs.getString(KEY_GEMINI_API_KEY, "") ?: ""
        val priceSearchCity = (prefs.getString(KEY_PRICE_SEARCH_CITY, "Rio de Janeiro - RJ") ?: "Rio de Janeiro - RJ")
            .ifBlank { "Rio de Janeiro - RJ" }
        val brokerageCashRaw = prefs.getString(KEY_BROKERAGE_CASH_JSON, null)
        val brokerageCashMap = runCatching {
            if (brokerageCashRaw.isNullOrBlank()) emptyMap() else deserializeDoubleMap(JSONObject(brokerageCashRaw))
        }.getOrDefault(emptyMap())
        val targetsRaw = prefs.getString(KEY_INVESTMENT_TARGETS_JSON, null)
        val targetsMap = runCatching {
            if (targetsRaw.isNullOrBlank()) emptyMap() else deserializeDoubleMap(JSONObject(targetsRaw))
        }.getOrDefault(emptyMap())
        return Household(
            id = houseId,
            householdId = houseId,
            name = name,
            ownerId = LOCAL_USER_ID,
            memberUids = memberUids,
            inviteOpen = inviteOpen,
            monthlyIncomeBrl = income,
            needsPercentage = needs,
            wantsPercentage = wants,
            savingsPercentage = savings,
            defaultSplitMode = defaultSplit,
            pregnancyDppDate = dppDate,
            pregnancyComparisonMode = compMode,
            babyName = babyName,
            babyGender = babyGender,
            geminiApiKey = geminiKey,
            priceSearchCity = priceSearchCity,
            members = loadedMembers,
            bankAccounts = loadBankAccounts(),
            categoryBudgetsBrl = budgetsMap,
            customCategories = customCatsList,
            muralItems = OmniBackupAndMigrationManager.getFamilyMuralItems(appContext),
            brokerageCashByScope = brokerageCashMap,
            investmentClassTargets = targetsMap
        )
    }

    fun updateBrokerageCashAndTargets(
        brokerageCashByScope: Map<String, Double> = _householdFlow.value.brokerageCashByScope,
        investmentClassTargets: Map<String, Double> = _householdFlow.value.investmentClassTargets
    ) {
        val cleanCash = brokerageCashByScope.mapValues { (_, v) ->
            PortfolioMetricsEngine.round2(v.coerceAtLeast(0.0))
        }
        val cleanTargets = investmentClassTargets.mapValues { (_, v) ->
            PortfolioMetricsEngine.round2(v.coerceIn(0.0, 100.0))
        }
        prefs.edit()
            .putString(KEY_BROKERAGE_CASH_JSON, serializeDoubleMap(cleanCash).toString())
            .putString(KEY_INVESTMENT_TARGETS_JSON, serializeDoubleMap(cleanTargets).toString())
            .apply()
        _householdFlow.value = loadHousehold()
    }

    fun updateHouseholdPregnancyAndBabyConfig(
        dppDate: String,
        comparisonMode: String,
        babyName: String = _householdFlow.value.babyName,
        babyGender: String = _householdFlow.value.babyGender
    ) {
        prefs.edit()
            .putString(KEY_PREGNANCY_DPP, dppDate.trim())
            .putString(KEY_PREGNANCY_COMP_MODE, comparisonMode.trim().ifBlank { "TODOS" })
            .putString(KEY_BABY_NAME, babyName.trim())
            .putString(KEY_BABY_GENDER, babyGender.trim().ifBlank { "SURPRESA" })
            .apply()
        _householdFlow.value = loadHousehold()
    }

    fun updateHouseholdGeminiApiKey(apiKey: String) {
        prefs.edit().putString(KEY_GEMINI_API_KEY, apiKey.trim()).apply()
        _householdFlow.value = loadHousehold()
    }

    fun updateHouseholdPriceSearchCity(city: String) {
        val clean = city.trim().ifBlank { "Rio de Janeiro - RJ" }
        prefs.edit().putString(KEY_PRICE_SEARCH_CITY, clean).apply()
        _householdFlow.value = loadHousehold()
    }

    fun updateHouseholdInviteOpen(inviteOpen: Boolean) {
        prefs.edit().putBoolean(KEY_INVITE_OPEN, inviteOpen).apply()
        _householdFlow.value = loadHousehold()
    }

    fun saveCustomCategories(categories: List<String>) {
        val clean = categories.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
        prefs.edit().putString(KEY_CUSTOM_CATEGORIES_JSON, serializeStringList(clean).toString()).apply()
        _householdFlow.value = loadHousehold()
    }

    fun syncHouseholdMuralItems(items: List<FamilyMuralItem>) {
        OmniBackupAndMigrationManager.saveFamilyMuralItems(appContext, items, notifyWidgets = true)
        _householdFlow.value = loadHousehold()
    }

    fun updateThemeMode(themeMode: String) {
        val valid = if (themeMode in listOf("SYSTEM", "LIGHT", "DARK", "AMOLED")) themeMode else "SYSTEM"
        prefs.edit().putString(KEY_THEME_MODE, valid).apply()
        _userProfileFlow.value = loadUserProfile()
    }

    fun switchHousehold(code: String, familyName: String): String {
        val cleanCode = code.trim().uppercase().ifBlank { "FAM_OMNI_LOCAL" }
        val cleanName = familyName.trim().ifBlank { "Família Omni" }
        prefs.edit()
            .putString(KEY_HOUSEHOLD_ID, cleanCode)
            .putString(KEY_HOUSEHOLD_NAME, cleanName)
            .apply()
        _userProfileFlow.value = loadUserProfile()
        _householdFlow.value = loadHousehold()
        return cleanCode
    }

    fun updateHouseholdBudgetPlan(
        name: String,
        monthlyIncomeBrl: Double,
        needsPct: Int,
        wantsPct: Int,
        savingsPct: Int,
        defaultSplitMode: String = SplitMode.EQUAL
    ) {
        prefs.edit()
            .putString(KEY_HOUSEHOLD_NAME, name.trim().ifBlank { "Família Omni" })
            .putFloat(KEY_MONTHLY_INCOME, monthlyIncomeBrl.toFloat())
            .putInt(KEY_NEEDS_PCT, needsPct)
            .putInt(KEY_WANTS_PCT, wantsPct)
            .putInt(KEY_SAVINGS_PCT, savingsPct)
            .putString(KEY_DEFAULT_SPLIT_MODE, defaultSplitMode)
            .putBoolean(KEY_USER_EDITED_BUDGET, true)
            .apply()
        _householdFlow.value = loadHousehold()
    }

    // JSON Helpers
    private fun serializeStringList(list: List<String>): JSONArray {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr
    }

    private fun deserializeStringList(arr: JSONArray?): List<String> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val item = arr.optString(i)
                if (item.isNotBlank()) add(item)
            }
        }
    }

    private fun serializeIntList(list: List<Int>): JSONArray {
        val arr = JSONArray()
        list.forEach { arr.put(it) }
        return arr
    }

    private fun deserializeIntList(arr: JSONArray?): List<Int> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val v = arr.optInt(i, 0)
                if (v in 1..7) add(v)
            }
        }
    }

    private fun serializeDoubleMap(map: Map<String, Double>): JSONObject {
        val obj = JSONObject()
        map.forEach { (k, v) -> obj.put(k, v) }
        return obj
    }

    private fun deserializeDoubleMap(obj: JSONObject?): Map<String, Double> {
        if (obj == null) return emptyMap()
        val result = mutableMapOf<String, Double>()
        val keys = obj.keys()
        while (keys.hasNext()) {
            val k = keys.next()
            result[k] = obj.optDouble(k, 0.0)
        }
        return result
    }

    private fun serializeSplitShares(shares: List<ExpenseSplitShare>): JSONArray {
        val arr = JSONArray()
        shares.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("memberId", s.memberId)
                    put("memberName", s.memberName)
                    put("memberColorHex", s.memberColorHex)
                    put("memberEmoji", s.memberEmoji)
                    put("percentage", s.percentage)
                    put("shareAmountBrl", s.shareAmountBrl)
                    put("settled", s.settled)
                }
            )
        }
        return arr
    }

    private fun deserializeSplitShares(arr: JSONArray?): List<ExpenseSplitShare> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                add(
                    ExpenseSplitShare(
                        memberId = obj.optString("memberId", ""),
                        memberName = obj.optString("memberName", "Família"),
                        memberColorHex = obj.optLong("memberColorHex", 0xFF0E7C5B),
                        memberEmoji = obj.optString("memberEmoji", "🌿"),
                        percentage = obj.optDouble("percentage", 100.0),
                        shareAmountBrl = obj.optDouble("shareAmountBrl", 0.0),
                        settled = obj.optBoolean("settled", false)
                    )
                )
            }
        }
    }

    private fun serializeSubtasks(subtasks: List<SubtaskItem>): JSONArray {
        val arr = JSONArray()
        subtasks.forEach { st ->
            arr.put(
                JSONObject().apply {
                    put("id", st.id.ifBlank { "st_" + UUID.randomUUID().toString().take(6) })
                    put("title", st.title)
                    put("done", st.done)
                }
            )
        }
        return arr
    }

    private fun deserializeSubtasks(arr: JSONArray?): List<SubtaskItem> {
        if (arr == null) return emptyList()
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isNotEmpty()) {
                    add(
                        SubtaskItem(
                            id = obj.optString("id", "st_$i"),
                            title = title,
                            done = obj.optBoolean("done", false)
                        )
                    )
                }
            }
        }
    }

    // Tasks (Zero Seed Data)
    private fun loadTasks(): List<TaskItem> {
        val raw = prefs.getString(KEY_TASKS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            var hadDemoTasks = false
            val loaded = buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    if (id.startsWith("task_demo_")) {
                        hadDemoTasks = true
                        continue
                    }
                    val prio = obj.optString("priority", "MEDIUM")
                    val memberCol = obj.optLong("assignedMemberColorHex", 0xFF0E7C5B)
                    add(
                        TaskItem(
                            id = id,
                            userId = obj.optString("userId", LOCAL_USER_ID),
                            householdId = obj.optString("householdId", "FAM_OMNI_LOCAL"),
                            title = obj.optString("title"),
                            notes = obj.optString("notes"),
                            location = obj.optString("location", ""),
                            category = obj.optString("category", "Geral"),
                            priority = prio,
                            isEssential = obj.optBoolean("isEssential", prio == "HIGH"),
                            dateEpochDay = obj.optLong("dateEpochDay", DateCalendarUtils.todayEpochDay()),
                            endDateEpochDay = obj.optLong("endDateEpochDay", 0L),
                            yearMonth = obj.optString("yearMonth", DateCalendarUtils.currentYearMonth()),
                            alarmHour = obj.optLong("alarmHour", 9L),
                            alarmMinute = obj.optLong("alarmMinute", 0L),
                            alarmEnabled = obj.optBoolean("alarmEnabled", true),
                            completed = obj.optBoolean("completed", false),
                            completedDates = deserializeStringList(obj.optJSONArray("completedDates")),
                            isInbox = obj.optBoolean("isInbox", false),
                            durationMinutes = obj.optInt("durationMinutes", 30).coerceIn(5, 720),
                            iconEmoji = obj.optString("iconEmoji", "📋").ifBlank { "📋" },
                            taskColorHex = obj.optLong("taskColorHex", memberCol),
                            recurrence = obj.optString("recurrence", TaskRecurrence.ONCE),
                            recurrenceWeekdays = deserializeIntList(obj.optJSONArray("recurrenceWeekdays")),
                            subtasks = deserializeSubtasks(obj.optJSONArray("subtasks")),
                            ringtoneCategory = obj.optString("ringtoneCategory", "APP_DEFAULT"),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            visibleToMemberIds = deserializeStringList(obj.optJSONArray("visibleToMemberIds")),
                            assignedMemberId = obj.optString("assignedMemberId", ""),
                            assignedMemberName = obj.optString("assignedMemberName", "Família"),
                            assignedMemberColorHex = memberCol,
                            assignedMemberEmoji = obj.optString("assignedMemberEmoji", "🌿"),
                            createdByName = obj.optString("createdByName", "Família"),
                            createdByColorHex = obj.optLong("createdByColorHex", 0xFF0E7C5B),
                            completedByUserId = obj.optString("completedByUserId", ""),
                            completedByName = obj.optString("completedByName", ""),
                            linkedTransactionId = obj.optString("linkedTransactionId", ""),
                            linkedSubscriptionId = obj.optString("linkedSubscriptionId", ""),
                            estimatedCostBrl = obj.optDouble("estimatedCostBrl", 0.0),
                            autoCreateExpenseOnComplete = obj.optBoolean("autoCreateExpenseOnComplete", false),
                            splitMode = obj.optString("splitMode", SplitMode.NONE),
                            splitShares = deserializeSplitShares(obj.optJSONArray("splitShares"))
                        )
                    )
                }
            }.sortedWith(
                compareBy<TaskItem> { it.completed }
                    .thenBy { it.dateEpochDay }
                    .thenBy { it.alarmHour }
                    .thenBy { it.alarmMinute }
            )
            if (hadDemoTasks) saveTasks(loaded)
            loaded
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveTasks(list: List<TaskItem>) {
        val arr = JSONArray()
        list.forEach { t ->
            arr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("userId", t.userId)
                    put("householdId", t.householdId)
                    put("title", t.title)
                    put("notes", t.notes)
                    put("location", t.location)
                    put("category", t.category)
                    put("priority", t.priority)
                    put("isEssential", t.isEssential)
                    put("dateEpochDay", t.dateEpochDay)
                    put("endDateEpochDay", t.endDateEpochDay)
                    put("yearMonth", t.yearMonth)
                    put("alarmHour", t.alarmHour)
                    put("alarmMinute", t.alarmMinute)
                    put("alarmEnabled", t.alarmEnabled)
                    put("completed", t.completed)
                    put("completedDates", serializeStringList(t.completedDates))
                    put("isInbox", t.isInbox)
                    put("durationMinutes", t.durationMinutes)
                    put("iconEmoji", t.iconEmoji)
                    put("taskColorHex", t.taskColorHex)
                    put("recurrence", t.recurrence)
                    put("recurrenceWeekdays", serializeIntList(t.recurrenceWeekdays))
                    put("subtasks", serializeSubtasks(t.subtasks))
                    put("ringtoneCategory", t.ringtoneCategory)
                    put("privacyScope", t.privacyScope)
                    put("visibleToMemberIds", serializeStringList(t.visibleToMemberIds))
                    put("assignedMemberId", t.assignedMemberId)
                    put("assignedMemberName", t.assignedMemberName)
                    put("assignedMemberColorHex", t.assignedMemberColorHex)
                    put("assignedMemberEmoji", t.assignedMemberEmoji)
                    put("createdByName", t.createdByName)
                    put("createdByColorHex", t.createdByColorHex)
                    put("completedByUserId", t.completedByUserId)
                    put("completedByName", t.completedByName)
                    put("linkedTransactionId", t.linkedTransactionId)
                    put("linkedSubscriptionId", t.linkedSubscriptionId)
                    put("estimatedCostBrl", t.estimatedCostBrl)
                    put("autoCreateExpenseOnComplete", t.autoCreateExpenseOnComplete)
                    put("splitMode", t.splitMode)
                    put("splitShares", serializeSplitShares(t.splitShares))
                }
            )
        }
        prefs.edit().putString(KEY_TASKS_JSON, arr.toString()).apply()
        com.example.widget.OmniHomeWidgetProvider.requestUpdate(appContext)
    }

    fun addTask(
        householdId: String,
        title: String,
        notes: String,
        location: String = "",
        category: String,
        priority: String,
        dateEpochDay: Long,
        endDateEpochDay: Long = 0L,
        alarmHour: Int,
        alarmMinute: Int,
        alarmEnabled: Boolean,
        privacyScope: String = PrivacyScope.FAMILY,
        visibleToMemberIds: List<String> = emptyList(),
        assignedMemberId: String = LOCAL_USER_ID,
        assignedMemberName: String = "Família",
        assignedMemberColorHex: Long = 0xFF0E7C5B,
        assignedMemberEmoji: String = "🌿",
        createdByName: String = "Família",
        createdByColorHex: Long = 0xFF0E7C5B,
        linkedTransactionId: String = "",
        linkedSubscriptionId: String = "",
        estimatedCostBrl: Double = 0.0,
        autoCreateExpenseOnComplete: Boolean = false,
        splitMode: String = SplitMode.NONE,
        splitShares: List<ExpenseSplitShare> = emptyList(),
        isEssential: Boolean = (priority == "HIGH"),
        isInbox: Boolean = false,
        durationMinutes: Int = 30,
        iconEmoji: String = "📋",
        taskColorHex: Long = assignedMemberColorHex,
        recurrence: String = TaskRecurrence.ONCE,
        recurrenceWeekdays: List<Int> = emptyList(),
        subtasks: List<SubtaskItem> = emptyList(),
        ringtoneCategory: String = "APP_DEFAULT"
    ): String {
        val id = "task_" + UUID.randomUUID().toString().take(8)
        val safeEndEpoch = if (endDateEpochDay >= dateEpochDay) endDateEpochDay else 0L
        val newItem = TaskItem(
            id = id,
            userId = LOCAL_USER_ID,
            householdId = householdId,
            title = title.trim(),
            notes = notes.trim(),
            location = location.trim(),
            category = category.trim().ifBlank { "Geral" },
            priority = priority,
            isEssential = isEssential,
            dateEpochDay = dateEpochDay,
            endDateEpochDay = safeEndEpoch,
            yearMonth = DateCalendarUtils.yearMonthFromEpochDay(dateEpochDay),
            alarmHour = alarmHour.toLong(),
            alarmMinute = alarmMinute.toLong(),
            alarmEnabled = if (isInbox) false else alarmEnabled,
            completed = false,
            completedDates = emptyList(),
            isInbox = isInbox,
            durationMinutes = durationMinutes.coerceIn(5, 720),
            iconEmoji = iconEmoji.ifBlank { "📋" },
            taskColorHex = taskColorHex,
            recurrence = recurrence.ifBlank { TaskRecurrence.ONCE },
            recurrenceWeekdays = recurrenceWeekdays,
            subtasks = subtasks,
            ringtoneCategory = ringtoneCategory.ifBlank { "APP_DEFAULT" },
            privacyScope = privacyScope,
            visibleToMemberIds = visibleToMemberIds,
            assignedMemberId = assignedMemberId,
            assignedMemberName = assignedMemberName,
            assignedMemberColorHex = assignedMemberColorHex,
            assignedMemberEmoji = assignedMemberEmoji,
            createdByName = createdByName,
            createdByColorHex = createdByColorHex,
            linkedTransactionId = linkedTransactionId,
            linkedSubscriptionId = linkedSubscriptionId,
            estimatedCostBrl = estimatedCostBrl,
            autoCreateExpenseOnComplete = autoCreateExpenseOnComplete,
            splitMode = splitMode,
            splitShares = splitShares
        )
        val updated = (_tasksFlow.value + newItem)
            .sortedWith(
                compareBy<TaskItem> { it.completed }
                    .thenBy { it.dateEpochDay }
                    .thenBy { it.alarmHour }
                    .thenBy { it.alarmMinute }
            )
        saveTasks(updated)
        _tasksFlow.value = updated
        return id
    }

    fun updateTask(
        taskId: String,
        title: String,
        notes: String,
        location: String = "",
        category: String,
        priority: String,
        dateEpochDay: Long,
        endDateEpochDay: Long = 0L,
        alarmHour: Int,
        alarmMinute: Int,
        alarmEnabled: Boolean,
        privacyScope: String,
        estimatedCostBrl: Double,
        autoCreateExpenseOnComplete: Boolean,
        isEssential: Boolean,
        isInbox: Boolean,
        durationMinutes: Int,
        iconEmoji: String,
        taskColorHex: Long,
        recurrence: String,
        recurrenceWeekdays: List<Int> = emptyList(),
        subtasks: List<SubtaskItem>,
        ringtoneCategory: String
    ) {
        val safeEndEpoch = if (endDateEpochDay >= dateEpochDay) endDateEpochDay else 0L
        val updated = _tasksFlow.value.map { task ->
            if (task.id == taskId) {
                task.copy(
                    title = title.trim().ifBlank { task.title },
                    notes = notes.trim(),
                    location = location.trim(),
                    category = category.trim().ifBlank { "Geral" },
                    priority = priority,
                    isEssential = isEssential,
                    dateEpochDay = dateEpochDay,
                    endDateEpochDay = safeEndEpoch,
                    yearMonth = DateCalendarUtils.yearMonthFromEpochDay(dateEpochDay),
                    alarmHour = alarmHour.coerceIn(0, 23).toLong(),
                    alarmMinute = alarmMinute.coerceIn(0, 59).toLong(),
                    alarmEnabled = if (isInbox) false else alarmEnabled,
                    isInbox = isInbox,
                    durationMinutes = durationMinutes.coerceIn(5, 720),
                    iconEmoji = iconEmoji.ifBlank { "📋" },
                    taskColorHex = taskColorHex,
                    recurrence = recurrence.ifBlank { TaskRecurrence.ONCE },
                    recurrenceWeekdays = recurrenceWeekdays,
                    subtasks = subtasks,
                    ringtoneCategory = ringtoneCategory.ifBlank { "APP_DEFAULT" },
                    privacyScope = privacyScope,
                    estimatedCostBrl = estimatedCostBrl.coerceAtLeast(0.0),
                    autoCreateExpenseOnComplete = autoCreateExpenseOnComplete
                )
            } else {
                task
            }
        }.sortedWith(
            compareBy<TaskItem> { it.completed }
                .thenBy { it.dateEpochDay }
                .thenBy { it.alarmHour }
                .thenBy { it.alarmMinute }
        )
        saveTasks(updated)
        _tasksFlow.value = updated
    }

    fun toggleTaskEssential(taskId: String) {
        val updated = _tasksFlow.value.map {
            if (it.id == taskId) it.copy(isEssential = !it.isEssential) else it
        }
        saveTasks(updated)
        _tasksFlow.value = updated
    }

    fun toggleSubtaskDone(taskId: String, subtaskId: String): List<SubtaskItem>? {
        var updatedSubtasks: List<SubtaskItem>? = null
        val updated = _tasksFlow.value.map { task ->
            if (task.id == taskId) {
                val newSubtasks = task.subtasks.map { st ->
                    if (st.id == subtaskId) st.copy(done = !st.done) else st
                }
                updatedSubtasks = newSubtasks
                task.copy(subtasks = newSubtasks)
            } else {
                task
            }
        }
        saveTasks(updated)
        _tasksFlow.value = updated
        return updatedSubtasks
    }

    fun scheduleInboxTask(
        taskId: String,
        dateEpochDay: Long,
        alarmHour: Int,
        alarmMinute: Int,
        durationMinutes: Int,
        alarmEnabled: Boolean = true
    ) {
        val ym = DateCalendarUtils.yearMonthFromEpochDay(dateEpochDay)
        val updated = _tasksFlow.value.map { task ->
            if (task.id == taskId) {
                task.copy(
                    isInbox = false,
                    dateEpochDay = dateEpochDay,
                    yearMonth = ym,
                    alarmHour = alarmHour.coerceIn(0, 23).toLong(),
                    alarmMinute = alarmMinute.coerceIn(0, 59).toLong(),
                    durationMinutes = durationMinutes.coerceIn(5, 720),
                    alarmEnabled = alarmEnabled
                )
            } else {
                task
            }
        }.sortedWith(
            compareBy<TaskItem> { it.completed }
                .thenBy { it.dateEpochDay }
                .thenBy { it.alarmHour }
                .thenBy { it.alarmMinute }
        )
        saveTasks(updated)
        _tasksFlow.value = updated
    }

    fun toggleTaskCompleted(
        taskId: String,
        completed: Boolean,
        completedByUserId: String = LOCAL_USER_ID,
        completedByName: String = "Família",
        linkedTransactionId: String? = null,
        targetDateIso: String = ""
    ) {
        val updated = _tasksFlow.value.map { task ->
            if (task.id == taskId) {
                val updatedDates = task.completedDates.toMutableSet()
                if (targetDateIso.isNotBlank()) {
                    if (completed) {
                        updatedDates.add(targetDateIso)
                    } else {
                        updatedDates.remove(targetDateIso)
                    }
                }
                val newGlobalCompleted = if (task.isRecurringOrMultiDay) {
                    false
                } else {
                    completed
                }
                task.copy(
                    completed = newGlobalCompleted,
                    completedDates = updatedDates.toList(),
                    completedByUserId = if (completed) completedByUserId else "",
                    completedByName = if (completed) completedByName else "",
                    linkedTransactionId = linkedTransactionId ?: task.linkedTransactionId
                )
            } else task
        }.sortedWith(
            compareBy<TaskItem> { it.completed }
                .thenBy { it.dateEpochDay }
                .thenBy { it.alarmHour }
                .thenBy { it.alarmMinute }
        )
        saveTasks(updated)
        _tasksFlow.value = updated
    }

    fun linkTaskToTransaction(taskId: String, transactionId: String) {
        val updated = _tasksFlow.value.map {
            if (it.id == taskId) it.copy(linkedTransactionId = transactionId) else it
        }
        saveTasks(updated)
        _tasksFlow.value = updated
    }

    fun deleteTask(taskId: String) {
        val updated = _tasksFlow.value.filterNot { it.id == taskId }
        saveTasks(updated)
        _tasksFlow.value = updated
    }

    // Transactions (Zero Seed Data)
    private fun loadTransactions(): List<FinanceTransaction> {
        val raw = prefs.getString(KEY_TX_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    if (id.startsWith("tx_demo_")) continue
                    val isCredit = obj.optBoolean("isCreditCard", false)
                    add(
                        FinanceTransaction(
                            id = obj.optString("id"),
                            userId = obj.optString("userId", LOCAL_USER_ID),
                            householdId = obj.optString("householdId", "FAM_OMNI_LOCAL"),
                            title = obj.optString("title"),
                            amountOriginal = obj.optDouble("amountOriginal", 0.0),
                            currency = obj.optString("currency", "BRL"),
                            exchangeRateToBrl = obj.optDouble("exchangeRateToBrl", 1.0),
                            amountBrl = obj.optDouble("amountBrl", 0.0),
                            type = obj.optString("type", "EXPENSE"),
                            budgetBucket = obj.optString("budgetBucket", "NEEDS"),
                            category = obj.optString("category", "Geral"),
                            dateEpochDay = obj.optLong("dateEpochDay", DateCalendarUtils.todayEpochDay()),
                            yearMonth = obj.optString("yearMonth", DateCalendarUtils.currentYearMonth()),
                            recurringSourceId = obj.optString("recurringSourceId", ""),
                            createdByName = obj.optString("createdByName", "Família"),
                            createdByColorHex = obj.optLong("createdByColorHex", 0xFF0E7C5B),
                            createdByEmoji = obj.optString("createdByEmoji", "🌿"),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            visibleToMemberIds = deserializeStringList(obj.optJSONArray("visibleToMemberIds")),
                            responsibleMemberId = obj.optString("responsibleMemberId", ""),
                            responsibleMemberName = obj.optString("responsibleMemberName", "Família"),
                            responsibleMemberColorHex = obj.optLong("responsibleMemberColorHex", 0xFF0E7C5B),
                            responsibleMemberEmoji = obj.optString("responsibleMemberEmoji", "🌿"),
                            splitMode = obj.optString("splitMode", SplitMode.NONE),
                            splitWithMemberIds = deserializeStringList(obj.optJSONArray("splitWithMemberIds")),
                            splitSharesMap = deserializeDoubleMap(obj.optJSONObject("splitSharesMap")),
                            splitShares = deserializeSplitShares(obj.optJSONArray("splitShares")),
                            linkedTaskId = obj.optString("linkedTaskId", ""),
                            generateCalendarTask = obj.optBoolean("generateCalendarTask", false),
                            accountId = obj.optString("accountId", ""),
                            accountName = obj.optString("accountName", "Nubank"),
                            destinationAccountId = obj.optString("destinationAccountId", ""),
                            destinationAccountName = obj.optString("destinationAccountName", ""),
                            isRecurring = obj.optBoolean("isRecurring", false),
                            paymentMethod = obj.optString("paymentMethod", ""),
                            digitableLine = obj.optString("digitableLine", ""),
                            pixCode = obj.optString("pixCode", ""),
                            isCreditCard = isCredit,
                            installmentCount = obj.optInt("installmentCount", 1).coerceIn(1, 48),
                            installmentIndex = obj.optInt("installmentIndex", 1).coerceIn(1, 48),
                            parentTransactionId = obj.optString("parentTransactionId", ""),
                            isPaid = obj.optBoolean("isPaid", !isCredit)
                        )
                    )
                }
            }.sortedByDescending { it.dateEpochDay }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveTransactions(list: List<FinanceTransaction>) {
        val arr = JSONArray()
        list.forEach { tx ->
            arr.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("userId", tx.userId)
                    put("householdId", tx.householdId)
                    put("title", tx.title)
                    put("amountOriginal", tx.amountOriginal)
                    put("currency", tx.currency)
                    put("exchangeRateToBrl", tx.exchangeRateToBrl)
                    put("amountBrl", tx.amountBrl)
                    put("type", tx.type)
                    put("budgetBucket", tx.budgetBucket)
                    put("category", tx.category)
                    put("dateEpochDay", tx.dateEpochDay)
                    put("yearMonth", tx.yearMonth)
                    put("recurringSourceId", tx.recurringSourceId)
                    put("createdByName", tx.createdByName)
                    put("createdByColorHex", tx.createdByColorHex)
                    put("createdByEmoji", tx.createdByEmoji)
                    put("privacyScope", tx.privacyScope)
                    put("visibleToMemberIds", serializeStringList(tx.visibleToMemberIds))
                    put("responsibleMemberId", tx.responsibleMemberId)
                    put("responsibleMemberName", tx.responsibleMemberName)
                    put("responsibleMemberColorHex", tx.responsibleMemberColorHex)
                    put("responsibleMemberEmoji", tx.responsibleMemberEmoji)
                    put("splitMode", tx.splitMode)
                    put("splitWithMemberIds", serializeStringList(tx.splitWithMemberIds))
                    put("splitSharesMap", serializeDoubleMap(tx.splitSharesMap))
                    put("splitShares", serializeSplitShares(tx.splitShares))
                    put("linkedTaskId", tx.linkedTaskId)
                    put("generateCalendarTask", tx.generateCalendarTask)
                    put("accountId", tx.accountId)
                    put("accountName", tx.accountName)
                    put("destinationAccountId", tx.destinationAccountId)
                    put("destinationAccountName", tx.destinationAccountName)
                    put("isRecurring", tx.isRecurring)
                    put("paymentMethod", tx.paymentMethod)
                    put("digitableLine", tx.digitableLine)
                    put("pixCode", tx.pixCode)
                    put("isCreditCard", tx.isCreditCard)
                    put("installmentCount", tx.installmentCount)
                    put("installmentIndex", tx.installmentIndex)
                    put("parentTransactionId", tx.parentTransactionId)
                    put("isPaid", tx.isPaid)
                }
            )
        }
        prefs.edit().putString(KEY_TX_JSON, arr.toString()).apply()
        com.example.widget.OmniHomeWidgetProvider.requestUpdate(appContext)
    }

    fun addTransaction(
        householdId: String,
        title: String,
        amountOriginal: Double,
        currency: String,
        exchangeRateToBrl: Double,
        type: String,
        budgetBucket: String,
        category: String,
        dateEpochDay: Long,
        recurringSourceId: String = "",
        createdByName: String = "Família",
        createdByColorHex: Long = 0xFF0E7C5B,
        createdByEmoji: String = "🌿",
        privacyScope: String = PrivacyScope.FAMILY,
        visibleToMemberIds: List<String> = emptyList(),
        responsibleMemberId: String = LOCAL_USER_ID,
        responsibleMemberName: String = createdByName,
        responsibleMemberColorHex: Long = createdByColorHex,
        responsibleMemberEmoji: String = createdByEmoji,
        splitMode: String = SplitMode.NONE,
        splitWithMemberIds: List<String> = emptyList(),
        splitSharesMap: Map<String, Double> = emptyMap(),
        splitShares: List<ExpenseSplitShare> = emptyList(),
        linkedTaskId: String = "",
        generateCalendarTask: Boolean = false,
        accountId: String = "",
        accountName: String = "",
        destinationAccountId: String = "",
        destinationAccountName: String = "",
        isRecurring: Boolean = false,
        isCreditCard: Boolean = false,
        installmentCount: Int = 1,
        isPaid: Boolean = !isCreditCard,
        paymentMethod: String = "",
        digitableLine: String = "",
        pixCode: String = ""
    ): String {
        val safeRate = if (currency == "BRL") 1.0 else exchangeRateToBrl.coerceIn(0.01, 10000.0)
        val validBucket = when (type) {
            "INCOME" -> "INCOME"
            "TRANSFER" -> "TRANSFER"
            else -> budgetBucket.ifBlank { "NEEDS" }
        }
        val safeInstallments = if (type == "EXPENSE" && isCreditCard) installmentCount.coerceIn(1, 48) else 1
        val parentGroupId = if (safeInstallments > 1) "grp_" + UUID.randomUUID().toString().take(8) else ""

        val allAccounts = loadBankAccounts()
        val matchedAccount = allAccounts.firstOrNull { it.id == accountId && accountId.isNotBlank() }
        val effectiveScope = FinanceScopeResolver.resolveTransactionScope(
            requestedScope = privacyScope,
            accountId = accountId,
            destinationAccountId = destinationAccountId,
            accounts = allAccounts
        )
        val effectiveOwner = FinanceScopeResolver.resolveOwnerForAccount(
            accountId = accountId,
            destinationAccountId = destinationAccountId,
            accounts = allAccounts,
            fallbackUserId = responsibleMemberId.ifBlank { LOCAL_USER_ID }
        )
        val effectiveSplitMode = if (effectiveScope == PrivacyScope.PERSONAL) SplitMode.NONE else splitMode
        val effectiveSplitWith = if (effectiveScope == PrivacyScope.PERSONAL) emptyList() else splitWithMemberIds
        val effectiveSplitSharesMap = if (effectiveScope == PrivacyScope.PERSONAL) emptyMap() else splitSharesMap
        val effectiveSplitShares = if (effectiveScope == PrivacyScope.PERSONAL) emptyList() else splitShares

        val rawBaseYm = DateCalendarUtils.yearMonthFromEpochDay(dateEpochDay)
        val (_, _, baseDay) = DateCalendarUtils.fromEpochDay(dateEpochDay)
        val closingDay = (matchedAccount?.closingDay?.takeIf { it > 0 } ?: 25).coerceIn(1, 31)
        // Se for compra no crédito lançada após o dia de fechamento do cartão, entra automaticamente na fatura do mês seguinte
        val baseYm = if (type == "EXPENSE" && isCreditCard && baseDay > closingDay) {
            DateCalendarUtils.shiftYearMonth(rawBaseYm, 1)
        } else {
            rawBaseYm
        }

        val perInstallmentOriginal = (Math.round((amountOriginal / safeInstallments) * 100.0) / 100.0).coerceAtLeast(0.01)
        val perInstallmentBrl = (Math.round(perInstallmentOriginal * safeRate * 100.0) / 100.0).coerceAtLeast(0.01)
        val resolvedMethod = when {
            type == "TRANSFER" -> "TRANSFER"
            type == "EXPENSE" && isCreditCard -> "CREDIT"
            paymentMethod.isNotBlank() -> paymentMethod.uppercase(Locale.ROOT)
            matchedAccount?.isCashOrWallet() == true -> "CASH"
            else -> "PIX"
        }

        val generatedList = mutableListOf<FinanceTransaction>()
        var firstId = ""

        for (idx in 0 until safeInstallments) {
            val id = "tx_" + UUID.randomUUID().toString().take(8)
            if (idx == 0) firstId = id
            val targetYm = if (idx == 0) baseYm else DateCalendarUtils.shiftYearMonth(baseYm, idx)
            val targetEpochDay = if (idx == 0) {
                dateEpochDay
            } else {
                val parts = targetYm.split("-")
                val y = parts.getOrNull(0)?.toIntOrNull() ?: 2026
                val m = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
                val maxDay = DateCalendarUtils.daysInMonth(y, m)
                DateCalendarUtils.toEpochDay(y, m, baseDay.coerceIn(1, maxDay))
            }
            val displayTitle = if (safeInstallments > 1) {
                "${title.trim()} (${idx + 1}/$safeInstallments)"
            } else {
                title.trim()
            }
            generatedList.add(
                FinanceTransaction(
                    id = id,
                    userId = if (effectiveScope == PrivacyScope.PERSONAL) effectiveOwner else LOCAL_USER_ID,
                    householdId = householdId,
                    title = displayTitle,
                    amountOriginal = perInstallmentOriginal,
                    currency = currency,
                    exchangeRateToBrl = safeRate,
                    amountBrl = perInstallmentBrl,
                    type = type,
                    budgetBucket = validBucket,
                    category = category,
                    dateEpochDay = targetEpochDay,
                    yearMonth = targetYm,
                    recurringSourceId = recurringSourceId,
                    createdByName = createdByName,
                    createdByColorHex = createdByColorHex,
                    createdByEmoji = createdByEmoji,
                    privacyScope = effectiveScope,
                    visibleToMemberIds = if (effectiveScope == PrivacyScope.PERSONAL) emptyList() else visibleToMemberIds,
                    responsibleMemberId = effectiveOwner,
                    responsibleMemberName = responsibleMemberName,
                    responsibleMemberColorHex = responsibleMemberColorHex,
                    responsibleMemberEmoji = responsibleMemberEmoji,
                    splitMode = effectiveSplitMode,
                    splitWithMemberIds = effectiveSplitWith,
                    splitSharesMap = effectiveSplitSharesMap,
                    splitShares = effectiveSplitShares,
                    linkedTaskId = if (idx == 0) linkedTaskId else "",
                    generateCalendarTask = if (idx == 0) generateCalendarTask else false,
                    accountId = accountId,
                    accountName = accountName,
                    destinationAccountId = destinationAccountId,
                    destinationAccountName = destinationAccountName,
                    isRecurring = isRecurring,
                    paymentMethod = resolvedMethod,
                    digitableLine = if (idx == 0) digitableLine else "",
                    pixCode = if (idx == 0) pixCode else "",
                    isCreditCard = (type == "EXPENSE" && isCreditCard),
                    installmentCount = safeInstallments,
                    installmentIndex = idx + 1,
                    parentTransactionId = parentGroupId,
                    isPaid = if (type == "EXPENSE") isPaid else true
                )
            )
        }

        val updated = (_transactionsFlow.value + generatedList).sortedByDescending { it.dateEpochDay }
        saveTransactions(updated)
        _transactionsFlow.value = updated
        return firstId
    }

    fun updateTransaction(
        txId: String,
        title: String,
        amountOriginal: Double,
        currency: String,
        exchangeRateToBrl: Double,
        type: String,
        budgetBucket: String,
        category: String,
        dateEpochDay: Long,
        privacyScope: String,
        accountId: String,
        accountName: String,
        destinationAccountId: String = "",
        destinationAccountName: String = "",
        isRecurring: Boolean = false,
        isCreditCard: Boolean = false,
        isPaid: Boolean = !isCreditCard,
        paymentMethod: String = "",
        digitableLine: String = "",
        pixCode: String = ""
    ) {
        val safeRate = if (currency == "BRL") 1.0 else exchangeRateToBrl.coerceIn(0.01, 10000.0)
        val amountBrl = (Math.round(amountOriginal * safeRate * 100.0) / 100.0).coerceAtLeast(0.01)
        val validBucket = when (type) {
            "INCOME" -> "INCOME"
            "TRANSFER" -> "TRANSFER"
            else -> budgetBucket.ifBlank { "NEEDS" }
        }
        val ym = DateCalendarUtils.yearMonthFromEpochDay(dateEpochDay)
        val allAccounts = loadBankAccounts()
        val effectiveScope = FinanceScopeResolver.resolveTransactionScope(
            requestedScope = privacyScope,
            accountId = accountId,
            destinationAccountId = destinationAccountId,
            accounts = allAccounts
        )
        val updated = _transactionsFlow.value.map { tx ->
            if (tx.id == txId) {
                val resolvedMethod = when {
                    type == "TRANSFER" -> "TRANSFER"
                    type == "EXPENSE" && isCreditCard -> "CREDIT"
                    paymentMethod.isNotBlank() -> paymentMethod.uppercase(Locale.ROOT)
                    else -> tx.resolvedPaymentMethod
                }
                val effectiveOwner = FinanceScopeResolver.resolveOwnerForAccount(
                    accountId = accountId,
                    destinationAccountId = destinationAccountId,
                    accounts = allAccounts,
                    fallbackUserId = tx.responsibleMemberId.ifBlank { tx.userId }
                )
                tx.copy(
                    title = title.trim().ifBlank { tx.title },
                    amountOriginal = amountOriginal,
                    currency = currency,
                    exchangeRateToBrl = safeRate,
                    amountBrl = amountBrl,
                    type = type,
                    budgetBucket = validBucket,
                    category = category.ifBlank { "Geral" },
                    dateEpochDay = dateEpochDay,
                    yearMonth = ym,
                    privacyScope = effectiveScope,
                    responsibleMemberId = effectiveOwner,
                    splitMode = if (effectiveScope == PrivacyScope.PERSONAL) SplitMode.NONE else tx.splitMode,
                    splitWithMemberIds = if (effectiveScope == PrivacyScope.PERSONAL) emptyList() else tx.splitWithMemberIds,
                    splitSharesMap = if (effectiveScope == PrivacyScope.PERSONAL) emptyMap() else tx.splitSharesMap,
                    splitShares = if (effectiveScope == PrivacyScope.PERSONAL) emptyList() else tx.splitShares,
                    accountId = accountId,
                    accountName = accountName,
                    destinationAccountId = destinationAccountId,
                    destinationAccountName = destinationAccountName,
                    isRecurring = isRecurring,
                    paymentMethod = resolvedMethod,
                    digitableLine = digitableLine,
                    pixCode = pixCode,
                    isCreditCard = (type == "EXPENSE" && isCreditCard),
                    isPaid = if (type == "EXPENSE") isPaid else true
                )
            } else {
                tx
            }
        }.sortedByDescending { it.dateEpochDay }
        saveTransactions(updated)
        _transactionsFlow.value = updated
    }

    fun setCreditTransactionPaid(
        txId: String,
        isPaid: Boolean,
        accountId: String,
        accountName: String
    ) {
        val updated = _transactionsFlow.value.map { tx ->
            if (tx.id == txId) {
                tx.copy(
                    isPaid = isPaid,
                    destinationAccountId = if (isPaid) accountId.ifBlank { tx.accountId } else "",
                    destinationAccountName = if (isPaid) accountName.ifBlank { tx.accountName } else ""
                )
            } else {
                tx
            }
        }
        saveTransactions(updated)
        _transactionsFlow.value = updated
    }

    fun payAllCreditForMonth(
        yearMonth: String,
        accountId: String,
        accountName: String,
        payingAccountId: String = accountId,
        payingAccountName: String = accountName
    ): Int {
        var count = 0
        val updated = _transactionsFlow.value.map { tx ->
            val matchesAccount = accountId.isBlank() || tx.accountId == accountId
            if (tx.yearMonth == yearMonth && tx.type == "EXPENSE" && tx.isCreditCard && !tx.isPaid && matchesAccount) {
                count++
                tx.copy(
                    isPaid = true,
                    destinationAccountId = payingAccountId.ifBlank { tx.accountId },
                    destinationAccountName = payingAccountName.ifBlank { tx.accountName }
                )
            } else {
                tx
            }
        }
        saveTransactions(updated)
        _transactionsFlow.value = updated
        return count
    }

    /**
     * Paga total ou parcialmente a fatura do cartão [cardAccountId] usando o saldo da conta [payingAccountId],
     * liberando imediatamente o limite do cartão e debitando da conta pagadora sem duplicar despesas no 60/20/20.
     */
    fun payCreditCardInvoice(
        yearMonth: String,
        cardAccountId: String,
        cardAccountName: String,
        payingAccountId: String,
        payingAccountName: String,
        amountBrl: Double
    ): Int {
        val cleanPayAmount = (Math.round(amountBrl * 100.0) / 100.0).coerceAtLeast(0.0)
        if (cleanPayAmount <= 0.009) return 0

        val currentList = _transactionsFlow.value
        val openOnCard = currentList
            .filter { tx ->
                tx.type == "EXPENSE" &&
                    tx.isCreditCard &&
                    !tx.isPaid &&
                    (cardAccountId.isBlank() || tx.accountId == cardAccountId)
            }
            .sortedWith(
                compareBy<FinanceTransaction> { if (it.yearMonth == yearMonth) 0 else 1 }
                    .thenBy { it.yearMonth }
                    .thenBy { it.dateEpochDay }
            )

        if (openOnCard.isEmpty()) return 0

        var remaining = cleanPayAmount
        var settledCount = 0
        val modifiedById = mutableMapOf<String, FinanceTransaction>()
        val extraCreated = mutableListOf<FinanceTransaction>()
        val today = DateCalendarUtils.todayEpochDay()

        val allAccounts = loadBankAccounts()
        for (tx in openOnCard) {
            if (remaining <= 0.009) break
            val txVal = tx.amountBrl.coerceAtLeast(0.0)
            val resolvedPayScope = FinanceScopeResolver.resolveTransactionScope(
                requestedScope = tx.privacyScope,
                accountId = tx.accountId,
                destinationAccountId = payingAccountId,
                accounts = allAccounts
            )
            if (txVal <= remaining + 0.009) {
                modifiedById[tx.id] = tx.copy(
                    isPaid = true,
                    privacyScope = resolvedPayScope,
                    destinationAccountId = payingAccountId.ifBlank { tx.accountId },
                    destinationAccountName = payingAccountName.ifBlank { tx.accountName }
                )
                remaining = (Math.round((remaining - txVal) * 100.0) / 100.0).coerceAtLeast(0.0)
                settledCount++
            } else {
                // Pagamento parcial deste lançamento da fatura
                val leftoverBrl = (Math.round((txVal - remaining) * 100.0) / 100.0).coerceAtLeast(0.01)
                val safeRate = if (tx.currency == "BRL") 1.0 else tx.exchangeRateToBrl.coerceAtLeast(0.01)
                val leftoverOrig = (Math.round((leftoverBrl / safeRate) * 100.0) / 100.0).coerceAtLeast(0.01)
                modifiedById[tx.id] = tx.copy(
                    amountBrl = leftoverBrl,
                    amountOriginal = leftoverOrig,
                    isPaid = false
                )
                val paidPartBrl = (Math.round(remaining * 100.0) / 100.0).coerceAtLeast(0.01)
                extraCreated.add(
                    tx.copy(
                        id = "tx_" + UUID.randomUUID().toString().take(8),
                        title = "Pgto Parcial Fatura: ${tx.title}",
                        amountOriginal = paidPartBrl,
                        currency = "BRL",
                        exchangeRateToBrl = 1.0,
                        amountBrl = paidPartBrl,
                        budgetBucket = "TRANSFER",
                        category = "Pagamento de Fatura",
                        dateEpochDay = today,
                        privacyScope = resolvedPayScope,
                        isCreditCard = true,
                        isPaid = true,
                        destinationAccountId = payingAccountId.ifBlank { tx.accountId },
                        destinationAccountName = payingAccountName.ifBlank { tx.accountName }
                    )
                )
                remaining = 0.0
                settledCount++
            }
        }

        val updated = (currentList.map { modifiedById[it.id] ?: it } + extraCreated)
            .sortedByDescending { it.dateEpochDay }
        saveTransactions(updated)
        _transactionsFlow.value = updated
        return settledCount
    }

    /**
     * Ajusta diretamente o valor total em aberto da fatura do cartão [cardAccount] no mês [yearMonth].
     */
    fun adjustCreditInvoiceAmount(
        yearMonth: String,
        cardAccount: BankAccount,
        desiredInvoiceBrl: Double
    ) {
        val target = (Math.round(desiredInvoiceBrl * 100.0) / 100.0).coerceAtLeast(0.0)
        val currentOpen = _transactionsFlow.value
            .filter { it.yearMonth == yearMonth && it.type == "EXPENSE" && it.isCreditCard && !it.isPaid && it.accountId == cardAccount.id }
            .sumOf { it.amountBrl }
        val diff = Math.round((target - currentOpen) * 100.0) / 100.0
        if (kotlin.math.abs(diff) < 0.01) return
        if (diff > 0.0) {
            addTransaction(
                householdId = _householdFlow.value.householdId,
                title = "Ajuste de Fatura (${cardAccount.name})",
                amountOriginal = diff,
                currency = "BRL",
                exchangeRateToBrl = 1.0,
                type = "EXPENSE",
                budgetBucket = "NEEDS",
                category = "Cartão de Crédito",
                dateEpochDay = DateCalendarUtils.todayEpochDay(),
                privacyScope = cardAccount.privacyScope,
                accountId = cardAccount.id,
                accountName = cardAccount.name,
                isCreditCard = true,
                installmentCount = 1,
                isPaid = false
            )
        } else {
            val reduceAmount = -diff
            var toReduce = reduceAmount
            val currentList = _transactionsFlow.value
            val openItems = currentList
                .filter { it.yearMonth == yearMonth && it.type == "EXPENSE" && it.isCreditCard && !it.isPaid && it.accountId == cardAccount.id }
                .sortedByDescending { it.dateEpochDay }
            val updatedMap = mutableMapOf<String, FinanceTransaction?>()
            for (tx in openItems) {
                if (toReduce <= 0.009) break
                if (tx.amountBrl <= toReduce + 0.009) {
                    updatedMap[tx.id] = null
                    toReduce = (Math.round((toReduce - tx.amountBrl) * 100.0) / 100.0).coerceAtLeast(0.0)
                } else {
                    val newAmt = (Math.round((tx.amountBrl - toReduce) * 100.0) / 100.0).coerceAtLeast(0.01)
                    updatedMap[tx.id] = tx.copy(amountBrl = newAmt, amountOriginal = newAmt)
                    toReduce = 0.0
                }
            }
            val updated = currentList.mapNotNull { tx ->
                if (updatedMap.containsKey(tx.id)) updatedMap[tx.id] else tx
            }
            saveTransactions(updated)
            _transactionsFlow.value = updated
        }
    }

    fun linkTransactionToTask(txId: String, taskId: String) {
        val updated = _transactionsFlow.value.map {
            if (it.id == txId) it.copy(linkedTaskId = taskId) else it
        }
        saveTransactions(updated)
        _transactionsFlow.value = updated
    }

    fun deleteTransaction(txId: String) {
        val updated = _transactionsFlow.value.filterNot { it.id == txId }
        saveTransactions(updated)
        _transactionsFlow.value = updated
    }

    // Subscriptions (Zero Seed Data)
    private fun loadSubscriptions(): List<SubscriptionBill> {
        val raw = prefs.getString(KEY_SUBS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    if (id.startsWith("sub_demo_")) continue
                    add(
                        SubscriptionBill(
                            id = id,
                            userId = obj.optString("userId", LOCAL_USER_ID),
                            householdId = obj.optString("householdId", "FAM_OMNI_LOCAL"),
                            title = obj.optString("title"),
                            amountOriginal = obj.optDouble("amountOriginal", 0.0),
                            currency = obj.optString("currency", "BRL"),
                            exchangeRateToBrl = obj.optDouble("exchangeRateToBrl", 1.0),
                            amountBrl = obj.optDouble("amountBrl", 0.0),
                            category = obj.optString("category", "Assinatura"),
                            budgetBucket = obj.optString("budgetBucket", "NEEDS"),
                            dueDayOfMonth = obj.optLong("dueDayOfMonth", 10L),
                            reminderDaysBefore = obj.optLong("reminderDaysBefore", 2L),
                            autoPostEnabled = obj.optBoolean("autoPostEnabled", true),
                            lastPostedYearMonth = obj.optString("lastPostedYearMonth", ""),
                            active = obj.optBoolean("active", true),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            visibleToMemberIds = deserializeStringList(obj.optJSONArray("visibleToMemberIds")),
                            responsibleMemberId = obj.optString("responsibleMemberId", ""),
                            responsibleMemberName = obj.optString("responsibleMemberName", "Família"),
                            responsibleMemberColorHex = obj.optLong("responsibleMemberColorHex", 0xFF0E7C5B),
                            responsibleMemberEmoji = obj.optString("responsibleMemberEmoji", "🌿"),
                            splitMode = obj.optString("splitMode", SplitMode.NONE),
                            splitWithMemberIds = deserializeStringList(obj.optJSONArray("splitWithMemberIds")),
                            splitSharesMap = deserializeDoubleMap(obj.optJSONObject("splitSharesMap")),
                            splitShares = deserializeSplitShares(obj.optJSONArray("splitShares")),
                            linkedTaskId = obj.optString("linkedTaskId", ""),
                            syncDueDayToCalendar = obj.optBoolean("syncDueDayToCalendar", true),
                            ringtoneCategory = obj.optString("ringtoneCategory", "CONTAS"),
                            digitableLine = obj.optString("digitableLine", ""),
                            pixCode = obj.optString("pixCode", "")
                        )
                    )
                }
            }.sortedBy { it.dueDayOfMonth }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveSubscriptions(list: List<SubscriptionBill>) {
        val arr = JSONArray()
        list.forEach { s ->
            arr.put(
                JSONObject().apply {
                    put("id", s.id)
                    put("userId", s.userId)
                    put("householdId", s.householdId)
                    put("title", s.title)
                    put("amountOriginal", s.amountOriginal)
                    put("currency", s.currency)
                    put("exchangeRateToBrl", s.exchangeRateToBrl)
                    put("amountBrl", s.amountBrl)
                    put("category", s.category)
                    put("budgetBucket", s.budgetBucket)
                    put("dueDayOfMonth", s.dueDayOfMonth)
                    put("reminderDaysBefore", s.reminderDaysBefore)
                    put("autoPostEnabled", s.autoPostEnabled)
                    put("lastPostedYearMonth", s.lastPostedYearMonth)
                    put("active", s.active)
                    put("privacyScope", s.privacyScope)
                    put("visibleToMemberIds", serializeStringList(s.visibleToMemberIds))
                    put("responsibleMemberId", s.responsibleMemberId)
                    put("responsibleMemberName", s.responsibleMemberName)
                    put("responsibleMemberColorHex", s.responsibleMemberColorHex)
                    put("responsibleMemberEmoji", s.responsibleMemberEmoji)
                    put("splitMode", s.splitMode)
                    put("splitWithMemberIds", serializeStringList(s.splitWithMemberIds))
                    put("splitSharesMap", serializeDoubleMap(s.splitSharesMap))
                    put("splitShares", serializeSplitShares(s.splitShares))
                    put("linkedTaskId", s.linkedTaskId)
                    put("syncDueDayToCalendar", s.syncDueDayToCalendar)
                    put("ringtoneCategory", s.ringtoneCategory)
                    put("digitableLine", s.digitableLine)
                    put("pixCode", s.pixCode)
                }
            )
        }
        prefs.edit().putString(KEY_SUBS_JSON, arr.toString()).apply()
    }

    fun addSubscriptionBill(
        householdId: String,
        title: String,
        amountOriginal: Double,
        currency: String,
        exchangeRateToBrl: Double,
        category: String,
        budgetBucket: String,
        dueDayOfMonth: Int,
        reminderDaysBefore: Int,
        autoPostEnabled: Boolean,
        privacyScope: String = PrivacyScope.FAMILY,
        visibleToMemberIds: List<String> = emptyList(),
        responsibleMemberId: String = LOCAL_USER_ID,
        responsibleMemberName: String = "Família",
        responsibleMemberColorHex: Long = 0xFF0E7C5B,
        responsibleMemberEmoji: String = "🌿",
        splitMode: String = SplitMode.NONE,
        splitWithMemberIds: List<String> = emptyList(),
        splitSharesMap: Map<String, Double> = emptyMap(),
        splitShares: List<ExpenseSplitShare> = emptyList(),
        linkedTaskId: String = "",
        syncDueDayToCalendar: Boolean = true,
        targetYearMonth: String = DateCalendarUtils.currentYearMonth(),
        ringtoneCategory: String = "CONTAS",
        digitableLine: String = "",
        pixCode: String = ""
    ): String {
        val id = "sub_" + UUID.randomUUID().toString().take(8)
        val safeRate = if (currency == "BRL") 1.0 else exchangeRateToBrl.coerceIn(0.01, 10000.0)
        val amountBrl = (Math.round(amountOriginal * safeRate * 100.0) / 100.0).coerceAtLeast(0.01)

        var resolvedTaskId = linkedTaskId
        if (syncDueDayToCalendar && resolvedTaskId.isBlank()) {
            val parts = targetYearMonth.split("-")
            val year = parts.getOrNull(0)?.toIntOrNull() ?: 2026
            val month = (parts.getOrNull(1)?.toIntOrNull() ?: 1).coerceIn(1, 12)
            val maxDay = DateCalendarUtils.daysInMonth(year, month)
            val dueEpochDay = DateCalendarUtils.toEpochDay(year, month, dueDayOfMonth.coerceIn(1, maxDay))
            val scopeLabel = if (privacyScope == PrivacyScope.PERSONAL) "Conta Individual" else "Custo Mensal Familiar"
            resolvedTaskId = addTask(
                householdId = householdId,
                title = "Pagar: ${title.trim()}",
                notes = "$scopeLabel • Vence todo dia $dueDayOfMonth (${formatCurrencyOriginal(amountOriginal, currency)})",
                category = "Finanças",
                priority = "HIGH",
                dateEpochDay = dueEpochDay,
                alarmHour = 9,
                alarmMinute = 0,
                alarmEnabled = true,
                privacyScope = privacyScope,
                visibleToMemberIds = visibleToMemberIds,
                assignedMemberId = responsibleMemberId,
                assignedMemberName = responsibleMemberName,
                assignedMemberColorHex = responsibleMemberColorHex,
                assignedMemberEmoji = if (privacyScope == PrivacyScope.PERSONAL) "🔒" else responsibleMemberEmoji,
                createdByName = responsibleMemberName,
                createdByColorHex = responsibleMemberColorHex,
                linkedSubscriptionId = id,
                estimatedCostBrl = amountBrl,
                autoCreateExpenseOnComplete = true,
                splitMode = splitMode,
                splitShares = splitShares,
                isEssential = true,
                iconEmoji = "💳",
                taskColorHex = responsibleMemberColorHex,
                recurrence = TaskRecurrence.MONTHLY,
                ringtoneCategory = ringtoneCategory
            )
        }

        val sub = SubscriptionBill(
            id = id,
            userId = LOCAL_USER_ID,
            householdId = householdId,
            title = title.trim(),
            amountOriginal = amountOriginal,
            currency = currency,
            exchangeRateToBrl = safeRate,
            amountBrl = amountBrl,
            category = category,
            budgetBucket = budgetBucket,
            dueDayOfMonth = dueDayOfMonth.toLong(),
            reminderDaysBefore = reminderDaysBefore.toLong(),
            autoPostEnabled = autoPostEnabled,
            lastPostedYearMonth = "",
            active = true,
            privacyScope = privacyScope,
            visibleToMemberIds = visibleToMemberIds,
            responsibleMemberId = responsibleMemberId,
            responsibleMemberName = responsibleMemberName,
            responsibleMemberColorHex = responsibleMemberColorHex,
            responsibleMemberEmoji = responsibleMemberEmoji,
            splitMode = splitMode,
            splitWithMemberIds = splitWithMemberIds,
            splitSharesMap = splitSharesMap,
            splitShares = splitShares,
            linkedTaskId = resolvedTaskId,
            syncDueDayToCalendar = syncDueDayToCalendar,
            ringtoneCategory = ringtoneCategory,
            digitableLine = digitableLine,
            pixCode = pixCode
        )
        val updated = (_subscriptionsFlow.value + sub).sortedBy { it.dueDayOfMonth }
        saveSubscriptions(updated)
        _subscriptionsFlow.value = updated
        return id
    }

    fun updateSubscriptionBill(
        subId: String,
        title: String,
        amountOriginal: Double,
        currency: String,
        exchangeRateToBrl: Double,
        category: String,
        budgetBucket: String,
        dueDayOfMonth: Int,
        reminderDaysBefore: Int,
        autoPostEnabled: Boolean,
        privacyScope: String,
        digitableLine: String = "",
        pixCode: String = ""
    ) {
        val safeRate = if (currency == "BRL") 1.0 else exchangeRateToBrl.coerceIn(0.01, 10000.0)
        val amountBrl = (Math.round(amountOriginal * safeRate * 100.0) / 100.0).coerceAtLeast(0.01)
        val updated = _subscriptionsFlow.value.map { sub ->
            if (sub.id == subId) {
                sub.copy(
                    title = title.trim().ifBlank { sub.title },
                    amountOriginal = amountOriginal,
                    currency = currency,
                    exchangeRateToBrl = safeRate,
                    amountBrl = amountBrl,
                    category = category.ifBlank { "Assinatura" },
                    budgetBucket = budgetBucket.ifBlank { "NEEDS" },
                    dueDayOfMonth = dueDayOfMonth.coerceIn(1, 31).toLong(),
                    reminderDaysBefore = reminderDaysBefore.coerceIn(0, 15).toLong(),
                    autoPostEnabled = autoPostEnabled,
                    privacyScope = privacyScope,
                    digitableLine = digitableLine,
                    pixCode = pixCode
                )
            } else {
                sub
            }
        }.sortedBy { it.dueDayOfMonth }
        saveSubscriptions(updated)
        _subscriptionsFlow.value = updated
    }

    fun updateSubscriptionRingtone(subId: String, ringtoneCategory: String) {
        val updated = _subscriptionsFlow.value.map {
            if (it.id == subId) it.copy(ringtoneCategory = ringtoneCategory) else it
        }
        saveSubscriptions(updated)
        _subscriptionsFlow.value = updated
    }

    fun markSubscriptionPosted(subId: String, yearMonth: String) {
        val updated = _subscriptionsFlow.value.map {
            if (it.id == subId) it.copy(lastPostedYearMonth = yearMonth) else it
        }
        saveSubscriptions(updated)
        _subscriptionsFlow.value = updated
    }

    fun deleteSubscription(subId: String) {
        val updated = _subscriptionsFlow.value.filterNot { it.id == subId }
        saveSubscriptions(updated)
        _subscriptionsFlow.value = updated
    }

    // Savings Goals (Zero Seed Data)
    private fun loadSavingsGoals(): List<SavingsGoal> {
        val raw = prefs.getString(KEY_GOALS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    if (id.startsWith("goal_demo_")) continue
                    add(
                        SavingsGoal(
                            id = id,
                            userId = obj.optString("userId", LOCAL_USER_ID),
                            householdId = obj.optString("householdId", "FAM_OMNI_LOCAL"),
                            title = obj.optString("title"),
                            targetAmountBrl = obj.optDouble("targetAmountBrl", 1000.0),
                            currentAmountBrl = obj.optDouble("currentAmountBrl", 0.0),
                            incomePercentage = obj.optLong("incomePercentage", 10L),
                            category = obj.optString("category", "Reserva"),
                            targetYearMonth = obj.optString("targetYearMonth", "2027-12"),
                            purposeOrInstitution = obj.optString("purposeOrInstitution", ""),
                            linkedAccountId = obj.optString("linkedAccountId", ""),
                            linkedAccountName = obj.optString("linkedAccountName", ""),
                            monthlyTargetContributionBrl = obj.optDouble("monthlyTargetContributionBrl", 0.0),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            responsibleMemberId = obj.optString("responsibleMemberId", ""),
                            responsibleMemberName = obj.optString("responsibleMemberName", "Família"),
                            responsibleMemberColorHex = obj.optLong("responsibleMemberColorHex", 0xFF0E7C5B),
                            responsibleMemberEmoji = obj.optString("responsibleMemberEmoji", "🌿"),
                            splitMode = obj.optString("splitMode", SplitMode.EQUAL),
                            memberContributionsMap = deserializeDoubleMap(obj.optJSONObject("memberContributionsMap")),
                            linkedTaskId = obj.optString("linkedTaskId", "")
                        )
                    )
                }
            }.sortedByDescending { it.incomePercentage }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveSavingsGoals(list: List<SavingsGoal>) {
        val arr = JSONArray()
        list.forEach { g ->
            arr.put(
                JSONObject().apply {
                    put("id", g.id)
                    put("userId", g.userId)
                    put("householdId", g.householdId)
                    put("title", g.title)
                    put("targetAmountBrl", g.targetAmountBrl)
                    put("currentAmountBrl", g.currentAmountBrl)
                    put("incomePercentage", g.incomePercentage)
                    put("category", g.category)
                    put("targetYearMonth", g.targetYearMonth)
                    put("purposeOrInstitution", g.purposeOrInstitution)
                    put("linkedAccountId", g.linkedAccountId)
                    put("linkedAccountName", g.linkedAccountName)
                    put("monthlyTargetContributionBrl", g.monthlyTargetContributionBrl)
                    put("privacyScope", g.privacyScope)
                    put("responsibleMemberId", g.responsibleMemberId)
                    put("responsibleMemberName", g.responsibleMemberName)
                    put("responsibleMemberColorHex", g.responsibleMemberColorHex)
                    put("responsibleMemberEmoji", g.responsibleMemberEmoji)
                    put("splitMode", g.splitMode)
                    put("memberContributionsMap", serializeDoubleMap(g.memberContributionsMap))
                    put("linkedTaskId", g.linkedTaskId)
                }
            )
        }
        prefs.edit().putString(KEY_GOALS_JSON, arr.toString()).apply()
    }

    fun addSavingsGoal(
        householdId: String,
        title: String,
        targetAmountBrl: Double,
        currentAmountBrl: Double,
        incomePercentage: Int,
        category: String,
        targetYearMonth: String,
        purposeOrInstitution: String = "",
        linkedAccountId: String = "",
        linkedAccountName: String = "",
        monthlyTargetContributionBrl: Double = 0.0,
        privacyScope: String = PrivacyScope.FAMILY,
        responsibleMemberId: String = LOCAL_USER_ID,
        responsibleMemberName: String = "Família",
        responsibleMemberColorHex: Long = 0xFF0E7C5B,
        responsibleMemberEmoji: String = "🌿",
        splitMode: String = SplitMode.EQUAL,
        memberContributionsMap: Map<String, Double> = emptyMap(),
        linkedTaskId: String = ""
    ): String {
        val id = "goal_" + UUID.randomUUID().toString().take(8)
        val goal = SavingsGoal(
            id = id,
            userId = LOCAL_USER_ID,
            householdId = householdId,
            title = title.trim(),
            targetAmountBrl = targetAmountBrl,
            currentAmountBrl = currentAmountBrl,
            incomePercentage = incomePercentage.toLong(),
            category = category,
            targetYearMonth = targetYearMonth,
            purposeOrInstitution = purposeOrInstitution.trim(),
            linkedAccountId = linkedAccountId,
            linkedAccountName = linkedAccountName,
            monthlyTargetContributionBrl = monthlyTargetContributionBrl.coerceAtLeast(0.0),
            privacyScope = privacyScope,
            responsibleMemberId = responsibleMemberId,
            responsibleMemberName = responsibleMemberName,
            responsibleMemberColorHex = responsibleMemberColorHex,
            responsibleMemberEmoji = responsibleMemberEmoji,
            splitMode = splitMode,
            memberContributionsMap = memberContributionsMap,
            linkedTaskId = linkedTaskId
        )
        val updated = (_savingsGoalsFlow.value + goal).sortedByDescending { it.incomePercentage }
        saveSavingsGoals(updated)
        _savingsGoalsFlow.value = updated
        return id
    }

    fun updateSavingsGoal(
        goalId: String,
        title: String,
        targetAmountBrl: Double,
        currentAmountBrl: Double,
        incomePercentage: Int,
        category: String,
        targetYearMonth: String,
        purposeOrInstitution: String = "",
        linkedAccountId: String = "",
        linkedAccountName: String = "",
        monthlyTargetContributionBrl: Double = 0.0
    ) {
        val updated = _savingsGoalsFlow.value.map { g ->
            if (g.id == goalId) {
                g.copy(
                    title = title.trim().ifBlank { g.title },
                    targetAmountBrl = targetAmountBrl.coerceAtLeast(1.0),
                    currentAmountBrl = currentAmountBrl.coerceAtLeast(0.0),
                    incomePercentage = incomePercentage.coerceIn(0, 100).toLong(),
                    category = category.ifBlank { "Reserva" },
                    targetYearMonth = targetYearMonth.ifBlank { g.targetYearMonth },
                    purposeOrInstitution = purposeOrInstitution.trim(),
                    linkedAccountId = linkedAccountId,
                    linkedAccountName = linkedAccountName,
                    monthlyTargetContributionBrl = monthlyTargetContributionBrl.coerceAtLeast(0.0)
                )
            } else {
                g
            }
        }.sortedByDescending { it.incomePercentage }
        saveSavingsGoals(updated)
        _savingsGoalsFlow.value = updated
    }

    fun contributeToSavingsGoal(
        goalId: String,
        addedAmountBrl: Double,
        memberId: String = LOCAL_USER_ID
    ) {
        val updated = _savingsGoalsFlow.value.map {
            if (it.id == goalId) {
                val updatedMap = it.memberContributionsMap.toMutableMap()
                updatedMap[memberId] = (updatedMap[memberId] ?: 0.0) + addedAmountBrl
                it.copy(
                    currentAmountBrl = (it.currentAmountBrl + addedAmountBrl).coerceAtLeast(0.0),
                    memberContributionsMap = updatedMap
                )
            } else it
        }
        saveSavingsGoals(updated)
        _savingsGoalsFlow.value = updated
    }

    fun deleteSavingsGoal(goalId: String) {
        val updated = _savingsGoalsFlow.value.filterNot { it.id == goalId }
        saveSavingsGoals(updated)
        _savingsGoalsFlow.value = updated
    }

    /**
     * Resolve o ID e o nome real do membro conectado atualmente (ex.: Marcus ou Nathalia),
     * evitando placeholders genéricos como "Você" ou "Família".
     */
    fun resolveLoggedMemberBadge(fallbackName: String = "Membro"): FamilyMemberBadge {
        val profile = _userProfileFlow.value
        val household = _householdFlow.value
        fun isBad(raw: String): Boolean {
            val clean = raw.trim().lowercase()
            return clean.isBlank() ||
                clean == "você" ||
                clean == "voce" ||
                clean == "vo" ||
                clean == "família" ||
                clean == "familia" ||
                clean == "família omni" ||
                clean == "membro"
        }
        val cleanProfileName = profile.displayName.trim().takeIf { !isBad(it) }
        val matchedMember = household.members.firstOrNull { m ->
            !isBad(m.displayName) && (
                (profile.email.isNotBlank() && m.email.equals(profile.email, ignoreCase = true)) ||
                    (cleanProfileName != null && m.displayName.equals(cleanProfileName, ignoreCase = true)) ||
                    m.isCurrentUser
                )
        } ?: household.members.firstOrNull { !isBad(it.displayName) }

        val resolvedName = cleanProfileName
            ?: matchedMember?.displayName?.trim()
            ?: fallbackName.trim().takeIf { !isBad(it) }
            ?: "Membro"
        val resolvedId = matchedMember?.userId?.takeIf { it.isNotBlank() }
            ?: profile.userId.takeIf { it.isNotBlank() && it != LOCAL_USER_ID }
            ?: "mem_${resolvedName.lowercase()}"
        val resolvedColor = profile.memberColorHex.takeIf { it != 0L }
            ?: matchedMember?.colorHex?.takeIf { it != 0L }
            ?: 0xFF0E7C5BL
        return FamilyMemberBadge(
            userId = resolvedId,
            displayName = resolvedName,
            email = profile.email.ifBlank { matchedMember?.email.orEmpty() },
            avatarBase64 = profile.avatarBase64.ifBlank { matchedMember?.avatarBase64.orEmpty() },
            colorHex = resolvedColor,
            avatarEmoji = profile.avatarEmoji.ifBlank { matchedMember?.avatarEmoji ?: "🌿" },
            role = profile.memberRole.ifBlank { matchedMember?.role ?: "ADMIN" },
            isCurrentUser = true
        )
    }

    fun syncRemoteProfile(profile: UserProfile) {
        val current = _userProfileFlow.value
        if (current.displayName == profile.displayName &&
            current.householdId == profile.householdId &&
            current.email == profile.email &&
            current.themeMode == profile.themeMode &&
            current.memberColorHex == profile.memberColorHex &&
            current.avatarEmoji == profile.avatarEmoji
        ) {
            return
        }
        val cleanHouseId = profile.householdId.ifBlank { current.householdId }.ifBlank { "FAM_OMNI2448" }
        prefs.edit()
            .putString(KEY_HOUSEHOLD_ID, cleanHouseId)
            .putString(KEY_THEME_MODE, profile.themeMode.ifBlank { "SYSTEM" })
            .putString(KEY_MEMBER_NAME, profile.displayName)
            .putString(KEY_MEMBER_EMAIL, profile.email)
            .putString(KEY_MEMBER_AVATAR_BASE64, profile.avatarBase64)
            .putLong(KEY_MEMBER_COLOR_HEX, profile.memberColorHex)
            .putString(KEY_MEMBER_EMOJI, profile.avatarEmoji)
            .putString(KEY_MEMBER_INITIALS, profile.avatarInitials)
            .putString(KEY_MEMBER_ROLE, profile.memberRole)
            .putFloat(KEY_MEMBER_SPLIT_PCT, profile.defaultSplitPercentage.toFloat())
            .apply()
        _userProfileFlow.value = loadUserProfile()
        _householdFlow.value = loadHousehold()
        com.example.widget.OmniHomeWidgetProvider.requestUpdate(appContext)
    }

    fun syncRemoteHousehold(household: Household) {
        val cleanHouseholdId = household.householdId.ifBlank { household.id }.ifBlank { "FAM_OMNI2448" }
        val sanitizedAccounts = household.bankAccounts.map { it.sanitized() }
        val cleanMural = household.muralItems.filterNot { it.id.startsWith("mural_seed_") }
        val prevHouse = _householdFlow.value
        val cleanPriceCity = household.priceSearchCity.trim().ifBlank { "Rio de Janeiro - RJ" }
        val changed = prevHouse.householdId != cleanHouseholdId ||
            prevHouse.bankAccounts != sanitizedAccounts ||
            prevHouse.muralItems != cleanMural ||
            prevHouse.members != household.members ||
            prevHouse.name != household.name ||
            prevHouse.priceSearchCity != cleanPriceCity ||
            prevHouse.brokerageCashByScope != household.brokerageCashByScope ||
            prevHouse.investmentClassTargets != household.investmentClassTargets

        saveBankAccounts(sanitizedAccounts)
        saveExtraMembers(household.members)
        prefs.edit()
            .putString(KEY_HOUSEHOLD_ID, cleanHouseholdId)
            .putString(KEY_HOUSEHOLD_NAME, household.name.ifBlank { "Família Omni" })
            .putFloat(KEY_MONTHLY_INCOME, household.monthlyIncomeBrl.toFloat())
            .putInt(KEY_NEEDS_PCT, household.needsPercentage.toInt())
            .putInt(KEY_WANTS_PCT, household.wantsPercentage.toInt())
            .putInt(KEY_SAVINGS_PCT, household.savingsPercentage.toInt())
            .putString(KEY_DEFAULT_SPLIT_MODE, household.defaultSplitMode.ifBlank { SplitMode.EQUAL })
            .putBoolean(KEY_INVITE_OPEN, household.inviteOpen)
            .putString(KEY_PREGNANCY_DPP, household.pregnancyDppDate)
            .putString(KEY_PREGNANCY_COMP_MODE, household.pregnancyComparisonMode.ifBlank { "TODOS" })
            .putString(KEY_BABY_NAME, household.babyName)
            .putString(KEY_BABY_GENDER, household.babyGender.ifBlank { "SURPRESA" })
            .putString(KEY_GEMINI_API_KEY, household.geminiApiKey)
            .putString(KEY_PRICE_SEARCH_CITY, cleanPriceCity)
            .putString(KEY_CATEGORY_BUDGETS_JSON, serializeDoubleMap(household.categoryBudgetsBrl).toString())
            .putString(KEY_CUSTOM_CATEGORIES_JSON, serializeStringList(household.customCategories).toString())
            .putString(KEY_BROKERAGE_CASH_JSON, serializeDoubleMap(household.brokerageCashByScope).toString())
            .putString(KEY_INVESTMENT_TARGETS_JSON, serializeDoubleMap(household.investmentClassTargets).toString())
            .apply()

        OmniBackupAndMigrationManager.saveFamilyMuralItems(appContext, cleanMural, notifyWidgets = false)
        _householdFlow.value = loadHousehold()
        if (changed) {
            com.example.widget.OmniHomeWidgetProvider.requestUpdate(appContext)
        }
    }

    fun syncRemoteTasks(tasks: List<TaskItem>) {
        val cleanTasks = tasks.filterNot { it.id.startsWith("task_demo_") }
        if (cleanTasks == _tasksFlow.value) return
        saveTasks(cleanTasks)
        _tasksFlow.value = cleanTasks
    }

    fun syncRemoteTransactions(transactions: List<FinanceTransaction>) {
        val cleanTx = transactions.filterNot { it.id.startsWith("tx_demo_") }
        if (cleanTx == _transactionsFlow.value) return
        saveTransactions(cleanTx)
        _transactionsFlow.value = cleanTx
    }

    fun syncRemoteSubscriptions(subscriptions: List<SubscriptionBill>) {
        val cleanSubs = subscriptions.filterNot { it.id.startsWith("sub_demo_") }
        if (cleanSubs == _subscriptionsFlow.value) return
        saveSubscriptions(cleanSubs)
        _subscriptionsFlow.value = cleanSubs
    }

    fun syncRemoteSavingsGoals(goals: List<SavingsGoal>) {
        val cleanGoals = goals.filterNot { it.id.startsWith("goal_demo_") }
        if (cleanGoals == _savingsGoalsFlow.value) return
        saveSavingsGoals(cleanGoals)
        _savingsGoalsFlow.value = cleanGoals
    }

    // Loans & Financiamentos (A Pagar e A Receber)
    private fun loadLoans(): List<LoanRecord> {
        val raw = prefs.getString(KEY_LOANS_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val id = obj.optString("id")
                    if (id.isBlank()) continue
                    val historyArr = obj.optJSONArray("paymentHistory")
                    val history = buildList {
                        if (historyArr != null) {
                            for (j in 0 until historyArr.length()) {
                                val hObj = historyArr.optJSONObject(j) ?: continue
                                add(
                                    LoanPaymentEntry(
                                        id = hObj.optString("id", "lp_" + UUID.randomUUID().toString().take(8)),
                                        amountBrl = hObj.optDouble("amountBrl", 0.0),
                                        dateEpochDay = hObj.optLong("dateEpochDay", DateCalendarUtils.todayEpochDay()),
                                        accountId = hObj.optString("accountId", ""),
                                        accountName = hObj.optString("accountName", ""),
                                        notes = hObj.optString("notes", "")
                                    )
                                )
                            }
                        }
                    }
                    val instCount = obj.optInt("installmentCount", obj.optInt("totalInstallments", 1)).coerceAtLeast(0)
                    val requestedAmt = obj.optDouble("requestedAmountBrl", obj.optDouble("requestedAmount", 0.0)).coerceAtLeast(0.0)
                    val principalAmt = obj.optDouble("principalAmountBrl", requestedAmt).coerceAtLeast(0.0)
                    val instAmt = obj.optDouble("installmentAmountBrl", obj.optDouble("installmentAmount", 0.0)).coerceAtLeast(0.0)
                    val rawTotal = obj.optDouble("totalFinalAmountBrl", obj.optDouble("totalAmount", 0.0)).coerceAtLeast(0.0)
                    val resolvedTotal = when {
                        rawTotal > 0.0 -> rawTotal
                        instCount > 0 && instAmt > 0.0 -> Math.round(instCount * instAmt * 100.0) / 100.0
                        else -> principalAmt
                    }
                    add(
                        LoanRecord(
                            id = id,
                            householdId = obj.optString("householdId", "FAM_OMNI_LOCAL"),
                            title = obj.optString("title", "Empréstimo"),
                            counterpartyName = obj.optString("counterpartyName", ""),
                            type = obj.optString("type", "A_PAGAR"),
                            principalAmountBrl = principalAmt,
                            requestedAmountBrl = requestedAmt,
                            totalFinalAmountBrl = resolvedTotal,
                            installmentCount = instCount,
                            totalInstallments = instCount,
                            installmentAmountBrl = instAmt,
                            paidInstallments = obj.optInt("paidInstallments", 0).coerceAtLeast(0),
                            paidAmountBrl = obj.optDouble("paidAmountBrl", 0.0).coerceAtLeast(0.0),
                            dueDayOfMonth = obj.optInt("dueDayOfMonth", 10).coerceIn(1, 31),
                            singleDueDateEpochDay = obj.optLong("singleDueDateEpochDay", 0L),
                            defaultAccountId = obj.optString("defaultAccountId", ""),
                            defaultAccountName = obj.optString("defaultAccountName", ""),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            createdByUserId = obj.optString("createdByUserId", LOCAL_USER_ID),
                            createdByName = obj.optString("createdByName", "Família"),
                            reminderEnabled = obj.optBoolean("reminderEnabled", true),
                            reminderHour = obj.optInt("reminderHour", 9).coerceIn(0, 23),
                            reminderMinute = obj.optInt("reminderMinute", 0).coerceIn(0, 59),
                            notes = obj.optString("notes", ""),
                            lastPaidYearMonth = obj.optString("lastPaidYearMonth", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                            paymentHistory = history
                        )
                    )
                }
            }.sortedWith(compareBy<LoanRecord> { it.isSettled }.thenBy { it.dueDayOfMonth })
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun saveLoans(list: List<LoanRecord>) {
        val arr = JSONArray()
        list.forEach { loan ->
            val historyArr = JSONArray()
            loan.paymentHistory.forEach { h ->
                historyArr.put(
                    JSONObject().apply {
                        put("id", h.id)
                        put("amountBrl", h.amountBrl)
                        put("dateEpochDay", h.dateEpochDay)
                        put("accountId", h.accountId)
                        put("accountName", h.accountName)
                        put("notes", h.notes)
                    }
                )
            }
            arr.put(
                JSONObject().apply {
                    put("id", loan.id)
                    put("householdId", loan.householdId)
                    put("title", loan.title)
                    put("counterpartyName", loan.counterpartyName)
                    put("type", loan.type)
                    put("principalAmountBrl", loan.effectiveRequestedAmountBrl)
                    put("requestedAmountBrl", loan.effectiveRequestedAmountBrl)
                    put("totalFinalAmountBrl", loan.effectiveTotalBrl)
                    put("totalAmount", loan.effectiveTotalBrl)
                    put("installmentCount", loan.effectiveInstallmentCount)
                    put("totalInstallments", loan.effectiveInstallmentCount)
                    put("installmentAmountBrl", loan.installmentAmountBrl.coerceAtLeast(0.0))
                    put("paidInstallments", loan.paidInstallments)
                    put("paidAmountBrl", loan.paidAmountBrl)
                    put("dueDayOfMonth", loan.dueDayOfMonth)
                    put("singleDueDateEpochDay", loan.singleDueDateEpochDay)
                    put("defaultAccountId", loan.defaultAccountId)
                    put("defaultAccountName", loan.defaultAccountName)
                    put("privacyScope", loan.privacyScope)
                    put("createdByUserId", loan.createdByUserId)
                    put("createdByName", loan.createdByName)
                    put("reminderEnabled", loan.reminderEnabled)
                    put("reminderHour", loan.reminderHour)
                    put("reminderMinute", loan.reminderMinute)
                    put("notes", loan.notes)
                    put("lastPaidYearMonth", loan.lastPaidYearMonth)
                    put("createdAtMillis", loan.createdAtMillis)
                    put("paymentHistory", historyArr)
                }
            )
        }
        prefs.edit().putString(KEY_LOANS_JSON, arr.toString()).apply()
        com.example.widget.OmniHomeWidgetProvider.requestUpdate(appContext)
    }

    fun getAllLoansSnapshot(): List<LoanRecord> = _loansFlow.value

    fun saveLoan(loan: LoanRecord): LoanRecord {
        val cleanId = loan.id.ifBlank { "loan_" + UUID.randomUUID().toString().take(8) }
        val cleanCount = loan.effectiveInstallmentCount.coerceIn(0, 600)
        val cleanInstAmount = if (cleanCount > 0) loan.installmentAmountBrl.coerceAtLeast(0.0) else 0.0
        val cleanTotal = if (cleanCount > 0 && cleanInstAmount > 0.0 && loan.totalFinalAmountBrl <= 0.0) {
            Math.round(cleanCount * cleanInstAmount * 100.0) / 100.0
        } else {
            loan.effectiveTotalBrl
        }
        val cleanRequested = loan.effectiveRequestedAmountBrl
        val cleanLoan = loan.copy(
            id = cleanId,
            householdId = loan.householdId.ifBlank { _householdFlow.value.householdId },
            title = loan.title.trim().ifBlank { "Empréstimo" },
            counterpartyName = loan.counterpartyName.trim(),
            installmentCount = cleanCount,
            totalInstallments = cleanCount,
            installmentAmountBrl = cleanInstAmount,
            totalFinalAmountBrl = cleanTotal,
            requestedAmountBrl = cleanRequested,
            principalAmountBrl = cleanRequested,
            paidAmountBrl = loan.paidAmountBrl.coerceIn(0.0, cleanTotal),
            dueDayOfMonth = loan.dueDayOfMonth.coerceIn(1, 31)
        )
        val current = _loansFlow.value.toMutableList()
        val idx = current.indexOfFirst { it.id == cleanId }
        if (idx >= 0) {
            current[idx] = cleanLoan
        } else {
            current.add(cleanLoan)
        }
        val sorted = current.sortedWith(compareBy<LoanRecord> { it.isSettled }.thenBy { it.dueDayOfMonth })
        saveLoans(sorted)
        _loansFlow.value = sorted
        return cleanLoan
    }

    fun deleteLoan(loanId: String) {
        val updated = _loansFlow.value.filterNot { it.id == loanId }
        saveLoans(updated)
        _loansFlow.value = updated
    }

    fun registerLoanPayment(
        loanId: String,
        amountBrl: Double,
        dateEpochDay: Long,
        accountId: String,
        accountName: String,
        notes: String = ""
    ): LoanRecord? {
        val existing = _loansFlow.value.firstOrNull { it.id == loanId } ?: return null
        val cleanAmount = (Math.round(amountBrl * 100.0) / 100.0).coerceAtLeast(0.01)
        val newPaidAmount = (Math.round((existing.paidAmountBrl + cleanAmount) * 100.0) / 100.0)
            .coerceAtMost(existing.effectiveTotalBrl)
        val newPaidInstallments = if (existing.installmentCount > 0) {
            if (newPaidAmount >= existing.effectiveTotalBrl - 0.01) {
                existing.installmentCount
            } else {
                (existing.paidInstallments + 1).coerceAtMost(existing.installmentCount)
            }
        } else {
            existing.paidInstallments + 1
        }
        val ym = DateCalendarUtils.yearMonthFromEpochDay(dateEpochDay)
        val entry = LoanPaymentEntry(
            id = "lp_" + UUID.randomUUID().toString().take(8),
            amountBrl = cleanAmount,
            dateEpochDay = dateEpochDay,
            accountId = accountId,
            accountName = accountName,
            notes = notes.trim()
        )
        val updatedLoan = existing.copy(
            paidAmountBrl = newPaidAmount,
            paidInstallments = newPaidInstallments,
            lastPaidYearMonth = ym,
            paymentHistory = existing.paymentHistory + entry
        )
        saveLoan(updatedLoan)

        // Registra automaticamente a saída (A_PAGAR) ou entrada (A_RECEBER) no Extrato da conta escolhida
        val txType = if (existing.type == "A_RECEBER") "INCOME" else "EXPENSE"
        val txBucket = if (existing.type == "A_RECEBER") "INCOME" else "NEEDS"
        val txTitle = if (existing.type == "A_RECEBER") {
            "Recebimento Empréstimo: ${existing.title}"
        } else {
            "Pgto Empréstimo: ${existing.title}"
        }
        addTransaction(
            householdId = existing.householdId.ifBlank { _householdFlow.value.householdId },
            title = txTitle,
            amountOriginal = cleanAmount,
            currency = "BRL",
            exchangeRateToBrl = 1.0,
            type = txType,
            budgetBucket = txBucket,
            category = "Empréstimos",
            dateEpochDay = dateEpochDay,
            privacyScope = existing.privacyScope,
            accountId = accountId.ifBlank { existing.defaultAccountId },
            accountName = accountName.ifBlank { existing.defaultAccountName.ifBlank { "Conta" } },
            isCreditCard = false,
            installmentCount = 1,
            isPaid = true
        )
        return updatedLoan
    }

    fun syncRemoteLoans(loans: List<LoanRecord>) {
        val sorted = loans.sortedWith(compareBy<LoanRecord> { it.isSettled }.thenBy { it.dueDayOfMonth })
        if (sorted == _loansFlow.value) return
        saveLoans(sorted)
        _loansFlow.value = sorted
    }

    // Price History ("Memória de Preços" da família)
    private fun loadPriceHistory(): List<PriceHistoryEntry> {
        val raw = prefs.getString(KEY_PRICE_HISTORY_JSON, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val productName = obj.optString("productName", "").trim()
                    val unitPrice = obj.optDouble("unitPriceBrl", 0.0)
                    if (id.isBlank() || productName.isBlank() || unitPrice.isNaN() || unitPrice <= 0.0) continue
                    val epochDay = obj.optLong("dateEpochDay", DateCalendarUtils.todayEpochDay())
                    add(
                        PriceHistoryEntry(
                            id = id,
                            householdId = obj.optString("householdId", "FAM_OMNI_LOCAL"),
                            userId = obj.optString("userId", LOCAL_USER_ID),
                            normalizedProduct = obj.optString("normalizedProduct", "")
                                .ifBlank { PriceHistoryCatalog.normalizeProductKey(productName) },
                            productName = productName,
                            unitPriceBrl = Math.round(unitPrice * 100.0) / 100.0,
                            storeName = obj.optString("storeName", "").trim(),
                            dateEpochDay = epochDay,
                            dateBr = obj.optString("dateBr", "").ifBlank { DateCalendarUtils.formatEpochDayPt(epochDay) },
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedWith(compareByDescending<PriceHistoryEntry> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun savePriceHistory(list: List<PriceHistoryEntry>) {
        val arr = JSONArray()
        list.take(600).forEach { entry ->
            arr.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("householdId", entry.householdId)
                    put("userId", entry.userId)
                    put("normalizedProduct", entry.normalizedProduct.ifBlank { PriceHistoryCatalog.normalizeProductKey(entry.productName) })
                    put("productName", entry.productName)
                    put("unitPriceBrl", entry.unitPriceBrl)
                    put("storeName", entry.storeName)
                    put("dateEpochDay", entry.dateEpochDay)
                    put("dateBr", entry.dateBr.ifBlank { DateCalendarUtils.formatEpochDayPt(entry.dateEpochDay) })
                    put("createdAtMillis", entry.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_PRICE_HISTORY_JSON, arr.toString()).apply()
    }

    fun savePriceHistoryEntry(entry: PriceHistoryEntry): PriceHistoryEntry {
        val cleanId = entry.id.ifBlank { "ph_" + UUID.randomUUID().toString().take(8) }
        val cleanName = entry.productName.trim().take(120)
        val cleanEpoch = if (entry.dateEpochDay > 0L) entry.dateEpochDay else DateCalendarUtils.todayEpochDay()
        val cleanEntry = entry.copy(
            id = cleanId,
            householdId = entry.householdId.ifBlank { _householdFlow.value.householdId },
            userId = entry.userId.ifBlank { LOCAL_USER_ID },
            productName = cleanName,
            normalizedProduct = entry.normalizedProduct.ifBlank { PriceHistoryCatalog.normalizeProductKey(cleanName) },
            unitPriceBrl = (Math.round(entry.unitPriceBrl * 100.0) / 100.0).coerceAtLeast(0.01),
            storeName = entry.storeName.trim().take(80),
            dateEpochDay = cleanEpoch,
            dateBr = entry.dateBr.ifBlank { DateCalendarUtils.formatEpochDayPt(cleanEpoch) }
        )
        val current = _priceHistoryFlow.value.toMutableList()
        val idx = current.indexOfFirst { it.id == cleanId }
        if (idx >= 0) current[idx] = cleanEntry else current.add(cleanEntry)
        val sorted = current
            .sortedWith(compareByDescending<PriceHistoryEntry> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            .take(600)
        savePriceHistory(sorted)
        _priceHistoryFlow.value = sorted
        return cleanEntry
    }

    fun savePriceHistoryBatch(entries: List<PriceHistoryEntry>): List<PriceHistoryEntry> {
        if (entries.isEmpty()) return emptyList()
        val cleanEntries = entries.mapNotNull { entry ->
            val cleanName = entry.productName.trim().take(120)
            if (cleanName.isBlank() || entry.unitPriceBrl <= 0.0) return@mapNotNull null
            val cleanId = entry.id.ifBlank { "ph_" + UUID.randomUUID().toString().take(8) }
            val cleanEpoch = if (entry.dateEpochDay > 0L) entry.dateEpochDay else DateCalendarUtils.todayEpochDay()
            entry.copy(
                id = cleanId,
                householdId = entry.householdId.ifBlank { _householdFlow.value.householdId },
                userId = entry.userId.ifBlank { LOCAL_USER_ID },
                productName = cleanName,
                normalizedProduct = entry.normalizedProduct.ifBlank { PriceHistoryCatalog.normalizeProductKey(cleanName) },
                unitPriceBrl = (Math.round(entry.unitPriceBrl * 100.0) / 100.0).coerceAtLeast(0.01),
                storeName = entry.storeName.trim().take(80),
                dateEpochDay = cleanEpoch,
                dateBr = entry.dateBr.ifBlank { DateCalendarUtils.formatEpochDayPt(cleanEpoch) }
            )
        }
        val currentById = _priceHistoryFlow.value.associateBy { it.id }.toMutableMap()
        cleanEntries.forEach { currentById[it.id] = it }
        val sorted = currentById.values
            .sortedWith(compareByDescending<PriceHistoryEntry> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            .take(600)
        savePriceHistory(sorted)
        _priceHistoryFlow.value = sorted
        return cleanEntries
    }

    fun deletePriceHistoryEntry(entryId: String) {
        val updated = _priceHistoryFlow.value.filterNot { it.id == entryId }
        savePriceHistory(updated)
        _priceHistoryFlow.value = updated
    }

    fun syncRemotePriceHistory(list: List<PriceHistoryEntry>) {
        val sorted = list
            .sortedWith(compareByDescending<PriceHistoryEntry> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            .take(600)
        if (sorted == _priceHistoryFlow.value) return
        savePriceHistory(sorted)
        _priceHistoryFlow.value = sorted
    }

    // ==================== Investimentos & Proventos ====================

    private fun loadInvestments(): List<InvestmentAsset> {
        val raw = prefs.getString(KEY_INVESTMENTS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val ticker = obj.optString("ticker", "").trim().uppercase(Locale.ROOT)
                    if (id.isBlank() || ticker.isBlank()) continue
                    add(
                        InvestmentAsset(
                            id = id,
                            householdId = obj.optString("householdId", "FAM_OMNI_LOCAL"),
                            userId = obj.optString("userId", LOCAL_USER_ID),
                            ticker = ticker,
                            name = obj.optString("name", ticker).ifBlank { ticker },
                            assetClass = InvestmentClass.normalizeClass(obj.optString("assetClass", InvestmentClass.ACOES)),
                            quantity = obj.optDouble("quantity", 0.0).coerceAtLeast(0.0),
                            averagePriceBrl = obj.optDouble("averagePriceBrl", 0.0).coerceAtLeast(0.0),
                            totalFeesBrl = obj.optDouble("totalFeesBrl", 0.0).coerceAtLeast(0.0),
                            currentPriceBrl = obj.optDouble("currentPriceBrl", 0.0).coerceAtLeast(0.0),
                            lastQuoteUpdatedAtMillis = obj.optLong("lastQuoteUpdatedAtMillis", 0L),
                            manualPriceOverride = obj.optBoolean("manualPriceOverride", false),
                            fixedIncomeRateLabel = obj.optString("fixedIncomeRateLabel", ""),
                            brokerName = obj.optString("brokerName", "Corretora").ifBlank { "Corretora" },
                            privacyScope = if (obj.optString("privacyScope") == PrivacyScope.PERSONAL) PrivacyScope.PERSONAL else PrivacyScope.FAMILY,
                            memberId = obj.optString("memberId", ""),
                            memberName = obj.optString("memberName", ""),
                            realizedProfitBrl = obj.optDouble("realizedProfitBrl", 0.0),
                            totalSoldProceedsBrl = obj.optDouble("totalSoldProceedsBrl", 0.0).coerceAtLeast(0.0),
                            totalSoldCostBrl = obj.optDouble("totalSoldCostBrl", 0.0).coerceAtLeast(0.0),
                            notes = obj.optString("notes", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedWith(compareByDescending<InvestmentAsset> { it.currentValueBrl }.thenBy { it.ticker })
        }.getOrDefault(emptyList())
    }

    private fun saveInvestments(list: List<InvestmentAsset>) {
        val arr = JSONArray()
        list.forEach { asset ->
            arr.put(
                JSONObject().apply {
                    put("id", asset.id)
                    put("householdId", asset.householdId)
                    put("userId", asset.userId)
                    put("ticker", asset.ticker)
                    put("name", asset.name)
                    put("assetClass", InvestmentClass.normalizeClass(asset.assetClass))
                    put("quantity", asset.quantity)
                    put("averagePriceBrl", asset.averagePriceBrl)
                    put("totalFeesBrl", asset.totalFeesBrl)
                    put("currentPriceBrl", asset.currentPriceBrl)
                    put("lastQuoteUpdatedAtMillis", asset.lastQuoteUpdatedAtMillis)
                    put("manualPriceOverride", asset.manualPriceOverride)
                    put("fixedIncomeRateLabel", asset.fixedIncomeRateLabel)
                    put("brokerName", asset.brokerName)
                    put("privacyScope", asset.privacyScope)
                    put("memberId", asset.memberId)
                    put("memberName", asset.memberName)
                    put("realizedProfitBrl", asset.realizedProfitBrl)
                    put("totalSoldProceedsBrl", asset.totalSoldProceedsBrl)
                    put("totalSoldCostBrl", asset.totalSoldCostBrl)
                    put("notes", asset.notes)
                    put("createdAtMillis", asset.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_INVESTMENTS_JSON, arr.toString()).apply()
    }

    fun saveInvestmentAsset(asset: InvestmentAsset): InvestmentAsset {
        val cleanId = asset.id.ifBlank { "inv_" + UUID.randomUUID().toString().take(8) }
        val cleanTicker = asset.ticker.trim().uppercase(Locale.ROOT).take(32).ifBlank { "ATIVO" }
        val cleanAsset = asset.copy(
            id = cleanId,
            householdId = asset.householdId.ifBlank { _householdFlow.value.householdId },
            userId = asset.userId.ifBlank { LOCAL_USER_ID },
            ticker = cleanTicker,
            name = asset.name.trim().ifBlank { cleanTicker }.take(120),
            assetClass = InvestmentClass.normalizeClass(asset.assetClass),
            quantity = asset.quantity.coerceAtLeast(0.0),
            averagePriceBrl = asset.averagePriceBrl.coerceAtLeast(0.0),
            totalFeesBrl = asset.totalFeesBrl.coerceAtLeast(0.0),
            currentPriceBrl = asset.currentPriceBrl.coerceAtLeast(0.0),
            brokerName = asset.brokerName.trim().ifBlank { "Corretora" }.take(60),
            privacyScope = if (asset.privacyScope == PrivacyScope.PERSONAL) PrivacyScope.PERSONAL else PrivacyScope.FAMILY
        )
        val current = _investmentsFlow.value.toMutableList()
        val idx = current.indexOfFirst { it.id == cleanId }
        if (idx >= 0) current[idx] = cleanAsset else current.add(cleanAsset)
        val sorted = current.sortedWith(compareByDescending<InvestmentAsset> { it.currentValueBrl }.thenBy { it.ticker })
        saveInvestments(sorted)
        _investmentsFlow.value = sorted
        return cleanAsset
    }

    fun updateInvestmentAssetPricesBatch(pricesByAssetId: Map<String, Double>, updatedAtMillis: Long = System.currentTimeMillis()) {
        if (pricesByAssetId.isEmpty()) return
        val updated = _investmentsFlow.value.map { asset ->
            val newPrice = pricesByAssetId[asset.id]
            if (newPrice != null && newPrice > 0.0 && !asset.manualPriceOverride) {
                asset.copy(
                    currentPriceBrl = PortfolioMetricsEngine.round2(newPrice),
                    lastQuoteUpdatedAtMillis = updatedAtMillis
                )
            } else {
                asset
            }
        }.sortedWith(compareByDescending<InvestmentAsset> { it.currentValueBrl }.thenBy { it.ticker })
        saveInvestments(updated)
        _investmentsFlow.value = updated
    }

    fun deleteInvestmentAsset(assetId: String) {
        val updated = _investmentsFlow.value.filterNot { it.id == assetId }
        saveInvestments(updated)
        _investmentsFlow.value = updated
    }

    fun syncRemoteInvestments(list: List<InvestmentAsset>) {
        val sorted = list.sortedWith(compareByDescending<InvestmentAsset> { it.currentValueBrl }.thenBy { it.ticker })
        if (sorted == _investmentsFlow.value) return
        saveInvestments(sorted)
        _investmentsFlow.value = sorted
    }

    private fun loadInvestmentDividends(): List<InvestmentDividendRecord> {
        val raw = prefs.getString(KEY_DIVIDENDS_JSON, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "").trim()
                    val ticker = obj.optString("ticker", "").trim().uppercase(Locale.ROOT)
                    if (id.isBlank() || ticker.isBlank()) continue
                    val payEpoch = obj.optLong("paymentDateEpochDay", DateCalendarUtils.todayEpochDay())
                    add(
                        InvestmentDividendRecord(
                            id = id,
                            householdId = obj.optString("householdId", "FAM_OMNI_LOCAL"),
                            userId = obj.optString("userId", LOCAL_USER_ID),
                            assetId = obj.optString("assetId", ""),
                            ticker = ticker,
                            assetName = obj.optString("assetName", ticker).ifBlank { ticker },
                            assetClass = InvestmentClass.normalizeClass(obj.optString("assetClass", InvestmentClass.ACOES)),
                            dividendType = obj.optString("dividendType", "Dividendo").ifBlank { "Dividendo" },
                            status = DividendStatus.normalize(obj.optString("status", DividendStatus.RECEIVED)),
                            amountPerUnitBrl = obj.optDouble("amountPerUnitBrl", 0.0).coerceAtLeast(0.0),
                            totalAmountBrl = obj.optDouble("totalAmountBrl", 0.0).coerceAtLeast(0.0),
                            exDateEpochDay = obj.optLong("exDateEpochDay", 0L),
                            paymentDateEpochDay = payEpoch,
                            yearMonth = obj.optString("yearMonth", "").ifBlank { DateCalendarUtils.yearMonthFromEpochDay(payEpoch) },
                            destinationMode = DividendDestinationMode.normalize(obj.optString("destinationMode", DividendDestinationMode.BROKERAGE)),
                            linkedAccountId = obj.optString("linkedAccountId", ""),
                            linkedAccountName = obj.optString("linkedAccountName", ""),
                            linkedTransactionId = obj.optString("linkedTransactionId", ""),
                            privacyScope = if (obj.optString("privacyScope") == PrivacyScope.PERSONAL) PrivacyScope.PERSONAL else PrivacyScope.FAMILY,
                            memberId = obj.optString("memberId", ""),
                            memberName = obj.optString("memberName", ""),
                            sourceKind = obj.optString("sourceKind", "MANUAL"),
                            notes = obj.optString("notes", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                    )
                }
            }.sortedWith(compareByDescending<InvestmentDividendRecord> { it.paymentDateEpochDay }.thenByDescending { it.createdAtMillis })
        }.getOrDefault(emptyList())
    }

    private fun saveInvestmentDividends(list: List<InvestmentDividendRecord>) {
        val arr = JSONArray()
        list.forEach { div ->
            arr.put(
                JSONObject().apply {
                    put("id", div.id)
                    put("householdId", div.householdId)
                    put("userId", div.userId)
                    put("assetId", div.assetId)
                    put("ticker", div.ticker)
                    put("assetName", div.assetName)
                    put("assetClass", InvestmentClass.normalizeClass(div.assetClass))
                    put("dividendType", div.dividendType)
                    put("status", DividendStatus.normalize(div.status))
                    put("amountPerUnitBrl", div.amountPerUnitBrl)
                    put("totalAmountBrl", div.totalAmountBrl)
                    put("exDateEpochDay", div.exDateEpochDay)
                    put("paymentDateEpochDay", div.paymentDateEpochDay)
                    put("yearMonth", div.yearMonth)
                    put("destinationMode", DividendDestinationMode.normalize(div.destinationMode))
                    put("linkedAccountId", div.linkedAccountId)
                    put("linkedAccountName", div.linkedAccountName)
                    put("linkedTransactionId", div.linkedTransactionId)
                    put("privacyScope", div.privacyScope)
                    put("memberId", div.memberId)
                    put("memberName", div.memberName)
                    put("sourceKind", div.sourceKind)
                    put("notes", div.notes)
                    put("createdAtMillis", div.createdAtMillis)
                }
            )
        }
        prefs.edit().putString(KEY_DIVIDENDS_JSON, arr.toString()).apply()
    }

    fun saveInvestmentDividend(dividend: InvestmentDividendRecord): InvestmentDividendRecord {
        val cleanId = dividend.id.ifBlank { "div_" + UUID.randomUUID().toString().take(8) }
        val cleanPayEpoch = if (dividend.paymentDateEpochDay > 0L) dividend.paymentDateEpochDay else DateCalendarUtils.todayEpochDay()
        val cleanDiv = dividend.copy(
            id = cleanId,
            householdId = dividend.householdId.ifBlank { _householdFlow.value.householdId },
            userId = dividend.userId.ifBlank { LOCAL_USER_ID },
            ticker = dividend.ticker.trim().uppercase(Locale.ROOT).take(32).ifBlank { "ATIVO" },
            assetName = dividend.assetName.trim().ifBlank { dividend.ticker }.take(120),
            assetClass = InvestmentClass.normalizeClass(dividend.assetClass),
            status = DividendStatus.normalize(dividend.status),
            amountPerUnitBrl = dividend.amountPerUnitBrl.coerceAtLeast(0.0),
            totalAmountBrl = PortfolioMetricsEngine.round2(dividend.totalAmountBrl.coerceAtLeast(0.0)),
            paymentDateEpochDay = cleanPayEpoch,
            yearMonth = dividend.yearMonth.ifBlank { DateCalendarUtils.yearMonthFromEpochDay(cleanPayEpoch) },
            destinationMode = DividendDestinationMode.normalize(dividend.destinationMode),
            privacyScope = if (dividend.privacyScope == PrivacyScope.PERSONAL) PrivacyScope.PERSONAL else PrivacyScope.FAMILY
        )
        val current = _investmentDividendsFlow.value.toMutableList()
        val idx = current.indexOfFirst { it.id == cleanId }
        if (idx >= 0) current[idx] = cleanDiv else current.add(cleanDiv)
        val sorted = current.sortedWith(compareByDescending<InvestmentDividendRecord> { it.paymentDateEpochDay }.thenByDescending { it.createdAtMillis })
        saveInvestmentDividends(sorted)
        _investmentDividendsFlow.value = sorted
        return cleanDiv
    }

    fun deleteInvestmentDividend(dividendId: String) {
        val updated = _investmentDividendsFlow.value.filterNot { it.id == dividendId }
        saveInvestmentDividends(updated)
        _investmentDividendsFlow.value = updated
    }

    fun syncRemoteInvestmentDividends(list: List<InvestmentDividendRecord>) {
        val sorted = list.sortedWith(compareByDescending<InvestmentDividendRecord> { it.paymentDateEpochDay }.thenByDescending { it.createdAtMillis })
        if (sorted == _investmentDividendsFlow.value) return
        saveInvestmentDividends(sorted)
        _investmentDividendsFlow.value = sorted
    }

    /**
     * Substitui o cache local pelos dados reais baixados do Firestore ("Nuvem Primeiro"),
     * garantindo que os widgets da tela inicial e o modo offline reflitam exatamente a família na nuvem.
     */
    fun replaceAllWithCloudPull(
        profile: UserProfile,
        household: Household,
        tasks: List<TaskItem>,
        transactions: List<FinanceTransaction>,
        subscriptions: List<SubscriptionBill>,
        savingsGoals: List<SavingsGoal>,
        loans: List<LoanRecord> = _loansFlow.value,
        priceHistory: List<PriceHistoryEntry> = _priceHistoryFlow.value,
        investments: List<InvestmentAsset> = _investmentsFlow.value,
        investmentDividends: List<InvestmentDividendRecord> = _investmentDividendsFlow.value
    ) {
        val cleanHouseholdId = household.householdId.ifBlank { household.id }.ifBlank { "FAM_OMNI2448" }
        val sanitizedAccounts = household.bankAccounts.map { it.sanitized() }
        saveBankAccounts(sanitizedAccounts)
        saveExtraMembers(household.members)
        prefs.edit()
            .putString(KEY_HOUSEHOLD_ID, cleanHouseholdId)
            .putString(KEY_HOUSEHOLD_NAME, household.name.ifBlank { "Família Omni" })
            .putString(KEY_THEME_MODE, profile.themeMode.ifBlank { "SYSTEM" })
            .putString(KEY_MEMBER_NAME, profile.displayName)
            .putString(KEY_MEMBER_EMAIL, profile.email)
            .putString(KEY_MEMBER_AVATAR_BASE64, profile.avatarBase64)
            .putLong(KEY_MEMBER_COLOR_HEX, profile.memberColorHex)
            .putString(KEY_MEMBER_EMOJI, profile.avatarEmoji)
            .putString(KEY_MEMBER_INITIALS, profile.avatarInitials)
            .putString(KEY_MEMBER_ROLE, profile.memberRole)
            .putFloat(KEY_MEMBER_SPLIT_PCT, profile.defaultSplitPercentage.toFloat())
            .putFloat(KEY_MONTHLY_INCOME, household.monthlyIncomeBrl.toFloat())
            .putInt(KEY_NEEDS_PCT, household.needsPercentage.toInt())
            .putInt(KEY_WANTS_PCT, household.wantsPercentage.toInt())
            .putInt(KEY_SAVINGS_PCT, household.savingsPercentage.toInt())
            .putString(KEY_DEFAULT_SPLIT_MODE, household.defaultSplitMode.ifBlank { SplitMode.EQUAL })
            .putBoolean(KEY_INVITE_OPEN, household.inviteOpen)
            .putBoolean(KEY_USER_EDITED_BUDGET, true)
            .putString(KEY_PREGNANCY_DPP, household.pregnancyDppDate)
            .putString(KEY_PREGNANCY_COMP_MODE, household.pregnancyComparisonMode.ifBlank { "TODOS" })
            .putString(KEY_BABY_NAME, household.babyName)
            .putString(KEY_BABY_GENDER, household.babyGender.ifBlank { "SURPRESA" })
            .putString(KEY_GEMINI_API_KEY, household.geminiApiKey)
            .putString(KEY_PRICE_SEARCH_CITY, household.priceSearchCity.trim().ifBlank { "Rio de Janeiro - RJ" })
            .putString(KEY_CATEGORY_BUDGETS_JSON, serializeDoubleMap(household.categoryBudgetsBrl).toString())
            .putString(KEY_CUSTOM_CATEGORIES_JSON, serializeStringList(household.customCategories).toString())
            .putString(KEY_BROKERAGE_CASH_JSON, serializeDoubleMap(household.brokerageCashByScope).toString())
            .putString(KEY_INVESTMENT_TARGETS_JSON, serializeDoubleMap(household.investmentClassTargets).toString())
            .apply()

        val cleanMural = household.muralItems.filterNot { it.id.startsWith("mural_seed_") }
        OmniBackupAndMigrationManager.saveFamilyMuralItems(appContext, cleanMural, notifyWidgets = false)

        val cleanTasks = tasks.filterNot { it.id.startsWith("task_demo_") }
        val cleanTx = transactions.filterNot { it.id.startsWith("tx_demo_") }
        val cleanSubs = subscriptions.filterNot { it.id.startsWith("sub_demo_") }
        val cleanGoals = savingsGoals.filterNot { it.id.startsWith("goal_demo_") }
        val cleanLoans = loans.sortedWith(compareBy<LoanRecord> { it.isSettled }.thenBy { it.dueDayOfMonth })
        val cleanPrices = priceHistory
            .sortedWith(compareByDescending<PriceHistoryEntry> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            .take(600)
        val cleanInvestments = investments.sortedWith(compareByDescending<InvestmentAsset> { it.currentValueBrl }.thenBy { it.ticker })
        val cleanDividends = investmentDividends.sortedWith(compareByDescending<InvestmentDividendRecord> { it.paymentDateEpochDay }.thenByDescending { it.createdAtMillis })

        saveTasks(cleanTasks)
        saveTransactions(cleanTx)
        saveSubscriptions(cleanSubs)
        saveSavingsGoals(cleanGoals)
        saveLoans(cleanLoans)
        savePriceHistory(cleanPrices)
        saveInvestments(cleanInvestments)
        saveInvestmentDividends(cleanDividends)

        _userProfileFlow.value = loadUserProfile()
        _householdFlow.value = loadHousehold()
        _tasksFlow.value = cleanTasks
        _transactionsFlow.value = cleanTx
        _subscriptionsFlow.value = cleanSubs
        _savingsGoalsFlow.value = cleanGoals
        _loansFlow.value = cleanLoans
        _priceHistoryFlow.value = cleanPrices
        _investmentsFlow.value = cleanInvestments
        _investmentDividendsFlow.value = cleanDividends
        com.example.widget.OmniHomeWidgetProvider.requestUpdate(appContext)
    }

    companion object {
        const val LOCAL_USER_ID = "LOCAL_TEST_USER"
        private const val PREFS_NAME = "aura_local_offline_store"
        private const val KEY_HOUSEHOLD_ID = "household_id"
        private const val KEY_HOUSEHOLD_NAME = "household_name"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_MEMBER_NAME = "member_name"
        private const val KEY_MEMBER_EMAIL = "member_email"
        private const val KEY_MEMBER_AVATAR_BASE64 = "member_avatar_base64"
        private const val KEY_MEMBER_COLOR_HEX = "member_color_hex"
        private const val KEY_MEMBER_EMOJI = "member_emoji"
        private const val KEY_MEMBER_INITIALS = "member_initials"
        private const val KEY_MEMBER_ROLE = "member_role"
        private const val KEY_MEMBER_SPLIT_PCT = "member_split_pct"
        private const val KEY_DEFAULT_SPLIT_MODE = "default_split_mode"
        private const val KEY_MONTHLY_INCOME = "monthly_income"
        private const val KEY_NEEDS_PCT = "needs_pct"
        private const val KEY_WANTS_PCT = "wants_pct"
        private const val KEY_SAVINGS_PCT = "savings_pct"
        private const val KEY_USER_EDITED_BUDGET = "user_edited_budget"
        private const val KEY_FAMILY_MEMBERS_JSON = "family_members_json"
        private const val KEY_BANK_ACCOUNTS_JSON = "bank_accounts_json"
        private const val KEY_TASKS_JSON = "tasks_json"
        private const val KEY_TX_JSON = "tx_json"
        private const val KEY_SUBS_JSON = "subs_json"
        private const val KEY_GOALS_JSON = "goals_json"
        private const val KEY_LOANS_JSON = "loans_json"
        private const val KEY_PRICE_HISTORY_JSON = "price_history_json"
        private const val KEY_INVESTMENTS_JSON = "investments_json"
        private const val KEY_DIVIDENDS_JSON = "dividends_json"
        private const val KEY_BROKERAGE_CASH_JSON = "brokerage_cash_json"
        private const val KEY_INVESTMENT_TARGETS_JSON = "investment_targets_json"
        private const val KEY_CATEGORY_BUDGETS_JSON = "category_budgets_json"
        private const val KEY_CUSTOM_CATEGORIES_JSON = "custom_categories_json"
        private const val KEY_INVITE_OPEN = "household_invite_open"
        private const val KEY_PREGNANCY_DPP = "household_pregnancy_dpp"
        private const val KEY_PREGNANCY_COMP_MODE = "household_pregnancy_comp_mode"
        private const val KEY_BABY_NAME = "household_baby_name"
        private const val KEY_BABY_GENDER = "household_baby_gender"
        private const val KEY_GEMINI_API_KEY = "household_gemini_api_key"
        private const val KEY_PRICE_SEARCH_CITY = "household_price_search_city"
    }
}
