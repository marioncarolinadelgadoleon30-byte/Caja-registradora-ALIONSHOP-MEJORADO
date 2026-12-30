package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val AlionLightColorScheme = lightColorScheme(
    primary = ChampagneBronze,
    onPrimary = SurfaceCream,
    primaryContainer = BronzeTint,
    onPrimaryContainer = DeepGraphite,
    secondary = DeepGraphite,
    onSecondary = WarmIvory,
    secondaryContainer = SurfaceMuted,
    onSecondaryContainer = DeepGraphite,
    tertiary = WarmTerracotta,
    onTertiary = SurfaceCream,
    tertiaryContainer = TerracottaTint,
    onTertiaryContainer = WarmTerracotta,
    background = WarmIvory,
    onBackground = DeepGraphite,
    surface = SurfaceCream,
    onSurface = DeepGraphite,
    surfaceVariant = SurfaceMuted,
    onSurfaceVariant = StoneGray,
    outline = BorderSoft,
    outlineVariant = SurfaceMuted,
    error = WarmTerracotta,
    onError = SurfaceCream,
    errorContainer = TerracottaTint,
    onErrorContainer = WarmTerracotta
)

val AlionShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun AlionShopTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = AlionLightColorScheme,
        typography = AlionTypography,
        shapes = AlionShapes,
        content = content
    )
}
