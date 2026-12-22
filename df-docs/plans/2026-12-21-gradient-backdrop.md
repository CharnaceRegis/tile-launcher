---
assignee: CharnaceRegis
created: 2026-12-21
sensible: non
status: pending
feature: gradient-backdrop
spec: —
adr: —
chantier: —
---

# Dégradé à deux couleurs à travers les tuiles

## Objectif

Une option du fond de l'accueil remplace la photo par un dégradé entre deux couleurs au choix, vertical ou horizontal. Un seul dégradé à l'échelle de l'écran, vu à travers les tuiles (grille, dossier ouvert, dock) comme la photo l'est déjà : chaque tuile en montre sa portion. Remplace le plan plasma (abandonné).

Branche : `feat/gradient-backdrop`, partant de `feat/tile-color-icon` (rien n'est mergé).

## Surface d'edition

| Fichier | Raison |
|---------|--------|
| `data/Settings.kt` | Réglages `gradient: Boolean`, `gradientFrom: Int`, `gradientTo: Int`, `gradientVertical: Boolean` : préférences, `toJson`/`fromJson` |
| `ui/tile/TileView.kt` | `Backdrop` devient une interface scellée : `Image` (existant) ou `Gradient(from, to, vertical, extent)` ; `drawTileBackground` dessine la portion de dégradé de la tuile ; fonction pure `gradientSpan(pos, extent, vertical)` qui donne les extrémités du pinceau en coordonnées de la tuile |
| `ui/start/StartScreen.kt` | Construction du backdrop (l. 227) : dégradé, photo ou rien |
| `ui/start/Dock.kt` | Type `Backdrop` inchangé de nom : à confirmer à la compilation, rien d'autre attendu |
| `LauncherViewModel.kt` | `setBackground` coupe le dégradé : choisir une photo, c'est vouloir la photo |
| `ui/settings/SettingsScreen.kt` | Section fond de l'onglet start : bascule « dégradé », deux rangées de pastilles (début, fin) tirées de `Accents.all`, choix vertical / horizontal ; pastilles extraites de `ThemePage` en un composable réutilisé |
| `res/values/strings.xml`, `res/values-fr/strings.xml` | Libellés |
| `app/src/test/.../data/SettingsTest.kt` (à créer) | Sauvegarde du dégradé |
| `app/src/test/.../ui/tile/GradientTest.kt` (à créer) | `gradientSpan` |

## Hors-scope

- Plus de deux couleurs, angle libre, couleur hors palette.
- Animation du dégradé.
- Dégradé propre à chaque tuile (option écartée par l'utilisateur).
- Dégradé sur la liste d'applis ou les réglages.

## Phases

### Phase 1 : dégradé à l'écran

**Fichiers** : tous ceux de la surface.

**Quoi** :
- Priorité : dégradé actif → dégradé ; sinon photo si `backgroundVersion != 0` ; sinon couleur d'accent. Le fichier photo n'est pas supprimé quand le dégradé est activé.
- Le dégradé est fixé à l'écran (coordonnées fenêtre), pas au contenu : en défilant, une tuile change de teinte. Vertical : couleur de début en haut de l'écran, de fin en bas ; horizontal : de gauche à droite. `extent` = hauteur ou largeur de la fenêtre.
- `drawTileBackground` : `drawRect(Brush.linearGradient(from, to, start, end))`, avec `start`/`end` = `gradientSpan(positionInWindow, extent, vertical)` (soit `-pos` et `-pos + extent` sur l'axe choisi). Pas de voile noir : les couleurs de la palette sont déjà des couleurs de tuile.
- Une tuile à couleur propre garde sa couleur (comme avec la photo, `shownBackdrop`).
- Valeurs par défaut : début cyan (`0xFF1BA1E2`), fin violet (`0xFFAA00FF`), vertical. Constantes fixes dans `LauncherSettings` : plus simple que « accent + suivante », qui dépendrait de l'accent au premier affichage.
- Le dégradé voyage dans la sauvegarde (clés `gradient`, `gradientFrom`, `gradientTo`, `gradientVertical`) ; une sauvegarde sans ces clés garde les valeurs actuelles.

**Acceptance criteria** :
- [x] `gradientSpan` : vertical, une tuile en y=500 d'un écran de 2000 px a son pinceau de -500 à 1500 sur y, x constant ; horizontal, idem sur x → unit : `GradientTest.kt` (à créer)
- [x] `toJson`/`fromJson` portent les quatre clés ; une sauvegarde sans elles garde la valeur de base → unit : `SettingsTest.kt` (à créer)
- [x] Dégradé vertical actif : les tuiles du haut ont la couleur de début, celles du bas (dock compris) celle de fin, en continu d'une tuile à l'autre ; le noir entre les tuiles reste noir → rendu : capture émulateur API 37, pixels lus en haut et en bas
- [x] Horizontal : la colonne de gauche a la couleur de début, celle de droite celle de fin → rendu
- [x] Dossier ouvert : ses tuiles montrent le dégradé → rendu
- [ ] Une tuile à couleur propre garde sa couleur → rendu
- [ ] Choisir une photo coupe le dégradé ; couper le dégradé réaffiche la photo existante → rendu
- [ ] Le toggle parallaxe est masqué quand le dégradé est actif → rendu
- [ ] Défilement fluide, dégradé actif → rendu : `dumpsys gfxinfo` sous 10 % d'images lentes

**Done quand** : `./gradlew testDebugUnitTest lintDebug assembleDebug` vert, rendu vérifié, APK copié sur le téléphone s'il est branché, commit sur `feat/gradient-backdrop`.

### Phase 2 : nuées

Retour utilisateur (2026-12-22) : le dégradé horizontal se voit moins (3 colonnes contre ~7 rangées), et un dégradé moins uniforme serait plus vivant. Choix : « nuées », taches floues fixes, sans animation.

**Fichiers** : `data/Settings.kt`, `ui/tile/TileView.kt`, `ui/start/StartScreen.kt`, `ui/settings/SettingsScreen.kt`, les deux `strings.xml`, `GradientTest.kt`, `SettingsTest.kt`.

**Quoi** :
- `gradientVertical: Boolean` devient `gradientStyle: GradientStyle` (`VERTICAL`, `HORIZONTAL`, `CLOUDS`), stocké par son nom ; `gradientSeed: Int` (défaut 0). Rien n'est publié : pas de reprise de l'ancienne clé, une valeur inconnue retombe sur `VERTICAL`.
- Fonction pure `cloudLayout(seed): List<Cloud>` (`kotlin.random.Random(seed)`) : 5 taches, centre en fraction de l'écran (0..1 sur x et y), rayon entre 0,45 et 0,8 × la largeur, couleur alternée fin / début en commençant par fin.
- `Backdrop.Gradient(from, to, style, width, height, clouds)` : linéaire comme en phase 1 ; nuées = fond uni couleur de début, puis chaque tache en `Brush.radialGradient(couleur → transparent)` décalée de `-pos`, fixée à l'écran comme le linéaire. `clouds` calculé une fois dans `StartScreen` (`remember(seed)`), pas par tuile.
- Réglages : trois `Choice` (de haut en bas, de gauche à droite, nuées) ; en nuées, un bouton « autre disposition » tire un nouveau `gradientSeed`.

**Acceptance criteria** :
- [x] `cloudLayout` : même graine → même disposition ; graines différentes → dispositions différentes ; les deux couleurs présentes ; centres dans 0..1 → unit : `GradientTest.kt`
- [x] `gradientStyle` et `gradientSeed` font l'aller-retour JSON ; un nom inconnu donne `VERTICAL` → unit : `SettingsTest.kt`
- [x] Nuées actives : les tuiles montrent des zones de chaque couleur, continues d'une tuile à l'autre, dock et dossier compris → rendu : capture émulateur
- [x] « Autre disposition » change le placement des taches → rendu : deux captures
- [ ] Défilement fluide en nuées → rendu : `dumpsys gfxinfo` sous 10 % d'images lentes

Constaté à l'implémentation (2026-12-22) :
- Une tache par bande horizontale (`y = (i + aléa) / 5`), pour qu'un tirage ne les entasse pas.
- Les nuées sont peintes une fois dans une image au 1/8 puis découpées par chaque tuile : 5 dégradés radiaux par tuile donnaient 200 ms médians au défilement, contre 109 ms avec l'image (113 ms en linéaire, 81 ms sans dégradé).
- Correctif : une tuile qui se déplace sans être redessinée (retour des réglages via le pager) gardait l'ancienne portion du fond. Sa position est maintenant un état observé ; la photo en profite aussi.
- Fluidité non tranchée : l'émulateur sans GPU dépasse 96 % d'images lentes même sans dégradé. À juger sur téléphone.

**Done quand** : `./gradlew testDebugUnitTest lintDebug assembleDebug` vert, rendu vérifié, APK copié sur le téléphone s'il est branché, commit proposé.

## Wireframes

```
 Accueil, dégradé vertical       Réglages › start › fond
┌──────────────────────┐      ┌──────────────────────────┐
│ ▓▓▓▓▓ ▓▓▓▓▓ ▓▓▓▓▓    │ cyan │ start background         │
│ ▓▓▓▓▓ ▓▓▓▓▓ ▓▓▓▓▓    │      │ [choisir] [retirer]      │
│ ▒▒▒▒▒ ▒▒▒▒▒ ▒▒▒▒▒    │      │ [x] dégradé              │
│       (vides noirs)  │      │  début [■][■][■][■][■]…  │
│ ░░░░░ ░░░░░ ░░░░░    │      │  fin   [■][■][■][■][■]…  │
│[░][░][░][░][░](→)    │ violet│ (•) vertical ( ) horiz. │
└──────────────────────┘      └──────────────────────────┘
```

## Risques et points d'attention

- Coût nul au repos : un pinceau linéaire par tuile, redessiné seulement au défilement, comme la photo.
- Le flou du dock rejoue la couche de la grille : il suit le dégradé sans code en plus.
- Le tourniquet (rotation 3D) passe par `drawTileBackground` : même décalage par `positionInWindow` que la photo.

## Angles morts

- 🟡 `UX degrade` — Libellés et glyphes restent blancs sur le dégradé, comme sur la photo. Avec une couleur claire (citron, jaune), le blanc se lit mal. **On calcule l'encre noire/blanche d'après la couleur la plus claire des deux, ou on garde le blanc ?**

## Decisions

- **Tout l'écran, deux couleurs de la palette, sens au choix**. *Pourquoi* : choix de l'utilisateur (2026-12-21).
- **Fixé à l'écran, pas au contenu**. *Pourquoi* : le dégradé reste lisible d'un coup d'œil (haut = début, bas = fin) quelle que soit la longueur de la grille ; une grille longue étirerait sinon le dégradé au point de le rendre invisible.
- **Dégradé et photo exclusifs, dégradé prioritaire, photo conservée**. *Pourquoi* : un seul fond à la fois ; essayer le dégradé ne fait pas perdre la photo recadrée.
- **Palette d'accents existante**. *Pourquoi* : déjà là (`Accents.all`), cohérente avec le thème ; un sélecteur libre serait du code en plus pour peu de gain.
- **Dans la sauvegarde**. *Pourquoi* : réglage de thème, comme l'accent.
- **Nuées fixes, graine tirable**. *Pourquoi* : choix de l'utilisateur (2026-12-22) ; fixe = aucun coût au repos, la graine garde la disposition d'un lancement à l'autre et dans la sauvegarde.
- **Un `GradientStyle` plutôt qu'un second booléen**. *Pourquoi* : vertical / horizontal / nuées s'excluent ; deux booléens laisseraient un état « nuées + horizontal » sans sens.
