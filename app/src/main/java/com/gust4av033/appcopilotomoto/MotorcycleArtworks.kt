package com.gust4av033.appcopilotomoto

import com.gust4av033.appcopilotomoto.artwork.BajajBoxer150Artwork
import com.gust4av033.appcopilotomoto.artwork.BajajPulsarNs200Artwork
import com.gust4av033.appcopilotomoto.artwork.HeroEcoDeluxeArtwork
import com.gust4av033.appcopilotomoto.artwork.HeroHunk150XtecArtwork
import com.gust4av033.appcopilotomoto.artwork.HeroIgnitor125Artwork
import com.gust4av033.appcopilotomoto.artwork.HondaCbf150sArtwork
import com.gust4av033.appcopilotomoto.artwork.SuzukiAx4Artwork
import com.gust4av033.appcopilotomoto.artwork.SuzukiGn125fArtwork

/**
 * Registro que resuelve ID normalizado -> arte. No depende de Compose ni del repositorio.
 * IDs canónicos e incluye alias legado vía [MotorcycleCatalog.canonicalId]; IDs desconocidos o
 * de modelos sin arte verificado devuelven null (fallback genérico honesto).
 */
object MotorcycleArtworks {
    val referenced = listOf(
        HeroIgnitor125Artwork,
        HeroEcoDeluxeArtwork,
        BajajBoxer150Artwork,
        BajajPulsarNs200Artwork,
        HeroHunk150XtecArtwork,
        SuzukiGn125fArtwork,
        SuzukiAx4Artwork,
        HondaCbf150sArtwork
    ).associateBy { it.id }

    fun find(catalogId: String?): MotorcycleArtwork? = referenced[MotorcycleCatalog.canonicalId(catalogId)]
}
