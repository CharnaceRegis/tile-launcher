---
pilier: secrets
date: 2026-12-22
---

# Audit : secrets

Aucun secret exposé : l'app est un launcher local sans backend ni API, et la seule clé sensible (signature de release) est chargée depuis un fichier hors dépôt.

- **Date** : 2026-12-22
- **Scope** : tout le dépôt `tile-launcher` (branche `feat/folder-grid`, HEAD `f24db9f`) — code source (`app/src`), configs Gradle (`build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`), manifeste Android, CI (`.github/workflows/ci.yml`), historique git complet pour fichiers de clés/certificats
- **Health** : good
- **Findings** : 0 critical, 0 warning, 0 minor

## Findings

Aucun finding.

## Top actions

Aucune action requise sur ce pilier.

## Findings reportes

Aucun finding reporté d'un audit précédent (premier audit du pilier secrets sur ce dépôt).

## Coverage

- **Scanned** :
  - `app/build.gradle.kts` (signingConfigs) et `build.gradle.kts`/`settings.gradle.kts`/`gradle.properties` racine
  - `.gitignore` vs `git ls-files` (recherche de `.env*`, `credentials.json`, `serviceAccount`, `*.pem`, `*.key`, `*.jks`, keystore, `.properties`)
  - Historique git complet (`git log --all --diff-filter=A --name-only`) pour tout fichier de clé/keystore jamais ajouté, même supprimé depuis
  - Grep du code source (`app/src`, hors `app/build/`) sur `API_KEY`, `SECRET`, `PASSWORD`, `PRIVATE_KEY`, `TOKEN`, et sur des chaînes base64 longues (40+ car.) pouvant être des clés en dur
  - `AndroidManifest.xml` (permissions, queries, composants exportés)
  - Mécanismes de stockage local : `SettingsRepository` (`app/src/main/java/com/tilelauncher/data/Settings.kt`) — uniquement des préférences UI (thème, couleurs, icon pack), aucun secret
  - `NovaImport.kt` — parseur JSON pur, aucune manipulation de credentials
  - Appels de log (`Log.*`, `println`, `printStackTrace`) dans `app/src/main/java` — aucun trouvé, donc pas de fuite de secret par log
  - `.github/workflows/ci.yml` — build debug uniquement, aucune référence à `secrets.*` ou signing

- **Skipped** :
  - `~/.tile-launcher/signing.properties` — non lu sur consigne explicite (clé de signature réelle, hors dépôt, hors scope de cet audit read-only)
  - Prefixes d'inlining client (`EXPO_PUBLIC_`, `NEXT_PUBLIC_`, `VITE_`) — non applicables, projet Android natif Kotlin/Compose sans bundler JS
  - Stockage runtime SecureStore/Keychain — non applicable : aucun secret runtime n'est stocké par l'app (pas d'authentification, pas d'API distante)
