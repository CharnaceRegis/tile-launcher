---
status: open
phase: 1/4
parked: 2026-12-19
---

## Progression
Phase 1 terminée et vérifiée, commit à valider. Phase 2 à commencer.

## Découvertes
- Démarrage à froid sur l'émulateur, médiane de 7 : 1 050 ms avant (mesures de
  775 à 4 419 ms, émulateur instable), 673 ms après (645 à 710 ms).
- Les raccourcis d'applis ne sont lisibles que si le launcher est celui par
  défaut. Le bouton « … » ne s'affiche que s'il a du contenu.
- En test de rendu, un doigt posé trop longtemps déclenche le mode édition, où
  un appui sélectionne la tuile au lieu de lancer l'application.
- Le fichier de disposition garde WEATHER et ME sur disque jusqu'à la première
  modification ; ils sont ignorés à la lecture.

## Prochaine action
Phase 2 : ajouter `col`/`row` à `Tile` et écrire `data/TilePlacement.kt`, tests d'abord.

## Fichiers touchés
- Voir le diff de la phase 1 : retraits dans `live/`, `widgets/GlanceWidget.kt`,
  `ui/start/Turnstile.kt`, et débranchement dans le reste de l'application.
- `app/src/test/java/com/tilelauncher/data/LayoutStoreTest.kt` — créé
