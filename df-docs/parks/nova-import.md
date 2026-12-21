---
status: open
phase: 2/2
parked: 2026-12-21
updated: 2026-12-21
---

## Progression
Phase 1 terminée (assert PASS 8/8). Phase 2 terminée (assert PASS 5/5 + Done).

## Divergences vs plan
- `NovaItem.App` ne porte plus le profil : seul « personal » est importé, le filtre se fait dans le parseur.
- Page aberrante (row ≥ `TilePlacement.MAX_ROWS`, calcul en Long) ignorée : non prévu au plan.

## Découvertes
- `optString` d'un null JSON : `""` avec org.json réel (tests unit), `"null"` sur Android. Garde `isNull("title")` non couvrable en unit (mutant resté vert) ; vérifiée au rendu sur émulateur API 37 : dossier `"title": null` importé sans titre, `component: null` ignoré.

## Prochaine action
Clôture du plan (status implemented, archive, rétrospective), puis `/df-review`.

## Fichiers touchés
- app/src/main/java/com/tilelauncher/data/NovaImport.kt — parseur pur
- app/src/test/java/com/tilelauncher/data/NovaImportTest.kt — 8 tests unit
- app/src/main/java/com/tilelauncher/LauncherViewModel.kt — importNova, novaTiles
- app/src/main/java/com/tilelauncher/MainActivity.kt — sélecteur OpenDocument
- app/src/main/java/com/tilelauncher/ui/settings/SettingsScreen.kt — bouton « import from nova »
- df-docs/plans/2026-12-21-nova-import.md — critères cochés
