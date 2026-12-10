@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.MotorcycleCatalog
import com.gust4av033.appcopilotomoto.MotorcycleCatalogEntry
import com.gust4av033.appcopilotomoto.MotorcycleSpec
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.components.GlassIconButton
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors

/** Selector de catálogo. Búsqueda y marca son estado local; no toca catálogo/repositorio ni Compose inverso. */

@Composable
internal fun MotorcycleCatalogSheet(selected: String?, onDismiss: () -> Unit, onManual: () -> Unit,
    onSelect: (MotorcycleCatalogEntry) -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var brand by rememberSaveable { mutableStateOf<String?>(null) }
    val entries = remember(search, brand) { MotorcycleCatalog.search(search, brand) }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(Glass.cardRadius), dragHandle = null) {
        GlassPanel(shape = RoundedCornerShape(Glass.cardRadius)) {
            LazyColumn(Modifier.fillMaxWidth().imePadding().testTag("moto_catalog_content"), contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)) {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        GlassIconButton(R.drawable.ic_moto_back, stringResource(R.string.motorcycle_catalog_close), onClick = onDismiss)
                        Text(stringResource(R.string.motorcycle_catalog_choose), Modifier.weight(1f),
                            style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    }
                }
                item {
                    OutlinedTextField(search, { search = it }, label = { Text(stringResource(R.string.motorcycle_catalog_search)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth(), colors = glassTextFieldColors(),
                        shape = RoundedCornerShape(Glass.controlRadius))
                }
                item {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item { FilterChip(brand == null, { brand = null }, label = { Text(stringResource(R.string.motorcycle_all_brands)) },
                            modifier = Modifier.heightIn(min = Glass.iconButtonSize)) }
                        items(MotorcycleCatalog.brands.filter { b -> MotorcycleCatalog.entries.any { it.brandId == b.id } }, key = { it.id }) { item ->
                            FilterChip(brand == item.id, { brand = item.id }, label = { Text(item.name) },
                                modifier = Modifier.heightIn(min = Glass.iconButtonSize))
                        }
                    }
                }
                item { SupportingText(stringResource(R.string.motorcycle_catalog_hint)) }
                item { TextButton(onClick = onManual, modifier = Modifier.heightIn(min = Glass.iconButtonSize)) {
                    Text(stringResource(R.string.motorcycle_catalog_manual))
                } }
                if (entries.isEmpty()) item { SupportingText(stringResource(R.string.motorcycle_catalog_empty)) }
                items(entries, key = { it.id }) { entry ->
                    val chosen = selected == entry.id
                    GlassPanel(Modifier.fillMaxWidth().selectable(chosen, role = Role.RadioButton, onClick = { onSelect(entry) }),
                        strong = chosen, shape = RoundedCornerShape(Glass.controlRadius)) {
                        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(entry.model, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Text(listOfNotNull(MotorcycleCatalog.brandForEntry(entry)?.name, entry.year ?: stringResource(R.string.motorcycle_year_unknown),
                                entry.variant ?: entry.category).joinToString(" · "), style = MaterialTheme.typography.bodySmall)
                            Text(stringResource(R.string.motorcycle_model_summary,
                                specValue(entry.specifications[MotorcycleSpec.DISPLACEMENT.name].orEmpty()),
                                specValue(entry.specifications[MotorcycleSpec.FUEL.name].orEmpty()),
                                specValue(entry.specifications[MotorcycleSpec.GEARS.name].orEmpty())), color = Glass.accent(),
                                style = MaterialTheme.typography.bodyMedium)
                            if (chosen) Text(stringResource(R.string.motorcycle_selected), style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
