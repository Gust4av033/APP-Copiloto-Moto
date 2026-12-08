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
import kotlinx.coroutines.delay
import com.gust4av033.appcopilotomoto.PlaceSearchFailure
import com.gust4av033.appcopilotomoto.PlaceSearchPreferences
import com.gust4av033.appcopilotomoto.PlaceSearchParser
import com.gust4av033.appcopilotomoto.PlaceSearchSessionState
import com.gust4av033.appcopilotomoto.PlaceSearchStatus
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.TargetDestination
import com.gust4av033.appcopilotomoto.distanceMeters
import com.gust4av033.appcopilotomoto.messageRes
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassMode
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors
import java.util.Locale
import kotlin.math.roundToInt

/**
 * Búsqueda propia de destinos dentro de APP (vidrio Tormenta, LITE). Solo busca al
 * sugerencias al escribir después de una pausa breve, muestra resultados reales del proveedor con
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
    reference: TargetDestination? = null,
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
    val liveSearchAllowed = endpoint.trim().removeSuffix("/") != PlaceSearchPreferences.DEFAULT_ENDPOINT

    LaunchedEffect(Unit) { kotlinx.coroutines.yield(); focusRequester.requestFocus() }
    LaunchedEffect(query, consented, manualAllowed, editingConfig, liveSearchAllowed) {
        val liveQuery = query.trim()
        if (!liveQuery.equals(submitted, ignoreCase = false) &&
            liveQuery.length >= 2 &&
            PlaceSearchParser.valid(liveQuery) &&
            consented && manualAllowed && !editingConfig && liveSearchAllowed
        ) {
            delay(1_100)
            submitted = liveQuery
            onSearch(liveQuery)
        }
    }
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

                GlassSearchField(
                    value = query,
                    onValueChange = {
                        query = it.take(PlaceSearchParser.MAX_LENGTH)
                        if (query.trim() != submitted) submitted = null
                    },
                    label = stringResource(R.string.map_search_field),
                    placeholder = stringResource(R.string.map_search_placeholder),
                    enabled = manualAllowed,
                    isError = query.isNotBlank() && !valid,
                    modifier = Modifier.focusRequester(focusRequester).testTag("map_search_field"),
                    onSearch = { submit() },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            GlassIconButton(R.drawable.ic_overlay_close, stringResource(R.string.map_search_clear),
                                enabled = manualAllowed, modifier = Modifier.testTag("map_search_clear")) {
                                query = ""; submitted = null
                            }
                        }
                    } else null
                )
                if (query.isNotBlank() && !valid) SupportingText(stringResource(R.string.map_search_invalid))
                if (!manualAllowed) SupportingText(stringResource(R.string.map_search_moving))
                if (manualAllowed && consented && !editingConfig) {
                    SupportingText(stringResource(
                        if (liveSearchAllowed) R.string.map_search_live_hint
                        else R.string.map_search_manual_hint
                    ))
                }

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
                                GlassChip(label, enabled = manualAllowed, modifier = Modifier.fillMaxWidth()) {
                                    query = term
                                    submitted = null
                                }
                            }
                        }
                        repeat(3 - row.size) { androidx.compose.foundation.layout.Spacer(Modifier.weight(1f)) }
                    }
                }
                SupportingText(stringResource(R.string.map_search_categories_hint))

                val localMatches = (listOfNotNull(homeTarget, workTarget) + recents)
                    .filter { query.isNotBlank() && it.label.contains(query.trim(), ignoreCase = true) }
                    .distinctBy { it.label to it.latitude to it.longitude }
                val showingSuggestions = localMatches.isNotEmpty() &&
                    (submitted == null || resultsForQuery && search.status != PlaceSearchStatus.RESULTS)
                val suggestions = if (showingSuggestions) localMatches.take(4) else emptyList()
                if (suggestions.isNotEmpty()) {
                    HorizontalDivider()
                    Text(stringResource(R.string.map_search_suggestions), style = MaterialTheme.typography.titleSmall)
                    SupportingText(stringResource(R.string.map_search_suggestions_hint))
                    suggestions.forEachIndexed { index, target ->
                        Box(Modifier.testTag("map_search_suggestion_$index")) {
                            CockpitListRow(R.drawable.ic_map_pin, target.label,
                                subtitle = stringResource(R.string.map_search_distance_unknown).takeIf { reference == null },
                                meta = reference?.let { ref ->
                                    stringResource(R.string.map_search_distance,
                                        formatLinearDistance(ref, target))
                                }, enabled = manualAllowed) {
                                onUseAsDestination(target)
                                onDismiss()
                            }
                        }
                    }
                }

                val savedHome = homeTarget?.takeIf { it !in suggestions }
                val savedWork = workTarget?.takeIf { it !in suggestions }
                val savedRecents = recents.filterNot { it in suggestions }
                if (savedHome != null || savedWork != null || savedRecents.isNotEmpty()) {
                    HorizontalDivider()
                    Text(stringResource(R.string.map_search_saved), style = MaterialTheme.typography.titleSmall)
                    savedHome?.let { target ->
                        Box(Modifier.testTag("map_search_home")) {
                            CockpitListRow(R.drawable.ic_home, stringResource(R.string.map_search_home, target.label),
                                subtitle = stringResource(R.string.map_search_distance_unknown).takeIf { reference == null },
                                meta = reference?.let { ref ->
                                    stringResource(R.string.map_search_distance, formatLinearDistance(ref, target))
                                }, enabled = manualAllowed) {
                                onUseAsDestination(target); onDismiss()
                            }
                        }
                    }
                    savedWork?.let { target ->
                        Box(Modifier.testTag("map_search_work")) {
                            CockpitListRow(R.drawable.ic_map_pin, stringResource(R.string.map_search_work, target.label),
                                subtitle = stringResource(R.string.map_search_distance_unknown).takeIf { reference == null },
                                meta = reference?.let { ref ->
                                    stringResource(R.string.map_search_distance, formatLinearDistance(ref, target))
                                }, enabled = manualAllowed) {
                                onUseAsDestination(target); onDismiss()
                            }
                        }
                    }
                    savedRecents.forEachIndexed { index, target ->
                        Box(Modifier.testTag("map_search_recent_$index")) {
                            CockpitListRow(R.drawable.ic_history, target.label,
                                subtitle = stringResource(R.string.map_search_distance_unknown).takeIf { reference == null },
                                meta = reference?.let { ref ->
                                    stringResource(R.string.map_search_distance, formatLinearDistance(ref, target))
                                }, enabled = manualAllowed) {
                                onUseAsDestination(target); onDismiss()
                            }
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
                        SupportingText(stringResource(R.string.map_search_preview_hint))
                        search.results.forEachIndexed { index, result ->
                            val target = result.toTargetDestination()
                            GlassPanel(Modifier.fillMaxWidth().testTag("map_search_result_$index"),
                                shape = MaterialTheme.shapes.small) {
                                Column(Modifier.fillMaxWidth().padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                    Text(result.name, style = MaterialTheme.typography.titleSmall)
                                    SupportingText(result.address)
                                    SupportingText(stringResource(R.string.map_search_source,
                                        "${result.providerId} · ${result.attribution}"))
                                    SupportingText(reference?.let {
                                        stringResource(R.string.map_search_distance,
                                            formatLinearDistance(it, target))
                                    } ?: stringResource(R.string.map_search_distance_unknown))
                                    Box(Modifier.testTag("map_search_use_$index")) {
                                        ActionButton(stringResource(R.string.map_search_use),
                                            enabled = manualAllowed, primary = true,
                                            onClick = { onUseAsDestination(target); onDismiss() })
                                    }
                                }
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

private fun formatLinearDistance(reference: TargetDestination, target: TargetDestination): String {
    val meters = distanceMeters(reference.latitude, reference.longitude, target.latitude, target.longitude)
    if (!meters.isFinite() || meters < 0) return "—"
    return if (meters < 1000) "${meters.roundToInt()} m"
    else String.format(Locale.getDefault(), "%.1f km", meters / 1000)
}
