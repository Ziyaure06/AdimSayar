package com.avenox.adimsayar.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

private const val SparksPerBurst = 14
private const val BurstCount = 4
private const val BurstLife = 0.58f

// cx, cy (fraction of size), start time (0..1 of the whole animation)
private val BurstCenterX = floatArrayOf(0.22f, 0.78f, 0.50f, 0.50f)
private val BurstCenterY = floatArrayOf(0.18f, 0.20f, 0.30f, 0.45f)
private val BurstStart = floatArrayOf(0.00f, 0.14f, 0.28f, 0.42f)

@Composable
fun FireworksOverlay(
    trigger: Boolean,
    onFinished: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!trigger) return

    val currentOnFinished by rememberUpdatedState(onFinished)
    val progress = remember { Animatable(0f) }

    LaunchedEffect(Unit) {
        progress.animateTo(1f, tween(durationMillis = 2500, easing = LinearEasing))
        currentOnFinished()
    }

    val scheme = MaterialTheme.colorScheme
    val palette = remember(scheme.primary, scheme.tertiary) {
        arrayOf(
            scheme.primary,
            scheme.tertiary,
            Color(0xFFE6B44C),
            Color(0xFFE07A68)
        )
    }

    // Pre-computed per-spark unit directions and speed variation (no allocations while drawing).
    val dirX = remember {
        FloatArray(BurstCount * SparksPerBurst) { i ->
            val k = i % SparksPerBurst
            val b = i / SparksPerBurst
            cos((k.toFloat() / SparksPerBurst) * 2f * Math.PI.toFloat() + b * 0.35f)
        }
    }
    val dirY = remember {
        FloatArray(BurstCount * SparksPerBurst) { i ->
            val k = i % SparksPerBurst
            val b = i / SparksPerBurst
            sin((k.toFloat() / SparksPerBurst) * 2f * Math.PI.toFloat() + b * 0.35f)
        }
    }
    val speed = remember {
        FloatArray(BurstCount * SparksPerBurst) { i ->
            if ((i % SparksPerBurst) % 2 == 0) 1f else 0.72f
        }
    }

    Canvas(modifier = modifier.fillMaxSize()) {
        val p = progress.value
        val maxRadius = min(size.width, size.height) * 0.30f
        val gravity = size.height * 0.07f
        val sparkR = 3.dp.toPx()
        val tailR = 1.8.dp.toPx()
        val glowR = 6.dp.toPx()

        for (b in 0 until BurstCount) {
            val t = (p - BurstStart[b]) / BurstLife
            if (t <= 0f || t >= 1f) continue
            val color = palette[b]
            val cx = size.width * BurstCenterX[b]
            val cy = size.height * BurstCenterY[b]
            val inv = 1f - t
            val eased = 1f - inv * inv * inv
            val tailT = (t - 0.07f).coerceAtLeast(0f)
            val tInv = 1f - tailT
            val tailEased = 1f - tInv * tInv * tInv
            val alpha = inv * inv
            val drop = gravity * t * t
            val tailDrop = gravity * tailT * tailT

            for (k in 0 until SparksPerBurst) {
                val i = b * SparksPerBurst + k
                val r = maxRadius * speed[i] * eased
                val tr = maxRadius * speed[i] * tailEased
                val x = cx + dirX[i] * r
                val y = cy + dirY[i] * r + drop
                drawCircle(color.copy(alpha = alpha * 0.22f), glowR, Offset(x, y))
                drawCircle(
                    color.copy(alpha = alpha * 0.55f),
                    tailR,
                    Offset(cx + dirX[i] * tr, cy + dirY[i] * tr + tailDrop)
                )
                drawCircle(color.copy(alpha = alpha), sparkR, Offset(x, y))
            }
        }
    }
}
