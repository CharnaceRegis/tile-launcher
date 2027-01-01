---
feature: static-tiles
plan: df-docs/plans/archives/2026-12-31-live-tile-reflow.md
---

# Review : static-tiles (tuiles qui s'écartent pendant le glissement)

- **Verdict** : approve
- **Diff** : `origin/main (bd99dad)...feat/live-tile-reflow (94c94ce)`
- **Axes lances** : code, functional, relevancy
- **Date** : 2027-01-01
- **Findings** : 0 critical, 0 warning, 6 minor

---

## Phases

Preuves : [test] = test unitaire ; [rendu] = vu sur émulateur à l'implémentation, non rejoué pendant la review.

### Phase 1 — écarter en direct

- [x] Tenir une tuile sur une autre l'écarte avant le lâcher (sur le bord, depuis la phase 3) — [rendu] `ui/start/StartScreen.kt:245`, `:328`
- [x] La disposition enregistrée est celle montrée — [rendu] même fonction `TilePlacement.place` à l'affichage (`StartScreen.kt:245`) et dans `StartController.dragEnd`
- [x] Repartir ramène la tuile à sa place — [rendu] `ui/start/StartController.kt:193`
- [ ] Maintenir 3 s ramène la cible sous la tuile tenue — `not-applicable` : remplacé par la phase 3, la cible ne bouge plus du tout
- [x] Une 2x2 écarte toutes les petites — [rendu] `data/TilePlacement.kt`, `place`
- [x] Le défilement automatique marche toujours — [rendu] `StartScreen.kt:283`

### Phase 2 — stabiliser la case visée

- [x] Osciller de ±0,1 case ne change pas la case — [test] `TilePlacementTest.kt:81`
- [x] Dépasser la marge change de case, deux sens, deux axes — [test] `TilePlacementTest.kt:87`
- [x] La case reste dans la grille — [test] `TilePlacementTest.kt:93`
- [x] Ni le contour ni les tuiles ne sautent quand le doigt tremble — [rendu] `StartController.kt:192`

### Phase 3 — le milieu groupe, le bord écarte

- [x] Au milieu, rien ne s'écarte — [test] `StartControllerTest.kt:39`
- [x] Sur un bord, la place s'ouvre sans groupe, même recentré — [test] `StartControllerTest.kt:52`
- [x] Quitter puis revenir permet de grouper — [test] `StartControllerTest.kt:65`
- [x] Lâcher avant la fin de l'anneau pose — [test] `StartControllerTest.kt:75`
- [x] À l'écran : milieu immobile, bord ouvert, traversée sans effet — [rendu] `StartScreen.kt:250`

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | code | 3 | `ui/start/StartController.kt:72` | Le commentaire de `restingAt` dit « dernier endroit où le doigt s'est arrêté » ; la valeur est en fait mise à jour pendant le mouvement, tous les dixièmes de case (ligne 143) | « Position du doigt, mise à jour par pas d'un dixième de case : tant qu'elle ne change pas, le doigt est arrêté » — corrigé après la review |
| 🟢 | code | 3 | `StartControllerTest.kt` | Aucun test ne couvre `restingAt` : le retirer laisserait la suite verte, la pause n'est prouvée qu'à l'écran | Un test : un petit mouvement garde `restingAt`, un mouvement de plus d'un dixième de case le change — corrigé après la review |
| 🟢 | rot | — | `df-docs/plans/2026-12-21-gradient-backdrop.md` | trace : « gradient-backdrop » n'apparaît que dans ce fichier (antérieur au diff) | Aucun ici |
| 🟢 | rot | — | `df-docs/plans/archives/2026-12-21-i18n.md` | trace : « i18n » n'apparaît que dans ce fichier (antérieur au diff) | Aucun ici |
| 🟢 | rot | — | `df-docs/plans/archives/2026-12-21-nova-import.md` | trace : « nova-import » n'apparaît que dans ce fichier (antérieur au diff) | Aucun ici |
| 🟢 | rot | — | `df-docs/plans/archives/2026-12-21-plasma-backdrop.md` | trace : « plasma-backdrop » n'apparaît que dans ce fichier (antérieur au diff) | Aucun ici |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 93% (14/15) |
| Fichiers verifies | `TilePlacement.kt`, `StartController.kt`, `StartScreen.kt`, `TilePlacementTest.kt`, `StartControllerTest.kt`, `README.md`, plan, park |
| Non coches | Phase 1, retour de la cible au bout de 3 s — not-applicable |
| Hors plan | aucun |
