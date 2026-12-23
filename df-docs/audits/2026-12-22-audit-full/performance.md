---
pilier: performance
date: 2026-12-22
---

# Audit : performance

Performance saine et cohérente avec les mesures réelles (démarrage 169 ms, jank < 1 % sur les trois parcours mesurés) : dispatchers correctement utilisés, caches bornés, recomposition évitée par construction sur Start ; un seul écart, sur un écran secondaire non mesuré.

- **Date** : 2026-12-22
- **Scope** : les 31 fichiers Kotlin de `app/src/main/java/com/tilelauncher/` (3 Activities, `LauncherViewModel`, packages `data/`, `ui/start/`, `ui/applist/`, `ui/settings/`, `ui/tile/`, `ui/theme/`, `widgets/`)
- **Health** : good
- **Findings** : 0 critical, 0 warning, 1 minor

## Findings

| Sev | Category | Location | Issue | Suggested fix | Effort |
|-----|----------|----------|-------|---------------|--------|
| 🟢 minor | Render path | `app/src/main/java/com/tilelauncher/widgets/Widgets.kt:83-93` | `WidgetPicker` fait des appels `PackageManager`/binder synchrones (`loadLabel`, `loadIcon`, `getApplicationInfo`) directement dans des blocs `remember(info) { ... }` à l'intérieur d'un item de `LazyColumn` — exécutés sur le thread principal à chaque recomposition d'un item qui redevient visible au scroll | Précharger label/icône/app en une passe `LaunchedEffect`/`produceState` hors composition, ou mémoriser par clé stable dans un cache en amont (comme `IconLoader`) | S |

## Top actions

1. **Décharger les appels PackageManager de `WidgetPicker` (🟢 minor)** : wrapper `info.loadLabel`, `info.loadIcon` et `getApplicationLabel`/`getApplicationInfo` dans un `produceState`/`LaunchedEffect` plutôt que dans `remember` synchrone, pour éviter tout risque de jank au scroll de ce dialogue.

## Findings reportés

Aucun audit performance antérieur dans `df-docs/audits/` : rien à reporter.

## Coverage

- **Scanned** : tous les fichiers Kotlin de production (`LauncherApp.kt`, `LauncherViewModel.kt`, `MainActivity.kt`, `PinItemActivity.kt`, `data/*.kt` (14 fichiers), `ui/applist/AppListScreen.kt`, `ui/settings/*.kt` (2), `ui/start/*.kt` (5), `ui/theme/Theme.kt`, `ui/tile/*.kt` (2), `widgets/Widgets.kt`) — recomposition/granularité d'état, opérations coûteuses dans le render path, imports/assets lourds, N+1, fuites mémoire (listeners/timers), concurrence non bornée.
- **Skipped** : build/tests/adb (interdits par le périmètre de cet audit) ; mémoire et batterie, non mesurées dans la série de mesures fournie — aucun constat de fuite mémoire trouvé à la lecture (tous les callbacks `LauncherApps.Callback`, l'observer de lifecycle et le widget host sont correctement appairés start/stop), mais aucune mesure `dumpsys meminfo` n'a été faite pour corroborer.

## Synthèse des mesures (contexte, non ré-exécutées)

Démarrage à froid médian 169 ms (excellent) ; jank d'images : accueil 0,39 % (p50 13 ms, p99 15 ms), changement de page 0,74 %, liste d'applis 0,03 % — tous largement sous le seuil de perception. Ces chiffres corroborent la lecture du code : dispatchers IO/Default correctement scopés, géométrie mémoïsée (`remember(tiles, cellPx)` dans `StartScreen.kt`), lecture de la position de scroll différée au tracé (`drawBehind`) pour ne pas recomposer pendant le défilement, cache d'icônes borné en octets (`IconLoader`, 16 Mo), `LazyColumn`/`LazyVerticalGrid` avec clés stables partout où c'est pertinent (`AppListScreen.kt`, `WidgetPicker`). Aucun pattern N+1 réseau/DB (l'app n'a ni réseau ni base : tout vient de `PackageManager`/`LauncherApps`/fichiers locaux). Aucune concurrence non bornée trouvée (`viewModelScope`, `appScope` avec `SupervisorJob`, IO sérialisé via `limitedParallelism(1)` là où l'ordre compte).
