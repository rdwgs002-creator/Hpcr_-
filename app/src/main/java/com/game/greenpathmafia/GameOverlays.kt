package com.game.greenpathmafia

import android.content.Context
import android.graphics.Color
import android.view.Gravity
import android.view.View
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.SeekBar
import android.widget.TextView
import android.widget.Toast

data class OverlayBundle(
    val lobbyOverlay: LinearLayout,
    val roleRevealOverlay: LinearLayout,
    val votingOverlay: LinearLayout,
    val gameOverOverlay: LinearLayout,
    val lobbyPlayersText: TextView,
    val lobbyStatusText: TextView,
    val roleRevealTitle: TextView,
    val roleRevealDesc: TextView,
    val votingHeaderText: TextView,
    val votingTimerText: TextView,
    val votingListLayout: LinearLayout,
    val gameOverTitle: TextView,
    val gameOverSub: TextView,
    val nameEditText: EditText
)

object GameOverlays {

    fun attachOverlays(
        context: Context,
        root: FrameLayout,
        engine: GameEngine,
        soundEffects: SoundEffects,
        isHostProvider: () -> Boolean,
        onHostRoom: (String) -> Unit,
        onJoinRoom: () -> Unit,
        onStartMatch: () -> Unit,
        onVoteTauntPicked: (String) -> Unit
    ): OverlayBundle {
        // 1. واجهة الردهة (Lobby)
        val lobbyOverlay = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#B806140F"))
            setPadding(36, 24, 36, 24)
        }
        val lobbyCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = UiBuilders.createGlassCardDrawable()
            setPadding(36, 28, 36, 28)
        }
        lobbyCard.addView(TextView(context).apply {
            text = "مافيا_ Hpcr"
            textSize = 26f
            setTextColor(Color.parseColor("#A5D6A7"))
            gravity = Gravity.CENTER
        })

        val topRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
        }
        val nameEditText = EditText(context).apply {
            hint = "اكتب اسمك..."
            setText("لاعب_${(10..99).random()}")
            setTextColor(Color.WHITE)
            setHintTextColor(Color.parseColor("#80CBC4"))
            layoutParams = LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1.2f)
        }
        topRow.addView(nameEditText)
        topRow.addView(UiBuilders.createStyledButton(context, "إنشاء غرفة (Hotspot)", "#2E7D32", soundEffects) {
            val raw = nameEditText.text?.toString()?.trim().orEmpty()
            onHostRoom(raw.ifEmpty { "لاعب_${(10..99).random()}" })
        })
        topRow.addView(UiBuilders.createStyledButton(context, "انضمام لغرفة", "#1565C0", soundEffects) {
            onJoinRoom()
        })
        lobbyCard.addView(topRow)

        val lobbyStatusText = TextView(context).apply {
            text = "جاهز: شغّل نقطة الاتصال (Hotspot) لينضم أصدقاؤك أوفلاين"
            setTextColor(Color.parseColor("#80CBC4"))
            textSize = 14f
        }
        lobbyCard.addView(lobbyStatusText)

        val countLabel = TextView(context).apply {
            text = "الحد الأقصى للاعبين: ${engine.settings.maxPlayers} (من 5 إلى 10)"
            setTextColor(Color.WHITE)
            textSize = 15f
        }
        lobbyCard.addView(countLabel)

        lobbyCard.addView(SeekBar(context).apply {
            max = 5
            progress = 3
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(sb: SeekBar?, progress: Int, fromUser: Boolean) {
                    engine.settings.maxPlayers = 5 + progress
                    countLabel.text = "الحد الأقصى للاعبين: ${engine.settings.maxPlayers} (من 5 إلى 10)"
                }
                override fun onStartTrackingTouch(sb: SeekBar?) {}
                override fun onStopTrackingTouch(sb: SeekBar?) {}
            })
        })

        val rolesRow = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
        rolesRow.addView(UiBuilders.createRoleToggle(context, "السفاح", engine.settings.enableSerialKiller) { engine.settings.enableSerialKiller = it })
        rolesRow.addView(UiBuilders.createRoleToggle(context, "القناص", engine.settings.enableSniper) { engine.settings.enableSniper = it })
        rolesRow.addView(UiBuilders.createRoleToggle(context, "العشاق", engine.settings.enableLovers) { engine.settings.enableLovers = it })
        rolesRow.addView(UiBuilders.createRoleToggle(context, "الطبيب", engine.settings.enableDoctor) { engine.settings.enableDoctor = it })
        rolesRow.addView(UiBuilders.createRoleToggle(context, "المحقق", engine.settings.enableDetective) { engine.settings.enableDetective = it })
        lobbyCard.addView(rolesRow)

        val lobbyPlayersText = TextView(context).apply {
            text = "اللاعبون: ..."
            setTextColor(Color.parseColor("#C8E6C9"))
            textSize = 14f
            setPadding(0, 8, 0, 12)
        }
        lobbyCard.addView(lobbyPlayersText)

        val bottomRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        bottomRow.addView(UiBuilders.createStyledButton(context, "+ إضافة بوت (للتجربة)", "#455A64", soundEffects) {
            if (isHostProvider()) engine.addBotPlayer()
        })
        bottomRow.addView(UiBuilders.createStyledButton(context, "بدء الجولة الآن", "#00897B", soundEffects) {
            onStartMatch()
        })
        lobbyCard.addView(bottomRow)
        lobbyOverlay.addView(ScrollView(context).apply { addView(lobbyCard) })
        root.addView(lobbyOverlay)

        // 2. واجهة كشف الدور
        val roleRevealOverlay = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#E6040E0A"))
            visibility = View.GONE
            setPadding(48, 32, 48, 32)
        }
        val roleRevealTitle = TextView(context).apply {
            textSize = 30f
            gravity = Gravity.CENTER
        }
        val roleRevealDesc = TextView(context).apply {
            textSize = 18f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 18, 0, 0)
        }
        roleRevealOverlay.addView(roleRevealTitle)
        roleRevealOverlay.addView(roleRevealDesc)
        root.addView(roleRevealOverlay)

        // 3. واجهة التصويت والسخرية
        val votingOverlay = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#D9061510"))
            visibility = View.GONE
            setPadding(42, 24, 42, 24)
        }
        val voteCard = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = UiBuilders.createGlassCardDrawable()
            setPadding(30, 24, 30, 24)
        }
        val votingHeaderText = TextView(context).apply {
            textSize = 20f
            setTextColor(Color.parseColor("#FFD54F"))
            gravity = Gravity.CENTER
        }
        val votingTimerText = TextView(context).apply {
            textSize = 15f
            setTextColor(Color.parseColor("#A5D6A7"))
            gravity = Gravity.CENTER
        }
        voteCard.addView(votingHeaderText)
        voteCard.addView(votingTimerText)

        val tauntRow = LinearLayout(context).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER
        }
        for (t in GameConstants.TAUNT_LIST) {
            tauntRow.addView(UiBuilders.createStyledButton(context, t, "#263238", soundEffects) {
                soundEffects.playTaunt()
                onVoteTauntPicked(t)
                Toast.makeText(context, "سيُرفق مع صوتك: $t", Toast.LENGTH_SHORT).show()
            })
        }
        voteCard.addView(tauntRow)

        val votingListLayout = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
        voteCard.addView(ScrollView(context).apply {
            layoutParams = LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 300)
            addView(votingListLayout)
        })
        votingOverlay.addView(voteCard)
        root.addView(votingOverlay)

        // 4. واجهة نهاية الجولة
        val gameOverOverlay = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER
            setBackgroundColor(Color.parseColor("#E6040D0A"))
            visibility = View.GONE
            setPadding(48, 32, 48, 32)
        }
        val gameOverTitle = TextView(context).apply {
            textSize = 30f
            setTextColor(Color.parseColor("#69F0AE"))
            gravity = Gravity.CENTER
        }
        val gameOverSub = TextView(context).apply {
            textSize = 16f
            setTextColor(Color.WHITE)
            gravity = Gravity.CENTER
            setPadding(0, 16, 0, 24)
        }
        gameOverOverlay.addView(gameOverTitle)
        gameOverOverlay.addView(gameOverSub)
        gameOverOverlay.addView(UiBuilders.createStyledButton(context, "العودة للردهة", "#2E7D32", soundEffects) {
            if (isHostProvider()) engine.phase = GamePhase.LOBBY
        })
        root.addView(gameOverOverlay)

        return OverlayBundle(
            lobbyOverlay, roleRevealOverlay, votingOverlay, gameOverOverlay,
            lobbyPlayersText, lobbyStatusText, roleRevealTitle, roleRevealDesc,
            votingHeaderText, votingTimerText, votingListLayout,
            gameOverTitle, gameOverSub, nameEditText
        )
    }

    fun populateVotingButtons(
        context: Context,
        engine: GameEngine,
        localPlayerId: String,
        soundEffects: SoundEffects,
        listLayout: LinearLayout,
        tauntProvider: () -> String,
        onVoteSubmitted: (String, String) -> Unit
    ) {
        listLayout.removeAllViews()
        val me = engine.players[localPlayerId]
        val canVote = me != null && me.isAlive

        for (p in engine.players.values.filter { it.isAlive }) {
            listLayout.addView(UiBuilders.createStyledButton(context, "تصويت ضد: ${p.name}", "#1B3B2E", soundEffects) {
                if (!canVote) return@createStyledButton
                onVoteSubmitted(p.id, tauntProvider())
                Toast.makeText(context, "تم تسجيل صوتك ضد ${p.name}", Toast.LENGTH_SHORT).show()
            })
        }
        listLayout.addView(UiBuilders.createStyledButton(context, "تخطي التصويت (Skip)", "#37474F", soundEffects) {
            if (!canVote) return@createStyledButton
            onVoteSubmitted("SKIP", tauntProvider())
            Toast.makeText(context, "تم تخطي التصويت", Toast.LENGTH_SHORT).show()
        })
    }
}
