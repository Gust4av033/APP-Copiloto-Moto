package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.MotorcycleCatalog
import com.gust4av033.appcopilotomoto.MotorcycleProfile
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.manualKilometers
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.ActionButton
import com.gust4av033.appcopilotomoto.presentation.components.MotorcycleIllustration
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.theme.Glass

/** A garage owns profiles; switching is an explicit local mutation, not a trip or audio action. */
@Composable
internal fun MotorcycleGarageSheet(
    state: CopilotUiState, actions: CopilotActions, editable: Boolean,
    onAdd: () -> Unit, onDismiss: () -> Unit
) {
    val moto = state.motorcycle
    val active = moto.data.profile?.id
    val available = moto.data.garage.filterNot { it.archived }.sortedByDescending { it.id == active }
    val archived = moto.data.garage.filter { it.archived }
    var confirmArchive by rememberSaveable { mutableStateOf<Long?>(null) }
    var pendingSelection by rememberSaveable { mutableStateOf<Long?>(null) }

    // A completed write, rather than a button press, decides what is active.
    LaunchedEffect(active, moto.error, moto.working) {
        if (moto.error) pendingSelection = null
        else if (!moto.working && pendingSelection != null && pendingSelection == active) {
            pendingSelection = null
            onDismiss()
        }
    }
    MotoSheet(stringResource(R.string.motorcycle_garage), onDismiss) {
        SupportingText(stringResource(R.string.motorcycle_garage_explanation))
        if (state.busy) SupportingText(stringResource(R.string.motorcycle_locked))
        if (moto.working) SupportingText(stringResource(R.string.motorcycle_loading))
        if (moto.error) {
            SupportingText(stringResource(moto.messageRes ?: R.string.motorcycle_save_error))
            ActionButton(stringResource(R.string.motorcycle_retry), enabled = !moto.working, onClick = actions.onRefreshMotorcycle)
        } else {
            moto.messageRes?.let { SupportingText(stringResource(it)) }
        }
        if (moto.data.garage.isEmpty()) SupportingText(stringResource(R.string.motorcycle_garage_empty))
        if (available.isEmpty() && archived.isNotEmpty()) SupportingText(stringResource(R.string.motorcycle_garage_no_active))
        ActionButton(stringResource(R.string.motorcycle_garage_add), primary = true, enabled = editable,
            modifier = Modifier.fillMaxWidth().testTag("moto_garage_add"), onClick = onAdd)
        SupportingText(stringResource(R.string.motorcycle_garage_add_hint))
        available.forEach { profile -> key(profile.id) {
            GarageProfile(profile, profile.id == active, editable,
                onActivate = { pendingSelection = profile.id; actions.onActivateMotorcycle(profile.id) },
                onArchive = { confirmArchive = profile.id }, onRestore = {})
        } }
        if (archived.isNotEmpty()) {
            Text(stringResource(R.string.motorcycle_garage_archived), style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold)
            SupportingText(stringResource(R.string.motorcycle_garage_restore_note))
            archived.forEach { profile -> key(profile.id) {
                GarageProfile(profile, false, editable, onActivate = {}, onArchive = {},
                    onRestore = { actions.onRestoreMotorcycle(profile.id) })
            } }
        }
    }
    moto.data.garage.firstOrNull { it.id == confirmArchive && !it.archived }?.let { profile ->
        AlertDialog(onDismissRequest = { confirmArchive = null },
            title = { Text(stringResource(R.string.motorcycle_garage_confirm_archive, profile.name)) },
            text = { Text(stringResource(R.string.motorcycle_garage_archive_detail)) },
            confirmButton = {
                TextButton(enabled = editable, onClick = {
                    confirmArchive = null
                    actions.onArchiveMotorcycle(profile.id)
                }) { Text(stringResource(R.string.motorcycle_garage_archive), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmArchive = null }) {
                Text(stringResource(R.string.motorcycle_cancel))
            } })
    }
}

@Composable
private fun GarageProfile(profile: MotorcycleProfile, active: Boolean, editable: Boolean,
    onActivate: () -> Unit, onArchive: () -> Unit, onRestore: () -> Unit) {
    val entry = MotorcycleCatalog.find(profile.catalogId)
    MotoPanel(strong = active, modifier = Modifier.testTag("moto_garage_profile_${profile.id}")) {
        Surface(shape = CircleShape, color = if (active) Glass.iconTint() else MaterialTheme.colorScheme.surfaceVariant) {
            Text(stringResource(when {
                active -> R.string.motorcycle_garage_active
                profile.archived -> R.string.motorcycle_garage_archived_state
                else -> R.string.motorcycle_garage_available
            }), modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                style = MaterialTheme.typography.labelMedium)
        }
        Text(profile.name, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Text(listOfNotNull(entry?.model ?: profile.model.takeIf { it.isNotBlank() },
            profile.year, profile.variant).joinToString(" · ").ifBlank { stringResource(R.string.motorcycle_unknown) },
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        if (!profile.archived) MotorcycleIllustration(profile.appearance, Modifier.fillMaxWidth(), profile.catalogId)
        Text(profile.odometerMeters?.let { stringResource(R.string.motorcycle_km_value, manualKilometers(it)) }
            ?: stringResource(R.string.motorcycle_not_recorded), style = MaterialTheme.typography.titleMedium)
        if (profile.archived) {
            ActionButton(stringResource(R.string.motorcycle_garage_restore), enabled = editable,
                modifier = Modifier.fillMaxWidth().testTag("moto_garage_restore_${profile.id}"), onClick = onRestore)
        } else {
            if (!active) ActionButton(stringResource(R.string.motorcycle_garage_activate), primary = true, enabled = editable,
                modifier = Modifier.fillMaxWidth().testTag("moto_garage_activate_${profile.id}"), onClick = onActivate)
            ActionButton(stringResource(R.string.motorcycle_garage_archive), destructive = true, enabled = editable,
                modifier = Modifier.fillMaxWidth().testTag("moto_garage_archive_${profile.id}"), onClick = onArchive)
        }
    }
}
