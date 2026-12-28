package com.example.data.model

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import org.json.JSONObject
import kotlin.math.abs
import kotlin.math.pow
import kotlin.random.Random

enum class ThemeMode(val label: String, val subtitle: String) {
    SYSTEM("システム連動", "端末の設定に合わせる"),
    LIGHT("ライト", "明るい背景"),
    DARK("ダーク", "落ち着いたダーク"),
    AMOLED("有機EL黒", "完全な黒 #000000")
}

enum class ThemeColorSlot(
    val label: String,
    val description: String,
    val key: String
) {
    PRIMARY("メイン・アクセント", "ボタン・選択中タブ・ロゴ", "primaryColor"),
    SECONDARY("サブアクセント", "情報バッジ・補助アイコン", "secondaryColor"),
    TERTIARY("強調・ブックマーク", "いいね・ハート・注目バッジ", "tertiaryColor"),
    BACKGROUND("背景色", "画面全体のベース背景", "backgroundColor"),
    SURFACE("バー・ヘッダー面", "ナビバー・ダイアログ面", "surfaceColor"),
    CARD("カード面", "設定カード・作品カード背景", "cardColor"),
    TEXT("本文文字色", "タイトル・主要な文字", "textColor"),
    SUB_TEXT("補助文字色", "作者名・説明文・補足", "subTextColor"),
    OUTLINE("枠線・区切り線", "カード枠・区切りライン", "outlineColor")
}

data class ThemePreset(
    val id: String,
    val name: String,
    val primaryLight: Long,
    val primaryDark: Long,
    val secondaryLight: Long,
    val secondaryDark: Long,
    val tertiary: Long,
    val backgroundLight: Long = 0xFFF8FAFC,
    val backgroundDark: Long = 0xFF0C101A,
    val surfaceLight: Long = 0xFFFFFFFF,
    val surfaceDark: Long = 0xFF131A29,
    val cardLight: Long = 0xFFFFFFFF,
    val cardDark: Long = 0xFF182236
)

object ThemePresets {
    val ALL: List<ThemePreset> = listOf(
        ThemePreset(
            id = "pixiv_blue",
            name = "Pixivブルー",
            primaryLight = 0xFF0096FA,
            primaryDark = 0xFF4DB5FF,
            secondaryLight = 0xFF007B8A,
            secondaryDark = 0xFF00D2FF,
            tertiary = 0xFFFF4081
        ),
        ThemePreset(
            id = "sakura",
            name = "サクラピンク",
            primaryLight = 0xFFE91E63,
            primaryDark = 0xFFFF79A8,
            secondaryLight = 0xFFAB47BC,
            secondaryDark = 0xFFD68FFF,
            tertiary = 0xFFFF8F00,
            backgroundLight = 0xFFFFF6F9,
            backgroundDark = 0xFF180D14,
            surfaceLight = 0xFFFFFFFF,
            surfaceDark = 0xFF24131E,
            cardLight = 0xFFFFFBFC,
            cardDark = 0xFF2E1826
        ),
        ThemePreset(
            id = "emerald",
            name = "エメラルド森",
            primaryLight = 0xFF00897B,
            primaryDark = 0xFF4DB6AC,
            secondaryLight = 0xFF2E7D32,
            secondaryDark = 0xFF81C784,
            tertiary = 0xFFFF7043,
            backgroundLight = 0xFFF3FBF8,
            backgroundDark = 0xFF0A1614,
            surfaceLight = 0xFFFFFFFF,
            surfaceDark = 0xFF10211E,
            cardLight = 0xFFFAFFFD,
            cardDark = 0xFF162C28
        ),
        ThemePreset(
            id = "sunset",
            name = "アンバー夕日",
            primaryLight = 0xFFEF6C00,
            primaryDark = 0xFFFFB74D,
            secondaryLight = 0xFFD84315,
            secondaryDark = 0xFFFF8A65,
            tertiary = 0xFFE91E63,
            backgroundLight = 0xFFFFF8F2,
            backgroundDark = 0xFF19110A,
            surfaceLight = 0xFFFFFFFF,
            surfaceDark = 0xFF261A10,
            cardLight = 0xFFFFFCF8,
            cardDark = 0xFF312114
        ),
        ThemePreset(
            id = "lavender",
            name = "ラベンダー夜",
            primaryLight = 0xFF6A4C93,
            primaryDark = 0xFFB39DDB,
            secondaryLight = 0xFF5C6BC0,
            secondaryDark = 0xFF9FA8DA,
            tertiary = 0xFFFF6F91,
            backgroundLight = 0xFFF7F5FC,
            backgroundDark = 0xFF120F1D,
            surfaceLight = 0xFFFFFFFF,
            surfaceDark = 0xFF1B172A,
            cardLight = 0xFFFCFBFF,
            cardDark = 0xFF241F36
        ),
        ThemePreset(
            id = "crimson",
            name = "クリムゾン",
            primaryLight = 0xFFD32F2F,
            primaryDark = 0xFFFF6E6E,
            secondaryLight = 0xFFC2185B,
            secondaryDark = 0xFFF48FB1,
            tertiary = 0xFFFFB300,
            backgroundLight = 0xFFFFF6F6,
            backgroundDark = 0xFF180C0E,
            surfaceLight = 0xFFFFFFFF,
            surfaceDark = 0xFF241215,
            cardLight = 0xFFFFFAFA,
            cardDark = 0xFF2E171B
        ),
        ThemePreset(
            id = "aurora",
            name = "オーロラミント",
            primaryLight = 0xFF00ACC1,
            primaryDark = 0xFF4DD0E1,
            secondaryLight = 0xFF7E57C2,
            secondaryDark = 0xFFB388FF,
            tertiary = 0xFFFF4081,
            backgroundLight = 0xFFF1FCFD,
            backgroundDark = 0xFF08141B,
            surfaceLight = 0xFFFFFFFF,
            surfaceDark = 0xFF0F202A,
            cardLight = 0xFFF9FEFF,
            cardDark = 0xFF142A36
        ),
        ThemePreset(
            id = "indigo",
            name = "ミッドナイト藍",
            primaryLight = 0xFF3949AB,
            primaryDark = 0xFF8C9EFF,
            secondaryLight = 0xFF0288D1,
            secondaryDark = 0xFF4FC3F7,
            tertiary = 0xFFFFD54F,
            backgroundLight = 0xFFF4F6FC,
            backgroundDark = 0xFF0A0E1C,
            surfaceLight = 0xFFFFFFFF,
            surfaceDark = 0xFF12182D,
            cardLight = 0xFFFBFCFF,
            cardDark = 0xFF19213B
        ),
        ThemePreset(
            id = "matcha",
            name = "和モダン抹茶",
            primaryLight = 0xFF558B2F,
            primaryDark = 0xFFAED581,
            secondaryLight = 0xFF8D6E63,
            secondaryDark = 0xFFD7CCC8,
            tertiary = 0xFFD84315,
            backgroundLight = 0xFFF7F8F0,
            backgroundDark = 0xFF11150C,
            surfaceLight = 0xFFFFFFFF,
            surfaceDark = 0xFF1A2013,
            cardLight = 0xFFFCFDFA,
            cardDark = 0xFF222A19
        ),
        ThemePreset(
            id = "monochrome",
            name = "モノクロ極簡",
            primaryLight = 0xFF212121,
            primaryDark = 0xFFE5E7EB,
            secondaryLight = 0xFF616161,
            secondaryDark = 0xFF9CA3AF,
            tertiary = 0xFFEF4444,
            backgroundLight = 0xFFFAFAFA,
            backgroundDark = 0xFF101010,
            surfaceLight = 0xFFFFFFFF,
            surfaceDark = 0xFF181818,
            cardLight = 0xFFFFFFFF,
            cardDark = 0xFF202020
        )
    )

    fun byId(id: String): ThemePreset = ALL.find { it.id == id } ?: ALL.first()
}

data class ThemeConfig(
    val themeMode: ThemeMode = ThemeMode.SYSTEM,
    val useDynamicColor: Boolean = false,
    val presetId: String = "pixiv_blue",
    // Custom ARGB hex overrides (0L = follow active preset / auto)
    val primaryColor: Long = 0L,
    val secondaryColor: Long = 0L,
    val tertiaryColor: Long = 0L,
    val backgroundColor: Long = 0L,
    val surfaceColor: Long = 0L,
    val cardColor: Long = 0L,
    val textColor: Long = 0L,
    val subTextColor: Long = 0L,
    val outlineColor: Long = 0L,
    // Extra layout & visual fine-tuning
    val cardCornerRadiusDp: Int = 12,
    val gridSpacingDp: Int = 10,
    val uiFontScale: Float = 1.0f,
    val highContrastText: Boolean = false,
    val autoContrastOnAccent: Boolean = true
) {
    val activePreset: ThemePreset
        get() = ThemePresets.byId(presetId)

    val hasCustomOverrides: Boolean
        get() = listOf(
            primaryColor, secondaryColor, tertiaryColor,
            backgroundColor, surfaceColor, cardColor,
            textColor, subTextColor, outlineColor
        ).any { it != 0L }

    fun getSlotOverride(slot: ThemeColorSlot): Long = when (slot) {
        ThemeColorSlot.PRIMARY -> primaryColor
        ThemeColorSlot.SECONDARY -> secondaryColor
        ThemeColorSlot.TERTIARY -> tertiaryColor
        ThemeColorSlot.BACKGROUND -> backgroundColor
        ThemeColorSlot.SURFACE -> surfaceColor
        ThemeColorSlot.CARD -> cardColor
        ThemeColorSlot.TEXT -> textColor
        ThemeColorSlot.SUB_TEXT -> subTextColor
        ThemeColorSlot.OUTLINE -> outlineColor
    }

    fun withSlotOverride(slot: ThemeColorSlot, argb: Long): ThemeConfig = when (slot) {
        ThemeColorSlot.PRIMARY -> copy(primaryColor = argb, useDynamicColor = false)
        ThemeColorSlot.SECONDARY -> copy(secondaryColor = argb, useDynamicColor = false)
        ThemeColorSlot.TERTIARY -> copy(tertiaryColor = argb, useDynamicColor = false)
        ThemeColorSlot.BACKGROUND -> copy(backgroundColor = argb, useDynamicColor = false)
        ThemeColorSlot.SURFACE -> copy(surfaceColor = argb, useDynamicColor = false)
        ThemeColorSlot.CARD -> copy(cardColor = argb, useDynamicColor = false)
        ThemeColorSlot.TEXT -> copy(textColor = argb, useDynamicColor = false)
        ThemeColorSlot.SUB_TEXT -> copy(subTextColor = argb, useDynamicColor = false)
        ThemeColorSlot.OUTLINE -> copy(outlineColor = argb, useDynamicColor = false)
    }

    fun applyPreset(preset: ThemePreset): ThemeConfig = copy(
        presetId = preset.id,
        useDynamicColor = false,
        primaryColor = 0L,
        secondaryColor = 0L,
        tertiaryColor = 0L,
        backgroundColor = 0L,
        surfaceColor = 0L,
        cardColor = 0L,
        textColor = 0L,
        subTextColor = 0L,
        outlineColor = 0L
    )

    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("themeMode", themeMode.name)
        put("useDynamicColor", useDynamicColor)
        put("presetId", presetId)
        put("primaryColor", primaryColor)
        put("secondaryColor", secondaryColor)
        put("tertiaryColor", tertiaryColor)
        put("backgroundColor", backgroundColor)
        put("surfaceColor", surfaceColor)
        put("cardColor", cardColor)
        put("textColor", textColor)
        put("subTextColor", subTextColor)
        put("outlineColor", outlineColor)
        put("cardCornerRadiusDp", cardCornerRadiusDp)
        put("gridSpacingDp", gridSpacingDp)
        put("uiFontScale", uiFontScale.toDouble())
        put("highContrastText", highContrastText)
        put("autoContrastOnAccent", autoContrastOnAccent)
    }

    fun toShareCode(): String = "PXTHEME:${toJsonObject()}"

    companion object {
        fun fromJsonObject(json: JSONObject, fallback: ThemeConfig = ThemeConfig()): ThemeConfig {
            val mode = runCatching {
                ThemeMode.valueOf(json.optString("themeMode", fallback.themeMode.name))
            }.getOrDefault(fallback.themeMode)
            return ThemeConfig(
                themeMode = mode,
                useDynamicColor = json.optBoolean("useDynamicColor", fallback.useDynamicColor),
                presetId = json.optString("presetId", fallback.presetId),
                primaryColor = json.optLong("primaryColor", 0L),
                secondaryColor = json.optLong("secondaryColor", 0L),
                tertiaryColor = json.optLong("tertiaryColor", 0L),
                backgroundColor = json.optLong("backgroundColor", 0L),
                surfaceColor = json.optLong("surfaceColor", 0L),
                cardColor = json.optLong("cardColor", 0L),
                textColor = json.optLong("textColor", 0L),
                subTextColor = json.optLong("subTextColor", 0L),
                outlineColor = json.optLong("outlineColor", 0L),
                cardCornerRadiusDp = json.optInt("cardCornerRadiusDp", fallback.cardCornerRadiusDp).coerceIn(0, 24),
                gridSpacingDp = json.optInt("gridSpacingDp", fallback.gridSpacingDp).coerceIn(2, 18),
                uiFontScale = json.optDouble("uiFontScale", fallback.uiFontScale.toDouble()).toFloat().coerceIn(0.85f, 1.20f),
                highContrastText = json.optBoolean("highContrastText", fallback.highContrastText),
                autoContrastOnAccent = json.optBoolean("autoContrastOnAccent", fallback.autoContrastOnAccent)
            )
        }

        fun fromShareCode(raw: String): Result<ThemeConfig> = runCatching {
            val trimmed = raw.trim().removePrefix("PXTHEME:").trim()
            val json = JSONObject(trimmed)
            fromJsonObject(json)
        }

        fun generateHarmonizedPalette(current: ThemeConfig, isDark: Boolean): ThemeConfig {
            val rng = Random.Default
            val baseHue = rng.nextFloat() * 360f
            val harmonyOffset = listOf(35f, 145f, 180f, 215f).random(rng)
            val secondaryHue = (baseHue + harmonyOffset) % 360f
            val tertiaryHue = (baseHue + (if (rng.nextBoolean()) 310f else 55f)) % 360f

            val primary = hslToColor(baseHue, if (isDark) 0.72f else 0.78f, if (isDark) 0.68f else 0.45f)
            val secondary = hslToColor(secondaryHue, if (isDark) 0.62f else 0.68f, if (isDark) 0.65f else 0.42f)
            val tertiary = hslToColor(tertiaryHue, 0.80f, if (isDark) 0.68f else 0.52f)
            val bg = if (current.themeMode == ThemeMode.AMOLED) {
                Color(0xFF000000)
            } else {
                hslToColor(baseHue, if (isDark) 0.24f else 0.28f, if (isDark) 0.07f else 0.97f)
            }
            val surface = hslToColor(baseHue, if (isDark) 0.24f else 0.20f, if (isDark) 0.11f else 0.99f)
            val card = hslToColor(baseHue, if (isDark) 0.24f else 0.18f, if (isDark) 0.15f else 1.0f)

            return current.copy(
                presetId = "custom",
                useDynamicColor = false,
                primaryColor = primary.toOpaqueArgbLong(),
                secondaryColor = secondary.toOpaqueArgbLong(),
                tertiaryColor = tertiary.toOpaqueArgbLong(),
                backgroundColor = bg.toOpaqueArgbLong(),
                surfaceColor = surface.toOpaqueArgbLong(),
                cardColor = card.toOpaqueArgbLong(),
                textColor = 0L,
                subTextColor = 0L,
                outlineColor = 0L
            )
        }
    }
}

fun Color.toOpaqueArgbLong(): Long = (this.toArgb().toLong() and 0xFFFFFFFFL) or 0xFF000000L

fun Long.toComposeColor(): Color = Color((this or 0xFF000000L).toInt())

fun Color.toHexRgbString(): String {
    val argb = this.toArgb() and 0xFFFFFF
    return String.format("#%06X", argb)
}

fun parseHexColor(raw: String): Color? {
    val cleaned = raw.trim().removePrefix("#").uppercase()
    if (cleaned.length != 6 && cleaned.length != 8) return null
    val parsed = cleaned.toLongOrNull(16) ?: return null
    return if (cleaned.length == 6) {
        Color((0xFF000000L or parsed).toInt())
    } else {
        Color(parsed.toInt())
    }
}

fun relativeLuminance(color: Color): Double {
    fun channel(c: Float): Double {
        val d = c.toDouble()
        return if (d <= 0.03928) d / 12.92 else ((d + 0.055) / 1.055).pow(2.4)
    }
    return 0.2126 * channel(color.red) + 0.7152 * channel(color.green) + 0.0722 * channel(color.blue)
}

fun contrastRatio(a: Color, b: Color): Double {
    val l1 = relativeLuminance(a)
    val l2 = relativeLuminance(b)
    val lighter = maxOf(l1, l2)
    val darker = minOf(l1, l2)
    return (lighter + 0.05) / (darker + 0.05)
}

fun bestOnColor(background: Color): Color {
    val onWhite = contrastRatio(Color.White, background)
    val onDark = contrastRatio(Color(0xFF0F172A), background)
    return if (onWhite >= onDark) Color.White else Color(0xFF0F172A)
}

fun blendColors(a: Color, b: Color, ratio: Float): Color {
    val t = ratio.coerceIn(0f, 1f)
    return Color(
        red = a.red + (b.red - a.red) * t,
        green = a.green + (b.green - a.green) * t,
        blue = a.blue + (b.blue - a.blue) * t,
        alpha = a.alpha + (b.alpha - a.alpha) * t
    )
}

fun hslToColor(h: Float, s: Float, l: Float): Color {
    val hue = ((h % 360f) + 360f) % 360f
    val c = (1f - abs(2f * l - 1f)) * s
    val x = c * (1f - abs((hue / 60f) % 2f - 1f))
    val m = l - c / 2f
    val (r, g, b) = when {
        hue < 60f -> Triple(c, x, 0f)
        hue < 120f -> Triple(x, c, 0f)
        hue < 180f -> Triple(0f, c, x)
        hue < 240f -> Triple(0f, x, c)
        hue < 300f -> Triple(x, 0f, c)
        else -> Triple(c, 0f, x)
    }
    return Color(
        red = (r + m).coerceIn(0f, 1f),
        green = (g + m).coerceIn(0f, 1f),
        blue = (b + m).coerceIn(0f, 1f),
        alpha = 1f
    )
}
