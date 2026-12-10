package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleArtwork
import com.gust4av033.appcopilotomoto.MotorcycleEngineStyle
import com.gust4av033.appcopilotomoto.MotorcycleHandlebarStyle

// Honda CBF150S: urbana/trabajo 149 cc PGM-FI, tanque con aletas sobrias, careta angular con visor,
// asiento largo cómodo, parrilla trasera de carga, rines 18" aleación, disco delantero + tambor trasero,
// doble amortiguador y escape negro con protector cromado.
/** Datos geometricos literales del modelo `honda_cbf150s`. */
internal val HondaCbf150sArtwork = MotorcycleArtwork(
    id = "honda_cbf150s",
    tank = "M134 88 Q154 63 192 66 L216 82 L205 104 L152 105 Z",
    side = "M72 93 L134 95 L154 110 L134 126 L86 116 Z",
    cowl = "M227 61 L249 66 L259 86 L244 99 L230 95 L226 78 Z",
    rearRadius = 33f,
    frontRadius = 33f,
    spokes = 6,
    monoshock = false,
    invertedFork = false,
    frontDisc = true,
    seat = "M62 84 L118 86 Q132 90 148 93 L145 102 L114 99 L63 95 Z",
    engine = "M151 110 L186 110 L198 134 L186 153 L150 152 L142 133 Z",
    exhaust = "M202 152 L102 158 L94 169 L196 163 L210 156 Z",
    rearX = 80f,
    frontX = 280f,
    headX = 234f,
    headY = 81f,
    chainCover = true,
    engineStyle = MotorcycleEngineStyle.AIR_VERTICAL,
    handlebarStyle = MotorcycleHandlebarStyle.COMMUTER,
    tailLightX = 60f,
    tailLightY = 98f,
    shroud = "M186 80 L220 85 L212 107 L190 104 Z",
    visor = "M227 61 L236 49 L248 58 L247 66 Z",
    headlight = "M247 70 L258 85 L247 95 L240 84 Z",
    frontFender = "M248 131 Q270 117 300 124 L305 130 Q274 124 253 137 Z",
    rearFender = "M46 119 Q66 115 84 125 L76 130 Q62 122 48 126 Z",
    rearRack = "M38 87 L68 87 L68 95 L42 95 Z M46 95 L66 112",
    exhaustShield = "M114 159 L174 156 L173 163 L113 166 Z"
)
