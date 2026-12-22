---
feature: audit-fixes
plan: df-docs/plans/2026-12-22-audit-fixes.md
---
# Review : audit-fixes

- **Verdict** : approve
- **Diff** : `f24db9f...a00587c` (commits 19cb05e, e8c0137, a00587c ; les commits antérieurs de la branche, absents de `main`, ne sont pas revus ici)
- **Axes lancés** : code, functional, relevancy
- **Date** : 2026-12-22
- **Findings** : 0 critical, 0 warning, 8 minor

---

## Phases

### Phase 1 — grandes images avant Android 9

- [x] Image plus petite que deux fois la cible : taux 1 — `ImageSamplingTest.kt:9`
- [x] Image très grande : taux `longest / (targetMax * 2)`, cible nulle ou négative sans division par zéro — `ImageSamplingTest.kt:16`, `ImageSamplingTest.kt:22`
- [x] Android 9 et plus : fond et icône comme avant — `LauncherViewModel.kt:345` (rendu, assert phase 1)
- [ ] Android 8, image d'au moins 8000 px — `not-applicable` : aucune image système API 26 ; le chemin pré-P a été forcé par mutation temporaire sur API 37

### Phase 2 — visibilité des tuiles testée

- [x] Appli absente cachée, présente visible — `VisibilityTest.kt:16`
- [x] Dossier sans enfant présent caché, avec un présent visible — `VisibilityTest.kt:21`, `VisibilityTest.kt:27`
- [x] Enfants absents hors de la taille du dossier — `VisibilityTest.kt:33`
- [x] Widget sans `widgetId` et raccourci sans référence cachés — `VisibilityTest.kt:41`
- [x] Accueil inchangé, dossiers compris — `LauncherViewModel.kt:92` (rendu, assert phase 2)

### Phase 3 — flèche et bouton Metro

- [x] Libellé de la flèche dans l'arbre d'accessibilité, FR et EN — `StartChrome.kt:221`, `values/strings.xml:141`, `values-fr/strings.xml:143`
- [x] Toucher hors du cercle (48 dp) et 2 px au-dessus d'un bouton Metro — `StartChrome.kt:222` (émulateur 411 et 360 dp, téléphone 375 dp)
- [x] `MetroButton` hors de `SettingsScreen.kt`, compilation verte — `MetroButton.kt:18`
- [x] Texte du bouton plein selon l'accent — `MetroButton.kt:27` (rendu jaune et cobalt ; lime et ambre couverts par `accentInk`, non rendus)

---

## Findings

| Sev | Kind | Phase | Fichier | Probleme | Fix |
|-----|------|-------|---------|----------|-----|
| 🟢 | code | 3 | `ui/MetroButton.kt:24`, `ui/start/StartChrome.kt:223` | `clickable` sans rôle : TalkBack n'annonce pas « bouton » (antérieur au diff pour `MetroButton`) | `role = Role.Button` sur les deux |
| 🟢 | conform | 3 | `ui/start/StartChrome.kt:3-5` | Trois imports ajoutés en tête, hors de l'ordre des autres | Les ranger avec les `androidx.compose.foundation` |
| 🟢 | code | 2 | `LauncherViewModel.kt:143` | La présence d'un raccourci (paquet + profil) reste dans le ViewModel, sans test ; les tests la simulent | À extraire seulement si la règle change |
| 🟢 | code | 1 | `data/ImageSampling.kt:4` | KDoc « il reste au moins deux fois `targetMax` » faux pour une image déjà plus petite | Ajouter « pour une image qui les dépasse » |
| 🟢 | conform | — | `df-docs/plans/2026-12-21-gradient-backdrop.md` | trace: feature: « gradient-backdrop » n'apparaît que dans ce fichier | Aucun (hors diff) |
| 🟢 | conform | — | `df-docs/plans/archives/2026-12-21-i18n.md` | trace: feature: « i18n » n'apparaît que dans ce fichier | Aucun (hors diff) |
| 🟢 | conform | — | `df-docs/plans/archives/2026-12-21-nova-import.md` | trace: feature: « nova-import » n'apparaît que dans ce fichier | Aucun (hors diff) |
| 🟢 | conform | — | `df-docs/plans/archives/2026-12-21-plasma-backdrop.md` | trace: feature: « plasma-backdrop » n'apparaît que dans ce fichier | Aucun (hors diff) |

---

## Verification

| Metrique | Valeur |
|----------|--------|
| Verifie | 92 % (12/13) |
| Fichiers verifies | 12/12 |
| Non coches | 1 `not-applicable` (Android 8) ; 0 `fix` |
| Hors plan | aucun |
