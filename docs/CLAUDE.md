# Popote — règles du projet

Recettes Android, hors ligne sauf l'import par lien. Kotlin / Compose sans Material. Règles communes :
`C:\Users\ifrim\dev\atelier\ANDROID.md`, `DESIGN.md`, `FAMILLE.md` (ce fichier l'emporte en cas de conflit).

@ROADMAP.md

## Ce qui ne se négocie pas
- `applicationId` **`onl.nci.popote`** et la clé de signature d'origine : c'est ce qui permet la mise à jour
  par-dessus la 1.x, avec les recettes. Le code, lui, est dans `com.gabrielifrim.popote`.
- `files/recettes.db3` (base de la 1.x) n'est **jamais modifiée ni effacée** : on en lit une copie.
- Réseau : seulement dans `WebImporter`, sur une page que l'utilisateur vient de donner.
- Schéma Room : à partir de la 2.0.0 publiée, tout changement = une migration **et** son test.
- Commits en français (`docs/commit-convention.md`), jamais de mention d'un assistant. Ne jamais
  committer une clé, une base, une sauvegarde ni un APK.

## Architecture
| Module | Contenu |
|---|---|
| `:core:domain` | JVM pur, toute la logique testable : portions, courses, format texte, lecture des étapes (`StepReader`), menus (`Scheduler`), pages web (`WebRecipe`) |
| `:core:data` | Room, dépôts, reprise de la 1.x (`Popote1Import`), sauvegarde (`BackupArchive`) |
| `:app` | `PopoteApp` tient les objets partagés (pas de Hilt), un dossier par écran dans `ui/`, dessin dans `ui/drawing/`, minuteurs dans `timer/`, rappels de repas dans `plan/` |

## Vérifier
```sh
export JAVA_HOME="/c/Program Files/Android/Android Studio/jbr"
./gradlew :core:domain:test testDebugUnitTest checkHardcodedUiText lintDebug assembleDebug
./gradlew :core:data:connectedDebugAndroidTest   # reprise et sauvegarde, sur émulateur
```
`ANDROID_SERIAL` : un émulateur, jamais le téléphone de l'auteur. `emulator-5554` peut servir à une autre
session : regarder `dumpsys window | grep mCurrentFocus` avant d'y toucher.

## Design
Référence : `docs/design-system.md` et la planche validée (lien dans la ROADMAP). Une seule action principale
(safran) par écran, aucun texte en dur, six moments animés et pas un de plus. Les rayures d'une recette se
calculent (`Stripes.kt`), elles ne se choisissent pas.
