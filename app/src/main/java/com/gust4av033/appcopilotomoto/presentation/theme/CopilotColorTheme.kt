package com.gust4av033.appcopilotomoto.presentation.theme

import android.content.Context
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import com.gust4av033.appcopilotomoto.R

enum class CopilotColorTheme(val labelRes: Int, val swatch: Color) {
    NEUTRAL(R.string.theme_neutral, Color(0xFF807569)),
    GREEN(R.string.theme_green, Color(0xFF32855E)),
    BLUE(R.string.theme_blue, Color(CopilotPalette.Electric)),
    ORANGE(R.string.theme_orange, Color(0xFFC86E35)),
    RED(R.string.theme_red, Color(0xFFC25060)),
    GRAY(R.string.theme_gray, Color(0xFF727D8C));

    internal val actionColors: List<Color>
        get() = if (this == BLUE) listOf(Glass.primaryTop, Glass.primaryBottom)
        else listOf(lerp(swatch, Color.Black, .32f), lerp(swatch, Color.Black, .51f))

    internal fun backdrop(dark: Boolean): Color = when {
        this == BLUE -> if (dark) StormGlass.NightBackdrop else StormGlass.DayBackdrop
        dark -> lerp(Color(0xFF080B12), swatch, .09f)
        else -> lerp(Color(0xFFF7F7F7), swatch, .11f)
    }

    internal fun glows(dark: Boolean): List<Color> = if (this == BLUE) {
        if (dark) StormGlass.NightGlows else StormGlass.DayGlows
    } else if (dark) {
        listOf(swatch, lerp(swatch, Color.Black, .56f), lerp(swatch, Color.White, .16f))
    } else {
        listOf(lerp(swatch, Color.White, .40f), lerp(swatch, Color.White, .68f), swatch)
    }

    internal fun tint(dark: Boolean): Color = when {
        this == BLUE -> if (dark) StormGlass.NightTint else StormGlass.DayTint
        dark -> lerp(Color(0xFF171B23), swatch, .11f)
        else -> lerp(Color.White, swatch, .10f)
    }

    internal fun scheme(dark: Boolean): ColorScheme {
        val base = if (dark) NightColors else DayColors
        if (this == BLUE) return base
        val ink = if (dark) Color(0xFFF7F5F4) else Color(0xFF191C22)
        val mute = if (dark) Color(0xFFD3D0D5) else Color(0xFF454650)
        val action = if (dark) lerp(swatch, Color.White, .56f) else actionColors.last()
        val container = lerp(tint(dark), swatch, if (dark) .22f else .32f)
        return base.copy(
            primary = action, onPrimary = if (dark) Color(0xFF111216) else Color.White,
            primaryContainer = container, onPrimaryContainer = ink,
            secondary = action, onSecondary = if (dark) Color(0xFF111216) else Color.White,
            secondaryContainer = container, onSecondaryContainer = ink,
            tertiary = action, onTertiary = if (dark) Color(0xFF111216) else Color.White,
            tertiaryContainer = container, onTertiaryContainer = ink,
            background = backdrop(dark), onBackground = ink, surface = tint(dark), onSurface = ink,
            surfaceVariant = container, onSurfaceVariant = mute,
            outline = if (dark) Color(0xFFAAA8AF) else Color(0xFF6C6D76),
            outlineVariant = lerp(container, ink, .22f),
            surfaceContainer = tint(dark), surfaceContainerHigh = container,
            surfaceContainerLow = backdrop(dark), surfaceContainerHighest = container,
            surfaceContainerLowest = backdrop(dark), surfaceTint = action
        )
    }

    companion object {
        private const val SETTINGS = "ui_settings"
        private const val KEY = "copilot_color_theme"

        internal fun parse(value: String?): CopilotColorTheme = entries.firstOrNull { it.name == value } ?: NEUTRAL

        internal fun read(context: Context): CopilotColorTheme =
            parse(context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).getString(KEY, null))

        internal fun save(context: Context, theme: CopilotColorTheme) {
            context.getSharedPreferences(SETTINGS, Context.MODE_PRIVATE).edit().putString(KEY, theme.name).apply()
        }
    }
}
