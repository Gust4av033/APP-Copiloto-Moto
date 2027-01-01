@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.BuildConfig
import com.gust4av033.appcopilotomoto.MotorcycleCatalog
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.MotorcycleIllustration
import com.gust4av033.appcopilotomoto.presentation.components.Motorcycle3dDialog
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.theme.Glass

/** Hero y resumen de la moto: badge de origen, foto opcional o misma ilustración que el editor, KPIs. */

@Composable
internal fun MotorcycleHero(state: CopilotUiState, editable: Boolean, customize: () -> Unit) {
    val profile = state.motorcycle.data.profile ?: return
    val entry = MotorcycleCatalog.find(profile.catalogId)
    val supports3d = BuildConfig.BUILD_TYPE == "fieldTest" && entry?.id == "hero_ignitor125"
    var preview3d by remember(profile.id, editable) { mutableStateOf(false) }
    MotoPanel(strong = true) {
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Surface(shape = CircleShape, color = Glass.iconTint()) {
                Text(if (entry == null) stringResource(R.string.motorcycle_manual_badge) else
                    stringResource(R.string.motorcycle_catalog_badge, listOfNotNull(
                        MotorcycleCatalog.brandForEntry(entry)?.name, entry.market, entry.sourceYear).joinToString(" · ")),
                    Modifier.padding(horizontal = 12.dp, vertical = 8.dp), style = MaterialTheme.typography.labelSmall)
            }
            entry?.sourceUrl?.let { SourceLink(it) }
        }
        Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(entry?.model ?: profile.model.ifBlank { profile.name },
                style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Text(stringResource(R.string.motorcycle_nickname, profile.name), color = Glass.accent(),
                style = MaterialTheme.typography.titleMedium)
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (profile.appearance.usePhoto && state.motorcycle.photo != null) {
                    Image(state.motorcycle.photo, stringResource(R.string.motorcycle_photo_description),
                        Modifier.fillMaxWidth().heightIn(max = Glass.motorcyclePhotoHeight)
                            .clip(RoundedCornerShape(Glass.controlRadius)), contentScale = ContentScale.Fit)
                } else MotorcycleIllustration(profile.appearance, Modifier.fillMaxWidth(), profile.catalogId)
        }
        if (supports3d) ActionButton(stringResource(R.string.moto_3d_open), enabled = editable,
            iconRes = R.drawable.ic_motorcycle, onClick = { preview3d = true })
        ActionButton(stringResource(R.string.motorcycle_customize_visual), enabled = editable,
            iconRes = R.drawable.ic_motorcycle, onClick = customize)
    }
    if (supports3d && editable && preview3d) Motorcycle3dDialog(profile.appearance) { preview3d = false }
}

@Composable
internal fun MotoKpi(title: String, value: String, modifier: Modifier, onClick: () -> Unit) {
    MotoPanel(modifier.clickable(role = Role.Button, onClick = onClick)) {
        Text(title, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
    }
}
