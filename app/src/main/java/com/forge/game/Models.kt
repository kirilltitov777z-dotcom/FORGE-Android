package com.forge.game

import android.graphics.Color

data class Skin(
    val id: String = "",
    val name: String = "",
    val weapon: String = "rifle",
    val rarity: String = "common",
    val series: String = "",
    val value: Int = 1,
    val hue: Int = 200,
    val sat: Int = 40,
    val light: Int = 46
)

data class CaseDef(
    var id: String = "",
    var name: String = "",
    var desc: String = "",
    var price: Int = 300,
    var hue: Int = 180,
    var weights: MutableMap<String, Float> = linkedMapOf(),
    var pool: MutableList<String> = mutableListOf(),
    var custom: Boolean = false
) {
    fun weight(rarity: String): Float = weights[rarity] ?: 0f
}

data class InvItem(var uid: String = "", var skinId: String = "")

object Palette {
    val BG = Color.parseColor("#0d1119")
    val SURFACE = Color.parseColor("#161c28")
    val SURFACE2 = Color.parseColor("#1d2532")
    val LINE = Color.parseColor("#293447")
    val TEXT = Color.parseColor("#edf1f6")
    val MUTED = Color.parseColor("#8e9aab")
    val ACCENT = Color.parseColor("#e0a83f")
    val ACCENT_DARK = Color.parseColor("#a87824")
    val RED = Color.parseColor("#ff6b7f")

    fun rarity(id: String): Int = when (id) {
        "rare" -> Color.parseColor("#4da3ff")
        "epic" -> Color.parseColor("#b06bff")
        "legendary" -> Color.parseColor("#ffb23f")
        "unique" -> Color.parseColor("#ff5470")
        else -> Color.parseColor("#98a3b3")
    }

    fun hsl(h: Int, s: Int, l: Int): Int {
        val hh = (((h % 360) + 360) % 360) / 360f
        val ss = (s.coerceIn(0, 100)) / 100f
        val ll = (l.coerceIn(0, 100)) / 100f
        if (ss <= 0f) return Color.rgb((ll * 255).toInt(), (ll * 255).toInt(), (ll * 255).toInt())
        val q = if (ll < 0.5f) ll * (1f + ss) else ll + ss - ll * ss
        val p = 2f * ll - q
        return Color.rgb((hue(p, q, hh + 1f / 3f) * 255).toInt(),
            (hue(p, q, hh) * 255).toInt(),
            (hue(p, q, hh - 1f / 3f) * 255).toInt())
    }

    private fun hue(p: Float, q: Float, t0: Float): Float {
        var t = t0
        if (t < 0f) t += 1f
        if (t > 1f) t -= 1f
        if (t < 1f / 6f) return p + (q - p) * 6f * t
        if (t < 0.5f) return q
        if (t < 2f / 3f) return p + (q - p) * (2f / 3f - t) * 6f
        return p
    }
}
