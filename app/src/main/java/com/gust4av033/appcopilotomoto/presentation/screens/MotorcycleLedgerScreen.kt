@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.LedgerCategory
import com.gust4av033.appcopilotomoto.LedgerItem
import com.gust4av033.appcopilotomoto.LedgerSource
import com.gust4av033.appcopilotomoto.LogCategory
import com.gust4av033.appcopilotomoto.LogEntry
import com.gust4av033.appcopilotomoto.LogEntryDraft
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.buildLedger
import com.gust4av033.appcopilotomoto.filterLedger
import com.gust4av033.appcopilotomoto.fuelLiters
import com.gust4av033.appcopilotomoto.fuelUsd
import com.gust4av033.appcopilotomoto.isValid
import com.gust4av033.appcopilotomoto.ledgerMonthlyTotals
import com.gust4av033.appcopilotomoto.manualKilometers
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

@Composable
private fun ledgerCategoryLabel(category: LedgerCategory): String = stringResource(when (category) {
    LedgerCategory.FUEL -> R.string.ledger_category_fuel
    LedgerCategory.MAINTENANCE -> R.string.ledger_category_maintenance
    LedgerCategory.PARTS_ACCESSORIES -> R.string.ledger_category_parts
    LedgerCategory.INSURANCE -> R.string.ledger_category_insurance
    LedgerCategory.DOCUMENTS -> R.string.ledger_category_documents
    LedgerCategory.PARKING_TOLLS -> R.string.ledger_category_parking
    LedgerCategory.OTHER -> R.string.ledger_category_other
})

@Composable
private fun logCategoryLabel(category: LogCategory): String = ledgerCategoryLabel(when (category) {
    LogCategory.PARTS_ACCESSORIES -> LedgerCategory.PARTS_ACCESSORIES
    LogCategory.INSURANCE -> LedgerCategory.INSURANCE
    LogCategory.DOCUMENTS -> LedgerCategory.DOCUMENTS
    LogCategory.PARKING_TOLLS -> LedgerCategory.PARKING_TOLLS
    LogCategory.OTHER -> LedgerCategory.OTHER
})

@Composable
private fun ledgerSourceLabel(source: LedgerSource): String = stringResource(when (source) {
    LedgerSource.FUEL -> R.string.ledger_source_fuel
    LedgerSource.MAINTENANCE -> R.string.ledger_source_maintenance
    LedgerSource.MANUAL -> R.string.ledger_source_manual
})

@Composable
private fun LedgerItemCard(item: LedgerItem, entry: LogEntry?, state: CopilotUiState, actions: CopilotActions,
    editable: Boolean) {
    var editing by rememberSaveable(item.id) { mutableStateOf(false) }
    var deleting by rememberSaveable(item.id) { mutableStateOf(false) }
    MotoPanel {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top) {
            Text(ledgerCategoryLabel(item.category), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary, modifier = Modifier.weight(1f))
            Text(item.date.toString(), style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (item.source == LedgerSource.MANUAL && item.title.isNotBlank()) {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        } else if (item.source == LedgerSource.FUEL) {
            Text(stringResource(R.string.ledger_item_fuel_title), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
            item.fuelVolumeMl?.let {
                SupportingText(stringResource(R.string.ledger_fuel_volume, fuelLiters(it)))
            }
        } else {
            Text(item.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }
        item.amountCents?.let {
            Text(stringResource(R.string.ledger_amount, fuelUsd(it)), style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold)
        } ?: SupportingText(stringResource(R.string.ledger_no_cost))
        item.odometerMeters?.let {
            SupportingText(stringResource(R.string.ledger_odometer, manualKilometers(it)))
        }
        if (item.notes.isNotBlank()) SupportingText(item.notes)
        SupportingText(stringResource(when (item.source) {
            LedgerSource.FUEL -> R.string.ledger_source_from_fuel
            LedgerSource.MAINTENANCE -> R.string.ledger_source_from_maintenance
            LedgerSource.MANUAL -> R.string.ledger_source_manual_note
        }))
        if (item.source == LedgerSource.MANUAL && entry != null) {
            if (editing) {
                LogEntryForm(entry, state, actions, editable) { editing = false }
            } else {
                ActionButton(stringResource(R.string.ledger_edit), enabled = editable) { editing = true }
            }
            ActionButton(stringResource(R.string.ledger_delete), enabled = editable, destructive = true) {
                deleting = true
            }
            if (deleting) AlertDialog(
                onDismissRequest = { deleting = false },
                title = { Text(stringResource(R.string.ledger_delete_title)) },
                text = { Text(stringResource(R.string.ledger_delete_body, entry.title)) },
                confirmButton = { TextButton(enabled = editable, onClick = {
                    deleting = false
                    actions.onDeleteLogEntry(entry.id)
                }) { Text(stringResource(R.string.ledger_delete), color = MaterialTheme.colorScheme.error) } },
                dismissButton = { TextButton(onClick = { deleting = false }) {
                    Text(stringResource(R.string.motorcycle_cancel))
                } }
            )
            LaunchedEffect(state.motorcycle.revision) { if (state.motorcycle.error) deleting = false }
        }
    }
}

@Composable
internal fun MotorcycleLogContent(state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    val moto = state.motorcycle
    val bike = moto.data.profile ?: return
    val items = remember(moto.data) { buildLedger(moto.data) }
    val entriesById = remember(moto.data.logEntries) { moto.data.logEntries.associateBy { it.id } }
    var source by rememberSaveable(bike.id) { mutableStateOf<LedgerSource?>(null) }
    var category by rememberSaveable(bike.id) { mutableStateOf<LedgerCategory?>(null) }
    var adding by rememberSaveable(bike.id) { mutableStateOf(false) }
    var limit by rememberSaveable(bike.id) { mutableStateOf(20) }

    SupportingText(stringResource(R.string.ledger_intro))
    MotoPanel {
        Text(pluralStringResource(R.plurals.ledger_count, items.size, items.size),
            style = MaterialTheme.typography.titleMedium)
        if (items.isEmpty()) SupportingText(stringResource(R.string.ledger_empty))
    }
    if (items.isNotEmpty()) {
        MotoPanel {
            Text(stringResource(R.string.ledger_filter_source), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(source == null, { source = null },
                    label = { Text(stringResource(R.string.ledger_source_all)) })
                LedgerSource.entries.forEach { option ->
                    FilterChip(source == option, { source = option },
                        label = { Text(ledgerSourceLabel(option)) })
                }
            }
            Text(stringResource(R.string.ledger_filter_category), style = MaterialTheme.typography.labelLarge)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                FilterChip(category == null, { category = null },
                    label = { Text(stringResource(R.string.ledger_category_all)) })
                LedgerCategory.entries.forEach { option ->
                    FilterChip(category == option, { category = option },
                        label = { Text(ledgerCategoryLabel(option)) })
                }
            }
        }
    }

    if (!adding) ActionButton(stringResource(R.string.ledger_add), enabled = editable, primary = true) {
        adding = true
    }
    if (adding) MotoPanel {
        LogEntryForm(null, state, actions, editable) { adding = false }
    }

    val filtered = filterLedger(items, source, category)
    if (items.isNotEmpty() && filtered.isEmpty()) SupportingText(stringResource(R.string.ledger_no_results))
    filtered.take(limit).forEach { item ->
        key(item.id) {
            LedgerItemCard(item, entriesById[item.id.removePrefix("manual:")], state, actions, editable)
        }
    }
    if (filtered.size > limit) ActionButton(stringResource(R.string.ledger_show_more)) { limit += 20 }
}

@Composable
private fun LogEntryForm(entry: LogEntry?, state: CopilotUiState, actions: CopilotActions,
    editable: Boolean, close: () -> Unit) {
    val bike = state.motorcycle.data.profile ?: return
    val key = entry?.id
    var title by rememberSaveable(key) { mutableStateOf(entry?.title.orEmpty()) }
    var date by rememberSaveable(key) { mutableStateOf(entry?.date?.toString() ?: LocalDate.now().toString()) }
    var odometer by rememberSaveable(key) { mutableStateOf(manualKilometers(entry?.odometerMeters)) }
    var category by rememberSaveable(key) { mutableStateOf(entry?.category ?: LogCategory.OTHER) }
    var cost by rememberSaveable(key) { mutableStateOf(entry?.costCents?.let(::fuelUsd).orEmpty()) }
    var notes by rememberSaveable(key) { mutableStateOf(entry?.notes.orEmpty()) }
    var pendingRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.motorcycle.revision, state.motorcycle.error) {
        if (state.motorcycle.error) pendingRevision = null
        else if (pendingRevision?.let { state.motorcycle.revision > it } == true) close()
    }
    val today = LocalDate.now()
    val draft = LogEntryDraft(entry?.id, title, date, odometer, category, cost, notes, bike.id)
    Text(stringResource(if (entry == null) R.string.ledger_form_new else R.string.ledger_form_edit),
        style = MaterialTheme.typography.titleMedium)
    MotoField(title, { title = it }, R.string.ledger_form_title, editable, max = 80)
    MotoField(date, { date = it }, R.string.ledger_form_date, editable, max = 10)
    Text(stringResource(R.string.ledger_form_category), style = MaterialTheme.typography.labelLarge)
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)) {
        LogCategory.entries.forEach { option ->
            FilterChip(category == option, { category = option }, enabled = editable,
                label = { Text(logCategoryLabel(option)) })
        }
    }
    MotoField(odometer, { odometer = it }, R.string.ledger_form_odometer, editable, max = 11, decimal = true)
    MotoField(cost, { cost = it }, R.string.ledger_form_cost, editable, max = 9, decimal = true)
    MotoField(notes, { notes = it }, R.string.ledger_form_notes, editable, max = 600, multiline = true)
    SupportingText(stringResource(R.string.ledger_form_validation))
    ActionButton(stringResource(R.string.ledger_form_save), enabled = editable && draft.isValid(today),
        primary = true) {
        pendingRevision = state.motorcycle.revision
        actions.onSaveLogEntry(draft)
    }
    ActionButton(stringResource(R.string.motorcycle_cancel), enabled = !state.motorcycle.working, onClick = close)
}

@Composable
internal fun MotorcycleStatisticsContent(state: CopilotUiState) {
    val moto = state.motorcycle
    moto.data.profile ?: return
    val today = LocalDate.now()
    val summary = remember(moto.data, today) {
        val items = buildLedger(moto.data)
        com.gust4av033.appcopilotomoto.summarizeLedger(moto.data, today).copy(
            monthly = ledgerMonthlyTotals(items, today)
        )
    }
    SupportingText(stringResource(R.string.stats_intro))

    MotoPanel(strong = true) {
        Text(stringResource(R.string.stats_totals_title), style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold)
        if (summary.pricedCount == 0) SupportingText(stringResource(R.string.stats_no_costs))
        Text(stringResource(R.string.stats_all_time), style = MaterialTheme.typography.labelLarge)
        Text("$" + fuelUsd(summary.totalAllTimeCents), style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.stats_this_month), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$" + fuelUsd(summary.totalThisMonthCents), style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f)) {
                Text(stringResource(R.string.stats_this_year), style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("$" + fuelUsd(summary.totalThisYearCents), style = MaterialTheme.typography.titleMedium)
            }
        }
        if (summary.missingCostCount > 0) {
            SupportingText(stringResource(R.string.stats_missing_costs, summary.missingCostCount))
        }
    }

    MotoPanel {
        Text(stringResource(R.string.stats_cost_per_km_title), style = MaterialTheme.typography.titleMedium)
        val costPerKm = summary.costPerKm
        val distance = summary.distanceMeters
        if (costPerKm != null && distance != null) {
            Text(stringResource(R.string.stats_cost_per_km, String.format(Locale.getDefault(), "%.3f", costPerKm)),
                style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
            SupportingText(stringResource(R.string.stats_cost_per_km_basis,
                fuelUsd(summary.totalAllTimeCents), manualKilometers(distance)))
        } else {
            Text(stringResource(R.string.stats_cost_per_km_unavailable),
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    MotoPanel {
        Text(stringResource(R.string.stats_categories_title), style = MaterialTheme.typography.titleMedium)
        if (summary.categoryTotals.isEmpty()) {
            SupportingText(stringResource(R.string.stats_categories_empty))
        } else {
            LedgerCategory.entries.forEach { category ->
                summary.categoryTotals[category]?.let { cents ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(ledgerCategoryLabel(category), style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.weight(1f))
                        Text("$" + fuelUsd(cents), style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }

    MotoPanel {
        Text(stringResource(R.string.stats_chart_title), style = MaterialTheme.typography.titleMedium)
        SupportingText(stringResource(R.string.stats_chart_hint))
        val maxCents = summary.monthly.maxOfOrNull { it.cents } ?: 0L
        if (maxCents <= 0L) {
            SupportingText(stringResource(R.string.stats_chart_empty))
        } else {
            val formatter = DateTimeFormatter.ofPattern("MMM yyyy", Locale.getDefault())
            summary.monthly.forEach { month ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(month.month.atDay(1).format(formatter), style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.weight(1f))
                        Text("$" + fuelUsd(month.cents), style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold, textAlign = TextAlign.End)
                    }
                    if (month.cents > 0L) {
                        Box(Modifier.fillMaxWidth((month.cents.toFloat() / maxCents).coerceIn(0.02f, 1f))
                            .height(12.dp).clip(RoundedCornerShape(Glass.controlRadius))
                            .background(MaterialTheme.colorScheme.primary))
                    } else {
                        Box(Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(Glass.controlRadius))
                            .background(Glass.outline()))
                    }
                }
            }
        }
    }

    MotoPanel {
        Text(stringResource(R.string.stats_data_kind_title), style = MaterialTheme.typography.titleMedium)
        SupportingText(stringResource(R.string.stats_data_kind_manual))
        SupportingText(stringResource(R.string.stats_data_kind_calculated))
        SupportingText(stringResource(R.string.stats_data_kind_unavailable))
    }
}
