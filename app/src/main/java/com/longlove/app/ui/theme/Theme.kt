package com.longlove.app.ui.theme

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.longlove.app.R
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

val BgDark = Color(0xFF07060C)
val BgElevated = Color(0xFF100E1A)
val SurfaceGlass = Color(0xCC151221)
val SurfaceElevatedGlass = Color(0xE61F1A2F)

val RosePrimary = Color(0xFFFF477E)
val CoralAccent = Color(0xFFFF7A6B)
val ChampagneGold = Color(0xFFFFC299)
val VioletGlow = Color(0xFF7C3AED)
val MintLive = Color(0xFF34D399)

// Aliases kept clean for consistent usage
val NeonPink = RosePrimary
val NeonCyan = ChampagneGold
val NeonViolet = VioletGlow

val GlassBorder = Color(0x26FFFFFF)
val GlassBorderStrong = Color(0x3DFFFFFF)
val TextPrimary = Color(0xFFFDFBFF)
val TextSecondary = Color(0xFFB3ABC4)
val TextMuted = Color(0xFF7D7591)

val RoseCoralGradientBrush = Brush.linearGradient(
    colors = listOf(Color(0xFFFF2E6A), Color(0xFFFF5C77), Color(0xFFFF886E))
)

val NeonGradientBrush = RoseCoralGradientBrush

val LogoCoralGradientBrush = Brush.linearGradient(
    colors = listOf(Color(0xFFFFB8C6), Color(0xFFFF5C77), Color(0xFFFF2E55))
)

val SubtleGlassStrokeBrush = Brush.verticalGradient(
    colors = listOf(Color(0x40FFFFFF), Color(0x12FFFFFF))
)

fun Modifier.liquidGlass(
    shape: Shape,
    accent: Color = RosePrimary,
    elevation: Dp = 12.dp
): Modifier = this
    .shadow(
        elevation = elevation,
        shape = shape,
        ambientColor = accent.copy(alpha = 0.28f),
        spotColor = accent.copy(alpha = 0.38f)
    )
    .clip(shape)
    .background(
        Brush.linearGradient(
            colors = listOf(
                Color(0x42FFFFFF),
                accent.copy(alpha = 0.20f),
                Color(0xD9141022)
            )
        )
    )
    .border(
        width = 1.15.dp,
        brush = Brush.linearGradient(
            colors = listOf(
                Color(0xA3FFFFFF),
                accent.copy(alpha = 0.58f),
                Color(0x24FFFFFF)
            )
        ),
        shape = shape
    )

@Composable
fun LiquidGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = TextPrimary,
    accent: Color = tint,
    size: Dp = 48.dp,
    iconSize: Dp = 22.dp,
    enabled: Boolean = true
) {
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.91f else 1f,
        animationSpec = tween(durationMillis = 140),
        label = "liquidGlassPress"
    )
    Box(
        modifier = modifier
            .size(size)
            .scale(pressScale)
            .alpha(if (enabled) 1f else 0.42f)
            .liquidGlass(CircleShape, accent, elevation = 14.dp),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 4.dp)
                .size(width = size * 0.44f, height = 1.dp)
                .background(
                    Brush.horizontalGradient(
                        listOf(Color.Transparent, Color(0xD9FFFFFF), Color.Transparent)
                    )
                )
        )
        IconButton(
            onClick = onClick,
            enabled = enabled,
            interactionSource = interactionSource,
            modifier = Modifier.fillMaxSize()
        ) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                tint = tint,
                modifier = Modifier.size(iconSize)
            )
        }
    }
}

private val LongLoveColorScheme = darkColorScheme(
    primary = RosePrimary,
    onPrimary = TextPrimary,
    secondary = CoralAccent,
    onSecondary = BgDark,
    tertiary = VioletGlow,
    background = BgDark,
    onBackground = TextPrimary,
    surface = SurfaceGlass,
    onSurface = TextPrimary,
    surfaceVariant = SurfaceElevatedGlass,
    onSurfaceVariant = TextSecondary
)

@Composable
fun velvetTextFieldColors(): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedTextColor = TextPrimary,
    unfocusedTextColor = TextPrimary,
    focusedContainerColor = Color(0xAA0C0A14),
    unfocusedContainerColor = Color(0x800C0A14),
    focusedBorderColor = RosePrimary,
    unfocusedBorderColor = GlassBorder,
    focusedLabelColor = CoralAccent,
    unfocusedLabelColor = TextSecondary,
    focusedLeadingIconColor = CoralAccent,
    unfocusedLeadingIconColor = TextMuted,
    focusedTrailingIconColor = TextPrimary,
    unfocusedTrailingIconColor = TextMuted,
    focusedPlaceholderColor = TextMuted,
    unfocusedPlaceholderColor = TextMuted,
    cursorColor = RosePrimary
)

@Composable
fun LongLoveLogoMark(
    size: Dp = 64.dp,
    cornerRadius: Dp = 20.dp
) {
    Box(
        modifier = Modifier
            .size(size)
            .shadow(
                elevation = 20.dp,
                shape = RoundedCornerShape(cornerRadius),
                ambientColor = RosePrimary,
                spotColor = CoralAccent
            )
            .clip(RoundedCornerShape(cornerRadius))
            .background(LogoCoralGradientBrush)
            .border(1.2.dp, Color(0x66FFFFFF), RoundedCornerShape(cornerRadius)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = R.drawable.ic_intertwined_hearts),
            contentDescription = "LongLove Logo",
            modifier = Modifier
                .fillMaxSize()
                .padding(size * 0.17f)
        )
    }
}

@Composable
fun GoogleGIcon(modifier: Modifier = Modifier) {
    Canvas(modifier = modifier.size(20.dp)) {
        val strokeWidth = size.minDimension * 0.21f
        val inset = strokeWidth / 2f
        val arcSize = Size(size.width - strokeWidth, size.height - strokeWidth)
        val topLeft = Offset(inset, inset)

        // Red (top)
        drawArc(
            color = Color(0xFFEA4335),
            startAngle = -145f,
            sweepAngle = 100f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Yellow (left)
        drawArc(
            color = Color(0xFFFBBC05),
            startAngle = 140f,
            sweepAngle = 75f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Green (bottom)
        drawArc(
            color = Color(0xFF34A853),
            startAngle = 45f,
            sweepAngle = 98f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue (right arc)
        drawArc(
            color = Color(0xFF4285F4),
            startAngle = -8f,
            sweepAngle = 58f,
            useCenter = false,
            topLeft = topLeft,
            size = arcSize,
            style = Stroke(width = strokeWidth, cap = StrokeCap.Butt)
        )
        // Blue horizontal bar
        drawLine(
            color = Color(0xFF4285F4),
            start = Offset(size.width * 0.50f, size.height * 0.50f),
            end = Offset(size.width - inset * 0.6f, size.height * 0.50f),
            strokeWidth = strokeWidth,
            cap = StrokeCap.Butt
        )
    }
}

@Composable
fun Modifier.animatedRoseBorder(
    cornerRadius: Dp = 28.dp,
    strokeWidth: Dp = 1.2.dp
): Modifier {
    val transition = rememberInfiniteTransition(label = "roseBorderFlow")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 8000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "borderPhase"
    )
    return this.drawBehind {
        if (size.width <= 1f || size.height <= 1f) return@drawBehind
        val radiusPx = cornerRadius.toPx()
        val strokePx = strokeWidth.toPx()
        val start = Offset(
            x = size.width * (0.5f + 0.5f * cos(phase)),
            y = size.height * (0.5f + 0.5f * sin(phase))
        )
        val end = Offset(
            x = size.width - start.x,
            y = size.height - start.y
        )
        drawRoundRect(
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0x99FF477E),
                    Color(0x55FF886E),
                    Color(0x28FFFFFF),
                    Color(0x667C3AED)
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
    val transition = rememberInfiniteTransition(label = "velvetAuraLights")
    val phase by transition.animateFloat(
        initialValue = 0f,
        targetValue = (2.0 * PI).toFloat(),
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 20_000, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "auraPhase"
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

            val roseRadius = (w * 0.85f).coerceAtLeast(1f)
            val plumRadius = (w * 0.78f).coerceAtLeast(1f)
            val coralRadius = (w * 0.72f).coerceAtLeast(1f)

            val roseCenter = Offset(
                x = w * (0.28f + 0.16f * cos(phase)),
                y = h * (0.14f + 0.08f * sin(phase))
            )
            val plumCenter = Offset(
                x = w * (0.82f + 0.14f * sin(phase)),
                y = h * (0.46f + 0.12f * cos(phase))
            )
            val coralCenter = Offset(
                x = w * (0.26f + 0.18f * cos(phase + 2.2f)),
                y = h * (0.86f + 0.08f * sin(phase + 2.2f))
            )

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x45FF3366), Color.Transparent),
                    center = roseCenter,
                    radius = roseRadius
                ),
                radius = roseRadius,
                center = roseCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x3B6D28D9), Color.Transparent),
                    center = plumCenter,
                    radius = plumRadius
                ),
                radius = plumRadius,
                center = plumCenter
            )
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0x36FF7A59), Color.Transparent),
                    center = coralCenter,
                    radius = coralRadius
                ),
                radius = coralRadius,
                center = coralCenter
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
