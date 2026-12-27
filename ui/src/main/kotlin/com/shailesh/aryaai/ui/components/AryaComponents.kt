package com.shailesh.aryaai.ui.components

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.core.AgentState
import com.shailesh.aryaai.ui.theme.LocalAryaStyle
import kotlin.math.cos
import kotlin.math.sin

/**
 * Full-screen futuristic J.A.R.V.I.S. holographic backdrop with subtle blueprint grid
 * and breathing ambient radial glow.
 */
@Composable
fun JarvisBackdrop(content: @Composable BoxScope.() -> Unit) {
    val style = LocalAryaStyle.current
    val transition = rememberInfiniteTransition(label = "bg")
    val glowPulse by transition.animateFloat(
        initialValue = 0.7f,
        targetValue = 1.0f,
        animationSpec = infiniteRepeatable(tween(4200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "glow"
    )

    Box(modifier = Modifier.fillMaxSize().background(style.backgroundBrush)) {
        if (style.showHudGrid) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val step = 64.dp.toPx()
                val gridColor = style.primaryAccent.copy(alpha = 0.045f)
                var x = 0f
                while (x < size.width) {
                    drawLine(gridColor, Offset(x, 0f), Offset(x, size.height), strokeWidth = 1f)
                    x += step
                }
                var y = 0f
                while (y < size.height) {
                    drawLine(gridColor, Offset(0f, y), Offset(size.width, y), strokeWidth = 1f)
                    y += step
                }
                // Ambient top holographic halo
                drawCircle(
                    brush = Brush.radialGradient(
                        listOf(style.primaryAccent.copy(alpha = 0.14f * glowPulse), Color.Transparent),
                        center = Offset(size.width / 2f, size.height * 0.28f),
                        radius = size.width * 0.75f
                    ),
                    radius = size.width * 0.75f,
                    center = Offset(size.width / 2f, size.height * 0.28f)
                )
            }
        }
        content()
    }
}

/**
 * Luxury HUD glass panel with optional glowing corner brackets for J.A.R.V.I.S. aesthetic.
 */
@Composable
fun AryaCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val style = LocalAryaStyle.current
    val shape = RoundedCornerShape(style.cornerRadius)
    val baseModifier = modifier
        .fillMaxWidth()
        .then(if (style.cardElevation > 0.dp) Modifier.shadow(style.cardElevation, shape, ambientColor = style.primaryAccent.copy(alpha = 0.25f)) else Modifier)
        .clip(shape)
        .background(
            Brush.verticalGradient(
                listOf(style.surfaceElevated.copy(alpha = (style.surfaceColor.alpha + 0.10f).coerceAtMost(1f)), style.surfaceColor)
            )
        )
        .then(if (style.borderWidth > 0.dp) Modifier.border(BorderStroke(style.borderWidth, style.borderColor), shape) else Modifier)
        .then(
            if (style.showCornerBrackets) {
                Modifier.drawBehind {
                    val len = 18.dp.toPx()
                    val stroke = 2.dp.toPx()
                    val c = style.primaryAccent.copy(alpha = 0.78f)
                    // Top-left bracket
                    drawLine(c, Offset(0f, len), Offset(0f, 0f), stroke)
                    drawLine(c, Offset(0f, 0f), Offset(len, 0f), stroke)
                    // Bottom-right bracket
                    drawLine(c, Offset(size.width - len, size.height), Offset(size.width, size.height), stroke)
                    drawLine(c, Offset(size.width, size.height - len), Offset(size.width, size.height), stroke)
                }
            } else Modifier
        )
        .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
        .padding(16.dp)

    Column(modifier = baseModifier, content = content)
}

@Composable
fun AryaAccentButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDanger: Boolean = false,
    enabled: Boolean = true
) {
    val style = LocalAryaStyle.current
    val shape = RoundedCornerShape((style.cornerRadius * 0.65f).coerceAtLeast(4.dp))
    val container = if (isDanger) style.dangerColor else style.primaryAccent
    val content = if (isDanger || !style.isDark) Color.White else Color(0xFF02060D)
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        modifier = modifier
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 12.sp, letterSpacing = 0.6.sp)
    }
}

@Composable
fun StatusBadge(label: String, color: Color) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.55f))
    ) {
        Text(
            text = label,
            color = color,
            fontFamily = FontFamily.Monospace,
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            letterSpacing = 0.8.sp,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Flagship J.A.R.V.I.S. Holographic Arc-Reactor Core:
 * - 4 counter-rotating segmented rings
 * - 36 precision radial telemetry ticks
 * - Live audio-reactive radial equalizer spikes responding to `audioLevel`
 * - Dynamic color response per AgentState
 */
@Composable
fun AnimatedVoiceOrb(
    state: AgentState,
    onTap: () -> Unit,
    size: Dp = 240.dp,
    audioLevel: Float = 0f,
    modifier: Modifier = Modifier
) {
    val style = LocalAryaStyle.current
    val transition = rememberInfiniteTransition(label = "jarvis_arc")
    val spinSlow by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(14000, easing = LinearEasing)), label = "spinSlow")
    val spinMed by transition.animateFloat(360f, 0f, infiniteRepeatable(tween(if (state == AgentState.THINKING) 2600 else 8000, easing = LinearEasing)), label = "spinMed")
    val spinFast by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(if (state == AgentState.LISTENING || state == AgentState.SPEAKING) 1800 else 4500, easing = LinearEasing)), label = "spinFast")
    val breath by transition.animateFloat(
        initialValue = 0.92f,
        targetValue = if (state == AgentState.LISTENING || state == AgentState.SPEAKING) 1.08f else 1.01f,
        animationSpec = infiniteRepeatable(tween(if (state == AgentState.LISTENING) 650 else 2000, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )

    val coreColor = when (state) {
        AgentState.EMERGENCY_STOPPED -> style.dangerColor
        AgentState.LISTENING -> Color(0xFF00FFA3)
        AgentState.THINKING, AgentState.EXECUTING -> Color(0xFFFFC145)
        AgentState.SPEAKING -> style.primaryAccent
        AgentState.AWAITING_CONFIRMATION -> style.warningColor
        else -> style.orbCoreColor
    }

    val normalizedLevel = audioLevel.coerceIn(0f, 12f) / 12f

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size).clickable(onClick = onTap)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val maxR = this.size.minDimension / 2f
            val activeBoost = if (state == AgentState.LISTENING || state == AgentState.SPEAKING) 0.14f + normalizedLevel * 0.18f else 0.0f

            // 1. Deep ambient energy field
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(coreColor.copy(alpha = 0.34f + activeBoost * 0.5f), coreColor.copy(alpha = 0.08f), Color.Transparent),
                    center = center,
                    radius = maxR * (breath + activeBoost * 0.3f)
                ),
                radius = maxR * (breath + activeBoost * 0.3f),
                center = center
            )

            // 2. Outer precision tick ring (36 radial ticks)
            val tickInner = maxR * 0.84f
            val tickOuter = maxR * 0.92f
            for (i in 0 until 36) {
                val deg = spinSlow + i * 10f
                val rad = Math.toRadians(deg.toDouble())
                val lenBonus = if (state == AgentState.LISTENING || state == AgentState.SPEAKING) {
                    (sin(Math.toRadians((i * 35 + spinFast * 2).toDouble())).toFloat() * 0.5f + 0.5f) * maxR * (0.04f + normalizedLevel * 0.09f)
                } else 0f
                val p1 = Offset(center.x + (tickInner * cos(rad)).toFloat(), center.y + (tickInner * sin(rad)).toFloat())
                val p2 = Offset(center.x + ((tickOuter + lenBonus) * cos(rad)).toFloat(), center.y + ((tickOuter + lenBonus) * sin(rad)).toFloat())
                drawLine(
                    color = coreColor.copy(alpha = if (i % 3 == 0) 0.85f else 0.32f),
                    start = p1,
                    end = p2,
                    strokeWidth = if (i % 3 == 0) 3.2f else 1.8f,
                    cap = StrokeCap.Round
                )
            }

            // 3. Outer segmented arc ring
            val outerArcR = maxR * 0.76f
            val outerBox = Size(outerArcR * 2, outerArcR * 2)
            val outerTL = Offset(center.x - outerArcR, center.y - outerArcR)
            for (seg in 0 until 3) {
                drawArc(
                    color = coreColor.copy(alpha = 0.75f),
                    startAngle = spinMed + seg * 120f,
                    sweepAngle = 72f,
                    useCenter = false,
                    topLeft = outerTL,
                    size = outerBox,
                    style = Stroke(width = 5f, cap = StrokeCap.Round)
                )
            }

            // 4. Inner counter-rotating dashed arc ring
            val innerArcR = maxR * 0.62f
            val innerBox = Size(innerArcR * 2, innerArcR * 2)
            val innerTL = Offset(center.x - innerArcR, center.y - innerArcR)
            for (seg in 0 until 6) {
                drawArc(
                    color = style.secondaryAccent.copy(alpha = 0.68f),
                    startAngle = spinFast + seg * 60f,
                    sweepAngle = 32f,
                    useCenter = false,
                    topLeft = innerTL,
                    size = innerBox,
                    style = Stroke(width = 3.5f, cap = StrokeCap.Round)
                )
            }

            // 5. Thin containment ring
            drawCircle(
                color = coreColor.copy(alpha = 0.28f),
                radius = maxR * 0.50f,
                center = center,
                style = Stroke(width = 1.5f)
            )

            // 6. Luminous holographic Arc Reactor Core
            val coreR = maxR * 0.43f * (breath + activeBoost * 0.22f)
            drawCircle(
                brush = Brush.radialGradient(
                    listOf(Color.White.copy(alpha = 0.95f), coreColor.copy(alpha = 0.92f), coreColor.copy(alpha = 0.22f)),
                    center = Offset(center.x - coreR * 0.15f, center.y - coreR * 0.15f),
                    radius = coreR * 1.15f
                ),
                radius = coreR,
                center = center
            )

            // 7. Three orbiting telemetry nodes
            for (n in 0 until 3) {
                val rad = Math.toRadians((spinFast + n * 120.0))
                val nx = center.x + (outerArcR * cos(rad)).toFloat()
                val ny = center.y + (outerArcR * sin(rad)).toFloat()
                drawCircle(color = Color.White, radius = 4.5f, center = Offset(nx, ny))
                drawCircle(color = coreColor, radius = 8f, center = Offset(nx, ny), style = Stroke(width = 1.5f))
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text(
                "ARYA",
                color = Color(0xFF02060D),
                fontWeight = FontWeight.Black,
                fontSize = (size.value * 0.085f).sp,
                letterSpacing = 3.sp
            )
            Text(
                when (state) {
                    AgentState.LISTENING -> "LISTENING"
                    AgentState.THINKING -> "THINKING"
                    AgentState.SPEAKING -> "SPEAKING"
                    AgentState.EMERGENCY_STOPPED -> "STOPPED"
                    else -> "ONLINE"
                },
                color = Color(0xFF02060D).copy(alpha = 0.72f),
                fontFamily = FontFamily.Monospace,
                fontSize = 9.sp,
                fontWeight = FontWeight.Bold,
                letterSpacing = 1.2.sp
            )
        }
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    val style = LocalAryaStyle.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(title, color = style.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp, letterSpacing = 0.4.sp)
        if (!subtitle.isNullOrBlank()) {
            Spacer(Modifier.height(2.dp))
            Text(subtitle, color = style.textSecondary, fontSize = 12.sp)
        }
    }
}

@Composable
fun KeyValueRow(label: String, value: String, valueColor: Color? = null) {
    val style = LocalAryaStyle.current
    Row(
        modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(label, color = style.textSecondary, fontSize = 12.sp)
        Spacer(Modifier.width(12.dp))
        Text(value, color = valueColor ?: style.textPrimary, fontFamily = FontFamily.Monospace, fontSize = 12.sp, fontWeight = FontWeight.SemiBold)
    }
}
