package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleArtwork
import com.gust4av033.appcopilotomoto.MotorcycleEngineStyle
import com.gust4av033.appcopilotomoto.MotorcycleHandlebarStyle

// Bajaj Boxer BM 150: trabajo 144.8 cc, faro redondo, guardabarros delantero elevado, fuelles de horquilla,
// asiento largo y plano, parrilla trasera robusta, doble amortiguador SNS, tambores 130 mm, rines 17".
/** Datos geometricos literales del modelo `bajaj_boxer150`. */
internal val BajajBoxer150Artwork = MotorcycleArtwork(
    id = "bajaj_boxer150",
    tank = "M135 86 Q155 66 192 69 L213 80 L206 103 L142 103 Z",
    side = "M80 100 L138 100 L149 116 L124 130 L85 123 Z",
    cowl = "M232 65 Q249 63 253 78 Q251 94 234 92 Q226 78 232 65 Z",
    rearRadius = 31f,
    frontRadius = 31f,
    spokes = 5,
    monoshock = false,
    invertedFork = false,
    frontDisc = false,
    seat = "M52 84 L138 85 L144 93 L141 101 L54 99 Z",
    engine = "M150 109 L186 108 L196 135 L186 154 L150 154 L142 135 Z",
    exhaust = "M202 154 L88 163 L85 174 L204 164 Z",
    rearX = 80f,
    frontX = 280f,
    headX = 234f,
    headY = 82f,
    forkGaiters = true,
    snsShocks = true,
    roundHeadlamp = true,
    chainCover = true,
    engineStyle = MotorcycleEngineStyle.AIR_VERTICAL,
    handlebarStyle = MotorcycleHandlebarStyle.COMMUTER,
    tailLightX = 52f,
    tailLightY = 102f,
    headlight = "M245 68 Q254 78 246 89 L241 88 Q247 78 240 69 Z",
    frontFender = "M236 112 Q265 103 302 112 L299 118 Q266 111 239 118 Z",
    rearFender = "M44 123 Q64 117 84 127 L76 131 Q62 124 46 130 Z",
    rearRack = "M36 88 L64 88 L64 96 L40 96 Z M44 96 L64 114",
    exhaustShield = "M108 162 L172 158 L172 164 L108 168 Z"
)
