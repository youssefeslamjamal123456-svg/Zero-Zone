package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class LocalAccountSession(
    val userId: String,
    val displayName: String,
    val email: String
)

object LocalAccountStore {
    private const val PREFS_NAME = "zone_zero_local_account"
    private const val KEY_USER_ID = "user_id"
    private const val KEY_DISPLAY_NAME = "display_name"
    private const val KEY_EMAIL = "email"
    private const val KEY_LAST_NAME = "last_name"
    private const val KEY_LAST_EMAIL = "last_email"

    fun getSavedSession(context: Context): LocalAccountSession? {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val uid = prefs.getString(KEY_USER_ID, null)?.takeIf { it.isNotBlank() } ?: return null
        val name = prefs.getString(KEY_DISPLAY_NAME, null)?.takeIf { it.isNotBlank() } ?: "القائد"
        val email = prefs.getString(KEY_EMAIL, "") ?: ""
        return LocalAccountSession(uid, name, email)
    }

    fun getLastEnteredCredentials(context: Context): Pair<String, String> {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val name = prefs.getString(KEY_LAST_NAME, "") ?: ""
        val email = prefs.getString(KEY_LAST_EMAIL, "") ?: ""
        return name to email
    }

    fun saveSession(context: Context, displayName: String, email: String): LocalAccountSession {
        val cleanName = displayName.trim().ifEmpty {
            email.trim().substringBefore('@').ifEmpty { "القائد" }
        }.take(30)
        val cleanEmail = email.trim().lowercase().take(80)
        val uid = if (cleanEmail.isNotEmpty()) {
            "gmail_${cleanEmail.hashCode().toUInt().toString(16)}"
        } else {
            "local_${cleanName.hashCode().toUInt().toString(16)}"
        }
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .putString(KEY_USER_ID, uid)
            .putString(KEY_DISPLAY_NAME, cleanName)
            .putString(KEY_EMAIL, cleanEmail)
            .putString(KEY_LAST_NAME, cleanName)
            .putString(KEY_LAST_EMAIL, cleanEmail)
            .apply()
        return LocalAccountSession(uid, cleanName, cleanEmail)
    }

    fun clearSession(context: Context) {
        val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        prefs.edit()
            .remove(KEY_USER_ID)
            .remove(KEY_DISPLAY_NAME)
            .remove(KEY_EMAIL)
            .apply()
    }
}

interface PlayerDataSource {
    fun observeProfile(userId: String): Flow<PlayerProfile?>
    fun observeMatches(userId: String): Flow<List<MatchRecord>>
    suspend fun ensureProfileInitialized(userId: String, displayName: String): Result<Unit>
    suspend fun updateProfileFields(userId: String, fields: Map<String, Any?>): Result<Unit>
    suspend fun recordMatchResult(
        userId: String,
        mapIndex: Int,
        difficulty: Int,
        kills: Int,
        rank: Int,
        won: Boolean,
        coinsEarned: Int,
        weaponUsed: String,
        updatedCoins: Long,
        updatedXp: Long,
        updatedZzc: Long,
        updatedTotalKills: Long,
        updatedTotalWins: Long,
        updatedTotalMatches: Long,
        updatedSuitPity: Map<String, Long>? = null
    ): Result<Unit>
}

class LocalDevicePlayerRepository(context: Context) : PlayerDataSource {
    private val prefs = context.applicationContext
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val profileFlow = MutableStateFlow<PlayerProfile?>(null)
    private val matchesFlow = MutableStateFlow<List<MatchRecord>>(emptyList())

    override fun observeProfile(userId: String): Flow<PlayerProfile?> = profileFlow.asStateFlow()

    override fun observeMatches(userId: String): Flow<List<MatchRecord>> = matchesFlow.asStateFlow()

    override suspend fun ensureProfileInitialized(userId: String, displayName: String): Result<Unit> {
        val loadedProfile = loadProfile(userId, displayName)
        val loadedMatches = loadMatches(userId)
        profileFlow.value = loadedProfile
        matchesFlow.value = loadedMatches
        saveProfile(userId, loadedProfile)
        return Result.success(Unit)
    }

    @Suppress("UNCHECKED_CAST")
    override suspend fun updateProfileFields(userId: String, fields: Map<String, Any?>): Result<Unit> {
        val current = profileFlow.value ?: loadProfile(userId, "القائد")
        var updated = current
        fields.forEach { (key, value) ->
            updated = when (key) {
                "displayName" -> {
                    val clean = (value as? String)?.trim()?.take(24)
                    if (!clean.isNullOrBlank()) updated.copy(displayName = clean) else updated
                }
                "selectedMap" -> updated.copy(selectedMap = (value as? Number)?.toLong() ?: updated.selectedMap)
                "selectedDifficulty" -> updated.copy(selectedDifficulty = (value as? Number)?.toLong() ?: updated.selectedDifficulty)
                "selectedStartWeapon" -> updated.copy(selectedStartWeapon = (value as? Number)?.toLong() ?: updated.selectedStartWeapon)
                "selectedPerk" -> updated.copy(selectedPerk = (value as? Number)?.toLong() ?: updated.selectedPerk)
                "equippedChar" -> updated.copy(equippedChar = value as? String ?: updated.equippedChar)
                "equippedWeapon" -> updated.copy(equippedWeapon = value as? String ?: updated.equippedWeapon)
                "equippedPlane" -> updated.copy(equippedPlane = value as? String ?: updated.equippedPlane)
                "equippedGrenade" -> updated.copy(equippedGrenade = value as? String ?: updated.equippedGrenade)
                "coins" -> updated.copy(coins = (value as? Number)?.toLong() ?: updated.coins)
                "zzc" -> updated.copy(zzc = (value as? Number)?.toLong() ?: updated.zzc)
                "xp" -> updated.copy(xp = (value as? Number)?.toLong() ?: updated.xp)
                "materials" -> updated.copy(materials = (value as? Number)?.toLong() ?: updated.materials)
                "ownedSkins" -> {
                    val list = (value as? List<*>)?.mapNotNull { it as? String } ?: updated.ownedSkins
                    updated.copy(ownedSkins = list)
                }
                "suitPity" -> updated.copy(suitPity = toLongMap(value) ?: updated.suitPity)
                "suitCoins" -> updated.copy(suitCoins = toLongMap(value) ?: updated.suitCoins)
                "weaponUpgrades" -> updated.copy(weaponUpgrades = toLongMap(value) ?: updated.weaponUpgrades)
                "settings" -> updated.copy(settings = toLongMap(value) ?: updated.settings)
                "hudPositions" -> {
                    val raw = value as? Map<*, *>
                    if (raw != null) {
                        val parsed = raw.entries.mapNotNull { (k, v) ->
                            val btnId = k as? String ?: return@mapNotNull null
                            val coords = v as? Map<*, *> ?: return@mapNotNull null
                            val x = (coords["x"] as? Number)?.toDouble() ?: return@mapNotNull null
                            val y = (coords["y"] as? Number)?.toDouble() ?: return@mapNotNull null
                            val s = (coords["s"] as? Number)?.toDouble() ?: 1.0
                            btnId to mapOf("x" to x, "y" to y, "s" to s)
                        }.toMap()
                        updated.copy(hudPositions = parsed)
                    } else updated
                }
                else -> updated
            }
        }
        profileFlow.value = updated
        saveProfile(userId, updated)
        return Result.success(Unit)
    }

    override suspend fun recordMatchResult(
        userId: String,
        mapIndex: Int,
        difficulty: Int,
        kills: Int,
        rank: Int,
        won: Boolean,
        coinsEarned: Int,
        weaponUsed: String,
        updatedCoins: Long,
        updatedXp: Long,
        updatedZzc: Long,
        updatedTotalKills: Long,
        updatedTotalWins: Long,
        updatedTotalMatches: Long,
        updatedSuitPity: Map<String, Long>?
    ): Result<Unit> {
        val current = profileFlow.value ?: loadProfile(userId, "القائد")
        val updatedProfile = current.copy(
            coins = updatedCoins.coerceAtLeast(0L),
            xp = updatedXp.coerceAtLeast(0L),
            zzc = updatedZzc.coerceAtLeast(0L),
            totalKills = updatedTotalKills.coerceAtLeast(0L),
            totalWins = updatedTotalWins.coerceAtLeast(0L),
            totalMatches = updatedTotalMatches.coerceAtLeast(0L),
            suitPity = updatedSuitPity ?: current.suitPity
        )
        val record = MatchRecord(
            id = UUID.randomUUID().toString(),
            mapIndex = mapIndex.coerceIn(0, 2).toLong(),
            difficulty = difficulty.coerceIn(0, 2).toLong(),
            kills = kills.coerceIn(0, 100).toLong(),
            rank = rank.coerceIn(1, 40).toLong(),
            won = won,
            coinsEarned = coinsEarned.coerceIn(0, 10000).toLong(),
            weaponUsed = weaponUsed.ifBlank { "مسدس" }.take(40),
            createdAt = Timestamp.now()
        )
        val updatedMatches = (listOf(record) + matchesFlow.value).take(20)
        profileFlow.value = updatedProfile
        matchesFlow.value = updatedMatches
        saveProfile(userId, updatedProfile)
        saveMatches(userId, updatedMatches)
        return Result.success(Unit)
    }

    private fun toLongMap(value: Any?): Map<String, Long>? {
        val raw = value as? Map<*, *> ?: return null
        return raw.entries.mapNotNull { (k, v) ->
            val key = k as? String ?: return@mapNotNull null
            val num = (v as? Number)?.toLong() ?: return@mapNotNull null
            key to num
        }.toMap()
    }

    private fun profileKey(userId: String) = "${KEY_PROFILE}_$userId"
    private fun matchesKey(userId: String) = "${KEY_MATCHES}_$userId"

    private fun loadProfile(userId: String, displayName: String): PlayerProfile {
        val raw = prefs.getString(profileKey(userId), null)
            ?: prefs.getString(KEY_PROFILE, null)
        if (raw.isNullOrBlank()) {
            return PlayerProfile(
                id = userId,
                userId = userId,
                displayName = displayName,
                friendCode = PlayerProfile.computeFriendCode(userId)
            )
        }
        return runCatching {
            val obj = JSONObject(raw)
            PlayerProfile(
                id = userId,
                userId = userId,
                displayName = obj.optString("displayName", "").ifBlank { displayName.ifBlank { "القائد" } },
                coins = obj.optLong("coins", 500L),
                zzc = obj.optLong("zzc", 0L),
                xp = obj.optLong("xp", 0L),
                friendCode = obj.optString("friendCode", PlayerProfile.computeFriendCode(userId)),
                materials = obj.optLong("materials", 0L),
                ownedSkins = obj.optJSONArray("ownedSkins")?.let { arr ->
                    List(arr.length()) { idx -> arr.optString(idx) }.filter { it.isNotBlank() }
                } ?: listOf("c0", "w0", "a0"),
                equippedChar = obj.optString("equippedChar", "c0"),
                equippedWeapon = obj.optString("equippedWeapon", "w0"),
                equippedPlane = obj.optString("equippedPlane", "a0"),
                equippedGrenade = obj.optString("equippedGrenade", ""),
                selectedMap = obj.optLong("selectedMap", 0L),
                selectedDifficulty = obj.optLong("selectedDifficulty", 1L),
                selectedStartWeapon = obj.optLong("selectedStartWeapon", 0L),
                selectedPerk = obj.optLong("selectedPerk", 0L),
                suitCoins = PlayerProfile.defaultSuitMap() + readLongMap(obj.optJSONObject("suitCoins")),
                suitPity = PlayerProfile.defaultSuitMap() + readLongMap(obj.optJSONObject("suitPity")),
                weaponUpgrades = PlayerProfile.defaultUpgradeMap() + readLongMap(obj.optJSONObject("weaponUpgrades")),
                settings = PlayerProfile.defaultSettingsMap() + readLongMap(obj.optJSONObject("settings")),
                hudPositions = readHudPositions(obj.optJSONObject("hudPositions")),
                totalKills = obj.optLong("totalKills", 0L),
                totalWins = obj.optLong("totalWins", 0L),
                totalMatches = obj.optLong("totalMatches", 0L)
            )
        }.getOrElse {
            PlayerProfile(
                id = userId,
                userId = userId,
                displayName = displayName,
                friendCode = PlayerProfile.computeFriendCode(userId)
            )
        }
    }

    private fun saveProfile(userId: String, profile: PlayerProfile) {
        val obj = JSONObject().apply {
            put("userId", profile.userId)
            put("displayName", profile.displayName)
            put("coins", profile.coins)
            put("zzc", profile.zzc)
            put("xp", profile.xp)
            put("friendCode", profile.resolvedFriendCode())
            put("materials", profile.materials)
            put("ownedSkins", JSONArray(profile.ownedSkins))
            put("equippedChar", profile.equippedChar)
            put("equippedWeapon", profile.equippedWeapon)
            put("equippedPlane", profile.equippedPlane)
            put("equippedGrenade", profile.equippedGrenade)
            put("selectedMap", profile.selectedMap)
            put("selectedDifficulty", profile.selectedDifficulty)
            put("selectedStartWeapon", profile.selectedStartWeapon)
            put("selectedPerk", profile.selectedPerk)
            put("suitCoins", JSONObject(profile.suitCoins))
            put("suitPity", JSONObject(profile.suitPity))
            put("weaponUpgrades", JSONObject(profile.weaponUpgrades))
            put("settings", JSONObject(profile.settings))
            val hudJson = JSONObject()
            profile.hudPositions.forEach { (k, coords) ->
                hudJson.put(k, JSONObject().apply {
                    put("x", coords["x"] ?: 0.0)
                    put("y", coords["y"] ?: 0.0)
                    put("s", coords["s"] ?: 1.0)
                })
            }
            put("hudPositions", hudJson)
            put("totalKills", profile.totalKills)
            put("totalWins", profile.totalWins)
            put("totalMatches", profile.totalMatches)
        }
        prefs.edit().putString(profileKey(userId), obj.toString()).apply()
    }

    private fun loadMatches(userId: String): List<MatchRecord> {
        val raw = prefs.getString(matchesKey(userId), null)
            ?: prefs.getString(KEY_MATCHES, null)
            ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { idx ->
                val obj = arr.getJSONObject(idx)
                MatchRecord(
                    id = obj.optString("id", idx.toString()),
                    mapIndex = obj.optLong("mapIndex", 0L),
                    difficulty = obj.optLong("difficulty", 1L),
                    kills = obj.optLong("kills", 0L),
                    rank = obj.optLong("rank", 1L),
                    won = obj.optBoolean("won", false),
                    coinsEarned = obj.optLong("coinsEarned", 0L),
                    weaponUsed = obj.optString("weaponUsed", "مسدس"),
                    createdAt = Timestamp(obj.optLong("createdSec", 0L), 0)
                )
            }
        }.getOrElse { emptyList() }
    }

    private fun saveMatches(userId: String, matches: List<MatchRecord>) {
        val arr = JSONArray()
        matches.forEach { m ->
            arr.put(JSONObject().apply {
                put("id", m.id)
                put("mapIndex", m.mapIndex)
                put("difficulty", m.difficulty)
                put("kills", m.kills)
                put("rank", m.rank)
                put("won", m.won)
                put("coinsEarned", m.coinsEarned)
                put("weaponUsed", m.weaponUsed)
                put("createdSec", m.createdAt?.seconds ?: 0L)
            })
        }
        prefs.edit().putString(matchesKey(userId), arr.toString()).apply()
    }

    private fun readLongMap(obj: JSONObject?): Map<String, Long> {
        if (obj == null) return emptyMap()
        val result = mutableMapOf<String, Long>()
        obj.keys().forEach { k -> result[k] = obj.optLong(k, 0L) }
        return result
    }

    private fun readHudPositions(obj: JSONObject?): Map<String, Map<String, Double>> {
        if (obj == null) return emptyMap()
        val result = mutableMapOf<String, Map<String, Double>>()
        obj.keys().forEach { k ->
            val inner = obj.optJSONObject(k) ?: return@forEach
            result[k] = mapOf(
                "x" to inner.optDouble("x", 0.0),
                "y" to inner.optDouble("y", 0.0),
                "s" to inner.optDouble("s", 1.0)
            )
        }
        return result
    }

    private companion object {
        const val PREFS_NAME = "zone_zero_local_profile"
        const val KEY_PROFILE = "profile_json"
        const val KEY_MATCHES = "matches_json"
    }
}
