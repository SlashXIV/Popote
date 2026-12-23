<p align="center">
  <img src="design/icon/popote-icon.svg" width="112" alt="Icône de Popote">
</p>

<h1 align="center">Popote</h1>

<p align="center"><b>Tes recettes, ta semaine, tes courses : tout reste dans ta cuisine.</b><br>
sans compte · sans cloud · sans publicité</p>

<p align="center">
  <img src="design/screenshots/liste.webp" width="200" alt="Accueil : le curry prévu ce soir en affiche, posé sur ses rayures, puis les recettes dans leurs couvertures dessinées">
  <img src="design/screenshots/detail.webp" width="200" alt="Fiche d’une recette : couverture dessinée, portions ajustables et bols posés sur le torchon du plat">
  <img src="design/screenshots/cuisson.webp" width="200" alt="Cuisson : le numéro de l’étape lisible de loin, la cocotte qui se remplit, l’ingrédient à verser et sa quantité, un minuteur en cours">
  <img src="design/screenshots/table.webp" width="200" alt="À table à 20 h : le déroulé de deux plats, heure par heure, chacun à ses rayures, et un ruban pour ce qui cuit tout seul">
</p>

---

Popote garde tes recettes, adapte les quantités, prépare les courses et t'accompagne aux fourneaux.
Tout tourne autour d'une image, la **mise en place** : un bol par ingrédient, avec ce qu'il contient vraiment,
posé sur un torchon.

## Ce qui la distingue

- **Chaque recette a un visage.** Sans photo, Popote dessine une couverture à partir de ses vrais ingrédients.
- **Et ses rayures.** Une par ingrédient, à sa couleur. On les retrouve dans la semaine, les courses et en cuisine :
  un plat se reconnaît d'un coup d'œil, et son nom est toujours écrit à côté.
- **L'étape sait ce qu'il faut.** En cuisine, chaque étape montre ses ingrédients et leurs quantités, trouvés
  dans ton texte. Plus besoin de revenir à la liste.
- **À table à 20 h.** Choisis un ou plusieurs plats et une heure : Popote dit quand lancer chaque étape pour que
  tout soit prêt en même temps, et te prévient.
- **Le carnet.** Chaque plat servi garde sa date et ta remarque, rappelée la fois suivante.

## Fonctionnalités

**Tes recettes**
- Recherche par titre ou ingrédient, tags, favoris, tri. Portions ajustables, toutes les quantités suivent.
- **Depuis un lien** : dans ton navigateur, Partager puis Popote. Tu relis avant d'enregistrer.
- **Avec une IA** : copie les consignes, colle la réponse. Une recette ou tout un carnet d'un coup.
- « Cuisiner avec » : touche ce que tu as, Popote range les recettes par nombre d'ingrédients manquants.

**En cuisine**
- Une étape à la fois, lisible de loin, écran maintenu allumé.
- Touche « 15 minutes » dans le texte : le minuteur part. Plusieurs à la fois, et ils sonnent app fermée.

**La semaine et les courses**
- Les repas de la semaine, avec leurs portions, en une liste de courses.
- « 1 kg » et « 250 g » de farine font « 1,25 kg ». Chaque article dit pour quel plat, dans l'ordre de ton magasin.

**Pour tout le monde**
- Clair ou sombre, ambiance *Expressive* ou *Sobre*, vibrations désactivables.
- Lisible avec TalkBack et en très grande police ; couleurs de rayon distinctes pour les daltoniens.
- Sauvegarde et restauration dans un fichier, photos comprises.

## Installer

Télécharge `Popote.apk` depuis la [dernière release](https://github.com/SlashXIV/Popote/releases/latest)
et ouvre-le sur ton téléphone (Android 8 ou plus). Les versions suivantes s'installent par-dessus,
sans perdre tes recettes : celles de Popote 1 sont reprises au premier lancement.

> Tu viens de la v1.0 ou de la v1.1 ? L'application est signée avec une nouvelle clé depuis la
> v1.2.0 : sauvegarde tes données, désinstalle l'ancienne version, installe la nouvelle puis
> restaure (détails dans les [notes de la v1.2.0](https://github.com/SlashXIV/Popote/releases/tag/v1.2.0)).

## Vie privée

- Internet sert à une seule chose : lire la page de recette que tu partages vers Popote. Un réglage le coupe.
- Aucun compte, aucune télémétrie, aucune publicité.
- Tes recettes et tes photos restent dans le stockage privé de l'application. Elles n'en sortent que
  si tu le décides : partage d'une recette, sauvegarde que tu enregistres où tu veux.
- L'import par IA passe par le presse-papiers : c'est toi qui colles les consignes dans l'IA de ton
  choix, Popote ne contacte rien.
- Les photos se prennent avec l'appareil photo du téléphone : Popote n'a pas la permission Caméra.
- Les recettes ne partent pas dans la sauvegarde cloud d'Android.

## Compiler

Prérequis : JDK 17 ou plus et le SDK Android.

```sh
./gradlew testDebugUnitTest :core:domain:test assembleDebug
```

Kotlin et Jetpack Compose, sans Material ; Room pour les données. Les versions 1.x étaient en .NET MAUI
(étiquettes `v1.*`).

## Crédits

Polices [Bricolage Grotesque](https://github.com/ateliertriay/bricolage),
[Inter](https://github.com/rsms/inter) et [Sofia Sans Condensed](https://github.com/lettersoup/Sofia-Sans),
sous licence SIL Open Font License 1.1 ([textes](design/fonts/)).

## Licence

[AGPL-3.0](LICENSE).
