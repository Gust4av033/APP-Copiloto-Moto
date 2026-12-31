@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import com.gust4av033.appcopilotomoto.BuildConfig
import com.gust4av033.appcopilotomoto.PlaceSearchFailure
import com.gust4av033.appcopilotomoto.MinimalIntentRouter
import com.gust4av033.appcopilotomoto.PlaceSearchPreferences
import com.gust4av033.appcopilotomoto.PlaceSearchProviderMode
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
import kotlinx.coroutines.launch

/**
 * Búsqueda propia de destinos dentro de APP (vidrio Tormenta, LITE). Con el endpoint
 * público busca solo al pulsar Buscar; un endpoint compatible consulta tras una pausa
 * breve. Muestra resultados reales del proveedor con nombre, dirección y procedencia, y
 * «Usar como destino» entrega coordenadas
 * reales a la sesión/siguiente viaje sin iniciar viaje ni cálculo. Cerrar la hoja
 * cancela la petición en curso; una respuesta tardía de otra consulta se descarta.
 */
@Composable
internal fun MapSearchSheet(
    consented: Boolean,
    liveSuggestionsEnabled: Boolean,
    endpoint: String,
    providerMode: PlaceSearchProviderMode = PlaceSearchProviderMode.NOMINIM_MANUAL,
    search: PlaceSearchSessionState,
    manualAllowed: Boolean,
    homeTarget: TargetDestination?,
    workTarget: TargetDestination?,
    recents: List<TargetDestination>,
    favorites: List<TargetDestination> = emptyList(),
    reference: TargetDestination? = null,
    configurationEditable: Boolean = BuildConfig.PLACE_SEARCH_CONFIGURATION_EDITABLE,
    onDismiss: () -> Unit,
    onSearch: (String) -> Unit,
    onLiveSearch: (String) -> Unit,
    onLiveSuggestionsChange: (Boolean) -> Unit,
    onCancel: () -> Unit,
    onConfiguration: (String, Boolean, PlaceSearchProviderMode) -> Unit,
    onUseAsDestination: (TargetDestination) -> Unit,
    onClearRecents: () -> Unit,
    initialQuery: String = "",
    submitInitialQuery: Boolean = false
) {
    var query by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var submitted by remember { mutableStateOf<String?>(null) }
    var submittedAutomatically by remember { mutableStateOf(false) }
    var editingConfig by remember { mutableStateOf(!consented) }
    var endpointText by rememberSaveable(endpoint) { mutableStateOf(endpoint) }
    var selectedMode by remember(providerMode) { mutableStateOf(providerMode) }
    var consentOn by remember { mutableStateOf(consented) }
    val scroll = rememberScrollState()
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val valid = PlaceSearchParser.valid(query)
    val loading = search.status == PlaceSearchStatus.LOADING
    val resultsForQuery = submitted != null && query.trim() == submitted &&
        (search.query == null || search.query == submitted)
    val canSubmit = valid && consented && manualAllowed && !loading && !editingConfig
    val supportsLiveSearch = PlaceSearchPreferences.supportsLiveAutocomplete(endpoint, providerMode)
    val liveSearchAllowed = supportsLiveSearch && liveSuggestionsEnabled

    LaunchedEffect(query, consented, manualAllowed, editingConfig, liveSearchAllowed) {
        val liveQuery = query.trim()
        if (liveQuery != submitted &&
            liveQuery.length >= 3 &&
            PlaceSearchParser.valid(liveQuery) &&
            consented && manualAllowed && !editingConfig && liveSearchAllowed
        ) {
            delay(400)
            if (submitted != liveQuery) {
                submitted = liveQuery
                submittedAutomatically = true
                onLiveSearch(liveQuery)
            }
        }
    }
    DisposableEffect(Unit) { onDispose { onCancel() } }

    fun editQuery(value: String) {
        query = value.take(PlaceSearchParser.MAX_LENGTH)
        if (query.trim() != submitted) {
            if (submitted != null && (loading || search.status != PlaceSearchStatus.IDLE)) onCancel()
            submitted = null
            submittedAutomatically = false
        }
    }

    fun submit() {
        val q = query.trim()
        if (!PlaceSearchParser.valid(q) || !consented || !manualAllowed || editingConfig) return
        keyboard?.hide()
        scope.launch { scroll.scrollTo(0) }
        val alreadyHandled = submitted == q && resultsForQuery &&
            search.status != PlaceSearchStatus.IDLE &&
            search.status != PlaceSearchStatus.ERROR
        if (alreadyHandled) return
        submitted = q
        submittedAutomatically = false
        onSearch(q)
    }

    LaunchedEffect(initialQuery, consented, manualAllowed, editingConfig) {
        if (submitInitialQuery && submitted == null && query == initialQuery) submit()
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
                Modifier.fillMaxWidth().imePadding()
                    .padding(Glass.mapScreenInset).testTag("map_search_sheet"),
                verticalArrangement = Arrangement.spacedBy(Glass.mapControlGap)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassIconButton(R.drawable.ic_moto_back, stringResource(R.string.map_search_close), onClick = onDismiss,
                        modifier = Modifier.testTag("map_search_close"))
                    Text(stringResource(R.string.map_search_title), Modifier.weight(1f),
                        style = MaterialTheme.typography.titleLarge)
                }

                HorizontalDivider(color = Glass.outline())
                Column(Modifier.weight(1f, fill = false).fillMaxWidth().verticalScroll(scroll),
                    verticalArrangement = Arrangement.spacedBy(Glass.mapControlGap)) {
                GlassSearchField(
                    value = query,
                    onValueChange = ::editQuery,
                    label = stringResource(R.string.map_search_field),
                    placeholder = stringResource(R.string.map_search_placeholder),
                    enabled = manualAllowed,
                    isError = query.isNotBlank() && !valid,
                    modifier = Modifier.testTag("map_search_field"),
                    onSearch = { submit() },
                    trailingIcon = if (query.isNotEmpty()) {
                        {
                            GlassIconButton(R.drawable.ic_overlay_close, stringResource(R.string.map_search_clear),
                                enabled = manualAllowed, modifier = Modifier.testTag("map_search_clear")) {
                                editQuery("")
                            }
                        }
                    } else null
                )
                if (query.isNotBlank() && !valid) SupportingText(stringResource(R.string.map_search_invalid))
                if (!manualAllowed) SupportingText(stringResource(R.string.map_search_moving))
                if (manualAllowed && consented && !editingConfig) {
                    if (supportsLiveSearch && initialQuery.isEmpty()) {
                        Box(Modifier.testTag("map_search_live_suggestions")) {
                            ToggleSettingRow(
                                label = stringResource(R.string.map_search_live_suggestions_toggle),
                                checked = liveSuggestionsEnabled,
                                onCheckedChange = { enabled ->
                                    onLiveSuggestionsChange(enabled)
                                    if (!enabled && submittedAutomatically) {
                                        onCancel()
                                        submitted = null
                                        submittedAutomatically = false
                                    }
                                }
                            )
                        }
                    }
                    SupportingText(stringResource(when {
                        liveSearchAllowed -> R.string.map_search_live_hint
                        supportsLiveSearch -> R.string.map_search_live_off_hint
                        else -> R.string.map_search_manual_hint
                    }))
                }

                Box(Modifier.testTag("map_search_submit")) {
                    ActionButton(
                        label = stringResource(R.string.map_search_action),
                        enabled = canSubmit,
                        tone = ActionTone.PRIMARY,
                        iconRes = R.drawable.ic_search,
                        onClick = ::submit
                    )
                }
                if (resultsForQuery) {
                    SearchOutcome(search, reference, manualAllowed && consented, onRetry = ::submit,
                        onCancel = { onCancel(); submitted = null; submittedAutomatically = false },
                        onUse = { target -> onUseAsDestination(target); onDismiss() })
                }

                if (editingConfig || !consented) {
                    val isDefaultEndpoint = PlaceSearchPreferences.normalizeEndpoint(endpointText)
                        .equals(PlaceSearchPreferences.DEFAULT_ENDPOINT, ignoreCase = true)
                    val liveModeChecked = selectedMode == PlaceSearchProviderMode.GEOAPIFY_WORKER && !isDefaultEndpoint
                    ExpandableSectionCard(stringResource(R.string.map_search_authorize)) {
                        Text(stringResource(R.string.place_search_consent_title), style = MaterialTheme.typography.titleSmall)
                        SupportingText(stringResource(R.string.place_search_consent_body))
                        SupportingText(stringResource(R.string.place_search_consent_live_hint))
                        if (configurationEditable) {
                            OutlinedTextField(
                                value = endpointText,
                                onValueChange = {
                                    endpointText = it
                                    consentOn = false
                                    if (PlaceSearchPreferences.normalizeEndpoint(it)
                                            .equals(PlaceSearchPreferences.DEFAULT_ENDPOINT, ignoreCase = true)) {
                                        selectedMode = PlaceSearchProviderMode.NOMINIM_MANUAL
                                    }
                                },
                                label = { Text(stringResource(R.string.place_search_endpoint)) },
                                supportingText = { Text(stringResource(R.string.place_search_endpoint_hint)) },
                                singleLine = true,
                                isError = endpointText.isNotBlank() && !PlaceSearchPreferences.validEndpoint(endpointText),
                                enabled = manualAllowed,
                                modifier = Modifier.fillMaxWidth().testTag("place_search_endpoint"),
                                colors = glassTextFieldColors(),
                                shape = RoundedCornerShape(Glass.controlRadius)
                            )
                            Box(Modifier.testTag("place_search_live_mode_toggle")) {
                                ToggleSettingRow(
                                    label = stringResource(R.string.place_search_live_mode_toggle),
                                    checked = liveModeChecked,
                                    enabled = manualAllowed && PlaceSearchPreferences.validEndpoint(endpointText) && !isDefaultEndpoint,
                                    onCheckedChange = { enabledLive ->
                                        selectedMode = if (enabledLive) PlaceSearchProviderMode.GEOAPIFY_WORKER
                                        else PlaceSearchProviderMode.NOMINIM_MANUAL
                                        consentOn = false
                                    }
                                )
                            }
                            SupportingText(stringResource(R.string.place_search_live_mode_hint))
                        } else {
                            SupportingText(stringResource(R.string.place_search_fixed_service))
                        }
                        ToggleSettingRow(stringResource(R.string.place_search_consent_toggle), consentOn,
                            enabled = manualAllowed && if (configurationEditable) {
                                PlaceSearchPreferences.validEndpoint(endpointText)
                            } else {
                                PlaceSearchPreferences.validEndpoint(BuildConfig.PLACE_SEARCH_ENDPOINT)
                            },
                            onCheckedChange = { consentOn = it })
                        Box(Modifier.testTag("place_search_save_consent")) {
                            ActionButton(
                                label = stringResource(R.string.place_search_consent_save),
                                enabled = manualAllowed && consentOn && if (configurationEditable) {
                                    PlaceSearchPreferences.validEndpoint(endpointText)
                                } else {
                                    PlaceSearchPreferences.validEndpoint(BuildConfig.PLACE_SEARCH_ENDPOINT)
                                },
                                onClick = {
                                    val configuredEndpoint = if (configurationEditable) endpointText.trim()
                                        else BuildConfig.PLACE_SEARCH_ENDPOINT
                                    val configuredMode = if (configurationEditable) {
                                        PlaceSearchPreferences.effectiveMode(configuredEndpoint, selectedMode)
                                    } else {
                                        PlaceSearchProviderMode.fromId(BuildConfig.PLACE_SEARCH_PROVIDER_MODE)
                                    }
                                    onConfiguration(configuredEndpoint, true, configuredMode)
                                    editingConfig = false
                                }
                            )
                        }
                    }
                } else {
                    ExpandableSectionCard(stringResource(R.string.map_search_service_settings)) {
                        if (configurationEditable) {
                            SupportingText(stringResource(R.string.place_search_consented_endpoint, endpoint))
                        } else {
                            SupportingText(stringResource(R.string.place_search_fixed_service))
                        }
                        SupportingText(providerMode.attribution)
                        Box(Modifier.testTag("place_search_revoke")) {
                            ActionButton(
                                label = stringResource(if (configurationEditable) {
                                    R.string.place_search_revoke
                                } else {
                                    R.string.place_search_revoke_fixed
                                }),
                                enabled = manualAllowed,
                                destructive = true,
                                onClick = {
                                    onCancel()
                                    submitted = null
                                    submittedAutomatically = false
                                    onConfiguration(endpoint, false, providerMode)
                                    selectedMode = providerMode
                                    consentOn = false
                                    editingConfig = true
                                }
                            )
                        }
                    }
                }

                val normalizedQuery = MinimalIntentRouter.normalize(query.trim())
                val localMatches = (listOfNotNull(homeTarget, workTarget) + favorites + recents)
                    .filter { normalizedQuery.isNotBlank() && MinimalIntentRouter.normalize(it.label)
                        .contains(normalizedQuery) }
                    .distinct()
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

                val savedFavorites = favorites.filterNot {
                    it in suggestions || it == homeTarget || it == workTarget
                }
                val savedHome = homeTarget?.takeIf { it !in suggestions && it !in savedFavorites }
                val savedWork = workTarget?.takeIf { it !in suggestions && it !in savedFavorites }
                val savedRecents = recents.filterNot { it in suggestions || it in savedFavorites }
                if (savedFavorites.isNotEmpty()) {
                    HorizontalDivider()
                    Text(stringResource(R.string.map_search_favorites), style = MaterialTheme.typography.titleSmall)
                    savedFavorites.forEachIndexed { index, target ->
                        Box(Modifier.testTag("map_search_favorite_$index")) {
                            CockpitListRow(R.drawable.ic_star, target.label,
                                meta = reference?.let { ref ->
                                    stringResource(R.string.map_search_distance, formatLinearDistance(ref, target))
                                }, enabled = manualAllowed) {
                                onUseAsDestination(target); onDismiss()
                            }
                        }
                    }
                }
                if (savedHome != null || savedWork != null || savedRecents.isNotEmpty()) {
                    HorizontalDivider()
                    Text(stringResource(R.string.map_search_saved), style = MaterialTheme.typography.titleSmall)
                    savedHome?.let { target ->
                        Box(Modifier.testTag("map_search_home")) {
                            CockpitListRow(R.drawable.ic_home, stringResource(R.string.map_search_home, target.label),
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

                SearchCategories(manualAllowed, ::editQuery)
                }
            }
        }
    }
}

@Composable
private fun SearchCategories(enabled: Boolean, onChoose: (String) -> Unit) {
    HorizontalDivider()
    Text(stringResource(R.string.map_search_categories), style = MaterialTheme.typography.titleSmall)
    val categories = listOf(
        "gasolinera" to R.string.map_search_category_fuel,
        "farmacia" to R.string.map_search_category_pharmacy,
        "hospital" to R.string.map_search_category_hospital,
        "taller de motos" to R.string.map_search_category_workshop,
        "restaurante" to R.string.map_search_category_food
    )
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        categories.forEachIndexed { index, (term, label) ->
            Box(Modifier.testTag("map_search_category_$index")) {
                GlassChip(stringResource(label), enabled = enabled, onClick = { onChoose(term) })
            }
        }
    }
    SupportingText(stringResource(R.string.map_search_categories_hint))
}

@Composable
private fun SearchOutcome(
    search: PlaceSearchSessionState,
    reference: TargetDestination?,
    enabled: Boolean,
    onRetry: () -> Unit,
    onCancel: () -> Unit,
    onUse: (TargetDestination) -> Unit
) {
    when (search.status) {
        PlaceSearchStatus.LOADING -> {
            LoadingBlock(stringResource(R.string.map_search_loading), Modifier.testTag("map_search_loading"))
            Box(Modifier.testTag("map_search_cancel")) {
                ActionButton(stringResource(R.string.map_search_cancel), tone = ActionTone.DESTRUCTIVE,
                    onClick = onCancel)
            }
        }
        PlaceSearchStatus.ERROR -> {
            InlineNotice(stringResource((search.failure ?: PlaceSearchFailure.NETWORK).messageRes()), NoticeTone.ERROR)
            Box(Modifier.testTag("map_search_retry")) {
                ActionButton(stringResource(R.string.map_search_retry), enabled = enabled, onClick = onRetry)
            }
            SupportingText(stringResource(R.string.map_search_external_note))
            SupportingText(stringResource(R.string.map_search_point_fallback))
        }
        PlaceSearchStatus.EMPTY -> {
            InlineNotice(stringResource(R.string.map_search_empty))
            SupportingText(stringResource(R.string.map_search_external_note))
        }
        PlaceSearchStatus.RESULTS -> {
            Text(stringResource(R.string.map_search_own_results), style = MaterialTheme.typography.titleMedium)
            SupportingText(stringResource(R.string.map_search_preview_hint))
            if (reference == null) SupportingText(stringResource(R.string.map_search_distance_unknown))
            search.results.forEachIndexed { index, result ->
                val target = result.toTargetDestination()
                GlassPanel(Modifier.fillMaxWidth().testTag("map_search_result_$index"),
                    shape = MaterialTheme.shapes.small) {
                    Column(Modifier.fillMaxWidth().padding(Glass.panelPadding),
                        verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            IconTile(R.drawable.ic_map_pin)
                            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(result.name, style = MaterialTheme.typography.titleMedium)
                                SupportingText(result.address)
                            }
                        }
                        SupportingText(stringResource(R.string.map_search_source,
                            "${result.providerId} · ${result.attribution}"))
                        if (reference != null) SupportingText(stringResource(R.string.map_search_distance,
                            formatLinearDistance(reference, target)))
                        Box(Modifier.testTag("map_search_use_$index")) {
                            ActionButton(stringResource(R.string.map_search_use), enabled = enabled,
                                iconRes = R.drawable.ic_map_pin, onClick = { onUse(target) })
                        }
                    }
                }
            }
        }
        else -> Unit
    }
}

private fun formatLinearDistance(reference: TargetDestination, target: TargetDestination): String {
    val meters = distanceMeters(reference.latitude, reference.longitude, target.latitude, target.longitude)
    if (!meters.isFinite() || meters < 0) return "—"
    return if (meters < 1000) "${meters.roundToInt()} m"
    else String.format(Locale.getDefault(), "%.1f km", meters / 1000)
}
