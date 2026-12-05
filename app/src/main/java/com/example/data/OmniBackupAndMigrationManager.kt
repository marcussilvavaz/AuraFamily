package com.example.data

import android.content.Context
import android.net.Uri
import androidx.annotation.Keep
import com.example.BuildConfig
import com.example.R
import com.example.widget.OmniHomeWidgetProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.IgnoreExtraProperties
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.time.LocalDate
import java.util.UUID

object MuralImportanceLevel {
    const val NORMAL = "NORMAL"
    const val IMPORTANTE = "IMPORTANTE"
    const val MUITO_IMPORTANTE = "MUITO_IMPORTANTE"

    val all: List<Pair<String, String>> = listOf(
        NORMAL to "Normal",
        IMPORTANTE to "Importante",
        MUITO_IMPORTANTE to "Muito Importante"
    )

    fun rank(level: String): Int = when (level.uppercase()) {
        MUITO_IMPORTANTE -> 3
        IMPORTANTE -> 2
        else -> 1
    }

    fun weight(level: String): Int = rank(level)

    fun sortWeight(level: String): Int = rank(level)

    fun labelPt(level: String): String = when (level.uppercase()) {
        MUITO_IMPORTANTE -> "Muito Importante"
        IMPORTANTE -> "Importante"
        else -> "Normal"
    }
}

@Keep
@IgnoreExtraProperties
data class FamilyMuralItem(
    val id: String = "mural_" + UUID.randomUUID().toString().take(8),
    val title: String = "",
    val notes: String = "",
    val category: String = ShoppingCategoryCatalog.MERCADO,
    val quantity: String = "1 un",
    val importanceLevel: String = MuralImportanceLevel.NORMAL, // "NORMAL", "IMPORTANTE", "MUITO_IMPORTANTE"
    val dueDateBr: String = "", // DD/MM/AAAA opcional para Recados
    val dueTimeHHmm: String = "", // HH:mm opcional para Recados
    val alarmEnabled: Boolean = false,
    val addedBy: String = "Família",
    val addedByColorHex: Long = 0xFF0E7C5B,
    val checkedBy: String = "",
    val checkedByColorHex: Long = 0L,
    val completed: Boolean = false,
    val pinned: Boolean = false,
    val isNote: Boolean = false,
    val quotedPriceBrl: Double = 0.0,
    val quotedStoreName: String = "",
    val quotedAtEpochMs: Long = 0L,
    val quotedUrl: String = "",
    val paidUnitPriceBrl: Double = 0.0,
    val paidStoreName: String = "",
    val paidAtEpochMs: Long = 0L,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val updatedBy: String = ""
) {
    val done: Boolean
        get() = completed

    val effectiveReferenceUnitPriceBrl: Double
        get() = when {
            paidUnitPriceBrl > 0.0 -> paidUnitPriceBrl
            quotedPriceBrl > 0.0 -> quotedPriceBrl
            else -> 0.0
        }

    val estimatedLineTotalBrl: Double
        get() {
            val unit = effectiveReferenceUnitPriceBrl
            if (unit <= 0.0) return 0.0
            return Math.round(unit * ShoppingCategoryCatalog.estimatedQuantityMultiplier(quantity) * 100.0) / 100.0
        }
}

data class OmniMigrationResult(
    val tasksMerged: Int = 0,
    val transactionsMerged: Int = 0,
    val accountsMerged: Int = 0,
    val healthMerged: Int = 0,
    val diaryMerged: Int = 0,
    val muralMerged: Int = 0
) {
    val totalMerged: Int
        get() = tasksMerged + transactionsMerged + accountsMerged + healthMerged + diaryMerged + muralMerged

    fun toSummaryMessagePt(isRestore: Boolean = false): String {
        val actionWord = if (isRestore) "Restauração concluída" else "Recuperação concluída"
        if (totalMerged == 0) {
            return "$actionWord: todos os seus dados antigos já estão sincronizados na família atual!"
        }
        val parts = mutableListOf<String>()
        if (tasksMerged > 0) parts.add("$tasksMerged tarefa(s)")
        if (transactionsMerged > 0) parts.add("$transactionsMerged lançamento(s)")
        if (accountsMerged > 0) parts.add("$accountsMerged conta(s)")
        if (healthMerged > 0) parts.add("$healthMerged medição(ões) de saúde")
        if (diaryMerged > 0) parts.add("$diaryMerged registro(s) do diário")
        if (muralMerged > 0) parts.add("$muralMerged item(ns) da lista")
        return "$actionWord: ${parts.joinToString(", ")} mesclado(s) com sucesso!"
    }
}

object OmniBackupAndMigrationManager {
    private const val PREFS_MIGRATION = "omni_migration_and_mural_prefs"
    private const val KEY_FAMILY_MURAL_JSON = "family_mural_items_json"
    private const val KEY_AUTO_MIGRATION_V4_DONE_PREFIX = "auto_migration_v4_done_"
    private const val KEY_WIDGET_FINANCE_HIDE_BALANCE = "widget_finance_hide_balance"

    private val _muralItemsFlow = MutableStateFlow<List<FamilyMuralItem>>(emptyList())
    val muralItemsFlow: StateFlow<List<FamilyMuralItem>> = _muralItemsFlow.asStateFlow()

    fun isWidgetFinanceBalanceHidden(context: Context): Boolean {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_MIGRATION, Context.MODE_PRIVATE)
        return prefs.getBoolean(KEY_WIDGET_FINANCE_HIDE_BALANCE, false)
    }

    fun setWidgetFinanceBalanceHidden(context: Context, hidden: Boolean) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_MIGRATION, Context.MODE_PRIVATE)
        prefs.edit().putBoolean(KEY_WIDGET_FINANCE_HIDE_BALANCE, hidden).apply()
        OmniHomeWidgetProvider.requestUpdate(appContext)
    }

    fun toggleWidgetFinanceBalanceHidden(context: Context): Boolean {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_MIGRATION, Context.MODE_PRIVATE)
        val next = !prefs.getBoolean(KEY_WIDGET_FINANCE_HIDE_BALANCE, false)
        prefs.edit().putBoolean(KEY_WIDGET_FINANCE_HIDE_BALANCE, next).apply()
        OmniHomeWidgetProvider.requestUpdate(appContext)
        return next
    }

    private fun sortMuralItems(items: List<FamilyMuralItem>): List<FamilyMuralItem> {
        return items.sortedWith(
            compareBy<FamilyMuralItem> { it.completed }
                .thenByDescending { it.pinned }
                .thenByDescending { MuralImportanceLevel.rank(it.importanceLevel) }
                .thenByDescending { it.updatedAtEpochMs.coerceAtLeast(it.createdAtEpochMs) }
        )
    }

    fun loadFamilyMuralItems(context: Context): List<FamilyMuralItem> = getFamilyMuralItems(context)

    fun getFamilyMuralItems(context: Context): List<FamilyMuralItem> {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_MIGRATION, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_FAMILY_MURAL_JSON, null)
        if (raw.isNullOrBlank()) {
            _muralItemsFlow.value = emptyList()
            return emptyList()
        }
        var hadSeedItems = false
        val parsed = runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("id", "mural_$i")
                    if (id.startsWith("mural_seed_")) {
                        hadSeedItems = true
                        continue
                    }
                    val title = obj.optString("title", "").trim()
                    if (title.isNotEmpty()) {
                        val createdMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis())
                        val rawCat = obj.optString("category", "Mercado").trim()
                        val isNoteFlag = obj.optBoolean("isNote", false) ||
                            rawCat.equals("Recados", ignoreCase = true) ||
                            rawCat.equals("Mural", ignoreCase = true)
                        add(
                            FamilyMuralItem(
                                id = id,
                                title = title,
                                notes = obj.optString("notes", ""),
                                category = when {
                                    isNoteFlag -> "Recados"
                                    else -> ShoppingCategoryCatalog.normalizeCategory(rawCat)
                                },
                                quantity = obj.optString("quantity", "1 un").ifBlank { "1 un" },
                                importanceLevel = obj.optString("importanceLevel", MuralImportanceLevel.NORMAL)
                                    .ifBlank { MuralImportanceLevel.NORMAL },
                                dueDateBr = obj.optString("dueDateBr", ""),
                                dueTimeHHmm = obj.optString("dueTimeHHmm", ""),
                                alarmEnabled = obj.optBoolean("alarmEnabled", false),
                                addedBy = obj.optString("addedBy", "Família"),
                                addedByColorHex = obj.optLong("addedByColorHex", 0xFF0E7C5B),
                                checkedBy = obj.optString("checkedBy", ""),
                                checkedByColorHex = obj.optLong("checkedByColorHex", 0L),
                                completed = obj.optBoolean("completed", false),
                                pinned = obj.optBoolean("pinned", false),
                                isNote = isNoteFlag,
                                quotedPriceBrl = obj.optDouble("quotedPriceBrl", 0.0).takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0,
                                quotedStoreName = obj.optString("quotedStoreName", ""),
                                quotedAtEpochMs = obj.optLong("quotedAtEpochMs", 0L),
                                quotedUrl = obj.optString("quotedUrl", ""),
                                paidUnitPriceBrl = obj.optDouble("paidUnitPriceBrl", 0.0).takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0,
                                paidStoreName = obj.optString("paidStoreName", ""),
                                paidAtEpochMs = obj.optLong("paidAtEpochMs", 0L),
                                createdAtEpochMs = createdMs,
                                updatedAtEpochMs = obj.optLong("updatedAtEpochMs", createdMs),
                                updatedBy = obj.optString("updatedBy", obj.optString("addedBy", "Família"))
                            )
                        )
                    }
                }
            }
        }.getOrElse { emptyList() }
        val sorted = sortMuralItems(parsed)
        if (hadSeedItems) {
            saveFamilyMuralItems(appContext, sorted, notifyWidgets = false)
        }
        _muralItemsFlow.value = sorted
        return sorted
    }

    private fun defaultFamilyMuralItems(): List<FamilyMuralItem> = emptyList()

    fun saveFamilyMuralItems(
        context: Context,
        items: List<FamilyMuralItem>,
        notifyWidgets: Boolean = true
    ) {
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_MIGRATION, Context.MODE_PRIVATE)
        val sorted = sortMuralItems(items)
        val arr = JSONArray()
        sorted.forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("notes", item.notes)
                    put("category", item.category)
                    put("quantity", item.quantity)
                    put("importanceLevel", item.importanceLevel)
                    put("dueDateBr", item.dueDateBr)
                    put("dueTimeHHmm", item.dueTimeHHmm)
                    put("alarmEnabled", item.alarmEnabled)
                    put("addedBy", item.addedBy)
                    put("addedByColorHex", item.addedByColorHex)
                    put("checkedBy", item.checkedBy)
                    put("checkedByColorHex", item.checkedByColorHex)
                    put("completed", item.completed)
                    put("pinned", item.pinned)
                    put("isNote", item.isNote)
                    put("quotedPriceBrl", item.quotedPriceBrl)
                    put("quotedStoreName", item.quotedStoreName)
                    put("quotedAtEpochMs", item.quotedAtEpochMs)
                    put("quotedUrl", item.quotedUrl)
                    put("paidUnitPriceBrl", item.paidUnitPriceBrl)
                    put("paidStoreName", item.paidStoreName)
                    put("paidAtEpochMs", item.paidAtEpochMs)
                    put("createdAtEpochMs", item.createdAtEpochMs)
                    put("updatedAtEpochMs", item.updatedAtEpochMs)
                    put("updatedBy", item.updatedBy)
                }
            )
        }
        prefs.edit().putString(KEY_FAMILY_MURAL_JSON, arr.toString()).apply()
        _muralItemsFlow.value = sorted
        if (notifyWidgets) {
            OmniHomeWidgetProvider.requestUpdate(appContext)
        }
    }

    fun syncMuralItemsFromRemote(context: Context, remoteItems: List<FamilyMuralItem>) {
        val clean = remoteItems.filterNot { it.id.startsWith("mural_seed_") }
        saveFamilyMuralItems(context, clean, notifyWidgets = true)
    }

    fun addFamilyMuralItem(
        context: Context,
        title: String,
        category: String = "Mercado",
        addedBy: String = "Família",
        addedByColorHex: Long = 0xFF0E7C5B,
        notes: String = "",
        pinned: Boolean = false,
        isNote: Boolean = false,
        quantity: String = "1 un",
        importanceLevel: String = MuralImportanceLevel.NORMAL,
        dueDateBr: String = "",
        dueTimeHHmm: String = "",
        alarmEnabled: Boolean = false
    ): FamilyMuralItem? {
        val cleanTitle = title.trim()
        if (cleanTitle.isEmpty()) return null
        val now = System.currentTimeMillis()
        val resolvedCategory = when {
            isNote -> "Recados"
            else -> ShoppingCategoryCatalog.normalizeCategory(category)
        }
        val current = getFamilyMuralItems(context).toMutableList()
        val newItem = FamilyMuralItem(
            id = "mural_" + UUID.randomUUID().toString().take(8),
            title = cleanTitle,
            notes = notes.trim(),
            category = resolvedCategory,
            quantity = quantity.trim().ifBlank { "1 un" },
            importanceLevel = importanceLevel.uppercase().ifBlank { MuralImportanceLevel.NORMAL },
            dueDateBr = dueDateBr.trim(),
            dueTimeHHmm = dueTimeHHmm.trim(),
            alarmEnabled = alarmEnabled,
            addedBy = addedBy.ifBlank { "Família" },
            addedByColorHex = if (addedByColorHex != 0L) addedByColorHex else 0xFF0E7C5B,
            pinned = pinned,
            isNote = isNote,
            completed = false,
            createdAtEpochMs = now,
            updatedAtEpochMs = now,
            updatedBy = addedBy.ifBlank { "Família" }
        )
        current.add(0, newItem)
        val sorted = sortMuralItems(current)
        saveFamilyMuralItems(context, sorted, notifyWidgets = true)
        return newItem
    }

    fun updateFamilyMuralItem(
        context: Context,
        itemId: String,
        updatedBy: String = "Família",
        transform: (FamilyMuralItem) -> FamilyMuralItem
    ): List<FamilyMuralItem> {
        val now = System.currentTimeMillis()
        val current = getFamilyMuralItems(context).map { item ->
            if (item.id == itemId) {
                transform(item).copy(
                    updatedAtEpochMs = now,
                    updatedBy = updatedBy.ifBlank { item.addedBy }
                )
            } else item
        }
        val sorted = sortMuralItems(current)
        saveFamilyMuralItems(context, sorted, notifyWidgets = true)
        return sorted
    }

    fun toggleFamilyMuralItem(
        context: Context,
        itemId: String,
        checkedByName: String = "Família",
        checkedByColorHex: Long = 0xFF0E7C5B
    ): List<FamilyMuralItem> {
        val now = System.currentTimeMillis()
        val current = getFamilyMuralItems(context).map { item ->
            if (item.id == itemId) {
                val nextDone = !item.completed
                item.copy(
                    completed = nextDone,
                    checkedBy = if (nextDone) checkedByName else "",
                    checkedByColorHex = if (nextDone) checkedByColorHex else 0L,
                    updatedAtEpochMs = now,
                    updatedBy = checkedByName.ifBlank { item.addedBy }
                )
            } else item
        }
        val sorted = sortMuralItems(current)
        saveFamilyMuralItems(context, sorted, notifyWidgets = true)
        return sorted
    }

    fun togglePinMuralItem(
        context: Context,
        itemId: String,
        updatedByName: String = "Família"
    ): List<FamilyMuralItem> {
        val now = System.currentTimeMillis()
        val current = getFamilyMuralItems(context).map { item ->
            if (item.id == itemId) {
                item.copy(
                    pinned = !item.pinned,
                    updatedAtEpochMs = now,
                    updatedBy = updatedByName.ifBlank { item.addedBy }
                )
            } else item
        }
        val sorted = sortMuralItems(current)
        saveFamilyMuralItems(context, sorted, notifyWidgets = true)
        return sorted
    }

    fun clearCompletedMuralItems(context: Context, categoryFilter: String? = null): List<FamilyMuralItem> {
        val current = getFamilyMuralItems(context).filterNot { item ->
            item.completed && !item.isNote && (
                categoryFilter.isNullOrBlank() ||
                    categoryFilter == "ALL" ||
                    categoryFilter == "Todos" ||
                    item.category.equals(categoryFilter, ignoreCase = true)
                )
        }
        saveFamilyMuralItems(context, current, notifyWidgets = true)
        return current
    }

    fun deleteFamilyMuralItem(context: Context, itemId: String): List<FamilyMuralItem> {
        val current = getFamilyMuralItems(context).filterNot { it.id == itemId }
        saveFamilyMuralItems(context, current, notifyWidgets = true)
        return current
    }

    /**
     * Runs once automatically on app startup per active householdId to scan legacy local storage
     * and previous Firestore households linked to the user's UID, merging any missing records.
     */
    suspend fun autoRunStartupMigrationIfNeeded(
        context: Context,
        activeHouseholdId: String,
        currentHousehold: Household,
        currentTasks: List<TaskItem>,
        currentTransactions: List<FinanceTransaction>,
        repository: AuraFirestoreRepository,
        healthRepo: HealthRepository,
        diaryRepo: PrivateDiaryRepository
    ): OmniMigrationResult? {
        if (activeHouseholdId.isBlank()) return null
        val appContext = context.applicationContext
        val prefs = appContext.getSharedPreferences(PREFS_MIGRATION, Context.MODE_PRIVATE)
        val flagKey = "$KEY_AUTO_MIGRATION_V4_DONE_PREFIX$activeHouseholdId"
        if (prefs.getBoolean(flagKey, false)) {
            return null
        }
        val result = recoverAndMergeLegacyData(
            context = appContext,
            activeHouseholdId = activeHouseholdId,
            currentHousehold = currentHousehold,
            currentTasks = currentTasks,
            currentTransactions = currentTransactions,
            repository = repository,
            healthRepo = healthRepo,
            diaryRepo = diaryRepo
        )
        prefs.edit().putBoolean(flagKey, true).apply()
        return result
    }

    /**
     * Comprehensive scanner that inspects:
     * 1. All local SharedPreferences files (`aura_*`, `aura_local_offline_store`, `aura_health_module_prefs`, `aura_private_diary_*`)
     * 2. Previous Firestore documents/households linked to the user's UID (`ownerId == uid` or `defaultHouseholdIdForUser(uid)`)
     * 3. Merges tasks, transactions, bank accounts, glucose/BP readings, and diary entries into the active family without duplicates.
     */
    suspend fun recoverAndMergeLegacyData(
        context: Context,
        activeHouseholdId: String,
        currentHousehold: Household,
        currentTasks: List<TaskItem>,
        currentTransactions: List<FinanceTransaction>,
        repository: AuraFirestoreRepository,
        healthRepo: HealthRepository,
        diaryRepo: PrivateDiaryRepository
    ): OmniMigrationResult = withContext(Dispatchers.IO) {
        val appContext = context.applicationContext
        var tasksMerged = 0
        var transactionsMerged = 0
        var accountsMerged = 0
        var healthMerged = 0
        var diaryMerged = 0

        val knownTaskSignatures = currentTasks.map { taskSignature(it.title, it.dateEpochDay, it.isInbox) }.toMutableSet()
        val knownTxSignatures = currentTransactions.map { txSignature(it.title, it.amountBrl, it.dateEpochDay, it.type) }.toMutableSet()
        val knownAccountNames = currentHousehold.bankAccounts.map { it.name.trim().lowercase() }.toMutableSet()

        val recoveredTasks = mutableListOf<TaskItem>()
        val recoveredTransactions = mutableListOf<FinanceTransaction>()
        val recoveredAccounts = mutableListOf<BankAccount>()
        val recoveredGlucose = mutableListOf<GlucoseRecord>()
        val recoveredBp = mutableListOf<BloodPressureRecord>()
        val recoveredInsulin = mutableListOf<InsulinRecord>()
        val recoveredDiaryEntries = mutableListOf<PrivateDiaryEntry>()
        val recoveredSupportLetters = mutableListOf<SupportLetterRecord>()

        // 1. Scan all SharedPreferences files in shared_prefs directory with "aura_" or "omni_" prefix
        val sharedPrefsDir = File(appContext.applicationInfo.dataDir, "shared_prefs")
        val prefFiles = sharedPrefsDir.listFiles { file ->
            file.isFile && file.name.endsWith(".xml") &&
                (file.name.startsWith("aura_") || file.name.startsWith("omni_") || file.name.contains("health") || file.name.contains("diary"))
        }?.map { it.name.removeSuffix(".xml") }
            ?: listOf(
                "aura_local_offline_store",
                "aura_health_module_prefs",
                "aura_private_diary_LOCAL_TEST_USER",
                "aura_customization_prefs"
            )

        for (prefName in prefFiles.distinct()) {
            runCatching {
                val sp = appContext.getSharedPreferences(prefName, Context.MODE_PRIVATE)
                val allEntries = sp.all

                // Check for tasks_json
                (allEntries["tasks_json"] as? String)?.takeIf { it.isNotBlank() }?.let { rawTasks ->
                    recoveredTasks.addAll(parseTasksFromJsonArray(JSONArray(rawTasks)))
                }

                // Check for tx_json
                (allEntries["tx_json"] as? String)?.takeIf { it.isNotBlank() }?.let { rawTxs ->
                    recoveredTransactions.addAll(parseTransactionsFromJsonArray(JSONArray(rawTxs)))
                }

                // Check for bank_accounts_json
                (allEntries["bank_accounts_json"] as? String)?.takeIf { it.isNotBlank() }?.let { rawAccs ->
                    recoveredAccounts.addAll(parseBankAccountsFromJsonArray(JSONArray(rawAccs)))
                }

                // Check for health_module_state_json
                (allEntries["health_module_state_json"] as? String)?.takeIf { it.isNotBlank() }?.let { rawHealth ->
                    val root = JSONObject(rawHealth)
                    root.optJSONArray("glucoseRecords")?.let { arr ->
                        recoveredGlucose.addAll(parseGlucoseFromJsonArray(arr))
                    }
                    root.optJSONArray("bloodPressureRecords")?.let { arr ->
                        recoveredBp.addAll(parseBpFromJsonArray(arr))
                    }
                    root.optJSONArray("insulinRecords")?.let { arr ->
                        recoveredInsulin.addAll(parseInsulinFromJsonArray(arr))
                    }
                }

                // Check for private_diary_state_json
                (allEntries["private_diary_state_json"] as? String)?.takeIf { it.isNotBlank() }?.let { rawDiary ->
                    val root = JSONObject(rawDiary)
                    root.optJSONArray("entries")?.let { arr ->
                        recoveredDiaryEntries.addAll(parseDiaryEntriesFromJsonArray(arr))
                    }
                    root.optJSONArray("savedSupportLetters")?.let { arr ->
                        recoveredSupportLetters.addAll(parseSupportLettersFromJsonArray(arr))
                    }
                }
            }
        }

        // 2. If authenticated with Google in Firestore, also scan previous households linked to this user's UID
        val authUser = runCatching { FirebaseAuth.getInstance().currentUser }.getOrNull()
        val db = runCatching {
            FirebaseFirestore.getInstance(appContext.getString(R.string.firestore_database_id))
        }.getOrNull()

        if (authUser != null && db != null) {
            val uid = authUser.uid
            val candidateHouseholdIds = mutableSetOf<String>()
            val defaultUidHouseId = repository.defaultHouseholdIdForUser(uid)
            if (defaultUidHouseId != activeHouseholdId) {
                candidateHouseholdIds.add(defaultUidHouseId)
            }

            // Query households where ownerId == uid
            runCatching {
                val ownedSnap = db.collection("households")
                    .whereEqualTo("ownerId", uid)
                    .get()
                    .await()
                ownedSnap.documents.forEach { doc ->
                    if (doc.id != activeHouseholdId) {
                        candidateHouseholdIds.add(doc.id)
                    }
                }
            }

            // Query households where memberUids contains uid
            runCatching {
                val memberSnap = db.collection("households")
                    .whereArrayContains("memberUids", uid)
                    .get()
                    .await()
                memberSnap.documents.forEach { doc ->
                    if (doc.id != activeHouseholdId) {
                        candidateHouseholdIds.add(doc.id)
                    }
                }
            }

            for (oldHouseId in candidateHouseholdIds) {
                // Pull tasks from old household
                runCatching {
                    val tasksSnap = db.collection("households")
                        .document(oldHouseId)
                        .collection("tasks")
                        .get()
                        .await()
                    tasksSnap.documents.forEach { doc ->
                        val base = doc.toObject(TaskItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        if (base != null) {
                            recoveredTasks.add(
                                base.copy(
                                    id = doc.id,
                                    isInbox = doc.getBoolean("isInbox") ?: doc.getBoolean("inbox") ?: base.isInbox,
                                    isEssential = doc.getBoolean("isEssential") ?: doc.getBoolean("essential") ?: base.isEssential
                                )
                            )
                        }
                    }
                }
                // Pull transactions from old household
                runCatching {
                    val txSnap = db.collection("households")
                        .document(oldHouseId)
                        .collection("transactions")
                        .get()
                        .await()
                    txSnap.documents.forEach { doc ->
                        val base = doc.toObject(FinanceTransaction::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        if (base != null) {
                            recoveredTransactions.add(
                                base.copy(
                                    id = doc.id,
                                    isRecurring = doc.getBoolean("isRecurring") ?: doc.getBoolean("recurring") ?: base.isRecurring,
                                    isCreditCard = doc.getBoolean("isCreditCard") ?: doc.getBoolean("creditCard") ?: base.isCreditCard,
                                    isPaid = doc.getBoolean("isPaid") ?: doc.getBoolean("paid") ?: base.isPaid
                                )
                            )
                        }
                    }
                }
            }

            // Also check /users/{uid}/private_diary in Firestore
            runCatching {
                val diarySnap = db.collection("users")
                    .document(uid)
                    .collection("private_diary")
                    .get()
                    .await()
                diarySnap.documents.forEach { doc ->
                    val freeText = doc.getString("freeText").orEmpty()
                    if (freeText.isNotBlank()) {
                        val tags = (doc.get("symptomTags") as? List<*>)?.mapNotNull { it?.toString() }.orEmpty()
                        recoveredDiaryEntries.add(
                            PrivateDiaryEntry(
                                id = doc.id,
                                userId = uid,
                                dateIso = doc.getString("dateIso") ?: LocalDate.now().toString(),
                                epochDay = doc.getLong("epochDay") ?: LocalDate.now().toEpochDay(),
                                hour = (doc.getLong("hour") ?: 9L).toInt(),
                                minute = (doc.getLong("minute") ?: 0L).toInt(),
                                moodId = doc.getString("moodId") ?: "CALM",
                                symptomTags = tags,
                                freeText = freeText,
                                createdAtEpochMs = doc.getLong("createdAtEpochMs") ?: System.currentTimeMillis()
                            )
                        )
                    }
                }
            }
        }

        // 3. Merge recovered Health records (glucose, blood pressure & insulin)
        if (recoveredGlucose.isNotEmpty() || recoveredBp.isNotEmpty() || recoveredInsulin.isNotEmpty()) {
            healthMerged += healthRepo.mergeImportedHealthRecords(
                importedGlucose = recoveredGlucose,
                importedBp = recoveredBp,
                importedInsulin = recoveredInsulin
            )
        }

        // 4. Merge recovered Diary entries & support letters
        if (recoveredDiaryEntries.isNotEmpty() || recoveredSupportLetters.isNotEmpty()) {
            diaryMerged += diaryRepo.mergeImportedDiaryEntries(
                importedEntries = recoveredDiaryEntries,
                importedLetters = recoveredSupportLetters
            )
        }

        // 5. Merge recovered Bank Accounts into active household
        var workingHousehold = currentHousehold
        for (acc in recoveredAccounts) {
            val cleanNameKey = acc.name.trim().lowercase()
            if (cleanNameKey.isNotEmpty() && cleanNameKey !in knownAccountNames) {
                knownAccountNames.add(cleanNameKey)
                repository.saveBankAccount(
                    householdId = activeHouseholdId,
                    currentHousehold = workingHousehold,
                    account = acc
                )
                workingHousehold = workingHousehold.copy(
                    bankAccounts = workingHousehold.bankAccounts + acc
                )
                accountsMerged++
            }
        }

        // 6. Merge recovered Tasks into active household (avoiding duplicates by title + dateEpochDay + isInbox)
        for (task in recoveredTasks) {
            val sig = taskSignature(task.title, task.dateEpochDay, task.isInbox)
            if (task.title.isNotBlank() && sig !in knownTaskSignatures) {
                knownTaskSignatures.add(sig)
                val addRes = repository.addTask(
                    householdId = activeHouseholdId,
                    title = task.title,
                    notes = task.notes,
                    location = task.location,
                    category = task.category,
                    priority = task.priority,
                    dateEpochDay = task.dateEpochDay,
                    endDateEpochDay = task.endDateEpochDay,
                    alarmHour = task.alarmHour.toInt(),
                    alarmMinute = task.alarmMinute.toInt(),
                    alarmEnabled = task.alarmEnabled,
                    privacyScope = task.privacyScope,
                    assignedMemberId = task.assignedMemberId,
                    assignedMemberName = task.assignedMemberName,
                    assignedMemberColorHex = task.assignedMemberColorHex,
                    assignedMemberEmoji = task.assignedMemberEmoji,
                    createdByName = task.createdByName,
                    createdByColorHex = task.createdByColorHex,
                    estimatedCostBrl = task.estimatedCostBrl,
                    autoCreateExpenseOnComplete = task.autoCreateExpenseOnComplete,
                    isEssential = task.isEssential,
                    isInbox = task.isInbox,
                    durationMinutes = task.durationMinutes,
                    iconEmoji = task.iconEmoji,
                    taskColorHex = task.taskColorHex,
                    recurrence = task.recurrence,
                    recurrenceWeekdays = task.recurrenceWeekdays,
                    subtasks = task.subtasks,
                    ringtoneCategory = task.ringtoneCategory
                )
                if (addRes.isSuccess) {
                    tasksMerged++
                }
            }
        }

        // 7. Merge recovered Financial Transactions into active household
        for (tx in recoveredTransactions) {
            val sig = txSignature(tx.title, tx.amountBrl, tx.dateEpochDay, tx.type)
            if (tx.title.isNotBlank() && tx.amountBrl > 0.0 && sig !in knownTxSignatures) {
                knownTxSignatures.add(sig)
                val addRes = repository.addTransaction(
                    householdId = activeHouseholdId,
                    title = tx.title,
                    amountOriginal = tx.amountBrl,
                    currency = "BRL",
                    exchangeRateToBrl = 1.0,
                    type = tx.type,
                    budgetBucket = tx.budgetBucket,
                    category = tx.category,
                    dateEpochDay = tx.dateEpochDay,
                    privacyScope = tx.privacyScope,
                    responsibleMemberId = tx.responsibleMemberId,
                    responsibleMemberName = tx.responsibleMemberName,
                    responsibleMemberColorHex = tx.responsibleMemberColorHex,
                    responsibleMemberEmoji = tx.responsibleMemberEmoji,
                    splitMode = tx.splitMode,
                    splitShares = tx.splitShares,
                    accountId = tx.accountId,
                    accountName = tx.accountName,
                    isRecurring = tx.isRecurring,
                    isCreditCard = tx.isCreditCard,
                    installmentCount = 1,
                    isPaid = tx.isPaid,
                    digitableLine = tx.digitableLine,
                    pixCode = tx.pixCode
                )
                if (addRes.isSuccess) {
                    transactionsMerged++
                }
            }
        }

        OmniHomeWidgetProvider.requestUpdate(appContext)

        OmniMigrationResult(
            tasksMerged = tasksMerged,
            transactionsMerged = transactionsMerged,
            accountsMerged = accountsMerged,
            healthMerged = healthMerged,
            diaryMerged = diaryMerged
        )
    }

    /**
     * Builds a complete 1-Tap Backup JSON string with all Family, Agenda, Finance, Health, Diary, and Mural data.
     */
    fun exportFullBackupJson(
        context: Context,
        household: Household,
        tasks: List<TaskItem>,
        transactions: List<FinanceTransaction>,
        subscriptions: List<SubscriptionBill>,
        savingsGoals: List<SavingsGoal>,
        healthState: HealthModuleState,
        diaryState: PrivateDiaryState,
        loans: List<LoanRecord> = LocalOfflineStore(context).loansFlow.value
    ): String {
        val root = JSONObject()
        root.put("backupFormatVersion", 1)
        root.put("appName", "Omni")
        root.put("appVersionName", BuildConfig.VERSION_NAME)
        root.put("exportedAtEpochMs", System.currentTimeMillis())
        root.put("householdId", household.id)
        root.put("householdName", household.name)
        root.put("pregnancyDppDate", household.pregnancyDppDate)
        root.put("pregnancyComparisonMode", household.pregnancyComparisonMode)
        root.put("babyName", household.babyName)
        root.put("babyGender", household.babyGender)

        val brokerageCashObj = JSONObject()
        household.brokerageCashByScope.forEach { (k, v) -> brokerageCashObj.put(k, v) }
        root.put("brokerageCashByScope", brokerageCashObj)

        val targetsObj = JSONObject()
        household.investmentClassTargets.forEach { (k, v) -> targetsObj.put(k, v) }
        root.put("investmentClassTargets", targetsObj)

        // Family Members
        val membersArr = JSONArray()
        household.membersWithAssignedColors().forEach { m ->
            membersArr.put(
                JSONObject().apply {
                    put("userId", m.userId)
                    put("displayName", m.displayName)
                    put("colorHex", m.colorHex)
                    put("avatarEmoji", m.avatarEmoji)
                    put("role", m.role)
                }
            )
        }
        root.put("familyMembers", membersArr)

        // Bank Accounts
        val accountsArr = JSONArray()
        household.bankAccounts.forEach { acc ->
            accountsArr.put(
                JSONObject().apply {
                    put("id", acc.id)
                    put("name", acc.name)
                    put("institution", acc.institution)
                    put("initialBalanceBrl", acc.initialBalanceBrl)
                    put("colorHex", acc.colorHex)
                    put("iconEmoji", acc.iconEmoji)
                    put("emoji", acc.emoji)
                    put("creditLimitBrl", acc.creditLimitBrl)
                    put("closingDay", acc.closingDay)
                    put("dueDay", acc.dueDay)
                    put("limitAlertThresholdPercent", acc.limitAlertThresholdPercent)
                    put("closingDueAlarmEnabled", acc.closingDueAlarmEnabled)
                    put("privacyScope", acc.privacyScope)
                    put("ownerUserId", acc.ownerUserId)
                }
            )
        }
        root.put("bankAccounts", accountsArr)

        // Tasks
        val tasksArr = JSONArray()
        tasks.forEach { t ->
            tasksArr.put(
                JSONObject().apply {
                    put("id", t.id)
                    put("title", t.title)
                    put("notes", t.notes)
                    put("location", t.location)
                    put("category", t.category)
                    put("priority", t.priority)
                    put("isEssential", t.isEssential)
                    put("dateEpochDay", t.dateEpochDay)
                    put("endDateEpochDay", t.endDateEpochDay)
                    put("alarmHour", t.alarmHour)
                    put("alarmMinute", t.alarmMinute)
                    put("alarmEnabled", t.alarmEnabled)
                    put("completed", t.completed)
                    put("isInbox", t.isInbox)
                    put("durationMinutes", t.durationMinutes)
                    put("iconEmoji", t.iconEmoji)
                    put("taskColorHex", t.taskColorHex)
                    put("recurrence", t.recurrence)
                    put("privacyScope", t.privacyScope)
                    put("assignedMemberId", t.assignedMemberId)
                    put("assignedMemberName", t.assignedMemberName)
                    put("assignedMemberColorHex", t.assignedMemberColorHex)
                    put("assignedMemberEmoji", t.assignedMemberEmoji)
                    put("estimatedCostBrl", t.estimatedCostBrl)
                    put("autoCreateExpenseOnComplete", t.autoCreateExpenseOnComplete)
                    put("ringtoneCategory", t.ringtoneCategory)
                    val weekdaysArr = JSONArray()
                    t.recurrenceWeekdays.forEach { weekdaysArr.put(it) }
                    put("recurrenceWeekdays", weekdaysArr)
                    val subtasksArr = JSONArray()
                    t.subtasks.forEach { st ->
                        subtasksArr.put(
                            JSONObject().apply {
                                put("id", st.id)
                                put("title", st.title)
                                put("done", st.done)
                            }
                        )
                    }
                    put("subtasks", subtasksArr)
                }
            )
        }
        root.put("tasks", tasksArr)

        // Transactions
        val txArr = JSONArray()
        transactions.forEach { tx ->
            txArr.put(
                JSONObject().apply {
                    put("id", tx.id)
                    put("title", tx.title)
                    put("amountOriginal", tx.amountOriginal)
                    put("currency", tx.currency)
                    put("exchangeRateToBrl", tx.exchangeRateToBrl)
                    put("amountBrl", tx.amountBrl)
                    put("type", tx.type)
                    put("category", tx.category)
                    put("budgetBucket", tx.budgetBucket)
                    put("isRecurring", tx.isRecurring)
                    put("dateEpochDay", tx.dateEpochDay)
                    put("yearMonth", tx.yearMonth)
                    put("privacyScope", tx.privacyScope)
                    put("responsibleMemberId", tx.responsibleMemberId)
                    put("responsibleMemberName", tx.responsibleMemberName)
                    put("responsibleMemberColorHex", tx.responsibleMemberColorHex)
                    put("responsibleMemberEmoji", tx.responsibleMemberEmoji)
                    put("accountId", tx.accountId)
                    put("accountName", tx.accountName)
                    put("destinationAccountId", tx.destinationAccountId)
                    put("destinationAccountName", tx.destinationAccountName)
                    put("paymentMethod", tx.paymentMethod)
                    put("digitableLine", tx.digitableLine)
                    put("pixCode", tx.pixCode)
                    put("isCreditCard", tx.isCreditCard)
                    put("installmentIndex", tx.installmentIndex)
                    put("installmentCount", tx.installmentCount)
                    put("parentTransactionId", tx.parentTransactionId)
                    put("isPaid", tx.isPaid)
                }
            )
        }
        root.put("transactions", txArr)

        // Subscriptions
        val subsArr = JSONArray()
        subscriptions.forEach { s ->
            subsArr.put(
                JSONObject().apply {
                    put("id", s.id)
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
                    put("responsibleMemberId", s.responsibleMemberId)
                    put("responsibleMemberName", s.responsibleMemberName)
                    put("responsibleMemberColorHex", s.responsibleMemberColorHex)
                    put("responsibleMemberEmoji", s.responsibleMemberEmoji)
                    put("syncDueDayToCalendar", s.syncDueDayToCalendar)
                    put("ringtoneCategory", s.ringtoneCategory)
                    put("digitableLine", s.digitableLine)
                    put("pixCode", s.pixCode)
                }
            )
        }
        root.put("subscriptions", subsArr)

        // Savings Goals
        val goalsArr = JSONArray()
        savingsGoals.forEach { g ->
            goalsArr.put(
                JSONObject().apply {
                    put("id", g.id)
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
                }
            )
        }
        root.put("savingsGoals", goalsArr)

        // Loans & Financiamentos
        val loansArr = JSONArray()
        loans.forEach { loan ->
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
            loansArr.put(
                JSONObject().apply {
                    put("id", loan.id)
                    put("householdId", loan.householdId)
                    put("title", loan.title)
                    put("counterpartyName", loan.counterpartyName)
                    put("type", loan.type)
                    put("principalAmountBrl", loan.effectiveRequestedAmountBrl)
                    put("requestedAmountBrl", loan.effectiveRequestedAmountBrl)
                    put("requestedAmount", loan.effectiveRequestedAmountBrl)
                    put("totalFinalAmountBrl", loan.effectiveTotalBrl)
                    put("totalAmount", loan.effectiveTotalBrl)
                    put("installmentCount", loan.effectiveInstallmentCount)
                    put("totalInstallments", loan.effectiveInstallmentCount)
                    put("installmentAmountBrl", loan.installmentAmountBrl.coerceAtLeast(0.0))
                    put("installmentAmount", loan.installmentAmountBrl.coerceAtLeast(0.0))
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
        root.put("loans", loansArr)

        // Health: Glucose & Blood Pressure
        val glucoseArr = JSONArray()
        healthState.glucoseRecords.forEach { rec ->
            glucoseArr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("valueMgDl", rec.valueMgDl)
                    put("slot", rec.slot)
                    put("dateIso", rec.dateIso)
                    put("dateEpochDay", rec.dateEpochDay)
                    put("timeHHmm", rec.timeHHmm)
                    put("notes", rec.notes)
                    put("privacyScope", rec.privacyScope)
                    put("timestampMillis", rec.createdAtMillis)
                    put("createdAtMillis", rec.createdAtMillis)
                    put("memberId", rec.memberId)
                    put("memberName", rec.memberName)
                }
            )
        }
        root.put("glucoseRecords", glucoseArr)

        val bpArr = JSONArray()
        healthState.bloodPressureRecords.forEach { rec ->
            bpArr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("systolic", rec.systolic)
                    put("diastolic", rec.diastolic)
                    put("heartRateBpm", rec.pulseBpm)
                    put("pulseBpm", rec.pulseBpm)
                    put("dateIso", rec.dateIso)
                    put("dateEpochDay", rec.dateEpochDay)
                    put("timeHHmm", rec.timeHHmm)
                    put("notes", rec.notes)
                    put("privacyScope", rec.privacyScope)
                    put("timestampMillis", rec.createdAtMillis)
                    put("createdAtMillis", rec.createdAtMillis)
                    put("memberId", rec.memberId)
                    put("memberName", rec.memberName)
                }
            )
        }
        root.put("bloodPressureRecords", bpArr)

        val insulinArr = JSONArray()
        healthState.insulinRecords.forEach { rec ->
            insulinArr.put(
                JSONObject().apply {
                    put("id", rec.id)
                    put("dateIso", rec.dateIso)
                    put("dateEpochDay", rec.dateEpochDay)
                    put("timeHHmm", rec.timeHHmm)
                    put("timeFormatted", rec.timeFormatted)
                    put("insulinType", rec.insulinType)
                    put("doseUnits", rec.doseUnits)
                    put("units", rec.units)
                    put("site", rec.site)
                    put("injectionSite", rec.injectionSite)
                    put("memberId", rec.memberId)
                    put("memberName", rec.memberName)
                    put("notes", rec.notes)
                    put("createdAtMillis", rec.createdAtMillis)
                    put("timestampEpochMillis", rec.timestampEpochMillis)
                }
            )
        }
        root.put("insulinRecords", insulinArr)

        val insulinConfigsArr = JSONArray()
        healthState.insulinConfigs.forEach { cfg ->
            insulinConfigsArr.put(
                JSONObject().apply {
                    put("id", cfg.id)
                    put("insulinType", cfg.insulinType)
                    put("defaultDoseUnits", cfg.defaultDoseUnits)
                    put("fixedTimeHHmm", cfg.fixedTimeHHmm)
                    put("alarmEnabled", cfg.alarmEnabled)
                    put("memberId", cfg.memberId)
                    put("memberName", cfg.memberName)
                }
            )
        }
        root.put("insulinConfigs", insulinConfigsArr)

        // Health Extras: Doctor Questions, Trackers, Pregnancy Checklist & Notes
        val doctorQuestionsArr = JSONArray()
        healthState.doctorQuestions.forEach { dq ->
            doctorQuestionsArr.put(
                JSONObject().apply {
                    put("id", dq.id)
                    put("questionText", dq.questionText)
                    put("specialtyOrDoctor", dq.specialtyOrDoctor)
                    put("memberId", dq.memberId)
                    put("memberName", dq.memberName)
                    put("dateIso", dq.dateIso)
                    put("answeredInConsultation", dq.answeredInConsultation)
                    put("answerNotes", dq.answerNotes)
                    put("createdAtMillis", dq.createdAtMillis)
                }
            )
        }
        root.put("doctorQuestions", doctorQuestionsArr)

        val trackersArr = JSONArray()
        healthState.trackers.forEach { tr ->
            trackersArr.put(
                JSONObject().apply {
                    put("id", tr.id)
                    put("title", tr.title)
                    put("emoji", tr.emoji)
                    put("unit", tr.unit)
                    put("targetValue", tr.targetValue)
                    put("stepValue", tr.stepValue)
                    put("colorHex", tr.colorHex)
                    put("privacyScope", tr.privacyScope)
                }
            )
        }
        root.put("trackers", trackersArr)

        val trackerProgressObj = JSONObject()
        healthState.trackerProgressByDate.forEach { (dateIso, dayMap) ->
            val dayObj = JSONObject()
            dayMap.forEach { (habitId, value) -> dayObj.put(habitId, value) }
            trackerProgressObj.put(dateIso, dayObj)
        }
        root.put("trackerProgressByDate", trackerProgressObj)

        val pregChecklistArr = JSONArray()
        healthState.pregnancyChecklist.forEach { item ->
            pregChecklistArr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("trimester", item.trimester)
                    put("recommendedWeek", item.recommendedWeek)
                    put("completed", item.completed)
                    put("notes", item.notes)
                    put("suggestedFinanceCategory", item.suggestedFinanceCategory)
                    put("estimatedCostBrl", item.estimatedCostBrl)
                }
            )
        }
        root.put("pregnancyChecklist", pregChecklistArr)

        val pregNotesArr = JSONArray()
        healthState.pregnancyNotesLog.forEach { pregNotesArr.put(it) }
        root.put("pregnancyNotesLog", pregNotesArr)

        // Baby Vaccines
        val babyVaccinesArr = JSONArray()
        healthState.babyVaccines.forEach { bv ->
            babyVaccinesArr.put(
                JSONObject().apply {
                    put("id", bv.id)
                    put("householdId", bv.householdId)
                    put("userId", bv.userId)
                    put("name", bv.name)
                    put("protectionInfo", bv.protectionInfo)
                    put("doseLabel", bv.doseLabel)
                    put("recommendedAgeLabel", bv.recommendedAgeLabel)
                    put("recommendedAgeMonths", bv.recommendedAgeMonths)
                    put("expectedEpochDay", bv.expectedEpochDay)
                    put("expectedDateBr", bv.expectedDateBr)
                    put("status", bv.status)
                    put("actionDateEpochDay", bv.actionDateEpochDay)
                    put("actionDateBr", bv.actionDateBr)
                    put("linkedTaskId", bv.linkedTaskId)
                    put("isPediatricianExtra", bv.isPediatricianExtra)
                    put("notes", bv.notes)
                    put("memberId", bv.memberId)
                    put("memberName", bv.memberName)
                    put("createdAtMillis", bv.createdAtMillis)
                }
            )
        }
        root.put("babyVaccines", babyVaccinesArr)

        // Medical Documents (structured metadata without Base64 page bloat)
        val medDocsArr = JSONArray()
        runCatching {
            MedicalDocumentsRepository.getInstance(context).documentsFlow.value.forEach { doc ->
                medDocsArr.put(MedicalDocumentsRepository.recordToJson(doc))
            }
        }
        root.put("healthDocuments", medDocsArr)

        // Private Diary & Letters
        val diaryArr = JSONArray()
        diaryState.entries.forEach { entry ->
            diaryArr.put(
                JSONObject().apply {
                    put("id", entry.id)
                    put("userId", entry.userId)
                    put("dateIso", entry.dateIso)
                    put("epochDay", entry.epochDay)
                    put("hour", entry.hour)
                    put("minute", entry.minute)
                    put("moodId", entry.moodId)
                    val tagsArr = JSONArray()
                    entry.symptomTags.forEach { tagsArr.put(it) }
                    put("symptomTags", tagsArr)
                    put("freeText", entry.freeText)
                    put("createdAtEpochMs", entry.createdAtEpochMs)
                }
            )
        }
        root.put("diaryEntries", diaryArr)

        val supportLettersArr = JSONArray()
        diaryState.savedSupportLetters.forEach { letter ->
            supportLettersArr.put(
                JSONObject().apply {
                    put("id", letter.id)
                    put("userId", letter.userId)
                    put("dateIso", letter.dateIso)
                    put("timeFormatted", letter.timeFormatted)
                    put("title", letter.title)
                    put("content", letter.content)
                    put("moodSummaryUsed", letter.moodSummaryUsed)
                    put("generatedViaCloudAi", letter.generatedViaCloudAi)
                    put("createdAtEpochMs", letter.createdAtEpochMs)
                }
            )
        }
        root.put("supportLetters", supportLettersArr)

        val diaryLettersArr = JSONArray()
        diaryState.diaryLetters.forEach { letter ->
            diaryLettersArr.put(
                JSONObject().apply {
                    put("id", letter.id)
                    put("authorUserId", letter.authorUserId)
                    put("authorName", letter.authorName)
                    put("recipientLabel", letter.recipientLabel)
                    put("dateIso", letter.dateIso)
                    put("timeFormatted", letter.timeFormatted)
                    put("title", letter.title)
                    put("content", letter.content)
                    put("sharedWithFamily", letter.sharedWithFamily)
                    put("createdAtEpochMs", letter.createdAtEpochMs)
                }
            )
        }
        root.put("diaryLetters", diaryLettersArr)

        // Family Mural & Shopping List
        val muralArr = JSONArray()
        getFamilyMuralItems(context).forEach { item ->
            muralArr.put(
                JSONObject().apply {
                    put("id", item.id)
                    put("title", item.title)
                    put("notes", item.notes)
                    put("category", item.category)
                    put("quantity", item.quantity)
                    put("importanceLevel", item.importanceLevel)
                    put("dueDateBr", item.dueDateBr)
                    put("dueTimeHHmm", item.dueTimeHHmm)
                    put("alarmEnabled", item.alarmEnabled)
                    put("addedBy", item.addedBy)
                    put("addedByColorHex", item.addedByColorHex)
                    put("checkedBy", item.checkedBy)
                    put("checkedByColorHex", item.checkedByColorHex)
                    put("completed", item.completed)
                    put("pinned", item.pinned)
                    put("isNote", item.isNote)
                    put("quotedPriceBrl", item.quotedPriceBrl)
                    put("quotedStoreName", item.quotedStoreName)
                    put("quotedAtEpochMs", item.quotedAtEpochMs)
                    put("quotedUrl", item.quotedUrl)
                    put("paidUnitPriceBrl", item.paidUnitPriceBrl)
                    put("paidStoreName", item.paidStoreName)
                    put("paidAtEpochMs", item.paidAtEpochMs)
                    put("createdAtEpochMs", item.createdAtEpochMs)
                    put("updatedAtEpochMs", item.updatedAtEpochMs)
                    put("updatedBy", item.updatedBy)
                }
            )
        }
        root.put("familyMuralItems", muralArr)

        // Price History Memory
        val priceHistoryArr = JSONArray()
        runCatching {
            LocalOfflineStore(context).priceHistoryFlow.value.forEach { ph ->
                priceHistoryArr.put(
                    JSONObject().apply {
                        put("id", ph.id)
                        put("householdId", ph.householdId)
                        put("userId", ph.userId)
                        put("normalizedProduct", ph.normalizedProduct)
                        put("productName", ph.productName)
                        put("unitPriceBrl", ph.unitPriceBrl)
                        put("storeName", ph.storeName)
                        put("dateEpochDay", ph.dateEpochDay)
                        put("dateBr", ph.dateBr)
                        put("createdAtMillis", ph.createdAtMillis)
                    }
                )
            }
        }
        root.put("priceHistory", priceHistoryArr)

        // Investments & Dividends
        val localStoreForBackup = LocalOfflineStore(context)
        val investmentsArr = JSONArray()
        localStoreForBackup.investmentsFlow.value.forEach { asset ->
            investmentsArr.put(
                JSONObject().apply {
                    put("id", asset.id)
                    put("householdId", asset.householdId)
                    put("userId", asset.userId)
                    put("ticker", asset.ticker)
                    put("name", asset.name)
                    put("assetClass", asset.assetClass)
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
        root.put("investments", investmentsArr)

        val dividendsArr = JSONArray()
        localStoreForBackup.investmentDividendsFlow.value.forEach { div ->
            dividendsArr.put(
                JSONObject().apply {
                    put("id", div.id)
                    put("householdId", div.householdId)
                    put("userId", div.userId)
                    put("assetId", div.assetId)
                    put("ticker", div.ticker)
                    put("assetName", div.assetName)
                    put("assetClass", div.assetClass)
                    put("dividendType", div.dividendType)
                    put("status", div.status)
                    put("amountPerUnitBrl", div.amountPerUnitBrl)
                    put("totalAmountBrl", div.totalAmountBrl)
                    put("exDateEpochDay", div.exDateEpochDay)
                    put("paymentDateEpochDay", div.paymentDateEpochDay)
                    put("yearMonth", div.yearMonth)
                    put("destinationMode", div.destinationMode)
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
        root.put("investmentDividends", dividendsArr)

        return root.toString(2)
    }

    suspend fun writeBackupToUri(
        context: Context,
        targetUri: Uri,
        jsonContent: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val out = context.contentResolver.openOutputStream(targetUri)
                ?: throw IllegalStateException("Não foi possível abrir o arquivo para gravação.")
            out.use { stream ->
                stream.write(jsonContent.toByteArray(Charsets.UTF_8))
                stream.flush()
            }
        }
    }

    suspend fun restoreBackupFromUri(
        context: Context,
        sourceUri: Uri,
        activeHouseholdId: String,
        currentHousehold: Household,
        currentTasks: List<TaskItem>,
        currentTransactions: List<FinanceTransaction>,
        repository: AuraFirestoreRepository,
        healthRepo: HealthRepository,
        diaryRepo: PrivateDiaryRepository
    ): Result<OmniMigrationResult> = withContext(Dispatchers.IO) {
        runCatching {
            val appContext = context.applicationContext
            val rawJson = appContext.contentResolver.openInputStream(sourceUri)?.use { stream ->
                stream.bufferedReader(Charsets.UTF_8).readText()
            } ?: throw IllegalStateException("Não foi possível ler o arquivo de backup selecionado.")

            val root = JSONObject(rawJson)
            var tasksMerged = 0
            var transactionsMerged = 0
            var accountsMerged = 0
            var healthMerged = 0
            var diaryMerged = 0
            var muralMerged = 0

            // 1. Bank Accounts
            val importedAccounts = root.optJSONArray("bankAccounts")?.let { parseBankAccountsFromJsonArray(it) }.orEmpty()
            val knownAccNames = currentHousehold.bankAccounts.map { it.name.trim().lowercase() }.toMutableSet()
            var workingHouse = currentHousehold
            for (acc in importedAccounts) {
                val key = acc.name.trim().lowercase()
                if (key.isNotEmpty() && key !in knownAccNames) {
                    knownAccNames.add(key)
                    repository.saveBankAccount(activeHouseholdId, workingHouse, acc)
                    workingHouse = workingHouse.copy(bankAccounts = workingHouse.bankAccounts + acc)
                    accountsMerged++
                }
            }

            // 2. Tasks
            val importedTasks = root.optJSONArray("tasks")?.let { parseTasksFromJsonArray(it) }.orEmpty()
            val knownTaskSigs = currentTasks.map { taskSignature(it.title, it.dateEpochDay, it.isInbox) }.toMutableSet()
            for (task in importedTasks) {
                val sig = taskSignature(task.title, task.dateEpochDay, task.isInbox)
                if (task.title.isNotBlank() && sig !in knownTaskSigs) {
                    knownTaskSigs.add(sig)
                    val res = repository.addTask(
                        householdId = activeHouseholdId,
                        title = task.title,
                        notes = task.notes,
                        location = task.location,
                        category = task.category,
                        priority = task.priority,
                        dateEpochDay = task.dateEpochDay,
                        endDateEpochDay = task.endDateEpochDay,
                        alarmHour = task.alarmHour.toInt(),
                        alarmMinute = task.alarmMinute.toInt(),
                        alarmEnabled = task.alarmEnabled,
                        privacyScope = task.privacyScope,
                        assignedMemberId = task.assignedMemberId,
                        assignedMemberName = task.assignedMemberName,
                        assignedMemberColorHex = task.assignedMemberColorHex,
                        assignedMemberEmoji = task.assignedMemberEmoji,
                        estimatedCostBrl = task.estimatedCostBrl,
                        autoCreateExpenseOnComplete = task.autoCreateExpenseOnComplete,
                        isEssential = task.isEssential,
                        isInbox = task.isInbox,
                        durationMinutes = task.durationMinutes,
                        iconEmoji = task.iconEmoji,
                        taskColorHex = task.taskColorHex,
                        recurrence = task.recurrence,
                        recurrenceWeekdays = task.recurrenceWeekdays,
                        subtasks = task.subtasks,
                        ringtoneCategory = task.ringtoneCategory
                    )
                    if (res.isSuccess) tasksMerged++
                }
            }

            // 3. Transactions
            val importedTxs = root.optJSONArray("transactions")?.let { parseTransactionsFromJsonArray(it) }.orEmpty()
            val knownTxSigs = currentTransactions.map { txSignature(it.title, it.amountBrl, it.dateEpochDay, it.type) }.toMutableSet()
            for (tx in importedTxs) {
                val sig = txSignature(tx.title, tx.amountBrl, tx.dateEpochDay, tx.type)
                if (tx.title.isNotBlank() && tx.amountBrl > 0.0 && sig !in knownTxSigs) {
                    knownTxSigs.add(sig)
                    val res = repository.addTransaction(
                        householdId = activeHouseholdId,
                        title = tx.title,
                        amountOriginal = if (tx.amountOriginal > 0.0) tx.amountOriginal else tx.amountBrl,
                        currency = tx.currency.ifBlank { "BRL" },
                        exchangeRateToBrl = if (tx.exchangeRateToBrl > 0.0) tx.exchangeRateToBrl else 1.0,
                        type = tx.type,
                        budgetBucket = tx.budgetBucket,
                        category = tx.category,
                        dateEpochDay = tx.dateEpochDay,
                        privacyScope = tx.privacyScope,
                        responsibleMemberId = tx.responsibleMemberId,
                        responsibleMemberName = tx.responsibleMemberName,
                        responsibleMemberColorHex = tx.responsibleMemberColorHex,
                        responsibleMemberEmoji = tx.responsibleMemberEmoji,
                        accountId = tx.accountId,
                        accountName = tx.accountName,
                        destinationAccountId = tx.destinationAccountId,
                        destinationAccountName = tx.destinationAccountName,
                        isRecurring = tx.isRecurring,
                        isCreditCard = tx.isCreditCard,
                        installmentCount = 1,
                        isPaid = tx.isPaid,
                        accountClosingDay = 31,
                        paymentMethod = tx.paymentMethod,
                        digitableLine = tx.digitableLine,
                        pixCode = tx.pixCode
                    )
                    if (res.isSuccess) transactionsMerged++
                }
            }

            // 4. Health (Glucose, Blood Pressure & Insulin)
            val importedGlucose = root.optJSONArray("glucoseRecords")?.let { parseGlucoseFromJsonArray(it) }.orEmpty()
            val importedBp = root.optJSONArray("bloodPressureRecords")?.let { parseBpFromJsonArray(it) }.orEmpty()
            val importedInsulin = root.optJSONArray("insulinRecords")?.let { parseInsulinFromJsonArray(it) }.orEmpty()
            if (importedGlucose.isNotEmpty() || importedBp.isNotEmpty() || importedInsulin.isNotEmpty()) {
                healthMerged += healthRepo.mergeImportedHealthRecords(
                    importedGlucose = importedGlucose,
                    importedBp = importedBp,
                    importedInsulin = importedInsulin
                )
            }

            // 4b. Medical Documents & Baby Identity
            root.optJSONArray("healthDocuments")?.let { docsArr ->
                val importedDocs = buildList {
                    for (i in 0 until docsArr.length()) {
                        val obj = docsArr.optJSONObject(i) ?: continue
                        runCatching { MedicalDocumentsRepository.parseRecordFromJson(obj) }.getOrNull()?.let { add(it) }
                    }
                }
                if (importedDocs.isNotEmpty()) {
                    healthMerged += MedicalDocumentsRepository.getInstance(appContext).mergeImportedDocuments(importedDocs)
                }
            }
            val importedBabyName = root.optString("babyName", "").trim()
            val importedBabyGender = root.optString("babyGender", "").trim()
            val importedDpp = root.optString("pregnancyDppDate", "").trim()
            val importedCompMode = root.optString("pregnancyComparisonMode", "").trim()
            if (importedBabyName.isNotBlank() || importedBabyGender.isNotBlank() || importedDpp.isNotBlank()) {
                CustomizationRepository(appContext).syncSharedPregnancyDetailsFromCloud(
                    dppDate = importedDpp,
                    comparisonMode = importedCompMode,
                    babyName = importedBabyName,
                    babyGender = importedBabyGender
                )
            }

            // 4c. Baby Vaccines
            root.optJSONArray("babyVaccines")?.let { bvArr ->
                val importedVaccines = buildList {
                    for (i in 0 until bvArr.length()) {
                        val obj = bvArr.optJSONObject(i) ?: continue
                        val name = obj.optString("name", "").trim()
                        if (name.isBlank()) continue
                        add(
                            BabyVaccineRecord(
                                id = obj.optString("id", "vac_" + UUID.randomUUID().toString().take(8)),
                                householdId = activeHouseholdId,
                                userId = "",
                                name = name,
                                protectionInfo = obj.optString("protectionInfo", ""),
                                doseLabel = obj.optString("doseLabel", "Dose única").ifBlank { "Dose única" },
                                recommendedAgeLabel = obj.optString("recommendedAgeLabel", "Ao nascer").ifBlank { "Ao nascer" },
                                recommendedAgeMonths = obj.optInt("recommendedAgeMonths", 0).coerceIn(0, 240),
                                expectedEpochDay = obj.optLong("expectedEpochDay", 0L).coerceIn(0L, 100000L),
                                expectedDateBr = obj.optString("expectedDateBr", ""),
                                status = BabyVaccineStatus.normalize(obj.optString("status", BabyVaccineStatus.PENDING)),
                                actionDateEpochDay = obj.optLong("actionDateEpochDay", 0L).coerceIn(0L, 100000L),
                                actionDateBr = obj.optString("actionDateBr", ""),
                                linkedTaskId = obj.optString("linkedTaskId", ""),
                                isPediatricianExtra = obj.optBoolean("isPediatricianExtra", false),
                                notes = obj.optString("notes", ""),
                                memberId = obj.optString("memberId", ""),
                                memberName = obj.optString("memberName", ""),
                                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                            )
                        )
                    }
                }
                if (importedVaccines.isNotEmpty()) {
                    healthRepo.mergeImportedBabyVaccines(importedVaccines)
                    healthMerged += importedVaccines.size
                }
            }

            // 4d. Health Extras (Doctor Questions, Daily Trackers, Pregnancy Checklist/Notes & Insulin Configs)
            val importedDoctorQuestions = root.optJSONArray("doctorQuestions")?.let { parseDoctorQuestionsFromJsonArray(it) }.orEmpty()
            val importedTrackers = root.optJSONArray("trackers")?.let { parseTrackersFromJsonArray(it) }.orEmpty()
            val importedTrackerProgress = root.optJSONObject("trackerProgressByDate")?.let { parseTrackerProgressFromJsonObject(it) }.orEmpty()
            val importedPregChecklist = root.optJSONArray("pregnancyChecklist")?.let { parsePregnancyChecklistFromJsonArray(it) }.orEmpty()
            val importedPregNotes = root.optJSONArray("pregnancyNotesLog")?.let { arr ->
                (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
            }.orEmpty()
            val importedInsulinConfigs = root.optJSONArray("insulinConfigs")?.let { arr ->
                buildList {
                    for (i in 0 until arr.length()) {
                        val obj = arr.optJSONObject(i) ?: continue
                        add(
                            InsulinScheduleConfig(
                                id = obj.optString("id", "inscfg_" + UUID.randomUUID().toString().take(8)),
                                insulinType = obj.optString("insulinType", InsulinTypeCatalog.BASAL).ifBlank { InsulinTypeCatalog.BASAL },
                                defaultDoseUnits = obj.optInt("defaultDoseUnits", 10).coerceIn(1, 300),
                                fixedTimeHHmm = obj.optString("fixedTimeHHmm", "08:00").ifBlank { "08:00" },
                                alarmEnabled = obj.optBoolean("alarmEnabled", true),
                                memberId = obj.optString("memberId", ""),
                                memberName = obj.optString("memberName", "")
                            )
                        )
                    }
                }
            }.orEmpty()
            if (importedDoctorQuestions.isNotEmpty() ||
                importedTrackers.isNotEmpty() ||
                importedTrackerProgress.isNotEmpty() ||
                importedPregChecklist.isNotEmpty() ||
                importedPregNotes.isNotEmpty() ||
                importedInsulinConfigs.isNotEmpty()
            ) {
                healthMerged += healthRepo.mergeImportedHealthExtras(
                    importedDoctorQuestions = importedDoctorQuestions,
                    importedTrackers = importedTrackers,
                    importedTrackerProgressByDate = importedTrackerProgress,
                    importedPregnancyChecklist = importedPregChecklist,
                    importedPregnancyNotesLog = importedPregNotes,
                    importedInsulinConfigs = importedInsulinConfigs
                )
            }

            // 5. Private Diary & Letters
            val importedDiary = root.optJSONArray("diaryEntries")?.let { parseDiaryEntriesFromJsonArray(it) }.orEmpty()
            val importedLetters = root.optJSONArray("supportLetters")?.let { parseSupportLettersFromJsonArray(it) }.orEmpty()
            if (importedDiary.isNotEmpty() || importedLetters.isNotEmpty()) {
                diaryMerged += diaryRepo.mergeImportedDiaryEntries(importedDiary, importedLetters)
            }
            val importedDiaryLetters = root.optJSONArray("diaryLetters")?.let { parseDiaryLettersFromJsonArray(it) }.orEmpty()
            if (importedDiaryLetters.isNotEmpty()) {
                diaryMerged += diaryRepo.mergeImportedDiaryLetters(importedDiaryLetters)
            }

            // 6. Family Mural Items
            root.optJSONArray("familyMuralItems")?.let { arr ->
                val currentMural = getFamilyMuralItems(appContext).toMutableList()
                val existingTitles = currentMural.map { it.title.trim().lowercase() }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    if (title.isNotEmpty() && title.lowercase() !in existingTitles) {
                        existingTitles.add(title.lowercase())
                        val rawCat = obj.optString("category", ShoppingCategoryCatalog.MERCADO)
                        val isNoteFlag = obj.optBoolean("isNote", false) || rawCat.equals("Recados", ignoreCase = true)
                        currentMural.add(
                            FamilyMuralItem(
                                id = obj.optString("id", "mural_" + UUID.randomUUID().toString().take(8)),
                                title = title,
                                notes = obj.optString("notes", ""),
                                category = if (isNoteFlag) "Recados" else ShoppingCategoryCatalog.normalizeCategory(rawCat),
                                quantity = obj.optString("quantity", "1 un").ifBlank { "1 un" },
                                importanceLevel = obj.optString("importanceLevel", MuralImportanceLevel.NORMAL),
                                dueDateBr = obj.optString("dueDateBr", ""),
                                dueTimeHHmm = obj.optString("dueTimeHHmm", ""),
                                alarmEnabled = obj.optBoolean("alarmEnabled", false),
                                addedBy = obj.optString("addedBy", "Família"),
                                addedByColorHex = obj.optLong("addedByColorHex", 0xFF0E7C5B),
                                checkedBy = obj.optString("checkedBy", ""),
                                checkedByColorHex = obj.optLong("checkedByColorHex", 0L),
                                completed = obj.optBoolean("completed", false),
                                pinned = obj.optBoolean("pinned", false),
                                isNote = isNoteFlag,
                                quotedPriceBrl = obj.optDouble("quotedPriceBrl", 0.0).takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0,
                                quotedStoreName = obj.optString("quotedStoreName", ""),
                                quotedAtEpochMs = obj.optLong("quotedAtEpochMs", 0L),
                                quotedUrl = obj.optString("quotedUrl", ""),
                                paidUnitPriceBrl = obj.optDouble("paidUnitPriceBrl", 0.0).takeIf { !it.isNaN() && it >= 0.0 } ?: 0.0,
                                paidStoreName = obj.optString("paidStoreName", ""),
                                paidAtEpochMs = obj.optLong("paidAtEpochMs", 0L),
                                createdAtEpochMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis()),
                                updatedAtEpochMs = obj.optLong("updatedAtEpochMs", System.currentTimeMillis()),
                                updatedBy = obj.optString("updatedBy", obj.optString("addedBy", "Família"))
                            )
                        )
                        muralMerged++
                    }
                }
                if (muralMerged > 0) {
                    saveFamilyMuralItems(appContext, currentMural, notifyWidgets = true)
                    repository.syncHouseholdMuralItems(activeHouseholdId, currentMural)
                }
            }

            // 6b. Price History
            root.optJSONArray("priceHistory")?.let { arr ->
                val localStore = LocalOfflineStore(appContext)
                val existingSigs = localStore.priceHistoryFlow.value
                    .map { "${it.normalizedProduct}_${it.storeName.trim().lowercase()}_${it.dateEpochDay}_${kotlin.math.round(it.unitPriceBrl * 100)}" }
                    .toMutableSet()
                val importedEntries = mutableListOf<PriceHistoryEntry>()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val prodName = obj.optString("productName", "").trim()
                    val unitPrice = obj.optDouble("unitPriceBrl", 0.0)
                    if (prodName.isBlank() || unitPrice.isNaN() || unitPrice <= 0.0) continue
                    val norm = obj.optString("normalizedProduct", "").ifBlank { PriceHistoryCatalog.normalizeProductKey(prodName) }
                    val store = obj.optString("storeName", "").trim()
                    val epochDay = obj.optLong("dateEpochDay", DateCalendarUtils.todayEpochDay())
                    val sig = "${norm}_${store.lowercase()}_${epochDay}_${kotlin.math.round(unitPrice * 100)}"
                    if (sig !in existingSigs) {
                        existingSigs.add(sig)
                        importedEntries.add(
                            PriceHistoryEntry(
                                id = obj.optString("id", "ph_" + UUID.randomUUID().toString().take(8)),
                                householdId = activeHouseholdId,
                                userId = "",
                                normalizedProduct = norm,
                                productName = prodName,
                                unitPriceBrl = Math.round(unitPrice * 100.0) / 100.0,
                                storeName = store,
                                dateEpochDay = epochDay,
                                dateBr = obj.optString("dateBr", "").ifBlank { DateCalendarUtils.formatEpochDayPt(epochDay) },
                                createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                            )
                        )
                    }
                }
                if (importedEntries.isNotEmpty()) {
                    repository.savePriceHistoryBatch(activeHouseholdId, importedEntries)
                    muralMerged += importedEntries.size
                }
            }

            // 7. Loans & Financiamentos
            root.optJSONArray("loans")?.let { arr ->
                val localStore = LocalOfflineStore(appContext)
                val existingTitles = localStore.loansFlow.value.map { "${it.title.trim().lowercase()}_${it.type}" }.toMutableSet()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    val type = obj.optString("type", "A_PAGAR")
                    val sig = "${title.lowercase()}_$type"
                    if (title.isNotEmpty() && sig !in existingTitles) {
                        existingTitles.add(sig)
                        val historyArr = obj.optJSONArray("paymentHistory")
                        val history = buildList {
                            if (historyArr != null) {
                                for (j in 0 until historyArr.length()) {
                                    val hObj = historyArr.optJSONObject(j) ?: continue
                                    add(
                                        LoanPaymentEntry(
                                            id = hObj.optString("id", "lp_$j"),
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
                        val instAmt = obj.optDouble("installmentAmountBrl", obj.optDouble("installmentAmount", 0.0)).coerceAtLeast(0.0)
                        val reqAmt = obj.optDouble("requestedAmountBrl", obj.optDouble("requestedAmount", 0.0)).coerceAtLeast(0.0)
                        val principalAmt = obj.optDouble("principalAmountBrl", reqAmt).coerceAtLeast(0.0)
                        val rawTotal = obj.optDouble("totalFinalAmountBrl", obj.optDouble("totalAmount", 0.0)).coerceAtLeast(0.0)
                        val resolvedTotal = when {
                            rawTotal > 0.0 -> rawTotal
                            instCount > 0 && instAmt > 0.0 -> Math.round(instCount * instAmt * 100.0) / 100.0
                            else -> principalAmt
                        }
                        val loan = LoanRecord(
                            id = obj.optString("id", "loan_" + UUID.randomUUID().toString().take(8)),
                            householdId = activeHouseholdId,
                            title = title,
                            counterpartyName = obj.optString("counterpartyName", ""),
                            type = type,
                            principalAmountBrl = principalAmt,
                            requestedAmountBrl = reqAmt,
                            totalFinalAmountBrl = resolvedTotal,
                            installmentCount = instCount,
                            totalInstallments = instCount,
                            installmentAmountBrl = instAmt,
                            paidInstallments = obj.optInt("paidInstallments", 0),
                            paidAmountBrl = obj.optDouble("paidAmountBrl", 0.0),
                            dueDayOfMonth = obj.optInt("dueDayOfMonth", 10),
                            singleDueDateEpochDay = obj.optLong("singleDueDateEpochDay", 0L),
                            defaultAccountId = obj.optString("defaultAccountId", ""),
                            defaultAccountName = obj.optString("defaultAccountName", ""),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            createdByUserId = obj.optString("createdByUserId", ""),
                            createdByName = obj.optString("createdByName", "Família"),
                            reminderEnabled = obj.optBoolean("reminderEnabled", true),
                            reminderHour = obj.optInt("reminderHour", 9),
                            reminderMinute = obj.optInt("reminderMinute", 0),
                            notes = obj.optString("notes", ""),
                            lastPaidYearMonth = obj.optString("lastPaidYearMonth", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis()),
                            paymentHistory = history
                        )
                        repository.saveLoan(activeHouseholdId, loan)
                    }
                }
            }

            // 8. Brokerage Cash, Class Targets, Investments & Dividends
            val importedBrokerageCash = mutableMapOf<String, Double>()
            root.optJSONObject("brokerageCashByScope")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optDouble(k, 0.0)
                    if (!v.isNaN() && v >= 0.0) importedBrokerageCash[k] = v
                }
            }
            val importedTargets = mutableMapOf<String, Double>()
            root.optJSONObject("investmentClassTargets")?.let { obj ->
                val keys = obj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    val v = obj.optDouble(k, 0.0)
                    if (!v.isNaN() && v >= 0.0) importedTargets[k] = v
                }
            }
            if (importedBrokerageCash.isNotEmpty() || importedTargets.isNotEmpty()) {
                val mergedCash = currentHousehold.brokerageCashByScope + importedBrokerageCash
                val mergedTargets = currentHousehold.investmentClassTargets + importedTargets
                repository.updateBrokerageCashAndTargets(activeHouseholdId, mergedCash, mergedTargets)
            }

            root.optJSONArray("investments")?.let { arr ->
                val localStore = LocalOfflineStore(appContext)
                val existingSigs = localStore.investmentsFlow.value
                    .map { "${it.ticker.trim().uppercase()}_${it.assetClass}_${it.privacyScope}" }
                    .toMutableSet()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val ticker = obj.optString("ticker", "").trim().uppercase()
                    if (ticker.isBlank()) continue
                    val cls = InvestmentClass.normalizeClass(obj.optString("assetClass", InvestmentClass.ACOES))
                    val scope = obj.optString("privacyScope", PrivacyScope.FAMILY)
                    val sig = "${ticker}_${cls}_${scope}"
                    if (sig !in existingSigs) {
                        existingSigs.add(sig)
                        val asset = InvestmentAsset(
                            id = obj.optString("id", "inv_" + UUID.randomUUID().toString().take(8)),
                            householdId = activeHouseholdId,
                            userId = "",
                            ticker = ticker,
                            name = obj.optString("name", ticker).ifBlank { ticker },
                            assetClass = cls,
                            quantity = obj.optDouble("quantity", 0.0).coerceAtLeast(0.0),
                            averagePriceBrl = obj.optDouble("averagePriceBrl", 0.0).coerceAtLeast(0.0),
                            totalFeesBrl = obj.optDouble("totalFeesBrl", 0.0).coerceAtLeast(0.0),
                            currentPriceBrl = obj.optDouble("currentPriceBrl", 0.0).coerceAtLeast(0.0),
                            lastQuoteUpdatedAtMillis = obj.optLong("lastQuoteUpdatedAtMillis", 0L),
                            manualPriceOverride = obj.optBoolean("manualPriceOverride", false),
                            fixedIncomeRateLabel = obj.optString("fixedIncomeRateLabel", ""),
                            brokerName = obj.optString("brokerName", "Corretora").ifBlank { "Corretora" },
                            privacyScope = scope,
                            memberId = obj.optString("memberId", ""),
                            memberName = obj.optString("memberName", ""),
                            realizedProfitBrl = obj.optDouble("realizedProfitBrl", 0.0),
                            totalSoldProceedsBrl = obj.optDouble("totalSoldProceedsBrl", 0.0).coerceAtLeast(0.0),
                            totalSoldCostBrl = obj.optDouble("totalSoldCostBrl", 0.0).coerceAtLeast(0.0),
                            notes = obj.optString("notes", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                        val res = repository.saveInvestmentAsset(activeHouseholdId, asset)
                        if (res.isSuccess) transactionsMerged++
                    }
                }
            }

            root.optJSONArray("investmentDividends")?.let { arr ->
                val localStore = LocalOfflineStore(appContext)
                val existingSigs = localStore.investmentDividendsFlow.value
                    .map { "${it.ticker.trim().uppercase()}_${it.paymentDateEpochDay}_${kotlin.math.round(it.totalAmountBrl * 100)}_${it.status}" }
                    .toMutableSet()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val ticker = obj.optString("ticker", "").trim().uppercase()
                    val total = obj.optDouble("totalAmountBrl", 0.0).coerceAtLeast(0.0)
                    val payEpoch = obj.optLong("paymentDateEpochDay", DateCalendarUtils.todayEpochDay())
                    val status = DividendStatus.normalize(obj.optString("status", DividendStatus.RECEIVED))
                    val sig = "${ticker}_${payEpoch}_${kotlin.math.round(total * 100)}_${status}"
                    if (ticker.isNotBlank() && total > 0.0 && sig !in existingSigs) {
                        existingSigs.add(sig)
                        val div = InvestmentDividendRecord(
                            id = obj.optString("id", "div_" + UUID.randomUUID().toString().take(8)),
                            householdId = activeHouseholdId,
                            userId = "",
                            assetId = obj.optString("assetId", ""),
                            ticker = ticker,
                            assetName = obj.optString("assetName", ticker).ifBlank { ticker },
                            assetClass = InvestmentClass.normalizeClass(obj.optString("assetClass", InvestmentClass.ACOES)),
                            dividendType = obj.optString("dividendType", "Dividendo"),
                            status = status,
                            amountPerUnitBrl = obj.optDouble("amountPerUnitBrl", 0.0).coerceAtLeast(0.0),
                            totalAmountBrl = total,
                            exDateEpochDay = obj.optLong("exDateEpochDay", 0L),
                            paymentDateEpochDay = payEpoch,
                            yearMonth = obj.optString("yearMonth", "").ifBlank { DateCalendarUtils.yearMonthFromEpochDay(payEpoch) },
                            destinationMode = DividendDestinationMode.normalize(obj.optString("destinationMode", DividendDestinationMode.BROKERAGE)),
                            linkedAccountId = obj.optString("linkedAccountId", ""),
                            linkedAccountName = obj.optString("linkedAccountName", ""),
                            linkedTransactionId = obj.optString("linkedTransactionId", ""),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            memberId = obj.optString("memberId", ""),
                            memberName = obj.optString("memberName", ""),
                            sourceKind = obj.optString("sourceKind", "MANUAL"),
                            notes = obj.optString("notes", ""),
                            createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                        )
                        val res = repository.saveInvestmentDividend(activeHouseholdId, div)
                        if (res.isSuccess) transactionsMerged++
                    }
                }
            }

            // 9. Subscriptions (Contas Fixas)
            root.optJSONArray("subscriptions")?.let { arr ->
                val localStore = LocalOfflineStore(appContext)
                val existingSubTitles = localStore.subscriptionsFlow.value
                    .map { it.title.trim().lowercase() }
                    .toMutableSet()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    val amountOriginal = obj.optDouble("amountOriginal", obj.optDouble("amountBrl", 0.0))
                    if (title.isNotBlank() && amountOriginal > 0.0 && title.lowercase() !in existingSubTitles) {
                        existingSubTitles.add(title.lowercase())
                        val res = repository.addSubscriptionBill(
                            householdId = activeHouseholdId,
                            title = title,
                            amountOriginal = amountOriginal,
                            currency = obj.optString("currency", "BRL").ifBlank { "BRL" },
                            exchangeRateToBrl = obj.optDouble("exchangeRateToBrl", 1.0).takeIf { it > 0.0 } ?: 1.0,
                            category = obj.optString("category", "Assinatura").ifBlank { "Assinatura" },
                            budgetBucket = obj.optString("budgetBucket", "NEEDS").ifBlank { "NEEDS" },
                            dueDayOfMonth = obj.optInt("dueDayOfMonth", 10).coerceIn(1, 31),
                            reminderDaysBefore = obj.optInt("reminderDaysBefore", 2).coerceIn(0, 15),
                            autoPostEnabled = obj.optBoolean("autoPostEnabled", true),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            responsibleMemberId = obj.optString("responsibleMemberId", ""),
                            responsibleMemberName = obj.optString("responsibleMemberName", "Família"),
                            responsibleMemberColorHex = obj.optLong("responsibleMemberColorHex", 0xFF0E7C5B),
                            responsibleMemberEmoji = obj.optString("responsibleMemberEmoji", "🌿"),
                            syncDueDayToCalendar = false,
                            digitableLine = obj.optString("digitableLine", ""),
                            pixCode = obj.optString("pixCode", "")
                        )
                        if (res.isSuccess) transactionsMerged++
                    }
                }
            }

            // 10. Savings Goals (Metas de Economia)
            root.optJSONArray("savingsGoals")?.let { arr ->
                val localStore = LocalOfflineStore(appContext)
                val existingGoalTitles = localStore.savingsGoalsFlow.value
                    .map { it.title.trim().lowercase() }
                    .toMutableSet()
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    val target = obj.optDouble("targetAmountBrl", 0.0)
                    if (title.isNotBlank() && target > 0.0 && title.lowercase() !in existingGoalTitles) {
                        existingGoalTitles.add(title.lowercase())
                        val res = repository.addSavingsGoal(
                            householdId = activeHouseholdId,
                            title = title,
                            targetAmountBrl = target,
                            currentAmountBrl = obj.optDouble("currentAmountBrl", 0.0).coerceAtLeast(0.0),
                            incomePercentage = obj.optInt("incomePercentage", 10).coerceIn(0, 100),
                            category = obj.optString("category", "Reserva").ifBlank { "Reserva" },
                            targetYearMonth = obj.optString("targetYearMonth", ""),
                            purposeOrInstitution = obj.optString("purposeOrInstitution", ""),
                            linkedAccountId = obj.optString("linkedAccountId", ""),
                            linkedAccountName = obj.optString("linkedAccountName", ""),
                            monthlyTargetContributionBrl = obj.optDouble("monthlyTargetContributionBrl", 0.0).coerceAtLeast(0.0),
                            privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                            responsibleMemberId = obj.optString("responsibleMemberId", ""),
                            responsibleMemberName = obj.optString("responsibleMemberName", "Família"),
                            responsibleMemberColorHex = obj.optLong("responsibleMemberColorHex", 0xFF0E7C5B),
                            responsibleMemberEmoji = obj.optString("responsibleMemberEmoji", "🌿")
                        )
                        if (res.isSuccess) transactionsMerged++
                    }
                }
            }

            OmniHomeWidgetProvider.requestUpdate(appContext)

            OmniMigrationResult(
                tasksMerged = tasksMerged,
                transactionsMerged = transactionsMerged,
                accountsMerged = accountsMerged,
                healthMerged = healthMerged,
                diaryMerged = diaryMerged,
                muralMerged = muralMerged
            )
        }
    }

    private fun taskSignature(title: String, dateEpochDay: Long, isInbox: Boolean): String {
        return "${title.trim().lowercase()}_${if (isInbox) "inbox" else dateEpochDay.toString()}"
    }

    private fun txSignature(title: String, amountBrl: Double, dateEpochDay: Long, type: String): String {
        val roundedCents = kotlin.math.round(amountBrl * 100).toLong()
        return "${title.trim().lowercase()}_${roundedCents}_${dateEpochDay}_${type.uppercase()}"
    }

    private fun parseTasksFromJsonArray(arr: JSONArray): List<TaskItem> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                if (title.isEmpty()) continue
                val subtasksArr = obj.optJSONArray("subtasks") ?: JSONArray()
                val subtasks = buildList {
                    for (j in 0 until subtasksArr.length()) {
                        val st = subtasksArr.optJSONObject(j) ?: continue
                        add(
                            SubtaskItem(
                                id = st.optString("id", "st_$j"),
                                title = st.optString("title", ""),
                                done = st.optBoolean("done", false)
                            )
                        )
                    }
                }
                val weekdaysArr = obj.optJSONArray("recurrenceWeekdays") ?: JSONArray()
                val weekdays = (0 until weekdaysArr.length()).map { weekdaysArr.optInt(it) }.filter { it in 1..7 }
                val dateEpoch = obj.optLong("dateEpochDay", DateCalendarUtils.todayEpochDay())
                add(
                    TaskItem(
                        id = obj.optString("id", "task_$i"),
                        title = title,
                        notes = obj.optString("notes", ""),
                        location = obj.optString("location", ""),
                        category = obj.optString("category", "Rotina"),
                        priority = obj.optString("priority", "MEDIUM"),
                        isEssential = obj.optBoolean("isEssential", false),
                        dateEpochDay = dateEpoch,
                        endDateEpochDay = obj.optLong("endDateEpochDay", 0L),
                        yearMonth = DateCalendarUtils.yearMonthFromEpochDay(dateEpoch),
                        alarmHour = obj.optLong("alarmHour", 9L),
                        alarmMinute = obj.optLong("alarmMinute", 0L),
                        alarmEnabled = obj.optBoolean("alarmEnabled", false),
                        completed = obj.optBoolean("completed", false),
                        isInbox = obj.optBoolean("isInbox", false),
                        durationMinutes = obj.optInt("durationMinutes", 30),
                        iconEmoji = obj.optString("iconEmoji", "📋"),
                        taskColorHex = obj.optLong("taskColorHex", 0xFF0E7C5B),
                        recurrence = obj.optString("recurrence", TaskRecurrence.ONCE),
                        recurrenceWeekdays = weekdays,
                        subtasks = subtasks,
                        ringtoneCategory = obj.optString("ringtoneCategory", "APP_DEFAULT"),
                        privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                        assignedMemberId = obj.optString("assignedMemberId", ""),
                        assignedMemberName = obj.optString("assignedMemberName", "Família"),
                        assignedMemberColorHex = obj.optLong("assignedMemberColorHex", 0xFF0E7C5B),
                        assignedMemberEmoji = obj.optString("assignedMemberEmoji", "🌿"),
                        estimatedCostBrl = obj.optDouble("estimatedCostBrl", 0.0),
                        autoCreateExpenseOnComplete = obj.optBoolean("autoCreateExpenseOnComplete", false)
                    )
                )
            }
        }
    }

    private fun parseTransactionsFromJsonArray(arr: JSONArray): List<FinanceTransaction> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                val amountBrl = obj.optDouble("amountBrl", obj.optDouble("amountOriginal", 0.0))
                val amountOriginal = obj.optDouble("amountOriginal", amountBrl).takeIf { it > 0.0 } ?: amountBrl
                if (title.isEmpty() || amountBrl <= 0.0) continue
                val epoch = obj.optLong("dateEpochDay", DateCalendarUtils.todayEpochDay())
                val rawYm = obj.optString("yearMonth", "").trim()
                add(
                    FinanceTransaction(
                        id = obj.optString("id", "tx_$i"),
                        title = title,
                        amountOriginal = amountOriginal,
                        currency = obj.optString("currency", "BRL").ifBlank { "BRL" },
                        exchangeRateToBrl = obj.optDouble("exchangeRateToBrl", 1.0).takeIf { it > 0.0 } ?: 1.0,
                        amountBrl = amountBrl,
                        type = obj.optString("type", "EXPENSE"),
                        category = obj.optString("category", "Geral"),
                        budgetBucket = obj.optString("budgetBucket", obj.optString("bucket503020", "NEEDS")),
                        isRecurring = obj.optBoolean("isRecurring", false),
                        dateEpochDay = epoch,
                        yearMonth = rawYm.ifBlank { DateCalendarUtils.yearMonthFromEpochDay(epoch) },
                        privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                        responsibleMemberId = obj.optString("responsibleMemberId", ""),
                        responsibleMemberName = obj.optString("responsibleMemberName", "Família"),
                        responsibleMemberColorHex = obj.optLong("responsibleMemberColorHex", 0xFF0E7C5B),
                        responsibleMemberEmoji = obj.optString("responsibleMemberEmoji", "🌿"),
                        accountId = obj.optString("accountId", obj.optString("bankAccountId", "")),
                        accountName = obj.optString("accountName", obj.optString("bankAccountName", "Nubank")),
                        destinationAccountId = obj.optString("destinationAccountId", ""),
                        destinationAccountName = obj.optString("destinationAccountName", ""),
                        paymentMethod = obj.optString("paymentMethod", ""),
                        digitableLine = obj.optString("digitableLine", ""),
                        pixCode = obj.optString("pixCode", ""),
                        isCreditCard = obj.optBoolean("isCreditCard", false),
                        installmentIndex = obj.optInt("installmentIndex", obj.optInt("installmentNumber", 1)),
                        installmentCount = obj.optInt("installmentCount", 1),
                        parentTransactionId = obj.optString("parentTransactionId", ""),
                        isPaid = obj.optBoolean("isPaid", true)
                    )
                )
            }
        }
    }

    private fun parseBankAccountsFromJsonArray(arr: JSONArray): List<BankAccount> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val name = obj.optString("name", "").trim()
                if (name.isEmpty()) continue
                val iconEmoji = obj.optString("iconEmoji", obj.optString("emoji", "🏦")).ifBlank { "🏦" }
                add(
                    BankAccount(
                        id = obj.optString("id", "acc_$i"),
                        name = name,
                        institution = obj.optString("institution", "Banco"),
                        initialBalanceBrl = obj.optDouble("initialBalanceBrl", 0.0),
                        colorHex = obj.optLong("colorHex", 0xFF0E7C5B),
                        iconEmoji = iconEmoji,
                        emoji = obj.optString("emoji", iconEmoji).ifBlank { iconEmoji },
                        creditLimitBrl = obj.optDouble("creditLimitBrl", 0.0).coerceAtLeast(0.0),
                        closingDay = obj.optInt("closingDay", 0).coerceIn(0, 31),
                        dueDay = obj.optInt("dueDay", 0).coerceIn(0, 31),
                        limitAlertThresholdPercent = obj.optInt("limitAlertThresholdPercent", 80).coerceIn(0, 100),
                        closingDueAlarmEnabled = obj.optBoolean("closingDueAlarmEnabled", true),
                        privacyScope = obj.optString("privacyScope", PrivacyScope.FAMILY),
                        ownerUserId = obj.optString("ownerUserId", "")
                    )
                )
            }
        }
    }

    private fun parseGlucoseFromJsonArray(arr: JSONArray): List<GlucoseRecord> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val value = obj.optInt("valueMgDl", 0)
                if (value <= 0) continue
                val rawDateIso = obj.optString("dateIso", "")
                val epochDay = obj.optLong(
                    "dateEpochDay",
                    runCatching { java.time.LocalDate.parse(rawDateIso).toEpochDay() }
                        .getOrDefault(DateCalendarUtils.todayEpochDay())
                )
                val dateIso = rawDateIso.ifBlank { DateCalendarUtils.formatIsoDate(epochDay) }
                val createdAt = obj.optLong(
                    "createdAtMillis",
                    obj.optLong("timestampMillis", System.currentTimeMillis())
                )
                add(
                    GlucoseRecord(
                        id = obj.optString("id", "glu_$i"),
                        dateIso = dateIso,
                        dateEpochDay = epochDay,
                        timeHHmm = obj.optString("timeHHmm", "08:00"),
                        slot = DiabetesSlotCatalog.normalizeSlot(obj.optString("slot", DiabetesSlotCatalog.JEJUM)),
                        valueMgDl = value,
                        notes = obj.optString("notes", ""),
                        privacyScope = obj.optString("privacyScope", PrivacyScope.PERSONAL),
                        memberId = obj.optString("memberId", ""),
                        memberName = obj.optString("memberName", "Você"),
                        createdAtMillis = createdAt
                    )
                )
            }
        }
    }

    private fun parseBpFromJsonArray(arr: JSONArray): List<BloodPressureRecord> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val sys = obj.optInt("systolic", 0)
                val dia = obj.optInt("diastolic", 0)
                if (sys <= 0 || dia <= 0) continue
                val rawDateIso = obj.optString("dateIso", "")
                val epochDay = obj.optLong(
                    "dateEpochDay",
                    runCatching { java.time.LocalDate.parse(rawDateIso).toEpochDay() }
                        .getOrDefault(DateCalendarUtils.todayEpochDay())
                )
                val dateIso = rawDateIso.ifBlank { DateCalendarUtils.formatIsoDate(epochDay) }
                val createdAt = obj.optLong(
                    "createdAtMillis",
                    obj.optLong("timestampMillis", System.currentTimeMillis())
                )
                val pulse = obj.optInt("pulseBpm", obj.optInt("heartRateBpm", 72))
                add(
                    BloodPressureRecord(
                        id = obj.optString("id", "bp_$i"),
                        dateIso = dateIso,
                        dateEpochDay = epochDay,
                        timeHHmm = obj.optString("timeHHmm", "08:00"),
                        systolic = sys,
                        diastolic = dia,
                        pulseBpm = pulse,
                        notes = obj.optString("notes", ""),
                        privacyScope = obj.optString("privacyScope", PrivacyScope.PERSONAL),
                        memberId = obj.optString("memberId", ""),
                        memberName = obj.optString("memberName", ""),
                        createdAtMillis = createdAt
                    )
                )
            }
        }
    }

    private fun parseInsulinFromJsonArray(arr: JSONArray): List<InsulinRecord> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val dose = obj.optInt("doseUnits", obj.optInt("units", 0))
                if (dose <= 0) continue
                val rawDateIso = obj.optString("dateIso", "")
                val epochDay = obj.optLong(
                    "dateEpochDay",
                    runCatching { java.time.LocalDate.parse(rawDateIso).toEpochDay() }
                        .getOrDefault(DateCalendarUtils.todayEpochDay())
                )
                val dateIso = rawDateIso.ifBlank { DateCalendarUtils.formatIsoDate(epochDay) }
                val timeHHmm = obj.optString("timeHHmm", obj.optString("timeFormatted", "08:00")).ifBlank { "08:00" }
                val site = InsulinSiteCatalog.normalizeSite(
                    obj.optString("site", obj.optString("injectionSite", InsulinSiteCatalog.ABDOMEN_ESQ))
                )
                val createdAt = obj.optLong("createdAtMillis", obj.optLong("timestampEpochMillis", System.currentTimeMillis()))
                add(
                    InsulinRecord(
                        id = obj.optString("id", "ins_$i"),
                        householdId = obj.optString("householdId", ""),
                        dateIso = dateIso,
                        dateEpochDay = epochDay,
                        timeHHmm = timeHHmm,
                        insulinType = obj.optString("insulinType", InsulinTypeCatalog.BASAL),
                        doseUnits = dose,
                        site = site,
                        notes = obj.optString("notes", ""),
                        memberId = obj.optString("memberId", ""),
                        memberName = obj.optString("memberName", ""),
                        createdAtMillis = createdAt
                    )
                )
            }
        }
    }

    private fun parseDiaryEntriesFromJsonArray(arr: JSONArray): List<PrivateDiaryEntry> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val text = obj.optString("freeText", "").trim()
                if (text.isEmpty()) continue
                val tagsArr = obj.optJSONArray("symptomTags") ?: JSONArray()
                val tags = (0 until tagsArr.length()).map { tagsArr.optString(it) }.filter { it.isNotBlank() }
                add(
                    PrivateDiaryEntry(
                        id = obj.optString("id", "diary_$i"),
                        userId = obj.optString("userId", LocalOfflineStore.LOCAL_USER_ID),
                        dateIso = obj.optString("dateIso", LocalDate.now().toString()),
                        epochDay = obj.optLong("epochDay", LocalDate.now().toEpochDay()),
                        hour = obj.optInt("hour", 9),
                        minute = obj.optInt("minute", 0),
                        moodId = obj.optString("moodId", "CALM"),
                        symptomTags = tags,
                        freeText = text,
                        createdAtEpochMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun parseSupportLettersFromJsonArray(arr: JSONArray): List<SupportLetterRecord> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val content = obj.optString("content", "").trim()
                if (content.isEmpty()) continue
                add(
                    SupportLetterRecord(
                        id = obj.optString("id", "letter_$i"),
                        userId = obj.optString("userId", LocalOfflineStore.LOCAL_USER_ID),
                        dateIso = obj.optString("dateIso", LocalDate.now().toString()),
                        timeFormatted = obj.optString("timeFormatted", "12:00"),
                        title = obj.optString("title", "Carta de Apoio"),
                        content = content,
                        moodSummaryUsed = obj.optString("moodSummaryUsed", ""),
                        generatedViaCloudAi = obj.optBoolean("generatedViaCloudAi", false),
                        createdAtEpochMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun parseDiaryLettersFromJsonArray(arr: JSONArray): List<DiaryLetterRecord> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val content = obj.optString("content", "").trim()
                if (content.isEmpty()) continue
                add(
                    DiaryLetterRecord(
                        id = obj.optString("id", "dletter_$i"),
                        authorUserId = obj.optString("authorUserId", LocalOfflineStore.LOCAL_USER_ID),
                        authorName = obj.optString("authorName", "Família"),
                        recipientLabel = obj.optString("recipientLabel", "Para o Bebê"),
                        dateIso = obj.optString("dateIso", LocalDate.now().toString()),
                        timeFormatted = obj.optString("timeFormatted", "12:00"),
                        title = obj.optString("title", "Carta do Diário"),
                        content = content,
                        sharedWithFamily = obj.optBoolean("sharedWithFamily", true),
                        createdAtEpochMs = obj.optLong("createdAtEpochMs", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun parseDoctorQuestionsFromJsonArray(arr: JSONArray): List<DoctorQuestionItem> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val qText = obj.optString("questionText", "").trim()
                if (qText.isEmpty()) continue
                add(
                    DoctorQuestionItem(
                        id = obj.optString("id", "dq_$i"),
                        questionText = qText,
                        specialtyOrDoctor = obj.optString("specialtyOrDoctor", ""),
                        memberId = obj.optString("memberId", ""),
                        memberName = obj.optString("memberName", ""),
                        dateIso = obj.optString("dateIso", DateCalendarUtils.todayIsoDate()),
                        answeredInConsultation = obj.optBoolean("answeredInConsultation", false),
                        answerNotes = obj.optString("answerNotes", ""),
                        createdAtMillis = obj.optLong("createdAtMillis", System.currentTimeMillis())
                    )
                )
            }
        }
    }

    private fun parseTrackersFromJsonArray(arr: JSONArray): List<DailyTrackerHabit> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val title = obj.optString("title", "").trim()
                val id = obj.optString("id", "").trim()
                if (title.isEmpty() || id.isEmpty()) continue
                add(
                    DailyTrackerHabit(
                        id = id,
                        title = title,
                        emoji = obj.optString("emoji", "💧"),
                        unit = obj.optString("unit", "un"),
                        targetValue = obj.optInt("targetValue", 1).coerceAtLeast(1),
                        stepValue = obj.optInt("stepValue", 1).coerceAtLeast(1),
                        colorHex = obj.optLong("colorHex", 0xFF0B6E4F),
                        privacyScope = obj.optString("privacyScope", PrivacyScope.PERSONAL)
                    )
                )
            }
        }
    }

    private fun parseTrackerProgressFromJsonObject(obj: JSONObject): Map<String, Map<String, Int>> {
        val result = mutableMapOf<String, Map<String, Int>>()
        val dateKeys = obj.keys()
        while (dateKeys.hasNext()) {
            val dateIso = dateKeys.next()
            val dayObj = obj.optJSONObject(dateIso) ?: continue
            val dayMap = mutableMapOf<String, Int>()
            val habitKeys = dayObj.keys()
            while (habitKeys.hasNext()) {
                val habitId = habitKeys.next()
                dayMap[habitId] = dayObj.optInt(habitId, 0).coerceAtLeast(0)
            }
            if (dayMap.isNotEmpty()) result[dateIso] = dayMap
        }
        return result
    }

    private fun parsePregnancyChecklistFromJsonArray(arr: JSONArray): List<PregnancyChecklistItem> {
        return buildList {
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                val id = obj.optString("id", "").trim()
                val title = obj.optString("title", "").trim()
                if (id.isEmpty() || title.isEmpty()) continue
                add(
                    PregnancyChecklistItem(
                        id = id,
                        title = title,
                        trimester = obj.optInt("trimester", 1).coerceIn(1, 3),
                        recommendedWeek = obj.optInt("recommendedWeek", 12).coerceIn(1, 42),
                        completed = obj.optBoolean("completed", false),
                        notes = obj.optString("notes", ""),
                        suggestedFinanceCategory = obj.optString("suggestedFinanceCategory", "Exames"),
                        estimatedCostBrl = obj.optDouble("estimatedCostBrl", 0.0).coerceAtLeast(0.0)
                    )
                )
            }
        }
    }
}
