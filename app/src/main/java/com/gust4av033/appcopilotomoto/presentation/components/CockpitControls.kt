package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.theme.CockpitType
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel
import com.gust4av033.appcopilotomoto.presentation.theme.glassTextFieldColors

/** A single selectable value rendered as a chip, segment or keypad entry. */
data class CockpitOption(
    val id: String,
    val label: String,
    val iconRes: Int? = null,
    val testTag: String? = null
)

enum class CockpitNoticeTone { NEUTRAL, INFO, WARNING, ERROR }

@Composable
private fun largeText(): Boolean {
    val config = LocalConfiguration.current
    return config.fontScale >= 1.5f || config.screenWidthDp < 340
}

@Composable
fun CockpitScreenHeader(
    eyebrow: String,
    title: String,
    subtitle: String? = null,
    actionLabel: String? = null,
    actionIconRes: Int? = null,
    actionEnabled: Boolean = true,
    onAction: (() -> Unit)? = null
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(eyebrow, style = CockpitType.Eyebrow(), color = MaterialTheme.colorScheme.primary)
        val action: @Composable () -> Unit = {
            if (actionLabel != null && onAction != null) {
                CockpitPillAction(actionLabel, actionIconRes, primary = false,
                    enabled = actionEnabled, onClick = onAction)
            }
        }
        if (largeText()) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                CockpitHeaderTitle(title, subtitle)
                action()
            }
        } else {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Box(Modifier.weight(1f)) { CockpitHeaderTitle(title, subtitle) }
                action()
            }
        }
    }
}

@Composable
private fun CockpitHeaderTitle(title: String, subtitle: String?) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(title, style = CockpitType.ScreenTitle(),
            modifier = Modifier.semantics { heading() })
        subtitle?.let {
            Text(it, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun CockpitPillAction(
    label: String,
    iconRes: Int? = null,
    primary: Boolean = false,
    destructive: Boolean = false,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    val background = when {
        !enabled -> MaterialTheme.colorScheme.surfaceVariant
        destructive -> MaterialTheme.colorScheme.errorContainer
        primary -> MaterialTheme.colorScheme.primary
        else -> Glass.surface(strong = true)
    }
    val foreground = when {
        !enabled -> MaterialTheme.colorScheme.onSurfaceVariant
        destructive -> MaterialTheme.colorScheme.onErrorContainer
        primary -> MaterialTheme.colorScheme.onPrimary
        else -> MaterialTheme.colorScheme.onSurface
    }
    Row(
        Modifier.heightIn(min = Glass.chipMinHeight).clip(Glass.pillShape).background(background)
            .border(BorderStroke(Glass.rimWidth, Glass.outline()), Glass.pillShape)
            .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
            .padding(horizontal = 18.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        iconRes?.let { Icon(painterResource(it), null, Modifier.size(20.dp), tint = foreground) }
        Text(label, style = MaterialTheme.typography.labelLarge, color = foreground)
    }
}

@Composable
fun CockpitSectionHeader(title: String, hint: String? = null, trailing: (@Composable () -> Unit)? = null) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(title, style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() })
            hint?.let {
                Text(it, style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CockpitChipSelector(
    options: List<CockpitOption>,
    selectedIds: Set<String>,
    onSelect: (String) -> Unit,
    enabled: Boolean = true,
    multiSelect: Boolean = false
) {
    FlowRow(Modifier.fillMaxWidth().selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEach { option ->
            val selected = option.id in selectedIds
            val selectedText = stringResource(R.string.cockpit_selected)
            val unselectedText = stringResource(R.string.cockpit_not_selected)
            val background = if (selected) MaterialTheme.colorScheme.primaryContainer
                else Glass.surface(strong = true)
            val foreground = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurface
            Row(
                Modifier.heightIn(min = Glass.chipMinHeight)
                    .then(option.testTag?.let { Modifier.testTag(it) } ?: Modifier)
                    .clip(Glass.pillShape)
                    .background(background)
                    .border(BorderStroke(Glass.rimWidth, if (selected)
                        MaterialTheme.colorScheme.primary.copy(alpha = .62f) else Glass.outline()),
                        Glass.pillShape)
                    .selectable(
                        selected = selected,
                        enabled = enabled,
                        role = if (multiSelect) Role.Checkbox else Role.RadioButton,
                        onClick = { onSelect(option.id) }
                    )
                    .semantics { stateDescription = if (selected) selectedText else unselectedText }
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                option.iconRes?.let { Icon(painterResource(it), null, Modifier.size(18.dp), tint = foreground) }
                Text(option.label, style = MaterialTheme.typography.labelLarge, color = foreground)
                if (selected) Icon(painterResource(R.drawable.ic_check), null,
                    Modifier.size(18.dp), tint = foreground)
            }
        }
    }
}

@Composable
fun CockpitChipSelector(
    options: List<CockpitOption>,
    selectedId: String,
    onSelect: (String) -> Unit,
    enabled: Boolean = true
) = CockpitChipSelector(options, setOf(selectedId), onSelect, enabled, multiSelect = false)

@Composable
fun CockpitSegmentedSelector(
    options: List<CockpitOption>,
    selectedId: String,
    onSelect: (String) -> Unit,
    enabled: Boolean = true
) {
    if (largeText() || options.size > 3) {
        CockpitChipSelector(options, selectedId, onSelect, enabled)
        return
    }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(Glass.controlRadius))
        .background(Glass.surface(strong = true))
        .border(BorderStroke(Glass.rimWidth, Glass.outline()),
            RoundedCornerShape(Glass.controlRadius))
        .padding(4.dp)
        .selectableGroup(), horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        options.forEach { option ->
            val selected = option.id == selectedId
            val selectedText = stringResource(R.string.cockpit_selected)
            val unselectedText = stringResource(R.string.cockpit_not_selected)
            Box(
                Modifier.weight(1f).heightIn(min = Glass.segmentedMinHeight)
                    .then(option.testTag?.let { Modifier.testTag(it) } ?: Modifier)
                    .clip(RoundedCornerShape(Glass.controlRadius - 4.dp))
                    .background(if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent)
                    .selectable(selected = selected, enabled = enabled, role = Role.RadioButton,
                        onClick = { onSelect(option.id) })
                    .semantics { stateDescription = if (selected) selectedText else unselectedText }
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(option.label, style = MaterialTheme.typography.labelLarge,
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                        else MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
fun CockpitStepperField(
    label: String,
    value: Int,
    onValueChange: (Int) -> Unit,
    range: IntRange = 0..Int.MAX_VALUE,
    step: Int = 1,
    unit: String? = null,
    presets: List<Int> = emptyList(),
    enabled: Boolean = true
) {
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.titleSmall)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            val decreaseText = stringResource(R.string.cockpit_decrease)
            val increaseText = stringResource(R.string.cockpit_increase)
            StepperButton(R.drawable.ic_remove, decreaseText,
                enabled = enabled && value > range.first) { onValueChange((value - step).coerceIn(range)) }
            Text(
                text = if (unit.isNullOrBlank()) value.toString() else "$value $unit",
                style = CockpitType.MetricValue(),
                modifier = Modifier.weight(1f).semantics {
                    contentDescription = if (unit.isNullOrBlank()) value.toString() else "$value $unit"
                },
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )
            StepperButton(R.drawable.ic_add, increaseText,
                enabled = enabled && value < range.last) { onValueChange((value + step).coerceIn(range)) }
        }
        if (presets.isNotEmpty()) {
            CockpitChipSelector(
                options = presets.map { CockpitOption(it.toString(), if (unit.isNullOrBlank())
                    it.toString() else "$it $unit") },
                selectedId = value.toString(),
                onSelect = { onValueChange(it.toIntOrNull()?.coerceIn(range) ?: value) },
                enabled = enabled
            )
        }
    }
}

@Composable
private fun StepperButton(iconRes: Int, description: String, enabled: Boolean, onClick: () -> Unit) {
    Box(Modifier.size(Glass.stepperButtonSize).clip(Glass.pillShape)
        .background(if (enabled) Glass.surface(strong = true) else MaterialTheme.colorScheme.surfaceVariant)
        .border(BorderStroke(Glass.rimWidth, Glass.outline()), Glass.pillShape)
        .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
        .semantics { contentDescription = description },
        contentAlignment = Alignment.Center) {
        Icon(painterResource(iconRes), null, Modifier.size(20.dp),
            tint = if (enabled) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun CockpitTextField(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    maxLength: Int = 0,
    singleLine: Boolean = true,
    keyboardType: KeyboardType = KeyboardType.Text,
    isError: Boolean = false,
    supportingText: String? = null,
    placeholder: String? = null
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next -> onValueChange(if (maxLength > 0) next.take(maxLength) else next) },
        modifier = modifier.fillMaxWidth().heightIn(min = Glass.fieldMinHeight),
        enabled = enabled,
        singleLine = singleLine,
        minLines = if (singleLine) 1 else 3,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it) } },
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        shape = RoundedCornerShape(Glass.controlRadius),
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        colors = glassTextFieldColors()
    )
}

@Composable
fun CockpitNumericInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    suffix: String? = null,
    enabled: Boolean = true,
    maxLength: Int = 9
) {
    OutlinedTextField(
        value = value,
        onValueChange = { next -> onValueChange(next.filter { it.isDigit() }.take(maxLength)) },
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        suffix = suffix?.let { { Text(it) } },
        singleLine = true,
        enabled = enabled,
        isError = error != null,
        supportingText = error?.let { { Text(it) } },
        shape = RoundedCornerShape(Glass.controlRadius),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        colors = glassTextFieldColors()
    )
}

@Composable
fun CockpitNumberPad(
    value: String,
    onValueChange: (String) -> Unit,
    onDone: () -> Unit,
    enabled: Boolean = true,
    maxLength: Int = 9
) {
    val rows = listOf(
        listOf("1", "2", "3"),
        listOf("4", "5", "6"),
        listOf("7", "8", "9"),
        listOf(BACKSPACE, "0", DONE)
    )
    val backspaceText = stringResource(R.string.cockpit_clear)
    val doneText = stringResource(R.string.cockpit_done)
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        rows.forEach { row ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                row.forEach { key ->
                    val description = when (key) {
                        BACKSPACE -> backspaceText
                        DONE -> doneText
                        else -> key
                    }
                    Box(
                        Modifier.weight(1f).heightIn(min = Glass.stepperButtonSize)
                            .clip(RoundedCornerShape(Glass.controlRadius))
                            .background(Glass.surface(strong = true))
                            .border(BorderStroke(Glass.rimWidth, Glass.outline()),
                                RoundedCornerShape(Glass.controlRadius))
                            .clickable(enabled = enabled, role = Role.Button) {
                                when (key) {
                                    BACKSPACE -> onValueChange(value.dropLast(1))
                                    DONE -> onDone()
                                    else -> if (value.length < maxLength) onValueChange(value + key)
                                }
                            }
                            .semantics { contentDescription = description }
                            .padding(vertical = 14.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        when (key) {
                            BACKSPACE -> Icon(painterResource(R.drawable.ic_keypad_backspace), null,
                                Modifier.size(22.dp))
                            DONE -> Icon(painterResource(R.drawable.ic_check), null,
                                Modifier.size(22.dp), tint = MaterialTheme.colorScheme.primary)
                            else -> Text(key, style = MaterialTheme.typography.titleLarge)
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CockpitBottomSheet(
    title: String,
    onDismiss: () -> Unit,
    content: @Composable () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = Color.Transparent,
        contentColor = MaterialTheme.colorScheme.onSurface,
        dragHandle = {
            Box(Modifier.fillMaxWidth().padding(vertical = 12.dp), contentAlignment = Alignment.Center) {
                Box(Modifier.size(width = Glass.sheetHandleWidth, height = Glass.sheetHandleHeight)
                    .clip(Glass.pillShape).background(MaterialTheme.colorScheme.outline))
            }
        }
    ) {
        GlassPanel(
            modifier = Modifier.fillMaxWidth(),
            strong = true,
            shape = RoundedCornerShape(topStart = Glass.heroRadius, topEnd = Glass.heroRadius)
        ) {
            Column(Modifier.fillMaxWidth().padding(Glass.cardPadding)
                .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(Glass.sectionGap)) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(title, Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.titleLarge)
                    GlassIconButton(R.drawable.ic_close, stringResource(R.string.cockpit_close),
                        onClick = onDismiss)
                }
                content()
            }
        }
    }
}

@Composable
fun CockpitNotice(
    text: String,
    tone: CockpitNoticeTone = CockpitNoticeTone.NEUTRAL,
    iconRes: Int? = null
) {
    val container = when (tone) {
        CockpitNoticeTone.NEUTRAL -> Glass.surface()
        CockpitNoticeTone.INFO -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = .72f)
        CockpitNoticeTone.WARNING -> MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = .82f)
        CockpitNoticeTone.ERROR -> MaterialTheme.colorScheme.errorContainer.copy(alpha = .82f)
    }
    val content = when (tone) {
        CockpitNoticeTone.ERROR -> MaterialTheme.colorScheme.onErrorContainer
        CockpitNoticeTone.WARNING -> MaterialTheme.colorScheme.onTertiaryContainer
        CockpitNoticeTone.INFO -> MaterialTheme.colorScheme.onPrimaryContainer
        CockpitNoticeTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
    }
    val resolvedIcon = iconRes ?: when (tone) {
        CockpitNoticeTone.ERROR, CockpitNoticeTone.WARNING -> R.drawable.ic_info
        CockpitNoticeTone.INFO -> R.drawable.ic_info
        CockpitNoticeTone.NEUTRAL -> R.drawable.ic_info
    }
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(Glass.controlRadius))
            .background(container)
            .border(BorderStroke(Glass.rimWidth, Glass.outline()),
                RoundedCornerShape(Glass.controlRadius))
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .semantics {
                if (tone == CockpitNoticeTone.ERROR) liveRegion = LiveRegionMode.Polite
            },
        verticalAlignment = Alignment.Top,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(painterResource(resolvedIcon), null, Modifier.size(20.dp), tint = content)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = content)
    }
}

@Composable
fun CockpitStatusPill(
    label: String,
    value: String? = null,
    iconRes: Int? = null,
    active: Boolean = false
) {
    Row(
        Modifier.heightIn(min = 36.dp).clip(Glass.pillShape)
            .background(if (active) MaterialTheme.colorScheme.primaryContainer.copy(alpha = .82f)
                else Glass.surface(strong = true))
            .border(BorderStroke(Glass.rimWidth, Glass.outline()), Glass.pillShape)
            .padding(horizontal = 12.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        iconRes?.let {
            Icon(painterResource(it), null, Modifier.size(16.dp),
                tint = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text(label, style = MaterialTheme.typography.labelMedium,
            color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                else MaterialTheme.colorScheme.onSurfaceVariant)
        value?.let {
            Text(it, style = MaterialTheme.typography.labelLarge,
                color = if (active) MaterialTheme.colorScheme.onPrimaryContainer
                    else MaterialTheme.colorScheme.onSurface)
        }
    }
}

private const val BACKSPACE = "\u232B"
private const val DONE = "\u2713"

