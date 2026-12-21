package com.glmrk.cubelitex

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import android.net.Uri
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

/** Google fonts are downloaded once, saved in the app's files and then work offline. */
object Fonts {
    const val DEFAULT = "Patrick Hand"
    val GOOGLE = listOf(
        "Patrick Hand", "Nunito", "Quicksand", "Fredoka", "Baloo 2", "Poppins", "Inter", "Comfortaa",
        "Caveat", "Indie Flower", "Pacifico", "Roboto Mono"
    )

    private fun dir(ctx: Context) = File(ctx.filesDir, "fonts").also { it.mkdirs() }
    private fun file(ctx: Context, name: String) =
        File(dir(ctx), if (name == "custom") "custom.ttf" else name.lowercase().replace(Regex("[^a-z0-9]+"), "_") + ".ttf")

    fun hasCustom(ctx: Context) = file(ctx, "custom").exists()
    fun deleteCustom(ctx: Context) { file(ctx, "custom").delete() }

    /** The 12 fonts shipped inside the app (res/font), so no download is needed and they work offline. */
    private val BUNDLED: Map<String, Int> = mapOf(
        "Patrick Hand" to R.font.patrick_hand, "Nunito" to R.font.nunito, "Quicksand" to R.font.quicksand,
        "Fredoka" to R.font.fredoka, "Baloo 2" to R.font.baloo_2, "Poppins" to R.font.poppins, "Inter" to R.font.inter,
        "Comfortaa" to R.font.comfortaa, "Caveat" to R.font.caveat, "Indie Flower" to R.font.indie_flower,
        "Pacifico" to R.font.pacifico, "Roboto Mono" to R.font.roboto_mono
    )

    /** null = system font. Unknown or old saved names fall back to Patrick Hand. */
    fun family(ctx: Context, name: String): FontFamily? {
        if (name == "system") return null
        if (name == "custom") {
            val f = file(ctx, "custom")
            if (f.exists()) return try { FontFamily(Typeface.createFromFile(f)) } catch (e: Exception) { f.delete(); bundled(DEFAULT) }
            return bundled(DEFAULT)
        }
        return bundled(name) ?: bundled(DEFAULT)
    }

    private fun bundled(name: String): FontFamily? = BUNDLED[name]?.let { FontFamily(Font(it)) }

    private fun isFont(b: ByteArray): Boolean {
        if (b.size < 4) return false
        val a = b[0].toInt() and 0xFF; val c = b[1].toInt() and 0xFF; val d = b[2].toInt() and 0xFF; val e = b[3].toInt() and 0xFF
        return (a == 0 && c == 1 && d == 0 && e == 0) || (a == 'O'.code && c == 'T'.code && d == 'T'.code && e == 'O'.code) ||
            (a == 't'.code && c == 'r'.code && d == 'u'.code && e == 'e'.code)
    }

    private fun get(url: String): ByteArray {
        val c = URL(url).openConnection() as HttpURLConnection
        c.connectTimeout = 10000; c.readTimeout = 20000
        // an old Android user agent makes Google answer with plain .ttf files
        c.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; U; Android 2.2; en-us; Nexus One Build/FRF91) AppleWebKit/533.1 (KHTML, like Gecko) Version/4.0 Mobile Safari/533.1")
        try { return c.inputStream.use { it.readBytes() } } finally { c.disconnect() }
    }

    /** Blocking: call from a background thread. */
    fun download(ctx: Context, name: String): Boolean = try {
        val css = String(get("https://fonts.googleapis.com/css?family=" + URLEncoder.encode(name, "UTF-8")))
        val url = Regex("url\\((https://[^)]+)\\)").find(css)?.groupValues?.get(1)
        if (url == null) false else {
            val bytes = get(url)
            if (!isFont(bytes)) false else { file(ctx, name).writeBytes(bytes); true }
        }
    } catch (e: Exception) { false }

    fun saveCustom(ctx: Context, uri: Uri): Boolean = try {
        val bytes = ctx.contentResolver.openInputStream(uri)?.use { it.readBytes() }
        if (bytes == null || !isFont(bytes)) false else {
            val f = file(ctx, "custom")
            f.writeBytes(bytes)
            try { Typeface.createFromFile(f); true } catch (e: Exception) { f.delete(); false }
        }
    } catch (e: Exception) { false }
}

/** The picture behind the timer. */
object Bg {
    private fun file(ctx: Context) = File(ctx.filesDir, "timer_bg.jpg")

    fun load(ctx: Context): Bitmap? {
        val f = file(ctx)
        return if (f.exists()) try { BitmapFactory.decodeFile(f.path) } catch (e: Exception) { null } else null
    }

    fun delete(ctx: Context) { file(ctx).delete() }

    fun save(ctx: Context, uri: Uri): Bitmap? = try {
        val o1 = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o1) }
        var s = 1
        while (o1.outWidth / s > 1800 || o1.outHeight / s > 1800) s *= 2
        val o2 = BitmapFactory.Options().apply { inSampleSize = s }
        val bmp = ctx.contentResolver.openInputStream(uri)?.use { BitmapFactory.decodeStream(it, null, o2) }
        if (bmp != null) FileOutputStream(file(ctx)).use { bmp.compress(Bitmap.CompressFormat.JPEG, 88, it) }
        bmp
    } catch (e: Exception) { null }
}
