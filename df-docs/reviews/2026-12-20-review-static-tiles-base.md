---
feature: static-tiles
plan: df-docs/plans/2026-12-19-static-tiles-base.md
---

# Review : tuiles statiques à placement libre

- **Verdict** : approve
- **Diff** : `main...HEAD` (5 commits, 41 fichiers) + working tree (correctifs, 5 fichiers)
- **Axes lances** : code, functional, relevancy
- **Date** : 2026-12-21 (2e passe, après correctifs)
- **Findings** : 0 critical, 0 warning, 8 minor (5 warnings de la 1re passe corrigés)

---

## Phases

Origine de la preuve : **[test]** test vert relancé pendant la review ; **[lu]** lu dans le code ou le manifest généré ;
**[lu, rendu non rejoué]** code présent, comportement à l'écran non réessayé pendant la review ; **[park]** mesure reprise du park ;
**[émulateur]** essai sur l'émulateur avec capture, après correctifs.
Chemins relatifs à `app/src/main/java/com/tilelauncher/` ou `app/src/test/java/com/tilelauncher/data/`.

### Phase 1 — retirer le superflu

- [x] Permissions retirées, plus de service de notifications — [lu] manifest fusionné debug : `REQUEST_DELETE_PACKAGES` et la permission interne AndroidX, aucun `<service>`
- [x] Seules `MainActivity` et `PinItemActivity` exportées par l'application — [lu] manifest fusionné debug `:71`, `:90` ; un receiver exporté en plus, `:126`, `ProfileInstallReceiver` (AndroidX), protégé par la permission `DUMP`
- [x] WEATHER et ME ignorées, les autres gardées — [test] `LayoutStoreTest.kt:14`
- [x] Lancement sans animation, inclinaison gardée — [lu, rendu non rejoué] `ui/tile/TileView.kt:97-109`
- [x] La tuile téléphone affiche le nom — [lu, rendu non rejoué] `ui/start/StartScreen.kt:459`
- [x] Démarrage à froid sans régression — [park] médiane 1 050 ms avant (émulateur instable), 673 ms après

### Phase 2 — des positions enregistrées

- [x] Poser pousse la seule tuile chevauchée — [test] `TilePlacementTest.kt:57`
- [x] Cascade sans chevauchement — [test] `TilePlacementTest.kt:84`, `:98`
- [x] Le trou reste en place — [test] `LayoutOpsTest.kt:51`, `:63`
- [x] Nouvelle tuile en fin de grille — [test] `TilePlacementTest.kt:105`
- [x] Agrandir au bord droit — [test] `LayoutOpsTest.kt:87`
- [x] Le groupe prend puis rend place et taille — [test] `LayoutOpsTest.kt:73`
- [x] Tuile masquée — [test] `TilePlacementTest.kt:114`, `:121`
- [x] Fichier sans positions rangé dans l'ordre — [test] `LayoutStoreTest.kt:40`
- [x] Écriture puis lecture — [test] `LayoutStoreTest.kt:49`
- [x] Fichier hostile — [test] `LayoutStoreTest.kt:69`, `:89`
- [x] Import refusé sans effet — [lu, rendu non rejoué] `LauncherViewModel.kt:321-324`, retour avant `layout.set`
- [x] Fichier illisible copié — [lu, rendu non rejoué] `data/LayoutStore.kt:20`
- [x] Disposition identique après relance — [lu, rendu non rejoué] `data/LayoutStore.kt:24-33`

### Phase 3 — poser, grouper, ranger

- [x] Case la plus proche, dans la grille — [test] `TilePlacementTest.kt:64`
- [x] Lâcher dans le vide — [lu, rendu non rejoué] `ui/start/StartController.kt:142-171`
- [x] Lâcher avant 3 s pousse — [lu, rendu non rejoué] `ui/start/StartController.kt:142-171`
- [x] Anneau, vibration, groupe à 3 s — [lu, rendu non rejoué] `ui/start/StartController.kt:20`, `:136-139` ; `ui/start/StartScreen.kt:199-207`
- [x] Quitter la cible remet à zéro — [lu, rendu non rejoué] `ui/start/StartController.kt:186-189`
- [x] « Ranger » garde l'ordre de lecture — [test] `TilePlacementTest.kt:73`
- [x] « Annuler » rend la disposition — [lu, rendu non rejoué] `LauncherViewModel.kt:157-167`
- [x] Dossier en calque, entier à l'écran, fermé par un appui à côté — [émulateur] ouverture, fermeture par Home, par appui à côté, dissolution ; `ui/start/StartScreen.kt:190`, `MainActivity.kt:243`, `:311`

### Phase 4 — choisir la taille directement

- [x] Tailles visibles ensemble — [lu, rendu non rejoué] `ui/start/StartChrome.kt:102-130`
- [x] Un appui applique et ferme — [lu, rendu non rejoué] `ui/start/StartScreen.kt:341-350`
- [x] Barre entière au bord — [park] vérifiée sur l'émulateur (centre, bord droit, bas)
- [x] 8 tailles enregistrées et relues — [test] `LayoutStoreTest.kt:58` ; [émulateur] rendu W2H1, W3H1, W4H1 (app), W3H1 (dossier)

---

## Findings

| # | Sev | Kind | Phase | Fichier | Probleme | Fix |
|---|-----|------|-------|---------|----------|-----|
| 6 | 🟢 | rot | 4 | `README.md:10` | « Small, medium and wide tiles » : 8 tailles désormais | Aligner la phrase |
| 7 | 🟢 | code | 4 | `ui/start/StartChrome.kt:111-116` | Taille actuelle signalée par la seule couleur, sans sémantique `selected` | Ajouter `selected = size == current` |
| 8 | 🟢 | code | 4 | `ui/start/StartScreen.kt:459`, `ui/tile/TileView.kt:182` | Tuile d'une case de large : ni nom ni `contentDescription`, muette pour un lecteur d'écran | Description accessible sur la tuile |
| 9 | 🟢 | code | 2 | `data/LayoutOps.kt:23-24` | À 500 tuiles, l'ajout est ignoré sans message ; l'id d'un widget refusé reste alloué jusqu'au lancement suivant | Message, et libérer l'id |
| 10 | 🟢 | conform | 1 | `data/AppRepository.kt`, `data/Shortcuts.kt` | Modifiés (retrait du paramètre `options`) mais absents de la surface d'édition | Les ajouter au plan |
| 11 | 🟢 | conform | — | `df-docs/plans/2026-12-19-static-tiles-base.md` | trace : feature: « static-tiles » n'apparaît que dans ce plan | Aucun |
| 12 | 🟢 | frontend | 4 | `ui/start/StartScreen.kt:468-469` | Dossier plat : nom masqué, seul l'ouverture le montre ; aggrave le #8 pour le lecteur d'écran | Description accessible avec le nom du dossier |
| 13 | 🟢 | code | 4 | `ui/start/StartScreen.kt:476-477` | Raccourci plat : `FlatTileFace` non vu à l'écran (aucun raccourci épinglé sur l'émulateur) | Capture dès qu'un raccourci est épinglé |
| 14 | 🟢 | code | 3 | `MainActivity.kt:77`, `:120` | `stoppedSinceResume` sans test automatisé (cycle de vie Android) ; vérifié sur émulateur seulement. Une activité translucide par-dessus l'accueil (pause sans stop) ferait traiter Home comme « déjà au premier plan » | Acceptable ; à revoir si un écran translucide est ajouté |

### Corrigés depuis la 1re passe

| # | Correctif | Preuve |
|---|-----------|--------|
| 1 | `ui/start/StartScreen.kt:190` remet `openFolderId` à null quand le dossier disparaît | [émulateur] « remove from folder » sur un dossier de 2 : calque fermé, balayage vers la liste rétabli (donc `openFolderId` null) |
| 2 | `MainActivity.kt:243` ferme dossier et édition avant le reste ; `MainActivity.kt:77-120` corrige la détection « déjà au premier plan » (bug préexistant sur main : Android met en pause avant `onNewIntent`, `resumed` valait toujours false, mesuré par logcat) | [émulateur] dossier ouvert puis Home : resté ouvert avant le correctif, fermé après ; Home depuis la liste ramène à Start |
| 3 | `MainActivity.kt:311` coupe le balayage du pager tant qu'un dossier est ouvert | [émulateur] balayage sur le bandeau : rien ne bouge ; sur le voile : le dossier se ferme, la page reste Start |
| 4 | `TileSize.flat` (`data/Models.kt`), `FlatTileFace` (`ui/tile/TileView.kt:175`), `AppFace` (`ui/start/StartScreen.kt:496`) : icône à gauche, nom à côté ; dossier plat sans nom | [émulateur] W2H1, W3H1, W4H1 et dossier W3H1 sans chevauchement |
| 5 | `README.md:57` cite `data/TilePlacement.kt` | [lu] |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 100% (31/31), dont 14 par test, 15 par lecture du code ou du manifest, 2 repris du park |
| Tests | `testDebugUnitTest assembleDebug` après correctifs : exit 0, 0 warning Kotlin |
| Fichiers verifies | Kotlin, manifest, Gradle, README et tests du diff ; fichiers supprimés non relus |
| Non faits | Manifest de la version release ; raccourci plat à l'écran ; mutation du correctif 1 (retrait puis essai rouge) |
| Non coches | aucun |
| Hors plan | `data/AppRepository.kt`, `data/Shortcuts.kt` ; correctif de la détection Home (`MainActivity.kt:77-120`) |
