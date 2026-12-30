package com.example.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp

private val WorkTogetherColorScheme = lightColorScheme(
    primary = TomatoRed,
    onPrimary = WhitePure,
    primaryContainer = TomatoSoft,
    onPrimaryContainer = TomatoDeep,
    secondary = SageGreen,
    onSecondary = WhitePure,
    secondaryContainer = SageSoft,
    onSecondaryContainer = InkPrimary,
    tertiary = WarmAmber,
    onTertiary = WhitePure,
    tertiaryContainer = AmberSoft,
    onTertiaryContainer = InkPrimary,
    background = CreamBackground,
    onBackground = InkPrimary,
    surface = CardSurface,
    onSurface = InkPrimary,
    surfaceVariant = CreamSurface,
    onSurfaceVariant = InkSecondary,
    surfaceContainerLowest = CardSurface,
    surfaceContainerLow = CreamBackground,
    surfaceContainer = CreamSurface,
    surfaceContainerHigh = CreamSurfaceHigh,
    outline = HairlineBorder,
    outlineVariant = HairlineBorder
)

val WorkTogetherShapes = Shapes(
    extraSmall = RoundedCornerShape(10.dp),
    small = RoundedCornerShape(14.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(24.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun WorkTogetherTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = WorkTogetherColorScheme,
        typography = Typography,
        shapes = WorkTogetherShapes,
        content = content
    )
}
