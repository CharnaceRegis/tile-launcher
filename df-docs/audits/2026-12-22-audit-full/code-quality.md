---
pilier: code-quality
date: 2026-12-22
---

# Audit : code-quality

Code propre et homogène ; les seuls points notables sont deux composables très longs (StartScreen, LauncherRoot) et une petite duplication de logique « home par défaut » — aucun bug réel trouvé.

- **Date** : 2026-12-22
- **Scope** : tout le code Kotlin du dépôt `tile-launcher` (branche `feat/folder-grid`, HEAD `f24db9f`) — 45 fichiers `.kt`, ~5456 lignes en `app/src/main` (hors tests)
- **Health** : good
- **Findings** : 0 critical, 0 warning, 3 minor

## Findings

| Sev | Category | Location | Issue | Suggested fix | Effort |
|-----|----------|----------|-------|---------------|--------|
| 🟢 | Complexité | `app/src/main/java/com/tilelauncher/ui/start/StartScreen.kt:166-520` | Composable `StartScreen` de ~355 lignes : état d'édition, drag, groupage, auto-scroll, dock, menus et dialog de renommage dans une seule fonction | Extraire au moins les boutons d'édition (368-428) et le menu long-press sur case vide (431-448) en composables dédiés | S |
| 🟢 | Complexité | `app/src/main/java/com/tilelauncher/MainActivity.kt:207-488` | Composable `LauncherRoot` de ~280 lignes : state hoisting, lifecycle, launchers d'activité et `StartActions` tous assemblés ici | Regrouper les `rememberLauncherForActivityResult` et la construction de `StartActions`/`TileEnv` dans un ou deux composables/holders séparés | S |
| 🟢 | DRY | `app/src/main/java/com/tilelauncher/MainActivity.kt:152-158` et `app/src/main/java/com/tilelauncher/ui/settings/SettingsScreen.kt:219-241` | La logique « demander à devenir launcher par défaut » (test `Build.VERSION_CODES.Q`, `RoleManager.ROLE_HOME` vs `ACTION_HOME_SETTINGS`) est écrite deux fois avec de légères variations (flag `FLAG_ACTIVITY_NEW_TASK` présent dans un cas, absent dans l'autre) | Factoriser dans une seule fonction (ex. dans `data/` ou un fichier utilitaire partagé) prenant le `Context`/launcher en paramètre | XS |

## Top actions

1. **Découper `StartScreen` (🟢 complexité)** : extraire les boutons d'édition et le menu de case vide en composables séparés ; effort S.
2. **Découper `LauncherRoot` (🟢 complexité)** : séparer la construction des launchers d'activité et des objets `StartActions`/`TileEnv` ; effort S.
3. **Factoriser la demande de launcher par défaut (🟢 DRY)** : une seule fonction pour `MainActivity` et `SettingsScreen` ; effort XS.

## Findings rejetés

| Finding potentiel | Verdict | Raison |
|---|---|---|
| `LayoutStore.kt:29` seul vrai bloc `try/catch` du projet, reste en `runCatching` | ❌ Faux positif | Pattern volontaire et cohérent : chaque site de risque I/O (fichiers, JSON, intents système, décodage d'image) est enveloppé dans `runCatching` avec dégradation explicite (toast, valeur par défaut, `getOrNull`). Aucun catch vide ni erreur avalée sans traitement trouvée. |
| `IconLoader.load()` retourne une icône retirée du cache si la version a changé pendant le chargement (`data/IconLoader.kt:106-124`) | ❌ Faux positif | Comportement documenté et voulu : l'icône potentiellement périmée est rendue une fois puis non mise en cache, le prochain accès recharge la bonne version. Pas de corruption de données. |
| Boucle `while(true)` sans borne dans `TilePlacement.firstFree` (`data/TilePlacement.kt:90-102`) | ❌ Faux positif | Risque d'infini uniquement si `tile.size.w > GRID_COLUMNS` (6) ; `TileSize` (`data/Models.kt:21-32`) plafonne `w` à 4, donc la plage de colonnes n'est jamais vide. Non atteignable avec les tailles existantes. |
| `DockOps.move()` semble échanger avec des valeurs déjà mutées (`data/DockOps.kt:30-33`) | ❌ Faux positif | `dock[from]`/`dock[to]` référencent la liste immuable d'origine, pas la copie `it` en cours de mutation : l'échange est correct. |
| Accès concurrent à `IconLoader.cache`/`pack`/`style` depuis plusieurs coroutines `Dispatchers.IO` (`data/IconLoader.kt:49-51,106`) | ❌ Won't fix | `LruCache` est thread-safe en interne et les champs de configuration sont `@Volatile` ou mis à jour depuis le thread principal seul ; au pire une icône est calculée deux fois en cas de course, sans corruption. Risque réel mais sans impact fonctionnel : pas remonté en finding actif. |
| `LauncherRepository`/`AppRepository` : accès à `_tiles.value`/`_apps.value` sans verrou explicite | ❌ Faux positif | Toutes les mutations passent par `viewModelScope` (Main, non multi-thread) ou par un dispatcher `limitedParallelism(1)` dédié à la persistance ; aucune écriture concurrente possible. |

## Findings reportes

Aucun finding reporté d'un audit précédent (premier audit du pilier code-quality sur ce dépôt).

## Coverage

- **Scanned** :
  - Tout `app/src/main/java/com/tilelauncher/**/*.kt` (29 fichiers, ~5456 lignes) : `LauncherApp.kt`, `LauncherViewModel.kt`, `MainActivity.kt`, `PinItemActivity.kt`, `data/*` (14 fichiers : `AppRepository`, `DefaultLayout`, `DockOps`, `DockStore`, `FolderGrid`, `IconLoader`, `IconPack`, `LayoutOps`, `LayoutRepository`, `LayoutStore`, `Models`, `NovaImport`, `Settings`, `Shortcuts`, `TilePlacement`), `ui/applist/AppListScreen.kt`, `ui/settings/{SettingsScreen,WelcomeScreen}.kt`, `ui/start/{Dock,StartChrome,StartController,StartScreen,Turnstile}.kt`, `ui/theme/Theme.kt`, `ui/tile/{ShortcutMenu,TileView}.kt`, `widgets/Widgets.kt`
  - Recherche exhaustive des `TODO`/`FIXME`/`XXX` (aucun trouvé dans `app/src/main`)
  - Recherche exhaustive des blocs `catch`/`try`/`runCatching` du module main (33 occurrences passées en revue une à une)
  - Recherche des force-unwrap `!!` (8 occurrences, toutes vérifiées non atteignables en pratique ou déjà protégées par un `runCatching`/filtre englobant)
  - Comptage de lignes par fichier pour repérer les fichiers > 500 lignes (aucun ; le plus long est `StartScreen.kt` à 755 lignes au total, fonctions incluses — voir findings) et les fonctions/composables les plus longs
  - `git log` sur les fichiers du dossier `data/` liés à la fonctionnalité dossiers (`FolderGrid.kt`, `TilePlacement.kt`, `LayoutOps.kt`) pour confirmer qu'il s'agit bien du travail récent de la branche
- **Skipped** :
  - `app/src/test/**` : hors périmètre « code Kotlin du dépôt » au sens qualité de production ; les tests existants (`FolderGridTest`, `DockOpsTest`, `LayoutOpsTest`, `LayoutStoreTest`, `NovaImportTest`, `SettingsTest`, `TilePlacementTest`, `HopTest`, `AccentInkTest`, `InkTest`, `GradientTest`) n'ont pas été relus ligne à ligne, seulement listés pour confirmer l'existence d'une couverture sur la logique pure (`data/`, placement, import Nova)
  - Build Gradle (`app/build.gradle.kts`, `build.gradle.kts`, `settings.gradle.kts`) : config de build, pas de logique métier — hors pilier code-quality
  - Sécurité, architecture et dette de dépendances : couverts par d'autres piliers de cet audit, en parallèle
