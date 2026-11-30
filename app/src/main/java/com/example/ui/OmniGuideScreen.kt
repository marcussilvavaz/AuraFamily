package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AppCustomizationConfig
import com.example.data.OmniFirstVisitTipId
import com.example.data.OmniGuideCatalog
import com.example.data.OmniGuideCategory
import com.example.data.OmniGuideDestination
import com.example.data.OmniGuidePrefs
import com.example.data.OmniGuideTopic
import com.example.data.OmniShareHelper
import com.example.ui.theme.IncomeEmerald
import com.example.ui.theme.LocalOrganicCardRadius

/**
 * Tela completa da Central "Como Usar o Omni" (100% local e offline).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OmniGuideScreen(
    customizationConfig: AppCustomizationConfig,
    initialCategory: OmniGuideCategory = OmniGuideCategory.ALL,
    onClose: () -> Unit,
    onNavigateToDestination: (OmniGuideDestination) -> Unit,
    onTipsReset: () -> Unit,
    onShowMessage: (String) -> Unit
) {
    val context = LocalContext.current
    val cardRadius = LocalOrganicCardRadius.current
    val triggerFeedback = rememberOmniFeedback(onShowMessage)

    BackHandler { onClose() }

    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedCategoryId by rememberSaveable(initialCategory.id) {
        mutableStateOf(initialCategory.id)
    }
    var showAllModules by rememberSaveable { mutableStateOf(false) }
    var expandedTopicId by rememberSaveable { mutableStateOf<String?>(null) }

    val selectedCategory = remember(selectedCategoryId) {
        OmniGuideCategory.fromId(selectedCategoryId)
    }

    val (filteredTopics, hiddenModulesCount) = remember(
        searchQuery,
        selectedCategory,
        customizationConfig.pregnancyEnabled,
        customizationConfig.diabetesEnabled,
        customizationConfig.bloodPressureEnabled,
        customizationConfig.chronicPainFatigueEnabled,
        customizationConfig.investmentsEnabled,
        showAllModules
    ) {
        OmniGuideCatalog.filterTopics(
            query = searchQuery,
            selectedCategory = selectedCategory,
            config = customizationConfig,
            showAllModules = showAllModules
        )
    }

    val regularTopics = remember(filteredTopics) {
        filteredTopics.filterNot { it.isFeaturedAiKeyGuide }
    }
    val showFeaturedAiCard = remember(filteredTopics) {
        filteredTopics.any { it.isFeaturedAiKeyGuide }
    }

    Surface(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .testTag("omni_guide_screen"),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
        ) {
            // Top Header
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = onClose,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("guide_back_btn")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Voltar"
                        )
                    }
                    Spacer(modifier = Modifier.width(4.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Como Usar o Omni",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "Guia interativo completo • Funciona 100% offline",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("guide_topics_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                // Search Bar
                item(key = "guide_search_bar") {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = {
                            Text(
                                text = "Buscar: fatura, widget, gemini, cupom, voz, vacinas...",
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Default.Search,
                                contentDescription = null
                            )
                        },
                        trailingIcon = {
                            if (searchQuery.isNotBlank()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Limpar busca"
                                    )
                                }
                            }
                        },
                        singleLine = true,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("guide_search_input")
                    )
                }

                // Category Filter Chips + Profile Adaptation Toggle
                item(key = "guide_category_chips") {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            OmniGuideCategory.entries.forEach { cat ->
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { selectedCategoryId = cat.id },
                                    label = {
                                        Text(
                                            text = "${cat.emoji} ${cat.label}",
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 2.dp)
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("guide_chip_${cat.id}")
                                )
                            }
                        }

                        if (hiddenModulesCount > 0 || showAllModules) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (showAllModules) {
                                        "Exibindo todos os módulos disponíveis"
                                    } else {
                                        "Adaptado ao seu perfil ($hiddenModulesCount módulo(s) oculto(s))"
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                                FilterChip(
                                    selected = showAllModules,
                                    onClick = { showAllModules = !showAllModules },
                                    label = {
                                        Text(
                                            text = if (showAllModules) "Só meus módulos" else "Mostrar todos os módulos",
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    },
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("guide_toggle_all_modules_chip")
                                )
                            }
                        }
                    }
                }

                // Featured Card: Como ativar a IA gratuita (Chave API Gemini)
                if (showFeaturedAiCard) {
                    item(key = "guide_featured_gemini_ai") {
                        FeaturedGeminiAiGuideCard(
                            topic = OmniGuideCatalog.featuredAiGuideTopic,
                            cardRadius = cardRadius,
                            onOpenGoogleAiStudio = {
                                val opened = OmniShareHelper.openGoogleAiStudioApiKeyPage(context)
                                if (!opened) {
                                    onShowMessage("Não foi possível abrir o navegador. Acesse aistudio.google.com/apikey")
                                }
                            },
                            onGoToProfileApiKey = {
                                onClose()
                                onNavigateToDestination(OmniGuideDestination.PROFILE_GEMINI_KEY)
                            }
                        )
                    }
                }

                // Topic Cards
                if (regularTopics.isEmpty() && !showFeaturedAiCard) {
                    item(key = "guide_empty_search") {
                        Card(
                            shape = RoundedCornerShape(cardRadius),
                            colors = CardDefaults.cardColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(20.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text("🔍", style = MaterialTheme.typography.headlineMedium)
                                Text(
                                    text = "Nenhum tópico encontrado para \"$searchQuery\"",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "Tente buscar por palavras como fatura, widget, gemini, cupom, voz, empréstimo, vacinas ou investimentos.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                TextButton(
                                    onClick = {
                                        searchQuery = ""
                                        selectedCategoryId = OmniGuideCategory.ALL.id
                                        showAllModules = true
                                    }
                                ) {
                                    Text("Limpar filtros", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                } else {
                    items(regularTopics, key = { it.id }) { topic ->
                        val isExpanded = expandedTopicId == topic.id || searchQuery.isNotBlank()
                        ExpandableGuideTopicCard(
                            topic = topic,
                            expanded = isExpanded,
                            cardRadius = cardRadius,
                            onToggleExpand = {
                                expandedTopicId = if (expandedTopicId == topic.id) null else topic.id
                            },
                            onOpenDestination = {
                                onClose()
                                onNavigateToDestination(topic.destination)
                            }
                        )
                    }
                }

                // Compartilhar o Omni Card
                item(key = "guide_share_omni_card") {
                    OmniShareAppCard(
                        cardRadius = cardRadius,
                        onShowMessage = onShowMessage
                    )
                }

                // Footer: Reexibir dicas de primeira visita
                item(key = "guide_reset_tips_footer") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 4.dp, bottom = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        TextButton(
                            onClick = {
                                OmniGuidePrefs.resetAllFirstVisitTips(context)
                                onTipsReset()
                                triggerFeedback("Dicas rápidas de primeira visita reativadas!")
                                onShowMessage("✨ Dicas de primeira visita serão exibidas novamente ao visitar cada aba.")
                            },
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("guide_reset_tips_btn")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Reexibir dicas de primeira visita",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FeaturedGeminiAiGuideCard(
    topic: OmniGuideTopic,
    cardRadius: androidx.compose.ui.unit.Dp,
    onOpenGoogleAiStudio: () -> Unit,
    onGoToProfileApiKey: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Card(
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.45f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 3.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_featured_ai_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            accent.copy(alpha = 0.14f),
                            MaterialTheme.colorScheme.surface
                        )
                    )
                )
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.18f),
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.AutoAwesome,
                            contentDescription = null,
                            tint = accent,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = IncomeEmerald.copy(alpha = 0.18f)
                    ) {
                        Text(
                            text = "GRATUITA • 4 ETAPAS SIMPLES",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.ExtraBold,
                            color = IncomeEmerald,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }

            Text(
                text = topic.summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    topic.steps.forEach { step ->
                        Text(
                            text = step,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }

            Text(
                text = "💡 ${topic.quickTip}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onOpenGoogleAiStudio,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("guide_open_ai_studio_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.OpenInNew,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Abrir Google AI Studio", fontWeight = FontWeight.Bold)
                }
                FilledTonalButton(
                    onClick = onGoToProfileApiKey,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("guide_go_profile_gemini_btn")
                ) {
                    Icon(
                        imageVector = Icons.Default.Key,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Ir para Chave API no Perfil", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

@Composable
private fun ExpandableGuideTopicCard(
    topic: OmniGuideTopic,
    expanded: Boolean,
    cardRadius: androidx.compose.ui.unit.Dp,
    onToggleExpand: () -> Unit,
    onOpenDestination: () -> Unit
) {
    val accent = MaterialTheme.colorScheme.primary
    Card(
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = 1.dp,
            color = if (expanded) accent.copy(alpha = 0.42f) else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.4f)
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = if (expanded) 3.dp else 1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("guide_topic_${topic.id}")
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clickable(onClick = onToggleExpand)
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = accent.copy(alpha = 0.14f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Text(topic.emoji, style = MaterialTheme.typography.titleMedium)
                    }
                }

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = topic.category.label.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = accent
                    )
                    Text(
                        text = topic.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    if (!expanded) {
                        Text(
                            text = topic.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Icon(
                    imageVector = if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                    contentDescription = if (expanded) "Recolher" else "Expandir",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            AnimatedVisibility(
                visible = expanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f))

                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Para que serve",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold,
                            color = accent
                        )
                        Text(
                            text = topic.summary,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = "Como usar em 3 passos",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.ExtraBold
                        )
                        topic.steps.forEachIndexed { idx, step ->
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = accent.copy(alpha = 0.16f),
                                    modifier = Modifier.size(20.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Text(
                                            text = "${idx + 1}",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.ExtraBold,
                                            color = accent
                                        )
                                    }
                                }
                                Text(
                                    text = step,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = IncomeEmerald.copy(alpha = 0.10f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "💡 Dica rápida: ${topic.quickTip}",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.padding(10.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End
                    ) {
                        FilledTonalButton(
                            onClick = onOpenDestination,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("guide_open_${topic.id}")
                        ) {
                            Text(topic.actionLabel, fontWeight = FontWeight.Bold)
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * Card reutilizável "Compartilhar o Omni" (usado no Perfil e na Central "Como Usar o Omni").
 * 100% livre de código familiar, e-mail, dados pessoais ou chaves de API.
 */
@Composable
fun OmniShareAppCard(
    cardRadius: androidx.compose.ui.unit.Dp = LocalOrganicCardRadius.current,
    onShowMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val triggerFeedback = rememberOmniFeedback(onShowMessage)
    var copiedJustNow by remember { mutableStateOf(false) }

    Card(
        shape = RoundedCornerShape(cardRadius),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
        modifier = modifier
            .fillMaxWidth()
            .testTag("omni_share_app_card")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = CircleShape,
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    modifier = Modifier.size(38.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Default.Share,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Compartilhar o Omni",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text(
                        text = "Envie o link oficial de download do APK mais recente (sem compartilhar dados pessoais nem código da sua família).",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = {
                        val launched = OmniShareHelper.shareOmniApp(context)
                        if (!launched) {
                            onShowMessage("Não foi possível abrir o menu de compartilhamento.")
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("btn_share_omni_app")
                ) {
                    Icon(
                        imageVector = Icons.Default.Share,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Compartilhar o Omni",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                OutlinedButton(
                    onClick = {
                        val ok = OmniShareHelper.copyDownloadLink(context)
                        if (ok) {
                            copiedJustNow = true
                            triggerFeedback("Link oficial do Omni copiado!")
                            onShowMessage("🔗 Link oficial do APK copiado para a área de transferência!")
                        } else {
                            onShowMessage("Não foi possível copiar o link.")
                        }
                    },
                    shape = RoundedCornerShape(50),
                    modifier = Modifier.testTag("btn_copy_omni_download_link")
                ) {
                    Icon(
                        imageVector = if (copiedJustNow) Icons.Default.Check else Icons.Default.ContentCopy,
                        contentDescription = "Copiar link",
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(5.dp))
                    Text(
                        text = if (copiedJustNow) "Copiado ✓" else "Copiar link",
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }
        }
    }
}

/**
 * Banner compacto e elegante exibido apenas na 1ª visita a cada módulo principal.
 * Dispensável em 1 toque ("Entendi ✓") ou abre a Central já filtrada ("Ver guia").
 */
@Composable
fun OmniFirstVisitTipBanner(
    tipId: OmniFirstVisitTipId,
    refreshTrigger: Int = 0,
    onOpenGuide: (OmniGuideCategory) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var visible by remember(tipId.key, refreshTrigger) {
        mutableStateOf(!OmniGuidePrefs.hasSeenTip(context, tipId))
    }

    AnimatedVisibility(
        visible = visible,
        enter = expandVertically() + fadeIn(),
        exit = shrinkVertically() + fadeOut(),
        modifier = modifier
    ) {
        val accent = MaterialTheme.colorScheme.primary
        Card(
            shape = RoundedCornerShape(18.dp),
            colors = CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surface
            ),
            border = BorderStroke(1.dp, accent.copy(alpha = 0.35f)),
            elevation = CardDefaults.cardElevation(defaultElevation = 2.dp),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("first_visit_tip_${tipId.key}")
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(accent.copy(alpha = 0.08f))
                    .padding(horizontal = 14.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = tipId.title,
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.ExtraBold,
                    color = accent
                )
                Text(
                    text = tipId.message,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = {
                            OmniGuidePrefs.markTipSeen(context, tipId)
                            visible = false
                            onOpenGuide(tipId.targetGuideCategory)
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("first_visit_tip_guide_${tipId.key}")
                    ) {
                        Text("Ver guia", fontWeight = FontWeight.Bold)
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    FilledTonalButton(
                        onClick = {
                            OmniGuidePrefs.markTipSeen(context, tipId)
                            visible = false
                        },
                        shape = RoundedCornerShape(50),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("first_visit_tip_dismiss_${tipId.key}")
                    ) {
                        Text("Entendi ✓", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}
