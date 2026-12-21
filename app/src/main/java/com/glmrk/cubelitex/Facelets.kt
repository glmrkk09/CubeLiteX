package com.glmrk.cubelitex

import androidx.compose.ui.graphics.Color

/** Sticker colour palette used by the Solve screen (index = colour id). */
val PAL_NAMES = listOf("White", "Yellow", "Green", "Blue", "Red", "Orange")
val PAL_COLORS = listOf(
    Color(0xFFF2F2F2), Color(0xFFFDD835), Color(0xFF25B351), Color(0xFF2F6FE6), Color(0xFFE53935), Color(0xFFFF8A1E)
)
val UNSET_COLOR = Color(0xFF6B6485)

/** Standard centre colour of each face U R F D L B. */
val CEN = intArrayOf(0, 4, 2, 1, 5, 3)
val SOLVED_ST: List<Int> = List(54) { CEN[it / 9] }

/** One parsed move: axis (0 x,1 y,2 z), the layers it turns, direction sign and quarter-turn count (-1, 1, 2). */
class MoveSpec(val a: Int, val ls: List<Int>, val d: Int, val k: Int)

object Facelets {
    private val MVD: Map<Char, Triple<Int, List<Int>, Int>> = mapOf(
        'U' to Triple(1, listOf(1), -1), 'D' to Triple(1, listOf(-1), 1),
        'R' to Triple(0, listOf(1), -1), 'L' to Triple(0, listOf(-1), 1),
        'F' to Triple(2, listOf(1), -1), 'B' to Triple(2, listOf(-1), 1),
        'M' to Triple(0, listOf(0), 1), 'E' to Triple(1, listOf(0), 1), 'S' to Triple(2, listOf(0), -1),
        'r' to Triple(0, listOf(1, 0), -1), 'l' to Triple(0, listOf(-1, 0), 1),
        'u' to Triple(1, listOf(1, 0), -1), 'd' to Triple(1, listOf(-1, 0), 1),
        'f' to Triple(2, listOf(1, 0), -1), 'b' to Triple(2, listOf(-1, 0), 1),
        'x' to Triple(0, listOf(-1, 0, 1), -1), 'y' to Triple(1, listOf(-1, 0, 1), -1), 'z' to Triple(2, listOf(-1, 0, 1), -1)
    )
    private val re = Regex("^([URFDLB]w|[URFDLBMESxyzrludfb])(2'?|')?$")

    fun mv(t: String): MoveSpec? {
        val m = re.matchEntire(t) ?: return null
        var base = m.groupValues[1]
        if (base.length > 1) base = base[0].lowercase()
        val v = MVD[base[0]] ?: return null
        val suf = m.groupValues[2]
        val k = if (suf.startsWith("2")) 2 else if (suf == "'") -1 else 1
        return MoveSpec(v.first, v.second, v.third, k)
    }

    /** Apply move [m] |q| times (negative q = reversed) to a 54-sticker colour list. */
    fun ap(s0: List<Int>, m: MoveSpec, q: Int): List<Int> {
        var s = s0
        repeat(Math.abs(q)) {
            val dd = m.d * (if (q < 0) -1 else 1)
            val t = IntArray(54)
            for (i in 0 until 54) {
                var o = i
                if (Solver.FLP[i][m.a] in m.ls) {
                    o = Solver.IDX[key(Solver.rot(Solver.FLP[i], m.a, dd), Solver.rot(Solver.FLN[i], m.a, dd))]!!
                }
                t[o] = s[i]
            }
            s = t.toList()
        }
        return s
    }

    private fun key(p: IntArray, n: IntArray) =
        (((p[0] + 1) * 3 + p[1] + 1) * 3 + p[2] + 1) * 27 + (n[0] + 1) * 9 + (n[1] + 1) * 3 + (n[2] + 1)

    fun runA(s: List<Int>, tokens: List<String>): List<Int> = tokens.fold(s) { acc, t -> val m = mv(t)!!; ap(acc, m, m.k) }

    fun invT(t: String): String {
        val base = t.replace(Regex("2'?$|'$"), "")
        return if (Regex("2'?$").containsMatchIn(t)) base + "2" else if (t.endsWith("'")) base else "$base'"
    }

    fun invA(tokens: List<String>): List<String> = tokens.reversed().map(::invT)

    /** Sticker index lookup by position+normal (for the 3D renderer). */
    fun stickerIndex(p: IntArray, n: IntArray): Int = Solver.IDX[key(p, n)] ?: -1
}
