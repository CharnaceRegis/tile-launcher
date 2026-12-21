---
assignee: CharnaceRegis
created: 2026-12-21
sensible: non
status: implemented
feature: tile-color-icon
spec: —
adr: —
chantier: —
---

# Couleur par tuile et icône par appli

## Objectif

Depuis le mode édition, donner une couleur à une tuile, et remplacer l'icône d'une appli par une image du téléphone, avec retour possible à l'icône d'origine.

Branche : `feat/tile-color-icon`, partant de `feat/folder-child-size` (rien n'est mergé). Passe avant le plasma.

## Surface d'edition

| Fichier | Raison |
|---------|--------|
| `data/Models.kt` | `Tile.color: Int?` ; null = couleur d'accent |
| `data/LayoutStore.kt` | Clé `color` dans `encode` / `decode` |
| `data/LayoutOps.kt` | Changement de couleur d'une tuile, en fonction pure |
| `data/IconLoader.kt` | Icône choisie lue avant le pack ; écriture et suppression |
| `ui/theme/Theme.kt` | `inkOn(color)` : blanc ou noir, le plus contrasté |
| `ui/tile/TileView.kt` | Encre du nom et du glyphe en paramètre au lieu de `OnTile` en dur ; dossiers compris |
| `ui/start/StartChrome.kt` | Bouton pinceau (`EditGlyph.STYLE`) et menu `StylePicker` |
| `ui/start/StartScreen.kt` | Bouton en haut à gauche ; couleur dans `TileFrame` ; entrée du menu dans un dossier ouvert |
| `LauncherViewModel.kt` | `setTileColor`, `setAppIcon(uri)`, `clearAppIcon` |
| `MainActivity.kt` | Sélecteur d'image de l'icône, branchement des actions |
| `res/values/strings.xml`, `res/values-fr/strings.xml` | Libellés |
| `app/src/test/.../data/LayoutStoreTest.kt`, `LayoutOpsTest.kt` | Tests de la couleur |
| `app/src/test/.../ui/theme/InkTest.kt` (à créer) | Test de `inkOn` |

## Hors-scope

- Couleur libre (roue, code hexadécimal) : les 20 couleurs du thème seulement.
- Couleur du pictogramme au choix (option B écartée par l'utilisateur).
- Couleur des tuiles du dock : le dock enregistre des applis, pas des tuiles. L'icône choisie y apparaît bien.
- Icône piochée dans un pack ; icône d'un dossier, d'un raccourci ou d'un widget.
- Images des icônes dans le fichier de sauvegarde.

## Phases

### Phase 1 : couleur par tuile

**Quoi** :
- Bouton pinceau en haut à gauche de la tuile sélectionnée (appli, dossier, raccourci ; pas les widgets). Il ouvre « par défaut » et les 20 couleurs de `Accents.all`.
- Pour une appli dans un dossier ouvert : entrée « Personnaliser » dans le menu d'appui long existant, même sélecteur.
- Tuile colorée : fond opaque, sans la photo. Nom et glyphe monochrome à l'encre `inkOn` ; une icône en couleurs n'est pas teintée. Tuile sans couleur : rendu inchangé.

**Acceptance criteria** :
- [x] `encode` puis `decode` conservent la couleur ; une disposition sans la clé donne null → unit : `LayoutStoreTest.kt`
- [x] Changer la couleur ne touche que la tuile visée ; « par défaut » remet null → unit : `LayoutOpsTest.kt`
- [x] `inkOn` rend blanc sur cobalt, noir sur lime, et toujours l'encre la plus contrastée sur les 20 couleurs → unit : `InkTest.kt`
- [x] Une appli, un dossier et une appli de dossier prennent leur couleur et la gardent après redémarrage du launcher → rendu
- [x] Avec une photo de fond, la tuile colorée est opaque et les autres montrent toujours la photo → rendu
- [x] Un widget sélectionné n'a pas le bouton → rendu

### Phase 2 : icône par appli

**Quoi** :
- Même menu, pour une appli : « Changer l'icône… » ouvre le sélecteur d'images du système. « Icône d'origine » n'apparaît que si une icône a été choisie.
- L'image est réduite à la taille des icônes, proportions et transparence gardées, puis écrite en PNG dans le stockage privé, un fichier par appli et par profil.
- Ordre de `IconLoader` : icône choisie, pack, glyphe, icône couleur. Accueil, dossiers, dock et liste d'applis passent tous par lui.
- Image illisible : message existant (`toast_bad_picture`), icône actuelle gardée.

**Acceptance criteria** :
- [x] L'icône choisie apparaît sur l'accueil, dans un dossier, dans le dock et dans la liste d'applis, et reste après redémarrage → rendu
- [x] « Icône d'origine » rend l'icône de base partout et disparaît du menu → rendu
- [x] Un PNG transparent non carré n'est ni déformé ni posé sur un fond → rendu
- [x] Un fichier image corrompu laisse l'icône actuelle et affiche le message → rendu
- [x] Supprimer l'image de la galerie ne change rien → rendu

**Done quand** (chaque phase) : `./gradlew testDebugUnitTest lintDebug` vert, rendu vérifié sur l'émulateur, commit.

## Angles morts

- 🟡 `donnees/etat` — L'icône choisie reste sur le disque après désinstallation de l'appli (quelques Ko) et revient si on la réinstalle. **Est-ce le comportement voulu ?**
- 🟡 `migration/compat` — Une sauvegarde restaurée sur un autre téléphone garde les couleurs mais pas les icônes. **Faudra-t-il les inclure un jour ?**

## Decisions

- **Encre automatique** (option A), **image du téléphone** (option 1), **retour à l'origine**. *Pourquoi* : choix de l'utilisateur (2026-12-21).
- **Couleur par tuile, icône par appli**. *Pourquoi* : la couleur organise l'accueil ; une appli qui change de tête d'un écran à l'autre serait déroutante.
- **Tuile colorée opaque**. *Pourquoi* : une couleur choisie doit se voir, photo ou plasma derrière.

## Retrospective

- Une couleur importée est toujours lue opaque : sinon un fichier pourrait rendre une tuile invisible.
- L'appli visée survit à la recréation de l'activité pendant que le sélecteur d'images est ouvert (vérifié en changeant la taille de police).
- Le critère du widget a été vérifié sur une tuile « widget indisponible », pas sur un vrai widget : même type de tuile, même code.
- Pas vus à l'écran : une icône choisie par-dessus un pack d'icônes (aucun pack sur l'émulateur), un raccourci coloré.
- Review : approve. Les cinq remarques sur le code sont corrigées dans 2a23ab5. La correction de la course entre chargement et changement d'icône est raisonnée : aucun test ne la reproduit.
