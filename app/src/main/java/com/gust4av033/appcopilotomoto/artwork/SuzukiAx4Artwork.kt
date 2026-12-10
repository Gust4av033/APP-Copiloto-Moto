package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleArtwork
import com.gust4av033.appcopilotomoto.MotorcycleEngineStyle
import com.gust4av033.appcopilotomoto.MotorcycleHandlebarStyle

// Suzuki AX4 (GD115 estándar): utilitaria compacta 113 cc, distancia entre ejes corta,
// rines 17" de rayos de alambre, frenos de tambor adelante y atrás, faro redondo,
// asiento plano bajo, parrilla trasera y escape recto cromado.
/** Datos geometricos literales del modelo `suzuki_ax4`. */
internal val SuzukiAx4Artwork = MotorcycleArtwork(
    id = "suzuki_ax4",
    tank = "M141 92 Q158 72 190 75 Q209 79 211 93 L200 106 L147 106 Z",
    side = "M88 102 L138 102 L149 117 L128 131 L90 123 Z",
    cowl = "M228 69 Q245 67 248 82 Q246 95 231 94 Q224 81 228 69 Z",
    rearRadius = 30f,
    frontRadius = 30f,
    spokes = 16,
    monoshock = false,
    invertedFork = false,
    frontDisc = false,
    seat = "M66 91 L138 93 L144 99 L142 106 L67 103 Z",
    engine = "M151 113 L180 113 L191 138 L180 156 L151 155 L143 137 Z",
    exhaust = "M198 158 L84 164 L82 173 L200 167 Z",
    rearX = 86f,
    frontX = 272f,
    headX = 230f,
    headY = 87f,
    roundHeadlamp = true,
    chromeExhaust = true,
    chromeFenders = true,
    chainCover = true,
    engineStyle = MotorcycleEngineStyle.AIR_VERTICAL,
    handlebarStyle = MotorcycleHandlebarStyle.COMMUTER,
    tailLightX = 62f,
    tailLightY = 107f,
    headlight = "M241 72 Q249 81 241 91 L237 90 Q242 81 236 73 Z",
    frontFender = "M242 135 Q264 123 295 130 L299 135 Q268 129 246 140 Z",
    rearFender = "M50 128 Q70 121 90 131 L84 136 Q68 128 53 134 Z",
    rearRack = "M46 92 L70 92 L70 100 L50 100 Z M54 100 L72 117"
)
