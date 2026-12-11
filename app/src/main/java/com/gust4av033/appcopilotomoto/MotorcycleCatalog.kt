package com.gust4av033.appcopilotomoto

/** Values describe the cited 10 L / five-speed variant, not every Ignitor year/market. */
enum class MotorcycleSpec(val label: Int, val maximum: Double, val integer: Boolean = false) {
    DISPLACEMENT(R.string.moto_spec_displacement, 3000.0),
    FUEL(R.string.moto_spec_fuel, 100.0),
    GEARS(R.string.moto_spec_gears, 10.0, true),
    WEIGHT(R.string.moto_spec_weight, 1000.0);
    fun valid(value: String): Boolean = value.isBlank() || (this == GEARS && value == "AUTO") ||
        Regex("[0-9]{1,4}([.,][0-9]{1,2})?").matches(value) &&
        value.replace(',', '.').toDoubleOrNull()?.let { it > 0 && it <= maximum && (!integer || it % 1 == 0.0) } == true
}
data class MotorcycleBrand(val id: String, val name: String)

data class MotorcycleCatalogEntry(
    val id: String,
    val brandId: String,
    val model: String,
    val commercialCc: String,
    val category: String,
    val artwork: Int = R.drawable.ic_ignitor_vector,
    val specifications: Map<String, String> = emptyMap(),
    val publishedColors: List<String> = emptyList(),
    val sourceUrl: String? = null,
    /** Featured entries lead the selector; the flag replaces pinning a hardcoded ID. */
    val featured: Boolean = false,
    val year: String? = null,
    val variant: String? = null,
    val market: String? = null,
    val sourceYear: String? = null
)

/** Local-first, provisional catalog seed for El Salvador. Values remain references, not verified specifications. */
object MotorcycleCatalog {
    val brands = listOf(
        MotorcycleBrand("akt", "AKT"),
        MotorcycleBrand("bajaj", "Bajaj"),
        MotorcycleBrand("genesis", "Genesis"),
        MotorcycleBrand("freedom", "Freedom"),
        MotorcycleBrand("hero", "Hero"),
        MotorcycleBrand("honda", "Honda"),
        MotorcycleBrand("katana", "Katana"),
        MotorcycleBrand("serpento", "Serpento"),
        MotorcycleBrand("suzuki", "Suzuki"),
        MotorcycleBrand("tvs", "TVS"),
        MotorcycleBrand("yamaha", "Yamaha")
    )

    val entries = listOf(
        MotorcycleCatalogEntry("akt_gt125", "akt", "GT 125", "124.7 cc comercial*", "Trabajo",
            specifications = mapOf("DISPLACEMENT" to "124.7"), publishedColors = listOf("Rojo identificado")),
        MotorcycleCatalogEntry("bajaj_boxer150", "bajaj", "Boxer BM 150", "144.8 cc", "Trabajo",
            specifications = mapOf("DISPLACEMENT" to "144.8", "FUEL" to "11", "WEIGHT" to "125"),
            publishedColors = listOf("Negro ébano", "Negro/rojo", "Vino tinto", "Blanco ártico")),
        MotorcycleCatalogEntry("bajaj_discover125", "bajaj", "Discover 125 Disc", "124.5 cc", "Urbana",
            specifications = mapOf("DISPLACEMENT" to "124.5", "FUEL" to "8", "WEIGHT" to "124.5"),
            publishedColors = listOf("Negro/verde", "Negro/rojo", "Negro/azul", "Rojo")),
        MotorcycleCatalogEntry("bajaj_ns200", "bajaj", "Pulsar NS200 FI", "199.5 cc", "Naked",
            specifications = mapOf("DISPLACEMENT" to "199.5", "FUEL" to "12", "GEARS" to "6", "WEIGHT" to "145"),
            publishedColors = listOf("Negro satinado", "Blanco perla", "Vino tinto", "Gris peltre")),
        MotorcycleCatalogEntry("genesis_gka150", "genesis", "GKA 150", "150 cc", "Trabajo / urbana",
            specifications = mapOf("DISPLACEMENT" to "150", "FUEL" to "12", "GEARS" to "5", "WEIGHT" to "113")),

        MotorcycleCatalogEntry("freedom_fire125", "freedom", "Fire 125", "125 cc comercial", "Trabajo",
            specifications = mapOf("DISPLACEMENT" to "125", "GEARS" to "5"), publishedColors = listOf("Negro", "Gris", "Azul", "Rojo")),
        MotorcycleCatalogEntry("freedom_fire150", "freedom", "Fire 150", "150 cc comercial", "Trabajo",
            specifications = mapOf("DISPLACEMENT" to "150", "GEARS" to "5"), publishedColors = listOf("Gris", "Rojo", "Negro")),
        MotorcycleCatalogEntry("freedom_fxr200", "freedom", "FXR 200", "200 cc comercial", "Doble propósito",
            specifications = mapOf("DISPLACEMENT" to "200", "FUEL" to "12", "GEARS" to "6"), publishedColors = listOf("Negro", "Blanco", "Rojo")),
        MotorcycleCatalogEntry("freedom_cr5250", "freedom", "CR5 250", "249.4 cc", "Deportiva",
            specifications = mapOf("DISPLACEMENT" to "249.4", "FUEL" to "14", "GEARS" to "6"), publishedColors = listOf("Rojo", "Negro")),
        MotorcycleCatalogEntry("freedom_life110", "freedom", "Life 110", "110 cc comercial", "Scooter",
            specifications = mapOf("DISPLACEMENT" to "110", "FUEL" to "4.5"), publishedColors = emptyList()),

        MotorcycleCatalogEntry("hero_ecodeluxe", "hero", "Eco Deluxe", "97.2 cc", "Trabajo",
            specifications = mapOf("DISPLACEMENT" to "97.2", "FUEL" to "10.5", "GEARS" to "4"),
            publishedColors = listOf("Negro/gris", "Negro/rojo")),
        MotorcycleCatalogEntry("hero_ignitor125", "hero", "Hero Ignitor 125", "124.7 cc comercial*", "Urbana",
            specifications = mapOf("DISPLACEMENT" to "124.7", "FUEL" to "10", "GEARS" to "5", "WEIGHT" to "123"),
            publishedColors = listOf("Rojo identificado"),
            sourceUrl = "https://heromotos.com.sv/wp-content/uploads/2023/08/EL-SALVADOR_Ignitor125_agosto10_2023.pdf",
            featured = true, market = "El Salvador", sourceYear = "2023"),
        MotorcycleCatalogEntry("hero_hunk150xtec", "hero", "Hunk 150 XTEC", "149.2 cc", "Urbana deportiva",
            specifications = mapOf("DISPLACEMENT" to "149.2", "FUEL" to "12.4", "GEARS" to "5")),

        MotorcycleCatalogEntry("honda_cb100", "honda", "CB100", "98.98 cc", "Trabajo",
            specifications = mapOf("DISPLACEMENT" to "98.98", "GEARS" to "4")),
        MotorcycleCatalogEntry("honda_cb125f", "honda", "CB125F Twister", "124.7 cc", "Urbana",
            specifications = mapOf("DISPLACEMENT" to "124.7", "GEARS" to "4")),
        MotorcycleCatalogEntry("honda_cbf150s", "honda", "CBF150S", "149.02 cc", "Urbana",
            specifications = mapOf("DISPLACEMENT" to "149.02", "GEARS" to "5")),
        MotorcycleCatalogEntry("honda_xblade160", "honda", "X-Blade", "162.71 cc", "Urbana deportiva",
            specifications = mapOf("DISPLACEMENT" to "162.71", "GEARS" to "5")),
        MotorcycleCatalogEntry("honda_xr150l", "honda", "XR150L", "149.15 cc", "Doble propósito",
            specifications = mapOf("DISPLACEMENT" to "149.15", "GEARS" to "5")),
        MotorcycleCatalogEntry("honda_dio110", "honda", "Dio 110", "109.2 cc", "Scooter",
            specifications = mapOf("DISPLACEMENT" to "109.2")),

        MotorcycleCatalogEntry("katana_smx150", "katana", "SMX 150", "150 cc comercial*", "Doble propósito",
            specifications = mapOf("DISPLACEMENT" to "150"), publishedColors = listOf("Rojo", "Negro", "Azul")),
        // Fichas de El Salvador publican 2.9 galones (~11 L); no confundir con litros.
        MotorcycleCatalogEntry("katana_smx200", "katana", "SMX 200", "197 cc", "Doble propósito",
            specifications = mapOf("DISPLACEMENT" to "197", "FUEL" to "11", "GEARS" to "5"),
            publishedColors = listOf("Rojo", "Negro", "Azul")),

        MotorcycleCatalogEntry("serpento_aspid125", "serpento", "Aspid 125", "125 cc comercial", "Trabajo / urbana",
            specifications = mapOf("DISPLACEMENT" to "125", "FUEL" to "12", "GEARS" to "5", "WEIGHT" to "105"),
            publishedColors = listOf("Negro", "Rojo")),
        MotorcycleCatalogEntry("serpento_krait150", "serpento", "Krait 150", "150 cc comercial", "Clasificación pendiente",
            specifications = mapOf("DISPLACEMENT" to "150", "GEARS" to "5", "WEIGHT" to "118"),
            publishedColors = listOf("Negro", "Rojo")),
        MotorcycleCatalogEntry("serpento_hurricane200", "serpento", "Hurricane 200", "200 cc comercial", "Deportiva provisional",
            specifications = mapOf("DISPLACEMENT" to "200", "FUEL" to "12", "WEIGHT" to "125"),
            publishedColors = listOf("Azul", "Blanco", "Negro", "Rojo")),

        MotorcycleCatalogEntry("suzuki_ax4", "suzuki", "AX4", "113 cc", "Trabajo",
            specifications = mapOf("DISPLACEMENT" to "113", "FUEL" to "9.2", "GEARS" to "4", "WEIGHT" to "108")),
        MotorcycleCatalogEntry("suzuki_gn125f", "suzuki", "GN125-F", "125 cc", "Clásica / trabajo",
            specifications = mapOf("DISPLACEMENT" to "125", "FUEL" to "10.3", "GEARS" to "5", "WEIGHT" to "113")),
        MotorcycleCatalogEntry("tvs_apache1604v", "tvs", "Apache RTR 160 4V", "159.7 cc", "Naked",
            specifications = mapOf("DISPLACEMENT" to "159.7", "GEARS" to "5", "WEIGHT" to "143"),
            publishedColors = listOf("Negro", "Rojo", "Azul")),
        MotorcycleCatalogEntry("yamaha_cruxrev", "yamaha", "Crux Rev", "110 cc comercial", "Trabajo",
            specifications = mapOf("DISPLACEMENT" to "110", "FUEL" to "7", "GEARS" to "4"),
            publishedColors = listOf("Aqua", "Ocre", "Rojo")),
        MotorcycleCatalogEntry("yamaha_fzfi20", "yamaha", "FZ FI 2.0", "149 cc", "Naked",
            specifications = mapOf("DISPLACEMENT" to "149", "FUEL" to "12", "GEARS" to "5")),
        MotorcycleCatalogEntry("yamaha_xtz125", "yamaha", "XTZ125", "124 cc", "Doble propósito",
            specifications = mapOf("DISPLACEMENT" to "124", "FUEL" to "10.6", "GEARS" to "5"),
            publishedColors = listOf("Azul", "Blanco", "Negro")),
        MotorcycleCatalogEntry("yamaha_yzf_r3", "yamaha", "YZF-R3", "321 cc", "Deportiva carenada",
            specifications = mapOf("DISPLACEMENT" to "321"),
            publishedColors = listOf("Azul Racing", "Negro", "Blanco"),
            sourceUrl = "https://www.yamahamotorsports.com/models/yzf-r3",
            year = "2027", market = "Estados Unidos (referencia)", sourceYear = "2027")
    )

    fun search(query: String, brandId: String? = null): List<MotorcycleCatalogEntry> {
        fun normalize(value: String) = java.text.Normalizer.normalize(value, java.text.Normalizer.Form.NFD)
            .replace(Regex("\\p{M}+"), "").lowercase(java.util.Locale.ROOT)
        val terms = normalize(query.trim().replace(',', '.')).split(Regex("\\s+")).filter(String::isNotBlank)
        return entries.filter { entry ->
            val text = normalize("${brandForEntry(entry)?.name.orEmpty()} ${entry.model} ${entry.commercialCc} " +
                "${entry.category} ${entry.year.orEmpty()} ${entry.variant.orEmpty()}")
            (brandId == null || entry.brandId == brandId) && terms.all(text::contains)
        }.sortedWith(compareBy<MotorcycleCatalogEntry> { !it.featured }
            .thenBy { brandForEntry(it)?.name.orEmpty() }.thenBy { it.model })
    }

    private val legacyIds = mapOf("hero_ignitor_125" to "hero_ignitor125")

    /** Single place that resolves IDs written by older releases before comparing or storing them. */
    fun canonicalId(id: String?): String? = id?.let { legacyIds[it] ?: it }
    fun find(id: String?): MotorcycleCatalogEntry? = entries.firstOrNull { it.id == canonicalId(id) }
    fun brandForEntry(entry: MotorcycleCatalogEntry) = brands.firstOrNull { it.id == entry.brandId }
}
fun validMotorcycleOverrides(values: Map<String, String>) = values.all { (key, value) ->
    MotorcycleSpec.entries.firstOrNull { it.name == key }?.valid(value) == true
}
