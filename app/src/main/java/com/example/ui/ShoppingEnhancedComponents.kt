package com.example.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.RadioButtonUnchecked
import androidx.compose.material.icons.filled.ReceiptLong
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ShoppingBag
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.BankAccount
import com.example.data.FamilyMuralItem
import com.example.data.PriceHistoryEntry
import com.example.data.ProductPriceSummary
import com.example.data.ReceiptExtractedItem
import com.example.data.ReceiptExtractionResult
import com.example.data.ShoppingAiAndPriceService
import com.example.data.ShoppingCategoryCatalog
import com.example.data.formatCurrencyBrl
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.LocalOrganicCardRadius
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private fun formatQuoteTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return ""
    return runCatching {
        SimpleDateFormat("dd/MM HH:mm", Locale("pt", "BR")).format(Date(epochMs))
    }.getOrDefault("")
}

private fun firstNameOrInitial(raw: String): String {
    val clean = raw.trim()
    if (clean.isBlank()) return ""
    val first = clean.substringBefore(" ")
    return if (first.length <= 12) first else "${first.take(11)}…"
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ShoppingSummaryAndToolbarCard(
    pendingItemsCount: Int,
    checkedItemsCount: Int,
    pendingEstimatedTotalBrl: Double,
    checkedEstimatedTotalBrl: Double,
    priceSearchCity: String,
    priceHistoryCount: Int,
    isQuotingAll: Boolean,
    isReadingReceipt: Boolean,
    accentColor: Color,
    onEditCityClick: () -> Unit,
    onQuoteAllClick: () -> Unit,
    onScanReceiptCamera: () -> Unit,
    onPickReceiptGallery: () -> Unit,
    onOpenPriceHistory: () -> Unit,
    onClearCompletedClick: (() -> Unit)? = null
) {
    val organicButtonShape = com.example.ui.theme.omniOrganicButtonShape()
    var showReceiptSourceChooser by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }

    if (showReceiptSourceChooser) {
        AlertDialog(
            onDismissRequest = { showReceiptSourceChooser = false },
            title = { Text("Ler Cupom Fiscal", fontWeight = FontWeight.ExtraBold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "Envie a foto do cupom fiscal para extrair itens, preços e histórico.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Button(
                        onClick = {
                            showReceiptSourceChooser = false
                            onScanReceiptCamera()
                        },
                        shape = organicButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_receipt_camera")
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Tirar Foto do Cupom", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = {
                            showReceiptSourceChooser = false
                            onPickReceiptGallery()
                        },
                        shape = organicButtonShape,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("btn_receipt_gallery")
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Escolher da Galeria", fontWeight = FontWeight.Bold)
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showReceiptSourceChooser = false }) {
                    Text("Fechar")
                }
            }
        )
    }

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("shopping_summary_toolbar_card"),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                modifier = Modifier.weight(1f),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Column {
                    Text(
                        text = "Estimado ($pendingItemsCount)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = formatCurrencyBrl(pendingEstimatedTotalBrl),
                        style = MaterialTheme.typography.titleSmall.merge(TextStyle(fontFeatureSettings = "tnum")),
                        fontWeight = FontWeight.ExtraBold,
                        color = accentColor,
                        maxLines = 1
                    )
                }

                VerticalDivider(
                    modifier = Modifier.height(26.dp),
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f)
                )

                Column {
                    Text(
                        text = "Carrinho ($checkedItemsCount)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1
                    )
                    Text(
                        text = formatCurrencyBrl(checkedEstimatedTotalBrl),
                        style = MaterialTheme.typography.titleSmall.merge(TextStyle(fontFeatureSettings = "tnum")),
                        fontWeight = FontWeight.ExtraBold,
                        color = IncomeEmerald,
                        maxLines = 1
                    )
                }
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledTonalButton(
                    onClick = onQuoteAllClick,
                    enabled = !isQuotingAll && pendingItemsCount > 0,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("btn_quote_all_shopping")
                ) {
                    if (isQuotingAll) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isQuotingAll) "..." else "Cotar IA",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                OutlinedButton(
                    onClick = { showReceiptSourceChooser = true },
                    enabled = !isReadingReceipt,
                    shape = RoundedCornerShape(50),
                    contentPadding = PaddingValues(horizontal = 9.dp, vertical = 4.dp),
                    modifier = Modifier
                        .height(34.dp)
                        .testTag("btn_scan_fiscal_receipt")
                ) {
                    if (isReadingReceipt) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Default.ReceiptLong, contentDescription = null, modifier = Modifier.size(14.dp))
                    }
                    Spacer(modifier = Modifier.width(3.dp))
                    Text(
                        text = if (isReadingReceipt) "..." else "Cupom",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }

                Box {
                    IconButton(
                        onClick = { showOverflowMenu = true },
                        modifier = Modifier
                            .size(34.dp)
                            .testTag("btn_shopping_overflow_menu")
                    ) {
                        Icon(
                            imageVector = Icons.Default.MoreVert,
                            contentDescription = "Mais opções da lista",
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    DropdownMenu(
                        expanded = showOverflowMenu,
                        onDismissRequest = { showOverflowMenu = false }
                    ) {
                        DropdownMenuItem(
                            text = { Text("Histórico de Preços ($priceHistoryCount)") },
                            leadingIcon = { Icon(Icons.Default.History, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showOverflowMenu = false
                                onOpenPriceHistory()
                            },
                            modifier = Modifier.testTag("btn_open_price_history")
                        )
                        DropdownMenuItem(
                            text = {
                                Column {
                                    Text("Cidade de Pesquisa")
                                    Text(
                                        text = priceSearchCity.ifBlank { "Rio de Janeiro - RJ" },
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            },
                            leadingIcon = { Icon(Icons.Default.LocationOn, contentDescription = null, modifier = Modifier.size(18.dp)) },
                            onClick = {
                                showOverflowMenu = false
                                onEditCityClick()
                            },
                            modifier = Modifier.testTag("btn_edit_price_search_city")
                        )
                        if (checkedItemsCount > 0 && onClearCompletedClick != null) {
                            DropdownMenuItem(
                                text = { Text("Limpar Comprados ($checkedItemsCount)") },
                                leadingIcon = { Icon(Icons.Default.CleaningServices, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                onClick = {
                                    showOverflowMenu = false
                                    onClearCompletedClick()
                                },
                                modifier = Modifier.testTag("btn_clear_completed_mural")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ShoppingItemRowEnhanced(
    item: FamilyMuralItem,
    historySummary: ProductPriceSummary?,
    priceSearchCity: String,
    isQuotingThisItem: Boolean,
    accentColor: Color,
    cardRadius: androidx.compose.ui.unit.Dp,
    onToggleCheckOrPromptPrice: () -> Unit,
    onQuoteSingleItem: () -> Unit,
    onEditItem: () -> Unit,
    onPromptPaidPrice: () -> Unit,
    onDeleteItem: () -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var expanded by remember(item.id) { mutableStateOf(false) }

    val creatorColor = remember(item.addedByColorHex) {
        if (item.addedByColorHex != 0L) Color(item.addedByColorHex.toInt()) else accentColor
    }
    val displayCat = ShoppingCategoryCatalog.normalizeCategory(item.category)
    val catEmoji = ShoppingCategoryCatalog.emojiFor(displayCat)
    val creatorShort = remember(item.addedBy) { firstNameOrInitial(item.addedBy) }
    val checkerShort = remember(item.checkedBy) { firstNameOrInitial(item.checkedBy) }

    val refPrice = item.effectiveReferenceUnitPriceBrl
    val isPaidShown = item.paidUnitPriceBrl > 0.0
    val displayPrice = if (isPaidShown) item.paidUnitPriceBrl else item.quotedPriceBrl
    val isBelowHistoricalMin = historySummary != null &&
        refPrice > 0.0 &&
        refPrice < historySummary.minPriceBrl - 0.01

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { expanded = !expanded }
            .padding(vertical = 7.dp)
            .testTag("mural_shopping_item_${item.id}")
    ) {
        // Clean 2-line checklist row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            IconButton(
                onClick = onToggleCheckOrPromptPrice,
                modifier = Modifier
                    .size(36.dp)
                    .testTag("btn_toggle_shop_${item.id}")
            ) {
                Icon(
                    imageVector = if (item.done) Icons.Default.CheckCircle else Icons.Default.RadioButtonUnchecked,
                    contentDescription = if (item.done) "Desmarcar item" else "Marcar como comprado",
                    tint = if (item.done) IncomeEmerald else accentColor,
                    modifier = Modifier.size(22.dp)
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                // Line 1: Name + thin quantity chip
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = if (item.done) FontWeight.Medium else FontWeight.SemiBold,
                        textDecoration = if (item.done) TextDecoration.LineThrough else TextDecoration.None,
                        color = if (item.done) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (item.quantity.isNotBlank()) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accentColor.copy(alpha = 0.12f)
                        ) {
                            Text(
                                text = item.quantity,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = accentColor,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 1.dp)
                            )
                        }
                    }
                }

                // Line 2: Category • First name • (✓ checked or lowest price indicator)
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(6.dp)
                            .clip(CircleShape)
                            .background(creatorColor)
                    )
                    val metaParts = buildList {
                        add("$catEmoji $displayCat")
                        if (creatorShort.isNotBlank()) add(creatorShort)
                        if (item.done && checkerShort.isNotBlank()) add("✓ $checkerShort")
                        if (isBelowHistoricalMin) add("⬇ Menor preço")
                    }.joinToString(" • ")
                    Text(
                        text = metaParts,
                        style = MaterialTheme.typography.labelSmall,
                        color = if (isBelowHistoricalMin) IncomeEmerald else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isBelowHistoricalMin) FontWeight.Bold else FontWeight.Normal,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Right: Price (tnum) + subtle chevron
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (isQuotingThisItem) {
                    CircularProgressIndicator(modifier = Modifier.size(15.dp), strokeWidth = 2.dp)
                } else if (displayPrice > 0.0) {
                    Text(
                        text = formatCurrencyBrl(displayPrice),
                        style = MaterialTheme.typography.labelLarge.merge(TextStyle(fontFeatureSettings = "tnum")),
                        fontWeight = FontWeight.Bold,
                        color = if (isPaidShown || isBelowHistoricalMin) IncomeEmerald else MaterialTheme.colorScheme.onSurface,
                        maxLines = 1
                    )
                }
                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Recolher detalhes" else "Ver detalhes e ações",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Progressive disclosure on TAP
        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 44.dp, top = 8.dp, bottom = 2.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (displayPrice > 0.0) {
                    val displayStore = if (isPaidShown) item.paidStoreName else item.quotedStoreName
                    val displayTime = formatQuoteTimestamp(if (isPaidShown) item.paidAtEpochMs else item.quotedAtEpochMs)
                    val metaLine = listOfNotNull(
                        (if (isPaidShown) "Pago: " else "Cotado: ") + formatCurrencyBrl(displayPrice),
                        displayStore.takeIf { it.isNotBlank() },
                        displayTime.takeIf { it.isNotBlank() }
                    ).joinToString(" • ")

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                            .clickable { onPromptPaidPrice() }
                            .padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = metaLine,
                            style = MaterialTheme.typography.labelSmall.merge(TextStyle(fontFeatureSettings = "tnum")),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        if (!isPaidShown && item.quotedUrl.startsWith("http")) {
                            TextButton(
                                onClick = { runCatching { uriHandler.openUri(item.quotedUrl) } },
                                contentPadding = PaddingValues(horizontal = 6.dp, vertical = 0.dp),
                                modifier = Modifier
                                    .height(26.dp)
                                    .testTag("btn_open_quote_url_${item.id}")
                            ) {
                                Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(13.dp))
                                Spacer(modifier = Modifier.width(3.dp))
                                Text("Oferta", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }

                if (historySummary != null) {
                    val last = historySummary.lastPurchase
                    val storeTxt = last.storeName.ifBlank { "Mercado" }
                    val dateSuffix = if (last.dateBr.isNotBlank()) " (${last.dateBr})" else ""
                    Text(
                        text = "Última compra: ${formatCurrencyBrl(last.unitPriceBrl)} em $storeTxt$dateSuffix",
                        style = MaterialTheme.typography.labelSmall.merge(TextStyle(fontFeatureSettings = "tnum")),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = onQuoteSingleItem,
                        enabled = !isQuotingThisItem,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("btn_quote_single_${item.id}")
                    ) {
                        Icon(Icons.Default.Search, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Cotar IA", style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        onClick = {
                            val url = ShoppingAiAndPriceService.buildGoogleShoppingUrl(
                                itemTitle = item.title,
                                cityNeighborhood = priceSearchCity
                            )
                            runCatching { uriHandler.openUri(url) }
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("btn_google_shopping_${item.id}")
                    ) {
                        Icon(Icons.Default.ShoppingBag, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Google", style = MaterialTheme.typography.labelSmall)
                    }

                    OutlinedButton(
                        onClick = onEditItem,
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("btn_edit_shop_${item.id}")
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Editar", style = MaterialTheme.typography.labelSmall)
                    }

                    TextButton(
                        onClick = onDeleteItem,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                        modifier = Modifier
                            .height(32.dp)
                            .testTag("btn_delete_shop_${item.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Default.DeleteOutline,
                            contentDescription = "Remover item",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(3.dp))
                        Text("Excluir", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AddShoppingItemDialog(
    availableCategories: List<String>,
    initialCategory: String = ShoppingCategoryCatalog.MERCADO,
    onDismiss: () -> Unit,
    onAdd: (title: String, quantity: String, category: String) -> Unit
) {
    var titleInput by remember { mutableStateOf("") }
    var qtyInput by remember { mutableStateOf("1 un") }
    val quantityPresets = remember { listOf("1 un", "2x", "3x", "1 kg", "500g", "1 cx") }
    val dedupCategories = remember(availableCategories) {
        val withoutOutros = availableCategories.filterNot { it.equals(ShoppingCategoryCatalog.OUTROS, ignoreCase = true) }
        withoutOutros + ShoppingCategoryCatalog.OUTROS
    }
    var selectedCategory by remember(initialCategory) {
        mutableStateOf(
            dedupCategories.firstOrNull { it.equals(initialCategory, ignoreCase = true) }
                ?: ShoppingCategoryCatalog.MERCADO
        )
    }
    var customCategoryName by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo Item na Lista", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("O que comprar?") },
                    placeholder = { Text("Ex.: Arroz 5kg, Leite, Fralda...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_mural_new_item")
                )

                Text(
                    text = "Quantidade",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    quantityPresets.forEach { preset ->
                        FilterChip(
                            selected = qtyInput == preset,
                            onClick = { qtyInput = preset },
                            label = { Text(preset, style = MaterialTheme.typography.labelSmall) }
                        )
                    }
                }
                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it.take(20) },
                    label = { Text("Quantidade personalizada") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = "Categoria / Corredor",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dedupCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory.equals(cat, ignoreCase = true),
                            onClick = { selectedCategory = cat },
                            label = {
                                Text(
                                    text = "${ShoppingCategoryCatalog.emojiFor(cat)} $cat",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }
                AnimatedVisibility(visible = selectedCategory.equals(ShoppingCategoryCatalog.OUTROS, ignoreCase = true)) {
                    OutlinedTextField(
                        value = customCategoryName,
                        onValueChange = { customCategoryName = it.take(36) },
                        label = { Text("Categoria personalizada (opcional)") },
                        placeholder = { Text("Deixe em branco para Outros") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val cleanTitle = titleInput.trim()
                    if (cleanTitle.isNotBlank()) {
                        val finalCat = if (selectedCategory.equals(ShoppingCategoryCatalog.OUTROS, ignoreCase = true) && customCategoryName.isNotBlank()) {
                            customCategoryName.trim()
                        } else {
                            selectedCategory
                        }
                        onAdd(cleanTitle, qtyInput.trim().ifBlank { "1 un" }, finalCat)
                    }
                },
                enabled = titleInput.isNotBlank(),
                modifier = Modifier.testTag("btn_add_mural_item_confirm")
            ) {
                Text("Adicionar", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun DuplicateShoppingItemConfirmDialog(
    duplicateCandidates: List<com.example.data.ShoppingDuplicateCandidate>,
    alreadySavedBatchTitles: List<String> = emptyList(),
    onAddAnyway: () -> Unit,
    onSkip: () -> Unit
) {
    if (duplicateCandidates.isEmpty()) return
    val isSingle = duplicateCandidates.size == 1
    val first = duplicateCandidates.first()

    AlertDialog(
        onDismissRequest = onSkip,
        title = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Default.WarningAmber,
                    contentDescription = null,
                    tint = Color(0xFFF59E0B)
                )
                Text(
                    text = if (isSingle) "Item já está na lista" else "Itens repetidos na lista",
                    fontWeight = FontWeight.ExtraBold
                )
            }
        },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("dialog_duplicate_shopping_item"),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (alreadySavedBatchTitles.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IncomeEmerald.copy(alpha = 0.14f)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.CheckCircle,
                                contentDescription = null,
                                tint = IncomeEmerald,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Adicionado(s) normalmente: ${alreadySavedBatchTitles.joinToString(", ")}",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = IncomeEmerald
                            )
                        }
                    }
                }

                Text(
                    text = if (isSingle) {
                        "Encontramos \"${first.title}\" na sua Lista de Compras:"
                    } else {
                        "Os seguintes itens já estão cadastrados na sua Lista de Compras:"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                duplicateCandidates.forEach { dup ->
                    val existing = dup.existingItem
                    val isInCart = existing.done
                    val statusBadgeColor = if (isInCart) IncomeEmerald else Color(0xFFF59E0B)
                    val statusLabel = com.example.data.ShoppingDuplicateDetector.formatExistingStatusLabelPt(existing)
                    val catNorm = ShoppingCategoryCatalog.normalizeCategory(existing.category)
                    val qtySuffix = existing.quantity.trim().takeIf { it.isNotBlank() }?.let { " • $it" }.orEmpty()

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = "${existing.title}$qtySuffix",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${ShoppingCategoryCatalog.emojiFor(catNorm)} $catNorm",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = statusBadgeColor.copy(alpha = 0.14f)
                            ) {
                                Text(
                                    text = statusLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = statusBadgeColor,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }

                Text(
                    text = "Deseja adicionar mesmo assim ou manter apenas o que já existe?",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onAddAnyway,
                modifier = Modifier.testTag("btn_duplicate_shopping_add_anyway")
            ) {
                Text("Adicionar mesmo assim", fontWeight = FontWeight.Bold)
            }
        },
        dismissButton = {
            OutlinedButton(
                onClick = onSkip,
                modifier = Modifier.testTag("btn_duplicate_shopping_skip")
            ) {
                Text("Não adicionar", fontWeight = FontWeight.SemiBold)
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun EditShoppingItemDialog(
    item: FamilyMuralItem,
    availableCategories: List<String>,
    onDismiss: () -> Unit,
    onSave: (title: String, quantity: String, category: String) -> Unit
) {
    var titleInput by remember(item.id) { mutableStateOf(item.title) }
    var qtyInput by remember(item.id) { mutableStateOf(item.quantity.ifBlank { "1 un" }) }
    val dedupCategories = remember(availableCategories) {
        val withoutOutros = availableCategories.filterNot { it.equals(ShoppingCategoryCatalog.OUTROS, ignoreCase = true) }
        withoutOutros + ShoppingCategoryCatalog.OUTROS
    }
    val normalizedCurrent = ShoppingCategoryCatalog.normalizeCategory(item.category)
    val isBuiltIn = dedupCategories.any { it.equals(normalizedCurrent, ignoreCase = true) }
    var selectedCategory by remember(item.id) {
        mutableStateOf(if (isBuiltIn) normalizedCurrent else ShoppingCategoryCatalog.OUTROS)
    }
    var customCategory by remember(item.id) {
        mutableStateOf(if (isBuiltIn) "" else normalizedCurrent)
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Editar Item da Lista", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = titleInput,
                    onValueChange = { titleInput = it },
                    label = { Text("Nome do Item") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_edit_shop_title")
                )
                OutlinedTextField(
                    value = qtyInput,
                    onValueChange = { qtyInput = it.take(20) },
                    label = { Text("Quantidade (ex: 2x, 1 kg)") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_edit_shop_qty")
                )
                Text(
                    text = "Categoria / Corredor",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    dedupCategories.forEach { cat ->
                        FilterChip(
                            selected = selectedCategory.equals(cat, ignoreCase = true),
                            onClick = { selectedCategory = cat },
                            label = {
                                Text(
                                    text = "${ShoppingCategoryCatalog.emojiFor(cat)} $cat",
                                    style = MaterialTheme.typography.labelSmall,
                                    maxLines = 1,
                                    softWrap = false
                                )
                            }
                        )
                    }
                }
                AnimatedVisibility(visible = selectedCategory.equals(ShoppingCategoryCatalog.OUTROS, ignoreCase = true)) {
                    OutlinedTextField(
                        value = customCategory,
                        onValueChange = { customCategory = it.take(36) },
                        label = { Text("Categoria personalizada (opcional)") },
                        placeholder = { Text("Deixe em branco para Outros") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val finalCat = if (selectedCategory.equals(ShoppingCategoryCatalog.OUTROS, ignoreCase = true) && customCategory.isNotBlank()) {
                        customCategory.trim()
                    } else {
                        selectedCategory
                    }
                    if (titleInput.isNotBlank()) {
                        onSave(
                            titleInput.trim(),
                            qtyInput.trim().ifBlank { "1 un" },
                            finalCat
                        )
                    }
                },
                enabled = titleInput.isNotBlank(),
                modifier = Modifier.testTag("btn_save_edit_shop_item")
            ) {
                Text("Salvar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PurchasePricePromptDialog(
    item: FamilyMuralItem,
    historySummary: ProductPriceSummary?,
    recentStores: List<String>,
    onDismiss: () -> Unit,
    onConfirmWithPrice: (unitPriceBrl: Double, storeName: String) -> Unit,
    onJustMarkCompleted: () -> Unit
) {
    val defaultPrice = when {
        item.paidUnitPriceBrl > 0.0 -> item.paidUnitPriceBrl
        item.quotedPriceBrl > 0.0 -> item.quotedPriceBrl
        else -> 0.0
    }
    var priceInput by remember(item.id) {
        mutableStateOf(
            if (defaultPrice > 0.0) String.format(Locale.US, "%.2f", defaultPrice) else ""
        )
    }
    var storeInput by remember(item.id) {
        mutableStateOf(
            item.paidStoreName.ifBlank { item.quotedStoreName }
        )
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar Preço Pago?", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Item: ${item.title} (${item.quantity.ifBlank { "1 un" }})",
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Bold
                )
                if (historySummary != null) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "Histórico: última compra ${formatCurrencyBrl(historySummary.lastPurchase.unitPriceBrl)} no ${historySummary.lastPurchase.storeName.ifBlank { "Mercado" }} • menor registrado ${formatCurrencyBrl(historySummary.minPriceBrl)}",
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
                OutlinedTextField(
                    value = priceInput,
                    onValueChange = { raw -> priceInput = raw.filter { it.isDigit() || it == ',' || it == '.' } },
                    label = { Text("Valor pago unitário (R$) - opcional") },
                    placeholder = { Text("Ex.: 8,99") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_purchase_price_brl")
                )
                OutlinedTextField(
                    value = storeInput,
                    onValueChange = { storeInput = it.take(60) },
                    label = { Text("Mercado / Loja (opcional)") },
                    placeholder = { Text("Ex.: Zona Sul, Guanabara, Drogasil") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("input_purchase_store")
                )
                if (recentStores.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        recentStores.take(5).forEach { st ->
                            FilterChip(
                                selected = storeInput.equals(st, ignoreCase = true),
                                onClick = { storeInput = st },
                                label = { Text(st, style = MaterialTheme.typography.labelSmall, maxLines = 1) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val parsedPrice = priceInput.replace(",", ".").trim().toDoubleOrNull()
            Button(
                onClick = {
                    if (parsedPrice != null && parsedPrice > 0.0) {
                        onConfirmWithPrice(parsedPrice, storeInput.trim())
                    } else {
                        onJustMarkCompleted()
                    }
                },
                modifier = Modifier.testTag("btn_confirm_purchase_with_price")
            ) {
                Text(if (parsedPrice != null && parsedPrice > 0.0) "Salvar & Marcar" else "Marcar Comprado")
            }
        },
        dismissButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                TextButton(onClick = onDismiss) { Text("Cancelar") }
                if (!item.done) {
                    TextButton(
                        onClick = onJustMarkCompleted,
                        modifier = Modifier.testTag("btn_just_mark_bought")
                    ) {
                        Text("Só marcar")
                    }
                }
            }
        }
    )
}

@Composable
fun GroundingFallbackDialog(
    errorMessage: String,
    sampleQueryTitle: String,
    cityNeighborhood: String,
    initialAlwaysUseFreeEstimate: Boolean = false,
    onAlwaysUseFreeEstimateChanged: (Boolean) -> Unit = {},
    onDismiss: () -> Unit,
    onEstimateWithAiOffline: (rememberAlwaysFree: Boolean) -> Unit
) {
    val uriHandler = LocalUriHandler.current
    var alwaysUseFreeEstimate by remember(initialAlwaysUseFreeEstimate) {
        mutableStateOf(initialAlwaysUseFreeEstimate)
    }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Busca Web Indisponível no Momento", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "A busca ao vivo via Google Search Grounding atingiu o limite ou requer faturamento ativo na conta Gemini.",
                    style = MaterialTheme.typography.bodySmall
                )
                if (errorMessage.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 3,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(8.dp)
                        )
                    }
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .clickable {
                            val next = !alwaysUseFreeEstimate
                            alwaysUseFreeEstimate = next
                            onAlwaysUseFreeEstimateChanged(next)
                        }
                        .padding(vertical = 4.dp)
                        .testTag("chk_always_use_free_estimate"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Checkbox(
                        checked = alwaysUseFreeEstimate,
                        onCheckedChange = { checked ->
                            alwaysUseFreeEstimate = checked
                            onAlwaysUseFreeEstimateChanged(checked)
                        }
                    )
                    Text(
                        text = "Usar sempre estimativa gratuita (não tentar busca web ao vivo)",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.weight(1f)
                    )
                }
                Button(
                    onClick = {
                        val url = ShoppingAiAndPriceService.buildGoogleShoppingUrl(
                            itemTitle = sampleQueryTitle,
                            cityNeighborhood = cityNeighborhood
                        )
                        runCatching { uriHandler.openUri(url) }
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_fallback_google_shopping")
                ) {
                    Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir Google Shopping (Grátis)", fontWeight = FontWeight.Bold)
                }
                OutlinedButton(
                    onClick = { onEstimateWithAiOffline(alwaysUseFreeEstimate) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("btn_fallback_ai_estimate")
                ) {
                    Icon(Icons.Default.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Estimar preço com IA (sem busca web)", fontWeight = FontWeight.Bold)
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ReceiptReviewDialog(
    initialResult: ReceiptExtractionResult,
    bankAccounts: List<BankAccount>,
    onDismiss: () -> Unit,
    onConfirmImport: (
        updatedReceipt: ReceiptExtractionResult,
        selectedItems: List<ReceiptExtractedItem>,
        saveToPriceHistory: Boolean,
        checkMatchingShoppingItems: Boolean,
        createFinanceExpense: Boolean,
        targetAccount: BankAccount?
    ) -> Unit
) {
    var storeName by remember(initialResult) { mutableStateOf(initialResult.storeName) }
    var dateBrInput by remember(initialResult) { mutableStateOf(initialResult.dateBr) }
    var totalInput by remember(initialResult) {
        mutableStateOf(String.format(Locale.US, "%.2f", initialResult.totalAmountBrl))
    }
    val editableItems = remember(initialResult) {
        mutableStateListOf<ReceiptExtractedItem>().apply { addAll(initialResult.items) }
    }
    var saveToHistory by remember { mutableStateOf(true) }
    var checkMatchingList by remember { mutableStateOf(true) }
    var createFinanceTx by remember { mutableStateOf(true) }
    var selectedAccountId by remember(bankAccounts) {
        mutableStateOf(bankAccounts.firstOrNull()?.id ?: "")
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Revisar Cupom Fiscal", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 460.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = storeName,
                    onValueChange = { storeName = it.take(80) },
                    label = { Text("Mercado / Estabelecimento") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = dateBrInput,
                        onValueChange = { dateBrInput = it.take(12) },
                        label = { Text("Data") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    OutlinedTextField(
                        value = totalInput,
                        onValueChange = { raw -> totalInput = raw.filter { it.isDigit() || it == ',' || it == '.' } },
                        label = { Text("Total (R$)") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.weight(1f)
                    )
                }

                Text(
                    text = "Itens identificados (${editableItems.count { it.selected }}/${editableItems.size}):",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false)
                        .heightIn(max = 180.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(editableItems, key = { it.id }) { rcItem ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Checkbox(
                                    checked = rcItem.selected,
                                    onCheckedChange = { checked ->
                                        val idx = editableItems.indexOfFirst { it.id == rcItem.id }
                                        if (idx >= 0) editableItems[idx] = rcItem.copy(selected = checked)
                                    }
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = rcItem.productName,
                                        style = MaterialTheme.typography.bodySmall,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "${rcItem.quantity} • Unit: ${formatCurrencyBrl(rcItem.unitPriceBrl)}",
                                        style = MaterialTheme.typography.labelSmall.merge(
                                            TextStyle(fontFeatureSettings = "tnum")
                                        ),
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }

                HorizontalDivider()

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Salvar na Memória de Preços", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = saveToHistory, onCheckedChange = { saveToHistory = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Dar baixa na Lista de Compras", style = MaterialTheme.typography.labelMedium)
                    Switch(checked = checkMatchingList, onCheckedChange = { checkMatchingList = it })
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Lançar Total em Finanças", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold)
                    Switch(checked = createFinanceTx, onCheckedChange = { createFinanceTx = it })
                }

                AnimatedVisibility(visible = createFinanceTx && bankAccounts.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        bankAccounts.forEach { acc ->
                            FilterChip(
                                selected = acc.id == selectedAccountId,
                                onClick = { selectedAccountId = acc.id },
                                label = {
                                    Text(
                                        text = "${acc.iconEmoji} ${acc.name}",
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1
                                    )
                                }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            val resolvedTotal = totalInput.replace(",", ".").trim().toDoubleOrNull()
                ?.takeIf { it > 0.0 } ?: initialResult.totalAmountBrl
            Button(
                onClick = {
                    val updatedReceipt = initialResult.copy(
                        storeName = storeName.trim().ifBlank { "Mercado" },
                        dateBr = dateBrInput.trim().ifBlank { initialResult.dateBr },
                        totalAmountBrl = Math.round(resolvedTotal * 100.0) / 100.0,
                        items = editableItems.toList()
                    )
                    val targetAcc = bankAccounts.firstOrNull { it.id == selectedAccountId }
                    onConfirmImport(
                        updatedReceipt,
                        editableItems.filter { it.selected },
                        saveToHistory,
                        checkMatchingList,
                        createFinanceTx,
                        targetAcc
                    )
                },
                modifier = Modifier.testTag("btn_confirm_receipt_import")
            ) {
                Text(
                    text = if (createFinanceTx && resolvedTotal > 0.0) {
                        "Confirmar & Lançar ${formatCurrencyBrl(resolvedTotal)}"
                    } else {
                        "Confirmar Cupom"
                    },
                    fontWeight = FontWeight.Bold
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
fun PriceHistorySheetDialog(
    entries: List<PriceHistoryEntry>,
    onDeleteEntry: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var filterQuery by remember { mutableStateOf("") }
    val filtered = remember(entries, filterQuery) {
        val q = filterQuery.trim().lowercase(Locale.ROOT)
        if (q.isBlank()) entries else entries.filter {
            it.productName.lowercase(Locale.ROOT).contains(q) ||
                it.storeName.lowercase(Locale.ROOT).contains(q)
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Memória de Preços da Família", fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(max = 420.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = filterQuery,
                    onValueChange = { filterQuery = it },
                    label = { Text("Buscar produto ou mercado") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                if (filtered.isEmpty()) {
                    Text(
                        text = "Nenhum preço registrado ainda. Salve ao marcar itens ou leia um cupom fiscal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 12.dp)
                    )
                } else {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f, fill = false)
                    ) {
                        items(filtered, key = { it.id }) { entry ->
                            Surface(
                                shape = RoundedCornerShape(10.dp),
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = entry.productName,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Bold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${formatCurrencyBrl(entry.unitPriceBrl)} • ${entry.storeName.ifBlank { "Mercado" }} • ${entry.dateBr}",
                                            style = MaterialTheme.typography.labelSmall.merge(
                                                TextStyle(fontFeatureSettings = "tnum")
                                            ),
                                            color = IncomeEmerald
                                        )
                                    }
                                    IconButton(
                                        onClick = { onDeleteEntry(entry.id) },
                                        modifier = Modifier.size(30.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.DeleteOutline,
                                            contentDescription = "Remover registro",
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}
