package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FriendLookup
import com.example.data.Friendship
import com.example.data.GameSettings
import com.example.data.MatchRecord
import com.example.data.OnlineRoom
import com.example.data.PlayerDataSource
import com.example.data.PlayerProfile
import com.example.data.RoomPlayerState
import com.example.data.SocialMultiplayerDataSource
import com.example.engine3d.BattleSimulation
import com.example.engine3d.HudSnapshot
import com.example.engine3d.LobbyPreviewState
import com.example.engine3d.MatchConfig
import com.example.game.GameCatalog
import com.example.game.PassKind
import com.example.game.PassMissionEngine
import com.example.game.SkinItem
import com.example.game.SkinType
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.random.Random

enum class LobbyTab(val code: String, val title: String) {
    PLAY("p", "🎮 لعب"),
    PASS("b", "🎖️ الباسات"),
    ROOMS("r", "🌐 رومات"),
    FRIENDS("f", "👥 أصدقاء"),
    ZZC_STORE("z", "⚡ شحن ZC"),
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

data class GachaDropUi(
    val label: String,
    val rarity: Int,
    val isDuplicate: Boolean = false,
    val skin: SkinItem? = null
)

data class GachaResultUi(
    val title: String,
    val lines: List<String>,
    val drops: List<GachaDropUi> = emptyList(),
    val themeHexA: String = "#ffb020",
    val themeHexB: String = "#ff6a00",
    val replayAction: (() -> Unit)? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class GameViewModel(
    private val repository: PlayerDataSource,
    private val socialRepository: SocialMultiplayerDataSource,
    private val currentUserId: String,
    private val displayName: String
) : ViewModel() {

    val simulation = BattleSimulation()
    val isOnlineAvailable: Boolean get() = socialRepository.isOnlineAvailable
    val myUid: String get() = currentUserId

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

    private val _isOnlineMode = MutableStateFlow(false)
    val isOnlineMode: StateFlow<Boolean> = _isOnlineMode.asStateFlow()

    private val _selectedMode = MutableStateFlow("classic")
    val selectedMode: StateFlow<String> = _selectedMode.asStateFlow()

    private val _selectedSquadSize = MutableStateFlow(1)
    val selectedSquadSize: StateFlow<Int> = _selectedSquadSize.asStateFlow()

    private val _activeRoomCode = MutableStateFlow<String?>(null)
    val activeRoomCode: StateFlow<String?> = _activeRoomCode.asStateFlow()

    private val _foundFriend = MutableStateFlow<FriendLookup?>(null)
    val foundFriend: StateFlow<FriendLookup?> = _foundFriend.asStateFlow()

    private val _friendsPresence = MutableStateFlow<Map<String, FriendLookup>>(emptyMap())
    val friendsPresence: StateFlow<Map<String, FriendLookup>> = _friendsPresence.asStateFlow()

    private val _matchResultRecorded = MutableStateFlow(false)
    private val _lastCoinsAwarded = MutableStateFlow(0)
    val lastCoinsAwarded: StateFlow<Int> = _lastCoinsAwarded.asStateFlow()

    private val _lastXpAwarded = MutableStateFlow(0)
    val lastXpAwarded: StateFlow<Int> = _lastXpAwarded.asStateFlow()

    private val _lastZzcAwarded = MutableStateFlow(0)
    val lastZzcAwarded: StateFlow<Int> = _lastZzcAwarded.asStateFlow()

    private val _lastLevelUpTo = MutableStateFlow<Int?>(null)
    val lastLevelUpTo: StateFlow<Int?> = _lastLevelUpTo.asStateFlow()

    private val _profileInitError = MutableStateFlow<String?>(null)

    private var liveSyncJob: Job? = null
    private var launchedRoomId: String? = null
    private var isForeground: Boolean = true
    private val rng = Random(System.currentTimeMillis())

    val profileState: StateFlow<UiState<PlayerProfile>> = combine(
        repository.observeProfile(currentUserId).onStart { emit(null) },
        _profileInitError
    ) { profile, initErr ->
        when {
            profile != null -> UiState.Success(profile)
            !initErr.isNullOrBlank() -> UiState.Error(initErr)
            else -> UiState.Loading
        }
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

    val openRooms: StateFlow<List<OnlineRoom>> = socialRepository.observeOpenRooms()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val activeRoom: StateFlow<OnlineRoom?> = _activeRoomCode
        .flatMapLatest { code ->
            if (code.isNullOrBlank()) flowOf(null) else socialRepository.observeRoom(code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), null)

    val roomPlayers: StateFlow<List<RoomPlayerState>> = _activeRoomCode
        .flatMapLatest { code ->
            if (code.isNullOrBlank()) flowOf(emptyList()) else socialRepository.observeRoomPlayers(code)
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    val friendships: StateFlow<List<Friendship>> = socialRepository.observeFriendships(currentUserId)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), emptyList())

    init {
        retryProfileInitialization()
        viewModelScope.launch {
            activeRoom.collect { room ->
                if (room != null && room.status == "playing" && !_inMatch.value && launchedRoomId != room.id) {
                    val profile = (profileState.value as? UiState.Success)?.data
                    if (profile != null) {
                        launchedRoomId = room.id
                        startOnlineRoomMatch(profile, room)
                    }
                }
            }
        }
        viewModelScope.launch {
            friendships.collect { list ->
                if (isOnlineAvailable && list.any { it.status == "accepted" }) {
                    refreshFriendsPresence()
                }
            }
        }
        viewModelScope.launch {
            var tick = 0
            while (isActive) {
                delay(10_000L)
                tick++
                if (!isOnlineAvailable) continue
                if (isForeground && (_selectedTab.value == LobbyTab.FRIENDS || _selectedTab.value == LobbyTab.ROOMS)) {
                    refreshFriendsPresence()
                }
                if (isForeground && tick % 4 == 0) {
                    publishCurrentPresence(online = true)
                }
            }
        }
    }

    fun retryProfileInitialization() {
        _profileInitError.value = null
        viewModelScope.launch {
            val res = withTimeoutOrNull(5000L) {
                repository.ensureProfileInitialized(currentUserId, displayName)
            }
            if (res == null) {
                val msg = "تعذر الاتصال بالسحابة حالياً — يمكنك المحاولة مجدداً أو الدخول أوفلاين بالأسفل"
                _profileInitError.value = msg
                _bannerMessage.value = msg
            } else {
                res.onFailure {
                    val msg = "تعذر تهيئة الملف الشخصي السحابي: ${it.localizedMessage ?: "تحقق من اتصال الإنترنت"}"
                    _profileInitError.value = msg
                    _bannerMessage.value = msg
                }
            }
        }
    }

    fun selectTab(tab: LobbyTab) {
        _selectedTab.value = tab
        _selectedPackId.value = null
        _previewSkinId.value = null
        _bannerMessage.value = null
        if (tab == LobbyTab.FRIENDS || tab == LobbyTab.ROOMS) {
            refreshFriendsPresence()
        }
    }

    fun setAppForeground(foreground: Boolean) {
        isForeground = foreground
        if (foreground) {
            publishCurrentPresence(online = true)
            if (_selectedTab.value == LobbyTab.FRIENDS || _selectedTab.value == LobbyTab.ROOMS) {
                refreshFriendsPresence()
            }
        } else {
            publishCurrentPresence(online = false, overrideStatus = "offline")
        }
    }

    private fun publishCurrentPresence(online: Boolean, overrideStatus: String? = null) {
        if (!isOnlineAvailable) return
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val hideOnline = profile.settingsObj().hideOnlineStatus
        val effectiveOnline = online && !hideOnline
        val status = if (hideOnline) {
            "offline"
        } else {
            overrideStatus ?: when {
                !online -> "offline"
                _inMatch.value -> "playing"
                else -> "lobby"
            }
        }
        val roomCode = if (hideOnline) "" else _activeRoomCode.value.orEmpty()
        viewModelScope.launch {
            socialRepository.updatePresence(profile, online = effectiveOnline, activityStatus = status, roomCode = roomCode)
        }
    }

    fun refreshFriendsPresence() {
        if (!isOnlineAvailable) return
        val codes = friendships.value
            .filter { it.status == "accepted" }
            .map { it.otherCode(currentUserId) }
            .filter { it.length >= 3 }
            .distinct()
        if (codes.isEmpty()) return
        viewModelScope.launch {
            val map = socialRepository.fetchFriendsPresence(codes)
            if (map.isNotEmpty()) {
                _friendsPresence.value = map
            }
        }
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

    fun showBanner(msg: String) {
        _bannerMessage.value = msg
    }

    fun dismissGachaResult() {
        _gachaResult.value = null
    }

    fun setOnlineMode(online: Boolean) {
        if (online && !isOnlineAvailable) {
            _bannerMessage.value = "⚠️ هذه النسخة مبنية بدون google-services.json (لا يُرفع مع GitHub). لتفعيل الأونلاين حمّل الـ APK من ⚙️ في AI Studio أو أضف GOOGLE_SERVICES_JSON في GitHub Secrets."
            _isOnlineMode.value = false
            return
        }
        _isOnlineMode.value = online
    }

    fun setGameMode(mode: String) {
        val valid = setOf("classic", "arena", "zombie", "sniper", "payload", "training")
        _selectedMode.value = if (mode in valid) mode else "classic"
    }

    fun setSquadSize(size: Int) {
        _selectedSquadSize.value = when (size) {
            2 -> 2
            4 -> 4
            else -> 1
        }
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

    fun buyShopSkinWithZzc(profile: PlayerProfile, skin: SkinItem) {
        if (profile.ownedSkins.contains(skin.id)) return
        val coinPrice = GameCatalog.SHOP_PRICES[skin.rarity.coerceIn(0, 3)]
        val zzcCost = max(2L, (coinPrice / 45L))
        if (profile.zzc < zzcCost) {
            _bannerMessage.value = "⚡ رصيد ZC مش كفاية (مطلوب $zzcCost ZC)"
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
                "zzc" to profile.zzc - zzcCost,
                "ownedSkins" to updatedSkins,
                field to skin.id
            ),
            successMsg = "⚡ اشتريت ${skin.name} بـ $zzcCost ZC!"
        )
    }

    fun creditPurchasedZzc(amount: Long, label: String) {
        val latest = (profileState.value as? UiState.Success)?.data ?: return
        updateFields(
            mapOf("zzc" to latest.zzc + amount),
            successMsg = "⚡ تمت إضافة +$amount ZC لحسابك ($label)"
        )
    }

    fun exchangeZzcForBundle(profile: PlayerProfile, zzcCost: Long, bonusCoins: Long, bonusMaterials: Long) {
        if (profile.zzc < zzcCost) {
            _bannerMessage.value = "⚡ رصيد ZC غير كافٍ — يمكنك شحنه من هذه الصفحة"
            return
        }
        updateFields(
            mapOf(
                "zzc" to profile.zzc - zzcCost,
                "coins" to profile.coins + bonusCoins,
                "materials" to profile.materials + bonusMaterials
            ),
            successMsg = "✅ تم استبدال $zzcCost ZC بـ +$bonusCoins 🪙${if (bonusMaterials > 0) " و +$bonusMaterials 🔩" else ""}"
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

        val coins = profile.coins - cost
        var mats = profile.materials
        val owned = profile.ownedSkins.toMutableList()
        val pityMap = profile.suitPity.toMutableMap()
        val suitCoinsMap = profile.suitCoins.toMutableMap()

        var pity = (pityMap[suitId] as? Number)?.toInt() ?: 0
        var sCoins = (suitCoinsMap[suitId] as? Number)?.toInt() ?: 0
        val lines = mutableListOf<String>()
        val drops = mutableListOf<GachaDropUi>()
        val suitMeta = GameCatalog.SUIT_SETS.firstOrNull { it.id == suitId }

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
                    val lbl = "🔩 خامات تطوير ×$m"
                    lines.add(lbl)
                    drops.add(GachaDropUi(label = lbl, rarity = 1))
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
                    val lbl = "${dropped.name} (مكرر +$refundTokens🔶)"
                    lines.add(lbl)
                    drops.add(GachaDropUi(label = lbl, rarity = dropped.rarity, isDuplicate = true, skin = dropped))
                } else {
                    owned.add(dropped.id)
                    val lbl = "✨ ${dropped.name}"
                    lines.add(lbl)
                    drops.add(GachaDropUi(label = lbl, rarity = dropped.rarity, isDuplicate = false, skin = dropped))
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
                "suitPity" to PlayerProfile.compactLongMap(pityMap),
                "suitCoins" to PlayerProfile.compactLongMap(suitCoinsMap)
            )
        )
        _gachaResult.value = GachaResultUi(
            title = "🎁 فتح صندوق ${suitMeta?.name ?: "البدلة الأسطورية"}",
            lines = lines,
            drops = drops,
            themeHexA = suitMeta?.colorA ?: "#ffb020",
            themeHexB = suitMeta?.colorB ?: "#ff6a00",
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
                "suitCoins" to PlayerProfile.compactLongMap(suitCoinsMap),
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
        val drops = mutableListOf<GachaDropUi>()
        val weights = if (crate.cost >= 1000) listOf(10f, 30f, 40f, 20f) else listOf(40f, 35f, 20f, 5f)

        for (i in 0 until count) {
            val roll = rng.nextFloat() * 100f
            val picked: SkinItem? = when {
                roll < 3f -> GameCatalog.findSkin("${crate.id}w")
                roll < 8f -> {
                    mats += 2
                    val lbl = "🔩 خامات تطوير ×2"
                    lines.add(lbl)
                    drops.add(GachaDropUi(label = lbl, rarity = 1))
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
                    val lbl = "${picked.name} (مكرر +$refund🪙)"
                    lines.add(lbl)
                    drops.add(GachaDropUi(label = lbl, rarity = picked.rarity, isDuplicate = true, skin = picked))
                } else {
                    owned.add(picked.id)
                    val lbl = "✨ ${picked.name}"
                    lines.add(lbl)
                    drops.add(GachaDropUi(label = lbl, rarity = picked.rarity, isDuplicate = false, skin = picked))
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
            title = "🎁 فتح ${crate.name}",
            lines = lines,
            drops = drops,
            themeHexA = "#ffb020",
            themeHexB = "#ff6a00",
            replayAction = {
                val latest = (profileState.value as? UiState.Success)?.data ?: return@GachaResultUi
                openCrate(latest, crateId, count)
            }
        )
    }

    private fun applyPassPoints(
        pity: MutableMap<String, Long>,
        profile: PlayerProfile,
        passKind: PassKind,
        delta: Long
    ) {
        if (delta <= 0L) return
        when (passKind) {
            PassKind.ROYALE -> {
                val cur = (pity["_rp_pts"] as? Number)?.toLong() ?: profile.rpPoints()
                pity["_rp_pts"] = cur + delta
            }
            PassKind.BONUS, PassKind.PRIZE_PATH, PassKind.STORM -> {
                val curA = (pity["_pp_a"] as? Number)?.toLong() ?: 0L
                val bp = ((curA ushr 0) and 0xFFFFFL) + (if (passKind == PassKind.BONUS) delta else 0L)
                val pp = ((curA ushr 20) and 0xFFFFFL) + (if (passKind == PassKind.PRIZE_PATH) delta else 0L)
                val sp = ((curA ushr 40) and 0xFFFFFL) + (if (passKind == PassKind.STORM) delta else 0L)
                pity["_pp_a"] = PlayerProfile.packPassPointsA(bp, pp, sp)
            }
            PassKind.HUNTER -> {
                val curB = (pity["_pp_b"] as? Number)?.toLong() ?: 0L
                val hp = (curB and 0xFFFFFL) + delta
                val elite = ((curB ushr 20) and 1L) == 1L
                pity["_pp_b"] = PlayerProfile.packPassPointsB(hp, elite)
            }
            PassKind.LEGEND, PassKind.CYBER, PassKind.TITAN -> {
                val curD = (pity["_pp_d"] as? Number)?.toLong() ?: 0L
                val lp = ((curD ushr 0) and 0xFFFFFL) + (if (passKind == PassKind.LEGEND) delta else 0L)
                val cp = ((curD ushr 20) and 0xFFFFFL) + (if (passKind == PassKind.CYBER) delta else 0L)
                val tp = ((curD ushr 40) and 0xFFFFFL) + (if (passKind == PassKind.TITAN) delta else 0L)
                pity["_pp_d"] = PlayerProfile.packPassPointsD(lp, cp, tp)
            }
        }
    }

    fun claimRotatingMission(profile: PlayerProfile, slot: Int, passKind: PassKind = PassKind.ROYALE) {
        val mission = PassMissionEngine.missionForSlot(profile, slot, passKind)
        if (!mission.completed) {
            _bannerMessage.value = "⚠️ أكمل متطلبات المهمة أولاً (${mission.progress}/${mission.target})"
            return
        }
        val upgrades = profile.weaponUpgrades.toMutableMap()
        val nextCycle = mission.cycle + 1
        val nextMetric = PassMissionEngine.metricFor(passKind, slot, nextCycle)
        val nextBase = PassMissionEngine.metricValue(profile, nextMetric)
        PlayerProfile.updatePackedMissionPair(upgrades, passKind.code, slot, nextCycle, nextBase)

        val pity = profile.suitPity.toMutableMap()
        applyPassPoints(pity, profile, passKind, mission.rewardRp)

        updateFields(
            mapOf(
                "coins" to (profile.coins + mission.rewardCoins),
                "zzc" to (profile.zzc + mission.rewardZzc),
                "materials" to (profile.materials + mission.rewardMaterials),
                "weaponUpgrades" to PlayerProfile.compactLongMap(upgrades),
                "suitPity" to PlayerProfile.compactLongMap(pity)
            ),
            successMsg = "🎖️ تم الاستلام (+${mission.rewardRp} ${passKind.ptsCode}) وتجددت بمهمة جديدة!"
        )
    }

    fun rerollRotatingMission(profile: PlayerProfile, slot: Int, passKind: PassKind = PassKind.ROYALE) {
        val cost = 50L
        if (profile.coins < cost) {
            _bannerMessage.value = "⚠️ تحتاج 50 🪙 لتبديل المهمة بمهمة جديدة"
            return
        }
        val mission = PassMissionEngine.missionForSlot(profile, slot, passKind)
        val upgrades = profile.weaponUpgrades.toMutableMap()
        val nextCycle = mission.cycle + 1
        val nextMetric = PassMissionEngine.metricFor(passKind, slot, nextCycle)
        val nextBase = PassMissionEngine.metricValue(profile, nextMetric)
        PlayerProfile.updatePackedMissionPair(upgrades, passKind.code, slot, nextCycle, nextBase)

        updateFields(
            mapOf(
                "coins" to (profile.coins - cost),
                "weaponUpgrades" to PlayerProfile.compactLongMap(upgrades)
            ),
            successMsg = "🔄 تم تجديد المهمة بتحدي جديد مختلف!"
        )
    }

    fun claimAllMissions(profile: PlayerProfile, passKind: PassKind = PassKind.ROYALE) {
        val completed = PassMissionEngine.allActiveMissions(profile, passKind).filter { it.completed }
        if (completed.isEmpty()) {
            _bannerMessage.value = "ℹ️ مفيش مهام مكتملة حالياً — العب وهي تتجدد تلقائياً!"
            return
        }
        val upgrades = profile.weaponUpgrades.toMutableMap()
        var totalCoins = 0L
        var totalZzc = 0L
        var totalMats = 0L
        var totalPts = 0L
        for (m in completed) {
            val nextCycle = m.cycle + 1
            val nextMetric = PassMissionEngine.metricFor(passKind, m.slot, nextCycle)
            val nextBase = PassMissionEngine.metricValue(profile, nextMetric)
            PlayerProfile.updatePackedMissionPair(upgrades, passKind.code, m.slot, nextCycle, nextBase)
            totalCoins += m.rewardCoins
            totalZzc += m.rewardZzc
            totalMats += m.rewardMaterials
            totalPts += m.rewardRp
        }
        val pity = profile.suitPity.toMutableMap()
        applyPassPoints(pity, profile, passKind, totalPts)

        updateFields(
            mapOf(
                "coins" to (profile.coins + totalCoins),
                "zzc" to (profile.zzc + totalZzc),
                "materials" to (profile.materials + totalMats),
                "weaponUpgrades" to PlayerProfile.compactLongMap(upgrades),
                "suitPity" to PlayerProfile.compactLongMap(pity)
            ),
            successMsg = "⚡ استلمت ${completed.size} مهام (+$totalCoins 🪙, +$totalPts ${passKind.ptsCode}) وتجددت فوراً!"
        )
    }

    fun claimNextRpTier(profile: PlayerProfile) = claimNextPassTier(profile, PassKind.ROYALE)

    fun claimNextPassTier(profile: PlayerProfile, passKind: PassKind) {
        val nextTier = profile.passTierClaimed(passKind.code) + 1
        if (profile.passLevel(passKind.code) < nextTier) {
            _bannerMessage.value = "🔒 اجمع المزيد من نقاط ${passKind.ptsCode} للوصول لمستوى $nextTier"
            return
        }
        val isElite = passKind == PassKind.BONUS && profile.isBonusPassElite()
        val reward = PassMissionEngine.tierRewardFor(nextTier, passKind, isElite)
        val upgrades = profile.weaponUpgrades.toMutableMap()
        val pity = profile.suitPity.toMutableMap()

        when (passKind) {
            PassKind.ROYALE -> {
                upgrades["_rp_tclm"] = nextTier.toLong()
            }
            PassKind.BONUS, PassKind.PRIZE_PATH, PassKind.STORM, PassKind.HUNTER -> {
                val bp = if (passKind == PassKind.BONUS) nextTier else profile.passTierClaimed("bp")
                val pp = if (passKind == PassKind.PRIZE_PATH) nextTier else profile.passTierClaimed("pp")
                val sp = if (passKind == PassKind.STORM) nextTier else profile.passTierClaimed("sp")
                val hp = if (passKind == PassKind.HUNTER) nextTier else profile.passTierClaimed("hp")
                pity["_pp_c"] = PlayerProfile.packPassClaimed(bp, pp, sp, hp)
            }
            PassKind.LEGEND, PassKind.CYBER, PassKind.TITAN -> {
                val lp = if (passKind == PassKind.LEGEND) nextTier else profile.passTierClaimed("lp")
                val cp = if (passKind == PassKind.CYBER) nextTier else profile.passTierClaimed("cp")
                val tp = if (passKind == PassKind.TITAN) nextTier else profile.passTierClaimed("tp")
                pity["_pp_e"] = PlayerProfile.packPassClaimedE(lp, cp, tp)
            }
        }
        val nextOwned = if (reward.bonusSkinId != null) {
            (profile.ownedSkins + reward.bonusSkinId).distinct()
        } else {
            profile.ownedSkins
        }
        updateFields(
            mapOf(
                "coins" to (profile.coins + reward.coins),
                "zzc" to (profile.zzc + reward.zzc),
                "materials" to (profile.materials + reward.materials),
                "ownedSkins" to nextOwned,
                "weaponUpgrades" to PlayerProfile.compactLongMap(upgrades),
                "suitPity" to PlayerProfile.compactLongMap(pity)
            ),
            successMsg = "🏆 مبروك! استلمت جائزة ${passKind.ptsCode} مستوى $nextTier!"
        )
    }

    fun activateBonusPassElite(profile: PlayerProfile) {
        if (profile.isBonusPassElite()) {
            _bannerMessage.value = "💎 بونص باس النخبة مفعّل بالفعل!"
            return
        }
        val cost = 120L
        if (profile.zzc < cost) {
            _bannerMessage.value = "⚡ تحتاج 120 ZC لتفعيل بونص باس النخبة (+50% جوائز + 300 BP)"
            return
        }
        val pity = profile.suitPity.toMutableMap()
        applyPassPoints(pity, profile, PassKind.BONUS, 300L)
        val curB = (pity["_pp_b"] as? Number)?.toLong() ?: 0L
        pity["_pp_b"] = PlayerProfile.packPassPointsB(curB and 0xFFFFFL, bpElite = true)

        updateFields(
            mapOf(
                "zzc" to (profile.zzc - cost),
                "materials" to (profile.materials + 8L),
                "suitPity" to PlayerProfile.compactLongMap(pity)
            ),
            successMsg = "💎 تم تفعيل بونص باس النخبة! (+300 BP و +8 🔩 و +50% مكافآت)"
        )
    }

    fun claimDailyLoginReward(profile: PlayerProfile) {
        val todayEpoch = System.currentTimeMillis() / 86_400_000L
        val lastEpoch = profile.dailyLastEpochDay()
        if (lastEpoch == todayEpoch) {
            _bannerMessage.value = "✅ استلمت مكافأة اليوم بالفعل — ارجع بكرة!"
            return
        }
        val nextDay = if (lastEpoch == todayEpoch - 1L) {
            (profile.dailyStreakDay() % 7) + 1
        } else {
            1
        }
        val reward = PassMissionEngine.DAILY_REWARDS[nextDay - 1]
        val pity = profile.suitPity.toMutableMap()
        pity["_daily_day"] = nextDay.toLong()
        pity["_daily_epoch"] = todayEpoch
        updateFields(
            mapOf(
                "coins" to (profile.coins + reward.coins),
                "zzc" to (profile.zzc + reward.zzc),
                "materials" to (profile.materials + reward.materials),
                "suitPity" to pity
            ),
            successMsg = "🎁 استلمت مكافأة اليوم $nextDay: ${reward.label}!"
        )
    }

    fun claimPassReward(
        profile: PlayerProfile,
        rewardId: String,
        reqKills: Long = 0L,
        reqWins: Long = 0L,
        reqMatches: Long = 0L,
        reqLevel: Int = 1,
        rewardCoins: Long = 0L,
        rewardZzc: Long = 0L,
        rewardMaterials: Long = 0L
    ) {
        if (profile.ownedSkins.contains(rewardId)) return
        if (profile.totalKills < reqKills || profile.totalWins < reqWins ||
            profile.totalMatches < reqMatches || profile.accountLevel() < reqLevel
        ) {
            _bannerMessage.value = "⚠️ أكمل متطلبات المهمة أولاً لاستلام المكافأة"
            return
        }
        val nextOwned = (profile.ownedSkins + rewardId).distinct()
        updateFields(
            mapOf(
                "ownedSkins" to nextOwned,
                "coins" to (profile.coins + rewardCoins),
                "zzc" to (profile.zzc + rewardZzc),
                "materials" to (profile.materials + rewardMaterials)
            ),
            successMsg = "🎖️ تم استلام المكافأة!"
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
                "weaponUpgrades" to PlayerProfile.compactLongMap(upgrades)
            ),
            successMsg = "🔧 تم التطوير إلى المستوى ${lvl + 1}"
        )
    }

    fun updateSettings(profile: PlayerProfile, transform: (GameSettings) -> GameSettings) {
        val prevHide = profile.settingsObj().hideOnlineStatus
        val updated = transform(profile.settingsObj())
        updateFields(mapOf("settings" to updated.toFirestoreMap()))
        if (updated.hideOnlineStatus != prevHide && isOnlineAvailable) {
            viewModelScope.launch {
                socialRepository.updatePresence(
                    profile,
                    online = !updated.hideOnlineStatus,
                    activityStatus = if (updated.hideOnlineStatus) "offline" else if (_inMatch.value) "playing" else "lobby",
                    roomCode = if (updated.hideOnlineStatus) "" else _activeRoomCode.value.orEmpty()
                )
            }
        }
    }

    fun resetSettingsToDefaults() {
        updateFields(
            mapOf("settings" to PlayerProfile.defaultSettingsMap()),
            successMsg = "🔄 تمت استعادة الإعدادات الافتراضية"
        )
    }

    fun updateDisplayName(rawName: String) {
        val clean = rawName.trim().take(24)
        if (clean.length < 2) {
            _bannerMessage.value = "⚠️ الاسم يجب أن يكون حرفين على الأقل"
            return
        }
        updateFields(
            mapOf("displayName" to clean),
            successMsg = "✅ تم تغيير اسم القائد إلى: $clean"
        )
    }

    fun saveHudOffset(
        profile: PlayerProfile,
        buttonId: String,
        xFraction: Float,
        yFraction: Float,
        scale: Float = 1f
    ) {
        val updated = profile.hudPositions.toMutableMap()
        updated[buttonId] = mapOf(
            "x" to xFraction.toDouble(),
            "y" to yFraction.toDouble(),
            "s" to scale.coerceIn(0.65f, 1.65f).toDouble()
        )
        updateFields(mapOf("hudPositions" to updated))
    }

    fun scaleAllHudButtons(
        profile: PlayerProfile,
        scale: Float,
        defaults: Map<String, Pair<Float, Float>>
    ) {
        val clamped = scale.coerceIn(0.65f, 1.65f).toDouble()
        val updated = profile.hudPositions.toMutableMap()
        defaults.forEach { (id, defPos) ->
            val cur = updated[id]
            val x = (cur?.get("x") as? Number)?.toDouble() ?: defPos.first.toDouble()
            val y = (cur?.get("y") as? Number)?.toDouble() ?: defPos.second.toDouble()
            updated[id] = mapOf("x" to x, "y" to y, "s" to clamped)
        }
        updateFields(mapOf("hudPositions" to updated), successMsg = "✅ تم ضبط حجم كل أزرار التحكم")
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
        if (_isOnlineMode.value && isOnlineAvailable) {
            quickOnlineMatch(profile)
            return
        }
        startOfflineMatch(profile)
    }

    fun startOfflineMatch(profile: PlayerProfile) {
        liveSyncJob?.cancel()
        _activeRoomCode.value = null
        resetMatchTrackers()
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
            settings = profile.settingsObj(),
            mode = _selectedMode.value,
            squadSize = if (_selectedMode.value == "classic") _selectedSquadSize.value else 1,
            isOnlineRoom = false,
            fillBots = true,
            myUid = currentUserId,
            myName = profile.displayName
        )
        simulation.startMatch(cfg)
        _inMatch.value = true
        publishCurrentPresence(online = true, overrideStatus = "playing")
    }

    fun quickOnlineMatch(profile: PlayerProfile) {
        val onlineMode = if (_selectedMode.value == "arena") "arena" else "classic"
        viewModelScope.launch {
            val res = socialRepository.quickMatchmaking(
                profile = profile,
                mode = onlineMode,
                mapIndex = profile.selectedMap.toInt().coerceIn(0, 2)
            )
            res.onSuccess { code ->
                launchedRoomId = null
                _activeRoomCode.value = code
                _selectedTab.value = LobbyTab.ROOMS
                _bannerMessage.value = "🌐 دخلت روم البحث السريع ($code) — اضغط ابدأ أو انتظر اللاعبين"
            }.onFailure {
                _bannerMessage.value = "⚠️ ${it.localizedMessage ?: "تعذر الدخول للعب الأونلاين"}"
            }
        }
    }

    fun createCustomRoom(
        profile: PlayerProfile,
        roomName: String,
        mode: String,
        mapIndex: Int,
        fillBots: Boolean,
        publicRoom: Boolean,
        maxPlayers: Int
    ) {
        viewModelScope.launch {
            val res = socialRepository.createRoom(profile, roomName, mode, mapIndex, fillBots, publicRoom, maxPlayers)
            res.onSuccess { code ->
                launchedRoomId = null
                _activeRoomCode.value = code
                _selectedTab.value = LobbyTab.ROOMS
                _bannerMessage.value = "🏠 تم إنشاء الروم: $code"
            }.onFailure {
                _bannerMessage.value = "⚠️ ${it.localizedMessage ?: "تعذر إنشاء الروم"}"
            }
        }
    }

    fun joinRoomByCode(profile: PlayerProfile, code: String) {
        viewModelScope.launch {
            val res = socialRepository.joinRoom(profile, code)
            res.onSuccess { room ->
                launchedRoomId = null
                _activeRoomCode.value = room.id
                _selectedTab.value = LobbyTab.ROOMS
                _bannerMessage.value = "✅ انضممت إلى روم ${room.roomName} (${room.id})"
            }.onFailure {
                _bannerMessage.value = "⚠️ ${it.localizedMessage ?: "تعذر دخول الروم"}"
            }
        }
    }

    fun toggleRoomReady(currentlyReady: Boolean) {
        val code = _activeRoomCode.value ?: return
        viewModelScope.launch {
            socialRepository.setPlayerReady(code, currentUserId, !currentlyReady)
        }
    }

    fun hostStartRoom() {
        val code = _activeRoomCode.value ?: return
        viewModelScope.launch {
            socialRepository.startRoomMatch(code).onFailure {
                _bannerMessage.value = "⚠️ ${it.localizedMessage ?: "تعذر بدء الروم"}"
            }
        }
    }

    fun leaveActiveRoom() {
        val code = _activeRoomCode.value ?: return
        viewModelScope.launch {
            socialRepository.leaveRoom(code, currentUserId)
            _activeRoomCode.value = null
            launchedRoomId = null
        }
    }

    private fun startOnlineRoomMatch(profile: PlayerProfile, room: OnlineRoom) {
        resetMatchTrackers()
        val cfg = MatchConfig(
            mapIndex = room.mapIndex.toInt().coerceIn(0, 2),
            difficulty = profile.selectedDifficulty.toInt().coerceIn(0, 2),
            startWeaponId = profile.selectedStartWeapon.toInt().coerceIn(0, 48),
            perkIndex = profile.selectedPerk.toInt().coerceIn(0, 1),
            charSkinId = profile.equippedChar,
            weaponSkinId = profile.equippedWeapon,
            planeSkinId = profile.equippedPlane,
            grenadeSkinId = profile.equippedGrenade,
            upgrades = profile.upgradesAsIntMap(),
            settings = profile.settingsObj(),
            mode = room.mode,
            isOnlineRoom = true,
            fillBots = room.fillBots,
            myUid = currentUserId,
            myName = profile.displayName,
            roomCode = room.id
        )
        simulation.startMatch(cfg)
        _inMatch.value = true
        publishCurrentPresence(online = true, overrideStatus = "playing")
        startLiveMultiplayerSync(room.id)
    }

    private fun startLiveMultiplayerSync(roomCode: String) {
        liveSyncJob?.cancel()
        liveSyncJob = viewModelScope.launch {
            launch {
                socialRepository.observeRoomPlayers(roomCode).collect { players ->
                    simulation.syncRemotePlayers(players, currentUserId)
                }
            }
            launch {
                socialRepository.observeIncomingHits(roomCode, currentUserId).collect { hits ->
                    simulation.applyIncomingHits(hits)
                }
            }
            while (isActive && _inMatch.value) {
                val latestProfile = (profileState.value as? UiState.Success)?.data
                if (latestProfile != null) {
                    socialRepository.publishPlayerState(
                        roomCode = roomCode,
                        profile = latestProfile,
                        state = simulation.exportLiveSyncPayload()
                    )
                    val outgoing = simulation.drainOutgoingHits()
                    for (hit in outgoing) {
                        socialRepository.sendPvpHit(
                            roomCode = roomCode,
                            attackerUid = currentUserId,
                            attackerName = latestProfile.displayName,
                            targetUid = hit.targetUid,
                            damage = hit.damage,
                            headshot = hit.headshot,
                            weaponName = hit.weaponName
                        )
                    }
                }
                delay(140L)
            }
        }
    }

    fun searchFriendByCode(code: String) {
        viewModelScope.launch {
            _foundFriend.value = null
            val res = socialRepository.lookupFriendByCode(code)
            res.onSuccess { found ->
                if (found == null) _bannerMessage.value = "❌ مفيش لاعب بهذا الكود"
                _foundFriend.value = found
            }.onFailure {
                _bannerMessage.value = "⚠️ ${it.localizedMessage ?: "تعذر البحث عن الصديق"}"
            }
        }
    }

    fun sendFriendRequest(profile: PlayerProfile, target: FriendLookup) {
        viewModelScope.launch {
            socialRepository.sendFriendRequest(profile, target)
                .onSuccess {
                    _foundFriend.value = null
                    _bannerMessage.value = "✅ تم إرسال طلب الصداقة لـ ${target.displayName}"
                }
                .onFailure {
                    _bannerMessage.value = "⚠️ ${it.localizedMessage ?: "تعذر إرسال الطلب"}"
                }
        }
    }

    fun acceptFriendRequest(pairId: String) {
        viewModelScope.launch {
            socialRepository.acceptFriendRequest(pairId)
                .onSuccess { _bannerMessage.value = "🤝 تم قبول الصداقة" }
        }
    }

    fun removeFriendship(pairId: String) {
        viewModelScope.launch {
            socialRepository.removeFriendship(pairId)
        }
    }

    fun inviteFriendToActiveRoom(pairId: String) {
        val code = _activeRoomCode.value
        if (code.isNullOrBlank()) {
            _bannerMessage.value = "⚠️ ادخل أو أنشئ روم الأول عشان تبعت دعوة"
            return
        }
        viewModelScope.launch {
            socialRepository.sendRoomInvite(pairId, code)
                .onSuccess { _bannerMessage.value = "📩 تم إرسال دعوة الروم ($code) لصديقك!" }
        }
    }

    fun quickInviteFriendToRoom(profile: PlayerProfile, pairId: String, friendName: String) {
        val existingCode = _activeRoomCode.value
        if (!existingCode.isNullOrBlank()) {
            viewModelScope.launch {
                socialRepository.sendRoomInvite(pairId, existingCode)
                    .onSuccess { _bannerMessage.value = "📩 تم إرسال دعوة الروم ($existingCode) إلى $friendName!" }
            }
            return
        }
        val onlineMode = if (_selectedMode.value == "arena") "arena" else "classic"
        viewModelScope.launch {
            val res = socialRepository.createRoom(
                profile = profile,
                roomName = "معركة ${profile.displayName.take(12)}",
                mode = onlineMode,
                mapIndex = profile.selectedMap.toInt().coerceIn(0, 2),
                fillBots = true,
                publicRoom = false,
                maxPlayers = 40
            )
            res.onSuccess { code ->
                launchedRoomId = null
                _activeRoomCode.value = code
                _selectedTab.value = LobbyTab.ROOMS
                socialRepository.sendRoomInvite(pairId, code)
                publishCurrentPresence(online = true, overrideStatus = "lobby")
                _bannerMessage.value = "🏠 تم إنشاء روم ($code) وإرسال الدعوة إلى $friendName!"
            }.onFailure {
                _bannerMessage.value = "⚠️ ${it.localizedMessage ?: "تعذر إنشاء الروم للدعوة"}"
            }
        }
    }

    private fun resetMatchTrackers() {
        _matchResultRecorded.value = false
        _lastCoinsAwarded.value = 0
        _lastXpAwarded.value = 0
        _lastZzcAwarded.value = 0
        _lastLevelUpTo.value = null
        _isPaused.value = false
        _previewSkinId.value = null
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
        liveSyncJob?.cancel()
        liveSyncJob = null
        simulation.active = false
        simulation.paused = false
        _isPaused.value = false
        _inMatch.value = false
        val code = _activeRoomCode.value
        if (code != null) {
            viewModelScope.launch {
                socialRepository.leaveRoom(code, currentUserId)
                _activeRoomCode.value = null
                launchedRoomId = null
                publishCurrentPresence(online = true, overrideStatus = "lobby")
            }
        } else {
            publishCurrentPresence(online = true, overrideStatus = "lobby")
        }
    }

    fun onMatchFinished(profile: PlayerProfile, snap: HudSnapshot) {
        if (_matchResultRecorded.value) return
        _matchResultRecorded.value = true
        val kills = snap.finalKills
        val rank = snap.finalRank
        val won = snap.matchWon
        val weaponUsed = snap.finalWeaponUsed

        val earnedCoins = kills * 15 + (if (won) 250 else 0) + max(0, 40 - rank) * 3 + 30
        val earnedXp = kills * 25 + (if (won) 120 else 35) + max(0, 40 - rank) * 2
        val earnedRp = (kills * 12L + (if (won) 60L else 20L) + snap.matchHeadshots * 8L).coerceAtLeast(15L)

        val oldLevel = profile.accountLevel()
        val updatedXp = profile.xp + earnedXp.toLong()
        val newLevel = (1 + (updatedXp / 250L).toInt()).coerceIn(1, 100)
        val levelsGained = max(0, newLevel - oldLevel)
        val levelBonusCoins = levelsGained * 250
        val levelBonusZzc = levelsGained * 10L

        val earnedBp = (kills * 10L + (if (won) 50L else 15L) + snap.matchDamage.toLong() / 60L).coerceAtLeast(15L)
        val earnedPp = (kills * 10L + snap.matchDropsLooted * 35L + (if (won) 60L else 20L)).coerceAtLeast(15L)
        val earnedSp = (kills * 12L + snap.matchHeadshots * 14L + snap.matchMaxStreak * 18L + (if (won) 45L else 10L)).coerceAtLeast(15L)
        val earnedHp = (snap.matchZombieKills * 10L + snap.matchSniperKills * 16L + snap.matchDropsLooted * 30L + kills * 6L + 20L).coerceAtLeast(20L)
        val earnedLp = (kills * 14L + snap.matchMaxStreak * 20L + (if (won) 70L else 15L)).coerceAtLeast(15L)
        val earnedCp = (kills * 11L + snap.matchHeadshots * 16L + snap.matchDamage.toLong() / 50L + 15L).coerceAtLeast(15L)
        val earnedTp = (snap.matchDropsLooted * 35L + snap.matchZombieKills * 10L + (if (won) 60L else 20L) + kills * 8L).coerceAtLeast(20L)

        val updatedSuitPity = PlayerProfile.compactLongMap(
            profile.suitPity.toMutableMap().apply {
                this["_rp_pts"] = profile.rpPoints() + earnedRp
                this["_hs"] = profile.careerHeadshots() + snap.matchHeadshots.toLong()
                this["_dmg"] = profile.careerDamage() + snap.matchDamage.toLong()
                this["_zmb"] = profile.careerZombieKills() + snap.matchZombieKills.toLong()
                this["_snp"] = profile.careerSniperKills() + snap.matchSniperKills.toLong()
                this["_drops"] = profile.careerDropsLooted() + snap.matchDropsLooted.toLong()
                this["_stk"] = max(profile.careerBestStreak(), snap.matchMaxStreak.toLong())
                applyPassPoints(this, profile, PassKind.BONUS, earnedBp)
                applyPassPoints(this, profile, PassKind.PRIZE_PATH, earnedPp)
                applyPassPoints(this, profile, PassKind.STORM, earnedSp)
                applyPassPoints(this, profile, PassKind.HUNTER, earnedHp)
                applyPassPoints(this, profile, PassKind.LEGEND, earnedLp)
                applyPassPoints(this, profile, PassKind.CYBER, earnedCp)
                applyPassPoints(this, profile, PassKind.TITAN, earnedTp)
            }
        )

        _lastCoinsAwarded.value = earnedCoins + levelBonusCoins
        _lastXpAwarded.value = earnedXp
        _lastZzcAwarded.value = levelBonusZzc.toInt()
        _lastLevelUpTo.value = if (levelsGained > 0) newLevel else null

        viewModelScope.launch {
            repository.recordMatchResult(
                userId = currentUserId,
                mapIndex = profile.selectedMap.toInt().coerceIn(0, 2),
                difficulty = profile.selectedDifficulty.toInt().coerceIn(0, 2),
                kills = kills,
                rank = rank,
                won = won,
                coinsEarned = earnedCoins + levelBonusCoins,
                weaponUsed = weaponUsed,
                updatedCoins = profile.coins + earnedCoins + levelBonusCoins,
                updatedXp = updatedXp,
                updatedZzc = profile.zzc + levelBonusZzc,
                updatedTotalKills = profile.totalKills + kills,
                updatedTotalWins = profile.totalWins + (if (won) 1L else 0L),
                updatedTotalMatches = profile.totalMatches + 1L,
                updatedSuitPity = updatedSuitPity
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
