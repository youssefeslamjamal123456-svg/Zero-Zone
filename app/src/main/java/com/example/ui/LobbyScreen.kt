package com.example.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import android.app.Activity
import android.os.Build
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.audio.SfxType
import com.example.audio.SoundEngine
import com.example.billing.PlayBillingManager
import com.example.data.GameSettings
import com.example.data.MatchRecord
import com.example.data.PlayerProfile
import com.example.game.ActivePassMission
import com.example.game.GameCatalog
import com.example.game.PassKind
import com.example.game.PassMissionEngine
import com.example.game.SkinType
import com.example.ui.theme.AmberGold
import com.example.ui.theme.TacticalCard
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalTeal
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

@Composable
fun LobbyScreen(
    profileState: UiState<PlayerProfile>,
    matchesState: UiState<List<MatchRecord>>,
    selectedTab: LobbyTab,
    selectedPackId: String?,
    bannerMessage: String?,
    gachaResult: GachaResultUi?,
    onSelectTab: (LobbyTab) -> Unit,
    onOpenPack: (String?) -> Unit,
    onPreviewSkin: (String?) -> Unit,
    onDismissBanner: () -> Unit,
    onDismissGacha: () -> Unit,
    onSignOut: (() -> Unit)?,
    onSwitchToOffline: (() -> Unit)? = null,
    viewModel: GameViewModel,
    billingManager: PlayBillingManager
) {
    Box(modifier = Modifier.fillMaxSize()) {
        if (profileState !is UiState.Success) {
            Image(
                painter = painterResource(id = R.drawable.img_strike_zone_cover_1796821873204),
                contentDescription = "غلاف Strike Zone",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.horizontalGradient(
                        listOf(
                            Color(0xD910180E),
                            Color(0x9910180E),
                            Color(0x2210180E)
                        )
                    )
                )
                .safeDrawingPadding()
                .padding(12.dp)
        ) {
            when (profileState) {
                UiState.Loading -> {
                    var showBypassHint by remember { mutableStateOf(false) }
                    LaunchedEffect(Unit) {
                        delay(1200L)
                        showBypassHint = true
                    }
                    Column(
                        modifier = Modifier.fillMaxSize(),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        CircularProgressIndicator(color = AmberGold)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text("جاري تحميل حساب القائد...", color = Color.White, fontWeight = FontWeight.Bold)
                        if (showBypassHint && onSwitchToOffline != null) {
                            Spacer(modifier = Modifier.height(12.dp))
                            Button(
                                onClick = onSwitchToOffline,
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                                modifier = Modifier.testTag("loading_offline_bypass_button")
                            ) {
                                Text("⚡ الدخول فوراً (وضع أوفلاين)", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        if (onSignOut != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            OutlinedButton(onClick = onSignOut) {
                                Text("تغيير الحساب / رجوع", color = Color.White)
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    Surface(
                        color = TacticalCard,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.align(Alignment.Center).padding(24.dp)
                    ) {
                        Column(
                            modifier = Modifier.padding(20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Text(profileState.message, color = TacticalCrimson)
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(onClick = { viewModel.retryProfileInitialization() }) {
                                    Text("🔄 إعادة المحاولة")
                                }
                                if (onSwitchToOffline != null) {
                                    Button(
                                        onClick = onSwitchToOffline,
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                                        modifier = Modifier.testTag("error_offline_bypass_button")
                                    ) {
                                        Text("⚡ ادخل أوفلاين", fontWeight = FontWeight.ExtraBold)
                                    }
                                }
                            }
                            if (onSignOut != null) {
                                OutlinedButton(onClick = onSignOut) {
                                    Text("تسجيل الخروج", color = Color.White)
                                }
                            }
                        }
                    }
                }
                is UiState.Success -> {
                val profile = profileState.data
                Surface(
                    color = Color(0xCC121B10),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth(0.61f)
                        .fillMaxHeight()
                        .align(Alignment.CenterStart)
                        .border(1.dp, Color.White.copy(alpha = 0.16f), RoundedCornerShape(18.dp))
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        // Top Header
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                                Text(
                                    text = "🎯 STRIKE ZONE",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = AmberGold,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = "${profile.displayName} • Lv.${profile.accountLevel()} (${profile.rankTierTitle()})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                LinearProgressIndicator(
                                    progress = { profile.xpProgressFraction() },
                                    color = TacticalTeal,
                                    trackColor = Color.White.copy(alpha = 0.16f),
                                    modifier = Modifier
                                        .width(160.dp)
                                        .height(4.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                )
                            }
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Surface(
                                    color = Color(0x3347C5FB),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier
                                        .border(1.dp, Color(0xFF47C5FB).copy(alpha = 0.65f), RoundedCornerShape(8.dp))
                                        .clickable { onSelectTab(LobbyTab.ZZC_STORE) }
                                        .testTag("header_zzc_badge")
                                ) {
                                    Text(
                                        text = "⚡ ${profile.zzc} ZC",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = Color(0xFF5CE1FF),
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                    )
                                }
                                Text(
                                    text = "🪙 ${profile.coins}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = AmberGold
                                )
                                Text(
                                    text = "🔩 ${profile.materials}",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = TacticalTeal
                                )
                                if (onSignOut != null) {
                                    IconButton(
                                        onClick = onSignOut,
                                        modifier = Modifier.size(48.dp).testTag("sign_out_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Filled.Logout,
                                            contentDescription = "تسجيل الخروج",
                                            tint = Color.White.copy(alpha = 0.85f)
                                        )
                                    }
                                }
                            }
                        }

                        // Tab Bar
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            LobbyTab.entries.forEach { tab ->
                                val selected = tab == selectedTab
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(if (selected) AmberGold else Color(0x33FFFFFF))
                                        .border(
                                            width = if (selected) 2.dp else 0.dp,
                                            color = if (selected) Color.White else Color.Transparent,
                                            shape = RoundedCornerShape(10.dp)
                                        )
                                        .clickable { onSelectTab(tab) }
                                        .padding(horizontal = 12.dp, vertical = 8.dp)
                                        .testTag("lobby_tab_${tab.code}")
                                ) {
                                    Text(
                                        text = tab.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = if (selected) Color.Black else Color.White,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                            }
                        }

                        if (!bannerMessage.isNullOrBlank()) {
                            Surface(
                                color = Color(0x44FFB020),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onDismissBanner() }
                            ) {
                                Text(
                                    text = bannerMessage,
                                    color = Color.White,
                                    style = MaterialTheme.typography.bodyMedium,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                )
                            }
                        }

                        // Scrollable Tab Content
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                        ) {
                            when (selectedTab) {
                                LobbyTab.PLAY -> PlayTab(profile, viewModel)
                                LobbyTab.PASS -> RoyalePassTab(profile, viewModel)
                                LobbyTab.ROOMS -> RoomsTab(profile, viewModel)
                                LobbyTab.FRIENDS -> FriendsTab(profile, viewModel)
                                LobbyTab.ZZC_STORE -> ZzcStoreTab(profile, viewModel, billingManager)
                                LobbyTab.SKINS -> MySkinsTab(profile, viewModel, onPreviewSkin)
                                LobbyTab.SHOP -> ShopTab(profile, viewModel, onPreviewSkin)
                                LobbyTab.SUITS -> SuitsAndCratesTab(
                                    profile = profile,
                                    selectedPackId = selectedPackId,
                                    onOpenPack = onOpenPack,
                                    onPreviewSkin = { onPreviewSkin(it) },
                                    onOpenSuit = { id, count -> viewModel.openSuitPack(profile, id, count) },
                                    onBuySuitTokenItem = { viewModel.buySuitItemWithTokens(profile, it) },
                                    onOpenCrate = { id, count -> viewModel.openCrate(profile, id, count) }
                                )
                                LobbyTab.UPGRADE -> UpgradeTab(profile, viewModel, onPreviewSkin)
                                LobbyTab.CAREER -> CareerTab(profile, matchesState)
                                LobbyTab.SETTINGS -> SettingsTab(profile, viewModel)
                            }
                        }
                    }
                }
            }
        }
        }

        if (gachaResult != null) {
            val activeProfile = (profileState as? UiState.Success)?.data
            GachaResultDialog(
                result = gachaResult,
                profile = activeProfile,
                onEquipSkin = { skin ->
                    if (activeProfile != null) {
                        viewModel.equipSkin(activeProfile, skin)
                        viewModel.showBanner("⚡ تم تجهيز ${skin.name}")
                    }
                },
                onDismiss = onDismissGacha
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayTab(profile: PlayerProfile, viewModel: GameViewModel) {
    val isOnlineMode by viewModel.isOnlineMode.collectAsStateWithLifecycle()
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val selectedSquadSize by viewModel.selectedSquadSize.collectAsStateWithLifecycle()

    val selMap = profile.selectedMap.toInt().coerceIn(0, 2)
    val selDiff = profile.selectedDifficulty.toInt().coerceIn(0, 2)
    val selWeapon = profile.selectedStartWeapon.toInt().coerceIn(0, 48)
    val selPerk = profile.selectedPerk.toInt().coerceIn(0, 1)
    val wSpec = GameCatalog.WEAPONS[selWeapon]
    val fireRate = ((10f / wSpec.cooldown).roundToInt() / 10f)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("نوع الاتصال", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ChoiceChip("🤖 أوفلاين (جميع الأطوار الـ6)", !isOnlineMode, "play_type_offline") {
                viewModel.setOnlineMode(false)
            }
            ChoiceChip("🌐 أونلاين (ضد لاعبين)", isOnlineMode, "play_type_online") {
                viewModel.setOnlineMode(true)
            }
        }

        Text("المود (6 أطوار لعب حقيقية)", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GameCatalog.GAME_MODES.forEach { (code, title) ->
                val allowedOnline = !isOnlineMode || code == "classic" || code == "arena"
                if (allowedOnline) {
                    ChoiceChip(title, selectedMode == code, "mode_$code") {
                        viewModel.setGameMode(code)
                    }
                }
            }
        }

        if (selectedMode == "classic" && !isOnlineMode) {
            Text("حجم الفريق (السكواد)", style = MaterialTheme.typography.titleMedium, color = AmberGold)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                val sizes = listOf(1, 2, 4)
                GameCatalog.SQUAD_NAMES.forEachIndexed { idx, label ->
                    val sz = sizes[idx]
                    ChoiceChip(label, selectedSquadSize == sz, "squad_$sz") {
                        viewModel.setSquadSize(sz)
                    }
                }
            }
        }

        Text("الخريطة", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GameCatalog.MAPS.forEach { m ->
                ChoiceChip(m.name, selMap == m.index, "map_${m.index}") { viewModel.setMap(m.index) }
            }
        }

        Text("الصعوبة", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GameCatalog.DIFFICULTY_NAMES.forEachIndexed { idx, label ->
                ChoiceChip(label, selDiff == idx, "diff_$idx") { viewModel.setDifficulty(idx) }
            }
        }

        Text("سلاح البداية", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        GameCatalog.WEAPON_CATEGORIES.forEach { cat ->
            Text(cat.title, style = MaterialTheme.typography.labelLarge, color = Color.White.copy(alpha = 0.8f))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                cat.weaponIds.forEach { id ->
                    val w = GameCatalog.WEAPONS[id]
                    ChoiceChip(w.name, selWeapon == id, "weapon_$id") { viewModel.setStartWeapon(id) }
                }
            }
        }

        Text(
            text = "🔎 ${wSpec.name} • ضرر ${wSpec.damage.toInt()} • مدى ${wSpec.range.toInt()} • سرعة $fireRate طلقة/ث",
            style = MaterialTheme.typography.bodyMedium,
            color = TacticalTeal
        )

        Text("الاستعداد", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            GameCatalog.PERK_NAMES.forEachIndexed { idx, label ->
                ChoiceChip(label, selPerk == idx, "perk_$idx") { viewModel.setPerk(idx) }
            }
        }

        Spacer(modifier = Modifier.height(4.dp))
        Button(
            onClick = { viewModel.startMatch(profile) },
            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("start_match_button")
        ) {
            val btnLabel = when {
                isOnlineMode -> "🌐 بحث سريع ودخول المعركة"
                selectedMode == "arena" -> "⚔️ ابدأ مستودع 4v4"
                selectedMode == "zombie" -> "🧟 ابدأ ليل الزومبي"
                selectedMode == "sniper" -> "🎯 ابدأ حرب القناصات"
                selectedMode == "payload" -> "🚀 ابدأ أسلحة ثقيلة RPG"
                selectedMode == "training" -> "🎪 ادخل ساحة التدريب"
                else -> "▶ ابدأ المباراة"
            }
            Text(btnLabel, fontSize = 18.sp, fontWeight = FontWeight.ExtraBold)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MySkinsTab(
    profile: PlayerProfile,
    viewModel: GameViewModel,
    onPreviewSkin: (String?) -> Unit
) {
    val owned = GameCatalog.SKINS.filter { profile.ownedSkins.contains(it.id) }
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        owned.forEach { skin ->
            val equipped = when (skin.type) {
                SkinType.CHARACTER -> profile.equippedChar == skin.id
                SkinType.WEAPON -> profile.equippedWeapon == skin.id
                SkinType.PLANE -> profile.equippedPlane == skin.id
                SkinType.GRENADE -> profile.equippedGrenade == skin.id
            }
            SkinCard(
                skin = skin,
                owned = true,
                equipped = equipped,
                onCardClick = { viewModel.equipSkin(profile, skin) },
                onPreviewClick = { onPreviewSkin(skin.id) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ShopTab(
    profile: PlayerProfile,
    viewModel: GameViewModel,
    onPreviewSkin: (String?) -> Unit
) {
    val unowned = GameCatalog.SKINS.filter { !profile.ownedSkins.contains(it.id) && it.setId == null }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("اشتري الاسكن اللي عاجبك مباشرة (اضغط على الدائرة للمعاينة)", style = MaterialTheme.typography.bodyMedium, color = Color.White.copy(alpha = 0.85f))
        if (unowned.isEmpty()) {
            Text("🎉 اشتريت كل اسكنات المتجر!", color = AmberGold, style = MaterialTheme.typography.titleMedium)
        } else {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                unowned.forEach { skin ->
                    SkinCard(
                        skin = skin,
                        owned = false,
                        equipped = false,
                        onCardClick = { viewModel.buyShopSkin(profile, skin) },
                        onPreviewClick = { onPreviewSkin(skin.id) }
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun UpgradeTab(
    profile: PlayerProfile,
    viewModel: GameViewModel,
    onPreviewSkin: (String?) -> Unit
) {
    val soundEngine = remember { SoundEngine() }
    LaunchedEffect(profile.settingsObj().soundEnabled) {
        soundEngine.enabled = profile.settingsObj().soundEnabled
    }
    DisposableEffect(soundEngine) {
        onDispose { soundEngine.release() }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🔩 خامات التطوير: ${profile.materials}", style = MaterialTheme.typography.titleMedium, color = TacticalTeal)
        Text(
            text = "⚡ Lv.3: سرعة التعمير +14% • Lv.5: تعمير +22% + 10💰 لكل قتلة + إشعاع أسطوري",
            style = MaterialTheme.typography.labelSmall,
            color = AmberGold
        )
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GameCatalog.UPGRADEABLE_WEAPONS.forEach { up ->
                val lvl = profile.upgradeLevel(up.id)
                val owned = profile.ownedSkins.contains("${up.id}w")
                val glow = Color(GameCatalog.parseColorInt(up.glowColor))
                val reloadTag = when {
                    lvl >= 5 -> "⚡ تعمير +22% • +10💰/قتلة"
                    lvl >= 3 -> "⚡ سرعة التعمير +14%"
                    else -> "🔒 التعمير السريع عند Lv.3"
                }
                Surface(
                    color = Color(0x26FFFFFF),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .width(172.dp)
                        .border(1.5.dp, glow.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(up.weaponName, color = glow, style = MaterialTheme.typography.titleMedium)
                        Text("مستوى $lvl/5 • ضرر +${lvl * 10}%", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        Text(
                            text = reloadTag,
                            color = if (lvl >= 3) TacticalTeal else Color.White.copy(alpha = 0.6f),
                            style = MaterialTheme.typography.labelSmall
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedButton(
                                onClick = { onPreviewSkin("${up.id}w") },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("preview_up_${up.id}")
                            ) {
                                Text("👁️", fontSize = 14.sp)
                            }
                            OutlinedButton(
                                onClick = { soundEngine.play(sfxTypeForUpgradeWeapon(up.weaponName)) },
                                modifier = Modifier
                                    .weight(1f)
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("sfx_up_${up.id}")
                            ) {
                                Text("🔊", fontSize = 14.sp)
                            }
                        }
                        if (!owned) {
                            Text("🔒 افتح السلاح من البدلة", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
                        } else if (lvl >= 5) {
                            Text("MAX ⭐", color = AmberGold, fontWeight = FontWeight.ExtraBold)
                        } else {
                            Button(
                                onClick = { viewModel.upgradeWeapon(profile, up.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("upgrade_btn_${up.id}")
                            ) {
                                Text("تطوير 🔩${(lvl + 1) * 3}", fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun sfxTypeForUpgradeWeapon(name: String): Int {
    val n = name.lowercase()
    return when {
        n.contains("awm") || n.contains("kar98") || n.contains("m24") || n.contains("slr") || n.contains("mk14") -> SfxType.SHOT_SNIPER
        n.contains("vector") || n.contains("bizon") || n.contains("p90") || n.contains("ump") -> SfxType.SHOT_SMG
        else -> SfxType.SHOT_AR
    }
}

@Composable
private fun CareerTab(
    profile: PlayerProfile,
    matchesState: UiState<List<MatchRecord>>
) {
    val leaderboard = remember(profile) { PassMissionEngine.buildLeaderboard(profile) }
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = Color(0x331B3022),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, TacticalTeal.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "مستوى الحساب: Lv.${profile.accountLevel()} (${profile.rankTierTitle()})",
                        color = AmberGold,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("⚡ ${profile.zzc} ZC", color = Color(0xFF5CE1FF), fontWeight = FontWeight.Bold)
                }
                LinearProgressIndicator(
                    progress = { profile.xpProgressFraction() },
                    color = AmberGold,
                    trackColor = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "XP: ${profile.xpInCurrentLevel()} / 250 للمستوى التالي • كودك: ${profile.resolvedFriendCode()}",
                    color = Color.White.copy(alpha = 0.8f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard("🏆 الانتصارات", "${profile.totalWins}", Modifier.weight(1f))
            StatCard("☠️ القتلى", "${profile.totalKills}", Modifier.weight(1f))
            StatCard("🎮 المباريات", "${profile.totalMatches}", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard("🎯 هيدشوت", "${profile.careerHeadshots()}", Modifier.weight(1f))
            StatCard("💥 إجمالي الضرر", "${profile.careerDamage()}", Modifier.weight(1f))
            StatCard("🔥 أفضل سلسلة", "${profile.careerBestStreak()}", Modifier.weight(1f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            StatCard("🧟 زومبي", "${profile.careerZombieKills()}", Modifier.weight(1f))
            StatCard("🎯 قناصات", "${profile.careerSniperKills()}", Modifier.weight(1f))
            StatCard("🎁 الدروبات", "${profile.careerDropsLooted()}", Modifier.weight(1f))
        }

        // Commander Leaderboard
        Text("🏅 لوحة المتصدرين (الموسم الحالي)", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        Surface(
            color = Color(0x28FFFFFF),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, AmberGold.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                leaderboard.forEach { entry ->
                    Surface(
                        color = if (entry.isPlayer) Color(0x44FFB020) else Color(0x18FFFFFF),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "#${entry.rank} ${entry.name} (${entry.tierTitle})",
                                color = if (entry.isPlayer) AmberGold else Color.White,
                                fontWeight = if (entry.isPlayer) FontWeight.ExtraBold else FontWeight.Bold,
                                fontSize = 11.sp
                            )
                            Text(
                                text = "⭐ ${entry.score} • ☠ ${entry.kills}",
                                color = if (entry.isPlayer) Color.White else Color(0xFF5CE1FF),
                                fontSize = 11.sp,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        Text("أحدث المباريات", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        when (matchesState) {
            UiState.Loading -> CircularProgressIndicator(color = AmberGold, modifier = Modifier.size(24.dp))
            is UiState.Error -> Text(matchesState.message, color = TacticalCrimson)
            is UiState.Success -> {
                if (matchesState.data.isEmpty()) {
                    Text("لم تلعب أي مباراة بعد — ابدأ أول معركة الآن!", color = Color.White.copy(alpha = 0.7f))
                } else {
                    matchesState.data.forEach { m ->
                        val mapName = GameCatalog.MAPS.getOrNull(m.mapIndex.toInt())?.name ?: "غابة"
                        Surface(
                            color = Color(0x22FFFFFF),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text(
                                        text = if (m.won) "🏆 فوز #1 • $mapName" else "💀 المركز #${m.rank} • $mapName",
                                        color = if (m.won) AmberGold else Color.White,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                    Text(
                                        text = "السلاح: ${m.weaponUsed} • ☠ ${m.kills}",
                                        color = Color.White.copy(alpha = 0.75f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                                Text("+${m.coinsEarned} 🪙", color = AmberGold, fontWeight = FontWeight.Bold)
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingsTab(profile: PlayerProfile, viewModel: GameViewModel) {
    val st: GameSettings = profile.settingsObj()
    val ctx = LocalContext.current
    val displayMaxHz = remember(ctx) {
        val act = ctx as? Activity
        val disp = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            act?.display
        } else {
            @Suppress("DEPRECATION")
            act?.windowManager?.defaultDisplay
        }
        val active = disp?.mode
        val modes = disp?.supportedModes?.filter {
            active == null || (it.physicalWidth == active.physicalWidth && it.physicalHeight == active.physicalHeight)
        }.orEmpty()
        (modes.maxOfOrNull { it.refreshRate } ?: active?.refreshRate ?: 60f).roundToInt().coerceAtLeast(60)
    }
    val fpsOptions = remember(displayMaxHz) {
        buildList {
            add("30" to 30)
            add("60" to 60)
            add("90" to 90)
            add("120" to 120)
            if (displayMaxHz >= 140) add("144 ⚡" to 144)
            if (displayMaxHz >= 160) add("165 ⚡" to 165)
            if (displayMaxHz >= 300) add("360 ⚡" to 360)
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🔥 الجرافيك والألوان (PUBG / CODM)", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        SettingRow("🖼️ جودة الرسومات", listOf("سلسة", "متوازنة", "HD عالية", "🔥 فائقة Ultra"), st.graphicsQuality) { v ->
            viewModel.updateSettings(profile) { it.copy(graphicsQuality = v) }
        }
        SettingRow("🎨 نمط الألوان (Style)", listOf("كلاسيك", "ملون Vivid", "واقعي", "سينمائي CODM"), st.graphicsStyle) { v ->
            viewModel.updateSettings(profile) { it.copy(graphicsStyle = v) }
        }
        SettingRowValues(
            label = "🎞️ الفريمات (FPS)",
            options = fpsOptions,
            selected = st.fpsCap
        ) { v ->
            viewModel.updateSettings(profile) {
                it.copy(fpsCap = v, fpsBoostMode = if (v >= 120) 1 else it.fpsBoostMode)
            }
        }
        Text(
            text = if (displayMaxHz >= 140) {
                "🖥️ شاشة جهازك تدعم حتى ${displayMaxHz}Hz — أوضاع التردد الفائق مفعّلة فعلياً"
            } else {
                "🖥️ شاشة جهازك الحالية: ${displayMaxHz}Hz • 144 / 165 / 360 FPS تتفعل تلقائياً فقط على الشاشات الداعمة لها"
            },
            color = Color(0xFF5CE1FF),
            style = MaterialTheme.typography.labelSmall
        )
        SettingRow(
            label = "⚡ محرك السلاسة (FPS Boost)",
            options = listOf("تلقائي ذكي Auto", "🚀 أقصى فريمات", "🖼️ دقة أصلية"),
            selectedIndex = st.fpsBoostMode
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(fpsBoostMode = v) }
        }
        SettingRow("📊 عرض عداد الفريمات", listOf("إخفاء", "إظهار"), if (st.showFps) 1 else 0) { v ->
            viewModel.updateSettings(profile) { it.copy(showFps = v == 1) }
        }

        Text("🎯 التصويب والحساسية والجيروسكوب", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        SettingRow("🎯 مساعد التصويب", listOf("إيقاف", "متوسط", "قوي"), st.aimAssist) { v ->
            viewModel.updateSettings(profile) { it.copy(aimAssist = v) }
        }
        SettingRow("🧭 الجيروسكوب (Gyroscope)", listOf("إيقاف", "مع المنظار ADS", "مفعّل دائماً"), st.gyroMode) { v ->
            viewModel.updateSettings(profile) { it.copy(gyroMode = v) }
        }
        SettingRow("🔫 ضرب تلقائي لما العدو في المنتصف", listOf("إيقاف", "تشغيل"), if (st.autoFire) 1 else 0) { v ->
            viewModel.updateSettings(profile) { it.copy(autoFire = v == 1) }
        }
        SettingRow("🖐️ حساسية الكاميرا", listOf("بطيئة", "عادية", "سريعة"), st.sensitivity) { v ->
            viewModel.updateSettings(profile) { it.copy(sensitivity = v) }
        }
        SettingRow("🔭 حساسية المنظار (ADS)", listOf("بطيئة", "متوازنة", "سريعة"), st.adsSensitivity) { v ->
            viewModel.updateSettings(profile) { it.copy(adsSensitivity = v) }
        }
        SettingRow("🔊 المؤثرات الصوتية", listOf("كتم", "تشغيل"), if (st.soundEnabled) 1 else 0) { v ->
            viewModel.updateSettings(profile) { it.copy(soundEnabled = v == 1) }
        }

        Text("⚔️ تكتيك القتال والطقس والمهارات", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        SettingRow("🌤️ الطقس ووقت المعركة", listOf("☀️ مشمس", "🌅 غروب", "🌙 ليل", "🌧️ مطر", "🎲 تلقائي"), st.weatherMode) { v ->
            viewModel.updateSettings(profile) { it.copy(weatherMode = v) }
        }
        SettingRow("📡 المهارة الخاصة (Operator)", listOf("📡 درون UAV", "🛡️ الدرع الحركي"), st.operatorSkill) { v ->
            viewModel.updateSettings(profile) { it.copy(operatorSkill = v) }
        }
        SettingRow("🕺 الرقصة الافتراضية", GameCatalog.EMOTE_NAMES, st.equippedEmote) { v ->
            viewModel.updateSettings(profile) { it.copy(equippedEmote = v) }
        }
        SettingRow("📦 اللوت والالتقاط التلقائي", listOf("إيقاف", "تشغيل"), if (st.autoLoot) 1 else 0) { v ->
            viewModel.updateSettings(profile) { it.copy(autoLoot = v == 1) }
        }
        SettingRow("👀 أزرار الميل (Peek L/R)", listOf("إخفاء", "إظهار"), if (st.peekEnabled) 1 else 0) { v ->
            viewModel.updateSettings(profile) { it.copy(peekEnabled = v == 1) }
        }
        SettingRow("⚡ زر التزحلق التكتيكي (Slide)", listOf("إخفاء", "إظهار"), if (st.slideButtonEnabled) 1 else 0) { v ->
            viewModel.updateSettings(profile) { it.copy(slideButtonEnabled = v == 1) }
        }

        Text("🎮 شكل وأماكن المتحكمات (HUD)", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        SettingRow("💠 تصميم أزرار التحكم", listOf("نيون دائري Pro", "مشطوف CODM", "كلاسيك PUBG"), st.hudStyle) { v ->
            viewModel.updateSettings(profile) { it.copy(hudStyle = v) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { viewModel.startHudEditor() },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                modifier = Modifier.testTag("edit_hud_button")
            ) {
                Text("تعديل أماكن الأزرار", fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { viewModel.resetHudOffsets() },
                modifier = Modifier.testTag("reset_hud_button")
            ) {
                Text("إعادة الضبط", color = Color.White)
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { idx, name ->
                ChoiceChip(name, selectedIndex == idx) { onSelect(idx) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SettingRowValues(
    label: String,
    options: List<Pair<String, Int>>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (name, value) ->
                ChoiceChip(name, selected == value) { onSelect(value) }
            }
        }
    }
}

@Composable
private fun StatCard(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(
        color = Color(0x28FFFFFF),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(value, style = MaterialTheme.typography.headlineMedium, color = AmberGold)
            Text(label, style = MaterialTheme.typography.labelSmall, color = Color.White.copy(alpha = 0.85f))
        }
    }
}

@Composable
private fun RoyalePassTab(profile: PlayerProfile, viewModel: GameViewModel) {
    var selectedPass by remember { mutableStateOf(PassKind.ROYALE) }
    val passPts = profile.passPoints(selectedPass.code)
    val passLvl = profile.passLevel(selectedPass.code)
    val ptsInLvl = passPts % PassMissionEngine.RP_PER_TIER
    val ptsFrac = (ptsInLvl.toFloat() / PassMissionEngine.RP_PER_TIER.toFloat()).coerceIn(0f, 1f)
    val missions = remember(profile, selectedPass) { PassMissionEngine.allActiveMissions(profile, selectedPass) }
    val completedCount = missions.count { it.completed }
    val nextClaimableTier = profile.passTierClaimed(selectedPass.code) + 1
    val isBonusElite = profile.isBonusPassElite()

    val colA = Color(GameCatalog.parseColorInt(selectedPass.colorA))
    val colB = Color(GameCatalog.parseColorInt(selectedPass.colorB))
    val accentCol = Color(GameCatalog.parseColorInt(selectedPass.accentHex))

    val todayEpoch = System.currentTimeMillis() / 86_400_000L
    val claimedDailyToday = profile.dailyLastEpochDay() == todayEpoch
    val streakDay = profile.dailyStreakDay()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 5-Pass Selector Pill Bar
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            PassKind.entries.forEach { pass ->
                val isSelected = selectedPass == pass
                val pAccent = Color(GameCatalog.parseColorInt(pass.accentHex))
                val readyCount = remember(profile, pass) {
                    PassMissionEngine.allActiveMissions(profile, pass).count { it.completed }
                }
                Surface(
                    color = if (isSelected) pAccent else Color(0x33161E1C),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) Color.White else pAccent.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { selectedPass = pass }
                        .testTag("select_pass_${pass.code}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = pass.tabLabel,
                            color = if (isSelected) Color.Black else Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                        if (readyCount > 0) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(if (isSelected) Color.Black else Color(0xFF42E67C))
                                    .padding(horizontal = 5.dp, vertical = 1.dp)
                            ) {
                                Text(
                                    text = "$readyCount",
                                    color = if (isSelected) pAccent else Color.Black,
                                    fontSize = 10.sp,
                                    fontWeight = FontWeight.ExtraBold
                                )
                            }
                        }
                    }
                }
            }
        }

        // Selected Pass Header Banner
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(14.dp))
                .background(Brush.linearGradient(listOf(colA, colB)))
                .border(1.5.dp, accentCol, RoundedCornerShape(14.dp))
                .padding(12.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = selectedPass.title,
                        color = accentCol,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        modifier = Modifier.weight(1f).padding(end = 8.dp)
                    )
                    Text(
                        text = "${selectedPass.ptsCode} Lv.$passLvl",
                        color = Color(0xFF5CE1FF),
                        fontWeight = FontWeight.ExtraBold
                    )
                }
                LinearProgressIndicator(
                    progress = { ptsFrac },
                    color = accentCol,
                    trackColor = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = when (selectedPass) {
                        PassKind.STORM, PassKind.HUNTER ->
                            "نقاط المسار: $ptsInLvl / ${PassMissionEngine.RP_PER_TIER} • كل مهمة تتجدد تلقائياً بتحدي مختلف تماماً!"
                        else ->
                            "نقاط الباس: $ptsInLvl / ${PassMissionEngine.RP_PER_TIER} للمستوى التالي • كل مهمة تتجدد فور استلامها!"
                    },
                    color = Color.White.copy(alpha = 0.88f),
                    style = MaterialTheme.typography.labelSmall
                )
                if (selectedPass == PassKind.BONUS) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isBonusElite) "👑 وضع النخبة مفعّل (+50% جوائز بكل مستوى)" else "🎁 بونص مجاني نشط • فعّل النخبة لمضاعفة الجوائز +50%",
                            color = if (isBonusElite) Color(0xFF6DFF6D) else Color.White,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.weight(1f).padding(end = 6.dp)
                        )
                        if (!isBonusElite) {
                            Button(
                                onClick = { viewModel.activateBonusPassElite(profile) },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                                modifier = Modifier
                                    .defaultMinSize(minHeight = 48.dp)
                                    .testTag("activate_bonus_elite_button")
                            ) {
                                Text("تفعيل النخبة 120⚡", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }

        // 7-Day Daily Login Streak Card on Royale Pass
        if (selectedPass == PassKind.ROYALE) {
            Surface(
                color = Color(0x330F2826),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.2.dp, TacticalTeal.copy(alpha = 0.75f), RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "📅 تسجيل الدخول اليومي (سلسلة $streakDay/7 أيام)",
                            color = TacticalTeal,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 13.sp
                        )
                        Button(
                            onClick = { viewModel.claimDailyLoginReward(profile) },
                            enabled = !claimedDailyToday,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (claimedDailyToday) Color(0x44FFFFFF) else AmberGold,
                                contentColor = Color.Black
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("claim_daily_reward_button")
                        ) {
                            Text(
                                text = if (claimedDailyToday) "✓ استلمت اليوم" else "🎁 استلام مكافأة اليوم",
                                fontSize = 11.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        PassMissionEngine.DAILY_REWARDS.forEach { d ->
                            val isPast = d.day <= streakDay
                            val isNext = d.day == (streakDay % 7) + 1 && !claimedDailyToday
                            Surface(
                                color = when {
                                    isNext -> Color(0x55FFB020)
                                    isPast -> Color(0x3342E67C)
                                    else -> Color(0x22FFFFFF)
                                },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier
                                    .border(
                                        1.dp,
                                        when {
                                            isNext -> AmberGold
                                            isPast -> Color(0xFF42E67C)
                                            else -> Color.White.copy(alpha = 0.2f)
                                        },
                                        RoundedCornerShape(10.dp)
                                    )
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text("يوم ${d.day}", color = AmberGold, fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                                    Text(d.label, color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                    if (isPast) Text("✓", color = Color(0xFF6DFF6D), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Visual Prize Path Node Trail on Prize Path
        if (selectedPass == PassKind.PRIZE_PATH) {
            Text("🗺️ مسار محطات طريق الجائزة (اضغط لاستلام المحطة الجاهزة)", color = AmberGold, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val startNode = (nextClaimableTier - 1).coerceAtLeast(1)
                for (step in startNode..(startNode + 5)) {
                    val stepReward = PassMissionEngine.tierRewardFor(step, PassKind.PRIZE_PATH)
                    val claimed = step < nextClaimableTier
                    val unlocked = passLvl >= step
                    val canClaim = step == nextClaimableTier && unlocked
                    val stepSkin = stepReward.bonusSkinId?.let { GameCatalog.findSkin(it)?.name }
                    Surface(
                        color = when {
                            claimed -> Color(0x3320482A)
                            canClaim -> Color(0x55FFB020)
                            else -> Color(0x33161E1C)
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .width(126.dp)
                            .defaultMinSize(minHeight = 88.dp)
                            .border(
                                width = if (canClaim) 2.dp else 1.dp,
                                color = when {
                                    claimed -> Color(0xFF42E67C)
                                    canClaim -> AmberGold
                                    else -> Color.White.copy(alpha = 0.25f)
                                },
                                shape = RoundedCornerShape(12.dp)
                            )
                            .let { m ->
                                if (canClaim) m.clickable { viewModel.claimNextPassTier(profile, PassKind.PRIZE_PATH) } else m
                            }
                            .testTag("prize_path_node_$step")
                    ) {
                        Column(
                            modifier = Modifier.padding(8.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text("محطة #$step", color = AmberGold, fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                            Text("🪙${stepReward.coins} • ⚡${stepReward.zzc}", color = Color.White, fontSize = 10.sp, fontWeight = FontWeight.Bold)
                            if (stepSkin != null) {
                                Text("🎁 $stepSkin", color = Color(0xFF5CE1FF), fontSize = 10.sp, fontWeight = FontWeight.ExtraBold, textAlign = TextAlign.Center, maxLines = 1)
                            } else {
                                Text("🔩 +${stepReward.materials} خامة", color = TacticalTeal, fontSize = 10.sp)
                            }
                            Text(
                                text = when {
                                    claimed -> "✓ مستلمة"
                                    canClaim -> "🎁 استلم الآن!"
                                    unlocked -> "بالترتيب"
                                    else -> "🔒 PP $step"
                                },
                                color = if (canClaim) Color(0xFF6DFF6D) else Color.White.copy(alpha = 0.7f),
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold
                            )
                        }
                    }
                }
            }
        }

        // Auto-Renewing Rotating Missions Header + Claim All
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "🎯 مهام متجددة (${selectedPass.slotCount} خانات لا نهائية)",
                style = MaterialTheme.typography.titleMedium,
                color = accentCol,
                modifier = Modifier.weight(1f).padding(end = 6.dp)
            )
            Button(
                onClick = { viewModel.claimAllMissions(profile, selectedPass) },
                enabled = completedCount > 0,
                colors = ButtonDefaults.buttonColors(
                    containerColor = if (completedCount > 0) Color(0xFF42E67C) else Color(0x33FFFFFF),
                    contentColor = Color.Black
                ),
                modifier = Modifier
                    .defaultMinSize(minHeight = 48.dp)
                    .testTag("claim_all_missions_button")
            ) {
                Text("⚡ استلام الكل ($completedCount)", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
            }
        }

        missions.forEach { m ->
            RotatingMissionCard(
                mission = m,
                accentCol = accentCol,
                onClaim = { viewModel.claimRotatingMission(profile, m.slot, selectedPass) },
                onReroll = { viewModel.rerollRotatingMission(profile, m.slot, selectedPass) }
            )
        }

        // Unlimited Tier Rewards Track for Selected Pass
        Text("🏆 جوائز مستويات ${selectedPass.tabLabel}", style = MaterialTheme.typography.titleMedium, color = TacticalTeal)
        for (tier in nextClaimableTier..(nextClaimableTier + 3)) {
            val tierReward = PassMissionEngine.tierRewardFor(tier, selectedPass, isBonusElite)
            val unlocked = passLvl >= tier
            val isNextClaim = tier == nextClaimableTier
            val skinName = tierReward.bonusSkinId?.let { GameCatalog.findSkin(it)?.name }
            val rewardDesc = buildString {
                append("+${tierReward.coins} 🪙 • +${tierReward.zzc} ⚡ ZC • +${tierReward.materials} 🔩")
                if (skinName != null) append(" + 🎁 سكن $skinName")
            }
            Surface(
                color = if (isNextClaim && unlocked) Color(0x333B2A08) else Color(0x28FFFFFF),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(
                        1.dp,
                        if (isNextClaim && unlocked) accentCol else Color.White.copy(alpha = 0.2f),
                        RoundedCornerShape(12.dp)
                    )
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f).padding(end = 8.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Text(tierReward.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                        Text(rewardDesc, color = accentCol, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    if (isNextClaim && unlocked) {
                        Button(
                            onClick = { viewModel.claimNextPassTier(profile, selectedPass) },
                            colors = ButtonDefaults.buttonColors(containerColor = accentCol, contentColor = Color.Black),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("claim_next_tier_${selectedPass.code}")
                        ) {
                            Text("استلام 🎁", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        Text(
                            text = if (unlocked) "جاهز بالترتيب" else "🔒 ${selectedPass.ptsCode} $tier",
                            color = Color.White.copy(alpha = 0.65f),
                            fontSize = 10.sp,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun RotatingMissionCard(
    mission: ActivePassMission,
    accentCol: Color,
    onClaim: () -> Unit,
    onReroll: () -> Unit
) {
    Surface(
        color = if (mission.completed) Color(0x302B3D12) else Color(0x28FFFFFF),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.2.dp,
                if (mission.completed) accentCol else Color.White.copy(alpha = 0.18f),
                RoundedCornerShape(12.dp)
            )
    ) {
        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(mission.title, color = Color.White, fontWeight = FontWeight.ExtraBold, fontSize = 12.sp)
                    Text("${mission.subtitle} (${minOf(mission.progress, mission.target)}/${mission.target})", color = Color.White.copy(alpha = 0.8f), fontSize = 11.sp)
                    Text(
                        text = "+${mission.rewardRp} ${mission.passKind.ptsCode} • +${mission.rewardCoins} 🪙 • +${mission.rewardZzc} ⚡ • +${mission.rewardMaterials} 🔩",
                        color = accentCol,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (mission.completed) {
                        Button(
                            onClick = onClaim,
                            colors = ButtonDefaults.buttonColors(containerColor = accentCol, contentColor = Color.Black),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("claim_mission_${mission.passKind.code}_${mission.slot}")
                        ) {
                            Text("استلام وتجديد", fontSize = 10.sp, fontWeight = FontWeight.ExtraBold)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onReroll,
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("reroll_mission_${mission.passKind.code}_${mission.slot}")
                        ) {
                            Text("🔄 50🪙", color = Color(0xFF5CE1FF), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
            LinearProgressIndicator(
                progress = { mission.fraction },
                color = if (mission.completed) Color(0xFF42E67C) else accentCol,
                trackColor = Color.White.copy(alpha = 0.14f),
                modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
            )
        }
    }
}

@Composable
private fun PassRewardCard(
    id: String,
    title: String,
    rewardText: String,
    progress: Float,
    completed: Boolean,
    claimed: Boolean,
    onClaim: () -> Unit
) {
    Surface(
        color = if (claimed) Color(0x22203824) else Color(0x28FFFFFF),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                1.dp,
                when {
                    claimed -> Color(0xFF42E67C).copy(alpha = 0.55f)
                    completed -> AmberGold
                    else -> Color.White.copy(alpha = 0.18f)
                },
                RoundedCornerShape(12.dp)
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                Text("المكافأة: $rewardText", color = AmberGold, fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                LinearProgressIndicator(
                    progress = { progress },
                    color = if (completed) Color(0xFF42E67C) else TacticalTeal,
                    trackColor = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                )
            }
            when {
                claimed -> {
                    Text("✓ تم الاستلام", color = Color(0xFF6DFF6D), fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
                completed -> {
                    Button(
                        onClick = onClaim,
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                        modifier = Modifier.testTag("claim_pass_$id")
                    ) {
                        Text("استلام 🎁", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                    }
                }
                else -> {
                    Text("🔒 قيد التقدم", color = Color.White.copy(alpha = 0.55f), fontSize = 10.sp)
                }
            }
        }
    }
}

@Composable
private fun ChoiceChip(
    label: String,
    selected: Boolean,
    tag: String? = null,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) AmberGold else Color(0x33FFFFFF))
            .border(if (selected) 2.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .let { mod -> if (tag != null) mod.testTag(tag) else mod }
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.Black else Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}
