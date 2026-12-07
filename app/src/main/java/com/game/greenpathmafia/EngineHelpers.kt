package com.game.greenpathmafia

import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.cos
import kotlin.math.hypot
import kotlin.math.sin
import kotlin.random.Random

internal fun GameEngine.updateBots(dt: Float, isNight: Boolean, broadcastEvent: (String, String) -> Unit) {
    botDecisionTimer -= dt
    if (botDecisionTimer > 0f) return
    botDecisionTimer = 1.4f
    for (bot in players.values.filter { it.isBot && it.isAlive }) {
        val angle = Random.nextDouble(0.0, Math.PI * 2.0)
        if (Random.nextFloat() > 0.22f) {
            bot.vx = (cos(angle) * GameConstants.PLAYER_SPEED * 0.85).toFloat()
            bot.vy = (sin(angle) * GameConstants.PLAYER_SPEED * 0.85).toFloat()
        } else { bot.vx = 0f; bot.vy = 0f }
        if (Random.nextFloat() < 0.06f) addTaunt(bot.id, GameConstants.TAUNT_LIST.random())
        if (isNight && bot.abilityCooldown <= 0f) performAbility(bot.id, broadcastEvent)
        else if (!isNight && deadBodies.isNotEmpty() && Random.nextFloat() < 0.35f) {
            val body = deadBodies.first()
            if (hypot(bot.x - body.x, bot.y - body.y) < 150f) triggerMeeting(bot.id, true, broadcastEvent)
        }
    }
}

internal fun GameEngine.updateBotVoting() {
    if (phaseTimer >= 26f) return
    val alive = players.values.filter { it.isAlive }
    for (bot in alive.filter { it.isBot && it.votedForId == null }) {
        val candidates = alive.filter { it.id != bot.id && !(bot.isLover && it.id == bot.loverPartnerId) }
        val choice = if (candidates.isNotEmpty() && Random.nextFloat() > 0.25f) candidates.random().id else "SKIP"
        submitVote(bot.id, choice, if (Random.nextFloat() < 0.35f) GameConstants.TAUNT_LIST.random() else "")
    }
}

fun GameEngine.exportStateJson(): JSONObject = synchronized(this) {
    JSONObject().apply {
        put("type", "STATE"); put("phase", phase.name); put("timer", phaseTimer.toDouble())
        put("bellCd", bellCooldown.toDouble()); put("tx", treasureX.toDouble()); put("ty", treasureY.toDouble())
        put("tActive", treasureActive); put("mCaller", meetingCallerName); put("mReason", meetingReason)
        put("vRes", votingResultText); put("wTitle", winnerTitle); put("wSub", winnerSubtitle)
        put("settings", settings.toJson())
        put("players", GameConstants.serializeList(players.values.map { it.toJson() }))
        put("bodies", GameConstants.serializeList(deadBodies.map { it.toJson() }))
    }
}

fun GameEngine.importStateJson(obj: JSONObject) = synchronized(this) {
    val oldPhase = phase
    phase = GamePhase.valueOf(obj.optString("phase", GamePhase.LOBBY.name))
    if (oldPhase != phase) {
        when (phase) {
            GamePhase.NIGHT -> soundEffects.playPhaseShift(true)
            GamePhase.DAY -> soundEffects.playPhaseShift(false)
            GamePhase.VOTING -> soundEffects.playBell()
            else -> Unit
        }
    }
    phaseTimer = obj.optDouble("timer", 0.0).toFloat()
    bellCooldown = obj.optDouble("bellCd", 0.0).toFloat()
    treasureX = obj.optDouble("tx", 420.0).toFloat()
    treasureY = obj.optDouble("ty", 340.0).toFloat()
    treasureActive = obj.optBoolean("tActive", false)
    meetingCallerName = obj.optString("mCaller", "")
    meetingReason = obj.optString("mReason", "")
    votingResultText = obj.optString("vRes", "")
    winnerTitle = obj.optString("wTitle", "")
    winnerSubtitle = obj.optString("wSub", "")
    obj.optJSONObject("settings")?.let { settings = GameSettings.fromJson(it) }

    val pArr = obj.optJSONArray("players") ?: JSONArray()
    val incomingIds = HashSet<String>()
    for (i in 0 until pArr.length()) {
        val incoming = PlayerState.fromJson(pArr.getJSONObject(i))
        incomingIds.add(incoming.id)
        val prevWalk = players[incoming.id]?.walkCycle ?: 0f
        players[incoming.id] = incoming.copy(walkCycle = prevWalk)
    }
    players.keys.retainAll(incomingIds)
    deadBodies.clear()
    val bArr = obj.optJSONArray("bodies") ?: JSONArray()
    for (i in 0 until bArr.length()) deadBodies.add(DeadBody.fromJson(bArr.getJSONObject(i)))
}
// END_HELPERS
