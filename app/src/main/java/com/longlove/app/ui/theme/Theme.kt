package com.longlove.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.longlove.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val BgDark = Color(0xFF05050D)
val SurfaceGlass = Color(0x72111428)
val SurfaceElevatedGlass = Color(0x941A1F3D)
val NeonCyan = Color(0xFF22D3EE)
val NeonViolet = Color(0xFF8B5CF6)
val NeonPink = Color(0xFFFF2E93)
val NeonCoral = Color(0xFFFF5F6D)
val GlassBorder = Color(0x36FFFFFF)
val TextPrimary = Color(0xFFF8FAFF)
val TextSecondary = Color(0xFFA6AEC9)

val NeonGradientBrush = Brush.linearGradient(
    colors = listOf(NeonPink, NeonViolet, NeonCyan)
)

val LogoCoralGradientBrush = Brush.linearGradient(
    colors = listOf(Color(0xFFFFD8DC), Color(0xFFFF7A85), Color(0xFFFF2F45))
)

val NeonBorderBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xCCFF2E93),
        Color(0xAA8B5CF6),
        Color(0xCC22D3EE)
    )
)

private val LongLoveColorScheme = darkColorScheme(
    primary = NeonPink,
    onPrimary = TextPrimary,
    secondary = NeonCyan,
    onSecondary = BgDark,
    tertiary = NeonViolet,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceGlass,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevatedGlass,
    onSurfaceVariant = TextSecondary
)

@Composable
fun neonTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedContainerColor = Color(0x66090B1A),
    unfocusedContainerColor = Color(0x4D090B1A),
    focusedBorderColor = NeonCyan,
    unfocusedBorderColor = GlassBorder,
    focusedLabelColor = NeonCyan,
    unfocusedLabelColor = TextSecondary,
    focusedPlaceholderColor = TextSecondary,
    unfocusedPlaceholderColor = TextSecondary,
    cursorColor = NeonPink
)

@Composable
fun LongLoveLogoMark(
    size: Dp = 64.dp,
    cornerRadius: Dp = 20.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(cornerRadius))
            .background(LogoCoralGradientBrush)
            .border(1.5.dp, Color(0x55FFFFFF), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_intertwined_hearts),
            contentDescription = "LongLove Logo",
            modifier = Modifier
                .fillMaxSize()
                .padding(size * 0.16f)
        )
    }
}

@Composable
fun Modifier.animatedNeonBorder(
    cornerRadius: Dp = 28.dp,
    strokeWidth: Dp = 1.6.dp
): Modifier {
    val transition = rememberInfiniteTransition(label = "neonBorderFlow")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 5500, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "borderPhase"
    )
    return this.drawBehind {
        if (size.width <= 1f || size.height <= 1f) return@drawBehind
        val radiusPx = cornerRadius.toPx()
        val strokePx = strokeWidth.toPx()
        val start = Offset(
            x = size.width * (0.5f + 0.55f * cos(phase)),
            y = size.height * (0.5f + 0.55f * sin(phase))
        )
        val end = Offset(
            x = size.width - start.x,
            y = size.height - start.y
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    NeonPink,
                    NeonViolet,
                    NeonCyan,
                    Color(0x33FFFFFF)
                ),
                start = start,
                end = end
            ),
            cornerRadius = CornerRadius(radiusPx, radiusPx),
            style = Stroke(width = strokePx)
        )
    }
}

@Composable
fun NeonBackdrop(
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "movingNeonLights")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 16_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "neonPhase"
    )

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(BgDark)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            if (w <= 1f || h <= 1f) return@Canvas

            val pinkRadius = (w * 0.72f).coerceAtLeast(1f)
            val cyanRadius = (w * 0.68f).coerceAtLeast(1f)
            val violetRadius = (w * 0.66f).coerceAtLeast(1f)

            val pinkCenter = Offset(
                x = w * (0.26f + 0.24f * cos(phase)),
                y = h * (0.16f + 0.12f * sin(phase))
            )
            val cyanCenter = Offset(
                x = w * (0.76f + 0.20f * sin(phase * 1.1f)),
                y = h * (0.78f + 0.12f * cos(phase))
            )
            val violetCenter = Offset(
                x = w * (0.48f + 0.22f * cos(phase + 2.1f)),
                y = h * (0.48f + 0.18f * sin(phase + 2.1f))
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x52FF2E93), Color.Transparent),
                    center = pinkCenter,
                    radius = pinkRadius
                ),
                radius = pinkRadius,
                center = pinkCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x4D22D3EE), Color.Transparent),
                    center = cyanCenter,
                    radius = cyanRadius
                ),
                radius = cyanRadius,
                center = cyanCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x478B5CF6), Color.Transparent),
                    center = violetCenter,
                    radius = violetRadius
                ),
                radius = violetRadius,
                center = violetCenter
            )
        }
        content()
    }
}

@Composable
fun LongLoveTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = LongLoveColorScheme,
        content = content
    )
}
