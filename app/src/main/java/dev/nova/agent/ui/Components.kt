package dev.nova.agent.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

/** Slowly drifting aurora blobs behind the whole app. */
@Composable
fun NovaBackground() {
    val t = rememberInfiniteTransition(label = "bg")
    val a by t.animateFloat(
        initialValue = 0f,
        targetValue = (2 * PI).toFloat(),
        animationSpec = infiniteRepeatable(tween(30000, easing = LinearEasing)),
        label = "a",
    )
    Canvas(Modifier.fillMaxSize().background(C.bg)) {
        val w = size.width
        val h = size.height
        fun blob(cx: Float, cy: Float, r: Float, c: Color) {
            drawCircle(
                brush = Brush.radialGradient(listOf(c, Color.Transparent), center = Offset(cx, cy), radius = r),
                radius = r,
                center = Offset(cx, cy),
            )
        }
        blob(w * (0.25f + 0.2f * sin(a)), h * (0.18f + 0.08f * cos(a * 1.3f)), w * 0.95f, C.violet.copy(alpha = 0.30f))
        blob(w * (0.88f + 0.1f * cos(a * 0.8f)), h * (0.55f + 0.12f * sin(a)), w * 0.8f, C.cyan.copy(alpha = 0.16f))
        blob(w * (0.2f + 0.15f * sin(a * 0.7f + 1f)), h * (0.96f + 0.04f * cos(a)), w * 0.9f, C.pink.copy(alpha = 0.15f))
    }
}

private fun sparkle(cx: Float, cy: Float, r: Float): Path = Path().apply {
    moveTo(cx, cy - r)
    quadraticBezierTo(cx, cy, cx + r, cy)
    quadraticBezierTo(cx, cy, cx, cy + r)
    quadraticBezierTo(cx, cy, cx - r, cy)
    quadraticBezierTo(cx, cy, cx, cy - r)
    close()
}

/** The glowing, rotating Nova orb. */
@Composable
fun NovaOrb(diameter: Dp = 112.dp) {
    val t = rememberInfiniteTransition(label = "orb")
    val rot by t.animateFloat(0f, 360f, infiniteRepeatable(tween(9000, easing = LinearEasing)), label = "rot")
    val pulse by t.animateFloat(
        0.92f, 1.08f,
        infiniteRepeatable(tween(2400, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "pulse",
    )
    Canvas(Modifier.size(diameter)) {
        val r = this.size.minDimension / 2f
        val c = Offset(this.size.width / 2f, this.size.height / 2f)
        drawCircle(
            brush = Brush.radialGradient(listOf(C.violet.copy(alpha = 0.55f), Color.Transparent), center = c, radius = r),
            radius = r * pulse,
            center = c,
        )
        rotate(rot, pivot = c) {
            drawCircle(
                brush = Brush.sweepGradient(listOf(C.violet, C.cyan, C.pink, C.violet), center = c),
                radius = r * 0.62f * pulse,
                center = c,
            )
        }
        drawCircle(color = C.bg, radius = r * 0.5f * pulse, center = c)
        drawPath(sparkle(c.x, c.y, r * 0.32f * pulse), Color.White)
    }
}

/** Three bouncing dots shown while the model is thinking. */
@Composable
fun ThinkingDots() {
    val t = rememberInfiniteTransition(label = "dots")
    Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        repeat(3) { i ->
            val s by t.animateFloat(
                0.35f, 1f,
                infiniteRepeatable(tween(520, easing = FastOutSlowInEasing), RepeatMode.Reverse, StartOffset(i * 140)),
                label = "dot$i",
            )
            Box(
                Modifier
                    .size(9.dp)
                    .graphicsLayer {
                        scaleX = s
                        scaleY = s
                        alpha = s
                    }
                    .background(NovaGradient, CircleShape),
            )
        }
    }
}

/** Fades and slides content in the first time it is composed. */
@Composable
fun Appear(enabled: Boolean = true, delayMs: Int = 0, content: @Composable () -> Unit) {
    if (!enabled) {
        content()
        return
    }
    var shown by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { shown = true }
    AnimatedVisibility(
        visible = shown,
        enter = fadeIn(tween(380, delayMillis = delayMs)) +
            slideInVertically(tween(380, delayMillis = delayMs, easing = FastOutSlowInEasing)) { it / 5 },
    ) { content() }
}

@Composable
fun GradientButton(text: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    Box(
        modifier
            .clip(RoundedCornerShape(16.dp))
            .background(NovaGradient)
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 14.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 15.sp, textAlign = TextAlign.Center)
    }
}

@Composable
fun Pill(text: String, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(50)
    Box(
        Modifier
            .clip(shape)
            .background(if (selected) C.violet.copy(alpha = 0.28f) else C.surface2, shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 8.dp),
    ) {
        Text(text, color = if (selected) C.text else C.dim, fontSize = 13.sp, fontWeight = FontWeight.Medium)
    }
}

@Composable
fun ScreenHeader(title: String, onBack: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = C.text)
        }
        Text(title, color = C.text, fontSize = 20.sp, fontWeight = FontWeight.Bold)
    }
}
