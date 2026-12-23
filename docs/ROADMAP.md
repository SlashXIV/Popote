# ROADMAP — Popote

> **Vision** : un carnet de recettes pour soi, beau et fiable, qui se rend utile **en cuisinant** : la recette se met en
> place toute seule, et tout est prêt à l'heure. Une fonction entre si elle sert un repas réel et tient sans compte ni serveur.

## Jalons
| Jalon | Version | Livré | Preuve |
|---|---|---|---|
| J0 Corrections MAUI | 1.5.1 | 7 bugs corrigés, dont 3 qui perdaient des données | 119 tests ; vérifiée à l'écran, APK signé prêt |
| J1 Planche | — | https://claude.ai/artifact/Jkm6X3xogFYznAtRTs9G2t, validée le 22/12/2026 (accueil A, bols, bouton « À table à… ») | — |
| J2 Socle et données | 2.0.0 | Kotlin / Compose, Room, reprise de la 1.x, sauvegarde | 12 tests sur émulateur ; 1.5.1 signée → 2.0.0 signée : recettes, photo, repas prévu et thème gardés |
| J3 Écrans | 2.0.0 | accueil, fiche, semaine, courses, Cuisiner avec, formulaire, import, réglages | clair, sombre et police 200 % vus à l'écran ; contraste et daltonisme testés |
| J4 Cuisine | 2.0.0 | quantités dans l'étape, versement dans la cocotte, minuteurs | sonne app tuée ; réarmé après redémarrage et mise à jour ; saisie et photo gardées si Android arrête l'app |
| J5 Import par lien | 2.0.0 | partage depuis le navigateur, schema.org | une page Marmiton réelle importée ; pages types en test |
| J6 À table à… | 2.0.0 | ordonnanceur, frise, rappels | 300 menus tirés au sort en test ; rappel reçu à l'heure, app tuée |
| J7 Carnet et vitrine | 2.0.0 | carnet ; README réécrit | captures refaites |

J2 à J7 sortent ensemble en **2.0.0** : rien n'a été publié entre-temps.

## Reprise (prochaine session)
Mesuré sur émulateur, version Release : démarrage à froid 0,65 à 0,7 s, 90 Mo, APK 2,6 Mo (1.5 : 1,75 s et 360 Mo sur
téléphone, APK 71 Mo).

**Rien n'est poussé ni publié.** Les deux APK signés et leurs notes sont dans `.claude/outils/release-1.5.1/` et
`.claude/outils/release-2.0.0/` (hors dépôt). Dans l'ordre, avec l'accord de l'auteur :
1. `main` avance jusqu'à `correctif/1.5.1`, étiquette `v1.5.1`, push, Release.
2. Sur le téléphone : installer la 1.5.1, **faire une sauvegarde**, puis installer la 2.0.0. Pas de retour en arrière ensuite.
3. Une fois la 2.0.0 essayée : dater le CHANGELOG, fusionner `refonte/compose` dans `main`, étiquette `v2.0.0`, push, Release.

À vérifier sur le téléphone : fluidité de l'accueil et du versement (l'émulateur, sans carte graphique, ne permet pas d'en juger), sonnerie écran verrouillé, TalkBack à l'oreille,
mémoire et démarrage.

## Journal des décisions
| Décision | Raison |
|---|---|
| Quitter .NET MAUI (22/12/2026) | 1,75 s de démarrage, 360 Mo, pas d'élément partagé, aucun composant commun avec la famille |
| Garder `onl.nci.popote` et la clé | la 2.0 s'installe par-dessus la 1.x et garde les recettes |
| Reprise sur une copie, tout ou rien | l'ancienne base reste le dernier recours si quelque chose tourne mal |
| Base Room neuve plutôt que celle d'EF Core | schéma propre (photos par nom, portions par repas), et le même code relit les sauvegardes 1.x |
| Pas de Hilt | un seul module d'interface : `PopoteApp` suffit |
| Couvertures calculées, pas d'images embarquées | chaque recette a un visage, même saisie à la main ; rien à télécharger |
| Un ingrédient se verse à la **dernière** étape qui le cite | « émincer les oignons » ne les met pas encore dans la cocotte |
| « 10 à 15 min » lance 10 minutes | mieux vaut aller voir trop tôt |
| Une coche tient tant qu'il n'en faut pas plus | ajouter un plat ne doit pas effacer ce qui est déjà pris |
| Permission Internet pour l'import par lien | demandé le 22/12/2026 ; un seul usage, un réglage pour le couper |
| L'ordonnanceur ignore les fours et les feux | l'écran le dit ; à faire si deux plats se les disputent souvent |

## Plus tard
- [ ] Photo de la page lors d'un import par lien.
- [ ] Partager un menu « À table » ou une semaine.

## Hors périmètre
Compte, serveur, synchronisation ; nutrition (Kalos) ; stock du placard ; lecture de photos de livres ; iOS.
