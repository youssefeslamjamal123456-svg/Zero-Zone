package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GameSettings
import com.example.data.HudOffset
import com.example.data.MatchRecord
import com.example.data.PlayerProfile
import com.example.data.PlayerRepository
import com.example.engine3d.BattleSimulation
import com.example.engine3d.LobbyPreviewState
import com.example.engine3d.MatchConfig
import com.example.game.GameCatalog
import com.example.game.SkinItem
import com.example.game.SkinType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

enum class LobbyTab(val code: String, val title: String) {
    PLAY("p", "🎮 لعب"),
    SKINS("s", "🎽 اسكناتي"),
    SHOP("h", "🛒 المتجر"),
    SUITS("k", "🎁 البدلات"),
    UPGRADE("u", "🔧 تطوير"),
    CAREER("c", "🏆 السجل"),
    SETTINGS("g", "⚙️ إعدادات")
}

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class GachaResultUi(
    val title: String,
    val lines: List<String>,
    val replayAction: (() -> Unit)? = null
)

class GameViewModel(
    private val repository: PlayerRepository,
    private val currentUserId: String,
    private val displayName: String
) : ViewModel() {

    val simulation = BattleSimulation()

    private val _selectedTab = MutableStateFlow(LobbyTab.PLAY)
    val selectedTab: StateFlow<LobbyTab> = _selectedTab.asStateFlow()

    private val _selectedPackId = MutableStateFlow<String?>(null)
    val selectedPackId: StateFlow<String?> = _selectedPackId.asStateFlow()

    private val _previewSkinId = MutableStateFlow<String?>(null)
    val previewSkinId: StateFlow<String?> = _previewSkinId.asStateFlow()

    private val _bannerMessage = MutableStateFlow<String?>(null)
    val bannerMessage: StateFlow<String?> = _bannerMessage.asStateFlow()

    private val _gachaResult = MutableStateFlow<GachaResultUi?>(null)
    val gachaResult: StateFlow<GachaResultUi?> = _gachaResult.asStateFlow()

    private val _inMatch = MutableStateFlow(false)
    val inMatch: StateFlow<Boolean> = _inMatch.asStateFlow()

    private val _isPaused = MutableStateFlow(false)
    val isPaused: StateFlow<Boolean> = _isPaused.asStateFlow()

    private val _isEditingHud = MutableStateFlow(false)
    val isEditingHud: StateFlow<Boolean> = _isEditingHud.asStateFlow()

    private val _matchResultRecorded = MutableStateFlow(false)
    private val _lastCoinsAwarded = MutableStateFlow(0)
    val lastCoinsAwarded: StateFlow<Int> = _lastCoinsAwarded.asStateFlow()

    private val rng = Random(System.currentTimeMillis())

    val profileState: StateFlow<UiState<PlayerProfile>> = repository.observeProfile(currentUserId)
        .map<PlayerProfile?, UiState<PlayerProfile>> { profile ->
            if (profile == null) UiState.Loading else UiState.Success(profile)
        }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing profile", rootError)
            emit(UiState.Error(rootError.message ?: "تعذر تحميل بيانات اللاعب"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    val matchesState: StateFlow<UiState<List<MatchRecord>>> = repository.observeMatches(currentUserId)
        .map<List<MatchRecord>, UiState<List<MatchRecord>>> { UiState.Success(it) }
        .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val rootError = firestoreError ?: error
            Log.w(TAG, "Error observing matches", rootError)
            emit(UiState.Error(rootError.message ?: "تعذر تحميل سجل المباريات"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            val res = repository.ensureProfileInitialized(currentUserId, displayName)
            res.onFailure {
                _bannerMessage.value = "تعذر تهيئة الملف الشخصي السحابي: ${it.localizedMessage ?: ""}"
            }
        }
    }

    fun selectTab(tab: LobbyTab) {
        _selectedTab.value = tab
        _selectedPackId.value = null
        _previewSkinId.value = null
        _bannerMessage.value = null
    }

    fun openPack(packId: String?) {
        _selectedPackId.value = packId
        _bannerMessage.value = null
    }

    fun previewSkin(skinId: String?) {
        _previewSkinId.value = skinId
    }

    fun clearBanner() {
        _bannerMessage.value = null
    }

    fun dismissGachaResult() {
        _gachaResult.value = null
    }

    fun currentLobbyPreview(profile: PlayerProfile): LobbyPreviewState = LobbyPreviewState(
        charSkinId = profile.equippedChar,
        weaponSkinId = profile.equippedWeapon,
        weaponId = profile.selectedStartWeapon.toInt().coerceIn(0, 48),
        previewSkinId = _previewSkinId.value
    )

    fun setMap(index: Int) = updateFields(mapOf("selectedMap" to index.coerceIn(0, 2).toLong()))
    fun setDifficulty(index: Int) = updateFields(mapOf("selectedDifficulty" to index.coerceIn(0, 2).toLong()))
    fun setStartWeapon(id: Int) = updateFields(mapOf("selectedStartWeapon" to id.coerceIn(0, 48).toLong()))
    fun setPerk(index: Int) = updateFields(mapOf("selectedPerk" to index.coerceIn(0, 1).toLong()))

    fun equipSkin(profile: PlayerProfile, skin: SkinItem) {
        if (!profile.ownedSkins.contains(skin.id)) return
        val field = when (skin.type) {
            SkinType.CHARACTER -> "equippedChar"
            SkinType.WEAPON -> "equippedWeapon"
            SkinType.PLANE -> "equippedPlane"
            SkinType.GRENADE -> "equippedGrenade"
        }
        _previewSkinId.value = null
        updateFields(mapOf(field to skin.id))
    }

    fun buyShopSkin(profile: PlayerProfile, skin: SkinItem) {
        if (profile.ownedSkins.contains(skin.id)) return
        val price = GameCatalog.SHOP_PRICES[skin.rarity.coerceIn(0, 3)].toLong()
        if (profile.coins < price) {
            _bannerMessage.value = "😅 العملات مش كفاية"
            return
        }
        val field = when (skin.type) {
            SkinType.CHARACTER -> "equippedChar"
            SkinType.WEAPON -> "equippedWeapon"
            SkinType.PLANE -> "equippedPlane"
            SkinType.GRENADE -> "equippedGrenade"
        }
        val updatedSkins = (profile.ownedSkins + skin.id).distinct()
        updateFields(
            mapOf(
                "coins" to profile.coins - price,
                "ownedSkins" to updatedSkins,
                field to skin.id
            ),
            successMsg = "✅ اشتريت ${skin.name}"
        )
    }

    fun openSuitPack(profile: PlayerProfile, suitId: String, count: Int) {
        val cost = if (count == 10) (GameCatalog.SUIT_OPEN_COST * 8.5f).roundToInt().toLong() else GameCatalog.SUIT_OPEN_COST.toLong()
        if (profile.coins < cost) {
            _bannerMessage.value = "😅 العملات مش كفاية"
            return
        }
        val items = GameCatalog.suitItems(suitId)
        val findCode = { code: String -> items.first { it.id == "$suitId$code" } }

        var coins = profile.coins - cost
        var mats = profile.materials
        val owned = profile.ownedSkins.toMutableList()
        val pityMap = profile.suitPity.toMutableMap()
        val suitCoinsMap = profile.suitCoins.toMutableMap()

        var pity = (pityMap[suitId] as? Number)?.toInt() ?: 0
        var sCoins = (suitCoinsMap[suitId] as? Number)?.toInt() ?: 0
        val lines = mutableListOf<String>()

        for (i in 0 until count) {
            pity++
            val roll = rng.nextFloat() * 100f
            val dropped: SkinItem? = when {
                pity >= 150 -> findCode(if (rng.nextBoolean()) "c" else "w")
                roll < 2f -> findCode("c")
                roll < 4f -> findCode("w")
                roll < 12f -> findCode("g")
                roll < 16f -> findCode("a")
                roll < 50f -> findCode("m")
                roll < 85f -> findCode("p")
                else -> {
                    val m = 1 + rng.nextInt(2)
                    mats += m
                    lines.add("🔩 خامات ×$m")
                    null
                }
            }
            if (dropped != null) {
                if (dropped.id == "${suitId}c" || dropped.id == "${suitId}w") {
                    pity = 0
                }
                if (owned.contains(dropped.id)) {
                    val refundTokens = listOf(5, 10, 30, 80)[dropped.rarity.coerceIn(0, 3)]
                    sCoins += refundTokens
                    lines.add("${dropped.name} (مكرر +$refundTokens🔶)")
                } else {
                    owned.add(dropped.id)
                    lines.add("✨ ${dropped.name}")
                }
            }
        }
        pityMap[suitId] = pity.toLong()
        suitCoinsMap[suitId] = sCoins.toLong()

        updateFields(
            mapOf(
                "coins" to coins,
                "materials" to mats,
                "ownedSkins" to owned.distinct(),
                "suitPity" to pityMap,
                "suitCoins" to suitCoinsMap
            )
        )
        _gachaResult.value = GachaResultUi(
            title = "🎁 النتيجة",
            lines = lines,
            replayAction = {
                val latest = (profileState.value as? UiState.Success)?.data ?: return@GachaResultUi
                openSuitPack(latest, suitId, count)
            }
        )
    }

    fun buySuitItemWithTokens(profile: PlayerProfile, skin: SkinItem) {
        val suitId = skin.setId ?: return
        if (profile.ownedSkins.contains(skin.id)) return
        val price = GameCatalog.SUIT_TOKEN_PRICES[skin.rarity.coerceIn(0, 3)]
        val currentTokens = profile.suitCoinCount(suitId)
        if (currentTokens < price) {
            _bannerMessage.value = "🔶 عملات البدلة مش كفاية"
            return
        }
        val suitCoinsMap = profile.suitCoins.toMutableMap()
        suitCoinsMap[suitId] = (currentTokens - price).toLong()
        updateFields(
            mapOf(
                "suitCoins" to suitCoinsMap,
                "ownedSkins" to (profile.ownedSkins + skin.id).distinct()
            ),
            successMsg = "✅ اشتريت ${skin.name}"
        )
    }

    fun openCrate(profile: PlayerProfile, crateId: String, count: Int) {
        val crate = GameCatalog.CRATES.firstOrNull { it.id == crateId } ?: return
        val cost = if (count == 10) (crate.cost * 9).toLong() else crate.cost.toLong()
        if (profile.coins < cost) {
            _bannerMessage.value = "😅 العملات مش كفاية"
            return
        }
        val items = GameCatalog.crateItems(crate)
        var coins = profile.coins - cost
        var mats = profile.materials
        val owned = profile.ownedSkins.toMutableList()
        val lines = mutableListOf<String>()
        val weights = if (crate.cost >= 1000) listOf(10f, 30f, 40f, 20f) else listOf(40f, 35f, 20f, 5f)

        for (i in 0 until count) {
            val roll = rng.nextFloat() * 100f
            val picked: SkinItem? = when {
                roll < 3f -> GameCatalog.findSkin("${crate.id}w")
                roll < 8f -> {
                    mats += 2
                    lines.add("🔩 خامات ×2")
                    null
                }
                else -> {
                    var y = rng.nextFloat() * 100f
                    var r = 0
                    while (r < 3 && y >= weights[r]) {
                        y -= weights[r]
                        r++
                    }
                    val pool = items.filter { it.id != "${crate.id}w" && it.rarity == r }
                    if (pool.isNotEmpty()) pool[rng.nextInt(pool.size)]
                    else items[rng.nextInt(max(1, items.size - 1))]
                }
            }
            if (picked != null) {
                if (owned.contains(picked.id)) {
                    val refund = (crate.cost * 0.2f).roundToInt()
                    coins += refund
                    lines.add("${picked.name} (مكرر +$refund🪙)")
                } else {
                    owned.add(picked.id)
                    lines.add("✨ ${picked.name}")
                }
            }
        }

        updateFields(
            mapOf(
                "coins" to coins,
                "materials" to mats,
                "ownedSkins" to owned.distinct()
            )
        )
        _gachaResult.value = GachaResultUi(
            title = "🎁 النتيجة",
            lines = lines,
            replayAction = {
                val latest = (profileState.value as? UiState.Success)?.data ?: return@GachaResultUi
                openCrate(latest, crateId, count)
            }
        )
    }

    fun upgradeWeapon(profile: PlayerProfile, setId: String) {
        val lvl = profile.upgradeLevel(setId)
        val need = (lvl + 1) * 3L
        if (lvl >= 5 || profile.materials < need || !profile.ownedSkins.contains("${setId}w")) return
        val upgrades = profile.weaponUpgrades.toMutableMap()
        upgrades[setId] = (lvl + 1).toLong()
        updateFields(
            mapOf(
                "materials" to profile.materials - need,
                "weaponUpgrades" to upgrades
            ),
            successMsg = "🔧 تم التطوير إلى المستوى ${lvl + 1}"
        )
    }

    fun updateSettings(profile: PlayerProfile, transform: (GameSettings) -> GameSettings) {
        val updated = transform(profile.settingsObj())
        updateFields(mapOf("settings" to updated.toFirestoreMap()))
    }

    fun saveHudOffset(profile: PlayerProfile, buttonId: String, xFraction: Float, yFraction: Float) {
        val updated = profile.hudPositions.toMutableMap()
        updated[buttonId] = mapOf("x" to xFraction.toDouble(), "y" to yFraction.toDouble())
        updateFields(mapOf("hudPositions" to updated))
    }

    fun resetHudOffsets() {
        updateFields(mapOf("hudPositions" to emptyMap<String, Map<String, Double>>()))
    }

    fun startHudEditor() {
        _isEditingHud.value = true
    }

    fun finishHudEditor() {
        _isEditingHud.value = false
    }

    fun startMatch(profile: PlayerProfile) {
        _matchResultRecorded.value = false
        _lastCoinsAwarded.value = 0
        _isPaused.value = false
        _previewSkinId.value = null
        val cfg = MatchConfig(
            mapIndex = profile.selectedMap.toInt().coerceIn(0, 2),
            difficulty = profile.selectedDifficulty.toInt().coerceIn(0, 2),
            startWeaponId = profile.selectedStartWeapon.toInt().coerceIn(0, 48),
            perkIndex = profile.selectedPerk.toInt().coerceIn(0, 1),
            charSkinId = profile.equippedChar,
            weaponSkinId = profile.equippedWeapon,
            planeSkinId = profile.equippedPlane,
            grenadeSkinId = profile.equippedGrenade,
            upgrades = profile.upgradesAsIntMap(),
            settings = profile.settingsObj()
        )
        simulation.startMatch(cfg)
        _inMatch.value = true
    }

    fun pauseMatch() {
        if (!_inMatch.value) return
        simulation.paused = true
        _isPaused.value = true
    }

    fun resumeMatch() {
        simulation.paused = false
        _isPaused.value = false
    }

    fun exitMatchToLobby() {
        simulation.active = false
        simulation.paused = false
        _isPaused.value = false
        _inMatch.value = false
    }

    fun onMatchFinished(profile: PlayerProfile, kills: Int, rank: Int, won: Boolean, weaponUsed: String) {
        if (_matchResultRecorded.value) return
        _matchResultRecorded.value = true
        val earned = kills * 15 + (if (won) 250 else 0) + max(0, 40 - rank) * 3 + 30
        _lastCoinsAwarded.value = earned
        viewModelScope.launch {
            repository.recordMatchResult(
                userId = currentUserId,
                mapIndex = profile.selectedMap.toInt().coerceIn(0, 2),
                difficulty = profile.selectedDifficulty.toInt().coerceIn(0, 2),
                kills = kills,
                rank = rank,
                won = won,
                coinsEarned = earned,
                weaponUsed = weaponUsed,
                updatedCoins = profile.coins + earned,
                updatedTotalKills = profile.totalKills + kills,
                updatedTotalWins = profile.totalWins + (if (won) 1L else 0L),
                updatedTotalMatches = profile.totalMatches + 1L
            )
        }
    }

    private fun updateFields(fields: Map<String, Any?>, successMsg: String? = null) {
        viewModelScope.launch {
            val res = repository.updateProfileFields(currentUserId, fields)
            res.onSuccess {
                if (successMsg != null) _bannerMessage.value = successMsg
            }.onFailure {
                _bannerMessage.value = "⚠️ خطأ في الحفظ: ${it.localizedMessage ?: ""}"
            }
        }
    }

    private companion object {
        const val TAG = "GameViewModel"
    }
}
