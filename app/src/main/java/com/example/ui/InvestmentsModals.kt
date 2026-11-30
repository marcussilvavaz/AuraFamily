package com.example.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.BankAccount
import com.example.data.DateCalendarUtils
import com.example.data.DividendDestinationMode
import com.example.data.DividendStatus
import com.example.data.DividendTypeCatalog
import com.example.data.InvestmentAsset
import com.example.data.InvestmentClass
import com.example.data.InvestmentDividendRecord
import com.example.data.PortfolioMetricsEngine
import com.example.data.PrivacyScope
import com.example.data.formatCurrencyBrl
import com.example.ui.theme.ExpenseCoral
import com.example.ui.theme.IncomeEmerald
import java.util.Locale

private fun parseBrlDecimal(raw: String): Double {
    val clean = raw.trim().replace("R$", "").replace(" ", "")
    val normalized = if (clean.contains(",") && clean.contains(".")) {
        clean.replace(".", "").replace(",", ".")
    } else {
        clean.replace(",", ".")
    }
    return normalized.toDoubleOrNull()?.takeIf { !it.isNaN() } ?: 0.0
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddOrEditInvestmentAssetDialog(
    initialAsset: InvestmentAsset?,
    defaultScope: String,
    bankAccounts: List<BankAccount>,
    onDismiss: () -> Unit,
    onSave: (
        asset: InvestmentAsset,
        debitSourceMode: String,
        linkedAccountId: String,
        linkedAccountName: String
    ) -> Unit
) {
    val isEditing = initialAsset != null
    var ticker by remember { mutableStateOf(initialAsset?.ticker.orEmpty()) }
    var name by remember { mutableStateOf(initialAsset?.name.orEmpty()) }
    var assetClass by remember { mutableStateOf(initialAsset?.assetClass ?: InvestmentClass.ACOES) }
    var quantityText by remember { mutableStateOf(initialAsset?.quantity?.let { if (it > 0) it.toString() else "" }.orEmpty()) }
    var avgPriceText by remember { mutableStateOf(initialAsset?.averagePriceBrl?.let { if (it > 0) it.toString() else "" }.orEmpty()) }
    var feesText by remember { mutableStateOf(initialAsset?.totalFeesBrl?.let { if (it > 0) it.toString() else "" }.orEmpty()) }
    var currentPriceText by remember { mutableStateOf(initialAsset?.currentPriceBrl?.let { if (it > 0) it.toString() else "" }.orEmpty()) }
    var manualPriceOverride by remember {
        mutableStateOf(initialAsset?.manualPriceOverride ?: (assetClass == InvestmentClass.RENDA_FIXA))
    }
    var fixedIncomeRateLabel by remember { mutableStateOf(initialAsset?.fixedIncomeRateLabel.orEmpty()) }
    var brokerName by remember { mutableStateOf(initialAsset?.brokerName ?: "Corretora") }
    var scope by remember {
        mutableStateOf(initialAsset?.privacyScope ?: if (defaultScope == PrivacyScope.PERSONAL) PrivacyScope.PERSONAL else PrivacyScope.FAMILY)
    }

    var debitSourceMode by remember { mutableStateOf("NONE") }
    val nonCreditAccounts = remember(bankAccounts) { bankAccounts }
    var selectedAccount by remember { mutableStateOf(nonCreditAccounts.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isEditing) "Editar Ativo" else "Novo Ativo na Carteira", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("Classe do Ativo", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    InvestmentClass.allClasses.forEach { cls ->
                        FilterChip(
                            selected = assetClass == cls,
                            onClick = {
                                assetClass = cls
                                if (cls == InvestmentClass.RENDA_FIXA) manualPriceOverride = true
                            },
                            label = { Text("${InvestmentClass.emojiForClass(cls)} $cls") },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                OutlinedTextField(
                    value = ticker,
                    onValueChange = { ticker = it.uppercase(Locale.ROOT) },
                    label = {
                        Text(
                            if (assetClass == InvestmentClass.RENDA_FIXA) "Código / Apelido (ex.: CDB-INTER)"
                            else if (assetClass == InvestmentClass.CRIPTO) "Símbolo (ex.: BTC, ETH)"
                            else "Ticker (ex.: PETR4, MXRF11)"
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("investment_ticker_input")
                )

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome / Descrição (opcional)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = quantityText,
                        onValueChange = { quantityText = it },
                        label = { Text(if (assetClass == InvestmentClass.RENDA_FIXA) "Qtd / Cotas (1)" else "Quantidade") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("investment_qty_input")
                    )
                    OutlinedTextField(
                        value = avgPriceText,
                        onValueChange = { avgPriceText = it },
                        label = { Text("Preço Médio (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f).testTag("investment_avg_price_input")
                    )
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = currentPriceText,
                        onValueChange = { currentPriceText = it },
                        label = { Text("Valor Atual Unit. (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = feesText,
                        onValueChange = { feesText = it },
                        label = { Text("Taxas (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }

                if (assetClass == InvestmentClass.RENDA_FIXA) {
                    OutlinedTextField(
                        value = fixedIncomeRateLabel,
                        onValueChange = { fixedIncomeRateLabel = it },
                        label = { Text("Rentabilidade (ex.: 110% CDI, IPCA+6%)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Preço manual fixo", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                        Text(
                            "Desative para atualizar automaticamente pela cotação B3/Cripto gratuita",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(checked = manualPriceOverride, onCheckedChange = { manualPriceOverride = it })
                }

                OutlinedTextField(
                    value = brokerName,
                    onValueChange = { brokerName = it },
                    label = { Text("Corretora") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    listOf(PrivacyScope.FAMILY to "Familiar", PrivacyScope.PERSONAL to "Individual").forEach { (sc, lbl) ->
                        FilterChip(
                            selected = scope == sc,
                            onClick = { scope = sc },
                            label = { Text(lbl) },
                            shape = RoundedCornerShape(50)
                        )
                    }
                }

                if (!isEditing) {
                    Text("Movimentação Financeira Inicial", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf(
                            "NONE" to "Só registrar posição",
                            DividendDestinationMode.BROKERAGE to "Usar saldo da Corretora",
                            DividendDestinationMode.BANK_ACCOUNT to "Debitar de Conta"
                        ).forEach { (mode, lbl) ->
                            FilterChip(
                                selected = debitSourceMode == mode,
                                onClick = { debitSourceMode = mode },
                                label = { Text(lbl) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                    if (debitSourceMode == DividendDestinationMode.BANK_ACCOUNT && nonCreditAccounts.isNotEmpty()) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            nonCreditAccounts.forEach { acc ->
                                FilterChip(
                                    selected = selectedAccount?.id == acc.id,
                                    onClick = { selectedAccount = acc },
                                    label = { Text("${acc.iconEmoji} ${acc.name}") },
                                    shape = RoundedCornerShape(50)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val qty = parseBrlDecimal(quantityText).let {
                        if (it <= 0.0 && assetClass == InvestmentClass.RENDA_FIXA) 1.0 else it
                    }.coerceAtLeast(0.0)
                    val avg = parseBrlDecimal(avgPriceText).coerceAtLeast(0.0)
                    val fees = parseBrlDecimal(feesText).coerceAtLeast(0.0)
                    val cur = parseBrlDecimal(currentPriceText).let { if (it <= 0.0) avg else it }
                    val cleanAvg = if (!isEditing && qty > 0.0 && fees > 0.0) {
                        PortfolioMetricsEngine.round4(((qty * avg) + fees) / qty)
                    } else {
                        avg
                    }
                    val asset = (initialAsset ?: InvestmentAsset()).copy(
                        ticker = ticker.trim().uppercase(Locale.ROOT),
                        name = name.trim().ifBlank { ticker.trim().uppercase(Locale.ROOT) },
                        assetClass = assetClass,
                        quantity = qty,
                        averagePriceBrl = cleanAvg,
                        totalFeesBrl = fees,
                        currentPriceBrl = cur,
                        manualPriceOverride = manualPriceOverride || assetClass == InvestmentClass.RENDA_FIXA,
                        fixedIncomeRateLabel = fixedIncomeRateLabel.trim(),
                        brokerName = brokerName.trim().ifBlank { "Corretora" },
                        privacyScope = scope
                    )
                    onSave(
                        asset,
                        debitSourceMode,
                        selectedAccount?.id.orEmpty(),
                        selectedAccount?.name.orEmpty()
                    )
                },
                enabled = ticker.trim().isNotBlank(),
                modifier = Modifier.testTag("investment_save_btn")
            ) {
                Text("Salvar Ativo")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ContributeAssetDialog(
    asset: InvestmentAsset,
    bankAccounts: List<BankAccount>,
    onDismiss: () -> Unit,
    onConfirm: (qty: Double, unitPrice: Double, fees: Double, sourceMode: String, accId: String, accName: String) -> Unit
) {
    var qtyText by remember { mutableStateOf("") }
    var unitPriceText by remember { mutableStateOf(if (asset.effectivePriceBrl > 0) asset.effectivePriceBrl.toString() else "") }
    var feesText by remember { mutableStateOf("") }
    var sourceMode by remember { mutableStateOf(DividendDestinationMode.BROKERAGE) }
    val nonCreditAccounts = remember(bankAccounts) { bankAccounts }
    var selectedAccount by remember { mutableStateOf(nonCreditAccounts.firstOrNull()) }

    val buyQty = parseBrlDecimal(qtyText)
    val buyPrice = parseBrlDecimal(unitPriceText)
    val buyFees = parseBrlDecimal(feesText)
    val (_, newAvg, _) = PortfolioMetricsEngine.calculateBuyWithAveragePrice(
        currentQty = asset.quantity,
        currentAvgPriceBrl = asset.averagePriceBrl,
        currentFeesBrl = asset.totalFeesBrl,
        buyQty = buyQty,
        buyUnitPriceBrl = buyPrice,
        buyFeesBrl = buyFees
    )
    val totalAporte = PortfolioMetricsEngine.round2((buyQty * buyPrice) + buyFees)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Aporte em ${asset.ticker}", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("PM atual: ${formatCurrencyBrl(asset.averagePriceBrl)} • Qtd: ${asset.quantity}", style = MaterialTheme.typography.bodySmall)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qtd comprada") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it },
                        label = { Text("Preço unit. (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = feesText,
                    onValueChange = { feesText = it },
                    label = { Text("Taxas / Corretagem (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (totalAporte > 0.0) {
                    Surface(shape = RoundedCornerShape(12.dp), color = IncomeEmerald.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Total do aporte: ${formatCurrencyBrl(totalAporte)}", fontWeight = FontWeight.Bold, color = IncomeEmerald)
                            Text("Novo Preço Médio projetado: ${formatCurrencyBrl(newAvg)}", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                Text("Origem do recurso:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        DividendDestinationMode.BROKERAGE to "Saldo na Corretora",
                        "NONE" to "Só atualizar posição",
                        DividendDestinationMode.BANK_ACCOUNT to "Conta Bancária"
                    ).forEach { (m, l) ->
                        FilterChip(selected = sourceMode == m, onClick = { sourceMode = m }, label = { Text(l) }, shape = RoundedCornerShape(50))
                    }
                }
                if (sourceMode == DividendDestinationMode.BANK_ACCOUNT && nonCreditAccounts.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        nonCreditAccounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccount?.id == acc.id,
                                onClick = { selectedAccount = acc },
                                label = { Text("${acc.iconEmoji} ${acc.name}") },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(buyQty, buyPrice, buyFees, sourceMode, selectedAccount?.id.orEmpty(), selectedAccount?.name.orEmpty())
                },
                enabled = buyQty > 0.0 && buyPrice > 0.0
            ) { Text("Confirmar Aporte") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SellInvestmentAssetDialog(
    asset: InvestmentAsset,
    bankAccounts: List<BankAccount>,
    onDismiss: () -> Unit,
    onConfirm: (qty: Double, unitPrice: Double, fees: Double, destMode: String, accId: String, accName: String) -> Unit
) {
    var qtyText by remember { mutableStateOf("") }
    var unitPriceText by remember { mutableStateOf(if (asset.effectivePriceBrl > 0) asset.effectivePriceBrl.toString() else "") }
    var feesText by remember { mutableStateOf("") }
    var destMode by remember { mutableStateOf(DividendDestinationMode.BROKERAGE) }
    val nonCreditAccounts = remember(bankAccounts) { bankAccounts }
    var selectedAccount by remember { mutableStateOf(nonCreditAccounts.firstOrNull()) }

    val sellQty = parseBrlDecimal(qtyText).coerceAtMost(asset.quantity)
    val sellPrice = parseBrlDecimal(unitPriceText)
    val sellFees = parseBrlDecimal(feesText)
    val netProceeds = PortfolioMetricsEngine.round2(((sellQty * sellPrice) - sellFees).coerceAtLeast(0.0))
    val realizedDelta = PortfolioMetricsEngine.round2(netProceeds - (sellQty * asset.averagePriceBrl))

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Vender / Resgatar ${asset.ticker}", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Disponível: ${asset.quantity} (PM ${formatCurrencyBrl(asset.averagePriceBrl)})", style = MaterialTheme.typography.bodySmall)
                    TextButton(onClick = { qtyText = asset.quantity.toString() }) { Text("Vender Tudo") }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = qtyText,
                        onValueChange = { qtyText = it },
                        label = { Text("Qtd vendida") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = unitPriceText,
                        onValueChange = { unitPriceText = it },
                        label = { Text("Preço venda (R$)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = feesText,
                    onValueChange = { feesText = it },
                    label = { Text("Taxas da venda (opcional)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (sellQty > 0.0 && sellPrice > 0.0) {
                    val col = if (realizedDelta >= 0) IncomeEmerald else ExpenseCoral
                    Surface(shape = RoundedCornerShape(12.dp), color = col.copy(alpha = 0.12f), modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Text("Valor líquido: ${formatCurrencyBrl(netProceeds)}", fontWeight = FontWeight.Bold)
                            Text(
                                text = "Resultado realizado: ${if (realizedDelta >= 0) "+" else ""}${formatCurrencyBrl(realizedDelta)}",
                                color = col,
                                fontWeight = FontWeight.ExtraBold,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
                Text("Destino do valor:", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        DividendDestinationMode.BROKERAGE to "Ficar na Corretora",
                        DividendDestinationMode.BANK_ACCOUNT to "Conta Bancária",
                        "NONE" to "Só registrar baixa"
                    ).forEach { (m, l) ->
                        FilterChip(selected = destMode == m, onClick = { destMode = m }, label = { Text(l) }, shape = RoundedCornerShape(50))
                    }
                }
                if (destMode == DividendDestinationMode.BANK_ACCOUNT && nonCreditAccounts.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        nonCreditAccounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccount?.id == acc.id,
                                onClick = { selectedAccount = acc },
                                label = { Text("${acc.iconEmoji} ${acc.name}") },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(sellQty, sellPrice, sellFees, destMode, selectedAccount?.id.orEmpty(), selectedAccount?.name.orEmpty())
                },
                enabled = sellQty > 0.0 && sellPrice > 0.0
            ) { Text("Confirmar Venda") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun EditManualPriceDialog(
    asset: InvestmentAsset,
    onDismiss: () -> Unit,
    onConfirm: (newPrice: Double, keepManualLock: Boolean) -> Unit
) {
    var priceText by remember { mutableStateOf(if (asset.effectivePriceBrl > 0) asset.effectivePriceBrl.toString() else "") }
    var manualLock by remember { mutableStateOf(true) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Atualizar Preço — ${asset.ticker}", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = priceText,
                    onValueChange = { priceText = it },
                    label = { Text("Cotação / Valor unitário atual (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    Text("Manter preço manual fixo", style = MaterialTheme.typography.bodySmall)
                    Switch(checked = manualLock, onCheckedChange = { manualLock = it })
                }
            }
        },
        confirmButton = {
            val valParsed = parseBrlDecimal(priceText)
            Button(onClick = { onConfirm(valParsed, manualLock) }, enabled = valParsed > 0.0) { Text("Salvar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BrokerageCashActionDialog(
    currentCashBrl: Double,
    initialIsDeposit: Boolean,
    bankAccounts: List<BankAccount>,
    onDismiss: () -> Unit,
    onConfirm: (amountBrl: Double, isDeposit: Boolean, isAbsoluteSet: Boolean, accId: String, accName: String) -> Unit
) {
    var mode by remember { mutableStateOf(if (initialIsDeposit) "DEPOSIT" else "WITHDRAW") }
    var amountText by remember { mutableStateOf(if (mode == "SET") currentCashBrl.toString() else "") }
    var linkBankAccount by remember { mutableStateOf(false) }
    val nonCreditAccounts = remember(bankAccounts) { bankAccounts }
    var selectedAccount by remember { mutableStateOf(nonCreditAccounts.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Saldo na Corretora", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Saldo atual parado: ${formatCurrencyBrl(currentCashBrl)}", style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf("DEPOSIT" to "+ Depositar", "WITHDRAW" to "- Resgatar", "SET" to "Definir exato").forEach { (k, l) ->
                        FilterChip(selected = mode == k, onClick = { mode = k }, label = { Text(l) }, shape = RoundedCornerShape(50))
                    }
                }
                OutlinedTextField(
                    value = amountText,
                    onValueChange = { amountText = it },
                    label = { Text("Valor (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("brokerage_cash_amount_input")
                )
                if (mode != "SET" && nonCreditAccounts.isNotEmpty()) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            text = if (mode == "DEPOSIT") "Debitar de conta bancária" else "Transferir para conta bancária",
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.weight(1f)
                        )
                        Switch(checked = linkBankAccount, onCheckedChange = { linkBankAccount = it })
                    }
                    if (linkBankAccount) {
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            nonCreditAccounts.forEach { acc ->
                                FilterChip(
                                    selected = selectedAccount?.id == acc.id,
                                    onClick = { selectedAccount = acc },
                                    label = { Text("${acc.iconEmoji} ${acc.name}") },
                                    shape = RoundedCornerShape(50)
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            val parsed = parseBrlDecimal(amountText)
            Button(
                onClick = {
                    onConfirm(
                        parsed,
                        mode == "DEPOSIT",
                        mode == "SET",
                        if (linkBankAccount) selectedAccount?.id.orEmpty() else "",
                        if (linkBankAccount) selectedAccount?.name.orEmpty() else ""
                    )
                },
                enabled = parsed > 0.0 || mode == "SET"
            ) { Text("Aplicar") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@Composable
fun ClassAllocationTargetsDialog(
    currentTargets: Map<String, Double>,
    onDismiss: () -> Unit,
    onSave: (Map<String, Double>) -> Unit
) {
    val draft = remember(currentTargets) {
        mutableStateOf(
            InvestmentClass.allClasses.associateWith { cls ->
                val v = currentTargets[cls] ?: 0.0
                if (v > 0.0) v.toInt().toString() else ""
            }
        )
    }
    val totalSum = draft.value.values.sumOf { it.toDoubleOrNull() ?: 0.0 }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Metas de Alocação (%)", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Defina sua meta percentual ideal para cada classe (soma atual: ${totalSum.toInt()}%)", style = MaterialTheme.typography.bodySmall)
                InvestmentClass.allClasses.forEach { cls ->
                    OutlinedTextField(
                        value = draft.value[cls].orEmpty(),
                        onValueChange = { raw ->
                            val next = draft.value.toMutableMap()
                            next[cls] = raw.filter { it.isDigit() || it == '.' || it == ',' }.take(5)
                            draft.value = next
                        },
                        label = { Text("${InvestmentClass.emojiForClass(cls)} $cls (%)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val result = draft.value.mapValues { (_, txt) ->
                        parseBrlDecimal(txt).coerceIn(0.0, 100.0)
                    }
                    onSave(result)
                }
            ) { Text("Salvar Metas") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddDividendDialog(
    assets: List<InvestmentAsset>,
    defaultScope: String,
    bankAccounts: List<BankAccount>,
    onDismiss: () -> Unit,
    onSave: (InvestmentDividendRecord) -> Unit
) {
    var selectedAsset by remember { mutableStateOf(assets.firstOrNull()) }
    var tickerText by remember { mutableStateOf(selectedAsset?.ticker.orEmpty()) }
    var assetClass by remember { mutableStateOf(selectedAsset?.assetClass ?: InvestmentClass.FIIS) }
    var divType by remember { mutableStateOf("Rendimento FII") }
    var status by remember { mutableStateOf(DividendStatus.RECEIVED) }
    var totalAmountText by remember { mutableStateOf("") }
    var dateDigits by remember { mutableStateOf(OmniDateMaskUtils.epochDayToDigits(DateCalendarUtils.todayEpochDay())) }
    var destMode by remember { mutableStateOf(DividendDestinationMode.BROKERAGE) }
    val nonCreditAccounts = remember(bankAccounts) { bankAccounts }
    var selectedAccount by remember { mutableStateOf(nonCreditAccounts.firstOrNull()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("+ Dividendo / Rendimento", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (assets.isNotEmpty()) {
                    Text("Atalho da carteira:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        assets.take(8).forEach { asset ->
                            FilterChip(
                                selected = selectedAsset?.id == asset.id,
                                onClick = {
                                    selectedAsset = asset
                                    tickerText = asset.ticker
                                    assetClass = asset.assetClass
                                    divType = if (asset.assetClass == InvestmentClass.FIIS) "Rendimento FII" else "Dividendo"
                                },
                                label = { Text(asset.ticker) },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = tickerText,
                    onValueChange = { tickerText = it.uppercase(Locale.ROOT) },
                    label = { Text("Ticker (ex.: MXRF11, BBAS3)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dividend_ticker_input")
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    DividendTypeCatalog.allTypes.forEach { t ->
                        FilterChip(selected = divType == t, onClick = { divType = t }, label = { Text(t) }, shape = RoundedCornerShape(50))
                    }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        DividendStatus.RECEIVED to "Já Recebido",
                        DividendStatus.ANNOUNCED to "A Receber / Anunciado"
                    ).forEach { (st, lbl) ->
                        FilterChip(selected = status == st, onClick = { status = st }, label = { Text(lbl) }, shape = RoundedCornerShape(50))
                    }
                }
                OutlinedTextField(
                    value = totalAmountText,
                    onValueChange = { totalAmountText = it },
                    label = { Text("Valor total (R$)") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("dividend_amount_input")
                )
                MaskedDateTextField(
                    value = dateDigits,
                    onValueChange = { formatted, _ -> dateDigits = OmniDateMaskUtils.normalizeToDigits(formatted) },
                    label = if (status == DividendStatus.ANNOUNCED) "Data prevista de pagamento" else "Data do recebimento",
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Destino:", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    listOf(
                        DividendDestinationMode.BROKERAGE to "Reinvestido / Na Corretora",
                        DividendDestinationMode.BANK_ACCOUNT to "Conta Bancária"
                    ).forEach { (m, l) ->
                        FilterChip(selected = destMode == m, onClick = { destMode = m }, label = { Text(l) }, shape = RoundedCornerShape(50))
                    }
                }
                if (destMode == DividendDestinationMode.BANK_ACCOUNT && nonCreditAccounts.isNotEmpty()) {
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        nonCreditAccounts.forEach { acc ->
                            FilterChip(
                                selected = selectedAccount?.id == acc.id,
                                onClick = { selectedAccount = acc },
                                label = { Text("${acc.iconEmoji} ${acc.name}") },
                                shape = RoundedCornerShape(50)
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val amt = parseBrlDecimal(totalAmountText)
            Button(
                onClick = {
                    val payEpoch = OmniDateMaskUtils.digitsToEpochDayOrNull(dateDigits) ?: DateCalendarUtils.todayEpochDay()
                    val matched = selectedAsset?.takeIf { it.ticker.equals(tickerText.trim(), ignoreCase = true) }
                    val cleanQty = matched?.quantity ?: 0.0
                    val perUnit = if (cleanQty > 0.0) PortfolioMetricsEngine.round4(amt / cleanQty) else amt
                    onSave(
                        InvestmentDividendRecord(
                            assetId = matched?.id.orEmpty(),
                            ticker = tickerText.trim().uppercase(Locale.ROOT),
                            assetName = matched?.name ?: tickerText.trim().uppercase(Locale.ROOT),
                            assetClass = matched?.assetClass ?: assetClass,
                            dividendType = divType,
                            status = status,
                            amountPerUnitBrl = perUnit,
                            totalAmountBrl = PortfolioMetricsEngine.round2(amt),
                            paymentDateEpochDay = payEpoch,
                            yearMonth = DateCalendarUtils.yearMonthFromEpochDay(payEpoch),
                            destinationMode = destMode,
                            linkedAccountId = if (destMode == DividendDestinationMode.BANK_ACCOUNT) selectedAccount?.id.orEmpty() else "",
                            linkedAccountName = if (destMode == DividendDestinationMode.BANK_ACCOUNT) selectedAccount?.name.orEmpty() else "",
                            privacyScope = matched?.privacyScope
                                ?: if (defaultScope == PrivacyScope.PERSONAL) PrivacyScope.PERSONAL else PrivacyScope.FAMILY
                        )
                    )
                },
                enabled = tickerText.trim().isNotBlank() && amt > 0.0,
                modifier = Modifier.testTag("dividend_save_btn")
            ) {
                Text("Salvar Provento")
            }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Cancelar") } }
    )
}
