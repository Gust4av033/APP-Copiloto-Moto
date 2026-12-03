@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class)

package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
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
import com.gust4av033.appcopilotomoto.PlaceSearchParser
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassMode
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors

/**
 * Búsqueda de lugares sobre el mapa. Hoja inferior adaptable, vidrio Tormenta, LITE.
 * Reutiliza validación [PlaceSearchParser.valid] y proveedor elegido; NO crea proveedor ni motor.
 * Enviado/abierto != lugar encontrado != ruta iniciada. Sin resultados/sugerencias/historial inventados.
 * Durante viaje en movimiento se cierra y se deshabilita; no infiere "detenido" si velocidad ausente/vencida.
 */
@Composable
internal fun MapSearchSheet(
    providerLabel: String,
    providerAvailable: Boolean,
    moving: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (String) -> Unit
) {
    var query by rememberSaveable { mutableStateOf("") }
    var sent by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current
    val valid = PlaceSearchParser.valid(query)
    val canSubmit = valid && providerAvailable && !moving

    LaunchedEffect(Unit) { kotlinx.coroutines.yield(); focusRequester.requestFocus() }

    fun submit() {
        val q = query.trim()
        if (!PlaceSearchParser.valid(q) || !providerAvailable || moving) return
        onSubmit(q)
        sent = true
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
                    onValueChange = { query = it.take(PlaceSearchParser.MAX_LENGTH); sent = false },
                    label = { Text(stringResource(R.string.map_search_field)) },
                    placeholder = { Text(stringResource(R.string.map_search_placeholder)) },
                    singleLine = true,
                    isError = query.isNotBlank() && !valid,
                    modifier = Modifier.fillMaxWidth().focusRequester(focusRequester).testTag("map_search_field"),
                    colors = glassTextFieldColors(),
                    shape = RoundedCornerShape(Glass.controlRadius),
                    keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences, imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { submit() }),
                    trailingIcon = {
                        if (query.isNotEmpty()) GlassIconButton(R.drawable.ic_overlay_close, stringResource(R.string.map_search_clear),
                            modifier = Modifier.testTag("map_search_clear")) { query = ""; sent = false }
                    }
                )

                // Proveedor elegido, real; sin búsqueda integrada dentro de APP.
                Text(stringResource(R.string.map_search_provider, providerLabel), style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                if (!providerAvailable) SupportingText(stringResource(R.string.map_search_provider_unavailable))
                if (moving) SupportingText(stringResource(R.string.map_search_moving))
                if (query.isNotBlank() && !valid) SupportingText(stringResource(R.string.map_search_invalid))
                SupportingText(stringResource(R.string.map_search_external_note))

                androidx.compose.foundation.layout.Box(Modifier.testTag("map_search_submit")) {
                    ActionButton(
                        label = stringResource(R.string.map_search_action),
                        enabled = canSubmit,
                        primary = true,
                        iconRes = R.drawable.ic_search,
                        onClick = { submit() }
                    )
                }

                if (sent) SupportingText(stringResource(R.string.map_search_sent, providerLabel))
            }
        }
    }
}
