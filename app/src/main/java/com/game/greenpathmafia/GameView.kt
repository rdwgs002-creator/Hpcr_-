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
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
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
    private val darkOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#DC050E0B") }
    private val lanternCutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT) }

    private var joyPointerId = -1
    internal var joyBaseX = 180f
    internal var joyBaseY = 520f
    internal var joyKnobX = 180f
    internal var joyKnobY = 520f
    internal var joyMaxRadius = 95f

    internal val btnAbilityRect = RectF()
    internal val btnReportRect = RectF()
    internal val btnTreasureRect = RectF()
    internal val btnTauntToggleRect = RectF()
    internal val btnRoleCardRect = RectF()
    internal val btnMuteRect = RectF()
    internal val tauntOptionRects = mutableListOf<Pair<RectF, String>>()
    internal var tauntMenuOpen = false
    internal var animTime = 0f

    fun tickAnimation(dt: Float) {
        animTime += dt
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        val u = min(w, h) / 420f
        joyMaxRadius = 46f * u
        joyBaseX = 76f * u
        joyBaseY = h - 76f * u
        joyKnobX = joyBaseX
        joyKnobY = joyBaseY

        val r = 27f * u
        val cxUse = w - 46f * u
        val cyUse = h - 46f * u
        btnAbilityRect.set(cxUse - r, cyUse - r, cxUse + r, cyUse + r)

        val cxInv = w - 112f * u
        val cyInv = h - 46f * u
        btnTreasureRect.set(cxInv - r, cyInv - r, cxInv + r, cyInv + r)

        val cxHide = w - 102f * u
        val cyHide = h - 106f * u
        btnTauntToggleRect.set(cxHide - r, cyHide - r, cxHide + r, cyHide + r)

        val cxRep = w - 46f * u
        val cyRep = h - 114f * u
        btnReportRect.set(cxRep - r, cyRep - r, cxRep + r, cyRep + r)

        val mapW = 92f * u
        val mapLeft = w - mapW - 14f * u
        val topY = 12f * u
        btnMuteRect.set(mapLeft - 34f * u, topY, mapLeft - 6f * u, topY + 28f * u)
        btnRoleCardRect.set(14f * u, topY, 96f * u, topY + 30f * u)

        tauntOptionRects.clear()
        GameConstants.TAUNT_LIST.forEachIndexed { idx, text ->
            val top = h - (150f + idx * 34f) * u
            tauntOptionRects.add(Pair(RectF(w - 225f * u, top - 26f * u, w - 115f * u, top), text))
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
        if (w <= 0f || h <= 0f) return

        val zoom = (max(w, h) / 1120f).coerceIn(1.35f, 2.35f)
        val viewW = w / zoom
        val viewH = h / zoom

        val me = engine.players[engine.localPlayerId]
        val camX = ((me?.x ?: GameConstants.BELL_X) - viewW / 2f).coerceIn(0f, max(0f, GameConstants.WORLD_WIDTH - viewW))
        val camY = ((me?.y ?: GameConstants.BELL_Y) - viewH / 2f).coerceIn(0f, max(0f, GameConstants.WORLD_HEIGHT - viewH))

        canvas.save()
        canvas.scale(zoom, zoom)
        canvas.translate(-camX, -camY)

        drawGreenpathWorld(canvas)
        drawTreasureIfVisible(canvas, me)
        drawDeadBodies(canvas)
        drawPlayers(canvas, me)
        drawTauntBubbles(canvas, me)
        drawFireflies(canvas, camX, camY, viewW, viewH)

        if (engine.phase == GamePhase.NIGHT && me != null && me.isAlive) {
            val layer = canvas.saveLayer(camX, camY, camX + viewW, camY + viewH, null)
            canvas.drawRect(camX, camY, camX + viewW, camY + viewH, darkOverlayPaint)
            val lr = 240f + sin(animTime * 5f) * 8f
            lanternCutoutPaint.shader = RadialGradient(me.x, me.y, lr, intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT), floatArrayOf(0f, 0.55f, 1f), Shader.TileMode.CLAMP)
            canvas.drawCircle(me.x, me.y, lr, lanternCutoutPaint)
            for (tree in engine.trees.filter { it.hasGlowingMushrooms }) {
                lanternCutoutPaint.shader = RadialGradient(tree.x, tree.y + 18f, 95f, intArrayOf(Color.argb(185, 0, 0, 0), Color.TRANSPARENT), floatArrayOf(0f, 1f), Shader.TileMode.CLAMP)
                canvas.drawCircle(tree.x, tree.y + 18f, 95f, lanternCutoutPaint)
            }
            lanternCutoutPaint.shader = null
            canvas.restoreToCount(layer)
        }

        canvas.restore()
        drawHudOverlay(canvas, w, h, me, engine)
    }

    private fun drawFireflies(canvas: Canvas, camX: Float, camY: Float, viewW: Float, viewH: Float) {
        paint.style = Paint.Style.FILL
        for (i in 0 until 18) {
            val fx = camX + ((i * 197 + sin(animTime * 0.7f + i) * 45f + viewW) % viewW)
            val fy = camY + ((i * 131 + cos(animTime * 0.9f + i) * 35f + viewH) % viewH)
            val alpha = (95 + 90 * sin(animTime * 3f + i)).toInt().coerceIn(30, 210)
            paint.color = Color.argb(alpha, 165, 255, 190)
            canvas.drawCircle(fx, fy, 3.2f, paint)
        }
    }

    override fun onTouchEvent(event: MotionEvent): Boolean {
        val idx = event.actionIndex
        val pid = event.getPointerId(idx)
        val x = event.getX(idx)
        val y = event.getY(idx)
        val u = min(width, height) / 420f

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
                if (btnAbilityRect.contains(x, y)) {
                    soundEffects.playClick()
                    val me = engine.players[engine.localPlayerId]
                    if (me != null && engine.treasureActive && hypot(me.x - engine.treasureX, me.y - engine.treasureY) <= 115f) onTreasureClicked()
                    else onAbilityClicked()
                    return true
                }
                if (btnReportRect.contains(x, y)) { soundEffects.playClick(); onReportOrBellClicked(); return true }
                if (btnTreasureRect.contains(x, y)) { soundEffects.playClick(); onTreasureClicked(); return true }
                if (x < width * 0.45f && joyPointerId == -1) {
                    joyPointerId = pid
                    joyBaseX = x.coerceIn(60f * u, width * 0.35f)
                    joyBaseY = y.coerceIn(70f * u, height - 60f * u)
                    joyKnobX = joyBaseX; joyKnobY = joyBaseY
                    return true
                }
            }
            MotionEvent.ACTION_MOVE -> {
                for (i in 0 until event.pointerCount) {
                    if (event.getPointerId(i) == joyPointerId) {
                        val mx = event.getX(i); val my = event.getY(i)
                        val dx = mx - joyBaseX; val dy = my - joyBaseY; val d = hypot(dx, dy)
                        if (d > joyMaxRadius) { joyKnobX = joyBaseX + (dx / d) * joyMaxRadius; joyKnobY = joyBaseY + (dy / d) * joyMaxRadius }
                        else { joyKnobX = mx; joyKnobY = my }
                        onInputChanged((joyKnobX - joyBaseX) / joyMaxRadius, (joyKnobY - joyBaseY) / joyMaxRadius)
                    }
                }
            }
            MotionEvent.ACTION_UP, MotionEvent.ACTION_POINTER_UP, MotionEvent.ACTION_CANCEL -> {
                if (pid == joyPointerId) {
                    joyPointerId = -1
                    joyBaseX = 76f * u; joyBaseY = height - 76f * u
                    joyKnobX = joyBaseX; joyKnobY = joyBaseY
                    onInputChanged(0f, 0f)
                }
            }
        }
        return true
    }
}
// END_VIEW
