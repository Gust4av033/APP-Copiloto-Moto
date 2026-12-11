package com.gust4av033.appcopilotomoto

import com.gust4av033.appcopilotomoto.artwork.AktGt125SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.BajajBoxer150SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.BajajDiscover125SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.BajajNs200SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.GenesisGka150SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.SuzukiAx4SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.SuzukiGn125fSvgArtwork
import com.gust4av033.appcopilotomoto.artwork.YamahaCruxRevSvgArtwork
import com.gust4av033.appcopilotomoto.artwork.YamahaFzFi20SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.YamahaXtz125SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.YamahaYzfR3SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.HeroEcoDeluxeSvgArtwork
import com.gust4av033.appcopilotomoto.artwork.HeroHunk150XtecSvgArtwork
import com.gust4av033.appcopilotomoto.artwork.FreedomCr5250SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.FreedomFire125SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.FreedomFire150SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.FreedomFxr200SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.FreedomLife110SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.HeroIgnitor125SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.HondaCb100SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.HondaCb125fSvgArtwork
import com.gust4av033.appcopilotomoto.artwork.HondaCbf150sSvgArtwork
import com.gust4av033.appcopilotomoto.artwork.HondaDio110SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.HondaXblade160SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.HondaXr150lSvgArtwork
import com.gust4av033.appcopilotomoto.artwork.KatanaSmx150SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.SerpentoAspid125SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.SerpentoHurricane200SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.SerpentoKrait150SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.KatanaSmx200SvgArtwork
import com.gust4av033.appcopilotomoto.artwork.TvsApache1604vSvgArtwork

/**
 * Metadatos de integración de un SVG aprobado, separados del dibujo (que vive en [SvgVector]).
 * Sin dependencias Compose. Coordenadas gráficas del `viewBox`.
 *
 * Los anclajes NO certifican compatibilidad física de piezas reales; `rearRack` sigue null;
 * no hay tienda de accesorios ni escapes alternativos.
 */
internal data class MotorcycleSvgArtwork(
    /** ID normalizado del modelo (`MotorcycleCatalog.canonicalId`), p. ej. `hero_ignitor125`. */
    val id: String,
    /** SVG original editable en `res/raw`; fuente de la conversión reproducible. */
    val sourceRawName: String,
    /** Geometría vectorial generada reproduciblemente desde [sourceRawName]; no editar a mano. */
    val vector: SvgVector,
    /** Piezas cuya capa base admite el color de carrocería (`body`); no toca brillos/sombras. */
    val bodyPieces: Set<String> = emptySet(),
    /** Piezas cuya capa base admite el color de acento; vacío si el SVG no define ninguna. */
    val accentPieces: Set<String> = emptySet(),
    /** Non-empty only after the drawing's individual paint layers and touch areas are verified. */
    val paintParts: List<MotorcyclePaintPart> = emptyList(),
    /** Anclajes extensibles por nombre. Claves conocidas: exhaustPort, exhaustMount, rearRack, exhaustInlet. */
    val anchors: Map<String, SvgPoint> = emptyMap(),
    /** Procedencia y límites (año/fidelidad OEM no demostrados, generado con Gemini por el usuario, etc.). */
    val provenance: String = ""
)

/** Registro de SVG aprobados; no depende de Compose. `find` canonicaliza IDs (alias legado incluido). */
internal object MotorcycleSvgArtworks {
    val referenced = listOf(
        HeroIgnitor125SvgArtwork,
        HeroEcoDeluxeSvgArtwork,
        HeroHunk150XtecSvgArtwork,
        AktGt125SvgArtwork,
        BajajBoxer150SvgArtwork,
        BajajDiscover125SvgArtwork,
        BajajNs200SvgArtwork,
        GenesisGka150SvgArtwork,
        SuzukiAx4SvgArtwork,
        SuzukiGn125fSvgArtwork,
        YamahaCruxRevSvgArtwork,
        YamahaFzFi20SvgArtwork,
        YamahaXtz125SvgArtwork,
        YamahaYzfR3SvgArtwork,
        TvsApache1604vSvgArtwork,
        KatanaSmx150SvgArtwork,
        KatanaSmx200SvgArtwork,
        SerpentoAspid125SvgArtwork,
        SerpentoKrait150SvgArtwork,
        SerpentoHurricane200SvgArtwork,
        HondaCb100SvgArtwork,
        HondaCb125fSvgArtwork,
        HondaCbf150sSvgArtwork,
        HondaXblade160SvgArtwork,
        HondaXr150lSvgArtwork,
        HondaDio110SvgArtwork,
        FreedomFire125SvgArtwork,
        FreedomFire150SvgArtwork,
        FreedomFxr200SvgArtwork,
        FreedomCr5250SvgArtwork,
        FreedomLife110SvgArtwork
    ).associateBy { it.id }

    fun find(catalogId: String?): MotorcycleSvgArtwork? =
        referenced[MotorcycleCatalog.canonicalId(catalogId)]
}
