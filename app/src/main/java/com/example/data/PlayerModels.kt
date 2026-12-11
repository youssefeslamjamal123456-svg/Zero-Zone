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
    val zzc: Long = 0L,
    val xp: Long = 0L,
    val friendCode: String = "",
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
    fun accountLevel(): Int = (1 + (xp / 250L).toInt()).coerceIn(1, 100)

    fun xpInCurrentLevel(): Long = xp % 250L

    fun xpProgressFraction(): Float = ((xp % 250L).toFloat() / 250f).coerceIn(0f, 1f)

    fun rankTierTitle(): String = when (accountLevel()) {
        in 1..4 -> "🥉 برونزي"
        in 5..9 -> "🥈 فضي"
        in 10..17 -> "🥇 ذهبي"
        in 18..27 -> "💠 بلاتيني"
        in 28..39 -> "💎 ماسي"
        in 40..54 -> "👑 تاج"
        in 55..74 -> "⭐ متفوق Ace"
        else -> "🔥 غازي Conqueror"
    }

    fun resolvedFriendCode(): String =
        friendCode.takeIf { it.length in 3..16 } ?: computeFriendCode(userId)

    fun settingsObj(): GameSettings {
        val flags = (settings["miscFlags"] as? Number)?.toLong() ?: GameSettings.DEFAULT_MISC_FLAGS
        return GameSettings(
            aimAssist = (settings["aimAssist"] as? Number)?.toInt()?.coerceIn(0, 2) ?: 1,
            autoFire = ((settings["autoFire"] as? Number)?.toInt() ?: 0) == 1,
            sensitivity = (settings["sensitivity"] as? Number)?.toInt()?.coerceIn(0, 2) ?: 1,
            adsSensitivity = (settings["adsSensitivity"] as? Number)?.toInt()?.coerceIn(0, 2) ?: 1,
            fpsCap = (settings["fpsCap"] as? Number)?.toInt()?.takeIf { it in listOf(30, 60, 90, 120, 144, 165, 360) } ?: 120,
            showFps = ((settings["showFps"] as? Number)?.toInt() ?: 1) == 1,
            graphicsQuality = (settings["graphicsQuality"] as? Number)?.toInt()?.coerceIn(0, 3) ?: 3,
            graphicsStyle = (settings["graphicsStyle"] as? Number)?.toInt()?.coerceIn(0, 3) ?: 1,
            hudStyle = (settings["hudStyle"] as? Number)?.toInt()?.coerceIn(0, 2) ?: 0,
            soundEnabled = ((settings["soundEnabled"] as? Number)?.toInt() ?: 1) == 1,
            fpsBoostMode = (settings["fpsBoostMode"] as? Number)?.toInt()?.coerceIn(0, 2) ?: 1,
            gyroMode = (flags and 0x3L).toInt().coerceIn(0, 2),
            autoLoot = ((flags ushr 2) and 0x1L) == 1L,
            peekEnabled = ((flags ushr 3) and 0x1L) == 1L,
            weatherMode = ((flags ushr 4) and 0x7L).toInt().coerceIn(0, 4),
            slideButtonEnabled = ((flags ushr 7) and 0x1L) == 1L,
            equippedEmote = ((flags ushr 8) and 0x3L).toInt().coerceIn(0, 3),
            operatorSkill = ((flags ushr 10) and 0x1L).toInt().coerceIn(0, 1),
            language = ((flags ushr 11) and 0x3L).toInt().coerceIn(0, 2),
            masterVolume = ((flags ushr 13) and 0x3L).toInt().coerceIn(0, 3),
            sfxProfile = ((flags ushr 15) and 0x3L).toInt().coerceIn(0, 2),
            killSoundEnabled = ((flags ushr 17) and 0x1L) == 1L,
            shadowsEnabled = ((flags ushr 18) and 0x1L) == 1L,
            particlesLevel = ((flags ushr 19) and 0x3L).toInt().coerceIn(0, 2),
            cameraShakeEnabled = ((flags ushr 21) and 0x1L) == 1L,
            bloomEffects = ((flags ushr 22) and 0x1L) == 1L,
            leftHandFireButton = ((flags ushr 23) and 0x1L) == 1L,
            holdToAim = ((flags ushr 24) and 0x1L) == 1L,
            invertLookY = ((flags ushr 25) and 0x1L) == 1L,
            autoSprint = ((flags ushr 26) and 0x1L) == 1L,
            crosshairColor = ((flags ushr 27) and 0x3L).toInt().coerceIn(0, 3),
            hideOnlineStatus = ((flags ushr 29) and 0x1L) == 1L,
            allowFriendRequests = ((flags ushr 30) and 0x1L) == 1L,
            allowRoomInvites = ((flags ushr 31) and 0x1L) == 1L,
            hideMatchStats = ((flags ushr 32) and 0x1L) == 1L,
            streamerMode = ((flags ushr 33) and 0x1L) == 1L
        )
    }

    fun suitCoinCount(suitId: String): Int = (suitCoins[suitId] as? Number)?.toInt() ?: 0
    fun suitPityCount(suitId: String): Int = (suitPity[suitId] as? Number)?.toInt() ?: 0
    fun upgradeLevel(id: String): Int = (weaponUpgrades[id] as? Number)?.toInt()?.coerceIn(0, 5) ?: 0

    fun rpPoints(): Long = (suitPity["_rp_pts"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: (xp / 3L)
    fun rpLevel(): Int = (1 + (rpPoints() / 100L).toInt()).coerceAtLeast(1)
    fun rpTierClaimed(): Int = (weaponUpgrades["_rp_tclm"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0

    // Packed pass points in suitPity:
    // _pp_a: bits 0..19 = Bonus Pass pts, bits 20..39 = Prize Path pts, bits 40..59 = Storm Pass pts
    // _pp_b: bits 0..19 = Hunter Pass pts, bit 20 = Bonus Pass Elite unlocked
    // _pp_c: bits 0..11 = Bonus claimed tier, 12..23 = Prize Path claimed, 24..35 = Storm claimed, 36..47 = Hunter claimed
    // _pp_d: bits 0..19 = Legend Pass pts, bits 20..39 = Cyber Pass pts, bits 40..59 = Titan Pass pts
    // _pp_e: bits 0..11 = Legend claimed tier, 12..23 = Cyber claimed tier, 24..35 = Titan claimed tier
    fun passPoints(passCode: String): Long = when (passCode) {
        "rp" -> rpPoints()
        "bp" -> unpack20((suitPity["_pp_a"] as? Number)?.toLong() ?: 0L, 0)
        "pp" -> unpack20((suitPity["_pp_a"] as? Number)?.toLong() ?: 0L, 20)
        "sp" -> unpack20((suitPity["_pp_a"] as? Number)?.toLong() ?: 0L, 40)
        "hp" -> unpack20((suitPity["_pp_b"] as? Number)?.toLong() ?: 0L, 0)
        "lp" -> unpack20((suitPity["_pp_d"] as? Number)?.toLong() ?: 0L, 0)
        "cp" -> unpack20((suitPity["_pp_d"] as? Number)?.toLong() ?: 0L, 20)
        "tp" -> unpack20((suitPity["_pp_d"] as? Number)?.toLong() ?: 0L, 40)
        else -> 0L
    }

    fun passLevel(passCode: String, ptsPerTier: Long = 100L): Int =
        (1 + (passPoints(passCode) / ptsPerTier).toInt()).coerceAtLeast(1)

    fun isBonusPassElite(): Boolean =
        ((((suitPity["_pp_b"] as? Number)?.toLong() ?: 0L) ushr 20) and 1L) == 1L

    fun passTierClaimed(passCode: String): Int {
        if (passCode == "rp") return rpTierClaimed()
        val packedC = (suitPity["_pp_c"] as? Number)?.toLong() ?: 0L
        val packedE = (suitPity["_pp_e"] as? Number)?.toLong() ?: 0L
        return when (passCode) {
            "bp" -> ((packedC ushr 0) and 0xFFFL).toInt()
            "pp" -> ((packedC ushr 12) and 0xFFFL).toInt()
            "sp" -> ((packedC ushr 24) and 0xFFFL).toInt()
            "hp" -> ((packedC ushr 36) and 0xFFFL).toInt()
            "lp" -> ((packedE ushr 0) and 0xFFFL).toInt()
            "cp" -> ((packedE ushr 12) and 0xFFFL).toInt()
            "tp" -> ((packedE ushr 24) and 0xFFFL).toInt()
            else -> 0
        }
    }

    fun dailyStreakDay(): Int = (suitPity["_daily_day"] as? Number)?.toInt()?.coerceIn(0, 7) ?: 0
    fun dailyLastEpochDay(): Long = (suitPity["_daily_epoch"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
    fun careerHeadshots(): Long = (suitPity["_hs"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
    fun careerDamage(): Long = (suitPity["_dmg"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
    fun careerZombieKills(): Long = (suitPity["_zmb"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
    fun careerSniperKills(): Long = (suitPity["_snp"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
    fun careerDropsLooted(): Long = (suitPity["_drops"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
    fun careerBestStreak(): Long = (suitPity["_stk"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L

    fun missionCycle(slot: Int): Int = passMissionCycle("rp", slot)
    fun missionBaseline(slot: Int): Long = passMissionBaseline("rp", slot)

    fun passMissionCycle(passCode: String, slot: Int): Int {
        val pairKey = "_m_${passCode}_${slot / 2}"
        val raw = (weaponUpgrades[pairKey] as? Number)?.toLong()
        if (raw != null) {
            val half = if (slot % 2 == 0) raw and 0x1FFFFFFFL else (raw ushr 29) and 0x1FFFFFFFL
            return ((half ushr 21) and 0xFFL).toInt()
        }
        if (passCode == "rp") {
            return (weaponUpgrades["_mc_$slot"] as? Number)?.toInt()?.coerceAtLeast(0) ?: 0
        }
        return 0
    }

    fun passMissionBaseline(passCode: String, slot: Int): Long {
        val pairKey = "_m_${passCode}_${slot / 2}"
        val raw = (weaponUpgrades[pairKey] as? Number)?.toLong()
        if (raw != null) {
            val half = if (slot % 2 == 0) raw and 0x1FFFFFFFL else (raw ushr 29) and 0x1FFFFFFFL
            return half and 0x1FFFFFL
        }
        if (passCode == "rp") {
            return (weaponUpgrades["_mb_$slot"] as? Number)?.toLong()?.coerceAtLeast(0L) ?: 0L
        }
        return 0L
    }

    fun upgradesAsIntMap(): Map<String, Int> =
        weaponUpgrades
            .filterKeys { !it.startsWith("_") }
            .mapValues { (_, v) -> (v as? Number)?.toInt()?.coerceIn(0, 5) ?: 0 }

    fun hudOffsets(): Map<String, HudOffset> = hudPositions.mapNotNull { (k, v) ->
        val x = (v["x"] as? Number)?.toFloat() ?: return@mapNotNull null
        val y = (v["y"] as? Number)?.toFloat() ?: return@mapNotNull null
        val s = ((v["s"] as? Number)?.toFloat() ?: 1f).coerceIn(0.65f, 1.65f)
        k to HudOffset(x, y, s)
    }.toMap()

    companion object {
        private fun unpack20(packed: Long, shift: Int): Long =
            ((packed ushr shift) and 0xFFFFFL).coerceAtLeast(0L)

        fun packPassPointsA(bpPts: Long, ppPts: Long, spPts: Long): Long {
            val a = bpPts.coerceIn(0L, 0xFFFFFL)
            val b = ppPts.coerceIn(0L, 0xFFFFFL) shl 20
            val c = spPts.coerceIn(0L, 0xFFFFFL) shl 40
            return a or b or c
        }

        fun packPassPointsB(hpPts: Long, bpElite: Boolean): Long {
            val a = hpPts.coerceIn(0L, 0xFFFFFL)
            val b = if (bpElite) (1L shl 20) else 0L
            return a or b
        }

        fun packPassPointsD(lpPts: Long, cpPts: Long, tpPts: Long): Long {
            val a = lpPts.coerceIn(0L, 0xFFFFFL)
            val b = cpPts.coerceIn(0L, 0xFFFFFL) shl 20
            val c = tpPts.coerceIn(0L, 0xFFFFFL) shl 40
            return a or b or c
        }

        fun packPassClaimed(bpTier: Int, ppTier: Int, spTier: Int, hpTier: Int): Long {
            val a = bpTier.coerceIn(0, 4095).toLong()
            val b = ppTier.coerceIn(0, 4095).toLong() shl 12
            val c = spTier.coerceIn(0, 4095).toLong() shl 24
            val d = hpTier.coerceIn(0, 4095).toLong() shl 36
            return a or b or c or d
        }

        fun packPassClaimedE(lpTier: Int, cpTier: Int, tpTier: Int): Long {
            val a = lpTier.coerceIn(0, 4095).toLong()
            val b = cpTier.coerceIn(0, 4095).toLong() shl 12
            val c = tpTier.coerceIn(0, 4095).toLong() shl 24
            return a or b or c
        }

        fun updatePackedMissionPair(
            upgrades: MutableMap<String, Long>,
            passCode: String,
            slot: Int,
            newCycle: Int,
            newBaseline: Long
        ) {
            val pairIndex = slot / 2
            val pairKey = "_m_${passCode}_$pairIndex"
            val existingRaw = (upgrades[pairKey] as? Number)?.toLong() ?: run {
                if (passCode == "rp") {
                    val s0 = pairIndex * 2
                    val s1 = s0 + 1
                    val c0 = (upgrades["_mc_$s0"] as? Number)?.toLong()?.coerceIn(0L, 255L) ?: 0L
                    val b0 = (upgrades["_mb_$s0"] as? Number)?.toLong()?.coerceIn(0L, 0x1FFFFFL) ?: 0L
                    val c1 = (upgrades["_mc_$s1"] as? Number)?.toLong()?.coerceIn(0L, 255L) ?: 0L
                    val b1 = (upgrades["_mb_$s1"] as? Number)?.toLong()?.coerceIn(0L, 0x1FFFFFL) ?: 0L
                    ((c0 shl 21) or b0) or (((c1 shl 21) or b1) shl 29)
                } else 0L
            }
            val halfVal = ((newCycle.coerceIn(0, 255).toLong() shl 21) or newBaseline.coerceIn(0L, 0x1FFFFFL))
            val updatedRaw = if (slot % 2 == 0) {
                (existingRaw and (0x1FFFFFFFL shl 29)) or halfVal
            } else {
                (existingRaw and 0x1FFFFFFFL) or (halfVal shl 29)
            }
            upgrades[pairKey] = updatedRaw
            if (passCode == "rp") {
                upgrades.remove("_mc_$slot")
                upgrades.remove("_mb_$slot")
            }
        }

        fun compactLongMap(map: Map<String, Long>): Map<String, Long> =
            map.filter { (k, v) -> k.startsWith("_") || v != 0L }

        fun computeFriendCode(userId: String): String {
            val clean = userId.filter { it.isLetterOrDigit() }.uppercase()
            val suffix = if (clean.length >= 6) clean.take(6) else clean.padEnd(6, '7')
            return "ZZ$suffix"
        }

        fun defaultSuitMap(): Map<String, Long> = emptyMap()

        fun defaultUpgradeMap(): Map<String, Long> = emptyMap()

        fun defaultSettingsMap(): Map<String, Long> = mapOf(
            "aimAssist" to 1L,
            "autoFire" to 0L,
            "sensitivity" to 1L,
            "adsSensitivity" to 1L,
            "fpsCap" to 120L,
            "showFps" to 1L,
            "graphicsQuality" to 3L,
            "graphicsStyle" to 1L,
            "hudStyle" to 0L,
            "soundEnabled" to 1L,
            "fpsBoostMode" to 1L,
            "miscFlags" to GameSettings.DEFAULT_MISC_FLAGS
        )

        fun defaultCreateMap(userId: String, displayName: String): Map<String, Any> {
            val safeName = displayName.trim().ifEmpty { "Commander" }.take(60)
            return mapOf(
                "userId" to userId,
                "displayName" to safeName,
                "coins" to 500L,
                "zzc" to 0L,
                "xp" to 0L,
                "friendCode" to computeFriendCode(userId),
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
    val adsSensitivity: Int = 1,
    val fpsCap: Int = 120,
    val showFps: Boolean = true,
    val graphicsQuality: Int = 3,
    val graphicsStyle: Int = 1,
    val hudStyle: Int = 0,
    val soundEnabled: Boolean = true,
    val fpsBoostMode: Int = 1,
    val gyroMode: Int = 0,
    val autoLoot: Boolean = true,
    val peekEnabled: Boolean = true,
    val weatherMode: Int = 0,
    val slideButtonEnabled: Boolean = true,
    val equippedEmote: Int = 0,
    val operatorSkill: Int = 0,
    val language: Int = 0,
    val masterVolume: Int = 2,
    val sfxProfile: Int = 0,
    val killSoundEnabled: Boolean = true,
    val shadowsEnabled: Boolean = true,
    val particlesLevel: Int = 2,
    val cameraShakeEnabled: Boolean = true,
    val bloomEffects: Boolean = true,
    val leftHandFireButton: Boolean = true,
    val holdToAim: Boolean = false,
    val invertLookY: Boolean = false,
    val autoSprint: Boolean = true,
    val crosshairColor: Int = 0,
    val hideOnlineStatus: Boolean = false,
    val allowFriendRequests: Boolean = true,
    val allowRoomInvites: Boolean = true,
    val hideMatchStats: Boolean = false,
    val streamerMode: Boolean = false
) {
    fun volumeScalar(): Float = when (masterVolume) {
        0 -> 0.35f
        1 -> 0.70f
        3 -> 1.20f
        else -> 1.0f
    }

    fun encodeMiscFlags(): Long {
        var f = 0L
        f = f or (gyroMode.coerceIn(0, 2).toLong())
        if (autoLoot) f = f or (1L shl 2)
        if (peekEnabled) f = f or (1L shl 3)
        f = f or (weatherMode.coerceIn(0, 4).toLong() shl 4)
        if (slideButtonEnabled) f = f or (1L shl 7)
        f = f or (equippedEmote.coerceIn(0, 3).toLong() shl 8)
        f = f or (operatorSkill.coerceIn(0, 1).toLong() shl 10)
        f = f or (language.coerceIn(0, 2).toLong() shl 11)
        f = f or (masterVolume.coerceIn(0, 3).toLong() shl 13)
        f = f or (sfxProfile.coerceIn(0, 2).toLong() shl 15)
        if (killSoundEnabled) f = f or (1L shl 17)
        if (shadowsEnabled) f = f or (1L shl 18)
        f = f or (particlesLevel.coerceIn(0, 2).toLong() shl 19)
        if (cameraShakeEnabled) f = f or (1L shl 21)
        if (bloomEffects) f = f or (1L shl 22)
        if (leftHandFireButton) f = f or (1L shl 23)
        if (holdToAim) f = f or (1L shl 24)
        if (invertLookY) f = f or (1L shl 25)
        if (autoSprint) f = f or (1L shl 26)
        f = f or (crosshairColor.coerceIn(0, 3).toLong() shl 27)
        if (hideOnlineStatus) f = f or (1L shl 29)
        if (allowFriendRequests) f = f or (1L shl 30)
        if (allowRoomInvites) f = f or (1L shl 31)
        if (hideMatchStats) f = f or (1L shl 32)
        if (streamerMode) f = f or (1L shl 33)
        return f
    }

    fun toFirestoreMap(): Map<String, Long> = mapOf(
        "aimAssist" to aimAssist.toLong(),
        "autoFire" to if (autoFire) 1L else 0L,
        "sensitivity" to sensitivity.toLong(),
        "adsSensitivity" to adsSensitivity.toLong(),
        "fpsCap" to fpsCap.toLong(),
        "showFps" to if (showFps) 1L else 0L,
        "graphicsQuality" to graphicsQuality.toLong(),
        "graphicsStyle" to graphicsStyle.toLong(),
        "hudStyle" to hudStyle.toLong(),
        "soundEnabled" to if (soundEnabled) 1L else 0L,
        "fpsBoostMode" to fpsBoostMode.toLong(),
        "miscFlags" to encodeMiscFlags()
    )

    companion object {
        const val DEFAULT_MISC_FLAGS: Long =
            4L or 8L or 128L or
                (2L shl 13) or
                (1L shl 17) or
                (1L shl 18) or
                (2L shl 19) or
                (1L shl 21) or
                (1L shl 22) or
                (1L shl 23) or
                (1L shl 26) or
                (1L shl 30) or
                (1L shl 31)
    }
}

data class HudOffset(val x: Float, val y: Float, val scale: Float = 1f)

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

@Keep
@IgnoreExtraProperties
data class FriendLookup(
    val userId: String = "",
    val friendCode: String = "",
    val displayName: String = "",
    val level: Long = 1L,
    val equippedChar: String = "c0",
    val totalWins: Long = 0L,
    val totalKills: Long = 0L,
    val online: Boolean = false,
    val activityStatus: String = "offline",
    val currentRoomCode: String = "",
    val lastSeenAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun isActivelyOnlineNow(nowMs: Long = System.currentTimeMillis()): Boolean {
        if (!online || activityStatus == "offline") return false
        val tsMs = (lastSeenAt ?: updatedAt)?.toDate()?.time ?: return false
        return (nowMs - tsMs) <= 3L * 60L * 1000L
    }

    fun formatArabicLastSeen(nowMs: Long = System.currentTimeMillis()): String {
        if (isActivelyOnlineNow(nowMs)) {
            return when (activityStatus) {
                "playing" -> "⚔️ متصل الآن • داخل معركة"
                else -> "🟢 متصل الآن • في اللوبي"
            }
        }
        val tsMs = (lastSeenAt ?: updatedAt)?.toDate()?.time ?: return "⚪ غير متصل"
        val diffSec = ((nowMs - tsMs) / 1000L).coerceAtLeast(0L)
        return when {
            diffSec < 60L -> "آخر ظهور: منذ لحظات"
            diffSec < 3600L -> "آخر ظهور: منذ ${diffSec / 60L} دقيقة"
            diffSec < 86400L -> "آخر ظهور: منذ ${diffSec / 3600L} ساعة"
            else -> "آخر ظهور: منذ ${diffSec / 86400L} يوم"
        }
    }
}

@Keep
@IgnoreExtraProperties
data class Friendship(
    @DocumentId val id: String = "",
    val users: List<String> = emptyList(),
    val requesterUid: String = "",
    val targetUid: String = "",
    val requesterName: String = "",
    val targetName: String = "",
    val requesterCode: String = "",
    val targetCode: String = "",
    val status: String = "pending",
    val roomInviteCode: String = "",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
) {
    fun otherUid(myUid: String): String = if (requesterUid == myUid) targetUid else requesterUid
    fun otherName(myUid: String): String = if (requesterUid == myUid) targetName else requesterName
    fun otherCode(myUid: String): String = if (requesterUid == myUid) targetCode else requesterCode
}

@Keep
@IgnoreExtraProperties
data class OnlineRoom(
    @DocumentId val id: String = "",
    val hostUid: String = "",
    val hostName: String = "",
    val roomName: String = "",
    val mode: String = "classic",
    val mapIndex: Long = 0L,
    val fillBots: Boolean = true,
    val publicRoom: Boolean = true,
    val maxPlayers: Long = 40L,
    val playerCount: Long = 1L,
    val memberUids: List<String> = emptyList(),
    val status: String = "waiting",
    val createdAt: Timestamp? = null,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomPlayerState(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val charSkinId: String = "c0",
    val weaponId: Long = 0L,
    val level: Long = 1L,
    val ready: Boolean = false,
    val alive: Boolean = true,
    val kills: Long = 0L,
    val x: Double = 150.0,
    val y: Double = 0.0,
    val z: Double = 150.0,
    val yaw: Double = 0.0,
    val hp: Double = 100.0,
    val crouching: Boolean = false,
    val prone: Boolean = false,
    val firing: Boolean = false,
    val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RoomHitEvent(
    @DocumentId val id: String = "",
    val attackerUid: String = "",
    val attackerName: String = "",
    val targetUid: String = "",
    val damage: Long = 0L,
    val headshot: Boolean = false,
    val weaponName: String = "",
    val createdAt: Timestamp? = null
)

data class ZzcPack(
    val productId: String,
    val zzcAmount: Long,
    val bonusLabel: String,
    val displayPriceFallback: String
)

object ZzcCatalog {
    const val CURRENCY_CODE = "ZC"
    const val CURRENCY_NAME = "Zero Cash"

    val PACKS = listOf(
        ZzcPack("zzc_60", 100L, "بداية اقتصادية 🔥", "$0.49"),
        ZzcPack("zzc_325", 400L, "+60 ZC هدية", "$1.49"),
        ZzcPack("zzc_660", 900L, "+150 ZC هدية", "$2.99"),
        ZzcPack("zzc_1800", 2200L, "+400 ZC هدية ⚡", "$6.99"),
        ZzcPack("zzc_3850", 5000L, "+1100 ZC هدية 💎", "$14.99"),
        ZzcPack("zzc_8100", 11000L, "+3000 ZC هدية 👑", "$29.99")
    )

    fun zzcForProduct(productId: String): Long =
        PACKS.firstOrNull { it.productId == productId }?.zzcAmount ?: 0L
}
