package com.example.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val NakulRedWhiteColorScheme = lightColorScheme(
    primary = AirtelRed,
    onPrimary = PureWhite,
    primaryContainer = AirtelRedSoft,
    onPrimaryContainer = AirtelRedDeep,
    secondary = AirtelRedDark,
    onSecondary = PureWhite,
    secondaryContainer = SoftBlushSurface,
    onSecondaryContainer = AirtelRedDark,
    tertiary = StatusDutyBlue,
    onTertiary = PureWhite,
    tertiaryContainer = StatusDutyBlueBg,
    onTertiaryContainer = StatusDutyBlue,
    background = SnowCanvas,
    onBackground = InkCharcoal,
    surface = PureWhite,
    onSurface = InkCharcoal,
    surfaceVariant = SoftBlushSurface,
    onSurfaceVariant = SlateMuted,
    outline = OutlineRose,
    outlineVariant = ColorTokens.SubtleBorder,
    error = AirtelRedDark,
    onError = PureWhite,
    errorContainer = StatusSuspendedRedBg,
    onErrorContainer = StatusSuspendedRed
)

private object ColorTokens {
    val SubtleBorder = androidx.compose.ui.graphics.Color(0xFFF3E4E5)
}

val NakulShapes = Shapes(
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(22.dp),
    extraLarge = RoundedCornerShape(28.dp)
)

@Composable
fun RpBoyAdminTheme(
    isBengali: Boolean = false,
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = NakulRedWhiteColorScheme,
        typography = buildAppTypography(isBengali),
        shapes = NakulShapes,
        content = content
    )
}
