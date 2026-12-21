---
feature: tile-color-icon
plan: df-docs/plans/2026-12-21-tile-color-icon.md
---

# Review : tile-color-icon

- **Verdict** : approve
- **Diff** : `3aa436c...5e4a32c`
- **Axes lancés** : code, functional, relevancy
- **Date** : 2026-12-21
- **Findings** : 0 critical, 0 warning, 8 minor

---

## Phases

### Phase 1 — couleur par tuile

- [x] `encode` / `decode` conservent la couleur, clé absente = null — `LayoutStoreTest.kt:96`, `LayoutStore.kt:87`
- [x] Seule la tuile visée change, « par défaut » remet null — `LayoutOpsTest.kt:114`, `LayoutOps.kt:41`
- [x] `inkOn` : blanc sur cobalt, noir sur lime, la plus contrastée sur les 20 couleurs — `InkTest.kt:17`, `InkTest.kt:23`
- [x] Appli, dossier et appli de dossier prennent et gardent leur couleur — `StartScreen.kt:531`, `StartScreen.kt:693` (rendu : émulateur)
- [x] Tuile colorée opaque, photo gardée sur les autres — `StartScreen.kt:533`, `StartScreen.kt:693` (rendu : émulateur)
- [x] Pas de bouton sur un widget — `StartScreen.kt:399` (rendu : tuile « widget indisponible » fictive)

### Phase 2 — icône par appli

- [x] Icône choisie sur l'accueil, en dossier, dans le dock et la liste, après redémarrage — `IconLoader.kt:107` ; affichage `StartScreen.kt:537`, `TileView.kt:232`, `Dock.kt:93`, `AppListScreen.kt:290` (rendu : émulateur)
- [x] « Icône d'origine » rend la base partout et disparaît du menu — `IconLoader.kt:90`, `StartScreen.kt:723` (rendu : émulateur)
- [x] PNG transparent non carré ni déformé ni posé sur un fond — `IconLoader.kt:147` (rendu : émulateur)
- [x] Image corrompue : icône gardée et message — `LauncherViewModel.kt:322` (rendu : émulateur)
- [x] Image supprimée de la galerie : aucun effet — `IconLoader.kt:84` (rendu : émulateur)

---

## Findings

| Sev | Kind | Phase | Fichier | Problème | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | code | 2 | `IconLoader.kt:119` | Un `load` commencé avant `setCustom` / `clearCustom` peut remettre l'ancienne icône en cache après `reload` (course déjà possible avec `forget`) | Ne mettre en cache que si `version` n'a pas changé pendant le chargement |
| 🟢 | code | 1 | `StartChrome.kt:75` | Le bouton pinceau n'a pas de description pour TalkBack, comme les trois autres `EditButton` | `contentDescription` par `EditGlyph`, pour les quatre |
| 🟢 | rot | 2 | `LauncherViewModel.kt:325` | Commentaire faux : `decode` peut rendre presque 4 fois `targetMax`, pas 2 (division entière du `sampleSize`) ; le résultat reste correct | « rend entre 2 et 4 fois la taille demandée, si l'image est assez grande » |
| 🟢 | rot | 1 | `IconLoader.kt:36` | La doc de `tint` dit de le passer à `Image` ; les tuiles passent maintenant par `tintedWith`, qui ignore sa couleur | Citer `tintedWith` pour les tuiles |
| 🟢 | rot | 1 | `StartScreen.kt:100` | Trois imports (`Tile`, `OnTile`, `inkOn`) au milieu des `ui.tile` | Les ranger avec leurs paquets |
| 🟢 | rot | - | `df-docs/plans/archives/2026-12-21-i18n.md` | trace : `feature:` « i18n » n'apparaît que là | Aucun, consultatif |
| 🟢 | rot | - | `df-docs/plans/archives/2026-12-21-nova-import.md` | trace : `feature:` « nova-import » n'apparaît que là | Aucun, consultatif |
| 🟢 | rot | - | `df-docs/plans/2026-12-21-plasma-backdrop.md` | trace : `feature:` « plasma-backdrop » n'apparaît que là | Aucun, plan pas commencé |

---

## Verification

| Métrique | Valeur |
|----------|--------|
| Vérifié | 100% (11/11) |
| Tests | `./gradlew testDebugUnitTest lintDebug` : exit 0, 59 tests, 0 échec |
| Fichiers vérifiés | les 16 fichiers de `app/` du diff |
| Non cochés | aucun |
| Hors plan | `b63cfd3` : applis d'un dossier ouvert à la taille de sa tuile (`Models.kt:41`, `StartScreen.kt:639`), demandé à part ; couleur importée toujours opaque (`LayoutStore.kt:87`), noté dans le park |
