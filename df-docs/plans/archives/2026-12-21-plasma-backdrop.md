---
assignee: CharnaceRegis
created: 2026-12-21
sensible: non
status: abandoned
feature: plasma-backdrop
spec: —
adr: —
chantier: —
---

# Plasma animé à travers les tuiles

> Abandonné le 2026-12-21 : l'utilisateur préfère un dégradé fixe à deux couleurs, voir `df-docs/plans/2026-12-21-gradient-backdrop.md`.

## Objectif

Une option du fond de l'accueil remplace la photo par un plasma animé, en teintes de la couleur d'accent, visible à travers toutes les tuiles (grille, dossiers, dock) comme la photo l'est déjà. Un seul plasma continu à l'échelle de l'écran : chaque tuile en montre sa portion.

Branche : `feat/plasma-backdrop`, partant de `feat/dock` (rien n'est mergé).

## Surface d'edition

| Fichier | Raison |
|---------|--------|
| `data/Settings.kt` | Réglage `plasma: Boolean` : préférences, `toJson`/`fromJson` ; fonction pure `backdropKind(settings, sdk)` qui tranche aucun / photo / plasma |
| `ui/tile/Plasma.kt` (nouveau) | Shader AGSL (`RuntimeShader`), horloge d'animation lue au dessin, `rememberPlasmaBackdrop(accent)` |
| `ui/tile/TileView.kt` | `Backdrop` devient une interface scellée : `Image` (existant) ou `Plasma` ; `drawTileBackground` dessine le shader décalé de la position de la tuile dans la fenêtre |
| `ui/start/StartScreen.kt` | Construction du backdrop (l.218) selon `backdropKind` |
| `LauncherViewModel.kt` | `setBackground` coupe le plasma : choisir une photo, c'est vouloir la photo |
| `ui/settings/SettingsScreen.kt` | Bascule « plasma » dans la section fond de l'onglet start, masquée sous API 33 |
| `res/values/strings.xml`, `res/values-fr/strings.xml` | Libellé et détail du réglage |
| `app/src/test/.../data/SettingsTest.kt` (à créer) | Tests unit de `backdropKind` et de la sauvegarde |
| `app/src/test/.../ui/tile/PlasmaTest.kt` (à créer) | Test unit de `plasmaRunning` (pause après 10 s) |

## Hors-scope

- Palette arc-en-ciel ou palette au choix (option B écartée par l'utilisateur ; ajout possible plus tard dans le même réglage).
- Plasma sous API 33 (pas de repli CPU).
- Réglage de vitesse ou d'intensité.
- Plasma sur la liste d'applis ou les écrans de réglages.

## Phases

### Phase 1 : plasma à l'écran

**Fichiers** : tous ceux de la surface.

**Quoi** :
- `backdropKind` : plasma si `plasma` et `sdk >= 33` ; sinon photo si `backgroundVersion != 0` ; sinon aucun. Le fichier photo n'est pas supprimé quand le plasma est activé : le couper rend la photo.
- Shader : somme de sinus sur les coordonnées fenêtre et le temps (plasma classique), valeur 0..1 projetée sur un dégradé à trois couleurs : accent assombri, accent, accent éclairci et décalé en teinte d'environ 30°. Les couleurs sont passées en uniforms, calculées une fois par changement d'accent.
- Horloge : un état flottant mis à jour par `withFrameNanos`, lu seulement dans `drawBehind` (pas de recomposition par image). Si les animations système sont coupées (`ValueAnimator.areAnimatorsEnabled()` faux), le plasma reste figé.
- Économie d'énergie, dans l'ordre de gain :
  1. **Figé après 10 s sans interaction** : un `pointerInput` en passe `Initial` sur la racine de l'accueil note le dernier toucher sans consommer l'événement ; toucher ou défiler relance. La règle vit dans une fonction pure `plasmaRunning(lastTouchMs, nowMs, animatorsEnabled)`. Plasma figé = zéro image dessinée, comme avec une photo.
  2. **30 images/s** : la boucle ne publie un nouveau temps que si 33 ms se sont écoulées ; sans changement d'état, Compose ne redessine rien, la moitié des images saute.
  3. **Temps cumulé, pas l'horloge murale** : à la reprise le plasma repart d'où il s'était figé, sans saut.
  4. **Shader minimal** : trois sinus, calcul en `half`, pas de boucle ni de texture.
  5. **Arrêt au cycle de vie** : la boucle tourne dans `repeatOnLifecycle(RESUMED)` ; appli au premier plan ou écran éteint = boucle coupée.
- Chaque tuile : `drawRect(brush = ShaderBrush)` avec une translation de `-positionInWindow` (même calcul que la photo), puis le voile noir de 15 % existant pour la lisibilité.
- Le parallaxe ne s'applique pas au plasma : le décalage de défilement est ajouté aux coordonnées, le plasma suit donc la grille comme la photo sans parallaxe.
- Le plasma voyage dans la sauvegarde (clé `plasma`), contrairement à la photo : c'est un réglage, pas un fichier de l'appareil. Une sauvegarde sans la clé garde la valeur actuelle.

**Acceptance criteria** :
- [ ] `backdropKind` : plasma l'emporte sur la photo en API ≥ 33 ; sous 33 la photo (ou rien) reste ; plasma coupé sans photo → aucun → unit : `SettingsTest.kt` (à créer)
- [ ] `toJson`/`fromJson` portent `plasma` ; une sauvegarde sans la clé garde la valeur de base → unit : `SettingsTest.kt`
- [ ] Plasma actif, les tuiles de la grille, d'un dossier ouvert et du dock montrent un plasma continu d'une tuile à l'autre, en teintes de l'accent ; le noir entre les tuiles reste noir → rendu : capture émulateur API 37
- [ ] Le plasma bouge : deux captures à 1 s d'écart diffèrent dans une tuile → rendu : comparaison de pixels
- [ ] Changer la couleur d'accent change les teintes du plasma → rendu
- [ ] Animations système coupées (`animator_duration_scale 0`) : le plasma est figé → rendu : deux captures identiques
- [ ] Choisir une photo coupe le plasma ; couper le plasma réaffiche la photo existante → rendu
- [ ] La bascule est absente des réglages sous API 33 → lecture : condition `SDK_INT` dans `SettingsScreen.kt` (pas d'émulateur API 26-32 installé)
- [ ] Défilement et lancement restent fluides, plasma actif → rendu : `dumpsys gfxinfo com.tilelauncher` sous 10 % d'images lentes sur l'émulateur ; manuel : ressenti sur le POCO, l'émulateur ne reflète pas le GPU réel
- [ ] Le launcher en arrière-plan ne dessine plus le plasma → rendu : `dumpsys gfxinfo` reset, appli au premier plan 5 s, nombre d'images rendues par le launcher ≈ 0
- [ ] `plasmaRunning` : animé avant 10 s, figé à 10 s et après, figé si animations coupées, relancé par un toucher → unit : `PlasmaTest.kt` (à créer)
- [ ] Accueil intouché : 20 s après le dernier toucher, `gfxinfo` reset puis 5 s → ≈ 0 image ; un swipe relance l'animation → rendu
- [ ] En animation, environ 30 images/s et non 60 → rendu : `gfxinfo` reset, 5 s sans toucher dans la fenêtre des 10 s, ~150 images

**Done quand** : `./gradlew testDebugUnitTest` et `lintDebug` verts, rendu vérifié, commit sur `feat/plasma-backdrop`.

## Wireframes

```
 Accueil, plasma actif         Réglages › start › fond
┌──────────────────────┐      ┌──────────────────────┐
│ ░▒▓██ ▓▓▒░  ░░▒▒▓    │      │ start background     │
│ ▒▓█▓▒ ▒░░▒  ▒▓██▓    │      │ [choisir] [retirer]  │
│ ▓█▓▒░ ░▒▓▓  ▓█▓▒░    │      │ [x] plasma           │
│       (vides noirs)  │      │     fond animé aux   │
│ ░▒▓▓ ▓██▓▒  ▒░░▒     │      │     couleurs d'accent│
│[▒][▓][█][▓][▒][░](→) │      │ [x] parallaxe (photo)│
└──────────────────────┘      └──────────────────────┘
```

## Risques et points d'attention

- Coût : chaque tuile visible est redessinée à chaque image (~25 tuiles + dock). Le shader est léger (quelques sinus par pixel), mais l'accueil n'est plus jamais au repos pendant l'animation. Limité à 30 images/s et 10 s après le dernier toucher. `ponytail:` si la batterie reste sensible, descendre à 20 images/s ou dessiner le plasma dans une petite texture agrandie (le plasma est flou par nature).
- Le flou du dock redessine la couche enregistrée de la grille (`gridLayer` + `BlurEffect`, `StartScreen.kt` l.569) : il suit le plasma sans code en plus, mais rejoue la grille floutée à chaque image.
- `drawTileBackground` est aussi appelé pendant le tourniquet (rotation 3D) : le décalage par `positionInWindow` vaut déjà pour la photo, même comportement attendu.

## Angles morts

- 🟡 `donnees/etat` — Le toggle parallaxe s'affiche dès qu'une photo existe (`backgroundVersion != 0`), même plasma actif, où il ne sert à rien. **On le masque quand le plasma est actif ?**
- 🟡 `UX degrade` — Sur une teinte claire (accent jaune, lime), l'accent éclairci rend les libellés blancs peu lisibles malgré le voile de 15 %. **Plafonner la luminosité de la teinte claire suffit-il, ou faut-il un voile plus fort en plasma ?**

## Decisions

- **Teintes de l'accent** (option A). *Pourquoi* : choix de l'utilisateur (2026-12-21) ; suit le thème, plus sobre.
- **AGSL natif, API 33+, option masquée en dessous**. *Pourquoi* : la plateforme le fait en GPU sans dépendance ; un repli CPU coûterait plus que l'option ne rapporte, et le téléphone de l'utilisateur est au-dessus.
- **Photo et plasma exclusifs, plasma prioritaire**, photo conservée. *Pourquoi* : un seul fond à la fois ; ne pas perdre la photo recadrée quand on essaie le plasma.
- **Figé après 10 s sans toucher, 30 images/s**. *Pourquoi* : choix de l'utilisateur (2026-12-21) après la question de la consommation ; au repos, l'accueil ne coûte pas plus qu'avec une photo.
- **Horloge lue au dessin**, pas en état de composition. *Pourquoi* : même principe que le `shift` de la photo ; recomposer l'accueil 60 fois par seconde ruinerait la fluidité.
- **Plasma dans la sauvegarde**. *Pourquoi* : c'est un réglage de thème, comme l'accent ; la photo reste hors sauvegarde parce que c'est un fichier.
