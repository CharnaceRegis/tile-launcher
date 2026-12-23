# Contre-audit — audit complet du 2026-12-22

- **Audit vérifié** : `df-docs/audits/2026-12-22-audit-full/` (synthesis.md + 9 fichiers pilier)
- **Dépôt** : tile-launcher, branche `feat/folder-grid`, HEAD `f24db9f` (identique à l'audit)
- **Méthode** : relecture de chaque finding dans le code réel (fichier + lignes citées), recalcul indépendant du contraste WCAG, traçage des appelants pour chaque correctif proposé, vérification git (`git show`) des commits cités, une recherche web ciblée sur une API Android publique (`REQUEST_DELETE_PACKAGES`/`ACTION_DELETE`). Aucune modification, aucun build/test/adb.

## Score de fiabilité

**24/24 findings confirmés comme réels (100 %)** — tous existent exactement aux fichiers/lignes cités, avec le code décrit. Le finding rejeté (`REQUEST_DELETE_PACKAGES`) est lui aussi confirmé bien rejeté. Aucun faux positif trouvé dans les 24 findings retenus.

## Score de calibration

**23/24 sévérités correctement calibrées (96 %)**, avec une réserve sur la justification (pas la sévérité elle-même) du recalibrage du finding #3. Voir détail ci-dessous.

## Tableau par pilier

| Id | Sév. | Verdict | Finding (résumé) | Note |
|----|------|---------|-------------------|------|
| 1 | 🟡 inputs | ✅ Confirmé | Image choisie décodée plein format sur API<28 | `LauncherViewModel.kt:342-351` exact : la branche `else` (pré-P) fait `BitmapFactory.decodeStream` sans bornage, contrairement à la branche `ImageDecoder`. Sévérité défendable : fenêtre étroite (API 26/27 seulement) mais crash réel possible (OOM) sur une action utilisateur courante (choisir une photo). |
| 2 | 🟡 ui | ✅ Confirmé | `AllAppsArrow` sans `contentDescription`, 44dp | `StartChrome.kt:207-226` exact, aucun `semantics{}`. Recalibrage 🟠→🟡 vérifié : `MainActivity.kt:399-404` a bien un `HorizontalPager` avec `userScrollEnabled` qui permet d'atteindre la liste des applis par balayage — ce n'est donc pas le seul chemin. Le correctif proposé ("porter la taille à ≥48dp") ne précise pas qu'il faut aussi changer l'appel `Dock.kt:138` (`AllAppsArrow(onOpenAppList, size = minOf(cell, 44.dp))`), qui écrase le paramètre par défaut — sans ce second changement le fix n'a aucun effet visuel. Risque faible en pratique (`cell` est presque certainement >48dp sur un écran réel) mais le correctif tel que décrit est incomplet. |
| 3 | 🟡 tests | ✅ Confirmé, **justification du recalibrage erronée** | `resolve`/`hiddenIds`/`shown` privées et non testées | `LauncherViewModel.kt:138-165` exact, fonctions pures confirmées (aucun appel Android). **Mais** la raison du recalibrage 🟠→🟡 donnée en synthesis.md ("aucun bug constaté") est fausse : `git show f24db9f` montre que `hiddenIds` a été modifiée dans ce commit même pour corriger un vrai bug (tailles de dossier comptant des applis désinstallées) — exactement ce que dit tests.md lui-même ("déjà prouvée source de régression"). La synthèse se contredit avec son propre fichier pilier. La sévérité 🟡 reste défendable au sens de la taxonomie (bug d'affichage, pas de faille/corruption), donc je ne la recalibre pas à la hausse, mais la justification écrite doit être corrigée. |
| 4 | 🟡 ui | ✅ Confirmé | `MetroButton` sous 48dp | `SettingsScreen.kt:313-325` exact, `padding(vertical = 8dp)` + texte 17sp ⇒ hauteur estimée 36-40dp, plausible sans mesure runtime. Recalibrage 🟠→🟡 cohérent (confort tactile, pas sécurité). |
| 5 | 🟡 ui | ✅ Confirmé, **chiffres de contraste imprécis** | Seuil `accentInk` à 2,5 sous l'AA | `Theme.kt:73-76` exact (`MIN_WHITE_CONTRAST` en ligne 76, logique lignes 73-74). Recalcul indépendant (luminance WCAG sRGB) : cyan `0x1BA1E2` ≈2,90:1 (conforme au chiffre cité) ; mais teal `0x00ABA9` ≈2,84:1 (cité 2,97) et vert `0x60A917` ≈2,92:1 (cité 3,01) — écarts de 4-6 %. La conclusion qualitative (sous le seuil AA 3:1 pour texte normal, limite pour gros texte/icônes) reste valide dans tous les cas, mais les chiffres exacts cités ne sont pas tous reproductibles. Recalibrage 🟠→🟡 confirmé par `git show 756daa8` : le seuil 2,5 a bien été introduit volontairement le jour même pour préserver le blanc Windows Phone. |
| 6 | 🟡 ui | ✅ Confirmé | `PinGlyph` sans label, 36dp, clic imbriqué | `ShortcutMenu.kt:56-69` exact, aucun `semantics`, `Box.size(36.dp)` dans un `trailingIcon` cliquable (ligne 43) imbriqué dans un `DropdownMenuItem` cliquable (ligne 48). |
| 7 | 🟡 ui | ✅ Confirmé | `EditButton` à 34dp | `StartChrome.kt:52` (`EditButtonSize = 34.dp`) et fonction `58-92` exacts ; `semantics{contentDescription}` bien présent (ligne 72), comme le dit l'audit — seule la taille est en cause. |
| 8 | 🟡 inputs | ✅ Confirmé, non-exploitabilité vérifiée indépendamment | `scPkg` non validé, déjà reporté | `LayoutStore.kt:74` exact. J'ai tracé tous les appelants de `Shortcuts.loadIcon`/`deleteIcon` : le seul chemin de rendu passe par `resolve()` (`LauncherViewModel.kt:150-152`, filtre `installed.contains(...)`), et le seul appelant de `releaseResources` (qui appelle `deleteIcon`) est `unpin()`, déclenché uniquement sur une tuile déjà affichée donc déjà filtrée. Un `scPkg` avec `..`/`/` ne peut donc jamais atteindre `iconFile()`. Conclusion confirmée par du code, pas seulement par lecture. |
| 9 | 🟢 ui | ✅ Confirmé, recalibrage 🔴→🟢 bien fondé | `(work)` codé en dur | `AppListScreen.kt:339` exact. 🔴 original clairement sur-évalué (rien n'est cassé) ; 🟢 correct selon la taxonomie (cosmétique). |
| 10 | 🟢 inputs | ✅ Confirmé | Icônes/pins de raccourcis non libérés à l'import | `LauncherViewModel.kt:392,426` exacts : seul `widgetHost.deleteAppWidgetId` est appelé, `releaseResources` (qui gère `shortcuts.deleteIcon`/`syncPins`, définie ligne 225) n'est appelée nulle part dans `importLayout`/`importNova`. Confirmé par lecture complète de la fonction. |
| 11 | 🟢 inputs | ✅ Confirmé | `appfilter.xml` sans borne | `IconPack.kt:53-61` exact, boucle `while (parser.next() != END_DOCUMENT)` sans compteur. |
| 12 | 🟢 ui | ✅ Confirmé | Écran pin toujours sombre | `PinItemActivity.kt:82` exact (`light = false` en dur), alors que `MainActivity.kt` résout le thème depuis les réglages. |
| 13 | 🟢 ui | ✅ Confirmé | `SettingsButton` à 40dp | Fonction à `AppListScreen.kt:403` (audit cite 402-412 ; décalage d'une ligne négligeable), `Box(Modifier.size(40.dp))` confirmé. |
| 14 | 🟢 ui | ✅ Confirmé | Tuile vide pendant chargement icône | `TileView.kt:306-311` exact, `produceState` retourne `null` sans placeholder. |
| 15 | 🟢 auth | ✅ Confirmé | `allowBackup` sans exclusion | `AndroidManifest.xml:42` exact. Fichiers cités vérifiés : `start_background.jpg` (`LauncherViewModel.kt:106`) et `shortcut_icons/` (`Shortcuts.kt:31`), tous deux confirmés mot pour mot. |
| 16 | 🟢 performance | ✅ Confirmé | Appels `PackageManager` synchrones dans `WidgetPicker` | `Widgets.kt:83-93` exact : `remember(info) { info.loadLabel(...) }`, `loadIcon`, `getApplicationInfo` tous synchrones dans une `LazyColumn`. |
| 17 | 🟢 tests | ✅ Confirmé | `StartController`/`computeGeometry` non testés | `StartController.kt:29-38` (`computeGeometry`, fonction pure sur types de valeur Compose) et `81-192` (classe `StartController`, se termine exactement ligne 192/193) — bornes exactes. |
| 18 | 🟢 tests | ✅ Confirmé | `FolderGridTest.kt` mal rangé | Confirmé à `app/src/test/java/com/tilelauncher/FolderGridTest.kt`, hors de `.../data/`. |
| 19 | 🟢 code-quality | ✅ Confirmé | `StartScreen` ≈355 lignes | `StartScreen.kt:166-520` exact (prochaine fonction `StartTile` commence ligne 522) ; 520-166=354 lignes, cohérent. |
| 20 | 🟢 code-quality | ✅ Confirmé | `LauncherRoot` ≈280 lignes | `MainActivity.kt:207-488` exact, la fonction va jusqu'à la fin du fichier (488 lignes) ; 488-207=281, cohérent. |
| 21 | 🟢 code-quality | ✅ Confirmé, nuance sur le fix | Logique « launcher par défaut » dupliquée | `MainActivity.kt:152-158` et `SettingsScreen.kt:219-241` confirmés, avec la différence exacte décrite (`FLAG_ACTIVITY_NEW_TASK` présent uniquement côté `SettingsScreen.kt:230`). Le correctif ("factoriser dans une seule fonction") doit conserver ce flag — l'omettre en unifiant naïvement sur la version `MainActivity` pourrait faire planter `startActivity` si jamais appelé hors contexte d'Activity (`FLAG_ACTIVITY_NEW_TASK` requis hors Activity). Risque faible (les deux call sites partent d'un contexte Activity/Compose) mais non mentionné dans le fix proposé. |
| 22 | 🟢 architecture | ✅ Confirmé | `novaTiles`/`novaKey` dans le ViewModel | `LauncherViewModel.kt:440-462` exact ; `NovaImport.kt:16` documente bien « Fonction pure, sans classe Android, pour être testée en unit », confirmant l'incohérence relevée. |
| 23 | 🟢 architecture | ✅ Confirmé | `MetroButton` défini hors de son package logique | `SettingsScreen.kt:314` exact ; usage cross-package confirmé à `PinItemActivity.kt:44,156-157` et `WelcomeScreen.kt:46,48`. |
| 24 | 🟢 dependencies | ✅ Confirmé | Pas de version catalog | Absence confirmée de `gradle/libs.versions.toml` et `app/libs.versions.toml` ; 6 dépendances en littéraux dans `app/build.gradle.kts`. |
| Rejeté | — | ✅ Confirmé bien rejeté | `REQUEST_DELETE_PACKAGES` inutilisée | `AppRepository.kt:97` utilise `Intent.ACTION_DELETE`, `targetSdk = 36` (`app/build.gradle.kts:19`, ≥28). Recherche web : la documentation du framework Android confirme qu'une app ciblant API 28+ doit déclarer cette permission pour `ACTION_UNINSTALL_PACKAGE`/`PackageInstaller#uninstall` ; la source citée par l'audit (CommonsWare) et une source communautaire indépendante confirment que `ACTION_DELETE` suit le même chemin. La retirer casserait bien la désinstallation. Rejet confirmé. |

## Recalibrages — vérification

| Finding | Avant → Après | Verdict sur le recalibrage |
|---|---|---|
| #9 `(work)` | 🔴→🟢 | ✅ Bien fondé : rien n'est cassé, cosmétique pur. |
| #2 flèche | 🟠→🟡 | ✅ Bien fondé : `HorizontalPager` comme chemin alternatif vérifié dans le code (`MainActivity.kt:399-404`). |
| #4 `MetroButton` | 🟠→🟡 | ✅ Bien fondé : confort tactile, aucun lien sécurité/corruption. |
| #5 contraste | 🟠→🟡 | ✅ Bien fondé, et le choix volontaire du seuil 2,5 est confirmé par `git show 756daa8` (ajouté le jour même). Seul bémol : les chiffres de contraste cités dans ui.md ne sont pas tous exactement reproductibles (voir finding #5 ci-dessus). |
| #3 résolution non testée | 🟠→🟡 | ⚠️ Sévérité finale défendable, **mais justification fausse** : "aucun bug constaté" contredit `git show f24db9f`, qui modifie `hiddenIds` pour corriger un vrai bug le jour même — et contredit le propre texte de tests.md ("déjà prouvée source de régression"). À corriger dans le rapport. |

## Faux positifs

Aucun — les 24 findings et le rejet existent bien tels que décrits.

## Correctifs risqués (au-delà de la sévérité)

1. **#2 (AllAppsArrow)** : le fix tel que rédigé ne mentionne pas `Dock.kt:138`, qui écrase la taille par défaut (`minOf(cell, 44.dp)`). Sans toucher ce second site, agrandir `AllAppsArrow` à 48dp par défaut n'a aucun effet visible. Risque de régression quasi nul si `cell` > 48dp (cas normal), mais le fix est incomplet tel que décrit.
2. **#21 (factoriser le launcher par défaut)** : la différence de flag (`FLAG_ACTIVITY_NEW_TASK` présent côté réglages, absent côté `MainActivity`) doit être conservée (toujours l'ajouter) dans la fonction unifiée, sous peine de crash potentiel si jamais appelée hors contexte d'Activity. Non mentionné dans le fix proposé, risque faible dans l'état actuel du code.
3. Aucun autre correctif proposé n'a révélé de risque de casse après traçage des appelants (#10, #16, #23 notamment sont des refactors additifs sans effet de bord identifié).

## Top 3

1. **#3 — incohérence interne de l'audit sur le recalibrage** : la justification "aucun bug constaté" est factuellement fausse (contredite par `git show f24db9f` et par tests.md lui-même) ; la logique non testée visée (`resolve`/`hiddenIds`/`shown`) a bien causé une régression le jour même de l'audit. Le plus impactant à corriger dans le rapport, même si la sévérité finale (🟡) reste correcte.
2. **#8 — `scPkg` non validé, non-exploitabilité confirmée par traçage de code** (pas seulement par lecture) : tous les appelants de `loadIcon`/`deleteIcon` passent par le filtre `resolve()`/`unpin()`, qui ne peut jamais recevoir un `scPkg` falsifié non installé. Finding fiable, correctement classé LOW/XS.
3. **#1 — image OOM sur API<28** : écart réel et bien localisé (`LauncherViewModel.kt:342-351`), fix clair et peu risqué (reprendre la logique de sous-échantillonnage déjà présente dans la branche `ImageDecoder`).
