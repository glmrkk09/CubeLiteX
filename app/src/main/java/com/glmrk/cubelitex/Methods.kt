package com.glmrk.cubelitex

import java.util.HashMap

/** A macro = an algorithm with its cubie effect and a human explanation. */
class Mac(val mv: IntArray, val cu: Cubie, val label: String, val txt: String)
class Seg(val n: String, val t: String, var mv: List<String>)
class StageOut(val n: String, val what: String, val why: String, var seg: MutableList<Seg>, var mv: List<String>)

sealed interface Found
class FMoves(val m: IntArray) : Found
class FMacs(val l: List<Mac>) : Found

private class Stage(val n: String, val find: (Cubie) -> Found?, val d: (Cubie) -> Pair<String, String>)
private typealias Goal = (Cubie) -> Boolean

val INTRO: Map<String, Pair<String, String>> = mapOf(
    "begin" to ("Beginner (layer by layer)" to "Solve one layer at a time using a few easy algorithms. It takes more moves, but every step is simple to learn and remember."),
    "cfop" to ("CFOP" to "Cross, F2L, OLL, PLL: build a cross, finish the first two layers in pairs, then solve the last layer in two algorithm steps."),
    "roux" to ("Roux" to "Build a block on each side, solve the last corners, then finish the last six edges with only M and U turns. Few moves, mostly simple turns."),
    "kociemba" to ("Fewest moves" to "No human method here. A computer search finds a very short solution.")
)

/** Human-method solver (Beginner, CFOP, Roux) built on top of [Solver]. [names] = colour names for U R F D L B. */
class Methods(private val NM: List<String>) {
    private val FI = mapOf('U' to 0, 'R' to 1, 'F' to 2, 'D' to 3, 'L' to 4, 'B' to 5, 'M' to 6)
    private val AXN = intArrayOf(1, 0, 2, 1, 0, 2, 0)
    private val M = Solver.M
    private val EM: Array<IntArray>
    private val CM: Array<IntArray>

    init {
        EM = Array(21) { IntArray(24) }
        CM = Array(21) { IntArray(24) }
        for (m in 0 until 21) {
            val q = M[m]
            for (i in 0 until 12) for (o in 0 until 2) EM[m][q.ep[i] * 2 + o] = i * 2 + (o + q.eo[i]) % 2
            for (i in 0 until 8) for (o in 0 until 3) CM[m][q.cp[i] * 3 + o] = i * 3 + (o + q.co[i]) % 3
        }
    }

    // ---------- small helpers ----------
    private fun pm(t: String): IntArray = t.split(' ').map { x ->
        3 * FI[x[0]]!! + (if (x.length > 1 && x[1] == '\'') 2 else if (x.length > 1 && x[1] == '2') 1 else 0)
    }.toIntArray()

    fun nm(i: Int): String = "URFDLBM"[i / 3].toString() + listOf("", "2", "'")[i % 3]
    private fun inv(a: IntArray): IntArray = a.reversed().map { it - it % 3 + 2 - it % 3 }.toIntArray()
    private fun rl(t: String, j: Int): String = t.map { ch ->
        val k = "RFLB".indexOf(ch)
        if (k >= 0) "RFLB"[(k + j) % 4] else ch
    }.joinToString("")

    private fun sk(f: Int, l: Int) = l >= 0 && (f == l || (AXN[f] == AXN[l] && f < l))
    private fun okE(c: Cubie, e: Int) = c.ep[e] == e && c.eo[e] == 0
    private fun okC(c: Cubie, k: Int) = c.cp[k] == k && c.co[k] == 0
    private fun all(E: List<Int>, C: List<Int>): Goal = { c -> E.all { okE(c, it) } && C.all { okC(c, it) } }
    private val ALLE = (0 until 12).toList()
    private val ALLC = (0 until 8).toList()
    private val solved: Goal = { c -> ALLE.all { okE(c, it) } && ALLC.all { okC(c, it) } && c.m == 0 }

    private fun key(c: Cubie): String {
        val ch = CharArray(41)
        var n = 0
        for (x in c.cp) ch[n++] = x.toChar()
        for (x in c.co) ch[n++] = x.toChar()
        for (x in c.ep) ch[n++] = x.toChar()
        for (x in c.eo) ch[n++] = x.toChar()
        ch[n] = c.m.toChar()
        return String(ch)
    }

    private fun app(c: Cubie, mv: IntArray): Cubie { var x = c; for (m in mv) x = Solver.mul(x, M[m]); return x }
    private fun range(a: Int, b: Int): List<Int> = (a until b).toList()

    // ---------- search ----------
    private val TC = HashMap<String, ByteArray>()

    private fun gs(p: IntArray) = if (p[0] != 0) p[1] * 3 else p[1] * 2

    private fun tab(pcs: List<IntArray>, mv: IntArray): ByteArray {
        val kk = pcs.joinToString(";") { it[0].toString() + "," + it[1] } + "|" + mv.joinToString(",")
        TC[kk]?.let { return it }
        val n = pcs.size
        var sz = 1; repeat(n) { sz *= 24 }
        val T = ByteArray(sz) { -1 }
        val q = IntArray(sz)
        var g = 0
        for (j in n - 1 downTo 0) g = g * 24 + gs(pcs[j])
        T[g] = 0; q[0] = g
        var h = 0; var t = 1
        val v = IntArray(n)
        while (h < t) {
            val x = q[h++]; val d = T[x].toInt()
            var y = x
            for (j in 0 until n) { v[j] = y % 24; y /= 24 }
            for (m in mv) {
                var z = 0
                for (j in n - 1 downTo 0) z = z * 24 + (if (pcs[j][0] != 0) CM else EM)[m][v[j]]
                if (T[z] < 0) { T[z] = (d + 1).toByte(); q[t++] = z }
            }
        }
        TC[kk] = T
        return T
    }

    /** Iterative-deepening search that only tracks the listed pieces; [fin] checks the full goal. */
    private fun ida(c: Cubie, pcs: List<IntArray>, subs: List<IntArray>, mv: IntArray, fin: Goal, maxD: Int): IntArray? {
        val T = subs.map { s -> tab(s.map { pcs[it] }, mv) }
        val path = ArrayList<Int>()
        val v0 = IntArray(pcs.size) { k ->
            val t = pcs[k][0]; val id = pcs[k][1]
            if (t != 0) { val i = c.cp.indexOf(id); i * 3 + c.co[i] } else { val i = c.ep.indexOf(id); i * 2 + c.eo[i] }
        }
        fun rec(v: IntArray, d: Int, l: Int): Boolean {
            var h = 0
            for (k in subs.indices) {
                val s = subs[k]
                var x = 0
                for (j in s.size - 1 downTo 0) x = x * 24 + v[s[j]]
                val y = T[k][x].toInt()
                if (y < 0) return false
                if (y > h) h = y
            }
            if (h > d) return false
            if (d == 0) return fin(app(c, path.toIntArray()))
            for (m in mv) {
                val f = m / 3
                if (sk(f, l)) continue
                path.add(m)
                val nv = IntArray(v.size) { i -> (if (pcs[i][0] != 0) CM else EM)[m][v[i]] }
                if (rec(nv, d - 1, f)) return true
                path.removeAt(path.size - 1)
            }
            return false
        }
        for (d in 0..maxD) if (rec(v0, d, -1)) return path.toIntArray()
        return null
    }

    /** Best-first search over macros (algorithm building blocks), cheapest total move count first. */
    private fun bfs(c: Cubie, mac: List<Mac>, goal: Goal, lim: Int): List<Mac>? {
        val best = HashMap<String, Int>()
        best[key(c)] = 0
        val B = ArrayList<ArrayList<Pair<Cubie, List<Mac>>>>()
        fun bucket(i: Int): ArrayList<Pair<Cubie, List<Mac>>> { while (B.size <= i) B.add(ArrayList()); return B[i] }
        bucket(0).add(c to emptyList())
        var n = 0
        var d = 0
        while (d < B.size && n < lim) {
            val cur = B[d]
            var idx = 0
            while (idx < cur.size) {
                val (x, p) = cur[idx++]
                if ((best[key(x)] ?: Int.MAX_VALUE) < d) continue
                if (goal(x)) return p
                n++
                for (e in mac) {
                    val y = Solver.mul(x, e.cu)
                    val ky = key(y)
                    val nd = d + e.mv.size
                    val b = best[ky]
                    if (b != null && b <= nd) continue
                    best[ky] = nd
                    bucket(nd).add(y to (p + e))
                }
            }
            d++
        }
        return null
    }

    // ---------- explanations ----------
    private object X {
        const val SEXY = "R U R' U'"
        const val INR = "U R U' R' U' F' U F"
        const val INL = "U' L' U L U F U' F'"
        const val FC = "F R U R' U' F'"
        const val SU = "R U R' U R U2 R'"
        const val AN = "R U2 R' U' R U' R'"
        const val AA = "R' F R' B2 R F' R' B2 R2"
        const val UA = "R U' R U R U R U' R' U' R2"
        const val UB = "R2 U R U R' U' R' U' R' U R'"
        const val T = "R U R' U' R' F R2 U' R' U' R U R' F'"
        const val Y = "F R U' R' U' R U R' F' R U R' U' R' F R F'"
    }

    private val DK: Map<String, Pair<String, String>> = buildMap {
        val u = "Turn the top layer" to "Lines the top layer up so the next algorithm hits the right pieces without disturbing what is already solved."
        put("U", u); put("U2", u); put("U'", u)
        put(X.SEXY, "Corner trigger (R U R' U')" to "Lifts the corner out and drops it back; repeating it twists and walks the corner into its slot.")
        put(X.INR, "Insert edge to the right" to "Slides an edge from the top layer into the middle layer on its right side while the first layer stays safe.")
        put(X.INL, "Insert edge to the left" to "The mirror image: slides an edge into the middle layer on its left side.")
        put(X.FC, "Cross algorithm (F R U R' U' F')" to "Flips top edges: a dot becomes an L, an L becomes a line, a line becomes a full cross.")
        put(X.SU, "Sune" to "Twists three top corners while keeping the cross and the layers below intact.")
        put(X.AN, "Anti-Sune" to "Mirror of Sune: twists three corners the other way.")
        put(X.AA, "A-perm" to "Cycles three top corners into place without touching the edges.")
        put(X.UA, "U-perm (Ua)" to "Cycles three top edges clockwise and leaves the corners alone.")
        put(X.UB, "U-perm (Ub)" to "Cycles three top edges counter-clockwise.")
        put(X.T, "T-perm" to "Swaps two corners and two edges at once, fixing \"just two swapped\" cases.")
        put(X.Y, "Y-perm" to "Swaps two diagonal corners and two edges.")
        val mm = "Turn the middle slice" to "Moves four of the last-six edges between top and bottom; mixed with U it reaches every edge arrangement."
        put("M", mm); put("M2", mm); put("M'", mm)
    }

    private fun mc(t: String, j: Int = 0, l: String? = null, x: String? = null): Mac {
        val m = pm(if (j != 0) rl(t, j) else t)
        val d = DK[t]
        return Mac(m, app(Solver.ID(), m), l ?: d?.first ?: "Turn", x ?: d?.second ?: "")
    }

    private fun mcs(t: String, conj: Boolean = false): List<Mac> {
        val r = ArrayList<Mac>()
        for (j in 0 until (if (conj) 4 else 1)) {
            val a = mc(t, j)
            val iv = inv(a.mv)
            val multi = t.contains(' ')
            r.add(a)
            r.add(Mac(iv, app(Solver.ID(), iv), a.label + (if (multi) " (reversed)" else ""), (if (multi) "Played backwards: " else "") + a.txt))
        }
        return r
    }

    private val U3: List<Mac> = mcs("U") + listOf(mc("U2"))
    private val E4 = listOf(4, 5, 6, 7)
    private fun LL(c: Cubie) = (0..3).all { c.eo[it] == 0 && c.co[it] == 0 }

    private val W = mapOf('U' to "top", 'D' to "bottom", 'F' to "front", 'B' to "back", 'L' to "left", 'R' to "right")
    private fun loc(t: String) = t.map { W[it] }.joinToString("-")
    private fun cl(f: Int) = NM[f]
    private fun eN(e: Int) = Solver.EC[e].joinToString("/") { cl(it) } + " edge"
    private fun cN(k: Int) = Solver.CC[k].joinToString("/") { cl(it) } + " corner"
    private fun lay(i: Int) = if (i < 4) "top layer" else if (i < 8) "bottom layer" else "middle layer"
    private fun eAt(c: Cubie, e: Int) = c.ep.indexOf(e)
    private fun cAt(c: Cubie, k: Int) = c.cp.indexOf(k)
    private fun pat(c: Cubie): String {
        val o = (0..3).filter { c.eo[it] == 0 }
        return when (o.size) { 4 -> "cross"; 0 -> "dot"; 2 -> if (o[1] - o[0] == 2) "line" else "L-shape"; else -> "partial shape" }
    }
    private fun tw(c: Cubie) = (0..3).count { c.co[it] != 0 }
    private fun pl(n: Int) = if (n == 1) "" else "s"

    // ---------- stages ----------
    private fun bf(n: String, mac: List<Mac>, goal: Goal, d: (Cubie) -> Pair<String, String>) =
        Stage(n, { c -> bfs(c, mac, goal, 400000)?.let { FMacs(it) } }, d)

    private fun bf2(n: String, m1: List<Mac>, m0: List<Mac>, goal: Goal, d: (Cubie) -> Pair<String, String>) =
        Stage(n, { c -> (bfs(c, m1, goal, 400000) ?: bfs(c, m0, goal, 400000))?.let { FMacs(it) } }, d)

    private val A18 = IntArray(18) { it }

    /** Shortest cross on the bottom face, for the timer's hint. */
    fun crossSol(c: Cubie): List<String>? =
        ida(c, E4.map { intArrayOf(0, it) }, listOf(intArrayOf(0, 1, 2, 3)), A18, all(E4, emptyList()), 10)?.map { nm(it) }

    private fun stages(meth: String): List<Stage> {
        val S = ArrayList<Stage>()
        val OL1 = OLLM.map { (n, t) -> mc(t, 0, "OLL $n", "One-look OLL: a single algorithm turns every last-layer piece to face up.") }
        val PL1 = PLLM.map { (n, t) -> mc(t, 0, "PLL $n", "One-look PLL: a single algorithm moves every last-layer piece to its place.") }

        val cross = Stage("Cross",
            { c -> ida(c, E4.map { intArrayOf(0, it) }, listOf(intArrayOf(0, 1, 2, 3)), A18, all(E4, emptyList()), 9)?.let { FMoves(it) } },
            { c ->
                val m = E4.filter { !okE(c, it) }
                (if (m.isNotEmpty()) "Build the ${cl(3)} cross on the bottom face. Still to place: ${m.joinToString(", ") { eN(it) }}."
                else "The ${cl(3)} cross is already in place.") to
                    "The cross is the foundation of the first layer. Every edge must also match the center beside it, so the solver searched for the shortest sequence that places all four correctly at once."
            })

        val f2l = (0..3).map { k ->
            Stage("F2L pair ${k + 1}",
                { c -> ida(c, listOf(intArrayOf(1, 4 + k), intArrayOf(0, 8 + k)), listOf(intArrayOf(0, 1)), A18,
                    all(E4 + range(8, 9 + k), range(4, 5 + k)), 11)?.let { FMoves(it) } },
                { c ->
                    val a = cAt(c, 4 + k); val b = eAt(c, 8 + k)
                    (if (okC(c, 4 + k) && okE(c, 8 + k)) "The ${cN(4 + k)} and the ${eN(8 + k)} are already paired up in their slot."
                    else "Pair the ${cN(4 + k)} (now in the ${if (a < 4) "top" else "bottom"} layer, ${loc(Solver.CN[a])}) with the ${eN(8 + k)} (now in the ${lay(b)}, ${loc(Solver.EN[b])}) and insert both into the ${loc(Solver.CN[4 + k])} slot.") to
                        "F2L solves a corner and its matching edge as one pair, finishing the first two layers faster than doing them separately. Pieces knocked out on the way are put back before the pair settles."
                })
        }

        if (meth == "cfop") {
            S.add(cross); S.addAll(f2l)
            S.add(bf2("OLL", U3 + OL1, U3 + mcs(X.FC) + mcs(X.SU) + mcs(X.AN),
                { c -> LL(c) && all(E4 + range(8, 12), range(4, 8))(c) },
                { c ->
                    "Make the whole top face ${cl(0)}. The top edges form a ${pat(c)} and ${tw(c)} corner${pl(tw(c))} ${if (tw(c) == 1) "is" else "are"} twisted." to
                        "OLL only turns pieces to face up; it does not move them to their final slots. Orienting first and permuting after keeps each step small. This solver uses one-look OLL: one algorithm from the full OLL list (named below)."
                }))
            S.add(bf2("PLL", U3 + PL1, U3 + mcs(X.AA) + mcs(X.UA) + mcs(X.UB) + mcs(X.T) + mcs(X.Y), solved,
                { c ->
                    val cc = (0..3).count { c.cp[it] == it }; val ee = (0..3).count { c.ep[it] == it }
                    "$cc corner${pl(cc)} and $ee top edge${pl(ee)} are already in the right place. PLL moves the rest into their slots." to
                        "After OLL every piece faces the right way, so only positions are wrong. A few classic algorithms cover every case, and the solver picked the cheapest combination."
                }))
        }

        if (meth == "begin") {
            S.add(cross)
            val B = range(4, 8); val Ed = E4 + range(8, 12)
            for (k in 0..3) {
                val mac = ArrayList<Mac>(U3)
                for (j in 0..3) for (n in 1..5) {
                    val t = List(n) { rl(X.SEXY, j) }.joinToString(" ")
                    val iv = inv(pm(t)); val l = "Corner trigger ×$n"
                    mac.add(mc(t, 0, l, "Repeating the 4-move trigger lifts the corner out and drops it back, twisting it a little each time until it sits right."))
                    mac.add(Mac(iv, app(Solver.ID(), iv), "$l (reversed)", "The same trigger run backwards."))
                }
                S.add(bf("First layer corner ${k + 1}", mac, all(E4, range(4, 5 + k))) { c ->
                    val a = cAt(c, 4 + k)
                    (if (okC(c, 4 + k)) "The ${cN(4 + k)} is already home."
                    else "Place the ${cN(4 + k)} into the ${loc(Solver.CN[4 + k])} spot. It is currently in the ${if (a < 4) "top" else "bottom"} layer at ${loc(Solver.CN[a])}. Park it above its slot, then repeat the trigger until it drops in correctly twisted.") to
                        "Finishing the corners right after the cross gives you a complete first layer to build on."
                })
            }
            for (k in 0..3) S.add(bf("Second layer edge ${k + 1}", U3 + mcs(X.INR, true) + mcs(X.INL, true),
                all(E4 + range(8, 9 + k), range(4, 8))) { c ->
                val b = eAt(c, 8 + k)
                (if (okE(c, 8 + k)) "The ${eN(8 + k)} is already in place."
                else "Place the ${eN(8 + k)} into the ${loc(Solver.EN[8 + k])} slot. It is in the ${lay(b)} at ${loc(Solver.EN[b])}. Turn the top until its front color matches a center, then insert it left or right.") to
                    "Middle-layer edges are inserted from the top with a left or right insert, so the first layer stays untouched."
            })
            S.add(bf("Yellow cross", U3 + mcs(X.FC), { c -> (0..3).all { c.eo[it] == 0 } && all(Ed, B)(c) }) { c ->
                "Make a ${cl(0)} cross on top. Right now the top shows a ${pat(c)}." to
                    "The same algorithm repeats until the cross appears: dot → L → line → cross."
            })
            S.add(bf("Orient corners", U3 + mcs(X.SU), { c -> LL(c) && all(Ed, B)(c) }) { c ->
                "Turn the 4 top corners ${cl(0)} side up. ${tw(c)} are currently twisted." to
                    "Sune twists three corners at a time. Repeating it (with top turns in between) gets every corner facing up."
            })
            S.add(bf("Position corners", U3 + mcs(X.AA), { c -> LL(c) && (0..3).all { c.cp[it] == it } && all(Ed, B)(c) }) { c ->
                val n = (0..3).count { c.cp[it] == it }
                "$n top corner${pl(n)} sit in the right place. Cycle the others into position." to
                    "The A-perm cycles three corners without twisting anything, so the colors you already fixed stay fixed."
            })
            S.add(bf("Position edges", U3 + mcs(X.UA) + mcs(X.UB), solved) { c ->
                val n = (0..3).count { c.ep[it] == it }
                "$n top edge${pl(n)} are already home. Cycle the rest." to
                    "The last pieces are three-edge cycles. Everything else is already solved, so only edges move."
            })
        }

        if (meth == "roux") {
            val L = listOf(intArrayOf(0, 6), intArrayOf(0, 9), intArrayOf(0, 10), intArrayOf(1, 5), intArrayOf(1, 6))
            val R_ = listOf(intArrayOf(0, 4), intArrayOf(0, 8), intArrayOf(0, 11), intArrayOf(1, 4), intArrayOf(1, 7))
            val M3 = intArrayOf(0, 1, 2, 3, 4, 5, 18, 19, 20)
            val fb = all(listOf(6, 9, 10), listOf(5, 6))
            val sb = all(listOf(6, 9, 10, 4, 8, 11), listOf(5, 6, 4, 7))
            val sub = listOf(intArrayOf(0, 1, 3, 4), intArrayOf(0, 2, 3, 4), intArrayOf(1, 2, 3, 4))
            S.add(Stage("First block",
                { c -> ida(c, L, sub, A18, fb, 10)?.let { FMoves(it) } },
                { c ->
                    val done = listOf(6, 9, 10).count { okE(c, it) } + listOf(5, 6).count { okC(c, it) }
                    "Build a 1×2×3 block on the left: the ${eN(6)}, ${eN(9)}, ${eN(10)} and the ${cN(5)}, ${cN(6)}. $done of 5 pieces are already placed." to
                        "Roux starts with one solid block that never has to be broken again. It is searched with any turns for the shortest build."
                }))
            S.add(Stage("Second block",
                { c -> ida(c, R_, sub, M3, sb, 12)?.let { FMoves(it) } },
                { _ ->
                    "Build the matching block on the right: the ${eN(4)}, ${eN(8)}, ${eN(11)} and the ${cN(4)}, ${cN(7)}." to
                        "Only R, U and M turns are used here, so the left block stays untouched while the right one is built."
                }))
            S.add(bf("CMLL", U3 + mcs(X.SU) + mcs(X.AN) + mcs(X.AA) + mcs(X.T), { c -> sb(c) && (0..3).all { okC(c, it) } }) { c ->
                val n = (0..3).count { okC(c, it) }
                "$n of the 4 top corners are solved. Fix all of them while ignoring the top edges." to
                    "CMLL solves the last-layer corners alone. The edges can stay messy because the last step handles them with just M and U."
            })
            S.add(bf("LSE", listOf("M", "M2", "M'", "U", "U2", "U'").map { mc(it) }, solved) { _ ->
                "Solve the last six edges using only M and U turns." to
                    "Those two turns never break the blocks or the corners, so this last step can only fix edges, and it finishes the cube."
            })
        }
        return S
    }

    private fun simp(a: List<String>): List<String> {
        val r = ArrayList<IntArray>()
        for (t in a) {
            val f = FI[t[0]]!!
            val p = if (t.length > 1 && t[1] == '\'') 3 else if (t.length > 1 && t[1] == '2') 2 else 1
            val q = r.lastOrNull()
            if (q != null && q[0] == f) { q[1] = (q[1] + p) % 4; if (q[1] == 0) r.removeAt(r.size - 1) }
            else r.add(intArrayOf(f, p))
        }
        return r.map { "URFDLBM"[it[0]].toString() + listOf("", "", "2", "'")[it[1]] }
    }

    private fun qty(s: String) = if (s.length > 1 && s[1] == '\'') 3 else if (s.length > 1 && s[1] == '2') 2 else 1

    private fun trimJoins(out: List<StageOut>) {
        for (i in 1 until out.size) {
            val prev = out[i - 1]; val cur = out[i]
            while (prev.seg.isNotEmpty() && cur.seg.isNotEmpty()) {
                val ps = prev.seg.last(); val cs = cur.seg.first()
                if (ps.mv.isEmpty() || cs.mv.isEmpty()) break
                val a = ps.mv.last(); val b = cs.mv.first()
                val fa = FI[a[0]]; val fb = FI[b[0]]
                if (fa == null || fb == null || fa != fb) break
                val np = (qty(a) + qty(b)) % 4
                ps.mv = ps.mv.dropLast(1)
                cs.mv = cs.mv.drop(1)
                if (np != 0) cs.mv = listOf("URFDLBM"[fa].toString() + listOf("", "", "2", "'")[np]) + cs.mv
                if (ps.mv.isEmpty()) prev.seg.removeAt(prev.seg.size - 1)
                if (cs.mv.isEmpty()) cur.seg.removeAt(0)
            }
            prev.mv = prev.seg.flatMap { it.mv }
            cur.mv = cur.seg.flatMap { it.mv }
        }
    }

    /** Full solve with the chosen method. Returns null if the cube cannot be solved. */
    fun byMethod(c0: Cubie, meth: String): List<StageOut>? {
        var c = c0
        if (meth == "kociemba") {
            val r = Solver.solve(c) ?: return null
            return listOf(StageOut(
                "Solution",
                "Fewest-moves mode: the whole cube is solved in one search, with no human method steps.",
                "A two-phase search first brings the cube into a special state (all edges oriented, middle-layer edges in the middle) and then finishes with a restricted move set. That is why the early moves can look random while the total stays short.",
                mutableListOf(Seg("Two-phase solve", "", r)), r
            ))
        }
        val out = ArrayList<StageOut>()
        for (st in stages(meth)) {
            val (what, why) = st.d(c)
            val p = st.find(c)
            if (p == null) {
                val t = ArrayList<String>()
                if (c.m != 0) {
                    val q = (4 - c.m) % 4
                    if (q != 0) t.add("M" + listOf("", "2", "'")[q - 1])
                    c = app(c, intArrayOf(18 + q - 1))
                }
                val r = Solver.solve(c) ?: return null
                val mv = t + r
                out.add(StageOut(
                    "Finish (direct)",
                    "This stage could not be solved by the method in time, so the rest is finished with a shortest-solution search.",
                    "A fallback keeps the result correct even for unusual cases.",
                    mutableListOf(Seg("Shortest solution", "", mv)), mv
                ))
                return out
            }
            val segs = ArrayList<Seg>()
            val flat: IntArray
            val raws = ArrayList<MutableList<String>>()
            when (p) {
                is FMoves -> {
                    flat = p.m
                    if (p.m.isNotEmpty()) { segs.add(Seg(st.n, "", emptyList())); raws.add(p.m.map { nm(it) }.toMutableList()) }
                }
                is FMacs -> {
                    flat = p.l.flatMap { it.mv.toList() }.toIntArray()
                    for (e in p.l) {
                        val l = segs.lastOrNull()
                        if (l != null && l.n == e.label) raws.last().addAll(e.mv.map { nm(it) })
                        else { segs.add(Seg(e.label, e.txt, emptyList())); raws.add(e.mv.map { nm(it) }.toMutableList()) }
                    }
                }
            }
            for (i in segs.indices) segs[i].mv = simp(raws[i])
            val kept = segs.filter { it.mv.isNotEmpty() }.toMutableList()
            c = app(c, flat)
            out.add(StageOut(st.n, what, why, kept, kept.flatMap { it.mv }))
        }
        trimJoins(out)
        return out
    }
}

val OLLM: List<Pair<String, String>> = listOf(
    "1" to "R U2 R2 F R F' U2 R' F R F'",
    "5" to "M R' U2 R U R' U M' R",
    "6" to "M' R U2 R' U' R U' M R'",
    "7" to "M' R U R' U R U2 M R'",
    "8" to "M R' U' R U' R' U2 M' R",
    "9" to "R U R' U' R' F R2 U R' U' F'",
    "10" to "R U R' U R' F R F' R U2 R'",
    "11" to "M' R U R' U R' F R F' R U2 M R'",
    "12" to "M' R' U' R U' R' U2 R U' M",
    "13" to "F U R U2 R' U' R U R' F'",
    "14" to "R' F R U R' F' R F U' F'",
    "15" to "M R' U' M' R R' U' R U M R' U M' R",
    "16" to "M' R U M R' R U R' U' M' R U' M R'",
    "17" to "R U R' U R' F R F' U2 R' F R F'",
    "18" to "M' R U R' U R U2 M2 R2 U' R U' R' U2 M' R",
    "19" to "M R' R U R U R' U' M' R' F R F'",
    "20" to "M' R U R' U' M2 U R U' R' U' M'",
    "21" to "R U2 R' U' R U R' U' R U' R'",
    "22" to "R U2 R2 U' R2 U' R2 U2 R",
    "23" to "R2 D R' U2 R D' R' U2 R'",
    "24" to "M' R U R' U' M R' F R F'",
    "25" to "F' M' R U R' U' M R' F R",
    "26" to "R U2 R' U' R U' R'",
    "27" to "R U R' U R U2 R'",
    "28" to "M' R U R' U' M R' R U R U' R'",
    "29" to "R U R' U' R U' R' F' U' F R U R'",
    "30" to "F R' F R2 U' R' U' R U R' F2",
    "31" to "R' U' F U R U' R' F' R",
    "32" to "R U B' U' R' U R B R'",
    "33" to "R U R' U' R' F R F'",
    "34" to "R U R2 U' R' F R U R U' F'",
    "35" to "R U2 R2 F R F' R U2 R'",
    "36" to "R' U' R U' R' U R U R B' R' B",
    "37" to "F R' F' R U R U' R'",
    "38" to "R U R' U R U' R' U' R' F R F'",
    "39" to "R U R' F' U' F U R U2 R'",
    "40" to "R' F R U R' U' F' U R",
    "41" to "R U R' U R U2 R' F R U R' U' F'",
    "42" to "R' U' R U' R' U2 R F R U R' U' F'",
    "43" to "R' U' F' U F R",
    "45" to "F R U R' U' F'",
    "46" to "R' U' R' F R F' U R",
    "47" to "R' U' R' F R F' R' F R F' U R",
    "48" to "F R U R' U' R U R' U' F'",
    "50" to "M R' U M2 R2 U' M2 R2 U' M2 R2 U M R'",
    "53" to "M R' U' R U' R' U R U' R' U2 M' R",
    "54" to "M' R U R' U R U' R' U R U2 M R'",
    "55" to "R U2 R2 U' R U' R' U2 F R F'",
    "56" to "M' R U M R' U R U' R' U R U' R' M' R U' M R'",
    "57" to "R U R' U' M' U R U' M R'"
)
val PLLM: List<Pair<String, String>> = listOf(
    "H" to "M2 U M2 U2 M2 U M2",
    "Ua" to "R U' R U R U R U' R' U' R2",
    "Ub" to "R2 U R U R' U' R' U' R' U R'",
    "Z" to "M' U M2 U M2 U M' U2 M2",
    "Aa" to "R' F R' B2 R F' R' B2 R2",
    "Ab" to "R2 B2 R F R' B2 R F' R",
    "F" to "R' U' F' R U R' U' R' F R2 U' R' U' R U R' U R",
    "Ga" to "R2 U R' U R' U' R U' R2 D U' R' U R D'",
    "Gb" to "R' U' R U D' R2 U R' U R U' R U' R2 D",
    "Gc" to "R2 U' R U' R U R' U R2 D' U R U' R' D",
    "Gd" to "R U R' U' D R2 U' R U' R' U R' U R2 D'",
    "Ja" to "R2 D R D' R F2 M R' F M' R F2",
    "Jb" to "R U R' F' R U R' U' R' F R2 U' R'",
    "Na" to "R U R' U R U R' F' R U R' U' R' F R2 U' R' U2 R U' R'",
    "Nb" to "R' U R U' R' F' U' F R U R' F R' F' R U' R",
    "Ra" to "R U' R' U' R U R D R' U' R D' R' U2 R'",
    "Rb" to "R' U2 R U2 R' F R U R' U' R' F' R2",
    "T" to "R U R' U' R' F R2 U' R' U' R U R' F'",
    "V" to "R' U R' U' B' R' B2 U' B' U B' R B R",
    "Y" to "F R U' R' U' R U R' F' R U R' U' R' F R F'"
)
