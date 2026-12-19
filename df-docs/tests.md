# Tests du projet

Mapping lu par `/df-plan`, `/df-assert` et l'agent `test-writer` : comment
chaque niveau de preuve s'exécute ici. Commandes lancées depuis la racine.

| Niveau | Commande | Emplacement des tests |
|--------|----------|-----------------------|
| unit | `./gradlew testDebugUnitTest` (toute la suite) | `app/src/test/java/com/tilelauncher/` |
| integration | absent | — |
| rendu | `./gradlew installDebug`, puis gestes et captures par `adb` sur l'émulateur | — |
| manuel | — | — |

`/df-browser-qa` ne s'applique pas : application Android native.

## Conventions

- Nommage des fichiers de test : `<Sujet>Test.kt`, JUnit 4
- Mocks et fixtures partagés : aucun. Les classes Android (`ComponentName`…)
  ne sont pas disponibles en `unit` : la logique testée n'en dépend pas.
- Maintien du doigt en `rendu` : `adb shell input motionevent DOWN|MOVE|UP x y`
