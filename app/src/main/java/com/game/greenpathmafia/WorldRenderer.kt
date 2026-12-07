package com.game.greenpathmafia

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import kotlin.math.hypot
import kotlin.math.sin

internal fun GameView.drawGreenpathWorld(canvas: Canvas) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#163628")
    canvas.drawRect(0f, 0f, GameConstants.WORLD_WIDTH, GameConstants.WORLD_HEIGHT, paint)

    paint.color = Color.parseColor("#1D4433")
    for (gx in 120..2280 step 260) {
        for (gy in 120..1680 step 240) canvas.drawCircle(gx.toFloat(), gy.toFloat(), 85f, paint)
    }

    paint.color = Color.parseColor("#2E3D37")
    canvas.drawRect(440f, 820f, 1960f, 920f, paint)
    canvas.drawRect(1150f, 340f, 1250f, 1440f, paint)
    canvas.drawCircle(GameConstants.BELL_X, GameConstants.BELL_Y, 175f, paint)

    paint.color = Color.parseColor("#24332C")
    canvas.drawRect(275f, 235f, 625f, 505f, paint)
    canvas.drawRect(1755f, 235f, 2105f, 505f, paint)
    canvas.drawRect(295f, 1275f, 645f, 1545f, paint)
    canvas.drawRect(1755f, 1275f, 2105f, 1545f, paint)

    for (wall in engine.walls) {
        paint.color = Color.parseColor("#3B4D46")
        canvas.drawRoundRect(wall.left, wall.top, wall.right, wall.bottom, 8f, 8f, paint)
        paint.color = Color.parseColor("#4E7A5B")
        canvas.drawRect(wall.left, wall.top, wall.right, wall.top + 8f, paint)
    }

    val bx = GameConstants.BELL_X; val by = GameConstants.BELL_Y
    paint.color = Color.parseColor("#475C53")
    canvas.drawRoundRect(bx - 56f, by - 78f, bx - 40f, by + 18f, 6f, 6f, paint)
    canvas.drawRoundRect(bx + 40f, by - 78f, bx + 56f, by + 18f, 6f, 6f, paint)
    canvas.drawRoundRect(bx - 64f, by - 88f, bx + 64f, by - 68f, 10f, 10f, paint)
    paint.color = Color.parseColor("#D4AF37")
    canvas.drawCircle(bx, by - 36f, 24f, paint)
    canvas.drawRect(bx - 24f, by - 36f, bx + 24f, by - 14f, paint)

    for (tree in engine.trees) {
        paint.color = Color.parseColor("#0D231A")
        canvas.drawCircle(tree.x, tree.y + 8f, tree.radius, paint)
        paint.color = Color.parseColor("#23573E")
        canvas.drawCircle(tree.x, tree.y - 6f, tree.radius * 0.88f, paint)
        if (tree.hasGlowingMushrooms) {
            val pulse = 0.75f + 0.25f * sin(animTime * 3.5f + tree.x)
            paint.color = Color.argb((110 * pulse).toInt(), 105, 240, 174)
            canvas.drawCircle(tree.x + 18f, tree.y + 26f, 24f, paint)
            paint.color = Color.parseColor("#69F0AE")
            canvas.drawCircle(tree.x + 18f, tree.y + 26f, 7f, paint)
        }
    }
}

internal fun GameView.drawTreasureIfVisible(canvas: Canvas, me: PlayerState?) {
    if (!engine.treasureActive || me == null) return
    if (me.role == Role.MAFIA || me.role == Role.SERIAL_KILLER) return
    if (hypot(me.x - engine.treasureX, me.y - engine.treasureY) > 130f) return
    val glow = 34f + sin(animTime * 6f) * 6f
    paint.style = Paint.Style.FILL
    paint.color = Color.argb(95, 105, 240, 174)
    canvas.drawCircle(engine.treasureX, engine.treasureY, glow, paint)
    paint.color = Color.parseColor("#FFD54F")
    canvas.drawRoundRect(engine.treasureX - 18f, engine.treasureY - 14f, engine.treasureX + 18f, engine.treasureY + 14f, 6f, 6f, paint)
}

internal fun GameView.drawDeadBodies(canvas: Canvas) {
    for (body in engine.deadBodies) {
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(90, 0, 0, 0)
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
        paint.color = Color.argb((80 * alpha) / 255, 0, 0, 0)
        canvas.drawOval(p.x - 20f, p.y + 16f, p.x + 20f, p.y + 28f, paint)

        val cloakPath = Path().apply {
            moveTo(p.x, p.y - 12f + bob); lineTo(p.x - 21f, p.y + 20f + bob); lineTo(p.x + 21f, p.y + 20f + bob); close()
        }
        paint.color = p.cloakColor; paint.alpha = alpha; canvas.drawPath(cloakPath, paint)
        paint.color = Color.parseColor("#F5CBA7"); paint.alpha = alpha; canvas.drawCircle(p.x, p.y - 16f + bob, 14f, paint)
        paint.color = p.cloakColor; paint.alpha = alpha
        canvas.drawArc(p.x - 15f, p.y - 31f + bob, p.x + 15f, p.y - 5f + bob, 180f, 180f, true, paint)

        paint.color = Color.parseColor("#1B1B1B"); paint.alpha = alpha
        val eyeShift = if (p.facingRight) 4f else -4f
        canvas.drawCircle(p.x + eyeShift - 3f, p.y - 15f + bob, 2.3f, paint)
        canvas.drawCircle(p.x + eyeShift + 4f, p.y - 15f + bob, 2.3f, paint)

        if (p.isProtectedTonight && me != null && (me.id == p.id || me.role == Role.DOCTOR)) {
            paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f; paint.color = Color.parseColor("#26C6DA")
            canvas.drawCircle(p.x, p.y, 32f, paint); paint.style = Paint.Style.FILL
        }

        paint.textAlign = Paint.Align.CENTER; paint.textSize = 22f
        val isFellowMafia = me != null && me.role == Role.MAFIA && p.role == Role.MAFIA
        val isMyLover = me != null && me.isLover && me.loverPartnerId == p.id
        val label = buildString {
            if (isMyLover) append("♥ "); append(p.name); if (isFellowMafia && p.id != me?.id) append(" [مافيا]")
        }
        paint.color = when { isMyLover -> Color.parseColor("#FF80AB"); isFellowMafia -> Color.parseColor("#FF5252"); else -> Color.parseColor("#E8F5E9") }
        paint.alpha = alpha; canvas.drawText(label, p.x, p.y - 40f + bob, paint); paint.alpha = 255
    }
}

internal fun GameView.drawTauntBubbles(canvas: Canvas, me: PlayerState?) {
    for (bubble in engine.taunts) {
        if (bubble.ghostOnly && (me == null || me.isAlive)) continue
        val owner = engine.players[bubble.playerId] ?: continue
        if (!owner.isAlive && (me == null || me.isAlive)) continue
        paint.textSize = 23f
        val boxW = paint.measureText(bubble.text) + 34f; val boxH = 44f
        val left = owner.x - boxW / 2f; val top = owner.y - 96f
        paint.style = Paint.Style.FILL; paint.color = Color.parseColor("#E60D261D")
        canvas.drawRoundRect(left, top, left + boxW, top + boxH, 18f, 18f, paint)
        paint.style = Paint.Style.STROKE; paint.strokeWidth = 2.5f; paint.color = Color.parseColor("#69F0AE")
        canvas.drawRoundRect(left, top, left + boxW, top + boxH, 18f, 18f, paint)
        paint.style = Paint.Style.FILL; paint.color = Color.WHITE; paint.textAlign = Paint.Align.CENTER
        canvas.drawText(bubble.text, owner.x, top + 30f, paint)
    }
}
// END_WORLD
