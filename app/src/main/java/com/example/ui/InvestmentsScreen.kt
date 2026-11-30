package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.ShowChart
import androidx.compose.material.icons.filled.TrendingUp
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
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.DateCalendarUtils
import com.example.data.DiscoveredDividendSuggestion
import com.example.data.DividendDestinationMode
import com.example.data.DividendDiscoveryOutcome
import com.example.data.DividendStatus
import com.example.data.Household
import com.example.data.InvestmentAsset
import com.example.data.InvestmentClass
import com.example.data.InvestmentDividendRecord
import com.example.data.InvestmentMarketAndAiService
import com.example.data.PortfolioMetricsEngine
import com.example.data.PrivacyScope
import com.example.data.formatCurrencyBrl
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalFinancePrivacyHideValues
import com.example.ui.theme.LocalOrganicCardRadius
import com.example.ui.theme.SavingsGold
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs

private fun maskedMoney(valueBrl: Double, hideValues: Boolean): String =
    if (hideValues) "R$ •••••" else formatCurrencyBrl(valueBrl)

private fun formatPct(pct: Double): String {
    val sign = if (pct > 0.005) "+" else ""
    return "$sign${String.format(Locale.US, "%.2f", pct)}%"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun InvestmentsScreen(
    household: Household,
    currentUserId: String,
    assets: List<InvestmentAsset>,
    dividends: List<InvestmentDividendRecord>,
    isRefreshingQuotes: Boolean,
    quoteStatusMessage: String?,
    onRefreshQuotes: (forceRefresh: Boolean) -> Unit,
    onSaveAsset: (asset: InvestmentAsset, debitMode: String, accId: String, accName: String) -> Unit,
    onContributeAsset: (asset: InvestmentAsset, qty: Double, unitPrice: Double, fees: Double, sourceMode: String, accId: String, accName: String) -> Unit,
    onSellAsset: (asset: InvestmentAsset, qty: Double, unitPrice: Double, fees: Double, destMode: String, accId: String, accName: String) -> Unit,
    onUpdateManualPrice: (asset: InvestmentAsset, newPrice: Double, manualLock: Boolean) -> Unit,
    onDeleteAsset: (assetId: String) -> Unit,
    onSaveOrConfirmDividend: (dividend: InvestmentDividendRecord, isConfirming: Boolean) -> Unit,
    onDeleteDividend: (dividendId: String) -> Unit,
    onAdjustBrokerageCash: (scope: String, amount: Double, isDeposit: Boolean, isAbsoluteSet: Boolean, accId: String, accName: String) -> Unit,
    onUpdateClassTargets: (Map<String, Double>) -> Unit,
    onShowBannerMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val cardRadius = LocalOrganicCardRadius.current
    val hideValues = LocalFinancePrivacyHideValues.current

    var scopeFilter by rememberSaveable { mutableStateOf("ALL") }
    var classFilter by rememberSaveable { mutableStateOf("ALL") }
    var dividendSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = A Receber, 1 = Recebidos

    var showAddAssetDialog by remember { mutableStateOf(false) }
    var editingAsset by remember { mutableStateOf<InvestmentAsset?>(null) }
    var contributingAsset by remember { mutableStateOf<InvestmentAsset?>(null) }
    var sellingAsset by remember { mutableStateOf<InvestmentAsset?>(null) }
    var manualPriceAsset by remember { mutableStateOf<InvestmentAsset?>(null) }
    var showBrokerageDialog by remember { mutableStateOf<Boolean?>(null) } // true=deposit, false=withdraw
    var showTargetsDialog by remember { mutableStateOf(false) }
    var showAddDividendDialog by remember { mutableStateOf(false) }

    var isDiscoveringDividends by remember { mutableStateOf(false) }
    var discoveredSuggestions by remember { mutableStateOf<List<DiscoveredDividendSuggestion>>(emptyList()) }
    var discoveryStatusNote by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(household.householdId, assets.size) {
        if (assets.any { it.quantity > 0.0 && !it.manualPriceOverride && InvestmentClass.supportsAutoB3Quote(it.assetClass) }) {
            onRefreshQuotes(false)
        }
    }

    val scopedAssets = remember(assets, scopeFilter) {
        if (scopeFilter == "ALL") assets else assets.filter { it.privacyScope == scopeFilter }
    }
    val scopedDividends = remember(dividends, scopeFilter) {
        if (scopeFilter == "ALL") dividends else dividends.filter { it.privacyScope == scopeFilter }
    }
    val scopedBrokerageCash = remember(household.brokerageCashByScope, scopeFilter, currentUserId) {
        PortfolioMetricsEngine.resolveBrokerageCashForScope(
            brokerageCashByScope = household.brokerageCashByScope,
            scopeFilter = scopeFilter,
            activeUserId = currentUserId
        )
    }

    val summary = remember(scopedAssets, scopedDividends, scopedBrokerageCash, household.investmentClassTargets) {
        PortfolioMetricsEngine.computePortfolioSummary(
            assets = scopedAssets,
            dividends = scopedDividends,
            brokerageCashBrl = scopedBrokerageCash,
            classTargets = household.investmentClassTargets
        )
    }

    val displayedAssets = remember(summary.assetPerformances, classFilter) {
        if (classFilter == "ALL") summary.assetPerformances
        else summary.assetPerformances.filter { InvestmentClass.normalizeClass(it.asset.assetClass) == classFilter }
    }

    val announcedDividends = remember(scopedDividends) {
        scopedDividends.filter { DividendStatus.normalize(it.status) == DividendStatus.ANNOUNCED }
    }
    val receivedDividends = remember(scopedDividends) {
        scopedDividends.filter { DividendStatus.normalize(it.status) == DividendStatus.RECEIVED }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("investments_screen"),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // 1. Escopo + Ações Rápidas
        val isSoloHousehold = household.members.size <= 1 && household.memberUids.size <= 1
        val isPortfolioEmpty = scopedAssets.isEmpty() && scopedDividends.isEmpty() && summary.brokerageCashBrl <= 0.0
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (!isSoloHousehold) {
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("ALL" to "Tudo", PrivacyScope.FAMILY to "Familiar", PrivacyScope.PERSONAL to "Individual").forEach { (k, l) ->
                                FilterChip(
                                    selected = scopeFilter == k,
                                    onClick = { scopeFilter = k },
                                    label = { Text(l, fontWeight = FontWeight.Bold) },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("investments_scope_$k")
                                )
                            }
                        }
                    } else {
                        Text(
                            text = "Carteira & Proventos",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (scopedAssets.isNotEmpty()) {
                        FilledTonalButton(
                            onClick = { onRefreshQuotes(true) },
                            enabled = !isRefreshingQuotes,
                            shape = RoundedCornerShape(50),
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("investments_refresh_quotes_btn")
                        ) {
                            if (isRefreshingQuotes) {
                                CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.Default.Refresh, contentDescription = "Atualizar Cotações", modifier = Modifier.size(16.dp))
                            }
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Atualizar Cotações", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
                if (!quoteStatusMessage.isNullOrBlank()) {
                    Text(
                        text = quoteStatusMessage,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }

        if (isPortfolioEmpty) {
            item {
                Surface(
                    shape = RoundedCornerShape(cardRadius),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.25f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("investments_hero_card")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Carteira de Investimentos",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Ações, FIIs, Renda Fixa, ETFs e Cripto",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Button(
                            onClick = {
                                editingAsset = null
                                showAddAssetDialog = true
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("investments_add_asset_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Começar Carteira de Investimentos", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = { showBrokerageDialog = true },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.testTag("brokerage_deposit_btn")
                    ) {
                        Text("+ Saldo em Corretora", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = { showAddDividendDialog = true },
                        shape = RoundedCornerShape(50)
                    ) {
                        Text("+ Registrar Provento", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
            }
        } else {
            // 2. Hero Card — Patrimônio Investido
            item {
                Card(
                    shape = RoundedCornerShape(cardRadius),
                    colors = CardDefaults.cardColors(containerColor = Color.Transparent),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("investments_hero_card")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.linearGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(18.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = "PATRIMÔNIO INVESTIDO",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = maskedMoney(summary.totalInvestedPatrimonyBrl, hideValues),
                                        style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                }
                                Button(
                                    onClick = {
                                        editingAsset = null
                                        showAddAssetDialog = true
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("investments_add_asset_btn")
                                ) {
                                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Novo Ativo", fontWeight = FontWeight.Bold)
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                HeroStatPill(
                                    label = "Valor em Ativos",
                                    value = maskedMoney(summary.totalAssetsValueBrl, hideValues)
                                )
                                HeroStatPill(
                                    label = "Custo Aplicado",
                                    value = maskedMoney(summary.totalCostBasisBrl, hideValues)
                                )
                                val priceColor = if (summary.totalPriceRoiBrl >= 0) IncomeEmerald else ExpenseCoral
                                HeroStatPill(
                                    label = "ROI Preço",
                                    value = "${maskedMoney(summary.totalPriceRoiBrl, hideValues)} (${formatPct(summary.totalPriceRoiPercent)})",
                                    valueColor = priceColor
                                )
                                val totalRoiColor = if (summary.totalRoiBrl >= 0) IncomeEmerald else ExpenseCoral
                                HeroStatPill(
                                    label = "ROI Total (+Div/Vendas)",
                                    value = "${maskedMoney(summary.totalRoiBrl, hideValues)} (${formatPct(summary.totalRoiPercent)})",
                                    valueColor = totalRoiColor
                                )
                                HeroStatPill(
                                    label = "DY 12m / YoC",
                                    value = "${String.format(Locale.US, "%.2f", summary.portfolioDy12mPercent)}% / ${String.format(Locale.US, "%.2f", summary.portfolioYoc12mPercent)}%",
                                    valueColor = IncomeEmerald
                                )
                            }
                        }
                    }
                }
            }

            // 3. Conta Corretora / Investimentos
            item {
                Card(
                    shape = RoundedCornerShape(cardRadius),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("investments_brokerage_card")
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                Icon(Icons.Default.AccountBalance, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("Caixa na Corretora", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                            }
                            Text(
                                text = maskedMoney(summary.brokerageCashBrl, hideValues),
                                style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                fontWeight = FontWeight.ExtraBold,
                                color = IncomeEmerald
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Proventos: ${maskedMoney(summary.totalDividendsReceivedAllBrl, hideValues)} • Lucro realizado: ${maskedMoney(summary.totalRealizedProfitBrl, hideValues)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FilledTonalButton(
                                onClick = { showBrokerageDialog = true },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("brokerage_deposit_btn")
                            ) {
                                Text("+ Depositar / Ajustar", fontWeight = FontWeight.Bold)
                            }
                            OutlinedButton(
                                onClick = { showBrokerageDialog = false },
                                shape = RoundedCornerShape(50),
                                modifier = Modifier.testTag("brokerage_withdraw_btn")
                            ) {
                                Text("Resgatar", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }

            // 4. Alocação por Classe & Metas
            if (summary.classAllocations.isNotEmpty()) {
                item {
                    Card(
                        shape = RoundedCornerShape(cardRadius),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("investments_allocation_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Alocação por Classe", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.ExtraBold)
                                TextButton(onClick = { showTargetsDialog = true }) {
                                    Text("Metas (%)", fontWeight = FontWeight.Bold)
                                }
                            }

                            if (summary.totalAssetsValueBrl > 0.0) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(RoundedCornerShape(50))
                                ) {
                                    summary.classAllocations.filter { it.actualPercent > 0.5 }.forEach { alloc ->
                                        Box(
                                            modifier = Modifier
                                                .weight(alloc.actualPercent.toFloat().coerceAtLeast(1f))
                                                .fillMaxHeight()
                                                .background(Color(InvestmentClass.colorHexForClass(alloc.assetClass)))
                                        )
                                    }
                                }
                            }

                            summary.classAllocations.forEach { alloc ->
                                val clsColor = Color(InvestmentClass.colorHexForClass(alloc.assetClass))
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable {
                                            classFilter = if (classFilter == alloc.assetClass) "ALL" else alloc.assetClass
                                        }
                                        .padding(vertical = 3.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Box(
                                            modifier = Modifier
                                                .size(9.dp)
                                                .clip(RoundedCornerShape(50))
                                                .background(clsColor)
                                        )
                                        Text(
                                            text = "${InvestmentClass.emojiForClass(alloc.assetClass)} ${alloc.assetClass} (${alloc.assetCount})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    val targetNote = if (alloc.targetPercent > 0.0) " / Meta ${alloc.targetPercent.toInt()}%" else ""
                                    Text(
                                        text = "${maskedMoney(alloc.currentValueBrl, hideValues)} • ${String.format(Locale.US, "%.1f", alloc.actualPercent)}%$targetNote",
                                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = classFilter == "ALL",
                                    onClick = { classFilter = "ALL" },
                                    label = { Text("Todas") },
                                    shape = RoundedCornerShape(50)
                                )
                                InvestmentClass.allClasses.forEach { cls ->
                                    FilterChip(
                                        selected = classFilter == cls,
                                        onClick = { classFilter = cls },
                                        label = { Text("${InvestmentClass.emojiForClass(cls)} $cls") },
                                        shape = RoundedCornerShape(50)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Meus Ativos
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Meus Ativos (${displayedAssets.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    TextButton(onClick = {
                        editingAsset = null
                        showAddAssetDialog = true
                    }) {
                        Text("+ Cadastrar", fontWeight = FontWeight.Bold)
                    }
                }
            }

            if (displayedAssets.isEmpty()) {
                item {
                    OutlinedButton(
                        onClick = {
                            editingAsset = null
                            showAddAssetDialog = true
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Começar Carteira de Investimentos", fontWeight = FontWeight.Bold)
                    }
                }
            } else {
            items(displayedAssets.size, key = { displayedAssets[it].asset.id }) { idx ->
                val itemPerf = displayedAssets[idx]
                InvestmentAssetItemCard(
                    perf = itemPerf,
                    cardRadius = cardRadius,
                    hideValues = hideValues,
                    onEditPrice = { manualPriceAsset = itemPerf.asset },
                    onContribute = { contributingAsset = itemPerf.asset },
                    onSell = { sellingAsset = itemPerf.asset },
                    onEditAsset = {
                        editingAsset = itemPerf.asset
                        showAddAssetDialog = true
                    },
                    onDeleteAsset = { onDeleteAsset(itemPerf.asset.id) }
                )
            }
        }

        // 6. Agenda & Proventos
        item {
            DividendsAgendaCard(
                cardRadius = cardRadius,
                hideValues = hideValues,
                dividendSubTab = dividendSubTab,
                onSelectSubTab = { dividendSubTab = it },
                announcedDividends = announcedDividends,
                receivedDividends = receivedDividends,
                monthlyHistory = summary.monthlyDividendsHistory,
                isDiscoveringDividends = isDiscoveringDividends,
                discoveryStatusNote = discoveryStatusNote,
                discoveredSuggestions = discoveredSuggestions,
                onAddDividendClick = { showAddDividendDialog = true },
                onDiscoverDividendsClick = {
                    if (!isDiscoveringDividends) {
                        isDiscoveringDividends = true
                        discoveryStatusNote = null
                        scope.launch {
                            when (val res = InvestmentMarketAndAiService.discoverAnnouncedDividendsOnDemand(context, scopedAssets)) {
                                is DividendDiscoveryOutcome.Success -> {
                                    discoveredSuggestions = res.suggestions
                                    discoveryStatusNote = res.summaryNote
                                }
                                is DividendDiscoveryOutcome.GroundingUnavailable -> {
                                    discoveredSuggestions = emptyList()
                                    discoveryStatusNote = res.message
                                    onShowBannerMessage(res.message)
                                }
                                is DividendDiscoveryOutcome.Error -> {
                                    discoveredSuggestions = emptyList()
                                    discoveryStatusNote = res.message
                                    onShowBannerMessage(res.message)
                                }
                            }
                            isDiscoveringDividends = false
                        }
                    }
                },
                onConfirmSuggestion = { sug ->
                    val matched = scopedAssets.firstOrNull { it.ticker.equals(sug.ticker, ignoreCase = true) }
                    val payEpoch = DateCalendarUtils.parseIsoOrBrDateToEpochDay(sug.paymentDateBr) ?: DateCalendarUtils.todayEpochDay()
                    val exEpoch = DateCalendarUtils.parseIsoOrBrDateToEpochDay(sug.exDateBr) ?: 0L
                    onSaveOrConfirmDividend(
                        InvestmentDividendRecord(
                            assetId = matched?.id.orEmpty(),
                            ticker = sug.ticker,
                            assetName = matched?.name ?: sug.assetName,
                            assetClass = matched?.assetClass ?: InvestmentClass.ACOES,
                            dividendType = sug.dividendType,
                            status = DividendStatus.ANNOUNCED,
                            amountPerUnitBrl = sug.amountPerUnitBrl,
                            totalAmountBrl = sug.estimatedTotalBrl,
                            exDateEpochDay = exEpoch,
                            paymentDateEpochDay = payEpoch,
                            yearMonth = DateCalendarUtils.yearMonthFromEpochDay(payEpoch),
                            destinationMode = DividendDestinationMode.BROKERAGE,
                            privacyScope = matched?.privacyScope ?: PrivacyScope.FAMILY,
                            sourceKind = "AI_GROUNDING",
                            notes = sug.notes
                        ),
                        false
                    )
                    discoveredSuggestions = discoveredSuggestions.filterNot { it == sug }
                },
                onConfirmAnnouncedDividend = { div ->
                    onSaveOrConfirmDividend(div, true)
                },
                onDeleteDividend = onDeleteDividend
            )
        }

            // 7. Simulador "Bola de Neve"
            item {
                SnowballSimulatorCard(
                    cardRadius = cardRadius,
                    hideValues = hideValues,
                    defaultInitialCapitalBrl = summary.totalInvestedPatrimonyBrl,
                    defaultAnnualDyPercent = summary.portfolioDy12mPercent.let { if (it > 0.5) it else 8.0 }
                )
            }
        }

        item { Spacer(modifier = Modifier.height(72.dp)) }
    }

    if (showAddAssetDialog) {
        AddOrEditInvestmentAssetDialog(
            initialAsset = editingAsset,
            defaultScope = scopeFilter,
            bankAccounts = household.bankAccounts,
            onDismiss = {
                showAddAssetDialog = false
                editingAsset = null
            },
            onSave = { asset, debitMode, accId, accName ->
                onSaveAsset(asset, debitMode, accId, accName)
                showAddAssetDialog = false
                editingAsset = null
            }
        )
    }

    contributingAsset?.let { asset ->
        ContributeAssetDialog(
            asset = asset,
            bankAccounts = household.bankAccounts,
            onDismiss = { contributingAsset = null },
            onConfirm = { qty, price, fees, sourceMode, accId, accName ->
                onContributeAsset(asset, qty, price, fees, sourceMode, accId, accName)
                contributingAsset = null
            }
        )
    }

    sellingAsset?.let { asset ->
        SellInvestmentAssetDialog(
            asset = asset,
            bankAccounts = household.bankAccounts,
            onDismiss = { sellingAsset = null },
            onConfirm = { qty, price, fees, destMode, accId, accName ->
                onSellAsset(asset, qty, price, fees, destMode, accId, accName)
                sellingAsset = null
            }
        )
    }

    manualPriceAsset?.let { asset ->
        EditManualPriceDialog(
            asset = asset,
            onDismiss = { manualPriceAsset = null },
            onConfirm = { newPrice, keepManual ->
                onUpdateManualPrice(asset, newPrice, keepManual)
                manualPriceAsset = null
            }
        )
    }

    showBrokerageDialog?.let { isDeposit ->
        BrokerageCashActionDialog(
            currentCashBrl = summary.brokerageCashBrl,
            initialIsDeposit = isDeposit,
            bankAccounts = household.bankAccounts,
            onDismiss = { showBrokerageDialog = null },
            onConfirm = { amt, dep, absSet, accId, accName ->
                onAdjustBrokerageCash(
                    if (scopeFilter == PrivacyScope.PERSONAL) PrivacyScope.PERSONAL else PrivacyScope.FAMILY,
                    amt,
                    dep,
                    absSet,
                    accId,
                    accName
                )
                showBrokerageDialog = null
            }
        )
    }

    if (showTargetsDialog) {
        ClassAllocationTargetsDialog(
            currentTargets = household.investmentClassTargets,
            onDismiss = { showTargetsDialog = false },
            onSave = { map ->
                onUpdateClassTargets(map)
                showTargetsDialog = false
            }
        )
    }

    if (showAddDividendDialog) {
        AddDividendDialog(
            assets = scopedAssets,
            defaultScope = scopeFilter,
            bankAccounts = household.bankAccounts,
            onDismiss = { showAddDividendDialog = false },
            onSave = { div ->
                onSaveOrConfirmDividend(div, false)
                showAddDividendDialog = false
            }
        )
    }
}

@Composable
private fun HeroStatPill(
    label: String,
    value: String,
    valueColor: Color = MaterialTheme.colorScheme.onSurface
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.78f)
    ) {
        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(
                text = value,
                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                fontWeight = FontWeight.ExtraBold,
                color = valueColor
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun InvestmentAssetItemCard(
    perf: com.example.data.AssetPerformanceSummary,
    cardRadius: androidx.compose.ui.unit.Dp,
    hideValues: Boolean,
    onEditPrice: () -> Unit,
    onContribute: () -> Unit,
    onSell: () -> Unit,
    onEditAsset: () -> Unit,
    onDeleteAsset: () -> Unit
) {
    val asset = perf.asset
    val clsColor = Color(InvestmentClass.colorHexForClass(asset.assetClass))
    val roiColor = if (perf.totalRoiBrl >= 0) IncomeEmerald else ExpenseCoral

    Card(
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, clsColor.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("investment_asset_card_${asset.id}")
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Surface(shape = RoundedCornerShape(50), color = clsColor.copy(alpha = 0.14f)) {
                            Text(
                                text = "${InvestmentClass.emojiForClass(asset.assetClass)} ${asset.assetClass}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = clsColor,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                        if (asset.manualPriceOverride) {
                            Text("Manual", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "${asset.ticker} • ${asset.name}",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val rateLabel = if (asset.fixedIncomeRateLabel.isNotBlank()) " • ${asset.fixedIncomeRateLabel}" else ""
                    Text(
                        text = "${asset.quantity} un × PM ${maskedMoney(asset.averagePriceBrl, hideValues)}$rateLabel",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = maskedMoney(perf.currentValueBrl, hideValues),
                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Cotação: ${maskedMoney(asset.effectivePriceBrl, hideValues)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "ROI: ${maskedMoney(perf.totalRoiBrl, hideValues)} (${formatPct(perf.totalRoiPercent)})",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = roiColor
                    )
                }
            }

            if (perf.dividendsReceived12mBrl > 0.0) {
                Text(
                    text = "Proventos 12m: ${maskedMoney(perf.dividendsReceived12mBrl, hideValues)} • DY ${String.format(Locale.US, "%.2f", perf.dividendYield12mPercent)}% • YoC ${String.format(Locale.US, "%.2f", perf.yieldOnCost12mPercent)}%",
                    style = MaterialTheme.typography.labelSmall,
                    color = IncomeEmerald,
                    fontWeight = FontWeight.SemiBold
                )
            }

            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f))

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                OutlinedButton(onClick = onEditPrice, shape = RoundedCornerShape(50), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("Cotação", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(onClick = onContribute, shape = RoundedCornerShape(50), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                    Text("+ Aporte", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
                if (asset.quantity > 0.0) {
                    OutlinedButton(onClick = onSell, shape = RoundedCornerShape(50), contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp)) {
                        Text("Vender", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    }
                }
                IconButton(onClick = onEditAsset, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar ativo", modifier = Modifier.size(17.dp))
                }
                IconButton(onClick = onDeleteAsset, modifier = Modifier.size(34.dp)) {
                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remover ativo", modifier = Modifier.size(17.dp))
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DividendsAgendaCard(
    cardRadius: androidx.compose.ui.unit.Dp,
    hideValues: Boolean,
    dividendSubTab: Int,
    onSelectSubTab: (Int) -> Unit,
    announcedDividends: List<InvestmentDividendRecord>,
    receivedDividends: List<InvestmentDividendRecord>,
    monthlyHistory: List<com.example.data.MonthlyDividendBar>,
    isDiscoveringDividends: Boolean,
    discoveryStatusNote: String?,
    discoveredSuggestions: List<DiscoveredDividendSuggestion>,
    onAddDividendClick: () -> Unit,
    onDiscoverDividendsClick: () -> Unit,
    onConfirmSuggestion: (DiscoveredDividendSuggestion) -> Unit,
    onConfirmAnnouncedDividend: (InvestmentDividendRecord) -> Unit,
    onDeleteDividend: (String) -> Unit
) {
    Card(
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, IncomeEmerald.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("investments_dividends_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Agenda & Proventos", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                FilledTonalButton(
                    onClick = onAddDividendClick,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                    modifier = Modifier.testTag("investments_add_dividend_btn")
                ) {
                    Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("+ Dividendo / Rendimento", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                }
            }

            // Histórico últimos 6 meses em barras
            val maxBar = monthlyHistory.maxOfOrNull { it.receivedBrl + it.announcedBrl }?.coerceAtLeast(1.0) ?: 1.0
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                monthlyHistory.forEach { bar ->
                    val ratio = ((bar.receivedBrl + bar.announcedBrl) / maxBar).toFloat().coerceIn(0.05f, 1f)
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(46.dp),
                            contentAlignment = Alignment.BottomCenter
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(0.62f)
                                    .fillMaxHeight(ratio)
                                    .clip(RoundedCornerShape(topStart = 6.dp, topEnd = 6.dp))
                                    .background(if (bar.receivedBrl > 0) IncomeEmerald else SavingsGold.copy(alpha = 0.65f))
                            )
                        }
                        Text(bar.label, style = MaterialTheme.typography.labelSmall)
                    }
                }
            }

            OutlinedButton(
                onClick = onDiscoverDividendsClick,
                enabled = !isDiscoveringDividends,
                shape = RoundedCornerShape(50),
                modifier = Modifier.fillMaxWidth().testTag("investments_discover_dividends_btn")
            ) {
                if (isDiscoveringDividends) {
                    CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buscando avisos na Web...", fontWeight = FontWeight.Bold)
                } else {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Buscar Avisos de Proventos (IA / Web)", fontWeight = FontWeight.Bold)
                }
            }

            AnimatedVisibility(visible = !discoveryStatusNote.isNullOrBlank()) {
                Surface(shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f), modifier = Modifier.fillMaxWidth()) {
                    Text(discoveryStatusNote.orEmpty(), style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(10.dp))
                }
            }

            discoveredSuggestions.forEach { sug ->
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = SavingsGold.copy(alpha = 0.12f),
                    border = BorderStroke(1.dp, SavingsGold.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${sug.ticker} • ${sug.dividendType}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                            Text(
                                "Unit: ${formatCurrencyBrl(sug.amountPerUnitBrl)} • Est: ${maskedMoney(sug.estimatedTotalBrl, hideValues)} • Pgto ${sug.paymentDateBr}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        FilledTonalButton(onClick = { onConfirmSuggestion(sug) }, shape = RoundedCornerShape(50)) {
                            Text("Confirmar", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = dividendSubTab == 0,
                    onClick = { onSelectSubTab(0) },
                    label = { Text("A Receber (${announcedDividends.size})") },
                    shape = RoundedCornerShape(50)
                )
                FilterChip(
                    selected = dividendSubTab == 1,
                    onClick = { onSelectSubTab(1) },
                    label = { Text("Recebidos (${receivedDividends.size})") },
                    shape = RoundedCornerShape(50)
                )
            }

            val listToShow = if (dividendSubTab == 0) announcedDividends else receivedDividends
            if (listToShow.isEmpty()) {
                Text(
                    text = if (dividendSubTab == 0) "Nenhum provento anunciado pendente." else "Nenhum provento recebido registrado ainda.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                listToShow.forEach { div ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${div.ticker} • ${div.dividendType}", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.bodySmall)
                                val destLbl = if (div.destinationMode == DividendDestinationMode.BANK_ACCOUNT) {
                                    "Conta ${div.linkedAccountName.ifBlank { "Bancária" }}"
                                } else {
                                    "Corretora"
                                }
                                Text(
                                    "${DateCalendarUtils.formatEpochDayPt(div.paymentDateEpochDay)} • $destLbl",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = maskedMoney(div.totalAmountBrl, hideValues),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                                    fontWeight = FontWeight.ExtraBold,
                                    color = IncomeEmerald
                                )
                                if (div.status == DividendStatus.ANNOUNCED) {
                                    IconButton(onClick = { onConfirmAnnouncedDividend(div) }, modifier = Modifier.size(34.dp)) {
                                        Icon(Icons.Default.CheckCircle, contentDescription = "Confirmar recebimento", tint = IncomeEmerald, modifier = Modifier.size(18.dp))
                                    }
                                }
                                IconButton(onClick = { onDeleteDividend(div.id) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "Remover provento", modifier = Modifier.size(17.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SnowballSimulatorCard(
    cardRadius: androidx.compose.ui.unit.Dp,
    hideValues: Boolean,
    defaultInitialCapitalBrl: Double,
    defaultAnnualDyPercent: Double
) {
    var capitalText by remember(defaultInitialCapitalBrl) {
        mutableStateOf(if (defaultInitialCapitalBrl > 0) defaultInitialCapitalBrl.toInt().toString() else "10000")
    }
    var monthlyText by remember { mutableStateOf("1000") }
    var annualGrowthText by remember { mutableStateOf("8") }
    var annualDyText by remember { mutableStateOf(String.format(Locale.US, "%.1f", defaultAnnualDyPercent)) }
    var horizonMonths by rememberSaveable { mutableIntStateOf(60) }

    val simResult = remember(capitalText, monthlyText, annualGrowthText, annualDyText, horizonMonths) {
        val cap = capitalText.replace(",", ".").toDoubleOrNull() ?: 0.0
        val mon = monthlyText.replace(",", ".").toDoubleOrNull() ?: 0.0
        val growth = annualGrowthText.replace(",", ".").toDoubleOrNull() ?: 0.0
        val dy = annualDyText.replace(",", ".").toDoubleOrNull() ?: 0.0
        PortfolioMetricsEngine.simulateSnowball(
            initialCapitalBrl = cap,
            monthlyContributionBrl = mon,
            annualAppreciationPercent = growth,
            annualDividendYieldPercent = dy,
            horizonMonths = horizonMonths
        )
    }

    Card(
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("investments_snowball_card")
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Default.TrendingUp, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text("Simulador \"Bola de Neve\"", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                    Text("Projeção com reinvestimento automático de dividendos", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = capitalText,
                    onValueChange = { capitalText = it },
                    label = { Text("Capital Inicial") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = monthlyText,
                    onValueChange = { monthlyText = it },
                    label = { Text("Aporte/mês") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = annualGrowthText,
                    onValueChange = { annualGrowthText = it },
                    label = { Text("Valoriz. %/ano") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = annualDyText,
                    onValueChange = { annualDyText = it },
                    label = { Text("DY %/ano") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }

            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                listOf(12 to "1 ano", 36 to "3 anos", 60 to "5 anos", 120 to "10 anos", 240 to "20 anos").forEach { (m, l) ->
                    FilterChip(
                        selected = horizonMonths == m,
                        onClick = { horizonMonths = m },
                        label = { Text(l) },
                        shape = RoundedCornerShape(50)
                    )
                }
            }

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.08f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Patrimônio Projetado: ${maskedMoney(simResult.finalPatrimonyBrl, hideValues)}",
                        style = MaterialTheme.typography.titleMedium.copy(fontFamily = JetBrainsMonoFontFamily),
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Renda Passiva Mensal Estimada: ${maskedMoney(simResult.projectedMonthlyPassiveIncomeBrl, hideValues)}/mês",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = IncomeEmerald
                    )
                    Text(
                        text = "Total Aportado: ${maskedMoney(simResult.totalContributedBrl, hideValues)} • Juros Compostos: ${maskedMoney(simResult.totalGainBrl, hideValues)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = if (hideValues) "Número Mágico oculto pelo modo privacidade" else simResult.magicNumberLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
