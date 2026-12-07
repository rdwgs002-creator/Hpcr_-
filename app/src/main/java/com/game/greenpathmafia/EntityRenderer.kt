package com.game.greenpathmafia

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RadialGradient
import android.graphics.Shader
import kotlin.math.hypot
import kotlin.math.sin

internal fun GameView.drawTreasureIfVisible(canvas: Canvas, me: PlayerState?) {
    if (!engine.treasureActive || me == null) return
    if (me.role == Role.MAFIA || me.role == Role.SERIAL_KILLER) return
    if (hypot(me.x - engine.treasureX, me.y - engine.treasureY) > 165f) return

    val tx = engine.treasureX
    val ty = engine.treasureY
    val glow = 48f + sin(animTime * 5f) * 8f

    paint.style = Paint.Style.FILL
    paint.shader = RadialGradient(tx, ty, glow, intArrayOf(Color.argb(170, 64, 224, 255), Color.TRANSPARENT), null, Shader.TileMode.CLAMP)
    canvas.drawCircle(tx, ty, glow, paint)
    paint.shader = null

    paint.color = Color.parseColor("#1E88E5")
    canvas.drawRoundRect(tx - 20f, ty - 15f, tx + 20f, ty + 15f, 7f, 7f, paint)
    paint.color = Color.parseColor("#80D8FF")
    canvas.drawRoundRect(tx - 18f, ty - 13f, tx + 18f, ty - 2f, 5f, 5f, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 3f
    paint.color = Color.parseColor("#0D2137")
    canvas.drawRoundRect(tx - 20f, ty - 15f, tx + 20f, ty + 15f, 7f, 7f, paint)

    paint.style = Paint.Style.FILL
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 18f
    paint.color = Color.parseColor("#A7FFEB")
    canvas.drawText("كنز", tx, ty + 32f, paint)
}

internal fun GameView.drawDeadBodies(canvas: Canvas) {
    for (body in engine.deadBodies) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(95, 0, 0, 0)
        canvas.drawOval(body.x - 24f, body.y + 4f, body.x + 24f, body.y + 20f, paint)
        paint.color = body.cloakColor
        canvas.drawRoundRect(body.x - 22f, body.y - 10f, body.x + 22f, body.y + 12f, 12f, 12f, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.parseColor("#121A17")
        canvas.drawRoundRect(body.x - 22f, body.y - 10f, body.x + 22f, body.y + 12f, 12f, 12f, paint)
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#E53935")
        canvas.drawCircle(body.x + 14f, body.y, 6f, paint)
    }
}

internal fun GameView.drawPlayers(canvas: Canvas, me: PlayerState?) {
    for (p in engine.players.values) {
        if (!p.isAlive && (me == null || me.isAlive)) continue
        val bob = if (p.walkCycle > 0f) sin(p.walkCycle) * 3.5f else 0f
        val footSwing = if (p.walkCycle > 0f) sin(p.walkCycle) * 5f else 0f
        val alpha = if (p.isAlive) 255 else 115

        // ظل ناعم
        paint.style = Paint.Style.FILL
        paint.color = Color.argb((95 * alpha) / 255, 0, 0, 0)
        canvas.drawOval(p.x - 20f, p.y + 16f, p.x + 20f, p.y + 29f, paint)

        // أقدام متحركة
        paint.color = Color.parseColor("#1E2421")
        paint.alpha = alpha
        canvas.drawCircle(p.x - 8f, p.y + 20f + footSwing, 5.5f, paint)
        canvas.drawCircle(p.x + 8f, p.y + 20f - footSwing, 5.5f, paint)

        // الرداء مع حدود داكنة
        val cloak = Path().apply {
            moveTo(p.x, p.y - 10f + bob)
            lineTo(p.x - 20f, p.y + 20f + bob)
            lineTo(p.x + 20f, p.y + 20f + bob)
            close()
        }
        paint.color = p.cloakColor
        paint.alpha = alpha
        canvas.drawPath(cloak, paint)
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.parseColor("#121A17")
        paint.alpha = alpha
        canvas.drawPath(cloak, paint)

        // الرأس والقلنسوة
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#F5CBA7")
        paint.alpha = alpha
        canvas.drawCircle(p.x, p.y - 16f + bob, 14f, paint)

        paint.color = p.cloakColor
        paint.alpha = alpha
        canvas.drawArc(p.x - 15f, p.y - 31f + bob, p.x + 15f, p.y - 6f + bob, 180f, 180f, true, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.parseColor("#121A17")
        paint.alpha = alpha
        canvas.drawCircle(p.x, p.y - 16f + bob, 14.5f, paint)

        // العيون
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#161B19")
        paint.alpha = alpha
        val eyeShift = if (p.facingRight) 4f else -4f
        canvas.drawCircle(p.x + eyeShift - 3.5f, p.y - 15f + bob, 2.5f, paint)
        canvas.drawCircle(p.x + eyeShift + 4.5f, p.y - 15f + bob, 2.5f, paint)

        // درع الطبيب
        if (p.isProtectedTonight && me != null && (me.id == p.id || me.role == Role.DOCTOR)) {
            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 3f
            paint.color = Color.parseColor("#26C6DA")
            canvas.drawCircle(p.x, p.y, 32f, paint)
        }

        // الاسم فوق الشخصية بوضوح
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
        canvas.drawText(label, p.x + 1.5f, p.y - 38f + bob, paint)

        paint.color = when {
            isMyLover -> Color.parseColor("#FF80AB")
            isFellowMafia -> Color.parseColor("#FF5252")
            else -> Color.WHITE
        }
        paint.alpha = alpha
        canvas.drawText(label, p.x, p.y - 39f + bob, paint)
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
        val top = owner.y - 88f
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
