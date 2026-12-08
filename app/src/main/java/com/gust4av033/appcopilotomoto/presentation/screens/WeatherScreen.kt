package com.gust4av033.appcopilotomoto.presentation.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.gust4av033.appcopilotomoto.R
import com.gust4av033.appcopilotomoto.presentation.CopilotActions
import com.gust4av033.appcopilotomoto.presentation.CopilotUiState
import com.gust4av033.appcopilotomoto.presentation.components.MapWeatherDetails
import com.gust4av033.appcopilotomoto.presentation.components.NoticeTone
import com.gust4av033.appcopilotomoto.presentation.components.StatusPill
import com.gust4av033.appcopilotomoto.presentation.components.SupportingText
import com.gust4av033.appcopilotomoto.presentation.components.weatherStatus
import com.gust4av033.appcopilotomoto.presentation.theme.Glass
import com.gust4av033.appcopilotomoto.presentation.theme.GlassPanel

/** Una sola fuente y una sola tarjeta de clima para toda la app. */
fun LazyListScope.WeatherScreen(state: CopilotUiState, actions: CopilotActions) {
    item(key = "weather_screen") {
        WeatherBody(state, actions)
    }
}

@Composable
private fun WeatherBody(state: CopilotUiState, actions: CopilotActions) {
    val observation = state.weather.usable
    GlassPanel(modifier = Modifier.fillMaxWidth(), strong = true) {
        Column(Modifier.padding(Glass.panelPadding), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(stringResource(R.string.weather_screen_status),
                style = MaterialTheme.typography.titleMedium)
            StatusPill(stringResource(if (state.weather.enabled) weatherStatus(state) else R.string.weather_off_status),
                tone = when {
                observation != null && !state.weather.old -> NoticeTone.SUCCESS
                state.weather.failed -> NoticeTone.WARNING
                else -> NoticeTone.INFO
                })
            SupportingText(stringResource(R.string.weather_screen_scope))
            MapWeatherDetails(state, actions)
        }
    }
}
