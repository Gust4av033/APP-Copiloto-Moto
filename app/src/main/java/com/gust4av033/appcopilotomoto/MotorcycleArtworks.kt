package com.gust4av033.appcopilotomoto

/** Partial visual references, not an assertion of exact OEM/year fidelity. See Mi Moto documentation. */
data class MotorcycleArtwork(val id: String, val tank: String, val side: String, val cowl: String,
    val rearRadius: Float, val frontRadius: Float, val spokes: Int, val monoshock: Boolean,
    val invertedFork: Boolean, val frontDisc: Boolean,
    val seat: String, val engine: String, val exhaust: String)

object MotorcycleArtworks {
    val referenced = listOf(
        MotorcycleArtwork("hero_ignitor125", "M134 88 Q153 60 192 66 L215 82 201 105 157 108Z", "M65 90 L127 89 156 106 125 123 80 108Z", "M225 56 L245 63 258 84 236 96 229 80Z", 33f, 33f, 5, false, false, true, "M66 84 L121 88 146 94 143 102 117 98 64 94Z", "M151 108 L183 107 196 132 184 153 149 149 139 131Z", "M199 151 L103 163 92 175 191 164 211 157Z"),
        MotorcycleArtwork("hero_ecodeluxe", "M137 86 Q155 68 183 73 L202 87 192 104 146 104Z", "M76 94 L132 96 148 111 118 127 83 114Z", "M224 64 L247 71 252 92 231 94Z", 32f, 32f, 5, false, false, false, "M63 87 L120 89 139 94 137 102 65 99Z", "M147 108 L174 108 185 134 176 151 146 147 138 131Z", "M192 151 L92 161 87 170 197 162Z"),
        MotorcycleArtwork("bajaj_boxer150", "M133 85 Q158 63 188 72 L207 87 192 109 139 105Z", "M76 97 L126 98 141 116 112 128 78 120Z", "M231 65 Q251 62 253 83 Q251 98 234 94Z", 32f, 32f, 5, false, false, false, "M49 86 L124 87 140 93 138 103 51 99Z", "M149 111 L180 110 194 134 181 154 147 150 139 132Z", "M196 152 L91 165 85 177 204 163Z"),
        MotorcycleArtwork("bajaj_ns200", "M126 80 L153 60 192 62 220 83 202 113 168 102 146 114Z", "M62 75 L123 86 164 104 129 122 97 102Z", "M225 58 L245 68 253 87 236 104 226 84Z", 36f, 34f, 5, true, true, true, "M57 69 L107 78 118 88 147 92 143 101 112 96 99 88 59 80Z", "M152 109 L194 106 211 129 194 153 155 150 143 131Z", "M181 146 L208 145 218 157 187 163Z"),
        MotorcycleArtwork("hero_hunk150xtec", "M130 81 Q152 58 184 64 L214 81 210 105 175 118 150 101Z", "M65 82 L121 89 154 107 130 122 89 106Z", "M222 61 L243 65 256 82 247 97 229 91Z", 35f, 34f, 5, true, false, true, "M62 76 L109 81 126 92 145 94 141 103 114 99 98 89 61 87Z", "M149 113 L187 111 201 133 185 154 150 148 140 132Z", "M207 150 L115 149 101 162 194 164 217 155Z"),
        MotorcycleArtwork("suzuki_gn125f", "M132 91 Q148 65 180 72 Q205 76 204 92 L189 108 151 111Z", "M83 101 L130 104 148 117 126 132 88 125Z", "M226 66 Q247 64 251 80 Q249 95 230 94Z", 30f, 34f, 6, false, false, true, "M60 89 Q88 87 103 96 L131 98 143 104 134 111 102 109 82 101 60 101Z", "M151 113 L176 109 194 138 177 157 145 150 140 132Z", "M203 153 L85 161 79 172 197 166 215 159Z"),
        MotorcycleArtwork("suzuki_ax4", "M139 88 Q158 71 182 78 L205 91 194 106 144 106Z", "M82 99 L132 100 145 115 116 131 82 121Z", "M224 68 L249 72 252 94 230 95Z", 31f, 31f, 16, false, false, false, "M61 90 L123 94 140 98 138 107 61 101Z", "M149 111 L174 113 186 137 172 153 145 150 137 134Z", "M194 153 L83 163 81 172 196 163Z"),
        MotorcycleArtwork("honda_cbf150s", "M133 87 Q155 62 186 70 L210 88 198 108 152 106Z", "M68 93 L132 95 155 109 130 125 82 113Z", "M223 59 L247 65 258 85 233 99Z", 33f, 33f, 5, false, false, true, "M55 87 L118 89 145 96 141 105 111 100 55 98Z", "M150 110 L183 110 194 133 181 152 145 148 139 131Z", "M202 151 L98 157 87 171 192 164 211 158Z"),
    ).associateBy { it.id }
    fun find(catalogId: String?): MotorcycleArtwork? = referenced[MotorcycleCatalog.canonicalId(catalogId)]
}
