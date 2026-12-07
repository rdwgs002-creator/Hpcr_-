package com.game.greenpathmafia

import java.util.UUID
import kotlin.math.hypot
import kotlin.random.Random

fun GameEngine.performAbility(actorId: String, broadcastEvent: (String, String) -> Unit) = synchronized(this) {
    if (phase != GamePhase.NIGHT) return@synchronized
    val actor = players[actorId] ?: return@synchronized
    if (!actor.isAlive || actor.abilityCooldown > 0f) return@synchronized

    val range = if (actor.role == Role.SNIPER) 260f else 145f
    val target = findNearestLivingTarget(actor, range, excludeMafia = (actor.role == Role.MAFIA)) ?: return@synchronized

    when (actor.role) {
        Role.MAFIA -> { actor.abilityCooldown = 14f; attemptNightKill(actor, target, broadcastEvent) }
        Role.SERIAL_KILLER -> { actor.abilityCooldown = 13f; attemptNightKill(actor, target, broadcastEvent) }
        Role.DOCTOR -> {
            actor.abilityCooldown = 16f; target.isProtectedTonight = true
            broadcastEvent(actor.id, "تم منح ${target.name} درع حماية لهذه الليلة 🩺")
        }
        Role.DETECTIVE -> {
            actor.abilityCooldown = 15f
            val evil = target.role == Role.MAFIA || target.role == Role.SERIAL_KILLER
            broadcastEvent(actor.id, "نتيجة الفحص: ${target.name} [${if (evil) "خطير ⚠️" else "مسالم 🌿"}]")
        }
        Role.SNIPER -> {
            if (actor.sniperAmmo <= 0) return@synchronized
            actor.sniperAmmo = 0; actor.abilityCooldown = 999f
            val evil = target.role == Role.MAFIA || target.role == Role.SERIAL_KILLER
            killPlayer(target, leaveBody = true, broadcastEvent)
            if (evil) broadcastEvent("ALL", "🎯 طلقة قناص أصابت هدفاً شريراً!")
            else { killPlayer(actor, leaveBody = true, broadcastEvent); broadcastEvent("ALL", "💥 أخطأ القناص وأصاب بريئاً فسقطا معاً!") }
        }
        Role.VILLAGER -> Unit
    }
}

private fun GameEngine.attemptNightKill(killer: PlayerState, target: PlayerState, broadcastEvent: (String, String) -> Unit) {
    if (target.isProtectedTonight) {
        target.isProtectedTonight = false
        broadcastEvent(killer.id, "🛡️ هدفك محمي بدرع الطبيب!")
        broadcastEvent(target.id, "🛡️ أنقذك الطبيب من محاولة اغتيال!")
        return
    }
    killPlayer(target, leaveBody = true, broadcastEvent)
}

internal fun GameEngine.killPlayer(victim: PlayerState, leaveBody: Boolean, broadcastEvent: (String, String) -> Unit) {
    if (!victim.isAlive) return
    victim.isAlive = false; victim.vx = 0f; victim.vy = 0f
    if (leaveBody) deadBodies.add(DeadBody(UUID.randomUUID().toString().take(8), victim.id, victim.name, victim.cloakColor, victim.x, victim.y))

    if (victim.isLover && victim.loverPartnerId != null) {
        val partner = players[victim.loverPartnerId]
        if (partner != null && partner.isAlive) {
            partner.isAlive = false; partner.vx = 0f; partner.vy = 0f
            if (leaveBody) deadBodies.add(DeadBody(UUID.randomUUID().toString().take(8), partner.id, partner.name, partner.cloakColor, partner.x, partner.y))
            broadcastEvent("ALL", "💔 سقط ${partner.name} حزناً على فراق شريكه ${victim.name}!")
        }
    }
    checkWinConditions()
}

fun GameEngine.collectTreasure(playerId: String, broadcastEvent: (String, String) -> Unit) = synchronized(this) {
    if (!treasureActive) return@synchronized
    val p = players[playerId] ?: return@synchronized
    if (!p.isAlive || p.role == Role.MAFIA || p.role == Role.SERIAL_KILLER) return@synchronized
    if (hypot(p.x - treasureX, p.y - treasureY) > 115f) return@synchronized
    treasureActive = false
    val buff = if (Random.nextBoolean()) TreasureBuff.VOTE_SHIELD else TreasureBuff.DOUBLE_VOTE
    p.treasureBuff = buff
    broadcastEvent(p.id, "💎 عثرت على الكنز! حصلت على: ${buff.titleAr}")
}

fun GameEngine.triggerMeeting(callerId: String, isBodyReport: Boolean, broadcastEvent: (String, String) -> Unit) = synchronized(this) {
    if (phase != GamePhase.DAY && phase != GamePhase.NIGHT) return@synchronized
    val caller = players[callerId] ?: return@synchronized
    if (!caller.isAlive) return@synchronized

    if (isBodyReport) {
        val body = deadBodies.minByOrNull { hypot(it.x - caller.x, it.y - caller.y) } ?: return@synchronized
        if (hypot(body.x - caller.x, body.y - caller.y) > 155f) return@synchronized
        meetingReason = "تم الإبلاغ عن جثة ${body.playerName}!"
    } else {
        if (phase != GamePhase.DAY || bellCooldown > 0f) return@synchronized
        if (hypot(caller.x - GameConstants.BELL_X, caller.y - GameConstants.BELL_Y) > 155f) return@synchronized
        bellCooldown = 35f
        meetingReason = "قرع ${caller.name} جرس القرية لاجتماع طارئ!"
    }

    meetingCallerName = caller.name; votingResultText = ""; deadBodies.clear()
    players.values.forEach { it.vx = 0f; it.vy = 0f; it.votedForId = null; it.voteTaunt = ""; it.isProtectedTonight = false }
    phase = GamePhase.VOTING; phaseTimer = 35f
    broadcastEvent("SOUND_BELL", meetingReason)
}

fun GameEngine.submitVote(voterId: String, targetId: String, taunt: String) = synchronized(this) {
    if (phase != GamePhase.VOTING) return@synchronized
    val voter = players[voterId] ?: return@synchronized
    if (!voter.isAlive) return@synchronized
    voter.votedForId = targetId
    if (taunt in GameConstants.TAUNT_LIST) voter.voteTaunt = taunt
}

internal fun GameEngine.resolveVoting(broadcastEvent: (String, String) -> Unit) {
    val tally = HashMap<String, Int>()
    for (p in players.values.filter { it.isAlive }) {
        val choice = p.votedForId ?: "SKIP"
        val weight = if (choice != "SKIP" && p.treasureBuff == TreasureBuff.DOUBLE_VOTE) { p.treasureBuff = TreasureBuff.NONE; 2 } else 1
        tally[choice] = (tally[choice] ?: 0) + weight
    }
    val sorted = tally.entries.sortedByDescending { it.value }
    val top = sorted.firstOrNull(); val second = sorted.getOrNull(1)

    if (top == null || top.key == "SKIP" || (second != null && top.value == second.value)) {
        votingResultText = "انتهى التصويت بالتعادل أو التخطي — لم يُطرد أحد."
    } else {
        val victim = players[top.key]
        if (victim != null && victim.isAlive) {
            if (victim.treasureBuff == TreasureBuff.VOTE_SHIELD) {
                victim.treasureBuff = TreasureBuff.NONE
                votingResultText = "🛡️ نجا ${victim.name} من الطرد بفضل درع الكنز!"
            } else {
                votingResultText = "⚖️ قررت القرية طرد ${victim.name} (${victim.displayRoleAr()})."
                killPlayer(victim, leaveBody = false, broadcastEvent)
            }
        }
    }
    if (phase != GamePhase.GAME_OVER) { phase = GamePhase.DAY; phaseTimer = settings.daySeconds.toFloat(); broadcastEvent("ALL", votingResultText) }
}

private fun GameEngine.checkWinConditions() {
    val alive = players.values.filter { it.isAlive }
    if (alive.isEmpty()) { endGame("تعادل!", "لم ينجُ أحد في القرية."); return }
    val aliveLovers = alive.filter { it.isLover }
    if (aliveLovers.size == 2 && alive.size <= 3) { endGame("♥ انتصار العشاق!", "بقي ${aliveLovers[0].name} و ${aliveLovers[1].name} معاً حتى النهاية!"); return }
    val aliveSK = alive.count { it.role == Role.SERIAL_KILLER }
    if (aliveSK == 1 && alive.size == 1) { endGame("🗡️ انتصار السفاح الهمجي!", "قضى ${alive.first().name} على الجميع وبقي وحيداً!"); return }
    val aliveMafia = alive.count { it.role == Role.MAFIA }
    if (aliveMafia > 0 && aliveSK == 0 && aliveMafia >= (alive.size - aliveMafia)) { endGame("🩸 انتصار المافيا!", "سيطرت المافيا على القرية الأثرية."); return }
    if (aliveMafia == 0 && aliveSK == 0) endGame("🌿 انتصار أهل القرية!", "تم تطهير القرية من جميع الأشرار!")
}

private fun GameEngine.endGame(title: String, subtitle: String) {
    phase = GamePhase.GAME_OVER; winnerTitle = title; winnerSubtitle = subtitle; soundEffects.playBell()
}

fun GameEngine.findNearestLivingTarget(actor: PlayerState, maxDist: Float, excludeMafia: Boolean): PlayerState? {
    return players.values
        .filter { it.id != actor.id && it.isAlive && !(excludeMafia && it.role == Role.MAFIA) && hypot(it.x - actor.x, it.y - actor.y) <= maxDist }
        .minByOrNull { hypot(it.x - actor.x, it.y - actor.y) }
}
// END_ACTIONS
