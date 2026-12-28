package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.FuelDraft
import com.gust4av033.appcopilotomoto.FuelRecord
import com.gust4av033.appcopilotomoto.FuelUnit
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.fuelLiters
import com.gust4av033.appcopilotomoto.fuelRecordsChronological
import com.gust4av033.appcopilotomoto.fuelUsd
import com.gust4av033.appcopilotomoto.manualKilometers
import com.gust4av033.appcopilotomoto.parseFuelVolume
import com.gust4av033.appcopilotomoto.summarizeFuel
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import java.time.LocalDate
import java.util.Locale

private fun number(value: Double, decimals: Int = 1): String =
    String.format(Locale.getDefault(), "%.${decimals}f", value)

@Composable
internal fun MotorcycleFuelContent(state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    val moto = state.motorcycle
    val bike = moto.data.profile ?: return
    val fuel = moto.data.fuel
    val summary = remember(fuel, bike.odometerMeters) { summarizeFuel(fuel, bike.odometerMeters) }
    var adding by rememberSaveable(bike.id) { mutableStateOf(false) }
    var editingId by rememberSaveable(bike.id) { mutableStateOf<Long?>(null) }
    var deletingId by rememberSaveable(bike.id) { mutableStateOf<Long?>(null) }
    var showCapacity by rememberSaveable(bike.id) { mutableStateOf(false) }
    var limit by rememberSaveable(bike.id) { mutableStateOf(10) }

    MotoPanel(strong = true) {
        Text(bike.name, style = MaterialTheme.typography.labelLarge)
        Text(stringResource(R.string.fuel_range), style = MaterialTheme.typography.titleMedium)
        Text(summary.rangeKm?.let { stringResource(R.string.motorcycle_km_value, number(it, 0)) }
            ?: stringResource(R.string.motorcycle_not_recorded),
            style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        if (summary.remainingLiters != null && summary.remainingFraction != null) {
            Text(stringResource(R.string.fuel_remaining, number(summary.remainingLiters), number(summary.remainingFraction * 100, 0)),
                style = MaterialTheme.typography.titleMedium)
            androidx.compose.material3.LinearProgressIndicator(
                progress = { summary.remainingFraction.toFloat().coerceIn(0f, 1f) },
                modifier = Modifier.fillMaxWidth())
            if (summary.remainingFraction <= 0.20)
                Text(stringResource(R.string.fuel_low), color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.titleSmall)
        } else SupportingText(stringResource(R.string.fuel_range_requirements))
        SupportingText(stringResource(R.string.fuel_estimate_warning))
        bike.odometerMeters?.let {
            SupportingText(stringResource(R.string.fuel_based_on_km, manualKilometers(it)))
        }
    }

    MotoPanel {
        Text(stringResource(R.string.fuel_consumption), style = MaterialTheme.typography.titleLarge)
        Text(summary.kmPerLiter?.let { stringResource(R.string.fuel_km_per_liter, number(it)) }
            ?: stringResource(R.string.fuel_need_full), style = MaterialTheme.typography.headlineSmall)
        SupportingText(stringResource(R.string.fuel_intervals, summary.intervalCount))
        summary.kmPerLiter?.let { SupportingText(stringResource(R.string.fuel_l_per_100, number(100 / it, 2))) }
        Text(summary.costPerKm?.let { stringResource(R.string.fuel_cost_per_km, number(it, 3)) }
            ?: stringResource(R.string.fuel_cost_unavailable))
        Text(summary.totalPaidCents?.let { stringResource(R.string.fuel_total_paid, fuelUsd(it)) }
            ?: stringResource(R.string.fuel_no_costs))
        Text(stringResource(R.string.fuel_total_volume, fuelLiters(summary.totalVolumeMl)))
        if (summary.missingCostCount > 0) SupportingText(stringResource(R.string.fuel_missing_costs, summary.missingCostCount))
    }

    MotoPanel {
        Text(stringResource(R.string.fuel_tank), style = MaterialTheme.typography.titleMedium)
        Text(fuel.tankCapacityMl?.let { stringResource(R.string.fuel_volume_l, fuelLiters(it)) }
            ?: stringResource(R.string.motorcycle_not_recorded), style = MaterialTheme.typography.titleLarge)
        SupportingText(stringResource(R.string.fuel_tank_hint))
        if (showCapacity) FuelCapacityForm(state, actions, editable) { showCapacity = false }
        else ActionButton(stringResource(R.string.fuel_edit_tank), enabled = editable) { showCapacity = true }
    }

    Text(stringResource(R.string.fuel_history), style = MaterialTheme.typography.titleLarge)
    if (!adding && editingId == null) ActionButton(stringResource(R.string.fuel_add), enabled = editable, primary = true) { adding = true }
    if (adding) MotoPanel { FuelForm(null, state, actions, editable) { adding = false } }
    if (fuel.records.isEmpty()) SupportingText(stringResource(R.string.fuel_empty))
    fuel.records.take(limit).forEach { record -> key(record.id) {
        MotoPanel {
            Text(stringResource(if (record.full) R.string.fuel_full else R.string.fuel_partial),
                style = MaterialTheme.typography.labelLarge)
            Text(stringResource(R.string.fuel_volume_l, fuelLiters(record.volumeMl)),
                style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            record.paidCents?.let {
                Text(stringResource(R.string.fuel_paid_value, fuelUsd(it)))
                SupportingText(stringResource(R.string.fuel_price_l, number(it / 100.0 / (record.volumeMl / 1000.0), 3)))
            }
            SupportingText(stringResource(R.string.fuel_receipt_details, record.date.toString(), manualKilometers(record.odometerMeters)))
            if (editingId == record.id) FuelForm(record, state, actions, editable) { editingId = null }
            else ActionButton(stringResource(R.string.fuel_edit), enabled = editable && !adding && editingId == null) {
                editingId = record.id
            }
            ActionButton(stringResource(R.string.fuel_delete), enabled = editable && editingId == null && !adding, destructive = true) {
                deletingId = record.id
            }
        }
    } }
    if (fuel.records.size > limit) ActionButton(stringResource(R.string.mileage_show_more)) { limit += 10 }

    deletingId?.let { id ->
        if (editable && fuel.records.any { it.id == id }) AlertDialog(
            onDismissRequest = { deletingId = null }, title = { Text(stringResource(R.string.fuel_delete)) },
            text = { Text(stringResource(R.string.fuel_delete_hint)) },
            confirmButton = { TextButton(onClick = { deletingId = null; actions.onDeleteFuel(bike.id, id) }) {
                Text(stringResource(R.string.fuel_delete), color = MaterialTheme.colorScheme.error)
            } }, dismissButton = { TextButton(onClick = { deletingId = null }) { Text(stringResource(R.string.motorcycle_cancel)) } })
    }
    LaunchedEffect(editable) { if (!editable) deletingId = null }
}

@Composable
private fun FuelCapacityForm(state: CopilotUiState, actions: CopilotActions, editable: Boolean, close: () -> Unit) {
    val moto = state.motorcycle
    val bike = moto.data.profile ?: return
    var capacity by rememberSaveable(bike.id) { mutableStateOf(moto.data.fuel.tankCapacityMl?.let(::fuelLiters).orEmpty()) }
    var pending by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(moto.revision, moto.error) {
        if (moto.error) pending = null
        else if (pending?.let { moto.revision > it } == true) close()
    }
    MotoField(capacity, { capacity = it }, R.string.fuel_capacity_l, editable, max = 7, decimal = true)
    SupportingText(stringResource(R.string.fuel_capacity_validation))
    ActionButton(stringResource(R.string.fuel_save_tank), enabled = editable && (capacity.isBlank() || parseFuelVolume(capacity) != null), primary = true) {
        pending = moto.revision
        actions.onSaveFuelCapacity(bike.id, capacity)
    }
    ActionButton(stringResource(R.string.motorcycle_cancel), enabled = !moto.working, onClick = close)
}

@Composable
private fun FuelForm(record: FuelRecord?, state: CopilotUiState, actions: CopilotActions, editable: Boolean, close: () -> Unit) {
    val moto = state.motorcycle
    val bike = moto.data.profile ?: return
    var date by rememberSaveable(record?.id) { mutableStateOf(record?.date?.toString() ?: LocalDate.now().toString()) }
    var km by rememberSaveable(record?.id) { mutableStateOf(manualKilometers(record?.odometerMeters ?: bike.odometerMeters)) }
    var volume by rememberSaveable(record?.id) { mutableStateOf(record?.volumeMl?.let(::fuelLiters).orEmpty()) }
    var unit by rememberSaveable(record?.id) { mutableStateOf(FuelUnit.LITERS) }
    var cost by rememberSaveable(record?.id) { mutableStateOf(record?.paidCents?.let(::fuelUsd).orEmpty()) }
    var full by rememberSaveable(record?.id) { mutableStateOf(record?.full ?: false) }
    var update by rememberSaveable(record?.id) { mutableStateOf(false) }
    var pending by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(moto.revision, moto.error) {
        if (moto.error) pending = null
        else if (pending?.let { moto.revision > it } == true) close()
    }
    val today = LocalDate.now()
    val draft = FuelDraft(bike.id, record?.id, date, km, volume, unit, cost, full, update)
    val parsed = draft.toRecord(today)
    val others = moto.data.fuel.records.filter { it.id != record?.id }
    val valid = parsed != null && fuelRecordsChronological(others + parsed) &&
        others.none { it.copy(id = parsed.id) == parsed } &&
        (!update || (bike.odometerMeters?.let { parsed.odometerMeters >= it } != false &&
            others.all { parsed.odometerMeters >= it.odometerMeters }))
    Text(stringResource(if (record == null) R.string.fuel_add else R.string.fuel_edit), style = MaterialTheme.typography.titleMedium)
    MotoField(date, { date = it; if (it != today.toString()) update = false }, R.string.fuel_date, editable, max = 10)
    MotoField(km, { km = it }, R.string.fuel_odometer, editable, max = 11, decimal = true)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        ActionButton(stringResource(R.string.fuel_liters), modifier = Modifier.weight(1f), enabled = editable,
            primary = unit == FuelUnit.LITERS) { if (unit != FuelUnit.LITERS) volume = ""; unit = FuelUnit.LITERS }
        ActionButton(stringResource(R.string.fuel_gallons), modifier = Modifier.weight(1f), enabled = editable,
            primary = unit == FuelUnit.US_GALLONS) { if (unit != FuelUnit.US_GALLONS) volume = ""; unit = FuelUnit.US_GALLONS }
    }
    MotoField(volume, { volume = it }, if (unit == FuelUnit.LITERS) R.string.fuel_volume_input_l else R.string.fuel_volume_input_g,
        editable, max = 7, decimal = true)
    MotoField(cost, { cost = it }, R.string.fuel_cost_input, editable, max = 9, decimal = true)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Checkbox(checked = full, onCheckedChange = { full = it }, enabled = editable)
        Text(stringResource(R.string.fuel_full_checkbox))
    }
    if (record == null && date == today.toString()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Checkbox(checked = update, onCheckedChange = { update = it }, enabled = editable)
            Text(stringResource(R.string.fuel_register_odometer))
        }
        if (update) SupportingText(stringResource(R.string.fuel_odometer_warning))
    }
    SupportingText(stringResource(R.string.fuel_entry_hint))
    if (!valid && parsed != null) SupportingText(stringResource(R.string.fuel_entry_conflict))
    ActionButton(stringResource(R.string.fuel_save), enabled = editable && valid, primary = true) {
        pending = moto.revision
        actions.onSaveFuel(draft)
    }
    ActionButton(stringResource(R.string.motorcycle_cancel), enabled = !moto.working, onClick = close)
}
