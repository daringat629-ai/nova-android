package com.finwise.app.presentation.theme

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

val Green = Color(0xFF1B8A5A)
val IncomeColor = Color(0xFF2E9D5F)
val ExpenseColor = Color(0xFFE5484D)
val WarningColor = Color(0xFFF5A524)

private val Light = lightColorScheme(
    primary = Green, onPrimary = Color.White, primaryContainer = Color(0xFFC8F0DA), onPrimaryContainer = Color(0xFF00391F),
    secondary = Color(0xFF3D6A55), secondaryContainer = Color(0xFFD5E8DC), tertiary = Color(0xFF2B6A8A),
    background = Color(0xFFF6F8F7), surface = Color(0xFFF6F8F7), surfaceVariant = Color(0xFFE3EAE6),
    surfaceContainer = Color(0xFFFFFFFF), surfaceContainerHigh = Color(0xFFEEF3F0), error = ExpenseColor,
)
private val Dark = darkColorScheme(
    primary = Color(0xFF5FD69A), onPrimary = Color(0xFF00391F), primaryContainer = Color(0xFF0F5A3A), onPrimaryContainer = Color(0xFFC8F0DA),
    secondary = Color(0xFFB9CCC0), secondaryContainer = Color(0xFF2A3F33), tertiary = Color(0xFF8CCDF0),
    background = Color(0xFF0E1412), surface = Color(0xFF0E1412), surfaceVariant = Color(0xFF26302B),
    surfaceContainer = Color(0xFF171F1B), surfaceContainerHigh = Color(0xFF1F2924), error = Color(0xFFFF6B6F),
)

@Composable
fun FinWiseTheme(darkTheme: Boolean, content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) Dark else Light, typography = Typography(), content = content)
}
