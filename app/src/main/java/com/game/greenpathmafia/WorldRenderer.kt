package com.game.greenpathmafia

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader

private var cachedGrassBitmap: Bitmap? = null
private var cachedGrassShader: BitmapShader? = null
private var cachedStoneBitmap: Bitmap? = null
private var cachedStoneShader: BitmapShader? = null
private val sharedTileMatrix = Matrix()

private fun getGrassShader(bmp: Bitmap): BitmapShader {
    if (cachedGrassBitmap !== bmp || cachedGrassShader == null) {
        cachedGrassBitmap = bmp
        cachedGrassShader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            sharedTileMatrix.setScale(0.45f, 0.45f)
            setLocalMatrix(sharedTileMatrix)
        }
    }
    return cachedGrassShader!!
}

private fun getStoneShader(bmp: Bitmap): BitmapShader {
    if (cachedStoneBitmap !== bmp || cachedStoneShader == null) {
        cachedStoneBitmap = bmp
        cachedStoneShader = BitmapShader(bmp, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT).apply {
            sharedTileMatrix.setScale(0.22f, 0.22f)
            setLocalMatrix(sharedTileMatrix)
        }
    }
    return cachedStoneShader!!
}

internal fun GameView.drawGreenpathWorld(canvas: Canvas) {
    val gb = sprites.grass
    if (gb != null) {
        paint.style = Paint.Style.FILL
        paint.shader = getGrassShader(gb)
        canvas.drawRect(0f, 0f, GameConstants.WORLD_WIDTH, GameConstants.WORLD_HEIGHT, paint)
        paint.shader = null
    } else {
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#234E31")
        canvas.drawRect(0f, 0f, GameConstants.WORLD_WIDTH, GameConstants.WORLD_HEIGHT, paint)
    }

    drawStonePath(canvas, 380f, 845f, 2020f, 915f)
    drawStonePath(canvas, 1165f, 320f, 1235f, 1460f)
    drawStonePath(canvas, 425f, 515f, 485f, 850f)
    drawStonePath(canvas, 1905f, 515f, 1965f, 850f)
    drawStonePath(canvas, 445f, 910f, 505f, 1270f)
    drawStonePath(canvas, 1905f, 910f, 1965f, 1270f)

    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#2A3630")
    canvas.drawCircle(GameConstants.BELL_X, GameConstants.BELL_Y, 104f, paint)

    val sb = sprites.stone
    if (sb != null) {
        paint.shader = getStoneShader(sb)
        canvas.drawCircle(GameConstants.BELL_X, GameConstants.BELL_Y, 98f, paint)
        paint.shader = null
    } else {
        paint.color = Color.parseColor("#757B6F")
        canvas.drawCircle(GameConstants.BELL_X, GameConstants.BELL_Y, 98f, paint)
    }

    drawGardenPatch(canvas, 680f, 1340f, 830f, 1450f)
    drawGardenPatch(canvas, 1560f, 1340f, 1710f, 1450f)
    drawWoodenFence(canvas, 680f, 505f, 850f)
    drawWoodenFence(canvas, 1550f, 505f, 1720f)

    drawCottageSprite(canvas, 260f, 220f, 640f, 520f)
    drawCottageSprite(canvas, 1740f, 220f, 2120f, 520f)
    drawCottageSprite(canvas, 280f, 1260f, 660f, 1560f)
    drawCottageSprite(canvas, 1740f, 1260f, 2120f, 1560f)

    drawStoneRuins(canvas, 920f, 320f, 1080f, 360f)
    drawStoneRuins(canvas, 1320f, 320f, 1480f, 360f)
    drawStoneRuins(canvas, 880f, 1380f, 1060f, 1420f)
    drawStoneRuins(canvas, 1340f, 1380f, 1520f, 1420f)

    drawBellSprite(canvas)

    for (tree in engine.trees) {
        val tb = sprites.tree
        if (tb != null) {
            val s = tree.radius * 2.55f
            canvas.drawBitmap(tb, null, RectF(tree.x - s, tree.y - s * 1.15f, tree.x + s, tree.y + s * 0.85f), spritePaint)
        } else {
            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#2B6242")
            canvas.drawCircle(tree.x, tree.y, tree.radius, paint)
        }
    }
}

private fun GameView.drawCottageSprite(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
    val cb = sprites.cottage
    if (cb != null) {
        canvas.drawBitmap(cb, null, RectF(l - 28f, t - 65f, r + 28f, b + 24f), spritePaint)
    } else {
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#5B665E")
        canvas.drawRoundRect(l, t, r, b, 14f, 14f, paint)
    }
}

private fun GameView.drawBellSprite(canvas: Canvas) {
    val bx = GameConstants.BELL_X
    val by = GameConstants.BELL_Y
    val bb = sprites.bell
    if (bb != null) {
        canvas.drawBitmap(bb, null, RectF(bx - 88f, by - 142f, bx + 88f, by + 36f), spritePaint)
    } else {
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#E6B84C")
        canvas.drawCircle(bx, by - 36f, 24f, paint)
    }
}

private fun GameView.drawStonePath(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#222B26")
    canvas.drawRoundRect(l - 4f, t - 4f, r + 4f, b + 4f, 14f, 14f, paint)
    val sb = sprites.stone
    if (sb != null) {
        paint.shader = getStoneShader(sb)
        canvas.drawRoundRect(l, t, r, b, 12f, 12f, paint)
        paint.shader = null
    } else {
        paint.color = Color.parseColor("#6B7267")
        canvas.drawRoundRect(l, t, r, b, 12f, 12f, paint)
    }
}

private fun GameView.drawStoneRuins(canvas: Canvas, l: Float, t: Float, r: Float, b: Float) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#546059")
    canvas.drawRoundRect(l, t, r, b, 8f, 8f, paint)
    paint.color = Color.parseColor("#3E7E43")
    canvas.drawRoundRect(l, t - 4f, r, t + 12f, 6f, 6f, paint)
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
// END_WORLD
