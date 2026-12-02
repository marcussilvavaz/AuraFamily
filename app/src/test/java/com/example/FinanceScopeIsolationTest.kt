package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FinanceScopeIsolationTest {

    private lateinit var context: Context

    private val familyAccount = BankAccount(
        id = "acc_fam_itau",
        name = "Itaú Família",
        institution = "Itaú",
        initialBalanceBrl = 1000.0,
        privacyScope = PrivacyScope.FAMILY,
        ownerUserId = "user_a"
    )

    private val personalAccountUserA = BankAccount(
        id = "acc_pers_nu_a",
        name = "Nubank Ana",
        institution = "Nubank",
        initialBalanceBrl = 500.0,
        creditLimitBrl = 3000.0,
        privacyScope = PrivacyScope.PERSONAL,
        ownerUserId = "user_a"
    )

    private val personalAccountUserB = BankAccount(
        id = "acc_pers_c6_b",
        name = "C6 Bruno",
        institution = "C6 Bank",
        initialBalanceBrl = 800.0,
        privacyScope = PrivacyScope.PERSONAL,
        ownerUserId = "user_b"
    )

    private val allAccounts = listOf(familyAccount, personalAccountUserA, personalAccountUserB)

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `resolveTransactionScope locks EXPENSE INCOME and TRANSFER to PERSONAL when any linked account is PERSONAL`() {
        // Expense on personal account requesting FAMILY -> forced PERSONAL
        assertEquals(
            PrivacyScope.PERSONAL,
            FinanceScopeResolver.resolveTransactionScope(
                requestedScope = PrivacyScope.FAMILY,
                accountId = personalAccountUserA.id,
                destinationAccountId = "",
                accounts = allAccounts
            )
        )

        // Income on personal account requesting FAMILY -> forced PERSONAL
        assertEquals(
            PrivacyScope.PERSONAL,
            FinanceScopeResolver.resolveTransactionScope(
                requestedScope = PrivacyScope.FAMILY,
                accountId = personalAccountUserA.id,
                accounts = allAccounts
            )
        )

        // Transfer FROM family TO personal requesting FAMILY -> forced PERSONAL
        assertEquals(
            PrivacyScope.PERSONAL,
            FinanceScopeResolver.resolveTransactionScope(
                requestedScope = PrivacyScope.FAMILY,
                accountId = familyAccount.id,
                destinationAccountId = personalAccountUserA.id,
                accounts = allAccounts
            )
        )

        // Transfer FROM personal TO family requesting FAMILY -> forced PERSONAL
        assertEquals(
            PrivacyScope.PERSONAL,
            FinanceScopeResolver.resolveTransactionScope(
                requestedScope = PrivacyScope.FAMILY,
                accountId = personalAccountUserA.id,
                destinationAccountId = familyAccount.id,
                accounts = allAccounts
            )
        )

        // Family account allows explicit FAMILY or PERSONAL choice
        assertEquals(
            PrivacyScope.FAMILY,
            FinanceScopeResolver.resolveTransactionScope(
                requestedScope = PrivacyScope.FAMILY,
                accountId = familyAccount.id,
                accounts = allAccounts
            )
        )
        assertEquals(
            PrivacyScope.PERSONAL,
            FinanceScopeResolver.resolveTransactionScope(
                requestedScope = PrivacyScope.PERSONAL,
                accountId = familyAccount.id,
                accounts = allAccounts
            )
        )
    }

    @Test
    fun `findTransactionsNeedingPersonalMigration detects legacy FAMILY entries linked to PERSONAL accounts`() {
        val legacyExpenseOnPersonal = FinanceTransaction(
            id = "tx_legacy_1",
            title = "Café antigo",
            amountBrl = 25.0,
            type = "EXPENSE",
            accountId = personalAccountUserA.id,
            privacyScope = PrivacyScope.FAMILY
        )
        val legacyTransferIntoPersonal = FinanceTransaction(
            id = "tx_legacy_2",
            title = "Pix para conta pessoal",
            amountBrl = 200.0,
            type = "TRANSFER",
            accountId = familyAccount.id,
            destinationAccountId = personalAccountUserA.id,
            privacyScope = PrivacyScope.FAMILY
        )
        val alreadyPersonal = FinanceTransaction(
            id = "tx_ok_personal",
            title = "Assinatura individual",
            amountBrl = 40.0,
            type = "EXPENSE",
            accountId = personalAccountUserA.id,
            privacyScope = PrivacyScope.PERSONAL
        )
        val normalFamily = FinanceTransaction(
            id = "tx_ok_family",
            title = "Mercado da casa",
            amountBrl = 350.0,
            type = "EXPENSE",
            accountId = familyAccount.id,
            privacyScope = PrivacyScope.FAMILY
        )

        val toMigrate = FinanceScopeResolver.findTransactionsNeedingPersonalMigration(
            transactions = listOf(legacyExpenseOnPersonal, legacyTransferIntoPersonal, alreadyPersonal, normalFamily),
            accounts = allAccounts
        )

        assertEquals(setOf("tx_legacy_1", "tx_legacy_2"), toMigrate.map { it.id }.toSet())
    }

    @Test
    fun `filterVisibleAccounts and filterVisibleTransactions isolate personal items by user and scope filter`() {
        val txFamily = FinanceTransaction(
            id = "tx_fam",
            title = "Aluguel",
            amountBrl = 2000.0,
            type = "EXPENSE",
            accountId = familyAccount.id,
            privacyScope = PrivacyScope.FAMILY,
            userId = "user_a"
        )
        val txPersonalA = FinanceTransaction(
            id = "tx_pers_a",
            title = "Curso Ana",
            amountBrl = 300.0,
            type = "EXPENSE",
            accountId = personalAccountUserA.id,
            privacyScope = PrivacyScope.PERSONAL,
            userId = "user_a"
        )
        val txPersonalB = FinanceTransaction(
            id = "tx_pers_b",
            title = "Academia Bruno",
            amountBrl = 150.0,
            type = "EXPENSE",
            accountId = personalAccountUserB.id,
            privacyScope = PrivacyScope.PERSONAL,
            userId = "user_b"
        )
        val allTxs = listOf(txFamily, txPersonalA, txPersonalB)

        // Member A in ALL sees family + own personal, never Member B's personal
        val accountsForAAll = FinanceScopeResolver.filterVisibleAccounts(allAccounts, "user_a", "ALL")
        assertEquals(setOf(familyAccount.id, personalAccountUserA.id), accountsForAAll.map { it.id }.toSet())

        val txsForAAll = FinanceScopeResolver.filterVisibleTransactions(allTxs, allAccounts, "user_a", "ALL")
        assertEquals(setOf("tx_fam", "tx_pers_a"), txsForAAll.map { it.id }.toSet())

        // Member B in ALL sees family + own personal, never Member A's personal
        val accountsForBAll = FinanceScopeResolver.filterVisibleAccounts(allAccounts, "user_b", "ALL")
        assertEquals(setOf(familyAccount.id, personalAccountUserB.id), accountsForBAll.map { it.id }.toSet())

        val txsForBAll = FinanceScopeResolver.filterVisibleTransactions(allTxs, allAccounts, "user_b", "ALL")
        assertEquals(setOf("tx_fam", "tx_pers_b"), txsForBAll.map { it.id }.toSet())

        // FAMILY filter strictly excludes personal accounts & transactions for Member A
        val accountsFamilyOnly = FinanceScopeResolver.filterVisibleAccounts(allAccounts, "user_a", PrivacyScope.FAMILY)
        assertEquals(listOf(familyAccount.id), accountsFamilyOnly.map { it.id })

        val txsFamilyOnly = FinanceScopeResolver.filterVisibleTransactions(allTxs, allAccounts, "user_a", PrivacyScope.FAMILY)
        assertEquals(listOf("tx_fam"), txsFamilyOnly.map { it.id })

        // PERSONAL filter strictly shows only Member A's own personal accounts & transactions
        val accountsPersonalOnly = FinanceScopeResolver.filterVisibleAccounts(allAccounts, "user_a", PrivacyScope.PERSONAL)
        assertEquals(listOf(personalAccountUserA.id), accountsPersonalOnly.map { it.id })

        val txsPersonalOnly = FinanceScopeResolver.filterVisibleTransactions(allTxs, allAccounts, "user_a", PrivacyScope.PERSONAL)
        assertEquals(listOf("tx_pers_a"), txsPersonalOnly.map { it.id })
    }

    @Test
    fun `BankAccountCatalog calculateCurrentBalances isolates accounts and does not leak blank accountId entries`() {
        val txs = listOf(
            // Blank accountId expense must NOT leak into familyAccount or personalAccountUserA
            FinanceTransaction(
                id = "tx_blank_acc",
                title = "Gasto sem banco",
                amountBrl = 400.0,
                type = "EXPENSE",
                accountId = "",
                yearMonth = "2026-12",
                isPaid = true
            ),
            // Expense explicitly on personalAccountUserA
            FinanceTransaction(
                id = "tx_pers_exp",
                title = "Livro",
                amountBrl = 100.0,
                type = "EXPENSE",
                accountId = personalAccountUserA.id,
                yearMonth = "2026-12",
                isPaid = true
            ),
            // Income explicitly on familyAccount
            FinanceTransaction(
                id = "tx_fam_inc",
                title = "Reembolso",
                amountBrl = 250.0,
                type = "INCOME",
                accountId = familyAccount.id,
                yearMonth = "2026-12",
                isPaid = true
            )
        )

        val calculated = BankAccountCatalog.calculateCurrentBalances(
            accounts = listOf(familyAccount, personalAccountUserA),
            transactions = txs,
            currentYearMonth = "2026-12"
        )
        val calcFam = calculated.first { it.id == familyAccount.id }
        val calcPers = calculated.first { it.id == personalAccountUserA.id }

        // Family: 1000 + 250 = 1250 (blank-accountId 400 did NOT leak)
        assertEquals(1250.0, calcFam.currentBalanceBrl, 0.01)
        // Personal: 500 - 100 = 400
        assertEquals(400.0, calcPers.currentBalanceBrl, 0.01)
    }

    @Test
    fun `LocalOfflineStore migrates existing transactions when account becomes PERSONAL and locks new entries`() {
        val store = LocalOfflineStore(context)
        val hid = "FAM_ISOLATION_TEST"
        val userId = "user_ana"
        val today = DateCalendarUtils.todayEpochDay()

        // Save initial FAMILY account
        val initialAcc = BankAccount(
            id = "acc_mig_1",
            name = "Inter Ana",
            institution = "Inter",
            initialBalanceBrl = 1000.0,
            privacyScope = PrivacyScope.FAMILY
        )
        store.saveBankAccount(initialAcc)

        // Add an expense as FAMILY while account is FAMILY
        val txBeforeId = store.addTransaction(
            householdId = hid,
            title = "Compra antes da migração",
            amountOriginal = 120.0,
            currency = "BRL",
            exchangeRateToBrl = 1.0,
            type = "EXPENSE",
            budgetBucket = "NEEDS",
            category = "Outros",
            dateEpochDay = today,
            privacyScope = PrivacyScope.FAMILY,
            responsibleMemberId = userId,
            accountId = "acc_mig_1",
            accountName = "Inter Ana"
        )

        // Convert account to PERSONAL -> existing linked transaction must migrate automatically
        val migratedCount = store.saveBankAccount(
            initialAcc.copy(privacyScope = PrivacyScope.PERSONAL, ownerUserId = userId)
        )
        assertEquals(1, migratedCount)

        val savedTxBefore = store.transactionsFlow.value.first { it.id == txBeforeId }
        assertEquals(PrivacyScope.PERSONAL, savedTxBefore.privacyScope)
        assertEquals(userId, savedTxBefore.userId)

        // Attempt to add a new transaction as FAMILY on the now-PERSONAL account -> forced PERSONAL
        val txAfterId = store.addTransaction(
            householdId = hid,
            title = "Receita após bloqueio",
            amountOriginal = 500.0,
            currency = "BRL",
            exchangeRateToBrl = 1.0,
            type = "INCOME",
            budgetBucket = "INCOME",
            category = "Salário",
            dateEpochDay = today,
            privacyScope = PrivacyScope.FAMILY,
            responsibleMemberId = userId,
            accountId = "acc_mig_1",
            accountName = "Inter Ana"
        )
        val savedTxAfter = store.transactionsFlow.value.first { it.id == txAfterId }
        assertEquals(PrivacyScope.PERSONAL, savedTxAfter.privacyScope)
        assertEquals(userId, savedTxAfter.userId)
    }

    @Test
    fun `CustomizationRepository cleans obsolete streak and currency keys safely on startup`() {
        val customPrefs = context.getSharedPreferences("aura_customization_prefs", Context.MODE_PRIVATE)
        customPrefs.edit()
            .putInt("current_streak_days", 14)
            .putString("currency_usd_rate", "5.80")
            .putString("currency_eur_rate", "6.20")
            .putInt("gamification_points", 500)
            .putBoolean("legacy_cleanup_v1142_done", false)
            .apply()

        val repo = CustomizationRepository(context)
        assertEquals(0, repo.configFlow.value.currentStreakDays)
        assertFalse(customPrefs.contains("current_streak_days"))
        assertFalse(customPrefs.contains("currency_usd_rate"))
        assertFalse(customPrefs.contains("currency_eur_rate"))
        assertFalse(customPrefs.contains("gamification_points"))
        assertTrue(customPrefs.getBoolean("legacy_cleanup_v1142_done", false))
    }
}
