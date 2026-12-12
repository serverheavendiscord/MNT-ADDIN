package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import com.example.data.SettingsRepository
import com.example.model.AccentPreset
import com.example.model.InfinityThemePreset

@Composable
fun GeForceInfinityTheme(
    themePreset: InfinityThemePreset = InfinityThemePreset.INFINITY_DARK,
    accentPreset: AccentPreset = AccentPreset.NVIDIA_GREEN,
    customAccentHex: String = "#76B900",
    content: @Composable () -> Unit,
) {
    val accentColor = Color(SettingsRepository.parseAccentColorLong(accentPreset, customAccentHex))
    val onAccent = if (accentColor.luminance() > 0.45f) Color(0xFF0A0D12) else Color.White

    val bg = Color(themePreset.backgroundHex)
    val surface = Color(themePreset.surfaceHex)
    val surfaceVariant = Color(themePreset.surfaceVariantHex)

    val colorScheme =
        darkColorScheme(
            primary = accentColor,
            onPrimary = onAccent,
            primaryContainer = accentColor.copy(alpha = 0.20f),
            onPrimaryContainer = accentColor,
            secondary = InfinityCyan,
            onSecondary = Color(0xFF06131A),
            background = bg,
            onBackground = InfinityTextPrimary,
            surface = surface,
            onSurface = InfinityTextPrimary,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = InfinityTextSecondary,
            outline = InfinityBorderSubtle,
            error = InfinityError,
            onError = Color.White,
        )

    MaterialTheme(
        colorScheme = colorScheme,
        typography = InfinityTypography,
        content = content,
    )
}
