package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.PlayerProfile
import com.example.game.CrateSpec
import com.example.game.GameCatalog
import com.example.game.SkinItem
import com.example.game.SuitSet
import com.example.ui.theme.AmberGold
import com.example.ui.theme.TacticalSurfaceVariant
import kotlin.math.roundToInt

@Composable
fun SkinSwatch(
    skin: SkinItem,
    size: Dp = 52.dp,
    onPreview: (() -> Unit)? = null
) {
    val colA = Color(GameCatalog.parseColorInt(skin.colorA ?: "#888888"))
    val colB = Color(GameCatalog.parseColorInt(skin.colorB ?: skin.colorA ?: "#444444"))
    val colC = Color(GameCatalog.parseColorInt(skin.colorC ?: skin.colorA ?: "#ffffff"))
    val emojis = skin.decorations
        .split(',')
        .mapNotNull { GameCatalog.DECORATION_EMOJIS[it] }
        .joinToString("")

    val brush = if (skin.pattern != null) {
        Brush.linearGradient(listOf(colA, colB, colC, colA))
    } else {
        Brush.linearGradient(listOf(colA, colB))
    }

    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .size(size)
            .clip(CircleShape)
            .background(brush)
            .border(2.5.dp, Color.White.copy(alpha = 0.4f), CircleShape)
            .let { mod ->
                if (onPreview != null) mod.clickable { onPreview() } else mod
            }
    ) {
        if (emojis.isNotEmpty()) {
            Text(text = emojis, fontSize = 18.sp)
        }
    }
}

@Composable
fun SkinCard(
    skin: SkinItem,
    owned: Boolean,
    equipped: Boolean,
    onCardClick: () -> Unit,
    onPreviewClick: () -> Unit
) {
    val rarityColor = Color(GameCatalog.parseColorInt(GameCatalog.RARITY_COLORS[skin.rarity.coerceIn(0, 3)]))
    val borderColor = if (equipped) Color.White else rarityColor

    Surface(
        color = Color(0x33FFFFFF).copy(alpha = if (owned) 0.14f else 0.08f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier
            .width(106.dp)
            .border(if (equipped) 2.5.dp else 1.5.dp, borderColor, RoundedCornerShape(12.dp))
            .clickable { onCardClick() }
            .testTag("skin_card_${skin.id}")
    ) {
        Column(
            modifier = Modifier.padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            SkinSwatch(skin = skin, size = 48.dp, onPreview = onPreviewClick)
            Text(
                text = "${skin.type.labelEmoji} ${skin.name}",
                style = MaterialTheme.typography.labelLarge,
                color = Color.White,
                textAlign = TextAlign.Center,
                maxLines = 2
            )
            Text(
                text = GameCatalog.RARITY_NAMES[skin.rarity.coerceIn(0, 3)],
                style = MaterialTheme.typography.labelSmall,
                color = rarityColor
            )
            if (!owned) {
                Text(
                    text = "🪙 ${GameCatalog.SHOP_PRICES[skin.rarity.coerceIn(0, 3)]}",
                    style = MaterialTheme.typography.labelSmall,
                    color = AmberGold
                )
            } else if (equipped) {
                Text(
                    text = "مُجهّز ✓",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color(0xFF6DFF6D)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SuitsAndCratesTab(
    profile: PlayerProfile,
    selectedPackId: String?,
    onOpenPack: (String?) -> Unit,
    onPreviewSkin: (String) -> Unit,
    onOpenSuit: (String, Int) -> Unit,
    onBuySuitTokenItem: (SkinItem) -> Unit,
    onOpenCrate: (String, Int) -> Unit
) {
    if (selectedPackId != null) {
        BackHandler { onOpenPack(null) }
        val suit = GameCatalog.SUIT_SETS.firstOrNull { it.id == selectedPackId }
        if (suit != null) {
            SuitDetailView(
                profile = profile,
                suit = suit,
                onBack = { onOpenPack(null) },
                onPreviewSkin = onPreviewSkin,
                onOpenSuit = onOpenSuit,
                onBuyTokenItem = onBuySuitTokenItem
            )
        } else {
            val crate = GameCatalog.CRATES.firstOrNull { it.id == selectedPackId }
            if (crate != null) {
                CrateDetailView(
                    profile = profile,
                    crate = crate,
                    onBack = { onOpenPack(null) },
                    onPreviewSkin = onPreviewSkin,
                    onOpenCrate = onOpenCrate
                )
            }
        }
        return
    }

    val shimmerAnim = rememberInfiniteTransition(label = "shimmer")
    val shimmerOffset by shimmerAnim.animateFloat(
        initialValue = -200f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX"
    )

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GameCatalog.SUIT_SETS.forEach { suit ->
                val cItem = GameCatalog.findSkin("${suit.id}c")
                val wItem = GameCatalog.findSkin("${suit.id}w")
                val colA = Color(GameCatalog.parseColorInt(suit.colorA))
                val colB = Color(GameCatalog.parseColorInt(suit.colorB))
                val glow = Color(GameCatalog.parseColorInt(suit.glowColor))

                Box(
                    modifier = Modifier
                        .width(168.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(colA, colB)))
                        .background(
                            Brush.linearGradient(
                                colors = listOf(Color.Transparent, Color.White.copy(alpha = 0.22f), Color.Transparent),
                                start = Offset(shimmerOffset, 0f),
                                end = Offset(shimmerOffset + 120f, 180f)
                            )
                        )
                        .border(2.dp, glow, RoundedCornerShape(16.dp))
                        .clickable { onOpenPack(suit.id) }
                        .padding(12.dp)
                        .testTag("suit_pack_${suit.id}")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = suit.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            if (cItem != null) SkinSwatch(cItem, size = 40.dp)
                            if (wItem != null) SkinSwatch(wItem, size = 40.dp)
                        }
                        Text(
                            text = "⭐ ${suit.weaponName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                        Text(
                            text = "ضمان ${profile.suitPityCount(suit.id)}/150",
                            style = MaterialTheme.typography.labelSmall,
                            color = glow
                        )
                    }
                }
            }
        }

        Text(
            text = "📦 الصناديق",
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            GameCatalog.CRATES.forEach { crate ->
                val colA = Color(GameCatalog.parseColorInt(crate.colorA))
                val colB = Color(GameCatalog.parseColorInt(crate.colorB))
                val glow = Color(GameCatalog.parseColorInt(crate.glowColor))
                val emoji = crate.name.substringBefore(" ")
                val title = crate.name.substringAfter(" ")

                Box(
                    modifier = Modifier
                        .width(168.dp)
                        .clip(RoundedCornerShape(16.dp))
                        .background(Brush.linearGradient(listOf(colA, colB)))
                        .border(2.dp, glow, RoundedCornerShape(16.dp))
                        .clickable { onOpenPack(crate.id) }
                        .padding(12.dp)
                        .testTag("crate_pack_${crate.id}")
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(text = emoji, fontSize = 30.sp)
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "🪙 ${crate.cost}",
                            style = MaterialTheme.typography.labelLarge,
                            color = AmberGold
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SuitDetailView(
    profile: PlayerProfile,
    suit: SuitSet,
    onBack: () -> Unit,
    onPreviewSkin: (String) -> Unit,
    onOpenSuit: (String, Int) -> Unit,
    onBuyTokenItem: (SkinItem) -> Unit
) {
    val items = GameCatalog.suitItems(suit.id)
    val colA = Color(GameCatalog.parseColorInt(suit.colorA))
    val colB = Color(GameCatalog.parseColorInt(suit.colorB))
    val glow = Color(GameCatalog.parseColorInt(suit.glowColor))
    val cost10 = (GameCatalog.SUIT_OPEN_COST * 8.5f).roundToInt()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(colA, colB)))
                .border(2.dp, glow, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = suit.name,
                    style = MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEach { item ->
                        val rarityColor = Color(GameCatalog.parseColorInt(GameCatalog.RARITY_COLORS[item.rarity.coerceIn(0, 3)]))
                        val owned = profile.ownedSkins.contains(item.id)
                        Surface(
                            color = Color(0x66000000),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .width(92.dp)
                                .border(1.5.dp, rarityColor, RoundedCornerShape(10.dp))
                                .clickable { onPreviewSkin(item.id) }
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                SkinSwatch(item, size = 40.dp, onPreview = { onPreviewSkin(item.id) })
                                Text(item.name, style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center, maxLines = 2)
                                Text(
                                    text = GameCatalog.RARITY_NAMES[item.rarity] + (if (owned) " ✓" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = rarityColor
                                )
                            }
                        }
                    }
                }
            }
        }

        Text(
            text = "🛡️ ضمان: ${profile.suitPityCount(suit.id)}/150 • 🔶 عملات البدلة: ${profile.suitCoinCount(suit.id)}",
            style = MaterialTheme.typography.bodyMedium,
            color = Color.White
        )

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onOpenSuit(suit.id, 1) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                modifier = Modifier.weight(1f).testTag("open_suit_1_${suit.id}")
            ) {
                Text("فتح ×1 🪙${GameCatalog.SUIT_OPEN_COST}", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { onOpenSuit(suit.id, 10) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                modifier = Modifier.weight(1f).testTag("open_suit_10_${suit.id}")
            ) {
                Text("فتح ×10 🪙$cost10 (خصم 15%)", fontWeight = FontWeight.Bold)
            }
        }

        val unowned = items.filter { !profile.ownedSkins.contains(it.id) }
        if (unowned.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                unowned.forEach { item ->
                    OutlinedButton(onClick = { onBuyTokenItem(item) }) {
                        Text("🔶${GameCatalog.SUIT_TOKEN_PRICES[item.rarity]} ${item.name}", color = AmberGold)
                    }
                }
            }
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.testTag("pack_back_button")) {
            Text("⬅ رجوع", color = Color.White)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CrateDetailView(
    profile: PlayerProfile,
    crate: CrateSpec,
    onBack: () -> Unit,
    onPreviewSkin: (String) -> Unit,
    onOpenCrate: (String, Int) -> Unit
) {
    val items = GameCatalog.crateItems(crate)
    val colA = Color(GameCatalog.parseColorInt(crate.colorA))
    val colB = Color(GameCatalog.parseColorInt(crate.colorB))
    val glow = Color(GameCatalog.parseColorInt(crate.glowColor))

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Brush.linearGradient(listOf(colA, colB)))
                .border(2.dp, glow, RoundedCornerShape(16.dp))
                .padding(12.dp)
        ) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(text = crate.name, style = MaterialTheme.typography.headlineMedium, color = Color.White)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items.forEach { item ->
                        val rarityColor = Color(GameCatalog.parseColorInt(GameCatalog.RARITY_COLORS[item.rarity.coerceIn(0, 3)]))
                        val owned = profile.ownedSkins.contains(item.id)
                        Surface(
                            color = Color(0x66000000),
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier
                                .width(92.dp)
                                .border(1.5.dp, rarityColor, RoundedCornerShape(10.dp))
                                .clickable { onPreviewSkin(item.id) }
                        ) {
                            Column(
                                modifier = Modifier.padding(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                SkinSwatch(item, size = 40.dp, onPreview = { onPreviewSkin(item.id) })
                                Text(item.name, style = MaterialTheme.typography.labelSmall, color = Color.White, textAlign = TextAlign.Center, maxLines = 2)
                                Text(
                                    text = GameCatalog.RARITY_NAMES[item.rarity] +
                                        (if (item.id == "${crate.id}w") " ⚙️" else "") +
                                        (if (owned) " ✓" else ""),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = rarityColor
                                )
                            }
                        }
                    }
                }
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            Button(
                onClick = { onOpenCrate(crate.id, 1) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                modifier = Modifier.weight(1f).testTag("open_crate_1_${crate.id}")
            ) {
                Text("فتح ×1 🪙${crate.cost}", fontWeight = FontWeight.Bold)
            }
            Button(
                onClick = { onOpenCrate(crate.id, 10) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                modifier = Modifier.weight(1f).testTag("open_crate_10_${crate.id}")
            ) {
                Text("فتح ×10 🪙${crate.cost * 9} (خصم 10%)", fontWeight = FontWeight.Bold)
            }
        }

        OutlinedButton(onClick = onBack, modifier = Modifier.testTag("pack_back_button")) {
            Text("⬅ رجوع", color = Color.White)
        }
    }
}

@Composable
fun GachaResultDialog(
    result: GachaResultUi,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TacticalSurfaceVariant,
        title = { Text(result.title, color = AmberGold, fontWeight = FontWeight.ExtraBold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                result.lines.forEach { line ->
                    Text(line, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                }
            }
        },
        confirmButton = {
            if (result.replayAction != null) {
                Button(
                    onClick = { result.replayAction.invoke() },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black)
                ) {
                    Text("افتح تاني", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss) {
                Text("رجوع", color = Color.White)
            }
        }
    )
}
