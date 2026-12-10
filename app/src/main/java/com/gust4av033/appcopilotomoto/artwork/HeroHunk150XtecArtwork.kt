package com.gust4av033.appcopilotomoto.artwork

import com.gust4av033.appcopilotomoto.MotorcycleArtwork
import com.gust4av033.appcopilotomoto.MotorcycleEngineStyle
import com.gust4av033.appcopilotomoto.MotorcycleHandlebarStyle

// Hero Hunk 150 XTEC: urbana deportiva 149.2 cc, tanque musculoso con aletas marcadas,
// horquilla telescópica convencional, monoshock, doble disco (276/220 mm), protector de motor,
// escape corto elevado y guardabarro trasero interno.
/** Datos geometricos literales del modelo `hero_hunk150xtec`. */
internal val HeroHunk150XtecArtwork = MotorcycleArtwork(
    id = "hero_hunk150xtec",
    tank = "M130 85 Q154 57 190 60 L218 76 L207 98 L158 100 Z",
    side = "M62 76 L118 85 L156 105 L134 122 L94 104 L68 92 Z",
    cowl = "M228 60 L250 64 L261 82 L249 98 L231 94 L227 77 Z",
    rearRadius = 33f,
    frontRadius = 32f,
    spokes = 5,
    monoshock = true,
    invertedFork = false,
    frontDisc = true,
    seat = "M62 73 L105 78 Q122 86 146 90 L143 99 L114 95 L98 86 L62 82 Z",
    engine = "M152 108 L190 107 L203 132 L191 153 L154 151 L144 131 Z",
    exhaust = "M192 156 L118 148 L112 158 L124 165 L194 164 Z",
    rearX = 78f,
    frontX = 282f,
    headX = 234f,
    headY = 81f,
    rearDisc = true,
    rimStripe = true,
    engineStyle = MotorcycleEngineStyle.AIR_VERTICAL,
    handlebarStyle = MotorcycleHandlebarStyle.SPORT_BAR,
    tailLightX = 60f,
    tailLightY = 81f,
    shroud = "M178 75 L224 81 L224 114 L194 115 L176 96 Z",
    visor = "M228 60 L236 49 L248 58 L247 64 Z",
    headlight = "M248 68 L260 81 L250 93 L242 82 Z",
    bellyPan = "M164 151 L212 146 L218 157 L192 164 L162 160 Z",
    frontFender = "M252 132 Q274 118 303 126 L299 132 Q276 125 256 137 Z",
    rearFender = "M40 152 Q46 127 72 123 L74 128 Q53 132 46 153 Z M50 86 L64 81 L54 106 L48 104 Z",
    rearRack = "M58 72 L78 74",
    exhaustShield = "M124 152 L166 155 L165 162 L123 159 Z"
)
