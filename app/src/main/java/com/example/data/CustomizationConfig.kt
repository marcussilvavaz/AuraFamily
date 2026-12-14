package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.ExifInterface
import android.media.RingtoneManager
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream

data class ThemePresetInfo(
    val id: String,
    val name: String,
    val subtitle: String,
    val targetMode: String, // "LIGHT", "DARK", "AMOLED"
    val isDark: Boolean,
    val backgroundHex: Long,
    val cardHex: Long,
    val textHex: Long,
    val primaryHex: Long,
    val accentHex: Long,
    val hubColorHex: Long = primaryHex,
    val agendaColorHex: Long = accentHex,
    val healthColorHex: Long = 0xFF10B981,
    val diaryColorHex: Long = 0xFF8B5CF6,
    val financeColorHex: Long = 0xFFE09F3E
) {
    val profile: ModeThemeProfile
        get() = ModeThemeProfile(
            mode = targetMode,
            presetId = id,
            backgroundHex = backgroundHex,
            cardHex = cardHex,
            textHex = textHex,
            hubColorHex = hubColorHex,
            agendaColorHex = agendaColorHex,
            healthColorHex = healthColorHex,
            diaryColorHex = diaryColorHex,
            financeColorHex = financeColorHex
        )
}

data class ModeThemeProfile(
    val mode: String, // "LIGHT", "DARK", "AMOLED"
    val presetId: String = defaultPresetIdForMode(mode),
    val backgroundHex: Long = defaultBackgroundForMode(mode),
    val cardHex: Long = defaultCardForMode(mode),
    val textHex: Long = defaultTextForMode(mode),
    val hubColorHex: Long = defaultHubColorForMode(mode),
    val agendaColorHex: Long = 0xFFE88378,
    val healthColorHex: Long = 0xFF00A896,
    val diaryColorHex: Long = 0xFF8B5CF6,
    val financeColorHex: Long = 0xFFE09F3E,
    val organicVisualStyle: String = OrganicVisualStyle.ORGANICO_FLUIDO,
    val cardCornerRadiusDp: Int = 24,
    val fontFamilyId: String = "NUNITO"
) {
    val primaryHex: Long
        get() = hubColorHex
    fun toMap(): Map<String, Any> = mapOf(
        "mode" to mode,
        "presetId" to presetId,
        "backgroundHex" to backgroundHex,
        "cardHex" to cardHex,
        "textHex" to textHex,
        "hubColorHex" to hubColorHex,
        "agendaColorHex" to agendaColorHex,
        "healthColorHex" to healthColorHex,
        "diaryColorHex" to diaryColorHex,
        "financeColorHex" to financeColorHex,
        "organicVisualStyle" to organicVisualStyle,
        "cardCornerRadiusDp" to cardCornerRadiusDp,
        "fontFamilyId" to fontFamilyId
    )

    companion object {
        fun defaultPresetIdForMode(mode: String): String = when (mode.uppercase()) {
            "DARK" -> "STRUCTURED_DARK"
            "AMOLED" -> "AMOLED_PURO"
            else -> "EMERALD_GOLD"
        }

        fun defaultBackgroundForMode(mode: String): Long = when (mode.uppercase()) {
            "DARK" -> 0xFF121214L
            "AMOLED" -> 0xFF000000L
            else -> 0xFFF6F7FBL
        }

        fun defaultCardForMode(mode: String): Long = when (mode.uppercase()) {
            "DARK" -> 0xFF1C1E24L
            "AMOLED" -> 0xFF0D0D0DL
            else -> 0xFFFFFFFFL
        }

        fun defaultTextForMode(mode: String): Long = when (mode.uppercase()) {
            "DARK" -> 0xFFF8FAFCL
            "AMOLED" -> 0xFFF9FAFBL
            else -> 0xFF0F172AL
        }

        fun defaultHubColorForMode(mode: String): Long = when (mode.uppercase()) {
            "DARK", "AMOLED" -> 0xFF34D399L
            else -> 0xFF118D5FL
        }

        fun defaultForMode(mode: String): ModeThemeProfile {
            val normalized = when (mode.uppercase()) {
                "DARK" -> "DARK"
                "AMOLED" -> "AMOLED"
                else -> "LIGHT"
            }
            return ModeThemeProfile(mode = normalized)
        }

        fun fromMap(mode: String, raw: Map<*, *>?): ModeThemeProfile {
            val base = defaultForMode(mode)
            if (raw == null) return base
            fun readLong(key: String, fallback: Long): Long {
                val v = raw[key]
                return when (v) {
                    is Number -> v.toLong()
                    is String -> v.toLongOrNull() ?: fallback
                    else -> fallback
                }
            }
            fun readInt(key: String, fallback: Int): Int {
                val v = raw[key]
                return when (v) {
                    is Number -> v.toInt()
                    is String -> v.toIntOrNull() ?: fallback
                    else -> fallback
                }
            }
            return base.copy(
                presetId = (raw["presetId"] as? String)?.ifBlank { base.presetId } ?: base.presetId,
                backgroundHex = readLong("backgroundHex", base.backgroundHex),
                cardHex = readLong("cardHex", base.cardHex),
                textHex = readLong("textHex", base.textHex),
                hubColorHex = readLong("hubColorHex", base.hubColorHex),
                agendaColorHex = readLong("agendaColorHex", base.agendaColorHex),
                healthColorHex = readLong("healthColorHex", base.healthColorHex),
                diaryColorHex = readLong("diaryColorHex", base.diaryColorHex),
                financeColorHex = readLong("financeColorHex", base.financeColorHex),
                organicVisualStyle = (raw["organicVisualStyle"] as? String)?.ifBlank { base.organicVisualStyle }
                    ?: base.organicVisualStyle,
                cardCornerRadiusDp = readInt("cardCornerRadiusDp", base.cardCornerRadiusDp).coerceIn(10, 36),
                fontFamilyId = (raw["fontFamilyId"] as? String)?.ifBlank { base.fontFamilyId } ?: base.fontFamilyId
            )
        }
    }
}

data class FontChoiceInfo(
    val id: String,
    val displayName: String,
    val styleHint: String
) {
    val name: String
        get() = displayName
}

data class HubWidgetCatalogItem(
    val id: String,
    val title: String,
    val subtitle: String
)

object HubWidgetIds {
    const val TASKS_TODAY = "TASKS_TODAY"
    const val HEALTH_SUMMARY = "HEALTH_SUMMARY"
    const val WATER_TRACKER = "WATER_TRACKER"
    const val SHOPPING_LIST = "SHOPPING_LIST"
    const val MURAL_NOTES = "MURAL_NOTES"
    const val BALANCE_RING = "BALANCE_RING"
    const val BILLS_CURRENCY = "BILLS_CURRENCY"
    const val FAMILY_COLORS = "FAMILY_COLORS"

    val defaultOrder: List<String> = listOf(
        TASKS_TODAY,
        HEALTH_SUMMARY,
        SHOPPING_LIST,
        MURAL_NOTES,
        BALANCE_RING,
        BILLS_CURRENCY,
        FAMILY_COLORS
    )
}

object AgendaLayoutMode {
    const val COMPLETO = "COMPLETO"
    const val SIMPLIFICADO = "SIMPLIFICADO"
    const val MINIMO = "MINIMO"

    const val LISTA = COMPLETO
    const val BLOCOS = SIMPLIFICADO
    const val GRADE = MINIMO
}

object OrganicVisualStyle {
    const val ORGANICO_FLUIDO = "ORGANICO_FLUIDO"
    const val ORGANICO_PILL = ORGANICO_FLUIDO
    const val TRANSLUCIDO_GLASS = "TRANSLUCIDO_GLASS"
    const val MINIMALISTA_ACOLHEDOR = "MINIMALISTA_ACOLHEDOR"
}

object AppModuleId {
    const val HUB = "HUB"
    const val AGENDA = "AGENDA"
    const val HEALTH = "HEALTH"
    const val DIARY = "DIARY"
    const val FINANCE = "FINANCE"
}

data class ModuleColorSpec(
    val moduleId: String,
    val label: String,
    val description: String
)

data class AppCustomizationConfig(
    val presetId: String = "EMERALD_GOLD",
    val useCustomColors: Boolean = false,
    val backgroundHex: Long = 0xFFF6F7FB,
    val cardHex: Long = 0xFFFFFFFF,
    val textHex: Long = 0xFF0F172A,
    val primaryHex: Long = 0xFF118D5F,
    val accentHex: Long = 0xFFE88378,
    val fontFamilyId: String = "NUNITO",
    val cardCornerRadiusDp: Int = 24,
    val organicVisualStyle: String = OrganicVisualStyle.ORGANICO_FLUIDO,
    // Cores Independentes para os 5 Módulos (espelham o perfil do modo ativo)
    val hubColorHex: Long = 0xFF118D5F,
    val agendaColorHex: Long = 0xFFE88378,
    val healthColorHex: Long = 0xFF00A896,
    val diaryColorHex: Long = 0xFF8B5CF6,
    val financeColorHex: Long = 0xFFE09F3E,
    // 3 Perfis de Tema Independentes por Membro (Claro, Escuro, AMOLED)
    val lightProfile: ModeThemeProfile = ModeThemeProfile.defaultForMode("LIGHT"),
    val darkProfile: ModeThemeProfile = ModeThemeProfile.defaultForMode("DARK"),
    val amoledProfile: ModeThemeProfile = ModeThemeProfile.defaultForMode("AMOLED"),
    val taskAlarmSoundUri: String = "",
    val taskAlarmSoundTitle: String = "Alarme Padrão do Sistema",
    val taskVibrateEnabled: Boolean = true,
    val billReminderSoundUri: String = "",
    val billReminderSoundTitle: String = "Notificação Padrão do Sistema",
    val billVibrateEnabled: Boolean = true,
    // Profile Identity
    val profileName: String = "",
    val profileColorHex: Long = 0xFFE88378,
    val profilePhotoPath: String = "",
    val profileAvatarBase64: String = "",
    val profilePhotoVersion: Long = 0L,
    val themeMode: String = "SYSTEM", // SYSTEM, LIGHT, DARK, AMOLED
    val agendaLayoutMode: String = AgendaLayoutMode.COMPLETO,
    // Hub Builder Config & Persisted Card Expanded States
    val hubWidgetOrder: List<String> = HubWidgetIds.defaultOrder,
    val enabledHubWidgets: Set<String> = HubWidgetIds.defaultOrder.toSet(),
    val hubExpandedCards: Set<String> = emptySet(),
    val hubBusyDayFocusMode: Boolean = false,
    val hubFinanceEnabled: Boolean = true,
    // =========================================================================
    // PERFIL MODULAR, SAÚDE, ACOLHIMENTO & ESTADO DO DIA
    // =========================================================================
    val hasCompletedModularOnboarding: Boolean = false,
    val routineRhythm: String = RoutineRhythm.ELASTICA,
    val fixedWakeTime: String = "07:00",
    val fixedSleepTime: String = "22:30",
    val energyMorning: String = EnergyLevel.ALTA,
    val energyAfternoon: String = EnergyLevel.MEDIA,
    val energyNight: String = EnergyLevel.BAIXA,
    val activeMemberUserId: String = "",
    val waterGoalEnabled: Boolean = false,
    val pregnancyEnabled: Boolean = false,
    val pregnancyDppDate: String = "",
    val pregnancyNotes: String = "",
    val pregnancyComparisonMode: String = "TODOS",
    val babyName: String = "",
    val babyGender: String = "SURPRESA",
    val diabetesEnabled: Boolean = false,
    val diabetesSlots: Set<String> = DiabetesSlotCatalog.defaultSelectedSlots,
    val bloodPressureEnabled: Boolean = false,
    val bloodPressureReminderEnabled: Boolean = false,
    val bloodPressureReminderTime: String = "",
    val chronicPainFatigueEnabled: Boolean = false,
    val investmentsEnabled: Boolean = false,
    val geminiApiKey: String = "",
    val priceSearchCity: String = "Rio de Janeiro - RJ",
    val alwaysUseFreePriceEstimate: Boolean = false,
    val hourlyMoodEnabled: Boolean = true,
    val threeShiftQuotesEnabled: Boolean = true,
    val aiSupportLetterEnabled: Boolean = true,
    val diaryBiometricLockEnabled: Boolean = false,
    val diaryBackupPin: String = "1234",
    val currentStreakDays: Int = 0,
    val dailyStatesByDate: Map<String, DailyState> = emptyMap(),
    val morningSummaryEnabled: Boolean = true,
    val morningSummaryHour: Int = 7,
    val morningSummaryMinute: Int = 30,
    val financePrivacyHideValues: Boolean = false
) {
    fun dailyStateFor(dateIso: String): DailyState {
        return dailyStatesByDate[dateIso] ?: DailyState(dateIso = dateIso)
    }

    fun profileForMode(mode: String = themeMode, isSystemDark: Boolean = false): ModeThemeProfile {
        return when (mode.uppercase()) {
            "LIGHT" -> lightProfile
            "DARK" -> darkProfile
            "AMOLED" -> amoledProfile
            else -> if (isSystemDark) darkProfile else lightProfile
        }
    }

    fun colorForModule(moduleId: String): Long {
        return when (moduleId) {
            AppModuleId.HUB -> hubColorHex
            AppModuleId.AGENDA -> agendaColorHex
            AppModuleId.HEALTH -> healthColorHex
            AppModuleId.DIARY -> diaryColorHex
            AppModuleId.FINANCE -> financeColorHex
            else -> primaryHex
        }
    }

    val lightThemeProfile: ModeThemeProfile
        get() = lightProfile

    val darkThemeProfile: ModeThemeProfile
        get() = darkProfile

    val amoledThemeProfile: ModeThemeProfile
        get() = amoledProfile

    fun isHubCardExpanded(cardKey: String, defaultExpanded: Boolean = false): Boolean =
        if (defaultExpanded && hubExpandedCards.isEmpty()) true else cardKey in hubExpandedCards

    fun isHubFinanceVisible(): Boolean =
        hubFinanceEnabled && (HubWidgetIds.BALANCE_RING in enabledHubWidgets)

    fun getEffectiveGeminiApiKey(): String =
        CustomizationRepository.resolveEffectiveGeminiApiKey(geminiApiKey)
}

object CustomizationCatalog {

    val moduleSpecs: List<ModuleColorSpec> = listOf(
        ModuleColorSpec(AppModuleId.HUB, "Hub", "Botões, ícones ativos, chips e destaques do Hub"),
        ModuleColorSpec(AppModuleId.AGENDA, "Agenda", "Botões, chips, linha do tempo e destaques da Agenda"),
        ModuleColorSpec(AppModuleId.HEALTH, "Saúde", "Botões, chips e destaques de Saúde"),
        ModuleColorSpec(AppModuleId.DIARY, "Diário & Mural", "Botões, chips e destaques do Diário e Mural"),
        ModuleColorSpec(AppModuleId.FINANCE, "Finanças", "Botões, chips e destaques de Finanças")
    )

    // Paleta expandida sem tons repetidos/quase iguais
    val structuredAppColors: List<Pair<String, Long>> = listOf(
        "Esmeralda Omni" to 0xFF118D5F,
        "Menta Neon" to 0xFF10B981,
        "Verde Floresta" to 0xFF2D6A4F,
        "Verde Folha" to 0xFF65A30D,
        "Turquesa Saúde" to 0xFF00A896,
        "Ciano Elétrico" to 0xFF06B6D4,
        "Azul Céu" to 0xFF38BDF8,
        "Azul Royal" to 0xFF2563EB,
        "Azul Oceano" to 0xFF0284C7,
        "Índigo Sereno" to 0xFF6366F1,
        "Lavanda Diário" to 0xFF8B5CF6,
        "Ametista Real" to 0xFF9333EA,
        "Fúcsia Vivo" to 0xFFD946EF,
        "Rosé Afeto" to 0xFFE11D48,
        "Rosa Pêssego" to 0xFFF43F5E,
        "Coral Structured" to 0xFFE88378,
        "Vermelho Carmim" to 0xFFDC2626,
        "Terracota" to 0xFFC85A32,
        "Tangerina" to 0xFFF97316,
        "Dourado Solar" to 0xFFE09F3E,
        "Âmbar Ouro" to 0xFFF59E0B,
        "Cacau Nobre" to 0xFF7F5539,
        "Ardósia Elegante" to 0xFF64748B
    )

    val hubWidgets: List<HubWidgetCatalogItem> = listOf(
        HubWidgetCatalogItem(
            id = HubWidgetIds.TASKS_TODAY,
            title = "Tarefas do Dia & Próximos Alarmes",
            subtitle = "Anel de progresso diário, pendências do casal e próximo compromisso"
        ),
        HubWidgetCatalogItem(
            id = HubWidgetIds.HEALTH_SUMMARY,
            title = "Saúde, Glicemia & Insulina",
            subtitle = "Resumo compacto de glicemia, insulina e botões rápidos + Medir / + Insulina"
        ),
        HubWidgetCatalogItem(
            id = HubWidgetIds.SHOPPING_LIST,
            title = "Lista de Compras",
            subtitle = "Checklist recolhível com contagem de itens, marcação direta e itens recorrentes"
        ),
        HubWidgetCatalogItem(
            id = HubWidgetIds.BALANCE_RING,
            title = "Resumo de Finanças no Hub",
            subtitle = "Exibe ou oculta o card de Finanças no Hub (mantém a aba principal Finanças intacta)"
        ),
        HubWidgetCatalogItem(
            id = HubWidgetIds.BILLS_CURRENCY,
            title = "Contas Fixas a Vencer",
            subtitle = "Próximos vencimentos do mês e alertas de contas fixas"
        ),
        HubWidgetCatalogItem(
            id = HubWidgetIds.FAMILY_COLORS,
            title = "Membros da Família & Filtro por Cor",
            subtitle = "Avatares da família e filtro de tarefas pela cor do perfil"
        )
    )

    val memberAgendaColors: List<Pair<String, Long>> = structuredAppColors

    val presets: List<ThemePresetInfo> = listOf(
        // Presets para Modo Claro
        ThemePresetInfo(
            id = "EMERALD_GOLD",
            name = "Clássico Claro",
            subtitle = "Fundo gelo limpo (#F6F7FB), cartões brancos e esmeralda",
            targetMode = "LIGHT",
            isDark = false,
            backgroundHex = 0xFFF6F7FB,
            cardHex = 0xFFFFFFFF,
            textHex = 0xFF0F172A,
            primaryHex = 0xFF118D5F,
            accentHex = 0xFFE88378,
            hubColorHex = 0xFF118D5F,
            agendaColorHex = 0xFFE88378,
            healthColorHex = 0xFF00A896,
            diaryColorHex = 0xFF8B5CF6,
            financeColorHex = 0xFFE09F3E
        ),
        ThemePresetInfo(
            id = "VERDE_CASA_LIGHT",
            name = "Verde Casa",
            subtitle = "Menta suave (#F0F7F4) com verde folha e turquesa",
            targetMode = "LIGHT",
            isDark = false,
            backgroundHex = 0xFFF0F7F4,
            cardHex = 0xFFFFFFFF,
            textHex = 0xFF0F291E,
            primaryHex = 0xFF118D5F,
            accentHex = 0xFF2D6A4F,
            hubColorHex = 0xFF118D5F,
            agendaColorHex = 0xFF00A896,
            healthColorHex = 0xFF10B981,
            diaryColorHex = 0xFF6366F1,
            financeColorHex = 0xFFD97706
        ),
        ThemePresetInfo(
            id = "WARM_TERRACOTTA",
            name = "Terracota & Sol",
            subtitle = "Areia clara (#FAF6F0) com destaque terracota e âmbar",
            targetMode = "LIGHT",
            isDark = false,
            backgroundHex = 0xFFFAF6F0,
            cardHex = 0xFFFFFFFF,
            textHex = 0xFF1C1917,
            primaryHex = 0xFFC85A32,
            accentHex = 0xFFE09F3E,
            hubColorHex = 0xFFC85A32,
            agendaColorHex = 0xFFF97316,
            healthColorHex = 0xFF118D5F,
            diaryColorHex = 0xFFE11D48,
            financeColorHex = 0xFFE09F3E
        ),
        ThemePresetInfo(
            id = "LAVENDER_CALM",
            name = "Lavanda & Sereno",
            subtitle = "Lavanda cristal (#F5F3FF) com violeta e azul",
            targetMode = "LIGHT",
            isDark = false,
            backgroundHex = 0xFFF5F3FF,
            cardHex = 0xFFFFFFFF,
            textHex = 0xFF1E1B4B,
            primaryHex = 0xFF6366F1,
            accentHex = 0xFF8B5CF6,
            hubColorHex = 0xFF6366F1,
            agendaColorHex = 0xFF8B5CF6,
            healthColorHex = 0xFF00A896,
            diaryColorHex = 0xFFE11D48,
            financeColorHex = 0xFF0284C7
        ),
        ThemePresetInfo(
            id = "OCEAN_BREEZE",
            name = "Brisa do Oceano",
            subtitle = "Céu polar (#EFF6FF) com azul oceano e turquesa",
            targetMode = "LIGHT",
            isDark = false,
            backgroundHex = 0xFFEFF6FF,
            cardHex = 0xFFFFFFFF,
            textHex = 0xFF0F172A,
            primaryHex = 0xFF0284C7,
            accentHex = 0xFF06B6D4,
            hubColorHex = 0xFF0284C7,
            agendaColorHex = 0xFF2563EB,
            healthColorHex = 0xFF00A896,
            diaryColorHex = 0xFF8B5CF6,
            financeColorHex = 0xFF118D5F
        ),
        // Presets para Modo Escuro
        ThemePresetInfo(
            id = "STRUCTURED_DARK",
            name = "Clássico Escuro",
            subtitle = "Carvão suave (#121214), cartões grafite (#1C1E24) e coral/menta",
            targetMode = "DARK",
            isDark = true,
            backgroundHex = 0xFF121214,
            cardHex = 0xFF1C1E24,
            textHex = 0xFFF8FAFC,
            primaryHex = 0xFF34D399,
            accentHex = 0xFFE88378,
            hubColorHex = 0xFF34D399,
            agendaColorHex = 0xFFE88378,
            healthColorHex = 0xFF38BDF8,
            diaryColorHex = 0xFFA78BFA,
            financeColorHex = 0xFFFBBF24
        ),
        ThemePresetInfo(
            id = "DARK_RED_BLACK",
            name = "Vermelho & Preto (Escuro)",
            subtitle = "Grafite noturno (#121214) com vermelho carmim e rubi",
            targetMode = "DARK",
            isDark = true,
            backgroundHex = 0xFF121214,
            cardHex = 0xFF1F1619,
            textHex = 0xFFF8FAFC,
            primaryHex = 0xFFEF4444,
            accentHex = 0xFFF43F5E,
            hubColorHex = 0xFFEF4444,
            agendaColorHex = 0xFFF43F5E,
            healthColorHex = 0xFF10B981,
            diaryColorHex = 0xFFA855F7,
            financeColorHex = 0xFFF59E0B
        ),
        ThemePresetInfo(
            id = "FOREST_NIGHT",
            name = "Verde Casa (Escuro)",
            subtitle = "Petróleo profundo (#0A1614) e cartões verde escuro (#0D2628)",
            targetMode = "DARK",
            isDark = true,
            backgroundHex = 0xFF0A1614,
            cardHex = 0xFF0D2628,
            textHex = 0xFFECFDF5,
            primaryHex = 0xFF34D399,
            accentHex = 0xFFFBBF24,
            hubColorHex = 0xFF34D399,
            agendaColorHex = 0xFFE88378,
            healthColorHex = 0xFF2DD4BF,
            diaryColorHex = 0xFFA78BFA,
            financeColorHex = 0xFFFBBF24
        ),
        ThemePresetInfo(
            id = "STARRY_DARK",
            name = "Noite Estrelada",
            subtitle = "Azul meia-noite (#0B101E) e cartões marinho (#111A2E)",
            targetMode = "DARK",
            isDark = true,
            backgroundHex = 0xFF0B101E,
            cardHex = 0xFF111A2E,
            textHex = 0xFFF1F5F9,
            primaryHex = 0xFF818CF8,
            accentHex = 0xFFFBBF24,
            hubColorHex = 0xFF818CF8,
            agendaColorHex = 0xFF38BDF8,
            healthColorHex = 0xFF34D399,
            diaryColorHex = 0xFFC084FC,
            financeColorHex = 0xFFFBBF24
        ),
        // Presets para Modo AMOLED
        ThemePresetInfo(
            id = "AMOLED_PURO",
            name = "Preto Puro AMOLED",
            subtitle = "Fundo 100% preto (#000000) com cartões #0D0D0D e menta vibrante",
            targetMode = "AMOLED",
            isDark = true,
            backgroundHex = 0xFF000000,
            cardHex = 0xFF0D0D0D,
            textHex = 0xFFF9FAFB,
            primaryHex = 0xFF10B981,
            accentHex = 0xFFE88378,
            hubColorHex = 0xFF10B981,
            agendaColorHex = 0xFFE88378,
            healthColorHex = 0xFF06B6D4,
            diaryColorHex = 0xFFA855F7,
            financeColorHex = 0xFFF59E0B
        ),
        ThemePresetInfo(
            id = "AMOLED_RED_BLACK",
            name = "Vermelho & Preto AMOLED",
            subtitle = "Fundo 100% preto (#000000), cartões #120B0D e destaque vermelho rubi",
            targetMode = "AMOLED",
            isDark = true,
            backgroundHex = 0xFF000000,
            cardHex = 0xFF120B0D,
            textHex = 0xFFFFFFFF,
            primaryHex = 0xFFEF4444,
            accentHex = 0xFFF43F5E,
            hubColorHex = 0xFFEF4444,
            agendaColorHex = 0xFFF43F5E,
            healthColorHex = 0xFF10B981,
            diaryColorHex = 0xFFD946EF,
            financeColorHex = 0xFFF59E0B
        ),
        ThemePresetInfo(
            id = "AMOLED_VERDE_CASA",
            name = "Verde Casa AMOLED",
            subtitle = "Fundo 100% preto (#000000), cartões #091715 e esmeralda luminoso",
            targetMode = "AMOLED",
            isDark = true,
            backgroundHex = 0xFF000000,
            cardHex = 0xFF091715,
            textHex = 0xFFECFDF5,
            primaryHex = 0xFF34D399,
            accentHex = 0xFF06B6D4,
            hubColorHex = 0xFF34D399,
            agendaColorHex = 0xFF10B981,
            healthColorHex = 0xFF06B6D4,
            diaryColorHex = 0xFF8B5CF6,
            financeColorHex = 0xFFFBBF24
        )
    )

    val fontChoices: List<FontChoiceInfo> = listOf(
        FontChoiceInfo("NUNITO", "Nunito", "Orgânica, arredondada e super convidativa"),
        FontChoiceInfo("JAKARTA", "Plus Jakarta Sans", "Moderna, limpa e equilibrada"),
        FontChoiceInfo("QUICKSAND", "Quicksand", "Curvas suaves e leitura leve"),
        FontChoiceInfo("COMFORTAA", "Comfortaa", "Estilo circular amigável para família"),
        FontChoiceInfo("OUTFIT", "Outfit", "Geométrica contemporânea"),
        FontChoiceInfo("MONTSERRAT", "Montserrat", "Clássica, forte e elegante"),
        FontChoiceInfo("PLAYFAIR", "Playfair Display", "Editorial sofisticada com serifa"),
        FontChoiceInfo("MERRIWEATHER", "Merriweather", "Literária e confortável"),
        FontChoiceInfo("PACIFICO", "Pacifico", "Manuscrita afetiva nos destaques"),
        FontChoiceInfo("JETBRAINS_MONO", "JetBrains Mono", "Estilo técnico e numérico tabular")
    )

    // Paleta de fundos com opções claras limpas e tons escuros/neutros elegantes para Escuro e AMOLED
    val backgroundSwatches: List<Pair<String, Long>> = listOf(
        "Preto Puro AMOLED" to 0xFF000000,
        "Obsidiana" to 0xFF0B0D10,
        "Carvão Suave" to 0xFF121214,
        "Grafite Noturno" to 0xFF171A21,
        "Meia-Noite Azul" to 0xFF0B101E,
        "Petróleo Escuro" to 0xFF0A1614,
        "Bordô Profundo" to 0xFF170B0E,
        "Ameixa Noturno" to 0xFF160E1E,
        "Café Expresso" to 0xFF18120F,
        "Gelo Clean" to 0xFFF6F7FB,
        "Branco Puro" to 0xFFFFFFFF,
        "Menta Suave" to 0xFFF0F7F4,
        "Areia Quente" to 0xFFFAF6F0,
        "Lavanda Claro" to 0xFFF5F3FF,
        "Céu Polar" to 0xFFEFF6FF,
        "Rosé Cristal" to 0xFFFFF1F2
    )

    // Paleta de cartões/superfícies incluindo tons escuros e neutros sofisticados
    val cardSwatches: List<Pair<String, Long>> = listOf(
        "Preto AMOLED" to 0xFF000000,
        "Ônix AMOLED" to 0xFF0D0D0D,
        "Carvão Card" to 0xFF141518,
        "Grafite Suave" to 0xFF1C1E24,
        "Ardósia Escura" to 0xFF232730,
        "Verde Petróleo" to 0xFF0D2628,
        "Floresta Escura" to 0xFF132620,
        "Marinho Card" to 0xFF111A2E,
        "Rubi Noturno" to 0xFF1F1417,
        "Vinho Escuro" to 0xFF23172B,
        "Cacau Escuro" to 0xFF241B17,
        "Branco Puro" to 0xFFFFFFFF,
        "Marfim Clean" to 0xFFFAF8F5,
        "Menta Cristal" to 0xFFE8F5EE,
        "Lavanda Névoa" to 0xFFEDE9FE,
        "Azul Gelo" to 0xFFE0F2FE,
        "Rosé Suave" to 0xFFFFE4E6
    )

    val textSwatches: List<Pair<String, Long>> = listOf(
        "Branco Neve" to 0xFFFFFFFF,
        "Gelo Luminoso" to 0xFFF8FAFC,
        "Menta Claro" to 0xFFECFDF5,
        "Creme Suave" to 0xFFFEF3C7,
        "Rosa Claro" to 0xFFFFE4E6,
        "Azul Escuro Clean" to 0xFF0F172A,
        "Carvão Intenso" to 0xFF18181B,
        "Floresta Profunda" to 0xFF0F291E,
        "Marinho Intenso" to 0xFF0C192C,
        "Cacau Forte" to 0xFF271812
    )

    val primaryAndAccentSwatches: List<Pair<String, Long>> = structuredAppColors

    val fonts: List<FontChoiceInfo>
        get() = fontChoices

    fun presetsForMode(mode: String): List<ThemePresetInfo> {
        val target = when (mode.uppercase()) {
            "DARK" -> "DARK"
            "AMOLED" -> "AMOLED"
            else -> "LIGHT"
        }
        return presets.filter { it.targetMode.equals(target, ignoreCase = true) }
    }

    fun backgroundSwatchesForMode(mode: String): List<Pair<String, Long>> = backgroundSwatches

    fun cardSwatchesForMode(mode: String): List<Pair<String, Long>> = cardSwatches

    fun textSwatchesForMode(mode: String): List<Pair<String, Long>> = textSwatches
}

data class MemberHealthSettings(
    val memberUid: String = "",
    val bloodPressureEnabled: Boolean = false,
    val bloodPressureReminderEnabled: Boolean = false,
    val bloodPressureReminderTime: String = "",
    val diabetesEnabled: Boolean = false,
    val pregnancyEnabled: Boolean = false,
    val waterGoalEnabled: Boolean = false,
    val chronicPainFatigueEnabled: Boolean = false
)

class CustomizationRepository(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _configFlow = MutableStateFlow(loadFromPrefs())
    val configFlow: StateFlow<AppCustomizationConfig> = _configFlow.asStateFlow()

    init {
        val initial = _configFlow.value
        if (!initial.bloodPressureEnabled || !initial.bloodPressureReminderEnabled) {
            runCatching {
                com.example.alarm.AlarmScheduler.cancelBloodPressureDailyReminder(appContext)
            }
        }
        if (!initial.diabetesEnabled) {
            runCatching {
                com.example.alarm.AlarmScheduler.cancelPostMealGlucoseAlarm(appContext)
            }
        }
    }

    fun healthSettingsForMember(memberUid: String = ""): MemberHealthSettings {
        val current = _configFlow.value
        val authUid = runCatching {
            com.google.firebase.auth.FirebaseAuth.getInstance().currentUser?.uid.orEmpty()
        }.getOrDefault("").trim()
        val storedActiveUid = (prefs.getString(KEY_ACTIVE_MEMBER_UID, "") ?: "").trim()
        val targetUid = memberUid.trim()
            .ifBlank { authUid }
            .ifBlank { storedActiveUid }
            .ifBlank { current.activeMemberUserId.trim() }

        val isDifferentMemberFromLoaded = targetUid.isNotBlank() &&
            current.activeMemberUserId.isNotBlank() &&
            current.activeMemberUserId.trim() != targetUid

        val hasScopedKeysForTarget = targetUid.isNotBlank() && (
            prefs.contains("${KEY_PREGNANCY_ENABLED}_$targetUid") ||
                prefs.contains("${KEY_DIABETES_ENABLED}_$targetUid") ||
                prefs.contains("${KEY_BP_ENABLED}_$targetUid") ||
                prefs.contains("${KEY_BP_REMINDER_ENABLED}_$targetUid") ||
                prefs.contains("${KEY_PAIN_FATIGUE_ENABLED}_$targetUid") ||
                prefs.contains("${KEY_WATER_GOAL_ENABLED}_$targetUid")
            )

        fun resolveBool(baseKey: String, loadedValue: Boolean): Boolean {
            if (targetUid.isNotBlank()) {
                val scopedKey = "${baseKey}_$targetUid"
                if (prefs.contains(scopedKey)) {
                    return prefs.getBoolean(scopedKey, false)
                }
                if (hasScopedKeysForTarget || isDifferentMemberFromLoaded) {
                    return false
                }
            }
            return loadedValue
        }

        val bpEnabled = resolveBool(KEY_BP_ENABLED, current.bloodPressureEnabled)
        val rawBpTime = when {
            targetUid.isNotBlank() && prefs.contains("${KEY_BP_REMINDER_TIME}_$targetUid") ->
                (prefs.getString("${KEY_BP_REMINDER_TIME}_$targetUid", "") ?: "").trim()
            hasScopedKeysForTarget || isDifferentMemberFromLoaded -> ""
            else -> current.bloodPressureReminderTime.trim()
        }
        val bpReminderEnabledRaw = resolveBool(KEY_BP_REMINDER_ENABLED, current.bloodPressureReminderEnabled)
        val bpReminderEnabled = bpEnabled && bpReminderEnabledRaw &&
            com.example.alarm.AlarmScheduler.parseBloodPressureHourMinuteOrNull(rawBpTime) != null
        val bpReminderTime = if (bpReminderEnabled) rawBpTime else ""

        return MemberHealthSettings(
            memberUid = targetUid,
            bloodPressureEnabled = bpEnabled,
            bloodPressureReminderEnabled = bpReminderEnabled,
            bloodPressureReminderTime = bpReminderTime,
            diabetesEnabled = resolveBool(KEY_DIABETES_ENABLED, current.diabetesEnabled),
            pregnancyEnabled = resolveBool(KEY_PREGNANCY_ENABLED, current.pregnancyEnabled),
            waterGoalEnabled = resolveBool(KEY_WATER_GOAL_ENABLED, current.waterGoalEnabled),
            chronicPainFatigueEnabled = resolveBool(KEY_PAIN_FATIGUE_ENABLED, current.chronicPainFatigueEnabled)
        )
    }

    private fun scopedProfileKey(uid: String, mode: String, field: String): String {
        val cleanUid = uid.trim().ifBlank { "default" }
        return "mode_profile_${cleanUid}_${mode.uppercase()}_$field"
    }

    private fun readModeProfileFromPrefs(uid: String, mode: String): ModeThemeProfile {
        val normMode = when (mode.uppercase()) {
            "DARK" -> "DARK"
            "AMOLED" -> "AMOLED"
            else -> "LIGHT"
        }
        val def = ModeThemeProfile.defaultForMode(normMode)
        fun getLong(field: String, fallback: Long): Long {
            val k = scopedProfileKey(uid, normMode, field)
            if (prefs.contains(k)) return prefs.getLong(k, fallback)
            val fallbackGlobal = scopedProfileKey("default", normMode, field)
            if (prefs.contains(fallbackGlobal)) return prefs.getLong(fallbackGlobal, fallback)
            return fallback
        }
        fun getStr(field: String, fallback: String): String {
            val k = scopedProfileKey(uid, normMode, field)
            if (prefs.contains(k)) return prefs.getString(k, fallback) ?: fallback
            val fallbackGlobal = scopedProfileKey("default", normMode, field)
            if (prefs.contains(fallbackGlobal)) return prefs.getString(fallbackGlobal, fallback) ?: fallback
            return fallback
        }
        fun getInt(field: String, fallback: Int): Int {
            val k = scopedProfileKey(uid, normMode, field)
            if (prefs.contains(k)) return prefs.getInt(k, fallback)
            val fallbackGlobal = scopedProfileKey("default", normMode, field)
            if (prefs.contains(fallbackGlobal)) return prefs.getInt(fallbackGlobal, fallback)
            return fallback
        }
        return ModeThemeProfile(
            mode = normMode,
            presetId = getStr("presetId", def.presetId),
            backgroundHex = getLong("backgroundHex", def.backgroundHex),
            cardHex = getLong("cardHex", def.cardHex),
            textHex = getLong("textHex", def.textHex),
            hubColorHex = getLong("hubColorHex", def.hubColorHex),
            agendaColorHex = getLong("agendaColorHex", def.agendaColorHex),
            healthColorHex = getLong("healthColorHex", def.healthColorHex),
            diaryColorHex = getLong("diaryColorHex", def.diaryColorHex),
            financeColorHex = getLong("financeColorHex", def.financeColorHex),
            organicVisualStyle = getStr("organicVisualStyle", def.organicVisualStyle),
            cardCornerRadiusDp = getInt("cardCornerRadiusDp", def.cardCornerRadiusDp).coerceIn(10, 36),
            fontFamilyId = getStr("fontFamilyId", def.fontFamilyId)
        )
    }

    private fun writeModeProfileToEditor(
        editor: android.content.SharedPreferences.Editor,
        uid: String,
        profile: ModeThemeProfile
    ) {
        val normMode = profile.mode.uppercase()
        val targets = buildList {
            add("default")
            if (uid.isNotBlank()) add(uid.trim())
        }.distinct()
        targets.forEach { targetUid ->
            editor.putString(scopedProfileKey(targetUid, normMode, "presetId"), profile.presetId)
            editor.putLong(scopedProfileKey(targetUid, normMode, "backgroundHex"), profile.backgroundHex)
            editor.putLong(scopedProfileKey(targetUid, normMode, "cardHex"), profile.cardHex)
            editor.putLong(scopedProfileKey(targetUid, normMode, "textHex"), profile.textHex)
            editor.putLong(scopedProfileKey(targetUid, normMode, "hubColorHex"), profile.hubColorHex)
            editor.putLong(scopedProfileKey(targetUid, normMode, "agendaColorHex"), profile.agendaColorHex)
            editor.putLong(scopedProfileKey(targetUid, normMode, "healthColorHex"), profile.healthColorHex)
            editor.putLong(scopedProfileKey(targetUid, normMode, "diaryColorHex"), profile.diaryColorHex)
            editor.putLong(scopedProfileKey(targetUid, normMode, "financeColorHex"), profile.financeColorHex)
            editor.putString(scopedProfileKey(targetUid, normMode, "organicVisualStyle"), profile.organicVisualStyle)
            editor.putInt(scopedProfileKey(targetUid, normMode, "cardCornerRadiusDp"), profile.cardCornerRadiusDp)
            editor.putString(scopedProfileKey(targetUid, normMode, "fontFamilyId"), profile.fontFamilyId)
        }
    }

    private fun cleanupLegacyPrefsOnce() {
        val editor = prefs.edit()
        var hasChanges = false

        if (!prefs.getBoolean(KEY_LEGACY_CLEANUP_V1142_DONE, false)) {
            editor
                .remove(KEY_CURRENT_STREAK_DAYS)
                .remove("currency_usd_rate")
                .remove("currency_eur_rate")
                .remove("currency_gbp_rate")
                .remove("monthly_spending_cap_brl")
                .remove("gamification_points")
                .remove("gamification_level")
                .putBoolean(KEY_LEGACY_CLEANUP_V1142_DONE, true)
            hasChanges = true
        }

        if (!prefs.getBoolean(KEY_LEGACY_CLEANUP_V1144_DONE, false)) {
            val legacyBpEnabled = prefs.getBoolean(KEY_BP_ENABLED, false)
            val legacyBpTime = (prefs.getString(KEY_BP_REMINDER_TIME, "") ?: "").trim()
            if (!legacyBpEnabled) {
                editor.putBoolean(KEY_BP_REMINDER_ENABLED, false)
                if (legacyBpTime == "21:30 (Antes de dormir)") {
                    editor.remove(KEY_BP_REMINDER_TIME)
                }
            } else if (!prefs.contains(KEY_BP_REMINDER_ENABLED) && legacyBpTime == "21:30 (Antes de dormir)") {
                // Remove pre-populated 21:30 default that was never explicitly opted into
                editor.putBoolean(KEY_BP_REMINDER_ENABLED, false)
                editor.remove(KEY_BP_REMINDER_TIME)
            }

            prefs.all.keys.filter { it.startsWith("${KEY_BP_ENABLED}_") }.forEach { scopedEnabledKey ->
                val uidSuffix = scopedEnabledKey.removePrefix("${KEY_BP_ENABLED}_")
                if (uidSuffix.isNotBlank()) {
                    val scopedBpEnabled = prefs.getBoolean(scopedEnabledKey, false)
                    val scopedReminderTimeKey = "${KEY_BP_REMINDER_TIME}_$uidSuffix"
                    val scopedReminderEnabledKey = "${KEY_BP_REMINDER_ENABLED}_$uidSuffix"
                    val scopedTime = (prefs.getString(scopedReminderTimeKey, "") ?: "").trim()
                    if (!scopedBpEnabled) {
                        editor.putBoolean(scopedReminderEnabledKey, false)
                        if (scopedTime == "21:30 (Antes de dormir)") {
                            editor.remove(scopedReminderTimeKey)
                        }
                    } else if (!prefs.contains(scopedReminderEnabledKey) && scopedTime == "21:30 (Antes de dormir)") {
                        editor.putBoolean(scopedReminderEnabledKey, false)
                        editor.remove(scopedReminderTimeKey)
                    }
                }
            }

            editor.putBoolean(KEY_LEGACY_CLEANUP_V1144_DONE, true)
            hasChanges = true
        }

        if (hasChanges) {
            editor.apply()
        }
    }

    private fun loadFromPrefs(): AppCustomizationConfig {
        cleanupLegacyPrefsOnce()
        val defaultTaskUri = try {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_ALARM)?.toString() ?: ""
        } catch (_: Exception) {
            ""
        }
        val defaultBillUri = try {
            RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)?.toString() ?: ""
        } catch (_: Exception) {
            ""
        }

        val activeMemberUid = (prefs.getString(KEY_ACTIVE_MEMBER_UID, "") ?: "").trim()
        val savedThemeMode = if (activeMemberUid.isNotBlank() && prefs.contains("${KEY_THEME_MODE}_$activeMemberUid")) {
            prefs.getString("${KEY_THEME_MODE}_$activeMemberUid", "SYSTEM") ?: "SYSTEM"
        } else {
            prefs.getString(KEY_THEME_MODE, "SYSTEM") ?: "SYSTEM"
        }

        val lightProf = readModeProfileFromPrefs(activeMemberUid, "LIGHT")
        val darkProf = readModeProfileFromPrefs(activeMemberUid, "DARK")
        val amoledProf = readModeProfileFromPrefs(activeMemberUid, "AMOLED")

        val activeProf = when (savedThemeMode.uppercase()) {
            "DARK" -> darkProf
            "AMOLED" -> amoledProf
            else -> lightProf
        }

        val savedOrderRaw = prefs.getString(KEY_HUB_WIDGET_ORDER, null)
        val parsedOrder = savedOrderRaw
            ?.split(",")
            ?.map { it.trim() }
            ?.filter { it in HubWidgetIds.defaultOrder }
            ?.distinct()
            .orEmpty()
        val completeOrder = (parsedOrder + HubWidgetIds.defaultOrder).distinct()

        val savedEnabledRaw = prefs.getString(KEY_HUB_ENABLED_WIDGETS, null)
        val enabledSet = if (savedEnabledRaw == null) {
            HubWidgetIds.defaultOrder.toSet()
        } else {
            val baseSet = savedEnabledRaw.split(",")
                .map { it.trim() }
                .filter { it in HubWidgetIds.defaultOrder }
                .toMutableSet()
            // Garantir que os novos cards separados apareçam ativos por padrão na migração
            if (savedOrderRaw != null && !savedOrderRaw.contains(HubWidgetIds.SHOPPING_LIST)) {
                baseSet.add(HubWidgetIds.SHOPPING_LIST)
            }
            if (savedOrderRaw != null && !savedOrderRaw.contains(HubWidgetIds.MURAL_NOTES)) {
                baseSet.add(HubWidgetIds.MURAL_NOTES)
            }
            baseSet.ifEmpty { HubWidgetIds.defaultOrder.toSet() }
        }

        val expandedCardsSet = (prefs.getString(KEY_HUB_EXPANDED_CARDS, "") ?: "")
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .toSet()

        val savedPhotoPath = prefs.getString(KEY_PROFILE_PHOTO_PATH, "") ?: ""
        val validPhotoPath = if (savedPhotoPath.isNotBlank() && File(savedPhotoPath).exists()) {
            savedPhotoPath
        } else {
            ""
        }

        val savedDiabetesSlotsRaw = prefs.getString(KEY_DIABETES_SLOTS, null)
        val diabetesSlotsSet = if (savedDiabetesSlotsRaw == null) {
            DiabetesSlotCatalog.defaultSelectedSlots
        } else {
            savedDiabetesSlotsRaw.split("|")
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .map { DiabetesSlotCatalog.normalizeSlot(it) }
                .toSet()
                .ifEmpty { DiabetesSlotCatalog.defaultSelectedSlots }
        }

        val dailyStatesMap = deserializeDailyStates(prefs.getString(KEY_DAILY_STATES_JSON, null))

        val hasScopedHealthKeysForMember = activeMemberUid.isNotBlank() && (
            prefs.contains("${KEY_PREGNANCY_ENABLED}_$activeMemberUid") ||
                prefs.contains("${KEY_DIABETES_ENABLED}_$activeMemberUid") ||
                prefs.contains("${KEY_BP_ENABLED}_$activeMemberUid") ||
                prefs.contains("${KEY_BP_REMINDER_ENABLED}_$activeMemberUid") ||
                prefs.contains("${KEY_PAIN_FATIGUE_ENABLED}_$activeMemberUid") ||
                prefs.contains("${KEY_WATER_GOAL_ENABLED}_$activeMemberUid")
            )

        fun readMemberBool(baseKey: String, defaultVal: Boolean): Boolean {
            if (activeMemberUid.isNotBlank()) {
                val scopedKey = "${baseKey}_$activeMemberUid"
                if (prefs.contains(scopedKey)) {
                    return prefs.getBoolean(scopedKey, defaultVal)
                }
                if (hasScopedHealthKeysForMember) {
                    return defaultVal
                }
            }
            return prefs.getBoolean(baseKey, defaultVal)
        }

        fun readMemberString(baseKey: String, defaultVal: String): String {
            if (activeMemberUid.isNotBlank()) {
                val scopedKey = "${baseKey}_$activeMemberUid"
                if (prefs.contains(scopedKey)) {
                    return prefs.getString(scopedKey, defaultVal) ?: defaultVal
                }
                if (hasScopedHealthKeysForMember) {
                    return defaultVal
                }
            }
            return prefs.getString(baseKey, defaultVal) ?: defaultVal
        }

        val resolvedBpEnabled = readMemberBool(KEY_BP_ENABLED, false)
        val rawBpReminderTime = readMemberString(KEY_BP_REMINDER_TIME, "").trim()
        val hasExplicitReminderToggle = if (activeMemberUid.isNotBlank() && prefs.contains("${KEY_BP_REMINDER_ENABLED}_$activeMemberUid")) {
            true
        } else if (hasScopedHealthKeysForMember) {
            false
        } else {
            prefs.contains(KEY_BP_REMINDER_ENABLED)
        }
        val resolvedBpReminderEnabled = if (!resolvedBpEnabled) {
            false
        } else if (hasExplicitReminderToggle) {
            readMemberBool(KEY_BP_REMINDER_ENABLED, false)
        } else {
            rawBpReminderTime.isNotBlank() && rawBpReminderTime != "21:30 (Antes de dormir)"
        }
        val resolvedBpReminderTime = if (!resolvedBpEnabled || (!resolvedBpReminderEnabled && rawBpReminderTime == "21:30 (Antes de dormir)")) {
            ""
        } else {
            rawBpReminderTime
        }

        return AppCustomizationConfig(
            presetId = activeProf.presetId,
            useCustomColors = prefs.getBoolean(KEY_USE_CUSTOM_COLORS, false),
            backgroundHex = activeProf.backgroundHex,
            cardHex = activeProf.cardHex,
            textHex = activeProf.textHex,
            primaryHex = activeProf.hubColorHex,
            accentHex = activeProf.agendaColorHex,
            fontFamilyId = activeProf.fontFamilyId,
            cardCornerRadiusDp = activeProf.cardCornerRadiusDp,
            organicVisualStyle = activeProf.organicVisualStyle,
            hubColorHex = activeProf.hubColorHex,
            agendaColorHex = activeProf.agendaColorHex,
            healthColorHex = activeProf.healthColorHex,
            diaryColorHex = activeProf.diaryColorHex,
            financeColorHex = activeProf.financeColorHex,
            lightProfile = lightProf,
            darkProfile = darkProf,
            amoledProfile = amoledProf,
            taskAlarmSoundUri = prefs.getString(KEY_TASK_SOUND_URI, defaultTaskUri) ?: defaultTaskUri,
            taskAlarmSoundTitle = prefs.getString(KEY_TASK_SOUND_TITLE, "Alarme Padrão do Sistema")
                ?: "Alarme Padrão do Sistema",
            taskVibrateEnabled = prefs.getBoolean(KEY_TASK_VIBRATE, true),
            billReminderSoundUri = prefs.getString(KEY_BILL_SOUND_URI, defaultBillUri) ?: defaultBillUri,
            billReminderSoundTitle = prefs.getString(KEY_BILL_SOUND_TITLE, "Notificação Padrão do Sistema")
                ?: "Notificação Padrão do Sistema",
            billVibrateEnabled = prefs.getBoolean(KEY_BILL_VIBRATE, true),
            profileName = (prefs.getString(KEY_PROFILE_NAME, "") ?: "").trim().let { savedName ->
                if (savedName.equals("Você", ignoreCase = true) ||
                    savedName.equals("Voce", ignoreCase = true) ||
                    savedName.equals("VO", ignoreCase = true)
                ) "" else savedName
            },
            profileColorHex = prefs.getLong(KEY_PROFILE_COLOR_HEX, activeProf.agendaColorHex),
            profilePhotoPath = validPhotoPath,
            profileAvatarBase64 = prefs.getString(KEY_PROFILE_AVATAR_BASE64, "") ?: "",
            profilePhotoVersion = prefs.getLong(KEY_PROFILE_PHOTO_VERSION, 0L),
            themeMode = savedThemeMode,
            agendaLayoutMode = prefs.getString(KEY_AGENDA_LAYOUT_MODE, AgendaLayoutMode.COMPLETO)
                ?: AgendaLayoutMode.COMPLETO,
            hubWidgetOrder = completeOrder,
            enabledHubWidgets = enabledSet,
            hubExpandedCards = expandedCardsSet,
            hubBusyDayFocusMode = prefs.getBoolean(KEY_HUB_BUSY_DAY_FOCUS, false),
            hubFinanceEnabled = readMemberBool(KEY_HUB_FINANCE_ENABLED, HubWidgetIds.BALANCE_RING in enabledSet),
            hasCompletedModularOnboarding = readMemberBool(KEY_HAS_COMPLETED_ONBOARDING, false),
            routineRhythm = prefs.getString(KEY_ROUTINE_RHYTHM, RoutineRhythm.ELASTICA) ?: RoutineRhythm.ELASTICA,
            fixedWakeTime = prefs.getString(KEY_FIXED_WAKE_TIME, "07:00") ?: "07:00",
            fixedSleepTime = prefs.getString(KEY_FIXED_SLEEP_TIME, "22:30") ?: "22:30",
            energyMorning = prefs.getString(KEY_ENERGY_MORNING, EnergyLevel.ALTA) ?: EnergyLevel.ALTA,
            energyAfternoon = prefs.getString(KEY_ENERGY_AFTERNOON, EnergyLevel.MEDIA) ?: EnergyLevel.MEDIA,
            energyNight = prefs.getString(KEY_ENERGY_NIGHT, EnergyLevel.BAIXA) ?: EnergyLevel.BAIXA,
            activeMemberUserId = activeMemberUid,
            waterGoalEnabled = readMemberBool(KEY_WATER_GOAL_ENABLED, HubWidgetIds.WATER_TRACKER in enabledSet),
            pregnancyEnabled = readMemberBool(KEY_PREGNANCY_ENABLED, false),
            pregnancyDppDate = prefs.getString(KEY_PREGNANCY_DPP, "") ?: "",
            pregnancyNotes = prefs.getString(KEY_PREGNANCY_NOTES, "") ?: "",
            pregnancyComparisonMode = prefs.getString(KEY_PREGNANCY_COMPARISON_MODE, "TODOS") ?: "TODOS",
            babyName = (prefs.getString(KEY_BABY_NAME, "") ?: "").trim(),
            babyGender = normalizeBabyGender(prefs.getString(KEY_BABY_GENDER, "SURPRESA") ?: "SURPRESA"),
            diabetesEnabled = readMemberBool(KEY_DIABETES_ENABLED, false),
            diabetesSlots = diabetesSlotsSet,
            bloodPressureEnabled = resolvedBpEnabled,
            bloodPressureReminderEnabled = resolvedBpReminderEnabled,
            bloodPressureReminderTime = resolvedBpReminderTime,
            chronicPainFatigueEnabled = readMemberBool(KEY_PAIN_FATIGUE_ENABLED, false),
            investmentsEnabled = readMemberBool(KEY_INVESTMENTS_ENABLED, false),
            geminiApiKey = sanitizeGeminiApiKey(prefs.getString(KEY_GEMINI_API_KEY, "") ?: ""),
            priceSearchCity = (prefs.getString(KEY_PRICE_SEARCH_CITY, "Rio de Janeiro - RJ") ?: "Rio de Janeiro - RJ")
                .trim().ifBlank { "Rio de Janeiro - RJ" },
            alwaysUseFreePriceEstimate = prefs.getBoolean(KEY_SHOPPING_ALWAYS_USE_FREE_ESTIMATE, false),
            hourlyMoodEnabled = prefs.getBoolean(KEY_HOURLY_MOOD_ENABLED, true),
            threeShiftQuotesEnabled = readMemberBool(KEY_THREE_SHIFT_QUOTES_ENABLED, true),
            aiSupportLetterEnabled = prefs.getBoolean(KEY_AI_SUPPORT_LETTER_ENABLED, true),
            diaryBiometricLockEnabled = prefs.getBoolean(KEY_DIARY_BIOMETRIC_LOCK_ENABLED, false),
            diaryBackupPin = prefs.getString(KEY_DIARY_BACKUP_PIN, "1234") ?: "1234",
            currentStreakDays = 0,
            dailyStatesByDate = dailyStatesMap,
            morningSummaryEnabled = prefs.getBoolean(KEY_MORNING_SUMMARY_ENABLED, true),
            morningSummaryHour = prefs.getInt(KEY_MORNING_SUMMARY_HOUR, 7),
            morningSummaryMinute = prefs.getInt(KEY_MORNING_SUMMARY_MINUTE, 30),
            financePrivacyHideValues = prefs.getBoolean(
                KEY_FINANCE_PRIVACY_HIDE_VALUES,
                OmniBackupAndMigrationManager.isWidgetFinanceBalanceHidden(appContext)
            )
        )
    }

    private fun serializeDailyStates(map: Map<String, DailyState>): String {
        val root = org.json.JSONObject()
        map.forEach { (dateIso, state) ->
            val obj = org.json.JSONObject().apply {
                put("dateIso", state.dateIso)
                put("wokeUpAt", state.wokeUpAt)
                put("wokeUpTimestampMillis", state.wokeUpTimestampMillis)
                put("hardDayModeActive", state.hardDayModeActive)
                put("streakFrozen", state.streakFrozen)
                put("updatedAtMillis", state.updatedAtMillis)
            }
            root.put(dateIso, obj)
        }
        return root.toString()
    }

    private fun deserializeDailyStates(raw: String?): Map<String, DailyState> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val root = org.json.JSONObject(raw)
            val result = mutableMapOf<String, DailyState>()
            val keys = root.keys()
            while (keys.hasNext()) {
                val dateIso = keys.next()
                val obj = root.optJSONObject(dateIso) ?: continue
                result[dateIso] = DailyState(
                    dateIso = obj.optString("dateIso", dateIso),
                    wokeUpAt = obj.optString("wokeUpAt", ""),
                    wokeUpTimestampMillis = obj.optLong("wokeUpTimestampMillis", 0L),
                    hardDayModeActive = obj.optBoolean("hardDayModeActive", false),
                    streakFrozen = obj.optBoolean("streakFrozen", false),
                    updatedAtMillis = obj.optLong("updatedAtMillis", 0L)
                )
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun syncTopLevelFieldsFromActiveMode(config: AppCustomizationConfig): AppCustomizationConfig {
        val activeProf = when (config.themeMode.uppercase()) {
            "DARK" -> config.darkProfile
            "AMOLED" -> config.amoledProfile
            else -> config.lightProfile
        }
        return config.copy(
            presetId = activeProf.presetId,
            backgroundHex = activeProf.backgroundHex,
            cardHex = activeProf.cardHex,
            textHex = activeProf.textHex,
            primaryHex = activeProf.hubColorHex,
            accentHex = activeProf.agendaColorHex,
            hubColorHex = activeProf.hubColorHex,
            agendaColorHex = activeProf.agendaColorHex,
            healthColorHex = activeProf.healthColorHex,
            diaryColorHex = activeProf.diaryColorHex,
            financeColorHex = activeProf.financeColorHex,
            organicVisualStyle = activeProf.organicVisualStyle,
            cardCornerRadiusDp = activeProf.cardCornerRadiusDp,
            fontFamilyId = activeProf.fontFamilyId
        )
    }

    private fun saveAndEmit(rawUpdated: AppCustomizationConfig) {
        val updated = syncTopLevelFieldsFromActiveMode(rawUpdated)
        val activeUid = updated.activeMemberUserId.trim()
        val editor = prefs.edit()
            .putString(KEY_PRESET_ID, updated.presetId)
            .putBoolean(KEY_USE_CUSTOM_COLORS, updated.useCustomColors)
            .putLong(KEY_BG_HEX, updated.backgroundHex)
            .putLong(KEY_CARD_HEX, updated.cardHex)
            .putLong(KEY_TEXT_HEX, updated.textHex)
            .putLong(KEY_PRIMARY_HEX, updated.primaryHex)
            .putLong(KEY_ACCENT_HEX, updated.accentHex)
            .putString(KEY_FONT_ID, updated.fontFamilyId)
            .putInt(KEY_CORNER_RADIUS, updated.cardCornerRadiusDp)
            .putString(KEY_ORGANIC_VISUAL_STYLE, updated.organicVisualStyle)
            .putLong(KEY_HUB_COLOR_HEX, updated.hubColorHex)
            .putLong(KEY_AGENDA_COLOR_HEX, updated.agendaColorHex)
            .putLong(KEY_HEALTH_COLOR_HEX, updated.healthColorHex)
            .putLong(KEY_DIARY_COLOR_HEX, updated.diaryColorHex)
            .putLong(KEY_FINANCE_COLOR_HEX, updated.financeColorHex)
            .putString(KEY_TASK_SOUND_URI, updated.taskAlarmSoundUri)
            .putString(KEY_TASK_SOUND_TITLE, updated.taskAlarmSoundTitle)
            .putBoolean(KEY_TASK_VIBRATE, updated.taskVibrateEnabled)
            .putString(KEY_BILL_SOUND_URI, updated.billReminderSoundUri)
            .putString(KEY_BILL_SOUND_TITLE, updated.billReminderSoundTitle)
            .putBoolean(KEY_BILL_VIBRATE, updated.billVibrateEnabled)
            .putString(KEY_PROFILE_NAME, updated.profileName)
            .putLong(KEY_PROFILE_COLOR_HEX, updated.profileColorHex)
            .putString(KEY_PROFILE_PHOTO_PATH, updated.profilePhotoPath)
            .putString(KEY_PROFILE_AVATAR_BASE64, updated.profileAvatarBase64)
            .putLong(KEY_PROFILE_PHOTO_VERSION, updated.profilePhotoVersion)
            .putString(KEY_THEME_MODE, updated.themeMode)
            .putString(KEY_AGENDA_LAYOUT_MODE, updated.agendaLayoutMode)
            .putString(KEY_HUB_WIDGET_ORDER, updated.hubWidgetOrder.joinToString(","))
            .putString(KEY_HUB_ENABLED_WIDGETS, updated.enabledHubWidgets.joinToString(","))
            .putString(KEY_HUB_EXPANDED_CARDS, updated.hubExpandedCards.joinToString(","))
            .putBoolean(KEY_HUB_BUSY_DAY_FOCUS, updated.hubBusyDayFocusMode)
            .putBoolean(KEY_HUB_FINANCE_ENABLED, updated.hubFinanceEnabled)
            .putBoolean(KEY_HAS_COMPLETED_ONBOARDING, updated.hasCompletedModularOnboarding)
            .putString(KEY_ROUTINE_RHYTHM, updated.routineRhythm)
            .putString(KEY_FIXED_WAKE_TIME, updated.fixedWakeTime)
            .putString(KEY_FIXED_SLEEP_TIME, updated.fixedSleepTime)
            .putString(KEY_ENERGY_MORNING, updated.energyMorning)
            .putString(KEY_ENERGY_AFTERNOON, updated.energyAfternoon)
            .putString(KEY_ENERGY_NIGHT, updated.energyNight)
            .putString(KEY_ACTIVE_MEMBER_UID, activeUid)
            .putBoolean(KEY_PREGNANCY_ENABLED, updated.pregnancyEnabled)
            .putString(KEY_PREGNANCY_DPP, updated.pregnancyDppDate)
            .putString(KEY_PREGNANCY_NOTES, updated.pregnancyNotes)
            .putString(KEY_PREGNANCY_COMPARISON_MODE, updated.pregnancyComparisonMode)
            .putString(KEY_BABY_NAME, updated.babyName.trim())
            .putString(KEY_BABY_GENDER, normalizeBabyGender(updated.babyGender))
            .putBoolean(KEY_DIABETES_ENABLED, updated.diabetesEnabled)
            .putString(KEY_DIABETES_SLOTS, updated.diabetesSlots.joinToString("|"))
            .putBoolean(KEY_BP_ENABLED, updated.bloodPressureEnabled)
            .putBoolean(KEY_BP_REMINDER_ENABLED, updated.bloodPressureEnabled && updated.bloodPressureReminderEnabled)
            .putString(KEY_BP_REMINDER_TIME, updated.bloodPressureReminderTime)
            .putBoolean(KEY_PAIN_FATIGUE_ENABLED, updated.chronicPainFatigueEnabled)
            .putBoolean(KEY_INVESTMENTS_ENABLED, updated.investmentsEnabled)
            .putString(KEY_GEMINI_API_KEY, updated.geminiApiKey.trim())
            .putString(KEY_PRICE_SEARCH_CITY, updated.priceSearchCity.trim().ifBlank { "Rio de Janeiro - RJ" })
            .putBoolean(KEY_SHOPPING_ALWAYS_USE_FREE_ESTIMATE, updated.alwaysUseFreePriceEstimate)
            .putBoolean(KEY_HOURLY_MOOD_ENABLED, updated.hourlyMoodEnabled)
            .putBoolean(KEY_THREE_SHIFT_QUOTES_ENABLED, updated.threeShiftQuotesEnabled)
            .putBoolean(KEY_AI_SUPPORT_LETTER_ENABLED, updated.aiSupportLetterEnabled)
            .putBoolean(KEY_DIARY_BIOMETRIC_LOCK_ENABLED, updated.diaryBiometricLockEnabled)
            .putString(KEY_DIARY_BACKUP_PIN, updated.diaryBackupPin)
            .remove(KEY_CURRENT_STREAK_DAYS)
            .putString(KEY_DAILY_STATES_JSON, serializeDailyStates(updated.dailyStatesByDate))
            .putBoolean(KEY_MORNING_SUMMARY_ENABLED, updated.morningSummaryEnabled)
            .putInt(KEY_MORNING_SUMMARY_HOUR, updated.morningSummaryHour)
            .putInt(KEY_MORNING_SUMMARY_MINUTE, updated.morningSummaryMinute)
            .putBoolean(KEY_FINANCE_PRIVACY_HIDE_VALUES, updated.financePrivacyHideValues)

        writeModeProfileToEditor(editor, activeUid, updated.lightProfile)
        writeModeProfileToEditor(editor, activeUid, updated.darkProfile)
        writeModeProfileToEditor(editor, activeUid, updated.amoledProfile)

        editor.putBoolean(KEY_WATER_GOAL_ENABLED, updated.waterGoalEnabled)

        if (activeUid.isNotBlank()) {
            editor
                .putString("${KEY_THEME_MODE}_$activeUid", updated.themeMode)
                .putBoolean("${KEY_HAS_COMPLETED_ONBOARDING}_$activeUid", updated.hasCompletedModularOnboarding)
                .putBoolean("${KEY_WATER_GOAL_ENABLED}_$activeUid", updated.waterGoalEnabled)
                .putBoolean("${KEY_PREGNANCY_ENABLED}_$activeUid", updated.pregnancyEnabled)
                .putBoolean("${KEY_DIABETES_ENABLED}_$activeUid", updated.diabetesEnabled)
                .putBoolean("${KEY_BP_ENABLED}_$activeUid", updated.bloodPressureEnabled)
                .putBoolean("${KEY_BP_REMINDER_ENABLED}_$activeUid", updated.bloodPressureEnabled && updated.bloodPressureReminderEnabled)
                .putString("${KEY_BP_REMINDER_TIME}_$activeUid", updated.bloodPressureReminderTime)
                .putBoolean("${KEY_PAIN_FATIGUE_ENABLED}_$activeUid", updated.chronicPainFatigueEnabled)
                .putBoolean("${KEY_INVESTMENTS_ENABLED}_$activeUid", updated.investmentsEnabled)
                .putBoolean("${KEY_HUB_FINANCE_ENABLED}_$activeUid", updated.hubFinanceEnabled)
                .putBoolean("${KEY_THREE_SHIFT_QUOTES_ENABLED}_$activeUid", updated.threeShiftQuotesEnabled)
        }
        editor.apply()

        OmniBackupAndMigrationManager.setWidgetFinanceBalanceHidden(appContext, updated.financePrivacyHideValues)
        _configFlow.value = updated
        com.example.widget.OmniHomeWidgetProvider.requestUpdate(appContext)
    }

    fun setHubCardExpanded(cardKey: String, expanded: Boolean) {
        val current = _configFlow.value
        val nextSet = current.hubExpandedCards.toMutableSet()
        if (expanded) nextSet.add(cardKey) else nextSet.remove(cardKey)
        if (nextSet == current.hubExpandedCards) return
        saveAndEmit(current.copy(hubExpandedCards = nextSet))
    }

    fun toggleHubBusyDayFocusMode(): Boolean {
        val current = _configFlow.value
        val next = !current.hubBusyDayFocusMode
        saveAndEmit(current.copy(hubBusyDayFocusMode = next))
        return next
    }

    fun updateModeProfile(
        targetMode: String,
        transform: (ModeThemeProfile) -> ModeThemeProfile
    ) {
        val current = _configFlow.value
        val normMode = when (targetMode.uppercase()) {
            "DARK" -> "DARK"
            "AMOLED" -> "AMOLED"
            else -> "LIGHT"
        }
        val updatedConfig = when (normMode) {
            "DARK" -> current.copy(darkProfile = transform(current.darkProfile).copy(mode = "DARK"))
            "AMOLED" -> current.copy(amoledProfile = transform(current.amoledProfile).copy(mode = "AMOLED"))
            else -> current.copy(lightProfile = transform(current.lightProfile).copy(mode = "LIGHT"))
        }
        saveAndEmit(updatedConfig)
    }

    fun resetModeProfileToDefault(targetMode: String) {
        val normMode = when (targetMode.uppercase()) {
            "DARK" -> "DARK"
            "AMOLED" -> "AMOLED"
            else -> "LIGHT"
        }
        updateModeProfile(normMode) { ModeThemeProfile.defaultForMode(normMode) }
    }

    fun applyPresetToMode(targetMode: String, preset: ThemePresetInfo) {
        val normMode = when (targetMode.uppercase()) {
            "DARK" -> "DARK"
            "AMOLED" -> "AMOLED"
            else -> "LIGHT"
        }
        updateModeProfile(normMode) { existing ->
            existing.copy(
                presetId = preset.id,
                backgroundHex = preset.backgroundHex,
                cardHex = preset.cardHex,
                textHex = preset.textHex,
                hubColorHex = preset.hubColorHex,
                agendaColorHex = preset.agendaColorHex,
                healthColorHex = preset.healthColorHex,
                diaryColorHex = preset.diaryColorHex,
                financeColorHex = preset.financeColorHex
            )
        }
    }

    fun applyModePreset(mode: String, profile: ModeThemeProfile) {
        updateModeProfile(mode) { existing ->
            existing.copy(
                presetId = profile.presetId,
                backgroundHex = profile.backgroundHex,
                cardHex = profile.cardHex,
                textHex = profile.textHex,
                hubColorHex = profile.hubColorHex,
                agendaColorHex = profile.agendaColorHex,
                healthColorHex = profile.healthColorHex,
                diaryColorHex = profile.diaryColorHex,
                financeColorHex = profile.financeColorHex
            )
        }
    }

    fun updateModeBackgroundHex(mode: String, backgroundHex: Long) {
        updateModeProfile(mode) { it.copy(backgroundHex = backgroundHex) }
    }

    fun updateModeCardHex(mode: String, cardHex: Long) {
        updateModeProfile(mode) { it.copy(cardHex = cardHex) }
    }

    fun updateModeTextHex(mode: String, textHex: Long) {
        updateModeProfile(mode) { it.copy(textHex = textHex) }
    }

    fun updateModeModuleColor(
        mode: String,
        hubColorHex: Long? = null,
        agendaColorHex: Long? = null,
        healthColorHex: Long? = null,
        diaryColorHex: Long? = null,
        financeColorHex: Long? = null,
        primaryColorHex: Long? = null
    ) {
        updateModeProfile(mode) { existing ->
            existing.copy(
                hubColorHex = hubColorHex ?: primaryColorHex ?: existing.hubColorHex,
                agendaColorHex = agendaColorHex ?: existing.agendaColorHex,
                healthColorHex = healthColorHex ?: existing.healthColorHex,
                diaryColorHex = diaryColorHex ?: existing.diaryColorHex,
                financeColorHex = financeColorHex ?: existing.financeColorHex
            )
        }
    }

    fun updateModeAllModuleColors(mode: String, colorHex: Long) {
        updateModeProfile(mode) { existing ->
            existing.copy(
                hubColorHex = colorHex,
                agendaColorHex = colorHex,
                healthColorHex = colorHex,
                diaryColorHex = colorHex,
                financeColorHex = colorHex
            )
        }
    }

    fun updateModeVisualStyleAndRadius(
        mode: String,
        visualStyle: String? = null,
        cornerRadiusDp: Int? = null
    ) {
        updateModeProfile(mode) { existing ->
            existing.copy(
                organicVisualStyle = visualStyle ?: existing.organicVisualStyle,
                cardCornerRadiusDp = (cornerRadiusDp ?: existing.cardCornerRadiusDp).coerceIn(10, 36)
            )
        }
    }

    fun updateModeFontFamily(mode: String, fontFamilyId: String) {
        updateModeProfile(mode) { it.copy(fontFamilyId = fontFamilyId) }
    }

    fun currentMemberThemeProfilesPayload(): Map<String, Any> {
        val c = _configFlow.value
        return mapOf(
            "onboardingCompleted" to c.hasCompletedModularOnboarding,
            "themeMode" to c.themeMode,
            "LIGHT" to c.lightProfile.toMap(),
            "DARK" to c.darkProfile.toMap(),
            "AMOLED" to c.amoledProfile.toMap(),
            "waterGoalEnabled" to c.waterGoalEnabled,
            "pregnancyEnabled" to c.pregnancyEnabled,
            "diabetesEnabled" to c.diabetesEnabled,
            "bloodPressureEnabled" to c.bloodPressureEnabled,
            "bloodPressureReminderEnabled" to (c.bloodPressureEnabled && c.bloodPressureReminderEnabled),
            "bloodPressureReminderTime" to c.bloodPressureReminderTime,
            "chronicPainFatigueEnabled" to c.chronicPainFatigueEnabled,
            "threeShiftQuotesEnabled" to c.threeShiftQuotesEnabled,
            "hubFinanceEnabled" to c.hubFinanceEnabled,
            "enabledHubWidgets" to c.enabledHubWidgets.toList(),
            "hubWidgetOrder" to c.hubWidgetOrder,
            "healthSettings" to currentMemberHealthSettingsMap(),
            "updatedAtEpochMs" to System.currentTimeMillis()
        )
    }

    fun syncMemberThemeProfilesFromCloud(
        userId: String,
        remoteData: Map<*, *>?
    ) {
        val cleanUid = userId.trim()
        if (cleanUid.isBlank() || remoteData == null) return
        val current = _configFlow.value
        val isSwitchingMember = current.activeMemberUserId.isNotBlank() && current.activeMemberUserId != cleanUid
        val remoteLight = (remoteData["LIGHT"] as? Map<*, *>)?.let { ModeThemeProfile.fromMap("LIGHT", it) }
        val remoteDark = (remoteData["DARK"] as? Map<*, *>)?.let { ModeThemeProfile.fromMap("DARK", it) }
        val remoteAmoled = (remoteData["AMOLED"] as? Map<*, *>)?.let { ModeThemeProfile.fromMap("AMOLED", it) }
        val remoteMode = (remoteData["themeMode"] as? String)?.uppercase()?.takeIf {
            it in setOf("LIGHT", "DARK", "AMOLED", "SYSTEM")
        }
        val remoteOnboarding = remoteData["onboardingCompleted"] as? Boolean
        val remoteWater = remoteData["waterGoalEnabled"] as? Boolean
        val remotePregnancy = remoteData["pregnancyEnabled"] as? Boolean
        val remoteDiabetes = remoteData["diabetesEnabled"] as? Boolean
        val remoteBp = remoteData["bloodPressureEnabled"] as? Boolean
        val remoteBpReminderEnabled = remoteData["bloodPressureReminderEnabled"] as? Boolean
        val remoteBpReminderTime = (remoteData["bloodPressureReminderTime"] as? String)?.trim()
        val remotePain = remoteData["chronicPainFatigueEnabled"] as? Boolean
        val remoteQuotes = remoteData["threeShiftQuotesEnabled"] as? Boolean
        val remoteHubFinance = remoteData["hubFinanceEnabled"] as? Boolean
        val remoteEnabledWidgets = (remoteData["enabledHubWidgets"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?.toSet()
            ?.takeIf { it.isNotEmpty() }
        val remoteWidgetOrder = (remoteData["hubWidgetOrder"] as? List<*>)
            ?.mapNotNull { (it as? String)?.trim()?.takeIf { s -> s.isNotBlank() } }
            ?.takeIf { it.isNotEmpty() }

        val nextLight = remoteLight ?: current.lightProfile
        val nextDark = remoteDark ?: current.darkProfile
        val nextAmoled = remoteAmoled ?: current.amoledProfile
        val nextMode = remoteMode ?: current.themeMode
        val nextOnboarding = if (remoteOnboarding == true) true else if (isSwitchingMember) false else current.hasCompletedModularOnboarding
        val nextWater = remoteWater ?: if (isSwitchingMember) false else current.waterGoalEnabled
        val nextHubFinance = when {
            remoteHubFinance != null -> remoteHubFinance
            prefs.contains("${KEY_HUB_FINANCE_ENABLED}_$cleanUid") ->
                prefs.getBoolean("${KEY_HUB_FINANCE_ENABLED}_$cleanUid", true)
            isSwitchingMember -> true
            else -> current.hubFinanceEnabled
        }
        val baseEnabledWidgets = remoteEnabledWidgets ?: current.enabledHubWidgets
        val nextEnabledWidgets = baseEnabledWidgets.toMutableSet().apply {
            if (nextWater) add(HubWidgetIds.WATER_TRACKER) else if (size > 1) remove(HubWidgetIds.WATER_TRACKER)
            if (nextHubFinance) add(HubWidgetIds.BALANCE_RING) else if (size > 1) remove(HubWidgetIds.BALANCE_RING)
        }
        val nextWidgetOrder = remoteWidgetOrder?.let { remoteOrder ->
            (remoteOrder + HubWidgetIds.defaultOrder).distinct()
        } ?: current.hubWidgetOrder
        val nextPregnancy = remotePregnancy ?: if (isSwitchingMember) false else current.pregnancyEnabled
        val nextDiabetes = remoteDiabetes ?: if (isSwitchingMember) false else current.diabetesEnabled
        val nextBp = remoteBp ?: when {
            prefs.contains("${KEY_BP_ENABLED}_$cleanUid") -> prefs.getBoolean("${KEY_BP_ENABLED}_$cleanUid", false)
            isSwitchingMember -> false
            else -> current.bloodPressureEnabled
        }
        val nextBpReminderEnabled = if (!nextBp) {
            false
        } else {
            remoteBpReminderEnabled ?: when {
                prefs.contains("${KEY_BP_REMINDER_ENABLED}_$cleanUid") -> prefs.getBoolean("${KEY_BP_REMINDER_ENABLED}_$cleanUid", false)
                isSwitchingMember -> false
                else -> current.bloodPressureReminderEnabled
            }
        }
        val nextBpReminderTime = when {
            !remoteBpReminderTime.isNullOrBlank() && (nextBpReminderEnabled || remoteBpReminderTime != "21:30 (Antes de dormir)") ->
                remoteBpReminderTime
            prefs.contains("${KEY_BP_REMINDER_TIME}_$cleanUid") ->
                (prefs.getString("${KEY_BP_REMINDER_TIME}_$cleanUid", "") ?: "").trim()
            isSwitchingMember -> ""
            !nextBpReminderEnabled && current.bloodPressureReminderTime == "21:30 (Antes de dormir)" -> ""
            else -> current.bloodPressureReminderTime
        }
        val nextPain = remotePain ?: if (isSwitchingMember) false else current.chronicPainFatigueEnabled
        val nextQuotes = remoteQuotes ?: current.threeShiftQuotesEnabled

        if (current.activeMemberUserId == cleanUid &&
            current.lightProfile == nextLight &&
            current.darkProfile == nextDark &&
            current.amoledProfile == nextAmoled &&
            current.themeMode == nextMode &&
            current.hasCompletedModularOnboarding == nextOnboarding &&
            current.waterGoalEnabled == nextWater &&
            current.hubFinanceEnabled == nextHubFinance &&
            current.enabledHubWidgets == nextEnabledWidgets &&
            current.hubWidgetOrder == nextWidgetOrder &&
            current.pregnancyEnabled == nextPregnancy &&
            current.diabetesEnabled == nextDiabetes &&
            current.bloodPressureEnabled == nextBp &&
            current.bloodPressureReminderEnabled == nextBpReminderEnabled &&
            current.bloodPressureReminderTime == nextBpReminderTime &&
            current.chronicPainFatigueEnabled == nextPain &&
            current.threeShiftQuotesEnabled == nextQuotes
        ) {
            runCatching {
                com.example.alarm.AlarmScheduler.reconcileAndPurgeHealthAlarms(appContext)
            }
            return
        }

        saveAndEmit(
            current.copy(
                activeMemberUserId = cleanUid,
                themeMode = nextMode,
                lightProfile = nextLight,
                darkProfile = nextDark,
                amoledProfile = nextAmoled,
                hasCompletedModularOnboarding = nextOnboarding,
                waterGoalEnabled = nextWater,
                hubFinanceEnabled = nextHubFinance,
                enabledHubWidgets = nextEnabledWidgets,
                hubWidgetOrder = nextWidgetOrder,
                pregnancyEnabled = nextPregnancy,
                diabetesEnabled = nextDiabetes,
                bloodPressureEnabled = nextBp,
                bloodPressureReminderEnabled = nextBpReminderEnabled,
                bloodPressureReminderTime = nextBpReminderTime,
                chronicPainFatigueEnabled = nextPain,
                threeShiftQuotesEnabled = nextQuotes
            )
        )
        runCatching {
            com.example.alarm.AlarmScheduler.reconcileAndPurgeHealthAlarms(appContext)
        }
    }

    fun toggleFinancePrivacyHideValues(): Boolean {
        val current = _configFlow.value
        val next = !current.financePrivacyHideValues
        saveAndEmit(current.copy(financePrivacyHideValues = next))
        return next
    }

    fun setFinancePrivacyHideValues(hidden: Boolean) {
        val current = _configFlow.value
        if (current.financePrivacyHideValues == hidden) return
        saveAndEmit(current.copy(financePrivacyHideValues = hidden))
    }

    fun updateMorningSummaryConfig(
        enabled: Boolean,
        hour: Int = _configFlow.value.morningSummaryHour,
        minute: Int = _configFlow.value.morningSummaryMinute
    ) {
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                morningSummaryEnabled = enabled,
                morningSummaryHour = hour.coerceIn(0, 23),
                morningSummaryMinute = minute.coerceIn(0, 59)
            )
        )
    }

    fun updateDiaryBiometricLock(
        enabled: Boolean,
        backupPin: String = _configFlow.value.diaryBackupPin
    ) {
        val cleanPin = backupPin.filter { it.isDigit() }.take(6).ifBlank { "1234" }
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                diaryBiometricLockEnabled = enabled,
                diaryBackupPin = cleanPin
            )
        )
    }

    fun updateAgendaLayoutMode(layoutMode: String) {
        val valid = when (layoutMode) {
            AgendaLayoutMode.COMPLETO,
            AgendaLayoutMode.SIMPLIFICADO,
            AgendaLayoutMode.MINIMO -> layoutMode
            else -> AgendaLayoutMode.COMPLETO
        }
        val current = _configFlow.value
        saveAndEmit(current.copy(agendaLayoutMode = valid))
    }

    fun updateOrganicVisualStyle(style: String, targetMode: String = _configFlow.value.themeMode) {
        val valid = when (style) {
            OrganicVisualStyle.ORGANICO_FLUIDO,
            OrganicVisualStyle.TRANSLUCIDO_GLASS,
            OrganicVisualStyle.MINIMALISTA_ACOLHEDOR -> style
            else -> OrganicVisualStyle.ORGANICO_FLUIDO
        }
        val radius = when (valid) {
            OrganicVisualStyle.ORGANICO_FLUIDO -> 24
            OrganicVisualStyle.TRANSLUCIDO_GLASS -> 20
            OrganicVisualStyle.MINIMALISTA_ACOLHEDOR -> 10
            else -> 24
        }
        val resolvedTarget = if (targetMode.uppercase() in setOf("LIGHT", "DARK", "AMOLED")) {
            targetMode.uppercase()
        } else {
            "LIGHT"
        }
        updateModeProfile(resolvedTarget) {
            it.copy(organicVisualStyle = valid, cardCornerRadiusDp = radius)
        }
    }

    fun updateModuleColor(moduleId: String, colorHex: Long, targetMode: String = _configFlow.value.themeMode) {
        val resolvedTarget = if (targetMode.uppercase() in setOf("LIGHT", "DARK", "AMOLED")) {
            targetMode.uppercase()
        } else {
            "LIGHT"
        }
        updateModeProfile(resolvedTarget) { prof ->
            when (moduleId) {
                AppModuleId.HUB -> prof.copy(hubColorHex = colorHex)
                AppModuleId.AGENDA -> prof.copy(agendaColorHex = colorHex)
                AppModuleId.HEALTH -> prof.copy(healthColorHex = colorHex)
                AppModuleId.DIARY -> prof.copy(diaryColorHex = colorHex)
                AppModuleId.FINANCE -> prof.copy(financeColorHex = colorHex)
                else -> prof.copy(hubColorHex = colorHex)
            }
        }
    }

    fun updateStructuredAppColor(colorHex: Long) {
        val current = _configFlow.value
        val resolvedTarget = if (current.themeMode.uppercase() in setOf("LIGHT", "DARK", "AMOLED")) {
            current.themeMode.uppercase()
        } else {
            "LIGHT"
        }
        updateModeProfile(resolvedTarget) {
            it.copy(hubColorHex = colorHex, agendaColorHex = colorHex)
        }
    }

    fun completeModularOnboarding() {
        val current = _configFlow.value
        saveAndEmit(current.copy(hasCompletedModularOnboarding = true))
    }

    fun updateRoutineRhythm(
        rhythm: String,
        fixedWakeTime: String = _configFlow.value.fixedWakeTime,
        fixedSleepTime: String = _configFlow.value.fixedSleepTime
    ) {
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                routineRhythm = rhythm,
                fixedWakeTime = fixedWakeTime,
                fixedSleepTime = fixedSleepTime
            )
        )
    }

    fun updateEnergyMap(
        morning: String = _configFlow.value.energyMorning,
        afternoon: String = _configFlow.value.energyAfternoon,
        night: String = _configFlow.value.energyNight
    ) {
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                energyMorning = morning,
                energyAfternoon = afternoon,
                energyNight = night
            )
        )
    }

    fun updateConfig(transform: (AppCustomizationConfig) -> AppCustomizationConfig) {
        val current = _configFlow.value
        saveAndEmit(transform(current))
    }

    fun updatePregnancyModule(
        enabled: Boolean,
        dppDate: String = _configFlow.value.pregnancyDppDate,
        notes: String = _configFlow.value.pregnancyNotes,
        comparisonMode: String = _configFlow.value.pregnancyComparisonMode,
        babyName: String = _configFlow.value.babyName,
        babyGender: String = _configFlow.value.babyGender
    ) {
        val current = _configFlow.value
        val validMode = when (comparisonMode.uppercase()) {
            "DOCE", "FRUTA", "ANIMAL", "TODOS" -> comparisonMode.uppercase()
            else -> "TODOS"
        }
        saveAndEmit(
            current.copy(
                pregnancyEnabled = enabled,
                pregnancyDppDate = dppDate,
                pregnancyNotes = notes,
                pregnancyComparisonMode = validMode,
                babyName = babyName.trim(),
                babyGender = normalizeBabyGender(babyGender)
            )
        )
        runCatching {
            com.example.alarm.AlarmScheduler.reconcileAndPurgeHealthAlarms(appContext)
        }
    }

    fun updateBabyIdentity(
        babyName: String,
        babyGender: String
    ) {
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                babyName = babyName.trim(),
                babyGender = normalizeBabyGender(babyGender)
            )
        )
    }

    fun syncSharedPregnancyDetailsFromCloud(
        dppDate: String,
        comparisonMode: String,
        babyName: String,
        babyGender: String
    ) {
        val current = _configFlow.value
        val validMode = when (comparisonMode.uppercase()) {
            "DOCE", "FRUTA", "ANIMAL", "TODOS" -> comparisonMode.uppercase()
            else -> current.pregnancyComparisonMode.ifBlank { "TODOS" }
        }
        val nextDpp = dppDate.trim().ifBlank { current.pregnancyDppDate }
        val nextName = babyName.trim().ifBlank { current.babyName }
        val nextGender = if (babyGender.isNotBlank()) normalizeBabyGender(babyGender) else current.babyGender
        if (current.pregnancyDppDate == nextDpp &&
            current.pregnancyComparisonMode == validMode &&
            current.babyName == nextName &&
            current.babyGender == nextGender
        ) {
            return
        }
        saveAndEmit(
            current.copy(
                pregnancyDppDate = nextDpp,
                pregnancyComparisonMode = validMode,
                babyName = nextName,
                babyGender = nextGender
            )
        )
    }

    fun updateGeminiApiKey(apiKey: String) {
        val current = _configFlow.value
        val cleanKey = sanitizeGeminiApiKey(apiKey)
        if (current.geminiApiKey == cleanKey) return
        saveAndEmit(current.copy(geminiApiKey = cleanKey))
    }

    fun getEffectiveGeminiApiKey(): String {
        return resolveEffectiveGeminiApiKey(_configFlow.value.geminiApiKey)
    }

    fun updateWaterGoalModule(enabled: Boolean) {
        val current = _configFlow.value
        val updatedWidgets = current.enabledHubWidgets.toMutableSet().apply {
            if (enabled) {
                add(HubWidgetIds.WATER_TRACKER)
            } else if (size > 1) {
                remove(HubWidgetIds.WATER_TRACKER)
            }
        }
        saveAndEmit(
            current.copy(
                waterGoalEnabled = enabled,
                enabledHubWidgets = updatedWidgets
            )
        )
    }

    fun bindActiveMemberAndSyncHealthSettings(
        userId: String,
        remoteMemberSettings: Map<String, Boolean>? = null
    ) {
        val cleanUid = userId.trim()
        if (cleanUid.isBlank()) return
        val current = _configFlow.value
        val isSwitchingMember = current.activeMemberUserId.isNotBlank() && current.activeMemberUserId != cleanUid
        val hasLocalScopedKeys = prefs.contains("${KEY_PREGNANCY_ENABLED}_$cleanUid") ||
            prefs.contains("${KEY_DIABETES_ENABLED}_$cleanUid") ||
            prefs.contains("${KEY_BP_ENABLED}_$cleanUid") ||
            prefs.contains("${KEY_BP_REMINDER_ENABLED}_$cleanUid") ||
            prefs.contains("${KEY_PAIN_FATIGUE_ENABLED}_$cleanUid") ||
            prefs.contains("${KEY_WATER_GOAL_ENABLED}_$cleanUid")

        val nextWater = when {
            remoteMemberSettings != null && "waterGoalEnabled" in remoteMemberSettings ->
                remoteMemberSettings["waterGoalEnabled"] == true
            prefs.contains("${KEY_WATER_GOAL_ENABLED}_$cleanUid") ->
                prefs.getBoolean("${KEY_WATER_GOAL_ENABLED}_$cleanUid", false)
            isSwitchingMember -> false
            else -> current.waterGoalEnabled
        }
        val nextPregnancy = when {
            remoteMemberSettings != null && "pregnancyEnabled" in remoteMemberSettings ->
                remoteMemberSettings["pregnancyEnabled"] == true
            hasLocalScopedKeys ->
                prefs.getBoolean("${KEY_PREGNANCY_ENABLED}_$cleanUid", false)
            isSwitchingMember -> false
            else -> current.pregnancyEnabled
        }
        val nextDiabetes = when {
            remoteMemberSettings != null && "diabetesEnabled" in remoteMemberSettings ->
                remoteMemberSettings["diabetesEnabled"] == true
            hasLocalScopedKeys ->
                prefs.getBoolean("${KEY_DIABETES_ENABLED}_$cleanUid", false)
            isSwitchingMember -> false
            else -> current.diabetesEnabled
        }
        val nextBp = when {
            remoteMemberSettings != null && "bloodPressureEnabled" in remoteMemberSettings ->
                remoteMemberSettings["bloodPressureEnabled"] == true
            hasLocalScopedKeys ->
                prefs.getBoolean("${KEY_BP_ENABLED}_$cleanUid", false)
            isSwitchingMember -> false
            else -> current.bloodPressureEnabled
        }
        val nextBpTime = when {
            prefs.contains("${KEY_BP_REMINDER_TIME}_$cleanUid") ->
                (prefs.getString("${KEY_BP_REMINDER_TIME}_$cleanUid", "") ?: "").trim()
            isSwitchingMember -> ""
            else -> current.bloodPressureReminderTime.trim()
        }.let { rawTime ->
            if (!nextBp && rawTime == "21:30 (Antes de dormir)") "" else rawTime
        }
        val nextBpReminderEnabled = when {
            !nextBp -> false
            remoteMemberSettings != null && "bloodPressureReminderEnabled" in remoteMemberSettings ->
                remoteMemberSettings["bloodPressureReminderEnabled"] == true
            prefs.contains("${KEY_BP_REMINDER_ENABLED}_$cleanUid") ->
                prefs.getBoolean("${KEY_BP_REMINDER_ENABLED}_$cleanUid", false)
            isSwitchingMember -> false
            else -> current.bloodPressureReminderEnabled
        }
        val effectiveNextBpTime = if (!nextBpReminderEnabled && nextBpTime == "21:30 (Antes de dormir)") "" else nextBpTime
        val nextPain = when {
            remoteMemberSettings != null && "chronicPainFatigueEnabled" in remoteMemberSettings ->
                remoteMemberSettings["chronicPainFatigueEnabled"] == true
            hasLocalScopedKeys ->
                prefs.getBoolean("${KEY_PAIN_FATIGUE_ENABLED}_$cleanUid", false)
            isSwitchingMember -> false
            else -> current.chronicPainFatigueEnabled
        }
        val nextInvestments = when {
            remoteMemberSettings != null && "investmentsEnabled" in remoteMemberSettings ->
                remoteMemberSettings["investmentsEnabled"] == true
            prefs.contains("${KEY_INVESTMENTS_ENABLED}_$cleanUid") ->
                prefs.getBoolean("${KEY_INVESTMENTS_ENABLED}_$cleanUid", false)
            isSwitchingMember -> false
            else -> current.investmentsEnabled
        }
        val nextQuotes = when {
            remoteMemberSettings != null && "threeShiftQuotesEnabled" in remoteMemberSettings ->
                remoteMemberSettings["threeShiftQuotesEnabled"] == true
            prefs.contains("${KEY_THREE_SHIFT_QUOTES_ENABLED}_$cleanUid") ->
                prefs.getBoolean("${KEY_THREE_SHIFT_QUOTES_ENABLED}_$cleanUid", true)
            else -> current.threeShiftQuotesEnabled
        }
        val nextHubFinance = when {
            remoteMemberSettings != null && "hubFinanceEnabled" in remoteMemberSettings ->
                remoteMemberSettings["hubFinanceEnabled"] == true
            prefs.contains("${KEY_HUB_FINANCE_ENABLED}_$cleanUid") ->
                prefs.getBoolean("${KEY_HUB_FINANCE_ENABLED}_$cleanUid", true)
            isSwitchingMember -> true
            else -> current.hubFinanceEnabled
        }
        val nextOnboarding = when {
            remoteMemberSettings != null && remoteMemberSettings["onboardingCompleted"] == true -> true
            prefs.contains("${KEY_HAS_COMPLETED_ONBOARDING}_$cleanUid") ->
                prefs.getBoolean("${KEY_HAS_COMPLETED_ONBOARDING}_$cleanUid", false)
            !isSwitchingMember && prefs.getBoolean(KEY_HAS_COMPLETED_ONBOARDING, false) -> true
            remoteMemberSettings != null && remoteMemberSettings.isNotEmpty() -> true
            isSwitchingMember -> false
            else -> current.hasCompletedModularOnboarding
        }

        val nextEnabledWidgets = current.enabledHubWidgets.toMutableSet().apply {
            if (nextWater) add(HubWidgetIds.WATER_TRACKER) else if (size > 1) remove(HubWidgetIds.WATER_TRACKER)
            if (nextHubFinance) add(HubWidgetIds.BALANCE_RING) else if (size > 1) remove(HubWidgetIds.BALANCE_RING)
        }

        val memberLight = readModeProfileFromPrefs(cleanUid, "LIGHT")
        val memberDark = readModeProfileFromPrefs(cleanUid, "DARK")
        val memberAmoled = readModeProfileFromPrefs(cleanUid, "AMOLED")
        val memberThemeMode = if (prefs.contains("${KEY_THEME_MODE}_$cleanUid")) {
            prefs.getString("${KEY_THEME_MODE}_$cleanUid", current.themeMode) ?: current.themeMode
        } else {
            current.themeMode
        }

        if (current.activeMemberUserId == cleanUid &&
            current.waterGoalEnabled == nextWater &&
            current.hubFinanceEnabled == nextHubFinance &&
            current.enabledHubWidgets == nextEnabledWidgets &&
            current.pregnancyEnabled == nextPregnancy &&
            current.diabetesEnabled == nextDiabetes &&
            current.bloodPressureEnabled == nextBp &&
            current.bloodPressureReminderEnabled == nextBpReminderEnabled &&
            current.bloodPressureReminderTime == effectiveNextBpTime &&
            current.chronicPainFatigueEnabled == nextPain &&
            current.investmentsEnabled == nextInvestments &&
            current.threeShiftQuotesEnabled == nextQuotes &&
            current.hasCompletedModularOnboarding == nextOnboarding &&
            current.lightProfile == memberLight &&
            current.darkProfile == memberDark &&
            current.amoledProfile == memberAmoled &&
            current.themeMode == memberThemeMode
        ) {
            runCatching {
                com.example.alarm.AlarmScheduler.reconcileAndPurgeHealthAlarms(appContext)
            }
            return
        }

        saveAndEmit(
            current.copy(
                activeMemberUserId = cleanUid,
                waterGoalEnabled = nextWater,
                hubFinanceEnabled = nextHubFinance,
                enabledHubWidgets = nextEnabledWidgets,
                pregnancyEnabled = nextPregnancy,
                diabetesEnabled = nextDiabetes,
                bloodPressureEnabled = nextBp,
                bloodPressureReminderEnabled = nextBpReminderEnabled,
                bloodPressureReminderTime = effectiveNextBpTime,
                chronicPainFatigueEnabled = nextPain,
                investmentsEnabled = nextInvestments,
                threeShiftQuotesEnabled = nextQuotes,
                hasCompletedModularOnboarding = nextOnboarding,
                themeMode = memberThemeMode,
                lightProfile = memberLight,
                darkProfile = memberDark,
                amoledProfile = memberAmoled
            )
        )
        runCatching {
            com.example.alarm.AlarmScheduler.reconcileAndPurgeHealthAlarms(appContext)
        }
    }

    fun currentMemberHealthSettingsMap(): Map<String, Boolean> {
        val c = _configFlow.value
        return mapOf(
            "waterGoalEnabled" to c.waterGoalEnabled,
            "pregnancyEnabled" to c.pregnancyEnabled,
            "diabetesEnabled" to c.diabetesEnabled,
            "bloodPressureEnabled" to c.bloodPressureEnabled,
            "bloodPressureReminderEnabled" to (c.bloodPressureEnabled && c.bloodPressureReminderEnabled),
            "chronicPainFatigueEnabled" to c.chronicPainFatigueEnabled,
            "investmentsEnabled" to c.investmentsEnabled,
            "hubFinanceEnabled" to c.hubFinanceEnabled,
            "threeShiftQuotesEnabled" to c.threeShiftQuotesEnabled,
            "onboardingCompleted" to c.hasCompletedModularOnboarding
        )
    }

    fun updateHubFinanceModule(enabled: Boolean) {
        val current = _configFlow.value
        val updatedWidgets = current.enabledHubWidgets.toMutableSet().apply {
            if (enabled) {
                add(HubWidgetIds.BALANCE_RING)
            } else if (size > 1) {
                remove(HubWidgetIds.BALANCE_RING)
            }
        }
        saveAndEmit(
            current.copy(
                hubFinanceEnabled = enabled,
                enabledHubWidgets = updatedWidgets
            )
        )
    }

    fun updatePregnancyComparisonMode(comparisonMode: String) {
        val current = _configFlow.value
        val validMode = when (comparisonMode.uppercase()) {
            "DOCE", "FRUTA", "ANIMAL", "TODOS" -> comparisonMode.uppercase()
            else -> "TODOS"
        }
        saveAndEmit(current.copy(pregnancyComparisonMode = validMode))
    }

    fun updateDiabetesModule(
        enabled: Boolean,
        slots: Set<String> = _configFlow.value.diabetesSlots
    ) {
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                diabetesEnabled = enabled,
                diabetesSlots = slots
            )
        )
        runCatching {
            com.example.alarm.AlarmScheduler.reconcileAndPurgeHealthAlarms(appContext)
        }
    }

    fun toggleDiabetesSlot(slot: String) {
        val current = _configFlow.value
        val updatedSlots = current.diabetesSlots.toMutableSet()
        if (slot in updatedSlots) {
            if (updatedSlots.size > 1) updatedSlots.remove(slot)
        } else {
            updatedSlots.add(slot)
        }
        saveAndEmit(current.copy(diabetesSlots = updatedSlots))
    }

    fun updateBloodPressureModule(
        enabled: Boolean,
        reminderEnabled: Boolean = if (enabled) _configFlow.value.bloodPressureReminderEnabled else false,
        reminderTime: String = _configFlow.value.bloodPressureReminderTime
    ) {
        val current = _configFlow.value
        val effectiveReminderEnabled = enabled && reminderEnabled
        val cleanReminderTime = reminderTime.trim().let { raw ->
            if (!enabled && raw == "21:30 (Antes de dormir)") "" else raw
        }
        saveAndEmit(
            current.copy(
                bloodPressureEnabled = enabled,
                bloodPressureReminderEnabled = effectiveReminderEnabled,
                bloodPressureReminderTime = cleanReminderTime
            )
        )
        runCatching {
            com.example.alarm.AlarmScheduler.reconcileAndPurgeHealthAlarms(appContext)
        }
    }

    fun updateChronicPainFatigueModule(enabled: Boolean) {
        val current = _configFlow.value
        saveAndEmit(current.copy(chronicPainFatigueEnabled = enabled))
    }

    fun updateInvestmentsModule(enabled: Boolean) {
        val current = _configFlow.value
        if (current.investmentsEnabled == enabled) return
        saveAndEmit(current.copy(investmentsEnabled = enabled))
    }

    fun updatePriceSearchCity(city: String) {
        val current = _configFlow.value
        val clean = city.trim().take(80).ifBlank { "Rio de Janeiro - RJ" }
        if (current.priceSearchCity == clean) return
        saveAndEmit(current.copy(priceSearchCity = clean))
    }

    fun updateAlwaysUseFreePriceEstimate(alwaysFree: Boolean) {
        val current = _configFlow.value
        if (current.alwaysUseFreePriceEstimate == alwaysFree) return
        saveAndEmit(current.copy(alwaysUseFreePriceEstimate = alwaysFree))
    }

    fun updateDiaryAndSupportModules(
        hourlyMoodEnabled: Boolean = _configFlow.value.hourlyMoodEnabled,
        threeShiftQuotesEnabled: Boolean = _configFlow.value.threeShiftQuotesEnabled,
        aiSupportLetterEnabled: Boolean = _configFlow.value.aiSupportLetterEnabled
    ) {
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                hourlyMoodEnabled = hourlyMoodEnabled,
                threeShiftQuotesEnabled = threeShiftQuotesEnabled,
                aiSupportLetterEnabled = aiSupportLetterEnabled
            )
        )
    }

    fun recordWokeUp(dateIso: String, wokeUpTimeHHmm: String = DateCalendarUtils.currentTimeHHmm()) {
        val current = _configFlow.value
        val existing = current.dailyStateFor(dateIso)
        val now = System.currentTimeMillis()
        val updatedState = existing.copy(
            dateIso = dateIso,
            wokeUpAt = wokeUpTimeHHmm,
            wokeUpTimestampMillis = now,
            updatedAtMillis = now
        )
        val updatedMap = current.dailyStatesByDate.toMutableMap().apply {
            put(dateIso, updatedState)
        }
        saveAndEmit(current.copy(dailyStatesByDate = updatedMap))
    }

    fun resetWokeUpForDate(dateIso: String) {
        val current = _configFlow.value
        val existing = current.dailyStateFor(dateIso)
        val updatedState = existing.copy(
            wokeUpAt = "",
            wokeUpTimestampMillis = 0L,
            updatedAtMillis = System.currentTimeMillis()
        )
        val updatedMap = current.dailyStatesByDate.toMutableMap().apply {
            put(dateIso, updatedState)
        }
        saveAndEmit(current.copy(dailyStatesByDate = updatedMap))
    }

    fun toggleHardDayMode(dateIso: String): Boolean {
        val current = _configFlow.value
        val existing = current.dailyStateFor(dateIso)
        val newActive = !existing.hardDayModeActive
        val now = System.currentTimeMillis()
        val updatedState = existing.copy(
            dateIso = dateIso,
            hardDayModeActive = newActive,
            streakFrozen = newActive,
            updatedAtMillis = now
        )
        val updatedMap = current.dailyStatesByDate.toMutableMap().apply {
            put(dateIso, updatedState)
        }
        saveAndEmit(current.copy(dailyStatesByDate = updatedMap))
        return newActive
    }

    fun updateProfileIdentity(
        name: String = _configFlow.value.profileName,
        colorHex: Long = _configFlow.value.profileColorHex
    ) {
        val current = _configFlow.value
        val cleanName = name.trim().let { raw ->
            if (raw.equals("Você", ignoreCase = true) ||
                raw.equals("Voce", ignoreCase = true) ||
                raw.equals("VO", ignoreCase = true)
            ) "" else raw
        }
        saveAndEmit(
            current.copy(
                profileName = cleanName.ifBlank { current.profileName },
                profileColorHex = colorHex,
                agendaColorHex = colorHex
            )
        )
    }

    fun updateThemeMode(mode: String) {
        val normalized = when (mode.uppercase()) {
            "LIGHT", "DARK", "AMOLED", "SYSTEM" -> mode.uppercase()
            else -> "SYSTEM"
        }
        val current = _configFlow.value
        saveAndEmit(current.copy(themeMode = normalized))
    }

    fun updateProfileAvatarBase64(base64: String) {
        val current = _configFlow.value
        if (current.profileAvatarBase64 == base64) return
        saveAndEmit(
            current.copy(
                profileAvatarBase64 = base64,
                profilePhotoVersion = System.currentTimeMillis()
            )
        )
    }

    fun saveProfilePhotoFromUri(sourceUri: Uri): Boolean {
        val tempExifFile = File(appContext.cacheDir, "avatar_exif_tmp_${System.currentTimeMillis()}.jpg")
        var rawBitmap: Bitmap? = null
        var orientedBitmap: Bitmap? = null
        var scaledBitmap: Bitmap? = null
        return try {
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(tempExifFile).use { output ->
                    input.copyTo(output)
                }
            }
            if (!tempExifFile.exists() || tempExifFile.length() == 0L) return false

            val orientation = try {
                val exif = ExifInterface(tempExifFile.absolutePath)
                exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
            } catch (_: Exception) {
                ExifInterface.ORIENTATION_NORMAL
            }

            val boundsOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(tempExifFile.absolutePath, boundsOptions)
            var sampleSize = 1
            val maxTarget = 400
            while ((boundsOptions.outWidth / sampleSize) > maxTarget * 2 ||
                (boundsOptions.outHeight / sampleSize) > maxTarget * 2
            ) {
                sampleSize *= 2
            }

            val decodeOptions = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            rawBitmap = BitmapFactory.decodeFile(tempExifFile.absolutePath, decodeOptions)
                ?: return false

            val matrix = Matrix()
            var needsTransform = true
            when (orientation) {
                ExifInterface.ORIENTATION_ROTATE_90 -> matrix.postRotate(90f)
                ExifInterface.ORIENTATION_ROTATE_180 -> matrix.postRotate(180f)
                ExifInterface.ORIENTATION_ROTATE_270 -> matrix.postRotate(270f)
                ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> matrix.preScale(-1f, 1f)
                ExifInterface.ORIENTATION_FLIP_VERTICAL -> matrix.preScale(1f, -1f)
                ExifInterface.ORIENTATION_TRANSPOSE -> {
                    matrix.postRotate(90f)
                    matrix.preScale(-1f, 1f)
                }
                ExifInterface.ORIENTATION_TRANSVERSE -> {
                    matrix.postRotate(270f)
                    matrix.preScale(-1f, 1f)
                }
                else -> needsTransform = false
            }

            orientedBitmap = if (needsTransform) {
                Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
            } else {
                rawBitmap
            }

            val width = orientedBitmap.width.coerceAtLeast(1)
            val height = orientedBitmap.height.coerceAtLeast(1)
            val scale = minOf(maxTarget.toFloat() / width.toFloat(), maxTarget.toFloat() / height.toFloat(), 1f)
            val targetW = (width * scale).toInt().coerceAtLeast(1)
            val targetH = (height * scale).toInt().coerceAtLeast(1)
            scaledBitmap = if (targetW != width || targetH != height) {
                Bitmap.createScaledBitmap(orientedBitmap, targetW, targetH, true)
            } else {
                orientedBitmap
            }

            val baos = ByteArrayOutputStream()
            scaledBitmap.compress(Bitmap.CompressFormat.JPEG, 75, baos)
            val jpegBytes = baos.toByteArray()
            val base64Avatar = Base64.encodeToString(jpegBytes, Base64.NO_WRAP)

            val destFile = File(appContext.filesDir, "profile_avatar.jpg")
            FileOutputStream(destFile).use { output ->
                output.write(jpegBytes)
            }

            val current = _configFlow.value
            saveAndEmit(
                current.copy(
                    profilePhotoPath = destFile.absolutePath,
                    profileAvatarBase64 = base64Avatar,
                    profilePhotoVersion = System.currentTimeMillis()
                )
            )
            true
        } catch (_: Exception) {
            false
        } finally {
            runCatching { tempExifFile.delete() }
            if (scaledBitmap != null && scaledBitmap !== orientedBitmap && scaledBitmap !== rawBitmap && !scaledBitmap.isRecycled) {
                scaledBitmap.recycle()
            }
            if (orientedBitmap != null && orientedBitmap !== rawBitmap && !orientedBitmap.isRecycled) {
                orientedBitmap.recycle()
            }
            if (rawBitmap != null && !rawBitmap.isRecycled) {
                rawBitmap.recycle()
            }
        }
    }

    fun clearProfilePhoto() {
        try {
            val destFile = File(appContext.filesDir, "profile_avatar.jpg")
            if (destFile.exists()) destFile.delete()
        } catch (_: Exception) {
        }
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                profilePhotoPath = "",
                profileAvatarBase64 = "",
                profilePhotoVersion = System.currentTimeMillis()
            )
        )
    }

    fun toggleHubWidget(widgetId: String, enabled: Boolean) {
        val current = _configFlow.value
        val updatedSet = current.enabledHubWidgets.toMutableSet()
        if (enabled) {
            updatedSet.add(widgetId)
        } else if (updatedSet.size > 1) {
            updatedSet.remove(widgetId)
        }
        val nextHubFinanceEnabled = if (widgetId == HubWidgetIds.BALANCE_RING) {
            enabled
        } else {
            current.hubFinanceEnabled
        }
        saveAndEmit(
            current.copy(
                enabledHubWidgets = updatedSet,
                hubFinanceEnabled = nextHubFinanceEnabled
            )
        )
    }

    fun moveHubWidget(widgetId: String, direction: Int) {
        val current = _configFlow.value
        val list = current.hubWidgetOrder.toMutableList()
        val index = list.indexOf(widgetId)
        if (index == -1) return
        val newIndex = (index + direction).coerceIn(0, list.lastIndex)
        if (newIndex == index) return
        val item = list.removeAt(index)
        list.add(newIndex, item)
        saveAndEmit(current.copy(hubWidgetOrder = list))
    }

    fun resetHubWidgetsToDefault() {
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                hubWidgetOrder = HubWidgetIds.defaultOrder,
                enabledHubWidgets = HubWidgetIds.defaultOrder.toSet(),
                hubFinanceEnabled = true
            )
        )
    }

    fun applyThemePreset(preset: ThemePresetInfo, targetMode: String = preset.targetMode) {
        val resolvedMode = when (targetMode.uppercase()) {
            "DARK" -> "DARK"
            "AMOLED" -> "AMOLED"
            else -> "LIGHT"
        }
        applyPresetToMode(resolvedMode, preset)
    }

    fun updateCustomColor(
        backgroundHex: Long = _configFlow.value.backgroundHex,
        cardHex: Long = _configFlow.value.cardHex,
        textHex: Long = _configFlow.value.textHex,
        primaryHex: Long = _configFlow.value.primaryHex,
        accentHex: Long = _configFlow.value.accentHex,
        targetMode: String = _configFlow.value.themeMode
    ) {
        val resolvedTarget = if (targetMode.uppercase() in setOf("LIGHT", "DARK", "AMOLED")) {
            targetMode.uppercase()
        } else {
            "LIGHT"
        }
        updateModeProfile(resolvedTarget) { prof ->
            prof.copy(
                presetId = "CUSTOM",
                backgroundHex = backgroundHex,
                cardHex = cardHex,
                textHex = textHex,
                hubColorHex = primaryHex,
                agendaColorHex = accentHex
            )
        }
    }

    fun updateFontFamily(fontId: String, targetMode: String = _configFlow.value.themeMode) {
        val current = _configFlow.value
        val updated = current.copy(
            fontFamilyId = fontId,
            lightProfile = current.lightProfile.copy(fontFamilyId = fontId),
            darkProfile = current.darkProfile.copy(fontFamilyId = fontId),
            amoledProfile = current.amoledProfile.copy(fontFamilyId = fontId)
        )
        saveAndEmit(updated)
    }

    fun updateCardCornerRadius(radiusDp: Int, targetMode: String = _configFlow.value.themeMode) {
        val clamped = radiusDp.coerceIn(10, 36)
        val resolvedTarget = if (targetMode.uppercase() in setOf("LIGHT", "DARK", "AMOLED")) {
            targetMode.uppercase()
        } else {
            "LIGHT"
        }
        updateModeProfile(resolvedTarget) {
            it.copy(cardCornerRadiusDp = clamped)
        }
    }

    fun updateTaskSound(uriString: String, title: String) {
        val current = _configFlow.value
        saveAndEmit(current.copy(taskAlarmSoundUri = uriString, taskAlarmSoundTitle = title))
    }

    fun updateTaskVibrate(enabled: Boolean) {
        val current = _configFlow.value
        saveAndEmit(current.copy(taskVibrateEnabled = enabled))
    }

    fun updateTaskAlarmSound(uriString: String, title: String, vibrate: Boolean) {
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                taskAlarmSoundUri = uriString,
                taskAlarmSoundTitle = title,
                taskVibrateEnabled = vibrate
            )
        )
    }

    fun updateBillSound(uriString: String, title: String) {
        val current = _configFlow.value
        saveAndEmit(current.copy(billReminderSoundUri = uriString, billReminderSoundTitle = title))
    }

    fun updateBillVibrate(enabled: Boolean) {
        val current = _configFlow.value
        saveAndEmit(current.copy(billVibrateEnabled = enabled))
    }

    fun updateBillReminderSound(uriString: String, title: String, vibrate: Boolean) {
        val current = _configFlow.value
        saveAndEmit(
            current.copy(
                billReminderSoundUri = uriString,
                billReminderSoundTitle = title,
                billVibrateEnabled = vibrate
            )
        )
    }

    fun importCustomSoundFromUri(sourceUri: Uri, isForBillReminder: Boolean): Pair<String, String>? {
        return try {
            runCatching {
                appContext.contentResolver.takePersistableUriPermission(
                    sourceUri,
                    android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION
                )
            }
            val displayName = resolveAudioFileDisplayName(sourceUri)
            val soundsDir = File(appContext.filesDir, "custom_sounds").apply { mkdirs() }
            val ext = displayName.substringAfterLast('.', "mp3").take(6).ifBlank { "mp3" }
            val prefix = if (isForBillReminder) "custom_notif" else "custom_alarm"
            val destFile = File(soundsDir, "${prefix}_${System.currentTimeMillis()}.$ext")

            var copiedOk = false
            appContext.contentResolver.openInputStream(sourceUri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                    copiedOk = true
                }
            }

            val savedUriStr = if (copiedOk && destFile.exists() && destFile.length() > 0L) {
                Uri.fromFile(destFile).toString()
            } else {
                sourceUri.toString()
            }
            val cleanTitle = "🎵 $displayName"
            if (isForBillReminder) {
                updateBillSound(savedUriStr, cleanTitle)
            } else {
                updateTaskSound(savedUriStr, cleanTitle)
            }
            savedUriStr to cleanTitle
        } catch (_: Exception) {
            null
        }
    }

    fun resolveAudioFileDisplayName(uri: Uri): String {
        try {
            appContext.contentResolver.query(uri, null, null, null, null)?.use { cursor ->
                val nameIndex = cursor.getColumnIndex(android.provider.OpenableColumns.DISPLAY_NAME)
                if (nameIndex >= 0 && cursor.moveToFirst()) {
                    val name = cursor.getString(nameIndex)
                    if (!name.isNullOrBlank()) return name
                }
            }
        } catch (_: Exception) {
        }
        return uri.lastPathSegment
            ?.substringAfterLast('/')
            ?.substringAfterLast(':')
            ?.takeIf { it.isNotBlank() }
            ?: resolveRingtoneTitle(uri)
    }

    fun resolveRingtoneTitle(uri: Uri?): String {
        if (uri == null) return "Silencioso"
        return try {
            val ringtone = RingtoneManager.getRingtone(appContext, uri)
            ringtone?.getTitle(appContext)?.takeIf { it.isNotBlank() } ?: "Toque Personalizado"
        } catch (_: Exception) {
            "Toque Selecionado"
        }
    }

    companion object {
        private const val PREFS_NAME = "aura_customization_prefs"
        private const val KEY_PRESET_ID = "preset_id"
        private const val KEY_USE_CUSTOM_COLORS = "use_custom_colors"
        private const val KEY_BG_HEX = "bg_hex"
        private const val KEY_CARD_HEX = "card_hex"
        private const val KEY_TEXT_HEX = "text_hex"
        private const val KEY_PRIMARY_HEX = "primary_hex"
        private const val KEY_ACCENT_HEX = "accent_hex"
        private const val KEY_FONT_ID = "font_id"
        private const val KEY_CORNER_RADIUS = "corner_radius_dp"
        private const val KEY_TASK_SOUND_URI = "task_sound_uri"
        private const val KEY_TASK_SOUND_TITLE = "task_sound_title"
        private const val KEY_TASK_VIBRATE = "task_vibrate"
        private const val KEY_BILL_SOUND_URI = "bill_sound_uri"
        private const val KEY_BILL_SOUND_TITLE = "bill_sound_title"
        private const val KEY_BILL_VIBRATE = "bill_vibrate"
        private const val KEY_PROFILE_NAME = "profile_name"
        private const val KEY_PROFILE_COLOR_HEX = "profile_color_hex"
        private const val KEY_PROFILE_PHOTO_PATH = "profile_photo_path"
        private const val KEY_PROFILE_PHOTO_VERSION = "profile_photo_version"
        private const val KEY_HUB_WIDGET_ORDER = "hub_widget_order"
        private const val KEY_HUB_ENABLED_WIDGETS = "hub_enabled_widgets"
        private const val KEY_HUB_EXPANDED_CARDS = "hub_expanded_cards_set"
        private const val KEY_HUB_BUSY_DAY_FOCUS = "hub_busy_day_focus_mode"
        private const val KEY_HAS_COMPLETED_ONBOARDING = "has_completed_modular_onboarding"
        private const val KEY_ROUTINE_RHYTHM = "routine_rhythm"
        private const val KEY_FIXED_WAKE_TIME = "fixed_wake_time"
        private const val KEY_FIXED_SLEEP_TIME = "fixed_sleep_time"
        private const val KEY_ENERGY_MORNING = "energy_morning"
        private const val KEY_ENERGY_AFTERNOON = "energy_afternoon"
        private const val KEY_ENERGY_NIGHT = "energy_night"
        private const val KEY_PREGNANCY_ENABLED = "pregnancy_enabled"
        private const val KEY_PREGNANCY_DPP = "pregnancy_dpp"
        private const val KEY_DIABETES_ENABLED = "diabetes_enabled"
        private const val KEY_DIABETES_SLOTS = "diabetes_slots"
        private const val KEY_BP_ENABLED = "bp_enabled"
        private const val KEY_BP_REMINDER_ENABLED = "bp_reminder_enabled"
        private const val KEY_BP_REMINDER_TIME = "bp_reminder_time"
        private const val KEY_PAIN_FATIGUE_ENABLED = "pain_fatigue_enabled"
        private const val KEY_HOURLY_MOOD_ENABLED = "hourly_mood_enabled"
        private const val KEY_THREE_SHIFT_QUOTES_ENABLED = "three_shift_quotes_enabled"
        private const val KEY_AI_SUPPORT_LETTER_ENABLED = "ai_support_letter_enabled"
        private const val KEY_DIARY_BIOMETRIC_LOCK_ENABLED = "diary_biometric_lock_enabled"
        private const val KEY_DIARY_BACKUP_PIN = "diary_backup_pin"
        private const val KEY_CURRENT_STREAK_DAYS = "current_streak_days"
        private const val KEY_DAILY_STATES_JSON = "daily_states_json"
        private const val KEY_AGENDA_LAYOUT_MODE = "agenda_layout_mode"
        private const val KEY_ORGANIC_VISUAL_STYLE = "organic_visual_style"
        private const val KEY_HUB_COLOR_HEX = "hub_color_hex"
        private const val KEY_AGENDA_COLOR_HEX = "agenda_color_hex"
        private const val KEY_HEALTH_COLOR_HEX = "health_color_hex"
        private const val KEY_DIARY_COLOR_HEX = "diary_color_hex"
        private const val KEY_FINANCE_COLOR_HEX = "finance_color_hex"
        private const val KEY_MORNING_SUMMARY_ENABLED = "morning_summary_enabled"
        private const val KEY_MORNING_SUMMARY_HOUR = "morning_summary_hour"
        private const val KEY_MORNING_SUMMARY_MINUTE = "morning_summary_minute"
        private const val KEY_FINANCE_PRIVACY_HIDE_VALUES = "finance_privacy_hide_values"
        private const val KEY_PROFILE_AVATAR_BASE64 = "profile_avatar_base64"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_PREGNANCY_COMPARISON_MODE = "pregnancy_comparison_mode"
        private const val KEY_PREGNANCY_NOTES = "pregnancy_notes"
        private const val KEY_ACTIVE_MEMBER_UID = "active_member_uid"
        private const val KEY_BABY_NAME = "pregnancy_baby_name"
        private const val KEY_BABY_GENDER = "pregnancy_baby_gender"
        private const val KEY_GEMINI_API_KEY = "family_gemini_api_key"
        private const val KEY_PRICE_SEARCH_CITY = "price_search_city"
        private const val KEY_SHOPPING_ALWAYS_USE_FREE_ESTIMATE = "shopping_always_use_free_estimate"
        private const val KEY_WATER_GOAL_ENABLED = "water_goal_enabled"
        private const val KEY_INVESTMENTS_ENABLED = "investments_enabled"
        private const val KEY_HUB_FINANCE_ENABLED = "hub_finance_enabled"
        private const val KEY_LEGACY_CLEANUP_V1142_DONE = "legacy_cleanup_v1142_done"
        private const val KEY_LEGACY_CLEANUP_V1144_DONE = "legacy_cleanup_v1144_bp_alarm_done"

        fun normalizeBabyGender(raw: String): String {
            return when (raw.trim().uppercase()) {
                "MENINO", "MASCULINO", "M" -> "MENINO"
                "MENINA", "FEMININO", "F" -> "MENINA"
                else -> "SURPRESA"
            }
        }

        fun sanitizeGeminiApiKey(raw: String?): String {
            val key = raw?.trim().orEmpty()
            if (key.isBlank()) return ""
            if (key.equals("MY_GEMINI_API_KEY", ignoreCase = true) ||
                key.equals("YOUR_API_KEY", ignoreCase = true) ||
                key.equals("YOUR_GEMINI_API_KEY", ignoreCase = true) ||
                key.startsWith("PLACEHOLDER", ignoreCase = true) ||
                key.length < 15
            ) {
                return ""
            }
            return key
        }

        fun resolveEffectiveGeminiApiKey(configuredProfileKey: String?): String {
            val fromProfile = sanitizeGeminiApiKey(configuredProfileKey)
            if (fromProfile.isNotBlank()) return fromProfile

            val fromBuildConfig = runCatching {
                val clazz = Class.forName("com.example.BuildConfig")
                val field = clazz.declaredFields.firstOrNull {
                    it.name.equals("GEMINI_API_KEY", ignoreCase = true)
                }
                field?.isAccessible = true
                sanitizeGeminiApiKey(field?.get(null) as? String)
            }.getOrDefault("")
            return fromBuildConfig
        }
    }
}
