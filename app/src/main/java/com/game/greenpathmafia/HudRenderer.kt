package com.game.greenpathmafia

import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import kotlin.math.hypot
import kotlin.math.min

internal fun GameView.drawHudOverlay(canvas: Canvas, screenW: Float, screenH: Float, me: PlayerState?, engine: GameEngine) {
    val u = min(screenW, screenH) / 420f
    drawTopBanner(canvas, screenW, u, me, engine)
    drawParchmentMiniMap(canvas, screenW, u, me, engine)
    drawDpadJoystick(canvas, u)
    drawActionCluster(canvas, u, me, engine)
}

private fun GameView.drawTopBanner(canvas: Canvas, screenW: Float, u: Float, me: PlayerState?, engine: GameEngine) {
    val bw = 138f * u
    val bh = 30f * u
    val left = (screenW - bw) / 2f
    val top = 12f * u

    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#E6162226")
    canvas.drawRoundRect(left, top, left + bw, top + bh, 12f * u, 12f * u, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 2f * u
    paint.color = Color.parseColor("#7D8A82")
    canvas.drawRoundRect(left, top, left + bw, top + bh, 12f * u, 12f * u, paint)

    paint.style = Paint.Style.FILL
    paint.color = Color.WHITE
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 15f * u
    val icon = if (engine.phase == GamePhase.NIGHT) "☾" else "☀"
    canvas.drawText("${engine.phase.titleAr} $icon", screenW / 2f, top + 20f * u, paint)

    // كبسولة المؤقت أسفل العنوان
    val tw = 74f * u
    val th = 18f * u
    val tTop = top + bh + 3f * u
    paint.color = Color.parseColor("#CC101A1D")
    canvas.drawRoundRect(screenW / 2f - tw / 2f, tTop, screenW / 2f + tw / 2f, tTop + th, 8f * u, 8f * u, paint)
    paint.textSize = 11f * u
    paint.color = Color.parseColor("#CFD8DC")
    canvas.drawText("${engine.phaseTimer.toInt().coerceAtLeast(0)}s", screenW / 2f, tTop + 13f * u, paint)

    // زر الصوت وبطاقة الدور
    drawRoundStoneButton(canvas, btnMuteRect, if (soundEffects.isMuted) "🔇" else "⚙", "", true, Color.parseColor("#90A4AE"), u)
    if (me != null) {
        val roleTitle = if (me.isAlive) me.displayRoleAr() else "شبح 👻"
        drawPillTag(canvas, btnRoleCardRect, roleTitle, me.role.badgeColor, u)
    }
}

private fun GameView.drawParchmentMiniMap(canvas: Canvas, screenW: Float, u: Float, me: PlayerState?, engine: GameEngine) {
    val mapW = 92f * u
    val mapH = 74f * u
    val left = screenW - mapW - 14f * u
    val top = 12f * u

    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#E8DEC3")
    canvas.drawRoundRect(left, top, left + mapW, top + mapH, 10f * u, 10f * u, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 2.5f * u
    paint.color = Color.parseColor("#4E4333")
    canvas.drawRoundRect(left, top, left + mapW, top + mapH, 10f * u, 10f * u, paint)

    val sx = mapW / GameConstants.WORLD_WIDTH
    val sy = mapH / GameConstants.WORLD_HEIGHT
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#B8A98A")
    canvas.drawRect(left + 440f * sx, top + 830f * sy, left + 1960f * sx, top + 910f * sy, paint)
    canvas.drawRect(left + 1160f * sx, top + 340f * sy, left + 1240f * sx, top + 1440f * sy, paint)

    paint.color = Color.parseColor("#D4AF37")
    canvas.drawCircle(left + GameConstants.BELL_X * sx, top + GameConstants.BELL_Y * sy, 3.5f * u, paint)
    if (me != null) {
        paint.color = Color.parseColor("#1B5E20")
        canvas.drawCircle(left + me.x * sx, top + me.y * sy, 4f * u, paint)
    }

    // شريط الهدف أسفل الخريطة
    val ribTop = top + mapH + 6f * u
    val ribH = 22f * u
    val ribLeft = left - 18f * u
    val ribRight = left + mapW
    paint.color = Color.parseColor("#E6182226")
    canvas.drawRoundRect(ribLeft, ribTop, ribRight, ribTop + ribH, 8f * u, 8f * u, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 1.5f * u
    paint.color = Color.parseColor("#607D8B")
    canvas.drawRoundRect(ribLeft, ribTop, ribRight, ribTop + ribH, 8f * u, 8f * u, paint)

    paint.style = Paint.Style.FILL
    paint.color = Color.WHITE
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 10.5f * u
    val hint = if (engine.phase == GamePhase.NIGHT) "الليل: استخدم مهارتك بحذر" else "ابحث عن الكنز المفقود"
    canvas.drawText(hint, (ribLeft + ribRight) / 2f, ribTop + 15f * u, paint)
}

private fun GameView.drawDpadJoystick(canvas: Canvas, u: Float) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#771D2629")
    canvas.drawCircle(joyBaseX, joyBaseY, joyMaxRadius, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 2.5f * u
    paint.color = Color.parseColor("#AA90A4AE")
    canvas.drawCircle(joyBaseX, joyBaseY, joyMaxRadius, paint)

    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#99CFD8DC")
    val d = joyMaxRadius * 0.65f
    canvas.drawCircle(joyBaseX, joyBaseY - d, 4f * u, paint)
    canvas.drawCircle(joyBaseX, joyBaseY + d, 4f * u, paint)
    canvas.drawCircle(joyBaseX - d, joyBaseY, 4f * u, paint)
    canvas.drawCircle(joyBaseX + d, joyBaseY, 4f * u, paint)

    paint.color = Color.parseColor("#E6ECEFF1")
    canvas.drawCircle(joyKnobX, joyKnobY, 18f * u, paint)
}

private fun GameView.drawActionCluster(canvas: Canvas, u: Float, me: PlayerState?, engine: GameEngine) {
    drawRoundStoneButton(canvas, btnTauntToggleRect, "💬", "همس", true, Color.parseColor("#80CBC4"), u)
    if (tauntMenuOpen) {
        for ((rect, text) in tauntOptionRects) drawPillTag(canvas, rect, text, Color.parseColor("#A5D6A7"), u)
    }
    if (me == null || !me.isAlive) return

    val nearBody = engine.deadBodies.any { hypot(it.x - me.x, it.y - me.y) <= 155f }
    val nearBell = engine.phase == GamePhase.DAY && engine.bellCooldown <= 0f && hypot(me.x - GameConstants.BELL_X, me.y - GameConstants.BELL_Y) <= 155f
    drawRoundStoneButton(canvas, btnReportRect, if (nearBody) "📢" else "🔔", if (nearBody) "إبلاغ" else "جرس", nearBody || nearBell, Color.parseColor("#FFB300"), u)

    val canTreasure = engine.treasureActive && me.role != Role.MAFIA && me.role != Role.SERIAL_KILLER && hypot(me.x - engine.treasureX, me.y - engine.treasureY) <= 125f
    drawRoundStoneButton(canvas, btnTreasureRect, "💎", "الكنز", canTreasure, Color.parseColor("#29B6F6"), u)

    val range = if (me.role == Role.SNIPER) 260f else 145f
    val hasTarget = me.role != Role.VILLAGER && engine.findNearestLivingTarget(me, range, excludeMafia = (me.role == Role.MAFIA)) != null
    val abilityReady = me.role != Role.VILLAGER && engine.phase == GamePhase.NIGHT && me.abilityCooldown <= 0f && hasTarget && !(me.role == Role.SNIPER && me.sniperAmmo <= 0)
    val useActive = canTreasure || abilityReady
    val useLabel = when {
        canTreasure -> "فتح"
        me.abilityCooldown > 0f && me.abilityCooldown < 100f -> "${me.abilityCooldown.toInt()}s"
        me.role == Role.MAFIA || me.role == Role.SERIAL_KILLER -> "قتل"
        me.role == Role.DOCTOR -> "حماية"
        me.role == Role.DETECTIVE -> "فحص"
        me.role == Role.SNIPER -> "قنص"
        else -> "استخدام"
    }
    drawRoundStoneButton(canvas, btnAbilityRect, "✋", useLabel, useActive, if (canTreasure) Color.parseColor("#29B6F6") else me.role.badgeColor, u)
}

private fun GameView.drawRoundStoneButton(canvas: Canvas, rect: RectF, icon: String, subLabel: String, active: Boolean, ringColor: Int, u: Float) {
    paint.style = Paint.Style.FILL
    paint.color = if (active) Color.parseColor("#E61C282B") else Color.parseColor("#99121A1C")
    canvas.drawOval(rect, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = (if (active) 2.6f else 1.5f) * u
    paint.color = if (active) ringColor else Color.parseColor("#546E7A")
    canvas.drawOval(rect, paint)

    paint.style = Paint.Style.FILL
    paint.textAlign = Paint.Align.CENTER
    paint.color = if (active) Color.WHITE else Color.parseColor("#90A4AE")
    if (subLabel.isEmpty()) {
        paint.textSize = 15f * u
        canvas.drawText(icon, rect.centerX(), rect.centerY() + 5f * u, paint)
    } else {
        paint.textSize = 15f * u
        canvas.drawText(icon, rect.centerX(), rect.centerY() + 1f * u, paint)
        paint.textSize = 9.5f * u
        canvas.drawText(subLabel, rect.centerX(), rect.centerY() + 14f * u, paint)
    }
}

private fun GameView.drawPillTag(canvas: Canvas, rect: RectF, label: String, accent: Int, u: Float) {
    paint.style = Paint.Style.FILL
    paint.color = Color.parseColor("#E6142224")
    canvas.drawRoundRect(rect, 12f * u, 12f * u, paint)
    paint.style = Paint.Style.STROKE
    paint.strokeWidth = 2f * u
    paint.color = accent
    canvas.drawRoundRect(rect, 12f * u, 12f * u, paint)
    paint.style = Paint.Style.FILL
    paint.color = Color.WHITE
    paint.textAlign = Paint.Align.CENTER
    paint.textSize = 12f * u
    canvas.drawText(label, rect.centerX(), rect.centerY() + 4f * u, paint)
}
// END_HUD
