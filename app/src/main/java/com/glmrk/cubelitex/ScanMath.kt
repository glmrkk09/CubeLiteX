package com.glmrk.cubelitex

import android.graphics.Bitmap
import android.graphics.Matrix

object ScanMath {
    class Margin(val i: Int, var m: Double)

    /** [alt] holds the second most likely color for each sticker (-1 = unknown), used by the auto repair. */
    class Read(val res: IntArray, val margins: List<Margin>, val full: Boolean, val alt: IntArray = IntArray(54) { -1 })

    private class Item(val i: Int, val f: Int, val l0: DoubleArray)

    fun lab(r: Double, g: Double, b: Double): DoubleArray {
        fun lin(v0: Double): Double {
            val v = v0 / 255
            return if (v > .04045) Math.pow((v + .055) / 1.055, 2.4) else v / 12.92
        }
        val rr = lin(r)
        val gg = lin(g)
        val bb = lin(b)
        fun f(t: Double) = if (t > .008856) Math.cbrt(t) else 7.787 * t + 16.0 / 116
        val x = f((rr * .4124 + gg * .3576 + bb * .1805) / .95047)
        val y = f(rr * .2126 + gg * .7152 + bb * .0722)
        val z = f((rr * .0193 + gg * .1192 + bb * .9505) / 1.08883)
        return doubleArrayOf(116 * y - 16, 500 * (x - y), 200 * (y - z))
    }

    private fun dd(a: DoubleArray, b: DoubleArray): Double {
        val x = (a[0] - b[0]) * .5
        val y = a[1] - b[1]
        val z = a[2] - b[2]
        return Math.sqrt(x * x + y * y + z * z)
    }

    /** Quick single-color guess (hue based). Used for the live preview and the center check. */
    fun gc(c: IntArray): Int {
        val r = c[0]
        val g = c[1]
        val b = c[2]
        val mx = maxOf(r, g, b)
        val mn = minOf(r, g, b)
        val d = if (mx - mn == 0) 1.0 else (mx - mn).toDouble()
        if ((mx - mn).toDouble() / (if (mx == 0) 1 else mx) < .3 && mx > 90) return 0
        var h = if (mx == r) ((g - b) / d + 6) % 6 else if (mx == g) (b - r) / d + 2 else (r - g) / d + 4
        h *= 60
        return if (h < 14 || h >= 345) 4 else if (h < 40) 5 else if (h < 75) 1 else if (h < 175) 2 else 3
    }

    /** Optimal assignment of rows to columns for a square cost matrix (Hungarian algorithm, O(n^3)). */
    private fun hungarian(a: Array<DoubleArray>): IntArray {
        val n = a.size
        val u = DoubleArray(n + 1)
        val v = DoubleArray(n + 1)
        val p = IntArray(n + 1)
        val way = IntArray(n + 1)
        for (i in 1..n) {
            p[0] = i
            var j0 = 0
            val minv = DoubleArray(n + 1) { 1e300 }
            val used = BooleanArray(n + 1)
            do {
                used[j0] = true
                val i0 = p[j0]
                var delta = 1e300
                var j1 = 0
                for (j in 1..n) if (!used[j]) {
                    val cur = a[i0 - 1][j - 1] - u[i0] - v[j]
                    if (cur < minv[j]) { minv[j] = cur; way[j] = j0 }
                    if (minv[j] < delta) { delta = minv[j]; j1 = j }
                }
                for (j in 0..n) if (used[j]) { u[p[j]] += delta; v[j] -= delta } else minv[j] -= delta
                j0 = j1
            } while (p[j0] != 0)
            do {
                val j1 = way[j0]
                p[j0] = p[j1]
                j0 = j1
            } while (j0 != 0)
        }
        val ans = IntArray(n)
        for (j in 1..n) ans[p[j] - 1] = j - 1
        return ans
    }

    /**
     * Turns the 6 captured faces into 54 sticker colors.
     * 1. White balance from the white center.
     * 2. Cluster in Lab space with the 6 centers as seeds. Every color gets exactly 8 non-center stickers,
     *    solved optimally with the Hungarian algorithm (not greedily).
     * 3. A per-face tint correction removes a color cast that only hits one face (shadow, lamp on one side).
     * Each sticker gets a confidence margin (distance to the second best color). Negative means the sticker
     * was pushed away from its nearest color to keep the counts right, so it is the least trustworthy.
     */
    fun readCols(caps: List<List<IntArray>?>, cen: List<Int>): Read {
        val res = IntArray(54) { -1 }
        if (!caps.all { it != null }) {
            caps.forEachIndexed { f, cs -> cs?.forEachIndexed { k, c -> if (k != 4) res[f * 9 + k] = gc(c) } }
            return Read(res, emptyList(), false)
        }
        val w = cen.indexOf(0)
        val wv = caps[w]!![4]
        val mw = (wv[0] + wv[1] + wv[2]) / 3.0
        val gn = DoubleArray(3) { Math.max(.6, Math.min(1.8, mw / Math.max(wv[it], 1))) }
        fun lb(c: IntArray) = lab(Math.min(255.0, c[0] * gn[0]), Math.min(255.0, c[1] * gn[1]), Math.min(255.0, c[2] * gn[2]))

        val items = ArrayList<Item>()
        caps.forEachIndexed { f, cs ->
            cs!!.forEachIndexed { k, c ->
                if (k == 4) res[f * 9 + 4] = cen[f] else items.add(Item(f * 9 + k, f, lb(c)))
            }
        }
        val n = items.size
        val cl = caps.map { lb(it!![4]) }
        var ref: List<DoubleArray> = cl.map { it.copyOf() }
        val adj = Array(n) { items[it].l0.copyOf() }
        var asg = IntArray(n)
        var dm: Array<DoubleArray> = Array(n) { DoubleArray(6) }

        for (pass in 0 until 4) {
            val rf = ref
            dm = Array(n) { a -> DoubleArray(6) { c -> dd(adj[a], rf[c]) } }
            val d = dm
            val cost = Array(n) { a -> DoubleArray(n) { s -> d[a][(s * 6 / n).coerceAtMost(5)] } }
            val rowCol = hungarian(cost)
            asg = IntArray(n) { (rowCol[it] * 6 / n).coerceAtMost(5) }
            val cur = asg
            ref = (0 until 6).map { c ->
                val mine = (0 until n).filter { cur[it] == c }.map { adj[it] } + listOf(cl[c])
                DoubleArray(3) { j -> mine.sumOf { it[j] } / mine.size }
            }
            if (pass < 3) {
                val shift = Array(6) { DoubleArray(3) }
                val cnt = IntArray(6)
                for (a in 0 until n) {
                    val f = items[a].f
                    cnt[f]++
                    for (j in 0..2) shift[f][j] += items[a].l0[j] - ref[cur[a]][j]
                }
                for (a in 0 until n) {
                    val f = items[a].f
                    for (j in 0..2) adj[a][j] = items[a].l0[j] - .7 * shift[f][j] / cnt[f]
                }
            }
        }

        val margins = ArrayList<Margin>()
        val alt = IntArray(54) { -1 }
        items.forEachIndexed { a, t ->
            res[t.i] = cen[asg[a]]
            val s = (0 until 6).sortedBy { dm[a][it] }
            val m = if (asg[a] != s[0]) -(dm[a][asg[a]] - dm[a][s[0]]) - .001 else dm[a][s[1]] - dm[a][s[0]]
            margins.add(Margin(t.i, m))
            alt[t.i] = cen[if (asg[a] == s[0]) s[1] else s[0]]
        }
        return Read(res, margins, true, alt)
    }

    /** Halves the bitmap until it is at most 2x the target, then scales to the target (avoids aliasing). */
    private fun down(src: Bitmap, target: Int): Bitmap {
        var b = src
        while (b.width > target * 2) b = Bitmap.createScaledBitmap(b, b.width / 2, b.height / 2, true)
        return Bitmap.createScaledBitmap(b, target, target, true)
    }

    /**
     * Reads the 9 sticker colors from a frame. Samples the middle 40% of each cell, drops blown out
     * (glare) pixels when enough good pixels remain, and takes the median per channel.
     */
    fun grab(bmp: Bitmap, rot: Int): List<IntArray>? {
        val w = bmp.width
        val h = bmp.height
        if (w < 4 || h < 4) return null
        val q = (minOf(w, h) * .76).toInt().coerceAtLeast(3)
        val m = Matrix().apply { postRotate(rot.toFloat()) }
        val crop = Bitmap.createBitmap(bmp, (w - q) / 2, (h - q) / 2, q, q, m, true)
        val sm = down(crop, 120)
        val px = IntArray(120 * 120)
        sm.getPixels(px, 0, 120, 0, 0, 120, 120)
        val out = ArrayList<IntArray>()
        for (r in 0 until 3) for (c in 0 until 3) {
            val all = Array(3) { IntArray(256) }
            val good = Array(3) { IntArray(256) }
            var na = 0
            var ng = 0
            for (y in 0 until 16) for (x in 0 until 16) {
                val v = px[(r * 40 + 12 + y) * 120 + c * 40 + 12 + x]
                val rr = (v shr 16) and 255
                val gg = (v shr 8) and 255
                val bb = v and 255
                all[0][na] = rr; all[1][na] = gg; all[2][na] = bb
                na++
                if (minOf(rr, gg, bb) <= 244) {
                    good[0][ng] = rr; good[1][ng] = gg; good[2][ng] = bb
                    ng++
                }
            }
            val use = if (ng >= 100) good else all
            val cnt = if (ng >= 100) ng else na
            out.add(IntArray(3) { ch -> use[ch].copyOf(cnt).also { it.sort() }[cnt / 2] })
        }
        return out
    }

    /** Per-cell, per-channel median over several frames: removes noise and flicker. */
    fun medianCells(frames: List<List<IntArray>>): List<IntArray>? {
        if (frames.isEmpty()) return null
        if (frames.size == 1) return frames[0]
        return List(9) { k ->
            IntArray(3) { ch ->
                val a = IntArray(frames.size) { frames[it][k][ch] }
                a.sort()
                a[a.size / 2]
            }
        }
    }

    /** Largest per-channel change between two frames (0 = identical). Used to detect that the cube is held still. */
    fun diff(a: List<IntArray>, b: List<IntArray>): Int {
        var m = 0
        for (k in 0 until 9) for (ch in 0..2) m = maxOf(m, Math.abs(a[k][ch] - b[k][ch]))
        return m
    }

    fun quality(cells: List<IntArray>?): String {
        if (cells == null) return ""
        val avg = cells.sumOf { (it[0] + it[1] + it[2]) / 3.0 } / 9
        val blown = cells.count { it.min() > 243 }
        return if (avg < 55) "Too dark. Add more light." else if (blown >= 3) "Glare or overexposed. Tilt the cube away from the light." else ""
    }
}
