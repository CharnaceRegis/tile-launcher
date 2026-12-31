---
assignee: CharnaceRegis
created: 2026-12-31
sensible: non
status: in-progress
feature: static-tiles
spec: —
adr: —
chantier: —
---

# Tuiles qui s'écartent pendant le glissement

## Objectif

Pendant qu'on tient une tuile, celles qui gênent s'écartent dès que le doigt s'arrête sur un bord ; la tuile lâchée se pose dans le trou ouvert. S'arrêter au milieu d'une tuile sert à grouper, sans qu'elle bouge. Avant ce plan, rien ne bougeait avant le lâcher : on attendait que la place se fasse, et au bout de 3 s on obtenait un groupe.

Branche : `feat/live-tile-reflow`.

## Surface d'edition

| Fichier | Raison |
|---------|--------|
| `ui/start/StartScreen.kt` | Affiche les places écartées pendant le glissement ; ouvre la place quand le doigt s'arrête |
| `ui/start/StartController.kt` | `retarget()` transmet la case visée actuelle au calcul de la suivante ; état `parted` et choix milieu / bord |
| `data/TilePlacement.kt` | Fonction pure : case visée avec marge avant d'en changer |
| `app/src/test/java/com/tilelauncher/data/TilePlacementTest.kt` | Tests de la marge |
| `app/src/test/java/com/tilelauncher/ui/start/StartControllerTest.kt` (créé) | Tests du choix entre grouper et écarter |
| `README.md` | Description du geste |

## Hors-scope

- Règle de poussée (`TilePlacement.place`) : toujours vers le bas, trous conservés.
- Geste et durée du groupe (`GROUP_HOLD_MS`), dossiers ouverts, dock.
- Glisser entre la grille et le dock.

## Phases

### Phase 1 : écarter en direct

**Fichiers** : `StartScreen.kt`

**Quoi** : reprendre le prototype. Les places affichées viennent de `TilePlacement.place`, appliqué à la disposition d'origine et à la case visée. Le geste, lui, continue de viser les places d'origine.

**Acceptance criteria** :
- [x] Tenir une tuile sur une autre écarte celle-ci avant le lâcher → rendu
- [x] La disposition enregistrée au lâcher est celle montrée pendant le glissement → rendu
- [x] Passer sur une tuile puis repartir la ramène à sa place d'origine → rendu
- [x] Maintenir 3 s ramène la cible sous la tuile tenue, et lâcher crée le groupe → rendu
- [x] Une tuile 2x2 posée sur plusieurs petites les écarte toutes → rendu
- [x] Près du bas de l'écran, le défilement automatique marche toujours et la tuile reste sous le doigt → rendu

**Done quand** : suite unitaire verte et captures des six gestes sur l'émulateur.

### Phase 2 : stabiliser la case visée

**Fichiers** : `TilePlacement.kt`, `StartController.kt`, `TilePlacementTest.kt`

**Quoi** : la case visée ne change que si la tuile dépasse la mi-case de 0,15 case, sur chaque axe. Première visée : arrondi simple, comme aujourd'hui.

**Acceptance criteria** :
- [x] Osciller de ±0,1 case autour d'une mi-case ne change pas la case visée → unit : `TilePlacementTest.kt`
- [x] Dépasser la marge change de case, dans les deux sens et sur les deux axes → unit : `TilePlacementTest.kt`
- [x] La case visée reste dans la grille, quelle que soit la case précédente → unit : `TilePlacementTest.kt`
- [x] Le contour et les tuiles écartées ne sautent pas quand le doigt tremble à la limite → rendu

**Done quand** : suite unitaire verte, puis essai sur le téléphone de l'utilisateur.

### Phase 3 : le milieu groupe, le bord écarte

**Fichiers** : `StartController.kt`, `StartScreen.kt`, `StartControllerTest.kt` (à créer), `README.md`

**Quoi** : essai sur téléphone : la tuile visée s'écartait pendant que l'anneau du groupe se remplissait à sa place. L'endroit où le doigt s'arrête décide désormais. Remplace, en phase 1, l'écartement immédiat et le retour de la cible au bout de 3 s.

**Acceptance criteria** :
- [x] Au milieu d'une tuile à grouper, rien ne s'écarte pendant tout le maintien → unit : `StartControllerTest.kt`
- [x] Arrêté sur un bord, la place s'ouvre et aucun groupe ne démarre, même en recentrant ensuite → unit : `StartControllerTest.kt`
- [x] Quitter la case puis revenir au milieu permet de grouper → unit : `StartControllerTest.kt`
- [x] Lâcher au milieu avant la fin de l'anneau pose la tuile → unit : `StartControllerTest.kt`
- [x] À l'écran : milieu = cible immobile, bord = trou, traversée rapide = rien ne bouge → rendu

**Done quand** : suite unitaire verte, captures, puis essai sur le téléphone de l'utilisateur.

## Wireframes

```
Avant            Je tiens B en haut        Je lâche
┌────────┐       ┌────────┐                ┌────────┐
│ A      │       │ (B)    │ trou ouvert    │ B      │
├────────┤       ├────────┤                ├────────┤
│ B      │       │ A      │ déjà écartée   │ A      │
└────────┘       └────────┘                └────────┘

B arrêtée au milieu de A : A ne bouge pas, anneau de 3 s, lâcher crée le groupe.
```

## Risques et points d'attention

- **Cible qui fuit sous le doigt** : évité en visant les places d'origine. Ne jamais passer les places écartées à `controller.bind`.
- **Tuiles agitées en traversant l'écran** : évité par la pause de 0,2 s (phase 3). Durée à juger sur le téléphone.
- **Hauteur de la grille** : elle reste calculée sur la disposition d'origine, sinon le défilement automatique allongerait la grille sans fin. Une tuile poussée tout en bas peut donc passer sous le dock jusqu'au lâcher.

## Decisions

- **Écarter pendant le glissement** : demande de l'utilisateur. Remplace « Rien ne bouge avant le lâcher » du plan `archives/2026-12-19-static-tiles-base.md`. *Pourquoi* : on doit voir la place s'ouvrir avant de lâcher.
- **Groupe toujours après 3 s de maintien** : choix de l'utilisateur. *Pourquoi* : il suffit d'attendre sur la tuile, alors que Nova Launcher oblige à viser pile, ce qui n'est pas pratique. L'anneau prévient. Contrepartie acceptée : hésiter plus de 3 s au centre d'une tuile crée un groupe.
- **Écartement après 0,2 s d'arrêt, sur le bord seulement** (phase 3, choix de l'utilisateur après essai). *Pourquoi* : la cible d'un groupe ne doit pas bouger, et on passe toujours par le bord d'une tuile pour atteindre son milieu. Contrepartie : en allant droit au milieu, on ne voit pas la place s'ouvrir avant de lâcher.
- **Rien ne s'écarte pendant le défilement automatique**. *Pourquoi* : les tuiles passent sous le doigt, comme dans une traversée. La place s'ouvre quand le défilement s'arrête ; le contour montre la case entre-temps.
- **Marge de 0,15 case** : *Pourquoi* : absorbe le tremblement sans que la tuile paraisse collée. Valeur à ajuster à l'essai.
