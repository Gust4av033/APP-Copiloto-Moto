package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleArtwork
import com.gust4av033.appcopilotomoto.MotorcycleEngineStyle
import com.gust4av033.appcopilotomoto.MotorcycleHandlebarStyle

// Bajaj Pulsar NS200 FI (referencia variante FI ABS / UG con horquilla USD 33 mm):
// chasis perimetral expuesto, refrigeración líquida, asiento dividido, quilla, escape bajo motor,
// monoshock, doble disco pétalo, rines 17" 10 radios en Y, guardabarro trasero flotante y semimanillares.
/** Datos geometricos literales del modelo `bajaj_ns200`. */
internal val BajajPulsarNs200Artwork = MotorcycleArtwork(
    id = "bajaj_ns200",
    tank = "M128 84 L155 57 L193 56 L220 76 L207 95 L164 96 L142 102 Z",
    side = "M58 69 L114 81 L154 102 L134 116 L102 98 L68 85 Z",
    cowl = "M231 61 L252 67 L260 88 L244 103 L232 92 L228 74 Z",
    rearRadius = 33f,
    frontRadius = 32f,
    spokes = 10,
    monoshock = true,
    invertedFork = true,
    frontDisc = true,
    seat = "M57 65 L98 73 L95 80 L58 73 Z M106 82 L144 90 L142 98 L103 91 Z",
    engine = "M156 108 L200 105 L214 130 L200 152 L158 150 L149 130 Z",
    exhaust = "M156 156 L190 154 L194 165 L154 166 Z",
    rearX = 76f,
    frontX = 284f,
    headX = 234f,
    headY = 80f,
    rearDisc = true,
    splitSpokes = true,
    rimStripe = true,
    engineStyle = MotorcycleEngineStyle.LIQUID_COOLED,
    handlebarStyle = MotorcycleHandlebarStyle.CLIP_ON,
    tailLightX = 55f,
    tailLightY = 75f,
    shroud = "M186 73 L226 82 L222 117 L196 108 L184 92 Z",
    visor = "M228 61 L237 49 L249 60 L248 67 Z",
    headlight = "M249 71 L259 87 L246 99 L240 86 Z",
    bellyPan = "M166 150 L218 144 L225 156 L194 166 L162 162 Z",
    frame = "M150 144 L162 106 L228 84 L232 95 L170 116 L160 148 Z",
    frontFender = "M253 132 Q276 118 304 127 L300 133 Q277 126 257 137 Z",
    rearFender = "M36 150 Q42 126 68 122 L70 127 Q49 131 43 151 Z M48 80 L60 76 L50 102 L44 100 Z",
    rearRack = "M56 64 L76 66"
)
