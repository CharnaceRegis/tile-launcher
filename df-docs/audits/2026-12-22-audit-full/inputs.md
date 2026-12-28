# Audit : inputs

Les entrées non fiables (import JSON, sauvegarde restaurée, images choisies, packs d'icônes, requêtes de pin) sont déjà bornées et réparées à l'entrée ; les deux écarts restants sont de faible sévérité et déjà identifiés en grande partie par une review antérieure.

- **Date** : 2026-12-22
- **Scope** : `app/src/main/java/com/tilelauncher/data/{NovaImport,LayoutStore,DockStore,LayoutOps,TilePlacement,DockOps,FolderGrid,Shortcuts,IconPack,IconLoader,Settings,AppRepository,DefaultLayout}.kt`, `LauncherViewModel.kt` (import/export, Nova, icône custom, fond d'écran), `MainActivity.kt` (pickers, intent `onNewIntent`), `PinItemActivity.kt` (requêtes de pin externes), `AndroidManifest.xml` (composants exportés, `allowBackup`), `app/src/test/java/com/tilelauncher/data/NovaImportTest.kt`.
- **Health** : good
- **Findings** : 0 critical, 2 warning, 2 minor

## Findings

| Sev | Category | Location | Issue | Suggested fix | Effort |
|-----|----------|----------|-------|---------------|--------|
| 🟡 | inputs | `LauncherViewModel.kt:342-351` (`decode`) | Sur API < 28 (minSdk 26), le choix d'une image (fond d'écran `setBackground`, icône d'appli `setAppIcon`) décode via `BitmapFactory.decodeStream` sans `inSampleSize`/`inJustDecodeBounds`, contrairement à la branche `ImageDecoder` (API ≥ P) qui échantillonne d'après les dimensions avant de décoder entièrement. Une image choisie à très haute résolution peut donc décoder le bitmap plein format en mémoire sur Android 8.0/8.1 et faire planter le launcher (OOM). | Reprendre la même logique de sous-échantillonnage pour la branche pré-P : lire les bounds (`inJustDecodeBounds = true`), calculer `inSampleSize` par rapport à `targetMax`, puis décoder. | S |
| 🟡 | inputs | `data/LayoutStore.kt:74`, `data/Shortcuts.kt:94-95` | `scPkg` d'une tuile `SHORTCUT` lu depuis un fichier importé/restauré (`LayoutStore.decode`) entre tel quel dans `ShortcutRef.packageName`, puis dans le nom de fichier d'icône (`iconFile`), sans rejet des caractères `/`/`..`. Finding déjà relevé par `df-docs/reviews/2026-12-20-review-securite-static-tiles-base.md` (fix proposé non appliqué). Confirmé toujours non exploitable à ce jour : une tuile `SHORTCUT` n'est rendue (et `loadIcon`/`deleteIcon` n'est appelé) que si `ref.packageName` correspond à un paquet réellement installé (`LauncherViewModel.kt:150-152`, filtre `resolve()`) — un nom de paquet contenant `..` ne matchera jamais un paquet installé. | Rejeter dans `LayoutStore.decode` un `scPkg` contenant `/` (défense en profondeur, coût faible). | XS |
| 🟢 | inputs | `data/IconPack.kt:53-61` | `IconPack.load` parse `appfilter.xml` d'un pack d'icônes tiers (choisi par l'utilisateur dans les réglages) via une boucle `while (parser.next() != END_DOCUMENT)` sans limite de taille ni de nombre d'items. Une appli « thème » malveillante installée et sélectionnée par l'utilisateur pourrait fournir un fichier énorme et ralentir/alourdir le chargement. Risque faible : nécessite l'installation et la sélection explicite d'une appli tierce par l'utilisateur. | Plafonner le nombre d'items lus (ex. quelques milliers) et sortir de la boucle au-delà. | S |
| 🟢 | inputs | `LauncherViewModel.kt:392`, `LauncherViewModel.kt:426` | `importLayout`/`importNova` ne libèrent que les `widgetId` des tuiles remplacées (`widgetHost.deleteAppWidgetId`) ; les tuiles `SHORTCUT` remplacées ne passent pas par `releaseResources` (`shortcuts.deleteIcon` + `syncPins`). Les fichiers d'icône de raccourcis orphelins restent dans `shortcut_icons/` et les pins système ne sont pas relâchés après un import qui remplace la disposition. Pas de vecteur d'attaque, juste une fuite de fichiers/pins. | Appeler `releaseResources` (ou l'équivalent shortcut-only) sur les tuiles `SHORTCUT` de l'ancienne disposition avant `layout.set(imported)`. | S |

## Top actions

1. **Échantillonner les images choisies sur API < 28 (🟡 inputs)** : évite un OOM sur Android 8.0/8.1 au choix d'une photo haute résolution. Effort S.
2. **Rejeter `scPkg` avec `/` au décodage (🟡 inputs, reporté)** : défense en profondeur sans coût, clôt définitivement un finding déjà discuté. Effort XS.
3. **Libérer les icônes/pins de raccourcis à l'import (🟢 inputs)** : évite l'accumulation de fichiers orphelins. Effort S.

## Findings reportés

| Finding (source) | Severite | Etat 2026-12-22 |
|---|---|---|
| `scPkg` non validé dans un fichier importé (review sécurité 2026-12-20, `static-tiles-base`) | 🟡 | ⚠️ Ouvert — toujours présent (`data/LayoutStore.kt:74`), toujours non exploitable par le filtre `resolve()` (`LauncherViewModel.kt:150-152`). Fix proposé non appliqué. |

## Coverage

- **Scanned** : tout `data/*.kt` touchant JSON/persistance (`NovaImport`, `LayoutStore`, `DockStore`, `LayoutOps`, `TilePlacement`, `DockOps`, `FolderGrid`, `Settings`), `Shortcuts.kt`, `IconPack.kt`, `IconLoader.kt`, `AppRepository.kt`, `DefaultLayout.kt`, `LauncherViewModel.kt` (import/export/Nova/icône/fond, bornage `readBackup`), `MainActivity.kt` (pickers `OpenDocument`/`CreateDocument`/`PickVisualMedia`, `onNewIntent`), `PinItemActivity.kt` (requêtes `PinItemRequest` d'applis tierces), `widgets/Widgets.kt`, `AndroidManifest.xml` (composants exportés, `allowBackup`, `queries`), `NovaImportTest.kt`, le plan `df-docs/plans/archives/2026-12-21-nova-import.md` et la review `df-docs/reviews/2026-12-20-review-securite-static-tiles-base.md`.
- **Skipped** : build/tests/adb/émulateur (interdits par la consigne), contenu du dossier de signature hors dépôt (interdit), UI Compose pure sans entrée externe (`Theme.kt`, `TileView.kt` au-delà du rendu de titres déjà bornés en `maxLines`), `res/xml/locales_config.xml` (statique, pas une entrée).
