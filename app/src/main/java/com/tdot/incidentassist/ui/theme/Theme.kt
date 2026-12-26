package com.tdot.incidentassist.ui.theme

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp

val TdotNavy = Color(0xFF0B1F3A)
val TdotNavyLight = Color(0xFF152E52)
val TdotSurface = Color(0xFF111827)
val TdotCard = Color(0xFF1C2636)
val TdotAmber = Color(0xFFF59E0B)
val TdotAmberLight = Color(0xFFFCD34D)
val TdotGreen = Color(0xFF22C55E)
val TdotRed = Color(0xFFEF4444)
val TdotBlue = Color(0xFF38BDF8)
val TdotBorder = Color(0xFF334155)
val TdotText = Color(0xFFF8FAFC)
val TdotTextMuted = Color(0xFFCBD5E1)

private val HighContrastColorScheme = darkColorScheme(
    primary = TdotAmber,
    onPrimary = Color(0xFF0B1120),
    secondary = TdotBlue,
    onSecondary = Color(0xFF0B1120),
    background = TdotSurface,
    onBackground = TdotText,
    surface = TdotCard,
    onSurface = TdotText,
    surfaceVariant = TdotNavyLight,
    onSurfaceVariant = TdotTextMuted,
    error = TdotRed,
    onError = Color.White,
    outline = TdotBorder
)

private val FieldTypography = Typography(
    titleLarge = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.Bold, color = TdotText),
    titleMedium = TextStyle(fontSize = 18.sp, fontWeight = FontWeight.Bold, color = TdotText),
    titleSmall = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.SemiBold, color = TdotText),
    bodyLarge = TextStyle(fontSize = 17.sp, fontWeight = FontWeight.Medium, lineHeight = 23.sp, color = TdotText),
    bodyMedium = TextStyle(fontSize = 15.sp, fontWeight = FontWeight.Normal, lineHeight = 21.sp, color = TdotTextMuted),
    labelLarge = TextStyle(fontSize = 16.sp, fontWeight = FontWeight.Bold)
)

@Composable
fun TdotRuralImsTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = HighContrastColorScheme,
        typography = FieldTypography,
        content = content
    )
}
