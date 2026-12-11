package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.ContextWrapper
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.billing.BillingUiState
import com.example.billing.PlayBillingManager
import com.example.data.PlayerProfile
import com.example.data.ZzcCatalog
import com.example.game.GameCatalog
import com.example.ui.theme.AmberGold
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalTeal
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun RoomsTab(profile: PlayerProfile, viewModel: GameViewModel) {
    val activeRoom by viewModel.activeRoom.collectAsStateWithLifecycle()
    val roomPlayers by viewModel.roomPlayers.collectAsStateWithLifecycle()
    val openRooms by viewModel.openRooms.collectAsStateWithLifecycle()
    val friendships by viewModel.friendships.collectAsStateWithLifecycle()

    var joinCodeInput by remember { mutableStateOf("") }
    var newRoomName by remember { mutableStateOf("روم ${profile.displayName.take(12)}") }
    var createMode by remember { mutableStateOf("classic") }
    var createMap by remember { mutableIntStateOf(profile.selectedMap.toInt().coerceIn(0, 2)) }
    var fillBots by remember { mutableStateOf(true) }
    var publicRoom by remember { mutableStateOf(true) }
    var maxPlayers by remember { mutableIntStateOf(12) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        if (!viewModel.isOnlineAvailable) {
            Surface(
                color = Color(0x33FFB020),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.dp, AmberGold.copy(alpha = 0.6f), RoundedCornerShape(12.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        "🌐 وضع الأونلاين (رومات وأصدقاء وبحث سريع)",
                        style = MaterialTheme.typography.titleMedium,
                        color = AmberGold,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "نظام الأونلاين موجود بالكامل في الكود، لكن الـ APK الذي بُني عبر GitHub لا يحتوي ملف google-services.json السحابي.\n" +
                            "لتشغيل الأونلاين على هاتفك الآن:\n" +
                            "• حمّل الـ APK مباشرة من AI Studio (قائمة ⚙️ -> Generate APK / Export)\n" +
                            "• أو أضف سر GOOGLE_SERVICES_JSON في إعدادات مستودع GitHub.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f)
                    )
                    Button(
                        onClick = {
                            viewModel.setGameMode("arena")
                            viewModel.startOfflineMatch(profile)
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("offline_arena_fallback_button")
                    ) {
                        Text("⚡ العب مستودع المولدات (أوفلاين) الآن", fontWeight = FontWeight.ExtraBold)
                    }
                }
            }
            return
        }

        val currentRoom = activeRoom
        if (currentRoom != null) {
            val isHost = currentRoom.hostUid == viewModel.myUid
            val meInRoom = roomPlayers.firstOrNull { it.userId == viewModel.myUid }
            val acceptedFriends = friendships.filter { it.status == "accepted" }

            Surface(
                color = Color(0x331B3022),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .border(1.5.dp, TacticalTeal, RoundedCornerShape(14.dp))
            ) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(currentRoom.roomName, color = AmberGold, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.ExtraBold)
                            Text(
                                text = "كود الروم: ${currentRoom.id} • ${if (currentRoom.mode == "arena") "⚡ مستودع مولدات" else "🪂 باتل رويال"}",
                                color = TacticalTeal,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                        Text(
                            text = "${roomPlayers.size}/${currentRoom.maxPlayers} 👤",
                            color = Color.White,
                            fontWeight = FontWeight.Bold
                        )
                    }

                    roomPlayers.forEach { p ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0x28FFFFFF))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${if (p.userId == currentRoom.hostUid) "👑 " else "👤 "}${p.displayName} (Lv.${p.level})",
                                color = Color.White,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = if (p.ready || p.userId == currentRoom.hostUid) "✅ جاهز" else "⏳ ينتظر",
                                color = if (p.ready || p.userId == currentRoom.hostUid) HealthGreen else AmberGold,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }

                    if (acceptedFriends.isNotEmpty()) {
                        Text("📩 ادعُ صديقاً للروم:", color = Color.White.copy(alpha = 0.85f), style = MaterialTheme.typography.labelLarge)
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            acceptedFriends.forEach { f ->
                                OutlinedButton(
                                    onClick = { viewModel.inviteFriendToActiveRoom(f.id) },
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text("دعوة ${f.otherName(viewModel.myUid)}", color = TacticalTeal)
                                }
                            }
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (isHost) {
                            Button(
                                onClick = { viewModel.hostStartRoom() },
                                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("host_start_room_button")
                            ) {
                                Text("▶ ابدأ المعركة الآن", fontWeight = FontWeight.ExtraBold)
                            }
                        } else {
                            val currentlyReady = meInRoom?.ready == true
                            Button(
                                onClick = { viewModel.toggleRoomReady(currentlyReady) },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (currentlyReady) HealthGreen else AmberGold,
                                    contentColor = Color.Black
                                ),
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("toggle_ready_button")
                            ) {
                                Text(if (currentlyReady) "✅ جاهز (اضغط للإلغاء)" else "استعد للمعركة", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                        OutlinedButton(
                            onClick = { viewModel.leaveActiveRoom() },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("leave_room_button")
                        ) {
                            Text("مغادرة", color = TacticalCrimson)
                        }
                    }
                }
            }
            return
        }

        // Join Room by Code
        Surface(
            color = Color(0x22FFFFFF),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = joinCodeInput,
                    onValueChange = { joinCodeInput = it.uppercase().take(12) },
                    label = { Text("كود الروم (مثال ZZ4812)", fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = AmberGold,
                        unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.weight(1f).testTag("join_room_code_input")
                )
                Button(
                    onClick = { viewModel.joinRoomByCode(profile, joinCodeInput) },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                    modifier = Modifier.heightIn(min = 48.dp).testTag("join_room_button")
                ) {
                    Text("انضمام", fontWeight = FontWeight.Bold)
                }
            }
        }

        // Create Custom Room
        Surface(
            color = Color(0x26FFFFFF),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, AmberGold.copy(alpha = 0.35f), RoundedCornerShape(12.dp))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("🏠 إنشاء روم مخصص", color = AmberGold, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = newRoomName,
                    onValueChange = { newRoomName = it.take(40) },
                    label = { Text("اسم الروم", fontSize = 12.sp) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AmberGold,
                        unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedLabelColor = AmberGold,
                        unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    RoomMiniChip("🪂 باتل رويال Classic", createMode == "classic") { createMode = "classic" }
                    RoomMiniChip("⚡ مستودع مولدات Arena", createMode == "arena") { createMode = "arena" }
                }
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    GameCatalog.MAPS.forEach { m ->
                        RoomMiniChip(m.name, createMap == m.index) { createMap = m.index }
                    }
                    listOf(4, 12, 24, 40).forEach { cap ->
                        RoomMiniChip("$cap لاعب", maxPlayers == cap) { maxPlayers = cap }
                    }
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("إكمال ببوتات", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        Switch(
                            checked = fillBots,
                            onCheckedChange = { fillBots = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = AmberGold)
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text("روم عام", color = Color.White, style = MaterialTheme.typography.labelMedium)
                        Switch(
                            checked = publicRoom,
                            onCheckedChange = { publicRoom = it },
                            colors = SwitchDefaults.colors(checkedThumbColor = TacticalTeal)
                        )
                    }
                }
                Button(
                    onClick = {
                        viewModel.createCustomRoom(profile, newRoomName, createMode, createMap, fillBots, publicRoom, maxPlayers)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                    modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("create_room_button")
                ) {
                    Text("إنشاء الروم ودعوة اللاعبين", fontWeight = FontWeight.ExtraBold)
                }
            }
        }

        // Open Rooms Browser
        Text("🌐 الرومات المتاحة الآن (${openRooms.size})", color = AmberGold, style = MaterialTheme.typography.titleMedium)
        if (openRooms.isEmpty()) {
            Text("لا توجد رومات عامة مفتوحة الآن — أنشئ رومك أو اضغط بحث سريع!", color = Color.White.copy(alpha = 0.7f))
        } else {
            openRooms.forEach { room ->
                val mapName = GameCatalog.MAPS.getOrNull(room.mapIndex.toInt())?.name ?: "غابة"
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
                        Column(modifier = Modifier.weight(1f)) {
                            Text("${room.roomName} (${room.id})", color = Color.White, fontWeight = FontWeight.Bold)
                            Text(
                                text = "${if (room.mode == "arena") "⚡ مستودع مولدات" else "🪂 باتل رويال"} • $mapName • ${room.playerCount}/${room.maxPlayers}",
                                color = TacticalTeal,
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                        Button(
                            onClick = { viewModel.joinRoomByCode(profile, room.id) },
                            colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("دخول", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FriendsTab(profile: PlayerProfile, viewModel: GameViewModel) {
    val context = LocalContext.current
    val friendships by viewModel.friendships.collectAsStateWithLifecycle()
    val foundFriend by viewModel.foundFriend.collectAsStateWithLifecycle()
    val friendsPresence by viewModel.friendsPresence.collectAsStateWithLifecycle()
    val activeRoomCode by viewModel.activeRoomCode.collectAsStateWithLifecycle()
    var searchCode by remember { mutableStateOf("") }
    var nowMs by remember { mutableLongStateOf(System.currentTimeMillis()) }
    val myCode = profile.resolvedFriendCode()

    LaunchedEffect(Unit) {
        viewModel.refreshFriendsPresence()
        while (isActive) {
            delay(15_000L)
            nowMs = System.currentTimeMillis()
        }
    }

    val incoming = friendships.filter { it.status == "pending" && it.targetUid == viewModel.myUid }
    val outgoing = friendships.filter { it.status == "pending" && it.requesterUid == viewModel.myUid }
    val acceptedRaw = friendships.filter { it.status == "accepted" }
    val accepted = remember(acceptedRaw, friendsPresence, nowMs) {
        acceptedRaw.sortedWith(
            compareByDescending<com.example.data.Friendship> { f ->
                val p = friendsPresence[f.otherCode(viewModel.myUid).uppercase()]
                p?.isActivelyOnlineNow(nowMs) == true
            }.thenByDescending { f ->
                val p = friendsPresence[f.otherCode(viewModel.myUid).uppercase()]
                (p?.lastSeenAt ?: p?.updatedAt)?.toDate()?.time ?: 0L
            }
        )
    }
    val onlineFriendsCount = accepted.count { f ->
        friendsPresence[f.otherCode(viewModel.myUid).uppercase()]?.isActivelyOnlineNow(nowMs) == true
    }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // My Friend Code
        Surface(
            color = Color(0x331B3022),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, TacticalTeal, RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier.padding(10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("كود الصداقة الخاص بك", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                    Text(myCode, color = AmberGold, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.ExtraBold)
                    val st = profile.settingsObj()
                    if (!st.allowFriendRequests || !st.allowRoomInvites || st.hideOnlineStatus) {
                        Text(
                            text = buildList {
                                if (st.hideOnlineStatus) add("👻 ظهور مخفي")
                                if (!st.allowFriendRequests) add("🔒 طلبات الصداقة مقفولة")
                                if (!st.allowRoomInvites) add("🔕 دعوات الرومات مقفولة")
                            }.joinToString(" • "),
                            color = Color(0xFF5CE1FF),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
                IconButton(
                    onClick = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                        cm?.setPrimaryClip(ClipData.newPlainText("ZoneZeroFriendCode", myCode))
                        viewModel.showBanner("📋 تم نسخ كودك: $myCode")
                    },
                    modifier = Modifier.size(48.dp).testTag("copy_friend_code_button")
                ) {
                    Icon(Icons.Default.ContentCopy, contentDescription = "نسخ كود الصداقة", tint = TacticalTeal)
                }
            }
        }

        if (!viewModel.isOnlineAvailable) {
            Text(
                "🌐 إضافة الأصدقاء ودعوات الرومات تحتاج بناء الـ APK من AI Studio مباشرة (⚙️ -> Generate APK) أو إضافة سر GOOGLE_SERVICES_JSON في GitHub.",
                color = Color.White.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyMedium
            )
            return
        }

        // Search Friend by Code
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = searchCode,
                onValueChange = { searchCode = it.uppercase().take(16) },
                label = { Text("ابحث بكود صديقك (مثال ZZ...)", fontSize = 12.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberGold,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = AmberGold,
                    unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
                ),
                modifier = Modifier.weight(1f).testTag("search_friend_input")
            )
            Button(
                onClick = { viewModel.searchFriendByCode(searchCode) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                modifier = Modifier.heightIn(min = 48.dp).testTag("search_friend_button")
            ) {
                Icon(Icons.Default.Search, contentDescription = "بحث")
            }
        }

        val found = foundFriend
        if (found != null) {
            Surface(
                color = Color(0x33FFB020),
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth().border(1.dp, AmberGold, RoundedCornerShape(10.dp))
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text("${found.displayName} (Lv.${found.level})", color = AmberGold, fontWeight = FontWeight.Bold)
                        Text("🏆 ${found.totalWins} فوز • ☠ ${found.totalKills} قتلة", color = Color.White, style = MaterialTheme.typography.labelSmall)
                    }
                    Button(
                        onClick = { viewModel.sendFriendRequest(profile, found) },
                        colors = ButtonDefaults.buttonColors(containerColor = HealthGreen, contentColor = Color.Black),
                        modifier = Modifier.heightIn(min = 48.dp).testTag("send_friend_request_button")
                    ) {
                        Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("إضافة", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        if (incoming.isNotEmpty()) {
            Text("🔔 طلبات صداقة واردة", color = AmberGold, style = MaterialTheme.typography.titleMedium)
            incoming.forEach { req ->
                Surface(color = Color(0x28FFFFFF), shape = RoundedCornerShape(10.dp), modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${req.requesterName} (${req.requesterCode})", color = Color.White, fontWeight = FontWeight.Bold)
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(
                                onClick = { viewModel.acceptFriendRequest(req.id) },
                                colors = ButtonDefaults.buttonColors(containerColor = HealthGreen, contentColor = Color.Black),
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("قبول") }
                            OutlinedButton(
                                onClick = { viewModel.removeFriendship(req.id) },
                                modifier = Modifier.heightIn(min = 48.dp)
                            ) { Text("رفض", color = TacticalCrimson) }
                        }
                    }
                }
            }
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "👥 أصدقائي ($onlineFriendsCount متصل من ${accepted.size})",
                color = AmberGold,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            IconButton(
                onClick = {
                    nowMs = System.currentTimeMillis()
                    viewModel.refreshFriendsPresence()
                    viewModel.showBanner("🔄 تم تحديث حالة الأصدقاء")
                },
                modifier = Modifier.size(48.dp).testTag("refresh_friends_presence_button")
            ) {
                Icon(Icons.Default.Refresh, contentDescription = "تحديث حالة الأصدقاء", tint = TacticalTeal)
            }
        }
        if (accepted.isEmpty()) {
            Text("لا يوجد أصدقاء مضافون بعد — شارك كودك أو ابحث بكود صديقك!", color = Color.White.copy(alpha = 0.7f))
        } else {
            accepted.forEach { f ->
                val code = f.otherCode(viewModel.myUid).uppercase()
                val presence = friendsPresence[code]
                val isOnline = presence?.isActivelyOnlineNow(nowMs) == true
                val statusLabel = presence?.formatArabicLastSeen(nowMs) ?: "⚪ لم يفتح اللعبة حديثاً"
                Surface(
                    color = if (isOnline) Color(0x301B3424) else Color(0x22FFFFFF),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(
                            width = 1.dp,
                            color = if (isOnline) HealthGreen.copy(alpha = 0.75f) else Color.White.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(12.dp)
                        )
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(12.dp)
                                        .clip(CircleShape)
                                        .background(if (isOnline) HealthGreen else Color(0xFF7D8580))
                                )
                                Column {
                                    Text(
                                        text = presence?.displayName?.ifBlank { null } ?: f.otherName(viewModel.myUid),
                                        color = Color.White,
                                        fontWeight = FontWeight.ExtraBold
                                    )
                                    Text(
                                        text = statusLabel,
                                        color = if (isOnline) HealthGreen else Color.White.copy(alpha = 0.68f),
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = if (isOnline) FontWeight.Bold else FontWeight.Normal
                                    )
                                    Text(
                                        text = if (presence != null) {
                                            "$code • Lv.${presence.level} • 🏆 ${presence.totalWins} • ☠ ${presence.totalKills}"
                                        } else {
                                            code
                                        },
                                        color = TacticalTeal.copy(alpha = 0.9f),
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Button(
                                    onClick = {
                                        viewModel.quickInviteFriendToRoom(
                                            profile = profile,
                                            pairId = f.id,
                                            friendName = f.otherName(viewModel.myUid)
                                        )
                                    },
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = if (isOnline) AmberGold else Color(0xFF435048),
                                        contentColor = if (isOnline) Color.Black else Color.White
                                    ),
                                    modifier = Modifier.heightIn(min = 48.dp)
                                ) {
                                    Text(if (!activeRoomCode.isNullOrBlank()) "دعوة" else "العب معه", fontWeight = FontWeight.Bold)
                                }
                                IconButton(
                                    onClick = { viewModel.removeFriendship(f.id) },
                                    modifier = Modifier.size(48.dp)
                                ) {
                                    Icon(Icons.Default.DeleteOutline, contentDescription = "حذف الصديق", tint = TacticalCrimson)
                                }
                            }
                        }
                        if (presence != null && isOnline && presence.currentRoomCode.isNotBlank()) {
                            OutlinedButton(
                                onClick = { viewModel.joinRoomByCode(profile, presence.currentRoomCode) },
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text(
                                    text = "🎮 متواجد حالياً في روم ${presence.currentRoomCode} — انضم إليه",
                                    color = AmberGold,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                        if (f.roomInviteCode.isNotBlank()) {
                            Button(
                                onClick = { viewModel.joinRoomByCode(profile, f.roomInviteCode) },
                                colors = ButtonDefaults.buttonColors(containerColor = TacticalTeal, contentColor = Color.Black),
                                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp)
                            ) {
                                Text("📩 دعاك للروم ${f.roomInviteCode} — اضغط للانضمام الآن!", fontWeight = FontWeight.ExtraBold)
                            }
                        }
                    }
                }
            }
        }

        if (outgoing.isNotEmpty()) {
            Text("⏳ طلبات مرسلة (${outgoing.size})", color = Color.White.copy(alpha = 0.7f), style = MaterialTheme.typography.labelLarge)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ZzcStoreTab(
    profile: PlayerProfile,
    viewModel: GameViewModel,
    billingManager: PlayBillingManager
) {
    val context = LocalContext.current
    val activity = remember(context) { context.findActivity() }
    val billingState by billingManager.billingState.collectAsStateWithLifecycle()
    val products by billingManager.products.collectAsStateWithLifecycle()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // Balance Header
        Surface(
            color = Color(0x331B2638),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier.fillMaxWidth().border(1.5.dp, Color(0xFF47C5FB), RoundedCornerShape(12.dp))
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("رصيدك الحالي من Zero Cash (ZC)", color = Color.White.copy(alpha = 0.75f), style = MaterialTheme.typography.labelSmall)
                    Text("⚡ ${profile.zzc} ZC", color = Color(0xFF5CE1FF), style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.ExtraBold)
                }
                Text("⭐ +10 ZC مجاناً مع كل Level Up!", color = AmberGold, style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Bold)
            }
        }

        // Billing Status & Bank Payout Setup Guide
        when (val st = billingState) {
            BillingUiState.Connecting -> {
                Text("⏳ جاري الاتصال بمتجر Google Play...", color = TacticalTeal)
            }
            BillingUiState.Ready -> {
                Text("✅ متجر Google Play متصل — كل عمليات الشحن تتحول أوتوماتيكياً لحساب المطور!", color = HealthGreen, fontWeight = FontWeight.Bold)
            }
            is BillingUiState.Unavailable -> {
                Surface(
                    color = Color(0x28FFB020),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, AmberGold.copy(alpha = 0.5f), RoundedCornerShape(10.dp))
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("💳 بوابة الدفع الحقيقية (Google Play Billing)", color = AmberGold, fontWeight = FontWeight.Bold)
                        Text(st.reason, color = Color.White.copy(alpha = 0.9f), style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        Surface(
            color = Color(0x281B3022),
            shape = RoundedCornerShape(10.dp),
            modifier = Modifier.fillMaxWidth().border(1.dp, TacticalTeal.copy(alpha = 0.55f), RoundedCornerShape(10.dp))
        ) {
            Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text("🏦 كيف توصل أرباح الشحن لحسابك البنكي؟", color = TacticalTeal, fontWeight = FontWeight.ExtraBold, style = MaterialTheme.typography.labelLarge)
                Text(
                    text = "1) افتح Google Play Console بحسابك (youssefeslamjamal123456@gmail.com) وربط حسابك البنكي/IBAN في ملف الدفع (Payments Profile).\n" +
                        "2) ارفع نسخة Release (.aab) وأنشئ الـ 6 باقات داخل In-App Products بالمعرفات:\n" +
                        "   zzc_60 ($0.49) • zzc_325 ($1.49) • zzc_660 ($2.99) • zzc_1800 ($6.99) • zzc_3850 ($14.99) • zzc_8100 ($29.99)\n" +
                        "3) أي شحن من اللاعبين ينزل مباشرة في حسابك البنكي من Google Play (بعد عمولة المتجر).",
                    color = Color.White.copy(alpha = 0.9f),
                    style = MaterialTheme.typography.bodySmall
                )
            }
        }

        Text("⚡ باقات شحن ZC المخفضة", color = AmberGold, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZzcCatalog.PACKS.forEach { pack ->
                val storeDetails = products[pack.productId]
                val priceLabel = storeDetails?.oneTimePurchaseOfferDetails?.formattedPrice ?: pack.displayPriceFallback
                Surface(
                    color = Color(0x2AFFFFFF),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .width(158.dp)
                        .border(1.dp, Color(0xFF47C5FB).copy(alpha = 0.6f), RoundedCornerShape(12.dp))
                ) {
                    Column(
                        modifier = Modifier.padding(10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Text("⚡ ${pack.zzcAmount} ZC", color = Color(0xFF5CE1FF), fontWeight = FontWeight.ExtraBold, fontSize = 16.sp)
                        Text(pack.bonusLabel, color = AmberGold, style = MaterialTheme.typography.labelSmall)
                        Spacer(Modifier.height(2.dp))
                        Button(
                            onClick = {
                                if (activity != null) {
                                    billingManager.launchPurchase(activity, pack.productId, profile.userId)
                                }
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF47C5FB), contentColor = Color.Black),
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("buy_zzc_${pack.productId}")
                        ) {
                            Text(priceLabel, fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }
        }

        // Spend ZC for Coins & Materials
        Text("🔄 استخدام رصيد ZC داخل اللعبة", color = AmberGold, style = MaterialTheme.typography.titleMedium)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            ZzcBundleButton("10 ZC ➔ +600 🪙", zzcCost = 10L) {
                viewModel.exchangeZzcForBundle(profile, 10L, 600L, 0L)
            }
            ZzcBundleButton("50 ZC ➔ +3,500 🪙 + 4 🔩", zzcCost = 50L) {
                viewModel.exchangeZzcForBundle(profile, 50L, 3500L, 4L)
            }
            ZzcBundleButton("150 ZC ➔ +12,000 🪙 + 12 🔩", zzcCost = 150L) {
                viewModel.exchangeZzcForBundle(profile, 150L, 12000L, 12L)
            }
        }
    }
}

@Composable
private fun RoomMiniChip(label: String, selected: Boolean, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) AmberGold else Color(0x33FFFFFF))
            .border(if (selected) 2.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 8.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) Color.Black else Color.White,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ZzcBundleButton(label: String, zzcCost: Long, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp).testTag("exchange_zzc_$zzcCost")
    ) {
        Text(label, color = Color.White, fontWeight = FontWeight.Bold)
    }
}
