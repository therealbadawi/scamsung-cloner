package com.creator54.dualapps.hybrid.ui.theme

import android.content.Context
import android.os.Build
import android.provider.Settings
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.core.graphics.ColorUtils
import org.json.JSONObject

enum class ThemeAccent(val label: String, val previewColor: Color) {
    DYNAMIC("System Dynamic", Color(0xFF6750A4)),
    VIOLET("Violet", Color(0xFF7C4DFF)),
    EMERALD("Emerald", Color(0xFF10B981)),
    AMBER("Amber", Color(0xFFF59E0B)),
    ROSE("Rose", Color(0xFFE11D48))
}

fun readSystemPaletteSeedColor(context: Context): Int? {
    return runCatching {
        val raw = Settings.Secure.getString(
            context.contentResolver,
            "theme_customization_overlay_packages"
        ) ?: return null
        val json = JSONObject(raw)
        val hex = json.optString("android.theme.customization.system_palette")
            .ifBlank { json.optString("android.theme.customization.accent_color") }
            .trim()
            .removePrefix("#")
        if (hex.length == 6 || hex.length == 8) {
            val parsed = hex.toLong(16).toInt()
            if (hex.length == 6) (0xFF000000.toInt() or parsed) else parsed
        } else {
            null
        }
    }.getOrNull()
}

private fun tonalColor(seedArgb: Int, targetLightness: Float, satScale: Float = 1f): Color {
    val hsl = FloatArray(3)
    ColorUtils.colorToHSL(seedArgb, hsl)
    hsl[1] = (hsl[1] * satScale).coerceIn(0.15f, 0.92f)
    hsl[2] = targetLightness.coerceIn(0.05f, 0.95f)
    return Color(ColorUtils.HSLToColor(hsl))
}

private fun buildDynamicSeedScheme(seedArgb: Int, darkTheme: Boolean): ColorScheme {
    return if (darkTheme) {
        val primary = tonalColor(seedArgb, 0.78f, 0.95f)
        val onPrimary = tonalColor(seedArgb, 0.16f, 0.85f)
        val container = tonalColor(seedArgb, 0.28f, 0.75f)
        val onContainer = tonalColor(seedArgb, 0.90f, 0.85f)
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = container,
            onPrimaryContainer = onContainer,
            secondaryContainer = container,
            onSecondaryContainer = onContainer,
            background = Color(0xFF111318),
            onBackground = Color(0xFFE2E2E6),
            surface = Color(0xFF181A20),
            onSurface = Color(0xFFE2E2E6),
            surfaceVariant = Color(0xFF252A34),
            onSurfaceVariant = Color(0xFFC4C6D0),
            outline = Color(0xFF44474F),
            outlineVariant = Color(0xFF2E3138)
        )
    } else {
        val primary = tonalColor(seedArgb, 0.42f, 0.95f)
        val container = tonalColor(seedArgb, 0.88f, 0.75f)
        val onContainer = tonalColor(seedArgb, 0.16f, 0.85f)
        lightColorScheme(
            primary = primary,
            onPrimary = Color.White,
            primaryContainer = container,
            onPrimaryContainer = onContainer,
            secondaryContainer = container,
            onSecondaryContainer = onContainer,
            background = Color(0xFFF8F9FA),
            onBackground = Color(0xFF1A1C1E),
            surface = Color(0xFFFFFFFF),
            onSurface = Color(0xFF1A1C1E),
            surfaceVariant = Color(0xFFE9EEF6),
            onSurfaceVariant = Color(0xFF44474E),
            outline = Color(0xFFC4C7C5),
            outlineVariant = Color(0xFFE1E3E1)
        )
    }
}

private fun buildLightScheme(accent: ThemeAccent): ColorScheme {
    val (primary, container, onContainer) = when (accent) {
        ThemeAccent.VIOLET, ThemeAccent.DYNAMIC -> Triple(
            Color(0xFF6750A4), Color(0xFFEADDFF), Color(0xFF21005D)
        )
        ThemeAccent.EMERALD -> Triple(
            Color(0xFF059669), Color(0xFFD1FAE5), Color(0xFF022C22)
        )
        ThemeAccent.AMBER -> Triple(
            Color(0xFFD97706), Color(0xFFFEF3C7), Color(0xFF451A03)
        )
        ThemeAccent.ROSE -> Triple(
            Color(0xFFE11D48), Color(0xFFFFE4E6), Color(0xFF4C0519)
        )
    }
    return lightColorScheme(
        primary = primary,
        onPrimary = Color.White,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        background = Color(0xFFF8F9FA),
        onBackground = Color(0xFF1A1C1E),
        surface = Color(0xFFFFFFFF),
        onSurface = Color(0xFF1A1C1E),
        surfaceVariant = Color(0xFFE9EEF6),
        onSurfaceVariant = Color(0xFF44474E),
        outline = Color(0xFFC4C7C5),
        outlineVariant = Color(0xFFE1E3E1)
    )
}

private fun buildDarkScheme(accent: ThemeAccent): ColorScheme {
    val (primary, onPrimary, container, onContainer) = when (accent) {
        ThemeAccent.VIOLET, ThemeAccent.DYNAMIC -> QuadColor(
            Color(0xFFD0BCFF), Color(0xFF381E72), Color(0xFF4F378B), Color(0xFFEADDFF)
        )
        ThemeAccent.EMERALD -> QuadColor(
            Color(0xFF6EE7B7), Color(0xFF022C22), Color(0xFF065F46), Color(0xFFD1FAE5)
        )
        ThemeAccent.AMBER -> QuadColor(
            Color(0xFFFCD34D), Color(0xFF451A03), Color(0xFF92400E), Color(0xFFFEF3C7)
        )
        ThemeAccent.ROSE -> QuadColor(
            Color(0xFFFDA4AF), Color(0xFF4C0519), Color(0xFF9F1239), Color(0xFFFFE4E6)
        )
    }
    return darkColorScheme(
        primary = primary,
        onPrimary = onPrimary,
        primaryContainer = container,
        onPrimaryContainer = onContainer,
        secondaryContainer = container,
        onSecondaryContainer = onContainer,
        background = Color(0xFF111318),
        onBackground = Color(0xFFE2E2E6),
        surface = Color(0xFF181A20),
        onSurface = Color(0xFFE2E2E6),
        surfaceVariant = Color(0xFF252A34),
        onSurfaceVariant = Color(0xFFC4C6D0),
        outline = Color(0xFF44474F),
        outlineVariant = Color(0xFF2E3138)
    )
}

private data class QuadColor(
    val primary: Color,
    val onPrimary: Color,
    val container: Color,
    val onContainer: Color
)

val ExpressiveShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(18.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun DualAppsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    accent: ThemeAccent = ThemeAccent.DYNAMIC,
    refreshTick: Int = 0,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    @Suppress("UNUSED_EXPRESSION")
    refreshTick
    val colorScheme = when {
        accent == ThemeAccent.DYNAMIC -> {
            val seed = readSystemPaletteSeedColor(context)
            when {
                seed != null -> buildDynamicSeedScheme(seed, darkTheme)
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
                    if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
                }
                darkTheme -> buildDarkScheme(accent)
                else -> buildLightScheme(accent)
            }
        }
        darkTheme -> buildDarkScheme(accent)
        else -> buildLightScheme(accent)
    }

    MaterialTheme(
        colorScheme = colorScheme,
        shapes = ExpressiveShapes,
        typography = DualAppsTypography,
        content = content
    )
}
