package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.HelpOutline
import androidx.compose.material.icons.outlined.TrendingDown
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.ProfitMarginEvaluator
import com.example.data.ProfitMarginLevel
import com.example.ui.theme.AmberGood
import com.example.ui.theme.AmberTint
import com.example.ui.theme.BorderSoft
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.DeepGraphite
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.SageTint
import com.example.ui.theme.StoneGray
import com.example.ui.theme.SurfaceCream
import com.example.ui.theme.SurfaceMuted
import com.example.ui.theme.TerracottaTint
import com.example.ui.theme.WarmTerracotta
import java.util.Locale

data class MarginVisualStyle(
    val contentColor: Color,
    val containerColor: Color,
    val borderColor: Color,
    val dotColor: Color,
    val icon: ImageVector
)

fun marginVisualStyle(level: ProfitMarginLevel): MarginVisualStyle = when (level) {
    ProfitMarginLevel.EXCELLENT -> MarginVisualStyle(
        contentColor = SageSuccess,
        containerColor = SageTint,
        borderColor = SageSuccess.copy(alpha = 0.42f),
        dotColor = SageSuccess,
        icon = Icons.Outlined.TrendingUp
    )
    ProfitMarginLevel.GOOD -> MarginVisualStyle(
        contentColor = AmberGood,
        containerColor = AmberTint,
        borderColor = AmberGood.copy(alpha = 0.42f),
        dotColor = AmberGood,
        icon = Icons.Outlined.CheckCircle
    )
    ProfitMarginLevel.BAD -> MarginVisualStyle(
        contentColor = WarmTerracotta,
        containerColor = TerracottaTint,
        borderColor = WarmTerracotta.copy(alpha = 0.48f),
        dotColor = WarmTerracotta,
        icon = Icons.Outlined.TrendingDown
    )
    ProfitMarginLevel.NO_COST -> MarginVisualStyle(
        contentColor = StoneGray,
        containerColor = SurfaceMuted,
        borderColor = BorderSoft,
        dotColor = StoneGray,
        icon = Icons.Outlined.HelpOutline
    )
}

fun formatMarginPercent(percent: Double, decimals: Int = 0): String {
    return if (decimals <= 0) {
        String.format(Locale.US, "%.0f%%", percent)
    } else {
        String.format(Locale.US, "%.${decimals}f%%", percent)
    }
}

@Composable
fun MarginHealthBadge(
    level: ProfitMarginLevel,
    marginPercent: Double? = null,
    decimals: Int = 0,
    showIcon: Boolean = true,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val style = marginVisualStyle(level)
    val labelText = when {
        level == ProfitMarginLevel.NO_COST -> level.label.uppercase()
        marginPercent != null -> "${formatMarginPercent(marginPercent, decimals)} · ${level.label.uppercase()}"
        else -> level.label.uppercase()
    }
    Surface(
        color = style.containerColor,
        shape = RoundedCornerShape(if (compact) 7.dp else 9.dp),
        border = BorderStroke(1.dp, style.borderColor),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 6.dp else 8.dp,
                vertical = if (compact) 2.5.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 3.dp else 4.dp)
        ) {
            if (showIcon) {
                Icon(
                    imageVector = style.icon,
                    contentDescription = "Margen ${level.label}",
                    tint = style.contentColor,
                    modifier = Modifier.size(if (compact) 11.dp else 13.dp)
                )
            }
            Text(
                text = labelText,
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 9.sp else 10.sp,
                letterSpacing = 0.2.sp,
                color = style.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/**
 * Segmented profit margin scale bar: Malo (<20%), Bueno (20–39%), Excelente (≥40%).
 * Uses a 0%..70% visual axis so retail margins in the common range stand out clearly.
 */
@Composable
fun MarginScaleBar(
    marginPercent: Double,
    level: ProfitMarginLevel,
    showLegend: Boolean = true,
    modifier: Modifier = Modifier
) {
    val style = marginVisualStyle(level)
    val maxAxis = 70f
    val badEndFraction = (ProfitMarginEvaluator.GOOD_THRESHOLD.toFloat() / maxAxis).coerceIn(0f, 1f)
    val goodEndFraction = (ProfitMarginEvaluator.EXCELLENT_THRESHOLD.toFloat() / maxAxis).coerceIn(0f, 1f)
    val markerFraction = (marginPercent.toFloat() / maxAxis).coerceIn(0f, 1f)

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        Canvas(
            modifier = Modifier
                .fillMaxWidth()
                .height(18.dp)
        ) {
            val w = size.width
            val h = size.height
            val trackH = 8.dp.toPx()
            val trackTop = (h - trackH) / 2f
            val gap = 3.dp.toPx()
            val corner = CornerRadius(trackH / 2f, trackH / 2f)

            val seg1W = (w * badEndFraction - gap / 2f).coerceAtLeast(0f)
            val seg2Start = w * badEndFraction + gap / 2f
            val seg2W = (w * (goodEndFraction - badEndFraction) - gap).coerceAtLeast(0f)
            val seg3Start = w * goodEndFraction + gap / 2f
            val seg3W = (w - seg3Start).coerceAtLeast(0f)

            drawRoundRect(
                color = WarmTerracotta.copy(alpha = if (level == ProfitMarginLevel.BAD) 0.9f else 0.28f),
                topLeft = Offset(0f, trackTop),
                size = Size(seg1W, trackH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = AmberGood.copy(alpha = if (level == ProfitMarginLevel.GOOD) 0.9f else 0.28f),
                topLeft = Offset(seg2Start, trackTop),
                size = Size(seg2W, trackH),
                cornerRadius = corner
            )
            drawRoundRect(
                color = SageSuccess.copy(alpha = if (level == ProfitMarginLevel.EXCELLENT) 0.9f else 0.28f),
                topLeft = Offset(seg3Start, trackTop),
                size = Size(seg3W, trackH),
                cornerRadius = corner
            )

            if (level != ProfitMarginLevel.NO_COST) {
                val outerR = 7.dp.toPx()
                val innerR = 4.dp.toPx()
                val cx = (w * markerFraction).coerceIn(outerR, (w - outerR).coerceAtLeast(outerR))
                val cy = h / 2f
                drawCircle(color = DeepGraphite, radius = outerR, center = Offset(cx, cy))
                drawCircle(color = SurfaceCream, radius = innerR, center = Offset(cx, cy))
                drawCircle(color = style.dotColor, radius = innerR * 0.62f, center = Offset(cx, cy))
            }
        }

        if (showLegend) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "Malo <20%",
                    fontFamily = ChakraPetchFamily,
                    fontWeight = if (level == ProfitMarginLevel.BAD) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 9.sp,
                    color = if (level == ProfitMarginLevel.BAD) WarmTerracotta else StoneGray
                )
                Text(
                    text = "Bueno 20–39%",
                    fontFamily = ChakraPetchFamily,
                    fontWeight = if (level == ProfitMarginLevel.GOOD) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 9.sp,
                    color = if (level == ProfitMarginLevel.GOOD) AmberGood else StoneGray
                )
                Text(
                    text = "Excelente ≥40%",
                    fontFamily = ChakraPetchFamily,
                    fontWeight = if (level == ProfitMarginLevel.EXCELLENT) FontWeight.Bold else FontWeight.Medium,
                    fontSize = 9.sp,
                    color = if (level == ProfitMarginLevel.EXCELLENT) SageSuccess else StoneGray
                )
            }
        }
    }
}
