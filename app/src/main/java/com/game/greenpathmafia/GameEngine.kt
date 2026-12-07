package com.game.greenpathmafia

import android.graphics.RectF
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin
import kotlin.random.Random

class GameEngine(
    val localPlayerId: String,
    private val soundEffects: SoundEffects,
    private val onStatusBanner: (String) -> Unit
) {
    var settings = GameSettings()
    var phase = GamePhase.LOBBY
    var phaseTimer = 0f
    var bellCooldown = 0f

    val players = LinkedHashMap<String, PlayerState>()
    val deadBodies = mutableListOf<DeadBody>()
    val taunts = mutableListOf<TauntBubble>()

    var treasureX = 420f
    var treasureY = 340f
    var treasureActive = false

    var meetingCallerName = ""
    var meetingReason = ""
    var votingResultText = ""
    var winnerTitle = ""
    var winnerSubtitle = ""

    // جدران القرية الأثرية والأكواخ (مفتوحة من الأبواب للدخول والاختباء)
    val walls = listOf(
        // حدود الخريطة الخارجية
        WallRect(0f, 0f, 2400f, 45f, true),
        WallRect(0f, 1755f, 2400f, 1800f, true),
        WallRect(0f, 0f, 45f, 1800f, true),
        WallRect(2355f, 0f, 2400f, 1800f, true),

        // الكوخ الشمالي الغربي (مدخل من الأسفل)
        WallRect(260f, 220f, 640f, 255f, true),
        WallRect(260f, 220f, 295f, 520f, true),
        WallRect(605f, 220f, 640f, 520f, true),
        WallRect(260f, 485f, 405f, 520f, true),
        WallRect(495f, 485f, 640f, 520f, true),

        // الكوخ الشمالي الشرقي (مدخل من الأسفل)
        WallRect(1740f, 220f, 2120f, 255f, true),
        WallRect(1740f, 220f, 1775f, 520f, true),
        WallRect(2085f, 220f, 2120f, 520f, true),
        WallRect(1740f, 485f, 1885f, 520f, true),
        WallRect(1975f, 485f, 2120f, 520f, true),

        // الكوخ الجنوبي الغربي (مدخل من الأعلى)
        WallRect(280f, 1260f, 425f, 1295f, true),
        WallRect(515f, 1260f, 660f, 1295f, true),
        WallRect(280f, 1260f, 315f, 1560f, true),
        WallRect(625f, 1260f, 660f, 1560f, true),
        WallRect(280f, 1525f, 660f, 1560f, true),

        // الكوخ الجنوبي الشرقي (مدخل من الأعلى)
        WallRect(1740f, 1260f, 1885f, 1295f, true),
        WallRect(1975f, 1260f, 2120f, 1295f, true),
        WallRect(1740f, 1260f, 1775f, 1560f, true),
        WallRect(2085f, 1260f, 2120f, 1560f, true),
        WallRect(1740f, 1525f, 2120f, 1560f, true),

        // أطلال حجرية متناثرة في الغابة
        WallRect(920f, 320f, 1080f, 360f, true),
        WallRect(1320f, 320f, 1480f, 360f, true),
        WallRect(880f, 1380f, 1060f, 1420f, true),
        WallRect(1340f, 1380f, 1520f, 1420f, true)
    )

    // أشجار وفطور متوهجة (تُستخدم أيضاً كمخابئ للكنز)
    val trees = listOf(
        TreeProp(155f, 170f, 54f, true),
        TreeProp(760f, 230f, 48f, false),
        TreeProp(1200f, 210f, 56f, true),
        TreeProp(1620f, 240f, 46f, false),
        TreeProp(2235f, 180f, 55f, true),
        TreeProp(160f, 890f, 58f, true),
        TreeProp(760f, 840f, 45f, false),
        TreeProp(1640f, 880f, 48f, true),
        TreeProp(2230f, 920f, 56f, false),
        TreeProp(165f, 1630f, 54f, true),
        TreeProp(780f, 1620f, 50f, false),
        TreeProp(1200f, 1610f, 58f, true),
        TreeProp(1630f, 1630f, 48f, false),
        TreeProp(2235f, 1640f, 55f, true)
    )

    private val treasureSpots = listOf(
        Pair(345f, 315f),   // زاوية الكوخ الشمالي الغربي
        Pair(2035f, 315f),  // زاوية الكوخ الشمالي الشرقي
        Pair(355f, 1475f),  // زاوية الكوخ الجنوبي الغربي
        Pair(2035f, 1475f), // زاوية الكوخ الجنوبي الشرقي
        Pair(130f, 830f),   // خلف الشجرة الغربية المتوهجة
        Pair(2265f, 860f),  // خلف الشجرة الشرقية
        Pair(1200f, 145f),  // خلف شجرة الشمال
        Pair(1200f, 1675f)  // خلف شجرة الجنوب
    )

    private var botDecisionTimer = 0f

    @Synchronized
    fun addOrUpdatePlayer(id: String, name: String, isBot: Boolean = false): PlayerState {
        val existing = players[id]
        if (existing != null) {
            existing.name = name
            return existing
        }
        val color = GameConstants.CLOAK_PALETTE[players.size % GameConstants.CLOAK_PALETTE.size]
        val angle = (players.size * 0.65)
        val spawnX = GameConstants.BELL_X + (cos(angle) * 150.0).toFloat()
        val spawnY = GameConstants.BELL_Y + 130f + (sin(angle) * 90.0).toFloat()
        val p = PlayerState(
            id = id,
            name = name,
            cloakColor = color,
            x = spawnX,
            y = spawnY,
            isBot = isBot
        )
        players[id] = p
        return p
    }

    @Synchronized
    fun addBotPlayer() {
        if (players.size >= settings.maxPlayers) return
        val botNames = listOf("حكيم", "سالم", "ليلى", "طارق", "نور", "زيد", "ريم", "فارس", "جود")
        val used = players.values.map { it.name }.toSet()
        val chosenName = botNames.firstOrNull { it !in used } ?: "لاعب_${players.size + 1}"
        addOrUpdatePlayer("bot_${UUID.randomUUID().toString().take(6)}", chosenName, isBot = true)
    }

    @Synchronized
    fun removeBots() {
        val it = players.iterator()
        while (it.hasNext()) {
            if (it.next().value.isBot) it.remove()
        }
    }

    @Synchronized
    fun startMatch(): Boolean {
        if (players.size < 5) {
            onStatusBanner("تحتاج إلى 5 لاعبين على الأقل للبدء (أضف بوتات للتجربة الفردية)")
            return false
        }

        val list = players.values.toList().shuffled()
        val count = list.size

        // إعادة ضبط الحالات
        deadBodies.clear()
        taunts.clear()
        votingResultText = ""
        winnerTitle = ""
        winnerSubtitle = ""
        bellCooldown = 10f

        list.forEachIndexed { idx, p ->
            val angle = (2.0 * Math.PI * idx) / count
            p.x = GameConstants.BELL_X + (cos(angle) * 180.0).toFloat()
            p.y = GameConstants.BELL_Y + 90f + (sin(angle) * 130.0).toFloat()
            p.vx = 0f
            p.vy = 0f
            p.isAlive = true
            p.role = Role.VILLAGER
            p.isLover = false
            p.loverPartnerId = null
            p.isProtectedTonight = false
            p.sniperAmmo = 1
            p.abilityCooldown = 6f
            p.treasureBuff = TreasureBuff.NONE
            p.votedForId = null
            p.voteTaunt = ""
        }

        // توزيع الأدوار بشكل متوازن
        var cursor = 0
        val mafiaCount = if (count >= 8) 2 else 1
        repeat(mafiaCount) {
            if (cursor < count) list[cursor++].role = Role.MAFIA
        }
        if (settings.enableSerialKiller && count >= 6 && cursor < count) {
            list[cursor++].role = Role.SERIAL_KILLER
        }
        if (settings.enableDoctor && cursor < count) {
            list[cursor++].role = Role.DOCTOR
        }
        if (settings.enableDetective && cursor < count) {
            list[cursor++].role = Role.DETECTIVE
        }
        if (settings.enableSniper && count >= 6 && cursor < count) {
            list[cursor++].role = Role.SNIPER
        }

        // اختيار العشاق (2 كفريق مستقل)
        if (settings.enableLovers && count >= 5) {
            val shuffledForLovers = list.shuffled()
            val l1 = shuffledForLovers[0]
            val l2 = shuffledForLovers[1]
            l1.isLover = true
            l1.loverPartnerId = l2.id
            l2.isLover = true
            l2.loverPartnerId = l1.id
        }

        // إخفاء الكنز للمواطنين
        val spot = treasureSpots.random()
        treasureX = spot.first
        treasureY = spot.second
        treasureActive = true

        phase = GamePhase.ROLE_REVEAL
        phaseTimer = 5.5f
        soundEffects.playPhaseShift(false)
        return true
    }

    @Synchronized
    fun updateHostSimulation(dt: Float, broadcastEvent: (String, String) -> Unit) {
        updateTaunts(dt)

        if (bellCooldown > 0f) bellCooldown = max(0f, bellCooldown - dt)

        when (phase) {
            GamePhase.LOBBY, GamePhase.GAME_OVER -> {
                moveAllPlayers(dt)
            }

            GamePhase.ROLE_REVEAL -> {
                phaseTimer -= dt
                if (phaseTimer <= 0f) {
                    phase = GamePhase.DAY
                    phaseTimer = settings.daySeconds.toFloat()
                    soundEffects.playPhaseShift(false)
                }
            }

            GamePhase.DAY -> {
                updateBots(dt, isNight = false, broadcastEvent)
                moveAllPlayers(dt)
                phaseTimer -= dt
                if (phaseTimer <= 0f) {
                    enterNight()
                }
            }

            GamePhase.NIGHT -> {
                updateBots(dt, isNight = true, broadcastEvent)
                moveAllPlayers(dt)
                phaseTimer -= dt
                if (phaseTimer <= 0f) {
                    enterDay()
                }
            }

            GamePhase.VOTING -> {
                updateBotVoting(dt)
                phaseTimer -= dt
                val alivePlayers = players.values.filter { it.isAlive }
                val allVoted = alivePlayers.isNotEmpty() && alivePlayers.all { it.votedForId != null }
                if (phaseTimer <= 0f || allVoted) {
                    resolveVoting(broadcastEvent)
                }
            }
        }
    }

    @Synchronized
    fun updateClientVisuals(dt: Float) {
        updateTaunts(dt)
        for (p in players.values) {
            if (hypot(p.vx, p.vy) > 5f) {
                p.walkCycle += dt * 10f
            } else {
                p.walkCycle = 0f
            }
        }
    }

    private fun updateTaunts(dt: Float) {
        val it = taunts.iterator()
        while (it.hasNext()) {
            val t = it.next()
            t.remainingSec -= dt
            if (t.remainingSec <= 0f) it.remove()
        }
    }

    private fun enterNight() {
        phase = GamePhase.NIGHT
        phaseTimer = settings.nightSeconds.toFloat()
        players.values.forEach {
            it.isProtectedTonight = false
            it.abilityCooldown = min(it.abilityCooldown, 4f)
        }
        soundEffects.playPhaseShift(true)
    }

    private fun enterDay() {
        phase = GamePhase.DAY
        phaseTimer = settings.daySeconds.toFloat()
        players.values.forEach { it.isProtectedTonight = false }
        soundEffects.playPhaseShift(false)
    }

    private fun moveAllPlayers(dt: Float) {
        for (p in players.values) {
            if (p.abilityCooldown > 0f) {
                p.abilityCooldown = max(0f, p.abilityCooldown - dt)
            }
            val speed = hypot(p.vx, p.vy)
            if (speed > 1f) {
                if (p.vx > 5f) p.facingRight = true
                if (p.vx < -5f) p.facingRight = false
                p.walkCycle += dt * 11f

                val nextX = p.x + p.vx * dt
                val nextY = p.y + p.vy * dt
                if (p.isAlive) {
                    p.x = resolveAxisX(p.x, p.y, nextX)
                    p.y = resolveAxisY(p.x, p.y, nextY)
                } else {
                    // الأشباح تعبر الجدران بحرية داخل حدود الخريطة
                    p.x = nextX.coerceIn(60f, GameConstants.WORLD_WIDTH - 60f)
                    p.y = nextY.coerceIn(60f, GameConstants.WORLD_HEIGHT - 60f)
                }
            } else {
                p.walkCycle = 0f
            }
        }
    }

    private fun resolveAxisX(oldX: Float, y: Float, targetX: Float): Float {
        val r = GameConstants.PLAYER_RADIUS
        for (w in walls) {
            if (targetX + r > w.left && targetX - r < w.right && y + r > w.top && y - r < w.bottom) {
                return oldX
            }
        }
        return targetX.coerceIn(60f, GameConstants.WORLD_WIDTH - 60f)
    }

    private fun resolveAxisY(x: Float, oldY: Float, targetY: Float): Float {
        val r = GameConstants.PLAYER_RADIUS
        for (w in walls) {
            if (x + r > w.left && x - r < w.right && targetY + r > w.top && targetY - r < w.bottom) {
                return oldY
            }
        }
        return targetY.coerceIn(60f, GameConstants.WORLD_HEIGHT - 60f)
    }

    @Synchronized
    fun setPlayerInput(playerId: String, normX: Float, normY: Float) {
        val p = players[playerId] ?: return
        val len = hypot(normX, normY)
        if (len < 0.08f) {
            p.vx = 0f
            p.vy = 0f
        } else {
            val scale = min(1f, len) / len
            p.vx = normX * scale * GameConstants.PLAYER_SPEED
            p.vy = normY * scale * GameConstants.PLAYER_SPEED
        }
    }

    @Synchronized
    fun addTaunt(playerId: String, text: String) {
        val p = players[playerId] ?: return
        if (text !in GameConstants.TAUNT_LIST) return
        taunts.removeAll { it.playerId == playerId }
        taunts.add(TauntBubble(playerId, text, ghostOnly = !p.isAlive, remainingSec = 3.5f))
    }

    @Synchronized
    fun performAbility(actorId: String, broadcastEvent: (String, String) -> Unit) {
        if (phase != GamePhase.NIGHT) return
        val actor = players[actorId] ?: return
        if (!actor.isAlive || actor.abilityCooldown > 0f) return

        val range = if (actor.role == Role.SNIPER) 260f else 145f
        val target = findNearestLivingTarget(actor, range, excludeMafia = (actor.role == Role.MAFIA))
            ?: return

        when (actor.role) {
            Role.MAFIA -> {
                actor.abilityCooldown = 14f
                attemptNightKill(actor, target, broadcastEvent)
            }

            Role.SERIAL_KILLER -> {
                actor.abilityCooldown = 13f
                attemptNightKill(actor, target, broadcastEvent)
            }

            Role.DOCTOR -> {
                actor.abilityCooldown = 16f
                target.isProtectedTonight = true
                broadcastEvent(actor.id, "تم منح ${target.name} درع حماية لهذه الليلة 🩺")
            }

            Role.DETECTIVE -> {
                actor.abilityCooldown = 15f
                val isDangerous = (target.role == Role.MAFIA || target.role == Role.SERIAL_KILLER)
                val verdict = if (isDangerous) "خطير ⚠️" else "مسالم 🌿"
                broadcastEvent(actor.id, "نتيجة الفحص: ${target.name} [$verdict]")
            }

            Role.SNIPER -> {
                if (actor.sniperAmmo <= 0) return
                actor.sniperAmmo = 0
                actor.abilityCooldown = 999f
                val isEvil = (target.role == Role.MAFIA || target.role == Role.SERIAL_KILLER)
                if (isEvil) {
                    killPlayer(target, leaveBody = true, broadcastEvent)
                    broadcastEvent("ALL", "🎯 طلقة قناص أصابت هدفاً شريراً!")
                } else {
                    killPlayer(target, leaveBody = true, broadcastEvent)
                    killPlayer(actor, leaveBody = true, broadcastEvent)
                    broadcastEvent("ALL", "💥 أخطأ القناص وأصاب بريئاً فسقطا معاً!")
                }
            }

            Role.VILLAGER -> Unit
        }
    }

    private fun attemptNightKill(killer: PlayerState, target: PlayerState, broadcastEvent: (String, String) -> Unit) {
        if (target.isProtectedTonight) {
            target.isProtectedTonight = false
            broadcastEvent(killer.id, "🛡️ هدفك محمي بدرع الطبيب!")
            broadcastEvent(target.id, "🛡️ أنقذك الطبيب من محاولة اغتيال!")
            return
        }
        killPlayer(target, leaveBody = true, broadcastEvent)
    }

    private fun killPlayer(victim: PlayerState, leaveBody: Boolean, broadcastEvent: (String, String) -> Unit) {
        if (!victim.isAlive) return
        victim.isAlive = false
        victim.vx = 0f
        victim.vy = 0f
        if (leaveBody) {
            deadBodies.add(
                DeadBody(
                    id = UUID.randomUUID().toString().take(8),
                    playerId = victim.id,
                    playerName = victim.name,
                    cloakColor = victim.cloakColor,
                    x = victim.x,
                    y = victim.y
                )
            )
        }

        // قاعدة العشاق: إذا مات أحدهما يسقط الآخر فوراً
        if (victim.isLover && victim.loverPartnerId != null) {
            val partner = players[victim.loverPartnerId]
            if (partner != null && partner.isAlive) {
                partner.isAlive = false
                partner.vx = 0f
                partner.vy = 0f
                if (leaveBody) {
                    deadBodies.add(
                        DeadBody(
                            id = UUID.randomUUID().toString().take(8),
                            playerId = partner.id,
                            playerName = partner.name,
                            cloakColor = partner.cloakColor,
                            x = partner.x,
                            y = partner.y
                        )
                    )
                }
                broadcastEvent("ALL", "💔 سقط ${partner.name} حزناً على فراق شريكه ${victim.name}!")
            }
        }

        checkWinConditions()
    }

    @Synchronized
    fun collectTreasure(playerId: String, broadcastEvent: (String, String) -> Unit) {
        if (!treasureActive) return
        val p = players[playerId] ?: return
        if (!p.isAlive || p.role == Role.MAFIA || p.role == Role.SERIAL_KILLER) return
        if (hypot(p.x - treasureX, p.y - treasureY) > 115f) return

        treasureActive = false
        val buff = if (Random.nextBoolean()) TreasureBuff.VOTE_SHIELD else TreasureBuff.DOUBLE_VOTE
        p.treasureBuff = buff
        broadcastEvent(p.id, "💎 عثرت على الكنز! حصلت على: ${buff.titleAr}")
    }

    @Synchronized
    fun triggerMeeting(callerId: String, isBodyReport: Boolean, broadcastEvent: (String, String) -> Unit) {
        if (phase != GamePhase.DAY && phase != GamePhase.NIGHT) return
        val caller = players[callerId] ?: return
        if (!caller.isAlive) return

        if (isBodyReport) {
            val body = deadBodies.minByOrNull { hypot(it.x - caller.x, it.y - caller.y) } ?: return
            if (hypot(body.x - caller.x, body.y - caller.y) > 155f) return
            meetingReason = "تم الإبلاغ عن جثة ${body.playerName}!"
        } else {
            if (phase != GamePhase.DAY || bellCooldown > 0f) return
            if (hypot(caller.x - GameConstants.BELL_X, caller.y - GameConstants.BELL_Y) > 155f) return
            bellCooldown = 35f
            meetingReason = "قرع ${caller.name} جرس القرية لاجتماع طارئ!"
        }

        meetingCallerName = caller.name
        votingResultText = ""
        deadBodies.clear()
        players.values.forEach {
            it.vx = 0f
            it.vy = 0f
            it.votedForId = null
            it.voteTaunt = ""
            it.isProtectedTonight = false
        }
        phase = GamePhase.VOTING
        phaseTimer = 35f
        broadcastEvent("SOUND_BELL", meetingReason)
    }

    @Synchronized
    fun submitVote(voterId: String, targetId: String, taunt: String) {
        if (phase != GamePhase.VOTING) return
        val voter = players[voterId] ?: return
        if (!voter.isAlive) return
        voter.votedForId = targetId
        if (taunt in GameConstants.TAUNT_LIST) {
            voter.voteTaunt = taunt
        }
    }

    private fun resolveVoting(broadcastEvent: (String, String) -> Unit) {
        val tally = HashMap<String, Int>()
        for (p in players.values.filter { it.isAlive }) {
            val choice = p.votedForId ?: "SKIP"
            val weight = if (choice != "SKIP" && p.treasureBuff == TreasureBuff.DOUBLE_VOTE) {
                p.treasureBuff = TreasureBuff.NONE
                2
            } else {
                1
            }
            tally[choice] = (tally[choice] ?: 0) + weight
        }

        val sorted = tally.entries.sortedByDescending { it.value }
        val top = sorted.f
