package dev.gaurav.cointrack

import android.content.res.Resources
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.math.PI
import kotlin.math.sin

// The cache owns decoded pixels only. Tint, mode and live labels always come from the caller.
private data class Artwork(val resource: Int, val sample: Int)

private object Pictures : LruCache<Artwork, ImageBitmap>(12 * 1024 * 1024) {
    override fun sizeOf(key: Artwork, value: ImageBitmap) = value.width * value.height * 4

    // A sheet and the screen under it can request the same artwork in a single frame.
    // Serialize cache misses off the UI thread to avoid decoding the same large bitmap twice.
    private val decoder = Mutex()
    suspend fun decode(resources: Resources, key: Artwork): ImageBitmap? = withContext(Dispatchers.IO) {
        decoder.withLock {
            get(key) ?: BitmapFactory.decodeResource(resources, key.resource, BitmapFactory.Options().apply {
                inSampleSize = key.sample
                inScaled = false
            })?.asImageBitmap()?.also { put(key, it) }
        }
    }
}

@Composable
private fun artwork(id: Int, thumbnail: Boolean): ImageBitmap? {
    val resources = LocalContext.current.resources
    val request = Artwork(id, if (thumbnail) 4 else 1)
    // Restart with the new picture or a clean sky, never an old day scene under new night ink.
    return key(request) {
        val image by produceState(Pictures.get(request)) {
            if (value == null) {
                val decoded = Pictures.decode(resources, request)
                // Publish ready images together at the next frame boundary.
                withFrameNanos { value = decoded }
            }
        }
        image
    }
}

/** The left side is reserved for dynamic type. Art remains decorative and never owns a hit target. */
@Composable
internal fun Scene(
    modifier: Modifier,
    palette: Palette = colors,
    thumbnail: Boolean = false,
    fade: Boolean = true,
    pulse: Any? = null,
    wideText: Boolean = false
) {
    val image = artwork(palette.art, thumbnail)
    val progress = remember { Animatable(1f) }
    LaunchedEffect(pulse, palette.reduced) {
        if (pulse != null && !palette.reduced) {
            progress.snapTo(0f)
            progress.animateTo(1f, tween(1150))
        } else progress.snapTo(1f)
    }
    val protectFullWidth = wideText || LocalDensity.current.fontScale > 1.1f
    val mirrored = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(modifier.clipToBounds().background(palette.sky).graphicsLayer { scaleX = if (mirrored) -1f else 1f }) {
        if (image != null) {
            Image(
                image, null, Modifier.fillMaxSize().testTag("${if (thumbnail) "tile" else "scene"}-${palette.edition.id}-${palette.night}"),
                alignment = AbsoluteAlignment.CenterRight, contentScale = ContentScale.Crop
            )
        }
        if (!thumbnail) Canvas(Modifier.fillMaxSize()) {
            if (progress.value < 1f) {
                sceneResponse(palette.edition.scene.effect, progress.value, palette)
            }
            val clear = palette.sky.copy(alpha = 0f)
            // Keep highlights (including snow and meteors) behind the same contrast treatment.
            val shade = palette.sky.copy(alpha = if (palette.night) .62f else .69f)
            drawRect(Brush.horizontalGradient(
                0f to palette.sky.copy(alpha = .72f),
                .56f to shade,
                .74f to if (protectFullWidth) shade else clear
            ))
            if (fade) drawRect(Brush.verticalGradient(.72f to clear, 1f to palette.paper))
        }
    }
}

private fun DrawScope.sceneResponse(effect: Effect, t: Float, p: Palette) {
    val strength = sin(PI * t).toFloat().coerceIn(0f, 1f)
    val width = maxOf(size.width, size.height * 2)
    val height = width / 2
    fun point(x: Float, y: Float) = Offset(size.width - width * (1f - x), (size.height - height) / 2 + height * y)
    val light = if (p.night) p.accent else p.surface
    when (effect) {
        Effect.RIPPLE -> {
            val center = point(.77f, .65f)
            repeat(3) { i ->
                val phase = (t - i * .15f).coerceAtLeast(0f)
                val r = (phase * 70).dp.toPx()
                if (r > 0f) drawOval(
                    light.copy(alpha = (1 - phase) * strength),
                    topLeft = center - Offset(r, .55f * r), size = Size(2 * r, 1.1f * r),
                    style = Stroke(width = 1.4.dp.toPx())
                )
            }
        }
        Effect.METEOR -> {
            val head = point(.96f - t * .39f, .05f + t * .45f)
            val tail = point(1.08f - t * .39f, -.09f + t * .45f)
            drawLine(Brush.linearGradient(listOf(Color.White.copy(.92f * strength), light.copy(0f)), head, tail),
                head, tail, 2.dp.toPx(), cap = StrokeCap.Round)
            drawCircle(light.copy(alpha = strength), 3.dp.toPx(), head)
        }
        Effect.SNOW -> {
            val star = point(.738f, .17f)
            val radius = (10 + strength * 32).dp.toPx()
            drawCircle(Brush.radialGradient(listOf(p.warm.copy(.62f * strength), p.warm.copy(0f)), star, radius),
                radius, star)
            repeat(32) { i ->
                val x = .46f + ((37 * i) % 53) * .01f + .03f * sin(t * 3 + i)
                val y = (i * 13 % 29) / 33f + t * .24f
                drawCircle(Color.White.copy(alpha = strength * .8f), (.7f + (i % 4) * .45f).dp.toPx(), point(x, y))
            }
        }
        Effect.GLOW -> {
            val lamp = point(.757f, .68f)
            val radius = (10 + strength * 28).dp.toPx()
            drawCircle(Brush.radialGradient(listOf(light.copy(.68f * strength), light.copy(0f)), lamp, radius),
                radius, lamp)
            repeat(9) { i ->
                val at = point(.55f + .35f * i / 9f, .72f - .18f * t - (i * 7 % 5) * .057f)
                drawCircle(light.copy(alpha = strength), (1f + i % 3 * .28f).dp.toPx(), at)
            }
        }
    }
}
