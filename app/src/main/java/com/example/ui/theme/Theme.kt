package com.example.ui.theme

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.AppCustomizationConfig
import com.example.data.OrganicVisualStyle

val LocalOrganicCardRadius = staticCompositionLocalOf<Dp> { 24.dp }
val LocalOrganicVisualStyle = staticCompositionLocalOf<String> { OrganicVisualStyle.ORGANICO_FLUIDO }
val LocalFinancePrivacyHideValues = staticCompositionLocalOf<Boolean> { false }

private fun contrastColorFor(color: Color): Color {
    return if (color.luminance() > 0.45f) Color(0xFF0F172A) else Color(0xFFFFFFFF)
}

private fun blendColors(base: Color, overlay: Color, ratio: Float): Color {
    val r = base.red * (1f - ratio) + overlay.red * ratio
    val g = base.green * (1f - ratio) + overlay.green * ratio
    val b = base.blue * (1f - ratio) + overlay.blue * ratio
    return Color(r.coerceIn(0f, 1f), g.coerceIn(0f, 1f), b.coerceIn(0f, 1f), 1f)
}

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

/**
 * Retorna a forma de botões e chips respeitando o Estilo Visual Orgânico global:
 * - Pílula & Fluido: CircleShape (totalmente arredondado)
 * - Translúcido: RoundedCornerShape(16.dp)
 * - Suave Minimal: RoundedCornerShape(8.dp)
 */
@Composable
fun omniOrganicButtonShape(
    style: String = LocalOrganicVisualStyle.current
): Shape {
    return when (style) {
        OrganicVisualStyle.ORGANICO_FLUIDO -> CircleShape
        OrganicVisualStyle.TRANSLUCIDO_GLASS -> RoundedCornerShape(16.dp)
        OrganicVisualStyle.MINIMALISTA_ACOLHEDOR -> RoundedCornerShape(8.dp)
        else -> CircleShape
    }
}

/**
 * Retorna a elevação padrão dos cards respeitando o Estilo Visual Orgânico global:
 * - Pílula & Fluido: defaultDp (ex: 2.dp)
 * - Translúcido: 0.dp (efeito vidro com borda sutil)
 * - Suave Minimal: 0.dp (superfície plana sem elevação)
 */
@Composable
fun omniOrganicCardElevationDp(
    defaultDp: Dp = 2.dp,
    style: String = LocalOrganicVisualStyle.current
): Dp {
    return when (style) {
        OrganicVisualStyle.ORGANICO_FLUIDO -> defaultDp
        OrganicVisualStyle.TRANSLUCIDO_GLASS -> 0.dp
        OrganicVisualStyle.MINIMALISTA_ACOLHEDOR -> 0.dp
        else -> defaultDp
    }
}

/**
 * Retorna a borda global para cards conforme o Estilo Visual Orgânico e o tema Claro/Escuro/AMOLED.
 * Por padrão utiliza bordas sutis para evitar excesso de linhas coloridas aninhadas.
 */
@Composable
fun omniOrganicCardBorder(
    accentColor: Color = MaterialTheme.colorScheme.primary,
    style: String = LocalOrganicVisualStyle.current
): BorderStroke {
    val outline = MaterialTheme.colorScheme.outline
    return when (style) {
        OrganicVisualStyle.TRANSLUCIDO_GLASS -> BorderStroke(1.dp, accentColor.copy(alpha = 0.28f))
        OrganicVisualStyle.MINIMALISTA_ACOLHEDOR -> BorderStroke(1.dp, outline.copy(alpha = 0.22f))
        else -> BorderStroke(1.dp, outline.copy(alpha = 0.16f))
    }
}

/**
 * Aplica a borda sutil do Estilo Visual Orgânico em qualquer Card ou Container.
 */
fun Modifier.omniOrganicBorder(
    accentColor: Color? = null,
    shape: Shape? = null
): Modifier = composed {
    val style = LocalOrganicVisualStyle.current
    val radius = LocalOrganicCardRadius.current
    val resolvedShape = shape ?: RoundedCornerShape(radius)
    val resolvedAccent = accentColor ?: MaterialTheme.colorScheme.primary
    val outline = MaterialTheme.colorScheme.outline
    when (style) {
        OrganicVisualStyle.TRANSLUCIDO_GLASS ->
            this.border(1.dp, resolvedAccent.copy(alpha = 0.28f), resolvedShape)
        OrganicVisualStyle.MINIMALISTA_ACOLHEDOR ->
            this.border(1.dp, outline.copy(alpha = 0.22f), resolvedShape)
        else ->
            this.border(1.dp, outline.copy(alpha = 0.16f), resolvedShape)
    }
}

@Composable
fun AuraFinancasTheme(
    themeMode: String = "SYSTEM",
    customization: AppCustomizationConfig = AppCustomizationConfig(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val resolvedMode = themeMode.ifBlank { customization.themeMode }.ifBlank { "SYSTEM" }
    val activeProfile = customization.profileForMode(resolvedMode, systemDark)
    val isAmoled = activeProfile.mode == "AMOLED" || resolvedMode == "AMOLED"
    val isDarkBg = when (activeProfile.mode) {
        "LIGHT" -> false
        "DARK", "AMOLED" -> true
        else -> Color(activeProfile.backgroundHex).luminance() < 0.45f
    }

    val visualStyle = activeProfile.organicVisualStyle.ifBlank { customization.organicVisualStyle }
    val isTranslucent = visualStyle == OrganicVisualStyle.TRANSLUCIDO_GLASS

    val primaryColor = Color(activeProfile.hubColorHex)
    val accentColor = Color(activeProfile.agendaColorHex)
    val bgColor = Color(activeProfile.backgroundHex)
    val baseCardColor = Color(activeProfile.cardHex)

    // No estilo "Translúcido", aplicamos alpha 0.72f globalmente na superfície dos cards
    val cardColor = if (isTranslucent) {
        baseCardColor.copy(alpha = 0.72f)
    } else {
        baseCardColor
    }

    val textColor = Color(activeProfile.textHex)

    val onPrimary = contrastColorFor(primaryColor)
    val onAccent = contrastColorFor(accentColor)
    val primaryContainer = blendColors(baseCardColor, primaryColor, if (isDarkBg) 0.24f else 0.12f)
        .let { if (isTranslucent) it.copy(alpha = 0.72f) else it }
    val secondaryContainer = blendColors(baseCardColor, accentColor, if (isDarkBg) 0.22f else 0.14f)
        .let { if (isTranslucent) it.copy(alpha = 0.72f) else it }

    val surfaceVariant = blendColors(
        baseCardColor,
        if (isDarkBg) Color(0xFFFFFFFF) else Color(0xFF0F172A),
        if (isAmoled) 0.05f else if (isDarkBg) 0.07f else 0.04f
    ).let { if (isTranslucent) it.copy(alpha = 0.72f) else it }

    val onSurfaceVariant = blendColors(textColor, baseCardColor, 0.32f)
    val outline = when {
        isTranslucent -> primaryColor.copy(alpha = 0.30f)
        isAmoled -> blendColors(baseCardColor, textColor, 0.14f)
        isDarkBg -> blendColors(baseCardColor, textColor, 0.16f)
        else -> blendColors(baseCardColor, textColor, 0.12f)
    }

    val colorScheme = if (isDarkBg) {
        darkColorScheme(
            primary = primaryColor,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = textColor,
            secondary = accentColor,
            onSecondary = onAccent,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = textColor,
            tertiary = Color(activeProfile.healthColorHex),
            onTertiary = Color.White,
            tertiaryContainer = secondaryContainer,
            onTertiaryContainer = textColor,
            background = bgColor,
            onBackground = textColor,
            surface = cardColor,
            onSurface = textColor,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            outline = outline,
            outlineVariant = outline.copy(alpha = 0.55f),
            error = ExpenseCoral,
            onError = Color.White
        )
    } else {
        lightColorScheme(
            primary = primaryColor,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = textColor,
            secondary = accentColor,
            onSecondary = onAccent,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = textColor,
            tertiary = Color(activeProfile.healthColorHex),
            onTertiary = Color.White,
            tertiaryContainer = secondaryContainer,
            onTertiaryContainer = textColor,
            background = bgColor,
            onBackground = textColor,
            surface = cardColor,
            onSurface = textColor,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            outline = outline,
            outlineVariant = outline.copy(alpha = 0.55f),
            error = ExpenseCoral,
            onError = Color.White
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context.findActivity() ?: return@SideEffect
            val window = activity.window ?: return@SideEffect
            val insetsController = WindowCompat.getInsetsController(window, view)
            insetsController.isAppearanceLightStatusBars = !isDarkBg
            insetsController.isAppearanceLightNavigationBars = !isDarkBg
        }
    }

    val resolvedRadiusDp = activeProfile.cardCornerRadiusDp.coerceIn(10, 36).dp

    val smallShapeRadius = when (visualStyle) {
        OrganicVisualStyle.ORGANICO_FLUIDO -> 50.dp
        OrganicVisualStyle.TRANSLUCIDO_GLASS -> 16.dp
        OrganicVisualStyle.MINIMALISTA_ACOLHEDOR -> 8.dp
        else -> 50.dp
    }

    val organicShapes = Shapes(
        extraSmall = RoundedCornerShape(smallShapeRadius),
        small = RoundedCornerShape(smallShapeRadius),
        medium = RoundedCornerShape(resolvedRadiusDp),
        large = RoundedCornerShape(resolvedRadiusDp),
        extraLarge = RoundedCornerShape(resolvedRadiusDp)
    )

    CompositionLocalProvider(
        LocalOrganicCardRadius provides resolvedRadiusDp,
        LocalOrganicVisualStyle provides visualStyle,
        LocalFinancePrivacyHideValues provides customization.financePrivacyHideValues
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildAppTypography(activeProfile.fontFamilyId.ifBlank { customization.fontFamilyId }),
            shapes = organicShapes,
            content = content
        )
    }
}
