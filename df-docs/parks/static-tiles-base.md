---
status: open
phase: 4/4
parked: 2026-12-20
---

## Progression
Phases 1 (f42446a, c428e44), 2 (5f5224d) et 3 (74c59f0) commitées. Phase 4
terminée : sélecteur vérifié sur l'émulateur (centre, bord droit, bas), relecture
indépendante sans défaut bloquant, 31 tests verts.

## Divergences vs plan
- Dossier ouvert : calque au-dessus de l'accueil, au lieu d'un panneau qui pousse
  les tuiles (demande de l'utilisateur après essai). Écrit après la relecture
  indépendante, à couvrir par `/df-review`.
- Tailles libres (demande de l'utilisateur après la relecture indépendante de la
  phase 4) : app, dossier et raccourci prennent 1 à 4 cases de large sur 1 ou 2 de
  haut (`TileSize` étendu, anciens noms gardés). Le sélecteur les dessine en points,
  une ligne par hauteur, cible de 48 dp minimum. Une tuile d'une case de large n'a
  pas de nom (`TileSize.compact`). Hors relecture indépendante : à couvrir par
  `/df-review`.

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
- Théorique, aucun chemin trouvé : `sizeMenuOpen` (comme `moreMenuOpen`) n'est
  pas remis à faux si la sélection disparaît menu ouvert ; il se rouvrirait à la
  prochaine édition.

## Prochaine action
`/df-review` sur toute la branche, calque du dossier compris.

## Fichiers touchés
- `data/` : `Models.kt`, `TilePlacement.kt` (ex `ui/start/TilePacking.kt`),
  `LayoutOps.kt`, `LayoutStore.kt`, `DefaultLayout.kt`, `Settings.kt`
- `ui/tile/TileView.kt`
- `LauncherViewModel.kt`, `MainActivity.kt`, `ui/start/StartController.kt`,
  `ui/start/StartScreen.kt`, `ui/start/StartChrome.kt`,
  `ui/settings/SettingsScreen.kt`, `README.md`
- Tests : `TilePlacementTest.kt` (ex `TilePackingTest.kt`), `LayoutOpsTest.kt`,
  `LayoutStoreTest.kt`
