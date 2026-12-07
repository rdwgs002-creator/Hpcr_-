package com.game.greenpathmafia

import android.graphics.Color
import org.json.JSONArray
import org.json.JSONObject

enum class Role(val titleAr: String, val goalAr: String, val badgeColor: Int) {
    MAFIA(
        "مافيا",
        "صفِّ أهل القرية ليلاً بالتعاون مع فريقك دون أن تُكشف.",
        Color.parseColor("#E53935")
    ),
    SERIAL_KILLER(
        "سفاح همجي",
        "فريق منفرد؛ اقتل الجميع ليلاً (حتى المافيا) لتبقى وحدك.",
        Color.parseColor("#8E24AA")
    ),
    DOCTOR(
        "طبيب",
        "احمِ لاعباً كل ليلة بدرع يمنع موته من هجمات الليل.",
        Color.parseColor("#00ACC1")
    ),
    DETECTIVE(
        "محقق",
        "افحص لاعباً ليلاً لتعرف إن كان مسالماً أم خطيراً.",
        Color.parseColor("#1E88E5")
    ),
    SNIPER(
        "قناص",
        "تملك طلقة واحدة ليلاً؛ تقتل الشرير فوراً، أو تقتلك مع البريء.",
        Color.parseColor("#FFB300")
    ),
    VILLAGER(
        "مواطن",
        "راقب التحركات، ابحث عن الكنز المخفي، وصوّت لطرد الأشرار.",
        Color.parseColor("#43A047")
    )
}

enum class GamePhase(val titleAr: String) {
    LOBBY("الردهة"),
    ROLE_REVEAL("كشف الأدوار"),
    DAY("نهار"),
    NIGHT("ليل"),
    VOTING("تصويت"),
    GAME_OVER("نهاية الجولة")
}

enum class TreasureBuff(val titleAr: String) {
    NONE("لا يوجد"),
    VOTE_SHIELD("درع البراءة (نجاة من التصويت)"),
    DOUBLE_VOTE("تصويت مضاعف (صوتان)")
}

data class GameSettings(
    var maxPlayers: Int = 8,
    var enableSerialKiller: Boolean = true,
    var enableSniper: Boolean = true,
    var enableLovers: Boolean = true,
    var enableDoctor: Boolean = true,
    var enableDetective: Boolean = true,
    var daySeconds: Int = 50,
    var nightSeconds: Int = 35
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("maxPlayers", maxPlayers.coerceIn(5, 10))
        put("sk", enableSerialKiller)
        put("sniper", enableSniper)
        put("lovers", enableLovers)
        put("doctor", enableDoctor)
        put("detective", enableDetective)
        put("day", daySeconds)
        put("night", nightSeconds)
    }

    companion object {
        fun fromJson(obj: JSONObject): GameSettings = GameSettings(
            maxPlayers = obj.optInt("maxPlayers", 8).coerceIn(5, 10),
            enableSerialKiller = obj.optBoolean("sk", true),
            enableSniper = obj.optBoolean("sniper", true),
            enableLovers = obj.optBoolean("lovers", true),
            enableDoctor = obj.optBoolean("doctor", true),
            enableDetective = obj.optBoolean("detective", true),
            daySeconds = obj.optInt("day", 50),
            nightSeconds = obj.optInt("night", 35)
        )
    }
}

data class PlayerState(
    val id: String,
    var name: String,
    var cloakColor: Int,
    var x: Float = 1200f,
    var y: Float = 900f,
    var vx: Float = 0f,
    var vy: Float = 0f,
    var facingRight: Boolean = true,
    var walkCycle: Float = 0f,
    var isAlive: Boolean = true,
    var role: Role = Role.VILLAGER,
    var isLover: Boolean = false,
    var loverPartnerId: String? = null,
    var isProtectedTonight: Boolean = false,
    var sniperAmmo: Int = 1,
    var abilityCooldown: Float = 0f,
    var treasureBuff: TreasureBuff = TreasureBuff.NONE,
    var votedForId: String? = null,
    var voteTaunt: String = "",
    var isBot: Boolean = false
) {
    fun displayRoleAr(): String {
        return if (isLover) {
            if (role == Role.VILLAGER) "عاشق ♥" else "${role.titleAr} + عاشق ♥"
        } else {
            role.titleAr
        }
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("color", cloakColor)
        put("x", x.toDouble())
        put("y", y.toDouble())
        put("vx", vx.toDouble())
        put("vy", vy.toDouble())
        put("fr", facingRight)
        put("alive", isAlive)
        put("role", role.name)
        put("lover", isLover)
        put("partner", loverPartnerId ?: "")
        put("prot", isProtectedTonight)
        put("ammo", sniperAmmo)
        put("cd", abilityCooldown.toDouble())
        put("buff", treasureBuff.name)
        put("vote", votedForId ?: "")
        put("vtaunt", voteTaunt)
        put("bot", isBot)
    }

    companion object {
        fun fromJson(obj: JSONObject): PlayerState = PlayerState(
            id = obj.getString("id"),
            name = obj.getString("name"),
            cloakColor = obj.getInt("color"),
            x = obj.getDouble("x").toFloat(),
            y = obj.getDouble("y").toFloat(),
            vx = obj.optDouble("vx", 0.0).toFloat(),
            vy = obj.optDouble("vy", 0.0).toFloat(),
            facingRight = obj.optBoolean("fr", true),
            isAlive = obj.optBoolean("alive", true),
            role = Role.valueOf(obj.optString("role", Role.VILLAGER.name)),
            isLover = obj.optBoolean("lover", false),
            loverPartnerId = obj.optString("partner", "").ifEmpty { null },
            isProtectedTonight = obj.optBoolean("prot", false),
            sniperAmmo = obj.optInt("ammo", 1),
            abilityCooldown = obj.optDouble("cd", 0.0).toFloat(),
            treasureBuff = TreasureBuff.valueOf(obj.optString("buff", TreasureBuff.NONE.name)),
            votedForId = obj.optString("vote", "").ifEmpty { null },
            voteTaunt = obj.optString("vtaunt", ""),
            isBot = obj.optBoolean("bot", false)
        )
    }
}

data class DeadBody(
    val id: String,
    val playerId: String,
    val playerName: String,
    val cloakColor: Int,
    val x: Float,
    val y: Float
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("pid", playerId)
        put("name", playerName)
        put("color", cloakColor)
        put("x", x.toDouble())
        put("y", y.toDouble())
    }

    companion object {
        fun fromJson(obj: JSONObject): DeadBody = DeadBody(
            id = obj.getString("id"),
            playerId = obj.getString("pid"),
            playerName = obj.getString("name"),
            cloakColor = obj.getInt("color"),
            x = obj.getDouble("x").toFloat(),
            y = obj.getDouble("y").toFloat()
        )
    }
}

data class TauntBubble(
    val playerId: String,
    val text: String,
    val ghostOnly: Boolean,
    var remainingSec: Float = 3.5f
)

data class WallRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float,
    val isRoofOrStone: Boolean = true
)

data class TreeProp(
    val x: Float,
    val y: Float,
    val radius: Float,
    val hasGlowingMushrooms: Boolean
)

object GameConstants {
    const val WORLD_WIDTH = 2400f
    const val WORLD_HEIGHT = 1800f
    const val BELL_X = 1200f
    const val BELL_Y = 860f
    const val PLAYER_SPEED = 270f
    const val PLAYER_RADIUS = 24f

    val TAUNT_LIST = listOf(
        "هاااع ابلع",
        "تم بضنكم",
        "هخخخ نوب",
        "صحتين",
        "👶🏾🫵🏾"
    )

    val CLOAK_PALETTE = listOf(
        Color.parseColor("#C62828"), // قرمزي
        Color.parseColor("#1565C0"), // أزرق ملكي
        Color.parseColor("#2E7D32"), // زمردي
        Color.parseColor("#EF6C00"), // برتقالي دافئ
        Color.parseColor("#6A1B9A"), // بنفسجي
        Color.parseColor("#00838F"), // فيروزي
        Color.parseColor("#AD1457"), // وردي داكن
        Color.parseColor("#4E342E"), // بني خشبي
        Color.parseColor("#37474F"), // رمادي فولاذي
        Color.parseColor("#9E9D24")  // زيتوني ذهبي
    )

    fun serializeList(items: List<JSONObject>): JSONArray {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr
    }
}
