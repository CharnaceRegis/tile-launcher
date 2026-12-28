---
pilier: ui
date: 2026-12-22
---

# Audit : ui

Une chaîne i18n codée en dur passe en production sans détour par `strings.xml`, et plusieurs contrôles interactifs (bouton principal, flèche « toutes les applis », ancre de dossier d'icône) tombent sous les seuils tactile/contraste WCAG malgré une base globalement saine (parité fr/en complète, patterns d'accessibilité corrects sur la majorité des contrôles).

- **Date** : 2026-12-22
- **Scope** : tous les fichiers Compose/UI de `app/src/main/java/com/tilelauncher/` — `ui/applist/AppListScreen.kt`, `ui/settings/SettingsScreen.kt`, `ui/settings/WelcomeScreen.kt`, `ui/start/StartScreen.kt`, `ui/start/StartChrome.kt`, `ui/start/Dock.kt`, `ui/start/Turnstile.kt`, `ui/tile/TileView.kt`, `ui/tile/ShortcutMenu.kt`, `ui/theme/Theme.kt`, `MainActivity.kt`, `PinItemActivity.kt`, `widgets/Widgets.kt` (~2890 lignes de Compose) ; `app/src/main/res/values/strings.xml` et `values-fr/strings.xml` (parité des clés vérifiée)
- **Health** : fair
- **Findings** : 1 critical, 3 warning, 5 minor

## Findings

| Sev | Category | Location | Issue | Suggested fix | Effort |
|-----|----------|----------|-------|---------------|--------|
| 🔴 | i18n | `app/src/main/java/com/tilelauncher/ui/applist/AppListScreen.kt:339` | `Text(text = if (app.isWorkProfile) "${app.label} (work)" else app.label, ...)` : suffixe `"(work)"` codé en dur, jamais traduit, visible même en locale fr. Seule occurrence de `"(work)"` dans tout le module ; absent de `strings.xml` et `values-fr/strings.xml`. Le commit `1449ff4` (extraction des textes vers `strings.xml`) a manqué cette ligne. | Ajouter une ressource (`work_profile_suffix` ou équivalent) en EN/FR, l'injecter via `stringResource` avec un argument de format. | XS |
| 🟠 | Touch target | `app/src/main/java/com/tilelauncher/ui/settings/SettingsScreen.kt:313-325` (`MetroButton`) | Hauteur effective ≈36-40dp (texte 17sp + padding vertical 8dp), sous le minimum 48dp. Composant réutilisé pour des actions primaires : CTA d'onboarding (`WelcomeScreen.kt`), export/import et choix de fond (`SettingsScreen.kt`), confirmation pin/annuler (`PinItemActivity.kt`). | Ajouter `Modifier.heightIn(min = 48.dp)` ou augmenter le padding vertical. | S |
| 🟠 | A11y + touch target | `app/src/main/java/com/tilelauncher/ui/start/StartChrome.kt:207-226` (`AllAppsArrow`), appelé depuis `app/src/main/java/com/tilelauncher/ui/start/Dock.kt:138` | Aucun `semantics{contentDescription=...}` et aucun texte enfant : TalkBack n'annonce rien pour ce contrôle, qui est l'unique moyen d'ouvrir la liste complète des applis depuis l'accueil. Taille plafonnée à 44dp (`minOf(cell, 44.dp)`), sous 48dp. | Ajouter `semantics{contentDescription = stringResource(R.string.<nouvelle_clé>)}` (nouvelle ressource EN/FR) et porter la taille à ≥48dp. | S |
| 🟠 | Contraste | `app/src/main/java/com/tilelauncher/ui/theme/Theme.kt:73-76` (`accentInk`, seuil `MIN_WHITE_CONTRAST = 2.5f`) | Seuil sous les minimums WCAG AA (3:1 gros texte/icônes, 4.5:1 texte normal). Contraste calculé (luminance sRGB) pour plusieurs accents de `Accents.all` (lignes 26-47) : teal `0xFF00ABA9` ≈2.97:1, vert `0xFF60A917` ≈3.01:1, cyan `0xFF1BA1E2` ≈2.90:1 — tous sous ou à la limite du seuil AA pour texte normal, alors que le commentaire du code (lignes 70-72) ne cite que jaune/lime/ambre comme exceptions nécessitant l'encre noire. Impacte le libellé et l'icône des tuiles sur fond accent. | Remonter le seuil à 3.0 (icônes/gros texte) ou 4.5 (texte normal) et revérifier le choix d'encre sur les 20 accents. | M |
| 🟡 | A11y | `app/src/main/java/com/tilelauncher/ui/tile/ShortcutMenu.kt:56-69` (`PinGlyph`), utilisé comme `trailingIcon` lignes ~39-47 | Aucun `contentDescription`/`semantics` sur l'icône « épingler ce raccourci », pas de texte enfant pour le merge automatique. Zone cliquable de 36dp imbriquée dans un `DropdownMenuItem` lui-même cliquable (action « lancer »), sous 48dp. | Ajouter un `semantics{contentDescription=...}` dédié et agrandir à ≥48dp, ou sortir le pin d'un clic imbriqué. | S |
| 🟡 | Touch target | `app/src/main/java/com/tilelauncher/ui/start/StartChrome.kt:52,58-92` (`EditButton`, `EditButtonSize = 34.dp`) | Boutons d'édition de tuile (détacher/redimensionner/style/plus) à 34dp, bien sous 48dp, malgré un `contentDescription` correct via `semantics`. Workflow fréquent (mode édition). | Agrandir à ≥48dp (nécessite probablement de revoir la disposition aux coins de la tuile). | S |
| 🟢 | Touch target | `app/src/main/java/com/tilelauncher/ui/applist/AppListScreen.kt:402-412` (`SettingsButton`) | Bouton d'ouverture des réglages (icône engrenage) à 40dp, sous 48dp ; `contentDescription` correct. | Agrandir à ≥48dp ou ajouter du `hitSlop`. | XS |
| 🟢 | Thème | `app/src/main/java/com/tilelauncher/PinItemActivity.kt:82` | `MetroTheme(metroColors(Color(settings.accent), light = false))` fige le thème en sombre quel que soit le réglage utilisateur, contrairement à `MainActivity.kt` qui résout correctement `resolveLight(settings.theme)`. Un utilisateur en thème clair voit la feuille de confirmation « épingler à l'accueil » toujours sombre. | Résoudre `light` depuis `settings.theme` comme dans `MainActivity.kt`, au lieu du `false` codé en dur. | XS |
| 🟢 | État de chargement | `app/src/main/java/com/tilelauncher/ui/tile/TileView.kt:306-311` (`rememberTileIcon`) | Retourne `null` pendant le chargement asynchrone de l'icône, sans skeleton/placeholder : carré de tuile vide le temps du chargement (source locale/cache, donc bref en pratique). | Si le flash devient perceptible, afficher un placeholder neutre (fond uni) pendant que `icon == null`. | XS |

## Top actions

1. **Retirer le `"(work)"` codé en dur (🔴 i18n)** : seule chaîne utilisateur visible en prod qui échappe totalement à l'i18n malgré une extraction déjà faite ailleurs. Effort XS.
2. **Corriger le seuil de contraste `accentInk` (🟠 Contraste)** : au moins 3 accents du jeu de couleurs WP8 tombent sous les minimums WCAG pour le texte/icônes des tuiles. Effort M.
3. **Donner un label et un calibrage ≥48dp à `AllAppsArrow` (🟠 A11y + touch target)** : seul chemin pour ouvrir la liste des applis, actuellement muet pour TalkBack. Effort S.
4. **Relever `MetroButton` à ≥48dp (🟠 Touch target)** : composant d'action primaire réutilisé sur l'onboarding, les réglages et la confirmation de pin. Effort S.

## Findings reportés

Aucun audit ui antérieur trouvé dans `df-docs/audits/` : rien à reporter.

## Coverage

- **Scanned** : analyse statique uniquement (pas d'inspection runtime, pas d'URL/émulateur) ; lecture complète des 10 fichiers Compose listés dans Scope (~2890 lignes), de `MainActivity.kt` et `PinItemActivity.kt`, et de `widgets/Widgets.kt` ; lecture intégrale de `values/strings.xml` et `values-fr/strings.xml` (parité de clés confirmée, aucune traduction manquante) ; vérification par `grep -rn` de chaque usage de `contentDescription`/`semantics` et de chaque chaîne littérale hors `stringResource` dans `ui/`, `widgets/` et la racine du module ; calcul manuel du ratio de contraste WCAG (luminance relative sRGB) pour les accents `Theme.kt` et pour les textes `subtle`/placeholder sur leurs fonds respectifs.
- **Skipped** : build, tests, `adb`, toute inspection runtime/emulateur (hors périmètre de cet audit statique) ; lecture du dossier de signature hors dépôt (données personnelles, exclue par consigne). Non signalés par choix explicite du propriétaire : orientation portrait verrouillée, dossiers sans nom affichés sans titre (confirmé par le commentaire `StartScreen.kt` : « Sans nom, pas de titre : on nomme alors le dossier par son menu »), absence d'ombre sur la tuile du dock qui « saute » (confirmé dans `Turnstile.kt` : `hopOut`/`hopIn` n'animent que `alpha`/`scale`/`liftFraction`, aucune ombre). Contraste de `SearchBox` (`AppListScreen.kt`, placeholder 18sp sur fond `0xFFCCCCCC`/`0xFFE5E5E5`) calculé à ≈3.57:1 : sous le seuil texte normal mais au-dessus du seuil gros texte à cette taille, jugé limite-passant, non retenu comme finding séparé. `AccentSwatches` (`SettingsScreen.kt`) et `StylePicker`/`SizePicker` (`StartChrome.kt`) vérifiés conformes (texte enfant ou `semantics` explicite, cibles ≥48dp) — pas de finding.
