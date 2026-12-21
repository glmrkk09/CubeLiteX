package com.glmrk.cubelitex

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.content.ContentValues
import android.provider.MediaStore
import androidx.core.content.res.ResourcesCompat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.google.zxing.qrcode.encoder.Encoder
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.content.FileProvider
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** Everything the share card / detail sheet needs to know about a solve's place in its event. */
class SolveCtx(val no: Int, val total: Int, val ao5: Long?, val ao12: Long?, val pb: Boolean)

fun solveCtx(all: List<Solve>, s: Solve): SolveCtx {
    val g = all.filter { it.event == s.event }
    val i = g.indexOfFirst { it.id == s.id }.coerceAtLeast(0)
    val v = g.map(::eff)
    val t = v.getOrElse(i) { INF }
    val prev = v.take(i).filter { it != INF }
    val pb = t != INF && prev.isNotEmpty() && t < prev.min()
    return SolveCtx(i + 1, g.size, ao(v, i, 5), ao(v, i, 12), pb)
}

object ShareCard {
    private const val S = 2f
    private val GOLD1 = 0xFFFBBF24.toInt()
    private fun Color.a(alpha: Float = 1f) = copy(alpha = alpha).toArgb()

    /** A port of the web app's makeCard(), drawn on the same 1080 x 1520 grid. */
    fun render(ctx: Context, s: Solve, dec: Int, pb: Boolean, event: List<Solve>, pal: Pal, solver: String, link: String, solverId: String, photo: Bitmap?, mode: String): Bitmap {
        val w = 1080f; val h = 1520f
        val bmp = Bitmap.createBitmap((w * S).toInt(), (h * S).toInt(), Bitmap.Config.ARGB_8888)
        val cv = Canvas(bmp)
        cv.scale(S, S)
        val tf = ResourcesCompat.getFont(ctx, R.font.patrick_hand) ?: Typeface.DEFAULT
        val mono = Typeface.MONOSPACE
        val p = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val ac = pal.ac.toArgb()
        val has = photo != null
        val rf = if (has) -1 else pal.fg.toArgb()
        val rm = if (has) 0xB8FFFFFF.toInt() else pal.mut.toArgb()
        val rc = if (has) 0x66000000 else pal.card.toArgb()
        val rl = if (has) 0x33FFFFFF else pal.line.toArgb()

        fun tp(size: Float, col: Int, spacing: Float = 0f, bold: Boolean = false, face: Typeface = tf, align: Paint.Align = Paint.Align.LEFT) =
            TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
                textSize = size; color = col; typeface = face; letterSpacing = spacing / size; isFakeBoldText = bold; textAlign = align
            }
        fun fill(r: RectF, rad: Float, col: Int) { p.style = Paint.Style.FILL; p.color = col; cv.drawRoundRect(r, rad, rad, p) }
        fun stroke(r: RectF, rad: Float, col: Int, width: Float = 2f) {
            p.style = Paint.Style.STROKE; p.strokeWidth = width; p.color = col; cv.drawRoundRect(r, rad, rad, p); p.style = Paint.Style.FILL
        }
        fun panel(x: Float, y: Float, pw: Float, ph: Float) {
            val r = RectF(x, y, x + pw, y + ph)
            fill(r, 40f, rc)
            if (!has) fill(r, 40f, pal.ac.a(.07f))
            stroke(r, 40f, rl)
        }
        fun line(x1: Float, y1: Float, x2: Float, y2: Float, col: Int) { p.color = col; p.strokeWidth = 2f; cv.drawLine(x1, y1, x2, y2, p) }
        fun full(shader: Shader) { p.shader = shader; p.color = -1; cv.drawRect(0f, 0f, w, h, p); p.shader = null }

        // background
        full(android.graphics.LinearGradient(0f, 0f, w, h, pal.bg.toArgb(), pal.card.toArgb(), Shader.TileMode.CLAMP))
        if (photo != null) {
            val k = if (mode == "Fit") minOf(w / photo.width, h / photo.height) else maxOf(w / photo.width, h / photo.height)
            val dw = if (mode == "Stretch") w else photo.width * k
            val dh = if (mode == "Stretch") h else photo.height * k
            p.color = -1
            cv.drawBitmap(photo, null, RectF((w - dw) / 2, (h - dh) / 2, (w + dw) / 2, (h + dh) / 2), p)
            full(android.graphics.LinearGradient(0f, 0f, 0f, h, intArrayOf(0x61000000, 0x8C000000.toInt(), 0xD9000000.toInt()), floatArrayOf(0f, .4f, 1f), Shader.TileMode.CLAMP))
        } else {
            full(RadialGradient(w / 2, 380f, 700f, pal.ac.a(.30f), pal.ac.a(0f), Shader.TileMode.CLAMP))
            full(RadialGradient(w, h, 600f, pal.ac.a(.16f), pal.ac.a(0f), Shader.TileMode.CLAMP))
        }
        val outer = RectF(22f, 22f, w - 22, h - 22)
        if (pb) {
            p.shader = android.graphics.LinearGradient(0f, 0f, w, h, intArrayOf(0xFFFDE68A.toInt(), 0xFFF59E0B.toInt(), 0xFFFDE68A.toInt()), null, Shader.TileMode.CLAMP)
            stroke(outer, 60f, -1, 5f)
            p.shader = null
            stroke(RectF(34f, 34f, w - 34, h - 34), 50f, 0x59FBBF24)
        } else stroke(outer, 60f, pal.ac.a(.4f))

        // header
        cv.save()
        cv.clipPath(android.graphics.Path().apply { addRoundRect(RectF(64f, 62f, 120f, 118f), 16f, 16f, android.graphics.Path.Direction.CW) })
        ctx.applicationInfo.loadIcon(ctx.packageManager).apply { setBounds(64, 62, 120, 118) }.draw(cv)
        cv.restore()
        cv.drawText("CubeLiteX", 136f, 102f, tp(40f, rf, 1f, true))
        cv.drawText("by: mrk", 136f, 142f, tp(26f, rm, 1f))
        val okT = s.src == "t"
        val col = if (okT) 0xFF22C55E.toInt() else 0xFFF59E0B.toInt()
        val lab = if (okT) "Timer-recorded" else "Not timer-recorded"
        val badge = tp(27f, rf, .5f, true)
        val bw = badge.measureText(lab) + 84
        val bx = w - 64 - bw
        fill(RectF(bx, 62f, bx + bw, 118f), 28f, (col and 0xFFFFFF) or 0x26000000)
        stroke(RectF(bx, 62f, bx + bw, 118f), 28f, (col and 0xFFFFFF) or 0x8C000000.toInt())
        p.color = col; cv.drawCircle(bx + 32, 90f, 8f, p)
        cv.drawText(lab, bx + 52, 100f, badge)

        // event and date, personal best
        val date = SimpleDateFormat("MMM d, yyyy  ·  h:mm a", Locale.US).format(Date(s.date))
        cv.drawText("${s.event}   ·   $date".uppercase(Locale.US), w / 2, 200f, tp(30f, rm, 3f, align = Paint.Align.CENTER))
        if (pb) {
            val t = "★  NEW PB  ★"
            val tpb = tp(30f, 0xFF3B2300.toInt(), 4f, true, align = Paint.Align.CENTER)
            val pw = tpb.measureText(t) + 64
            p.shader = android.graphics.LinearGradient(w / 2 - pw / 2, 212f, w / 2 + pw / 2, 212f, 0xFFFCD34D.toInt(), 0xFFF59E0B.toInt(), Shader.TileMode.CLAMP)
            p.setShadowLayer(20f, 0f, 0f, 0xB3FBBF24.toInt())
            fill(RectF(w / 2 - pw / 2, 212f, w / 2 + pw / 2, 264f), 26f, -1)
            p.clearShadowLayer(); p.shader = null
            cv.drawText(t, w / 2, 248f, tpb)
            fun star(x: Float, y: Float, r: Float, a: Float) {
                val path = android.graphics.Path()
                for (q in 0 until 8) {
                    val ang = q * Math.PI / 4
                    val rr = if (q % 2 == 1) r * .28f else r
                    val px = x + (Math.cos(ang) * rr).toFloat(); val py = y + (Math.sin(ang) * rr).toFloat()
                    if (q == 0) path.moveTo(px, py) else path.lineTo(px, py)
                }
                path.close()
                p.color = GOLD1; p.alpha = (a * 255).toInt(); cv.drawPath(path, p); p.alpha = 255
            }
            star(110f, 330f, 26f, .95f); star(170f, 420f, 14f, .7f); star(w - 110, 350f, 22f, .9f)
            star(w - 175, 445f, 12f, .65f); star(95f, 520f, 10f, .6f); star(w - 95, 540f, 16f, .75f)
        }

        // hero time
        val time = timeText(s, dec)
        var fs = 290f
        val big = tp(fs, rf, bold = true, align = Paint.Align.CENTER)
        while (big.measureText(time) > w - 140 && fs > 80) { fs -= 8; big.textSize = fs }
        val hy = 250 + fs * .8f + if (pb) 14f else 0f
        big.setShadowLayer(45f, 0f, 0f, if (pb) 0xBFFBBF24.toInt() else if (has) 0x99000000.toInt() else pal.ac.a(.65f))
        cv.drawText(time, w / 2, hy, big)
        fill(RectF(w / 2 - 40, hy + 34, w / 2 + 40, hy + 40), 3f, if (pb) GOLD1 else ac)

        // stats
        val v = event.map(::eff)
        val i = event.indexOfFirst { it.id == s.id }.coerceAtLeast(0)
        val fin = v.filter { it != INF }
        val mean = if (fin.isEmpty()) null else fin.sum() / fin.size
        val sd = if (fin.size > 1) Math.sqrt(fin.sumOf { val d = it - fin.average(); d * d } / (fin.size - 1)) else null
        val stats = listOf(
            "RAW" to fmt(s.timeMs, dec), "AO5" to fmt(ao(v, i, 5), dec), "AO12" to fmt(ao(v, i, 12), dec),
            "AVERAGE" to fmt(mean, dec), "DEVIATION" to (sd?.let { "±" + fmt(it.toLong(), dec) } ?: "–"), "SOLVES" to fin.size.toString()
        )
        val sy = hy + 90
        val cw = (w - 120) / 3
        panel(60f, sy, w - 120, 240f)
        line(60 + cw, sy + 30, 60 + cw, sy + 210, rl)
        line(60 + 2 * cw, sy + 30, 60 + 2 * cw, sy + 210, rl)
        line(90f, sy + 120, w - 90, sy + 120, rl)
        stats.forEachIndexed { k, (label, value) ->
            val x = 60 + (k % 3) * cw + 40
            val y = sy + if (k < 3) 0 else 120
            cv.drawText(label, x, y + 48, tp(24f, rm, 3f, true))
            cv.drawText(value, x, y + 102, tp(52f, rf, bold = true))
        }

        // scramble
        val scr = s.scramble.ifBlank { "No scramble saved" }
        var sf = 36f
        val st = tp(sf, rf, face = mono)
        fun wrap(): List<String> {
            val out = ArrayList<String>()
            var cur = ""
            for (word in scr.split(Regex("\\s+")).filter { it.isNotEmpty() }) {
                val next = if (cur.isEmpty()) word else "$cur $word"
                if (st.measureText(next) > w - 200 && cur.isNotEmpty()) { out.add(cur); cur = word } else cur = next
            }
            if (cur.isNotEmpty()) out.add(cur)
            return out
        }
        var lines = wrap()
        while (lines.size > 4 && sf > 22) { sf -= 2; st.textSize = sf; lines = wrap() }
        val sy2 = sy + 274
        val lh = sf * 1.5f
        val sh = 64 + lines.size * lh + 22
        panel(60f, sy2, w - 120, sh)
        fill(RectF(100f, sy2 + 30, 106f, sy2 + 54), 3f, ac)
        cv.drawText("SCRAMBLE", 120f, sy2 + 50, tp(24f, rm, 4f, true))
        lines.forEachIndexed { k, l -> cv.drawText(l, 100f, sy2 + 64 + (k + 1) * lh - 6, st) }

        // QR (verification link) and cube net
        val top = sy2 + sh + 34
        val ph = maxOf(160f, minOf(h - 120 - top - 50, 420f))
        val hints = mapOf(EncodeHintType.CHARACTER_SET to "UTF-8")
        val m = Encoder.encode(link, ErrorCorrectionLevel.M, hints).matrix
        val mods = m.width + 8
        val mpx = maxOf(3, (ph * S / mods).toInt())
        val qs = mods * mpx / S
        val qx = w - 60 - qs
        fill(RectF(qx, top, qx + qs, top + qs), 30f, -1)
        val unit = mpx / S
        p.color = -0x1000000
        p.isAntiAlias = false
        for (y in 0 until m.height) for (x in 0 until m.width) if (m.get(x, y).toInt() == 1)
            cv.drawRect(qx + (x + 4) * unit, top + (y + 4) * unit, qx + (x + 5) * unit, top + (y + 5) * unit, p)
        p.isAntiAlias = true
        cv.drawText("SCAN TO VERIFY", qx + qs / 2, top + qs + 40, tp(24f, rm, 2f, align = Paint.Align.CENTER))

        if (s.scramble.isNotBlank()) {
            val pw = w - 120 - (qs + 30)
            panel(60f, top, pw, qs)
            val lay = NetModel.layout(s.scramble, NetModel.sizeFor(s.event))
            val u = minOf((pw - 48) / lay.w, (qs - 48) / lay.h)
            val ox = 60 + (pw - lay.w * u) / 2
            val oy = top + (qs - lay.h * u) / 2
            for (c in lay.cells) {
                val x = ox + c.x * u; val y = oy + c.y * u
                fill(RectF(x + u * .06f, y + u * .06f, x + u * .94f, y + u * .94f), u * .18f, PAL_COLORS[c.color].toArgb())
            }
            if (solver.isNotBlank()) {
                cv.drawText("solver:", 86f, top + qs - 62, tp(20f, rm, 1f))
                val np = tp(28f, rf, bold = true)
                val aw = maxOf(60f, ox - 86 - 8)
                var n = solver
                while (np.measureText(n) > aw && n.length > 1) n = n.dropLast(1)
                if (n != solver) n = n.trimEnd() + "…"
                cv.drawText(n, 86f, top + qs - 28, np)
            }
        }

        // footer
        line(60f, h - 104, w - 60, h - 104, rl)
        val idl = tp(24f, rm, 3f)
        cv.drawText("SOLVER ID", 64f, h - 56, idl)
        cv.drawText(solverId, 64 + idl.measureText("SOLVER ID") + 22, h - 55, tp(30f, ac, 1f, true, mono))
        val signed = tp(26f, rm, .5f, align = Paint.Align.RIGHT)
        cv.drawText("Signed by this app", w - 64, h - 56, signed)
        p.color = 0xFF22C55E.toInt()
        cv.drawCircle(w - 64 - signed.measureText("Signed by this app") - 22, h - 65, 7f, p)
        return bmp
    }

    /** Saves to Pictures/CubeLiteX. Returns false below Android 10 (use Share there). */
    fun save(ctx: Context, bmp: Bitmap): Boolean {
        if (android.os.Build.VERSION.SDK_INT < 29) return false
        return try {
            val values = ContentValues().apply {
                put(MediaStore.Images.Media.DISPLAY_NAME, "cubelitex_${System.currentTimeMillis()}.png")
                put(MediaStore.Images.Media.MIME_TYPE, "image/png")
                put(MediaStore.Images.Media.RELATIVE_PATH, "Pictures/CubeLiteX")
            }
            val uri = ctx.contentResolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return false
            ctx.contentResolver.openOutputStream(uri)?.use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) } ?: false
        } catch (e: Exception) { false }
    }

    fun share(ctx: Context, bmp: Bitmap, text: String) {
        val dir = File(ctx.cacheDir, "shared").apply { mkdirs() }
        val now = System.currentTimeMillis()
        dir.listFiles()?.forEach { if (now - it.lastModified() > 10 * 60 * 1000L) it.delete() }
        val f = File(dir, "cubelitex_$now.png")
        FileOutputStream(f).use { bmp.compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(ctx, ctx.packageName + ".fileprovider", f)
        val send = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_TEXT, text)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        ctx.startActivity(Intent.createChooser(send, "Share solve").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }
}
