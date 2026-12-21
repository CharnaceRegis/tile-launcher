---
status: open
phase: 1/2
parked: 2026-12-21
updated: 2026-12-21
---

## Progression
Phase 1 terminée (assert PASS 8/8). Phase 2 à faire.

## Divergences vs plan
- `NovaItem.App` ne porte plus le profil : seul « personal » est importé, le filtre se fait dans le parseur.
- Page aberrante (row ≥ `TilePlacement.MAX_ROWS`, calcul en Long) ignorée : non prévu au plan.

## Découvertes
- `optString` d'un null JSON : `""` avec org.json réel (tests unit), `"null"` sur Android. Garde `isNull("title")` non couvrable en unit (mutant resté vert) → à vérifier au rendu. Idem `component: null` → `"null"`, que `unflattenFromString` doit rejeter en phase 2.

## Prochaine action
Phase 2 : `importNova(uri)` dans LauncherViewModel (runCatching couvre JSONException), bouton dans BackupPage, OpenDocument dans MainActivity.

## Fichiers touchés
- app/src/main/java/com/tilelauncher/data/NovaImport.kt — parseur pur
- app/src/test/java/com/tilelauncher/data/NovaImportTest.kt — 8 tests unit
- df-docs/plans/2026-12-21-nova-import.md — critères phase 1 cochés
