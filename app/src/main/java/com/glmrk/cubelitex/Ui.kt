package com.glmrk.cubelitex

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.material3.Typography
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Constraints
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.roundToInt

/** Look of the cards: r scales every corner radius, glow draws the soft coloured shadow. */
data class UiStyle(val name: String, val r: Float, val glow: Boolean, val glowA: Float = 0.30f, val stroke: Float = 0.22f)

/** Same list as the web app: Default, Glass, Flat, Sharp, Neon, Soft, Retro. */
val STYLES: Map<String, UiStyle> = linkedMapOf(
    "default" to UiStyle("Default", 1f, false),
    "glass" to UiStyle("Glass", 1f, false, stroke = 0.45f),
    "flat" to UiStyle("Flat", 0.8f, false, stroke = 0.05f),
    "sharp" to UiStyle("Sharp", 0.3f, false),
    "neon" to UiStyle("Neon", 1f, true, glowA = 0.80f, stroke = 0.85f),
    "soft" to UiStyle("Soft", 1f, true),
    "retro" to UiStyle("Retro", 0.4f, false, stroke = 0.6f)
)

/** The whole UI is drawn a bit smaller so it matches the proportions of the web app. */
const val UI_SCALE = 0.78f

val LocalUi = staticCompositionLocalOf { STYLES["soft"]!! }

private fun svgIcon(name: String, vararg paths: String): ImageVector =
    ImageVector.Builder(name, 24.dp, 24.dp, 24f, 24f).apply {
        paths.forEach { d ->
            addPath(PathParser().parsePathString(d).toNodes(), stroke = SolidColor(Color.Black), strokeLineWidth = 2f, strokeLineCap = StrokeCap.Round, strokeLineJoin = StrokeJoin.Round)
        }
    }.build()

val GithubIcon: ImageVector by lazy {
    svgIcon("github", "M9 19c-5 1.5-5-2.5-7-3m14 6v-3.87a3.37 3.37 0 0 0-.94-2.61c3.14-.35 6.44-1.54 6.44-7A5.44 5.44 0 0 0 20 4.77 5.07 5.07 0 0 0 19.91 1S18.73.65 16 2.48a13.38 13.38 0 0 0-7 0C6.27.65 5.09 1 5.09 1A5.07 5.07 0 0 0 5 4.77a5.44 5.44 0 0 0-1.5 3.78c0 5.42 3.3 6.61 6.44 7A3.37 3.37 0 0 0 9 18.13V22")
}
val TiktokIcon: ImageVector by lazy {
    svgIcon("tiktok", "M14 3v11.5a3.5 3.5 0 1 1-3.5-3.5", "M14 3c.4 2.6 2.1 4.2 5 4.4")
}

/** Light lavender used for titles and scrambles. */
val LAV = Color(0xFFD9CCF5)

/** Page background: the palette colour with a soft accent haze at the top and bottom. */
fun Modifier.glowBg(p: Pal): Modifier = this.background(p.bg).drawBehind {
    drawRect(Brush.radialGradient(listOf(p.ac.copy(alpha = 0.15f), Color.Transparent), center = Offset(size.width * 0.5f, 0f), radius = size.width * 1.05f))
    drawRect(Brush.radialGradient(listOf(p.ac.copy(alpha = 0.12f), Color.Transparent), center = Offset(size.width * 0.5f, size.height), radius = size.width * 1.05f))
}

/** Rounded card with the soft accent glow. Apply padding AFTER this modifier. */
@Composable
fun Modifier.cardBox(r: Dp = 22.dp, fill: Color? = null, stroke: Color? = null, glow: Boolean = true): Modifier {
    val p = LocalPal.current
    val u = LocalUi.current
    val shape = RoundedCornerShape(r * u.r)
    val base = if (u.glow && glow) this.shadow(12.dp, shape, ambientColor = p.ac.copy(alpha = u.glowA), spotColor = p.ac.copy(alpha = u.glowA)) else this
    return base.clip(shape).background(fill ?: p.card, shape).border(1.dp, stroke ?: lerp(p.line, p.ac, u.stroke), shape)
}

@Composable
fun GradText(text: String, size: TextUnit, modifier: Modifier = Modifier, colors: List<Color> = listOf(Color.White, LAV), weight: FontWeight = FontWeight.Normal) {
    Text(text, modifier, fontSize = size, fontWeight = weight, maxLines = 1, style = TextStyle(brush = Brush.horizontalGradient(colors)))
}

/** Rounded square icon button used on the timer and the solver. */
@Composable
fun SquareBtn(icon: ImageVector, desc: String, tint: Color, size: Dp = 40.dp, glow: Color? = null, enabled: Boolean = true, fill: Color? = null, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(14.dp * LocalUi.current.r)
    val m = if (glow != null) Modifier.shadow(10.dp, shape, ambientColor = glow, spotColor = glow) else Modifier
    Box(
        Modifier.size(size).then(m).clip(shape).background(fill ?: p.card, shape)
            .border(1.dp, glow?.copy(alpha = 0.6f) ?: p.line.copy(alpha = 0.7f), shape).clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) { Icon(icon, desc, tint = if (enabled) tint else tint.copy(alpha = 0.45f), modifier = Modifier.size(size * 0.55f)) }
}

/** Thin pill slider with a big accent thumb. */
@Composable
fun SoftSlider(
    value: Float, onChange: (Float) -> Unit, range: ClosedFloatingPointRange<Float>, modifier: Modifier = Modifier, step: Float = 0f,
    onActive: (Boolean) -> Unit = {}
) {
    val p = LocalPal.current
    val cb by rememberUpdatedState(onChange)
    val cbActive by rememberUpdatedState(onActive)
    var w by remember { mutableFloatStateOf(1f) }
    var tapping by remember { mutableStateOf(false) }
    var dragging by remember { mutableStateOf(false) }
    val active = tapping || dragging
    LaunchedEffect(active) { cbActive(active) }
    DisposableEffect(Unit) { onDispose { cbActive(false) } }
    val tp = with(LocalDensity.current) { 28.dp.toPx() }
    val frac = ((value - range.start) / (range.endInclusive - range.start)).coerceIn(0f, 1f)
    fun set(x: Float) {
        val f = ((x - tp / 2f) / (w - tp).coerceAtLeast(1f)).coerceIn(0f, 1f)
        var v = range.start + f * (range.endInclusive - range.start)
        if (step > 0f) v = Math.round(v / step) * step
        cb(v.coerceIn(range.start, range.endInclusive))
    }
    Box(
        modifier.height(40.dp).onSizeChanged { w = it.width.toFloat() }
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = {
                        // a short hold counts as "adjusting"; a quick scroll across the slider does not
                        coroutineScope {
                            val j = launch { delay(150); tapping = true }
                            tryAwaitRelease()
                            j.cancel()
                            tapping = false
                        }
                    },
                    onTap = { set(it.x) }
                )
            }
            .pointerInput(Unit) {
                detectHorizontalDragGestures(
                    onDragStart = { dragging = true; set(it.x) },
                    onDragEnd = { dragging = false },
                    onDragCancel = { dragging = false },
                    onHorizontalDrag = { c, _ -> set(c.position.x) }
                )
            },
        contentAlignment = Alignment.CenterStart
    ) {
        Box(Modifier.fillMaxWidth().height(12.dp).clip(CircleShape).background(p.bg.copy(alpha = 0.55f)).border(1.dp, p.line, CircleShape))
        Box(Modifier.offset { IntOffset(((w - tp) * frac).roundToInt(), 0) }.size(28.dp)
            .shadow(10.dp, CircleShape, ambientColor = p.ac, spotColor = p.ac).background(p.ac, CircleShape).border(3.dp, Color.White.copy(alpha = 0.92f), CircleShape))
    }
}

/**
 * One-line text that shrinks to fit, then wraps if even the smallest size is too wide.
 * The size is worked out in a single measuring pass (no step-by-step shrinking), and the box keeps the
 * height of a full-size line, so the text and everything below it never jump when the text changes.
 */
@Composable
fun FitLine(text: String, color: Color, modifier: Modifier = Modifier, maxSp: Float = 22f, minSp: Float = 12f) {
    val measurer = rememberTextMeasurer()
    val style = LocalTextStyle.current
    val dn = LocalDensity.current
    val minH = with(dn) { (maxSp * 1.35f).sp.toDp() }
    BoxWithConstraints(modifier.heightIn(min = minH), contentAlignment = Alignment.Center) {
        val avail = constraints.maxWidth
        fun widthAt(sp: Float) = measurer.measure(text, style.copy(fontSize = sp.sp), softWrap = false, maxLines = 1).size.width
        val size = remember(text, avail, style.fontFamily, dn.density, dn.fontScale) {
            if (avail <= 0 || avail == Constraints.Infinity) maxSp
            else {
                val w = widthAt(maxSp)
                var s = if (w <= avail) maxSp else (maxSp * avail / w.toFloat()).coerceIn(minSp, maxSp)
                var guard = 0
                while (s > minSp && widthAt(s) > avail && guard++ < 12) s = (s - 0.25f).coerceAtLeast(minSp)
                s
            }
        }
        val wrap = size <= minSp && widthAt(minSp) > avail
        Text(
            text, color = color, fontSize = size.sp, lineHeight = (size * 1.35f).sp,
            maxLines = if (wrap) 4 else 1, softWrap = wrap,
            textAlign = androidx.compose.ui.text.style.TextAlign.Center
        )
    }
}

/** Material typography with the chosen font on every style. */
fun typographyOf(ff: FontFamily): Typography {
    val t = Typography()
    return t.copy(
        displayLarge = t.displayLarge.copy(fontFamily = ff), displayMedium = t.displayMedium.copy(fontFamily = ff), displaySmall = t.displaySmall.copy(fontFamily = ff),
        headlineLarge = t.headlineLarge.copy(fontFamily = ff), headlineMedium = t.headlineMedium.copy(fontFamily = ff), headlineSmall = t.headlineSmall.copy(fontFamily = ff),
        titleLarge = t.titleLarge.copy(fontFamily = ff), titleMedium = t.titleMedium.copy(fontFamily = ff), titleSmall = t.titleSmall.copy(fontFamily = ff),
        bodyLarge = t.bodyLarge.copy(fontFamily = ff), bodyMedium = t.bodyMedium.copy(fontFamily = ff), bodySmall = t.bodySmall.copy(fontFamily = ff),
        labelLarge = t.labelLarge.copy(fontFamily = ff), labelMedium = t.labelMedium.copy(fontFamily = ff), labelSmall = t.labelSmall.copy(fontFamily = ff)
    )
}
