package com.example.game

import android.graphics.Color as AndroidColor

data class WeaponSpec(
    val id: Int,
    val name: String,
    val damage: Float,
    val range: Float,
    val cooldown: Float,
    val spread: Float,
    val colorHex: String,
    val pellets: Int = 1,
    val zoom: Boolean = false
)

data class WeaponCategory(
    val title: String,
    val weaponIds: List<Int>
)

data class MapConfig(
    val index: Int,
    val name: String,
    val groundHex: String,
    val skyHex: String,
    val treeFoliageHex: String,
    val treeTrunkHex: String,
    val rockHex: String,
    val grassHex: String,
    val hueMin: Float,
    val hueMax: Float
)

data class MapPlace(
    val name: String,
    val x: Float,
    val z: Float
)

enum class SkinType(val code: String, val labelEmoji: String) {
    CHARACTER("c", "👤"),
    WEAPON("w", "🔫"),
    PLANE("a", "✈️"),
    GRENADE("g", "💣");

    companion object {
        fun fromCode(code: String): SkinType =
            entries.firstOrNull { it.code == code } ?: CHARACTER
    }
}

data class SkinItem(
    val id: String,
    val type: SkinType,
    val name: String,
    val rarity: Int,
    val colorA: String?,
    val colorB: String? = null,
    val colorC: String? = null,
    val decorations: String = "",
    val pattern: String? = null,
    val setId: String? = null
)

data class SuitSet(
    val id: String,
    val name: String,
    val colorA: String,
    val colorB: String,
    val decorations: String,
    val weaponName: String,
    val glowColor: String
)

data class CrateSpec(
    val id: String,
    val name: String,
    val cost: Int,
    val colorA: String,
    val colorB: String,
    val glowColor: String,
    val weaponName: String,
    val pattern: String,
    val outfits: List<String>,
    val weapons: List<String>,
    val planes: List<String>
)

data class UpgradeableWeapon(
    val id: String,
    val weaponName: String,
    val glowColor: String
)

data class GunVisualSpec(
    val bodyLen: Float,
    val handguardLen: Float,
    val barrelLen: Float,
    val magType: String?,   // "s", "c", "x", "d", "h", "p", null
    val stockType: String?, // "f", "s", "b", "n", null
    val scopeType: String?, // "i", "r", "s", "h", null
    val bipod: Boolean = false,
    val wood: Boolean = false,
    val thickBarrel: Boolean = false,
    val suppressed: Boolean = false,
    val doubleBarrel: Boolean = false,
    val revolver: Boolean = false
)

object GameCatalog {
    const val MAP_SIZE = 300f
    const val SUIT_OPEN_COST = 600
    val SUIT_TOKEN_PRICES = listOf(30, 80, 200, 600)
    val RARITY_NAMES = listOf("عادي", "نادر", "أسطوري", "خرافي")
    val RARITY_COLORS = listOf("#AAAAAA", "#44AAFF", "#AA44FF", "#FFCC22")
    val SHOP_PRICES = listOf(300, 800, 2000, 6000)

    val DIFFICULTY_NAMES = listOf("سهل 🙂", "متوسط 😎", "صعب 💀")
    val DIFFICULTY_BOT_COUNTS = listOf(19, 29, 39)
    val PERK_NAMES = listOf("⚡ سرعة +12%", "🛡️ دروع -20% ضرر")

    val DECORATION_EMOJIS = mapOf(
        "cape" to "🦸",
        "wings" to "🪽",
        "horns" to "😈",
        "crown" to "👑",
        "visor" to "🥽",
        "pack" to "🎒",
        "glow" to "✨",
        "antenna" to "📡",
        "hat" to "🧢",
        "stripe" to "〰️"
    )

    val WEAPONS: List<WeaponSpec> = listOf(
        WeaponSpec(0, "مسدس", 14f, 60f, 0.35f, 0.02f, "#dddddd"),
        WeaponSpec(1, "رشاش", 8f, 50f, 0.1f, 0.05f, "#66ccff"),
        WeaponSpec(2, "بندقية", 22f, 90f, 0.24f, 0.01f, "#ffcc44"),
        WeaponSpec(3, "شوتجن", 9f, 35f, 0.8f, 0.08f, "#ff6644", pellets = 6),
        WeaponSpec(4, "سنايبر", 60f, 160f, 1.1f, 0.002f, "#cc66ff", zoom = true),
        WeaponSpec(5, "M4", 18f, 80f, 0.11f, 0.025f, "#7ec8e3"),
        WeaponSpec(6, "AKM", 24f, 75f, 0.14f, 0.04f, "#c98a4b"),
        WeaponSpec(7, "Bizon", 10f, 45f, 0.07f, 0.06f, "#d6d68a"),
        WeaponSpec(8, "Kar98", 90f, 180f, 1.6f, 0.001f, "#8a6a3a", zoom = true),
        WeaponSpec(9, "SCAR-L", 20f, 80f, 0.1f, 0.03f, "#99aabb"),
        WeaponSpec(10, "Groza", 26f, 70f, 0.09f, 0.04f, "#aa8888"),
        WeaponSpec(11, "UMP45", 12f, 50f, 0.09f, 0.05f, "#bbbb99"),
        WeaponSpec(12, "Vector", 9f, 42f, 0.05f, 0.06f, "#88bbdd"),
        WeaponSpec(13, "S12K", 10f, 38f, 0.45f, 0.09f, "#dd8855", pellets = 6),
        WeaponSpec(14, "AWM", 120f, 220f, 2.0f, 0.0005f, "#668866", zoom = true),
        WeaponSpec(15, "Mini14", 32f, 120f, 0.4f, 0.008f, "#aa9966"),
        WeaponSpec(16, "M249", 16f, 90f, 0.08f, 0.05f, "#778899"),
        WeaponSpec(17, "MP5", 11f, 48f, 0.08f, 0.045f, "#cccc88"),
        WeaponSpec(18, "M416", 19f, 82f, 0.09f, 0.022f, "#88aadd"),
        WeaponSpec(19, "QBZ", 18f, 78f, 0.1f, 0.026f, "#ddaa88"),
        WeaponSpec(20, "AUG", 19f, 84f, 0.09f, 0.02f, "#aadd88"),
        WeaponSpec(21, "G36C", 18f, 78f, 0.1f, 0.03f, "#88ddaa"),
        WeaponSpec(22, "Beryl M762", 25f, 76f, 0.11f, 0.045f, "#dd8888"),
        WeaponSpec(23, "FAMAS", 17f, 78f, 0.07f, 0.03f, "#8888dd"),
        WeaponSpec(24, "Tommy Gun", 13f, 46f, 0.1f, 0.055f, "#aa8855"),
        WeaponSpec(25, "P90", 9f, 44f, 0.05f, 0.06f, "#5588aa"),
        WeaponSpec(26, "SKS", 34f, 125f, 0.38f, 0.008f, "#996655"),
        WeaponSpec(27, "SLR", 36f, 130f, 0.42f, 0.007f, "#777799"),
        WeaponSpec(28, "Mk14", 30f, 135f, 0.15f, 0.012f, "#669977"),
        WeaponSpec(29, "VSS", 22f, 95f, 0.12f, 0.01f, "#99aa99"),
        WeaponSpec(30, "M24", 100f, 200f, 1.7f, 0.0008f, "#557755", zoom = true),
        WeaponSpec(31, "Win94", 60f, 150f, 0.9f, 0.004f, "#aa7744", zoom = true),
        WeaponSpec(32, "DBS", 11f, 38f, 0.9f, 0.09f, "#cc6644", pellets = 6),
        WeaponSpec(33, "M1014", 9f, 36f, 0.4f, 0.1f, "#bb7755", pellets = 6),
        WeaponSpec(34, "DP-28", 18f, 95f, 0.12f, 0.04f, "#889977"),
        WeaponSpec(35, "MG3", 14f, 100f, 0.05f, 0.06f, "#667788"),
        WeaponSpec(36, "P18C", 12f, 55f, 0.12f, 0.025f, "#eeeeee"),
        WeaponSpec(37, "Desert Eagle", 30f, 60f, 0.55f, 0.015f, "#ffdd66"),
        WeaponSpec(38, "R1895", 35f, 60f, 0.7f, 0.01f, "#ccaa77"),
        WeaponSpec(39, "Skorpion", 8f, 40f, 0.06f, 0.06f, "#bbbbbb"),
        WeaponSpec(40, "Mk47 Mutant", 27f, 85f, 0.16f, 0.03f, "#88aa99"),
        WeaponSpec(41, "M16A4", 19f, 90f, 0.14f, 0.012f, "#9999aa"),
        WeaponSpec(42, "QBU", 34f, 130f, 0.4f, 0.007f, "#aa9988"),
        WeaponSpec(43, "Mosin Nagant", 95f, 190f, 1.7f, 0.001f, "#886655", zoom = true),
        WeaponSpec(44, "Micro UZI", 7f, 38f, 0.04f, 0.07f, "#bbbbcc"),
        WeaponSpec(45, "Sawed-off", 14f, 25f, 0.6f, 0.12f, "#aa7755", pellets = 6),
        WeaponSpec(46, "Mk12", 33f, 140f, 0.3f, 0.006f, "#778899"),
        WeaponSpec(47, "K2", 19f, 80f, 0.1f, 0.026f, "#99aa88"),
        WeaponSpec(48, "ACE32", 25f, 78f, 0.11f, 0.04f, "#aa8899"),
        WeaponSpec(49, "RPG-7 🚀", 165f, 135f, 2.2f, 0.004f, "#ff5522"),
        WeaponSpec(50, "القوس الصامت 🏹", 85f, 115f, 1.05f, 0.002f, "#44ddaa", zoom = true),
        WeaponSpec(51, "مسدس الإشارة 🎆", 15f, 120f, 2.5f, 0.005f, "#ff3366"),
        WeaponSpec(52, "MGL-140 💣", 125f, 95f, 1.35f, 0.015f, "#ffaa22")
    )

    val WEAPON_CATEGORIES: List<WeaponCategory> = listOf(
        WeaponCategory("🔫 مسدسات", listOf(0, 36, 37, 38)),
        WeaponCategory("🔫 بنادق هجومية", listOf(2, 5, 6, 9, 10, 18, 19, 20, 21, 22, 23, 40, 41, 47, 48)),
        WeaponCategory("💨 رشاشات SMG", listOf(1, 7, 11, 12, 17, 24, 25, 39, 44)),
        WeaponCategory("💥 شوتجن", listOf(3, 13, 32, 33, 45)),
        WeaponCategory("🎯 قناصة ودقيقة", listOf(4, 8, 14, 15, 26, 27, 28, 29, 30, 31, 42, 43, 46)),
        WeaponCategory("⚙️ رشاشات ثقيلة", listOf(16, 34, 35))
    )

    val GAME_MODES: List<Pair<String, String>> = listOf(
        "classic" to "🪂 باتل رويال (Classic)",
        "arena" to "⚔️ مستودع 4v4 (TDM)",
        "zombie" to "🧟 ليل الزومبي (Waves)",
        "sniper" to "🎯 حرب القناصات",
        "payload" to "🚀 أسلحة ثقيلة RPG",
        "training" to "🎪 ساحة التدريب"
    )

    val SQUAD_NAMES: List<String> = listOf("👤 سولو (فردي)", "👥 ثنائي (Duo + حليف)", "🛡️ سكواد (4 ضد الكل)")

    val EMOTE_NAMES: List<String> = listOf(
        "🫡 تحية عسكرية",
        "🕺 رقصة النصر",
        "💪 استعراض القوة",
        "👑 تاج القائد"
    )

    val MAPS: List<MapConfig> = listOf(
        MapConfig(0, "🌲 غابة", "#4a7035", "#9ec9e8", "#1f5a23", "#4a3320", "#777777", "#3f7a2a", 75f, 125f),
        MapConfig(1, "🏜️ صحراء", "#c9a55c", "#e8cf9e", "#6b8a2a", "#8a6a3a", "#a0724a", "#b99a4a", 40f, 55f),
        MapConfig(2, "❄️ ثلج", "#dce8f0", "#c4d6e6", "#2d6e52", "#5a4030", "#8fa0b0", "#c8d8e0", 190f, 210f)
    )

    val MAP_PLACES: List<MapPlace> = listOf(
        MapPlace("المصنع", 60f, 60f),
        MapPlace("الميناء", 240f, 50f),
        MapPlace("القرية", 150f, 150f),
        MapPlace("المدرسة", 70f, 230f),
        MapPlace("المخبأ", 240f, 240f),
        MapPlace("المستودع", 150f, 60f),
        MapPlace("الجبل", 40f, 150f),
        MapPlace("المزرعة", 150f, 250f)
    )

    val SUIT_SETS: List<SuitSet> = listOf(
        SuitSet("y", "بدلة Y", "#7a2fd0", "#2fe0d0", "wings,glow", "Y-M4", "#b04fff"),
        SuitSet("h", "بدلة Honor", "#c9a227", "#1a1a1a", "crown,cape", "Honor-AKM", "#ffd24a"),
        SuitSet("g", "بدلة Gult", "#1fa05a", "#0b2a1a", "horns,visor", "Gult-Bizon", "#3dff8a"),
        SuitSet("v", "بدلة Venom", "#2fd02f", "#102010", "horns,glow", "Venom-Vector", "#6dff2f"),
        SuitSet("n", "بدلة Nova", "#ff2fb0", "#2fe0ff", "antenna,glow", "Nova-P90", "#ff5fd0"),
        SuitSet("t", "بدلة Titan", "#8a8f99", "#222831", "pack,visor", "Titan-M249", "#c0c8d8"),
        SuitSet("f", "بدلة Frost", "#9ad8ff", "#ffffff", "cape,crown", "Frost-AWM", "#aef0ff"),
        SuitSet("p", "بدلة Phoenix", "#ff5a1f", "#ffd24a", "wings,cape", "Phoenix-SCAR", "#ff7a2f"),
        SuitSet("r", "بدلة Raven", "#2a2a3a", "#7a2fd0", "wings,visor", "Raven-SLR", "#9a6aff"),
        SuitSet("z", "بدلة Zenith", "#2f7aff", "#e8f3ff", "crown,glow", "Zenith-Mk14", "#6aa8ff"),
        SuitSet("q", "بدلة Quartz", "#ff9ad0", "#ffffff", "horns,cape", "Quartz-UMP", "#ffb0e0"),
        SuitSet("x", "بدلة الشبح السيبيري", "#142436", "#00e5ff", "visor,glow", "Ghost-AWM", "#33f0ff"),
        SuitSet("e", "بدلة صقر الصحراء", "#8c6239", "#ffd166", "cape,pack", "Falcon-Kar98", "#ffb703"),
        SuitSet("k", "بدلة بركان الجحيم", "#3d0814", "#ff4d00", "horns,glow", "Inferno-Groza", "#ff5400"),
        SuitSet("m", "بدلة الساموراي الحديدي", "#2b2d42", "#ef233c", "visor,wings", "Ronin-M416", "#ff2a54"),
        SuitSet("b", "بدلة صاعقة النيازك", "#1b1464", "#a55eea", "antenna,cape", "Volt-Vector", "#c56cf0"),
        SuitSet("d", "بدلة التنين السماوي", "#003973", "#e5e5be", "wings,crown", "Cyber-Dragon M416", "#33f0ff"),
        SuitSet("s", "بدلة سراب الصحراء", "#785a28", "#f4d35e", "cape,visor", "Mirage-AWM", "#ffe066"),
        SuitSet("w", "بدلة الذئب القطبي", "#1b263b", "#a8dadc", "horns,pack", "Arctic-AKM", "#80ffea"),
        SuitSet("o", "بدلة أوريون الكونية", "#311042", "#ff9e00", "antenna,glow", "Orion-SCAR", "#ffaa33")
    )

    val CRATES: List<CrateSpec> = listOf(
        CrateSpec(
            id = "k1", name = "📦 الصندوق الكلاسيكي", cost = 200,
            colorA = "#8a6a3a", colorB = "#3a2a1a", glowColor = "#c9a36a",
            weaponName = "AKM الكلاسيكي", pattern = "ornate",
            outfits = listOf("c1", "c6", "c2", "c9"),
            weapons = listOf("w5", "w6", "w1"),
            planes = listOf("a1")
        ),
        CrateSpec(
            id = "k2", name = "🏆 الصندوق الذهبي", cost = 600,
            colorA = "#e8b923", colorB = "#4a3300", glowColor = "#ffd24a",
            weaponName = "M416 الذهبي", pattern = "ornate",
            outfits = listOf("c2", "c3", "c10", "c5"),
            weapons = listOf("w2", "wc", "w3"),
            planes = listOf("a1", "a6")
        ),
        CrateSpec(
            id = "k3", name = "💎 الصندوق الماسي", cost = 1500,
            colorA = "#6fd0ff", colorB = "#0a2a4a", glowColor = "#aef0ff",
            weaponName = "AWM الماسي", pattern = "ice",
            outfits = listOf("c4", "c11", "c12", "c8"),
            weapons = listOf("we", "wb", "w9"),
            planes = listOf("a9", "a3")
        ),
        CrateSpec(
            id = "k4", name = "🔥 الصندوق الأسطوري", cost = 3000,
            colorA = "#ff5a1f", colorB = "#220000", glowColor = "#ff9a4f",
            weaponName = "سلاح الأسطورة", pattern = "flame",
            outfits = listOf("c12", "c5", "c4", "c10"),
            weapons = listOf("wb", "wc", "we"),
            planes = listOf("a6", "a2")
        ),
        CrateSpec(
            id = "k5", name = "☠️ صندوق الكوابيس", cost = 1800,
            colorA = "#2b0c18", colorB = "#12060a", glowColor = "#ff3b6b",
            weaponName = "Nightmare-Beryl", pattern = "flame",
            outfits = listOf("c13", "c16", "c9", "c12"),
            weapons = listOf("wb", "w2", "w4"),
            planes = listOf("a7", "a2")
        ),
        CrateSpec(
            id = "k6", name = "⚡ صندوق الصاعقة", cost = 2400,
            colorA = "#0d2b44", colorB = "#081422", glowColor = "#70e8ff",
            weaponName = "Storm-Mk14", pattern = "stripes",
            outfits = listOf("c14", "c15", "c11", "c4"),
            weapons = listOf("w8", "wa", "w9"),
            planes = listOf("a3", "a9")
        ),
        CrateSpec(
            id = "k7", name = "🦅 صندوق القناص الملكي", cost = 3500,
            colorA = "#143828", colorB = "#071810", glowColor = "#50ff99",
            weaponName = "Viper-M24", pattern = "scales",
            outfits = listOf("c13", "c14", "c15", "c16"),
            weapons = listOf("wc", "we", "w3"),
            planes = listOf("a6", "a1")
        ),
        CrateSpec(
            id = "k8", name = "🦂 صندوق عقرب الصحراء", cost = 1200,
            colorA = "#b87424", colorB = "#301b08", glowColor = "#ffbe44",
            weaponName = "Scorpion-SCAR", pattern = "scales",
            outfits = listOf("c2", "c14", "c13", "c5"),
            weapons = listOf("wc", "w3", "w1"),
            planes = listOf("a1", "a5")
        ),
        CrateSpec(
            id = "k9", name = "🐉 صندوق التنين الأخضر", cost = 2200,
            colorA = "#107a44", colorB = "#051f12", glowColor = "#3eff9a",
            weaponName = "Dragon-AKM", pattern = "scales",
            outfits = listOf("c10", "c1", "c14", "c15"),
            weapons = listOf("w6", "w8", "wb"),
            planes = listOf("a6", "a5")
        ),
        CrateSpec(
            id = "k10", name = "❄️ صندوق العاصفة القطبية", cost = 2600,
            colorA = "#4896c8", colorB = "#0c2036", glowColor = "#b8f2ff",
            weaponName = "Blizzard-M416", pattern = "ice",
            outfits = listOf("c8", "c4", "c15", "c11"),
            weapons = listOf("we", "w7", "w9"),
            planes = listOf("a4", "a9")
        ),
        CrateSpec(
            id = "k11", name = "⚡ صندوق النبض الكهرومغناطيسي", cost = 2800,
            colorA = "#7218c8", colorB = "#14082c", glowColor = "#ff40e5",
            weaponName = "EMP-Vector", pattern = "stripes",
            outfits = listOf("c11", "c16", "c4", "c3"),
            weapons = listOf("wa", "w4", "w8"),
            planes = listOf("a3", "a8")
        ),
        CrateSpec(
            id = "k12", name = "👑 صندوق الإمبراطور الأبدي", cost = 4200,
            colorA = "#c9981a", colorB = "#1c1406", glowColor = "#ffe875",
            weaponName = "Emperor-AWM", pattern = "ornate",
            outfits = listOf("c5", "c12", "c16", "c10"),
            weapons = listOf("wc", "we", "wb"),
            planes = listOf("a1", "a6")
        ),
        CrateSpec(
            id = "k13", name = "🌋 صندوق الحمم البركانية", cost = 2000,
            colorA = "#8a1f0c", colorB = "#1c0805", glowColor = "#ff6a2b",
            weaponName = "Obsidian-Groza", pattern = "flame",
            outfits = listOf("c9", "c12", "c13", "c16"),
            weapons = listOf("w2", "wb", "w5"),
            planes = listOf("a2", "a7")
        ),
        CrateSpec(
            id = "k14", name = "🌌 صندوق السديم المجري", cost = 2900,
            colorA = "#34146b", colorB = "#09061a", glowColor = "#9e77ff",
            weaponName = "Nebula-Mk14", pattern = "stripes",
            outfits = listOf("c4", "c11", "c15", "c16"),
            weapons = listOf("wa", "wd", "w4"),
            planes = listOf("a3", "a9")
        ),
        CrateSpec(
            id = "k15", name = "🌊 صندوق أعماق المحيط", cost = 1650,
            colorA = "#0b5470", colorB = "#041824", glowColor = "#42e8ff",
            weaponName = "Abyss-P90", pattern = "ice",
            outfits = listOf("c8", "c1", "c14", "c13"),
            weapons = listOf("w1", "w7", "w8"),
            planes = listOf("a4", "a9")
        ),
        CrateSpec(
            id = "k16", name = "🩸 صندوق الفارس القرمزي", cost = 3200,
            colorA = "#7a0e22", colorB = "#1c050a", glowColor = "#ff3b6b",
            weaponName = "Crimson-Beryl", pattern = "ornate",
            outfits = listOf("c12", "c9", "c3", "c5"),
            weapons = listOf("wb", "wc", "w5"),
            planes = listOf("a2", "a1")
        ),
        CrateSpec(
            id = "k17", name = "☣️ صندوق الخطر البيولوجي", cost = 2500,
            colorA = "#236b19", colorB = "#091807", glowColor = "#7dff40",
            weaponName = "Biohazard-M24", pattern = "camo",
            outfits = listOf("c1", "c6", "c10", "c14"),
            weapons = listOf("w6", "wf", "we"),
            planes = listOf("a5", "a6")
        ),
        CrateSpec(
            id = "k18", name = "🦁 صندوق فجر الملوك", cost = 4500,
            colorA = "#d48814", colorB = "#221204", glowColor = "#ffe266",
            weaponName = "Apex-MG3", pattern = "ornate",
            outfits = listOf("c5", "c10", "c15", "c16"),
            weapons = listOf("wc", "we", "w9"),
            planes = listOf("a1", "a6")
        )
    )

    private val SET_PATTERNS = mapOf(
        "y" to "scales", "h" to "ornate", "g" to "camo", "v" to "spots",
        "n" to "spots", "t" to "camo", "f" to "ice", "p" to "flame",
        "r" to "camo", "z" to "stripes", "q" to "ornate",
        "x" to "ice", "e" to "camo", "k" to "flame", "m" to "scales", "b" to "stripes",
        "d" to "scales", "s" to "ornate", "w" to "ice", "o" to "stripes"
    )

    val SKINS: List<SkinItem> = buildList {
        val baseSkins = listOf(
            SkinItem("c0", SkinType.CHARACTER, "جندي", 0, "#3b6ea5", "#2a4a70"),
            SkinItem("c1", SkinType.CHARACTER, "قناص الغابة", 0, "#4a6b2a", "#33481c", decorations = "pack"),
            SkinItem("c2", SkinType.CHARACTER, "ابن الصحراء", 1, "#b08850", "#7d5f33", decorations = "cape"),
            SkinItem("c3", SkinType.CHARACTER, "نينجا", 1, "#222222", "#dd2222", decorations = "visor"),
            SkinItem("c4", SkinType.CHARACTER, "فضائي", 2, "#7a2fd0", "#2fe0d0", decorations = "antenna"),
            SkinItem("c5", SkinType.CHARACTER, "الملك الذهبي", 3, "#e8b923", "#fff3a0", decorations = "crown"),
            SkinItem("w0", SkinType.WEAPON, "كلاسيك", 0, null),
            SkinItem("w1", SkinType.WEAPON, "أزرق نيون", 1, "#22aaff", decorations = "glow"),
            SkinItem("w4", SkinType.WEAPON, "بنفسجي", 1, "#cc44ff", decorations = "stripe"),
            SkinItem("w2", SkinType.WEAPON, "ناري", 2, "#ff6622", decorations = "glow,stripe"),
            SkinItem("w3", SkinType.WEAPON, "ذهبي", 3, "#ffcc22", decorations = "glow"),
            SkinItem("c6", SkinType.CHARACTER, "كوماندو", 0, "#556b2f", "#2f3b1a", decorations = "pack"),
            SkinItem("c7", SkinType.CHARACTER, "شرطي", 0, "#2a3f7a", "#111111", decorations = "hat"),
            SkinItem("c8", SkinType.CHARACTER, "ثلجي", 1, "#e8f3f8", "#7fb0d0", decorations = "horns"),
            SkinItem("c9", SkinType.CHARACTER, "الدم", 1, "#8a1c1c", "#2a0a0a", decorations = "horns"),
            SkinItem("c10", SkinType.CHARACTER, "تنين", 2, "#1fa05a", "#e0a020", decorations = "wings"),
            SkinItem("c11", SkinType.CHARACTER, "نيون", 2, "#ff2fb0", "#2fe0ff", decorations = "glow"),
            SkinItem("c12", SkinType.CHARACTER, "فارس الظلام", 3, "#111111", "#a020f0", decorations = "cape,glow"),
            SkinItem("c13", SkinType.CHARACTER, "مقاتل الشوارع Denim", 1, "#d8dce0", "#3a5a84", decorations = "visor"),
            SkinItem("c14", SkinType.CHARACTER, "حارس الغابة Jacket", 2, "#354b41", "#3a5c86", decorations = "pack"),
            SkinItem("c15", SkinType.CHARACTER, "كشاف الفلانيل Plaid", 2, "#464a42", "#5c5446", decorations = "hat"),
            SkinItem("c16", SkinType.CHARACTER, "ظل الهودي Shadow", 3, "#25282c", "#504e44", decorations = "visor,glow"),
            SkinItem("w5", SkinType.WEAPON, "أحمر", 0, "#dd3333", decorations = "stripe"),
            SkinItem("w6", SkinType.WEAPON, "أخضر", 0, "#33cc55", decorations = "stripe"),
            SkinItem("w7", SkinType.WEAPON, "ثلجي", 1, "#aaddff", decorations = "stripe"),
            SkinItem("w8", SkinType.WEAPON, "سماوي ملكي", 2, "#00ffd5", decorations = "glow"),
            SkinItem("w9", SkinType.WEAPON, "ماسي", 3, "#e0f4ff", decorations = "glow,stripe")
        )
        addAll(baseSkins)

        SUIT_SETS.forEach { s ->
            add(SkinItem("${s.id}c", SkinType.CHARACTER, s.name, 3, s.colorA, s.colorB, decorations = s.decorations, setId = s.id))
            add(SkinItem("${s.id}m", SkinType.CHARACTER, "${s.name} - قناع", 1, s.colorB, s.colorA, decorations = "visor", setId = s.id))
            add(SkinItem("${s.id}w", SkinType.WEAPON, s.weaponName, 3, s.glowColor, decorations = "glow,stripe", setId = s.id))
            add(SkinItem("${s.id}p", SkinType.WEAPON, "${s.weaponName} - باينت", 1, s.colorA, decorations = "stripe", setId = s.id))
            add(SkinItem("${s.id}g", SkinType.GRENADE, "${s.name} - قنبلة", 2, s.glowColor, decorations = "glow", setId = s.id))
        }

        val planes = listOf(
            Triple("a0", "كلاسيك", Triple("#cccccc", "#bbbbbb", 0)),
            Triple("a1", "ذهبية", Triple("#ffcc22", "#e0a000", 3)),
            Triple("a2", "نارية", Triple("#ff4422", "#222222", 2)),
            Triple("a3", "نيون", Triple("#22ddff", "#7a2fd0", 2)),
            Triple("a4", "ثلجية", Triple("#eaf6ff", "#99aadd", 1)),
            Triple("a5", "غابة", Triple("#4a6b2a", "#33481c", 1)),
            Triple("a6", "تنين", Triple("#1fa05a", "#e0a020", 3)),
            Triple("a7", "شبح", Triple("#222222", "#555555", 2)),
            Triple("a8", "وردية", Triple("#ff9ad0", "#ffffff", 1)),
            Triple("a9", "كريستال", Triple("#aef0ff", "#5aa0d0", 3))
        )
        planes.forEach { (id, label, meta) ->
            add(SkinItem(id, SkinType.PLANE, "طيارة $label", meta.third, meta.first, meta.second))
        }
        SUIT_SETS.forEach { s ->
            add(SkinItem("${s.id}a", SkinType.PLANE, "${s.name} - طيارة", 2, s.colorA, s.colorB, setId = s.id))
        }

        add(SkinItem("wa", SkinType.WEAPON, "باندا سايبر", 2, "#ffc0e0", "#ffffff", "#22ddff", decorations = "glow", pattern = "spots"))
        add(SkinItem("wb", SkinType.WEAPON, "شفق قرمزي", 3, "#1a1a1a", "#cc1122", "#ff3344", decorations = "glow", pattern = "flame"))
        add(SkinItem("wc", SkinType.WEAPON, "التنين الذهبي", 3, "#d4a017", "#7a4a00", "#fff1a0", decorations = "glow", pattern = "ornate"))
        add(SkinItem("wd", SkinType.WEAPON, "المومياء", 2, "#7a2fd0", "#e8b923", "#cfa0ff", pattern = "ornate"))
        add(SkinItem("we", SkinType.WEAPON, "نهر الجليد", 3, "#bfe8ff", "#5aa0d0", "#ffffff", decorations = "glow", pattern = "ice"))
        add(SkinItem("wf", SkinType.WEAPON, "راستا", 1, "#e02020", "#20a040", "#ffd020", pattern = "stripes"))

        CRATES.forEach { c ->
            add(SkinItem("${c.id}w", SkinType.WEAPON, c.weaponName, 3, c.glowColor, c.colorB, c.colorA, decorations = "glow", pattern = c.pattern, setId = c.id))
        }
    }.map { k ->
        if (k.type == SkinType.WEAPON && k.colorA != null && k.pattern == null) {
            val st = SUIT_SETS.firstOrNull { it.id == k.setId }
            if (st != null) {
                k.copy(
                    pattern = if (k.id.getOrNull(1) == 'p') "stripes" else SET_PATTERNS[st.id],
                    colorB = st.colorB,
                    colorC = st.colorA
                )
            } else {
                k.copy(pattern = "gradient", colorB = "#222222", colorC = "#ffffff")
            }
        } else k
    }

    val UPGRADEABLE_WEAPONS: List<UpgradeableWeapon> =
        SUIT_SETS.map { UpgradeableWeapon(it.id, it.weaponName, it.glowColor) } +
            CRATES.map { UpgradeableWeapon(it.id, it.weaponName, it.glowColor) }

    fun findSkin(id: String): SkinItem? = SKINS.firstOrNull { it.id == id }

    fun crateItems(crate: CrateSpec): List<SkinItem> =
        (crate.outfits + crate.wpsOrWeapons() + crate.planes + "${crate.id}w").mapNotNull(::findSkin)

    private fun CrateSpec.wpsOrWeapons() = weapons

    fun suitItems(suitId: String): List<SkinItem> = SKINS.filter { it.setId == suitId }

    fun upgradeLevelFor(equippedWeaponSkinId: String, upgrades: Map<String, Int>): Int {
        val s = findSkin(equippedWeaponSkinId) ?: return 0
        val setId = s.setId ?: return 0
        return upgrades[setId] ?: 0
    }

    fun upgradeDamageMultiplier(equippedWeaponSkinId: String, upgrades: Map<String, Int>): Float =
        1f + 0.1f * upgradeLevelFor(equippedWeaponSkinId, upgrades)

    fun upgradeReloadMultiplier(equippedWeaponSkinId: String, upgrades: Map<String, Int>): Float {
        val lvl = upgradeLevelFor(equippedWeaponSkinId, upgrades)
        return when {
            lvl >= 5 -> 0.78f
            lvl >= 3 -> 0.86f
            else -> 1f
        }
    }

    fun upgradeRecoilMultiplier(equippedWeaponSkinId: String, upgrades: Map<String, Int>): Float {
        val lvl = upgradeLevelFor(equippedWeaponSkinId, upgrades)
        return (1f - 0.08f * lvl).coerceIn(0.6f, 1f)
    }

    fun gunType(weaponId: Int): String = when (weaponId) {
        0, 36, 37, 38, 51 -> "p"
        1, 7, 11, 12, 17, 24, 25, 39, 44 -> "s"
        3, 13, 32, 33, 45, 52 -> "g"
        4, 8, 14, 30, 31, 43, 50 -> "n"
        15, 26, 27, 28, 29, 42, 46 -> "d"
        16, 34, 35, 49 -> "l"
        else -> "a"
    }

    fun gunVisualSpec(weaponId: Int): GunVisualSpec {
        val base = when (gunType(weaponId)) {
            "p" -> GunVisualSpec(0.35f, 0f, 0.08f, null, "n", "i")
            "s" -> GunVisualSpec(0.45f, 0.15f, 0.10f, "s", "s", "r")
            "a" -> GunVisualSpec(0.55f, 0.30f, 0.15f, "s", "f", "r")
            "g" -> GunVisualSpec(0.50f, 0.35f, 0.30f, "x", "f", "i")
            "n" -> GunVisualSpec(0.60f, 0.20f, 0.70f, null, "f", "s", bipod = true)
            "d" -> GunVisualSpec(0.55f, 0.25f, 0.40f, "s", "f", "s")
            "l" -> GunVisualSpec(0.60f, 0.25f, 0.50f, "x", "f", "i", bipod = true)
            else -> GunVisualSpec(0.55f, 0.30f, 0.15f, "s", "f", "r")
        }
        return when (weaponId) {
            6 -> base.copy(magType = "c", wood = true, scopeType = "i")
            5, 18, 40, 47 -> base.copy(stockType = "s")
            41 -> base.copy(scopeType = "h", barrelLen = 0.30f)
            9, 11 -> base.copy(stockType = "s")
            10 -> base.copy(stockType = "b", scopeType = "r", handguardLen = 0.15f)
            20 -> base.copy(stockType = "b", scopeType = "s", handguardLen = 0.10f)
            19 -> base.copy(stockType = "b", handguardLen = 0.15f)
            21 -> base.copy(scopeType = "h", magType = "x", handguardLen = 0.20f)
            22, 48 -> base.copy(magType = "c", stockType = "s")
            23 -> base.copy(stockType = "b", scopeType = "h", handguardLen = 0.10f)
            34 -> base.copy(magType = "p", wood = true)
            35 -> base.copy(magType = "x", bipod = true)
            28, 15 -> base.copy(wood = true, magType = "s")
            27 -> base.copy(wood = true)
            26 -> base.copy(wood = true, magType = null, scopeType = "i")
            29 -> base.copy(suppressed = true, stockType = "s", magType = "s")
            14 -> base.copy(thickBarrel = true, barrelLen = 0.90f)
            8, 43 -> base.copy(wood = true, scopeType = "i", magType = null, barrelLen = 0.80f)
            30 -> base.copy(wood = true, barrelLen = 0.85f)
            31 -> base.copy(wood = true, magType = null, barrelLen = 0.50f)
            7 -> base.copy(magType = "h", stockType = "s")
            12 -> base.copy(stockType = "n", handguardLen = 0.10f)
            17 -> base.copy(magType = "c", wood = true)
            24 -> base.copy(magType = "d", wood = true, stockType = "f")
            25 -> base.copy(stockType = "b", magType = "s", handguardLen = 0.05f)
            44 -> base.copy(stockType = "n", handguardLen = 0f)
            3, 32 -> base.copy(wood = true, magType = null)
            13 -> base.copy(magType = "x", stockType = "s")
            45 -> base.copy(doubleBarrel = true, stockType = "f", wood = true, magType = null, barrelLen = 0.25f)
            37 -> base.copy(bodyLen = 0.45f)
            38 -> base.copy(revolver = true, magType = null)
            42 -> base.copy(stockType = "b", handguardLen = 0.20f)
            46 -> base.copy(stockType = "s")
            49 -> GunVisualSpec(0.76f, 0.32f, 0.72f, null, "n", "i", wood = true, thickBarrel = true)
            50 -> GunVisualSpec(0.54f, 0.28f, 0.36f, null, "f", "r", wood = true)
            51 -> GunVisualSpec(0.32f, 0f, 0.14f, null, "n", "i", thickBarrel = true)
            52 -> GunVisualSpec(0.46f, 0.22f, 0.24f, "d", "s", "r", thickBarrel = true)
            else -> base
        }
    }

    fun parseColorInt(hex: String?, fallback: Int = AndroidColor.WHITE): Int {
        if (hex.isNullOrBlank()) return fallback
        val normalized = when {
            hex.startsWith("#") && hex.length == 4 ->
                "#${hex[1]}${hex[1]}${hex[2]}${hex[2]}${hex[3]}${hex[3]}"
            else -> hex
        }
        return try {
            AndroidColor.parseColor(normalized)
        } catch (_: Exception) {
            fallback
        }
    }
}
