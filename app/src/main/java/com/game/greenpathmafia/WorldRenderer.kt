package com.game.greenpathmafia

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.sin

internal fun GameView.drawGreenpathWorld(canvas: Canvas) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#234E31")
    canvas.drawRect(0f, 0f, GameConstants.WORLD_WIDTH, GameConstants.WORLD_HEIGHT, paint)

    // بقع عشب مضيئة ناعمة
    val lightSpots = listOf(
        floatArrayOf(1200f, 880f, 380f), floatArrayOf(460f, 560f, 260f),
        floatArrayOf(1920f, 560f, 260f), floatArrayOf(470f, 1210f, 260f),
        floatArrayOf(1920f, 1210f, 260f), floatArrayOf(1200f, 430f, 240f),
        floatArrayOf(1200f, 1340f, 240f)
    )
    for (s in lightSpots) {
        paint.shader = RadialGradient(s[0], s[1], s[2], intArrayOf(Color.parseColor("#589E52"), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
        canvas.drawCircle(s[0], s[1], s[2], paint)
    }
    paint.shader = null

    // طرق حجرية مرصوفة
    drawStonePath(canvas, 380f, 830f, 2020f, 920f)
    drawStonePath(canvas, 1155f, 320f, 1245f, 1460f)
    drawStonePath(canvas, 420f, 515f, 490f, 840f)
    drawStonePath(canvas, 1900f, 515f, 1970f, 840f)
    drawStonePath(canvas, 440f, 910f, 510f, 1270f)
    drawStonePath(canvas, 1900f, 910f, 1970f, 1270f)

    // ساحة الجرس المركزية
    paint.color = Color.parseColor("#2A3630")
    canvas.drawCircle(GameConstants.BELL_X, GameConstants.BELL_Y, 168f, paint)
    paint.color = Color.parseColor("#757B6F")
    canvas.drawCircle(GameConstants.BELL_X, GameConstants.BELL_Y, 160f, paint)
    paint.color = Color.parseColor("#8A9083")
    canvas.drawCircle(GameConstants.BELL_X, GameConstants.BELL_Y, 122f, paint)

    // أحواض زراعية وأسوار خشبية
    drawGardenPatch(canvas, 680f, 1340f, 830f, 1450f)
    drawGardenPatch(canvas, 1560f, 1340f, 1710f, 1450f)
    drawWoodenFence(canvas, 680f, 505f, 850f)
    drawWoodenFence(canvas, 1550f, 505f, 1720f)

    // البيوت الحجرية الأربعة المغطاة بالطحالب
    drawMossCottage(canvas, 260f, 220f, 640f, 520f, doorAtBottom = true)
    drawMossCottage(canvas, 1740f, 220f, 2120f, 520f, doorAtBottom = true)
    drawMossCottage(canvas, 280f, 1260f, 660f, 1560f, doorAtBottom = false)
    drawMossCottage(canvas, 1740f, 1260f, 2120f, 1560f, doorAtBottom = false)

    // جدران أثرية منخفضة
    drawStoneRuins(canvas, 920f, 320f, 1080f, 360f)
    drawStoneRuins(canvas, 1320f, 320f, 1480f, 360f)
    drawStoneRuins(canvas, 880f, 1380f, 1060f, 1420f)
    drawStoneRuins(canvas, 1340f, 1380f, 1520f, 1420f)

    drawBellArchway(canvas)

    // الأشجار والفطر المتوهج
    for (tree in engine.trees) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(95, 8, 20, 15)
        canvas.drawOval(tree.x - tree.radius, tree.y + tree.radius * 0.45f, tree.x + tree.radius, tree.y + tree.radius * 1.05f, paint)

        paint.color = Color.parseColor("#4E3B2C")
        canvas.drawRoundRect(tree.x - 11f, tree.y, tree.x + 11f, tree.y + tree.radius * 0.8f, 6f, 6f, paint)

        paint.color = Color.parseColor("#183A28")
        canvas.drawCircle(tree.x, tree.y - 4f, tree.radius * 0.92f, paint)
        paint.color = Color.parseColor("#2B6242")
        canvas.drawCircle(tree.x - 6f, tree.y - 12f, tree.radius * 0.74f, paint)
        paint.color = Color.parseColor("#428A57")
        canvas.drawCircle(tree.x - 10f, tree.y - 18f, tree.radius * 0.45f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.parseColor("#10241A")
        canvas.drawCircle(tree.x, tree.y - 4f, tree.radius * 0.92f, paint)
        paint.style = Paint.Style.FILL

        if (tree.hasGlowingMushrooms) {
            val pulse = 0.75f + 0.25f * sin(animTime * 3.5f + tree.x)
            paint.color = Color.argb((125 * pulse).toInt(), 64, 224, 208)
            canvas.drawCircle(tree.x + 18f, tree.y + 24f, 24f, paint)
            paint.color = Color.parseColor("#76FFEA")
            canvas.drawCircle(tree.x + 18f, tree.y + 24f, 6.5f, paint)
            canvas.drawCircle(tree.x + 8f, tree.y + 30f, 4.5f, paint)
        }
    }
}

private fun GameView.drawStonePath(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#2F3B34")
    canvas.drawRoundRect(l - 4f, t - 4f, r + 4f, b + 4f, 14f, 14f, paint)
    paint.color = Color.parseColor("#6B7267")
    canvas.drawRoundRect(l, t, r, b, 12f, 12f, paint)

    paint.color = Color.parseColor("#82897D")
    var x = l + 16f
    while (x < r - 18f) {
        var y = t + 16f
        while (y < b - 18f) {
            canvas.drawRoundRect(x - 10f, y - 7f, x + 10f, y + 7f, 5f, 5f, paint)
            y += 32f
        }
        x += 34f
    }
}

private fun GameView.drawMossCottage(canvas: Canvas, l: Float, t: Float, r: Float, b: Float, doorAtBottom: Boolean) {
    paint.style = Paint.Style.FILL
    paint.color = Color.argb(95, 10, 22, 16)
    canvas.drawRoundRect(l + 8f, t + 12f, r + 10f, b + 14f, 18f, 18f, paint)

    // أرضية الكوخ
    paint.color = Color.parseColor("#35423B")
    canvas.drawRoundRect(l, t, r, b, 14f, 14f, paint)

    // جدران حجرية
    paint.color = Color.parseColor("#5B665E")
    canvas.drawRect(l, t, r, t + 35f, paint)
    canvas.drawRect(l, t, l + 35f, b, paint)
    canvas.drawRect(r - 35f, t, r, b, paint)
    if (doorAtBottom) {
        canvas.drawRect(l, b - 35f, l + 145f, b, paint)
        canvas.drawRect(r - 145f, b - 35f, r, b, paint)
    } else {
        canvas.drawRect(l, t, l + 145f, t + 35f, paint)
        canvas.drawRect(r - 145f, t, r, t + 35f, paint)
        canvas.drawRect(l, b - 35f, r, b, paint)
    }

    // سقف عشبي/طحلبي فوق الجدار العلوي ونوافذ دافئة
    paint.color = Color.parseColor("#38763D")
    canvas.drawRoundRect(l - 6f, t - 12f, r + 6f, t + 24f, 14f, 14f, paint)
    paint.color = Color.parseColor("#FFD54F")
    canvas.drawRoundRect(l + 65f, t + 8f, l + 105f, t + 28f, 6f, 6f, paint)
    canvas.drawRoundRect(r - 105f, t + 8f, r - 65f, t + 28f, 6f, 6f, paint)

    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 3.5f
    paint.color = Color.parseColor("#131D18")
    canvas.drawRoundRect(l, t, r, b, 14f, 14f, paint)
    paint.style = Paint.Style.FILL
}

private fun GameView.drawStoneRuins(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#546059")
    canvas.drawRoundRect(l, t, r, b, 8f, 8f, paint)
    paint.color = Color.parseColor("#3E7E43")
    canvas.drawRoundRect(l, t - 4f, r, t + 12f, 6f, 6f, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 3f
    paint.color = Color.parseColor("#131D18")
    canvas.drawRoundRect(l, t, r, b, 8f, 8f, paint)
    paint.style = Paint.Style.FILL
}

private fun GameView.drawGardenPatch(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#4A3728")
    canvas.drawRoundRect(l, t, r, b, 10f, 10f, paint)
    paint.color = Color.parseColor("#4CAF50")
    var x = l + 24f
    while (x < r - 18f) {
        canvas.drawCircle(x, t + 28f, 9f, paint)
        canvas.drawCircle(x, b - 28f, 9f, paint)
        x += 34f
    }
}

private fun GameView.drawWoodenFence(canvas: Canvas, startX: Float, y: Float, endX: Float) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#5D4037")
    canvas.drawRect(startX, y - 14f, endX, y - 8f, paint)
    var x = startX
    while (x <= endX) {
        canvas.drawRoundRect(x - 5f, y - 24f, x + 5f, y + 6f, 3f, 3f, paint)
        x += 28f
    }
}

private fun GameView.drawBellArchway(canvas: Canvas) {
    val bx = GameConstants.BELL_X
    val by = GameConstants.BELL_Y
    val arch = Path().apply {
        moveTo(bx - 52f, by + 18f)
        lineTo(bx - 52f, by - 58f)
        quadTo(bx, by - 118f, bx + 52f, by - 58f)
        lineTo(bx + 52f, by + 18f)
        lineTo(bx + 34f, by + 18f)
        lineTo(bx + 34f, by - 52f)
        quadTo(bx, by - 92f, bx - 34f, by - 52f)
        lineTo(bx - 34f, by + 18f)
        close()
    }
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#5E6962")
    canvas.drawPath(arch, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 3.5f
    paint.color = Color.parseColor("#141E19")
    canvas.drawPath(arch, paint)

    // الجرس الذهبي
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#E6B84C")
    canvas.drawCircle(bx, by - 42f, 20f, paint)
    canvas.drawRect(bx - 20f, by - 42f, bx + 20f, by - 22f, paint)
    paint.color = Color.parseColor("#8D6E23")
    canvas.drawCircle(bx, by - 20f, 6f, paint)
}
// END_WORLD
