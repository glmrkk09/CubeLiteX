package com.glmrk.cubelitex

/** Port of the move engine: parses algs, inverts them, and applies them to a sticker model. */
object CubeSim {
    data class Mv(val t: String, val ax: Int, val s: Int, val n: Int, val lo: Int, val hi: Int)
    class Sticker(var p: IntArray, var n: IntArray, val c: Char, val o: IntArray)

    // axis(0=x,1=y,2=z), sign, lo, hi
    private val table: Map<String, IntArray> = mapOf(
        "R" to intArrayOf(0, 1, 1, 1), "L" to intArrayOf(0, -1, -1, -1), "M" to intArrayOf(0, -1, 0, 0),
        "r" to intArrayOf(0, 1, 0, 1), "l" to intArrayOf(0, -1, -1, 0), "x" to intArrayOf(0, 1, -1, 1),
        "U" to intArrayOf(1, -1, -1, -1), "D" to intArrayOf(1, 1, 1, 1), "E" to intArrayOf(1, 1, 0, 0),
        "u" to intArrayOf(1, -1, -1, 0), "d" to intArrayOf(1, 1, 0, 1), "y" to intArrayOf(1, -1, -1, 1),
        "F" to intArrayOf(2, 1, 1, 1), "B" to intArrayOf(2, -1, -1, -1), "S" to intArrayOf(2, 1, 0, 0),
        "f" to intArrayOf(2, 1, 0, 1), "b" to intArrayOf(2, -1, -1, 0), "z" to intArrayOf(2, 1, -1, 1)
    )
    private val re = Regex("^([URFDLBMESxyz]|[urfdlb])(w?)(2'|2|')?$")

    fun parse(alg: String): List<Mv>? {
        val out = ArrayList<Mv>()
        for (tok in alg.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }) {
            val m = re.matchEntire(tok) ?: return null
            var k = m.groupValues[1]
            if (m.groupValues[2].isNotEmpty() && k[0] in "URFDLB") k = k.lowercase()
            val v = table[k] ?: return null
            val suf = m.groupValues[3]
            out.add(Mv(tok, v[0], v[1] * (if (suf == "'") -1 else 1), if (suf.startsWith("2")) 2 else 1, v[2], v[3]))
        }
        return out
    }

    fun invert(alg: String): String = alg.trim().split(Regex("\\s+")).filter { it.isNotEmpty() }.reversed()
        .joinToString(" ") { if (it.endsWith("'")) it.dropLast(1) else if (it.endsWith("2")) it else "$it'" }

    private fun q(ax: Int, s: Int): IntArray = when (ax) {
        0 -> intArrayOf(1, 0, 0, 0, 0, -s, 0, s, 0)
        1 -> intArrayOf(0, 0, s, 0, 1, 0, -s, 0, 0)
        else -> intArrayOf(0, -s, 0, s, 0, 0, 0, 0, 1)
    }

    private fun mulv(m: IntArray, v: IntArray) = intArrayOf(
        m[0] * v[0] + m[1] * v[1] + m[2] * v[2],
        m[3] * v[0] + m[4] * v[1] + m[5] * v[2],
        m[6] * v[0] + m[7] * v[1] + m[8] * v[2]
    )

    private fun faceOf(n: IntArray): Char = when {
        n[1] == -1 -> 'U'; n[1] == 1 -> 'D'; n[2] == 1 -> 'F'; n[2] == -1 -> 'B'; n[0] == 1 -> 'R'; else -> 'L'
    }

    fun solved(): List<Sticker> {
        val st = ArrayList<Sticker>()
        for (x in -1..1) for (y in -1..1) for (z in -1..1) {
            listOf(x to intArrayOf(x, 0, 0), y to intArrayOf(0, y, 0), z to intArrayOf(0, 0, z)).forEach { (c, n) ->
                if (c != 0) st.add(Sticker(intArrayOf(x, y, z), n, faceOf(n), intArrayOf(x, y, z)))
            }
        }
        return st
    }

    fun apply(st: List<Sticker>, m: Mv) {
        val mat = q(m.ax, m.s)
        for (s in st) {
            if (s.p[m.ax] in m.lo..m.hi) repeat(m.n) { s.p = mulv(mat, s.p); s.n = mulv(mat, s.n) }
        }
    }

    fun applyAlg(st: List<Sticker>, alg: String): Boolean {
        val mv = parse(alg) ?: return false
        mv.forEach { apply(st, it) }
        return true
    }
    private fun mm3(a: IntArray, b: IntArray): IntArray {
        val r = IntArray(9)
        for (i in 0 until 3) for (j in 0 until 3) r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j]
        return r
    }

    fun derot(ms: List<Mv>): List<Mv> {
        var g = intArrayOf(1, 0, 0, 0, 1, 0, 0, 0, 1)
        val out = ArrayList<Mv>()
        for (m in ms) {
            if (m.lo == -1 && m.hi == 1) {
                val qm = q(m.ax, m.s)
                repeat(m.n) { g = mm3(qm, g) }
                continue
            }
            val a = intArrayOf(g[m.ax * 3], g[m.ax * 3 + 1], g[m.ax * 3 + 2])
            val j = a.indexOfFirst { it != 0 }
            val sg = a[j]
            out.add(Mv(m.t, j, m.s * sg, m.n, if (sg > 0) m.lo else -m.hi, if (sg > 0) m.hi else -m.lo))
        }
        return out
    }

    fun invMoves(ms: List<Mv>): List<Mv> = ms.reversed().map { it.copy(s = -it.s) }

    private fun cross(a: IntArray, b: IntArray) = intArrayOf(a[1] * b[2] - a[2] * b[1], a[2] * b[0] - a[0] * b[2], a[0] * b[1] - a[1] * b[0])

    fun normalize(st: List<Sticker>): List<Sticker> {
        val u = st.first { it.c == 'U' && it.o[0] == 0 && it.o[1] == -1 && it.o[2] == 0 }
        val f = st.first { it.c == 'F' && it.o[0] == 0 && it.o[1] == 0 && it.o[2] == 1 }
        val a = u.n
        val b = f.n
        val s = arrayOf(a, b, cross(a, b))
        val t = arrayOf(intArrayOf(0, -1, 0), intArrayOf(0, 0, 1), intArrayOf(-1, 0, 0))
        val m = IntArray(9)
        for (k in 0 until 3) for (i in 0 until 3) for (j in 0 until 3) m[i * 3 + j] += t[k][i] * s[k][j]
        st.forEach { it.p = mulv(m, it.p); it.n = mulv(m, it.n) }
        return st
    }

    fun caseOf(alg: String): List<Sticker> {
        val st = solved()
        parse(alg)?.let { m -> invMoves(derot(m)).forEach { apply(st, it) } }
        return normalize(st)
    }

    fun caseRaw(alg: String): List<Sticker> {
        val st = solved()
        parse(alg)?.let { m -> invMoves(derot(m)).forEach { apply(st, it) } }
        return st
    }
}
