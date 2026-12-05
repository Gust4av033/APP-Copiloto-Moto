package com.gust4av033.appcopilotomoto

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import com.gust4av033.appcopilotomoto.presentation.*
import com.gust4av033.appcopilotomoto.presentation.components.RoadRoutingCard
import com.gust4av033.appcopilotomoto.presentation.theme.*

/** Private, labelled UI-only fixture; never reads GPS, preferences, network, microphone or trip history. */
class RoadRouteCaptureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            CopilotTheme(darkTheme = intent.getBooleanExtra("dark", true)) {
                val density = LocalDensity.current
                CompositionLocalProvider(LocalDensity provides Density(density.density, intent.getFloatExtra("scale", 1f))) {
                    CopilotBackdrop {
                        Column(Modifier.fillMaxSize().safeDrawingPadding().padding(Glass.mapScreenInset).verticalScroll(rememberScrollState())) {
                            Text("PRUEBA DE UI · SIN GPS NI SERVIDOR", style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                color = androidx.compose.material3.MaterialTheme.colorScheme.onBackground)
                            RoadRoutingCard(CopilotUiState(), CopilotActions())
                        }
                    }
                }
            }
        }
    }
}
