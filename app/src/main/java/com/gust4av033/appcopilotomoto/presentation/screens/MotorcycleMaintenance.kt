@file:OptIn(androidx.compose.material3.ExperimentalMaterial3Api::class, androidx.compose.foundation.layout.ExperimentalLayoutApi::class)

package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.MaintenanceCompletionDraft
import com.gust4av033.appcopilotomoto.MaintenanceDraft
import com.gust4av033.appcopilotomoto.MaintenancePlan
import com.gust4av033.appcopilotomoto.MaintenancePlanDraft
import com.gust4av033.appcopilotomoto.MaintenancePlanStatus
import com.gust4av033.appcopilotomoto.MaintenanceRecord
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.afterService
import com.gust4av033.appcopilotomoto.fuelUsd
import com.gust4av033.appcopilotomoto.isValid
import com.gust4av033.appcopilotomoto.manualKilometers
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.SectionCard
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import java.time.LocalDate

/** Planes preventivos, formularios y tarjetas de mantenimiento. El estado vive en la UI. */

@Composable
internal fun MotorcycleMaintenanceContent(state: CopilotUiState, actions: CopilotActions, editable: Boolean,
    addingMaintenance: Boolean, onAddingMaintenanceChange: (Boolean) -> Unit) {
    val moto = state.motorcycle
    val profile = moto.data.profile ?: return
    val today = LocalDate.now()
    var addingPlan by rememberSaveable(profile.id) { mutableStateOf(false) }
    val activePlans = moto.data.maintenancePlans.filter { !it.cancelled }
    val cancelledPlans = moto.data.maintenancePlans.filter { it.cancelled }
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(stringResource(R.string.maintenance_plans_title), style = MaterialTheme.typography.titleLarge)
        SupportingText(stringResource(R.string.maintenance_plans_hint))
        if (activePlans.isEmpty()) SupportingText(stringResource(R.string.maintenance_plans_empty))
        if (!addingPlan) ActionButton(stringResource(R.string.maintenance_plan_add), enabled = editable, primary = activePlans.isEmpty()) {
            addingPlan = true
        }
        if (addingPlan) {
            MotoPanel {
                MaintenancePlanForm(null, state, actions, editable) { addingPlan = false }
            }
        }
        activePlans.forEach { plan ->
            androidx.compose.runtime.key(plan.id) {
                MaintenancePlanCard(plan, state, actions, editable, today)
            }
        }
        if (cancelledPlans.isNotEmpty()) {
            Text(stringResource(R.string.maintenance_plan_cancelled_badge), style = MaterialTheme.typography.titleMedium)
            cancelledPlans.forEach { plan ->
                androidx.compose.runtime.key(plan.id) {
                    MaintenancePlanCard(plan, state, actions, editable, today)
                }
            }
        }

        Text(stringResource(R.string.maintenance_done_title), style = MaterialTheme.typography.titleLarge)
        SupportingText(stringResource(R.string.motorcycle_maintenance_hint))
        if (moto.data.maintenance.isEmpty()) SupportingText(stringResource(R.string.motorcycle_maintenance_empty))
        if (!addingMaintenance) ActionButton(stringResource(R.string.motorcycle_add_maintenance), enabled = editable) {
            onAddingMaintenanceChange(true)
        }
        if (addingMaintenance) MotoPanel {
            MaintenanceForm(null, state, actions, editable) { onAddingMaintenanceChange(false) }
        }
        moto.data.maintenance.forEach { record ->
            androidx.compose.runtime.key(record.id) { MaintenanceCard(record, state, actions, editable) }
        }
    }
}

@Composable
private fun planNextSummary(plan: MaintenancePlan): String? {
    val parts = buildList {
        if (plan.intervalMonths != null) {
            plan.nextDueDate()?.let { add(stringResource(R.string.maintenance_plan_next_date, it.toString())) }
        }
        if (plan.intervalKmMeters != null) {
            plan.nextDueOdometerMeters()?.let {
                add(stringResource(R.string.maintenance_plan_next_km, manualKilometers(it)))
            }
        }
    }
    return parts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
}

@Composable
private fun planIntervalLabel(plan: MaintenancePlan): String = when {
    plan.intervalKmMeters != null && plan.intervalMonths != null ->
        stringResource(R.string.maintenance_plan_interval_both, manualKilometers(plan.intervalKmMeters), plan.intervalMonths)
    plan.intervalKmMeters != null ->
        stringResource(R.string.maintenance_plan_interval_km, manualKilometers(plan.intervalKmMeters))
    else -> stringResource(R.string.maintenance_plan_interval_months, plan.intervalMonths ?: 0)
}

@Composable
private fun planStatusLabel(status: MaintenancePlanStatus): String = stringResource(when (status) {
    MaintenancePlanStatus.DUE -> R.string.maintenance_plan_status_due
    MaintenancePlanStatus.UPCOMING -> R.string.maintenance_plan_status_upcoming
    MaintenancePlanStatus.UNKNOWN -> R.string.maintenance_plan_status_unknown
    MaintenancePlanStatus.CANCELLED -> R.string.maintenance_plan_cancelled_badge
})

@Composable
internal fun MaintenancePlanCard(plan: MaintenancePlan, state: CopilotUiState, actions: CopilotActions,
    editable: Boolean, today: LocalDate) {
    val bikeOdometer = state.motorcycle.data.profile?.odometerMeters
    val status = plan.status(today, bikeOdometer)
    var editing by rememberSaveable(plan.id) { mutableStateOf(false) }
    var completing by rememberSaveable(plan.id) { mutableStateOf(false) }
    var cancelling by rememberSaveable(plan.id) { mutableStateOf(false) }
    MotoPanel {
        Text(plan.title, style = MaterialTheme.typography.titleMedium)
        Text(planStatusLabel(status), style = MaterialTheme.typography.labelLarge,
            color = if (status == MaintenancePlanStatus.DUE) MaterialTheme.colorScheme.error
                else MaterialTheme.colorScheme.onSurfaceVariant)
        if (!plan.cancelled) {
            Text(planIntervalLabel(plan), style = MaterialTheme.typography.bodyMedium)
            val nextDate = plan.nextDueDate()
            val nextKm = plan.nextDueOdometerMeters()
            if (plan.intervalMonths != null) Text(nextDate?.let {
                stringResource(R.string.maintenance_plan_next_date, it.toString())
            } ?: stringResource(R.string.maintenance_plan_next_date_missing))
            if (plan.intervalKmMeters != null) Text(nextKm?.let {
                stringResource(R.string.maintenance_plan_next_km, manualKilometers(it))
            } ?: stringResource(R.string.maintenance_plan_next_km_missing))
            if (plan.intervalKmMeters != null && bikeOdometer == null)
                SupportingText(stringResource(R.string.maintenance_plan_next_km_current_missing))
            val lastDate = plan.lastServiceDate
            val lastOdometer = plan.lastServiceOdometerMeters
            if (lastDate != null) Text(stringResource(R.string.maintenance_plan_last_service, lastDate.toString()))
            if (lastOdometer != null) Text(stringResource(R.string.maintenance_plan_last_odo, manualKilometers(lastOdometer)))
            if (lastDate == null && lastOdometer == null)
                SupportingText(stringResource(R.string.maintenance_plan_no_baseline))
        }
        if (plan.notes.isNotBlank()) SupportingText(plan.notes)
        if (plan.cancelled) return@MotoPanel
        if (editing) MaintenancePlanForm(plan, state, actions, editable) { editing = false }
        else if (completing) MaintenanceCompletionForm(plan, state, actions, editable) { completing = false }
        else {
            ActionButton(stringResource(R.string.maintenance_plan_edit), enabled = editable) { editing = true }
            ActionButton(stringResource(R.string.maintenance_plan_complete), enabled = editable, primary = true) { completing = true }
            ActionButton(stringResource(R.string.maintenance_plan_cancel), enabled = editable, destructive = true) { cancelling = true }
        }
        if (cancelling && editable) AlertDialog(
            onDismissRequest = { cancelling = false },
            title = { Text(stringResource(R.string.maintenance_plan_cancel_confirm_title)) },
            text = { Text(stringResource(R.string.maintenance_plan_cancel_confirm_body, plan.title)) },
            confirmButton = { TextButton(onClick = {
                cancelling = false; actions.onCancelMaintenancePlan(plan.id)
            }) { Text(stringResource(R.string.maintenance_plan_cancel_confirm_action), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { cancelling = false }) { Text(stringResource(R.string.motorcycle_cancel)) } }
        )
    }
    LaunchedEffect(editable) { if (!editable) cancelling = false }
}

@Composable
private fun MaintenancePlanForm(plan: MaintenancePlan?, state: CopilotUiState, actions: CopilotActions,
    editable: Boolean, close: () -> Unit) {
    val bike = state.motorcycle.data.profile ?: return
    val key = plan?.id
    var title by rememberSaveable(key) { mutableStateOf(plan?.title.orEmpty()) }
    var notes by rememberSaveable(key) { mutableStateOf(plan?.notes.orEmpty()) }
    var intervalKm by rememberSaveable(key) { mutableStateOf(manualKilometers(plan?.intervalKmMeters)) }
    var intervalMonths by rememberSaveable(key) { mutableStateOf(plan?.intervalMonths?.toString().orEmpty()) }
    var lastDate by rememberSaveable(key) { mutableStateOf(plan?.lastServiceDate?.toString().orEmpty()) }
    var lastOdometer by rememberSaveable(key) { mutableStateOf(manualKilometers(plan?.lastServiceOdometerMeters)) }
    var pendingRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.motorcycle.revision, state.motorcycle.error) {
        if (state.motorcycle.error) pendingRevision = null
        else if (pendingRevision?.let { state.motorcycle.revision > it } == true) close()
    }
    val today = LocalDate.now()
    val draft = MaintenancePlanDraft(plan?.id, title, notes, intervalKm, intervalMonths, lastDate, lastOdometer, bike.id)
    val valid = draft.isValid(today)
    Text(stringResource(if (plan == null) R.string.maintenance_plan_add else R.string.maintenance_plan_edit),
        style = MaterialTheme.typography.titleMedium)
    MotoField(title, { title = it }, R.string.maintenance_plan_title_input, editable, max = 80)
    MotoField(notes, { notes = it }, R.string.maintenance_plan_notes_input, editable, max = 600, multiline = true)
    MotoField(intervalKm, { intervalKm = it }, R.string.maintenance_plan_interval_km_input, editable, max = 11, decimal = true)
    MotoField(intervalMonths, { intervalMonths = it }, R.string.maintenance_plan_interval_months_input, editable, max = 3, decimal = true)
    MotoField(lastDate, { lastDate = it }, R.string.maintenance_plan_last_date_input, editable, max = 10)
    MotoField(lastOdometer, { lastOdometer = it }, R.string.maintenance_plan_last_odo_input, editable, max = 11, decimal = true)
    SupportingText(stringResource(R.string.maintenance_plan_validation))
    ActionButton(stringResource(R.string.maintenance_plan_save), enabled = editable && valid, primary = true) {
        pendingRevision = state.motorcycle.revision
        actions.onSaveMaintenancePlan(draft)
    }
    ActionButton(stringResource(R.string.motorcycle_cancel), enabled = !state.motorcycle.working, onClick = close)
}

@Composable
private fun MaintenanceCompletionForm(plan: MaintenancePlan, state: CopilotUiState, actions: CopilotActions,
    editable: Boolean, close: () -> Unit) {
    val bike = state.motorcycle.data.profile ?: return
    val today = LocalDate.now()
    var date by rememberSaveable(plan.id) { mutableStateOf(today.toString()) }
    var odometer by rememberSaveable(plan.id) { mutableStateOf(manualKilometers(bike.odometerMeters)) }
    var notes by rememberSaveable(plan.id) { mutableStateOf("") }
    var parts by rememberSaveable(plan.id) { mutableStateOf("") }
    var labor by rememberSaveable(plan.id) { mutableStateOf("") }
    var pendingRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.motorcycle.revision, state.motorcycle.error) {
        if (state.motorcycle.error) pendingRevision = null
        else if (pendingRevision?.let { state.motorcycle.revision > it } == true) close()
    }
    val draft = MaintenanceCompletionDraft(plan.id, date, odometer, notes, parts, labor, bike.id)
    val valid = draft.isValid(plan, today)
    Text(stringResource(R.string.maintenance_completion_title), style = MaterialTheme.typography.titleMedium)
    Text(plan.title, style = MaterialTheme.typography.bodyLarge)
    MotoField(date, { date = it }, R.string.motorcycle_service_date_input, editable, max = 10)
    MotoField(odometer, { odometer = it }, R.string.maintenance_completion_odometer, editable, max = 11, decimal = true)
    MotoField(notes, { notes = it }, R.string.maintenance_completion_notes, editable, max = 600, multiline = true)
    MotoField(parts, { parts = it }, R.string.maintenance_completion_parts, editable, max = 9, decimal = true)
    MotoField(labor, { labor = it }, R.string.maintenance_completion_labor, editable, max = 9, decimal = true)
    val previewDay = draft.performedDate()?.takeIf { !it.isAfter(today) }
    if (previewDay != null) {
        val previewPlan = plan.afterService(previewDay, draft.odometerMeters())
        planNextSummary(previewPlan)?.let {
            SupportingText(stringResource(R.string.maintenance_completion_next_preview, it))
        }
    }
    SupportingText(stringResource(R.string.maintenance_completion_validation))
    ActionButton(stringResource(R.string.maintenance_completion_save), enabled = editable && valid, primary = true) {
        pendingRevision = state.motorcycle.revision
        actions.onCompleteMaintenancePlan(draft)
    }
    ActionButton(stringResource(R.string.motorcycle_cancel), enabled = !state.motorcycle.working, onClick = close)
}

@Composable
internal fun MaintenanceCard(record: MaintenanceRecord, state: CopilotUiState, actions: CopilotActions, editable: Boolean) {
    var editing by rememberSaveable { mutableStateOf(false) }
    var deleting by rememberSaveable { mutableStateOf(false) }
    SectionCard(record.title) {
        Text(stringResource(R.string.motorcycle_service_date, record.date.toString()))
        record.odometerMeters?.let { Text(stringResource(R.string.motorcycle_service_km, manualKilometers(it))) }
        if (record.notes.isNotBlank()) SupportingText(record.notes)
        record.partsCents?.let { Text(stringResource(R.string.maintenance_costs_parts, fuelUsd(it))) }
        record.laborCents?.let { Text(stringResource(R.string.maintenance_costs_labor, fuelUsd(it))) }
        record.totalCostCents?.let { Text(stringResource(R.string.maintenance_costs_total, fuelUsd(it))) }
            ?: SupportingText(stringResource(R.string.maintenance_costs_missing))
        if (record.planId != null) SupportingText(stringResource(R.string.maintenance_linked_plan))
        record.nextDate?.let { Text(stringResource(R.string.motorcycle_due_date, it.toString())) }
        record.nextOdometerMeters?.let { Text(stringResource(R.string.motorcycle_due_km, manualKilometers(it))) }
        if (record.isDue(LocalDate.now(), state.motorcycle.data.profile?.odometerMeters)) {
            Text(stringResource(R.string.motorcycle_due), style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error)
        }
        if (record.nextOdometerMeters != null && state.motorcycle.data.profile?.odometerMeters == null) {
            SupportingText(stringResource(R.string.motorcycle_due_km_unknown))
        }
        if (!editing) ActionButton(stringResource(R.string.motorcycle_edit_maintenance), enabled = editable) { editing = true }
        if (editing) MaintenanceForm(record, state, actions, editable) { editing = false }
        ActionButton(stringResource(R.string.motorcycle_delete_maintenance), enabled = editable, destructive = true) { deleting = true }
        if (deleting) AlertDialog(
            onDismissRequest = { deleting = false },
            title = { Text(stringResource(R.string.motorcycle_delete_maintenance)) },
            text = { Text(stringResource(R.string.motorcycle_delete_question, record.title)) },
            confirmButton = { TextButton(enabled = editable, onClick = {
                deleting = false; actions.onDeleteMaintenance(record.id)
            }) { Text(stringResource(R.string.motorcycle_delete_maintenance), color = MaterialTheme.colorScheme.error) } },
            dismissButton = { TextButton(onClick = { deleting = false }) { Text(stringResource(R.string.motorcycle_cancel)) } }
        )
    }
}

@Composable
internal fun MaintenanceForm(record: MaintenanceRecord?, state: CopilotUiState, actions: CopilotActions, editable: Boolean, close: () -> Unit) {
    var title by rememberSaveable(record?.id) { mutableStateOf(record?.title.orEmpty()) }
    var date by rememberSaveable(record?.id) { mutableStateOf(record?.date?.toString() ?: LocalDate.now().toString()) }
    var km by rememberSaveable(record?.id) { mutableStateOf(manualKilometers(record?.odometerMeters)) }
    var notes by rememberSaveable(record?.id) { mutableStateOf(record?.notes.orEmpty()) }
    var nextDate by rememberSaveable(record?.id) { mutableStateOf(record?.nextDate?.toString().orEmpty()) }
    var nextKm by rememberSaveable(record?.id) { mutableStateOf(manualKilometers(record?.nextOdometerMeters)) }
    var parts by rememberSaveable(record?.id) { mutableStateOf(record?.partsCents?.let(::fuelUsd).orEmpty()) }
    var labor by rememberSaveable(record?.id) { mutableStateOf(record?.laborCents?.let(::fuelUsd).orEmpty()) }
    var pendingRevision by rememberSaveable { mutableStateOf<Int?>(null) }
    LaunchedEffect(state.motorcycle.revision, state.motorcycle.error) {
        if (state.motorcycle.error) pendingRevision = null
        else if (pendingRevision?.let { state.motorcycle.revision > it } == true) close()
    }
    val draft = MaintenanceDraft(record?.id, title, date, km, notes, nextDate, nextKm,
        motorcycleId = state.motorcycle.data.profile?.id, partsUsd = parts, laborUsd = labor, planId = record?.planId)
    MotoField(title, { title = it }, R.string.motorcycle_service_title, editable, max = 80)
    MotoField(date, { date = it }, R.string.motorcycle_service_date_input, editable, max = 10)
    MotoField(km, { km = it }, R.string.motorcycle_service_km_input, editable, decimal = true)
    MotoField(notes, { notes = it }, R.string.motorcycle_service_notes, editable, max = 600, multiline = true)
    MotoField(parts, { parts = it }, R.string.maintenance_completion_parts, editable, max = 9, decimal = true)
    MotoField(labor, { labor = it }, R.string.maintenance_completion_labor, editable, max = 9, decimal = true)
    MotoField(nextDate, { nextDate = it }, R.string.motorcycle_due_date_input, editable, max = 10)
    MotoField(nextKm, { nextKm = it }, R.string.motorcycle_due_km_input, editable, decimal = true)
    SupportingText(stringResource(R.string.motorcycle_maintenance_validation))
    ActionButton(stringResource(R.string.motorcycle_save_maintenance), enabled = editable && draft.isValid(LocalDate.now()), primary = true) {
        pendingRevision = state.motorcycle.revision
        actions.onSaveMaintenance(draft)
    }
    ActionButton(stringResource(R.string.motorcycle_cancel), enabled = !state.motorcycle.working, onClick = close)
}

/** Vista compacta de solo lectura para «Estado de mi moto». */
@Composable
internal fun MotorcycleConditionContent(state: CopilotUiState) {
    val data = state.motorcycle.data
    val today = LocalDate.now()
    val activePlans = data.maintenancePlans.filter { !it.cancelled }
    SupportingText(stringResource(R.string.maintenance_plans_hint))
    if (activePlans.isEmpty() && data.maintenance.isEmpty())
        SupportingText(stringResource(R.string.motorcycle_maintenance_empty))
    activePlans.forEach { plan ->
        val status = plan.status(today, data.profile?.odometerMeters)
        MotoPanel {
            Text(plan.title, style = MaterialTheme.typography.titleMedium)
            Text(planStatusLabel(status), style = MaterialTheme.typography.labelLarge,
                color = if (status == MaintenancePlanStatus.DUE) MaterialTheme.colorScheme.error
                    else MaterialTheme.colorScheme.onSurfaceVariant)
            planNextSummary(plan)?.let { Text(it) }
        }
    }
    data.maintenance.take(5).forEach { record ->
        MotoPanel {
            Text(record.title, style = MaterialTheme.typography.titleMedium)
            Text(stringResource(R.string.motorcycle_service_date, record.date.toString()))
            record.totalCostCents?.let { Text(stringResource(R.string.maintenance_costs_total, fuelUsd(it))) }
        }
    }
}
