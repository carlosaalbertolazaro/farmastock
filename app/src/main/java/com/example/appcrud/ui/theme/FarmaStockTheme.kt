package com.example.appcrud.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val TealPrimary = Color(0xFF00695C)
val TealDark = Color(0xFF004D40)
val TealContainer = Color(0xFFE0F2F1)
val OnTealContainer = Color(0xFF00251A)
val BackgroundSurface = Color(0xFFF4F7F6)
val CardSurface = Color(0xFFFFFFFF)
val TextPrimary = Color(0xFF102027)
val TextSecondary = Color(0xFF546E7A)
val FefoGreenBg = Color(0xFFE8F5E9)
val FefoGreenText = Color(0xFF1B5E20)
val FefoAmberBg = Color(0xFFFFF3E0)
val FefoAmberText = Color(0xFFE65100)
val FefoRedBg = Color(0xFFFFEBEE)
val FefoRedText = Color(0xFFC62828)

private val FarmaLightColors = lightColorScheme(
    primary = TealPrimary,
    onPrimary = Color.White,
    primaryContainer = TealContainer,
    onPrimaryContainer = OnTealContainer,
    secondary = Color(0xFF00838F),
    onSecondary = Color.White,
    background = BackgroundSurface,
    onBackground = TextPrimary,
    surface = CardSurface,
    onSurface = TextPrimary,
    error = FefoRedText,
)

val FarmaTypography = Typography(
    headlineSmall = TextStyle(
        fontWeight = FontWeight.Bold,
        fontSize = 22.sp,
        lineHeight = 28.sp,
    ),
    titleMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
    ),
    bodyMedium = TextStyle(
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
    ),
    labelMedium = TextStyle(
        fontWeight = FontWeight.SemiBold,
        fontSize = 12.sp,
        lineHeight = 16.sp,
    ),
)

@Composable
fun FarmaStockTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = FarmaLightColors,
        typography = FarmaTypography,
        content = content,
    )
}
