---
pilier: architecture
date: 2026-12-22
---

# Audit : architecture

Architecture saine pour un launcher Android mono-écran : boundaries data/ui respectées (aucun import inverse), logique de placement des tuiles extraite en fonctions pures et testées (`TilePlacement`, `LayoutOps`), `LauncherViewModel` reste un orchestrateur fin ; deux écarts mineurs de cohérence et un couplage de convenance documenté.

- **Date** : 2026-12-22
- **Scope** : tous les fichiers Kotlin de `app/src/main/java/com/tilelauncher/` (3 Activities, `LauncherViewModel`, packages `data/`, `ui/start/`, `ui/applist/`, `ui/settings/`, `ui/tile/`, `ui/theme/`, `widgets/`) et leurs tests unitaires associés dans `app/src/test/java/`
- **Health** : good
- **Findings** : 0 critical, 0 warning, 2 minor

## Findings

| Sev | Category | Location | Issue | Suggested fix | Effort |
|-----|----------|----------|-------|---------------|--------|
| 🟢 | Pattern mixte | `app/src/main/java/com/tilelauncher/LauncherViewModel.kt:440-462` | `novaTiles`/`novaKey` (conversion `NovaItem` → `Tile`, filtre des profils installés, troncature `MAX_TILES`) vivent dans le ViewModel plutôt que dans `data/NovaImport.kt:1-77`, qui documente pourtant explicitement l'objectif « fonction pure, sans classe Android, pour être testée en unit » (ligne 16). Résultat : cette logique de décision n'a pas de test, contrairement à `NovaImport.parse`/`parseDock` couverts par `NovaImportTest.kt`. | Déplacer `novaTiles`/`novaKey` dans `NovaImport.kt` (prennent déjà seulement des types data, pas de `Context`) et ajouter 2-3 cas en test unit. | S |
| 🟢 | Cohérence structurelle | `app/src/main/java/com/tilelauncher/ui/settings/SettingsScreen.kt:314` | `MetroButton`, composant générique sans rapport avec les réglages, est défini dans `ui/settings/SettingsScreen.kt` et réutilisé hors du package par `PinItemActivity.kt:44,156-157` et `ui/settings/WelcomeScreen.kt:46,48`. Le composant « voyage » en dehors de son package d'origine. | Déplacer `MetroButton` vers `ui/theme/Theme.kt` (où vivent déjà les autres primitives partagées type `LocalMetro`). | XS |

## Top actions

1. **Extraire `novaTiles`/`novaKey` vers `NovaImport.kt` (🟢 cohérence)** : aligne l'import Nova sur le reste de la codebase (logique pure testée séparément de l'I/O), effort S.
2. **Déplacer `MetroButton` dans `ui/theme` (🟢 cohérence)** : évite qu'un composant générique dépende du package `ui.settings`, effort XS.

## Findings reportés

Aucun audit architecture antérieur trouvé dans `df-docs/audits/` : rien à reporter.

## Coverage

- **Scanned** : les 31 fichiers `.kt` de `app/src/main/java/com/tilelauncher/` (3 Activities, `LauncherViewModel`, tous les fichiers de `data/`, `ui/*`, `widgets/`) — imports tracés systématiquement entre `data/`, `ui/*` et les Activities pour détecter des imports inverses ou circulaires ; lecture complète de `TilePlacement.kt`, `LayoutOps.kt`, `NovaImport.kt`, `LayoutRepository.kt`, `Settings.kt`, `StartController.kt`, `LauncherApp.kt`, `LauncherViewModel.kt` ; lecture ciblée de `MainActivity.kt`, `PinItemActivity.kt`, `SettingsScreen.kt`, `StartScreen.kt`, `Dock.kt`, `TileView.kt`, `AppListScreen.kt`. Vérifié : pas d'`ARCHITECTURE.md` ni d'ADR dans le dépôt (seuls les commentaires de code et `CLAUDE.md`/`android.md` servent de référence déclarée) ; pas de dépendance `data/* → ui/*` ou `data/* → widgets/*` ; la gestion `onNewIntent`/`ON_STOP` (piège Android documenté dans `android.md`) est correctement implémentée dans `MainActivity.kt:94-116`.
- **Skipped** : build, tests, lint/compilation, lecture ligne-à-ligne exhaustive de `StartScreen.kt` (755 lignes) et `MainActivity.kt` (488 lignes) au-delà des sections pertinentes au pilier architecture — ces deux fichiers composition-root important beaucoup par nature (Activity/écran principal d'une app mono-écran), sans signal de logique métier mal placée au-delà des deux findings reportés.
