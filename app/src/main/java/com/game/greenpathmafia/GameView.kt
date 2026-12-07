package com.game.greenpathmafia

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.RectF
import android.graphics.Shader
import android.view.MotionEvent
import android.view.View
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.min
import kotlin.math.sin

class GameView(
    context: Context,
    private val engine: GameEngine,
    private val soundEffects: SoundEffects,
    private val onInputChanged: (Float, Float) -> Unit,
    private val onAbilityClicked: () -> Unit,
    private val onReportOrBellClicked: () -> Unit,
    private val onTreasureClicked: () -> Unit,
    private val onTauntSelected: (String) -> Unit,
    private val onRoleCardClicked: () -> Unit,
    private val onMuteToggled: () -> Unit
) : View(context) {

    private val paint = Paint(Paint.ANTI_ALIAS_FLAG)
    private val darkOverlayPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#E2040D0A")
    }
    private val lanternCutoutPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_OUT)
    }

    // عصا التحكم (Joystick)
    private var joyPointerId = -1
    private var joyBaseX = 180f
    private var joyBaseY = 520f
    private var joyKnobX = 180f
    private var joyKnobY = 520f
    private val joyMaxRadius = 95f

    // أزرار الشاشة التفاعلية
    private val btnAbilityRect = RectF()
    private val btnReportRect = RectF()
    private val btnTreasureRect = RectF()
    private val btnTauntToggleRect = RectF()
    private val btnRoleCardRect = RectF()
    private val btnMuteRect = RectF()
    private val tauntOptionRects = mutableListOf<Pair<RectF, String>>()
    private var tauntMenuOpen = false

    private var animTime = 0f

    fun tickAnimation(dt: Float) {
        animTime += dt
        invalidate()
    }

    override fun onSizeChanged(w: Int, h: Int, oldw: Int, oldh: Int) {
        super.onSizeChanged(w, h, oldw, oldh)
        joyBaseX = 175f
        joyBaseY = h - 175f
        joyKnobX = joyBaseX
        joyKnobY = joyBaseY

        val btnSize = 115f
        val margin = 38f
        btnAbilityRect.set(w - margin - btnSize, h - margin - btnSize, w - margin, h - margin)
        btnReportRect.set(w - margin - btnSize * 2.25f, h - margin - btnSize * 0.9f, w - margin - btnSize * 1.35f, h - margin)
        btnTreasureRect.set(w - margin - btnSize * 0.9f, h - margin - btnSize * 2.25f, w - margin, h - margin - btnSize * 1.35f)
        btnTauntToggleRect.set(w - margin - btnSize * 2.15f, h - margin - btnSize * 2.15f, w - margin - btnSize * 1.35f, h - margin - btnSize * 1.35f)

        btnMuteRect.set(28f, 24f, 96f, 92f)
        btnRoleCardRect.set(112f, 24f, 275f, 92f)

        tauntOptionRects.clear()
        GameConstants.TAUNT_LIST.forEachIndexed { idx, text ->
            val top = h - 290f - (idx * 68f)
            val rect = RectF(w - 440f, top - 52f, w - 215f, top)
            tauntOptionRects.add(Pair(rect, text))
        }
    }

    override fun onDraw(canvas: Canvas) {
        super.onDraw(canvas)
        val w = width.toFloat()
        val h = height.toFloat()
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

        // إضاءة الليل (فانوس حول اللاعب + توهج الفوانيس والفطور)
        if (engine.phase == GamePhase.NIGHT && me != null && me.isAlive) {
            val layer = canvas.saveLayer(camX, camY, camX + w, camY + h, null)
            canvas.drawRect(camX, camY, camX + w, camY + h, darkOverlayPaint)

            val lanternRadius = 250f + sin(animTime * 5f) * 8f
            lanternCutoutPaint.shader = RadialGradient(
                me.x, me.y, lanternRadius,
                intArrayOf(Color.BLACK, Color.BLACK, Color.TRANSPARENT),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
            canvas.drawCircle(me.x, me.y, lanternRadius, lanternCutoutPaint)

            // إضاءة خافتة حول جرس الساحة والفطور المتوهجة
            for (tree in engine.trees.filter { it.hasGlowingMushrooms }) {
                lanternCutoutPaint.shader = RadialGradient(
                    tree.x, tree.y + 20f, 95f,
                    intArrayOf(Color.argb(180, 0, 0, 0), Color.TRANSPARENT),
                    floatArrayOf(0f, 1f),
                    Shader.TileMode.CLAMP
                )
                canvas.drawCircle(tree.x, tree.y + 20f, 95f, lanternCutoutPaint)
            }
            lanternCutoutPaint.shader = null
            canvas.restoreToCount(layer)
        }

        canvas.restore()

        // رسم واجهة التحكم الزجاجية (HUD)
        drawTopHud(canvas, w, me)
        drawMiniMap(canvas, w, me)
        drawControls(canvas, me)
    }

    private fun drawGreenpathWorld(canvas: Canvas) {
        // أرضية عشب زمردي غامق مريح
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#163628")
        canvas.drawRect(0f, 0f, GameConstants.WORLD_WIDTH, GameConstants.WORLD_HEIGHT, paint)

        // بقع عشب طحلبي ناعمة
        paint.color = Color.parseColor("#1D4433")
        for (gx in 120..2280 step 260) {
            for (gy in 120..1680 step 240) {
                canvas.drawCircle(gx.toFloat(), gy.toFloat(), 85f, paint)
            }
        }

        // ممرات حجرية تربط الأكواخ بساحة الجرس
        paint.color = Color.parseColor("#2E3D37")
        canvas.drawRect(440f, 820f, 1960f, 920f, paint)
        canvas.drawRect(1150f, 340f, 1250f, 1440f, paint)
        canvas.drawCircle(GameConstants.BELL_X, GameConstants.BELL_Y, 175f, paint)

        // أرضيات الأكواخ الدافئة
        paint.color = Color.parseColor("#24332C")
        canvas.drawRect(275f, 235f, 625f, 505f, paint)
        canvas.drawRect(1755f, 235f, 2105f, 505f, paint)
        canvas.drawRect(295f, 1275f, 645f, 1545f, paint)
        canvas.drawRect(1755f, 1275f, 2105f, 1545f, paint)

        // الجدران الأثرية المغطاة بالطحلب
        for (wall in engine.walls) {
            paint.color = Color.parseColor("#3B4D46")
            canvas.drawRoundRect(wall.left, wall.top, wall.right, wall.bottom, 8f, 8f, paint)
            paint.color = Color.parseColor("#4E7A5B")
            canvas.drawRect(wall.left, wall.top, wall.right, wall.top + 8f, paint)
        }

        // قوس وجرس القرية في المنتصف
        val bx = GameConstants.BELL_X
        val by = GameConstants.BELL_Y
        paint.color = Color.parseColor("#475C53")
        canvas.drawRoundRect(bx - 56f, by - 78f, bx - 40f, by + 18f, 6f, 6f, paint)
        canvas.drawRoundRect(bx + 40f, by - 78f, bx + 56f, by + 18f, 6f, 6f, paint)
        canvas.drawRoundRect(bx - 64f, by - 88f, bx + 64f, by - 68f, 10f, 10f, paint)

        paint.color = Color.parseColor("#D4AF37")
        canvas.drawCircle(bx, by - 36f, 24f, paint)
        canvas.drawRect(bx - 24f, by - 36f, bx + 24f, by - 14f, paint)

        // الأشجار والفطور المتوهجة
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

    private fun drawTreasureIfVisible(canvas: Canvas, me: PlayerState?) {
        if (!engine.treasureActive || me == null) return
        // يظهر الكنز للمواطنين وفريق القرية فقط عند الاقتراب منه لمسافة خطوتين
        if (me.role == Role.MAFIA || me.role == Role.SERIAL_KILLER) return
        val dist = hypot(me.x - engine.treasureX, me.y - engine.treasureY)
        if (dist > 130f) return

        val glow = 34f + sin(animTime * 6f) * 6f
        paint.style = Paint.Style.FILL
        paint.color = Color.argb(95, 105, 240, 174)
        canvas.drawCircle(engine.treasureX, engine.treasureY, glow, paint)

        paint.color = Color.parseColor("#FFD54F")
        canvas.drawRoundRect(
            engine.treasureX - 18f,
            engine.treasureY - 14f,
            engine.treasureX + 18f,
            engine.treasureY + 14f,
            6f,
            6f,
            paint
        )
    }

    private fun drawDeadBodies(canvas: Canvas) {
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

    private fun drawPlayers(canvas: Canvas, me: PlayerState?) {
        for (p in engine.players.values) {
            if (!p.isAlive && (me == null || me.isAlive)) continue

            val bob = if (p.walkCycle > 0f) sin(p.walkCycle) * 4f else 0f
            val alpha = if (p.isAlive) 255 else 115

            // ظل تحت الشخصية
            paint.style = Paint.Style.FILL
            paint.color = Color.argb((80 * alpha) / 255, 0, 0, 0)
            canvas.drawOval(p.x - 20f, p.y + 16f, p.x + 20f, p.y + 28f, paint)

            // عباءة الشخصية (Chibi Cloak)
            val cloakPath = Path().apply {
                moveTo(p.x, p.y - 12f + bob)
                lineTo(p.x - 21f, p.y + 20f + bob)
                lineTo(p.x + 21f, p.y + 20f + bob)
                close()
            }
            paint.color = p.cloakColor
            paint.alpha = alpha
            canvas.drawPath(cloakPath, paint)

            // الرأس والقلنسوة
            paint.color = Color.parseColor("#F5CBA7")
            paint.alpha = alpha
            canvas.drawCircle(p.x, p.y - 16f + bob, 14f, paint)

            paint.color = p.cloakColor
            paint.alpha = alpha
            canvas.drawArc(p.x - 15f, p.y - 31f + bob, p.x + 15f, p.y - 5f + bob, 180f, 180f, true, paint)

            // العينان
            paint.color = Color.parseColor("#1B1B1B")
            paint.alpha = alpha
            val eyeShift = if (p.facingRight) 4f else -4f
            canvas.drawCircle(p.x + eyeShift - 3f, p.y - 15f + bob, 2.3f, paint)
            canvas.drawCircle(p.x + eyeShift + 4f, p.y - 15f + bob, 2.3f, paint)

            // درع الطبيب السري (يراه الطبيب والمحمي)
            if (p.isProtectedTonight && me != null && (me.id == p.id || me.role == Role.DOCTOR)) {
                paint.style = Paint.Style.STROKE
                paint.strokeWidth = 3f
                paint.color = Color.parseColor("#26C6DA")
                canvas.drawCircle(p.x, p.y, 32f, paint)
                paint.style = Paint.Style.FILL
            }

            // اسم اللاعب + علامة المافيا السرية + قلب العشاق
            paint.textAlign = Paint.Align.CENTER
            paint.textSize = 22f
            val isFellowMafia = (me != null && me.role == Role.MAFIA && p.role == Role.MAFIA)
            val isMyLover = (me != null && me.isLover && me.loverPartnerId == p.id)

            val label = buildString {
                if (isMyLover) append("♥ ")
                append(p.name)
                if (isFellowMafia && p.id != me?.id) append(" [مافيا]")
            }
            paint.color = when {
                isMyLover -> Color.parseColor("#FF80AB")
                isFellowMafia -> Color.parseColor("#FF5252")
                else -> Color.parseColor("#E8F5E9")
            }
            paint.alpha = alpha
            canvas.drawText(label, p.x, p.y - 40f + bob, paint)
            paint.alpha = 255
        }
    }

    private fun drawTauntBubbles(canvas: Canvas, me: PlayerState?) {
        for (bubble in engine.taunts) {
            if (bubble.ghostOnly && (me == null || me.isAlive)) continue
            val owner = engine.players[bubble.playerId] ?: continue
            if (!owner.isAlive && (me == null || me.isAlive)) continue

            paint.textSize = 23f
            val textW = paint.measureText(bubble.text)
            val boxW = textW + 34f
            val boxH = 44f
            val left = owner.x - boxW / 2f
            val top = owner.y - 96f

            paint.style = Paint.Style.FILL
            paint.color = Color.parseColor("#E60D261D")
            canvas.drawRoundRect(left, top, left + boxW, top + boxH, 18f, 18f, paint)

            paint.style = Paint.Style.STROKE
            paint.strokeWidth = 2.5f
            paint.color = Color.parseColor("#69F0AE")
            canvas.drawRoundRect(left, top, left + boxW, top + boxH, 18f, 18f, paint)

            paint.style = Paint.Style.FILL
            paint.color = Color.WHITE
            paint.textAlign = Paint.Align.CENTER
            canvas.drawText(bubble.text, owner.x, top + 30f, paint)
        }
    }

    private fun drawTopHud(canvas: Canvas, screenW: Float, me: PlayerState?) {
        // شريط النهار والليل في المنتصف
        val pillW = 310f
        val pillH = 64f
        val left = (screenW - pillW) / 2f
        val top = 22f

        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#CC0A1F18")
        canvas.drawRoundRect(left, top, left + pillW, top + pillH, 32f, 32f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2.5f
        paint.color = if (engine.phase == GamePhase.NIGHT) Color.parseColor("#7986CB") else Color.parseColor("#81C784")
        canvas.drawRoundRect(left, top, left + pillW, top + pillH, 32f, 32f, paint)

        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 26f
        val icon = if (engine.phase == GamePhase.NIGHT) "☾" else "☀"
        val sec = engine.phaseTimer.toInt().coerceAtLeast(0)
        canvas.drawText("$icon ${engine.phase.titleAr}  |  ${sec}s", screenW / 2f, top + 42f, paint)

        // زر كتم الصوت
        drawGlassButton(canvas, btnMuteRect, if (soundEffects.isMuted) "🔇" else "🔊", true, Color.parseColor("#69F0AE"))

        // زر بطاقة الدور
        if (me != null) {
            val roleLabel = if (me.isAlive) me.displayRoleAr() else "شبح 👻"
            drawGlassButton(canvas, btnRoleCardRect, roleLabel, true, me.role.badgeColor)
        }
    }

    private fun drawMiniMap(canvas: Canvas, screenW: Float, me: PlayerState?) {
        val mapW = 190f
        val mapH = 142f
        val left = screenW - mapW - 26f
        val top = 22f

        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#CC0A1F18")
        canvas.drawRoundRect(left, top, left + mapW, top + mapH, 16f, 16f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 2f
        paint.color = Color.parseColor("#4E7A5B")
        canvas.drawRoundRect(left, top, left + mapW, top + mapH, 16f, 16f, paint)

        val sx = mapW / GameConstants.WORLD_WIDTH
        val sy = mapH / GameConstants.WORLD_HEIGHT

        // نقطة الجرس
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#FFD54F")
        canvas.drawCircle(left + GameConstants.BELL_X * sx, top + GameConstants.BELL_Y * sy, 5f, paint)

        // نقطة اللاعب الحالي
        if (me != null) {
            paint.color = Color.parseColor("#69F0AE")
            canvas.drawCircle(left + me.x * sx, top + me.y * sy, 6f, paint)
        }
    }

    private fun drawControls(canvas: Canvas, me: PlayerState?) {
        // رسم عصا التحكم (Joystick)
        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#660E2920")
        canvas.drawCircle(joyBaseX, joyBaseY, joyMaxRadius, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = 3f
        paint.color = Color.parseColor("#8869F0AE")
        canvas.drawCircle(joyBaseX, joyBaseY, joyMaxRadius, paint)

        paint.style = Paint.Style.FILL
        paint.color = Color.parseColor("#CC69F0AE")
        canvas.drawCircle(joyKnobX, joyKnobY, 38f, paint)

        // زر السخرية السريعة
        drawGlassButton(canvas, btnTauntToggleRect, "💬", true, Color.parseColor("#69F0AE"))

        if (tauntMenuOpen) {
            for ((rect, text) in tauntOptionRects) {
                drawGlassButton(canvas, rect, text, true, Color.parseColor("#A5D6A7"))
            }
        }

        if (me == null || !me.isAlive) return

        // زر الإبلاغ عن جثة أو قرع الجرس
        val nearBody = engine.deadBodies.any { hypot(it.x - me.x, it.y - me.y) <= 155f }
        val nearBell = engine.phase == GamePhase.DAY &&
            engine.bellCooldown <= 0f &&
            hypot(me.x - GameConstants.BELL_X, me.y - GameConstants.BELL_Y) <= 155f
        val reportLabel = if (nearBody) "إبلاغ!" else "جرس"
        drawGlassButton(canvas, btnReportRect, reportLabel, nearBody || nearBell, Color.parseColor("#FFB300"))

        // زر الكنز المخفي
        val canTakeTreasure = engine.treasureActive &&
            me.role != Role.MAFIA &&
            me.role != Role.SERIAL_KILLER &&
            hypot(me.x - engine.treasureX, me.y - engine.treasureY) <= 115f
        if (canTakeTreasure) {
            drawGlassButton(canvas, btnTreasureRect, "💎 كنز", true, Color.parseColor("#00E676"))
        }

        // زر القدرة الليلية حسب الدور
        if (me.role != Role.VILLAGER) {
            val range = if (me.role == Role.SNIPER) 260f else 145f
            val hasTarget = engine.findNearestLivingTarget(me, range, excludeMafia = (me.role == Role.MAFIA)) != null
            val ready = engine.phase == GamePhase.NIGHT && me.abilityCooldown <= 0f && hasTarget &&
                !(me.role == Role.SNIPER && me.sniperAmmo <= 0)

            val abilityLabel = when {
                me.abilityCooldown > 0f && me.abilityCooldown < 100f -> "${me.abilityCooldown.toInt()}s"
                me.role == Role.MAFIA || me.role == Role.SERIAL_KILLER -> "قتل"
                me.role == Role.DOCTOR -> "حماية"
                me.role == Role.DETECTIVE -> "فحص"
                me.role == Role.SNIPER -> if (me.sniperAmmo > 0) "قنص" else "نفدت"
                else -> ""
            }
            drawGlassButton(canvas, btnAbilityRect, abilityLabel, ready, me.role.badgeColor)
        }
    }

    private fun drawGlassButton(canvas: Canvas, rect: RectF, label: String, active: Boolean, accentColor: Int) {
        paint.style = Paint.Style.FILL
        paint.color = if (active) Color.parseColor("#CC102B22") else Color.parseColor("#660A1813")
        canvas.drawRoundRect(rect, 28f, 28f, paint)

        paint.style = Paint.Style.STROKE
        paint.strokeWidth = if (active) 3.5f else 1.5f
        paint.color = if (active) accentColor else Color.parseColor("#4478909C")
        canvas.drawRoundRect(rect, 28f, 28f, paint)

        paint.style = Paint.Style.FILL
        paint.color = if (active) Color.WHITE else Color.parseColor("#77B0BEC5")
        paint.textAlign = Paint.Align.CENTER
        paint.textSize = 24f
        canvas.drawText(label, rect.centerX(), rect.centerY() + 9f, paint)
    }

    override fun onTouchEvent(e
