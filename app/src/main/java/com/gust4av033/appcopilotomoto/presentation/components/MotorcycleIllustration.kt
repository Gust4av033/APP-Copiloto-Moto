package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import com.gust4av033.appcopilotomoto.MotorcycleAppearance
import com.gust4av033.appcopilotomoto.MotorcycleArtworks
import com.gust4av033.appcopilotomoto.MotorcycleCatalog
import com.gust4av033.appcopilotomoto.MotorcycleStyle
import com.gust4av033.appcopilotomoto.MotorcycleSvgArtworks
import com.gust4av033.appcopilotomoto.R

/**
 * Entrada pública estable para la ficha y el editor de Mi Moto.
 * Both hero and editor use this resolver. Saved style never changes a referenced model's outline.
 * Resuelve el ID con [MotorcycleArtworks.find] (IDs canónicos + alias legado); sin arte -> fallback explícito.
 */
@Composable
fun MotorcycleIllustration(appearance: MotorcycleAppearance, modifier: Modifier = Modifier, catalogId: String? = null) {
    val art = MotorcycleArtworks.find(catalogId)
    val svg = MotorcycleSvgArtworks.find(catalogId)
    val entry = MotorcycleCatalog.find(catalogId)
    // Arte original vs texto de aproximación: `motorcycle_art_pending` (fallback) vs `motorcycle_art_partial`.
    val hasArt = art != null || svg != null
    Column(modifier) {
        if (svg != null) {
            // SVG aprobado: mismo recurso y misma resolución por ID en ficha y editor; no deforma estilo guardado.
            SvgMotorcycleIllustration(
                appearance = appearance,
                svg = svg,
                model = entry?.model.orEmpty(),
                modifier = Modifier.fillMaxWidth()
            )
        } else if (art == null) {
            GenericMotorcycleIllustration(
                if (catalogId == null) appearance else appearance.copy(style = MotorcycleStyle.COMMUTER),
                Modifier.fillMaxWidth().testTag("motorcycle_art_fallback")
            )
        } else {
            ReferencedMotorcycleIllustration(
                appearance = appearance,
                art = art,
                model = entry?.model.orEmpty()
            )
        }
        Text(
            stringResource(if (hasArt) R.string.motorcycle_art_partial else R.string.motorcycle_art_pending),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
