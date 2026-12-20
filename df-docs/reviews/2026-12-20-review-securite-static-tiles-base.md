---
feature: static-tiles
plan: df-docs/plans/2026-12-19-static-tiles-base.md
---

# Review securite — static-tiles-base

- **Date** : 2026-12-20
- **Diff** : `main...HEAD`, branche `feat/static-tiles-base` (5 commits, 41 fichiers)
- **Verdict** : ✅ RAS
- **Complement de** : `df-docs/reviews/2026-12-20-review-static-tiles-base.md`

## Findings

| Sev | Axe | Fichier:ligne | Probleme | Fix propose |
|-----|-----|---------------|----------|-------------|
| 🟡 | inputs | `data/Shortcuts.kt:92-93`, `data/LayoutStore.kt:70` | `scPkg` lu dans un fichier importé entre tel quel dans un chemin d'icône. Aucun chemin d'exploitation trouvé : suffixe `_<serial>_<hash>.png` imposé, et la tuile n'est affichée que si le paquet est installé (`LauncherViewModel.kt:130-131`) | Refuser un `scPkg` contenant `/` dans `decode` |

## Axes audites

| Axe | Statut | Findings |
|-----|--------|----------|
| secrets | audite : `gitleaks` sur les 5 commits, aucune fuite | 0 |
| inputs | audite : import, disposition restaurée, réglages, demande d'épinglage | 1 |
| auth | audite, transposé aux composants exportés : `PinItemActivity` exige une demande système valide et une confirmation | 0 |
| supabase | skip (non applicable) | — |
| deps | audite : ML Kit retiré ; `org.json:json` ajouté en test seulement. Base de CVE non consultée | 0 |
| fuites client | audite : aucun appel de journalisation trouvé, permission internet retirée | 0 |

## Invariants du plan

| Invariant | Statut | Preuve |
|-----------|--------|--------|
| Positions, id et parents bornés au chargement | tenu | `data/LayoutStore.kt:58-61`, `LayoutOps.repair` ; `LayoutStoreTest.kt:69` |
| Import limité à 1 Mo, passe par `settle` | tenu | `LauncherViewModel.kt:334-344`, `:353` |
| Import atomique | tenu | `LauncherViewModel.kt:315-324` |
| Position d'un ajout jamais lue dans l'intent | tenu | `PinItemActivity.kt`, tuiles créées sans `col`/`row` puis `LayoutOps.add` |
| Aucun nouveau composant exporté | tenu | diff du manifest : un service et un receiver exportés retirés, aucun ajouté |

## Resume

Aucun bloquant, rien à corriger avant livraison. La surface d'attaque diminue : six permissions et deux composants exportés en moins.
