package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlin.math.cos
import kotlin.math.sin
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
    onOpenCrate: (String, Int) -> Unit,
    language: Int = 0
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

    var packSubTab by remember { mutableIntStateOf(0) }
    val shimmerAnim = rememberInfiniteTransition(label = "shimmer")
    val shimmerOffset by shimmerAnim.animateFloat(
        initialValue = -200f,
        targetValue = 600f,
        animationSpec = infiniteRepeatable(tween(2400, easing = LinearEasing), RepeatMode.Restart),
        label = "shimmerX"
    )

    val suitsLabel = when (language) {
        1 -> "🦸 Mythic Suits (${GameCatalog.SUIT_SETS.size})"
        2 -> "🦸 Costumes (${GameCatalog.SUIT_SETS.size})"
        else -> "🦸 البدلات الأسطورية (${GameCatalog.SUIT_SETS.size})"
    }
    val cratesLabel = when (language) {
        1 -> "📦 Premium Crates (${GameCatalog.CRATES.size})"
        2 -> "📦 Caisses (${GameCatalog.CRATES.size})"
        else -> "📦 الصناديق المميزة (${GameCatalog.CRATES.size})"
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            listOf(
                0 to suitsLabel,
                1 to cratesLabel
            ).forEach { (idx, label) ->
                val isSelected = packSubTab == idx
                Surface(
                    color = if (isSelected) AmberGold else Color(0x33161E1C),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .border(
                            width = if (isSelected) 2.dp else 1.dp,
                            color = if (isSelected) Color.White else AmberGold.copy(alpha = 0.45f),
                            shape = RoundedCornerShape(12.dp)
                        )
                        .clickable { packSubTab = idx }
                        .testTag(if (idx == 0) "suits_subtab_suits" else "suits_subtab_crates")
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = label,
                            color = if (isSelected) Color.Black else Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }

        if (packSubTab == 0) {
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
                                fontWeight = FontWeight.ExtraBold,
                                textAlign = TextAlign.Center
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (cItem != null) SkinSwatch(cItem, size = 40.dp)
                                if (wItem != null) SkinSwatch(wItem, size = 40.dp)
                            }
                            Text(
                                text = "⭐ ${suit.weaponName}",
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                textAlign = TextAlign.Center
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
        } else {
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GachaResultDialog(
    result: GachaResultUi,
    profile: PlayerProfile? = null,
    onEquipSkin: ((SkinItem) -> Unit)? = null,
    onDismiss: () -> Unit
) {
    var stage by remember(result) { mutableIntStateOf(0) }
    val wobble = remember(result) { Animatable(0f) }
    val heroScale = remember(result) { Animatable(0.35f) }
    val flashAlpha = remember(result) { Animatable(1f) }

    LaunchedEffect(result) {
        stage = 0
        heroScale.snapTo(0.35f)
        flashAlpha.snapTo(1f)
        // Dramatic crate shake sequence
        val angles = listOf(-8f, 9f, -10f, 10f, -6f, 6f, 0f)
        for (ang in angles) {
            wobble.animateTo(ang, tween(70, easing = FastOutSlowInEasing))
        }
        stage = 1
        heroScale.animateTo(1f, spring(dampingRatio = Spring.DampingRatioMediumBouncy, stiffness = Spring.StiffnessMediumLow))
        flashAlpha.animateTo(0.28f, tween(550))
    }

    val colA = Color(GameCatalog.parseColorInt(result.themeHexA))
    val colB = Color(GameCatalog.parseColorInt(result.themeHexB))
    val bestDrop = remember(result) {
        result.drops.maxWithOrNull(compareBy<GachaDropUi> { it.rarity }.thenBy { it.skin != null })
    }
    val beamRotation by rememberInfiniteTransition(label = "walkout_beam").animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(6500, easing = LinearEasing), RepeatMode.Restart),
        label = "beamAngle"
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = TacticalSurfaceVariant,
        title = {
            Text(
                text = if (stage == 0) "📦 جاري فتح الصندوق..." else result.title,
                color = AmberGold,
                fontWeight = FontWeight.ExtraBold
            )
        },
        text = {
            if (stage == 0) {
                Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(175.dp)
                        .clickable { stage = 1 }
                ) {
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .size(124.dp)
                            .graphicsLayer {
                                rotationZ = wobble.value
                                val s = 1f + kotlin.math.abs(wobble.value) * 0.015f
                                scaleX = s
                                scaleY = s
                            }
                            .clip(RoundedCornerShape(22.dp))
                            .background(Brush.linearGradient(listOf(colA, colB)))
                            .border(3.dp, AmberGold, RoundedCornerShape(22.dp))
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Text("🎁", fontSize = 46.sp)
                            Text("اضغط للتسريع", color = Color.White.copy(alpha = 0.85f), fontSize = 10.sp, fontWeight = FontWeight.Bold)
                        }
                    }
                }
            } else {
                Column(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 310.dp)
                        .verticalScroll(rememberScrollState())
                ) {
                    if (bestDrop != null) {
                        val rarityIdx = bestDrop.rarity.coerceIn(0, 3)
                        val rarityCol = Color(GameCatalog.parseColorInt(GameCatalog.RARITY_COLORS[rarityIdx]))
                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(16.dp))
                                .background(Brush.radialGradient(listOf(rarityCol.copy(alpha = 0.40f), Color(0xCC0D1210))))
                                .border(2.dp, rarityCol, RoundedCornerShape(16.dp))
                                .padding(12.dp)
                        ) {
                            Canvas(modifier = Modifier.matchParentSize()) {
                                val cx = size.width * 0.5f
                                val cy = size.height * 0.45f
                                val rays = 10
                                for (i in 0 until rays) {
                                    val ang = Math.toRadians((beamRotation + i * (360f / rays)).toDouble())
                                    val ex = cx + (cos(ang) * size.maxDimension).toFloat()
                                    val ey = cy + (sin(ang) * size.maxDimension).toFloat()
                                    drawLine(
                                        color = rarityCol.copy(alpha = flashAlpha.value),
                                        start = Offset(cx, cy),
                                        end = Offset(ex, ey),
                                        strokeWidth = 10f
                                    )
                                }
                            }
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                modifier = Modifier.graphicsLayer {
                                    scaleX = heroScale.value
                                    scaleY = heroScale.value
                                }
                            ) {
                                if (bestDrop.rarity >= 2) {
                                    Surface(
                                        color = rarityCol.copy(alpha = 0.25f),
                                        shape = RoundedCornerShape(8.dp),
                                        modifier = Modifier.border(1.dp, rarityCol, RoundedCornerShape(8.dp))
                                    ) {
                                        Text(
                                            text = "🌟 WALK-OUT REVEAL • ${GameCatalog.RARITY_NAMES[rarityIdx]}",
                                            color = rarityCol,
                                            fontSize = 10.sp,
                                            fontWeight = FontWeight.ExtraBold,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                                if (bestDrop.skin != null) {
                                    SkinSwatch(skin = bestDrop.skin, size = 76.dp)
                                } else {
                                    Text("🔩", fontSize = 42.sp)
                                }
                                Text(
                                    text = bestDrop.label,
                                    color = Color.White,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 14.sp,
                                    textAlign = TextAlign.Center
                                )
                                val heroSkin = bestDrop.skin
                                if (heroSkin != null && profile != null && onEquipSkin != null && profile.ownedSkins.contains(heroSkin.id)) {
                                    Button(
                                        onClick = { onEquipSkin(heroSkin) },
                                        colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                                        modifier = Modifier.testTag("walkout_equip_button")
                                    ) {
                                        Text("⚡ تجهيز الآن", fontWeight = FontWeight.ExtraBold, fontSize = 11.sp)
                                    }
                                }
                            }
                        }
                    }

                    if (result.drops.size > 1) {
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            result.drops.forEach { drop ->
                                val rc = Color(GameCatalog.parseColorInt(GameCatalog.RARITY_COLORS[drop.rarity.coerceIn(0, 3)]))
                                Surface(
                                    color = Color(0x88101412),
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.border(1.dp, rc.copy(alpha = 0.75f), RoundedCornerShape(8.dp))
                                ) {
                                    Text(
                                        text = drop.label,
                                        color = if (drop.isDuplicate) Color.White.copy(alpha = 0.75f) else rc,
                                        fontSize = 10.sp,
                                        fontWeight = FontWeight.Bold,
                                        modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp)
                                    )
                                }
                            }
                        }
                    } else if (result.drops.isEmpty()) {
                        result.lines.forEach { line ->
                            Text(line, color = Color.White, style = MaterialTheme.typography.bodyMedium)
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (result.replayAction != null && stage == 1) {
                Button(
                    onClick = { result.replayAction.invoke() },
                    colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                    modifier = Modifier.testTag("gacha_replay_button")
                ) {
                    Text("افتح تاني", fontWeight = FontWeight.Bold)
                }
            }
        },
        dismissButton = {
            OutlinedButton(onClick = onDismiss, modifier = Modifier.testTag("gacha_close_button")) {
                Text("إغلاق", color = Color.White)
            }
        }
    )
}
