package com.gust4av033.appcopilotomoto

/** Cooling / engine silhouette of a referenced model; no Compose dependency. */
enum class MotorcycleEngineStyle {
    AIR_VERTICAL,
    AIR_SEMI_VERTICAL,
    AIR_HORIZONTAL,
    LIQUID_COOLED
}

/** Handlebar variant of a referenced model; no Compose dependency. */
enum class MotorcycleHandlebarStyle {
    COMMUTER,
    SPORT_BAR,
    CLIP_ON,
    CRUISER
}

/**
 * Contrato de los datos de ilustración de un modelo: geometría literal (cadenas SVG en el
 * espacio de 360x210), ruedas, suspensión, frenos y rasgos mecánicos por modelo.
 * Los datos geométricos de cada modelo viven en `artwork/<Modelo>Artwork.kt`.
 * Partial visual references, not an assertion of exact OEM/year fidelity. See Mi Moto documentation.
 */
data class MotorcycleArtwork(
    val id: String,
    val tank: String,
    val side: String,
    val cowl: String,
    val rearRadius: Float,
    val frontRadius: Float,
    val spokes: Int,
    val monoshock: Boolean,
    val invertedFork: Boolean,
    val frontDisc: Boolean,
    val seat: String,
    val engine: String,
    val exhaust: String,
    val rearX: Float = 80f,
    val frontX: Float = 280f,
    val headX: Float = 234f,
    val headY: Float = 82f,
    val rearDisc: Boolean = false,
    val splitSpokes: Boolean = false,
    val rimStripe: Boolean = false,
    val forkGaiters: Boolean = false,
    val snsShocks: Boolean = false,
    val roundHeadlamp: Boolean = false,
    val chromeExhaust: Boolean = false,
    val chromeFenders: Boolean = false,
    val chainCover: Boolean = false,
    val engineStyle: MotorcycleEngineStyle = MotorcycleEngineStyle.AIR_VERTICAL,
    val handlebarStyle: MotorcycleHandlebarStyle = MotorcycleHandlebarStyle.COMMUTER,
    val tailLightX: Float = 62f,
    val tailLightY: Float = 96f,
    val shroud: String? = null,
    val visor: String? = null,
    val headlight: String? = null,
    val bellyPan: String? = null,
    val frame: String? = null,
    val frontFender: String? = null,
    val rearFender: String? = null,
    val rearRack: String? = null,
    val exhaustShield: String? = null
)
