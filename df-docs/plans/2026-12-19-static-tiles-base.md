---
assignee: CharnaceRegis
created: 2026-12-19
sensible: oui
status: done
feature: static-tiles
spec: —
adr: —
chantier: —
---

# Tuiles statiques à placement libre : la base

`sensible: oui` : le plan retire des permissions et migre la disposition
enregistrée sur le téléphone.

## Objectif

Chaque tuile reste exactement où on la pose, trous compris, sur une grille de
6 colonnes. Le launcher n'a plus ni live tiles, ni accès aux notifications, ni
animation d'ouverture : on appuie, l'application s'ouvre.

## Surface d'édition

Chemins relatifs à `app/src/main/java/com/tilelauncher/`, sauf mention contraire.

| Fichier | Raison |
|---------|--------|
| `live/` (5 fichiers) | Supprimé |
| `widgets/GlanceWidget.kt` | Supprimé, alimenté par les live tiles |
| `app/src/main/res/` : `drawable/glance_tile.xml`, `layout/widget_glance.xml`, `values/widget_styles.xml`, `xml/glance_widget_info.xml`, `xml/samsung_glance_widget.xml` | Ressources de ce widget, supprimées ; la chaîne `glance_widget_label` aussi |
| `app/src/main/AndroidManifest.xml` | Permissions, service et receiver retirés |
| `app/build.gradle.kts` | Retrait de ML Kit ; ajout de `org.json` en test |
| `ui/start/Turnstile.kt` | Supprimé |
| `ui/applist/AppListScreen.kt` | N'utilise plus le turnstile ni les pastilles |
| `MainActivity.kt`, `LauncherViewModel.kt` | Débranchement, nouvelles actions de placement |
| `ui/settings/SettingsScreen.kt`, `ui/settings/WelcomeScreen.kt` | Réglages et demandes de permission devenus sans objet |
| `data/Settings.kt` | Retrait de `columns`, `liveTiles`, `notificationPreviews` |
| `data/Models.kt` | `col`/`row` sur `Tile` ; retrait de WEATHER, ME et `liveEnabled` |
| `ui/start/TilePacking.kt` → `data/TilePlacement.kt` | Déplacé, reçoit toute la logique de placement |
| `data/LayoutOps.kt` | Opérations par position et non plus par ordre |
| `data/LayoutStore.kt` | Lit et écrit `col`/`row` |
| `data/LayoutRepository.kt` | À confirmer : point d'entrée de la migration au chargement |
| `data/DefaultLayout.kt` | Sans météo ni « me », positions calculées |
| `PinItemActivity.kt` | Ajout d'un raccourci ou widget à une position |
| `ui/start/StartController.kt`, `ui/start/StartScreen.kt` | Dépôt libre, groupe à 3 s, « ranger » |
| `ui/start/StartChrome.kt` | Anneau de progression, sélecteur de tailles |
| `ui/tile/TileView.kt` | Retrait des faces animées et des pastilles |
| `app/src/test/java/com/tilelauncher/ui/start/TilePackingTest.kt` → `…/data/TilePlacementTest.kt` | Déplacé et complété |
| `app/src/test/java/com/tilelauncher/data/LayoutOpsTest.kt` | Adapté aux positions |
| `app/src/test/java/com/tilelauncher/data/LayoutStoreTest.kt` | À créer |
| `README.md` | Fonctions retirées ou changées |
| `df-docs/tests.md` | Créé avec ce plan |

## Hors-scope

Second plan, une fois la base utilisée :
- couleur par tuile, fond étendu des icônes colorées, taille des pictos ;
- cache disque des icônes, libellés persistés, R8, Baseline Profile.

Sans plan prévu :
- traduction française, icône choisie par tuile, plusieurs pages ;
- placement libre à l'intérieur d'un dossier : les enfants restent rangés en flux ;
- taille 4×4 pour les applications.

## Phases

### Phase 1 : retirer le superflu

**Fichiers** : `live/`, `GlanceWidget.kt` et ses ressources, `Turnstile.kt`,
manifest, `build.gradle.kts`, `Models.kt`, `Settings.kt`, `LayoutStore.kt`,
`LayoutOps.kt`, `DefaultLayout.kt`, `LauncherViewModel.kt`, `MainActivity.kt`,
`StartScreen.kt`, `AppListScreen.kt`, `TileView.kt`, écrans de réglages, README.

**Quoi** : retirer live tiles, météo, « me », pastilles, widget glance et
turnstile. Retirer aussi ce que ce retrait rend orphelin. L'inclinaison sous le
doigt, les widgets Android et le fond d'écran restent.

**Acceptance criteria** :
- [x] Le manifest de l'APK ne demande plus internet, position, agenda, contacts, photos ni stockage, et ne déclare plus de service de notifications → manuel : lecture de `aapt dump permissions` et du manifest fusionné, dont les ajouts de bibliothèques
- [x] Seuls `MainActivity` et `PinItemActivity` restent exportés par l'application → manuel : lecture du manifest fusionné, les bibliothèques pouvant ajouter les leurs
- [x] Une disposition contenant WEATHER et ME se charge sans ces tuiles et garde les autres → unit : `LayoutStoreTest.kt` (à créer)
- [x] Un appui lance l'application sans animation du launcher ; la tuile s'incline toujours sous le doigt → rendu
- [x] La tuile téléphone affiche le nom de l'application → rendu
- [x] Médiane de 5 démarrages à froid (`adb shell am start -W`, même émulateur déjà chaud) relevée avant et après, sans régression → manuel : mesure sensible à la machine, impropre à un seuil automatique

**Done quand** : `./gradlew assembleDebug testDebugUnitTest` passe et l'accueil
s'affiche sur l'émulateur.

### Phase 2 : des positions enregistrées

**Fichiers** : `Models.kt`, `TilePlacement.kt`, `LayoutOps.kt`, `LayoutStore.kt`,
`LayoutRepository.kt`, `DefaultLayout.kt`, `LauncherViewModel.kt`,
`PinItemActivity.kt`, `StartController.kt` (`computeGeometry`), `Settings.kt`,
`SettingsScreen.kt`, tests.

**Quoi** : `Tile` porte `col` et `row`. Les règles sont des fonctions pures :
- `place` : fixe la tuile posée, puis descend les seules tuiles chevauchées, en
  cascade, chacune jusqu'à la première ligne libre ;
- `firstFree(fromRow)` : première place libre à partir d'une ligne ;
- `settle` : donne une place aux tuiles sans position, hors grille ou en
  chevauchement. Sert à la migration, à l'import et au retour d'une application ;
- `packTiles` : l'algorithme actuel, pour la migration complète et « ranger ».

**Acceptance criteria** :
- [x] Poser une tuile sur une autre descend celle-ci et laisse immobiles les tuiles non touchées → unit : `TilePlacementTest.kt`
- [x] La cascade se termine sans aucun chevauchement, sur des dispositions aléatoires à graine fixe → unit : `TilePlacementTest.kt`
- [x] Supprimer, déplacer ou grouper laisse le trou en place → unit : `LayoutOpsTest.kt`
- [x] Une nouvelle tuile arrive en fin de grille sans combler un trou situé plus haut → unit : `TilePlacementTest.kt`
- [x] Agrandir une tuile au bord droit la décale à gauche, puis pousse vers le bas → unit : `LayoutOpsTest.kt`
- [x] Un groupe prend la place et la taille de la cible ; un dossier réduit à une tuile lui rend sa place et sa taille → unit : `LayoutOpsTest.kt`
- [x] Une tuile masquée (application absente) ne pousse personne ; à son retour elle reprend sa place si elle est libre, sinon va en fin de grille → unit : `TilePlacementTest.kt`
- [x] Un fichier sans positions est rangé sur 6 colonnes dans le même ordre, sans perte de tuile → unit : `LayoutStoreTest.kt`
- [x] Écriture puis lecture rend les mêmes positions → unit : `LayoutStoreTest.kt`
- [x] Un fichier hostile (colonne négative, ligne énorme, id en double, parent qui n'est pas un dossier, trop de tuiles) donne une disposition valide ou un refus → unit : `LayoutStoreTest.kt`
- [x] Un import refusé laisse la disposition en place → rendu
- [x] Un fichier illisible est copié avant d'être remplacé → rendu
- [x] Après arrêt forcé et relance, la disposition est identique → rendu

**Done quand** : tests verts, et l'ancienne disposition de l'émulateur est reprise.

### Phase 3 : poser, grouper, ranger

**Fichiers** : `StartController.kt`, `StartScreen.kt`, `StartChrome.kt`,
`TilePlacement.kt`, `LauncherViewModel.kt`, tests.

**Quoi** : pendant le glissement, aucune autre tuile ne bouge ; un contour montre
la case d'arrivée. Au-dessus du cœur d'une cible groupable, un anneau se remplit
en `GROUP_HOLD_MS = 3000`. Une vibration signale que le groupe est prêt.
« Ranger les tuiles » rejoint le menu d'appui long sur le vide.

**Acceptance criteria** :
- [x] La case d'arrivée est la plus proche et reste dans les 6 colonnes → unit : `TilePlacementTest.kt`
- [x] Une tuile lâchée dans le vide reste sur cette case → rendu
- [x] Lâcher sur une tuile avant 3 s la pousse et ne crée aucun groupe → rendu
- [x] Maintenir 3 s remplit l'anneau, vibre, puis le lâcher crée le groupe → rendu
- [x] Quitter la cible remet le décompte à zéro → rendu
- [x] « Ranger » supprime les trous en gardant l'ordre de lecture → unit : `TilePlacementTest.kt`
- [x] « Annuler » après « ranger » rend la disposition précédente, trous compris → rendu
- [x] Un dossier ouvert s'affiche au-dessus des tuiles, entier à l'écran, sans en déplacer aucune ; un appui à côté le ferme → rendu

**Done quand** : tests verts et captures des gestes sur l'émulateur.

### Phase 4 : choisir la taille directement

**Fichiers** : `StartChrome.kt`, `StartScreen.kt`, `Models.kt`, `TileView.kt`,
`LayoutStoreTest.kt`.

**Quoi** : le bouton taille ouvre une barre avec toutes les tailles du type de
tuile, dessinées en points (un par case), la taille actuelle marquée. Une app,
un dossier ou un raccourci prend toute taille de 1 à 4 cases de large sur 1 ou
2 de haut ; un widget garde moyen, large et 4×4.

**Acceptance criteria** :
- [x] Toutes les tailles du type sont visibles ensemble, sans défilement → rendu
- [x] Un appui applique la taille et ferme la barre ; un appui ailleurs ferme sans rien changer → rendu
- [x] La barre reste entière à l'écran pour une tuile au bord droit ou en bas → rendu
- [x] Les 8 tailles (1 à 4 de large, 1 ou 2 de haut) s'enregistrent et se relisent ; les anciens noms de taille se lisent toujours → unit : `LayoutStoreTest`

**Done quand** : tests verts et captures sur une tuile au centre, au bord et en bas.

## Wireframes

```
Pendant le glissement           Lâcher avant 3 s
┌───┬───┬───┐                   ┌───┬───┬───┐
│ A │(◔)│ C │  D survole B      │ A │ D │ C │
├───┼───┴───┘                   └───┼───┼───┘
│ D │                               │ B │     trou conservé à gauche
└───┘                               └───┘

Sélecteur de tailles
┌───────────────────────────┐
│  ▪        ■        ▬▬     │
│ 1×1     [2×2]      4×2    │   + 4×4 pour les widgets
└───────────────────────────┘
```

## Risques et points d'attention

- **Retour visuel au lâcher** : l'enregistrement passe par un flux asynchrone.
  Garder la disposition visée en mémoire jusqu'à sa mise à jour, comme le fait
  `workingOrder` aujourd'hui, sinon la tuile revient en arrière une image.
- **Dossier ouvert** : calque au-dessus de la grille (demande de l'utilisateur après
  essai : pousser les tuiles du dessous gênait). Il se cale sous la tuile du dossier,
  ou au-dessus s'il manque de place.
- **`org.json` en test** : la version d'Android est un bouchon en `unit`, d'où la
  dépendance de test.
- **Dépôt distant** : `origin` appartient à l'auteur d'origine. Créer un fork avant
  tout push, et garder la licence MIT.

## Invariants de sécurité

Issus de la relecture du plan (risque jugé faible).

- Aucune position venue d'un fichier n'atteint la grille sans être bornée :
  `col` dans la grille, `row` plafonnée, id uniques, `parent` visant un dossier
  existant. Vaut au chargement, car une sauvegarde restaurée n'est pas fiable.
- L'import est lu avec une taille maximale de 1 Mo, et passe par `settle`.
- L'import est atomique : validé en entier, ou l'ancienne disposition reste.
- La position d'un raccourci ou widget ajouté vient de `firstFree`, jamais de l'intent.
- Aucun nouveau composant exporté.

## Décisions

- **`allowBackup` reste à `true`** : *Pourquoi* : la disposition suit l'utilisateur quand il change de téléphone, et elle ne contient que des noms d'applications, des titres et des réglages.

- **Pastilles de notifications** : retirées. *Pourquoi* : choix de l'utilisateur ; elles exigent l'accès à toutes les notifications.
- **Groupe après 3 s** : choix de l'utilisateur. *Pourquoi* : éviter les groupes involontaires.
- **Rien ne bouge avant le lâcher** : *Pourquoi* : la cible fuirait sous le doigt, et il n'y a rien à recalculer pendant le geste.
- **Trous toujours conservés, 6 colonnes fixes** : choix de l'utilisateur.
- **Le groupe prend la taille de la cible** : *Pourquoi* : aucune voisine n'est déplacée.
- **Nouvelle tuile en fin de grille** : *Pourquoi* : un trou est voulu, on ne le remplit pas à la place de l'utilisateur.
- **« Ranger » est annulable** : une action « annuler » est proposée juste après. *Pourquoi* : un appui efface tous les trous d'un coup.
- **Fichier de disposition illisible** : copié à côté avant de repartir sur la disposition par défaut. *Pourquoi* : une disposition faite à la main ne se reconstruit pas.
- **Retraits en premier** : *Pourquoi* : les phases suivantes touchent les mêmes fichiers, devenus plus petits.
- **Finitions et démarrage à froid dans un second plan** : choix de l'utilisateur, « on fait la base et ensuite on affinera ».

## Limites connues (reprises du park à la clôture)

- Une tuile poussée au-delà de la ligne 1000 fait ranger toute la grille au
  chargement suivant (`LayoutOps.repair`) : les trous sont perdus.
- Une nouvelle tuile se place à partir de la ligne de la dernière tuile en ordre
  de lecture, pas sous la plus basse : à côté d'une tuile haute, elle peut
  arriver un peu au-dessus du bas de la grille.
- Si l'application survolée est désinstallée pendant le maintien, le téléphone
  vibre pour rien ; le lâcher ne change rien.
- Théorique, aucun chemin trouvé : `sizeMenuOpen` (comme `moreMenuOpen`) n'est pas
  remis à faux si la sélection disparaît menu ouvert.
- « Ranger » peut faire remonter une petite tuile dans un trou laissé par une plus
  large (`packTiles`).
- Mineurs ouverts de la revue : `df-docs/reviews/2026-12-20-review-static-tiles-base.md`
  (#6 à #14).
