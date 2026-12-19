package com.nate.convert

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import kotlin.math.sin
import kotlin.random.Random

/*
 * Background and frosted-glass colors taken from WeatherCast's live sky (clear day / clear night scenes).
 */

/** Frosted card colors over the sky. */
data class Frost(val card: Color, val border: Color, val text: Color, val subText: Color, val pill: Color, val accent: Color)

val NightFrost = Frost(
    card = Color(0xFF0E1626).copy(alpha = 0.42f),
    border = Color.White.copy(alpha = 0.14f),
    text = Color.White,
    subText = Color.White.copy(alpha = 0.72f),
    pill = Color.White.copy(alpha = 0.12f),
    accent = Color(0xFF4A6FC4),
)

val DayFrost = Frost(
    card = Color.White.copy(alpha = 0.58f),
    border = Color.White.copy(alpha = 0.55f),
    text = Color(0xFF1B2230),
    subText = Color(0xFF4A5568),
    pill = Color.White.copy(alpha = 0.6f),
    accent = Color(0xFF1F6FB8),
)

private class Puff(val x: Float, val y: Float, val r: Float)
private class Cloud(val x: Float, val y: Float, val size: Float, val speed: Float, val puffs: List<Puff>)
private class Star(val x: Float, val y: Float, val size: Float, val phase: Float)

/** Animated sky: gradient, drifting soft clouds, and a sun glow (day) or twinkling stars (night). */
@Composable
fun SkyBackground(night: Boolean, modifier: Modifier = Modifier) {
    val time by produceState(0f) {
        val start = androidx.compose.runtime.withFrameNanos { it }
        while (true) androidx.compose.runtime.withFrameNanos { value = (it - start) / 1_000_000_000f }
    }
    val clouds = remember(night) {
        val rnd = Random(if (night) 11 else 7)
        List(if (night) 1 else 2) {
            Cloud(
                x = rnd.nextFloat(),
                y = rnd.nextFloat() * 0.55f,
                size = 0.35f + rnd.nextFloat() * 0.35f,
                speed = 0.004f + rnd.nextFloat() * 0.006f,
                puffs = List(5) { Puff(rnd.nextFloat() * 0.9f - 0.45f, rnd.nextFloat() * 0.25f - 0.12f, 0.22f + rnd.nextFloat() * 0.18f) },
            )
        }
    }
    val stars = remember {
        val rnd = Random(3)
        List(70) { Star(rnd.nextFloat(), rnd.nextFloat() * 0.6f, 0.8f + rnd.nextFloat() * 1.4f, rnd.nextFloat() * 6.28f) }
    }
    Canvas(modifier) {
        val top = if (night) Color(0xFF0B1630) else Color(0xFF3F8EDB)
        val bottom = if (night) Color(0xFF27385E) else Color(0xFF8EC5F0)
        drawRect(Brush.verticalGradient(listOf(top, bottom)))
        if (night) {
            stars.forEach { s ->
                val a = 0.35f + 0.45f * (0.5f + 0.5f * sin(time * 1.3f + s.phase))
                drawCircle(Color.White.copy(alpha = a), s.size, Offset(s.x * size.width, s.y * size.height))
            }
        } else {
            val c = Offset(size.width * 0.15f, size.height * 0.05f)
            drawCircle(Brush.radialGradient(listOf(Color.White.copy(alpha = 0.35f), Color.Transparent), c, size.width * 0.7f), size.width * 0.7f, c)
        }
        val cloudColor = if (night) Color(0xFF8A97AB).copy(alpha = 0.22f) else Color.White.copy(alpha = 0.5f)
        clouds.forEach { cloud(it, time, cloudColor) }
    }
}

private fun DrawScope.cloud(c: Cloud, t: Float, color: Color) {
    val w = size.width
    val span = w * (1f + c.size * 2f)
    val cx = ((c.x * span + t * c.speed * w) % span) - w * c.size
    val cy = c.y * size.height
    c.puffs.forEach { p ->
        val r = p.r * c.size * w * 1.4f
        val center = Offset(cx + p.x * c.size * w, cy + p.y * c.size * w)
        drawCircle(Brush.radialGradient(listOf(color, color.copy(alpha = 0f)), center, r), r, center)
    }
}
