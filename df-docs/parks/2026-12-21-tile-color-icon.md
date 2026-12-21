---
status: open
feature: tile-color-icon
plan: df-docs/plans/2026-12-21-tile-color-icon.md
phase: 1/2
parked: 2026-12-21
---

## Progression
Phase 1 (couleur par tuile) terminée : tests et lint verts, six critères vérifiés. Phase 2 (icône par appli) pas commencée.

## Divergences vs plan
- Ajout : une couleur importée est toujours lue opaque, sinon un fichier pourrait rendre une tuile invisible.

## Découvertes
- Critère du widget vérifié sur une tuile « widget indisponible » (identifiant fictif), pas sur un vrai widget : même type de tuile, même code.

## Prochaine action
Phase 2 : icône choisie en tête de `IconLoader.load`, puis entrées « Changer l'icône… » et « Icône d'origine » dans `StylePicker`.
