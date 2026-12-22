# Le design de Popote 2.0

Planche validée le 22/12/2026 : https://claude.ai/artifact/Jkm6X3xogFYznAtRTs9G2t. Méthode : `atelier/DESIGN.md`.

## La métaphore : la mise en place
Avant de cuisiner, chaque ingrédient est pesé et rangé dans son bol. Dans Popote, le bol vu de dessus est
l'objet de base, avec ce qu'il contient vraiment (`ui/drawing/`) :

| Où | Ce que dit le bol |
|---|---|
| Couverture | les vrais ingrédients d'une recette sans photo ; même titre, même dessin |
| Fiche | un bol par ingrédient, plus ou moins rempli selon les portions |
| Cuisson | les bols de l'étape se versent dans la cocotte, qui montre où on en est |
| Courses, Cuisiner avec | vide = à prendre, plein = pris |
| Minuteur | le bol se vide avec le temps, puis déborde |

- `Looks` relie un nom d'ingrédient à une forme et une couleur ; un inconnu prend l'aspect de son rayon.
- Le hasard est tiré d'une graine (le nom) : un ingrédient se dessine toujours pareil.
- Les dessins sont calculés une fois, hors du fil d'interface, puis gardés en mémoire (`Drawn.kt`).

## Règles
- **Safran** : l'action principale, une seule par écran. **Aubergine** : sélection, actions secondaires.
- Le bord du bol a la couleur du **rayon** : c'est une donnée, et le nom est toujours écrit à côté.
- Pas de surtitre au-dessus d'un titre, pas de cartes imbriquées, pas de blanc ni de noir purs.
- Supprimer se fait tout de suite, avec « Annuler » juste après. Seule la restauration demande confirmation.
- Palettes et seuils (7:1, 4,5:1, 3:1, daltonisme) : `Colors.kt`, vérifiés par `PaletteTest`.
- Polices : Bricolage Grotesque (titres, actions, chiffres), Inter (texte), chiffres tabulaires.

## Six moments
Ouvrir une recette (la couverture vole), changer les portions (chiffres qui roulent, bols qui se remplissent),
étape suivante (on verse), minuteur (déborde trois fois), à table (l'assiette se pose), article pris (glisse vers
« Pris »). Tous déclenchés par un geste, coupables d'un appui, remplacés par un fondu en Sobre, absents si Android
supprime les animations.

## Accessibilité
- Une phrase par élément (« 200 grammes, farine »), titres de section, cibles d'au moins 48 dp.
- Au-delà de 140 % de police, les bols de la fiche et la frise « À table » passent en liste.
- Le minuteur s'annonce à la fin, jamais chaque seconde. L'ordre des rayons se règle avec des flèches.
