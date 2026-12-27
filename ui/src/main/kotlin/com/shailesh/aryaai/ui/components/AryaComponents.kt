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
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.shailesh.aryaai.core.AgentState
import com.shailesh.aryaai.ui.theme.LocalAryaStyle
import kotlin.math.cos
import kotlin.math.sin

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
        .background(style.surfaceColor)
        .then(if (style.borderWidth > 0.dp) Modifier.border(BorderStroke(style.borderWidth, style.borderColor), shape) else Modifier)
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
    val shape = RoundedCornerShape((style.cornerRadius * 0.7f).coerceAtLeast(0.dp))
    val container = if (isDanger) style.dangerColor else style.primaryAccent
    val content = if (isDanger || !style.isDark) Color.White else Color.Black
    Button(
        onClick = onClick,
        enabled = enabled,
        shape = shape,
        colors = ButtonDefaults.buttonColors(containerColor = container, contentColor = content),
        modifier = modifier
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = 13.sp)
    }
}

@Composable
fun StatusBadge(label: String, color: Color) {
    val style = LocalAryaStyle.current
    Surface(
        color = color.copy(alpha = 0.18f),
        shape = RoundedCornerShape(50),
        border = BorderStroke(1.dp, color.copy(alpha = 0.6f))
    ) {
        Text(
            text = label,
            color = if (style.isDark) color else color.copy(alpha = 0.95f),
            fontSize = 10.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
        )
    }
}

/**
 * Premium animated Voice Orb responding dynamically to ARYA's live AgentState.
 */
@Composable
fun AnimatedVoiceOrb(
    state: AgentState,
    onTap: () -> Unit,
    size: Dp = 176.dp,
    modifier: Modifier = Modifier
) {
    val style = LocalAryaStyle.current
    val transition = rememberInfiniteTransition(label = "orb")
    val pulse by transition.animateFloat(
        initialValue = 0.88f,
        targetValue = if (state == AgentState.LISTENING || state == AgentState.SPEAKING) 1.12f else 1.02f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (state == AgentState.LISTENING) 700 else 1600, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "pulse"
    )
    val rotation by transition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(if (state == AgentState.THINKING || state == AgentState.EXECUTING) 2200 else 7500, easing = LinearEasing)
        ),
        label = "rotation"
    )

    val coreColor = when (state) {
        AgentState.EMERGENCY_STOPPED -> style.dangerColor
        AgentState.LISTENING -> style.secondaryAccent
        AgentState.AWAITING_CONFIRMATION -> Color(0xFFFFB703)
        else -> style.orbCoreColor
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier.size(size).clickable(onClick = onTap)
    ) {
        Canvas(modifier = Modifier.size(size)) {
            val center = Offset(this.size.width / 2f, this.size.height / 2f)
            val baseR = this.size.minDimension / 2f * 0.62f

            // Outer ambient glow
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(coreColor.copy(alpha = 0.35f), style.orbGlowColor.copy(alpha = 0.12f), Color.Transparent),
                    center = center,
                    radius = baseR * 1.6f * pulse
                ),
                radius = baseR * 1.6f * pulse,
                center = center
            )

            // Orbiting energy ring
            val ringR = baseR * 1.24f
            drawCircle(
                color = style.orbGlowColor.copy(alpha = 0.45f),
                radius = ringR,
                center = center,
                style = Stroke(width = 3f)
            )
            for (i in 0 until 3) {
                val angle = Math.toRadians((rotation + i * 120.0))
                val x = center.x + (ringR * cos(angle)).toFloat()
                val y = center.y + (ringR * sin(angle)).toFloat()
                drawCircle(color = coreColor, radius = 6.5f, center = Offset(x, y))
            }

            // Core luminous sphere
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color.White.copy(alpha = 0.9f), coreColor, style.orbGlowColor.copy(alpha = 0.85f)),
                    center = Offset(center.x - baseR * 0.25f, center.y - baseR * 0.25f),
                    radius = baseR * 1.15f
                ),
                radius = baseR * pulse,
                center = center
            )
        }
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("ARYA", color = Color.Black.copy(alpha = 0.82f), fontWeight = FontWeight.Black, fontSize = 18.sp, letterSpacing = 2.sp)
            Text(if (state == AgentState.LISTENING) "TAP STOP" else "TAP SPEAK", color = Color.Black.copy(alpha = 0.6f), fontSize = 9.sp, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
fun SectionHeader(title: String, subtitle: String? = null) {
    val style = LocalAryaStyle.current
    Column(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Text(title, color = style.textPrimary, fontWeight = FontWeight.Bold, fontSize = 18.sp)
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
        Text(label, color = style.textSecondary, fontSize = 13.sp)
        Spacer(Modifier.width(12.dp))
        Text(value, color = valueColor ?: style.textPrimary, fontSize = 13.sp, fontWeight = FontWeight.SemiBold)
    }
}
