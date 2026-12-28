package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.OdometerSource
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.eligibleTripMeters
import com.gust4av033.appcopilotomoto.manualKilometers
import com.gust4av033.appcopilotomoto.parseManualKilometers
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import java.text.DateFormat
import java.util.Date
import java.util.Locale

private fun dateLabel(ms: Long): String = DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT).format(Date(ms))
private fun distanceLabel(meters: Double): String = String.format(Locale.getDefault(), "%.2f", meters / 1000.0)

@Composable
internal fun MotorcycleMileageContent(state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    val moto = state.motorcycle
    val profile = moto.data.profile ?: return
    val readings = moto.data.odometerReadings
    val trips = moto.associatedTrips
    val current = profile.odometerMeters
    val appliedIds = readings.mapNotNull { it.tripId }.toSet()
    var editing by rememberSaveable(profile.id) { mutableStateOf(false) }
    var input by rememberSaveable(profile.id) { mutableStateOf(manualKilometers(current)) }
    var tripLimit by rememberSaveable(profile.id) { mutableStateOf(10) }
    var readingLimit by rememberSaveable(profile.id) { mutableStateOf(10) }
    var confirmId by rememberSaveable(profile.id) { mutableStateOf<String?>(null) }
    var confirmBase by rememberSaveable(profile.id) { mutableStateOf<Long?>(null) }
    val lastSource = readings.firstOrNull()?.source
    LaunchedEffect(editable, current, profile.id, moto.associatedTripsReadFailed) {
        if (!editable || current != confirmBase || moto.associatedTripsReadFailed) confirmId = null
    }

    MotoPanel(strong = true) {
        Text(profile.name, style = MaterialTheme.typography.labelLarge)
        Text(stringResource(R.string.motorcycle_odometer_short), style = MaterialTheme.typography.titleMedium)
        Text(current?.let { stringResource(R.string.motorcycle_km_value, manualKilometers(it)) }
            ?: stringResource(R.string.motorcycle_not_recorded), style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        SupportingText(stringResource(if (lastSource == OdometerSource.GPS_CONFIRMED)
            R.string.mileage_estimated_reading else R.string.mileage_manual_reading))
        if (!editing) ActionButton(stringResource(R.string.motorcycle_update_odometer), enabled = editable) {
            input = manualKilometers(current)
            editing = true
        } else {
            MotoField(input, { input = it }, R.string.motorcycle_odometer, editable, max = 11, decimal = true,
                error = input.isNotBlank() && parseManualKilometers(input) == null)
            SupportingText(stringResource(R.string.mileage_manual_baseline))
            ActionButton(stringResource(R.string.mileage_save_reading), enabled = editable && parseManualKilometers(input) != null, primary = true) {
                actions.onUpdateMotorcycleOdometer(profile.id, input)
                editing = false
            }
            TextButton(onClick = { editing = false }) { Text(stringResource(R.string.motorcycle_cancel)) }
        }
    }

    Text(stringResource(R.string.mileage_my_trips), style = MaterialTheme.typography.titleLarge)
    if (moto.associatedTripsReadFailed) {
        SupportingText(stringResource(R.string.motorcycle_gps_error))
        ActionButton(stringResource(R.string.motorcycle_retry), enabled = !moto.working, onClick = actions.onRefreshMotorcycle)
    } else {
        MotoPanel {
            Text(pluralStringResource(R.plurals.motorcycle_gps_value, trips.size,
                distanceLabel(trips.sumOf { it.distanceMeters }), trips.size), style = MaterialTheme.typography.titleMedium)
            if (trips.isEmpty()) SupportingText(stringResource(R.string.mileage_empty_trips))
            if (moto.unassignedTripCount > 0) SupportingText(stringResource(R.string.mileage_unassigned, moto.unassignedTripCount))
            SupportingText(stringResource(R.string.mileage_eligible_hint))
        }
        trips.take(tripLimit).forEach { trip -> key(trip.id) {
            val delta = eligibleTripMeters(trip, profile.id, current, readings)
            MotoPanel {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(stringResource(R.string.motorcycle_km_value, distanceLabel(trip.distanceMeters)),
                        modifier = Modifier.weight(1f), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                    Text(stringResource(R.string.mileage_duration, trip.durationMs / 60_000), style = MaterialTheme.typography.labelLarge)
                }
                SupportingText(dateLabel(trip.startedAtEpochMs))
                when {
                    trip.id in appliedIds -> SupportingText(stringResource(R.string.mileage_applied))
                    delta != null -> ActionButton(stringResource(R.string.mileage_review_trip), enabled = editable) {
                        confirmBase = current
                        confirmId = trip.id
                    }
                    else -> SupportingText(stringResource(R.string.mileage_trip_ineligible))
                }
            }
        } }
        if (trips.size > tripLimit) ActionButton(stringResource(R.string.mileage_show_more)) { tripLimit += 10 }
    }
    if (state.tripActive) SupportingText(stringResource(R.string.motorcycle_gps_completed_only))

    HorizontalDivider()
    Text(stringResource(R.string.mileage_reading_history), style = MaterialTheme.typography.titleLarge)
    if (readings.isEmpty()) SupportingText(stringResource(R.string.mileage_empty_readings))
    else SupportingText(stringResource(R.string.mileage_reading_retention))
    readings.take(readingLimit).forEach { reading -> key(reading.id) {
        MotoPanel {
            Text(reading.valueMeters?.let { stringResource(R.string.motorcycle_km_value, manualKilometers(it)) }
                ?: stringResource(R.string.motorcycle_not_recorded), style = MaterialTheme.typography.titleMedium)
            SupportingText(stringResource(when (reading.source) {
                OdometerSource.MANUAL -> R.string.mileage_source_manual
                OdometerSource.LEGACY -> R.string.mileage_source_legacy
                OdometerSource.GPS_CONFIRMED -> R.string.mileage_source_gps
            }))
            reading.deltaMeters?.let { SupportingText(stringResource(R.string.mileage_added, manualKilometers(it))) }
            SupportingText(reading.recordedAtMs?.let(::dateLabel) ?: stringResource(R.string.mileage_unknown_date))
        }
    } }
    if (readings.size > readingLimit) ActionButton(stringResource(R.string.mileage_show_more)) { readingLimit += 10 }

    // A changed motorcycle, reading, trip or driving state invalidates the confirmation.
    val selected = trips.find { it.id == confirmId }
    val base = confirmBase
    val delta = selected?.let { eligibleTripMeters(it, profile.id, current, readings) }
    if (selected != null && base != null && current == base && delta != null && editable && !moto.associatedTripsReadFailed) {
        AlertDialog(onDismissRequest = { confirmId = null },
            title = { Text(stringResource(R.string.mileage_confirm_title)) },
            text = { Text(stringResource(R.string.mileage_confirm_body, manualKilometers(base),
                manualKilometers(delta), manualKilometers(base + delta))) },
            confirmButton = { TextButton(onClick = {
                actions.onApplyMotorcycleTrip(profile.id, selected.id, base)
                confirmId = null
            }) { Text(stringResource(R.string.mileage_confirm_add)) } },
            dismissButton = { TextButton(onClick = { confirmId = null }) { Text(stringResource(R.string.motorcycle_cancel)) } })
    }
}
