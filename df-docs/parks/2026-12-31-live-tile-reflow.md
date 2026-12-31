---
status: open
feature: static-tiles
plan: df-docs/plans/2026-12-31-live-tile-reflow.md
phase: 3/3
parked: 2026-12-31
---

## Progression
Phases 1 à 3 codées, critères vérifiés (unitaires, lint, captures sur émulateur). APK release construit.

Divergence : l'essai des phases 1-2 sur téléphone a montré la cible d'un groupe qui s'écartait pendant l'anneau. Phase 3 ajoutée : s'arrêter au milieu groupe, s'arrêter sur un bord écarte.

## Prochaine action
Essai sur le téléphone : juger la pause de 0,2 s et la largeur du bord, puis `/df-review`.

## Fichiers touchés
- `ui/start/StartScreen.kt` — affiche les places écartées pendant le glissement
- `ui/start/StartController.kt` — transmet la case visée précédente, choisit entre grouper et écarter
- `data/TilePlacement.kt` — marge de 0,15 case avant de changer de case
- `TilePlacementTest.kt` — tests de la marge
- `StartControllerTest.kt` — tests du choix entre grouper et écarter
- `README.md` — phrase sur le glissement
