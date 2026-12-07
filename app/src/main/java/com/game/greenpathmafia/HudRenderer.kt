package com.game.greenpathmafia

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.hypot

internal fun GameView.drawHudOverlay(canvas: Canvas, screenW: Float, me: PlayerState?, engine: GameEngine) {
    drawTopHud(canvas, screenW, me, engine)
    drawMiniMap(canvas, screenW, me)
    drawControls(canvas, me, engine)
}

private fun GameView.drawTopHud(canvas: Canvas, screenW: Float, me: PlayerState?, engine: GameEngine) {
    val pillW = 310f; val pillH = 64f; val left = (screenW - pillW) / 2f; val top = 22f
    paint.style = Paint.Style.FILL; paint.color = Color.parseColor("#CC0A1F18")
    canvas.drawRoundRect(left, top, left + pillW, top + pillH, 32f, 32f, paint)
    paint.style = Paint.Style.STROKE; paint.strokeWidth = 2.5f
    paint.color = if (engine.phase == GamePhase.NIGHT) Color.parseColor("#7986CB") else Color.parseColor("#81C784")
    canvas.drawRoundRect(left, top, left + pillW, top + pillH, 32f, 32f, paint)
    paint.style = Paint.Style.FILL; paint.color = Color.WHITE; paint.textAlign = Paint.Align.CENTER; paint.textSize = 26f
    val icon = if (engine.phase == GamePhase.NIGHT) "☾" else "☀"
    canvas.drawText("$icon ${engine.phase.titleAr}  |  ${engine.phaseTimer.toInt().coerceAtLeast(0)}s", screenW / 2f, top + 42f, paint)
    drawGlassButton(canvas, btnMuteRect, if (soundEffects.isMuted) "🔇" else "🔊", true, Color.parseColor("#69F0AE"))
    if (me != null) drawGlassButton(canvas, btnRoleCardRect, if (me.isAlive) me.displayRoleAr() else "شبح 👻", true, me.role.badgeColor)
}

private fun GameView.drawMiniMap(canvas: Canvas, screenW: Float, me: PlayerState?) {
    val mapW = 190f; val mapH = 142f; val left = screenW - mapW - 26f; val top = 22f
    paint.style = Paint.Style.FILL; paint.color = Color.parseColor("#CC0A1F18")
    canvas.drawRoundRect(left, top, left + mapW, top + mapH, 16f, 16f, paint)
    paint.style = Paint.Style.STROKE; paint.strokeWidth = 2f; paint.color = Color.parseColor("#4E7A5B")
    canvas.drawRoundRect(left, top, left + mapW, top + mapH, 16f, 16f, paint)
    val sx = mapW / GameConstants.WORLD_WIDTH; val sy = mapH / GameConstants.WORLD_HEIGHT
    paint.style = Paint.Style.FILL; paint.color = Color.parseColor("#FFD54F")
    canvas.drawCircle(left + GameConstants.BELL_X * sx, top + GameConstants.BELL_Y * sy, 5f, paint)
    if (me != null) { paint.color = Color.parseColor("#69F0AE"); canvas.drawCircle(left + me.x * sx, top + me.y * sy, 6f, paint) }
}

private fun GameView.drawControls(canvas: Canvas, me: PlayerState?, engine: GameEngine) {
    paint.style = Paint.Style.FILL; paint.color = Color.parseColor("#660E2920")
    canvas.drawCircle(joyBaseX, joyBaseY, joyMaxRadius, paint)
    paint.style = Paint.Style.STROKE; paint.strokeWidth = 3f; paint.color = Color.parseColor("#8869F0AE")
    canvas.drawCircle(joyBaseX, joyBaseY, joyMaxRadius, paint)
    paint.style = Paint.Style.FILL; paint.color = Color.parseColor("#CC69F0AE")
    canvas.drawCircle(joyKnobX, joyKnobY, 38f, paint)

    drawGlassButton(canvas, btnTauntToggleRect, "💬", true, Color.parseColor("#69F0AE"))
    if (tauntMenuOpen) for ((rect, text) in tauntOptionRects) drawGlassButton(canvas, rect, text, true, Color.parseColor("#A5D6A7"))
    if (me == null || !me.isAlive) return

    val nearBody = engine.deadBodies.any { hypot(it.x - me.x, it.y - me.y) <= 155f }
    val nearBell = engine.phase == GamePhase.DAY && engine.bellCooldown <= 0f && hypot(me.x - GameConstants.BELL_X, me.y - GameConstants.BELL_Y) <= 155f
    drawGlassButton(canvas, btnReportRect, if (nearBody) "إبلاغ!" else "جرس", nearBody || nearBell, Color.parseColor("#FFB300"))

    val canTakeTreasure = engine.treasureActive && me.role != Role.MAFIA && me.role != Role.SERIAL_KILLER && hypot(me.x - engine.treasureX, me.y - engine.treasureY) <= 115f
    if (canTakeTreasure) drawGlassButton(canvas, btnTreasureRect, "💎 كنز", true, Color.parseColor("#00E676"))

    if (me.role != Role.VILLAGER) {
        val range = if (me.role == Role.SNIPER) 260f else 145f
        val hasTarget = engine.findNearestLivingTarget(me, range, excludeMafia = (me.role == Role.MAFIA)) != null
        val ready = engine.phase == GamePhase.NIGHT && me.abilityCooldown <= 0f && hasTarget && !(me.role == Role.SNIPER && me.sniperAmmo <= 0)
        val label = when {
            me.abilityCooldown > 0f && me.abilityCooldown < 100f -> "${me.abilityCooldown.toInt()}s"
            me.role == Role.MAFIA || me.role == Role.SERIAL_KILLER -> "قتل"
            me.role == Role.DOCTOR -> "حماية"
            me.role == Role.DETECTIVE -> "فحص"
            me.role == Role.SNIPER -> if (me.sniperAmmo > 0) "قنص" else "نفدت"
            else -> ""
        }
        drawGlassButton(canvas, btnAbilityRect, label, ready, me.role.badgeColor)
    }
}

private fun GameView.drawGlassButton(canvas: Canvas, rect: RectF, label: String, active: Boolean, accentColor: Int) {
    paint.style = Paint.Style.FILL
    paint.color = if (active) Color.parseColor("#CC102B22") else Color.parseColor("#660A1813")
    canvas.drawRoundRect(rect, 28f, 28f, paint)
    paint.style = Paint.Style.STROKE; paint.strokeWidth = if (active) 3.5f else 1.5f
    paint.color = if (active) accentColor else Color.parseColor("#4478909C")
    canvas.drawRoundRect(rect, 28f, 28f, paint)
    paint.style = Paint.Style.FILL; paint.color = if (active) Color.WHITE else Color.parseColor("#77B0BEC5")
    paint.textAlign = Paint.Align.CENTER; paint.textSize = 24f
    canvas.drawText(label, rect.centerX(), rect.centerY() + 9f, paint)
}
// END_HUD
