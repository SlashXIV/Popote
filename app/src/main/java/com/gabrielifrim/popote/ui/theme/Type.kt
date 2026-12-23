package com.gabrielifrim.popote.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.gabrielifrim.popote.R

private val Poster = FontFamily(Font(R.font.bricolage_tight, FontWeight.ExtraBold))
private val Body = FontFamily(Font(R.font.inter_regular, FontWeight.Normal), Font(R.font.inter_medium, FontWeight.Medium), Font(R.font.inter_semibold, FontWeight.SemiBold))
private val Data = FontFamily(Font(R.font.sofia_semibold, FontWeight.SemiBold), Font(R.font.sofia_bold, FontWeight.Bold))

private const val TABULAR = "tnum" // un chiffre qui change ne déplace pas ses voisins

/** L'affiche : ce qui se lit de loin. L'interligne serré tient parce que la police est large de hampe et courte de jambage. */
private fun poster(size: Int, line: TextUnit = .94.em) = TextStyle(
    fontFamily = Poster, fontWeight = FontWeight.ExtraBold, fontSize = size.sp, lineHeight = line, letterSpacing = (-.015).em, lineBreak = LineBreak.Heading, hyphens = Hyphens.Auto, fontFeatureSettings = TABULAR,
)

private fun data(size: Int, weight: FontWeight = FontWeight.SemiBold) = TextStyle(fontFamily = Data, fontWeight = weight, fontSize = size.sp, lineHeight = 1.15.em, fontFeatureSettings = TABULAR)

/** Un chiffre géant : l'étape, l'heure du repas. Il se lit déjà de loin et ne suit pas la police du système, qui le ferait déborder. */
@Composable
fun numeral(size: Dp): TextStyle = PopoteTheme.type.counter.copy(fontSize = with(LocalDensity.current) { size.toSp() })

/** Styles nommés par usage, pas par taille. */
@Immutable
data class PopoteType(
    /** Le nom d'un plat, ou celui d'un onglet. */
    val poster: TextStyle = poster(60),
    /** Le titre d'un écran ouvert depuis un autre. */
    val page: TextStyle = poster(44),
    /** Une partie d'écran, une feuille. */
    val title: TextStyle = poster(32),
    /** Un plat dans une liste, un rayon, une action secondaire. */
    val name: TextStyle = poster(25, 1.em),
    val action: TextStyle = poster(29, 1.em),
    /** Le nombre de portions : les chiffres roulent. */
    val counter: TextStyle = poster(56, 1.1.em),
    /** L'étape en cuisine : lisible à un mètre. */
    val step: TextStyle = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 28.sp, lineHeight = 1.3.em, lineBreak = LineBreak.Paragraph, hyphens = Hyphens.Auto),
    val body: TextStyle = TextStyle(fontFamily = Body, fontSize = 16.sp, lineHeight = 1.45.em, lineBreak = LineBreak.Paragraph),
    val strong: TextStyle = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 16.sp, lineHeight = 1.3.em, lineBreak = LineBreak.Paragraph, hyphens = Hyphens.Auto),
    val small: TextStyle = TextStyle(fontFamily = Body, fontSize = 14.sp, lineHeight = 1.35.em),
    val label: TextStyle = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 13.sp, lineHeight = 1.3.em, lineBreak = LineBreak.Paragraph, hyphens = Hyphens.Auto),
    /** Une durée, une date, un nombre de portions : la précision sous un titre. */
    val data: TextStyle = data(19),
    /** Une quantité : on la cherche avant le nom. */
    val figure: TextStyle = data(23, FontWeight.Bold),
    /** Un temps qui passe, un jour de la semaine où l'on cuisine. */
    val clock: TextStyle = data(42, FontWeight.Bold).copy(letterSpacing = (-.03).em), // à cette taille, la chasse fixe s'écarte
    /** Aujourd'hui, dans la semaine : le seul jour en grand. */
    val today: TextStyle = data(56, FontWeight.Bold).copy(letterSpacing = (-.03).em),
)
