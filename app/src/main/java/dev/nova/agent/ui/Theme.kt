package dev.nova.agent.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.shape.RoundedCornerShape

object C {
    val bg = Color(0xFF07070D)
    val surface = Color(0xFF12121D)
    val surface2 = Color(0xFF1B1B2C)
    val line = Color(0x26FFFFFF)
    val text = Color(0xFFEDEDF7)
    val dim = Color(0xFF9A9BB8)
    val violet = Color(0xFF8B5CF6)
    val cyan = Color(0xFF22D3EE)
    val pink = Color(0xFFF472B6)
    val ok = Color(0xFF34D399)
    val err = Color(0xFFF87171)
    val amber = Color(0xFFFBBF24)
}

val NovaGradient: Brush = Brush.linearGradient(listOf(C.violet, C.cyan))

@Composable
fun NovaTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = C.violet,
            secondary = C.cyan,
            tertiary = C.pink,
            background = C.bg,
            surface = C.surface,
            surfaceVariant = C.surface2,
            onPrimary = Color.White,
            onBackground = C.text,
            onSurface = C.text,
            onSurfaceVariant = C.dim,
            error = C.err,
        ),
        content = content,
    )
}

/** Translucent rounded "glass" card surface. */
fun Modifier.glass(radius: Dp = 18.dp): Modifier {
    val shape = RoundedCornerShape(radius)
    return this
        .clip(shape)
        .background(C.surface.copy(alpha = 0.82f), shape)
        .border(1.dp, C.line, shape)
}

@Composable
fun fieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = C.text,
    unfocusedTextColor = C.text,
    focusedBorderColor = C.violet,
    unfocusedBorderColor = C.line,
    cursorColor = C.cyan,
    focusedLabelColor = C.violet,
    unfocusedLabelColor = C.dim,
    focusedPlaceholderColor = C.dim,
    unfocusedPlaceholderColor = C.dim,
)
