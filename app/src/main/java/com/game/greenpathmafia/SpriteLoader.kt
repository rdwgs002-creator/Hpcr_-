package com.game.greenpathmafia

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color

class SpriteLoader(context: Context) {
    val cottage: Bitmap? = loadTransparent(context, "sprite_cottage")
    val bell: Bitmap? = loadTransparent(context, "sprite_bell")
    val tree: Bitmap? = loadTransparent(context, "sprite_tree")
    val chest: Bitmap? = loadTransparent(context, "sprite_chest")
    val player: Bitmap? = loadTransparent(context, "sprite_player")
    val grass: Bitmap? = loadPattern(context, "tile_grass", 4)
    val stone: Bitmap? = loadPattern(context, "tile_stone", 4)

    private fun loadPattern(context: Context, resName: String, sample: Int): Bitmap? {
        val id = context.resources.getIdentifier(resName, "drawable", context.packageName)
        if (id == 0) return null
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        return BitmapFactory.decodeResource(context.resources, id, opts)
    }

    private fun loadTransparent(context: Context, resName: String): Bitmap? {
        val id = context.resources.getIdentifier(resName, "drawable", context.packageName)
        if (id == 0) return null
        val opts = BitmapFactory.Options().apply { inSampleSize = 2 }
        val src = BitmapFactory.decodeResource(context.resources, id, opts) ?: return null
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)
        src.recycle()

        val visited = BooleanArray(w * h)
        val queue = IntArray(w * h)
        var head = 0
        var tail = 0

        fun isPureWhite(c: Int): Boolean =
            Color.red(c) > 232 && Color.green(c) > 232 && Color.blue(c) > 232

        fun isEdgeWhite(c: Int): Boolean =
            Color.red(c) > 205 && Color.green(c) > 205 && Color.blue(c) > 205

        fun trySeed(idx: Int) {
            if (!visited[idx] && isPureWhite(pixels[idx])) {
                visited[idx] = true
                queue[tail++] = idx
            }
        }

        for (x in 0 until w) {
            trySeed(x)
            trySeed((h - 1) * w + x)
        }
        for (y in 0 until h) {
            trySeed(y * w)
            trySeed(y * w + (w - 1))
        }

        while (head < tail) {
            val idx = queue[head++]
            pixels[idx] = Color.TRANSPARENT
            val x = idx % w
            val y = idx / w
            val neighbors = intArrayOf(
                if (x > 0) idx - 1 else -1,
                if (x + 1 < w) idx + 1 else -1,
                if (y > 0) idx - w else -1,
                if (y + 1 < h) idx + w else -1
            )
            for (n in neighbors) {
                if (n >= 0 && !visited[n]) {
                    val c = pixels[n]
                    if (isPureWhite(c)) {
                        visited[n] = true
                        queue[tail++] = n
                    } else if (isEdgeWhite(c)) {
                        visited[n] = true
                        val lum = (Color.red(c) + Color.green(c) + Color.blue(c)) / 3
                        val a = ((255 - lum) * 4).coerceIn(0, 255)
                        pixels[n] = Color.argb(a, Color.red(c), Color.green(c), Color.blue(c))
                    }
                }
            }
        }

        val out = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        out.setPixels(pixels, 0, w, 0, 0, w, h)
        return out
    }
}
// END_SPRITES
