package com.gust4av033.appcopilotomoto

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.graphics.luminance
import com.gust4av033.appcopilotomoto.presentation.theme.DayColors
import com.gust4av033.appcopilotomoto.presentation.theme.NightColors
import com.gust4av033.appcopilotomoto.presentation.theme.StormGlass
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotColorTheme
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsContrastTest {
    private fun ratio(a:Color,b:Color):Double {
        val x=a.luminance().toDouble();val y=b.luminance().toDouble()
        return (maxOf(x,y)+0.05)/(minOf(x,y)+0.05)
    }
    @Test fun movingHudNumbersExceedSevenToOneOverAnyMap() {
        assertTrue(Glass.rideSurfaceAlpha >= .85f)
        for (background in listOf(Color.White, Color.Black, DayColors.surface, NightColors.surface)) {
            val surface = Glass.rideSurface.copy(alpha = Glass.rideSurfaceAlpha).compositeOver(background)
            assertTrue(ratio(Glass.rideInk, surface) >= 7.0)
            assertTrue(ratio(Glass.rideMuted, surface) >= 4.5)
            assertTrue(ratio(Glass.rideWarning, surface) >= 4.5)
        }
    }

    @Test fun everyPaletteKeepsTextReadableInLightAndDark() {
        assertTrue(CopilotColorTheme.parse(null) == CopilotColorTheme.NEUTRAL)
        assertTrue(CopilotColorTheme.parse("unknown") == CopilotColorTheme.NEUTRAL)
        for (theme in CopilotColorTheme.entries) {
            theme.actionColors.forEach { assertTrue(theme.name, ratio(Color.White, it) >= 4.5) }
            for (dark in listOf(false, true)) {
                val colors = theme.scheme(dark)
                val backdrop = theme.glows(dark).fold(theme.backdrop(dark)) { base, glow ->
                    glow.copy(alpha = StormGlass.GlowAlpha).compositeOver(base)
                }
                val alpha = if (dark) StormGlass.NightStrongAlpha else StormGlass.DayStrongAlpha
                val glass = theme.tint(dark).copy(alpha = alpha).compositeOver(backdrop)
                assertTrue(theme.name, ratio(colors.onSurface, glass) >= 4.5)
                assertTrue(theme.name, ratio(colors.onSurfaceVariant, glass) >= 4.5)
                assertTrue(theme.name, ratio(colors.onPrimary, colors.primary) >= 4.5)
                assertTrue(theme.name, ratio(colors.onPrimaryContainer, colors.primaryContainer) >= 4.5)
            }
        }
    }
    @Test fun dayTextIsReadableOverGlassAndButtonSurfaces() {
        val c=DayColors;val glass=StormGlass.DayTint.copy(alpha=StormGlass.DayAlpha).compositeOver(c.background)
        assertTrue(ratio(c.onSurface,glass)>=4.5);assertTrue(ratio(c.onSurfaceVariant,glass)>=4.5)
        assertTrue(ratio(c.onPrimary,c.primary)>=4.5)
        assertTrue(ratio(c.onSecondaryContainer,c.secondaryContainer.copy(alpha=.74f).compositeOver(glass))>=4.5)
    }
    @Test fun nightTextIsReadableOverGlassAndButtonSurfaces() {
        val c=NightColors;val glass=StormGlass.NightTint.copy(alpha=StormGlass.NightAlpha).compositeOver(c.background)
        assertTrue(ratio(c.onSurface,glass)>=4.5);assertTrue(ratio(c.onSurfaceVariant,glass)>=4.5)
        assertTrue(ratio(c.onPrimary,c.primary)>=4.5)
        assertTrue(ratio(c.onSecondaryContainer,c.secondaryContainer.copy(alpha=.74f).compositeOver(glass))>=4.5)
    }
    @Test fun intenseBlueActionsKeepWhiteLabelsReadable() {
        assertTrue(ratio(Color.White, StormGlass.DayAction)>=4.5)
        assertTrue(ratio(Color.White, StormGlass.NightAction)>=4.5)
        assertTrue(ratio(Color.White, Glass.primaryTop)>=4.5)
        assertTrue(ratio(Color.White, Glass.primaryBottom)>=4.5)
        assertTrue(ratio(Color.White, Glass.destructiveTop)>=4.5)
        assertTrue(ratio(Color.White, Glass.destructiveBottom)>=4.5)
    }
    @Test fun labelsRemainReadableOverMaximumCombinedGlowsAndReflections() {
        for (night in listOf(false,true)) {
            val c=if (night) NightColors else DayColors
            val glows=if (night) StormGlass.NightGlows else StormGlass.DayGlows
            val backdrop=glows.fold(c.background) { base,color -> color.copy(alpha=StormGlass.GlowAlpha).compositeOver(base) }
            val tint=if (night) StormGlass.NightTint else StormGlass.DayTint
            val alphas=if (night) listOf(StormGlass.NightAlpha,StormGlass.NightStrongAlpha) else listOf(StormGlass.DayAlpha,StormGlass.DayStrongAlpha)
            for (alpha in alphas) {
                val reflection = if (night) Glass.nightReflectionAlpha else Glass.dayReflectionAlpha
                val glass=Color(0xFF2F6BFF).copy(alpha=Glass.nightLowerReflectionAlpha).compositeOver(
                        Color.White.copy(alpha=reflection).compositeOver(tint.copy(alpha=alpha).compositeOver(backdrop)))
                assertTrue(ratio(c.onSurface,glass)>=4.5)
                assertTrue(ratio(c.onSurfaceVariant,glass)>=4.5)
                val button=c.secondaryContainer.copy(alpha=.66f).compositeOver(glass)
                assertTrue(ratio(c.onSecondaryContainer,button)>=4.5)
            }
        }
    }
}
