package com.sublite.app.ui.theme

import androidx.compose.foundation.BorderStroke
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.core.view.WindowCompat
import android.app.Activity
import com.sublite.app.model.CardStyleTheme
import org.json.JSONArray
import org.json.JSONObject

data class SubliteThemeDef(
    val id: String,
    val name: String,
    val isDark: Boolean,
    val primary: Color,
    val onPrimary: Color,
    val secondary: Color,
    val background: Color,
    val surface: Color,
    val surfaceVariant: Color,
    val onBackground: Color,
    val onSurface: Color,
    val onSurfaceVariant: Color,
    val defaultBorderColor: Color,
    val isCustom: Boolean = false
)

val LocalCardBorder = staticCompositionLocalOf<BorderStroke?> { null }
val LocalSubliteTheme = staticCompositionLocalOf { BuiltInThemes.first() }

/**
 * Easy-to-extend built-in theme definitions.
 * To add a new default theme, append a SubliteThemeDef entry to this list.
 */
val BuiltInThemes: List<SubliteThemeDef> = listOf(
    SubliteThemeDef(
        id = "slate_dark",
        name = "Slate Dark",
        isDark = true,
        primary = Color(0xFF6C9EFF),
        onPrimary = Color(0xFF0A1930),
        secondary = Color(0xFF8BE9FD),
        background = Color(0xFF101218),
        surface = Color(0xFF181B24),
        surfaceVariant = Color(0xFF222634),
        onBackground = Color(0xFFECEFF4),
        onSurface = Color(0xFFECEFF4),
        onSurfaceVariant = Color(0xFFA6B0C3),
        defaultBorderColor = Color(0xFF2E3446)
    ),
    SubliteThemeDef(
        id = "amoled_black",
        name = "AMOLED Black",
        isDark = true,
        primary = Color(0xFF7AA2F7),
        onPrimary = Color(0xFF000000),
        secondary = Color(0xFF7DCFFF),
        background = Color(0xFF000000),
        surface = Color(0xFF0C0C0F),
        surfaceVariant = Color(0xFF16161B),
        onBackground = Color(0xFFF2F4F8),
        onSurface = Color(0xFFF2F4F8),
        onSurfaceVariant = Color(0xFF9EA4B0),
        defaultBorderColor = Color(0xFF26262E)
    ),
    SubliteThemeDef(
        id = "amoled_blue",
        name = "AMOLED Blue",
        isDark = true,
        primary = Color(0xFF3B82F6),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF60A5FA),
        background = Color(0xFF000000),
        surface = Color(0xFF070D19),
        surfaceVariant = Color(0xFF0F1B33),
        onBackground = Color(0xFFEBF2FF),
        onSurface = Color(0xFFEBF2FF),
        onSurfaceVariant = Color(0xFF8DA6D1),
        defaultBorderColor = Color(0xFF1D3566)
    ),
    SubliteThemeDef(
        id = "monochrome",
        name = "Monochrome",
        isDark = true,
        primary = Color(0xFFFFFFFF),
        onPrimary = Color(0xFF000000),
        secondary = Color(0xFFD4D4D8),
        background = Color(0xFF09090B),
        surface = Color(0xFF141417),
        surfaceVariant = Color(0xFF202025),
        onBackground = Color(0xFFFAFAFA),
        onSurface = Color(0xFFFAFAFA),
        onSurfaceVariant = Color(0xFFA1A1AA),
        defaultBorderColor = Color(0xFF3F3F46)
    ),
    SubliteThemeDef(
        id = "light",
        name = "Light",
        isDark = false,
        primary = Color(0xFF2563EB),
        onPrimary = Color(0xFFFFFFFF),
        secondary = Color(0xFF0284C7),
        background = Color(0xFFF4F6FA),
        surface = Color(0xFFFFFFFF),
        surfaceVariant = Color(0xFFE9EDF5),
        onBackground = Color(0xFF111827),
        onSurface = Color(0xFF111827),
        onSurfaceVariant = Color(0xFF4B5563),
        defaultBorderColor = Color(0xFFD1D5DB)
    )
)

const val SAMPLE_CUSTOM_THEME_JSON = """{
  "name": "Cyber Violet",
  "isDark": true,
  "primary": "#A78BFA",
  "onPrimary": "#0F0A1A",
  "secondary": "#38BDF8",
  "background": "#07040F",
  "surface": "#120B21",
  "surfaceVariant": "#1E1336",
  "onBackground": "#F3E8FF",
  "onSurface": "#F3E8FF",
  "onSurfaceVariant": "#B9A5D6",
  "border": "#3B2667"
}"""

fun parseHexColorOrNull(raw: String): Color? {
    val clean = raw.trim().removePrefix("#").trim()
    val expanded = if (clean.length == 3) {
        buildString {
            for (ch in clean) {
                append(ch).append(ch)
            }
        }
    } else {
        clean
    }
    if (expanded.length != 6 && expanded.length != 8) return null
    val value = expanded.toLongOrNull(16) ?: return null
    val argb = if (expanded.length == 6) (0xFF000000L or value) else value
    return Color(argb.toInt())
}

fun parseCustomThemeJson(rawJson: String): Result<SubliteThemeDef> = runCatching {
    val trimmed = rawJson.trim()
    if (trimmed.isEmpty()) throw IllegalArgumentException("JSON boş olamaz")
    val obj = if (trimmed.startsWith("[")) {
        val arr = JSONArray(trimmed)
        arr.optJSONObject(0) ?: throw IllegalArgumentException("JSON dizisi içinde tema nesnesi bulunamadı")
    } else {
        JSONObject(trimmed)
    }
    val name = obj.optString("name").trim().ifEmpty {
        throw IllegalArgumentException("Missing 'name' field")
    }
    val explicitId = obj.optString("id", "").trim()
    val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifEmpty { "theme" }
    val id = explicitId.ifEmpty { "custom_${slug}_${(name.hashCode() and 0x7FFFFFFF).toString(16)}" }

    fun col(key: String, fallback: Color): Color {
        val v = obj.optString(key, "").trim()
        if (v.isEmpty()) return fallback
        return parseHexColorOrNull(v) ?: throw IllegalArgumentException("Invalid hex color for '$key': $v")
    }
    val isDark = obj.optBoolean("isDark", true)
    val base = if (isDark) BuiltInThemes.first() else BuiltInThemes.last()
    SubliteThemeDef(
        id = id,
        name = name,
        isDark = isDark,
        primary = col("primary", base.primary),
        onPrimary = col("onPrimary", base.onPrimary),
        secondary = col("secondary", base.secondary),
        background = col("background", base.background),
        surface = col("surface", base.surface),
        surfaceVariant = col("surfaceVariant", base.surfaceVariant),
        onBackground = col("onBackground", base.onBackground),
        onSurface = col("onSurface", base.onSurface),
        onSurfaceVariant = col("onSurfaceVariant", base.onSurfaceVariant),
        defaultBorderColor = col("border", base.defaultBorderColor),
        isCustom = true
    )
}

fun colorToHex(color: Color): String {
    val r = (color.red * 255f).toInt().coerceIn(0, 255)
    val g = (color.green * 255f).toInt().coerceIn(0, 255)
    val b = (color.blue * 255f).toInt().coerceIn(0, 255)
    return String.format(java.util.Locale.US, "#%02X%02X%02X", r, g, b)
}

fun loadCustomThemesFromJson(jsonStr: String): List<SubliteThemeDef> {
    if (jsonStr.isBlank()) return emptyList()
    return runCatching {
        val arr = JSONArray(jsonStr)
        val out = LinkedHashMap<String, SubliteThemeDef>()
        for (i in 0 until arr.length()) {
            val obj = arr.optJSONObject(i) ?: continue
            parseCustomThemeJson(obj.toString()).getOrNull()?.let { parsed ->
                val explicitId = obj.optString("id").trim().ifBlank { parsed.id }
                val safeTheme = parsed.copy(id = explicitId, isCustom = true)
                out[safeTheme.id] = safeTheme
            }
        }
        out.values.toList()
    }.getOrDefault(emptyList())
}

fun saveCustomThemesToJson(themes: List<SubliteThemeDef>): String {
    val arr = JSONArray()
    themes.distinctBy { it.id }.forEach { t ->
        arr.put(
            JSONObject().apply {
                put("id", t.id)
                put("name", t.name)
                put("isDark", t.isDark)
                put("primary", colorToHex(t.primary))
                put("onPrimary", colorToHex(t.onPrimary))
                put("secondary", colorToHex(t.secondary))
                put("background", colorToHex(t.background))
                put("surface", colorToHex(t.surface))
                put("surfaceVariant", colorToHex(t.surfaceVariant))
                put("onBackground", colorToHex(t.onBackground))
                put("onSurface", colorToHex(t.onSurface))
                put("onSurfaceVariant", colorToHex(t.onSurfaceVariant))
                put("border", colorToHex(t.defaultBorderColor))
            }
        )
    }
    return arr.toString()
}

fun resolveSubliteTheme(themeId: String, customThemesJson: String): SubliteThemeDef {
    val custom = loadCustomThemesFromJson(customThemesJson)
    return (BuiltInThemes + custom).distinctBy { it.id }.firstOrNull { it.id == themeId } ?: BuiltInThemes.first()
}

@Composable
fun SubLiteTheme(
    themeDef: SubliteThemeDef = BuiltInThemes.first(),
    borderWidthDp: Float = 1f,
    borderColorHex: String = "",
    accentColorHex: String = "",
    cardStyle: CardStyleTheme = CardStyleTheme.SOFT_ROUNDED,
    reducedMotion: Boolean = false,
    tabIndicatorColorHex: String = "",
    cardBorderAlpha: Float = 1.0f,
    tabIndicatorAlpha: Float = 0.24f,
    wavyAmplitudeDp: Float = 3.0f,
    wavyFrequency: Float = 5.0f,
    content: @Composable () -> Unit
) {
    val clampedBorderAlpha = cardBorderAlpha.coerceIn(0.05f, 1.0f)
    val clampedIndicatorAlpha = tabIndicatorAlpha.coerceIn(0.05f, 0.75f)
    val clampedWaveAmp = wavyAmplitudeDp.coerceIn(1.0f, 6.0f)
    val clampedWaveFreq = wavyFrequency.coerceIn(2.0f, 8.0f)
    val baseBorderColor = parseHexColorOrNull(borderColorHex) ?: themeDef.defaultBorderColor
    val resolvedBorderColor = baseBorderColor.copy(alpha = clampedBorderAlpha)
    val customAccent = parseHexColorOrNull(accentColorHex)
    val resolvedPrimary = customAccent ?: themeDef.primary
    val resolvedOnPrimary = if (customAccent != null) {
        val lum = 0.299f * customAccent.red + 0.587f * customAccent.green + 0.114f * customAccent.blue
        if (lum > 0.58f) Color(0xFF0A0A0C) else Color.White
    } else {
        themeDef.onPrimary
    }
    val clampedWidth = borderWidthDp.coerceIn(0f, 4f)
    val cardBorder = if (clampedWidth > 0.05f) BorderStroke(clampedWidth.dp, resolvedBorderColor) else null

    val scheme = if (themeDef.isDark) {
        darkColorScheme(
            primary = resolvedPrimary,
            onPrimary = resolvedOnPrimary,
            primaryContainer = themeDef.surfaceVariant,
            onPrimaryContainer = resolvedPrimary,
            secondary = themeDef.secondary,
            secondaryContainer = themeDef.surfaceVariant,
            onSecondaryContainer = themeDef.onSurface,
            background = themeDef.background,
            surface = themeDef.surface,
            surfaceVariant = themeDef.surfaceVariant,
            surfaceContainerLowest = themeDef.background,
            surfaceContainerLow = themeDef.surface,
            surfaceContainer = themeDef.surface,
            surfaceContainerHigh = themeDef.surfaceVariant,
            surfaceContainerHighest = themeDef.surfaceVariant,
            onBackground = themeDef.onBackground,
            onSurface = themeDef.onSurface,
            onSurfaceVariant = themeDef.onSurfaceVariant,
            outline = resolvedBorderColor,
            outlineVariant = resolvedBorderColor.copy(alpha = 0.7f)
        )
    } else {
        lightColorScheme(
            primary = resolvedPrimary,
            onPrimary = resolvedOnPrimary,
            primaryContainer = themeDef.surfaceVariant,
            onPrimaryContainer = resolvedPrimary,
            secondary = themeDef.secondary,
            secondaryContainer = themeDef.surfaceVariant,
            onSecondaryContainer = themeDef.onSurface,
            background = themeDef.background,
            surface = themeDef.surface,
            surfaceVariant = themeDef.surfaceVariant,
            surfaceContainerLowest = themeDef.surface,
            surfaceContainerLow = themeDef.surface,
            surfaceContainer = themeDef.surface,
            surfaceContainerHigh = themeDef.surfaceVariant,
            surfaceContainerHighest = themeDef.surfaceVariant,
            onBackground = themeDef.onBackground,
            onSurface = themeDef.onSurface,
            onSurfaceVariant = themeDef.onSurfaceVariant,
            outline = resolvedBorderColor,
            outlineVariant = resolvedBorderColor.copy(alpha = 0.7f)
        )
    }

    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !themeDef.isDark
            controller.isAppearanceLightNavigationBars = !themeDef.isDark
        }
    }

    val cardShape = shapeForCardStyle(cardStyle, compact = false, wavyAmplitudeDp = clampedWaveAmp, wavyFrequency = clampedWaveFreq)
    val themeShapes = shapesForCardStyle(cardStyle)
    val tabIndicatorColor = parseHexColorOrNull(tabIndicatorColorHex) ?: computeTabIndicatorColor(resolvedPrimary, themeDef.secondary, themeDef.isDark)

    CompositionLocalProvider(
        LocalSubliteTheme provides themeDef,
        LocalCardBorder provides cardBorder,
        LocalCardStyle provides cardStyle,
        LocalCardShape provides cardShape,
        LocalReducedMotion provides reducedMotion,
        LocalTabIndicatorColor provides tabIndicatorColor,
        LocalTabIndicatorAlpha provides clampedIndicatorAlpha,
        LocalCardBorderAlpha provides clampedBorderAlpha,
        LocalWavyAmplitude provides clampedWaveAmp,
        LocalWavyFrequency provides clampedWaveFreq
    ) {
        MaterialTheme(
            colorScheme = scheme,
            shapes = themeShapes,
            content = content
        )
    }
}
