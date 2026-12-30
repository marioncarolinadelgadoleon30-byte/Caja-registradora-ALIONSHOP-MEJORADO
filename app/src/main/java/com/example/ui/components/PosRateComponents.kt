package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.WholesaleRateType
import com.example.ui.theme.AmberGood
import com.example.ui.theme.AmberTint
import com.example.ui.theme.BronzeTint
import com.example.ui.theme.ChakraPetchFamily
import com.example.ui.theme.ChampagneBronze
import com.example.ui.theme.DeepGraphite
import com.example.ui.theme.SageSuccess
import com.example.ui.theme.SageTint

data class WholesaleRateVisualStyle(
    val contentColor: Color,
    val containerColor: Color,
    val borderColor: Color
)

fun wholesaleRateStyle(type: WholesaleRateType): WholesaleRateVisualStyle = when (type) {
    WholesaleRateType.BCV -> WholesaleRateVisualStyle(
        contentColor = DeepGraphite,
        containerColor = BronzeTint,
        borderColor = ChampagneBronze.copy(alpha = 0.7f)
    )
    WholesaleRateType.EFECTIVO -> WholesaleRateVisualStyle(
        contentColor = SageSuccess,
        containerColor = SageTint,
        borderColor = SageSuccess.copy(alpha = 0.45f)
    )
    WholesaleRateType.BINANCE -> WholesaleRateVisualStyle(
        contentColor = AmberGood,
        containerColor = AmberTint,
        borderColor = AmberGood.copy(alpha = 0.45f)
    )
}

@Composable
fun WholesaleRateBadge(
    type: WholesaleRateType,
    textOverride: String? = null,
    compact: Boolean = false,
    modifier: Modifier = Modifier
) {
    val style = wholesaleRateStyle(type)
    Surface(
        color = style.containerColor,
        shape = RoundedCornerShape(if (compact) 7.dp else 9.dp),
        border = BorderStroke(1.dp, style.borderColor),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(
                horizontal = if (compact) 7.dp else 9.dp,
                vertical = if (compact) 2.5.dp else 4.dp
            ),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center
        ) {
            Text(
                text = textOverride ?: type.shortLabel.uppercase(),
                fontFamily = ChakraPetchFamily,
                fontWeight = FontWeight.Bold,
                fontSize = if (compact) 11.sp else 11.5.sp,
                letterSpacing = 0.3.sp,
                color = style.contentColor,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
