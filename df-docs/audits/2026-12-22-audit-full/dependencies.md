---
pilier: dependencies
date: 2026-12-22
---

# Audit : dependencies

Surface de dépendances minimale et saine (6 libs AndroidX/JUnit/org.json, toutes utilisées, aucune en auth/crypto/réseau/stockage tiers) ; aucune politique de confidentialité n'est nécessaire faute de permission réseau et de collecte, et un seul écart mineur (pas de version catalog).

- **Date** : 2026-12-22
- **Scope** : `build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties`, `.github/workflows/ci.yml`, `app/src/main/AndroidManifest.xml`, code source `app/src/main/java` (usage des deps, permissions, parsing de formats tiers), `LICENSE`, `SELAWIK_LICENSE.txt`, `README.md`, `docs/DESIGN_PLAN.md`
- **Health** : good
- **Findings** : 0 critical, 0 warning, 1 minor

## Findings

| Sev | Category | Location | Issue | Suggested fix | Effort |
|-----|----------|----------|-------|---------------|--------|
| 🟢 | Build config | tout le dépôt | Pas de version catalog Gradle (`gradle/libs.versions.toml`) : les 6 versions de deps sont en littéraux dans `app/build.gradle.kts`. Pas de problème tant qu'il n'y a qu'un module, mais pas de garde-fou si le projet grossit. | Migrer vers un `libs.versions.toml` au prochain module ajouté, ou dès que pertinent | S |

## Top actions

1. **Introduire un version catalog Gradle (🟢 build config)** : surtout utile si un module ou une mise à jour automatique des dépendances est ajouté, effort S.

## Findings rejetés

| Finding potentiel | Verdict | Raison |
|---|---|---|
| `REQUEST_DELETE_PACKAGES` inutilisée (`app/src/main/AndroidManifest.xml:4`) | ❌ NON appliqué — Faux positif | Avec targetSdk ≥ 28 (ici 36), `Intent.ACTION_DELETE` exige cette permission : la retirer casserait la désinstallation depuis la liste ([CommonsWare](https://commonsware.com/blog/2018/03/09/request-delete-packages-for-realz.html)). Vérifié à la consolidation. |

## Findings reportés

Aucun audit antérieur sur ce pilier — rien à reporter.

## Coverage

- **Scanned** :
  - Build : `build.gradle.kts`, `app/build.gradle.kts`, `settings.gradle.kts`, `gradle.properties`, `gradle/wrapper/gradle-wrapper.properties` (Gradle 9.8.2, AGP 9.4.1, plugin Kotlin Compose 2.4.21)
  - Dépendances déclarées (toutes vérifiées comme effectivement importées dans le code, aucune inutilisée) : `androidx.compose:compose-bom:2026.09.00`, `androidx.compose.ui:ui`, `androidx.compose.foundation:foundation`, `androidx.compose.material3:material3`, `androidx.activity:activity-compose:1.13.0`, `androidx.lifecycle:lifecycle-viewmodel-compose:2.11.0`, `androidx.core:core-ktx:1.19.1`, `junit:junit:4.13.2` (test), `org.json:json:20250517` (test, remplace le stub Android pour les tests unitaires — usage légitime, cf. commentaire `app/build.gradle.kts:64`)
  - Aucune dépendance critique (auth/crypto/réseau/stockage tiers) : pas de Retrofit/OkHttp/Room/Firebase/SQLCipher/etc. Pas de CVE à vérifier pour des libs absentes.
  - CI : `.github/workflows/ci.yml` — build + tests seulement, pas de scan de vulnérabilités ni de mise à jour auto (pas de Dependabot/Renovate configuré). Non bloquant vu la faible surface de deps ; noté pour mémoire, pas remonté en finding faute d'impact démontrable.
  - Manifest : permission unique (`REQUEST_DELETE_PACKAGES`, nécessaire à la désinstallation), `queries` de visibilité de paquets (launchers, DIAL, SENDTO smsto, VIEW https, capture image, 4 schémas d'icon packs ADW/Nova/Anddoes/GO) — toutes cohérentes avec les fonctionnalités documentées dans le `README.md` (icon packs, dock, partage). Pas de permission réseau, caméra, contacts ou localisation.
  - Deep links / schemes : aucun schéma entrant déclaré ; les `<queries>` ne sont que des vérifications sortantes de compatibilité système. `PinItemActivity` et `MainActivity` sont `exported=true` par nécessité (launcher par défaut, récepteur de pin système) — standard pour ce type d'app.
  - Vie privée : aucune politique de confidentialité trouvée dans le dépôt (`README.md`, `docs/DESIGN_PLAN.md`, pas de fichier `PRIVACY*`) ; mais l'app n'a pas la permission `INTERNET`, n'embarque aucun SDK d'analytics/tracking, et ne transmet aucune donnée — absence de politique cohérente avec l'absence de collecte. Les seules données stockées (layout JSON, préférences) restent locales, couvertes par Android Auto Backup (comportement documenté dans `README.md:93`, pas une fuite de deps).
  - Licences tierces : `LICENSE` MIT conservée avec l'attribution d'origine (fork cité dans `README.md`) ; police Selawik sous SIL OFL correctement documentée et fichier de licence présent (`SELAWIK_LICENSE.txt`, polices dans `app/src/main/res/font/`).
  - Parsing de formats tiers (icon packs ADW/Nova `appfilter.xml` dans `IconPack.kt`, export Nova dans `NovaImport.kt`) : aucune lib tierce de parsing, uniquement `android.util.Xml`/`org.json` — pas de dépendance vulnérable introduite pour ces features ; risques d'implémentation (validation du contenu) laissés au pilier sécurité.
- **Skipped** : vérification CVE en ligne pour chaque version (non effectuée au-delà du constat qu'aucune dépendance « critique » au sens du pilier — auth/crypto/réseau/stockage — n'est présente ; les libs AndroidX/JUnit présentes sont des libs UI/test sans historique de CVE pertinent connu de moi — **non vérifié** à la source pour chaque version exacte). `node_modules` : sans objet, projet Gradle/Kotlin pur, aucun sous-projet Node.
