package com.gust4av033.appcopilotomoto.presentation.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.gust4av033.appcopilotomoto.GemmaDownloadPhase
import com.gust4av033.appcopilotomoto.GemmaDownloadState
import com.gust4av033.appcopilotomoto.R

@Composable
internal fun GemmaDownloadCard(model: GemmaDownloadState, busy: Boolean, download: () -> Unit, pause: () -> Unit) {
    SectionCard(stringResource(R.string.gemma_title)) {
        val status = when (model.phase) {
            GemmaDownloadPhase.UNAVAILABLE -> R.string.gemma_unsupported
            GemmaDownloadPhase.MISSING -> R.string.gemma_install_help
            GemmaDownloadPhase.DOWNLOADING -> R.string.gemma_downloading
            GemmaDownloadPhase.VERIFYING -> R.string.gemma_verifying
            GemmaDownloadPhase.PAUSING -> R.string.gemma_pausing
            GemmaDownloadPhase.PAUSED -> R.string.gemma_paused
            GemmaDownloadPhase.INSTALLED -> R.string.gemma_installed
            GemmaDownloadPhase.STORAGE -> R.string.gemma_storage
            GemmaDownloadPhase.NETWORK_ERROR -> R.string.gemma_network
            GemmaDownloadPhase.INVALID_FILE -> R.string.gemma_invalid
        }
        SupportingText(if (model.phase == GemmaDownloadPhase.DOWNLOADING || model.phase == GemmaDownloadPhase.PAUSED)
            stringResource(status, model.percent) else stringResource(status))

        when (model.phase) {
            GemmaDownloadPhase.UNAVAILABLE, GemmaDownloadPhase.INSTALLED, GemmaDownloadPhase.PAUSING -> Unit
            GemmaDownloadPhase.DOWNLOADING, GemmaDownloadPhase.VERIFYING ->
                ActionButton(stringResource(R.string.gemma_pause), onClick = pause)
            else -> {
                val label = when (model.phase) {
                    GemmaDownloadPhase.MISSING -> R.string.gemma_download
                    GemmaDownloadPhase.PAUSED -> R.string.gemma_resume
                    else -> R.string.gemma_retry
                }
                ActionButton(stringResource(label), primary = true, enabled = !busy,
                    disabledReason = stringResource(R.string.gemma_parked), onClick = download)
                SupportingText(stringResource(R.string.gemma_download_source))
            }
        }
    }
}
