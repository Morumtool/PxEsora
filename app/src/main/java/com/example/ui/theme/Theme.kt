package com.example.ui.theme

import android.app.Activity
import android.os.Build
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import com.example.data.model.ThemeColorSlot
import com.example.data.model.ThemeConfig
import com.example.data.model.ThemeMode
import com.example.data.model.bestOnColor
import com.example.data.model.blendColors
import com.example.data.model.relativeLuminance
import com.example.data.model.toComposeColor

data class PxThemeExtras(
    val config: ThemeConfig = ThemeConfig(),
    val isDark: Boolean = false,
    val cardCornerRadius: Dp = 12.dp,
    val gridSpacing: Dp = 10.dp,
    val cardContainerColor: Color = Color.Unspecified
)

val LocalPxThemeExtras = compositionLocalOf { PxThemeExtras() }

fun resolveSlotEffectiveColor(
    slot: ThemeColorSlot,
    config: ThemeConfig,
    isDark: Boolean
): Color {
    val override = config.getSlotOverride(slot)
    if (override != 0L) return override.toComposeColor()

    val preset = config.activePreset
    val isAmoled = config.themeMode == ThemeMode.AMOLED
    val bg = when {
        config.backgroundColor != 0L -> config.backgroundColor.toComposeColor()
        isAmoled -> Color(0xFF000000)
        isDark -> preset.backgroundDark.toComposeColor()
        else -> preset.backgroundLight.toComposeColor()
    }
    val surface = when {
        config.surfaceColor != 0L -> config.surfaceColor.toComposeColor()
        isAmoled -> Color(0xFF0A0A0A)
        isDark -> preset.surfaceDark.toComposeColor()
        else -> preset.surfaceLight.toComposeColor()
    }
    val onBg = when {
        config.textColor != 0L -> config.textColor.toComposeColor()
        config.highContrastText && isDark -> Color(0xFFFFFFFF)
        config.highContrastText && !isDark -> Color(0xFF000000)
        isDark -> DarkOnBackground
        else -> LightOnBackground
    }

    return when (slot) {
        ThemeColorSlot.PRIMARY -> (if (isDark) preset.primaryDark else preset.primaryLight).toComposeColor()
        ThemeColorSlot.SECONDARY -> (if (isDark) preset.secondaryDark else preset.secondaryLight).toComposeColor()
        ThemeColorSlot.TERTIARY -> preset.tertiary.toComposeColor()
        ThemeColorSlot.BACKGROUND -> bg
        ThemeColorSlot.SURFACE -> surface
        ThemeColorSlot.CARD -> when {
            isAmoled -> Color(0xFF121212)
            isDark -> preset.cardDark.toComposeColor()
            else -> preset.cardLight.toComposeColor()
        }
        ThemeColorSlot.TEXT -> onBg
        ThemeColorSlot.SUB_TEXT -> when {
            config.highContrastText -> blendColors(onBg, bg, 0.2f)
            isDark -> blendColors(onBg, bg, 0.34f)
            else -> blendColors(onBg, bg, 0.42f)
        }
        ThemeColorSlot.OUTLINE -> blendColors(onBg, bg, if (isDark) 0.72f else 0.78f)
    }
}

fun buildPxColorScheme(
    config: ThemeConfig,
    isDark: Boolean,
    dynamicScheme: ColorScheme? = null
): Pair<ColorScheme, Color> {
    if (dynamicScheme != null && !config.hasCustomOverrides) {
        val bg = if (config.themeMode == ThemeMode.AMOLED) Color(0xFF000000) else dynamicScheme.background
        val surf = if (config.themeMode == ThemeMode.AMOLED) Color(0xFF0A0A0A) else dynamicScheme.surface
        val card = if (config.themeMode == ThemeMode.AMOLED) Color(0xFF121212) else dynamicScheme.surfaceVariant
        return dynamicScheme.copy(background = bg, surface = surf) to card
    }

    val primary = resolveSlotEffectiveColor(ThemeColorSlot.PRIMARY, config, isDark)
    val secondary = resolveSlotEffectiveColor(ThemeColorSlot.SECONDARY, config, isDark)
    val tertiary = resolveSlotEffectiveColor(ThemeColorSlot.TERTIARY, config, isDark)
    val background = resolveSlotEffectiveColor(ThemeColorSlot.BACKGROUND, config, isDark)
    val surface = resolveSlotEffectiveColor(ThemeColorSlot.SURFACE, config, isDark)
    val card = resolveSlotEffectiveColor(ThemeColorSlot.CARD, config, isDark)
    val onBackground = resolveSlotEffectiveColor(ThemeColorSlot.TEXT, config, isDark)
    val onSurfaceVariant = resolveSlotEffectiveColor(ThemeColorSlot.SUB_TEXT, config, isDark)
    val outline = resolveSlotEffectiveColor(ThemeColorSlot.OUTLINE, config, isDark)

    val onPrimary = if (config.autoContrastOnAccent) bestOnColor(primary) else Color.White
    val onSecondary = if (config.autoContrastOnAccent) bestOnColor(secondary) else Color.White
    val onTertiary = if (config.autoContrastOnAccent) bestOnColor(tertiary) else Color.White

    val primaryContainer = blendColors(primary, background, if (isDark) 0.68f else 0.80f)
    val secondaryContainer = blendColors(secondary, background, if (isDark) 0.68f else 0.82f)
    val tertiaryContainer = blendColors(tertiary, background, if (isDark) 0.68f else 0.82f)
    val surfaceVariant = blendColors(card, onBackground, if (isDark) 0.08f else 0.05f)
    val outlineVariant = blendColors(outline, background, 0.45f)

    val scheme = if (isDark) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = bestOnColor(primaryContainer),
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = bestOnColor(secondaryContainer),
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = bestOnColor(tertiaryContainer),
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onBackground,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = blendColors(background, Color.Black, 0.2f),
            surfaceContainerLow = blendColors(background, surface, 0.5f),
            surfaceContainer = surface,
            surfaceContainerHigh = card,
            surfaceContainerHighest = surfaceVariant,
            outline = outline,
            outlineVariant = outlineVariant
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = bestOnColor(primaryContainer),
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = bestOnColor(secondaryContainer),
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = bestOnColor(tertiaryContainer),
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onBackground,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            surfaceContainerLowest = surface,
            surfaceContainerLow = blendColors(background, surface, 0.5f),
            surfaceContainer = surfaceVariant,
            surfaceContainerHigh = blendColors(surfaceVariant, onBackground, 0.03f),
            surfaceContainerHighest = blendColors(surfaceVariant, onBackground, 0.06f),
            outline = outline,
            outlineVariant = outlineVariant
        )
    }
    return scheme to card
}

@Composable
fun PxViewTheme(
    themeConfig: ThemeConfig = ThemeConfig(),
    content: @Composable () -> Unit
) {
    val systemDark = isSystemInDarkTheme()
    val effectiveDark = when (themeConfig.themeMode) {
        ThemeMode.SYSTEM -> systemDark
        ThemeMode.LIGHT -> false
        ThemeMode.DARK, ThemeMode.AMOLED -> true
    }

    val context = LocalContext.current
    val dynamicScheme = if (themeConfig.useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        if (effectiveDark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        null
    }

    val (colorScheme, cardColor) = remember(themeConfig, effectiveDark, dynamicScheme) {
        buildPxColorScheme(themeConfig, effectiveDark, dynamicScheme)
    }

    val shapes = remember(themeConfig.cardCornerRadiusDp) {
        val r = themeConfig.cardCornerRadiusDp.dp
        Shapes(
            extraSmall = RoundedCornerShape((r * 0.33f).coerceAtLeast(2.dp)),
            small = RoundedCornerShape((r * 0.66f).coerceAtLeast(2.dp)),
            medium = RoundedCornerShape(r),
            large = RoundedCornerShape((r + 4.dp).coerceAtMost(28.dp)),
            extraLarge = RoundedCornerShape((r + 8.dp).coerceAtMost(32.dp))
        )
    }

    // Sync reactive brand accent tokens so all screens update seamlessly
    SideEffect {
        if (PixivBlue != colorScheme.primary) PixivBlue = colorScheme.primary
        if (PixivBlueLight != colorScheme.primaryContainer) PixivBlueLight = colorScheme.primaryContainer
        if (PixivCyan != colorScheme.secondary) PixivCyan = colorScheme.secondary
        if (PixivPink != colorScheme.tertiary) PixivPink = colorScheme.tertiary
        if (PixivPinkLight != colorScheme.tertiaryContainer) PixivPinkLight = colorScheme.tertiaryContainer
    }

    // Keep system status/nav bar icon colors readable against ANY custom background luminance!
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val useDarkIcons = relativeLuminance(colorScheme.background) > 0.5
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = useDarkIcons
                isAppearanceLightNavigationBars = useDarkIcons
            }
        }
    }

    val baseDensity = LocalDensity.current
    val scaledDensity = remember(baseDensity, themeConfig.uiFontScale) {
        Density(
            density = baseDensity.density,
            fontScale = (baseDensity.fontScale * themeConfig.uiFontScale).coerceIn(0.75f, 1.5f)
        )
    }

    val extras = remember(themeConfig, effectiveDark, cardColor) {
        PxThemeExtras(
            config = themeConfig,
            isDark = effectiveDark,
            cardCornerRadius = themeConfig.cardCornerRadiusDp.dp,
            gridSpacing = themeConfig.gridSpacingDp.dp,
            cardContainerColor = cardColor
        )
    }

    CompositionLocalProvider(
        LocalPxThemeExtras provides extras,
        LocalDensity provides scaledDensity
    ) {
        MaterialTheme(
            colorScheme = colorScheme,
            shapes = shapes,
            typography = Typography,
            content = content
        )
    }
}
