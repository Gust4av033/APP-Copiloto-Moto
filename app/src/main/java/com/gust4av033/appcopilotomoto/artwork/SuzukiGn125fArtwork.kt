package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleArtwork
import com.gust4av033.appcopilotomoto.MotorcycleEngineStyle
import com.gust4av033.appcopilotomoto.MotorcycleHandlebarStyle

// Suzuki GN125-F: clásica custom 125, tanque lágrima inclinado, asiento escalonado bajo,
// manillar alto cruiser, faro redondo, rueda delantera 18" y trasera 16" de aleación,
// disco delantero, guardabarros/parrilla/escape tipo megáfono cromados y doble amortiguador.
/** Datos geometricos literales del modelo `suzuki_gn125f`. */
internal val SuzukiGn125fArtwork = MotorcycleArtwork(
    id = "suzuki_gn125f",
    tank = "M132 94 Q152 67 188 68 Q210 71 214 88 L200 105 L146 108 Z",
    side = "M84 107 L134 108 L150 122 L134 137 L92 131 Z",
    cowl = "M228 66 Q246 64 250 79 Q248 94 231 93 Q223 79 228 66 Z",
    rearRadius = 30f,
    frontRadius = 34f,
    spokes = 5,
    monoshock = false,
    invertedFork = false,
    frontDisc = true,
    seat = "M58 88 Q82 86 96 98 L128 101 L144 103 L138 113 L102 113 Q84 103 58 102 Z",
    engine = "M152 113 L184 111 L197 137 L185 157 L151 155 L143 135 Z",
    exhaust = "M206 157 L80 163 L76 174 L198 168 L216 160 Z",
    rearX = 79f,
    frontX = 281f,
    headX = 230f,
    headY = 83f,
    roundHeadlamp = true,
    chromeExhaust = true,
    chromeFenders = true,
    engineStyle = MotorcycleEngineStyle.AIR_VERTICAL,
    handlebarStyle = MotorcycleHandlebarStyle.CRUISER,
    tailLightX = 50f,
    tailLightY = 114f,
    headlight = "M242 69 Q251 79 243 90 L238 89 Q244 79 237 70 Z",
    frontFender = "M247 129 Q270 115 304 122 L308 128 Q273 122 252 135 Z",
    rearFender = "M44 128 Q66 118 90 129 L84 134 Q66 125 47 134 Z",
    rearRack = "M34 89 L64 89 L64 97 L38 97 Z M44 97 L66 118"
)
