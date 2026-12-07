package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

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
        updatedTotalKills: Long,
        updatedTotalWins: Long,
        updatedTotalMatches: Long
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
        val loadedMatches = loadMatches()
        profileFlow.value = loadedProfile
        matchesFlow.value = loadedMatches
        saveProfile(loadedProfile)
        return Result.success(Unit)
    }

    @Suppress("UNCHECKED_CAST")
    override suspend fun updateProfileFields(userId: String, fields: Map<String, Any?>): Result<Unit> {
        val current = profileFlow.value ?: loadProfile(userId, "القائد")
        var updated = current
        fields.forEach { (key, value) ->
            updated = when (key) {
                "selectedMap" -> updated.copy(selectedMap = (value as? Number)?.toLong() ?: updated.selectedMap)
                "selectedDifficulty" -> updated.copy(selectedDifficulty = (value as? Number)?.toLong() ?: updated.selectedDifficulty)
                "selectedStartWeapon" -> updated.copy(selectedStartWeapon = (value as? Number)?.toLong() ?: updated.selectedStartWeapon)
                "selectedPerk" -> updated.copy(selectedPerk = (value as? Number)?.toLong() ?: updated.selectedPerk)
                "equippedChar" -> updated.copy(equippedChar = value as? String ?: updated.equippedChar)
                "equippedWeapon" -> updated.copy(equippedWeapon = value as? String ?: updated.equippedWeapon)
                "equippedPlane" -> updated.copy(equippedPlane = value as? String ?: updated.equippedPlane)
                "equippedGrenade" -> updated.copy(equippedGrenade = value as? String ?: updated.equippedGrenade)
                "coins" -> updated.copy(coins = (value as? Number)?.toLong() ?: updated.coins)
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
                            btnId to mapOf("x" to x, "y" to y)
                        }.toMap()
                        updated.copy(hudPositions = parsed)
                    } else updated
                }
                else -> updated
            }
        }
        profileFlow.value = updated
        saveProfile(updated)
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
        updatedTotalKills: Long,
        updatedTotalWins: Long,
        updatedTotalMatches: Long
    ): Result<Unit> {
        val current = profileFlow.value ?: loadProfile(userId, "القائد")
        val updatedProfile = current.copy(
            coins = updatedCoins.coerceAtLeast(0L),
            totalKills = updatedTotalKills.coerceAtLeast(0L),
            totalWins = updatedTotalWins.coerceAtLeast(0L),
            totalMatches = updatedTotalMatches.coerceAtLeast(0L)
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
        saveProfile(updatedProfile)
        saveMatches(updatedMatches)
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

    private fun loadProfile(userId: String, displayName: String): PlayerProfile {
        val raw = prefs.getString(KEY_PROFILE, null)
        if (raw.isNullOrBlank()) {
            return PlayerProfile(
                id = userId,
                userId = userId,
                displayName = displayName
            )
        }
        return runCatching {
            val obj = JSONObject(raw)
            PlayerProfile(
                id = obj.optString("userId", userId),
                userId = obj.optString("userId", userId),
                displayName = obj.optString("displayName", displayName),
                coins = obj.optLong("coins", 500L),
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
            PlayerProfile(id = userId, userId = userId, displayName = displayName)
        }
    }

    private fun saveProfile(profile: PlayerProfile) {
        val obj = JSONObject().apply {
            put("userId", profile.userId)
            put("displayName", profile.displayName)
            put("coins", profile.coins)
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
                })
            }
            put("hudPositions", hudJson)
            put("totalKills", profile.totalKills)
            put("totalWins", profile.totalWins)
            put("totalMatches", profile.totalMatches)
        }
        prefs.edit().putString(KEY_PROFILE, obj.toString()).apply()
    }

    private fun loadMatches(): List<MatchRecord> {
        val raw = prefs.getString(KEY_MATCHES, null) ?: return emptyList()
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

    private fun saveMatches(matches: List<MatchRecord>) {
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
        prefs.edit().putString(KEY_MATCHES, arr.toString()).apply()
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
                "y" to inner.optDouble("y", 0.0)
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
