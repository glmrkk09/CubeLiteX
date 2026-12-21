package com.glmrk.cubelitex

class AlgCase(
    val t: String,
    val id: String,
    val n: String,
    val a: String,
    val full: String? = null,
    val p: String = "",
    val s: String = "",
    val c: String = "",
    val x: String = "",
    val w: String = ""
) {
    val state: List<CubeSim.Sticker> by lazy { CubeSim.caseOf(a) }
    val title: String get() = full ?: n
}

class Rec(val title: String, val how: String)

object AlgSets {
    private fun pad(i: Int) = i.toString().padStart(2, '0')

    val ORDER = listOf("f2l", "backslot", "oll", "pll", "oll2", "pll2", "cmll", "multislot", "pseudo", "es", "advf2l", "norot")

    val MENU: List<Pair<String, String>> = listOf(
        "f2l" to "F2L", "backslot" to "Backslot", "advf2l" to "Advanced F2L", "norot" to "No-rotation F2L",
        "oll" to "OLL", "pll" to "PLL", "oll2" to "2-Look OLL", "pll2" to "2-Look PLL",
        "cmll" to "CMLL (Roux)", "multislot" to "Multislotting", "pseudo" to "Pseudoslotting", "es" to "Empty slot"
    )

    val NAMES: Map<String, String> = mapOf(
        "multislot" to "Multislotting", "advf2l" to "Advanced F2L", "norot" to "No-rotation F2L", "pseudo" to "Pseudoslotting",
        "es" to "Empty slot", "cmll" to "CMLL (Roux)", "oll2" to "2-Look OLL", "pll2" to "2-Look PLL", "timer" to "Timer",
        "f2l" to "F2L", "backslot" to "Backslotting", "oll" to "OLL", "pll" to "PLL", "view" to "3D Viewer",
        "solve" to "Cube Solver", "history" to "History"
    )

    val sets: Map<String, List<AlgCase>> = linkedMapOf(
        "oll" to AlgData.OLL.mapIndexed { i, a -> AlgCase("oll", "oll${i + 1}", "OLL ${pad(i + 1)}", a) },
        "pll" to AlgData.PLL.map { (n, a) -> AlgCase("pll", "pll$n", n, a, full = "PLL $n") },
        "f2l" to AlgData.F2L.mapIndexed { i, o -> AlgCase("f2l", "f2l${i + 1}", "F2L ${pad(i + 1)}", o.a, p = o.p, s = o.s, c = o.c) },
        "cmll" to AlgData.CMLL.mapIndexed { i, a -> AlgCase("cmll", "cm_$i", "CMLL ${pad(i + 1)}", a) },
        "oll2" to AlgData.OLL2.mapIndexed { i, (n, a) -> AlgCase("oll", "o2_$i", n, a) },
        "pll2" to listOf("Aa", "Y", "Ua", "Ub", "H", "Z").map { n ->
            val o = AlgData.PLL.first { it.first == n }
            AlgCase("pll", "p2_$n", (if (n[0] == 'A' || n[0] == 'Y') "Corners · " else "Edges · ") + n, o.second, full = "PLL $n (2-look)")
        },
        "backslot" to AlgData.BACKSLOT.mapIndexed { i, (n, a) -> AlgCase("backslot", "bs${i + 1}", n, a, s = a, c = "B") },
        "multislot" to AlgData.MULTI.mapIndexed { i, (a, w) -> AlgCase("f2l", "mu${i + 1}", "Multislot ${pad(i + 1)}", a, s = a, c = "M", x = "multi", w = w) },
        "norot" to AlgData.NOROT.map { o -> AlgCase("f2l", o.id, o.n, o.a, p = o.p, s = o.s, c = o.c, x = if (o.x) "nr" else "") },
        "advf2l" to AlgData.ADVF2L.map { o -> AlgCase("f2l", o.id, o.n, o.a, s = o.a, c = "A", x = "adv", w = o.w) },
        "pseudo" to AlgData.PSEUDO.mapIndexed { i, (a, w) -> AlgCase("f2l", "ps${i + 1}", "Pseudo ${pad(i + 1)}", a, s = a, c = "P", x = "pseudo", w = w) },
        "es" to AlgData.ESL.mapIndexed { i, (a, w) -> AlgCase("f2l", "es${i + 1}", "Empty slot ${pad(i + 1)}", a, s = a, c = "X", x = "es", w = w) }
    )

    private val CATS = mapOf(
        "T" to "Corner and edge both in the top layer",
        "C" to "Corner in the slot, edge in the top layer",
        "E" to "Edge in the slot, corner in the top layer",
        "S" to "Corner and edge both in the slot"
    )

    private val SLW = mapOf("FR" to "front-right", "FL" to "front-left", "BR" to "back-right", "BL" to "back-left")

    private const val GREY_NOTE = " Grey pieces are last-layer pieces and don't matter."

    fun topGrid(st: List<CubeSim.Sticker>): Array<Array<Char?>> {
        val g = Array(3) { arrayOfNulls<Char>(3) }
        for (s in st) if (s.n[1] == -1 && s.p[1] == -1) g[s.p[2] + 1][s.p[0] + 1] = s.c
        return g
    }

    class Ring(val b: Array<Char?>, val f: Array<Char?>, val l: Array<Char?>, val r: Array<Char?>)

    fun ring(st: List<CubeSim.Sticker>): Ring {
        val b = arrayOfNulls<Char>(3)
        val f = arrayOfNulls<Char>(3)
        val l = arrayOfNulls<Char>(3)
        val r = arrayOfNulls<Char>(3)
        for (s in st) if (s.p[1] == -1 && s.n[1] == 0) {
            if (s.n[2] == -1) b[s.p[0] + 1] = s.c
            else if (s.n[2] == 1) f[s.p[0] + 1] = s.c
            else if (s.n[0] == -1) l[s.p[2] + 1] = s.c
            else r[s.p[2] + 1] = s.c
        }
        return Ring(b, f, l, r)
    }

    class Mover(val f: IntArray, val t: IntArray)

    fun moves(st: List<CubeSim.Sticker>): List<Mover> {
        val m = ArrayList<Mover>()
        for (s in st) if (s.n[1] == -1 && s.p[1] == -1) {
            val f = intArrayOf(s.p[0], s.p[2])
            val t = intArrayOf(s.o[0], s.o[2])
            if (s.o[1] == -1 && (f[0] != t[0] || f[1] != t[1])) m.add(Mover(f, t))
        }
        return m
    }

    class Arrow(val a: IntArray, val b: IntArray, val two: Boolean)

    fun arrows(st: List<CubeSim.Sticker>): List<Arrow> {
        val m = moves(st)
        val out = ArrayList<Arrow>()
        val used = HashSet<Int>()
        m.forEachIndexed { i, mv ->
            if (used.contains(i)) return@forEachIndexed
            used.add(i)
            val j = m.indices.firstOrNull { k ->
                k != i && !used.contains(k) && m[k].f[0] == mv.t[0] && m[k].f[1] == mv.t[1] && m[k].t[0] == mv.f[0] && m[k].t[1] == mv.f[1]
            } ?: -1
            if (j >= 0) used.add(j)
            out.add(Arrow(mv.f, mv.t, j >= 0))
        }
        return out
    }

    private fun ollText(st: List<CubeSim.Sticker>): Rec {
        val g = topGrid(st)
        val r = ring(st)
        val e = listOf(intArrayOf(0, 1), intArrayOf(1, 0), intArrayOf(1, 2), intArrayOf(2, 1))
            .filter { (j, i) -> g[j][i] == 'U' }.map { (j, i) -> intArrayOf(i - 1, j - 1) }
        val cor = listOf(intArrayOf(0, 0), intArrayOf(0, 2), intArrayOf(2, 0), intArrayOf(2, 2)).count { (j, i) -> g[j][i] == 'U' }
        val sh = when (e.size) {
            0 -> "Dot"
            4 -> "Cross"
            2 -> if (e[0][0] == -e[1][0] && e[0][1] == -e[1][1]) "Line" else "L-shape"
            else -> "Edges"
        }
        fun y(a: Array<Char?>) = a.count { it == 'U' }
        return Rec(
            "$sh · $cor/4 corners",
            "Yellow on top forms a <b>$sh</b> with $cor corner${if (cor == 1) "" else "s"} already yellow. Side yellows — back ${y(r.b)}, right ${y(r.r)}, front ${y(r.f)}, left ${y(r.l)}. Use the yellow side bars next to the grey corners to pick the exact case."
        )
    }

    private fun pllText(st: List<CubeSim.Sticker>): Rec {
        val m = moves(st)
        fun part(isC: Boolean): String {
            val l = m.filter { (Math.abs(it.f[0]) + Math.abs(it.f[1]) == 2) == isC }
            if (l.isEmpty()) return "solved"
            if (l.size == 2) {
                val a = l[0].f
                val b = l[1].f
                return if (isC) (if (a[0] == b[0] || a[1] == b[1]) "adjacent swap" else "diagonal swap")
                else (if (a[0] == -b[0] && a[1] == -b[1]) "opposite swap" else "adjacent swap")
            }
            if (l.size == 3) return "3-cycle"
            return "double swap"
        }
        val c = part(true)
        val e = part(false)
        return Rec(
            "Corners: $c · Edges: $e",
            "Top face is fully yellow. Corners: <b>$c</b>. Edges: <b>$e</b>. Arrows point to where each piece must go; match the side colours (headlights, bars) to confirm."
        )
    }

    private fun cmllText(st: List<CubeSim.Sticker>): Rec {
        val g = topGrid(st)
        val k = listOf(intArrayOf(0, 0), intArrayOf(0, 2), intArrayOf(2, 0), intArrayOf(2, 2)).count { (j, i) -> g[j][i] == 'U' }
        return Rec(
            "$k/4 corners oriented",
            "Roux CMLL: solve the 4 top corners while keeping both side blocks. Edges are ignored (grey). Corners with yellow on top: <b>$k</b>. Match the side colours of each corner to find the case; AUF before and after as needed."
        )
    }

    private fun f2lText(a: AlgCase): Rec {
        val cat = CATS[a.c] ?: "F2L Case"
        val tail = if (a.p.isNotEmpty()) "Pair first: <b>${a.p}</b>, then slot: <b>${a.s}</b>." else "Already a connected pair - just slot it with <b>${a.s}</b>."
        return Rec(cat, "$cat. Grey pieces are last-layer pieces and don't matter. $tail")
    }

    private fun backslotText(): Rec = Rec(
        "Advanced Backslotting Case",
        "Solves or pairs an F2L piece directly into the <b>back-right (BR) or back-left (BL) slot</b> without dynamic rotations. Preserves front visibility for faster lookahead."
    )

    private fun slotText(a: AlgCase): Rec {
        val sl = a.w.split('+').joinToString(" and ") { SLW[it] ?: it }
        if (a.x == "nr") {
            val cat = CATS[a.c] ?: "F2L Case"
            return Rec(cat, "$cat. Back slot solved with <b>no cube rotation and no B moves</b>, using only R, U and F turns (or L, U and F for the left slot). Grey pieces are last-layer pieces and don't matter.")
        }
        if (a.x == "adv") {
            val t: Pair<String, String> = when (a.w) {
                "KE" -> "Keyhole edge insert" to "The corner is already solved and only the <b>edge</b> needs to go into its middle-layer slot. Slot it directly without breaking the corner."
                "KC" -> "Keyhole corner insert" to "The edge is already in place and only the <b>corner</b> is wrong. A D turn opens the slot like a keyhole, the corner is inserted, and D turns back."
                "SL" -> "Sledgehammer / Hedgeslammer insert" to "Sledgehammer (R' F R F') and Hedgeslammer (F R' F' R) insert a pair while also turning top-layer edges, which helps avoid dot OLLs."
                else -> "Trapped piece swap" to "A piece is stuck in the <b>wrong slot</b>. These algorithms pop it out and put the right piece back in one go."
            }
            return Rec("Advanced F2L · " + t.first, t.second + GREY_NOTE)
        }
        if (a.x == "pseudo") return Rec(
            "Pseudo slotting · $sl",
            "The cross and the other pairs are solved. The <b>$sl</b> slots are both open. The algorithm starts with a <b>D turn</b> so a pair lines up with a slot it does not normally belong to, inserts it, and the final D turn puts everything back and finishes both pairs.$GREY_NOTE"
        )
        if (a.x == "es") return Rec(
            "Empty slot trick · $sl",
            "The <b>$sl</b> slots are both empty. Partway through, one pair is slotted into the <b>other empty slot</b> and parked there, then the algorithm carries on and both pairs end up solved. Use the empty slot as a parking space.$GREY_NOTE"
        )
        return Rec(
            "Multislotting · $sl",
            "The cross and the other pairs are solved. The <b>$sl</b> slots are both unsolved. One continuous algorithm solves <b>both pairs at once</b>, which is shorter than solving them one after the other.$GREY_NOTE"
        )
    }

    fun recOf(set: String, a: AlgCase): Rec = when {
        a.t == "cmll" -> cmllText(a.state)
        a.t == "oll" -> ollText(a.state)
        a.t == "pll" -> pllText(a.state)
        set == "backslot" -> backslotText()
        a.x.isNotEmpty() -> slotText(a)
        else -> f2lText(a)
    }
}
