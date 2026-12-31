package org.navgurukul.grammarpower.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.launch
import org.navgurukul.grammarpower.LocalHost
import kotlin.math.PI
import kotlin.math.sin
import kotlin.random.Random

/** Ella's faces, after ella_mobile's expression set. She is never sad: a wrong answer makes her curious. */
enum class EllaMood { HAPPY, PROUD, CHEER, CURIOUS, THINKING }

private val Face = Color(0xFF262626)
private val Tongue = Color(0xFFFF6FA3)

private fun DrawScope.face(cx: Float, eyeY: Float, u: Float, mood: EllaMood, blink: Float) {
    val glint = Color.White
    fun dotEye(x: Float, y: Float, r: Float) {
        drawOval(Face, topLeft = Offset(x - r, y - r * blink), size = Size(r * 2, r * 2 * blink))
        if (blink > 0.5f) drawCircle(glint, radius = r * 0.35f, center = Offset(x + r * 0.3f, y - r * 0.35f))
    }
    fun arcEye(x: Float) {
        val p = Path().apply { moveTo(x - u * 0.8f, eyeY + u * 0.2f); quadraticTo(x, eyeY - u * 1.1f, x + u * 0.8f, eyeY + u * 0.2f) }
        drawPath(p, Face, style = Stroke(width = u * 0.45f, cap = StrokeCap.Round))
    }
    val l = cx - u * 2.2f; val r = cx + u * 2.2f
    when (mood) {
        EllaMood.HAPPY -> {
            dotEye(l, eyeY, u * 0.62f); dotEye(r, eyeY, u * 0.62f)
            val p = Path().apply { moveTo(cx - u * 1.2f, eyeY + u * 1.6f); quadraticTo(cx, eyeY + u * 3f, cx + u * 1.2f, eyeY + u * 1.6f) }
            drawPath(p, Face, style = Stroke(width = u * 0.5f, cap = StrokeCap.Round))
        }
        EllaMood.PROUD, EllaMood.CHEER -> {
            arcEye(l); arcEye(r)
            val w = if (mood == EllaMood.CHEER) 1.7f else 1.4f
            val grin = Path().apply {
                moveTo(cx - u * w, eyeY + u * 1.3f)
                quadraticTo(cx, eyeY + u * 1.45f, cx + u * w, eyeY + u * 1.3f)
                quadraticTo(cx + u * w * 0.9f, eyeY + u * 3.6f, cx, eyeY + u * 3.6f)
                quadraticTo(cx - u * w * 0.9f, eyeY + u * 3.6f, cx - u * w, eyeY + u * 1.3f)
                close()
            }
            drawPath(grin, Face)
            if (mood == EllaMood.CHEER) drawOval(Tongue, topLeft = Offset(cx - u * 0.8f, eyeY + u * 2.55f), size = Size(u * 1.6f, u * 0.95f))
        }
        EllaMood.CURIOUS -> {
            dotEye(l, eyeY + u * 0.1f, u * 0.55f); dotEye(r, eyeY - u * 0.1f, u * 0.72f)
            drawLine(Face, Offset(r - u * 0.8f, eyeY - u * 1.5f), Offset(r + u * 0.6f, eyeY - u * 1.9f), u * 0.35f, StrokeCap.Round)
            val p = Path().apply { moveTo(cx - u * 0.7f, eyeY + u * 2.0f); quadraticTo(cx + u * 0.1f, eyeY + u * 2.6f, cx + u * 0.9f, eyeY + u * 1.8f) }
            drawPath(p, Face, style = Stroke(width = u * 0.45f, cap = StrokeCap.Round))
        }
        EllaMood.THINKING -> {
            dotEye(l + u * 0.4f, eyeY - u * 0.4f, u * 0.6f); dotEye(r + u * 0.4f, eyeY - u * 0.4f, u * 0.6f)
            drawLine(Face, Offset(cx - u * 0.6f, eyeY + u * 2.1f), Offset(cx + u * 0.8f, eyeY + u * 1.9f), u * 0.45f, StrokeCap.Round)
        }
    }
}

/**
 * Ella: a purple dome with two ears, drawn in code (no image files). Width:height is about 2:1.
 * She floats gently, blinks, hops when [mood] turns PROUD or CHEER (or [hop] changes), tilts her head when CURIOUS,
 * and squishes when tapped ([onPoke]).
 */
@Composable
fun Ella(
    modifier: Modifier = Modifier,
    mood: EllaMood = EllaMood.HAPPY,
    hop: Any? = null,
    onPoke: (() -> Unit)? = null,
) {
    val c = LocalColors.current
    val host = LocalHost.current
    val still = remember { host.reducedMotion() }
    val loop = rememberInfiniteTransition(label = "ella")
    val bob by loop.animateFloat(0f, 1f, infiniteRepeatable(tween(4200, easing = LinearEasing)), label = "bob")
    val blink by loop.animateFloat(1f, 1f, infiniteRepeatable(keyframes {
        durationMillis = 3900; 1f at 3600; 0.1f at 3700; 1f at 3820
    }), label = "blink")
    val ear by loop.animateFloat(-1f, 1f, infiniteRepeatable(tween(2600, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "ear")
    val lift = remember { Animatable(0f) }
    val squish = remember { Animatable(0f) }
    val tilt = remember { Animatable(0f) }
    val scope = rememberCoroutineScope()
    LaunchedEffect(mood, hop) {
        if (still) return@LaunchedEffect
        if (mood == EllaMood.PROUD || mood == EllaMood.CHEER) {
            lift.animateTo(1f, tween(260, easing = FastOutSlowInEasing))
            lift.animateTo(0f, spring(dampingRatio = 0.45f, stiffness = Spring.StiffnessMediumLow))
        }
        tilt.animateTo(if (mood == EllaMood.CURIOUS) 9f else 0f, spring(dampingRatio = 0.6f))
    }
    val description = when (mood) {
        EllaMood.HAPPY -> "Ella, smiling"; EllaMood.PROUD -> "Ella, proud of you"; EllaMood.CHEER -> "Ella, cheering"
        EllaMood.CURIOUS -> "Ella, curious"; EllaMood.THINKING -> "Ella, thinking"
    }
    Canvas(
        modifier
            .semantics { contentDescription = description }
            .graphicsLayer {
                val float = if (still) 0f else sin(bob * 2 * PI).toFloat() * size.height * 0.025f
                translationY = float - lift.value * size.height * 0.22f
                scaleX = 1f + squish.value * 0.08f; scaleY = 1f - squish.value * 0.08f
                transformOrigin = androidx.compose.ui.graphics.TransformOrigin(0.5f, 1f)
                rotationZ = tilt.value * 0.35f
            }
            .let {
                if (onPoke == null) it else it.clickable(remember { MutableInteractionSource() }, indication = null) {
                    scope.launch { squish.snapTo(1f); squish.animateTo(0f, spring(dampingRatio = 0.35f, stiffness = Spring.StiffnessMedium)) }
                    onPoke()
                }
            }
    ) {
        val w = size.width; val h = size.height
        val top = h * 0.18f
        val twitch = if (still) 0f else ear * 2.5f
        fun earPath(x: Float, dir: Float) = Path().apply {
            moveTo(x - dir * w * 0.02f, top + h * 0.12f)
            cubicTo(x - dir * w * 0.04f, top - h * 0.12f, x + dir * w * 0.03f, top - h * 0.2f, x + dir * w * 0.05f, top - h * 0.08f)
            cubicTo(x + dir * w * 0.07f, top + h * 0.02f, x + dir * w * 0.05f, top + h * 0.1f, x + dir * w * 0.04f, top + h * 0.14f)
            close()
        }
        rotate(twitch, Offset(w * 0.37f, top + h * 0.1f)) { drawPath(earPath(w * 0.36f, 1f), c.brand) }
        rotate(-twitch, Offset(w * 0.63f, top + h * 0.1f)) { drawPath(earPath(w * 0.64f, -1f), c.brand) }
        val dome = Path().apply {
            moveTo(0f, h)
            cubicTo(w * 0.04f, h * 0.35f, w * 0.25f, top, w * 0.5f, top)
            cubicTo(w * 0.75f, top, w * 0.96f, h * 0.35f, w, h)
            close()
        }
        drawPath(dome, c.brand)
        // soft cheeks
        drawCircle(c.pink.copy(alpha = 0.25f), radius = w * 0.035f, center = Offset(w * 0.37f, h * 0.7f))
        drawCircle(c.pink.copy(alpha = 0.25f), radius = w * 0.035f, center = Offset(w * 0.63f, h * 0.7f))
        face(w * 0.5f, h * 0.56f, w * 0.033f, mood, if (still) 1f else blink)
    }
}

/** Ella with a speech bubble beside her. Tap her for another line when [onPoke] is given. */
@Composable
fun EllaSays(
    text: String,
    modifier: Modifier = Modifier,
    mood: EllaMood = EllaMood.HAPPY,
    size: Dp = 72.dp,
    hop: Any? = null,
    onPoke: (() -> Unit)? = null,
) {
    Row(modifier, verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Ella(Modifier.size(size, size / 2 + 4.dp), mood, hop, onPoke)
        // Ella's bubble: white with a hairline edge, her words in Synonym; the small corner points at her.
        val bubble = RoundedCornerShape(topStart = 18.dp, topEnd = 18.dp, bottomEnd = 18.dp, bottomStart = 4.dp)
        Box(
            Modifier.weight(1f, fill = false).padding(bottom = 10.dp).clip(bubble).background(Ella.white)
                .border(1.5.dp, Ella.hairline, bubble).padding(horizontal = 14.dp, vertical = 10.dp)
        ) { Txt(text, sans(15.sp, FontWeight.SemiBold, lineHeight = 20.sp)) }
    }
}

/** Ella's words. Warm, short, never scolding. */
object EllaLines {
    val right = listOf("Well done!", "Nice one!", "Spot on!", "You've got it!", "Shabaash!", "Perfect!", "Great thinking!")
    val wrong = listOf("Almost! Here's the trick.", "Good try. Read this once.", "Tricky one! Here's why.",
        "Close! Look at the rule below.", "That's how we learn. One more look.")
    val poke = listOf("Hi! I'm Ella. Let's learn a little grammar today.", "Five minutes a day is enough.",
        "Mistakes come back later, so you can fix them.", "Tap the play button to hear any sentence.",
        "Your streak grows every day you practise.", "Try the level test any time from Settings.")
    fun pick(list: List<String>, seed: Int) = list[seed.mod(list.size)]

    fun greeting(hour: Int, streak: Int, mistakes: Int): String = when {
        mistakes >= 3 -> "You have $mistakes questions to fix. Let's clear them!"
        streak >= 2 -> "$streak days in a row! Keep it going."
        hour < 12 -> "Good morning! Ready for some grammar?"
        hour < 17 -> "Good afternoon! A quick lesson?"
        else -> "Good evening! Five minutes of grammar?"
    }

    fun result(percent: Int): String = when {
        percent >= 100 -> "Every single one! I'm so proud of you."
        percent >= 80 -> "Brilliant work. You really know this."
        percent >= 60 -> "Good job! The tricky ones will come back for practice."
        else -> "Good start! Read the lesson once more, then try again."
    }
}

private class Bit(val x: Float, val speed: Float, val sway: Float, val size: Float, val color: Color, val spin: Float, val delay: Float)

/** A short burst of Ella-coloured confetti (skipped when animations are off). Change [key] to fire again. */
@Composable
fun Confetti(key: Any?, modifier: Modifier = Modifier.fillMaxSize()) {
    val c = LocalColors.current
    val host = LocalHost.current
    if (remember { host.reducedMotion() }) return
    val t = remember(key) { Animatable(0f) }
    var seed by remember { mutableIntStateOf(0) }
    LaunchedEffect(key) { seed++; t.snapTo(0f); t.animateTo(1f, tween(2200, easing = LinearEasing)) }
    val colors = listOf(c.brand, c.pink, c.accent, c.good, Color(0xFF5B7DEF), c.sun)
    val bits = remember(seed) {
        val r = Random(seed)
        List(70) { Bit(r.nextFloat(), 0.7f + r.nextFloat() * 0.6f, r.nextFloat() * 2f - 1f, 5f + r.nextFloat() * 7f, colors[r.nextInt(colors.size)], r.nextFloat() * 720f, r.nextFloat() * 0.25f) }
    }
    if (t.value >= 1f) return
    Canvas(modifier) {
        val p = t.value
        bits.forEach { b ->
            val q = ((p - b.delay) / (1f - b.delay)).coerceIn(0f, 1f)
            if (q <= 0f) return@forEach
            val x = size.width * b.x + sin(q * 6f + b.sway * 3f) * 28f * b.sway
            val y = -20f + q * b.speed * size.height
            val alpha = if (q > 0.8f) (1f - q) / 0.2f else 1f
            rotate(b.spin * q, Offset(x, y)) {
                drawRect(b.color.copy(alpha = alpha), topLeft = Offset(x - b.size / 2, y - b.size / 4), size = Size(b.size * 1.2f, b.size * 0.6f))
            }
        }
    }
}
