package com.glmrk.cubelitex

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val ROT = listOf("x", "x'", "x2", "y", "y'", "y2", "z", "z'", "z2")

/** Same steps as the web app: turn the cube so the cross colour is on the bottom, then search. */
private fun findCross(scramble: String, color: String): List<String>? = try {
    // face order U R F D L B
    val target = when (color.lowercase()) { "yellow" -> 3; "green" -> 2; "blue" -> 5; "red" -> 1; "orange" -> 4; else -> 0 }
    val front = if (target == 0 || target == 3) 2 else 0
    var f = Facelets.runA(List(54) { it / 9 }, scramble.trim().split(Regex("\\s+")).filter { it.isNotEmpty() })
    fun turn(h: List<Int>, depth: Int): List<Int>? {
        if (h[31] == target && h[22] == front) return h
        if (depth == 0) return null
        for (r in ROT) {
            val m = Facelets.mv(r)!!
            turn(Facelets.ap(h, m, m.k), depth - 1)?.let { return it }
        }
        return null
    }
    f = turn(f, 3) ?: f
    val centers = IntArray(6)
    for (k in 0 until 6) centers[f[k * 9 + 4]] = k
    val cubie = Solver.toCubie(IntArray(54) { centers[f[it]] }).c
    if (cubie == null) null else Methods(listOf("white", "red", "green", "yellow", "orange", "blue")).crossSol(cubie)
} catch (e: Exception) { null }

private class Result(val moves: List<String>?)

@Composable
fun CrossHintDialog(scramble: String, color: String, onClose: () -> Unit) {
    val p = LocalPal.current
    val result by produceState<Result?>(null, scramble, color) {
        value = withContext(Dispatchers.Default) { Result(findCross(scramble, color)) }
    }
    var shown by remember(scramble) { mutableStateOf(0) }
    val moves = result?.moves
    Dialog(onClose) {
        Column(
            Modifier.fillMaxWidth().clip(RoundedCornerShape(28.dp)).background(p.card).border(1.dp, p.line, RoundedCornerShape(28.dp)).padding(22.dp),
            horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text("Cross hint", color = p.fg, fontSize = 20.sp, fontWeight = FontWeight.Bold)
            Text(when {
                result == null -> "Finding the shortest cross..."
                moves == null -> "Could not find a cross solution"
                else -> "${moves.size} move" + if (moves.size == 1) "" else "s"
            }, color = p.mut, fontSize = 14.sp)
            if (moves != null) Text(
                if (moves.isEmpty()) "Cross already solved!" else moves.mapIndexed { i, m -> if (i < shown) m else "•" }.joinToString(" "),
                color = p.fg, fontSize = 26.sp, fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, modifier = Modifier.padding(vertical = 10.dp)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                HintButton("Next move", Modifier.weight(1f)) { if (moves != null && shown < moves.size) shown++ }
                HintButton("Show all", Modifier.weight(1f)) { shown = moves?.size ?: 0 }
            }
            HintButton("Close", Modifier.fillMaxWidth(), onClose)
        }
    }
}

@Composable
private fun HintButton(text: String, modifier: Modifier, onClick: () -> Unit) {
    val p = LocalPal.current
    Box(
        modifier.clip(RoundedCornerShape(14.dp)).border(1.dp, p.line, RoundedCornerShape(14.dp)).clickable(onClick = onClick).padding(vertical = 13.dp),
        contentAlignment = Alignment.Center
    ) { Text(text, color = p.fg, fontSize = 15.sp) }
}
