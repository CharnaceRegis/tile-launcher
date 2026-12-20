---
status: open
phase: 3/4
parked: 2026-12-20
---

## Progression
Phases 1 (f42446a, c428e44) et 2 (5f5224d) commitées. Phase 3 terminée : 30 tests
unitaires verts, gestes vérifiés sur l'émulateur, relecture indépendante sans
défaut bloquant.

## Divergences vs plan
- Dossier ouvert : calque au-dessus de l'accueil, au lieu d'un panneau qui pousse
  les tuiles (demande de l'utilisateur après essai). Écrit après la relecture
  indépendante, à couvrir par `/df-review`.

## Découvertes
- Démarrage à froid sur l'émulateur, médiane de 7 : 1 050 ms avant (mesures de
  775 à 4 419 ms, émulateur instable), 673 ms après la phase 1 (645 à 710 ms).
- Les raccourcis d'applis ne sont lisibles que si le launcher est celui par
  défaut. Le bouton « … » ne s'affiche que s'il a du contenu.
- En test de rendu, un doigt posé trop longtemps déclenche le mode édition, où
  un appui sélectionne la tuile au lieu de lancer l'application.
- « Ranger » range dans l'ordre de lecture, mais une petite tuile peut remonter
  pour boucher un trou laissé par une plus large (`packTiles`).

## A traiter
- Plafond connu, laissé tel quel : une tuile poussée au-delà de la ligne 1000
  fait ranger toute la grille au chargement suivant (`LayoutOps.repair`), donc
  perdre les trous.
- Une nouvelle tuile se place à partir de la ligne de la dernière tuile en ordre
  de lecture, pas sous la plus basse : à côté d'une tuile haute, elle peut
  arriver un peu au-dessus du bas de la grille.
- Laissé tel quel : si l'application survolée est désinstallée pendant le
  maintien, le téléphone vibre pour rien ; le lâcher ne change rien.

## Prochaine action
Phase 4 : le bouton taille ouvre une barre avec toutes les tailles du type de
tuile, à l'échelle, la taille actuelle marquée (`StartChrome.kt`,
`StartScreen.kt`).

## Fichiers touchés
- `data/` : `Models.kt`, `TilePlacement.kt` (ex `ui/start/TilePacking.kt`),
  `LayoutOps.kt`, `LayoutStore.kt`, `DefaultLayout.kt`, `Settings.kt`
- `LauncherViewModel.kt`, `MainActivity.kt`, `ui/start/StartController.kt`,
  `ui/start/StartScreen.kt`, `ui/start/StartChrome.kt`,
  `ui/settings/SettingsScreen.kt`, `README.md`
- Tests : `TilePlacementTest.kt` (ex `TilePackingTest.kt`), `LayoutOpsTest.kt`,
  `LayoutStoreTest.kt`
