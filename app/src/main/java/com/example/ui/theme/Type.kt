package com.example.ui.theme

import android.content.Context
import android.graphics.Typeface
import androidx.annotation.FontRes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import androidx.core.content.res.ResourcesCompat
import com.example.R

val SpaceGroteskFontFamily = FontFamily(Font(R.font.space_grotesk, FontWeight.Normal))
val InterFontFamily = FontFamily(Font(R.font.inter, FontWeight.Normal))
val JetBrainsMonoFontFamily = FontFamily(Font(R.font.jetbrains_mono, FontWeight.Normal))
val PlayfairDisplayFontFamily = FontFamily(Font(R.font.playfair_display, FontWeight.Normal))
val PacificoFontFamily = FontFamily(Font(R.font.pacifico, FontWeight.Normal))
val OswaldFontFamily = FontFamily(Font(R.font.oswald, FontWeight.Normal))
val MontserratFontFamily = FontFamily(Font(R.font.montserrat, FontWeight.Normal))
val RobotoMonoFontFamily = FontFamily(Font(R.font.roboto_mono, FontWeight.Normal))
val CaveatFontFamily = FontFamily(Font(R.font.caveat, FontWeight.Normal))
val BebasNeueFontFamily = FontFamily(Font(R.font.bebas_neue, FontWeight.Normal))

data class CanvasFontOption(
  val id: String,
  val displayName: String,
  @FontRes val resId: Int?,
  val composeFamily: FontFamily,
)

object StudioFontRegistry {
  val fonts: List<CanvasFontOption> = listOf(
    CanvasFontOption("inter", "Inter", R.font.inter, InterFontFamily),
    CanvasFontOption("space_grotesk", "Space Grotesk", R.font.space_grotesk, SpaceGroteskFontFamily),
    CanvasFontOption("montserrat", "Montserrat", R.font.montserrat, MontserratFontFamily),
    CanvasFontOption("oswald", "Oswald", R.font.oswald, OswaldFontFamily),
    CanvasFontOption("bebas_neue", "Bebas Neue", R.font.bebas_neue, BebasNeueFontFamily),
    CanvasFontOption("playfair_display", "Playfair Display", R.font.playfair_display, PlayfairDisplayFontFamily),
    CanvasFontOption("pacifico", "Pacifico", R.font.pacifico, PacificoFontFamily),
    CanvasFontOption("caveat", "Caveat", R.font.caveat, CaveatFontFamily),
    CanvasFontOption("jetbrains_mono", "JetBrains Mono", R.font.jetbrains_mono, JetBrainsMonoFontFamily),
    CanvasFontOption("roboto_mono", "Roboto Mono", R.font.roboto_mono, RobotoMonoFontFamily),
    CanvasFontOption("sans_serif", "System Sans", null, FontFamily.SansSerif),
    CanvasFontOption("serif", "System Serif", null, FontFamily.Serif),
  )

  private val typefaceCache = mutableMapOf<String, Typeface>()

  fun byId(id: String): CanvasFontOption = fonts.firstOrNull { it.id == id } ?: fonts.first()

  fun getTypeface(context: Context, fontId: String, bold: Boolean, italic: Boolean): Typeface {
    val style = when {
      bold && italic -> Typeface.BOLD_ITALIC
      bold -> Typeface.BOLD
      italic -> Typeface.ITALIC
      else -> Typeface.NORMAL
    }
    val cacheKey = "$fontId:$style"
    typefaceCache[cacheKey]?.let { return it }

    val option = byId(fontId)
    val base: Typeface = when {
      option.resId != null -> ResourcesCompat.getFont(context, option.resId) ?: Typeface.SANS_SERIF
      fontId == "serif" -> Typeface.SERIF
      else -> Typeface.SANS_SERIF
    }
    val styled = Typeface.create(base, style)
    typefaceCache[cacheKey] = styled
    return styled
  }
}

val StudioTypography = Typography(
  displaySmall = TextStyle(
    fontFamily = SpaceGroteskFontFamily,
    fontWeight = FontWeight.Bold,
    fontSize = 24.sp,
    lineHeight = 30.sp,
  ),
  titleLarge = TextStyle(
    fontFamily = SpaceGroteskFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 18.sp,
    lineHeight = 24.sp,
  ),
  titleMedium = TextStyle(
    fontFamily = SpaceGroteskFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 15.sp,
    lineHeight = 20.sp,
  ),
  titleSmall = TextStyle(
    fontFamily = SpaceGroteskFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 13.sp,
    lineHeight = 18.sp,
  ),
  bodyMedium = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 18.sp,
  ),
  bodySmall = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Normal,
    fontSize = 11.sp,
    lineHeight = 15.sp,
  ),
  labelMedium = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 12.sp,
    lineHeight = 16.sp,
  ),
  labelSmall = TextStyle(
    fontFamily = JetBrainsMonoFontFamily,
    fontWeight = FontWeight.Medium,
    fontSize = 11.sp,
    lineHeight = 14.sp,
  ),
)
