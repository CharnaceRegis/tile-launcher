---
assignee: CharnaceRegis
created: 2026-12-21
sensible: non
status: implemented
feature: icon-memory
spec: —
adr: —
chantier: —
---

# Icônes : moins de mémoire, et à jour après une mise à jour d'appli

`sensible: non` : aucune permission, aucune donnée enregistrée, aucun
format de disposition touché.

## Objectif

Le cache d'icônes de `IconLoader` ne dépasse plus 16 Mo, et les glyphes
monochromes y pèsent quatre fois moins (ALPHA_8 au lieu d'ARGB_8888).
L'icône d'une appli mise à jour est redessinée sans redémarrer le launcher.

## Surface d'édition

| Fichier | Raison |
|---------|--------|
| `app/src/main/java/com/tilelauncher/data/IconLoader.kt` | Glyphes en ALPHA_8, `TileIcon.tint`, cache borné en octets, `forget(packageName)` |
| `app/src/main/java/com/tilelauncher/ui/tile/TileView.kt` | Teinte blanche sur la face (l.195), les miniatures de dossier (l.225) et `FlatTileFace` |
| `app/src/main/java/com/tilelauncher/ui/start/StartScreen.kt` | `AppFace` passe la teinte à `FlatTileFace` (l.498) |
| `app/src/main/java/com/tilelauncher/ui/applist/AppListScreen.kt` | Teinte blanche sur l'icône de la liste (l.285) |
| `app/src/main/java/com/tilelauncher/data/AppRepository.kt` | Les callbacks de paquets signalent le nom du paquet changé |
| `app/src/main/java/com/tilelauncher/LauncherViewModel.kt` | Branche le signal du dépôt sur `iconLoader.forget` |

## Hors-scope

- R8 / `shrinkResources` en release.
- Regroupement (debounce) des rafales de `AppRepository.refresh`.
- Baseline profile.
- Taille de rendu des icônes (96 dp) : inchangée.
- Icônes de raccourcis (`Shortcuts.loadIcon`) et de widgets : non mises en cache ici.

## Phases

### Phase 1 : glyphes en ALPHA_8, cache borné

**Fichiers** : `IconLoader.kt`, `TileView.kt`, `StartScreen.kt`, `AppListScreen.kt`

**Quoi** :
- `renderMonochrome` dessine dans un bitmap ALPHA_8 (le filtre blanc devient inutile).
- `TileIcon` gagne `tint: ColorFilter?` : `ColorFilter.tint(Color.White)` pour un
  glyphe monochrome, `null` pour une icône couleur ou de pack.
- Les quatre points d'affichage passent `colorFilter = icon.tint` à `Image`.
- `LruCache` borné à 16 Mo, `sizeOf` = `asAndroidBitmap().allocationByteCount`.

**Acceptance criteria** :
- [x] Avant le changement, sur l'émulateur : `dumpsys meminfo com.tilelauncher`
  relevé (Native Heap, Graphics) après défilement complet de la liste d'applis,
  valeurs notées dans le park → rendu
- [x] Après : même relevé, même geste ; Native Heap + Graphics plus bas qu'avant,
  écart noté → rendu
- [x] Les glyphes s'affichent en blanc (pas noirs) sur la face d'une tuile, une
  tuile plate, les miniatures d'un dossier et la liste d'applis ; une capture
  par endroit → rendu
- [x] Style COLOR : les icônes couleur restent en couleur (non teintées) → rendu
- [x] Mutation : `colorFilter` retiré sur la face d'une tuile → glyphe noir à la
  capture, puis remis → rendu
- [x] `./gradlew testDebugUnitTest assembleDebug` vert, 0 warning → unit

**Done quand** : critères cochés, mesures avant/après dans le park, commit.

### Phase 2 : icône à jour après mise à jour d'appli

**Fichiers** : `IconLoader.kt`, `AppRepository.kt`, `LauncherViewModel.kt`

**Quoi** :
- `IconLoader.forget(packageName)` retire du cache les clés de ce paquet
  (tous profils) et incrémente `version`.
- `AppRepository` prend un `onPackageChanged: (String) -> Unit`, appelé par
  `onPackageChanged`, `onPackageAdded` et `onPackagesAvailable` (chaque nom) ;
  le ViewModel le branche sur `iconLoader.forget`.

**Acceptance criteria** :
- [x] Après `adb shell pm disable-user` puis `enable` d'une appli de la liste,
  son icône revient et le reste de l'écran est intact → rendu
- [x] Une appli mise à jour avec une nouvelle icône l'affiche sans redémarrer le
  launcher → manuel : pas de paire d'APK à deux icônes sur l'émulateur ; vérifié
  par lecture du chemin callback → `forget` → `version`
- [x] `./gradlew testDebugUnitTest assembleDebug` vert, 0 warning → unit

**Done quand** : critères cochés, commit.

## Risques et points d'attention

- Un bitmap ALPHA_8 sans teinte se dessine noir : un oubli de `colorFilter` à un
  point d'affichage passe inaperçu sur fond clair. Les quatre points sont
  listés et chacun a sa capture.
- `forget` incrémente `version` : toutes les tuiles relancent `load`, servi par
  le cache sauf pour le paquet oublié. Coût négligeable, événements rares.

## Décisions

**Plafond** : 16 Mo fixes. *Pourquoi* : ≈ 260 glyphes ou 64 icônes couleur,
assez pour un écran de liste plus Start ; un plafond proportionnel ne servirait
qu'aux gros téléphones, sans besoin. Validé par l'utilisateur le 2026-12-21.

**Teinte à l'affichage** plutôt qu'au rendu : *Pourquoi* : c'est ce qui permet
l'ALPHA_8 (le masque ne porte pas de couleur).

**`forget` par nom de paquet, tous profils** : *Pourquoi* : les callbacks donnent
le paquet ; vider aussi l'autre profil coûte un rechargement, pas une erreur.

**Branche** `perf/icon-memory` depuis `feat/static-tiles-base` (non mergée) :
*Pourquoi* : `TileView`/`StartScreen` y ont changé ; partir de `main` ferait
des conflits. La PR se base sur `feat/static-tiles-base`.

## Retrospective

### Divergences vs plan
- La colonne « Graphics » de `dumpsys meminfo` vaut 0 avant comme après sur
  l'émulateur API 37 : les bitmaps sont comptés dans le Native Heap, ligne
  « Bitmap (malloced) ». La baisse se lit donc sur ces deux relevés.

### Decouvertes
- Mesures (émulateur Medium_Phone_API_37.0, 44 activités, style GLYPH, liste
  défilée de bout en bout, médiane de 3 passages) :

  | Relevé (Ko) | Avant | Après | Écart |
  |-------------|-------|-------|-------|
  | Native Heap PSS | 18303 | 14315 | −22 % |
  | Bitmap (malloced) RSS | 6452 | 2483 | −62 % |
  | TOTAL PSS | 59992 | 55961 | −7 % |

- Un mutant sans `colorFilter` dans `AppTileFront` affiche des glyphes noirs :
  Compose dessine un masque ALPHA_8 non teinté en noir.
- `adb install -r` pendant que le launcher est l'appli d'accueil : un NPE dans
  `ActivityThread.handleBindApplication`, sans frame de l'appli. Le système
  relance l'accueil pendant le remplacement de l'APK ; le launcher repart seul.
