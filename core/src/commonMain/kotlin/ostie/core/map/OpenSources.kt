package ostie.core.map

/**
 * A source OSTIE offers itself (D-103, Hugo, 14/12/2026): open data whose provider lets anyone keep its tiles for
 * personal use offline, served without a key (D-29 stands). Checked against each provider's own terms on 14/12/2026;
 * the pull request that added a source says what was read. [country] is the id of the catalogue's group of the same
 * country ("france", "luxembourg"), so the phones name it in their language.
 */
data class OpenSource(
    /** Its [TileSource.name] is the provider's own name (*BD ORTHO*), shown small under the plain one. */
    val source: TileSource,
    val country: String,
    /** The licence by its name, as the provider gives it. */
    val licence: String,
    /** The provider's page with the licence and the terms. */
    val terms: String,
    /**
     * The key of its plain name in each phone's words (*Aerial photos · France (IGN)*): nobody reads "ortho" as a
     * photo (Hugo, 14/12/2026).
     */
    val nameKey: String,
) {
    val attribution: String get() = source.attribution.orEmpty()
}

/**
 * The list of open sources, by country. The only place in the code where a real tile address may appear (D-103):
 * `NoTileAddressElsewhereTest` fails on one anywhere else; tests and made-up sources use `.invalid` addresses.
 */
object OpenSources {
    private const val IGN_TERMS = "https://cartes.gouv.fr/cgu/"
    private const val IGN_WMTS =
        "https://data.geopf.fr/wmts?SERVICE=WMTS&REQUEST=GetTile&VERSION=1.0.0&STYLE=normal&TILEMATRIXSET=PM" +
            "&TILEMATRIX={z}&TILEROW={y}&TILECOL={x}"
    private const val LICENCE_OUVERTE = "Licence Ouverte 2.0"

    /** Within a country, the photos first, the drawn map after. */

    val all: List<OpenSource> =
        listOf(
            // BD ORTHO, 20 cm: Licence Ouverte 2.0 (data.gouv.fr, IGN); the Géoplateforme WMTS has no key and no limit
            // of use (cartes.gouv.fr/cgu, annex 3, article 3.2).
            OpenSource(
                TileSource(
                    "BD ORTHO",
                    "$IGN_WMTS&LAYER=ORTHOIMAGERY.ORTHOPHOTOS&FORMAT=image/jpeg",
                    0,
                    19,
                    attribution = "IGN – Géoplateforme",
                ),
                "france",
                LICENCE_OUVERTE,
                IGN_TERMS,
                "open_photos_france",
            ),
            // Plan IGN, IGN's own drawn map: the same licence and the same service.
            OpenSource(
                TileSource(
                    "Plan IGN",
                    "$IGN_WMTS&LAYER=GEOGRAPHICALGRIDSYSTEMS.PLANIGNV2&FORMAT=image/png",
                    0,
                    19,
                    attribution = "IGN – Géoplateforme",
                ),
                "france",
                LICENCE_OUVERTE,
                IGN_TERMS,
                "open_map_france",
            ),
            // The latest orthophoto of the ACT, 10 cm: CC0 (data.public.lu); its WMTS says fees and access constraints
            // "none", no key.
            OpenSource(
                TileSource(
                    "Orthophoto ACT",
                    "https://wmts1.geoportail.lu/opendata/wmts/ortho_latest/GLOBAL_WEBMERCATOR_4_V3/{z}/{x}/{y}.jpeg",
                    0,
                    21,
                    attribution = "ACT – geoportail.lu",
                ),
                "luxembourg",
                "CC0 1.0",
                "https://data.public.lu/en/datasets/bd-l-ortho-webservices-wms-et-wmts/",
                "open_photos_luxembourg",
            ),
        )

    /** The open source of a provider's [attribution]; between two, the one whose images are JPEG or not. */
    fun of(
        attribution: String,
        jpeg: Boolean,
    ): OpenSource? {
        val same = all.filter { it.attribution == attribution }
        return same.singleOrNull()
            ?: same.firstOrNull { ("image/jpeg" in it.source.template || ".jpeg" in it.source.template) == jpeg }
    }
}
