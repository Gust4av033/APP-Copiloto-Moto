@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.disabled
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.components.GlassIconButton
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors

/** Controles reutilizables exclusivos de Mi Moto (mismo paquete, visibilidad interna). */

@Composable
internal fun MotoPanel(modifier: Modifier = Modifier, strong: Boolean = false, content: @Composable ColumnScope.() -> Unit) {
    GlassPanel(modifier.fillMaxWidth(), strong = strong, shape = RoundedCornerShape(Glass.cardRadius)) {
        Column(Modifier.fillMaxWidth().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp), content = content)
    }
}

@Composable
internal fun MotoSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = MaterialTheme.colorScheme.surface, shape = RoundedCornerShape(Glass.cardRadius),
        dragHandle = null) {
        Column(Modifier.fillMaxWidth().imePadding().verticalScroll(rememberScrollState()).padding(Glass.sectionInset)
                .testTag("moto_sheet_content"), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassIconButton(R.drawable.ic_moto_back, stringResource(R.string.motorcycle_close), onClick = onDismiss)
                    Text(title, Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                androidx.compose.material3.HorizontalDivider(color = Glass.outline())
                content()
        }
    }
}

@Composable
internal fun MotoField(value: String, change: (String) -> Unit, label: Int, enabled: Boolean,
    max: Int = 16, decimal: Boolean = false, error: Boolean = false, multiline: Boolean = false) {
    if (!enabled) {
        Column(Modifier.fillMaxWidth().semantics(mergeDescendants = true) { disabled() }.padding(vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(stringResource(label), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(value.ifBlank { stringResource(R.string.motorcycle_unknown) }, style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface)
        }
        return
    }
    OutlinedTextField(value, { if (it.length <= max) change(it) }, label = { Text(stringResource(label)) },
        enabled = enabled, singleLine = !multiline, isError = error, modifier = Modifier.fillMaxWidth(),
        colors = glassTextFieldColors(), shape = RoundedCornerShape(Glass.controlRadius),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Text))
}

@Composable
internal fun SourceLink(url: String) {
    val uri = LocalUriHandler.current
    var failed by rememberSaveable(url) { mutableStateOf(false) }
    Column {
        TextButton(onClick = { failed = runCatching { uri.openUri(url) }.isFailure },
            modifier = Modifier.heightIn(min = Glass.iconButtonSize)) { Text(stringResource(R.string.motorcycle_pdf)) }
        if (failed) SupportingText(stringResource(R.string.motorcycle_link_error))
    }
}

@Composable
internal fun specValue(value: String): String = when (value) {
    "AUTO" -> stringResource(R.string.motorcycle_automatic)
    "" -> stringResource(R.string.motorcycle_unknown)
    else -> value
}
