---
status: open
phase: 2/4
parked: 2026-12-19
---

## Progression
Phase 1 terminée et commitée (f42446a, c428e44). Phase 2 terminée : 28 tests
unitaires verts, critères de rendu vérifiés sur l'émulateur, relecture
indépendante sans défaut bloquant.

## Découvertes
- Démarrage à froid sur l'émulateur, médiane de 7 : 1 050 ms avant (mesures de
  775 à 4 419 ms, émulateur instable), 673 ms après la phase 1 (645 à 710 ms).
- Les raccourcis d'applis ne sont lisibles que si le launcher est celui par
  défaut. Le bouton « … » ne s'affiche que s'il a du contenu.
- En test de rendu, un doigt posé trop longtemps déclenche le mode édition, où
  un appui sélectionne la tuile au lieu de lancer l'application.

## A traiter
- Plafond connu, laissé tel quel : une tuile poussée au-delà de la ligne 1000
  fait ranger toute la grille au chargement suivant (`LayoutOps.repair`), donc
  perdre les trous.
- Une nouvelle tuile se place à partir de la ligne de la dernière tuile en ordre
  de lecture, pas sous la plus basse : à côté d'une tuile haute, elle peut
  arriver un peu au-dessus du bas de la grille.

## Prochaine action
Phase 3 : contour de la case d'arrivée, groupe après 3 s (`GROUP_HOLD_MS`, à la
place de `delay(450)` dans `StartScreen.kt`) avec anneau et vibration, « Ranger
les tuiles » annulable, puis la ligne « half a second » du README.

## Fichiers touchés
- `data/` : `Models.kt`, `TilePlacement.kt` (ex `ui/start/TilePacking.kt`),
  `LayoutOps.kt`, `LayoutStore.kt`, `DefaultLayout.kt`, `Settings.kt`
- `LauncherViewModel.kt`, `MainActivity.kt`, `ui/start/StartController.kt`,
  `ui/start/StartScreen.kt`, `ui/settings/SettingsScreen.kt`, `README.md`
- Tests : `TilePlacementTest.kt` (ex `TilePackingTest.kt`), `LayoutOpsTest.kt`,
  `LayoutStoreTest.kt`
