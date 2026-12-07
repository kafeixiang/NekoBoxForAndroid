package io.nekohasekai.sagernet.utils

import android.content.Context
import android.content.res.ColorStateList
import android.content.res.Configuration
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.util.TypedValue
import androidx.annotation.AttrRes
import androidx.core.graphics.ColorUtils
import io.nekohasekai.sagernet.R

data class DashboardPalette(
    val isNight: Boolean,
    val primary: Int,
    val readableAccent: Int,
    val onPrimary: Int,
    val canvasBg: Int,
    val cardBg: Int,
    val cardTintedBg: Int,
    val cardStroke: Int,
    val pillTrackBg: Int,
    val textPrimary: Int,
    val textSecondary: Int,
    val directColor: Int,
    val donutSecondaryColor: Int,
    val protocolBadgeBg: Int,
    val protocolBadgeText: Int,
    val warningBadgeBg: Int,
    val warningBadgeText: Int,
    val dangerColor: Int,
)

object DashboardThemeColors {

    fun resolve(context: Context): DashboardPalette {
        val isNight = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES

        val rawPrimary = resolveAttrColor(context, androidx.appcompat.R.attr.colorPrimary, Color.parseColor("#EC407A"))
        val elevatedSurface = resolveAttrColor(context, R.attr.cardElevatedSurfaceColor, rawPrimary)
        val baseBackground = resolveAttrColor(context, android.R.attr.colorBackground, if (isNight) Color.parseColor("#121212") else Color.WHITE)
        val surfaceColor = resolveAttrColor(context, com.google.android.material.R.attr.colorSurface, if (isNight) Color.parseColor("#1E1E1E") else Color.WHITE)
        val textPrimary = resolveAttrColor(context, android.R.attr.textColorPrimary, if (isNight) Color.WHITE else Color.parseColor("#1F1F1F"))
        val textSecondary = resolveAttrColor(context, android.R.attr.textColorSecondary, if (isNight) Color.parseColor("#A1A1AA") else Color.parseColor("#6E6E77"))

        // Soft theme-tinted page canvas & card surfaces derived from each NekoBox theme
        val canvasBg = if (isNight) {
            ColorUtils.blendARGB(Color.parseColor("#101116"), elevatedSurface, 0.42f)
        } else {
            ColorUtils.blendARGB(baseBackground, elevatedSurface, 0.72f)
        }

        val cardBg = if (isNight) {
            ColorUtils.blendARGB(Color.parseColor("#181A22"), elevatedSurface, 0.30f)
        } else {
            surfaceColor
        }

        // Ensure accent stays vibrant while remaining legible against cardBg across all 22 themes
        val readableAccent = ensureAccentContrast(rawPrimary, cardBg, isNight)
        val primaryFill = adjustFillForLightness(rawPrimary, isNight)
        val onPrimary = if (ColorUtils.calculateContrast(Color.WHITE, primaryFill) >= 2.05) {
            Color.WHITE
        } else {
            Color.parseColor("#1C1B1F")
        }

        val cardTintedBg = ColorUtils.blendARGB(cardBg, readableAccent, if (isNight) 0.14f else 0.065f)
        val cardStroke = ColorUtils.setAlphaComponent(readableAccent, if (isNight) 46 else 34)
        val pillTrackBg = ColorUtils.blendARGB(cardBg, readableAccent, if (isNight) 0.22f else 0.11f)

        // Direct traffic chart hue: calm emerald/teal, shifted to sky blue if theme itself is green/teal
        val primaryHsl = FloatArray(3)
        ColorUtils.colorToHSL(readableAccent, primaryHsl)
        val primaryIsGreenish = primaryHsl[1] > 0.2f && primaryHsl[0] in 95f..195f
        val directColor = when {
            primaryIsGreenish && isNight -> Color.parseColor("#38BDF8")
            primaryIsGreenish -> Color.parseColor("#0288D1")
            isNight -> Color.parseColor("#34D399")
            else -> Color.parseColor("#00897B")
        }

        // Harmonious analogous secondary hue for Donut download arc (-52deg avoids muddy brown on pink/red)
        val secHsl = primaryHsl.copyOf()
        if (secHsl[1] < 0.15f) {
            // Achromatic theme (Black / Grey): pair slate with cool indigo-blue
            secHsl[0] = 215f
            secHsl[1] = 0.55f
            secHsl[2] = if (isNight) 0.65f else 0.52f
        } else {
            secHsl[0] = (secHsl[0] - 52f + 360f) % 360f
            secHsl[1] = secHsl[1].coerceIn(0.48f, 0.78f)
            secHsl[2] = if (isNight) 0.64f else 0.48f
        }
        val donutSecondaryColor = ColorUtils.HSLToColor(secHsl)

        val protocolBadgeBg = if (isNight) Color.parseColor("#132D26") else Color.parseColor("#EAF8F2")
        val protocolBadgeText = if (isNight) Color.parseColor("#4ADE80") else Color.parseColor("#0F8A5F")
        val warningBadgeBg = if (isNight) Color.parseColor("#2F2414") else Color.parseColor("#FFF4E5")
        val warningBadgeText = if (isNight) Color.parseColor("#FBBF24") else Color.parseColor("#C26D00")
        val dangerColor = if (isNight) Color.parseColor("#F87171") else Color.parseColor("#E53935")

        return DashboardPalette(
            isNight = isNight,
            primary = primaryFill,
            readableAccent = readableAccent,
            onPrimary = onPrimary,
            canvasBg = canvasBg,
            cardBg = cardBg,
            cardTintedBg = cardTintedBg,
            cardStroke = cardStroke,
            pillTrackBg = pillTrackBg,
            textPrimary = textPrimary,
            textSecondary = textSecondary,
            directColor = directColor,
            donutSecondaryColor = donutSecondaryColor,
            protocolBadgeBg = protocolBadgeBg,
            protocolBadgeText = protocolBadgeText,
            warningBadgeBg = warningBadgeBg,
            warningBadgeText = warningBadgeText,
            dangerColor = dangerColor,
        )
    }

    fun roundedDrawable(
        fillColor: Int,
        radiusPx: Float,
        strokeColor: Int = Color.TRANSPARENT,
        strokeWidthPx: Int = 0,
    ): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = radiusPx
            setColor(fillColor)
            if (strokeWidthPx > 0 && strokeColor != Color.TRANSPARENT) {
                setStroke(strokeWidthPx, strokeColor)
            }
        }
    }

    fun circleDrawable(fillColor: Int): GradientDrawable {
        return GradientDrawable().apply {
            shape = GradientDrawable.OVAL
            setColor(fillColor)
        }
    }

    fun buildSwitchThumbTint(palette: DashboardPalette): ColorStateList {
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(),
        )
        val uncheckedThumb = if (palette.isNight) Color.parseColor("#9CA3AF") else Color.WHITE
        val colors = intArrayOf(palette.primary, uncheckedThumb)
        return ColorStateList(states, colors)
    }

    fun buildSwitchTrackTint(palette: DashboardPalette): ColorStateList {
        val states = arrayOf(
            intArrayOf(android.R.attr.state_checked),
            intArrayOf(),
        )
        val checkedTrack = ColorUtils.setAlphaComponent(palette.primary, 110)
        val uncheckedTrack = if (palette.isNight) Color.parseColor("#374151") else Color.parseColor("#D1D5DB")
        return ColorStateList(states, intArrayOf(checkedTrack, uncheckedTrack))
    }

    private fun resolveAttrColor(context: Context, @AttrRes attr: Int, fallback: Int): Int {
        val tv = TypedValue()
        if (!context.theme.resolveAttribute(attr, tv, true)) return fallback
        return if (tv.resourceId != 0) {
            runCatching { context.getColor(tv.resourceId) }.getOrDefault(tv.data)
        } else {
            tv.data
        }
    }

    private fun ensureAccentContrast(color: Int, background: Int, isNight: Boolean): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        // If monochrome dark grey/black theme on dark background, lift lightness for crisp visibility
        if (hsl[1] < 0.1f) {
            return if (isNight) Color.parseColor("#9CA3AF") else Color.parseColor("#374151")
        }
        var candidate = color
        if (ColorUtils.calculateContrast(candidate, background) < 2.3) {
            hsl[2] = if (isNight) {
                maxOf(hsl[2], 0.66f)
            } else {
                minOf(hsl[2], 0.46f)
            }
            candidate = ColorUtils.HSLToColor(hsl)
        }
        return candidate
    }

    private fun adjustFillForLightness(color: Int, isNight: Boolean): Int {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color, hsl)
        if (hsl[1] < 0.1f && isNight) {
            return Color.parseColor("#4B5563")
        }
        return color
    }
}
