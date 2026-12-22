---
assignee: CharnaceRegis
created: 2026-12-22
sensible: non
status: implemented
feature: audit-fixes
spec: —
adr: —
chantier: —
---

# Corriger les findings prioritaires de l'audit complet

## Objectif

Le choix d'une grande image fonctionne avant Android 9, la règle de visibilité
des tuiles est testée, la flèche « toutes les applis » est nommée pour
TalkBack et le bouton Metro vit hors de l'écran des réglages.

Source : `df-docs/audits/2026-12-22-audit-full/synthesis.md` (top 5 + #23),
confirmé par `df-docs/audits/2026-12-22-contre-audit-full.md`.

## Surface d'edition

`P` = `app/src/main/java/com/tilelauncher`

| Fichier | Raison |
|---------|--------|
| `P/LauncherViewModel.kt` | `decode` (branche avant Android 9) ; `hiddenIds`, `resolve`, `shown` |
| `P/data/ImageSampling.kt` (à créer) | Calcul du taux de sous-échantillonnage |
| `app/src/test/java/com/tilelauncher/data/ImageSamplingTest.kt` (à créer) | Preuve du calcul |
| `P/data/Visibility.kt` (à créer) | Règle « quelles tuiles sont visibles », pure |
| `app/src/test/java/com/tilelauncher/data/VisibilityTest.kt` (à créer) | Preuve de la règle |
| `P/ui/start/StartChrome.kt` | Description de la flèche |
| `app/src/main/res/values/strings.xml`, `values-fr/strings.xml` | Libellé de la flèche |
| `P/ui/MetroButton.kt` (à créer) | Nouvel emplacement du bouton |
| `P/ui/settings/SettingsScreen.kt`, `P/ui/settings/WelcomeScreen.kt`, `P/PinItemActivity.kt` | Retrait et imports |

## Hors-scope

- Seuil de contraste : reste à 2,5 (voir Decisions).
- Findings #6 à #10, #21 et les autres mineurs de l'audit.
- Orientation EXIF avant Android 9 (voir Angles morts).

## Phases

### Phase 1 : grandes images avant Android 9

**Fichiers** : `LauncherViewModel.kt`, `ImageSampling.kt`, `ImageSamplingTest.kt`

**Quoi** : une fonction pure `sampleSize(longest, targetMax)` sert aux deux
branches de `decode`. Avant Android 9 : une première lecture
`inJustDecodeBounds`, puis une lecture avec `inSampleSize`. Le fond et les
icônes personnalisées passent tous deux par `decode`.

**Acceptance criteria** :
- [x] Image plus petite que deux fois la cible : taux 1 → unit : `ImageSamplingTest.kt`
- [x] Image très grande : taux = `longest / (targetMax * 2)` ; cible nulle ou négative sans division par zéro → unit : `ImageSamplingTest.kt`
- [x] Sur Android 9 et plus, choisir un fond et une icône marche comme avant → rendu
- [ ] Sur Android 8, une image d'au moins 8000 px de côté est acceptée → manuel : aucune image système API 26 installée (seule `android-37.0`)

**Done quand** : tests et lint verts.

### Phase 2 : visibilité des tuiles testée

**Fichiers** : `LauncherViewModel.kt`, `Visibility.kt`, `VisibilityTest.kt`

**Quoi** : sortir la règle dans `hiddenIds(tiles, present: (Tile) -> Boolean)`
et `shown(tiles, hidden)`. Le ViewModel fournit `present` (appli dans
`byKey`, ou paquet du raccourci installé) ; `resolve` écarte les tuiles
cachées au lieu de redéfinir la règle. Comportement inchangé.

**Acceptance criteria** :
- [x] Appli absente : tuile cachée ; appli présente : visible → unit : `VisibilityTest.kt`
- [x] Dossier sans aucun enfant présent : caché ; avec un présent : visible → unit : `VisibilityTest.kt`
- [x] Enfants absents comptés dans les cachés, donc hors de la taille du dossier (bug `f24db9f`) → unit : `VisibilityTest.kt`
- [x] Widget sans `widgetId` et raccourci sans référence : cachés → unit : `VisibilityTest.kt`
- [x] L'accueil montre les mêmes tuiles qu'avant, dont les dossiers → rendu

**Done quand** : tests verts.

### Phase 3 : flèche et bouton Metro

**Fichiers** : `StartChrome.kt`, `strings.xml` (deux langues),
`MetroButton.kt`, `SettingsScreen.kt`, `WelcomeScreen.kt`, `PinItemActivity.kt`

**Quoi** : donner à la flèche un libellé « Toutes les applis » ; déplacer
`MetroButton` dans `ui/` ; son texte plein prend `accentInk(accent)` au lieu
du blanc fixe. Aucune taille ne change.

**Acceptance criteria** :
- [x] L'arbre d'accessibilité montre le libellé de la flèche (accueil et dock), en français et en anglais → rendu
- [x] Un toucher juste hors du cercle de la flèche (zone de 48 dp) ouvre la liste, accueil et dock ; idem 2 px au-dessus d'un bouton Metro → rendu
- [x] `MetroButton` n'est plus défini dans `SettingsScreen.kt` ; la compilation passe → unit : `./gradlew testDebugUnitTest`
- [x] Bouton plein avec accent jaune, lime ou ambre : texte noir ; avec cobalt : blanc → rendu

**Done quand** : `./gradlew testDebugUnitTest lintDebug assembleRelease` sort en 0.

## Risques et points d'attention

- Zone tactile : Compose étend déjà les petits éléments cliquables à 48 dp.
  Si le critère « toucher hors du cercle » échoue, agrandir la zone (la
  cellule du dock borne la flèche).
- `inSampleSize` est arrondi à la puissance de 2 inférieure : l'image décodée
  peut rester jusqu'à 4 fois la cible. Acceptable, elle est recadrée ensuite.
- `runCatching` attrape aussi `OutOfMemoryError` : aujourd'hui, l'échec sur
  Android 8 donne probablement le message « image illisible » plutôt qu'un
  plantage. Non reproduit.

## Angles morts

| Categorie | Severite | Question |
|-----------|----------|----------|
| `UX degrade` | 🟡 | Avant Android 9, `BitmapFactory` ignore l'orientation EXIF : une photo prise en portrait peut sortir couchée ; faut-il le traiter dans un autre plan ? |
| `migration/compat` | 🟠 | Veux-tu télécharger une image système API 26 (plus de 500 Mo) pour prouver la phase 1 sur Android 8 ? |

## Decisions

- **Contraste** : seuil 2,5 conservé, finding #5 clos sans code. *Pourquoi* :
  choix de l'utilisateur, le blanc fait le style Windows Phone ; teal, cyan,
  vert et orange sont entre 2,84 et 2,98.
- **Tailles (#2, #4)** : pas d'agrandissement, sauf échec du toucher au rendu.
  *Pourquoi* : Compose étend la zone tactile à 48 dp par défaut.
- **Texte du bouton plein** : `accentInk`. *Pourquoi* : le blanc fixe sur jaune
  (1,68:1) contredit la règle déjà appliquée aux tuiles.
- **Visibilité par prédicat** : *Pourquoi* : `ComponentName` n'existe pas en
  test unitaire, et aucune dépendance de test à ajouter.
- **Branche** : `feat/audit-fixes`, partant de `feat/folder-grid`. *Pourquoi* :
  le code audité n'est pas dans `main`.

## Retrospective

### Divergences vs plan
- La flèche a demandé un cliquable de 48 dp réels : la zone étendue de Compose perd face à la grille qui passe dessous. Le risque « zone tactile » du plan s'est réalisé.

### Découvertes
- La cellule du dock est sous 48 dp en dessous de 396 dp de large : `requiredSize` (trouvé par l'assert, reproduit à 360 dp).
- Critère Android 8 non coché : aucune image système API 26. L'ancien chemin a seulement été forcé sur API 37 (image 8000×6000 acceptée comme fond).
- « change icon » : appui long sur une tuile d'appli, puis « customize » (pas depuis le dock ni la liste des applis).
