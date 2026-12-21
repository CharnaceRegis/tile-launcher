---
status: open
feature: tile-color-icon
plan: df-docs/plans/2026-12-21-tile-color-icon.md
phase: 2/2
parked: 2026-12-21
---

## Progression
Phase 1 (couleur par tuile) terminée : tests et lint verts, six critères vérifiés. Phase 2 (icône par appli) terminée : tests et lint verts, cinq critères vérifiés sur l'émulateur.

## Divergences vs plan
- Ajout : une couleur importée est toujours lue opaque, sinon un fichier pourrait rendre une tuile invisible.

## Découvertes
- Critère du widget vérifié sur une tuile « widget indisponible » (identifiant fictif), pas sur un vrai widget : même type de tuile, même code.
- L'appli visée survit à la recréation de l'activité pendant que le sélecteur d'images est ouvert (vérifié en changeant la taille de police).
- Icône choisie par-dessus un pack d'icônes : ordre lu dans le code, pas vu à l'écran (aucun pack sur l'émulateur).

## Prochaine action
`/df-review` de la branche, puis clôture du plan et passage au plasma.
