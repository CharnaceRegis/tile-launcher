# Audit synthesis — tout le code

- **Date** : 2026-12-22
- **Périmètre** : tout le dépôt, branche `feat/folder-grid`, commit `f24db9f`
- **Méthode** : lecture de code, 9 agents parallèles, read-only (ni build, ni test, ni appareil)
- **Health global** : good

> **Contexte exploité :**
> - `CLAUDE.md` du projet et `android.md` (4 pièges Android)
> - Pas de table de domaines dans le `CLAUDE.md` : lancer `/df-docs` avant un audit approfondi

## Health par pilier

Warning = 🟠 et 🟡 ; minor = 🟢. Comptes après recalibrage.

| Pilier | Health | Critical | Warning | Minor |
|--------|--------|----------|---------|-------|
| secrets | good | 0 | 0 | 0 |
| inputs | good | 0 | 2 | 2 |
| auth | good | 0 | 0 | 1 |
| dependencies | good | 0 | 0 | 1 |
| code-quality | good | 0 | 0 | 3 |
| architecture | good | 0 | 0 | 2 |
| performance | good | 0 | 0 | 1 |
| tests | fair | 0 | 1 | 2 |
| ui | fair | 0 | 5 | 4 |
| **Total** | | **0** | **8** | **16** |

## Findings

| # | Sev | Pilier | Finding | Emplacement | Effort |
|---|-----|--------|---------|-------------|--------|
| 1 | 🟡 | inputs | Image choisie décodée en plein format sur Android 8.x (OOM possible) | `LauncherViewModel.kt:342-351` | S |
| 2 | 🟡 | ui | Flèche « toutes les applis » muette pour TalkBack, 44 dp | `ui/start/StartChrome.kt:207-226` | S |
| 3 | 🟡 | tests | `resolve` / `hiddenIds` / `shown` non testables dans le ViewModel | `LauncherViewModel.kt:138-165` | S |
| 4 | 🟡 | ui | `MetroButton` sous 48 dp | `ui/settings/SettingsScreen.kt:313-325` | S |
| 5 | 🟡 | ui | Encre blanche sous 3:1 sur certains accents | `ui/theme/Theme.kt:73-76` | M |
| 6 | 🟡 | ui | Épingle de raccourci sans label, 36 dp | `ui/tile/ShortcutMenu.kt:56-69` | S |
| 7 | 🟡 | ui | Boutons d'édition de tuile à 34 dp | `ui/start/StartChrome.kt:52,58-92` | S |
| 8 | 🟡 | inputs | `scPkg` importé non validé (non exploitable, déjà relevé le 2026-12-20) | `data/LayoutStore.kt:74` | XS |
| 9 | 🟢 | ui | `(work)` codé en dur, non traduit | `ui/applist/AppListScreen.kt:339` | XS |
| 10 | 🟢 | inputs | Icônes et pins de raccourcis non libérés à l'import | `LauncherViewModel.kt:392,426` | S |
| 11 | 🟢 | inputs | `appfilter.xml` lu sans borne | `data/IconPack.kt:53-61` | S |
| 12 | 🟢 | ui | Écran « épingler » toujours sombre | `PinItemActivity.kt:82` | XS |
| 13 | 🟢 | ui | Bouton réglages à 40 dp | `ui/applist/AppListScreen.kt:402-412` | XS |
| 14 | 🟢 | ui | Tuile vide pendant le chargement de l'icône | `ui/tile/TileView.kt:306-311` | XS |
| 15 | 🟢 | auth | `allowBackup` sans exclusion | `AndroidManifest.xml:42` | XS |
| 16 | 🟢 | performance | Appels `PackageManager` pendant la composition du sélecteur de widgets | `widgets/Widgets.kt:83-93` | S |
| 17 | 🟢 | tests | `StartController` et `computeGeometry` non testés | `ui/start/StartController.kt:29-38,81-192` | M |
| 18 | 🟢 | tests | `FolderGridTest.kt` hors de `data/` | `app/src/test/java/com/tilelauncher/FolderGridTest.kt` | XS |
| 19 | 🟢 | code-quality | `StartScreen` ≈355 lignes | `ui/start/StartScreen.kt:166-520` | S |
| 20 | 🟢 | code-quality | `LauncherRoot` ≈280 lignes | `MainActivity.kt:207-488` | S |
| 21 | 🟢 | code-quality | « Launcher par défaut » dupliqué | `MainActivity.kt:152-158`, `SettingsScreen.kt:219-241` | XS |
| 22 | 🟢 | architecture | Logique d'import Nova dans le ViewModel | `LauncherViewModel.kt:440-462` | S |
| 23 | 🟢 | architecture | `MetroButton` défini dans l'écran des réglages | `ui/settings/SettingsScreen.kt:314` | XS |
| 24 | 🟢 | dependencies | Pas de version catalog Gradle | `app/build.gradle.kts` | S |

## Top 5 actions cross-pilier

| Rang | Finding | Pilier | Sévérité | Effort | Décision requise |
|------|---------|--------|----------|--------|------------------|
| 1 | #1 — sous-échantillonner les images sur Android 8.x | inputs | 🟡 | S | non |
| 2 | #2 — nommer la flèche et l'agrandir | ui | 🟡 | S | non |
| 3 | #3 — sortir la résolution d'accueil en fonctions pures testées | tests | 🟡 | S | non |
| 4 | #4 — `MetroButton` à 48 dp (et le déplacer, #23) | ui | 🟡 | S | non |
| 5 | #5 — seuil de contraste | ui | 🟡 | M | oui : blanc « Windows Phone » ou lisibilité |

## Findings rejetés (tous piliers)

Les rejets propres à chaque pilier restent dans les fichiers piliers.

| Finding potentiel | Pilier | Verdict | Raison |
|---|---|---|---|
| `REQUEST_DELETE_PACKAGES` inutilisée | dependencies | ❌ Faux positif | Exigée par `Intent.ACTION_DELETE` dès targetSdk 28 ([CommonsWare](https://commonsware.com/blog/2018/03/09/request-delete-packages-for-realz.html)) ; la retirer casserait la désinstallation |

## Recalibrages cross-pilier

| Finding | Pilier | Avant | Après | Raison |
|---------|--------|-------|-------|--------|
| #9 — `(work)` | ui | 🔴 | 🟢 | Cosmétique : rien de cassé, visible seulement pour les applis du profil pro |
| #2 — flèche | ui | 🟠 | 🟡 | Accessibilité, pas de sécurité ; et ce n'est pas le seul accès à la liste (`HorizontalPager`, `MainActivity.kt:399`), contrairement à ce que dit `ui.md` |
| #4 — `MetroButton` | ui | 🟠 | 🟡 | Confort tactile, ni sécurité ni corruption |
| #5 — contraste | ui | 🟠 | 🟡 | Seuil de 2,5 choisi volontairement (`756daa8`) pour garder le blanc ; lisibilité réduite, pas de fonction cassée |
| #3 — résolution non testée | tests | 🟠 | 🟡 | Manque de filet, pas une faille ni une corruption de données. Cette logique a déjà produit un bug d’affichage, corrigé dans `f24db9f` |
