@file:OptIn(androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.gust4av033.appcopilotomoto.*
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.components.*
import com.gust4av033.appcopilotomoto.presentation.theme.CopilotBackdrop
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel

private val PaintDraftSaver = listSaver<MotorcyclePaintDraft, String>(
    save = { listOf(it.selectedId, it.initial.encodePaintDraft()) + it.history.map(MotorcycleAppearance::encodePaintDraft) },
    restore = { MotorcyclePaintDraft(decodePaintDraft(it[1]), it[0], it.drop(2).map(::decodePaintDraft)) }
)

@Composable
internal fun MotorcyclePaintEditor(
    initial: MotorcycleAppearance, catalogId: String?, enabled: Boolean, canSave: Boolean,
    working: Boolean, error: String?, onRetry: () -> Unit,
    onCancel: () -> Unit, onSave: (MotorcycleAppearance) -> Unit
) {
    Dialog(onDismissRequest = { if (!working) onCancel() }, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        MotorcyclePaintEditorContent(initial, catalogId, enabled, canSave, working, error, onRetry, onCancel, onSave)
    }
}

/** The one editor for the entire catalogue. Only the model's paint contract varies. */
@Composable
internal fun MotorcyclePaintEditorContent(
    initial: MotorcycleAppearance, catalogId: String?, enabled: Boolean = true, canSave: Boolean = true,
    working: Boolean = false, error: String? = null, onRetry: () -> Unit = {},
    onCancel: () -> Unit, onSave: (MotorcycleAppearance) -> Unit
) {
    val svg = MotorcycleSvgArtworks.find(catalogId)
    val parts = svg?.paintParts.orEmpty()
    var draft by rememberSaveable(catalogId, stateSaver = PaintDraftSaver) {
        mutableStateOf(MotorcyclePaintDraft(initial, parts.firstOrNull()?.id.orEmpty()))
    }
    var custom by rememberSaveable { mutableStateOf(false) }
    var gestureStart by remember { mutableStateOf<MotorcyclePaintDraft?>(null) }
    val selected = parts.firstOrNull { it.id == draft.selectedId } ?: parts.firstOrNull()
    val color = if (svg != null && selected != null) draft.appearance.partColor(svg.id, selected.id)
        ?: draft.appearance.body.color().toArgb().toLong().and(0xFFFFFFFFL) else 0L
    val selectedLabel = selected?.let { stringResource(it.labelRes) }
    val selectionDescription = selectedLabel?.let { stringResource(R.string.moto_paint_selected, it) }
    val active = enabled && !working
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
      CopilotBackdrop(Modifier.fillMaxSize()) {
        BoxWithConstraints(Modifier.fillMaxSize().safeDrawingPadding().padding(16.dp).testTag("moto_paint_editor")) {
            val landscape = maxWidth >= Glass.motorcycleEditorLandscapeBreakpoint && maxWidth > maxHeight
            val largeText = LocalDensity.current.fontScale > 1.3f
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    GlassIconButton(R.drawable.ic_moto_back, stringResource(R.string.moto_paint_cancel),
                        enabled = !working, onClick = onCancel)
                    Text(stringResource(R.string.moto_paint_title), Modifier.weight(1f), style = MaterialTheme.typography.titleLarge)
                }
                val preview: @Composable () -> Unit = {
                    GlassPanel(Modifier.fillMaxWidth(), strong = true,
                        shape = MaterialTheme.shapes.large) {
                        Column(Modifier.padding(8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            if (svg != null && selected != null) SvgMotorcycleIllustration(
                                draft.appearance, svg, MotorcycleCatalog.find(catalogId)?.model.orEmpty(),
                                Modifier.height(if (landscape || largeText) Glass.motorcycleEditorCompactPreviewHeight
                                    else Glass.motorcycleEditorPreviewHeight),
                                selectedPieceId = selected.id,
                                onSelectPiece = if (active) { id ->
                                    gestureStart = null; draft = draft.select(id, parts)
                                } else null
                            ) else MotorcycleIllustration(draft.appearance, Modifier.fillMaxWidth(), catalogId)
                            if (selectedLabel != null) Text(stringResource(R.string.moto_paint_piece, selectedLabel),
                                Modifier.testTag("moto_paint_selection").semantics {
                                    liveRegion = LiveRegionMode.Polite
                                    contentDescription = selectionDescription.orEmpty()
                                },
                                style = MaterialTheme.typography.titleMedium)
                        }
                    }
                }
                val controls: @Composable ColumnScope.() -> Unit = {
                    Column(Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState())
                        .testTag("moto_paint_controls"), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        error?.let {
                            Text(it, color = MaterialTheme.colorScheme.error)
                            ActionButton(stringResource(R.string.motorcycle_retry), enabled = !working, onClick = onRetry)
                        }
                        if (working) SupportingText(stringResource(R.string.motorcycle_loading))
                        if (!enabled && !working) SupportingText(stringResource(R.string.motorcycle_locked))
                        if (selected != null && svg != null) {
                            SupportingText(stringResource(R.string.moto_paint_hint))
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                parts.forEach { part ->
                                    FilterChip(selected = selected.id == part.id, enabled = active,
                                        onClick = { gestureStart = null; draft = draft.select(part.id, parts) },
                                        label = { Text(stringResource(part.labelRes)) },
                                        modifier = Modifier.heightIn(min = Glass.minTouchTarget).testTag("moto_part_${part.id}"))
                                }
                            }
                            Text(stringResource(R.string.moto_paint_quick), style = MaterialTheme.typography.titleMedium)
                            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                MotorcyclePaint.entries.forEach { paint ->
                                    val argb = paint.color().toArgb().toLong() and 0xFFFFFFFFL
                                    val label = stringResource(paint.label())
                                    Column(Modifier.widthIn(min = Glass.minTouchTarget)
                                        .selectable(color == argb, enabled = active, role = Role.RadioButton,
                                            onClick = { gestureStart = null; draft = draft.paint(svg.id, argb) })
                                        .testTag("moto_paint_${paint.name}").padding(4.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                        Box(Modifier.size(Glass.minTouchTarget).border(
                                            if (color == argb) Glass.motorcycleSelectionWidth else Glass.rimWidth,
                                            MaterialTheme.colorScheme.onSurface, CircleShape), contentAlignment = Alignment.Center) {
                                            Box(Modifier.size(Glass.motorcycleSwatchSize).background(paint.color(), CircleShape))
                                        }
                                        Text(label, style = MaterialTheme.typography.labelSmall)
                                        if (color == argb) Text(stringResource(R.string.motorcycle_selected_mark), style = MaterialTheme.typography.labelSmall)
                                    }
                                }
                            }
                            ActionButton(stringResource(R.string.moto_paint_custom), enabled = active, onClick = { custom = !custom })
                            if (custom) key(selected.id) {
                                VisualPaintPicker(color, active, onColor = { argb ->
                                    val base = gestureStart ?: draft.also { gestureStart = it }
                                    draft = base.paint(svg.id, argb)
                                }, onFinished = { gestureStart = null })
                            }
                        } else {
                            SupportingText(stringResource(R.string.moto_paint_legacy))
                            if (catalogId == null) {
                                Text(stringResource(R.string.motorcycle_visual_style), style = MaterialTheme.typography.titleMedium)
                                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    MotorcycleStyle.entries.forEach { style ->
                                        FilterChip(draft.appearance.style == style,
                                            { draft = draft.change(draft.appearance.copy(style = style)) }, enabled = active,
                                            label = { Text(stringResource(style.label())) }, modifier = Modifier.heightIn(min = Glass.minTouchTarget))
                                    }
                                }
                            }
                            PaintPicker(R.string.motorcycle_body_color, draft.appearance.body, active) {
                                draft = draft.change(draft.appearance.copy(body = it))
                            }
                            PaintPicker(R.string.motorcycle_accent_color, draft.appearance.accent, active) {
                                draft = draft.change(draft.appearance.copy(accent = it))
                            }
                        }
                        SupportingText(stringResource(R.string.moto_paint_restore_hint))
                        ActionButton(stringResource(R.string.motorcycle_discard), destructive = true, enabled = !working, onClick = onCancel)
                    }
                    PaintEditorActions(active, canSave, draft.canUndo, selected == null, largeText && !landscape,
                        onUndo = { gestureStart = null; draft = draft.undo() }, onRestore = {
                            gestureStart = null
                            draft = if (selected != null && svg != null) draft.restore(svg.id) else draft.change(draft.initial)
                        }, onSave = {
                            onSave(if (draft.appearance == draft.initial) draft.appearance else draft.appearance.copy(usePhoto = false))
                        })
                }
                if (landscape) Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    Box(Modifier.weight(1f)) { preview() }
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp), content = controls)
                } else {
                    preview()
                    controls()
                }
            }
        }
      }
    }
}

@Composable
private fun PaintEditorActions(enabled: Boolean, canSave: Boolean, canUndo: Boolean, legacy: Boolean,
    largeText: Boolean, onUndo: () -> Unit, onRestore: () -> Unit, onSave: () -> Unit) {
    val undo: @Composable (Modifier) -> Unit = { modifier ->
        ActionButton(stringResource(R.string.moto_paint_undo), enabled = enabled && canUndo,
            modifier = modifier.testTag("moto_paint_undo"), onClick = onUndo)
    }
    val restore: @Composable (Modifier) -> Unit = { modifier ->
        ActionButton(stringResource(if (legacy) R.string.moto_paint_restore_all else R.string.moto_paint_restore),
            enabled = enabled, modifier = modifier.testTag("moto_paint_restore"), onClick = onRestore)
    }
    val save: @Composable (Modifier) -> Unit = { modifier ->
        ActionButton(stringResource(R.string.moto_paint_save), enabled = enabled && canSave, primary = true,
            modifier = modifier.testTag("moto_paint_save"), onClick = onSave)
    }
    if (largeText) {
        restore(Modifier.fillMaxWidth())
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { undo(Modifier.weight(1f)); save(Modifier.weight(1f)) }
    } else {
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) { undo(Modifier.weight(1f)); restore(Modifier.weight(1f)) }
        save(Modifier.fillMaxWidth())
    }
}

/** HSV plane + accessible sliders. A complete gesture is one undo step. */
@Composable
private fun VisualPaintPicker(argb: Long, enabled: Boolean, onColor: (Long) -> Unit, onFinished: () -> Unit) {
    val hsv = remember { FloatArray(3).also { android.graphics.Color.colorToHSV(argb.toInt(), it) } }
    var hue by rememberSaveable { mutableFloatStateOf(hsv[0]) }
    var saturation by rememberSaveable { mutableFloatStateOf(hsv[1]) }
    var brightness by rememberSaveable { mutableFloatStateOf(hsv[2]) }
    // Keep the chosen hue when selecting black/gray; synchronize undo and quick colors.
    LaunchedEffect(argb) {
        android.graphics.Color.colorToHSV(argb.toInt(), hsv)
        if (hsv[1] > 0f && hsv[2] > 0f) hue = hsv[0]
        saturation = hsv[1]; brightness = hsv[2]
    }
    fun emit() { onColor(android.graphics.Color.HSVToColor(floatArrayOf(hue, saturation, brightness)).toLong() and 0xFFFFFFFFL) }
    val currentEmit by rememberUpdatedState(::emit)
    val currentFinish by rememberUpdatedState(onFinished)
    val hex = "#%06X".format(argb and 0xFFFFFFL)
    Text(stringResource(R.string.moto_paint_value, hex), style = MaterialTheme.typography.bodyMedium)
    Canvas(Modifier.fillMaxWidth().height(Glass.motorcyclePickerHeight).testTag("moto_paint_plane")
        .pointerInput(enabled) {
            if (enabled) detectTapGestures { p ->
                saturation = (p.x / size.width).coerceIn(0f, 1f); brightness = 1f - (p.y / size.height).coerceIn(0f, 1f)
                currentEmit(); currentFinish()
            }
        }.pointerInput(enabled) {
            if (enabled) detectDragGestures(onDragEnd = { currentFinish() }, onDragCancel = { currentFinish() }) { change, _ ->
                change.consume()
                saturation = (change.position.x / size.width).coerceIn(0f, 1f)
                brightness = 1f - (change.position.y / size.height).coerceIn(0f, 1f)
                currentEmit()
            }
        }) {
        drawRect(Brush.horizontalGradient(listOf(Glass.motorcyclePickerWhite, Color.hsv(hue, 1f, 1f))))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Glass.motorcyclePickerBlack)))
        val point = Offset(size.width * saturation, size.height * (1f - brightness))
        drawCircle(Glass.motorcycleSelectionInk, Glass.pageDot.toPx(), point)
        drawCircle(Glass.motorcycleSelectionLight, Glass.pageDot.toPx(), point,
            style = androidx.compose.ui.graphics.drawscope.Stroke(Glass.motorcycleSelectionWidth.toPx()))
    }
    val hueLabel = stringResource(R.string.moto_paint_hue)
    val saturationLabel = stringResource(R.string.moto_paint_saturation)
    val brightnessLabel = stringResource(R.string.moto_paint_brightness)
    Text(hueLabel)
    Slider(hue, { hue = it; emit() }, enabled = enabled, valueRange = 0f..360f, onValueChangeFinished = onFinished,
        modifier = Modifier.background(Brush.horizontalGradient(Glass.motorcyclePickerHues))
            .heightIn(min = Glass.minTouchTarget).semantics { contentDescription = hueLabel })
    Text(saturationLabel)
    Slider(saturation, { saturation = it; emit() }, enabled = enabled, onValueChangeFinished = onFinished,
        modifier = Modifier.heightIn(min = Glass.minTouchTarget).semantics { contentDescription = saturationLabel })
    Text(brightnessLabel)
    Slider(brightness, { brightness = it; emit() }, enabled = enabled, onValueChangeFinished = onFinished,
        modifier = Modifier.heightIn(min = Glass.minTouchTarget).semantics { contentDescription = brightnessLabel })
}
