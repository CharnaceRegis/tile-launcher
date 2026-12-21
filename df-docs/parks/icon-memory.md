---
status: open
phase: 2/2
parked: 2026-12-21
updated: 2026-12-21
---

## Progression
Phase 1 terminée (glyphes ALPHA_8 teintés à l'affichage, cache borné à 16 Mo).
Phase 2 terminée (`IconLoader.forget` branché sur les callbacks de paquet).

## Divergences vs plan
- La colonne « Graphics » de `dumpsys meminfo` vaut 0 avant comme après sur
  l'émulateur API 37 : les bitmaps y sont comptés dans le Native Heap, ligne
  « Bitmap (malloced) ». La baisse se lit donc sur Native Heap et sur cette ligne.

## Découvertes
Mesures, émulateur Medium_Phone_API_37.0, 44 activités lanceables, style GLYPH ;
relance à froid, page des applis, liste défilée de bout en bout, 3 passages :

| Relevé (Ko) | Avant (1/2/3) | Après (1/2/3) | Médianes |
|-------------|---------------|---------------|----------|
| Native Heap PSS | 17827 / 18791 / 18303 | 14315 / 14295 / 14479 | 18303 → 14315 (−22 %) |
| Bitmap (malloced) RSS | 5955 / 6948 / 6452 | 2545 / 2359 / 2483 | 6452 → 2483 (−62 %) |
| TOTAL PSS | 59763 / 60472 / 59992 | 55961 / 55810 / 56163 | 59992 → 55961 (−7 %) |

Preuves visuelles : glyphes blancs sur face de tuile, tuile plate, miniatures de
dossier et liste ; style COLOR non teinté ; mutant sans `colorFilter` dans
`AppTileFront` → glyphes noirs sur les seules faces de tuiles.

Phase 2 : `pm disable-user` puis `enable` de Calendar → la tuile disparaît puis
revient avec son glyphe, le reste de l'écran est intact.
`adb install -r` alors que le launcher est l'appli d'accueil : un crash NPE dans
`ActivityThread.handleBindApplication`, sans aucune frame de l'appli. Le système
relance l'accueil pendant le remplacement de l'APK ; le launcher repart seul.

## Prochaine action
Clôturer le plan (rétrospective, archivage), puis `/df-review`.

## Fichiers touchés
- `app/src/main/java/com/tilelauncher/data/IconLoader.kt` — ALPHA_8, `TileIcon.tint`, cache en octets
- `app/src/main/java/com/tilelauncher/ui/tile/TileView.kt` — teinte sur face, miniatures, `FlatTileFace`
- `app/src/main/java/com/tilelauncher/ui/start/StartScreen.kt` — `AppFace` passe la teinte
- `app/src/main/java/com/tilelauncher/ui/applist/AppListScreen.kt` — teinte dans la liste
- `app/src/main/java/com/tilelauncher/data/AppRepository.kt` — lambda `onPackageChanged`
- `app/src/main/java/com/tilelauncher/LauncherViewModel.kt` — `iconLoader` avant `repository`, branche `forget`
