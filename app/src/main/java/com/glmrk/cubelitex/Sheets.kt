package com.glmrk.cubelitex

import android.content.Context
import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

fun toast(ctx: Context, msg: String) = Toast.makeText(ctx, msg, Toast.LENGTH_SHORT).show()

fun rich(html: String): AnnotatedString = buildAnnotatedString {
    var i = 0
    while (i < html.length) {
        when {
            html.startsWith("<b>", i) -> { pushStyle(SpanStyle(fontWeight = FontWeight.Bold)); i += 3 }
            html.startsWith("</b>", i) -> { pop(); i += 4 }
            html.startsWith("<i>", i) -> { pushStyle(SpanStyle(fontStyle = FontStyle.Italic)); i += 3 }
            html.startsWith("</i>", i) -> { pop(); i += 4 }
            else -> { append(html[i]); i++ }
        }
    }
}

@Composable
fun Sheet(visible: Boolean, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val p = LocalPal.current
    val prog by animateFloatAsState(if (visible) 1f else 0f, tween(if (visible) 380 else 280, easing = FastOutSlowInEasing), label = "sheet")
    if (prog <= 0.001f && !visible) return
    BackHandler(visible) { onDismiss() }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val maxH = maxHeight * 0.86f
        Box(
            Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.7f * prog))
                .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onDismiss() },
            contentAlignment = Alignment.BottomCenter
        ) {
            val shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp)
            Column(
                Modifier.widthIn(max = 540.dp).fillMaxWidth().heightIn(max = maxH)
                    .graphicsLayer { translationY = (1f - prog) * size.height }
                    .clip(shape).background(p.card).border(1.dp, p.line, shape)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {}
                    .navigationBarsPadding().imePadding().padding(start = 18.dp, end = 18.dp, top = 12.dp, bottom = 16.dp)
            ) {
                Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp).width(44.dp).height(5.dp).clip(RoundedCornerShape(3.dp)).background(p.line))
                content()
            }
        }
    }
}

@Composable
fun Lbl(text: String) {
    Text(text.uppercase(), color = LocalPal.current.mut, fontSize = 11.sp, fontWeight = FontWeight.SemiBold, letterSpacing = 0.9.sp,
        modifier = Modifier.padding(top = 10.dp, bottom = 4.dp))
}

@Composable
fun AlgBox(text: String, muted: Boolean = false, modifier: Modifier = Modifier) {
    val p = LocalPal.current
    Text(
        text, color = if (muted) p.mut else p.fg, fontFamily = FontFamily.Monospace, fontSize = if (muted) 13.sp else 14.sp, lineHeight = 21.sp,
        modifier = modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(p.card2).border(1.dp, p.line, RoundedCornerShape(14.dp)).padding(horizontal = 12.dp, vertical = 8.dp)
    )
}

@Composable
fun ActBtn(text: String, modifier: Modifier = Modifier, kind: Int = 0, onClick: () -> Unit) {
    val p = LocalPal.current
    val shape = RoundedCornerShape(14.dp)
    val bg = when (kind) {
        1 -> Modifier.background(Brush.linearGradient(listOf(p.ac, androidx.compose.ui.graphics.lerp(p.ac, Color.White, 0.2f))))
        2 -> Modifier.background(Brush.linearGradient(listOf(OK, Color(0xFF12B856))))
        else -> Modifier.background(Brush.linearGradient(listOf(p.card2, p.card)))
    }
    Box(
        modifier.clip(shape).then(bg).border(1.dp, if (kind == 0) p.line else Color.Transparent, shape).clickable(onClick = onClick).padding(vertical = 11.dp, horizontal = 8.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = if (kind == 0) p.fg else Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1) }
}

@Composable
fun ActRow(content: @Composable RowScope.() -> Unit) {
    Row(Modifier.fillMaxWidth().padding(top = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), content = content)
}
