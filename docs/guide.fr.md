# OSTIE pour les nuls

*Version française du [guide en anglais](guide.md). État du 15/12/2026 : ce guide décrit ce que l'appli fait aujourd'hui, pas ce qui est prévu, sur Android et sur iPhone. Là où les deux téléphones diffèrent, le guide le dit ; la liste est dans *Android et iPhone*, à la fin.*

OSTIE est une carte qui marche sans réseau. Tu télécharges une région une fois ; ensuite tu peux te repérer, poser des points, mesurer et enregistrer ton trajet en mode avion. Rien ne sort du téléphone.

## 1. Démarrer

### Télécharger pour Android

**[Télécharger OSTIE.apk](https://github.com/head0/OSTIE2/releases/latest/download/OSTIE.apk)** · Android 12 ou plus récent · sans compte

1. Ouvre ce lien **sur le téléphone**. Le navigateur télécharge `OSTIE.apk` : ouvre-le (depuis la notification, ou depuis *Téléchargements*).
2. La première fois, Android dit que le navigateur n'a pas le droit d'installer des applis : touche **Paramètres**, active **Autoriser cette source**, reviens, puis touche **Installer**.
3. Ouvre OSTIE. Elle s'ouvre sur **Mes cartes**, onglet **Télécharger** : choisis un pays, puis une région, en Wi-Fi de préférence. Aucun fichier carte à aller chercher à la main. Plus tard, c'est au même endroit : **Menu** → **Mes cartes** → **Télécharger**.

Sur GitHub, **Code** → **Download ZIP** est le code source, avec des centaines d'images, pas l'appli : ne t'en sers pas pour installer OSTIE.
Pour une version plus récente, télécharge le même lien et installe par-dessus l'ancienne : cartes, points et traces restent.
Tu avais déjà une version de test d'OSTIE (depuis les *Actions* de GitHub, ou installée par câble) ? Elle est signée avec une autre clé : suis d'abord *Passer d'une version de test* juste en dessous.

### Passer d'une version de test

Une version de test d'OSTIE (depuis les *Actions* de GitHub, ou installée par câble) est signée avec une autre clé que le téléchargement : Android refuse d'installer l'une par-dessus l'autre (*Application non installée*). Il faut d'abord la désinstaller, et **désinstaller efface tout ce qu'OSTIE gardait** : cartes, points, lignes, traces, sources, réglages. Sauve d'abord ce qui peut l'être :

1. Dans l'ancienne appli : **Menu** → **Envoyer ou coller** → **Tout envoyer**, puis **Partager dans un message**, et envoie-toi le texte (un e-mail à toi-même, ou une appli de notes). Tous les points, lignes, zones et traces y sont. Pas dedans : les notes et les photos des points ; les traces reviennent allégées (chaque virage de plus de 10 m est gardé).
2. Dans **Mes cartes**, note ce que tu avais : les régions, et l'adresse de chaque source ajoutée à la main. Garde l'original de chaque fichier carte importé. Un découpage d'une source est à refaire.
3. Désinstalle OSTIE : appui long sur son icône → **Infos sur l'appli** → **Désinstaller**.
4. Installe le téléchargement (*Télécharger pour Android*, en haut de ce guide).
5. Dans la nouvelle appli : copie tout le texte que tu t'es envoyé, puis **Menu** → **Envoyer ou coller** → **Coller un texte** → **Ajouter**.
6. Retélécharge tes régions (**Menu** → **Mes cartes** → **Télécharger**), rajoute tes sources, réimporte tes fichiers carte.

### Premier lancement

1. Installe l'appli (voir plus haut ; sur iPhone, *Getting it* dans le README) et ouvre-la.
2. Au premier lancement, elle ouvre **Mes cartes** sur les régions, rangées par pays : France, Benelux… Rien n'est encore téléchargé, à part la carte du monde légère livrée avec l'appli. Appuie sur un pays (**A · Ouvrir**) pour voir ses régions, et sur **B · Retour** pour remonter d'un niveau. Choisis une région et télécharge-la, en Wi-Fi de préférence : une région pèse entre 70 et 400 Mo.
3. C'est tout. La carte reste sur le téléphone et n'expire jamais.

Pas de réseau, ou une carte faite ailleurs ? Sur **Mes cartes** la ligne **Importer un fichier carte…** prend un fichier carte (`.pmtiles`) présent sur le téléphone : reçu de quelqu'un, ou fabriqué sur un ordinateur avec les scripts du dépôt OSTIE-Maps. Une carte importée ainsi vient pour l'instant sans ses noms de lieux, son relief ni ses courbes de niveau. Quatre façons de faire ta propre carte : *Tes propres cartes, pas à pas* plus bas.

### Plusieurs cartes

Chaque carte que tu télécharges, ouvres ou découpes s'ajoute aux autres : rien n'est effacé. **Cartes** les liste sous *Sur le téléphone*, en deux groupes : *Cartes de l'application* (les régions toutes prêtes) et *Mes ajouts* (ce que tu as découpé ou ouvert depuis un fichier), celle qui est dessinée au-dessus en premier. La dernière carte installée passe au-dessus.

Là où deux cartes couvrent le même endroit, **une seule est dessinée** : celle du dessus cache celle du dessous sur tout son rectangle, si bien qu'aucune route ni aucun nom n'apparaît en double. Chaque carte garde son ombrage et ses courbes de niveau.

- **L'ordre est celui du panneau Carte** (plus bas) : *Montrer en premier* n'existe plus, sauf sur une carte que le démarrage prudent a mise de côté après un plantage, pour la réessayer.
- **X · Supprimer** retire une carte avec ses noms de lieux, son relief et ses courbes de niveau, après confirmation. Les autres cartes restent. Une région toute faite peut être téléchargée de nouveau.
- Une région téléchargée de nouveau remplace sa propre copie, et rien d'autre. Une carte ouverte depuis un fichier, ou découpée sur un serveur de cartes, est une carte de plus, nommée d'après sa date.
- La recherche lit les noms de lieux de toutes les cartes (un lieu présent dans deux cartes n'est listé qu'une fois). L'altitude, le profil et la ligne de vue viennent de la carte du dessus qui couvre le point et qui a un relief.
- Une carte qui était déjà sur ton téléphone avant cette version reste, listée sous sa date.
- Chaque carte montre ce que pèsent ses fichiers sur le téléphone, et le haut de l'écran donne la place libre.
- **Un téléchargement qui ne s'est pas terminé** (tu as quitté l'écran, le Wi-Fi a coupé) : la carte est là, et sa ligne dit ce qui manque, par exemple *Manque : les courbes de niveau*, même sans réseau. Avec une connexion, **Y · Récupérer ce qui manque** ne télécharge que ces fichiers, pas la carte une seconde fois ; le poids en Mo est annoncé avant.
- **L'écran s'éteint pendant un téléchargement** (téléphone dans la poche) : Android continue le transfert ; OSTIE attend et ne touche pas à la carte tant que tu ne rallumes pas. Il installe alors la carte, l'affiche et le dit. Les noms, le relief et les courbes de niveau d'une région viennent après sa carte : si la carte est arrivée écran éteint, ils sont récupérés une fois l'écran rallumé.
- **Mise à jour disponible :** quand tu ouvres l'écran avec une connexion, une région dont les fichiers ont changé au catalogue le dit. **Y · Mettre à jour** télécharge la région de nouveau (le poids est sur le bouton) et remplace sa propre copie. Rien n'est jamais téléchargé sans que tu appuies.
- Une carte qui était sur ton téléphone avant cette version, ou que tu as ouverte depuis un fichier ou découpée toi-même, ne dit jamais *manque* ni *mise à jour disponible* : l'app ne sait pas d'où elle vient. Télécharge sa région une fois de nouveau et elle le saura.
- La carte du monde est sous toutes les autres et n'est pas dans la liste.

### Le panneau Carte : ce que je vois

Le bouton **Carte** (les feuilles empilées), un **appui long sur Volume −**, **Y** sur une manette, ou **Menu** → **Vue et couches de carte** ouvre le panneau Carte. En paysage il se met à droite et la carte se rétrécit à côté, le réticule toujours au milieu de ce que tu vois.

**Ce que je vois est une liste de couches (D-104), la ligne du haut dessinée au-dessus :**
- **Carte** : toutes les cartes dessinées. **Traits de la carte** : les mêmes cartes en traits seuls (chemins, routes, courbes de niveau, rivières, noms, et les bâtiments par leur contour), à mettre sur une photo. Puis une ligne par source de photos (une carte découpée dans un serveur de photos ou de tuiles), au nom de la source, listée seulement quand ses photos sont à l'écran.
- Chaque ligne a, de gauche à droite : la **poignée** (≡) : tiens-la et fais glisser la ligne vers le haut ou le bas pour changer l'ordre ; le **nom** et combien la couche se voit (*100 %*) ; la **case** : cochée, la couche est dessinée ; **−** et **+** : de 10 en 10 %, de 10 à 100 %. Avec les touches : haut et bas choisissent une ligne, **OK** coche ou décoche la case, gauche et droite changent le pourcentage. Sur iPhone la poignée et les cases font une ligne de haut (54 points) et, avec VoiceOver, la poignée a les actions *Monter* et *Descendre* ; le panneau défile quand la liste est longue.
- Une source qui sort de l'écran garde sa place et ses réglages pour quand tu y reviens.
- Une carte vue à moins de 100 % est transparente morceau par morceau : là où deux de ses morceaux se recouvrent (les bouts arrondis de deux rues à un carrefour, une route sur son bord), ils se voient un peu plus clairs ou plus foncés.
- La première fois, la liste est faite d'après la vue que tu avais : *Carte*, *Photo*, *Traits sur photo* ou *Photo transparente* (son pourcentage va aux photos).
- **Volume −** (appui court) met dessus tour à tour la carte, les photos, puis les traits de la carte sur les photos, et le dit dans un court message ; sans photo à l'écran, il le dit. Les pourcentages restent ceux que tu as mis. L'iPhone n'a pas de touches de volume : c'est **Menu** → **Toutes les actions** → **Vue suivante**.
- **Grille**, **Relief**, **Courbes de niveau** : affichés ou non (*oui* / *non*).
- **Garder cette zone hors ligne ›** et **Toutes mes cartes ›** ouvrent *Mes cartes*.

La liste (ou la vue), les pourcentages et les trois interrupteurs sont gardés après un redémarrage. La recherche, l'altitude, le profil et la ligne de vue ne changent pas.

### Une carte venue d'un autre serveur

OSTIE peut aussi découper une carte dans un serveur de cartes que tu connais, du moment qu'il publie son adresse sous la forme habituelle (avec `{z}`, `{x}` et `{y}` dedans).

Depuis le panneau Carte (bloc I3), il n'y a plus de mode expert : ces lignes sont dans **Mes cartes** pour tout le monde. Les cartes déjà découpées ou ouvertes depuis un fichier restent sur le téléphone.

1. **Cartes** → **Ajouter une source de carte…** : donne-lui un nom et colle son adresse. Ça se fait une seule fois.
2. Affiche à l'écran la zone que tu veux, au zoom de départ que tu veux.
3. **Cartes** → la ligne de ta source (**Découper cette vue**) → **A · Découper**.
4. Choisis le détail avec les flèches (ou ▲ ▼). Le panneau dit ce que la carte montrera, de la vue à l'écran (*De*) au détail le plus fin que tu demandes (*À*), et combien de mètres de terrain couvre un point de l'image :

   | Dans le panneau | Ce qu'on y voit |
   | --- | --- |
   | vue large | villes et grandes routes |
   | secteur | villages et routes |
   | terrain | pistes et bâtiments |
   | fin | maisons et sentiers |
   | très fin | arbres et voitures |

   Il annonce aussi le nombre de tuiles et le poids approximatif en Mo. **A · Télécharger**.

**Une source depuis un fichier.** Mobile Atlas Creator et ATAK gardent chaque source de carte dans un petit fichier `.xml` (un *customMapSource* : un nom, des zooms et une adresse). Envoie ce fichier sur le téléphone (par mail, une messagerie ou un câble USB), puis touche-le et choisis **Ouvrir avec OSTIE**, ou passe par **Cartes** → **Importer un fichier carte…**. Sa ligne rejoint les sources de l'écran Cartes, avec ses zooms (*zooms 10 à 16*), et une découpe reste ensuite dedans.

Le plus petit fichier de ce genre, à écrire à la main avec l'adresse d'un serveur que tu as le droit d'utiliser :

```xml
<customMapSource>
  <name>My server</name>
  <minZoom>10</minZoom>
  <maxZoom>17</maxZoom>
  <url>https://tiles.example.org/{$z}/{$x}/{$y}.png</url>
</customMapSource>
```

- Une source du même nom est remplacée par celle du fichier : renvoyer un fichier corrigé, c'est comme ça qu'on corrige une source.
- Une adresse qui commence par `http://` est demandée en `https://`, comme pour toute source ; un serveur qui ne répond qu'en `http` ne donne aucune tuile.
- OSTIE refuse, dit pourquoi et n'ajoute rien quand le fichier n'est pas une source de carte de ces outils, n'a pas de nom ou pas d'adresse, a des zooms manquants, inversés ou hors de 0 à 22, numérote ses tuiles autrement (`{$q}` façon Bing, lignes comptées depuis le sud, projection autre qu'EPSG:3857), déclare un DOCTYPE, ou dépasse 64 Ko. Seul le type *customMapSource* est lu : les sources WMS et multicouches de Mobile Atlas Creator ne le sont pas.

Bon à savoir :

- Le serveur voit quelle zone tu demandes. Le droit de garder ses cartes hors ligne se règle entre toi et son fournisseur : **vérifie ses conditions d'utilisation**.
- Une telle carte est faite d'images : elle s'affiche telle quelle, mais la recherche ne trouve pas ses noms de lieux, et elle n'a pas de relief.
- Si le réseau tombe pendant la découpe, les tuiles qui ne sont pas arrivées sont redemandées une fois à la fin. S'il en manque encore, la carte est installée quand même et OSTIE dit *Carte installée avec des trous : N tuiles sur M manquent* : ces parties restent vides. Supprime-la et redécoupe-la avec du réseau.
- Plus de 20 000 tuiles d'un coup, c'est refusé : demande moins de détail, ou une zone plus petite.
- **X · Oublier** retire une source de la liste. Les cartes déjà découpées restent.

### Une carte faite sur un ordinateur (MBTiles)

Mobile Atlas Creator, QGIS et GDAL savent enregistrer une carte en un seul fichier **MBTiles** (`.mbtiles`). Envoie-le sur le téléphone (mail, messagerie ou câble USB dans `Download/`), puis touche-le et choisis **Ouvrir avec OSTIE**, ou passe par **Cartes** → **Importer un fichier carte…**. OSTIE le convertit sur le téléphone en sa propre carte (*Conversion de … en carte… N %* ; **RETOUR** annule et ne laisse rien) et l'installe au-dessus des autres, sous le nom écrit dans le fichier.

- Dans Mobile Atlas Creator : *Atlas format* → **MBTiles SQLite**. Dans QGIS : *Traitement* → **Générer des tuiles XYZ (MBTiles)**, en PNG ou JPEG.
- Seules les cartes en images sont lues (PNG, JPEG ou WebP, un seul type par fichier). Un MBTiles vectoriel (`pbf`) est refusé : le style d'OSTIE ne sait pas dessiner un autre schéma.
- Le téléphone doit avoir de la place libre pour environ deux fois le fichier pendant la conversion ; sinon OSTIE le dit et n'ajoute rien.
- Sur l'émulateur de test, un fichier de 43 Mo a pris environ 2 secondes.
- OSTIE refuse, dit pourquoi et n'ajoute rien quand le fichier n'est pas un MBTiles, n'a pas de tuiles, mélange des types d'images, a des niveaux de zoom hors de 0 à 22 ou des limites hors du monde, contient plus de 500 000 tuiles, ou est abîmé ou coupé.
- Comme une carte découpée, elle est faite d'images : pas de noms de lieux à chercher, pas de relief.

### Tes propres cartes, pas à pas

Quatre façons d'avoir une carte qui n'est pas dans la liste des régions, toutes dans **Mes cartes**. Ce qu'OSTIE refuse, et pourquoi, est dans les deux parties juste au-dessus.

| Tu veux | Route | Il faut |
| --- | --- | --- |
| Une carte dessinée d'une zone de ton choix, comme les régions, faite de la même façon | 1. Une copie d'`OSTIE-Maps` | Un compte GitHub, un navigateur |
| Une carte faite à partir de tes propres données, ou de n'importe quelle image du terrain | 2. QGIS | QGIS sur un ordinateur |
| Une carte venue d'un serveur, préparée sur un ordinateur | 3. Mobile Atlas Creator | Mobile Atlas Creator (et Java) sur un ordinateur |
| Des photos aériennes | 4. Une source ouverte, découpée sur le téléphone | Du réseau sur le téléphone pendant la découpe |

#### 1. Ta propre région, faite comme les autres

Les régions du catalogue sont fabriquées par le dépôt `OSTIE-Maps` sur GitHub. Une copie de ce dépôt fabrique tes propres régions, avec les mêmes outils et le même style.

1. Sur github.com, ouvre `head0/OSTIE-Maps`. Si ce n'est pas le tien, clique **Fork** (en haut à droite), puis **Create fork** : tu as maintenant ta propre copie. Dans cette copie, ouvre l'onglet **Actions** et clique **I understand my workflows, go ahead and enable them**.
2. Ouvre le fichier `regions.json` et clique le crayon (**Edit this file**).
3. Juste après la ligne `"regions": [`, colle ce bloc :

   ```json
       {
         "id": "my-area",
         "name": "My area",
         "group": ["france"],
         "maxzoom": 15,
         "osm": ["europe/france/lorraine"],
         "elevation": "rgealti",
         "polygon": [[6.15, 49.08], [6.25, 49.08], [6.25, 49.15], [6.15, 49.15], [6.15, 49.08]]
       },
   ```

   Tu dois voir ton bloc au-dessus de celui de `luxembourg`, avec le même retrait.
4. Adapte-le à ta zone :
   - `id` : un nom court en minuscules, avec des tirets, sans espace. `name` : le nom affiché dans l'appli. `group` : sa place dans la liste de l'appli, le pays ou le groupe depuis le haut (`["france"]`, `["benelux"]`, `["benelux", "belgium"]`…).
   - `polygon` : les coins de ta zone, chacun en `[longitude, latitude]`, le dernier identique au premier. Sur openstreetmap.org, un clic droit → **Afficher l'adresse** donne *latitude, longitude* d'un endroit (attention, dans l'autre ordre). Commence petit : 0,1° fait environ 7 à 11 km.
   - `osm` : l'extrait Geofabrik qui couvre la zone (son chemin sur download.geofabrik.de sans `-latest.osm.pbf`), pour les noms de lieux : `europe/luxembourg`, `europe/france/lorraine`, `europe/france/alsace`…
   - `elevation` : `rgealti` en France, `lidar-lu` au Luxembourg. La vérification de *Build one region* ci-dessous a besoin de l'un des deux.
5. Clique **Commit changes…**, choisis **Create a new branch for this commit**, garde le nom proposé par GitHub, puis **Propose changes**. Inutile d'ouvrir la pull request qu'il propose ensuite.
6. Ouvre **Actions** → **Build one region** (à gauche) → **Run workflow**. Dans *Use workflow from*, choisis ta nouvelle branche ; dans *Id of the region*, tape ton `id`. Clique le bouton vert **Run workflow**.
7. Attends. Au bout d'une minute une ligne apparaît avec un point jaune ; il devient une coche verte quand les fichiers sont prêts (environ 3 minutes pour la zone d'exemple, 7 km × 8 km, dont la carte pèse 6 Mo). Une croix rouge : clique dessus, l'étape en rouge dit pourquoi (souvent une faute de frappe dans `regions.json`).
8. Clique sur l'exécution, descends tout en bas : sous **Artifacts**, clique ton `id` pour télécharger un zip. Décompresse-le sur l'ordinateur : `my-area.pmtiles` est la carte ; les autres fichiers sont son relief, ses courbes de niveau et ses noms de lieux.
9. Envoie `my-area.pmtiles` sur le téléphone (câble USB dans `Download/`, ou par mail).
10. Dans OSTIE : **Cartes** → **Importer un fichier carte…** → choisis-le. Tu dois voir *Carte installée*, et ta zone dessinée, au-dessus des autres.

Bon à savoir :

- Une carte importée depuis un fichier arrive pour l'instant **sans** ses noms de lieux, son relief ni ses courbes de niveau, même si le zip les contient.
- Pour que ta copie publie ses régions chaque mois comme l'original, mets ton bloc sur la branche principale (à l'étape 5, **Commit directly to the main branch**) et lance **Actions** → **Publish maps** → **Run workflow** : il fabrique toutes les régions du fichier (jusqu'à deux heures) et les range dans **Releases**.
- L'appli ne lit que le catalogue de `head0/OSTIE-Maps`. Pour une appli qui liste les régions de ta copie, une ligne d'une copie de l'appli OSTIE doit pointer vers `https://github.com/<ton compte>/OSTIE-Maps/releases/latest/download/catalogue.json` (`CATALOGUE_URL` dans `core/src/commonMain/kotlin/ostie/core/map/MapCatalogue.kt`), et cette copie fabrique son propre APK. Le README d'`OSTIE-Maps` explique le reste (autres sources, relief, vérifications).

#### 2. De QGIS à un fichier MBTiles

QGIS (gratuit, qgis.org) dessine toutes les données que tu as et enregistre ce qu'il montre en fichier MBTiles.

1. Installe QGIS et ouvre-le avec un nouveau projet.
2. Ajoute ce que tu veux voir : tes propres fichiers (glisse-les sur la fenêtre), ou une image du terrain venue d'un serveur : dans le panneau **Explorateur**, clic droit sur **XYZ Tiles** → **Nouvelle connexion…**, donne un nom, colle une des adresses de la route 4 dans **URL**, **OK**, puis double-clique la nouvelle ligne. N'utilise pas le serveur de tuiles d'OpenStreetMap pour ça : ses règles interdisent d'enregistrer ses tuiles en masse.
3. Déplace et zoome la carte jusqu'à ce que ta zone remplisse la fenêtre.
4. Menu **Traitement** → **Boîte à outils**. Dans son champ de recherche tape `xyz`, puis double-clique **Générer des tuiles XYZ (MBTiles)**.
5. Remplis : **Emprise** → la flèche → **Utiliser l'emprise du canevas de carte** ; **Zoom minimum** 10 ; **Zoom maximum** 16 (chaque niveau de plus fait environ quatre fois la taille) ; **Format des tuiles** PNG ou JPG ; **Fichier de sortie** → **Enregistrer vers un fichier…**, un nom qui finit par `.mbtiles`.
6. Clique **Exécuter**. La barre se remplit ; le journal finit par le nom de ton fichier. Quelques minutes pour une petite zone.
7. Envoie le fichier sur le téléphone (câble USB dans `Download/`, ou mail).
8. Touche-le et choisis **Ouvrir avec OSTIE**, ou dans OSTIE **Cartes** → **Importer un fichier carte…**. Tu dois voir *Conversion de … en carte… N %*, puis *Carte installée*.

#### 3. De Mobile Atlas Creator à un fichier MBTiles, ou un fichier source

Mobile Atlas Creator (gratuit, demande Java) télécharge une zone depuis un serveur de cartes et la range dans un fichier. Ses sources de cartes sont de petits fichiers `.xml` ; ces mêmes fichiers s'ouvrent dans OSTIE comme une source à découper sur le téléphone.

**Un fichier MBTiles :**

1. Écris un fichier source pour le serveur (l'exemple d'*Une source depuis un fichier* plus haut, avec une adresse de la route 4) et mets-le dans le dossier `mapsources` de Mobile Atlas Creator. Lance Mobile Atlas Creator : la source est dans la liste **Map source**. Choisis-la.
2. Quand il demande un nouvel atlas, choisis le format **MBTiles SQLite** (plus tard : menu **Atlas** → **Convert Atlas Format**).
3. Coche les niveaux de zoom voulus sous **Zoom Levels** (par exemple 10 à 16).
4. Sur la carte, trace un rectangle sur ta zone. **Add selection**.
5. **Create atlas**. Une fenêtre montre le téléchargement ; à la fin, **Open Atlas Folder** montre le fichier `.mbtiles` (dans le dossier `atlases`).
6. Envoie-le sur le téléphone et ouvre-le avec OSTIE, comme aux étapes 7 et 8 de la route 2.

**Un fichier source, pour découper sur le téléphone à la place :**

1. Envoie le même fichier source `.xml` sur le téléphone (mail ou câble USB).
2. Touche-le et choisis **Ouvrir avec OSTIE**, ou **Cartes** → **Importer un fichier carte…**. Tu dois voir sa ligne parmi les sources de l'écran Cartes, avec ses zooms.
3. Continue comme aux étapes 2 à 4 d'*Une carte venue d'un autre serveur* (mettre la zone à l'écran, **Découper cette vue**, choisir le détail, **Télécharger**).

ATAK utilise les mêmes fichiers sources : un fichier reçu d'un utilisateur d'ATAK s'ouvre de la même façon.

#### 4. Des photos aériennes d'une source ouverte

OSTIE propose lui-même les photos aériennes ouvertes de la France et du Luxembourg (D-103) : **Cartes** → **Télécharger**, sous *Sources ouvertes · France* et *Sources ouvertes · Luxembourg*, au-dessus de *Mes sources*. Chaque ligne dit qui fournit les images et sous quelle licence. Il ne faut ni clé ni compte, et rien n'est téléchargé avant que tu choisisses une source et découpes une zone.

| Dans OSTIE | Ce que c'est | Licence | Conditions du fournisseur |
| --- | --- | --- | --- |
| **Photos aériennes · France (IGN)** | Les photos aériennes de la France par l'IGN (BD ORTHO), 20 cm | Licence Ouverte 2.0 | [cartes.gouv.fr/cgu](https://cartes.gouv.fr/cgu/) |
| **Carte IGN (Plan IGN)** | La carte dessinée de l'IGN | Licence Ouverte 2.0 | [cartes.gouv.fr/cgu](https://cartes.gouv.fr/cgu/) |
| **Photos aériennes · Luxembourg** | Les dernières photos aériennes du Luxembourg (Orthophoto ACT), par l'Administration du cadastre et de la topographie, 10 cm | CC0 1.0 | [data.public.lu](https://data.public.lu/fr/datasets/bd-l-ortho-webservices-wms-et-wmts/) |

**Vérifie les conditions d'utilisation du fournisseur** avant de garder ses images : OSTIE les a lues en ajoutant chaque source (décembre 2026) et ne garantit ni qu'elles restent les mêmes ni que le service répond encore.

1. Mets ta zone à l'écran, au zoom d'où tu veux partir.
2. **Cartes** → **Télécharger** → la ligne de la source → **A · Découper**. Choisis le détail, puis **Télécharger**, comme aux étapes 4 et 5 d'*Une carte venue d'un autre serveur*. Une zone de 10 km × 10 km jusqu'à *fin* (zoom 17, 0,8 m par point) fait environ 3 400 tuiles et 75 Mo.
3. Tu dois voir *Carte installée* et la photo au-dessus. Sa ligne dans **Mes cartes** dit *Photo* et qui la fournit (*IGN – Géoplateforme*). Pour voir la carte dessinée par-dessus, voir *Voir deux cartes à la fois* plus haut.

Un autre serveur que tu connais s'ajoute toujours à la main sous *Mes sources* (**Ajouter une source de carte…**, avec un nom).

### Garder OSTIE utilisable par-dessus l'écran de verrouillage (Android)

**Menu** → **Réglages** → **Sur verrouillage** (la ligne dit *non*) l'allume ; la même ligne l'éteint. L'avertissement ci-dessous est écrit juste sous la ligne. C'est éteint au départ et le choix est gardé après un redémarrage. La ligne est aussi dans **Toutes les actions**.

Quand c'est allumé, l'écran s'éteint comme d'habitude, et en rallumant le téléphone tu retrouves OSTIE tout de suite, sans taper le mot de passe. **Quiconque rallume le téléphone voit ta carte, ta position et tes points sans le mot de passe.** Le téléphone reste verrouillé pour tout le reste : la touche Accueil ou une autre application demande le mot de passe. Importer un fichier carte ouvre le sélecteur de fichiers du téléphone, qui demande d'abord le mot de passe.

## 2. L'écran

| Où | Quoi |
| --- | --- |
| Au centre | Le **réticule** (une petite croix). Tout se fait « là où est le réticule » : tu déplaces la carte dessous, pas l'inverse. |
| En haut à gauche | La **position du réticule**, en grand, en MGRS. La ligne dessous donne la version courte (« 92 99-6 », facile à dire à la voix) et l'**altitude** du sol à cet endroit (« 524 m alt. ») ; la ligne suivante, dès que le GPS a une position, à quelle distance le réticule est de toi et dans quelle direction (« De moi : 1.9 km · 104° mag », un cap magnétique). |
| En bas à gauche | Trois **boutons** ronds : **zoom avant** (+), **zoom arrière** (−) et **Ma position** (la cible). En paysage ils sont en ligne le long du bas, en portrait l'un au-dessus de l'autre. Les crédits de la carte sont dans **Réglages** → **À propos, licences** (D-90). |
| À droite | Une colonne le long du bord droit, de haut en bas : **Carte** (les feuilles empilées : il ouvre le panneau Carte, plus bas), **Menu** (trois traits), **Chercher** (la loupe), et le grand bouton orange **Actions**, qui ouvre la roue (plus bas). Quand une manette est branchée, la lettre du bouton de la manette qui fait la même chose est écrite dans une petite étiquette sur le bouton ; sans manette, il n'y a aucune lettre nulle part. |
| Sur la carte | La **grille** : des traits sombres fins avec des numéros (voir plus bas). |

Tu déplaces la carte avec un doigt et tu zoomes avec deux, comme partout, ou avec les boutons + et −.

### La roue d'actions

Huit grandes actions autour du réticule, chacune agit là où est le réticule : **Point**, **Y aller**, **Mesurer**, **Ligne**, **Garder la carte**, **Zone**, **Trace**, **Copier position**, dans le sens des aiguilles d'une montre depuis le haut. Trois façons de l'ouvrir :

- le bouton orange **Actions** ;
- un **appui long sur la carte** : le réticule saute là où tu as appuyé, puis la roue s'ouvre ;
- un **appui long sur Volume +**, ou le centre de la croix directionnelle (**OK**, ou Entrée sur un clavier).

Touche une action pour la faire ; touche la carte autour, ou **Retour**, pour fermer la roue. Avec les touches, une flèche choisit l'action de son côté de la roue (appuie encore pour continuer à tourner), **Volume +** et **Volume −** tournent d'une action à la fois, et **OK** (ou **A**) fait l'action montrée en orange.

| Action | Ce qu'elle fait |
| --- | --- |
| **Point** | Ouvre les symboles avec le point simple choisi : valide encore une fois pour un point simple. Avec le réticule sur un point, elle devient **Ouvrir le point** et ouvre la fiche de ce point (voir *Mes points et traces*). |
| **Y aller** | Lance le guidage vers le réticule ; devient **Arrêter le guidage** pendant le guidage. |
| **Mesurer** | Lance une mesure depuis le réticule ; devient **Fin de mesure** pendant une mesure. |
| **Ligne**, **Zone** | Dessine une ligne ou une zone au réticule, point par point : voir *Lignes et zones* (partie 5). Pendant une mesure, **Ligne** devient **Garder en ligne** (partie 6). |
| **Garder la carte** | *Garder cette zone hors ligne* : **Mes cartes** s'ouvre sur les sources (les sources ouvertes, puis les tiennes) pour en choisir une ; puis ce que pèse la zone à l'écran, entourée d'un cadre orange sur la carte, puis **Télécharger**. |
| **Trace** | Lance l'enregistrement de ta trace ; devient **Arrêter la trace** pendant l'enregistrement. |
| **Copier position** | Copie la position du réticule, dans le format montré en haut à gauche, prête à coller dans un message. |

### Le menu court

**Menu** ouvre un menu court de six lignes : **Missions**, **Mes points et traces**, **Envoyer ou coller**, **Mes cartes**, **Réglages** et **Toutes les actions**. En paysage, les six lignes tiennent sans défiler. **Toutes les actions** est le menu de toutes les actions, en trois groupes (**Carte**, **Points et mesures**, **Réglages**) : dans ce guide, **Menu** → **Grille** veut dire **Menu** → **Toutes les actions** → **Grille**. **Retour** (ou **B**) y ramène au menu court.

### Missions

**Menu** → **Missions** prépare une sortie avant de partir (bloc F5a). **Nouvelle mission** crée *Mission 1*, *Mission 2*… et l'ouvre.

- **Itinéraires.** Une mission a un itinéraire **Principal**, et autant de **Variantes** et de **Replis** que tu veux. Chacun est une de tes lignes. **Ajouter un itinéraire** : choisis le type, puis **Le tracer à la croix** (le tracé habituel, sa ligne nommée d'après la mission) ou **Prendre une de mes lignes**. Un nouveau principal remplace l'ancien, qui reste une de tes lignes.
- **Un itinéraire** ouvre sa fiche : longueur, dénivelé, temps de marche à l'allure de la mission, et le profil du terrain, ses parties raides (20 % et plus sur 100 m) hachurées et les points du chemin marqués. Puis **Voir sur la carte**, **Modifier les points**, **Type** (change à chaque appui ; une ligne qui devient le principal échange sa place avec l'ancien, qui prend son type), **L'inverser**, les points à moins de 50 m du chemin, et **Retirer de la mission** (la ligne reste dans **Mes points et traces**).
- **Départ** : le **Jour** et l'**Heure** (− et + les changent d'un jour et d'un quart d'heure), et l'**Allure** (lente, normale, rapide). **Sur le téléphone** dit si tes cartes et ton relief couvrent chaque itinéraire.
- **Avant de partir** donne d'abord la réponse en mots (*Retour avant la nuit* ou *Retour après la nuit*, avec la marge), puis les heures, et l'heure limite pour rentrer avant la fin du jour : si tout le principal tient, **Quitter l'arrivée au plus tard à …** *par le repli* (ou *par le même chemin* sans repli) ; sinon **Demi-tour au plus tard à …** et à quelle distance sur le principal, en le refaisant en sens inverse. C'est calculé à l'allure de la mission : si tu vas plus vite, fais demi-tour plus tôt. Ensuite les chiffres de chaque itinéraire.
- **Sur la carte** le principal est en trait plein, une variante en tirets, un repli en tiret-point.
- **Démarrer** suit l'itinéraire principal et enregistre ta trace sous le nom de la mission et la date (une trace déjà en cours est renommée, et continue). Il faut un itinéraire principal ; la position est demandée si elle ne l'était pas.
- **Le suivi**. Un bandeau sous la position donne le type d'itinéraire et le cap du chemin environ 100 m plus loin (il tourne donc avec les virages), avec sa flèche ; le prochain point du chemin et la distance le long du chemin ; ce qui reste et son temps de marche ; *Retour* par le repli quand tu suis le principal (sinon par la fin de cet itinéraire) et la fin du jour, recalculés en route ; et l'heure limite : **Demi-tour avant …** si tout le principal ne tient pas, **Quitter la fin avant …** s'il tient (calculée depuis l'heure où tu as démarré ; en rouge une fois passée).  L'itinéraire suivi est tracé plus épais. La petite flèche à droite du bandeau le range au bord de l'écran ; la même flèche le fait revenir, et elle devient rouge tant que tu es hors du chemin ou après l'heure limite. À plus de 100 m  du chemin, le bandeau passe au rouge : **Hors du chemin**, sa flèche montre le point le plus proche du chemin et une ligne rouge en tirets t'y relie ; il s'efface tout seul quand tu es revenu. Il n'y a pas de son. **Y aller** met en pause le bandeau de la mission tant qu'il est actif.
- **Toucher le bandeau** (ou **Menu** → **Missions** pendant un suivi) ouvre la mission : **Quel chemin** (✓ sur celui qu'on suit, avec la distance de chacun à toi : toucher *Variante* te guide jusqu'à elle puis le long ; *Repli* rejoint son point le plus proche en ligne droite, l'app ne calculant pas d'itinéraire, puis la suit), **Faire demi-tour** (le même itinéraire à l'envers, d'où tu es ; retouché, le sens prévu) et **Finir la mission**. Au bout de l'itinéraire, le bandeau le dit ; touche-le, puis **Finir la mission** : le bilan (ce que tu as parcouru, en combien de temps, à quelle heure) et la trace gardée.
- **Écran éteint, appli fermée.** La trace continue de s'enregistrer écran éteint (voir *Enregistrer ma trace*). Si le téléphone ferme l'appli, la mission est toujours suivie quand tu la rouvres, même itinéraire, même sens, jusqu'à ce que tu la finisses, même sur une boucle. Sur Android c'est la même trace ; sur iPhone l'enregistrement ne survit pas à la fermeture de l'appli : à la réouverture une nouvelle trace démarre sous le même nom, *mission · date* (une deuxième trace : les points de la première partie pas encore sauvés, jusqu'à 20, sont perdus). Si la mission ou l'itinéraire est supprimé entre-temps, l'appli le dit (*Le chemin n'est plus là*) et le suivi s'arrête ; la trace continue et s'arrête à la main. Tant que l'appli est fermée, rien n'est calculé ni affiché : le bandeau repart à la première position après l'ouverture. Sur iPhone, écran verrouillé ou une autre appli devant, la trace continue et le bandeau n'est pas calculé ; il l'est de nouveau dès qu'OSTIE est revenue à l'écran.
- **Envoyer la mission** (au-dessus de **Renommer**) copie un texte qui contient la mission : son nom, son allure, l'heure de départ, ses itinéraires (principal, variantes, replis) avec leurs lignes, et tes points à moins de 50 m. Il s'envoie comme les autres (voir *Envoyer des points, des lignes et des traces à un autre téléphone*) ; sur l'autre téléphone, **Coller un texte** dit *À ajouter : … 1 mission* et rend la mission avec les mêmes itinéraires et les mêmes types. La coller une seconde fois n'ajoute rien, et une ligne que l'autre téléphone a déjà n'est pas refaite. Une longue mission prend plusieurs messages (trois itinéraires de 40 points : 7).
- **Renommer** et **Supprimer** sont en bas de la mission. Supprimer une mission garde ses lignes.

### Mes points et traces

**Menu** → **Mes points et traces**. Trois onglets, **Points**, **Traces** et **Lignes** (lignes et zones ; gauche et droite changent d'onglet). Chaque ligne donne le nom, et à quelle distance et quel cap magnétique il est du réticule, le plus proche d'abord ; une trace ou une ligne donne d'abord sa longueur, une zone sa surface puis son contour. L'**œil** au bout d'une ligne cache l'objet de la carte, ou le remontre (**X** sur une manette) ; la dernière ligne les cache ou les montre tous. Pour l'instant, ce que les yeux cachent revient quand OSTIE redémarre.

Touche une ligne (ou **OK**) pour ouvrir sa fiche :

| Fiche d'un point | Fiche d'une trace | Fiche d'une ligne ou d'une zone |
| --- | --- | --- |
| **Y aller**, **Voir sur la carte**, **Changer le symbole**, **Cercles**, **Secteur**, **Renommer**, **Déplacer**, **Copier la position**, **Sur la carte** *oui*/*non*, **Supprimer** | **Sur la carte** *oui*/*non*, **Voir sur la carte**, **Renommer**, **Supprimer** | **Voir sur la carte**, **Renommer**, **Couleur** (chaque appui, la couleur suivante), **Sur la carte** *oui*/*non*, **Supprimer** |

La fiche d'un point, d'une ligne ou d'une zone donne aussi le **temps de marche** (*Marche ≈ 25 min*) : de toi jusqu'au point, le long de la ligne, autour de la zone (voir *Mesurer*). La fiche d'une ligne, et d'un trajet enregistré, donne aussi le **dénivelé** le long du chemin (*D+ 420 m · D− 380 m*) et son **profil d'altitude**, départ à gauche, lu sur le chemin lui-même, virage après virage. Là où le relief ne couvre pas tout le chemin, elle le dit et ne donne aucun chiffre. **Cercles**, **Secteur** et **Déplacer** sont expliqués dans *Cercles et secteur* (section 5).

**Supprimer** demande d'abord, sur **Annuler** : va à droite sur **Supprimer** et valide. Une trace en cours d'enregistrement s'arrête quand on la supprime. **Renommer** ouvre le clavier ; **OK** (ou la coche du clavier) garde le nouveau nom. **Retour** revient d'un écran ; la croix ferme tout.

### Réglages

**Menu** → **Réglages** rassemble ce qui n'a pas d'autre place (bloc I4). Une coche marque le choix en cours ; une ligne *oui* ou *non* change à chaque appui.

- **Thème** : Jour, Nuit, Nuit rouge (plus bas).
- **Format de position** : MGRS, Lat, lon ou D° M′ S″, chacun avec la position du réticule écrite dedans. C'est le format affiché en haut à gauche.
- **Angles** : **Degrés**, ou **Millièmes**, 6400 pour un tour (90° se lit 1600 mil). Tous les azimuts de l'application suivent.
- **Sur la carte** : Grille, *oui* ou *non*. **Position, soleil et lune ›** ouvre une page en deux parties. **Sous la position** dit ce que contient le bloc sous la position : **Altitude du sol** et **Distance et azimut** (*oui* au départ), **Contre-azimut** et **Pente et orientation** (*non* au départ). **Soleil et lune** choisit les pastilles du soleil et de la lune (voir *Soleil et lune*, après la section 9).
- **Ce téléphone** (Android) : Sur verrouillage, avec ce que cela laisse voir écrit dessous (*Garder OSTIE utilisable par-dessus l'écran de verrouillage*, plus haut). Sur iPhone, au même endroit, **Écran** : *S'éteint normalement*, ou *Reste allumé tant qu'OSTIE est devant* (au départ).
- **Touches de volume ›** (Android) : ce que font Volume + et Volume −, en appui court et long. Il n'y a rien à choisir.
- **À propos, licences ›** : la version d'OSTIE, sa licence, d'où viennent les données des cartes.
- **Comment fonctionne OSTIE ›** : l'écran qui explique les outils et les menus en quelques lignes chacun (le même qu'OSTIE montre au tout premier lancement, et une fois après une mise à jour qui l'apporte).

Le relief et les courbes de niveau sont dans le panneau Carte. Chaque choix est gardé après un redémarrage, là où il l'était avant.

### Jour, nuit, nuit rouge

**Menu** → **Réglages** → **Thème** : **Jour**, **Nuit** ou **Nuit rouge** ; le choix est gardé après un redémarrage. Depuis le bloc I4, le thème n'est plus une ligne de **Toutes les actions**. **Nuit** et **nuit rouge** changent la carte elle-même (bloc N1) : de nuit elle est dessinée sur un fond sombre, avec des traits et des noms clairs, en nuit rouge en rouges seulement, pour des yeux habitués au noir. Le changement est immédiat, là où tu es, avec tes points, tes traces et tes lignes dessus. Une carte photo ne peut pas être recolorée : elle reste sous un voile sombre, pas les traits des cartes au-dessus. La barre du téléphone (heure, batterie) ne change pas.

## 3. Les gestes de base

| Je veux… | Je fais |
| --- | --- |
| Voir où je suis | Le bouton **Ma position** (**A** sur une manette). La première fois, accepte la demande de localisation. Un point bleu apparaît ; dehors, compte jusqu'à 30 secondes. |
| Poser un point | Mets le réticule à l'endroit voulu, puis appuie brièvement sur **Volume +** (tenu plus longtemps, il ouvre la roue). |
| Trouver un endroit | Le bouton **Chercher** (**X** sur une manette), puis tape un nom, une adresse ou des coordonnées. Touche un résultat : la carte s'y rend. |
| Aller quelque part | Mets le réticule sur la destination, puis **Y aller** sur la roue, ou **Menu** → **Y aller** (**B** sur une manette). Une flèche, un cap et une distance s'affichent. La même ligne, devenue **Arrêter la navigation**, y met fin. |
| Voir l'autre carte | **Menu** → **Autre carte dessus** (Volume − change maintenant la vue, voir *Le panneau Carte*). La carte du dessus passe sous les autres, donc chaque carte que tu as monte à son tour (avec deux cartes, elles s'échangent). Un court message dit quelle carte est maintenant dessus ; avec une seule carte, il dit qu'il n'y a rien à changer. Appuyé plusieurs fois vite, la carte dessinée suit le dernier appui, et le message nomme la carte qui est dessus maintenant. L'ordre est gardé après un redémarrage. |
| Tout, y compris ce qui précède | **Menu** : chaque action y a sa ligne, en trois groupes (**Carte**, **Points et mesures**, **Réglages**), une ligne chacune. Un réglage montre son état à droite, en gras quand il est allumé (**Grille** *oui*). Les flèches pour choisir (gauche et droite sautent au groupe voisin), valider (**A**) pour faire, fermer (**B**) ou **Menu** pour fermer. |

## La grille

C'est la grille MGRS, celle dans laquelle est écrite la position en haut à gauche. Ce qu'elle montre dépend du zoom :

| Vue | Traits |
| --- | --- |
| Large | Tous les 10 km. Très large : tous les 100 km, marqués des lettres des carrés. De plus loin encore : pas de grille. |
| Moyenne | Des carrés de 1 km, numérotés comme la position courte : dans « 92 99-6 », le carré est à droite du trait **92** et au-dessus du trait **99**. |
| Proche | La même chose, et chaque carré coupé en neuf par des traits plus fins. Ils se numérotent comme un pavé de chiffres : 1 2 3 en bas, 7 8 9 en haut. Le « -6 » de la position dit lequel. |

Pour la cacher ou la remontrer : **Menu** → **Grille** (la ligne dit *oui* ou *non*). L'appli retient ton choix.

Le **trait épais** marque la jonction de deux fuseaux UTM (le méridien 6° E traverse le Luxembourg, près d'Useldange). De part et d'autre, les grilles penchent en sens inverse, les traits s'arrêtent au trait épais et les numéros changent : c'est normal, comme sur une carte papier. Chaque trait est numéroté au bord haut de l'écran (traits verticaux) ou au bord gauche (traits horizontaux) ; un trait horizontal qui s'arrête au trait épais est numéroté à cet endroit. Les encarts en haut à gauche (position, navigation, mesure) ne cachent jamais un numéro : un numéro qui tomberait dessous est écrit juste après eux, à leur droite pour un trait horizontal et en dessous pour un trait vertical.

## 4. Chercher

Dans la recherche, tu peux taper :

- **un lieu** : `marseille`, `gap` ;
- **une adresse** : `31 route de peppange bettembourg`. Si le numéro n'est pas connu, l'appli propose la rue ;
- **des coordonnées**, dans le format que tu veux : `32U KV 92814 99399`, `92 99-6`, `49.6116, 6.1319`, `49°36'42"N 6°07'55"E`. Point ou virgule, les deux marchent ;
- **le nom d'un de tes points** : `Point 3`.

Le bouton **123** ouvre le pavé de chiffres d'OSTIE, aux touches assez grosses pour des gants : les chiffres, le point, un espace et une touche qui efface le dernier signe. `92 99 6` (un espace pour le tiret) et `49.6116 6.1319` se tapent dessus. En paysage, le pavé se met à côté des résultats. **ABC** ramène le clavier du téléphone.

Chaque résultat affiche sa distance. Si elle est énorme, tu as sans doute fait une faute de frappe.

Les lieux et adresses viennent d'un fichier téléchargé avec la région. Si la recherche ne trouve aucun nom, retélécharge ta région (**Mes cartes**).

## 5. Les points et leurs symboles

**Volume +** pose un point simple, d'un seul appui (ou **Menu** → **Poser un point**).

Pour un point avec un symbole : **Menu** → **Point symbole…**, choisis, puis **A · Poser**.

| Symboles | Pour quoi |
| --- | --- |
| Du quotidien | Danger, point de ralliement, ressource, véhicule, personne, eau, soins, observation, **Base** (une maison), **Camp** (une tente). |
| Chasse | Mirador, affût, gibier vu, tir, sang, retrouvé. |
| OTAN | La forme et la couleur disent **qui** : rectangle bleu = ami, losange rouge = hostile, carré vert = neutre, trèfle jaune = inconnu. Le dessin dedans dit **quoi** : vide = unité, croix en X = infanterie, ovale = blindé, croix droite = santé. |
| Perso | Le crayon, en dernier : tape un émoji ou 1 à 3 lettres (« PC », « ⛺ »). |

Bon à savoir :

- **Volume +** pose toujours un point simple : un symbole se choisit toujours exprès, dans le panneau. Le panneau s'ouvre sur le dernier symbole choisi, pour poser vite dix points du même type.
- **Changer ou supprimer un point** : mets le réticule dessus, ouvre le même menu. Le panneau affiche le nom du point, avec **A · Changer** et **X · Supprimer**.
- **Enregistré tout de suite :** un point posé, changé ou supprimé est écrit dans le téléphone aussitôt. Si OSTIE ou le téléphone s'arrête, il est là au démarrage suivant.

### Lignes et zones

Une **ligne** est un tracé fait à la main : un itinéraire à suivre, une limite, un ruisseau. Une **zone** est fermée : un champ, un secteur, une zone à fouiller. Les deux se dessinent au réticule, point par point, sans glisser le doigt, donc avec des gants et avec les touches.

**Au doigt.** Ouvre la roue (bouton orange **Actions**), puis **Ligne** ou **Zone**. Un panneau s'ouvre à côté de la carte (paysage) ou dessous (portrait).
1. Déplace la carte jusqu'à mettre le réticule sur le premier endroit, puis **Ajouter un point ici**.
2. Va à l'endroit suivant, **Ajouter un point ici** encore. Le tracé suit le réticule ; chaque point a une pastille.
3. **Revenir** retire le dernier point. **Couleur** passe à la suivante des huit couleurs (rouge, orange, jaune, vert, bleu, violet, noir, blanc).
4. **Terminé** la garde. Une ligne demande 2 points, une zone 3 ; avant, Terminé ne fait rien.

Le haut du panneau montre le nombre de points, la longueur et, pour une zone, sa surface (m², ha, puis km²).

**Avec les touches seules.** Les flèches déplacent la carte d'un petit pas. **OK** appuie sur le bouton choisi (il part sur *Ajouter un point ici* et y revient). **Volume +** et **Volume −** passent d'un bouton à l'autre, pour aller à *Couleur* et *Terminé*. **X** annule. **Retour** termine : la forme est gardée si elle a assez de points, rien n'est gardé sinon.

Rien n'est écrit avant **Terminé** : un dessin pas fini quand OSTIE est fermé ou arrêté est perdu.

**Ensuite.** La forme est enregistrée sous *Ligne 1*, *Zone 1*… Elle est dessinée sur la carte sous les points et au-dessus des traces, une zone avec son nom dedans. Elle est dans **Menu** → **Mes points et traces**, onglet **Lignes** : on la renomme, change sa couleur, la cache ou la supprime là (voir *Mes points et traces*).

**Changer ses points.** Sur la fiche d'une ligne ou d'une zone, **Modifier les points** amène la carte dessus et met une pastille sur chacun de ses points. Tout se fait au réticule, comme pour dessiner :
- Mets le réticule sur un point : il prend un anneau et le grand bouton dit **Prendre ce point**. Appuie, déplace la carte, puis **Le poser ici**.
- Sur un point, **Supprimer** le retire. Une ligne garde au moins 2 points et une zone 3 : en dessous, OSTIE le dit et garde le point.
- Sur un côté entre deux points (pour une zone, aussi le côté du dernier point au premier), le grand bouton dit **Ajouter un point ici**.
- Loin de la ligne, il dit **Continuer depuis la fin** : un nouveau point après le dernier. Une zone n'a pas de fin : le bouton dit alors **Vise un point ou un côté** et ne fait rien.
- **Revenir** annule une étape à la fois. **Terminé** garde les nouveaux points, un point encore pris là où est le réticule ; la croix ou **Retour** laisse la ligne comme elle était (*Modifications non gardées*).

Le nom, la couleur et la note restent ; la longueur, le dénivelé et le profil de sa fiche suivent les nouveaux points. Avec les touches : les flèches déplacent la carte, **OK** appuie sur le grand bouton, **Volume −** va à *Supprimer*, *Revenir* et *Terminé*. Une trace enregistrée ne se modifie pas.

### Cercles et secteur

Tout point a **Cercles** et **Secteur** dans sa fiche, après **Changer le symbole**. (La ligne *Affût* du menu a disparu : pose un point, puis ouvre sa fiche.)

- **Cercles** : chaque appui donne le jeu de cercles suivant autour du point : 50 et 100 m, 100 et 200 m, 100, 200 et 300 m, 200 et 400 m, 250 et 500 m, 500 m et 1 km, puis aucun à nouveau. La fiche montre le jeu choisi.
- **Secteur** : la carte va au point et un panneau s'ouvre. Déplace la carte sur le premier bord, **Poser ce bord** ; puis sur le second bord, à la portée voulue, **Poser ce bord** encore. Le secteur est gardé et dessiné comme un coin hachuré. Le panneau donne la distance et l'azimut magnétique du point au réticule, et dit, en gras, *Un dessin, pas un dispositif de sécurité.*
  - Le secteur prend le petit côté entre les deux bords (180° ou moins), quel que soit le bord posé en premier. Pour un secteur plus large, appuie sur **Autre côté** avant de poser le second bord : le second bord garde alors le côté montré.
  - **Revenir** reprend le premier bord, **Pas de secteur** enlève le secteur, **Annuler** le laisse comme il était.
  - La fiche lit alors, par exemple, *298° – 038° mag · 250 m*.
- **Déplacer** : la carte va au point et le panneau dit *Déplace la carte là où va le point, puis pose-le.* **Le poser ici** le met au réticule ; **Annuler** le laisse. Ses cercles et son secteur le suivent.

## 6. Mesurer

**Menu** → **Mesurer**. Le départ est sous le réticule. Déplace ensuite la carte : une ligne suit, avec la distance et le cap. Des cercles autour du départ donnent l'échelle ; le panneau dit leur écart (« Cercles tous les 500 m »).

Quand la carte s'arrête de bouger, le panneau ajoute ce que fait le terrain sur cette ligne droite :

- le **profil** : le sol vu en coupe, départ à gauche ;
- **D+ / D−** : ce qu'il faut monter et descendre en allant tout droit ;
- **En vue** ou **Masqué à 1.2 km** : est-ce que quelqu'un debout au départ voit quelqu'un debout à l'arrivée, et sinon à quelle distance le terrain coupe la vue. Les arbres et les bâtiments ne sont pas comptés ;
- **Marche ≈ 25 min** : le temps de marche selon la règle des clubs de randonnée : 4 km/h à plat, 300 m de montée à l'heure, 500 m de descente à l'heure. C'est une estimation pour un marcheur avec un sac léger, sur chemin. Sans relief, pas de temps. **Y aller** donne le même temps de marche sous la distance.

Pour finir sans la garder, appuie sur **Fin de mesure** dans la barre en bas de la carte (à côté de **Poser la mesure**). Sans toucher l'écran, les deux mêmes actions se lient à un bouton de manette (*Mesurer*, *Poser la mesure*) et sont des lignes de **Menu** → **Toutes les actions** ; la règle de la roue pose.

**Poser une mesure.** Pendant une mesure, **Poser la mesure** (dans la barre en bas de la carte, ou la règle de la roue, ou **Menu** → **Toutes les actions** → **Poser la mesure**) la laisse sur la carte : sa ligne, sa distance et ses cercles restent, et tu peux en lancer une autre aussitôt, donc plusieurs tiennent ensemble. Une mesure sans longueur est permise : ce sont alors juste des cercles autour de son départ. Si la mesure a commencé sur un point, le panneau propose aussi **Poser, liée à** ce point ; OSTIE ne lie jamais sans ce choix.

Les mesures posées s'appellent *Mesure 1*, *Mesure 2*… et sont dans **Menu** → **Mes points et traces**, onglet **Mesures**. Leur fiche a **Voir sur la carte**, **Cercles** (chaque appui donne le jeu suivant : ceux des cercles d'un point, puis l'écart automatique de l'écran), **Lier au point du viseur** / **Délier de son point**, **Renommer**, **Sur la carte** (oui ou non) et **Supprimer**. Une mesure liée part de son point et le suit quand tu le déplaces ; son autre bout reste. Si le point est supprimé, la mesure reste où elle était, déliée. Les mesures posées sont gardées après un redémarrage. Elles ne passent pas par le texte d'**Envoyer ou coller**.

**Garder une mesure en ligne.** Pendant une mesure, la **Ligne** de la roue devient **Garder en ligne**. Elle garde la ligne droite du départ au réticule comme une ligne (*Ligne n*, rouge) et termine la mesure. Elle est ensuite dans **Menu** → **Mes points et traces**, onglet **Lignes**.

## 7. Enregistrer ma trace

**Menu** → **Enregistrer ma trace**. Ton trajet se dessine en bleu et reste dans l'appli après fermeture. Pour arrêter : même menu → **Arrêter la trace**.

**Android :** la trace continue écran éteint, téléphone verrouillé ou OSTIE derrière une autre appli, jusqu'à ce que tu l'arrêtes. Pendant l'enregistrement, une notification *Ta trace s'enregistre* reste dans le volet des notifications ; touche-la pour revenir dans OSTIE. À la première trace, OSTIE demande la position (*Lorsque l'appli est active* suffit, OSTIE ne demande jamais *Toujours*) et, depuis Android 13, les notifications. Notifications refusées : la trace continue quand même écran éteint, simplement sans notification. Si Android ferme OSTIE en cours de route, la même trace continue ; au plus les 20 derniers points, environ 200 m, peuvent être perdus.

**Batterie (Android) :** le GPS reste allumé pendant l'enregistrement, comme à l'écran. Certains téléphones (Samsung, Xiaomi, Huawei et d'autres) ferment quand même les applis en arrière-plan : dans les réglages du téléphone, **Applications** → **OSTIE** → **Batterie**, choisis **Sans restriction**, et sur un Samsung ne mets pas OSTIE dans les *Applications en veille*.

**iPhone :** la trace continue téléphone verrouillé ou OSTIE derrière une autre appli ; iOS montre son indicateur bleu de localisation. Autorise la position *Lorsque l'app est active* (OSTIE ne demande jamais *Toujours*). Si OSTIE est fermé d'un glissement ou par iOS, l'enregistrement s'arrête ; ce qui a été enregistré reste.

## 8. Donner ma position à quelqu'un

Touche la position en haut à gauche (ou **Menu** → **Formats de position**). Le panneau **Formats de position** montre la même position écrite de trois façons, le format affiché maintenant coché :

- **MGRS** : pour quelqu'un qui a une carte militaire ou OSTIE ;
- **latitude, longitude** : pour les secours, Google Maps et à peu près tout le reste ;
- **degrés, minutes, secondes** : pour un GPS de randonnée ou marin.

Touche une ligne, ou vas-y avec les flèches, puis **A · Copier** la met dans le presse-papiers, prête à coller dans un message, et **X · Afficher** change le format affiché en haut à gauche (comme **Réglages** → **Format de position**).

### Envoyer des points, des lignes et des traces à un autre téléphone

**Menu** → **Envoyer ou coller** (aussi la dernière ligne de **Mes points et traces**). OSTIE écrit tes points, lignes, zones et traces en un court texte que n'importe quelle messagerie transporte : SMS, WhatsApp, Signal, un e-mail. L'autre téléphone le colle dans OSTIE et les retrouve, même endroit, même nom, même symbole et même couleur. Rien ne passe par un serveur : c'est toi qui envoies le texte.

- **Tout envoyer** : tous les points, lignes, zones et traces du téléphone. **Choisir quoi envoyer** : coche ceux que tu veux (**A** coche), puis la dernière ligne les envoie. Une trace part allégée : chaque détour de plus de 10 m est gardé. Les notes et les photos restent sur ton téléphone.
- Le texte est copié tout de suite, et l'écran dit combien de messages il faut (*2 messages* : chacun tient dans un SMS). **Partager dans un message** ouvre la liste des applis d'Android. Pour une radio, chaque message a sa ligne : touche-la pour le copier seul, son bouton de partage (ou **X**) pour le partager seul.
- **Coller un texte** lit ce que tu as copié du message. Sur un téléphone qui l'a reçu en partage, **Partager** → **OSTIE** fait pareil. S'il manque un message, OSTIE dit lequel : copie-le, puis **Coller à nouveau** ; les messages peuvent arriver dans n'importe quel ordre.
- OSTIE montre alors ce qu'il va ajouter et ce qui est déjà sur le téléphone (laissé de côté). **Ajouter** les ajoute ; ils sont à toi, comme tes propres points. Juste après, **Revenir** les retire tous.

Le texte ressemble à `OST1 1/2 EAE1 182000…2S87.` : seulement des majuscules et des chiffres, pour qu'un SMS, une messagerie ou une recopie à la main ne puisse pas l'abîmer. Des minuscules, des espaces, ou un `O` écrit pour un `0` sont lus quand même.

## 9. Le cap et la flèche

Le cap affiché est **magnétique** : c'est le chiffre que montre une boussole à main. Pour que la flèche soit juste, tiens le téléphone **à plat**, comme une boussole.

**Verrou du nord.** Un appui long sur la boussole de la carte verrouille la carte avec le nord en haut de l'écran, en portrait comme en paysage : la boussole est toujours à l'écran, et un anneau dessus montre le verrou ; deux doigts ne tournent plus la carte. Un autre appui long déverrouille. Un appui court remet toujours la carte au nord. Le même interrupteur est *Verrou du nord* dans le menu, sous *Toutes les actions*. Il est gardé après un redémarrage. Sur iPhone, avec VoiceOver, la boussole a l'action *Verrou du nord*, et la ligne du menu marche sans toucher l'écran.

Le **contre-azimut** (sous la position) est l'azimut depuis moi plus ou moins un demi-tour : le chemin du retour sur la même ligne.

La **pente** est celle du sol sous le réticule, en degrés et en pour cent, avec son orientation (N, NE… le côté où l'eau coulerait, par rapport au nord géographique). Il faut le relief de la région (« — » sinon) et elle est mesurée sur 40 m : un petit talus ou une falaise sont lissés.

OSTIE ne calcule pas d'itinéraire : la flèche montre la ligne droite, à toi de choisir le chemin.

## Soleil et lune

**Réglages** → **Position, soleil et lune** → **Soleil et lune** les place en haut à droite de la carte (sous la position en portrait), toutes éteintes au départ : **Lever du soleil** (↑), **Coucher du soleil** (↓), **Fin du jour** (*Fin*, le soleil 6° sous l'horizon), **Lumière pour chasser** et **Lune** (la part éclairée). Touche une pastille pour aujourd'hui et demain, avec la phase, le lever et le coucher de la lune ; touche la feuille pour la fermer.

**Lumière pour chasser** : le lever moins une marge et le coucher plus la même marge (±1 h ; règle-la sur la ligne sous *Lune* d'après tes règles, de 0 à 2 h). **C'est une heure calculée d'après le soleil, pas une autorisation** : les règles du lieu, de la saison et du gibier sont à vérifier. Une règle comptée à un autre endroit (en France, le chef-lieu du département) peut différer de quelques minutes.

Les heures sont **approximatives** : calculées sans réseau pour ta position (pour le réticule tant que le téléphone n'en a pas), à l'heure et dans le fuseau du téléphone. Le relief et les arbres cachent le soleil plus tôt. Là où le soleil ne se lève ou ne se couche pas, la pastille le dit (*jour polaire*, *nuit polaire*).

## 10. Avec une manette

Tout se fait sans toucher l'écran, sauf taper du texte.

| Bouton | Action |
| --- | --- |
| Volume + | Court : poser un point. Long : ouvrir la roue d'actions. Dans la roue : l'action d'avant |
| Volume − | Court : la carte, les photos ou les traits de la carte dessus, tour à tour. Long : le panneau Carte. Dans la roue : l'action suivante |
| A | Ma position ; dans un panneau : valider |
| B | Y aller / Arrêter la navigation ; dans un panneau : fermer |
| X | Chercher |
| Y | Le panneau Carte |
| START | Menu (toutes les actions y sont) |
| SELECT | Formats de position |
| Flèches | Se déplacer dans un panneau ; dans le menu, gauche et droite changent de groupe ; dans la roue, l'action de ce côté |
| OK (centre des flèches) | Ouvrir la roue d'actions ; dans la roue : faire l'action choisie |

## 11. Ça ne marche pas

| Problème | Quoi faire |
| --- | --- |
| Pas de point bleu | Tu es peut-être à l'intérieur : sors, attends 30 secondes. Vérifie que la localisation du téléphone est activée. |
| La carte est floue quand je zoome | Tu es en dehors de la région téléchargée : il ne reste que la carte du monde, peu détaillée. |
| « Pas de connexion » dans Cartes | Le téléchargement d'une région a besoin de réseau, une seule fois. Tout le reste marche sans. |
| La recherche ne trouve pas mon adresse | Tous les numéros de maison ne sont pas dans les données, surtout en France. Cherche la rue seule. |
| Pas d'altitude ni d'ombrage du relief | Le relief est un fichier téléchargé avec la région. Retélécharge ta région (**Cartes**), ou appuie sur **Y · Récupérer ce qui manque** si la ligne de la carte dit que le relief manque. |
| Pas de courbes de niveau | Elles s'affichent à partir du zoom 11, seulement pour les régions qui en ont (le Luxembourg et les régions françaises faites avec la BD TOPO), et viennent avec une région téléchargée depuis décembre 2026. Retélécharge ta région (**Cartes**). |
| « Ce fichier de carte est abîmé ou incomplet : il n'est pas installé » | Le fichier a été vérifié avant d'être installé et ne tient pas debout : une copie arrêtée en route, ou un fichier abîmé. Rien n'a été installé. Recopie le fichier depuis là où tu l'as eu. |
| « Carte … écartée : OSTIE s'est arrêté en la dessinant » | OSTIE s'est fermé en dessinant cette carte, donc au démarrage suivant il ne la dessine plus. Son fichier est gardé. Dans **Cartes** sa ligne dit *(écartée)* : **Supprimer** l'enlève, **Montrer en premier** la réessaie (si OSTIE se ferme encore, le démarrage suivant l'écarte de nouveau). |
| La flèche part dans tous les sens | Éloigne le téléphone du métal et des aimants (coque aimantée, voiture) et tiens-le à plat. |

## Android et iPhone

Les deux téléphones ont les mêmes écrans et les mêmes mots. Ce qui diffère aujourd'hui :

| | Android | iPhone |
| --- | --- | --- |
| Sur verrouillage, touches de volume, manette et croix directionnelle | oui | non |
| Couche suivante au-dessus (carte, photos, traits de la carte) | Volume − court | **Menu** → **Toutes les actions** → **Vue suivante** |
| Écran : s'éteint normalement, ou reste allumé | non | oui |
| Trace enregistrée téléphone verrouillé | pas encore | oui |
| Un texte partagé vers OSTIE depuis une messagerie | oui | non : copie-le, puis *Coller un texte* |
| Un découpage depuis une source de carte quand on quitte OSTIE | continue | attend, et reprend quand OSTIE revient à l'écran |
| Azimuts magnétiques | tout de suite | une fois que la boussole a donné la déclinaison ici ; avant, la distance seule |
