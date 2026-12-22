package com.gabrielifrim.popote.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.Hyphens
import androidx.compose.ui.text.style.LineBreak
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.gabrielifrim.popote.R

private val Poster = FontFamily(Font(R.font.bricolage_bold, FontWeight.Bold), Font(R.font.bricolage_extrabold, FontWeight.ExtraBold))
private val Body = FontFamily(Font(R.font.inter_regular, FontWeight.Normal), Font(R.font.inter_medium, FontWeight.Medium), Font(R.font.inter_semibold, FontWeight.SemiBold))

private const val TABULAR = "tnum" // un chiffre qui change ne déplace pas ses voisins

/** Styles nommés par usage, pas par taille. */
@Immutable
data class PopoteType(
    /** Titre d'écran ou de recette. */
    val poster: TextStyle = TextStyle(fontFamily = Poster, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 32.sp, letterSpacing = (-0.02).em, lineBreak = LineBreak.Heading),
    val title: TextStyle = TextStyle(fontFamily = Poster, fontWeight = FontWeight.Bold, fontSize = 21.sp, lineHeight = 25.sp, letterSpacing = (-0.01).em, lineBreak = LineBreak.Heading),
    val section: TextStyle = TextStyle(fontFamily = Poster, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 21.sp),
    val action: TextStyle = TextStyle(fontFamily = Poster, fontWeight = FontWeight.Bold, fontSize = 17.sp, lineHeight = 21.sp),
    /** L'étape en cuisine : lisible à un mètre. */
    val step: TextStyle = TextStyle(fontFamily = Body, fontWeight = FontWeight.Medium, fontSize = 24.sp, lineHeight = 33.sp, lineBreak = LineBreak.Paragraph, hyphens = Hyphens.Auto),
    val body: TextStyle = TextStyle(fontFamily = Body, fontSize = 16.sp, lineHeight = 24.sp, lineBreak = LineBreak.Paragraph),
    val strong: TextStyle = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, lineHeight = 20.sp),
    val small: TextStyle = TextStyle(fontFamily = Body, fontSize = 14.sp, lineHeight = 19.sp),
    val label: TextStyle = TextStyle(fontFamily = Body, fontWeight = FontWeight.SemiBold, fontSize = 12.sp, lineHeight = 16.sp),
    val quantity: TextStyle = TextStyle(fontFamily = Body, fontSize = 14.sp, lineHeight = 19.sp, fontFeatureSettings = TABULAR),
    val counter: TextStyle = TextStyle(fontFamily = Poster, fontWeight = FontWeight.ExtraBold, fontSize = 30.sp, lineHeight = 34.sp, fontFeatureSettings = TABULAR),
)
