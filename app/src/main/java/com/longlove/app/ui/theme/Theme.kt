package com.longlove.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val BgDark = Color(0xFF060711)
val SurfaceGlass = Color(0x6612162E)
val SurfaceElevatedGlass = Color(0x881A2040)
val NeonCyan = Color(0xFF00F5D4)
val NeonViolet = Color(0xFF7B2CBF)
val NeonPink = Color(0xFFFF2A85)
val GlassBorder = Color(0x44FFFFFF)
val TextPrimary = Color(0xFFF7FAFF)
val TextSecondary = Color(0xFFA9B2D0)

val NeonGradientBrush = Brush.linearGradient(
    colors = listOf(NeonCyan, NeonViolet, NeonPink)
)

val NeonBorderBrush = Brush.linearGradient(
    colors = listOf(
        Color(0xAA00F5D4),
        Color(0x887B2CBF),
        Color(0xAAFF2A85)
    )
)

private val LongLoveColorScheme = darkColorScheme(
    primary = NeonCyan,
    onPrimary = BgDark,
    secondary = NeonPink,
    onSecondary = TextPrimary,
    tertiary = NeonViolet,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceGlass,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevatedGlass,
    onSurfaceVariant = TextSecondary
)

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

            val cyanCenter = Offset(
                x = w * (0.28f + 0.22f * cos(phase)),
                y = h * (0.18f + 0.12f * sin(phase))
            )
            val pinkCenter = Offset(
                x = w * (0.74f + 0.20f * sin(phase * 1.1f)),
                y = h * (0.76f + 0.14f * cos(phase))
            )
            val violetCenter = Offset(
                x = w * (0.50f + 0.24f * cos(phase + 2.1f)),
                y = h * (0.48f + 0.18f * sin(phase + 2.1f))
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x5500F5D4), Color.Transparent),
                    center = cyanCenter,
                    radius = w * 0.65f
                ),
                radius = w * 0.65f,
                center = cyanCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x55FF2A85), Color.Transparent),
                    center = pinkCenter,
                    radius = w * 0.70f
                ),
                radius = w * 0.70f,
                center = pinkCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x4D7B2CBF), Color.Transparent),
                    center = violetCenter,
                    radius = w * 0.68f
                ),
                radius = w * 0.68f,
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
