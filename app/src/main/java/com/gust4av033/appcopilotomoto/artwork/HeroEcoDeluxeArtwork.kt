package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleArtwork
import com.gust4av033.appcopilotomoto.MotorcycleEngineStyle
import com.gust4av033.appcopilotomoto.MotorcycleHandlebarStyle

// Hero Eco Deluxe: trabajo 97.2 cc, cilindro horizontal (inclinado ~80°), tanque esbelto clásico,
// asiento plano largo, faro trapezoidal, tambores en ambas ruedas, rines 18" aleación, escape recto bajo.
/** Datos geometricos literales del modelo `hero_ecodeluxe`. */
internal val HeroEcoDeluxeArtwork = MotorcycleArtwork(
    id = "hero_ecodeluxe",
    tank = "M140 87 Q156 71 190 73 L210 81 L206 96 L146 97 Z",
    side = "M74 96 L136 96 L150 112 L132 127 L84 117 Z",
    cowl = "M226 64 L249 67 L254 91 L231 94 L225 80 Z",
    rearRadius = 32f,
    frontRadius = 32f,
    spokes = 5,
    monoshock = false,
    invertedFork = false,
    frontDisc = false,
    seat = "M62 86 L138 88 L144 95 L142 101 L63 98 Z",
    engine = "M146 130 L182 128 L216 133 L214 148 L184 152 L150 153 L141 142 Z",
    exhaust = "M198 158 L84 162 L82 172 L198 167 Z",
    rearX = 82f,
    frontX = 276f,
    headX = 233f,
    headY = 84f,
    chainCover = true,
    engineStyle = MotorcycleEngineStyle.AIR_HORIZONTAL,
    handlebarStyle = MotorcycleHandlebarStyle.COMMUTER,
    tailLightX = 62f,
    tailLightY = 99f,
    visor = "M228 64 L236 53 L247 61 L248 67 Z",
    headlight = "M246 70 L254 73 L253 88 L244 89 Z",
    frontFender = "M246 133 Q268 119 298 126 L305 131 Q274 127 251 138 Z",
    rearFender = "M46 122 Q64 116 82 125 L76 130 Q62 124 47 129 Z",
    rearRack = "M46 88 L64 84 L74 88 M48 88 L54 100",
    exhaustShield = "M106 163 L168 160 L168 166 L106 169 Z"
)
