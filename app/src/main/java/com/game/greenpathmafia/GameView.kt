package com.game.greenpathmafia

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import kotlin.math.hypot
import kotlin.math.sin

class GameView(
    context: Context,
    internal val engine: GameEngine,
    internal val soundEffects: SoundEffects,
    private val onInputChanged: (Float, Float) -> Unit,
    private val onAbilityClicked: () -> Unit,
    private val onReportOrBellClicked: () -> Unit,
    private val onTreasureClicked: () -> Unit,
    private val onTauntSelected: (String) -> Unit,
    private val onRoleCardClicked: () -> Unit,
    private val onMuteToggled: () -> Unit
) : View(context) {

    internal val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val darkOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#E2040D0A") }
    private val lanternCutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }

    private var joyPointerId = -1
    internal var joyBaseX = 180f
    internal var joyBaseY = 520f
    internal var joyKnobX = 180f
    internal var joyKnobY = 520f
    internal val joyMaxRadius = 95f

    internal val btnAbilityRect = RectF()
    internal val btnReportRect = RectF()
    internal val btnTreasureRect = RectF()
    internal val btnTauntToggleRect = RectF()
    internal val btnRoleCardRect = RectF()
    internal val btnMuteRect = RectF()
    internal val tauntOptionRects = mutableListOf<Pair<RectF, String>>()
    internal var tauntMenuOpen = false
    internal var animTime = 0f

    fun tickAnimation(dt: Float) { animTime += dt; invalidate() }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        joyBaseX = 175f; joyBaseY = h - 175f; joyKnobX = joyBaseX; joyKnobY = joyBaseY
        val btnSize = 115f; val margin = 38f
        btnAbilityRect.set(w - margin - btnSize, h - margin - btnSize, w - margin, h - margin)
        btnReportRect.set(w - margin - btnSize * 2.25f, h - margin - btnSize * 0.9f, w - margin - btnSize * 1.35f, h - margin)
        btnTreasureRect.set(w - margin - btnSize * 0.9f, h - margin - btnSize * 2.25f, w - margin, h - margin - btnSize * 1.35f)
        btnTauntToggleRect.set(w - margin - btnSize * 2.15f, h - margin - btnSize * 2.15f, w - margin - btnSize * 1.35f, h - margin - btnSize * 1.35f)
        btnMuteRect.set(28f, 24f, 96f, 92f); btnRoleCardRect.set(112f, 24f, 275f, 92f)
        tauntOptionRects.clear()
        GameConstants.TAUNT_LIST.forEachIndexed { idx, text ->
            val top = h - 290f - (idx * 68f)
            tauntOptionRects.add(Pair(RectF(w - 440f, top - 52f, w - 215f, top), text))
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat(); val h = height.toFloat()
        if (w <= 0f || h <= 0f) return
        val me = engine.players[engine.localPlayerId]
        val camX = ((me?.x ?: GameConstants.BELL_X) - w / 2f).coerceIn(0f, GameConstants.WORLD_WIDTH - w)
        val camY = ((me?.y ?: GameConstants.BELL_Y) - h / 2f).coerceIn(0f, GameConstants.WORLD_HEIGHT - h)

        canvas.save()
        canvas.translate(-camX, -camY)
        drawGreenpathWorld(canvas)
        drawTreasureIfVisible(canvas, me)
        drawDeadBodies(canvas)
        drawPlayers(canvas, me)
        drawTauntBubbles(canvas, me)

        if (engine.phase == GamePhase.NIGHT && me != null && me.isAlive) {
            val layer = canvas.saveLayer(camX, camY, camX + w, camY + h, null)
            canvas.drawRect(camX, camY, camX + w, camY + h, darkOverlayPaint)
            val lanternRadius = 250f + sin(animTime * 5f) * 8f
            lanternCutoutPaint.shader = RadialGradient(me.x, me.y, lanternRadius, intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT), floatArrayOf(0f, 0.58f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(me.x, me.y, lanternRadius, lanternCutoutPaint)
            for (tree in engine.trees.filter { it.hasGlowingMushrooms }) {
                lanternCutoutPaint.shader = RadialGradient(tree.x, tree.y + 20f, 95f, intArrayOf(Color.argb(180, 0, 0, 0), Color.TRANSPARENT), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                canvas.drawCircle(tree.x, tree.y + 20f, 95f, lanternCutoutPaint)
            }
            lanternCutoutPaint.shader = null
            canvas.restoreToCount(layer)
        }
        canvas.restore()
        drawHudOverlay(canvas, w, me, engine)
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val actionIndex = event.actionIndex
        val pointerId = event.getPointerId(actionIndex)
        val x = event.getX(actionIndex); val y = event.getY(actionIndex)

        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN, MotionEvent.ACTION_POINTER_DOWN -> {
                if (btnMuteRect.contains(x, y)) { onMuteToggled(); return true }
                if (btnRoleCardRect.contains(x, y)) { soundEffects.playClick(); onRoleCardClicked(); return true }
                if (tauntMenuOpen) {
                    for ((rect, text) in tauntOptionRects) {
                        if (rect.contains(x, y)) { tauntMenuOpen = false; soundEffects.playTaunt(); onTauntSelected(text); return true }
                    }
                }
                if (btnTauntToggleRect.contains(x, y)) { tauntMenuOpen = !tauntMenuOpen; soundEffects.playClick(); return true }
                if (btnAbilityRect.contains(x, y)) { soundEffects.playClick(); onAbilityClicked(); return true }
                if (btnReportRect.contains(x, y)) { soundEffects.playClick(); onReportOrBellClicked(); return true }
                if (btnTreasureRect.contains(x, y)) { onTreasureClicked(); return true }
                if (x < width * 0.48f && joyPointerId == -1) {
                    joyPointerId = pointerId
                    joyBaseX = x.coerceIn(115f, width * 0.35f); joyBaseY = y.coerceIn(130f, height - 115f)
                    joyKnobX = joyBaseX; joyKnobY = joyBaseY
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    if (event.getPointerId(i) == joyPointerId) {
                        val mx = event.getX(i); val my = event.getY(i)
                        val dx = mx - joyBaseX; val dy = my - joyBaseY; val dist = hypot(dx, dy)
                        if (dist > joyMaxRadius) { joyKnobX = joyBaseX + (dx / dist) * joyMaxRadius; joyKnobY = joyBaseY + (dy / dist) * joyMaxRadius }
                        else { joyKnobX = mx; joyKnobY = my }
                        onInputChanged((joyKnobX - joyBaseX) / joyMaxRadius, (joyKnobY - joyBaseY) / joyMaxRadius)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (pointerId == joyPointerId) {
                    joyPointerId = -1; joyBaseX = 175f; joyBaseY = height - 175f; joyKnobX = joyBaseX; joyKnobY = joyBaseY
                    onInputChanged(0f, 0f)
                }
            }
        }
        return true
    }
}
// END_VIEW
