package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.vector.PathParser
import com.gust4av033.appcopilotomoto.MotorcyclePaint
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotPalette
import com.gust4av033.appcopilotomoto.presentation.theme.Glass

/** Pintura del usuario -> color Compose. Compartido por hero, editor y selector; no cambia la geometría. */
fun MotorcyclePaint.color(): Color = when (this) {
    MotorcyclePaint.BLUE -> Color(CopilotPalette.Electric)
    MotorcyclePaint.CYAN -> Color(CopilotPalette.Lightning)
    MotorcyclePaint.RED -> Glass.motorcycleRed
    MotorcyclePaint.SILVER -> Glass.motorcycleMetal
    MotorcyclePaint.BLACK -> Glass.motorcycleRubber
}

internal fun String.toComposePath(): Path = PathParser().parsePathString(this).toPath()

internal fun String?.toOptionalComposePath(): Path? =
    this?.takeIf { it.isNotBlank() }?.toComposePath()
