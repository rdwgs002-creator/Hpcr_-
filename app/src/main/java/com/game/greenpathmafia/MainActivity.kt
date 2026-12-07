package com.game.greenpathmafia

import android.app.AlertDialog
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.Gravity
import android.view.View
import android.widget.Button
import android.widget.CheckBox
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import org.json.JSONObject
import java.util.UUID

class MainActivity : AppCompatActivity() {

    private val localPlayerId = "p_${UUID.randomUUID().toString().take(8)}"
    private val soundEffects = SoundEffects()
    private lateinit var engine: GameEngine
    private lateinit var network: NetworkManager
    private lateinit var gameView: GameView

    private lateinit var rootContainer: FrameLayout
    private lateinit var lobbyOverlay: LinearLayout
    private lateinit var roleRevealOverlay: LinearLayout
    private lateinit var votingOverlay: LinearLayout
    private lateinit var gameOverOverlay: LinearLayout

    private lateinit var lobbyPlayersText: TextView
    private lateinit var lobbyStatusText: TextView
    private lateinit var roleRevealTitle: TextView
    private lateinit var roleRevealDesc: TextView
    private lateinit var votingHeaderText: TextView
    private lateinit var votingTimerText: TextView
    private lateinit var votingListLayout: LinearLayout
    private lateinit var gameOverTitle: TextView
    private lateinit var gameOverSub: TextView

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
                    if (network.isHost) {
                        network.broadcastToClients(JSONObject().apply {
                            put("type", "EVENT")
                            put("target", targetId)
                            put("msg", message)
                        })
                    }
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
                    lobbyStatusText.text = msg
                    if (connected && !network.isHost) {
                        val name = findPlayerNameInput()
                        network.sendToHost(JSONObject().apply {
                            put("type", "JOIN")
                            put("id", localPlayerId)
                            put("name", name)
                        })
                    }
                }
            }
        )

        rootContainer = FrameLayout(this)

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
            onAbilityClicked = {
                sendAction("ABILITY")
            },
            onReportOrBellClicked = {
                val me = engine.players[localPlayerId]
                val nearBody = me != null && engine.deadBodies.any {
                    kotlin.math.hypot(it.x - me.x, it.y - me.y) <= 155f
                }
                sendAction(if (nearBody) "REPORT" else "BELL")
            },
            onTreasureClicked = {
                sendAction("TREASURE")
            },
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
        buildLobbyOverlay()
        buildRoleRevealOverlay()
        buildVotingOverlay()
        buildGameOverOverlay()
        setContentView(rootContainer)

        // بدء الردهة المحلية تلقائياً
        val defaultName = "لاعب_${(10..99).random()}"
        engine.addOrUpdatePlayer(localPlayerId, defaultName)
        network.startHost(defaultName)

        runningLoop = true
        lastFrameMs = System.currentTimeMillis()
        mainHandler.post(gameLoopRunnable)
    }

    private fun sendAction(action: String, extra: String = "") {
        val json = JSONObject().apply {
            put("type", "ACTION")
            put("id", localPlayerId)
            put("action", action)
            put("extra", extra)
        }
        network.sendToHost(json)
    }

    private fun handleNetworkMessage(json: JSONObject) {
        when (json.optString("type")) {
            "STATE" -> {
                if (!network.isHost) engine.importStateJson(json)
            }

            "EVENT" -> {
                handleGameEvent(json.optString("target"), json.optString("msg"))
            }

            "TAUNT" -> {
                val id = json.optString("id")
                val text = json.optString("text")
                engine.addTaunt(id, text)
                if (network.isHost) {
                    network.broadcastToClients(json)
                }
            }

            "JOIN" -> {
                if (network.isHost) {
                    if (engine.players.size < engine.settings.maxPlayers) {
                        engine.addOrUpdatePlayer(json.getString("id"), json.getString("name"))
                    }
                }
            }

            "INPUT" -> {
                if (network.isHost) {
                    engine.setPlayerInput(
                        json.getString("id"),
                        json.optDouble("vx", 0.0).toFloat(),
                        json.optDouble("vy", 0.0).toFloat()
                    )
                }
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
        lobbyOverlay.visibility = if (currentPhase == GamePhase.LOBBY) View.VISIBLE else View.GONE
        roleRevealOverlay.visibility = if (currentPhase == GamePhase.ROLE_REVEAL) View.VISIBLE else View.GONE
        votingOverlay.visibility = if (currentPhase == GamePhase.VOTING) View.VISIBLE else View.GONE
        gameOverOverlay.visibility = if (currentPhase == GamePhase.GAME_OVER) View.VISIBLE else View.GONE

        if (currentPhase == GamePhase.LOBBY) {
            val names = engine.players.values.joinToString(" • ") {
                if (it.isBot) "${it.name} (بوت)" else it.name
            }
            lobbyPlayersText.text = "اللاعبون (${engine.players.size}/${engine.settings.maxPlayers}): $names"
        }

        if (currentPhase == GamePhase.ROLE_REVEAL && lastShownPhase != GamePhase.ROLE_REVEAL) {
            val me = engine.players[localPlayerId]
            if (me != null) {
                roleRevealTitle.text = "دورك السري: ${me.displayRoleAr()}"
                roleRevealTitle.setTextColor(me.role.badgeColor)
                val partnerInfo = if (me.isLover && me.loverPartnerId != null) {
                    val partnerName = engine.players[me.loverPartnerId]?.name ?: ""
                    "\n♥ شريكك في الحب هو: $partnerName (هدفكما الفوز معاً!)"
                } else ""
                roleRevealDesc.text = me.role.goalAr + partnerInfo
            }
        }

        if (currentPhase == GamePhase.VOTING) {
            votingHeaderText.text = engine.meetingReason
            votingTimerText.text = "وقت التصويت: ${engine.phaseTimer.toInt().coerceAtLeast(0)} ثانية"
            if (lastShownPhase != GamePhase.VOTING) {
                selectedVoteTaunt = ""
                populateVotingButtons()
            }
        }

        if (currentPhase == GamePhase.GAME_OVER && lastShownPhase != GamePhase.GAME_OVER) {
            gameOverTitle.text = engine.winnerTitle
            val summary = engine.players.values.joinToString("\n") {
                "${it.name}: ${it.displayRoleAr()}"
            }
            gameOverSub.text = "${engine.winnerSubtitle}\n\nكشف الأدوار:\n$summary"
        }

        lastShownPhase = currentPhase
    }

    private var nameEditText: EditText? = null
    private fun findPlayerNameInput(): String {
        val raw = nameEditText?.text?.toString()?.trim().orEmpty()
        return raw.ifEmpty { "لاعب_${(10..99).random()}" }
    }

    private fun buildLobbyOverlay() {
        lobbyOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#B806140F"))
            setPadding(36, 24, 36, 24)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createGlassCardDrawable()
            setPadding(36, 28, 36, 28)
        }

        val title = TextView(this).apply {
            text = "مافيا_ Hpcr"
            textSize = 26f
            setTextColor(Color.parseColor("#A5D6A7"))
            gravity = Gravity.CENTER
        }
        card.addView(title)

        // إدخال اسم اللاعب وأزرار الغرفة
        val topRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }

        nameEditText = EditText(this).apply {
            hint = "اكتب اسمك..."
            setText("لاعب_${(10..99).random()}")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#80CBC4"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f)
        }
        topRow.addView(nameEditText)

        val btnHost = createStyledButton("إنشاء غرفة (Hotspot)", "#2E7D32") {
            val myName = findPlayerNameInput()
            engine.players.clear()
            engine.addOrUpdatePlayer(localPlayerId, myName)
            network.startHost(myName)
        }
        topRow.addView(btnHost)

        val btnJoin = createStyledButton("انضمام لغرفة", "#1565C0") {
            val myName = findPlayerNameInput()
            engine.players.clear()
            lobbyStatusText.text = "جاري البحث عن غرفة عبر نقطة الاتصال..."
            network.discoverAndJoin()
        }
        topRow.addView(btnJoin)
        card.addView(topRow)

        lobbyStatusText = TextView(this).apply {
            text = "جاهز: شغّل نقطة الاتصال (Hotspot) لينضم أصدقاؤك أوفلاين"
            setTextColor(Color.parseColor("#80CBC4"))
            textSize = 14f
        }
        card.addView(lobbyStatusText)

        // شريط عدد اللاعبين (5 إلى 10)
        val countLabel = TextView(this).apply {
            text = "الحد الأقصى للاعبين: ${engine.settings.maxPlayers} (من 5 إلى 10)"
            setTextColor(Color.WHITE)
            textSize = 15f
        }
        card.addView(countLabel)

        val seekBar = SeekBar(this).apply {
            max = 5
            progress = 3 // يساوي 8 لاعبين
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    engine.settings.maxPlayers = 5 + progress
                    countLabel.text = "الحد الأقصى للاعبين: ${engine.settings.maxPlayers} (من 5 إلى 10)"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        }
        card.addView(seekBar)

        // مفاتيح الأدوار الخاصة
        val rolesRow = LinearLayout(this).apply { orientation = LinearLayout.HORIZONTAL }
        rolesRow.addView(createRoleToggle("السفاح", engine.settings.enableSerialKiller) { engine.settings.enableSerialKiller = it })
        rolesRow.addView(createRoleToggle("القناص", engine.settings.enableSniper) { engine.settings.enableSniper = it })
        rolesRow.addView(createRoleToggle("العشاق", engine.settings.enableLovers) { engine.settings.enableLovers = it })
        rolesRow.addView(createRoleToggle("الطبيب", engine.settings.enableDoctor) { engine.settings.enableDoctor = it })
        rolesRow.addView(createRoleToggle("المحقق", engine.settings.enableDetective) { engine.settings.enableDetective = it })
        card.addView(rolesRow)

        lobbyPlayersText = TextView(this).apply {
            text = "اللاعبون: ..."
            setTextColor(Color.parseColor("#C8E6C9"))
            textSize = 14f
            setPadding(0, 8, 0, 12)
        }
        card.addView(lobbyPlayersText)

        // أزرار التجربة وبدء الجولة
        val bottomRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        bottomRow.addView(createStyledButton("+ إضافة بوت (للتجربة)", "#455A64") {
            if (network.isHost) engine.addBotPlayer()
        })
        bottomRow.addView(createStyledButton("بدء الجولة الآن", "#00897B") {
            if (network.isHost) {
                engine.addOrUpdatePlayer(localPlayerId, findPlayerNameInput())
                engine.startMatch()
            } else {
                Toast.makeText(this, "المضيف فقط يبدأ الجولة", Toast.LENGTH_SHORT).show()
            }
        })
        card.addView(bottomRow)

        val scroll = ScrollView(this).apply { addView(card) }
        lobbyOverlay.addView(scroll)
        rootContainer.addView(lobbyOverlay)
    }

    private fun buildRoleRevealOverlay() {
        roleRevealOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#E6040E0A"))
            visibility = View.GONE
            setPadding(48, 32, 48, 32)
        }
        roleRevealTitle = TextView(this).apply {
            textSize = 30f
            gravity = Gravity.CENTER
        }
        roleRevealDesc = TextView(this).apply {
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }
        roleRevealOverlay.addView(roleRevealTitle)
        roleRevealOverlay.addView(roleRevealDesc)
        rootContainer.addView(roleRevealOverlay)
    }

    private fun buildVotingOverlay() {
        votingOverlay = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#D9061510"))
            visibility = View.GONE
            setPadding(42, 24, 42, 24)
        }

        val card = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            background = createGlassCardDrawable()
            setPadding(30, 24, 30, 24)
        }

        votingHeaderText = TextView(this).apply {
            textSize = 20f
            setTextColor(Color.parseColor("#FFD54F"))
            gravity = Gravity.CENTER
        }
        votingTimerText = TextView(this).apply {
            textSize = 15f
            setTextColor(Color.parseColor("#A5D6A7"))
            gravity = Gravity.CENTER
        }
        card.addView(votingHeaderText)
        card.addView(votingTimerText)

        // اختيار عبارة ساخرة مع التصويت
        val tauntRow = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        for (t in GameConstants.TAUNT_LIST) {
            tauntRow.addView(createStyledButton(t, "#263238") {
                selectedVoteTaunt = t
                soundEffects.playTaunt()
                Toast.makeText(this, "سيُرفق مع صوتك: $t", Toast.LENGTH_SHORT).show()
            })
        }
        card.addView(tauntRow)

        votingListLayout = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL }
        val scroll = ScrollView(this).apply {
   
