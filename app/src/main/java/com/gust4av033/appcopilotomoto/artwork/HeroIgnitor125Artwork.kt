package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleArtwork
import com.gust4av033.appcopilotomoto.MotorcycleEngineStyle
import com.gust4av033.appcopilotomoto.MotorcycleHandlebarStyle

// Hero Ignitor 125: urbana 125, motor semivertical, aletas de tanque, careta angular con visor,
// rines 18" aleación 5 rayos, disco delantero, doble amortiguador, escape negro elevado con protector.
/** Datos geometricos literales del modelo `hero_ignitor125`. */
internal val HeroIgnitor125Artwork = MotorcycleArtwork(
    id = "hero_ignitor125",
    tank = "M132 89 Q152 61 190 64 Q212 67 224 84 L208 103 L156 105 Z",
    side = "M66 88 L128 89 L154 105 L145 122 L110 123 L78 106 Z",
    cowl = "M228 60 L248 64 L261 84 L250 97 L232 95 L226 78 Z",
    rearRadius = 33f,
    frontRadius = 33f,
    spokes = 5,
    monoshock = false,
    invertedFork = false,
    frontDisc = true,
    seat = "M64 81 L114 84 Q128 88 148 92 L145 100 L114 96 L64 91 Z",
    engine = "M150 112 L182 106 L202 128 L194 152 L154 152 L144 134 Z",
    exhaust = "M202 146 L188 156 L98 164 L90 156 L102 149 L186 146 Z",
    rearX = 80f,
    frontX = 280f,
    headX = 234f,
    headY = 82f,
    rimStripe = true,
    chainCover = true,
    engineStyle = MotorcycleEngineStyle.AIR_SEMI_VERTICAL,
    handlebarStyle = MotorcycleHandlebarStyle.COMMUTER,
    tailLightX = 62f,
    tailLightY = 92f,
    shroud = "M186 78 L224 84 L217 112 L195 106 L184 95 Z",
    visor = "M226 60 L236 47 L247 56 L246 64 Z",
    headlight = "M248 69 L259 83 L251 94 L243 85 Z",
    frontFender = "M247 132 Q268 117 297 124 L305 130 Q274 125 253 137 Z",
    rearFender = "M44 114 Q62 114 78 124 L69 128 Q56 121 43 121 Z",
    rearRack = "M54 84 L68 78 L80 84",
    exhaustShield = "M114 152 L172 150 L170 158 L112 160 Z"
)
