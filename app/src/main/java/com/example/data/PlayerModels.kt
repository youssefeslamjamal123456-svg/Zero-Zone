package com.example.data

import androidx.annotation.Keep
import com.example.game.GameCatalog
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.IgnoreExtraProperties

@Keep
@IgnoreExtraProperties
data class PlayerProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Player",
    val coins: Long = 500L,
    val materials: Long = 0L,
    val ownedSkins: List<String> = listOf("c0", "w0", "a0"),
    val equippedChar: String = "c0",
    val equippedWeapon: String = "w0",
    val equippedPlane: String = "a0",
    val equippedGrenade: String = "",
    val selectedMap: Long = 0L,
    val selectedDifficulty: Long = 1L,
    val selectedStartWeapon: Long = 0L,
    val selectedPerk: Long = 0L,
    val suitCoins: Map<String, Long> = defaultSuitMap(),
    val suitPity: Map<String, Long> = defaultSuitMap(),
    val weaponUpgrades: Map<String, Long> = defaultUpgradeMap(),
    val settings: Map<String, Long> = defaultSettingsMap(),
    val hudPositions: Map<String, Map<String, Double>> = emptyMap(),
    val totalKills: Long = 0L,
    val totalWins: Long = 0L,
    val totalMatches: Long = 0L,
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun settingsObj(): GameSettings = GameSettings(
        aimAssist = (settings["aimAssist"] as? Number)?.toInt()?.coerceIn(0, 2) ?: 1,
        autoFire = ((settings["autoFire"] as? Number)?.toInt() ?: 0) == 1,
        sensitivity = (settings["sensitivity"] as? Number)?.toInt()?.coerceIn(0, 2) ?: 1,
        fpsCap = (settings["fpsCap"] as? Number)?.toInt()?.takeIf { it in listOf(30, 60, 90, 120) } ?: 60,
        showFps = ((settings["showFps"] as? Number)?.toInt() ?: 1) == 1,
        graphicsQuality = (settings["graphicsQuality"] as? Number)?.toInt()?.coerceIn(0, 2) ?: 2
    )

    fun suitCoinCount(suitId: String): Int = (suitCoins[suitId] as? Number)?.toInt() ?: 0
    fun suitPityCount(suitId: String): Int = (suitPity[suitId] as? Number)?.toInt() ?: 0
    fun upgradeLevel(id: String): Int = (weaponUpgrades[id] as? Number)?.toInt()?.coerceIn(0, 5) ?: 0

    fun upgradesAsIntMap(): Map<String, Int> =
        weaponUpgrades.mapValues { (_, v) -> (v as? Number)?.toInt()?.coerceIn(0, 5) ?: 0 }

    fun hudOffsets(): Map<String, HudOffset> = hudPositions.mapNotNull { (k, v) ->
        val x = (v["x"] as? Number)?.toFloat() ?: return@mapNotNull null
        val y = (v["y"] as? Number)?.toFloat() ?: return@mapNotNull null
        k to HudOffset(x, y)
    }.toMap()

    companion object {
        fun defaultSuitMap(): Map<String, Long> =
            GameCatalog.SUIT_SETS.associate { it.id to 0L }

        fun defaultUpgradeMap(): Map<String, Long> =
            GameCatalog.UPGRADEABLE_WEAPONS.associate { it.id to 0L }

        fun defaultSettingsMap(): Map<String, Long> = mapOf(
            "aimAssist" to 1L,
            "autoFire" to 0L,
            "sensitivity" to 1L,
            "fpsCap" to 60L,
            "showFps" to 1L,
            "graphicsQuality" to 2L
        )

        fun defaultCreateMap(userId: String, displayName: String): Map<String, Any> {
            val safeName = displayName.trim().ifEmpty { "Commander" }.take(60)
            return mapOf(
                "userId" to userId,
                "displayName" to safeName,
                "coins" to 500L,
                "materials" to 0L,
                "ownedSkins" to listOf("c0", "w0", "a0"),
                "equippedChar" to "c0",
                "equippedWeapon" to "w0",
                "equippedPlane" to "a0",
                "equippedGrenade" to "",
                "selectedMap" to 0L,
                "selectedDifficulty" to 1L,
                "selectedStartWeapon" to 0L,
                "selectedPerk" to 0L,
                "suitCoins" to defaultSuitMap(),
                "suitPity" to defaultSuitMap(),
                "weaponUpgrades" to defaultUpgradeMap(),
                "settings" to defaultSettingsMap(),
                "hudPositions" to emptyMap<String, Map<String, Double>>(),
                "totalKills" to 0L,
                "totalWins" to 0L,
                "totalMatches" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        }
    }
}

data class GameSettings(
    val aimAssist: Int = 1,
    val autoFire: Boolean = false,
    val sensitivity: Int = 1,
    val fpsCap: Int = 60,
    val showFps: Boolean = true,
    val graphicsQuality: Int = 2
) {
    fun toFirestoreMap(): Map<String, Long> = mapOf(
        "aimAssist" to aimAssist.toLong(),
        "autoFire" to if (autoFire) 1L else 0L,
        "sensitivity" to sensitivity.toLong(),
        "fpsCap" to fpsCap.toLong(),
        "showFps" to if (showFps) 1L else 0L,
        "graphicsQuality" to graphicsQuality.toLong()
    )
}

data class HudOffset(val x: Float, val y: Float)

@Keep
@IgnoreExtraProperties
data class MatchRecord(
    @DocumentId val id: String = "",
    val mapIndex: Long = 0L,
    val difficulty: Long = 1L,
    val kills: Long = 0L,
    val rank: Long = 1L,
    val won: Boolean = false,
    val coinsEarned: Long = 0L,
    val weaponUsed: String = "مسدس",
    val createdAt: Timestamp? = null
)
