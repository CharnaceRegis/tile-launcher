---
pilier: auth
date: 2026-12-22
---

# Audit : auth

Pas de notion d'authentification dans l'app (pas de compte, pas de session, pas de serveur) ; les deux composants exportés sont correctement protégés par les validations système (`LauncherApps`), et le seul point faible est une sauvegarde système (`allowBackup`) sans exclusion qui inclut le fond d'écran personnel et les icônes de raccourcis d'autres apps.

- **Date** : 2026-12-22
- **Scope** : `app/src/main/AndroidManifest.xml`, tous les composants (`MainActivity`, `PinItemActivity`), gestion des intents entrants, `PendingIntent`, profils de travail (`LauncherApps`/`UserManager`/`UserHandle`), persistance de la disposition (`LayoutStore`, `LayoutRepository`), widgets (`AppWidgetHost`), raccourcis (`Shortcuts.kt`), désinstallation (`AppRepository.kt`) — branche `feat/folder-grid`, HEAD `f24db9f`
- **Health** : good
- **Findings** : 0 critical, 0 warning, 1 minor

## Findings

| Sev | Category | Location | Issue | Suggested fix | Effort |
|-----|----------|----------|-------|---------------|--------|
| 🟢 | Backup | `app/src/main/AndroidManifest.xml:42` | `android:allowBackup="true"` sans `android:fullBackupContent` ni `android:dataExtractionRules` : la sauvegarde système (cloud/USB) inclut `start_background.jpg` (photo perso choisie comme fond d'écran, `LauncherViewModel.kt:106`) et `shortcut_icons/` (icônes de raccourcis d'autres apps, `Shortcuts.kt:31`). Pas de fuite active (pas de secret), mais ces données perso partent dans la sauvegarde sans exclusion explicite ni avis à l'utilisateur. | Ajouter un `dataExtractionRules`/`fullBackupContent` excluant `start_background.jpg` et `shortcut_icons/`, ou documenter le choix si assumé. | XS |

## Top actions

1. **Exclure le fond d'écran et les icônes de raccourcis de la sauvegarde système (🟢 Backup)** : ajouter des règles de backup dédiées — effort XS, surtout pour éviter la surprise utilisateur plus qu'un vrai risque sécu.

## Points vérifiés sans finding

- **Permissions manifeste** : une seule, `REQUEST_DELETE_PACKAGES` (non dangereuse, utilisée uniquement pour lancer l'intent système de désinstallation — `AppRepository.kt:97-101` passe par `ACTION_DELETE` avec confirmation système, pas de désinstallation silencieuse).
- **Composants exportés** :
  - `MainActivity` (`AndroidManifest.xml:50-67`, `exported="true"`) : ne traite que `ACTION_MAIN`/`CATEGORY_HOME`/`CATEGORY_LAUNCHER` ; `onNewIntent` (`MainActivity.kt:140-145`) ne lit que `action`/`category`, aucune extra non fiable n'est consommée.
  - `PinItemActivity` (`AndroidManifest.xml:70-81`, `exported="true"`) : reçoit `CONFIRM_PIN_SHORTCUT`/`CONFIRM_PIN_APPWIDGET`. Utilise `LauncherApps.getPinItemRequest(intent)` puis `request.isValid` (`PinItemActivity.kt:58-62`) — le jeton est vérifié côté système, une app tierce ne peut pas forger une requête valide sans passer par le vrai flux `requestPinShortcut`/`requestPinAppWidget`. Pas de faille malgré l'absence de `android:permission`.
- **PendingIntent** : aucun créé par le code de l'app (`grep PendingIntent` vide) ; seul usage indirect via `AppWidgetHost`/`RemoteViews`, entièrement géré par le framework.
- **Profils de travail** : `AppRepository.kt:67-84` énumère via `launcherApps.profiles` (périmètre déjà filtré par le système selon le rôle "launcher par défaut") ; lancement (`startMainActivity`), infos appli (`startAppDetailsActivity`) et raccourcis (`Shortcuts.kt:61-78`) utilisent systématiquement le `UserHandle` associé à l'entrée, résolu via `UserManager.getSerialNumberForUser`/`getUserForSerialNumber` — pas de confusion entre profils observée.
- **Raccourcis (`LauncherApps` shortcut host)** : `Shortcuts.kt:33` (`hasShortcutHostPermission`) dégrade proprement vers une liste vide si l'app perd le rôle de launcher par défaut ; aucun contournement du contrôle système.
- **Import de disposition (JSON)** : `LayoutStore.restore` (`LayoutStore.kt:62-65`) borne la taille (`MAX_TILES`) et force les tuiles importées à rester opaques (`LayoutStore.kt:87-88`), évitant qu'un fichier importé masque une tuile ; pas de désérialisation dangereuse (JSON `org.json` simple, pas de reflection).
- **Widgets restaurés après backup** : un `widgetId` périmé après restauration (nouvel appareil/réinstall) donne `AppWidgetManager.getAppWidgetInfo(id) == null`, affiché comme "widget indisponible" (`Widgets.kt:46-52`) — pas de rendu d'un widget appartenant à une autre app, juste une perte de fonctionnalité (déjà couverte par le finding backup).

## Findings reportés

Aucun audit `auth` antérieur dans ce dépôt (premier passage sur ce pilier).

## Coverage

- **Scanned** : `app/src/main/AndroidManifest.xml` (intégral) ; tout `app/src/main/java/com/tilelauncher/` pour `PendingIntent`, `registerReceiver`/`BroadcastReceiver`, `ContentProvider`/`FileProvider`/`grantUriPermission`, `exported`, `getParcelableExtra`/`getSerializableExtra`, `onNewIntent`, `Intent.ACTION`/`getStringExtra`, `LauncherApps`/`UserManager`/`UserHandle` ; lecture complète de `MainActivity.kt`, `PinItemActivity.kt`, `AppRepository.kt` (profils/désinstall), `Shortcuts.kt`, `LayoutStore.kt`, `LayoutRepository.kt`, `Widgets.kt` (rendu), `LauncherApp.kt` ; `app/build.gradle.kts` pour `minSdk`/`targetSdk`/`compileSdk` et absence de règles de backup (`app/src/main/res/xml/` ne contient que `locales_config.xml`).
- **Skipped** : contenu des autres fichiers `ui/*` non lié à un intent entrant ou à un composant exporté (hors scope du pilier) ; pas de build/tests/adb exécutés (interdit) ; pas de lecture du dossier de signature hors dépôt (interdit, et hors scope dépôt de toute façon).
