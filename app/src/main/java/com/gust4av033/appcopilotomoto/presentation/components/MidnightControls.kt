package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassMode
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors

/** Jerarquía única de acciones de Midnight Cockpit. */
enum class ActionTone { PRIMARY, SECONDARY, TERTIARY, DESTRUCTIVE }

/** Tono semántico para avisos y estados; nunca depende solo del color. */
enum class NoticeTone { INFO, SUCCESS, WARNING, ERROR }

data class CockpitSegment(val id: String, val label: String, val enabled: Boolean = true)

@Composable
private fun noticeColors(tone: NoticeTone): Pair<Color, Color> {
    val colors = MaterialTheme.colorScheme
    return when (tone) {
        NoticeTone.INFO -> colors.secondaryContainer.copy(alpha = .64f) to colors.onSecondaryContainer
        NoticeTone.SUCCESS -> colors.tertiaryContainer.copy(alpha = .64f) to colors.onTertiaryContainer
        NoticeTone.WARNING -> colors.errorContainer.copy(alpha = .48f) to colors.onErrorContainer
        NoticeTone.ERROR -> colors.errorContainer.copy(alpha = .78f) to colors.onErrorContainer
    }
}

private fun noticeIcon(tone: NoticeTone): Int = when (tone) {
    NoticeTone.INFO -> R.drawable.ic_info
    NoticeTone.SUCCESS -> R.drawable.ic_check
    NoticeTone.WARNING -> R.drawable.ic_info
    NoticeTone.ERROR -> R.drawable.ic_warning
}

/** Filtro, categoría o sugerencia. Mantiene 48 dp de alto y estado seleccionado visible. */
@Composable
fun GlassChip(
    label: String,
    selected: Boolean = false,
    enabled: Boolean = true,
    iconRes: Int? = null,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val shape = CircleShape
    val fill = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = Glass.chipUnselectedAlpha)
        selected -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = Glass.selectedSurfaceAlpha)
        else -> Glass.surface()
    }
    val content = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        selected -> MaterialTheme.colorScheme.onPrimaryContainer
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        modifier.heightIn(min = Glass.chipHeight).clip(shape).background(fill)
            .border(BorderStroke(Glass.rimWidth, if (selected) MaterialTheme.colorScheme.primary.copy(alpha = .82f)
                else Glass.outline()), shape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .semantics { this.selected = selected }
            .padding(horizontal = Glass.chipHorizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (iconRes != null) Icon(painterResource(iconRes), null, Modifier.size(18.dp), tint = content)
        Text(label, style = MaterialTheme.typography.labelLarge, color = content,
            maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

/** Selector segmentado para modos y filtros de pocas opciones. */
@Composable
fun SegmentedGlassControl(
    segments: List<CockpitSegment>,
    selectedId: String,
    modifier: Modifier = Modifier,
    onSelect: (String) -> Unit
) {
    GlassPanel(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.small, mode = GlassMode.LITE) {
        Row(Modifier.fillMaxWidth().padding(4.dp).selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(4.dp)) {
            segments.forEach { segment ->
                val selected = segment.id == selectedId
                Box(
                    Modifier.weight(1f).heightIn(min = Glass.segmentedHeight)
                        .clip(RoundedCornerShape(Glass.controlRadius - 4.dp))
                        .background(if (selected) MaterialTheme.colorScheme.primaryContainer
                            else Color.Transparent)
                        .selectable(selected = selected, enabled = segment.enabled, role = Role.Tab,
                            onClick = { onSelect(segment.id) })
                        .padding(horizontal = 8.dp, vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(segment.label, style = MaterialTheme.typography.labelLarge,
                        color = when {
                            !segment.enabled -> MaterialTheme.colorScheme.onSurfaceVariant
                            selected -> MaterialTheme.colorScheme.onPrimaryContainer
                            else -> MaterialTheme.colorScheme.onSurface
                        }, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Campo de búsqueda compartido; el foco y la consulta siguen perteneciendo a la pantalla. */
@Composable
fun GlassSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    enabled: Boolean = true,
    isError: Boolean = false,
    clearContentDescription: String = stringResource(R.string.common_clear),
    trailingIcon: (@Composable () -> Unit)? = null,
    onSearch: (() -> Unit)? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = true,
        enabled = enabled,
        isError = isError,
        shape = RoundedCornerShape(Glass.controlRadius),
        colors = glassTextFieldColors(),
        leadingIcon = { Icon(painterResource(R.drawable.ic_search), null, Modifier.size(20.dp)) },
        trailingIcon = trailingIcon ?: if (value.isNotEmpty()) {
            {
                Box(Modifier.size(Glass.iconButtonSize).clip(CircleShape)
                    .clickable(enabled = enabled, role = Role.Button) { onValueChange("") }
                     .semantics { contentDescription = clearContentDescription },
                    contentAlignment = Alignment.Center) {
                    Icon(painterResource(R.drawable.ic_overlay_close), null, Modifier.size(20.dp))
                }
            }
        } else null,
        keyboardActions = androidx.compose.foundation.text.KeyboardActions(onSearch = { onSearch?.invoke() }),
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(
            imeAction = if (onSearch != null) androidx.compose.ui.text.input.ImeAction.Search
            else androidx.compose.ui.text.input.ImeAction.Done)
    )
}

/** Fila de resultado o acceso con icono, texto jerárquico y estado táctil completo. */
@Composable
fun CockpitListRow(
    iconRes: Int,
    title: String,
    subtitle: String? = null,
    meta: String? = null,
    trailingLabel: String? = null,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Row(modifier.fillMaxWidth().heightIn(min = Glass.listRowMinHeight)
        .clip(MaterialTheme.shapes.small)
        .background(MaterialTheme.colorScheme.surface.copy(alpha = Glass.chipUnselectedAlpha))
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            IconTile(iconRes)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, style = MaterialTheme.typography.titleSmall,
                    color = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                subtitle?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 2, overflow = TextOverflow.Ellipsis)
                }
                meta?.takeIf { it.isNotBlank() }?.let {
                    Text(it, style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
            if (trailingLabel != null) Text(trailingLabel, style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
            Icon(painterResource(R.drawable.ic_arrow_forward), null, Modifier.size(18.dp),
                tint = if (enabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Estado vacío honesto: explica qué falta y cómo continuar. */
@Composable
fun EmptyStateCard(
    iconRes: Int,
    title: String,
    body: String,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null
) {
    GlassPanel(modifier = modifier.fillMaxWidth()) {
        Column(Modifier.fillMaxWidth().padding(Glass.panelPadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Box(Modifier.size(Glass.emptyStateIconSize).clip(CircleShape).background(Glass.iconTint()),
                contentAlignment = Alignment.Center) {
                Icon(painterResource(iconRes), null, Modifier.size(28.dp),
                    tint = MaterialTheme.colorScheme.onPrimaryContainer)
            }
            Text(title, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() }, textAlign = TextAlign.Center)
            Text(body, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.size(4.dp))
                ActionButton(actionLabel, enabled = actionEnabled, tone = ActionTone.SECONDARY,
                    onClick = onAction)
            }
        }
    }
}

/** Aviso corto con tono semántico; se anuncia sin robar el foco. */
@Composable
fun InlineNotice(
    text: String,
    tone: NoticeTone = NoticeTone.INFO,
    modifier: Modifier = Modifier,
    iconRes: Int? = null
) {
    val (background, foreground) = noticeColors(tone)
    Row(modifier.fillMaxWidth().clip(RoundedCornerShape(Glass.controlRadius))
        .background(background).padding(horizontal = 12.dp, vertical = 10.dp)
        .semantics { liveRegion = LiveRegionMode.Polite },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(painterResource(iconRes ?: noticeIcon(tone)), null, Modifier.size(Glass.noticeIconSize),
            tint = foreground)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = foreground,
            modifier = Modifier.weight(1f))
    }
}

/** Métrica compacta con etiqueta y detalle; no inventa una unidad ausente. */
@Composable
fun MetricTile(label: String, value: String, detail: String? = null, modifier: Modifier = Modifier) {
    GlassPanel(modifier = modifier.heightIn(min = Glass.metricTileHeight), shape = MaterialTheme.shapes.small) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.Center) {
            Text(label, style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            Text(value, style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum"),
                color = MaterialTheme.colorScheme.onSurface, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
            detail?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1,
                    overflow = TextOverflow.Ellipsis)
            }
        }
    }
}

/** Píldora de estado con icono y texto; el texto siempre acompaña al color. */
@Composable
fun StatusPill(text: String, tone: NoticeTone = NoticeTone.INFO, modifier: Modifier = Modifier, iconRes: Int? = null) {
    val (background, foreground) = noticeColors(tone)
    Row(modifier.clip(CircleShape).background(background)
        .border(BorderStroke(Glass.rimWidth, foreground.copy(alpha = .28f)), CircleShape)
        .padding(horizontal = 12.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        Icon(painterResource(iconRes ?: noticeIcon(tone)), null, Modifier.size(16.dp), tint = foreground)
        Text(text, style = MaterialTheme.typography.labelMedium, color = foreground, maxLines = 1,
            overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun LoadingBlock(label: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = Glass.minTouchTarget),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp,
            color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Confirmación destructiva coherente con las hojas y el vidrio de la app. */
@Composable
fun ConfirmActionDialog(
    title: String,
    body: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    dismissLabel: String = stringResource(R.string.common_cancel),
    tone: ActionTone = ActionTone.DESTRUCTIVE
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() }) },
        text = { Text(body, style = MaterialTheme.typography.bodyMedium) },
        confirmButton = {
            ActionButton(confirmLabel, tone = tone, modifier = Modifier.widthIn(min = 132.dp),
                onClick = onConfirm)
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text(dismissLabel) } }
    )
}

@Composable
fun CockpitSectionHeader(title: String, subtitle: String? = null, modifier: Modifier = Modifier) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(title, style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() })
        subtitle?.takeIf { it.isNotBlank() }?.let {
            Text(it, style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}
