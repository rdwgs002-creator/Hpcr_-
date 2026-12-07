package com.game.greenpathmafia

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LightingColorFilter
import android.graphics.Paint
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import kotlin.math.hypot
import kotlin.math.sin

internal fun GameView.drawTreasureIfVisible(canvas: Canvas, me: PlayerState?) {
    if (!engine.treasureActive || me == null) return
    if (me.role == Role.MAFIA || me.role == Role.SERIAL_KILLER) return
    if (hypot(me.x - engine.treasureX, me.y - engine.treasureY) > 165f) return

    val tx = engine.treasureX
    val ty = engine.treasureY
    val glow = 54f + sin(animTime * 5f) * 8f

    paint.style = Paint.Style.FILL
    paint.shader = RadialGradient(tx, ty, glow, intArrayOf(Color.argb(175, 64, 224, 255), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
    canvas.drawCircle(tx, ty, glow, paint)
    paint.shader = null

    val cb = sprites.chest
    if (cb != null) {
        canvas.drawBitmap(cb, null, RectF(tx - 36f, ty - 36f, tx + 36f, ty + 36f), spritePaint)
    } else {
        paint.color = Color.parseColor("#29B6F6")
        canvas.drawRoundRect(tx - 20f, ty - 15f, tx + 20f, ty + 15f, 7f, 7f, paint)
    }

    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 18f
    paint.color = Color.parseColor("#A7FFEB")
    canvas.drawText("كنز", tx, ty + 42f, paint)
}

internal fun GameView.drawDeadBodies(canvas: Canvas) {
    for (body in engine.deadBodies) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(95, 0, 0, 0)
        canvas.drawOval(body.x - 24f, body.y + 4f, body.x + 24f, body.y + 20f, paint)
        paint.color = body.cloakColor
        canvas.drawRoundRect(body.x - 22f, body.y - 10f, body.x + 22f, body.y + 12f, 12f, 12f, paint)
        paint.color = Color.parseColor("#E53935")
        canvas.drawCircle(body.x + 14f, body.y, 6f, paint)
    }
}

internal fun GameView.drawPlayers(canvas: Canvas, me: PlayerState?) {
    for (p in engine.players.values) {
        if (!p.isAlive && (me == null || me.isAlive)) continue
        val bob = if (p.walkCycle > 0f) sin(p.walkCycle) * 4f else 0f
        val alpha = if (p.isAlive) 255 else 115

        paint.style = Paint.Style.FILL
        paint.color = Color.argb((85 * alpha) / 255, 0, 0, 0)
        canvas.drawOval(p.x - 22f, p.y + 18f, p.x + 22f, p.y + 31f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = p.cloakColor
        paint.alpha = alpha
        canvas.drawOval(p.x - 21f, p.y + 18f, p.x + 21f, p.y + 30f, paint)

        val pb = sprites.player
        if (pb != null) {
            val tr = (Color.red(p.cloakColor) + 280) / 2
            val tg = (Color.green(p.cloakColor) + 280) / 2
            val tb = (Color.blue(p.cloakColor) + 280) / 2
            spritePaint.colorFilter = LightingColorFilter(Color.rgb(tr.coerceAtMost(255), tg.coerceAtMost(255), tb.coerceAtMost(255)), 0)
            spritePaint.alpha = alpha

            canvas.save()
            if (!p.facingRight) canvas.scale(-1f, 1f, p.x, p.y)
            canvas.drawBitmap(pb, null, RectF(p.x - 42f, p.y - 52f + bob, p.x + 42f, p.y + 34f + bob), spritePaint)
            canvas.restore()

            spritePaint.colorFilter = null
            spritePaint.alpha = 255
        } else {
            paint.style = Paint.Style.FILL
            paint.color = p.cloakColor
            canvas.drawCircle(p.x, p.y, 20f, paint)
        }

        if (p.isProtectedTonight && me != null && (me.id == p.id || me.role == Role.DOCTOR)) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = Color.parseColor("#26C6DA")
            canvas.drawCircle(p.x, p.y - 8f, 36f, paint)
        }

        paint.style = Paint.Style.FILL
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 19f
        val isFellowMafia = me != null && me.role == Role.MAFIA && p.role == Role.MAFIA
        val isMyLover = me != null && me.isLover && me.loverPartnerId == p.id
        val label = buildString {
            if (isMyLover) append("♥ ")
            append(p.name)
            if (isFellowMafia && p.id != me?.id) append(" [مافيا]")
        }
        paint.color = Color.parseColor("#101815")
        paint.alpha = alpha
        canvas.drawText(label, p.x + 1.5f, p.y - 52f + bob, paint)

        paint.color = when {
            isMyLover -> Color.parseColor("#FF80AB")
            isFellowMafia -> Color.parseColor("#FF5252")
            else -> Color.WHITE
        }
        paint.alpha = alpha
        canvas.drawText(label, p.x, p.y - 53f + bob, paint)
        paint.alpha = 255
    }
}

internal fun GameView.drawTauntBubbles(canvas: Canvas, me: PlayerState?) {
    for (bubble in engine.taunts) {
        if (bubble.ghostOnly && (me == null || me.isAlive)) continue
        val owner = engine.players[bubble.playerId] ?: continue
        if (!owner.isAlive && (me == null || me.isAlive)) continue
        paint.textSize = 19f
        val boxW = paint.measureText(bubble.text) + 28f
        val boxH = 36f
        val left = owner.x - boxW / 2f
        val top = owner.y - 102f
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#E60D261D")
        canvas.drawRoundRect(left, top, left + boxW, top + boxH, 14f, 14f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.parseColor("#69F0AE")
        canvas.drawRoundRect(left, top, left + boxW, top + boxH, 14f, 14f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText(bubble.text, owner.x, top + 24f, paint)
    }
}
// END_ENTITIES
