---
feature: dock
plan: df-docs/plans/2026-12-21-dock.md
---

# Review : dock

- **Verdict** : approve (re-run après correctif du finding 1)
- **Diff** : `dc0cb37...feat/dock` (2f73747, 7e93880 ; main n'a rien reçu, les commits antérieurs ont leurs reviews)
- **Axes lances** : code, functional, relevancy
- **Date** : 2026-12-21
- **Findings** : 0 critical, 0 warning, 5 minor (1 warning corrigé)

---

## Phases

### Phase 1 — données du dock

- [x] Épingler : première case libre, pas de doublon — `data/DockOps.kt:17`, `DockOpsTest.kt`
- [x] Dock plein inchangé et signalé — `DockOps.kt:19`, `LauncherViewModel.kt` `pinToDock` (toast `toast_dock_full`)
- [x] Retirer sans décaler — `DockOps.kt:24`
- [x] Déplacer = échange, hors limites inchangé — `DockOps.kt:27`
- [x] `parseDock` par `column`, hors 0..5 et autres profils ignorés — `NovaImport.kt:45`, `NovaImportTest.kt`
- [x] Encoder/décoder, entrée illisible = case vide — `DockOps.kt:40-49`
- [x] Sauvegarde sans clé `dock` → dock vidé ; avec → restauré — `LauncherViewModel.kt` `importLayout` (`optJSONArray("dock") ?: DockOps.empty()`)
- [x] Épinglage persistant — `DockStore.kt:16`

### Phase 2 — dock à l'écran

- [x] Dock fixe au défilement — `StartScreen.kt` (Box `BottomCenter` hors de la Column défilante)
- [x] Dernière rangée au-dessus du dock — `StartScreen.kt` `Spacer(dockBand)` + `chromePx`
- [x] Flou API ≥ 31, bande translucide en dessous — `StartScreen.kt:569-588`
- [x] Défilement auto au drag — sans objet (dock masqué pendant le glissé)
- [x] Flèche dans le dock, retirée de la colonne — `Dock.kt:138`, `StartScreen.kt` (`AllAppsArrow` remplacé)
- [x] Tourniquet de la seule case lancée — `Dock.kt:52` `DockSlot(i)`
- [x] Appli désinstallée : case vide, retrouvée au retour — `LauncherViewModel.kt` `dockApps` ; finding 1 corrigé
- [x] Case vide d'appli désinstallée réutilisable — `pinToDock` part de `dockApps`
- [x] Glisser réordonne, persistant — `Dock.kt:100-123`, `moveInDock`
- [x] Dock masqué en dossier, menu, édition, glissé — `StartScreen.kt` `dockVisible`
- [x] « Dock seul » sans toucher aux tuiles ; rien si aucune appli installée — `LauncherViewModel.kt` `importNova(dockOnly)`

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| ✅ | code | 2 | `LauncherViewModel.kt` `pinToDock` (corrigé) | `DockOps.pin(shown, …)` puis `setDock(next)` enregistre le dock *affiché* : toutes les clés d'applis désactivées sont effacées, pas seulement la case réutilisée. Ex. `[A, null, X(désactivée)]` + épingler B → `[A, B, null]`, X ne reviendra pas à `pm enable`. Contredit le critère « la retrouve si elle revient » | Choisir la case dans `shown` mais écrire dans `_dock.value` : `val free = shown.indexOf(null)` puis `_dock.value.toMutableList().also { it[free] = key }` ; ou `DockOps.pin(dock, item, isFree: (Int) -> Boolean)`. Cas unit : un slot masqué non choisi garde sa clé. **Fait** : `DockOps.pin(dock, item, isFree)`, test `pinReusesHiddenSlotAndKeepsOtherHiddenApps` (rouge sous mutation), émulateur : `[Settings, Clock, Camera]` après épinglage de Clock, Camera désactivée |
| 🟢 | code | 2 | `Dock.kt:100` | `pointerInput(i)` capture `step` (cell + gap) au premier passage : un changement de taille ne relance pas le détecteur | `pointerInput(i, cell, gap)` ; sans effet tant que l'accueil est bloqué en portrait |
| 🟢 | code | 2 | `LauncherViewModel.kt` `importNova` | `setDock(dock!!)` : le `!!` repose sur `count == 0` quand `dock` est null, couplage implicite | `val dock = … ?: return@launch toast(…)` avant le comptage |
| 🟢 | rot | 2 | `LauncherViewModel.kt` `importNova` | Le mappage `parsed.second.map { c -> c?.let { novaKey(…) } }` est écrit deux fois (dock seul et import complet) | Calculer `dock` une fois avant le `if (dockOnly)` |
| 🟢 | code | 2 | `StartScreen.kt` `drawWithContent` | La grille est enregistrée dans `gridLayer` à chaque dessin, même dock masqué | Acceptable (enregistrement d'une liste d'affichage) ; à revoir avec le plasma qui redessine en continu |
| 🟢 | conform | - | `df-docs/` | trace: feature: « i18n » n'apparaît que dans `df-docs/plans/archives/2026-12-21-i18n.md` ; « nova-import » idem ; « plasma-backdrop » n'apparaît que dans son plan | Consultatif, rien à faire |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 100% (19/19) |
| Fichiers verifies | `LauncherViewModel.kt`, `MainActivity.kt`, `DockOps.kt`, `DockStore.kt`, `NovaImport.kt`, `AppListScreen.kt`, `SettingsScreen.kt`, `Dock.kt`, `StartScreen.kt`, `strings.xml` (en, fr), `DockOpsTest.kt`, `NovaImportTest.kt` |
| Non coches | aucun |
| Hors plan | aucun (« dock seul » ajouté à la surface en phase 2) |
