---
feature: icon-memory
plan: df-docs/plans/archives/2026-12-21-icon-memory.md
---

# Review : icon-memory

- **Verdict** : approve
- **Diff** : `feat/static-tiles-base...perf/icon-memory`
- **Axes lances** : code, functional, relevancy
- **Date** : 2026-12-21
- **Findings** : 0 critical, 0 warning, 4 minor

---

## Phases

### Phase 1 — glyphes en ALPHA_8, cache borné

- [x] Relevé `meminfo` avant, noté — rétrospective du plan, tableau des mesures
- [x] Relevé après, plus bas (Native Heap −22 %, Bitmap −62 %) — rétrospective du plan ; « Graphics » = 0 consigné en divergence
- [x] Glyphes blancs aux quatre points d'affichage — `TileView.kt:182`, `TileView.kt:196`, `TileView.kt:226`, `AppListScreen.kt:288` ; `StartScreen.kt:498` passe la teinte
- [x] Style COLOR non teinté — `IconLoader.kt:80` (`tint` absent, défaut `null`)
- [x] Mutation `colorFilter` retiré → glyphe noir — rétrospective du plan
- [x] Build et tests verts, 0 warning — sortie vide de `./gradlew -q testDebugUnitTest assembleDebug`

### Phase 2 — icône à jour après mise à jour d'appli

- [x] `disable-user` puis `enable` : icône revenue, écran intact — chemin `AppRepository.kt:43` → `LauncherViewModel.kt:65` → `IconLoader.kt:65`
- [x] Appli mise à jour (manuel, par lecture) — `AppRepository.kt:40-41` → `IconLoader.kt:65-67` → `TileView.kt:156-157` (`produceState` relancé sur `version`)
- [x] Build et tests verts, 0 warning — idem

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | code | 2 | `IconLoader.kt:65` | Un `load()` lancé avant `forget()` fait son `cache.put` après (le bloc `withContext` n'est pas interrompu) : l'ancienne icône peut revenir dans le cache | Assumé par le plan (événements rares). Si ça se voit : garder un compteur par paquet et ignorer le `put` d'un chargement plus vieux que le dernier `forget` |
| 🟢 | code | 2 | `IconLoader.kt:67` | `version++` à chaque `forget`, même si aucune clé du paquet n'était en cache (installation neuve, `onPackageChanged` d'un composant) : toutes les tuiles visibles relancent `load()`, servi par le cache | Incrémenter seulement si au moins une clé a été retirée |
| 🟢 | conform | 2 | `IconLoader.kt:64`, `AppRepository.kt:21-24` | KDoc ajoutée en anglais ; la convention veut des commentaires en français | Suit le style anglais des KDoc voisines (`AppRepository.kt:21`, `IconLoader.kt:21`) ; à trancher pour tout le projet, pas dans ce diff |
| 🟢 | conform | - | `df-docs/` | `trace: feature: « icon-memory » n'apparaît que dans df-docs/plans/archives/2026-12-21-icon-memory.md` | Consultatif : ce rapport la reprend désormais |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 100% (9/9) |
| Fichiers verifies | `IconLoader.kt`, `AppRepository.kt`, `LauncherViewModel.kt`, `TileView.kt`, `StartScreen.kt`, `AppListScreen.kt` |
| Non coches | aucun |
| Hors plan | aucun (le déplacement de `2026-12-19-static-tiles-base.md` vers `archives/` relève de l'archivage du plan précédent) |
