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
