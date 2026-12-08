@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.PlaceSearchFailure
import com.gust4av033.appcopilotomoto.PlaceSearchPreferences
import com.gust4av033.appcopilotomoto.PlaceSearchParser
import com.gust4av033.appcopilotomoto.PlaceSearchSessionState
import com.gust4av033.appcopilotomoto.PlaceSearchStatus
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.TargetDestination
import com.gust4av033.appcopilotomoto.messageRes
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassMode
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors

/**
 * Búsqueda propia de destinos dentro de APP (vidrio Tormenta, LITE). Solo busca al
 * pulsar Buscar (nunca por tecla), muestra resultados reales del proveedor con
 * nombre, dirección y procedencia, y «Usar como destino» entrega coordenadas
 * reales a la sesión/siguiente viaje sin iniciar viaje ni cálculo. Cerrar la hoja
 * cancela la petición en curso; una respuesta tardía de otra consulta se descarta.
 */
@Composable
internal fun MapSearchSheet(
    consented: Boolean,
    endpoint: String,
    search: PlaceSearchSessionState,
    manualAllowed: Boolean,
    homeTarget: TargetDestination?,
    workTarget: TargetDestination?,
    recents: List<TargetDestination>,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
    onCancel: () -> Unit,
    onConfiguration: (String, Boolean) -> Unit,
    onUseAsDestination: (TargetDestination) -> Unit,
    onClearRecents: () -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var submitted by remember { mutableStateOf<String?>(null) }
    var editingConfig by remember { mutableStateOf(!consented) }
    var endpointText by rememberSaveable(endpoint) { mutableStateOf(endpoint) }
    var consentOn by remember { mutableStateOf(consented) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val valid = PlaceSearchParser.valid(query)
    val loading = search.status == PlaceSearchStatus.LOADING
    val resultsForQuery = submitted != null && query.trim() == submitted
    val canSubmit = valid && consented && manualAllowed && !loading && !editingConfig

    LaunchedEffect(Unit) { kotlinx.coroutines.yield(); focusRequester.requestFocus() }
    DisposableEffect(Unit) { onDispose { onCancel() } }

    fun submit() {
        val q = query.trim()
        if (!PlaceSearchParser.valid(q) || !consented || !manualAllowed || loading || editingConfig) return
        submitted = q
        onSearch(q)
        keyboard?.hide()
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(Glass.cardRadius),
        dragHandle = null
    ) {
        GlassPanel(modifier = Modifier.fillMaxWidth(), shape = RoundedCornerShape(Glass.cardRadius), mode = GlassMode.LITE) {
            Column(
                Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState())
                    .padding(Glass.mapScreenInset).testTag("map_search_sheet"),
                verticalArrangement = Arrangement.spacedBy(Glass.mapControlGap)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassIconButton(R.drawable.ic_moto_back, stringResource(R.string.map_search_close), onClick = onDismiss,
                        modifier = Modifier.testTag("map_search_close"))
                    Text(stringResource(R.string.map_search_title), Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge)
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it.take(PlaceSearchParser.MAX_LENGTH)
                        if (query.trim() != submitted) submitted = null
                    },
                    label = { Text(stringResource(R.string.map_search_field)) },
                    placeholder = { Text(stringResource(R.string.map_search_placeholder)) },
                    singleLine = true,
                    isError = query.isNotBlank() && !valid,
                    enabled = manualAllowed,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).testTag("map_search_field"),
                    colors = glassTextFieldColors(),
                    shape = RoundedCornerShape(Glass.controlRadius),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                    trailingIcon = {
                        if (query.isNotEmpty()) GlassIconButton(R.drawable.ic_overlay_close, stringResource(R.string.map_search_clear),
                            modifier = Modifier.testTag("map_search_clear")) { query = ""; submitted = null }
                    }
                )
                if (query.isNotBlank() && !valid) SupportingText(stringResource(R.string.map_search_invalid))
                if (!manualAllowed) SupportingText(stringResource(R.string.map_search_moving))

                if (editingConfig || !consented) {
                    HorizontalDivider()
                    Text(stringResource(R.string.place_search_consent_title), style = MaterialTheme.typography.titleSmall)
                    SupportingText(stringResource(R.string.place_search_consent_body))
                    OutlinedTextField(
                        value = endpointText,
                        onValueChange = { endpointText = it; consentOn = false },
                        label = { Text(stringResource(R.string.place_search_endpoint)) },
                        supportingText = { Text(stringResource(R.string.place_search_endpoint_hint)) },
                        singleLine = true,
                        isError = endpointText.isNotBlank() && !PlaceSearchPreferences.validEndpoint(endpointText),
                        enabled = manualAllowed,
                        modifier = Modifier.fillMaxWidth().testTag("place_search_endpoint"),
                        colors = glassTextFieldColors(),
                        shape = RoundedCornerShape(Glass.controlRadius)
                    )
                    ToggleSettingRow(stringResource(R.string.place_search_consent_toggle), consentOn,
                        enabled = manualAllowed && PlaceSearchPreferences.validEndpoint(endpointText),
                        onCheckedChange = { consentOn = it })
                    Box(Modifier.testTag("place_search_save_consent")) {
                        ActionButton(
                            label = stringResource(R.string.place_search_consent_save),
                            enabled = manualAllowed && consentOn && PlaceSearchPreferences.validEndpoint(endpointText),
                            primary = true,
                            onClick = { onConfiguration(endpointText.trim(), true); editingConfig = false }
                        )
                    }
                } else {
                    SupportingText(stringResource(R.string.place_search_consented_endpoint, endpoint))
                    Box(Modifier.testTag("place_search_revoke")) {
                        ActionButton(
                            label = stringResource(R.string.place_search_revoke),
                            enabled = manualAllowed,
                            destructive = true,
                            onClick = {
                                onConfiguration(endpoint, false)
                                consentOn = false
                                editingConfig = true
                            }
                        )
                    }
                }

                Box(Modifier.testTag("map_search_submit")) {
                    ActionButton(
                        label = stringResource(R.string.map_search_action),
                        enabled = canSubmit,
                        primary = true,
                        iconRes = R.drawable.ic_search,
                        onClick = { submit() }
                    )
                }

                Text(stringResource(R.string.map_search_categories), style = MaterialTheme.typography.titleSmall)
                val categories = listOf(
                    "gasolinera" to stringResource(R.string.map_search_category_fuel),
                    "farmacia" to stringResource(R.string.map_search_category_pharmacy),
                    "hospital" to stringResource(R.string.map_search_category_hospital),
                    "taller de motos" to stringResource(R.string.map_search_category_workshop),
                    "restaurante" to stringResource(R.string.map_search_category_food)
                )
                categories.chunked(3).forEachIndexed { rowIndex, row ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Glass.mapControlGap)) {
                        row.forEachIndexed { columnIndex, (term, label) ->
                            val index = rowIndex * 3 + columnIndex
                            Box(Modifier.weight(1f).testTag("map_search_category_$index")) {
                                ActionButton(label, enabled = manualAllowed, onClick = {
                                    query = term
                                    submitted = null
                                })
                            }
                        }
                    }
                }
                SupportingText(stringResource(R.string.map_search_categories_hint))

                if (homeTarget != null || workTarget != null || recents.isNotEmpty()) {
                    HorizontalDivider()
                    Text(stringResource(R.string.map_search_saved), style = MaterialTheme.typography.titleSmall)
                    homeTarget?.let { target ->
                        Box(Modifier.testTag("map_search_home")) {
                            ActionButton(stringResource(R.string.map_search_home, target.label),
                                enabled = manualAllowed, onClick = { onUseAsDestination(target); onDismiss() })
                        }
                    }
                    workTarget?.let { target ->
                        Box(Modifier.testTag("map_search_work")) {
                            ActionButton(stringResource(R.string.map_search_work, target.label),
                                enabled = manualAllowed, onClick = { onUseAsDestination(target); onDismiss() })
                        }
                    }
                    recents.forEachIndexed { index, target ->
                        Box(Modifier.testTag("map_search_recent_$index")) {
                            ActionButton(target.label, enabled = manualAllowed,
                                onClick = { onUseAsDestination(target); onDismiss() })
                        }
                    }
                    if (recents.isNotEmpty()) {
                        Box(Modifier.testTag("map_search_clear_recents")) {
                            ActionButton(stringResource(R.string.map_search_clear_recents), destructive = true,
                                enabled = manualAllowed, onClick = onClearRecents)
                        }
                    }
                    SupportingText(stringResource(R.string.map_search_saved_hint))
                }

                when {
                    loading && submitted != null -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            CircularProgressIndicator(Modifier.testTag("map_search_loading"))
                            Text(stringResource(R.string.map_search_loading), Modifier.weight(1f))
                        }
                        Box(Modifier.testTag("map_search_cancel")) {
                            ActionButton(stringResource(R.string.map_search_cancel), destructive = true,
                                onClick = { onCancel(); submitted = null })
                        }
                    }
                    resultsForQuery && search.status == PlaceSearchStatus.ERROR -> {
                        SupportingText(stringResource((search.failure ?: PlaceSearchFailure.NETWORK).messageRes()))
                        Box(Modifier.testTag("map_search_retry")) {
                            ActionButton(stringResource(R.string.map_search_retry),
                                enabled = manualAllowed && consented, onClick = { submit() })
                        }
                    }
                    resultsForQuery && search.status == PlaceSearchStatus.EMPTY ->
                        SupportingText(stringResource(R.string.map_search_empty))
                    resultsForQuery && search.status == PlaceSearchStatus.RESULTS -> {
                        Text(stringResource(R.string.map_search_own_results), style = MaterialTheme.typography.titleSmall)
                        search.results.forEachIndexed { index, result ->
                            Column(
                                Modifier.fillMaxWidth().testTag("map_search_result_$index"),
                                verticalArrangement = Arrangement.spacedBy(Glass.mapControlGap)
                            ) {
                                Text(result.name, style = MaterialTheme.typography.titleSmall)
                                SupportingText(result.address)
                                SupportingText(stringResource(R.string.map_search_source,
                                    "${result.providerId} · ${result.attribution}"))
                                Box(Modifier.testTag("map_search_use_$index")) {
                                    ActionButton(stringResource(R.string.map_search_use),
                                        enabled = manualAllowed, primary = true,
                                        onClick = { onUseAsDestination(result.toTargetDestination()); onDismiss() })
                                }
                                HorizontalDivider()
                            }
                        }
                    }
                }

                if (consented || search.results.isNotEmpty()) {
                    SupportingText(stringResource(R.string.map_search_attribution))
                }
                SupportingText(stringResource(R.string.map_search_external_note))
            }
        }
    }
}
