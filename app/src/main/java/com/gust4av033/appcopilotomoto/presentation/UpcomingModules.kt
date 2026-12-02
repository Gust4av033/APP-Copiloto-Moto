package com.gust4av033.appcopilotomoto.presentation

import com.gust4av033.appcopilotomoto.R

/** Catálogo visual de módulos previstos. No representa capacidades implementadas. */
data class UpcomingModuleUi(val titleRes: Int, val descriptionRes: Int, val iconRes: Int)

val upcomingModules = listOf(
    UpcomingModuleUi(R.string.module_prepare_trip, R.string.module_prepare_trip_detail, R.drawable.ic_trip),
    UpcomingModuleUi(R.string.module_history, R.string.module_history_detail, R.drawable.ic_history)
)

/** Garage destinations without a backing store, explicitly presented as upcoming. */
val upcomingMotorcycleModules = listOf(
    UpcomingModuleUi(R.string.motorcycle_fuel, R.string.motorcycle_fuel_hint, R.drawable.ic_motorcycle),
    UpcomingModuleUi(R.string.motorcycle_statistics, R.string.motorcycle_statistics_hint, R.drawable.ic_history),
    UpcomingModuleUi(R.string.motorcycle_log, R.string.motorcycle_log_hint, R.drawable.ic_history),
    UpcomingModuleUi(R.string.motorcycle_garage, R.string.motorcycle_garage_hint, R.drawable.ic_motorcycle)
)
