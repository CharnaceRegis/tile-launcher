---
pilier: tests
date: 2026-12-22
---

# Audit : tests

La logique métier pure (placement, dossiers, dock, import, réglages) est testée avec un rigueur élevée ; le point faible est la logique de résolution d'écran et de geste, coincée dans des classes Android non testables alors qu'elle est pure et déjà responsable d'un bug récent.

- **Date** : 2026-12-22
- **Scope** : tout le dépôt `tile-launcher` (branche `feat/folder-grid`, HEAD `f24db9f`) — `app/src/main/java/com/tilelauncher/**` (30 fichiers Kotlin, ~5456 lignes) et `app/src/test/java/com/tilelauncher/**` (10 fichiers, ~862 lignes) ; conventions `df-docs/tests.md` ; CI `.github/workflows/ci.yml` ; historique git (5 derniers commits) pour corréler bugs passés et couverture
- **Health** : fair
- **Findings** : 0 critical, 1 warning, 2 minor

## Findings

| Sev | Category | Location | Issue | Suggested fix | Effort |
|-----|----------|----------|-------|---------------|--------|
| 🟠 | Couverture | `app/src/main/java/com/tilelauncher/LauncherViewModel.kt:138-165` | `resolve`, `hiddenIds`, `shown` sont de la logique pure (aucun appel Android dedans) qui décide ce qui s'affiche sur l'accueil — mais elles sont privées dans `AndroidViewModel`, donc hors de portée des tests unit JVM. Le commit `f24db9f` ("ignorer les applis absentes dans la taille des dossiers") a dû corriger `hiddenIds` en même temps que `LayoutOps.sizeFolders` (qui, lui, est testé) : la partie testable a eu un test (`LayoutOpsTest.hiddenAppsDoNotCountTowardsFolderSize`), la partie dans le ViewModel non — c'est exactement le genre de logique visée par 08-tests.md ("logique métier critique sans test") et déjà prouvée source de régression. | Extraire ces 3 fonctions dans un objet autonome (ex. `StartResolver`), sur le modèle de `LayoutOps`/`TilePlacement`, puis écrire les tests de `resolve`/`hiddenIds` qui manquent aujourd'hui (dossier avec enfant désinstallé, tuile top-level masquée, widget sans id). | S |
| 🟡 | Couverture | `app/src/main/java/com/tilelauncher/ui/start/StartController.kt:81-192` et `com/tilelauncher/ui/start/StartController.kt:29-38` (`computeGeometry`) | Logique de geste (glisser-déposer, détection de la zone centrale à 25% pour grouper en dossier, `dragEnd`/`retarget`) et de calcul de grille (`computeGeometry`) entièrement non testées, alors qu'elles sont pures : `HapticFeedback` et `StartActions` sont de simples interfaces facilement remplaçables par un faux en test, sans dépendance Android réelle. C'est la logique qui décide quand un glisser-déposer forme un dossier — le même type de logique que celle déjà corrigée deux fois côté dossiers (`c08533f`, `f24db9f`). | Ajouter un test pour `computeGeometry` (positions attendues à partir de tailles/col/row connus) et un `StartControllerTest` avec un `StartActions`/`HapticFeedback` factices couvrant `dragStart`→`dragBy`→`dragEnd` (place simple, et groupement quand le centre entre dans la zone déflatée). | M |
| 🟢 | Organisation | `app/src/test/java/com/tilelauncher/FolderGridTest.kt:1-8` | Le test de `com.tilelauncher.data.FolderGrid` est rangé dans `app/src/test/java/com/tilelauncher/` au lieu de `.../com/tilelauncher/data/`, seul cas d'arborescence de test qui ne reflète pas le package testé (tous les autres si). N'affecte pas la compilation ni l'exécution, juste la cohérence de rangement. | Déplacer le fichier vers `app/src/test/java/com/tilelauncher/data/FolderGridTest.kt`. | XS |

## Top actions

1. **Extraire la logique de résolution d'accueil du ViewModel (🟠 Couverture)** : `resolve`/`hiddenIds`/`shown` sont pures mais prisonnières d'`AndroidViewModel` ; les sortir dans un objet testable referme un point faible déjà exploité par un bug réel du jour même. Effort S.
2. **Tester `StartController` et `computeGeometry` (🟡 Couverture)** : seule zone de logique de geste/placement sans aucun test, malgré des dépendances déjà abstraites en interfaces. Effort M.
3. **Ranger `FolderGridTest.kt` dans `data/` (🟢 Organisation)** : cohérence mineure. Effort XS.

## Findings reportés

Aucun audit tests antérieur trouvé dans `df-docs/audits/` : rien à reporter.

## Coverage

- **Scanned** : tous les fichiers `.kt` de `app/src/main/java/com/tilelauncher/**` (30 fichiers) comparés un à un aux 10 fichiers de `app/src/test/java/com/tilelauncher/**` ; lecture complète de chaque fichier de test existant (`DockOpsTest`, `LayoutOpsTest`, `LayoutStoreTest`, `NovaImportTest`, `SettingsTest`, `TilePlacementTest`, `FolderGridTest`, `HopTest`, `AccentInkTest`, `InkTest`, `GradientTest`) pour la qualité des assertions, le flakiness (`Thread.sleep`, `delay`, dépendance à l'ordre) et les mocks (aucun dans tout le dépôt — cohérent avec la convention `df-docs/tests.md` : pas de classes Android bouchonnées) ; `build.gradle.kts` pour les dépendances de test (JUnit 4 + `org.json` réel seulement) ; `.github/workflows/ci.yml` (lance `assembleDebug testDebugUnitTest`) ; corrélation avec les 5 derniers commits (`f24db9f`, `c08533f`, `756daa8`, `1f11295`, `8dcb60a`) via `git show --stat`/`git show` pour vérifier si les zones récemment corrigées sont couvertes
- **Skipped** : `app/src/main/java/com/tilelauncher/MainActivity.kt`, `PinItemActivity.kt`, `widgets/Widgets.kt`, `ui/applist/AppListScreen.kt`, `ui/settings/*`, `ui/start/StartScreen.kt`, `ui/start/StartChrome.kt`, `ui/start/Dock.kt`, `ui/tile/TileView.kt`, `ui/tile/ShortcutMenu.kt` — Compose UI pur, couvert par le niveau « rendu » (manuel, `adb`) documenté dans `df-docs/tests.md`, non unitaire par choix de projet, pas d'écart à signaler. `AppRepository.kt`, `DefaultLayout.kt`, `DockStore.kt`, `IconLoader.kt`, `IconPack.kt`, `Shortcuts.kt` — logique couplée à des classes Android non bouchonnées en JVM (`ComponentName`, `PackageManager`, `LauncherApps`, `XmlPullParser`…), cohérent avec la convention documentée « les classes Android ne sont pas disponibles en unit », pas un écart nouveau. Aucun test instrumenté (`androidTest`) n'existe dans le dépôt — choix documenté (niveau « rendu » = manuel), pas audité comme un trou de pyramide.
