package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import java.util.UUID

/**
 * Escopos de privacidade para tarefas da agenda e transações financeiras.
 */
object PrivacyScope {
    const val FAMILY = "FAMILY"               // Compartilhado com todos os membros da família
    const val PERSONAL = "PERSONAL"           // Privado: visível apenas para o criador
    const val COUPLE = "COUPLE"               // Visível apenas para administradores/casal
    const val ASSIGNED_ONLY = "ASSIGNED_ONLY" // Visível apenas para o criador e responsável designado

    fun labelPt(scope: String): String = when (scope) {
        PERSONAL -> "Pessoal (Privado)"
        COUPLE -> "Casal / Administradores"
        ASSIGNED_ONLY -> "Apenas Responsáveis"
        else -> "Toda a Família"
    }
}

/**
 * Modos de divisão de valores entre membros da família nas despesas e contas fixas.
 */
object SplitMode {
    const val NONE = "NONE"                   // Sem divisão (100% no responsável)
    const val EQUAL = "EQUAL"                 // Divisão igualitária (50/50, etc.)
    const val PERCENTAGE = "PERCENTAGE"       // Divisão proporcional por porcentagem (%)
    const val CUSTOM_AMOUNT = "CUSTOM_AMOUNT" // Divisão por valor fixo (R$) para cada membro

    fun labelPt(mode: String): String = when (mode) {
        EQUAL -> "Divisão Igualitária"
        PERCENTAGE -> "Por Porcentagem (%)"
        CUSTOM_AMOUNT -> "Valor Fixo por Membro"
        else -> "Sem Divisão (Individual/Família)"
    }
}

/**
 * Cota individual de um membro na divisão de uma despesa ou conta fixa.
 */
@Keep
@IgnoreExtraProperties
data class ExpenseSplitShare(
    val memberId: String = "",
    val memberName: String = "",
    val memberColorHex: Long = 0xFF0E7C5B,
    val memberEmoji: String = "🌿",
    val percentage: Double = 100.0,
    val shareAmountBrl: Double = 0.0,
    val settled: Boolean = false
)

/**
 * Identificação visual resumida de um membro da família para exibição em avatares, tarefas e gastos.
 */
@Keep
@IgnoreExtraProperties
data class FamilyMemberBadge(
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarBase64: String = "",
    val colorHex: Long = 0xFF0E7C5B,
    val avatarEmoji: String = "🌿",
    val role: String = "ADMIN",
    val isCurrentUser: Boolean = false
)

/**
 * Ritmo da Rotina do Usuário (Passo 1 - Perfil Modular)
 */
object RoutineRhythm {
    const val FIXA = "FIXA"         // Horário padrão de acordar e dormir
    const val ELASTICA = "ELASTICA" // O dia só começa quando o usuário clica em "Acordei"

    fun labelPt(rhythm: String): String = when (rhythm) {
        ELASTICA -> "Rotina Elástica (Inicia ao clicar em 'Acordei')"
        else -> "Rotina Fixa (Horário padrão de acordar/dormir)"
    }
}

/**
 * Níveis do Mapa de Energia por Turno (Manhã, Tarde, Noite)
 */
object EnergyLevel {
    const val BAIXA = "BAIXA"
    const val MEDIA = "MEDIA"
    const val ALTA = "ALTA"

    fun labelPt(level: String): String = when (level) {
        BAIXA -> "Baixa"
        ALTA -> "Alta"
        else -> "Média"
    }
}

/**
 * Slots oficiais de medição de Monitoramento de Glicemia (6 períodos diários oficiais)
 */
object DiabetesSlotCatalog {
    const val JEJUM = "Jejum"
    const val POS_CAFE_1H = "1h Pós-Café"
    const val ALMOCO = "Almoço"
    const val POS_ALMOCO_1H = "1h Pós-Almoço"
    const val JANTA = "Janta"
    const val POS_JANTA_1H = "1h Pós-Janta"

    // Aliases legados mantidos apontando para os 6 períodos oficiais
    const val PRE_REFEICAO = ALMOCO
    const val POS_CAFE_2H = POS_CAFE_1H
    const val POS_ALMOCO_2H = POS_ALMOCO_1H
    const val POS_LANCHE_1H = POS_ALMOCO_1H
    const val POS_JANTAR_1H = POS_JANTA_1H
    const val POS_JANTAR_2H = POS_JANTA_1H
    const val AO_DEITAR = POS_JANTA_1H
    const val PRE_ALMOCO = ALMOCO
    const val PRE_JANTAR_1H = JANTA
    const val ANTES_DORMIR = POS_JANTA_1H

    val allSlots: List<String> = listOf(
        JEJUM,
        POS_CAFE_1H,
        ALMOCO,
        POS_ALMOCO_1H,
        JANTA,
        POS_JANTA_1H
    )

    val postMealTimerSlots: List<String> = listOf(
        POS_CAFE_1H,
        POS_ALMOCO_1H,
        POS_JANTA_1H
    )

    val defaultSelectedSlots: Set<String> = allSlots.toSet()

    fun normalizeSlot(rawSlot: String): String {
        val clean = rawSlot.trim().lowercase(Locale.ROOT)
        return when {
            clean == "jejum" -> JEJUM
            clean.contains("café") || clean.contains("cafe") -> POS_CAFE_1H
            (clean.contains("pós") || clean.contains("pos") || clean.contains("1h") || clean.contains("2h")) &&
                (clean.contains("almoço") || clean.contains("almoco") || clean.contains("lanche")) -> POS_ALMOCO_1H
            clean.contains("almoço") || clean.contains("almoco") || clean == "pré-refeição" || clean == "pre-refeicao" -> ALMOCO
            (clean.contains("pós") || clean.contains("pos") || clean.contains("1h") || clean.contains("2h")) &&
                (clean.contains("janta") || clean.contains("jantar")) -> POS_JANTA_1H
            clean.contains("dormir") || clean.contains("deitar") || clean.contains("madrugada") -> POS_JANTA_1H
            clean.contains("janta") || clean.contains("jantar") -> JANTA
            else -> JEJUM
        }
    }

    fun slotForPostMealTimer(mealLabel: String, durationSeconds: Int = 3600): String {
        val cleanMeal = mealLabel.lowercase(Locale.ROOT)
        return when {
            cleanMeal.contains("café") || cleanMeal.contains("cafe") -> POS_CAFE_1H
            cleanMeal.contains("janta") || cleanMeal.contains("jantar") -> POS_JANTA_1H
            else -> POS_ALMOCO_1H
        }
    }

    fun postMealSlotAfterPreMeal(slot: String): String? {
        return when (normalizeSlot(slot)) {
            ALMOCO -> POS_ALMOCO_1H
            JANTA -> POS_JANTA_1H
            else -> null
        }
    }

    fun canTrigger1hTimerFromSlot(slot: String): Boolean {
        val norm = normalizeSlot(slot)
        return norm == ALMOCO || norm == JANTA
    }

    fun postMealSlotForPreMeal(slot: String): String {
        return postMealSlotAfterPreMeal(slot) ?: POS_ALMOCO_1H
    }
}

object GlucoseContextCatalog {
    val quickContextChips: List<String> = listOf(
        "Tontura / Suor (Hipo)",
        "Atrasou refeição",
        "Doce / Fruta extra",
        "Estresse / Mal-estar"
    )
    val quickTags: List<String> = quickContextChips
    val quickContexts: List<String> = quickContextChips
}

object InsulinSiteCatalog {
    const val ABDOMEN_ESQ = "Abdômen Esq."
    const val ABDOMEN_DIR = "Abdômen Dir."
    const val COXA_ESQ = "Coxa Esq."
    const val COXA_DIR = "Coxa Dir."
    const val BRACO_ESQ = "Braço Esq."
    const val BRACO_DIR = "Braço Dir."
    const val GLUTEO_ESQ = "Glúteo Esq."
    const val GLUTEO_DIR = "Glúteo Dir."

    val allSites: List<String> = listOf(
        ABDOMEN_ESQ,
        ABDOMEN_DIR,
        COXA_ESQ,
        COXA_DIR,
        BRACO_ESQ,
        BRACO_DIR,
        GLUTEO_ESQ,
        GLUTEO_DIR
    )

    fun normalizeSite(raw: String): String {
        val clean = raw.trim()
        return allSites.firstOrNull { it.equals(clean, ignoreCase = true) } ?: ABDOMEN_ESQ
    }

    fun suggestNextSite(lastSite: String?): String {
        if (lastSite.isNullOrBlank()) return ABDOMEN_ESQ
        val idx = allSites.indexOfFirst { it.equals(lastSite.trim(), ignoreCase = true) }
        if (idx < 0) return ABDOMEN_ESQ
        return allSites[(idx + 1) % allSites.size]
    }
}

object InsulinTypeCatalog {
    const val NPH = "NPH"
    const val REGULAR = "Regular"
    const val GLARGINA = "Glargina (Lantus / Basaglar)"
    const val LISPRO = "Lispro (Humalog)"
    const val ASPARTE = "Asparte (NovoRapid)"
    const val DEGLUDECA = "Degludeca (Tresiba)"

    // Aliases for backward compatibility
    const val BASAL = NPH
    const val RAPIDA = REGULAR
    const val HUMALOG = LISPRO
    const val NOVORAPID = ASPARTE
    const val TRESIBA = DEGLUDECA

    val presetTypes: List<String> = listOf(
        NPH,
        REGULAR,
        GLARGINA,
        LISPRO,
        ASPARTE,
        DEGLUDECA
    )
    val presets: List<String> = presetTypes
}

object SupplyReplenishCatalog {
    val items: List<String> = listOf(
        "Agulhas de insulina",
        "Fitas de glicemia",
        "Lancetas"
    )
}

@Keep
@IgnoreExtraProperties
data class InsulinRecord(
    @DocumentId val id: String = "ins_" + UUID.randomUUID().toString().take(8),
    val householdId: String = "",
    val dateIso: String = "",
    val dateEpochDay: Long = 0L,
    val timeHHmm: String = "08:00",
    val insulinType: String = InsulinTypeCatalog.BASAL,
    val doseUnits: Int = 10,
    val site: String = InsulinSiteCatalog.ABDOMEN_ESQ,
    val notes: String = "",
    val memberId: String = "",
    val memberName: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
) {
    val units: Int
        get() = doseUnits

    val injectionSite: String
        get() = site

    val timeFormatted: String
        get() = timeHHmm

    val timestampEpochMillis: Long
        get() = createdAtMillis

    constructor(
        id: String = "ins_" + UUID.randomUUID().toString().take(8),
        dateIso: String,
        timeFormatted: String,
        insulinType: String,
        units: Int,
        injectionSite: String,
        memberId: String = "",
        memberName: String = "",
        notes: String = "",
        timestampEpochMillis: Long = System.currentTimeMillis()
    ) : this(
        id = id,
        householdId = "",
        dateIso = dateIso,
        dateEpochDay = runCatching { java.time.LocalDate.parse(dateIso).toEpochDay() }.getOrDefault(DateCalendarUtils.todayEpochDay()),
        timeHHmm = timeFormatted,
        insulinType = insulinType,
        doseUnits = units,
        site = InsulinSiteCatalog.normalizeSite(injectionSite),
        notes = notes,
        memberId = memberId,
        memberName = memberName,
        createdAtMillis = timestampEpochMillis
    )
}

@Keep
@IgnoreExtraProperties
data class InsulinScheduleConfig(
    val id: String = "inscfg_" + UUID.randomUUID().toString().take(8),
    val insulinType: String = InsulinTypeCatalog.BASAL,
    val defaultDoseUnits: Int = 10,
    val fixedTimeHHmm: String = "08:00",
    val alarmEnabled: Boolean = true,
    val memberId: String = "",
    val memberName: String = ""
) {
    val defaultUnits: Int
        get() = defaultDoseUnits

    val alarmHour: Int
        get() = fixedTimeHHmm.substringBefore(":").toIntOrNull()?.coerceIn(0, 23) ?: 8

    val alarmMinute: Int
        get() = fixedTimeHHmm.substringAfter(":", "0").toIntOrNull()?.coerceIn(0, 59) ?: 0

    constructor(
        id: String = "inscfg_" + UUID.randomUUID().toString().take(8),
        insulinType: String,
        defaultUnits: Int,
        alarmHour: Int,
        alarmMinute: Int,
        alarmEnabled: Boolean = true,
        memberId: String = "",
        memberName: String = ""
    ) : this(
        id = id,
        insulinType = insulinType,
        defaultDoseUnits = defaultUnits,
        fixedTimeHHmm = String.format(Locale.ROOT, "%02d:%02d", alarmHour.coerceIn(0, 23), alarmMinute.coerceIn(0, 59)),
        alarmEnabled = alarmEnabled,
        memberId = memberId,
        memberName = memberName
    )
}

/**
 * Estado Diário (daily_state por data YYYY-MM-DD)
 */
@Keep
@IgnoreExtraProperties
data class DailyState(
    val dateIso: String = "", // YYYY-MM-DD
    val wokeUpAt: String = "", // HH:mm quando clicou em "Acordei" (vazio se ainda não iniciou na rotina Elástica)
    val wokeUpTimestampMillis: Long = 0L,
    val hardDayModeActive: Boolean = false, // "Modo Dia Difícil" ativo na data
    val streakFrozen: Boolean = false,      // Congela o contador de sequência sem penalidade
    val updatedAtMillis: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val avatarBase64: String = "",
    val householdId: String = "",
    val themeMode: String = "SYSTEM",
    val baseCurrency: String = "BRL",
    // Campos de identificação visual do membro
    val memberColorHex: Long = 0xFF0E7C5B,
    val avatarEmoji: String = "🌿",
    val avatarInitials: String = "FA",
    val memberRole: String = "ADMIN", // ADMIN, ADULT, TEEN, CHILD
    val defaultSplitPercentage: Double = 50.0,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val uid: String
        get() = userId.ifBlank { id }
}

/**
 * Conta Bancária / Carteira cadastrada pelo usuário (Individual ou Familiar).
 */
@Keep
@IgnoreExtraProperties
data class BankAccount(
    val id: String = "",
    val name: String = "",
    val institution: String = name,
    val institutionColorHex: Long = 0xFF820AD1,
    val colorHex: Long = institutionColorHex,
    val iconEmoji: String = "🏦",
    val emoji: String = iconEmoji,
    val initialBalanceBrl: Double = 0.0,
    val currentBalanceBrl: Double = initialBalanceBrl,
    val creditLimitBrl: Double = 0.0,
    val closingDay: Int = 0,
    val dueDay: Int = 0,
    val usedCreditLimitBrl: Double = 0.0,
    val availableCreditLimitBrl: Double = creditLimitBrl,
    val openInvoiceBrl: Double = 0.0,
    val limitAlertThresholdPercent: Int = 80,
    val closingDueAlarmEnabled: Boolean = true,
    val privacyScope: String = PrivacyScope.FAMILY,
    val ownerUserId: String = ""
) {
    val creditLimitUsagePercent: Int
        get() = if (isCashOrWallet() || creditLimitBrl <= 0.0) {
            0
        } else {
            ((usedCreditLimitBrl / creditLimitBrl) * 100.0).toInt().coerceIn(0, 999)
        }

    val isOverLimitAlertThreshold: Boolean
        get() = !isCashOrWallet() &&
            creditLimitBrl > 0.0 &&
            limitAlertThresholdPercent in 1..100 &&
            creditLimitUsagePercent >= limitAlertThresholdPercent

    fun isVisibleToUser(currentUserId: String): Boolean {
        if (privacyScope != PrivacyScope.PERSONAL) return true
        if (currentUserId.isBlank() || ownerUserId.isBlank()) return true
        return ownerUserId == currentUserId
    }

    fun isCashOrWallet(): Boolean {
        val lowerName = name.trim().lowercase(Locale.ROOT)
        val lowerInst = institution.trim().lowercase(Locale.ROOT)
        return id == "acc_cash" ||
            id == "acc_dinheiro" ||
            lowerName.contains("dinheiro") ||
            lowerName.contains("carteira") ||
            lowerInst.contains("dinheiro") ||
            lowerInst.contains("carteira")
    }

    fun sanitized(): BankAccount {
        return if (isCashOrWallet()) {
            copy(
                creditLimitBrl = 0.0,
                closingDay = 0,
                dueDay = 0,
                usedCreditLimitBrl = 0.0,
                availableCreditLimitBrl = 0.0,
                openInvoiceBrl = 0.0,
                limitAlertThresholdPercent = 0,
                closingDueAlarmEnabled = false
            )
        } else {
            copy(
                limitAlertThresholdPercent = if (limitAlertThresholdPercent <= 0) 80 else limitAlertThresholdPercent.coerceIn(50, 100)
            )
        }
    }
}

/**
 * Fonte única de verdade para a regra de isolamento financeiro:
 * - Se uma conta bancária ou cartão for INDIVIDUAL (PrivacyScope.PERSONAL),
 *   100% das despesas, receitas, transferências e faturas ligadas a ela são obrigatoriamente INDIVIDUAL.
 * - Contas Individuais de um membro ficam ocultas para outros membros da casa.
 */
object FinanceScopeResolver {
    fun isAccountPersonal(account: BankAccount?): Boolean {
        return account?.privacyScope == PrivacyScope.PERSONAL
    }

    fun isScopeLockedToPersonal(
        accountId: String,
        destinationAccountId: String = "",
        accounts: List<BankAccount>
    ): Boolean {
        val srcPersonal = accountId.isNotBlank() &&
            accounts.any { it.id == accountId && it.privacyScope == PrivacyScope.PERSONAL }
        val dstPersonal = destinationAccountId.isNotBlank() &&
            accounts.any { it.id == destinationAccountId && it.privacyScope == PrivacyScope.PERSONAL }
        return srcPersonal || dstPersonal
    }

    fun lockedPersonalAccountName(
        accountId: String,
        destinationAccountId: String = "",
        accounts: List<BankAccount>
    ): String? {
        val src = if (accountId.isNotBlank()) {
            accounts.firstOrNull { it.id == accountId && it.privacyScope == PrivacyScope.PERSONAL }
        } else null
        if (src != null) return src.name.ifBlank { src.institution }
        val dst = if (destinationAccountId.isNotBlank()) {
            accounts.firstOrNull { it.id == destinationAccountId && it.privacyScope == PrivacyScope.PERSONAL }
        } else null
        return dst?.let { it.name.ifBlank { it.institution } }
    }

    fun resolveTransactionScope(
        requestedScope: String,
        accountId: String,
        destinationAccountId: String = "",
        accounts: List<BankAccount>
    ): String {
        if (isScopeLockedToPersonal(accountId, destinationAccountId, accounts)) {
            return PrivacyScope.PERSONAL
        }
        return when (requestedScope) {
            PrivacyScope.PERSONAL,
            PrivacyScope.FAMILY,
            PrivacyScope.COUPLE,
            PrivacyScope.ASSIGNED_ONLY -> requestedScope
            else -> PrivacyScope.FAMILY
        }
    }

    fun resolveOwnerForAccount(
        accountId: String,
        destinationAccountId: String = "",
        accounts: List<BankAccount>,
        fallbackUserId: String
    ): String {
        val srcOwner = if (accountId.isNotBlank()) {
            accounts.firstOrNull { it.id == accountId && it.privacyScope == PrivacyScope.PERSONAL }?.ownerUserId.orEmpty()
        } else ""
        if (srcOwner.isNotBlank()) return srcOwner
        val dstOwner = if (destinationAccountId.isNotBlank()) {
            accounts.firstOrNull { it.id == destinationAccountId && it.privacyScope == PrivacyScope.PERSONAL }?.ownerUserId.orEmpty()
        } else ""
        return dstOwner.ifBlank { fallbackUserId }
    }

    fun resolveEffectiveTransactionScope(
        tx: FinanceTransaction,
        accountsById: Map<String, BankAccount>
    ): String {
        if (tx.privacyScope == PrivacyScope.PERSONAL) return PrivacyScope.PERSONAL
        val srcPersonal = tx.accountId.isNotBlank() && accountsById[tx.accountId]?.privacyScope == PrivacyScope.PERSONAL
        val dstPersonal = tx.destinationAccountId.isNotBlank() && accountsById[tx.destinationAccountId]?.privacyScope == PrivacyScope.PERSONAL
        if (srcPersonal || dstPersonal) return PrivacyScope.PERSONAL
        return tx.privacyScope.ifBlank { PrivacyScope.FAMILY }
    }

    fun isTransactionVisibleToUser(
        tx: FinanceTransaction,
        accountsById: Map<String, BankAccount>,
        currentUserId: String
    ): Boolean {
        val effectiveScope = resolveEffectiveTransactionScope(tx, accountsById)
        if (effectiveScope != PrivacyScope.PERSONAL) return true
        if (currentUserId.isBlank()) return true
        val linkedAccOwner = accountsById[tx.accountId]?.takeIf { it.privacyScope == PrivacyScope.PERSONAL }?.ownerUserId.orEmpty()
            .ifBlank { accountsById[tx.destinationAccountId]?.takeIf { it.privacyScope == PrivacyScope.PERSONAL }?.ownerUserId.orEmpty() }
        if (linkedAccOwner.isNotBlank()) {
            return linkedAccOwner == currentUserId
        }
        if (tx.userId.isBlank() && tx.responsibleMemberId.isBlank()) return true
        return tx.userId == currentUserId || tx.responsibleMemberId == currentUserId
    }

    fun filterVisibleAccounts(
        accounts: List<BankAccount>,
        currentUserId: String,
        scopeFilter: String = "ALL"
    ): List<BankAccount> {
        return accounts.filter { acc ->
            acc.isVisibleToUser(currentUserId) && when (scopeFilter) {
                PrivacyScope.FAMILY -> acc.privacyScope != PrivacyScope.PERSONAL
                PrivacyScope.PERSONAL -> acc.privacyScope == PrivacyScope.PERSONAL
                else -> true
            }
        }
    }

    fun filterVisibleTransactions(
        transactions: List<FinanceTransaction>,
        accounts: List<BankAccount>,
        currentUserId: String,
        scopeFilter: String = "ALL"
    ): List<FinanceTransaction> {
        val accountsById = accounts.associateBy { it.id }
        return transactions.filter { tx ->
            if (!isTransactionVisibleToUser(tx, accountsById, currentUserId)) return@filter false
            val effectiveScope = resolveEffectiveTransactionScope(tx, accountsById)
            when (scopeFilter) {
                PrivacyScope.FAMILY -> effectiveScope != PrivacyScope.PERSONAL
                PrivacyScope.PERSONAL -> effectiveScope == PrivacyScope.PERSONAL
                else -> true
            }
        }
    }

    fun findTransactionsNeedingPersonalMigration(
        transactions: List<FinanceTransaction>,
        accounts: List<BankAccount>
    ): List<FinanceTransaction> {
        val personalAccountIds = accounts
            .filter { it.privacyScope == PrivacyScope.PERSONAL && it.id.isNotBlank() }
            .map { it.id }
            .toSet()
        if (personalAccountIds.isEmpty()) return emptyList()
        return transactions.filter { tx ->
            val linkedToPersonal = (tx.accountId.isNotBlank() && tx.accountId in personalAccountIds) ||
                (tx.destinationAccountId.isNotBlank() && tx.destinationAccountId in personalAccountIds)
            linkedToPersonal && tx.privacyScope != PrivacyScope.PERSONAL
        }
    }
}

@Keep
data class ProjectionLineItem(
    val title: String,
    val subtitle: String,
    val amountBrl: Double,
    val sourceType: String // "CREDIT_INSTALLMENT", "SUBSCRIPTION", "RECURRING_EXPENSE", "LOAN_INSTALLMENT"
)

@Keep
data class MonthlyProjectionSummary(
    val yearMonth: String,
    val creditInstallmentsBrl: Double,
    val recurringFixedBrl: Double,
    val loanInstallmentsBrl: Double,
    val items: List<ProjectionLineItem>
) {
    val totalProjectedBrl: Double
        get() = creditInstallmentsBrl + recurringFixedBrl + loanInstallmentsBrl

    val totalCommittedBrl: Double
        get() = totalProjectedBrl

    val recurringBillsBrl: Double
        get() = recurringFixedBrl

    val monthLabelPt: String
        get() = DateCalendarUtils.formatYearMonthDisplay(yearMonth)
}

object BankAccountCatalog {
    fun defaultAccounts(): List<BankAccount> = emptyList()

    fun ensureDefaultAccounts(accounts: List<BankAccount>): List<BankAccount> {
        return if (accounts.isNotEmpty()) accounts else listOf(
            BankAccount(id = "acc_nubank", name = "Nubank", institution = "Nubank", iconEmoji = "🟣", emoji = "🟣")
        )
    }

    val presetInstitutions: List<Triple<String, String, Long>> = listOf(
        Triple("Nubank", "🟣", 0xFF820AD1),
        Triple("Itaú", "🟠", 0xFFEC7000),
        Triple("Bradesco", "🔴", 0xFFCC092F),
        Triple("Santander", "🔴", 0xFFEC0000),
        Triple("Banco do Brasil", "🟡", 0xFFF8D117),
        Triple("Caixa", "🔵", 0xFF005CA9),
        Triple("Inter", "🟠", 0xFFFF7A00),
        Triple("PicPay", "🟢", 0xFF11C76F),
        Triple("Mercado Pago", "🔵", 0xFF009EE3),
        Triple("C6 Bank", "⚫", 0xFF242424),
        Triple("Dinheiro / Carteira", "💵", 0xFF0B6E4F)
    )

    /**
     * Calcula o saldo atual e o limite de crédito utilizado/disponível de cada conta bancária:
     * - Saldo = initialBalanceBrl
     *         + Soma(INCOME vinculados à conta)
     *         - Soma(EXPENSE vinculados à conta onde !isCreditCard OU isPaid == true)
     *         - Soma(TRANSFER onde accountId == conta)
     *         + Soma(TRANSFER onde destinationAccountId == conta)
     * - Limite Usado = Soma de todas as compras no crédito em aberto (!isPaid) vinculadas à conta (todas as parcelas futuras)
     * - Limite Disponível = (creditLimitBrl - usedCreditLimitBrl).coerceAtLeast(0.0)
     */
    fun calculateCurrentBalances(
        accounts: List<BankAccount>,
        transactions: List<FinanceTransaction>,
        currentYearMonth: String = DateCalendarUtils.currentYearMonth()
    ): List<BankAccount> {
        if (accounts.isEmpty()) return emptyList()
        val effectiveAccounts = accounts.map { it.sanitized() }
        return effectiveAccounts.map { acc ->
            var balance = acc.initialBalanceBrl
            var usedCredit = 0.0
            var openInvoiceCurrentMonth = 0.0
            for (tx in transactions) {
                val txAccId = tx.accountId.trim()
                if (txAccId.isBlank() && tx.destinationAccountId.isBlank()) continue
                when (tx.type) {
                    "INCOME" -> {
                        if (txAccId == acc.id && tx.isPaid) {
                            balance += tx.amountBrl
                        }
                    }
                    "EXPENSE" -> {
                        if (!tx.isCreditCard) {
                            if (txAccId == acc.id && tx.isPaid) {
                                balance -= tx.amountBrl
                            }
                        } else if (tx.isPaid) {
                            val payerAccId = tx.destinationAccountId.ifBlank { txAccId }
                            if (payerAccId == acc.id) {
                                balance -= tx.amountBrl
                            }
                        }
                        if (!acc.isCashOrWallet() && txAccId == acc.id && tx.isCreditCard && !tx.isPaid) {
                            usedCredit += tx.amountBrl
                            if (currentYearMonth.isBlank() || tx.yearMonth == currentYearMonth) {
                                openInvoiceCurrentMonth += tx.amountBrl
                            }
                        }
                    }
                    "TRANSFER" -> {
                        if (txAccId == acc.id) {
                            balance -= tx.amountBrl
                        }
                        if (tx.destinationAccountId == acc.id) {
                            balance += tx.amountBrl
                        }
                    }
                }
            }
            val resolvedColor = if (acc.colorHex != 0L) acc.colorHex else acc.institutionColorHex
            val resolvedEmoji = acc.emoji.ifBlank { acc.iconEmoji.ifBlank { "🏦" } }
            val resolvedInst = acc.institution.ifBlank { acc.name }
            val isCash = acc.isCashOrWallet()
            val safeLimit = if (isCash) 0.0 else acc.creditLimitBrl.coerceAtLeast(0.0)
            val availableLimit = if (isCash) 0.0 else (safeLimit - usedCredit).coerceAtLeast(0.0)
            val safeClosingDay = if (isCash || safeLimit <= 0.0) 0 else acc.closingDay.coerceIn(1, 31)
            val safeDueDay = if (isCash || safeLimit <= 0.0) 0 else acc.dueDay.coerceIn(1, 31)
            acc.copy(
                institution = resolvedInst,
                institutionColorHex = resolvedColor,
                colorHex = resolvedColor,
                iconEmoji = resolvedEmoji,
                emoji = resolvedEmoji,
                currentBalanceBrl = balance,
                creditLimitBrl = safeLimit,
                closingDay = safeClosingDay,
                dueDay = safeDueDay,
                usedCreditLimitBrl = if (isCash) 0.0 else usedCredit,
                availableCreditLimitBrl = availableLimit,
                openInvoiceBrl = if (isCash) 0.0 else openInvoiceCurrentMonth
            )
        }
    }

    fun openInvoiceForMonthBrl(
        accountId: String,
        yearMonth: String,
        transactions: List<FinanceTransaction>
    ): Double {
        return transactions
            .filter {
                it.type == "EXPENSE" &&
                    it.isCreditCard &&
                    !it.isPaid &&
                    it.yearMonth == yearMonth &&
                    (accountId.isBlank() || it.accountId == accountId)
            }
            .sumOf { it.amountBrl }
    }

    fun futureInvoicesByYearMonth(
        accountId: String,
        currentYearMonth: String,
        transactions: List<FinanceTransaction>
    ): List<Pair<String, Double>> {
        return transactions
            .filter {
                it.type == "EXPENSE" &&
                    it.isCreditCard &&
                    !it.isPaid &&
                    it.yearMonth.isNotBlank() &&
                    it.yearMonth > currentYearMonth &&
                    (accountId.isBlank() || it.accountId == accountId)
            }
            .groupBy { it.yearMonth }
            .map { (ym, list) -> ym to list.sumOf { it.amountBrl } }
            .filter { it.second > 0.009 }
            .sortedBy { it.first }
    }

    fun totalFutureInvoicesBrl(
        accountId: String,
        currentYearMonth: String,
        transactions: List<FinanceTransaction>
    ): Double {
        return futureInvoicesByYearMonth(accountId, currentYearMonth, transactions).sumOf { it.second }
    }

    /**
     * Constrói a Projeção dos Próximos 6 Meses somando mês a mês:
     * 1. Parcelas futuras de compras parceladas no cartão
     * 2. Contas fixas recorrentes + despesas marcadas como recorrentes/assinaturas
     * 3. Parcelas futuras de empréstimos "A Pagar"
     */
    fun buildSixMonthProjection(
        baseYearMonth: String,
        transactions: List<FinanceTransaction>,
        subscriptions: List<SubscriptionBill>,
        loans: List<LoanRecord>
    ): List<MonthlyProjectionSummary> {
        val activeSubs = subscriptions.filter { it.active }
        val activeSubTitlesLower = activeSubs.map { it.title.trim().lowercase(Locale.ROOT) }.toSet()

        // Despesas marcadas com tag "Despesa recorrente / assinatura" no mês base (que não sejam parcelas de cartão nem duplicatas de Contas Fixas)
        val recurringTaggedExpenses = transactions
            .filter {
                it.yearMonth == baseYearMonth &&
                    it.type == "EXPENSE" &&
                    it.isRecurring &&
                    !it.isCreditCard &&
                    it.recurringSourceId.isBlank() &&
                    it.title.trim().lowercase(Locale.ROOT) !in activeSubTitlesLower
            }
            .distinctBy { it.title.trim().lowercase(Locale.ROOT) }

        val activePayableLoans = loans.filter {
            it.role == "PAYABLE" && !it.isSettled && it.remainingAmountBrl > 0.009
        }

        return (1..6).map { offset ->
            val targetYm = DateCalendarUtils.shiftYearMonth(baseYearMonth, offset)
            val items = mutableListOf<ProjectionLineItem>()

            // 1. Parcelas futuras de cartão de crédito naquele mês
            val cardInstallments = transactions.filter {
                it.yearMonth == targetYm &&
                    it.type == "EXPENSE" &&
                    it.isCreditCard &&
                    !it.isPaid
            }
            cardInstallments.forEach { tx ->
                items.add(
                    ProjectionLineItem(
                        title = tx.title,
                        subtitle = "💳 Cartão ${tx.accountName} • ${tx.category}",
                        amountBrl = tx.amountBrl,
                        sourceType = "CREDIT_INSTALLMENT"
                    )
                )
            }
            val creditSum = cardInstallments.sumOf { it.amountBrl }

            // 2. Contas fixas recorrentes + Assinaturas marcadas como recorrentes
            activeSubs.forEach { sub ->
                items.add(
                    ProjectionLineItem(
                        title = sub.title,
                        subtitle = "📅 Conta Fixa • Vence dia ${sub.dueDayOfMonth}",
                        amountBrl = sub.amountBrl,
                        sourceType = "SUBSCRIPTION"
                    )
                )
            }
            recurringTaggedExpenses.forEach { rTx ->
                items.add(
                    ProjectionLineItem(
                        title = rTx.title,
                        subtitle = "🔁 Assinatura / Recorrente • ${rTx.accountName}",
                        amountBrl = rTx.amountBrl,
                        sourceType = "RECURRING_EXPENSE"
                    )
                )
            }
            val recurringSum = activeSubs.sumOf { it.amountBrl } + recurringTaggedExpenses.sumOf { it.amountBrl }

            // 3. Parcelas futuras de empréstimos "A Pagar"
            var loansSum = 0.0
            activePayableLoans.forEach { loan ->
                val count = loan.effectiveInstallmentCount
                val projectedLoanAmt = if (count > 0) {
                    val remainingInst = (count - loan.paidInstallments).coerceAtLeast(1)
                    if (offset <= remainingInst) {
                        if (loan.installmentAmountBrl > 0.0) {
                            val remainingAfterPrior = (loan.remainingAmountBrl - ((offset - 1) * loan.installmentAmountBrl)).coerceAtLeast(0.0)
                            if (remainingAfterPrior > 0.009) {
                                loan.installmentAmountBrl.coerceAtMost(remainingAfterPrior)
                            } else 0.0
                        } else {
                            loan.estimatedInstallmentBrl.coerceAtMost(loan.remainingAmountBrl)
                        }
                    } else 0.0
                } else if (loan.singleDueDateEpochDay > 0L) {
                    val dueYm = DateCalendarUtils.yearMonthFromEpochDay(loan.singleDueDateEpochDay)
                    if (dueYm == targetYm) loan.remainingAmountBrl else 0.0
                } else 0.0

                if (projectedLoanAmt > 0.009) {
                    loansSum += projectedLoanAmt
                    val instNumber = (loan.paidInstallments + offset).coerceAtMost(if (count > 0) count else 1)
                    val instLabel = if (count > 0) "Parcela $instNumber/$count" else "Vencimento único"
                    items.add(
                        ProjectionLineItem(
                            title = loan.title,
                            subtitle = "🤝 Empréstimo ($instLabel) • Dia ${loan.dueDayOfMonth}",
                            amountBrl = projectedLoanAmt,
                            sourceType = "LOAN_INSTALLMENT"
                        )
                    )
                }
            }

            MonthlyProjectionSummary(
                yearMonth = targetYm,
                creditInstallmentsBrl = creditSum,
                recurringFixedBrl = recurringSum,
                loanInstallmentsBrl = loansSum,
                items = items.sortedByDescending { it.amountBrl }
            )
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Household(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val name: String = "Família Omni",
    val ownerId: String = "",
    val memberUids: List<String> = emptyList(),
    val inviteOpen: Boolean = false,
    val migratedTo: String = "",
    val monthlyIncomeBrl: Double = 0.0,
    val needsPercentage: Long = 60L,
    val wantsPercentage: Long = 20L,
    val savingsPercentage: Long = 20L,
    val defaultSplitMode: String = SplitMode.EQUAL,
    val members: List<FamilyMemberBadge> = emptyList(),
    val bankAccounts: List<BankAccount> = emptyList(),
    val categoryBudgetsBrl: Map<String, Double> = emptyMap(),
    val customCategories: List<String> = emptyList(),
    val muralItems: List<FamilyMuralItem> = emptyList(),
    val insulinConfigs: List<InsulinScheduleConfig> = emptyList(),
    val pregnancyDppDate: String = "",
    val pregnancyComparisonMode: String = "TODOS",
    val babyName: String = "",
    val babyGender: String = "SURPRESA",
    val geminiApiKey: String = "",
    val priceSearchCity: String = "Rio de Janeiro - RJ",
    val memberHealthSettings: Map<String, Map<String, Boolean>> = emptyMap(),
    val brokerageCashByScope: Map<String, Double> = emptyMap(),
    val investmentClassTargets: Map<String, Double> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    /**
     * Retorna a lista oficial de membros da família deduplicada e normalizada,
     * sem placeholders genéricos ("Você", "VO", "Família" ou vazio) e com cores distintas.
     */
    fun membersWithAssignedColors(
        fallbackProfileName: String = "",
        fallbackProfileColorHex: Long = 0xFF0E7C5B,
        fallbackUserId: String = "",
        fallbackAvatarBase64: String = ""
    ): List<FamilyMemberBadge> {
        val defaultPalette = listOf(
            0xFF0E7C5B, // Esmeralda
            0xFF7B61FF, // Roxo
            0xFF2E7D9B, // Azul Oceano
            0xFFD84B72, // Rosa
            0xFFE07A2E, // Âmbar
            0xFF00897B, // Turquesa
            0xFF5C6BC0, // Índigo
            0xFFC62828  // Coral
        )

        fun isPlaceholderName(raw: String): Boolean {
            val clean = raw.trim().lowercase(Locale.ROOT)
            return clean.isBlank() ||
                clean == "você" ||
                clean == "voce" ||
                clean == "vo" ||
                clean == "família" ||
                clean == "familia" ||
                clean == "membro"
        }

        val cleanFallbackName = fallbackProfileName.trim().takeUnless { isPlaceholderName(it) } ?: ""

        // Deduplicar membros por userId (ou por nome normalizado quando userId estiver vazio ou coincidir)
        val mergedByKey = linkedMapOf<String, FamilyMemberBadge>()
        for (rawMember in members) {
            val isCurrent = (fallbackUserId.isNotBlank() && rawMember.userId == fallbackUserId) || rawMember.isCurrentUser
            val resolvedName = when {
                !isPlaceholderName(rawMember.displayName) -> rawMember.displayName.trim()
                isCurrent && cleanFallbackName.isNotBlank() -> cleanFallbackName
                rawMember.email.isNotBlank() -> rawMember.email.substringBefore('@').replaceFirstChar { it.titlecase(Locale.ROOT) }
                cleanFallbackName.isNotBlank() && members.size == 1 -> cleanFallbackName
                else -> ""
            }
            if (resolvedName.isBlank()) continue

            val normalizedNameKey = resolvedName.lowercase(Locale.ROOT)
            val existingKey = mergedByKey.entries.firstOrNull { (_, existing) ->
                (rawMember.userId.isNotBlank() && existing.userId == rawMember.userId) ||
                    existing.displayName.trim().lowercase(Locale.ROOT) == normalizedNameKey ||
                    (rawMember.email.isNotBlank() && existing.email.equals(rawMember.email, ignoreCase = true))
            }?.key ?: rawMember.userId.ifBlank { normalizedNameKey }

            val previous = mergedByKey[existingKey]
            val mergedAvatar = when {
                rawMember.avatarBase64.isNotBlank() -> rawMember.avatarBase64
                previous?.avatarBase64?.isNotBlank() == true -> previous.avatarBase64
                isCurrent && fallbackAvatarBase64.isNotBlank() -> fallbackAvatarBase64
                else -> ""
            }
            mergedByKey[existingKey] = FamilyMemberBadge(
                userId = rawMember.userId.ifBlank { previous?.userId.orEmpty() }.ifBlank {
                    if (isCurrent) fallbackUserId else ""
                },
                displayName = if (!isPlaceholderName(rawMember.displayName)) rawMember.displayName.trim()
                else previous?.displayName?.takeUnless { isPlaceholderName(it) } ?: resolvedName,
                email = rawMember.email.ifBlank { previous?.email.orEmpty() },
                avatarBase64 = mergedAvatar,
                colorHex = if (rawMember.colorHex != 0L) rawMember.colorHex else (previous?.colorHex ?: 0L),
                avatarEmoji = rawMember.avatarEmoji.ifBlank { previous?.avatarEmoji ?: "🌿" },
                role = rawMember.role.ifBlank { previous?.role ?: "ADMIN" },
                isCurrentUser = isCurrent || (previous?.isCurrentUser == true)
            )
        }

        val rawList = if (mergedByKey.isNotEmpty()) {
            mergedByKey.values.toList()
        } else if (cleanFallbackName.isNotBlank()) {
            listOf(
                FamilyMemberBadge(
                    userId = fallbackUserId.ifBlank { ownerId.ifBlank { "member_admin" } },
                    displayName = cleanFallbackName,
                    avatarBase64 = fallbackAvatarBase64,
                    colorHex = if (fallbackProfileColorHex != 0L) fallbackProfileColorHex else defaultPalette[0],
                    avatarEmoji = "🌿",
                    role = "ADMIN",
                    isCurrentUser = true
                )
            )
        } else {
            emptyList()
        }

        val usedColors = mutableSetOf<Long>()
        return rawList.mapIndexed { index, member ->
            val cleanColor = if (member.colorHex != 0L && !usedColors.contains(member.colorHex)) {
                member.colorHex
            } else {
                defaultPalette.firstOrNull { !usedColors.contains(it) }
                    ?: defaultPalette[index % defaultPalette.size]
            }
            usedColors.add(cleanColor)
            member.copy(
                displayName = member.displayName.trim(),
                colorHex = cleanColor
            )
        }
    }
}

/**
 * Recorrência de tarefas da Agenda (Passo 2 & Parte 3)
 */
object TaskRecurrence {
    const val ONCE = "ONCE"               // Única
    const val DAILY = "DAILY"             // Diária
    const val WEEKDAYS = "WEEKDAYS"       // Seg a Sex
    const val CUSTOM_DAYS = "CUSTOM_DAYS" // Dias da Semana específicos
    const val WEEKLY = "WEEKLY"           // Semanal
    const val BIWEEKLY = "BIWEEKLY"       // Quinzenal
    const val MONTHLY = "MONTHLY"         // Mensal

    fun labelPt(recurrence: String): String = when (recurrence) {
        DAILY -> "Diária"
        WEEKDAYS -> "Seg a Sex"
        CUSTOM_DAYS -> "Dias da Semana"
        WEEKLY -> "Semanal"
        BIWEEKLY -> "Quinzenal"
        MONTHLY -> "Mensal"
        else -> "Única"
    }

    val allOptions: List<Pair<String, String>> = listOf(
        ONCE to "Única",
        DAILY to "Diária",
        WEEKDAYS to "Seg a Sex",
        CUSTOM_DAYS to "Dias da Semana",
        WEEKLY to "Semanal",
        BIWEEKLY to "Quinzenal",
        MONTHLY to "Mensal"
    )
}

/**
 * Subtarefa / item de checklist de uma tarefa da Agenda (Passo 2)
 */
@Keep
@IgnoreExtraProperties
data class SubtaskItem(
    val id: String = "",
    val title: String = "",
    val done: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val householdId: String = "",
    val title: String = "",
    val notes: String = "",
    val location: String = "", // Local opcional da tarefa/evento
    val category: String = "Finanças",
    val priority: String = "MEDIUM",
    val isEssential: Boolean = false, // Tarefa essencial / inegociável (mantida visível no Modo Dia Difícil)
    val dateEpochDay: Long = 0L,
    val endDateEpochDay: Long = 0L,   // Data final opcional do período (se > dateEpochDay, tarefa abrange o intervalo)
    val yearMonth: String = "",
    val alarmHour: Long = 9L,
    val alarmMinute: Long = 0L,
    val alarmEnabled: Boolean = false,
    val completed: Boolean = false,
    val completedDates: List<String> = emptyList(), // Datas concluídas no formato yyyy-MM-dd
    val recurrenceWeekdays: List<Int> = emptyList(), // Dias da semana ISO (1=Seg .. 7=Dom)
    // Passo 2: Time Blocking, Inbox, Subtarefas, Recorrência e Ringtone Individual
    val isInbox: Boolean = false,           // true quando criada sem horário definido -> vai para a aba Inbox
    val durationMinutes: Int = 30,          // Duração em minutos (15, 30, 45, 60, 90 ou custom em horas+minutos)
    val iconEmoji: String = "📋",           // Ícone visual da tarefa na Linha do Tempo
    val taskColorHex: Long = 0xFF0E7C5B,    // Cor escolhida para o bloco da tarefa
    val recurrence: String = TaskRecurrence.ONCE, // ONCE, DAILY, WEEKDAYS, CUSTOM_DAYS, WEEKLY, BIWEEKLY, MONTHLY
    val subtasks: List<SubtaskItem> = emptyList(), // Checklist de subtarefas (ex: 1/3)
    val ringtoneCategory: String = "APP_DEFAULT", // APP_DEFAULT, SUAVE, FOCO, URGENTE, CONTAS, DISCRETO ou URI customizado
    // Escopo de privacidade da tarefa
    val privacyScope: String = PrivacyScope.FAMILY, // FAMILY, PERSONAL, COUPLE, ASSIGNED_ONLY
    val visibleToMemberIds: List<String> = emptyList(),
    // Responsabilidade e identificação visual por membro
    val assignedMemberId: String = "",
    val assignedMemberName: String = "Família",
    val assignedMemberColorHex: Long = 0xFF0E7C5B,
    val assignedMemberEmoji: String = "🌿",
    val createdByName: String = "Família",
    val createdByColorHex: Long = 0xFF0E7C5B,
    val completedByUserId: String = "",
    val completedByName: String = "",
    // Integração Agenda <-> Finanças & Divisão de valores
    val linkedTransactionId: String = "",
    val linkedSubscriptionId: String = "",
    val estimatedCostBrl: Double = 0.0,
    val autoCreateExpenseOnComplete: Boolean = false,
    val splitMode: String = SplitMode.NONE,
    val splitShares: List<ExpenseSplitShare> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val hasDateRange: Boolean
        get() = endDateEpochDay > dateEpochDay && dateEpochDay > 0L

    val isRecurringOrMultiDay: Boolean
        get() = recurrence != TaskRecurrence.ONCE || hasDateRange || recurrenceWeekdays.isNotEmpty()

    fun isCompletedOnDate(targetEpochDay: Long): Boolean {
        val dateIso = DateCalendarUtils.formatIsoDate(targetEpochDay)
        if (completedDates.contains(dateIso)) return true
        return if (!isRecurringOrMultiDay) completed else false
    }

    fun withCompletedForDate(targetEpochDay: Long): TaskItem {
        return copy(completed = isCompletedOnDate(targetEpochDay))
    }

    fun occursOnEpochDay(targetEpochDay: Long): Boolean {
        if (isInbox) return false
        if (targetEpochDay < dateEpochDay) return false
        if (hasDateRange && targetEpochDay > endDateEpochDay) return false
        if (targetEpochDay == dateEpochDay) return true

        val targetDayOfWeek = java.time.LocalDate.ofEpochDay(targetEpochDay).dayOfWeek.value // 1=Seg .. 7=Dom
        return when (recurrence) {
            TaskRecurrence.ONCE -> hasDateRange && targetEpochDay in dateEpochDay..endDateEpochDay
            TaskRecurrence.DAILY -> true
            TaskRecurrence.WEEKDAYS -> targetDayOfWeek in 1..5
            TaskRecurrence.CUSTOM_DAYS -> {
                if (recurrenceWeekdays.isNotEmpty()) {
                    targetDayOfWeek in recurrenceWeekdays
                } else {
                    val startDayOfWeek = java.time.LocalDate.ofEpochDay(dateEpochDay).dayOfWeek.value
                    targetDayOfWeek == startDayOfWeek
                }
            }
            TaskRecurrence.WEEKLY -> {
                if (recurrenceWeekdays.isNotEmpty()) {
                    targetDayOfWeek in recurrenceWeekdays
                } else {
                    ((targetEpochDay - dateEpochDay) % 7L) == 0L
                }
            }
            TaskRecurrence.BIWEEKLY -> ((targetEpochDay - dateEpochDay) % 14L) == 0L
            TaskRecurrence.MONTHLY -> {
                val (_, _, startDay) = DateCalendarUtils.fromEpochDay(dateEpochDay)
                val (_, _, targetDay) = DateCalendarUtils.fromEpochDay(targetEpochDay)
                startDay == targetDay
            }
            else -> hasDateRange && targetEpochDay in dateEpochDay..endDateEpochDay
        }
    }
}

@Keep
@IgnoreExtraProperties
data class FinanceTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val householdId: String = "",
    val title: String = "",
    val amountOriginal: Double = 0.0,
    val currency: String = "BRL",
    val exchangeRateToBrl: Double = 1.0,
    val amountBrl: Double = 0.0,
    val type: String = "EXPENSE", // EXPENSE, INCOME, TRANSFER
    val budgetBucket: String = "NEEDS", // NEEDS, WANTS, SAVINGS, INCOME, TRANSFER
    val category: String = "Alimentação",
    val dateEpochDay: Long = 0L,
    val yearMonth: String = "",
    val recurringSourceId: String = "",
    // Conta Bancária vinculada (Origem ou Destino)
    val accountId: String = "",
    val accountName: String = "",
    val destinationAccountId: String = "",
    val destinationAccountName: String = "",
    // Receita/Despesa Fixa ou Recorrente (Assinatura)
    val isRecurring: Boolean = false,
    // Forma de pagamento: "PIX", "DEBIT", "CASH", "CREDIT", "TRANSFER"
    val paymentMethod: String = "",
    val digitableLine: String = "",
    val pixCode: String = "",
    // Crédito Parcelado separado do Saldo Imediato
    val isCreditCard: Boolean = false,
    val installmentCount: Int = 1,
    val installmentIndex: Int = 1,
    val parentTransactionId: String = "",
    val isPaid: Boolean = true, // Para crédito parcelado inicia false e só abate da conta quando marcada como Paga
    // Identificação visual de quem criou
    val createdByName: String = "",
    val createdByColorHex: Long = 0xFF0E7C5B,
    val createdByEmoji: String = "🌿",
    // Escopo de privacidade da transação
    val privacyScope: String = PrivacyScope.FAMILY, // FAMILY, PERSONAL, COUPLE, ASSIGNED_ONLY
    val visibleToMemberIds: List<String> = emptyList(),
    // Responsabilidade e divisão de valores entre membros
    val responsibleMemberId: String = "",
    val responsibleMemberName: String = "Família",
    val responsibleMemberColorHex: Long = 0xFF0E7C5B,
    val responsibleMemberEmoji: String = "🌿",
    val splitMode: String = SplitMode.NONE, // NONE, EQUAL, PERCENTAGE, CUSTOM_AMOUNT
    val splitWithMemberIds: List<String> = emptyList(),
    val splitSharesMap: Map<String, Double> = emptyMap(),
    val splitShares: List<ExpenseSplitShare> = emptyList(),
    // Integração Finanças <-> Agenda
    val linkedTaskId: String = "",
    val generateCalendarTask: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val barcode: String
        get() = digitableLine

    val resolvedPaymentMethod: String
        get() {
            val explicit = paymentMethod.trim().uppercase(Locale.ROOT)
            if (explicit in listOf("PIX", "DEBIT", "CASH", "CREDIT", "TRANSFER")) return explicit
            if (type == "TRANSFER" || budgetBucket == "TRANSFER") return "TRANSFER"
            if (isCreditCard) return "CREDIT"
            val lowerAcc = accountName.lowercase(Locale.ROOT)
            if (accountId == "acc_cash" || accountId == "acc_dinheiro" || lowerAcc.contains("dinheiro") || lowerAcc.contains("carteira")) {
                return "CASH"
            }
            return "PIX"
        }

    val paymentMethodLabelPt: String
        get() = when (resolvedPaymentMethod) {
            "CREDIT" -> if (installmentCount > 1) "💳 Crédito (${installmentIndex}/${installmentCount})" else "💳 Crédito"
            "DEBIT" -> "💳 Débito"
            "CASH" -> "💵 Dinheiro"
            "TRANSFER" -> "🔄 Transferência"
            else -> "⚡ Pix"
        }
}

@Keep
@IgnoreExtraProperties
data class SubscriptionBill(
    @DocumentId val id: String = "",
    val userId: String = "",
    val householdId: String = "",
    val title: String = "",
    val amountOriginal: Double = 0.0,
    val currency: String = "BRL",
    val exchangeRateToBrl: Double = 1.0,
    val amountBrl: Double = 0.0,
    val category: String = "Streaming",
    val budgetBucket: String = "WANTS",
    val dueDayOfMonth: Long = 10L,
    val reminderDaysBefore: Long = 2L,
    val autoPostEnabled: Boolean = true,
    val lastPostedYearMonth: String = "",
    val active: Boolean = true,
    val digitableLine: String = "",
    val pixCode: String = "",
    // Escopo de privacidade
    val privacyScope: String = PrivacyScope.FAMILY,
    val visibleToMemberIds: List<String> = emptyList(),
    // Responsabilidade e identificação visual por membro
    val responsibleMemberId: String = "",
    val responsibleMemberName: String = "Família",
    val responsibleMemberColorHex: Long = 0xFF0E7C5B,
    val responsibleMemberEmoji: String = "🌿",
    // Divisão de valores da assinatura/conta fixa
    val splitMode: String = SplitMode.NONE,
    val splitWithMemberIds: List<String> = emptyList(),
    val splitSharesMap: Map<String, Double> = emptyMap(),
    val splitShares: List<ExpenseSplitShare> = emptyList(),
    // Integração com a Agenda de Tarefas & Ringtone de Contas
    val linkedTaskId: String = "",
    val syncDueDayToCalendar: Boolean = true,
    val ringtoneCategory: String = "CONTAS",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val barcode: String
        get() = digitableLine
}

@Keep
@IgnoreExtraProperties
data class SavingsGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val householdId: String = "",
    val title: String = "",
    val targetAmountBrl: Double = 1000.0,
    val currentAmountBrl: Double = 0.0,
    val incomePercentage: Long = 10L,
    val category: String = "Reserva",
    val targetYearMonth: String = "",
    // Caixinha / Aplicação / Objetivo vinculado e ritmo mensal
    val purposeOrInstitution: String = "",
    val linkedAccountId: String = "",
    val linkedAccountName: String = "",
    val monthlyTargetContributionBrl: Double = 0.0,
    // Escopo de privacidade e identificação visual do responsável pela meta
    val privacyScope: String = PrivacyScope.FAMILY,
    val responsibleMemberId: String = "",
    val responsibleMemberName: String = "Família",
    val responsibleMemberColorHex: Long = 0xFF0E7C5B,
    val responsibleMemberEmoji: String = "🌿",
    val splitMode: String = SplitMode.EQUAL,
    val memberContributionsMap: Map<String, Double> = emptyMap(),
    val linkedTaskId: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val remainingAmountBrl: Double
        get() = (targetAmountBrl - currentAmountBrl).coerceAtLeast(0.0)

    val progressFraction: Float
        get() = if (targetAmountBrl > 0.0) {
            (currentAmountBrl / targetAmountBrl).toFloat().coerceIn(0f, 1f)
        } else 0f

    fun effectiveMonthlyPaceBrl(householdBaseIncomeBrl: Double = 0.0): Double {
        if (monthlyTargetContributionBrl > 0.0) return monthlyTargetContributionBrl
        return householdBaseIncomeBrl.coerceAtLeast(0.0) * (incomePercentage.coerceIn(0L, 100L) / 100.0)
    }

    fun estimatedMonthsToComplete(householdBaseIncomeBrl: Double = 0.0): Int? {
        val rem = remainingAmountBrl
        if (rem <= 0.009) return 0
        val pace = effectiveMonthlyPaceBrl(householdBaseIncomeBrl)
        if (pace <= 0.009) return null
        return kotlin.math.ceil(rem / pace).toInt().coerceAtLeast(1)
    }
}


@Keep
@IgnoreExtraProperties
data class LoanPaymentEntry(
    val id: String = "",
    val dateEpochDay: Long = 0L,
    val amountBrl: Double = 0.0,
    val accountId: String = "",
    val accountName: String = "",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis()
)

@Keep
@IgnoreExtraProperties
data class LoanRecord(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val userId: String = "",
    val type: String = "A_PAGAR", // "A_PAGAR" ou "A_RECEBER"
    val title: String = "", // Descrição do empréstimo
    val counterpartyName: String = "", // Banco ou Pessoa
    val privacyScope: String = PrivacyScope.FAMILY, // FAMILY ou PERSONAL
    val principalAmountBrl: Double = 0.0,
    val requestedAmountBrl: Double = 0.0,
    val totalFinalAmountBrl: Double = 0.0,
    val installmentCount: Int = 1, // 0 = avulso/livre, >= 1 = parcelado
    val totalInstallments: Int = installmentCount,
    val installmentAmountBrl: Double = 0.0,
    val paidInstallments: Int = 0,
    val paidAmountBrl: Double = 0.0,
    val dueDayOfMonth: Int = 10,
    val singleDueDateEpochDay: Long = 0L,
    val nextDueDateEpochDay: Long = 0L,
    val defaultAccountId: String = "",
    val defaultAccountName: String = "",
    val createdByUserId: String = "",
    val createdByName: String = "",
    val reminderEnabled: Boolean = true,
    val reminderHour: Int = 9,
    val reminderMinute: Int = 0,
    val notes: String = "",
    val status: String = "ATIVO", // "ATIVO" ou "QUITADO"
    val alarmEnabled: Boolean = reminderEnabled,
    val lastPaidYearMonth: String = "",
    val paymentHistory: List<LoanPaymentEntry> = emptyList(),
    val paymentsHistory: List<LoanPaymentEntry> = paymentHistory,
    val createdAtMillis: Long = System.currentTimeMillis(),
    val updatedAtMillis: Long = System.currentTimeMillis()
) {
    val role: String
        get() = if (type.equals("A_RECEBER", ignoreCase = true) || type.equals("RECEIVABLE", ignoreCase = true)) {
            "RECEIVABLE"
        } else {
            "PAYABLE"
        }

    val effectiveInstallmentCount: Int
        get() = when {
            installmentCount > 0 -> installmentCount
            totalInstallments > 0 -> totalInstallments
            else -> 0
        }

    val isInstallmentBased: Boolean
        get() = effectiveInstallmentCount > 0

    val effectiveTotalBrl: Double
        get() = when {
            totalFinalAmountBrl > 0.0 -> totalFinalAmountBrl
            effectiveInstallmentCount > 0 && installmentAmountBrl > 0.0 ->
                Math.round(effectiveInstallmentCount * installmentAmountBrl * 100.0) / 100.0
            else -> principalAmountBrl.coerceAtLeast(0.0)
        }

    val effectiveRequestedAmountBrl: Double
        get() = when {
            requestedAmountBrl > 0.009 -> requestedAmountBrl
            principalAmountBrl > 0.009 && principalAmountBrl < effectiveTotalBrl - 0.009 -> principalAmountBrl
            else -> 0.0
        }

    val totalInterestCostBrl: Double
        get() = if (effectiveRequestedAmountBrl > 0.009 && effectiveTotalBrl > effectiveRequestedAmountBrl + 0.009) {
            Math.round((effectiveTotalBrl - effectiveRequestedAmountBrl) * 100.0) / 100.0
        } else 0.0

    val rawInstallmentAmountBrl: Double
        get() = when {
            effectiveInstallmentCount <= 0 -> 0.0
            installmentAmountBrl > 0.009 -> installmentAmountBrl
            effectiveTotalBrl > 0.009 -> Math.round((effectiveTotalBrl / effectiveInstallmentCount) * 100.0) / 100.0
            else -> 0.0
        }

    val remainingAmountBrl: Double
        get() = (effectiveTotalBrl - paidAmountBrl).coerceAtLeast(0.0)

    val isSettled: Boolean
        get() = status.equals("QUITADO", ignoreCase = true) ||
            (effectiveTotalBrl > 0.0 && remainingAmountBrl <= 0.009)

    val progressFraction: Float
        get() = if (effectiveTotalBrl > 0.0) {
            (paidAmountBrl / effectiveTotalBrl).toFloat().coerceIn(0f, 1f)
        } else 0f

    val estimatedInstallmentBrl: Double
        get() {
            if (isSettled || remainingAmountBrl <= 0.009) return 0.0
            if (installmentAmountBrl > 0.009) {
                return installmentAmountBrl.coerceAtMost(remainingAmountBrl)
            }
            val count = effectiveInstallmentCount
            if (count > 0) {
                val remainingInst = (count - paidInstallments).coerceAtLeast(1)
                return (remainingAmountBrl / remainingInst).coerceAtMost(remainingAmountBrl)
            }
            return remainingAmountBrl
        }

    fun dueAmountForYearMonth(targetYearMonth: String): Double {
        if (isSettled || remainingAmountBrl <= 0.009) return 0.0
        if (lastPaidYearMonth == targetYearMonth) return 0.0
        if (singleDueDateEpochDay > 0L) {
            val singleYm = DateCalendarUtils.yearMonthFromEpochDay(singleDueDateEpochDay)
            return if (singleYm == targetYearMonth) remainingAmountBrl else 0.0
        }
        return estimatedInstallmentBrl.coerceAtMost(remainingAmountBrl)
    }
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun formatCurrencyBrl(amount: Double, hideValues: Boolean = false): String {
    if (hideValues) return "R$ •••••"
    return String.format(Locale.forLanguageTag("pt-BR"), "R$ %,.2f", amount)
}

fun formatCurrencyOriginal(amount: Double, currency: String, hideValues: Boolean = false): String {
    val symbol = when (currency.uppercase(Locale.ROOT)) {
        "USD" -> "US$"
        "EUR" -> "€"
        "GBP" -> "£"
        else -> "R$"
    }
    if (hideValues) return "$symbol •••••"
    return String.format(Locale.forLanguageTag("pt-BR"), "%s %,.2f", symbol, amount)
}

/**
 * Catálogo oficial de corredores / categorias da Lista de Compras + normalização de itens legados.
 */
object ShoppingCategoryCatalog {
    const val MERCADO = "Mercado / Mercearia"
    const val HORTIFRUTI = "Hortifrúti"
    const val ACOUGUE = "Açougue / Frios"
    const val PADARIA = "Padaria / Laticínios"
    const val FARMACIA_BEBE = "Farmácia / Bebê"
    const val LIMPEZA_CASA = "Limpeza / Casa"
    const val OUTROS = "Outros"

    val canonicalAisles: List<String> = listOf(
        MERCADO,
        HORTIFRUTI,
        ACOUGUE,
        PADARIA,
        FARMACIA_BEBE,
        LIMPEZA_CASA,
        OUTROS
    )

    fun emojiFor(category: String): String {
        val norm = normalizeCategory(category).lowercase(Locale.ROOT)
        return when {
            norm.contains("hortifr") -> "🥬"
            norm.contains("açougue") || norm.contains("acougue") || norm.contains("frios") -> "🥩"
            norm.contains("padaria") || norm.contains("latic") -> "🥖"
            norm.contains("farm") || norm.contains("beb") -> "💊"
            norm.contains("limpeza") || norm.contains("casa") -> "🧼"
            norm.contains("mercado") || norm.contains("mercearia") -> "🛒"
            norm == OUTROS.lowercase(Locale.ROOT) -> "📦"
            else -> "🏷️"
        }
    }

    fun normalizeCategory(raw: String): String {
        val clean = raw.trim()
        if (clean.isBlank()) return MERCADO
        val lower = clean.lowercase(Locale.ROOT)
        return when {
            lower == "recados" || lower == "mural" -> "Recados"
            lower == "mercado" || lower == "compras" || lower == "supermercado" || lower == "mercado / mercearia" -> MERCADO
            lower == "hortifruti" || lower == "hortifrúti" || lower == "feira" || lower == "frutas" -> HORTIFRUTI
            lower == "açougue" || lower == "acougue" || lower == "frios" || lower == "açougue / frios" || lower == "acougue / frios" -> ACOUGUE
            lower == "padaria" || lower == "laticínios" || lower == "laticinios" || lower == "padaria / laticínios" || lower == "padaria / laticinios" -> PADARIA
            lower == "farmácia" || lower == "farmacia" || lower == "bebê" || lower == "bebe" || lower == "farmácia / bebê" || lower == "farmacia / bebe" -> FARMACIA_BEBE
            lower == "limpeza" || lower == "casa" || lower == "limpeza / casa" -> LIMPEZA_CASA
            lower == "pet" || lower == "outros" -> OUTROS
            else -> canonicalAisles.firstOrNull { it.equals(clean, ignoreCase = true) } ?: clean.take(40)
        }
    }

    /**
     * Extrai um multiplicador numérico aproximado de campos como "2x", "3 un", "1,5 kg".
     * Para pesos em gramas/ml ("500g", "750ml"), mantém multiplicador 1.0 (preço da embalagem).
     */
    fun estimatedQuantityMultiplier(quantity: String): Double {
        val clean = quantity.trim().lowercase(Locale.ROOT)
        if (clean.isBlank()) return 1.0
        val match = Regex("^(\\d+(?:[.,]\\d+)?)\\s*(.*)$").find(clean) ?: return 1.0
        val num = match.groupValues[1].replace(",", ".").toDoubleOrNull() ?: return 1.0
        val unit = match.groupValues[2].trim()
        if (num <= 0.0) return 1.0
        if ((unit == "g" || unit == "gr" || unit == "ml") && num >= 50.0) {
            return 1.0
        }
        return num.coerceIn(0.1, 200.0)
    }
}

/**
 * Memória de Preços da Família (subcoleção households/{familyId}/price_history).
 */
@Keep
@IgnoreExtraProperties
data class PriceHistoryEntry(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val userId: String = "",
    val normalizedProduct: String = "",
    val productName: String = "",
    val unitPriceBrl: Double = 0.0,
    val storeName: String = "",
    val dateEpochDay: Long = DateCalendarUtils.todayEpochDay(),
    val dateBr: String = DateCalendarUtils.formatEpochDayPt(dateEpochDay),
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class ProductPriceSummary(
    val normalizedProduct: String,
    val lastPurchase: PriceHistoryEntry,
    val minPriceBrl: Double,
    val recordCount: Int
)

object PriceHistoryCatalog {
    fun normalizeProductKey(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return ""
        val normalized = java.text.Normalizer.normalize(trimmed, java.text.Normalizer.Form.NFD)
        val noDiacritics = Regex("\\p{InCombiningDiacriticalMarks}+").replace(normalized, "")
        return noDiacritics
            .lowercase(Locale.ROOT)
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    fun buildStatsByProduct(entries: List<PriceHistoryEntry>): Map<String, ProductPriceSummary> {
        if (entries.isEmpty()) return emptyMap()
        return entries
            .filter { it.unitPriceBrl > 0.0 && (it.normalizedProduct.isNotBlank() || it.productName.isNotBlank()) }
            .groupBy { it.normalizedProduct.ifBlank { normalizeProductKey(it.productName) } }
            .filterKeys { it.isNotBlank() }
            .mapValues { (key, list) ->
                val sorted = list.sortedWith(
                    compareByDescending<PriceHistoryEntry> { it.dateEpochDay }
                        .thenByDescending { it.createdAtMillis }
                )
                val minPrice = list.minOf { it.unitPriceBrl }
                ProductPriceSummary(
                    normalizedProduct = key,
                    lastPurchase = sorted.first(),
                    minPriceBrl = minPrice,
                    recordCount = list.size
                )
            }
    }

    fun findSummaryForProduct(
        productTitle: String,
        statsMap: Map<String, ProductPriceSummary>
    ): ProductPriceSummary? {
        val key = normalizeProductKey(productTitle)
        if (key.isBlank()) return null
        statsMap[key]?.let { return it }
        // Fallback match by strong token overlap (avoid overly broad 1-2 char matches)
        val tokens = key.split(" ").filter { it.length >= 3 }.toSet()
        if (tokens.isEmpty()) return null
        return statsMap.entries
            .mapNotNull { (candidateKey, summary) ->
                val candidateTokens = candidateKey.split(" ").filter { it.length >= 3 }.toSet()
                if (candidateTokens.isEmpty()) return@mapNotNull null
                val overlap = tokens.intersect(candidateTokens).size
                val required = minOf(tokens.size, candidateTokens.size)
                if (overlap >= required && overlap >= 1) {
                    summary to overlap
                } else null
            }
            .maxByOrNull { it.second }
            ?.first
    }

    fun recentStores(entries: List<PriceHistoryEntry>, limit: Int = 6): List<String> {
        val seen = mutableSetOf<String>()
        val result = mutableListOf<String>()
        entries
            .sortedWith(compareByDescending<PriceHistoryEntry> { it.dateEpochDay }.thenByDescending { it.createdAtMillis })
            .forEach { entry ->
                val store = entry.storeName.trim()
                if (store.isNotBlank()) {
                    val key = store.lowercase(Locale.ROOT)
                    if (seen.add(key)) {
                        result.add(store)
                        if (result.size >= limit) return result
                    }
                }
            }
        return result
    }

    fun doProductNamesMatch(shoppingTitle: String, receiptItemName: String): Boolean {
        val keyA = normalizeProductKey(shoppingTitle)
        val keyB = normalizeProductKey(receiptItemName)
        if (keyA.isBlank() || keyB.isBlank()) return false
        if (keyA == keyB) return true
        if (keyA.length >= 4 && keyB.contains(keyA)) return true
        if (keyB.length >= 4 && keyA.contains(keyB)) return true
        val tokensA = keyA.split(" ").filter { it.length >= 3 }.toSet()
        val tokensB = keyB.split(" ").filter { it.length >= 3 }.toSet()
        if (tokensA.isEmpty() || tokensB.isEmpty()) return false
        val intersection = tokensA.intersect(tokensB)
        return intersection.size >= minOf(tokensA.size, tokensB.size)
    }
}

data class ShoppingDuplicateCandidate(
    val title: String,
    val quantity: String = "1 un",
    val category: String = ShoppingCategoryCatalog.MERCADO,
    val existingItem: FamilyMuralItem
)

data class ShoppingBatchPartition(
    val nonDuplicateItems: List<Triple<String, String, String>>,
    val duplicateCandidates: List<ShoppingDuplicateCandidate>
)

/**
 * Detector inteligente de itens repetidos na Lista de Compras.
 * Normaliza acentos, caixa e espaços, verificando TANTO itens pendentes (!done)
 * QUANTO itens já marcados no carrinho (done), e separa lotes por voz para não
 * engolir itens inéditos da mesma frase.
 */
object ShoppingDuplicateDetector {

    fun normalizeProductName(rawName: String): String {
        val trimmed = rawName.trim()
        if (trimmed.isEmpty()) return ""
        val nfd = java.text.Normalizer.normalize(trimmed, java.text.Normalizer.Form.NFD)
        val withoutAccents = Regex("\\p{InCombiningDiacriticalMarks}+").replace(nfd, "")
        val cleaned = withoutAccents
            .lowercase(Locale.ROOT)
            .replace(Regex("^[0-9]+(?:[.,][0-9]+)?\\s*(?:x|un|und|unidades?|kg|g|gr|ml|l|litros?|cx|caixas?|pct|pacotes?)\\b\\s*(?:de\\s+)?"), "")
            .replace(Regex("[^a-z0-9\\s]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        return cleaned.ifBlank {
            withoutAccents
                .lowercase(Locale.ROOT)
                .replace(Regex("[^a-z0-9\\s]"), " ")
                .replace(Regex("\\s+"), " ")
                .trim()
        }
    }

    /**
     * Procura um item já existente na Lista de Compras (!isNote), considerando
     * TANTO itens pendentes (!done) QUANTO itens já marcados como comprados (done).
     */
    fun findExistingMatch(
        candidateTitle: String,
        existingMuralItems: List<FamilyMuralItem>
    ): FamilyMuralItem? {
        val candidateNorm = normalizeProductName(candidateTitle)
        if (candidateNorm.isBlank()) return null

        val shoppingItems = existingMuralItems.filter { !it.isNote && it.title.isNotBlank() }
        if (shoppingItems.isEmpty()) return null

        // Prioriza match exato normalizado (pendente primeiro, depois marcado no carrinho)
        val exactMatches = shoppingItems.filter { item ->
            normalizeProductName(item.title) == candidateNorm
        }
        if (exactMatches.isNotEmpty()) {
            return exactMatches.firstOrNull { !it.done } ?: exactMatches.first()
        }

        // Também verifica a chave pura sem remover quantidades no início
        val rawNorm = PriceHistoryCatalog.normalizeProductKey(candidateTitle)
        if (rawNorm.isNotBlank()) {
            val rawMatches = shoppingItems.filter { item ->
                PriceHistoryCatalog.normalizeProductKey(item.title) == rawNorm
            }
            if (rawMatches.isNotEmpty()) {
                return rawMatches.firstOrNull { !it.done } ?: rawMatches.first()
            }
        }

        return null
    }

    fun formatExistingStatusLabelPt(existingItem: FamilyMuralItem): String {
        return if (existingItem.done) {
            "Já marcado como comprado (no carrinho)"
        } else {
            "Pendente para comprar na lista"
        }
    }

    fun formatExistingItemSummaryPt(existingItem: FamilyMuralItem): String {
        val qtyPart = existingItem.quantity.trim().takeIf { it.isNotBlank() }?.let { " ($it)" }.orEmpty()
        val catPart = ShoppingCategoryCatalog.normalizeCategory(existingItem.category)
        val statusPart = formatExistingStatusLabelPt(existingItem)
        return "\"${existingItem.title}\"$qtyPart • $catPart — $statusPart"
    }

    /**
     * Separa uma lista de candidatos (título, quantidade, categoria) em:
     * - nonDuplicateItems: itens inéditos que podem ser salvos imediatamente
     * - duplicateCandidates: itens que já existem na lista (pendentes ou marcados no carrinho)
     */
    fun partitionCandidates(
        candidates: List<Triple<String, String, String>>,
        existingMuralItems: List<FamilyMuralItem>
    ): ShoppingBatchPartition {
        val nonDuplicates = mutableListOf<Triple<String, String, String>>()
        val duplicates = mutableListOf<ShoppingDuplicateCandidate>()
        val seenNewKeys = mutableSetOf<String>()

        for ((rawTitle, rawQty, rawCat) in candidates) {
            val cleanTitle = rawTitle.trim()
            if (cleanTitle.isBlank()) continue
            val normKey = normalizeProductName(cleanTitle)
            if (normKey.isBlank()) continue

            val existing = findExistingMatch(cleanTitle, existingMuralItems)
            if (existing != null) {
                duplicates.add(
                    ShoppingDuplicateCandidate(
                        title = cleanTitle,
                        quantity = rawQty.ifBlank { "1 un" },
                        category = ShoppingCategoryCatalog.normalizeCategory(rawCat),
                        existingItem = existing
                    )
                )
            } else if (seenNewKeys.add(normKey)) {
                nonDuplicates.add(
                    Triple(
                        cleanTitle,
                        rawQty.ifBlank { "1 un" },
                        ShoppingCategoryCatalog.normalizeCategory(rawCat)
                    )
                )
            }
        }

        return ShoppingBatchPartition(
            nonDuplicateItems = nonDuplicates,
            duplicateCandidates = duplicates
        )
    }

    fun partitionTitles(
        candidateTitles: List<String>,
        existingMuralItems: List<FamilyMuralItem>,
        defaultCategory: String = ShoppingCategoryCatalog.MERCADO
    ): ShoppingBatchPartition {
        return partitionCandidates(
            candidates = candidateTitles.map { Triple(it, "1 un", defaultCategory) },
            existingMuralItems = existingMuralItems
        )
    }
}



