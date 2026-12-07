package com.game.greenpathmafia

import java.util.UUID
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.max
import kotlin.math.min
import kotlin.math.sin

class GameEngine(
    val localPlayerId: String,
    internal val soundEffects: SoundEffects,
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
    internal var botDecisionTimer = 0f

    val walls = listOf(
        WallRect(0f, 0f, 2400f, 45f, true), WallRect(0f, 1755f, 2400f, 1800f, true),
        WallRect(0f, 0f, 45f, 1800f, true), WallRect(2355f, 0f, 2400f, 1800f, true),
        WallRect(260f, 220f, 640f, 255f, true), WallRect(260f, 220f, 295f, 520f, true),
        WallRect(605f, 220f, 640f, 520f, true), WallRect(260f, 485f, 405f, 520f, true),
        WallRect(495f, 485f, 640f, 520f, true), WallRect(1740f, 220f, 2120f, 255f, true),
        WallRect(1740f, 220f, 1775f, 520f, true), WallRect(2085f, 220f, 2120f, 520f, true),
        WallRect(1740f, 485f, 1885f, 520f, true), WallRect(1975f, 485f, 2120f, 520f, true),
        WallRect(280f, 1260f, 425f, 1295f, true), WallRect(515f, 1260f, 660f, 1295f, true),
        WallRect(280f, 1260f, 315f, 1560f, true), WallRect(625f, 1260f, 660f, 1560f, true),
        WallRect(280f, 1525f, 660f, 1560f, true), WallRect(1740f, 1260f, 1885f, 1295f, true),
        WallRect(1975f, 1260f, 2120f, 1295f, true), WallRect(1740f, 1260f, 1775f, 1560f, true),
        WallRect(2085f, 1260f, 2120f, 1560f, true), WallRect(1740f, 1525f, 2120f, 1560f, true),
        WallRect(920f, 320f, 1080f, 360f, true), WallRect(1320f, 320f, 1480f, 360f, true),
        WallRect(880f, 1380f, 1060f, 1420f, true), WallRect(1340f, 1380f, 1520f, 1420f, true)
    )

    val trees = listOf(
        TreeProp(155f, 170f, 54f, true), TreeProp(760f, 230f, 48f, false),
        TreeProp(1200f, 210f, 56f, true), TreeProp(1620f, 240f, 46f, false),
        TreeProp(2235f, 180f, 55f, true), TreeProp(160f, 890f, 58f, true),
        TreeProp(760f, 840f, 45f, false), TreeProp(1640f, 880f, 48f, true),
        TreeProp(2230f, 920f, 56f, false), TreeProp(165f, 1630f, 54f, true),
        TreeProp(780f, 1620f, 50f, false), TreeProp(1200f, 1610f, 58f, true),
        TreeProp(1630f, 1630f, 48f, false), TreeProp(2235f, 1640f, 55f, true)
    )

    private val treasureSpots = listOf(
        Pair(345f, 315f), Pair(2035f, 315f), Pair(355f, 1475f), Pair(2035f, 1475f),
        Pair(130f, 830f), Pair(2265f, 860f), Pair(1200f, 145f), Pair(1200f, 1675f)
    )

    @Synchronized
    fun addOrUpdatePlayer(id: String, name: String, isBot: Boolean = false): PlayerState {
        players[id]?.let { it.name = name; return it }
        val color = GameConstants.CLOAK_PALETTE[players.size % GameConstants.CLOAK_PALETTE.size]
        val angle = players.size * 0.65
        val p = PlayerState(
            id = id, name = name, cloakColor = color,
            x = GameConstants.BELL_X + (cos(angle) * 150.0).toFloat(),
            y = GameConstants.BELL_Y + 130f + (sin(angle) * 90.0).toFloat(),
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
        val chosen = botNames.firstOrNull { it !in used } ?: "لاعب_${players.size + 1}"
        addOrUpdatePlayer("bot_${UUID.randomUUID().toString().take(6)}", chosen, isBot = true)
    }

    @Synchronized
    fun startMatch(): Boolean {
        if (players.size < 5) {
            onStatusBanner("تحتاج إلى 5 لاعبين على الأقل للبدء (أضف بوتات للتجربة الفردية)")
            return false
        }
        val list = players.values.toList().shuffled()
        val count = list.size
        deadBodies.clear(); taunts.clear()
        votingResultText = ""; winnerTitle = ""; winnerSubtitle = ""; bellCooldown = 10f

        list.forEachIndexed { idx, p ->
            val angle = (2.0 * Math.PI * idx) / count
            p.x = GameConstants.BELL_X + (cos(angle) * 180.0).toFloat()
            p.y = GameConstants.BELL_Y + 90f + (sin(angle) * 130.0).toFloat()
            p.vx = 0f; p.vy = 0f; p.isAlive = true; p.role = Role.VILLAGER
            p.isLover = false; p.loverPartnerId = null; p.isProtectedTonight = false
            p.sniperAmmo = 1; p.abilityCooldown = 6f; p.treasureBuff = TreasureBuff.NONE
            p.votedForId = null; p.voteTaunt = ""
        }

        var cursor = 0
        repeat(if (count >= 8) 2 else 1) { if (cursor < count) list[cursor++].role = Role.MAFIA }
        if (settings.enableSerialKiller && count >= 6 && cursor < count) list[cursor++].role = Role.SERIAL_KILLER
        if (settings.enableDoctor && cursor < count) list[cursor++].role = Role.DOCTOR
        if (settings.enableDetective && cursor < count) list[cursor++].role = Role.DETECTIVE
        if (settings.enableSniper && count >= 6 && cursor < count) list[cursor++].role = Role.SNIPER

        if (settings.enableLovers && count >= 5) {
            val l = list.shuffled()
            l[0].isLover = true; l[0].loverPartnerId = l[1].id
            l[1].isLover = true; l[1].loverPartnerId = l[0].id
        }

        val spot = treasureSpots.random()
        treasureX = spot.first; treasureY = spot.second; treasureActive = true
        phase = GamePhase.ROLE_REVEAL; phaseTimer = 5.5f
        soundEffects.playPhaseShift(false)
        return true
    }

    @Synchronized
    fun updateHostSimulation(dt: Float, broadcastEvent: (String, String) -> Unit) {
        updateTaunts(dt)
        if (bellCooldown > 0f) bellCooldown = max(0f, bellCooldown - dt)
        when (phase) {
            GamePhase.LOBBY, GamePhase.GAME_OVER -> moveAllPlayers(dt)
            GamePhase.ROLE_REVEAL -> {
                phaseTimer -= dt
                if (phaseTimer <= 0f) { phase = GamePhase.DAY; phaseTimer = settings.daySeconds.toFloat(); soundEffects.playPhaseShift(false) }
            }
            GamePhase.DAY -> {
                updateBots(dt, isNight = false, broadcastEvent); moveAllPlayers(dt); phaseTimer -= dt
                if (phaseTimer <= 0f) enterNight()
            }
            GamePhase.NIGHT -> {
                updateBots(dt, isNight = true, broadcastEvent); moveAllPlayers(dt); phaseTimer -= dt
                if (phaseTimer <= 0f) enterDay()
            }
            GamePhase.VOTING -> {
                updateBotVoting(); phaseTimer -= dt
                val alive = players.values.filter { it.isAlive }
                if (phaseTimer <= 0f || (alive.isNotEmpty() && alive.all { it.votedForId != null })) resolveVoting(broadcastEvent)
            }
        }
    }

    @Synchronized
    fun updateClientVisuals(dt: Float) {
        updateTaunts(dt)
        for (p in players.values) p.walkCycle = if (hypot(p.vx, p.vy) > 5f) p.walkCycle + dt * 10f else 0f
    }

    private fun updateTaunts(dt: Float) {
        val it = taunts.iterator()
        while (it.hasNext()) { val t = it.next(); t.remainingSec -= dt; if (t.remainingSec <= 0f) it.remove() }
    }

    private fun enterNight() {
        phase = GamePhase.NIGHT; phaseTimer = settings.nightSeconds.toFloat()
        players.values.forEach { it.isProtectedTonight = false; it.abilityCooldown = min(it.abilityCooldown, 4f) }
        soundEffects.playPhaseShift(true)
    }

    private fun enterDay() {
        phase = GamePhase.DAY; phaseTimer = settings.daySeconds.toFloat()
        players.values.forEach { it.isProtectedTonight = false }
        soundEffects.playPhaseShift(false)
    }

    private fun moveAllPlayers(dt: Float) {
        for (p in players.values) {
            if (p.abilityCooldown > 0f) p.abilityCooldown = max(0f, p.abilityCooldown - dt)
            if (hypot(p.vx, p.vy) > 1f) {
                if (p.vx > 5f) p.facingRight = true; if (p.vx < -5f) p.facingRight = false
                p.walkCycle += dt * 11f
                val nx = p.x + p.vx * dt; val ny = p.y + p.vy * dt
                if (p.isAlive) { p.x = resolveAxisX(p.x, p.y, nx); p.y = resolveAxisY(p.x, p.y, ny) }
                else { p.x = nx.coerceIn(60f, GameConstants.WORLD_WIDTH - 60f); p.y = ny.coerceIn(60f, GameConstants.WORLD_HEIGHT - 60f) }
            } else p.walkCycle = 0f
        }
    }

    private fun resolveAxisX(oldX: Float, y: Float, targetX: Float): Float {
        val r = GameConstants.PLAYER_RADIUS
        for (w in walls) if (targetX + r > w.left && targetX - r < w.right && y + r > w.top && y - r < w.bottom) return oldX
        return targetX.coerceIn(60f, GameConstants.WORLD_WIDTH - 60f)
    }

    private fun resolveAxisY(x: Float, oldY: Float, targetY: Float): Float {
        val r = GameConstants.PLAYER_RADIUS
        for (w in walls) if (x + r > w.left && x - r < w.right && targetY + r > w.top && targetY - r < w.bottom) return oldY
        return targetY.coerceIn(60f, GameConstants.WORLD_HEIGHT - 60f)
    }

    @Synchronized
    fun setPlayerInput(playerId: String, normX: Float, normY: Float) {
        val p = players[playerId] ?: return
        val len = hypot(normX, normY)
        if (len < 0.08f) { p.vx = 0f; p.vy = 0f }
        else { val s = min(1f, len) / len; p.vx = normX * s * GameConstants.PLAYER_SPEED; p.vy = normY * s * GameConstants.PLAYER_SPEED }
    }

    @Synchronized
    fun addTaunt(playerId: String, text: String) {
        val p = players[playerId] ?: return
        if (text !in GameConstants.TAUNT_LIST) return
        taunts.removeAll { it.playerId == playerId }
        taunts.add(TauntBubble(playerId, text, ghostOnly = !p.isAlive, remainingSec = 3.5f))
    }
}
// END_ENGINE
