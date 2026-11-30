package com.example.data

import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Locale
import kotlin.math.pow
import kotlin.math.roundToLong

object InvestmentClass {
    const val ACOES = "Ações"
    const val FIIS = "FIIs"
    const val RENDA_FIXA = "Renda Fixa"
    const val ETFS_BDRS = "ETFs / BDRs"
    const val CRIPTO = "Cripto"

    val allClasses: List<String> = listOf(
        ACOES,
        FIIS,
        RENDA_FIXA,
        ETFS_BDRS,
        CRIPTO
    )

    fun normalizeClass(raw: String): String {
        val clean = raw.trim().lowercase(Locale.ROOT)
        return when {
            clean.contains("fii") || clean.contains("imobili") -> FIIS
            clean.contains("fixa") || clean.contains("cdb") || clean.contains("tesouro") || clean.contains("lci") || clean.contains("lca") -> RENDA_FIXA
            clean.contains("etf") || clean.contains("bdr") -> ETFS_BDRS
            clean.contains("cripto") || clean.contains("crypto") || clean.contains("btc") -> CRIPTO
            else -> ACOES
        }
    }

    fun emojiForClass(assetClass: String): String = when (normalizeClass(assetClass)) {
        ACOES -> "📈"
        FIIS -> "🏢"
        RENDA_FIXA -> "🏦"
        ETFS_BDRS -> "🌎"
        CRIPTO -> "🪙"
        else -> "📊"
    }

    fun colorHexForClass(assetClass: String): Long = when (normalizeClass(assetClass)) {
        ACOES -> 0xFF2563EB
        FIIS -> 0xFF10B981
        RENDA_FIXA -> 0xFFE09F3E
        ETFS_BDRS -> 0xFF8B5CF6
        CRIPTO -> 0xFFF97316
        else -> 0xFF00A896
    }

    fun supportsAutoB3Quote(assetClass: String): Boolean = when (normalizeClass(assetClass)) {
        ACOES, FIIS, ETFS_BDRS, CRIPTO -> true
        else -> false
    }
}

object DividendStatus {
    const val ANNOUNCED = "ANNOUNCED"
    const val RECEIVED = "RECEIVED"

    fun normalize(raw: String): String =
        if (raw.trim().equals(ANNOUNCED, ignoreCase = true)) ANNOUNCED else RECEIVED
}

object DividendDestinationMode {
    const val BROKERAGE = "BROKERAGE"
    const val BANK_ACCOUNT = "BANK_ACCOUNT"

    fun normalize(raw: String): String =
        if (raw.trim().equals(BANK_ACCOUNT, ignoreCase = true)) BANK_ACCOUNT else BROKERAGE
}

object DividendTypeCatalog {
    val allTypes: List<String> = listOf(
        "Dividendo",
        "JCP",
        "Rendimento FII",
        "Cupom Renda Fixa",
        "Outro"
    )
}

@androidx.annotation.Keep
@IgnoreExtraProperties
data class InvestmentAsset(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val userId: String = "",
    val ticker: String = "",
    val name: String = "",
    val assetClass: String = InvestmentClass.ACOES,
    val quantity: Double = 0.0,
    val averagePriceBrl: Double = 0.0,
    val totalFeesBrl: Double = 0.0,
    val currentPriceBrl: Double = 0.0,
    val lastQuoteUpdatedAtMillis: Long = 0L,
    val manualPriceOverride: Boolean = false,
    val fixedIncomeRateLabel: String = "",
    val brokerName: String = "Corretora",
    val privacyScope: String = PrivacyScope.FAMILY,
    val memberId: String = "",
    val memberName: String = "",
    val realizedProfitBrl: Double = 0.0,
    val totalSoldProceedsBrl: Double = 0.0,
    val totalSoldCostBrl: Double = 0.0,
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val effectivePriceBrl: Double
        get() = if (currentPriceBrl > 0.0) currentPriceBrl else averagePriceBrl

    val costBasisBrl: Double
        get() = PortfolioMetricsEngine.round2(quantity.coerceAtLeast(0.0) * averagePriceBrl.coerceAtLeast(0.0))

    val currentValueBrl: Double
        get() = PortfolioMetricsEngine.round2(quantity.coerceAtLeast(0.0) * effectivePriceBrl.coerceAtLeast(0.0))

    val priceRoiBrl: Double
        get() = PortfolioMetricsEngine.round2(currentValueBrl - costBasisBrl)

    val priceRoiPercent: Double
        get() = if (costBasisBrl > 0.009) (priceRoiBrl / costBasisBrl) * 100.0 else 0.0
}

@androidx.annotation.Keep
@IgnoreExtraProperties
data class InvestmentDividendRecord(
    @DocumentId val id: String = "",
    val householdId: String = "",
    val userId: String = "",
    val assetId: String = "",
    val ticker: String = "",
    val assetName: String = "",
    val assetClass: String = InvestmentClass.ACOES,
    val dividendType: String = "Dividendo",
    val status: String = DividendStatus.RECEIVED,
    val amountPerUnitBrl: Double = 0.0,
    val totalAmountBrl: Double = 0.0,
    val exDateEpochDay: Long = 0L,
    val paymentDateEpochDay: Long = DateCalendarUtils.todayEpochDay(),
    val yearMonth: String = DateCalendarUtils.currentYearMonth(),
    val destinationMode: String = DividendDestinationMode.BROKERAGE,
    val linkedAccountId: String = "",
    val linkedAccountName: String = "",
    val linkedTransactionId: String = "",
    val privacyScope: String = PrivacyScope.FAMILY,
    val memberId: String = "",
    val memberName: String = "",
    val sourceKind: String = "MANUAL",
    val notes: String = "",
    val createdAtMillis: Long = System.currentTimeMillis(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class AssetPerformanceSummary(
    val asset: InvestmentAsset,
    val costBasisBrl: Double,
    val currentValueBrl: Double,
    val priceRoiBrl: Double,
    val priceRoiPercent: Double,
    val dividendsReceivedAllBrl: Double,
    val dividendsReceived12mBrl: Double,
    val totalRoiBrl: Double,
    val totalRoiPercent: Double,
    val dividendYield12mPercent: Double,
    val yieldOnCost12mPercent: Double
)

data class ClassAllocationSummary(
    val assetClass: String,
    val currentValueBrl: Double,
    val actualPercent: Double,
    val targetPercent: Double,
    val assetCount: Int
)

data class MonthlyDividendBar(
    val yearMonth: String,
    val label: String,
    val receivedBrl: Double,
    val announcedBrl: Double
)

data class PortfolioSummary(
    val totalAssetsValueBrl: Double,
    val brokerageCashBrl: Double,
    val totalInvestedPatrimonyBrl: Double,
    val totalCostBasisBrl: Double,
    val totalPriceRoiBrl: Double,
    val totalPriceRoiPercent: Double,
    val totalDividendsReceivedAllBrl: Double,
    val totalDividends12mBrl: Double,
    val totalAnnouncedDividendsBrl: Double,
    val totalRealizedProfitBrl: Double,
    val totalRoiBrl: Double,
    val totalRoiPercent: Double,
    val portfolioDy12mPercent: Double,
    val portfolioYoc12mPercent: Double,
    val assetPerformances: List<AssetPerformanceSummary>,
    val classAllocations: List<ClassAllocationSummary>,
    val monthlyDividendsHistory: List<MonthlyDividendBar>
)

data class SnowballMilestone(
    val months: Int,
    val label: String,
    val projectedPatrimonyBrl: Double,
    val totalContributedBrl: Double,
    val totalReturnsBrl: Double,
    val projectedMonthlyPassiveIncomeBrl: Double
)

data class SnowballSimulationResult(
    val initialCapitalBrl: Double,
    val monthlyContributionBrl: Double,
    val monthlyRatePercent: Double,
    val monthlyDividendYieldPercent: Double,
    val horizonMonths: Int,
    val finalPatrimonyBrl: Double,
    val totalContributedBrl: Double,
    val totalGainBrl: Double,
    val projectedMonthlyPassiveIncomeBrl: Double,
    val magicNumberLabel: String,
    val milestones: List<SnowballMilestone>
)

object PortfolioMetricsEngine {

    fun brokerageScopeKey(scopeFilter: String, activeUserId: String): String {
        return when (scopeFilter) {
            PrivacyScope.PERSONAL -> if (activeUserId.isNotBlank()) "PERSONAL_$activeUserId" else PrivacyScope.PERSONAL
            PrivacyScope.FAMILY -> PrivacyScope.FAMILY
            else -> PrivacyScope.FAMILY
        }
    }

    fun resolveBrokerageCashForScope(
        brokerageCashByScope: Map<String, Double>,
        scopeFilter: String,
        activeUserId: String
    ): Double {
        return when (scopeFilter) {
            PrivacyScope.FAMILY -> (brokerageCashByScope[PrivacyScope.FAMILY] ?: 0.0).coerceAtLeast(0.0)
            PrivacyScope.PERSONAL -> {
                val specific = if (activeUserId.isNotBlank()) {
                    brokerageCashByScope["PERSONAL_$activeUserId"]
                } else null
                (specific ?: brokerageCashByScope[PrivacyScope.PERSONAL] ?: 0.0).coerceAtLeast(0.0)
            }
            else -> {
                val fam = (brokerageCashByScope[PrivacyScope.FAMILY] ?: 0.0).coerceAtLeast(0.0)
                val personalSum = brokerageCashByScope.entries
                    .filter { (k, _) ->
                        k == PrivacyScope.PERSONAL ||
                            (activeUserId.isBlank() && k.startsWith("PERSONAL_")) ||
                            (activeUserId.isNotBlank() && k == "PERSONAL_$activeUserId")
                    }
                    .sumOf { it.value.coerceAtLeast(0.0) }
                round2(fam + personalSum)
            }
        }
    }

    fun computePortfolioSummary(
        assets: List<InvestmentAsset>,
        dividends: List<InvestmentDividendRecord>,
        brokerageCashBrl: Double,
        classTargets: Map<String, Double>,
        todayEpochDay: Long = DateCalendarUtils.todayEpochDay()
    ): PortfolioSummary {
        val cutoff12mEpoch = todayEpochDay - 365L
        val receivedDividends = dividends.filter { DividendStatus.normalize(it.status) == DividendStatus.RECEIVED }
        val announcedDividends = dividends.filter { DividendStatus.normalize(it.status) == DividendStatus.ANNOUNCED }

        val assetPerformances = assets.map { asset ->
            val assetTicker = asset.ticker.trim().uppercase(Locale.ROOT)
            val matchingReceived = receivedDividends.filter { d ->
                (asset.id.isNotBlank() && d.assetId == asset.id) ||
                    (assetTicker.isNotBlank() && d.ticker.trim().uppercase(Locale.ROOT) == assetTicker)
            }
            val divAll = round2(matchingReceived.sumOf { it.totalAmountBrl.coerceAtLeast(0.0) })
            val div12m = round2(
                matchingReceived
                    .filter { it.paymentDateEpochDay <= 0L || it.paymentDateEpochDay >= cutoff12mEpoch }
                    .sumOf { it.totalAmountBrl.coerceAtLeast(0.0) }
            )
            val cost = asset.costBasisBrl
            val currentVal = asset.currentValueBrl
            val priceRoi = round2(currentVal - cost)
            val priceRoiPct = if (cost > 0.009) (priceRoi / cost) * 100.0 else 0.0
            val totalRoi = round2((currentVal + divAll + asset.realizedProfitBrl) - cost)
            val effectiveInvestedBase = cost + asset.totalSoldCostBrl
            val totalRoiPct = if (effectiveInvestedBase > 0.009) (totalRoi / effectiveInvestedBase) * 100.0 else 0.0
            val dy12m = if (currentVal > 0.009) (div12m / currentVal) * 100.0 else 0.0
            val yoc12m = if (cost > 0.009) (div12m / cost) * 100.0 else 0.0

            AssetPerformanceSummary(
                asset = asset,
                costBasisBrl = cost,
                currentValueBrl = currentVal,
                priceRoiBrl = priceRoi,
                priceRoiPercent = priceRoiPct,
                dividendsReceivedAllBrl = divAll,
                dividendsReceived12mBrl = div12m,
                totalRoiBrl = totalRoi,
                totalRoiPercent = totalRoiPct,
                dividendYield12mPercent = dy12m,
                yieldOnCost12mPercent = yoc12m
            )
        }.sortedByDescending { it.currentValueBrl }

        val totalAssetsVal = round2(assetPerformances.sumOf { it.currentValueBrl })
        val cleanBrokerageCash = round2(brokerageCashBrl.coerceAtLeast(0.0))
        val totalPatrimony = round2(totalAssetsVal + cleanBrokerageCash)
        val totalCost = round2(assetPerformances.sumOf { it.costBasisBrl })
        val totalPriceRoi = round2(totalAssetsVal - totalCost)
        val totalPriceRoiPct = if (totalCost > 0.009) (totalPriceRoi / totalCost) * 100.0 else 0.0

        val totalDivAll = round2(receivedDividends.sumOf { it.totalAmountBrl.coerceAtLeast(0.0) })
        val totalDiv12m = round2(
            receivedDividends
                .filter { it.paymentDateEpochDay <= 0L || it.paymentDateEpochDay >= cutoff12mEpoch }
                .sumOf { it.totalAmountBrl.coerceAtLeast(0.0) }
        )
        val totalAnnounced = round2(announcedDividends.sumOf { it.totalAmountBrl.coerceAtLeast(0.0) })
        val totalRealized = round2(assets.sumOf { it.realizedProfitBrl })
        val totalRoi = round2((totalAssetsVal + totalDivAll + totalRealized) - totalCost)
        val totalSoldCost = assets.sumOf { it.totalSoldCostBrl.coerceAtLeast(0.0) }
        val totalBaseForRoi = totalCost + totalSoldCost
        val totalRoiPct = if (totalBaseForRoi > 0.009) (totalRoi / totalBaseForRoi) * 100.0 else 0.0
        val portfolioDy12m = if (totalAssetsVal > 0.009) (totalDiv12m / totalAssetsVal) * 100.0 else 0.0
        val portfolioYoc12m = if (totalCost > 0.009) (totalDiv12m / totalCost) * 100.0 else 0.0

        val classAllocations = InvestmentClass.allClasses.map { cls ->
            val matching = assetPerformances.filter { InvestmentClass.normalizeClass(it.asset.assetClass) == cls }
            val clsVal = round2(matching.sumOf { it.currentValueBrl })
            val actualPct = if (totalAssetsVal > 0.009) (clsVal / totalAssetsVal) * 100.0 else 0.0
            val targetPct = (classTargets[cls] ?: 0.0).coerceIn(0.0, 100.0)
            ClassAllocationSummary(
                assetClass = cls,
                currentValueBrl = clsVal,
                actualPercent = actualPct,
                targetPercent = targetPct,
                assetCount = matching.size
            )
        }

        val currentYm = DateCalendarUtils.currentYearMonth()
        val last6Months = (-5..0).map { offset -> DateCalendarUtils.shiftYearMonth(currentYm, offset) }
        val monthlyHistory = last6Months.map { ym ->
            val recSum = round2(
                receivedDividends.filter { it.yearMonth == ym }.sumOf { it.totalAmountBrl.coerceAtLeast(0.0) }
            )
            val annSum = round2(
                announcedDividends.filter { it.yearMonth == ym }.sumOf { it.totalAmountBrl.coerceAtLeast(0.0) }
            )
            MonthlyDividendBar(
                yearMonth = ym,
                label = formatShortMonthLabel(ym),
                receivedBrl = recSum,
                announcedBrl = annSum
            )
        }

        return PortfolioSummary(
            totalAssetsValueBrl = totalAssetsVal,
            brokerageCashBrl = cleanBrokerageCash,
            totalInvestedPatrimonyBrl = totalPatrimony,
            totalCostBasisBrl = totalCost,
            totalPriceRoiBrl = totalPriceRoi,
            totalPriceRoiPercent = totalPriceRoiPct,
            totalDividendsReceivedAllBrl = totalDivAll,
            totalDividends12mBrl = totalDiv12m,
            totalAnnouncedDividendsBrl = totalAnnounced,
            totalRealizedProfitBrl = totalRealized,
            totalRoiBrl = totalRoi,
            totalRoiPercent = totalRoiPct,
            portfolioDy12mPercent = portfolioDy12m,
            portfolioYoc12mPercent = portfolioYoc12m,
            assetPerformances = assetPerformances,
            classAllocations = classAllocations,
            monthlyDividendsHistory = monthlyHistory
        )
    }

    fun simulateSnowball(
        initialCapitalBrl: Double,
        monthlyContributionBrl: Double,
        annualAppreciationPercent: Double,
        annualDividendYieldPercent: Double,
        horizonMonths: Int
    ): SnowballSimulationResult {
        val cleanInitial = initialCapitalBrl.coerceAtLeast(0.0)
        val cleanMonthly = monthlyContributionBrl.coerceAtLeast(0.0)
        val cleanMonths = horizonMonths.coerceIn(1, 360)
        val monthlyAppreciation = ((1.0 + (annualAppreciationPercent.coerceAtLeast(0.0) / 100.0)).pow(1.0 / 12.0) - 1.0)
        val monthlyDy = (annualDividendYieldPercent.coerceAtLeast(0.0) / 100.0) / 12.0
        val combinedMonthlyRate = monthlyAppreciation + monthlyDy

        var balance = cleanInitial
        var contributed = cleanInitial
        val checkpointSet = setOf(12, 24, 36, 60, 120, 240, cleanMonths).filter { it <= cleanMonths }.sorted()
        val milestones = mutableListOf<SnowballMilestone>()

        for (m in 1..cleanMonths) {
            val dividendThisMonth = balance * monthlyDy
            val growthThisMonth = balance * monthlyAppreciation
            balance += dividendThisMonth + growthThisMonth + cleanMonthly
            contributed += cleanMonthly
            if (m in checkpointSet) {
                val yrLabel = if (m % 12 == 0) "${m / 12} ano(s)" else "$m meses"
                milestones.add(
                    SnowballMilestone(
                        months = m,
                        label = yrLabel,
                        projectedPatrimonyBrl = round2(balance),
                        totalContributedBrl = round2(contributed),
                        totalReturnsBrl = round2((balance - contributed).coerceAtLeast(0.0)),
                        projectedMonthlyPassiveIncomeBrl = round2(balance * monthlyDy)
                    )
                )
            }
        }

        val monthlyPassive = round2(balance * monthlyDy)
        val magicNumberNote = if (cleanMonthly > 0.0 && monthlyDy > 0.0001) {
            val targetForContribution = cleanMonthly / monthlyDy
            "Número Mágico (renda passiva = aporte de ${formatCurrencyBrl(cleanMonthly)}/mês): ${formatCurrencyBrl(targetForContribution)}"
        } else {
            "Informe um aporte mensal e DY > 0% para calcular o Número Mágico"
        }

        return SnowballSimulationResult(
            initialCapitalBrl = round2(cleanInitial),
            monthlyContributionBrl = round2(cleanMonthly),
            monthlyRatePercent = combinedMonthlyRate * 100.0,
            monthlyDividendYieldPercent = monthlyDy * 100.0,
            horizonMonths = cleanMonths,
            finalPatrimonyBrl = round2(balance),
            totalContributedBrl = round2(contributed),
            totalGainBrl = round2((balance - contributed).coerceAtLeast(0.0)),
            projectedMonthlyPassiveIncomeBrl = monthlyPassive,
            magicNumberLabel = magicNumberNote,
            milestones = milestones
        )
    }

    fun calculateBuyWithAveragePrice(
        currentQty: Double,
        currentAvgPriceBrl: Double,
        currentFeesBrl: Double,
        buyQty: Double,
        buyUnitPriceBrl: Double,
        buyFeesBrl: Double
    ): Triple<Double, Double, Double> {
        val cleanCurQty = currentQty.coerceAtLeast(0.0)
        val cleanBuyQty = buyQty.coerceAtLeast(0.0)
        val nextQty = cleanCurQty + cleanBuyQty
        if (nextQty <= 0.0) return Triple(0.0, 0.0, currentFeesBrl)
        val currentTotalCost = cleanCurQty * currentAvgPriceBrl.coerceAtLeast(0.0)
        val buyTotalCost = (cleanBuyQty * buyUnitPriceBrl.coerceAtLeast(0.0)) + buyFeesBrl.coerceAtLeast(0.0)
        val nextAvg = (currentTotalCost + buyTotalCost) / nextQty
        val nextFees = (currentFeesBrl + buyFeesBrl.coerceAtLeast(0.0))
        return Triple(nextQty, round4(nextAvg), round2(nextFees))
    }

    private fun formatShortMonthLabel(ym: String): String {
        val parts = ym.split("-")
        val month = parts.getOrNull(1)?.toIntOrNull() ?: 1
        val yr = parts.getOrNull(0)?.takeLast(2) ?: "26"
        val names = listOf("Jan", "Fev", "Mar", "Abr", "Mai", "Jun", "Jul", "Ago", "Set", "Out", "Nov", "Dez")
        return "${names.getOrElse(month - 1) { "Mês" }}/$yr"
    }

    fun round2(v: Double): Double = (v * 100.0).roundToLong() / 100.0
    fun round4(v: Double): Double = (v * 10000.0).roundToLong() / 10000.0
}
