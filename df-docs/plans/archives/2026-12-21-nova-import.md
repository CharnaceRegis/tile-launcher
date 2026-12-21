---
assignee: CharnaceRegis
created: 2026-12-21
sensible: non
status: implemented
feature: nova-import
spec: —
adr: —
chantier: —
---

# Importer une disposition Nova Launcher

## Objectif

Depuis les réglages (page backup), l'utilisateur choisit un export JSON de
Nova Launcher. L'écran d'accueil est alors remplacé par la même grille :
tuiles SMALL (1x1) aux positions de Nova, dossiers compris.

## Surface d'édition

| Fichier | Raison |
|---------|--------|
| `app/src/main/java/com/tilelauncher/data/NovaImport.kt` (à créer) | Fonction pure : JSON Nova → liste intermédiaire (composant en chaîne, profil, col/row, dossier avec titre et enfants). Aucune classe Android. |
| `app/src/test/java/com/tilelauncher/data/NovaImportTest.kt` (à créer) | Tests unit de la conversion, avec une fixture synthétique en ligne. |
| `app/src/main/java/com/tilelauncher/LauncherViewModel.kt` | `importNova(uri)` sur le modèle de `importLayout` : lecture bornée par `readBackup`, conversion en `Tile`, filtrage des applis absentes, `LayoutOps.repair`, puis `layout.set`. |
| `app/src/main/java/com/tilelauncher/MainActivity.kt` | Un 3e `rememberLauncherForActivityResult(OpenDocument)`, branché sur `importNova`. |
| `app/src/main/java/com/tilelauncher/ui/settings/SettingsScreen.kt` | `BackupPage` reçoit `onImportNova` et affiche le bouton « import from nova ». |

## Hors-scope

- Le dock Nova : il est ignoré, car ses 5 applis doublonnent le bureau.
- Les widgets, raccourcis et autres types d'éléments Nova (hors app et dossier) : ignorés.
- Les profils autres que « personal » (profil pro) : ignorés.
- Les réglages Nova (icônes, thème, gestes) : rien n'est repris.
- L'export vers Nova.
- La fusion avec la disposition existante : l'import remplace.

## Phases

### Phase 1 : conversion pure

**Fichiers** : `NovaImport.kt`, `NovaImportTest.kt`

**Quoi** : `NovaImport.parse(json: String): List<NovaItem>`.
- `NovaItem` est soit `App(component: String, profile: String, col, row)`,
  soit `Folder(title: String?, col, row, apps: List<App>)`. Les enfants d'un
  dossier valent col/row -1.
- Coordonnées : avec `subgrid: true`, diviser x et y par 2 (arrondi vers le bas).
- Pages : `row += page * rows`, pour empiler les pages verticalement.
- Garder seulement les éléments `placement.kind == "desktop"` dont le profil
  vaut « personal ».
- Lever une exception si le format n'est pas reconnu (`kind != "home"`, ou
  `items` absent) : le ViewModel en fera un toast.

**Acceptance criteria** :
- [x] Une app desktop en subgrid x=4, y=6 donne col 2, row 3 → unit : `NovaImportTest.kt` (à créer)
- [x] Sans subgrid, les coordonnées sont reprises telles quelles → unit : `NovaImportTest.kt`
- [x] Un élément de la page 1 est décalé de `rows` rangées → unit : `NovaImportTest.kt`
- [x] Les éléments du dock sont ignorés → unit : `NovaImportTest.kt`
- [x] Un dossier garde son titre (null s'il est absent ou vide) et ses enfants, dans l'ordre → unit : `NovaImportTest.kt`
- [x] Un élément d'un profil autre que « personal » et un type inconnu (widget) sont ignorés → unit : `NovaImportTest.kt`
- [x] Un JSON d'un autre format (`kind` différent de « home », pas d'`items`) lève une exception → unit : `NovaImportTest.kt`
- [x] Des coordonnées hors grille (négatives) sont ignorées, sans exception → unit : `NovaImportTest.kt`

**Done quand** : `./gradlew testDebugUnitTest` est vert.

### Phase 2 : branchement dans l'appli

**Fichiers** : `LauncherViewModel.kt`, `MainActivity.kt`, `SettingsScreen.kt`

**Quoi** :
- `importNova(uri)` lit le fichier par `readBackup`, puis appelle `NovaImport.parse`.
- Il mappe le résultat vers des `Tile` :
  - ids séquentiels à partir de 1 ;
  - `TileSize.SMALL` ;
  - `ComponentName.unflattenFromString`, avec le numéro de série de
    l'utilisateur principal ;
  - les enfants de dossier portent `parentId`.
- Il écarte les applis non installées (composant absent de la liste des applis lanceables).
- Un dossier vide après ce filtrage est retiré.
- Il borne à `LayoutOps.MAX_TILES`, passe par `LayoutOps.repair`, supprime les
  widgets existants (comme `importLayout`), puis appelle `layout.set`.
- Toasts : « Imported N apps from Nova » si l'import réussit, « That file
  isn't a Nova backup » si le format n'est pas reconnu ou si aucune appli
  n'est trouvée.

**Acceptance criteria** :
- [x] Le bouton « import from nova » apparaît dans réglages › backup et ouvre le sélecteur de fichiers → rendu
- [x] Après import de la sauvegarde de test, l'accueil montre les tuiles 1x1 aux positions Nova, avec les dossiers et leurs enfants → rendu
- [x] Un fichier qui n'est pas un export Nova (par exemple une sauvegarde tile-launcher) affiche le toast d'erreur, et la disposition ne change pas → rendu
- [x] Une appli Nova absente de l'appareil ne crée aucune tuile → rendu
- [x] La disposition importée survit au redémarrage du launcher (`am force-stop`) → rendu

**Done quand** : `./gradlew testDebugUnitTest assembleDebug` est vert et les
captures de rendu sont faites sur l'émulateur.

## Wireframes

```
┌──────────────────────────────────┐
│ backup                           │
│ Save your tiles, folders and …   │
│ [ export ]  [ import ]           │
│                                  │
│ Import your home screen from     │
│ Nova Launcher (replaces tiles).  │
│ [ import from nova ]             │
└──────────────────────────────────┘
```

## Risques et points d'attention

- **Fichier non fiable.** La taille est bornée par `readBackup`
  (`MAX_BACKUP_BYTES`, 1 Mio), le nombre de tuiles par `MAX_TILES`, la
  géométrie par `repair`. Les chaînes de composant passent par
  `unflattenFromString` : si le résultat est null, l'élément est ignoré.
- **Donnée privée.** La sauvegarde réelle liste les applis de l'utilisateur.
  Elle n'est jamais commitée : la fixture de test est synthétique
  (`com.example.*`).
- **Remplacement.** L'import écrase la disposition actuelle, sans annulation.
  Le texte du bouton le dit, et l'export existe juste au-dessus.

## Angles morts

| Catégorie | Sévérité | Question |
|-----------|----------|----------|
| `UX dégradé` | 🟠 | Un dossier Nova qui ne garde qu'une seule appli installée reste-t-il un dossier, ou devient-il une tuile app simple ? |
| `donnees/etat` | 🟡 | Deux éléments Nova sur la même case (export corrompu) : `repair` replace-t-il le second ailleurs, ou le perd-il ? |

## Décisions

- **Taille des tuiles** : SMALL (1x1). *Pourquoi* : c'est le choix de
  l'utilisateur ; la grille Nova 6x7 tombe pile sur `GRID_COLUMNS = 6`.
- **Remplacer plutôt que fusionner.** *Pourquoi* : même comportement que
  l'import existant, et une fusion pose des conflits de position sans réponse évidente.
- **Conversion en deux temps** : une fonction pure vers un format
  intermédiaire, puis le mapping en `Tile` dans le ViewModel. *Pourquoi* :
  `ComponentName` est bouchonné en test unit (voir `LayoutStoreTest.kt:12`).
  La règle se prouve donc en unit, et seul le mapping se prouve au rendu.
- **`sensible: non`.** *Pourquoi* : le fichier est choisi localement par
  l'utilisateur, sans réseau ni permission. Le pire cas est une disposition
  absurde, déjà bornée et réparée, et l'exposition est la même que pour
  `importLayout`.
- **Thème inchangé** : l'import Nova ne touche que les tuiles.

## Retrospective

### Divergences vs plan
- `NovaItem.App` ne porte pas le profil : seul « personal » est importé, le
  filtre se fait dans le parseur.
- Une page aberrante (ligne ≥ `TilePlacement.MAX_ROWS`, calcul en Long) est
  ignorée : cas non prévu au plan.
- Après essai sur téléphone, les tuiles 1x1 aux positions Nova étaient trop
  petites : import en MEDIUM (2x2), rangées dans l'ordre de lecture Nova
  (ligne puis colonne), positions exactes abandonnées. Choix de l'utilisateur.

### Découvertes
- `optString` sur un null JSON vaut `""` avec org.json réel (tests unit) et
  `"null"` sur Android. La garde `isNull("title")` ne se prouve donc pas en
  unit (mutant resté vert) ; vérifiée au rendu (émulateur API 37) : dossier
  `"title": null` importé sans titre, `component: null` ignoré.
- Avec les applis de l'émulateur, les dossiers Nova réduits à une appli
  installée deviennent des tuiles simples (`normalizeFolders`).
