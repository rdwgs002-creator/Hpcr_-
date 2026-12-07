package com.game.greenpathmafia

import android.app.AlertDialog
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.View
import android.widget.FrameLayout
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.util.UUID
import kotlin.math.hypot

class MainActivity : AppCompatActivity() {

    private val localPlayerId = "p_${UUID.randomUUID().toString().take(8)}"
    private val soundEffects = SoundEffects()
    private lateinit var engine: GameEngine
    private lateinit var network: NetworkManager
    private lateinit var gameView: GameView
    private lateinit var ui: OverlayBundle

    private var selectedVoteTaunt = ""
    private var lastShownPhase: GamePhase? = null

    private val mainHandler = Handler(Looper.getMainLooper())
    private var runningLoop = false
    private var lastFrameMs = 0L
    private var syncAccumulator = 0f

    private val gameLoopRunnable = object : Runnable {
        override fun run() {
            if (!runningLoop) return
            val now = System.currentTimeMillis()
            val dt = ((now - lastFrameMs) / 1000f).coerceIn(0.005f, 0.08f)
            lastFrameMs = now

            if (network.isHost) {
                engine.updateHostSimulation(dt) { targetId, message ->
                    handleGameEvent(targetId, message)
                    network.broadcastToClients(JSONObject().apply {
                        put("type", "EVENT")
                        put("target", targetId)
                        put("msg", message)
                    })
                }
                syncAccumulator += dt
                if (syncAccumulator >= 0.065f) {
                    syncAccumulator = 0f
                    network.broadcastToClients(engine.exportStateJson())
                }
            } else {
                engine.updateClientVisuals(dt)
            }

            syncUiOverlays()
            gameView.tickAnimation(dt)
            mainHandler.postDelayed(this, 30L)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        engine = GameEngine(localPlayerId, soundEffects) { banner ->
            runOnUiThread { Toast.makeText(this, banner, Toast.LENGTH_SHORT).show() }
        }

        network = NetworkManager(
            onMessageReceived = { json -> handleNetworkMessage(json) },
            onConnectionStatus = { connected, msg ->
                runOnUiThread {
                    ui.lobbyStatusText.text = msg
                    if (connected && !network.isHost) {
                        network.sendToHost(JSONObject().apply {
                            put("type", "JOIN")
                            put("id", localPlayerId)
                            put("name", currentPlayerName())
                        })
                    }
                }
            }
        )

        val rootContainer = FrameLayout(this)

        gameView = GameView(
            context = this,
            engine = engine,
            soundEffects = soundEffects,
            onInputChanged = { vx, vy ->
                engine.setPlayerInput(localPlayerId, vx, vy)
                if (!network.isHost) {
                    network.sendToHost(JSONObject().apply {
                        put("type", "INPUT")
                        put("id", localPlayerId)
                        put("vx", vx.toDouble())
                        put("vy", vy.toDouble())
                    })
                }
            },
            onAbilityClicked = { sendAction("ABILITY") },
            onReportOrBellClicked = {
                val me = engine.players[localPlayerId]
                val nearBody = me != null && engine.deadBodies.any {
                    hypot(it.x - me.x, it.y - me.y) <= 155f
                }
                sendAction(if (nearBody) "REPORT" else "BELL")
            },
            onTreasureClicked = { sendAction("TREASURE") },
            onTauntSelected = { taunt ->
                engine.addTaunt(localPlayerId, taunt)
                if (network.isHost) {
                    network.broadcastToClients(JSONObject().apply {
                        put("type", "TAUNT")
                        put("id", localPlayerId)
                        put("text", taunt)
                    })
                } else {
                    sendAction("TAUNT", taunt)
                }
            },
            onRoleCardClicked = { showSecretRoleDialog() },
            onMuteToggled = {
                soundEffects.isMuted = !soundEffects.isMuted
                Toast.makeText(this, if (soundEffects.isMuted) "تم كتم الصوت" else "تم تفعيل الصوت", Toast.LENGTH_SHORT).show()
            }
        )

        rootContainer.addView(gameView)
        ui = GameOverlays.attachOverlays(
            context = this,
            root = rootContainer,
            engine = engine,
            soundEffects = soundEffects,
            isHostProvider = { network.isHost },
            onHostRoom = { myName ->
                engine.players.clear()
                engine.addOrUpdatePlayer(localPlayerId, myName)
                network.startHost(myName)
            },
            onJoinRoom = {
                engine.players.clear()
                ui.lobbyStatusText.text = "جاري البحث عن غرفة عبر نقطة الاتصال..."
                network.discoverAndJoin()
            },
            onStartMatch = {
                if (network.isHost) {
                    engine.addOrUpdatePlayer(localPlayerId, currentPlayerName())
                    engine.startMatch()
                } else {
                    Toast.makeText(this, "المضيف فقط يبدأ الجولة", Toast.LENGTH_SHORT).show()
                }
            },
            onVoteTauntPicked = { selectedVoteTaunt = it }
        )
        setContentView(rootContainer)

        val defaultName = "لاعب_${(10..99).random()}"
        engine.addOrUpdatePlayer(localPlayerId, defaultName)
        network.startHost(defaultName)

        runningLoop = true
        lastFrameMs = System.currentTimeMillis()
        mainHandler.post(gameLoopRunnable)
    }

    private fun currentPlayerName(): String {
        val raw = ui.nameEditText.text?.toString()?.trim().orEmpty()
        return raw.ifEmpty { "لاعب_${(10..99).random()}" }
    }

    private fun sendAction(action: String, extra: String = "") {
        network.sendToHost(JSONObject().apply {
            put("type", "ACTION")
            put("id", localPlayerId)
            put("action", action)
            put("extra", extra)
        })
    }

    private fun handleNetworkMessage(json: JSONObject) {
        when (json.optString("type")) {
            "STATE" -> if (!network.isHost) engine.importStateJson(json)
            "EVENT" -> handleGameEvent(json.optString("target"), json.optString("msg"))
            "TAUNT" -> {
                val id = json.optString("id")
                val text = json.optString("text")
                engine.addTaunt(id, text)
                if (network.isHost) network.broadcastToClients(json)
            }
            "JOIN" -> if (network.isHost && engine.players.size < engine.settings.maxPlayers) {
                engine.addOrUpdatePlayer(json.getString("id"), json.getString("name"))
            }
            "INPUT" -> if (network.isHost) {
                engine.setPlayerInput(
                    json.getString("id"),
                    json.optDouble("vx", 0.0).toFloat(),
                    json.optDouble("vy", 0.0).toFloat()
                )
            }
            "ACTION" -> {
                if (!network.isHost) return
                val id = json.getString("id")
                val extra = json.optString("extra", "")
                val broadcaster: (String, String) -> Unit = { targetId, msg ->
                    handleGameEvent(targetId, msg)
                    network.broadcastToClients(JSONObject().apply {
                        put("type", "EVENT")
                        put("target", targetId)
                        put("msg", msg)
                    })
                }
                when (json.optString("action")) {
                    "ABILITY" -> engine.performAbility(id, broadcaster)
                    "REPORT" -> engine.triggerMeeting(id, isBodyReport = true, broadcaster)
                    "BELL" -> engine.triggerMeeting(id, isBodyReport = false, broadcaster)
                    "TREASURE" -> engine.collectTreasure(id, broadcaster)
                    "TAUNT" -> {
                        engine.addTaunt(id, extra)
                        network.broadcastToClients(JSONObject().apply {
                            put("type", "TAUNT")
                            put("id", id)
                            put("text", extra)
                        })
                    }
                    "VOTE" -> {
                        val parts = extra.split("|", limit = 2)
                        engine.submitVote(id, parts[0], parts.getOrElse(1) { "" })
                    }
                }
            }
        }
    }

    private fun handleGameEvent(targetId: String, message: String) {
        runOnUiThread {
            if (targetId == "SOUND_BELL") {
                soundEffects.playBell()
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                return@runOnUiThread
            }
            if (targetId == "ALL" || targetId == localPlayerId) {
                if (message.contains("الكنز")) soundEffects.playTreasure()
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
            }
        }
    }

    private fun syncUiOverlays() {
        val currentPhase = engine.phase
        ui.lobbyOverlay.visibility = if (currentPhase == GamePhase.LOBBY) View.VISIBLE else View.GONE
        ui.roleRevealOverlay.visibility = if (currentPhase == GamePhase.ROLE_REVEAL) View.VISIBLE else View.GONE
        ui.votingOverlay.visibility = if (currentPhase == GamePhase.VOTING) View.VISIBLE else View.GONE
        ui.gameOverOverlay.visibility = if (currentPhase == GamePhase.GAME_OVER) View.VISIBLE else View.GONE

        if (currentPhase == GamePhase.LOBBY) {
            val names = engine.players.values.joinToString(" • ") {
                if (it.isBot) "${it.name} (بوت)" else it.name
            }
            ui.lobbyPlayersText.text = "اللاعبون (${engine.players.size}/${engine.settings.maxPlayers}): $names"
        }

        if (currentPhase == GamePhase.ROLE_REVEAL && lastShownPhase != GamePhase.ROLE_REVEAL) {
            val me = engine.players[localPlayerId]
            if (me != null) {
                ui.roleRevealTitle.text = "دورك السري: ${me.displayRoleAr()}"
                ui.roleRevealTitle.setTextColor(me.role.badgeColor)
                val partnerInfo = if (me.isLover && me.loverPartnerId != null) {
                    val partnerName = engine.players[me.loverPartnerId]?.name ?: ""
                    "\n♥ شريكك في الحب هو: $partnerName (هدفكما الفوز معاً!)"
                } else ""
                ui.roleRevealDesc.text = me.role.goalAr + partnerInfo
            }
        }

        if (currentPhase == GamePhase.VOTING) {
            ui.votingHeaderText.text = engine.meetingReason
            ui.votingTimerText.text = "وقت التصويت: ${engine.phaseTimer.toInt().coerceAtLeast(0)} ثانية"
            if (lastShownPhase != GamePhase.VOTING) {
                selectedVoteTaunt = ""
                GameOverlays.populateVotingButtons(
                    this, engine, localPlayerId, soundEffects, ui.votingListLayout,
                    { selectedVoteTaunt }
                ) { targetId, taunt ->
                    sendAction("VOTE", "$targetId|$taunt")
                }
            }
        }

        if (currentPhase == GamePhase.GAME_OVER && lastShownPhase != GamePhase.GAME_OVER) {
            ui.gameOverTitle.text = engine.winnerTitle
            val summary = engine.players.values.joinToString("\n") { "${it.name}: ${it.displayRoleAr()}" }
            ui.gameOverSub.text = "${engine.winnerSubtitle}\n\nكشف الأدوار:\n$summary"
        }

        lastShownPhase = currentPhase
    }

    private fun showSecretRoleDialog() {
        val me = engine.players[localPlayerId] ?: return
        val partnerText = if (me.isLover && me.loverPartnerId != null) {
            "\nشريكك في الحب: ${engine.players[me.loverPartnerId]?.name ?: ""}"
        } else ""
        AlertDialog.Builder(this)
            .setTitle("بطاقتك السرية: ${me.displayRoleAr()}")
            .setMessage("${me.role.goalAr}\n\nقدرة الكنز الحالية: ${me.treasureBuff.titleAr}$partnerText")
            .setPositiveButton("إخفاء", null)
            .show()
    }

    override fun onDestroy() {
        super.onDestroy()
        runningLoop = false
        mainHandler.removeCallbacks(gameLoopRunnable)
        network.stop()
    }
}
// END
