# ADR 0007 — Elevation sources for the other countries (block C9)

**Status:** accepted by D-83 (Belgium first, then the German Länder along the border; yes to the three other questions) · written 11/12/2026 · for D-79, D-82, block C9 · study only, no code

## In one table

Which open terrain model gives each country of D-79 the finest hillshade and contours. "Terrain model" means the bare ground, without trees and roofs (Copernicus, used today outside France and Luxembourg, follows the top of forests).

| Country | Best open terrain model | Ground resolution | Licence in three words | Contours every 5 m | Difficulty |
| --- | --- | --- | --- | --- | --- |
| **Switzerland** | swissALTI3D, swisstopo | 0.5 m and 2 m | Free, credit swisstopo | **Yes** | **Easy** |
| **Netherlands** | AHN (AHN4, AHN5), Rijkswaterstaat | 0.5 m and 5 m | CC0, nothing asked | **Yes** (but flat land) | **Easy** |
| **Belgium: Wallonia** | MNT 2021-2022, Service public de Wallonie | 0.5 m and 1 m | CC BY 4.0 | **Yes** | **Easy** |
| **Belgium: Flanders and Brussels** | DHMV II DTM, Digitaal Vlaanderen | 1 m | Free, credit Flanders | **Yes** | **Work** (bulk download not confirmed) |
| **Spain** | MDT02 (PNOA LiDAR, 2nd survey), IGN-CNIG | 2 m (also MDT05, 5 m) | CC BY 4.0 | **Yes** | **Work** |
| **Germany** | DGM1 of each of the 16 Länder | 1 m | Open, three licences | **Yes** | **Work** (16 download systems) |
| **Italy** | No national one. Regional LiDAR models (Alto Adige, Tuscany, others); TINITALY (INGV, 10 m) everywhere | 1 to 2.5 m where it exists; 10 m elsewhere | Mixed; TINITALY CC BY 4.0 | **Only where a region has LiDAR**, else 10 m | **Work to blocked** |

**Proposed order:** Switzerland, then Belgium and the Netherlands (Benelux), then Spain, then Germany Land by Land, Italy last (see "Proposed order").

**What Hugo decides:** the order, and the four open questions at the end. Nothing is built before he picks.

## Context

D-79: six countries to start, "contours every 5 m where an open elevation model allows it, every 10 m otherwise". Hugo said on 11/12/2026 that these countries have national equivalents of RGE ALTI and asked for them to be found. They do, except Italy.

What a source must give today, from `OSTIE-Maps` (`elevation.py`, `contours.py`, README *Relief and contours*):

- `elevation.py` turns the source into one grid per region: altitudes in Web Mercator, **5 m per pixel at the finest**, made by GDAL from either one cloud-optimised GeoTIFF read in parts over the web (Luxembourg LiDAR), or an image service that returns raw altitudes in blocks (RGE ALTI), or one-degree tiles (Copernicus). Any source GDAL can read in that way fits: a cloud-optimised GeoTIFF per tile with an index, or a WCS/WMS that returns raw altitudes. Zip files must be downloaded and unpacked first (more disk and build time on the GitHub runner).
- Where the source has no data (across a border), the grid keeps Copernicus.
- The contours file gets a line every 5 m at zoom 14 only for the sources listed in `FINE_SOURCES` (today `lidar-lu` and `rgealti`); every other source stays at 10 m.
- The relief file (the hillshade) stays at about 25 m per pixel (zoom 12, ADR 0002). So a finer source **mostly improves the contours**. The hillshade gets better too, but only because the ground is the true ground (no forest edges, no buildings), not because it is sharper. A sharper hillshade would need a larger relief file (`relief_maxzoom`, four times the size per zoom step).
- Every source carries its credit line (`attribution`), which the catalogue passes to the app with the region.

**The rule of thumb for 5 m contours.** There is no written threshold in `OSTIE-Maps`: the code lists the sources by name. The reasoning behind D-49 is: the model must be the bare ground, its grid must hold a 5 m interval (a 5 m grid or finer; "a 30 m grid does not hold 5 m lines"), and its altitudes must be accurate well within half the interval. The usual map-making rule is that 90 % of the points of a contour must sit within half an interval of the true height, which for 5 m means **about 1 m of vertical error or better**. This study uses that rule: a LiDAR terrain model (errors of 5 to 50 cm) passes; Copernicus (30 m, surface of the trees) does not; a 10 m model made from old map contours (TINITALY) does not.

**How sure each fact is.** "Checked" means read on the publisher's own page or metadata record during this study. "Official, seen via search" means the publisher's page as quoted by a search engine, not opened. "Not confirmed" means no official page was found. Volumes are rough.

## Switzerland — swissALTI3D

| | |
| --- | --- |
| Model | swissALTI3D, bare-ground model "without vegetation and development", renewed every six years; covers Switzerland and Liechtenstein (checked) |
| Publisher | Federal Office of Topography swisstopo |
| Resolution | 0.5 m and 2 m grids (checked) |
| Vertical accuracy | 1 sigma: 0.3 m (new LiDAR), 0.5 m (older LiDAR, below 2,000 m), **1 to 3 m above 2,000 m** (stereo from aerial photos) (checked) |
| Year | tiles from 2019 to 2025 (checked in the STAC index) |
| Licence | swisstopo open government data terms ("Terms of use for free geodata and geoservices (OGD)", version 1.3.2021): use, distribute, process and use commercially; **the source must be named**, for example "© swisstopo" or "Federal Office of Topography swisstopo" (checked). No share-alike. The STAC index labels the collection "proprietary": that is its generic label, the terms above say otherwise. Only the *sample data* of the product page may not be put in a product; the real tiles may |
| Coverage | the whole country, no holes (checked) |
| Delivery | about 43,500 tiles of 1 km, each a cloud-optimised GeoTIFF; listed by a public STAC index (one address per tile, no account, no key); Swiss coordinates LV95 (EPSG:2056) (checked) |
| Volume | 2 m: about 1 MB a tile, **44 GB** for the country; 0.5 m: 770 GB (checked). The 2 m grid is enough for OSTIE's 5 m grid |
| 5 m contours | **Yes** below 2,000 m. Above 2,000 m the 1 to 3 m error is at the limit; the same holds for RGE ALTI in the French Alps, which OSTIE already draws at 5 m |
| Difficulty | **Easy**: the same kind of source as the Luxembourg LiDAR, plus a tile index |

Links: [product page](https://www.swisstopo.admin.ch/en/height-model-swissalti3d) · [terms of use](https://www.swisstopo.admin.ch/en/terms-of-use-free-geodata-and-geoservices) · [opendata.swiss record](https://opendata.swiss/en/dataset/swissalti3d)

## Netherlands — AHN

| | |
| --- | --- |
| Model | Actueel Hoogtebestand Nederland, ground model (*maaiveldmodel*, DTM): only the points classed as ground (checked) |
| Publisher | Rijkswaterstaat and the water boards (AHN programme) |
| Resolution | 0.5 m and 5 m grids (checked) |
| Vertical accuracy | for AHN2 to AHN4, single points: at most 5 cm systematic and 15 cm random; 68 % of points within 20 cm, 95 % within 35 cm (checked) |
| Year | AHN4 flown 2020-2022 (official, seen via search); AHN5 and AHN6 exist with changed specifications (checked); their flight years not confirmed |
| Licence | **CC0** (public domain): nothing asked, not even a credit (checked in the download feed; the AHN page says all versions are open data) |
| Coverage | the whole country, "landsdekkend" (checked); water areas have no value |
| Delivery | GeoTIFF per map sheet of 5 × 6.25 km (about 1,200 sheets), and from AHN6 sheets of 1 × 1 km (checked); a public download feed (ATOM) lists them, no account. Coordinates RD New + NAP (EPSG:28992 / 7415) (checked) |
| Volume | not confirmed. The 5 m DTM is small and already the size of OSTIE's grid |
| 5 m contours | **Yes**. But most of the country is below 30 m and flat: 5 m lines will be few outside Limburg, the dunes and the Veluwe (see open question 3) |
| Difficulty | **Easy** |

Links: [AHN data room](https://www.ahn.nl/dataroom) · [quality description](https://www.ahn.nl/kwaliteitsbeschrijving) · [national data register record](https://data.overheid.nl/en/dataset/47567-actueel-hoogtebestand-nederland--ahn--dtm) · [CC0](https://creativecommons.org/publicdomain/zero/1.0/)

## Belgium — one model per region

### Wallonia — MNT 2021-2022

| | |
| --- | --- |
| Model | Relief de la Wallonie, Modèle Numérique de Terrain (MNT) 2021-2022, made from the LiDAR points classed "ground" (checked) |
| Publisher | Service public de Wallonie (SPW) |
| Resolution | 0.5 m and 1 m (two records) (checked) |
| Vertical accuracy | ±10 cm required, standard deviation 4 cm measured (technical report of the survey, official, seen via search) |
| Year | flown winters 2021 and 2022 (checked); record of 23/01/2024 |
| Licence | **CC BY 4.0**, "no limitation of public access"; credit asked: "Service public de Wallonie (SPW) - Relief de la Wallonie - Modèle Numérique de Terrain (MNT) 2021-2022" (checked) |
| Coverage | all of Wallonia |
| Delivery | GeoTIFF in zip files, one per province or one for the region, from fixed addresses listed in the record and in a download feed (ATOM), no account (checked). Belgian Lambert 72 (EPSG:31370) or Lambert 2008 (EPSG:3812) |
| Volume | not confirmed (the server did not answer a size request) |
| 5 m contours | **Yes** |
| Difficulty | **Easy** (zip files to download and unpack, about the size of a few French départements) |

Links: [MNT 0.5 m record](https://geoportail.wallonie.be/catalogue/a004e570-99d6-4fe5-b83d-49b774409278.html) · [MNT 1 m record](https://geoportail.wallonie.be/catalogue/fe13bc84-e371-46ca-9632-8ad4139f1ee5.html) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

### Flanders and Brussels — DHMV II

| | |
| --- | --- |
| Model | Digitaal Hoogtemodel Vlaanderen II, DTM raster 1 m, from LiDAR (checked) |
| Publisher | Digitaal Vlaanderen (agency of the Flemish government) |
| Resolution | 1 m (also 5 m) (checked) |
| Vertical accuracy | not confirmed (at least 8 points per m², checked) |
| Year | flown 2013-2015 (checked). Its successor DHMV III is flown from January 2026; its products are planned for 2028 (official, seen via search) |
| Licence | "Modellicentie voor gratis hergebruik" v1.0 (free re-use model licence): any lawful use, including reproducing, publishing, adapting and commercial use; **a credit is required**, and when many sources are combined the line "bevat overheidsinformatie, verkregen onder de modellicentie voor gratis hergebruik Vlaanderen v1.0" is enough (checked). No share-alike |
| Coverage | the Flemish Region **and the Brussels-Capital Region** (checked): one source for both |
| Delivery | "gratis open data" through the Flemish download application, by map sheet (checked); whether a whole region can be fetched without an account, and the file format, **not confirmed**. The raw LiDAR points are open on a separate portal (checked) |
| Volume | not confirmed |
| 5 m contours | **Yes** |
| Difficulty | **Work** (the bulk download path must be found first) |

Brussels also has its own models (UrbIS, LiDAR of 2021, open licence; official, seen via search), but DHMV II already covers Brussels at 1 m: one source less.

Links: [DTM 1 m record](https://www.vlaanderen.be/datavindplaats/catalogus/digitaal-hoogtemodel-vlaanderen-ii-dtm-raster-1-m) · [DHMV II page](https://www.vlaanderen.be/digitaal-vlaanderen/onze-diensten-en-platformen/earth-observation-data-science-eodas/het-digitaal-hoogtemodel/digitaal-hoogtemodel-vlaanderen-ii) · [licence](https://www.vlaanderen.be/digitaal-vlaanderen/onze-oplossingen/open-data/voorwaarden-voor-het-hergebruik-van-overheidsinformatie/modellicentie-gratis-hergebruik)

## Spain — MDT02 and MDT05 (PNOA LiDAR)

| | |
| --- | --- |
| Model | MDT02: terrain model of 2 m from the ground class of the second national LiDAR survey (PNOA, 2015-2021), "complete coverage". MDT05: 5 m from the first survey (2008-2015) (checked) |
| Publisher | Instituto Geográfico Nacional, distributed by the Centro Nacional de Información Geográfica (CNIG) |
| Resolution | 2 m (MDT02), 5 m (MDT05) (checked) |
| Vertical accuracy | stated in the metadata: 25 cm for MDT02, 50 cm for MDT05 (checked) |
| Year | 2015-2021 (MDT02); a third survey is under way (not confirmed) |
| Licence | **CC BY 4.0**, credit as on scne.es ("MDT02-cob2 2015-2021 CC-BY 4.0 scne.es"); "no conditions of access and use" beyond it (checked) |
| Coverage | all of Spain, Canary and Balearic Islands included (checked) |
| Delivery | MDT02: **8,308 cloud-optimised GeoTIFF files**, one per quarter of a 1:25,000 sheet, from the CNIG download centre (checked); UTM zones 29, 30, 31 (EPSG:25829-25831), Canaries in REGCAN95. Whether each file has a stable address that a script can fetch without the web page's form: **not confirmed**. MDT05 can also be read through the IGN's public coverage service (WCS), like RGE ALTI today (official, seen via search) |
| Volume | MDT02: files of 10 to 130 MB, so roughly **0.5 to 1 TB** for the country (not confirmed); GDAL would read only the parts it needs |
| 5 m contours | **Yes** |
| Difficulty | **Work**. The quickest start is MDT05 through the WCS (already a 5 m grid, accuracy 50 cm); MDT02 next if its files can be fetched by a script |

Links: [MDT02 download page](https://centrodedescargas.cnig.es/CentroDescargas/modelo-digital-terreno-mdt02-segunda-cobertura) · [MDT05 record](https://datos.gob.es/en/catalogo/e00125901-spaignmdt05) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

## Germany — DGM1 of the Länder

There is no national 1 m model to download: the federal agency (BKG) builds coarser models from the Länder's data. Each of the 16 Länder publishes its own **DGM1** (1 m, from LiDAR, bare ground), and all of them have opened it, most since 2023-2024 (EU high-value datasets). Vertical accuracy of LiDAR DGM1: about 15 cm on open flat ground (Niedersachsen, official, seen via search). **5 m contours: yes everywhere.** The licences are all open and allow redistribution with a credit (or none): **CC BY 4.0**, **Datenlizenz Deutschland – Namensnennung 2.0** (dl-de/by-2-0: credit and a link to the licence) or **Datenlizenz Deutschland – Zero 2.0** (dl-de/zero-2-0: nothing asked). Coordinates: UTM zone 32 or 33 (EPSG:25832 / 25833). The work is that each Land has its own download system.

| Land | Licence | Delivery, no account | Sure? |
| --- | --- | --- | --- |
| Bavaria | CC BY 4.0, credit "Bayerische Vermessungsverwaltung" | 1 km GeoTIFF tiles; a Metalink file lists them for bulk download | official, seen via search |
| Baden-Württemberg | dl-de/by-2-0, credit "LGL, www.lgl-bw.de" | Open GeoData portal; DGM1 as XYZ text, not GeoTIFF | official, seen via search |
| North Rhine-Westphalia | dl-de/zero-2-0 | 1 km GeoTIFF tiles with a JSON index on opengeodata.nrw.de | index **checked**; licence official, seen via search |
| Lower Saxony | CC BY 4.0 | 1 km cloud-optimised GeoTIFF, STAC index; a corrected version was due in 2026 | official, seen via search |
| Hesse | dl-de/zero-2-0 | download path not confirmed | official, seen via search |
| Rhineland-Palatinate | dl-de/by-2-0, credit "©GeoBasis-DE / LVermGeoRP" | XYZ in zip from the open-data shop | official, seen via search |
| Saarland | dl-de/by-2-0, credit "©LVGL" | download path not confirmed (download feed listed) | official, seen via search |
| Saxony-Anhalt | dl-de/by-2-0 | download feed (ATOM) | official, seen via search |
| Thuringia | dl-de/by-2-0 | open geodata server | official, seen via search |
| Mecklenburg-Western Pomerania | CC BY 4.0 | not confirmed | official, seen via search |
| Saxony | not confirmed (dl-de/by-2-0 according to a secondary source) | GeoTIFF and XYZ on the open geodata portal | not confirmed |
| Berlin | not confirmed (dl-de/zero-2-0 likely) | XYZ through a download feed | not confirmed |
| Brandenburg | dl-de/by-2-0 for the Land's open data; DGM1 not confirmed | not confirmed | not confirmed |
| Schleswig-Holstein, Hamburg, Bremen | not confirmed | not confirmed | not confirmed |

**Difficulty: work**, one adapter per Land, some of them delivering text files (XYZ) that must be converted. The south (Bavaria, Baden-Württemberg: Alps, Black Forest) is where the relief matters most and both are open.

Links: [Bavaria DGM1](https://geodaten.bayern.de/opengeodata/OpenDataDetail.html?pn=dgm1) · [Baden-Württemberg open data](https://www.lgl-bw.de/Produkte/Open-Data/index.html) · [NRW DGM1](https://www.bezreg-koeln.nrw.de/geobasis-nrw/produkte-und-dienste/hoehenmodelle/digitale-gelaendemodelle/digitales-gelaendemodell) · [Lower Saxony DGM1](https://ni-lgln-opengeodata.hub.arcgis.com/pages/digitales-gel-ndemodell-dgm1) · [dl-de/by-2-0](https://www.govdata.de/dl-de/by-2-0) · [dl-de/zero-2-0](https://www.govdata.de/dl-de/zero-2-0) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/)

## Italy — no national LiDAR model; regions and TINITALY

There is **no open national LiDAR terrain model**. The Ministry of the Environment (MASE) holds LiDAR models of 1 and 2 m along coasts and rivers and is flying the south of Italy under the recovery plan (PNRR); they are given on request, not as an open bulk download (official, seen via search; current state not confirmed). What exists:

| Source | Resolution | Licence | Coverage | Sure? |
| --- | --- | --- | --- | --- |
| **TINITALY** 1.1, INGV (2023) | 10 m | CC BY 4.0 | the whole country, GeoTIFF, UTM 32 | official, seen via search (the INGV page says "Creative Commons") |
| **Alto Adige / Südtirol** DTM, Provincia di Bolzano | **2.5 m** (whole province); 0.5 m for settled areas | **CC0** | whole province | **checked** |
| **Tuscany** LiDAR DTM, Regione Toscana | 1 m | CC BY | the areas flown in 2019-2021, not the whole region | **checked** |
| Emilia-Romagna DTM | 5 m | CC BY 4.0 | not confirmed | official, seen via search |
| Valle d'Aosta DTM | not confirmed | CC BY 4.0 | not confirmed | official, seen via search |
| Trentino LiDAR DTM (2014 and 2018 flights) | not confirmed | not confirmed (CC BY 4.0 for an older one) | whole province, ASC and XYZ files | official, seen via search |
| Friuli Venezia Giulia LiDAR 2017-2020 | 1 m | not confirmed (IODL according to an old message) | not confirmed | not confirmed |
| Piedmont 5 m model (2009-2011) | 5 m | not confirmed | — | it is a **surface** model, not bare ground: no |
| Lombardy, Veneto, Liguria and the south | not confirmed | not confirmed | not confirmed | not confirmed |

TINITALY is made from map contours and survey points, so it is **bare ground** (no forest edges, unlike Copernicus) but not fine enough for 5 m lines.

- **5 m contours:** only where a region publishes LiDAR (Alto Adige surely, Tuscany in part, maybe Trentino, Valle d'Aosta, Emilia-Romagna). Elsewhere 10 m.
- **Difficulty:** work (one region at a time, formats differ), blocked where a region has no open model.

Links: [TINITALY dataset](https://data.ingv.it/dataset/185) · [Alto Adige DTM 2.5 m record](https://geonetwork1.civis.bz.it/geonetwork/srv/api/records/p_bz:Elevation:DigitalTerrainModel-2.5m) · [Tuscany LiDAR record](https://www502.regione.toscana.it/geonetwork/srv/api/records/r_toscan:f3ff89ee-49fa-4487-89fe-c69ae58ecd0c) · [CC BY 4.0](https://creativecommons.org/licenses/by/4.0/) · [CC0](https://creativecommons.org/publicdomain/zero/1.0/)

## Licences and the release files

None of the licences above is share-alike, none limits commercial use, and none forbids putting derived tiles (contours, relief) in the public release files of `OSTIE-Maps`. All but CC0 and dl-de/zero ask for a credit, which the region's `attribution` line already carries to the app. Licence texts checked on the publisher's page: swisstopo, AHN (CC0), Wallonia (CC BY 4.0), Flanders, Spain, Alto Adige, Tuscany. The German licences are standard ones; each Land's own wording of the credit is to be copied when its adapter is written.

## Proposed order

1. **Switzerland**: one source, one index, cloud-optimised tiles, 44 GB for the whole country at 2 m; the most relief of all; 5 m everywhere.
2. **Belgium and the Netherlands** (the Benelux group already exists with Luxembourg): Wallonia (CC BY 4.0, direct zip files), the Netherlands (CC0), then Flanders and Brussels once the bulk download is found.
3. **Spain**: one national source; start with MDT05 through the WCS (5 m, a service like RGE ALTI's), MDT02 if its files can be fetched by a script.
4. **Germany**, Land by Land: Bavaria and Baden-Württemberg first (mountains), then North Rhine-Westphalia and Lower Saxony (indexed tiles); the others as their download paths are confirmed. Regions not yet covered stay at 10 m from Copernicus.
5. **Italy**: Alto Adige first (2.5 m, CC0), then other regions as their licences are confirmed; the rest at 10 m.

## Open questions for Hugo

1. **The order above:** keep it, or start with another country?
2. **Italy outside regional LiDAR:** use TINITALY (10 m, bare ground, CC BY 4.0) instead of Copernicus? Its contours would no longer draw the edges of woods; still every 10 m.
3. **The Netherlands is flat:** keep the D-79 rule (5 m), knowing that most of the country will show almost no lines? A finer interval (1 m or 2.5 m) would be a new decision.
4. **Mountains above 2,000 m** (Switzerland, and the Alps elsewhere): the models there are less accurate (1 to 3 m). Keep 5 m lines there, as OSTIE already does in the French Alps with RGE ALTI?

## How it was checked

On 11/12/2026, from the publishers' pages and metadata records (swisstopo, its STAC index, ahn.nl and the PDOK download feed, the Walloon and Flemish catalogues, the Spanish IDEE metadata and the CNIG download page, the Bolzano and Tuscany catalogues, opengeodata.nrw.de), plus web searches restricted to official domains for the German Länder and the Italian regions. No data was downloaded.
