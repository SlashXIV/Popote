# Le design de Popote 2.0

Planche validée le 23/12/2026 : https://claude.ai/artifact/6HfLKM1fcRmmF35PoeNPpi (choix préalables :
https://claude.ai/artifact/GR5ZRnXzCzdKyF3C3veip5). Méthode : `atelier/DESIGN.md`.

## La métaphore : la mise en place, sur son torchon
Chaque ingrédient est rangé dans son bol, vu de dessus, avec ce qu'il contient vraiment (`ui/drawing/`). Les bols se posent
sur un torchon, et **le torchon est la page**.

**La signature : les rayures d'une recette** (`ui/drawing/Stripes.kt`). Une rayure par ingrédient, dans l'ordre de la recette,
à la couleur de son aspect (`Looks`) :

| Règle | Pourquoi |
|---|---|
| large pour ce qui se coupe ou se compte, fine pour une poudre ou un liquide | le rythme d'un vrai torchon ; la largeur ne dit **pas** la quantité |
| une chair pâle prend la couleur de sa peau, sinon un liseré | riz, lait et farine ont la couleur du lin |
| la suite, puis son reflet | un torchon est symétrique ; la bande garde le même dessin à toute largeur |

| Écran | Ce que font les rayures |
|---|---|
| Accueil, fiche | l'ourlet sous la couverture ; le torchon dessiné dans la couverture porte les mêmes |
| Bols (fiche, cuisson, servi) | les lisières du torchon sur lequel ils sont posés |
| Cuisiner avec | une rayure de lisière par ingrédient choisi, dans l'ordre où on l'a pris |
| Semaine | un jour prévu est tissé, un jour libre reste nu ; deux plats le même jour se partagent la bande |
| Cuisiner, courses | un pan par étape, un fil par article : ils se tissent à mesure |
| À table | le ruban d'une cuisson qui tourne toute seule |
| Écrire, lecture d'une page | l'ourlet sous la couverture : une rayure de plus à chaque ingrédient |
| Coller un texte | la bande sous chaque recette reconnue |
| Réglages, premier lancement | rien : le lin, l'ourlet neutre et les lettres suffisent |

**Les fils** (`Threads`) gardent chacun leur place, dans l'ordre du magasin. Au-delà de seize ils passent sur deux rangs, quatre
au plus : trop étroits, ils ressemblaient à des caractères manquants. En cuisine, un pan se tisse de ce qu'on vient de verser ;
une étape sans ingrédient ne laisse qu'un fil aubergine.

**La semaine** montre d'abord ses sept jours : la couverture d'aujourd'hui prend la place qui reste, et s'efface sous 56 dp.

Une rayure n'est jamais la seule information : le nom est toujours écrit à côté.

## Règles
- **Aubergine** en grande zone (`zone`) : titres d'écran, plat du soir, minuteur. **Safran** (`highlight`) : l'action
  principale, une seule par écran, et l'étape en cours.
- **Trois formes** : droit (zones, bandes, couvertures), 14 dp (boutons, champs, feuilles), rond (bols, boutons sur image).
- **Trois polices** : Bricolage Grotesque resserrée pour ce qui se lit de loin, Inter pour ce qui se lit de près, Sofia Sans
  Condensed pour les heures, durées et quantités. Styles nommés par usage dans `Type.kt`.
- **Chiffres géants** (`numeral`) : l'étape, l'heure du repas, le nombre de fois. Taille fixe, ils ne suivent pas la police du
  système : déjà lisibles de loin, ils déborderaient.
- **Un titre s'écrit en affiche**, souligné au lieu d'encadré (`Field(underlined)`). Son exemple est une consigne, en plus pâle : à
  cette taille, un exemple se lirait comme une réponse déjà donnée.
- **Une erreur ne ressemble jamais à un vide** : pas de bol, la cause sous le champ, puis la suite. Elle s'efface dès qu'on corrige.
- En pesant, on cherche le chiffre : la quantité passe avant le nom.
- Le bord d'un bol a la couleur du **rayon** : c'est une donnée. Pas de surtitre au-dessus d'un titre, pas de cartes, pas de
  blanc ni de noir purs, pas de fausse couture ni de tissu sous un texte.
- Supprimer se fait tout de suite, avec « Annuler » juste après. Seule la restauration demande confirmation.
- Palettes et seuils (7:1, 4,5:1, 3:1, daltonisme) : `Colors.kt`, vérifiés par `PaletteTest`.
- Logo inchangé : la panse du P est un bol vu de dessus.

## Six moments, et un passage
Ouvrir une recette (la couverture et son ourlet volent), changer les portions (chiffres qui roulent, bols qui se remplissent),
étape suivante (on verse, le pan se tisse), minuteur (déborde trois fois), à table (le torchon se déplie, l'assiette se pose),
article pris (le fil se tisse, la ligne glisse vers « Pris »).

**Le passage** : entre deux écrans, un ourlet traverse de droite à gauche et découvre la page ; au retour il repart d'où il venait, et
suit le doigt pendant le geste d'Android (`Modifier.unveiled`). Entre l'accueil et une fiche, c'est la couverture qui vole : pas
d'ourlet. Celle des deux pages qui est dessous reste entière, jamais deux textes à demi effacés.

Tous déclenchés par un geste, coupables d'un appui, remplacés par un fondu en Sobre, absents si Android supprime les
animations.

## Accessibilité
- Une phrase par élément (« 200 grammes, farine »), titres de section, cibles d'au moins 48 dp.
- Au-delà de 140 % de police, les bols de la fiche et la frise « À table » passent en liste, ceux de « Cuisiner avec » se mettent
  à deux par rang, et les courses n'écrivent plus que le nom des plats.
- Le minuteur s'annonce à la fin, jamais chaque seconde. L'ordre des rayons se règle avec des flèches.
