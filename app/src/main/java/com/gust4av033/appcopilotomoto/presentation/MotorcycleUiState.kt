package com.gust4av033.appcopilotomoto.presentation

import androidx.compose.ui.graphics.ImageBitmap
import com.gust4av033.appcopilotomoto.MotorcycleData
import com.gust4av033.appcopilotomoto.ObdAdapterOption
import com.gust4av033.appcopilotomoto.ObdFailure
import com.gust4av033.appcopilotomoto.StoredTrip

/** Estado transitorio de la conexión OBD-II; la configuración y el historial viven en SQLite. */
data class ObdRuntimeUiState(
    val adapters: List<ObdAdapterOption> = emptyList(),
    val adaptersLoaded: Boolean = false,
    val listingAdapters: Boolean = false,
    val reading: Boolean = false,
    val error: ObdFailure? = null,
    val adapterError: ObdFailure? = null
)

data class MotorcycleUiState(
    val data: MotorcycleData = MotorcycleData(),
    val loaded: Boolean = false,
    val working: Boolean = false,
    val error: Boolean = false,
    val messageRes: Int? = null,
    val photo: ImageBitmap? = null,
    val gpsDistanceMeters: Double? = null,
    val gpsTripCount: Int = 0,
    val gpsReadFailed: Boolean = false,
    val revision: Int = 0,
    val associatedTrips: List<StoredTrip> = emptyList(),
    val unassignedTripCount: Int = 0,
    val associatedTripsReadFailed: Boolean = false
)
