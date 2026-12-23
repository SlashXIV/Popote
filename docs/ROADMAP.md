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
**2.0.0 installée sur le téléphone le 23/12/2026** par-dessus la 1.5.1 : 5 recettes, 2 photos et réglages repris, sauvegarde
faite juste avant. Mesuré dessus, version Release : démarrage à froid 0,16 s, 1 image en retard sur 1 112 au défilement,
286 Mo après défilement, APK 2,6 Mo (1.5 : 1,75 s, 360 Mo, 71 Mo).

**La refonte visuelle est finie et `main` l'a rejointe le 23/12/2026.** Reste à sortir la 2.0.0 une fois essayée sur le téléphone,
avec l'accord de l'auteur, action par action : étiquette `v2.0.0`, release avec `Popote.apk` signé, description et sujets du dépôt
(ils parlent encore de .NET MAUI). D'ici là, le lien d'installation du README mène à la 1.5.0. Notes de version prêtes dans `.claude/outils/release-2.0.0/` (hors dépôt),
avec l'APK signé. La 1.5.1 n'est pas à publier à part : la 2.0.0 contient ses corrections.

À vérifier sur le téléphone : fluidité des onglets, versement en cuisine, sonnerie écran verrouillé, prise de photo, TalkBack à
l'oreille.

## Refonte visuelle « le torchon »
Branche `refonte/visuelle`, finie. Avis de l'auteur après installation (23/12/2026) : design **très simpliste comparé à Topo, Hora
et Dromos**. Constat sur captures : titres à peine plus forts que le texte, pas de police de données, neuf rayons d'arrondi,
et la mise en place enfermée dans les images.

**Direction** : les bols restent, et se posent sur un torchon qui devient la page. **Chaque recette a ses rayures**, une par
ingrédient, à sa couleur, et on les retrouve sur tous les écrans.

| Décidé le 23/12/2026 | |
|---|---|
| Intouchable | bols et couvertures dessinés, sauf les rayures de leur torchon (accord du 23/12/2026) |
| Ampleur | habillage et composition de chaque écran ; onglets, fonctions et logique inchangés |
| Sortie | une seule, en 2.0.0 ; schéma Room figé, la 2.0.0 tourne déjà avec les vraies recettes |

| Jalon | Contenu | État |
|---|---|---|
| R0 | état des lieux, 13 écrans capturés en clair et sombre (`.claude/outils/refonte/avant/`) | fait |
| R1 | planche des choix (https://claude.ai/artifact/GR5ZRnXzCzdKyF3C3veip5) : Bricolage resserrée, aubergine en grandes zones, rayures en travers, torchon des couvertures aux rayures du plat | choisi par l'auteur le 23/12/2026 |
| R2 | planche complète : https://claude.ai/artifact/6HfLKM1fcRmmF35PoeNPpi (source `.claude/outils/refonte/complete/`) | validée le 23/12/2026 : logo inchangé, passage en ourlet entre les écrans |
| R3 | fondations : couleurs, trois polices, trois formes (`Shapes.kt`), rayures et torchon (`Stripes.kt`), zone aubergine (`OnZone`, `ZoneHeader`), composants ; écrans raccordés, pas encore recomposés | fait le 23/12/2026, 10 tests dans `:app` dont 2 pour les rayures, 200 % et téléphone couché vus à l'écran |
| R4 | accueil : plat du soir en affiche, recettes bord à bord, filtres en mots soulignés ; fiche : quantité avant le nom, bols sur le torchon du plat, barre pleine au défilement | fait le 23/12/2026 ; 200 %, téléphone couché et sans animations vus à l'écran ; défilement au moins aussi fluide qu'avant (émulateur) |
| R5 | semaine : les sept jours d’un coup, aujourd’hui en grand, jours prévus tissés ; courses : un fil par article, le rayon à la couleur de ses bols, les plats à leurs rayures ; moment « article pris » | fait le 23/12/2026 ; 200 %, petit écran, téléphone couché, Sobre et sans animations vus à l’écran ; la liste ne saute plus quand on prend son premier article |
| R6 | Cuisiner : un pan par étape, le numéro lisible de loin, la cocotte en grand, le minuteur sur sa zone ; À table : l’heure en affiche, un ruban par cuisson aux rayures du plat (plus de couleurs en dur) ; servi et carnet ; moments « étape suivante » et « à table » | fait le 23/12/2026 ; 200 %, téléphone couché avec deux minuteurs et étape en cours vus à l’écran |
| R7 | Écrire : le titre en affiche, la couverture et ses rayures qui se complètent à chaque ingrédient ; imports : la recette lue déjà dessinée, l’erreur sur le champ, les recettes reconnues à cocher ; Cuisiner avec : chaque choix tisse sa rayure dans les lisières ; Réglages ; premier lancement et échec de reprise | fait le 23/12/2026 ; 200 %, téléphone couché, 320 dp, photo et vraie page Marmiton vus à l’écran |
| R8 | passage en ourlet entre les écrans, qui suit le doigt au geste de retour ; les six moments relus au ralenti : la fiche se pose sous la couverture en vol, les bols ne se posent qu’à l’ouverture | fait le 23/12/2026 ; geste annulé, Sobre et animations coupées vus à l’écran ; aussi fluide qu’avant (émulateur) |
| R9 | vitrine : quatre captures refaites, README et journal des versions ; puis sortie 2.0.0 avec l'accord de l'auteur | vitrine faite et `main` avancé le 23/12/2026 ; sortie à venir |

Chaque jalon s'arrête sur des captures montrées à l'auteur.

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
