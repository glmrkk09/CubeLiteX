package com.glmrk.cubelitex

/** Cubie-level cube state. m = how far the centres were turned by M slice moves (0..3). */
class Cubie(val cp: IntArray, val co: IntArray, val ep: IntArray, val eo: IntArray, val m: Int = 0)
class CubieRes(val c: Cubie?, val err: String?)

/**
 * Port of the JS Solver: facelet model, cubie model, Kociemba two-phase search.
 * Facelet order is U R F D L B, nine each, row-major.
 */
object Solver {
    const val FN = "URFDLB"

    // ---------------- facelet geometry ----------------
    private val NR = arrayOf(
        intArrayOf(0, 1, 0), intArrayOf(1, 0, 0), intArrayOf(0, 0, 1),
        intArrayOf(0, -1, 0), intArrayOf(-1, 0, 0), intArrayOf(0, 0, -1)
    )

    private fun pos(f: Int, r: Int, c: Int): IntArray = when (f) {
        0 -> intArrayOf(c - 1, 1, r - 1)
        1 -> intArrayOf(1, 1 - r, 1 - c)
        2 -> intArrayOf(c - 1, 1 - r, 1)
        3 -> intArrayOf(c - 1, -1, 1 - r)
        4 -> intArrayOf(-1, 1 - r, c - 1)
        else -> intArrayOf(1 - c, 1 - r, -1)
    }

    val FLP: Array<IntArray> = Array(54) { pos(it / 9, (it % 9) / 3, it % 3) }
    val FLN: Array<IntArray> = Array(54) { NR[it / 9] }

    private fun key(p: IntArray, n: IntArray) =
        (((p[0] + 1) * 3 + p[1] + 1) * 3 + p[2] + 1) * 27 + (n[0] + 1) * 9 + (n[1] + 1) * 3 + (n[2] + 1)

    val IDX: HashMap<Int, Int> = HashMap<Int, Int>().also { m -> for (i in 0 until 54) m[key(FLP[i], FLN[i])] = i }

    /** Rotate vector v about axis a (0=x,1=y,2=z) by quarter turn direction d. */
    fun rot(v: IntArray, a: Int, d: Int): IntArray {
        val x = v[0]; val y = v[1]; val z = v[2]
        return when (a) {
            1 -> intArrayOf(z * d, y, -x * d)
            0 -> intArrayOf(x, -z * d, y * d)
            else -> intArrayOf(-y * d, x * d, z)
        }
    }

    // moves 0..6 = U R F D L B M
    val AX = intArrayOf(1, 0, 2, 1, 0, 2, 0)
    private val LY = intArrayOf(1, 1, 1, -1, -1, -1, 0)
    private val DR = intArrayOf(-1, -1, -1, 1, 1, 1, 1)

    private val MP: Array<IntArray> = Array(7) { m ->
        IntArray(54) { i ->
            if (FLP[i][AX[m]] == LY[m]) IDX[key(rot(FLP[i], AX[m], DR[m]), rot(FLN[i], AX[m], DR[m]))]!! else i
        }
    }

    fun mvF(s: IntArray, m: Int): IntArray {
        val t = IntArray(54)
        for (i in 0 until 54) t[MP[m][i]] = s[i]
        return t
    }

    val solvedF: IntArray = IntArray(54) { it / 9 }

    // ---------------- cubie model ----------------
    private fun fc(s: String): IntArray = s.split(' ').map { FN.indexOf(it[0]) * 9 + (it[1] - '1') }.toIntArray()

    private val CF = "U9 R1 F3,U7 F1 L3,U1 L1 B3,U3 B1 R3,D3 F9 R7,D1 L9 F7,D7 B9 L7,D9 R9 B7".split(',').map(::fc)
    private val EF = "U6 R2,U8 F2,U4 L2,U2 B2,D6 R8,D2 F8,D4 L8,D8 B8,F6 R4,F4 L6,B6 L4,B4 R6".split(',').map(::fc)
    val CC = listOf(
        intArrayOf(0, 1, 2), intArrayOf(0, 2, 4), intArrayOf(0, 4, 5), intArrayOf(0, 5, 1),
        intArrayOf(3, 2, 1), intArrayOf(3, 4, 2), intArrayOf(3, 5, 4), intArrayOf(3, 1, 5)
    )
    val EC = listOf(
        intArrayOf(0, 1), intArrayOf(0, 2), intArrayOf(0, 4), intArrayOf(0, 5), intArrayOf(3, 1), intArrayOf(3, 2),
        intArrayOf(3, 4), intArrayOf(3, 5), intArrayOf(2, 1), intArrayOf(2, 4), intArrayOf(5, 4), intArrayOf(5, 1)
    )
    val CN = "URF UFL ULB UBR DFR DLF DBL DRB".split(' ')
    val EN = "UR UF UL UB DR DF DL DB FR FL BL BR".split(' ')

    fun toCubie(f: IntArray): CubieRes {
        val cp = IntArray(8); val co = IntArray(8); val ep = IntArray(12); val eo = IntArray(12)
        for (i in 0 until 8) {
            var o = 0
            while (o < 3 && f[CF[i][o]] != 0 && f[CF[i][o]] != 3) o++
            var j = -1
            if (o < 3) {
                val u = f[CF[i][o]]; val a = f[CF[i][(o + 1) % 3]]; val b = f[CF[i][(o + 2) % 3]]
                j = CC.indexOfFirst { it[0] == u && it[1] == a && it[2] == b }
            }
            if (j < 0) return CubieRes(null, "The ${CN[i]} corner has an impossible color combination.")
            cp[i] = j; co[i] = o
        }
        for (i in 0 until 12) {
            val a = f[EF[i][0]]; val b = f[EF[i][1]]
            var j = EC.indexOfFirst { it[0] == a && it[1] == b }
            var o = 0
            if (j < 0) { j = EC.indexOfFirst { it[0] == b && it[1] == a }; o = 1 }
            if (j < 0) return CubieRes(null, "The ${EN[i]} edge has an impossible color combination.")
            ep[i] = j; eo[i] = o
        }
        return CubieRes(Cubie(cp, co, ep, eo, 0), null)
    }

    fun ID() = Cubie(intArrayOf(0, 1, 2, 3, 4, 5, 6, 7), IntArray(8), IntArray(12) { it }, IntArray(12), 0)

    fun mul(a: Cubie, b: Cubie): Cubie {
        val cp = IntArray(8); val co = IntArray(8); val ep = IntArray(12); val eo = IntArray(12)
        for (i in 0 until 8) { val k = b.cp[i]; cp[i] = a.cp[k]; co[i] = (a.co[k] + b.co[i]) % 3 }
        for (i in 0 until 12) { val k = b.ep[i]; ep[i] = a.ep[k]; eo[i] = (a.eo[k] + b.eo[i]) % 2 }
        return Cubie(cp, co, ep, eo, (a.m + b.m) % 4)
    }

    /** 21 basic moves: index = face*3 + (0 cw, 1 half, 2 ccw); face 6 is the M slice. */
    val M: Array<Cubie> by lazy {
        val out = ArrayList<Cubie>()
        for (f in 0 until 7) {
            var s = solvedF
            for (p in 0 until 3) {
                s = mvF(s, f)
                val q = toCubie(s).c!!
                out.add(if (f == 6) Cubie(q.cp, q.co, q.ep, q.eo, p + 1) else q)
            }
        }
        out.toTypedArray()
    }

    private fun par(a: IntArray): Int {
        var c = 0
        for (i in a.indices) for (j in i + 1 until a.size) if (a[j] < a[i]) c++
        return c and 1
    }

    fun check(c: Cubie): String {
        if (c.cp.toSet().size < 8 || c.ep.toSet().size < 12) return "Some pieces appear twice. Re-check your colors."
        if (c.co.sum() % 3 != 0) return "One corner is twisted. Re-check corner colors."
        if (c.eo.sum() % 2 != 0) return "One edge is flipped. Re-check edge colors."
        if (par(c.cp) != par(c.ep)) return "Two pieces look swapped. Re-check your colors."
        return ""
    }

    // ---------------- two phase ----------------
    private fun rank(a: IntArray, n: Int): Int {
        var r = 0
        for (i in 0 until n - 1) {
            var c = 0
            for (j in i + 1 until n) if (a[j] < a[i]) c++
            r = r * (n - i) + c
        }
        return r
    }

    private fun unrank(r0: Int, n: Int): IntArray {
        var r = r0
        val d = IntArray(n)
        for (i in n - 1 downTo 0) { val q = n - i; d[i] = r % q; r /= q }
        val l = ArrayList<Int>(); for (i in 0 until n) l.add(i)
        return IntArray(n) { l.removeAt(d[it]) }
    }

    private val COMB = ArrayList<Int>()
    private val CIDX = IntArray(4096) { -1 }
    init {
        for (m in 0 until 4096) if (Integer.bitCount(m) == 4) { CIDX[m] = COMB.size; COMB.add(m) }
    }

    private fun twist(c: Cubie): Int { var t = 0; for (i in 0 until 7) t = t * 3 + c.co[i]; return t }
    private fun flip(c: Cubie): Int { var t = 0; for (i in 0 until 11) t = t * 2 + c.eo[i]; return t }
    private fun slice(c: Cubie): Int { var m = 0; for (i in 0 until 12) if (c.ep[i] >= 8) m = m or (1 shl i); return CIDX[m] }
    private fun cpr(c: Cubie) = rank(c.cp, 8)
    private fun epr(c: Cubie) = rank(c.ep.copyOfRange(0, 8), 8)
    private fun spr(c: Cubie) = rank(IntArray(4) { c.ep[8 + it] - 8 }, 4)

    private fun dTw(t0: Int): Cubie {
        var t = t0; val co = IntArray(8); var s = 0
        for (i in 6 downTo 0) { co[i] = t % 3; t /= 3; s += co[i] }
        co[7] = (3 - s % 3) % 3
        return Cubie(IntArray(8) { it }, co, IntArray(12) { it }, IntArray(12), 0)
    }
    private fun dFl(t0: Int): Cubie {
        var t = t0; val eo = IntArray(12); var s = 0
        for (i in 10 downTo 0) { eo[i] = t and 1; t = t shr 1; s += eo[i] }
        eo[11] = s and 1
        return Cubie(IntArray(8) { it }, IntArray(8), IntArray(12) { it }, eo, 0)
    }
    private fun dSl(t: Int): Cubie {
        val m = COMB[t]; var a = 8; var b = 0
        val ep = IntArray(12) { if (((m shr it) and 1) == 1) a++ else b++ }
        return Cubie(IntArray(8) { it }, IntArray(8), ep, IntArray(12), 0)
    }
    private fun dCp(t: Int) = Cubie(unrank(t, 8), IntArray(8), IntArray(12) { it }, IntArray(12), 0)
    private fun dEp(t: Int): Cubie {
        val u = unrank(t, 8)
        return Cubie(IntArray(8) { it }, IntArray(8), IntArray(12) { if (it < 8) u[it] else it }, IntArray(12), 0)
    }
    private fun dSp(t: Int): Cubie {
        val u = unrank(t, 4)
        return Cubie(IntArray(8) { it }, IntArray(8), IntArray(12) { if (it < 8) it else u[it - 8] + 8 }, IntArray(12), 0)
    }

    private val ALL = IntArray(18) { it }
    private val P2 = intArrayOf(0, 1, 2, 9, 10, 11, 4, 13, 7, 16)

    private fun mk(n: Int, d: (Int) -> Cubie, e: (Cubie) -> Int, ms: IntArray): IntArray {
        val t = IntArray(n * ms.size)
        for (i in 0 until n) {
            val c = d(i)
            for (k in ms.indices) t[i * ms.size + k] = e(mul(c, M[ms[k]]))
        }
        return t
    }

    private fun prune(nA: Int, nB: Int, tA: IntArray, tB: IntArray, nm: Int, g: Int): ByteArray {
        val t = ByteArray(nA * nB) { -1 }
        val q = IntArray(nA * nB)
        t[g] = 0; q[0] = g
        var h = 0; var tl = 1
        while (h < tl) {
            val s = q[h++]; val a = s / nB; val b = s - a * nB; val d = t[s].toInt()
            for (m in 0 until nm) {
                val n = tA[a * nm + m] * nB + tB[b * nm + m]
                if (t[n] < 0) { t[n] = (d + 1).toByte(); q[tl++] = n }
            }
        }
        return t
    }

    private class Tables(
        val tw: IntArray, val fl: IntArray, val sl: IntArray, val cp: IntArray, val ep: IntArray, val sp: IntArray,
        val p1a: ByteArray, val p1b: ByteArray, val p2a: ByteArray, val p2b: ByteArray
    )

    private val tables: Tables by lazy {
        val tw = mk(2187, { dTw(it) }, { twist(it) }, ALL)
        val fl = mk(2048, { dFl(it) }, { flip(it) }, ALL)
        val sl = mk(495, { dSl(it) }, { slice(it) }, ALL)
        val cp = mk(40320, { dCp(it) }, { cpr(it) }, P2)
        val ep = mk(40320, { dEp(it) }, { epr(it) }, P2)
        val sp = mk(24, { dSp(it) }, { spr(it) }, P2)
        val sg = slice(ID())
        Tables(
            tw, fl, sl, cp, ep, sp,
            prune(2187, 495, tw, sl, 18, sg), prune(2048, 495, fl, sl, 18, sg),
            prune(40320, 24, cp, sp, 10, 0), prune(40320, 24, ep, sp, 10, 0)
        )
    }

    /** Build the lookup tables (call from a background thread to avoid a pause at first solve). */
    fun init() { tables; M }

    private fun skip(f: Int, l: Int) = l >= 0 && (f == l || (f % 3 == l % 3 && f < l))

    /** Two-phase solve. Returns move strings like "R", "U2", "F'" or null if nothing found within maxTotal. */
    fun solve(c: Cubie, maxTotal: Int = 30): List<String>? {
        val T = tables
        val path = ArrayList<Int>()
        var out: List<Int>? = null

        fun s2(cp: Int, ep: Int, sp: Int, d: Int, l: Int, p2: ArrayList<Int>): Boolean {
            val h = maxOf(T.p2a[cp * 24 + sp].toInt(), T.p2b[ep * 24 + sp].toInt())
            if (h > d) return false
            if (d == 0) return true
            for (k in 0 until 10) {
                val f = P2[k] / 3
                if (skip(f, l)) continue
                p2.add(P2[k])
                if (s2(T.cp[cp * 10 + k], T.ep[ep * 10 + k], T.sp[sp * 10 + k], d - 1, f, p2)) return true
                p2.removeAt(p2.size - 1)
            }
            return false
        }

        fun ph2(): Boolean {
            var x = c
            for (m in path) x = mul(x, M[m])
            val cp = cpr(x); val ep = epr(x); val sp = spr(x)
            val lim = minOf(18, maxTotal - path.size)
            for (d in 0..lim) {
                val p2 = ArrayList<Int>()
                if (s2(cp, ep, sp, d, -1, p2)) { out = path + p2; return true }
            }
            return false
        }

        fun s1(tw: Int, fl: Int, sl: Int, d: Int, l: Int): Boolean {
            val h = maxOf(T.p1a[tw * 495 + sl].toInt(), T.p1b[fl * 495 + sl].toInt())
            if (h > d) return false
            if (d == 0) return ph2()
            for (m in 0 until 18) {
                val f = m / 3
                if (skip(f, l)) continue
                path.add(m)
                if (s1(T.tw[tw * 18 + m], T.fl[fl * 18 + m], T.sl[sl * 18 + m], d - 1, f)) return true
                path.removeAt(path.size - 1)
            }
            return false
        }

        val tw = twist(c); val fl = flip(c); val sl = slice(c)
        var d = 0
        while (d <= maxTotal && out == null) { s1(tw, fl, sl, d, -1); d++ }
        val res = out ?: return null
        val r = ArrayList<IntArray>() // [face, quarter turns]
        for (m in res) {
            val f = m / 3; val p = m % 3 + 1
            val q = r.lastOrNull()
            if (q != null && q[0] == f) {
                q[1] = (q[1] + p) % 4
                if (q[1] == 0) r.removeAt(r.size - 1)
            } else r.add(intArrayOf(f, p))
        }
        return r.map { FN[it[0]].toString() + listOf("", "2", "'")[it[1] - 1] }
    }

    /** Random-state 3x3 scramble (inverse of a solution to a random legal state). */
    fun randomScramble(): String? {
        val rnd = java.util.Random()
        fun <T> shuffle(a: MutableList<T>) { for (i in a.size - 1 downTo 1) { val j = rnd.nextInt(i + 1); val x = a[i]; a[i] = a[j]; a[j] = x } }
        val cpL = (0..7).toMutableList(); val epL = (0..11).toMutableList()
        shuffle(cpL); shuffle(epL)
        val cp = cpL.toIntArray(); val ep = epL.toIntArray()
        if (par(cp) != par(ep)) { val x = ep[0]; ep[0] = ep[1]; ep[1] = x }
        val co = IntArray(8); val eo = IntArray(12)
        var s = 0
        for (i in 0 until 7) { co[i] = rnd.nextInt(3); s += co[i] }
        co[7] = (3 - s % 3) % 3
        s = 0
        for (i in 0 until 11) { eo[i] = rnd.nextInt(2); s += eo[i] }
        eo[11] = s and 1
        val c = Cubie(cp, co, ep, eo, 0)
        if (check(c).isNotEmpty()) return null
        val r = solve(c, 30)
        if (r == null || r.isEmpty()) return null
        return r.reversed().joinToString(" ") { if (it.length == 1) "$it'" else if (it[1] == '\'') it[0].toString() else it }
    }
}
