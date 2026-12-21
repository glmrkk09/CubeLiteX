package com.glmrk.cubelitex

import java.util.Locale

const val INF = Long.MAX_VALUE

/** penalty: 0 = none, 2 = +2, -1 = DNF */
data class Solve(
    val id: String,
    val timeMs: Long,
    val scramble: String,
    val event: String,
    val date: Long,
    val penalty: Int = 0,
    val remark: String = "",
    /** "t" = recorded by the app timer, "x" = imported or unknown */
    val src: String = "x"
)

data class Settings(
    val dec: Int = 2,
    val insp: Int = 0,
    val holdMs: Long = 300,
    val sound: Boolean = false,
    val zen: Boolean = false,
    val hideTime: Boolean = false,
    val hideTxt: String = "...",
    /** "live" shows the running time, "sec" shows whole seconds only */
    val whileSolving: String = "live",
    val theme: String = "nord",
    val event: String = "3x3",
    val accent: String = "teal",
    val speed: Float = 1f,
    val style: String = "soft",
    val font: String = "Patrick Hand",
    val bgOpacity: Float = 0.6f,
    /** off, 1w, 2w, 1m */
    val backup: String = "2w",
    /** text or json */
    val exportFmt: String = "text",
    val crossColor: String = "White"
)

data class AlgNote(val alg: String = "", val note: String = "")

data class Srs(val i: Double, val e: Double, val d: Long)

val EVENTS = listOf(
    "3x3" to "3x3 Cube", "2x2" to "2x2 Cube", "4x4" to "4x4 Cube",
    "sq1" to "Square-1", "fto" to "Face-Turning Octahedron", "cross" to "Cross Trainer"
)

fun eff(s: Solve): Long = if (s.penalty == -1) INF else s.timeMs + if (s.penalty == 2) 2000 else 0

fun fmt(t: Long?, dec: Int = 2): String {
    if (t == null) return "–"
    if (t == INF) return "DNF"
    val m = t / 60000
    val s = String.format(Locale.US, "%.${dec}f", (t % 60000) / 1000.0)
    return if (m > 0) "$m:" + s.padStart(dec + 3, '0') else s
}

/** WCA style average of n ending at index i. null = not enough solves. */
fun ao(v: List<Long>, i: Int, n: Int): Long? {
    if (i + 1 < n) return null
    var sum = 0L; var mn = INF; var mx = -1L; var dnf = 0
    for (j in i + 1 - n..i) {
        val x = v[j]
        if (x == INF) { dnf++; continue }
        sum += x
        if (x < mn) mn = x
        if (x > mx) mx = x
    }
    if (dnf > 1) return INF
    return if (dnf == 1) (sum - mn) / (n - 2) else (sum - mn - mx) / (n - 2)
}

data class StatBlock(
    val n: Int, val best: Long?, val mean: Long?, val sd: Double?,
    val ao5: Long?, val ao12: Long?, val ao50: Long?, val ao100: Long?,
    val bestAo5: Long?, val bestAo12: Long?
)

fun statsOf(list: List<Solve>): StatBlock {
    val v = list.map(::eff)
    val n = v.size
    val ok = v.filter { it != INF }
    val mean = if (ok.isEmpty()) null else ok.sum() / ok.size
    val sd = if (ok.size > 1) {
        val m = ok.average()
        Math.sqrt(ok.sumOf { (it - m) * (it - m) } / ok.size)
    } else null
    fun bestAo(k: Int): Long? {
        var b: Long? = null
        for (i in 0 until n) { val x = ao(v, i, k); if (x != null && x != INF && (b == null || x < b)) b = x }
        return b
    }
    return StatBlock(
        n, ok.minOrNull(), mean, sd,
        if (n > 0) ao(v, n - 1, 5) else null, if (n > 0) ao(v, n - 1, 12) else null,
        if (n > 0) ao(v, n - 1, 50) else null, if (n > 0) ao(v, n - 1, 100) else null,
        bestAo(5), bestAo(12)
    )
}
