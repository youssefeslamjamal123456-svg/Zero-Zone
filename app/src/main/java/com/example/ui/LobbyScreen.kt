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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.billing.PlayBillingManager
import com.example.data.GameSettings
import com.example.data.MatchRecord
import com.example.data.PlayerProfile
import com.example.game.GameCatalog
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
                                LobbyTab.UPGRADE -> UpgradeTab(profile, viewModel)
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

    val selMap = profile.selectedMap.toInt().coerceIn(0, 2)
    val selDiff = profile.selectedDifficulty.toInt().coerceIn(0, 2)
    val selWeapon = profile.selectedStartWeapon.toInt().coerceIn(0, 48)
    val selPerk = profile.selectedPerk.toInt().coerceIn(0, 1)
    val wSpec = GameCatalog.WEAPONS[selWeapon]
    val fireRate = ((10f / wSpec.cooldown).roundToInt() / 10f)

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("نوع الاتصال", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ChoiceChip("🤖 أوفلاين (تدريب وبوتات)", !isOnlineMode, "play_type_offline") {
                viewModel.setOnlineMode(false)
            }
            ChoiceChip("🌐 أونلاين (ضد لاعبين)", isOnlineMode, "play_type_online") {
                viewModel.setOnlineMode(true)
            }
        }

        Text("المود (نوع المعركة)", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            ChoiceChip("🪂 باتل رويال (Classic)", selectedMode == "classic", "mode_classic") {
                viewModel.setGameMode("classic")
            }
            ChoiceChip("⚡ مستودع مولدات (Arena)", selectedMode == "arena", "mode_arena") {
                viewModel.setGameMode("arena")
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
                selectedMode == "arena" -> "⚡ ابدأ مستودع المولدات"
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
private fun UpgradeTab(profile: PlayerProfile, viewModel: GameViewModel) {
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("🔩 خامات التطوير: ${profile.materials}", style = MaterialTheme.typography.titleMedium, color = TacticalTeal)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GameCatalog.UPGRADEABLE_WEAPONS.forEach { up ->
                val lvl = profile.upgradeLevel(up.id)
                val owned = profile.ownedSkins.contains("${up.id}w")
                val glow = Color(GameCatalog.parseColorInt(up.glowColor))
                Surface(
                    color = Color(0x26FFFFFF),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .width(156.dp)
                        .border(1.5.dp, glow.copy(alpha = 0.7f), RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text(up.weaponName, color = glow, style = MaterialTheme.typography.titleMedium)
                        Text("مستوى $lvl/5 • ضرر +${lvl * 10}%", color = Color.White, style = MaterialTheme.typography.labelSmall)
                        if (!owned) {
                            Text("🔒 افتح السلاح من البدلة", color = Color.White.copy(alpha = 0.65f), style = MaterialTheme.typography.labelSmall)
                        } else if (lvl >= 5) {
                            Text("MAX ⭐", color = AmberGold, fontWeight = FontWeight.ExtraBold)
                        } else {
                            Button(
                                onClick = { viewModel.upgradeWeapon(profile, up.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth()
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

@Composable
private fun CareerTab(
    profile: PlayerProfile,
    matchesState: UiState<List<MatchRecord>>
) {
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

        Text("🎯 التصويب والحساسية", style = MaterialTheme.typography.titleMedium, color = AmberGold)
        SettingRow("🎯 مساعد التصويب", listOf("إيقاف", "متوسط", "قوي"), st.aimAssist) { v ->
            viewModel.updateSettings(profile) { it.copy(aimAssist = v) }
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
    val level = profile.accountLevel()
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Surface(
            color = Color(0x443B290A),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.5.dp, AmberGold, RoundedCornerShape(14.dp))
        ) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "🎖️ رويال باس — الموسم 1 (Strike Force)",
                        color = AmberGold,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold
                    )
                    Text("RP Lv.$level", color = Color(0xFF5CE1FF), fontWeight = FontWeight.ExtraBold)
                }
                LinearProgressIndicator(
                    progress = { profile.xpProgressFraction() },
                    color = AmberGold,
                    trackColor = Color.White.copy(alpha = 0.16f),
                    modifier = Modifier.fillMaxWidth().height(7.dp).clip(RoundedCornerShape(4.dp))
                )
                Text(
                    text = "مباريات: ${profile.totalMatches} • قتلى: ${profile.totalKills} • انتصارات: ${profile.totalWins}",
                    color = Color.White.copy(alpha = 0.85f),
                    style = MaterialTheme.typography.labelSmall
                )
            }
        }

        Text("🎯 مهام القتال (استلم جوائز فورية)", style = MaterialTheme.typography.titleMedium, color = AmberGold)

        PassRewardCard(
            id = "rp_m1",
            title = "إتمام مباراة واحدة (${minOf(profile.totalMatches, 1L)}/1)",
            rewardText = "+150 🪙",
            progress = if (profile.totalMatches >= 1L) 1f else 0f,
            completed = profile.totalMatches >= 1L,
            claimed = profile.ownedSkins.contains("rp_m1"),
            onClaim = { viewModel.claimPassReward(profile, "rp_m1", reqMatches = 1L, rewardCoins = 150L) }
        )
        PassRewardCard(
            id = "rp_k5",
            title = "القضاء على 5 أعداء (${minOf(profile.totalKills, 5L)}/5)",
            rewardText = "+250 🪙 + 2 🔩",
            progress = (profile.totalKills.toFloat() / 5f).coerceIn(0f, 1f),
            completed = profile.totalKills >= 5L,
            claimed = profile.ownedSkins.contains("rp_k5"),
            onClaim = { viewModel.claimPassReward(profile, "rp_k5", reqKills = 5L, rewardCoins = 250L, rewardMaterials = 2L) }
        )
        PassRewardCard(
            id = "rp_k15",
            title = "صياد القتلى: 15 قتيل (${minOf(profile.totalKills, 15L)}/15)",
            rewardText = "+450 🪙 + 5 ⚡ ZC",
            progress = (profile.totalKills.toFloat() / 15f).coerceIn(0f, 1f),
            completed = profile.totalKills >= 15L,
            claimed = profile.ownedSkins.contains("rp_k15"),
            onClaim = { viewModel.claimPassReward(profile, "rp_k15", reqKills = 15L, rewardCoins = 450L, rewardZzc = 5L) }
        )
        PassRewardCard(
            id = "rp_w1",
            title = "تحقيق أول فوز #1 Chicken Dinner (${minOf(profile.totalWins, 1L)}/1)",
            rewardText = "+600 🪙 + 10 ⚡ ZC + 3 🔩",
            progress = if (profile.totalWins >= 1L) 1f else 0f,
            completed = profile.totalWins >= 1L,
            claimed = profile.ownedSkins.contains("rp_w1"),
            onClaim = { viewModel.claimPassReward(profile, "rp_w1", reqWins = 1L, rewardCoins = 600L, rewardZzc = 10L, rewardMaterials = 3L) }
        )

        Text("🏆 جوائز مستويات الباس (RP Tiers)", style = MaterialTheme.typography.titleMedium, color = TacticalTeal)

        PassRewardCard(
            id = "rp_lv2",
            title = "الوصول لمستوى RP 2",
            rewardText = "+300 🪙",
            progress = (level / 2f).coerceIn(0f, 1f),
            completed = level >= 2,
            claimed = profile.ownedSkins.contains("rp_lv2"),
            onClaim = { viewModel.claimPassReward(profile, "rp_lv2", reqLevel = 2, rewardCoins = 300L) }
        )
        PassRewardCard(
            id = "rp_lv4",
            title = "الوصول لمستوى RP 4",
            rewardText = "+300 🪙 + 3 🔩",
            progress = (level / 4f).coerceIn(0f, 1f),
            completed = level >= 4,
            claimed = profile.ownedSkins.contains("rp_lv4"),
            onClaim = { viewModel.claimPassReward(profile, "rp_lv4", reqLevel = 4, rewardCoins = 300L, rewardMaterials = 3L) }
        )
        PassRewardCard(
            id = "rp_lv7",
            title = "الوصول لمستوى RP 7",
            rewardText = "+12 ⚡ ZC",
            progress = (level / 7f).coerceIn(0f, 1f),
            completed = level >= 7,
            claimed = profile.ownedSkins.contains("rp_lv7"),
            onClaim = { viewModel.claimPassReward(profile, "rp_lv7", reqLevel = 7, rewardZzc = 12L) }
        )
        PassRewardCard(
            id = "rp_lv10",
            title = "الوصول لمستوى RP 10 (الجائزة الكبرى)",
            rewardText = "+1000 🪙 + 5 🔩 + 20 ⚡ ZC",
            progress = (level / 10f).coerceIn(0f, 1f),
            completed = level >= 10,
            claimed = profile.ownedSkins.contains("rp_lv10"),
            onClaim = { viewModel.claimPassReward(profile, "rp_lv10", reqLevel = 10, rewardCoins = 1000L, rewardZzc = 20L, rewardMaterials = 5L) }
        )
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
