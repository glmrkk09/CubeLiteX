package com.glmrk.cubelitex

import androidx.compose.material3.ColorScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

val OK = Color(0xFF20E070)
val WARN = Color(0xFFFFB020)
val DANGER = Color(0xFFFF4D6D)
val GOLD = Color(0xFFFF8A1F)

data class Pal(
    val name: String, val dark: Boolean,
    val bg: Color, val fg: Color, val card: Color, val card2: Color,
    val mut: Color, val line: Color, val ac: Color
) {
    fun scheme(): ColorScheme = if (dark)
        darkColorScheme(primary = ac, background = bg, surface = card, onBackground = fg, onSurface = fg, surfaceVariant = card2)
    else lightColorScheme(primary = ac, background = bg, surface = card, onBackground = fg, onSurface = fg, surfaceVariant = card2)
}

private fun c(h: Long) = Color(0xFF000000 or h)
private fun p(n: String, d: Boolean, bg: Long, fg: Long, card: Long, c2: Long, mut: Long, line: Long, ac: Long) =
    Pal(n, d, c(bg), c(fg), c(card), c(c2), c(mut), c(line), c(ac))

object Palettes {
    val all: Map<String, Pal> = linkedMapOf(
        "dark" to p("Violet Dark", true, 0x0b0813, 0xf3f0ff, 0x141026, 0x1e1838, 0xa39bb8, 0x2e264c, 0x9d7bff),
        "midnight" to p("Midnight Blue", true, 0x070d1c, 0xeaf1ff, 0x0f1a33, 0x172647, 0x8fa3cc, 0x24365f, 0x4d9bff),
        "forest" to p("Forest", true, 0x08120d, 0xe9fff3, 0x10201a, 0x183128, 0x8fb5a3, 0x25493b, 0x20c870),
        "rose" to p("Rose", true, 0x170a12, 0xffeef6, 0x26111e, 0x38182c, 0xcf9db8, 0x5a2646, 0xff6fae),
        "sunset" to p("Sunset", true, 0x160c08, 0xfff1e6, 0x26150e, 0x3a2015, 0xd3a58c, 0x5c3322, 0xffa02e),
        "ocean" to p("Ocean", true, 0x04141a, 0xe6fbff, 0x0a242d, 0x10363f, 0x8dc4cf, 0x1b5562, 0x2dd4bf),
        "dracula" to p("Dracula", true, 0x1e1f29, 0xf8f8f2, 0x282a36, 0x343746, 0xa0a6c0, 0x44475a, 0xbd93f9),
        "nord" to p("Nord", true, 0x252934, 0xeceff4, 0x2e3440, 0x3b4252, 0xa3b0c8, 0x4c566a, 0x88c0d0),
        "cyber" to p("Cyberpunk", true, 0x0a0014, 0xfbeaff, 0x14002b, 0x200045, 0xb48be0, 0x3d0a7a, 0xff2bd6),
        "coffee" to p("Coffee", true, 0x14100c, 0xf7ede2, 0x211a14, 0x2f251c, 0xc0a58a, 0x4a3a2b, 0xd49a5a),
        "amoled" to p("AMOLED Black", true, 0x000000, 0xf2f2f2, 0x0c0c0c, 0x181818, 0x8a8a8a, 0x262626, 0x4d9bff),
        "aurora" to p("Aurora", true, 0x07111a, 0xe8fbff, 0x0d1d2b, 0x142b3f, 0x8fb0c4, 0x1f3b52, 0x7cf5c8),
        "haze" to p("Lavender Haze", true, 0x14111f, 0xf6f0ff, 0x1f1a30, 0x2b2442, 0xb3a6d4, 0x40355f, 0xc4a7ff),
        "crimson" to p("Crimson Night", true, 0x12060a, 0xffeef1, 0x20090f, 0x331017, 0xc99aa4, 0x55202c, 0xff3b5c),
        "matcha" to p("Matcha", true, 0x0e130c, 0xf0f7e6, 0x172014, 0x222e1d, 0xa7b896, 0x35472b, 0xa3d86b),
        "gold" to p("Gold Noir", true, 0x0d0c08, 0xfbf3dc, 0x1a180f, 0x272417, 0xb8ad8a, 0x403a22, 0xf5c542),
        "solar" to p("Solarized Dark", true, 0x002b36, 0xeee8d5, 0x073642, 0x0e4553, 0x93a1a1, 0x1a5563, 0x2aa198),
        "tokyo" to p("Tokyo Night", true, 0x1a1b26, 0xc0caf5, 0x24283b, 0x2f3350, 0x7f8ab5, 0x3b4261, 0x7aa2f7),
        "light" to p("Violet Light", false, 0xf4f0ff, 0x18122b, 0xffffff, 0xe9e3f7, 0x6a6182, 0xd5cde8, 0x7c4dff),
        "paper" to p("Paper (light)", false, 0xf6f1e7, 0x2b2417, 0xfffaf0, 0xece4d3, 0x7a6e57, 0xdccfb4, 0xb8651b),
        "mint" to p("Mint (light)", false, 0xeefaf3, 0x10281c, 0xffffff, 0xdff3e7, 0x5b7a69, 0xc3e3d0, 0x12a85a),
        "sky" to p("Sky (light)", false, 0xeef5ff, 0x0f1f3a, 0xffffff, 0xdde9fb, 0x5a6e8f, 0xc4d6f1, 0x2f6fe6),
        "blush" to p("Blush (light)", false, 0xfff1f6, 0x3a1020, 0xffffff, 0xfde0eb, 0x8f5b72, 0xf3c4d6, 0xe0407f),
        "peach" to p("Peach (light)", false, 0xfff4ec, 0x3a1d10, 0xffffff, 0xffe3d1, 0x94644a, 0xf6cfb4, 0xf26a2e),
        "lemon" to p("Lemon (light)", false, 0xfffbe6, 0x2e2a08, 0xffffff, 0xfff2b8, 0x857a2e, 0xefe39a, 0xd4a000),
        "ice" to p("Ice (light)", false, 0xeefbfd, 0x0b2830, 0xffffff, 0xd9f2f6, 0x5a8590, 0xbfe3ea, 0x0aa5c0)
    )

    val accents: Map<String, Color> = linkedMapOf(
        "violet" to Color.Unspecified, "blue" to c(0x4d9bff), "green" to c(0x20c870), "pink" to c(0xff6fae),
        "orange" to c(0xffa02e), "red" to c(0xff5c6c), "teal" to c(0x2dd4bf)
    )

    val accentNames: List<Pair<String, String>> = listOf(
        "violet" to "Theme default", "blue" to "Blue", "green" to "Green", "pink" to "Pink", "orange" to "Orange", "red" to "Red", "teal" to "Teal"
    )

    fun withAccent(p: Pal, key: String): Pal {
        val a = accents[key]
        return if (a == null || a == Color.Unspecified) p else p.copy(ac = a)
    }

    fun get(key: String, systemDark: Boolean): Pal =
        if (key == "system") all[if (systemDark) "dark" else "light"]!! else all[key] ?: all["dark"]!!
}

val LocalPal = staticCompositionLocalOf { Palettes.all["dark"]!! }
