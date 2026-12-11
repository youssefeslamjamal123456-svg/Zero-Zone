package com.example.game

import com.example.data.PlayerProfile
import kotlin.math.max

enum class PassKind(
    val code: String,
    val tabLabel: String,
    val title: String,
    val ptsCode: String,
    val slotCount: Int,
    val colorA: String,
    val colorB: String,
    val accentHex: String
) {
    ROYALE(
        code = "rp",
        tabLabel = "🎖️ رويال باس",
        title = "🎖️ رويال باس — الموسم الأسطوري",
        ptsCode = "RP",
        slotCount = 10,
        colorA = "#3b290a",
        colorB = "#181104",
        accentHex = "#ffb020"
    ),
    BONUS(
        code = "bp",
        tabLabel = "💎 بونص باس",
        title = "💎 بونص باس — مهام وجوائز النخبة",
        ptsCode = "BP",
        slotCount = 6,
        colorA = "#0b354d",
        colorB = "#061924",
        accentHex = "#00e5ff"
    ),
    PRIZE_PATH(
        code = "pp",
        tabLabel = "🛤️ طريق الجائزة",
        title = "🛤️ طريق الجائزة الملكي — مسار الكنوز",
        ptsCode = "PP",
        slotCount = 6,
        colorA = "#4a1712",
        colorB = "#210907",
        accentHex = "#ffd15c"
    ),
    STORM(
        code = "sp",
        tabLabel = "⚡ عاصفة النصر",
        title = "⚡ باس عاصفة النصر — تحديات قتالية متجددة",
        ptsCode = "SP",
        slotCount = 4,
        colorA = "#331354",
        colorB = "#170726",
        accentHex = "#ff6a2b"
    ),
    HUNTER(
        code = "hp",
        tabLabel = "🏹 صياد الظلال",
        title = "🏹 مسار صياد الظلال — مهام الصيد والصمود",
        ptsCode = "HP",
        slotCount = 4,
        colorA = "#0a3026",
        colorB = "#041612",
        accentHex = "#39ff88"
    ),
    LEGEND(
        code = "lp",
        tabLabel = "👑 باس الأسطورة",
        title = "👑 باس الأسطورة — مسار الخالدين",
        ptsCode = "LP",
        slotCount = 4,
        colorA = "#422808",
        colorB = "#1a1002",
        accentHex = "#ffd84d"
    ),
    CYBER(
        code = "cp",
        tabLabel = "🤖 السايبر باس",
        title = "🤖 السايبر باس — بروتوكول النيون",
        ptsCode = "CP",
        slotCount = 4,
        colorA = "#092d46",
        colorB = "#041322",
        accentHex = "#00f0ff"
    ),
    TITAN(
        code = "tp",
        tabLabel = "🛡️ باس العمالقة",
        title = "🛡️ باس العمالقة — اختبار البقاء",
        ptsCode = "TP",
        slotCount = 4,
        colorA = "#381628",
        colorB = "#170811",
        accentHex = "#ff5599"
    )
}

enum class MissionMetric {
    KILLS,
    MATCHES,
    WINS,
    HEADSHOTS,
    DAMAGE,
    ZOMBIES,
    SNIPERS,
    DROPS,
    ZOMBIE_SNIPER,
    BATTLE_XP,
    HEADSHOT_KILLS,
    DROP_WINS
}

data class ActivePassMission(
    val passKind: PassKind,
    val slot: Int,
    val cycle: Int,
    val title: String,
    val subtitle: String,
    val metric: MissionMetric,
    val progress: Long,
    val target: Long,
    val rewardRp: Long,
    val rewardCoins: Long,
    val rewardZzc: Long,
    val rewardMaterials: Long
) {
    val completed: Boolean get() = progress >= target
    val fraction: Float get() = if (target <= 0L) 1f else (progress.toFloat() / target.toFloat()).coerceIn(0f, 1f)
}

data class PassTierReward(
    val passKind: PassKind,
    val tier: Int,
    val title: String,
    val coins: Long,
    val zzc: Long,
    val materials: Long,
    val bonusSkinId: String? = null
)

data class DailyRewardItem(
    val day: Int,
    val label: String,
    val coins: Long,
    val zzc: Long,
    val materials: Long
)

data class LeaderboardEntry(
    val rank: Int,
    val name: String,
    val tierTitle: String,
    val score: Long,
    val kills: Long,
    val wins: Long,
    val isPlayer: Boolean = false
)

object PassMissionEngine {
    const val SLOT_COUNT = 10
    const val RP_PER_TIER = 100L

    val DAILY_REWARDS: List<DailyRewardItem> = listOf(
        DailyRewardItem(1, "🪙 +250 عملة", coins = 250L, zzc = 0L, materials = 0L),
        DailyRewardItem(2, "🔩 +3 خامات تطوير", coins = 120L, zzc = 0L, materials = 3L),
        DailyRewardItem(3, "⚡ +5 ZC ذهبي", coins = 150L, zzc = 5L, materials = 0L),
        DailyRewardItem(4, "🪙 +500 + 🔩 2", coins = 500L, zzc = 0L, materials = 2L),
        DailyRewardItem(5, "⚡ +10 ZC + 🔩 4", coins = 200L, zzc = 10L, materials = 4L),
        DailyRewardItem(6, "🪙 +850 عملة", coins = 850L, zzc = 4L, materials = 2L),
        DailyRewardItem(7, "👑 صندوق أسبوعي +25 ZC", coins = 1200L, zzc = 25L, materials = 6L)
    )

    private data class MissionTemplate(
        val metric: MissionMetric,
        val steps: List<Long>,
        val stepExtra: Long,
        val titles: List<String>,
        val subtitleFmt: (Long) -> String
    )

    private val STORM_TEMPLATES = listOf(
        MissionTemplate(
            MissionMetric.DAMAGE, listOf(450L, 950L, 1700L, 2600L, 3800L), 1200L,
            listOf("⚡ برق الدمار الشامل", "💥 عاصفة النيران", "🔥 زلزال الساحة")
        ) { t -> "ألحق $t ضرر إجمالي بالأعداء" },
        MissionTemplate(
            MissionMetric.HEADSHOTS, listOf(2L, 4L, 6L, 9L, 14L), 5L,
            listOf("🎯 طلقة الرأس الخاطفة", "⚡ قناص العاصفة", "💀 دقة الليزر")
        ) { t -> "سجّل $t إصابات رأس (Headshots)" },
        MissionTemplate(
            MissionMetric.KILLS, listOf(4L, 8L, 13L, 20L, 28L), 9L,
            listOf("⚔️ زحف الإعصار القتالي", "🔥 كاسح الميدان", "☠️ سيد المعركة")
        ) { t -> "اقضِ على $t من الخصوم" },
        MissionTemplate(
            MissionMetric.WINS, listOf(1L, 2L, 3L, 4L), 2L,
            listOf("👑 حسم عاصفة النصر", "🏆 بطل المواجهة", "⚡ تاج الانتصار")
        ) { t -> "حقق الفوز بالمركز الأول $t مرة" },
        MissionTemplate(
            MissionMetric.HEADSHOT_KILLS, listOf(5L, 11L, 18L, 26L, 36L), 10L,
            listOf("🔥 سحق الخصوم بلا رحمة", "⚡ موجة الاشتباك", "💥 إعصار الضربات")
        ) { t -> "اجمع $t نقطة قتل + هيدشوت معاً" },
        MissionTemplate(
            MissionMetric.BATTLE_XP, listOf(120L, 260L, 450L, 700L, 1000L), 320L,
            listOf("⚡ شحنة الميدان القصوى", "🔋 تصعيد القوة", "⭐ مجد المقاتل")
        ) { t -> "اكسب $t نقطة XP من اللعب" },
        MissionTemplate(
            MissionMetric.MATCHES, listOf(1L, 2L, 4L, 6L), 2L,
            listOf("🌪️ صمود وسط العاصفة", "🛡️ مقاتل لا يتوقف", "⚔️ جولة الحسم")
        ) { t -> "أكمل $t مباريات في أي طور" },
        MissionTemplate(
            MissionMetric.DROP_WINS, listOf(2L, 4L, 7L, 10L), 3L,
            listOf("💥 السيطرة على الميدان", "📦 غارة النصر", "⚡ هيمنة كاملة")
        ) { t -> "اجمع $t من الدروبات أو نقاط الفوز" }
    )

    private val HUNTER_TEMPLATES = listOf(
        MissionTemplate(
            MissionMetric.ZOMBIES, listOf(5L, 12L, 20L, 30L, 42L), 12L,
            listOf("🧟 مطاردة قطيع الزومبي", "🩸 تطهير الظلام", "☠️ كابوس الليل")
        ) { t -> "اقضِ على $t من الزومبي" },
        MissionTemplate(
            MissionMetric.SNIPERS, listOf(2L, 5L, 9L, 14L, 20L), 6L,
            listOf("🔭 كمين القناص الصامت", "🦅 عين الصقر", "🎯 رصاصة من بعيد")
        ) { t -> "حقق $t قتلة بأسلحة القنص" },
        MissionTemplate(
            MissionMetric.DROPS, listOf(1L, 2L, 4L, 6L, 9L), 3L,
            listOf("📦 قرصان صناديق السماء", "🪂 مستكشف الدروبات", "🎁 غنيمة المظلة")
        ) { t -> "افتح وانهب $t دروب إمداد جوي" },
        MissionTemplate(
            MissionMetric.ZOMBIE_SNIPER, listOf(4L, 10L, 18L, 26L), 8L,
            listOf("🏹 صياد الأرواح والمناظير", "🌙 ذئب الغابة", "🛡️ حارس البوابة")
        ) { t -> "اقتل $t زومبي أو بسلاح قناص" },
        MissionTemplate(
            MissionMetric.MATCHES, listOf(1L, 3L, 5L, 7L), 2L,
            listOf("🌲 رحلة الصياد المخضرم", "🧭 دورية الاستطلاع", "🏕️ بقاء المحترفين")
        ) { t -> "خض $t معارك كاملة في الميدان" },
        MissionTemplate(
            MissionMetric.DROP_WINS, listOf(2L, 4L, 6L, 9L), 3L,
            listOf("🦅 غنيمة المنتصر الخفي", "💎 مكافأة السيطرة", "🏆 عودة القائد")
        ) { t -> "حقق $t نقاط من الدروبات والانتصارات" },
        MissionTemplate(
            MissionMetric.KILLS, listOf(3L, 7L, 12L, 18L, 25L), 8L,
            listOf("🗡️ اصطياد الفرائس الصامت", "🐺 غريزة الصياد", "🌑 شبح الظلال")
        ) { t -> "اقضِ على $t أعداء بهدوء" },
        MissionTemplate(
            MissionMetric.DAMAGE, listOf(350L, 800L, 1500L, 2400L), 900L,
            listOf("💣 فخ الصياد القاتل", "🔫 استنزاف الخصوم", "🔥 ضربات الظل")
        ) { t -> "سبّب $t ضرر متراكم للأهداف" }
    )

    private val LEGEND_TEMPLATES = listOf(
        MissionTemplate(
            MissionMetric.WINS, listOf(1L, 2L, 3L, 5L), 2L,
            listOf("👑 تاج الأسطورة الذهبي", "🏆 هيمنة القائد", "⚔️ انتصار لا يُقهر")
        ) { t -> "حقق الفوز بالمركز الأول $t مرة" },
        MissionTemplate(
            MissionMetric.HEADSHOTS, listOf(3L, 6L, 10L, 15L), 5L,
            listOf("🎯 رصاصة المجد القاتلة", "👑 تصويب الملوك", "⚡ دقة السوبر ستار")
        ) { t -> "سجّل $t إصابة رأس حاسمة" },
        MissionTemplate(
            MissionMetric.KILLS, listOf(5L, 10L, 18L, 28L), 10L,
            listOf("⚔️ زحف الأبطال الخالدين", "🔥 أسطورة الاشتباك", "💀 قاهر الساحات")
        ) { t -> "اقضِ على $t من المنافسين" },
        MissionTemplate(
            MissionMetric.BATTLE_XP, listOf(150L, 350L, 650L, 1000L), 350L,
            listOf("⭐ سطوع الأسطورة", "🎖️ خبرة الميدان العليا", "👑 صعود القمة")
        ) { t -> "اجمع $t نقطة XP في المعارك" },
        MissionTemplate(
            MissionMetric.DAMAGE, listOf(500L, 1200L, 2200L, 3500L), 1200L,
            listOf("💥 قصف الأسطورة المدمر", "🔥 قوة النار القصوى", "⚡ عاصفة النيران")
        ) { t -> "ألحق $t ضرر إجمالي بالأعداء" }
    )

    private val CYBER_TEMPLATES = listOf(
        MissionTemplate(
            MissionMetric.HEADSHOT_KILLS, listOf(4L, 9L, 16L, 25L), 9L,
            listOf("🤖 استهداف سايبر دقيق", "⚡ خوارزمية القتل", "💠 اختراق الليزر")
        ) { t -> "اجمع $t نقطة قتل + هيدشوت بالنظام" },
        MissionTemplate(
            MissionMetric.SNIPERS, listOf(2L, 5L, 8L, 13L), 5L,
            listOf("🔭 منظار النيون الرقمي", "🤖 قناص السايبر", "🎯 شعاع البلازما")
        ) { t -> "احسم $t قتلى بأسلحة القنص" },
        MissionTemplate(
            MissionMetric.DROPS, listOf(1L, 3L, 5L, 8L), 3L,
            listOf("📡 فك تشفير الدروب الجوي", "⚡ نهب الشحنات السماوية", "📦 إمداد النخبة")
        ) { t -> "افتح $t دروب إمداد جوي" },
        MissionTemplate(
            MissionMetric.MATCHES, listOf(2L, 4L, 6L, 9L), 3L,
            listOf("💾 محاكاة القتال المتواصل", "🤖 صمود السايبرنتك", "⚡ دورة المعركة")
        ) { t -> "أكمل $t مباريات بأي أسلوب" },
        MissionTemplate(
            MissionMetric.DAMAGE, listOf(400L, 1000L, 1900L, 3000L), 1000L,
            listOf("⚡ تفريغ شحنة النيون", "💥 ضغط البلازما", "🔥 حرق الدروع")
        ) { t -> "ألحق $t ضرر في الاشتباكات" }
    )

    private val TITAN_TEMPLATES = listOf(
        MissionTemplate(
            MissionMetric.ZOMBIES, listOf(6L, 14L, 24L, 38L), 12L,
            listOf("🛡️ سحق جحافل الزومبي", "💥 مطرقة العمالقة", "☠️ تطهير الحصار")
        ) { t -> "اسحق $t زومبي في الميدان" },
        MissionTemplate(
            MissionMetric.DROP_WINS, listOf(2L, 4L, 7L, 11L), 3L,
            listOf("🛡️ حصن العمالقة الحديدي", "🏆 سيطرة الجبابرة", "📦 غنائم النصر")
        ) { t -> "اجمع $t نقاط دروبات وانتصارات" },
        MissionTemplate(
            MissionMetric.KILLS, listOf(4L, 9L, 16L, 24L), 8L,
            listOf("⚔️ زلزال العمالقة", "🔥 كاسر الخطوط", "🛡️ صائد الأبطال")
        ) { t -> "اقضِ على $t خصوم في الساحة" },
        MissionTemplate(
            MissionMetric.MATCHES, listOf(1L, 3L, 5L, 8L), 2L,
            listOf("🛡️ اختبار التحمل الأقصى", "⚔️ معركة الجبابرة", "🏔️ بقاء الأقوى")
        ) { t -> "خض $t معارك كاملة حتى النهاية" },
        MissionTemplate(
            MissionMetric.ZOMBIE_SNIPER, listOf(5L, 12L, 20L, 30L), 9L,
            listOf("🎯 حصار العمالقة", "🛡️ حارس البوابة", "⚡ قوة مزدوجة")
        ) { t -> "اقتل $t زومبي أو بطلقات قناصة" }
    )

    fun metricValue(profile: PlayerProfile, metric: MissionMetric): Long = when (metric) {
        MissionMetric.KILLS -> profile.totalKills
        MissionMetric.MATCHES -> profile.totalMatches
        MissionMetric.WINS -> profile.totalWins
        MissionMetric.HEADSHOTS -> profile.careerHeadshots()
        MissionMetric.DAMAGE -> profile.careerDamage()
        MissionMetric.ZOMBIES -> profile.careerZombieKills()
        MissionMetric.SNIPERS -> profile.careerSniperKills()
        MissionMetric.DROPS -> profile.careerDropsLooted()
        MissionMetric.ZOMBIE_SNIPER -> profile.careerZombieKills() + profile.careerSniperKills()
        MissionMetric.BATTLE_XP -> profile.xp
        MissionMetric.HEADSHOT_KILLS -> profile.careerHeadshots() + profile.totalKills
        MissionMetric.DROP_WINS -> profile.careerDropsLooted() + profile.totalWins * 2L
    }

    fun metricFor(passKind: PassKind, slot: Int, cycle: Int): MissionMetric = when (passKind) {
        PassKind.ROYALE -> when (slot) {
            0 -> MissionMetric.KILLS
            1 -> MissionMetric.MATCHES
            2 -> MissionMetric.WINS
            3 -> MissionMetric.HEADSHOTS
            4 -> MissionMetric.DAMAGE
            5 -> MissionMetric.ZOMBIE_SNIPER
            6 -> MissionMetric.DROPS
            7 -> MissionMetric.SNIPERS
            8 -> MissionMetric.ZOMBIES
            else -> MissionMetric.BATTLE_XP
        }
        PassKind.BONUS -> when (slot) {
            0 -> MissionMetric.HEADSHOT_KILLS
            1 -> MissionMetric.DAMAGE
            2 -> MissionMetric.WINS
            3 -> MissionMetric.DROPS
            4 -> MissionMetric.MATCHES
            else -> MissionMetric.BATTLE_XP
        }
        PassKind.PRIZE_PATH -> when (slot) {
            0 -> MissionMetric.DROP_WINS
            1 -> MissionMetric.KILLS
            2 -> MissionMetric.SNIPERS
            3 -> MissionMetric.DAMAGE
            4 -> MissionMetric.HEADSHOTS
            else -> MissionMetric.MATCHES
        }
        PassKind.STORM -> STORM_TEMPLATES[(slot * 3 + cycle) % STORM_TEMPLATES.size].metric
        PassKind.HUNTER -> HUNTER_TEMPLATES[(slot * 3 + cycle + 2) % HUNTER_TEMPLATES.size].metric
        PassKind.LEGEND -> LEGEND_TEMPLATES[(slot * 2 + cycle + 1) % LEGEND_TEMPLATES.size].metric
        PassKind.CYBER -> CYBER_TEMPLATES[(slot * 3 + cycle + 1) % CYBER_TEMPLATES.size].metric
        PassKind.TITAN -> TITAN_TEMPLATES[(slot * 2 + cycle + 3) % TITAN_TEMPLATES.size].metric
    }

    fun missionForSlot(profile: PlayerProfile, slot: Int, passKind: PassKind = PassKind.ROYALE): ActivePassMission {
        val cycle = profile.passMissionCycle(passKind.code, slot)
        val baseline = profile.passMissionBaseline(passKind.code, slot)
        val variant = slot + cycle

        val metric: MissionMetric
        val target: Long
        val title: String
        val subtitle: String

        when (passKind) {
            PassKind.STORM -> {
                val tpl = STORM_TEMPLATES[(slot * 3 + cycle) % STORM_TEMPLATES.size]
                metric = tpl.metric
                target = if (cycle < tpl.steps.size) tpl.steps[cycle] else tpl.steps.last() + (cycle - tpl.steps.size + 1) * tpl.stepExtra
                title = "${tpl.titles[cycle % tpl.titles.size]} (دورة ${cycle + 1})"
                subtitle = tpl.subtitleFmt(target)
            }
            PassKind.HUNTER -> {
                val tpl = HUNTER_TEMPLATES[(slot * 3 + cycle + 2) % HUNTER_TEMPLATES.size]
                metric = tpl.metric
                target = if (cycle < tpl.steps.size) tpl.steps[cycle] else tpl.steps.last() + (cycle - tpl.steps.size + 1) * tpl.stepExtra
                title = "${tpl.titles[cycle % tpl.titles.size]} (دورة ${cycle + 1})"
                subtitle = tpl.subtitleFmt(target)
            }
            PassKind.LEGEND -> {
                val tpl = LEGEND_TEMPLATES[(slot * 2 + cycle + 1) % LEGEND_TEMPLATES.size]
                metric = tpl.metric
                target = if (cycle < tpl.steps.size) tpl.steps[cycle] else tpl.steps.last() + (cycle - tpl.steps.size + 1) * tpl.stepExtra
                title = "${tpl.titles[cycle % tpl.titles.size]} (دورة ${cycle + 1})"
                subtitle = tpl.subtitleFmt(target)
            }
            PassKind.CYBER -> {
                val tpl = CYBER_TEMPLATES[(slot * 3 + cycle + 1) % CYBER_TEMPLATES.size]
                metric = tpl.metric
                target = if (cycle < tpl.steps.size) tpl.steps[cycle] else tpl.steps.last() + (cycle - tpl.steps.size + 1) * tpl.stepExtra
                title = "${tpl.titles[cycle % tpl.titles.size]} (دورة ${cycle + 1})"
                subtitle = tpl.subtitleFmt(target)
            }
            PassKind.TITAN -> {
                val tpl = TITAN_TEMPLATES[(slot * 2 + cycle + 3) % TITAN_TEMPLATES.size]
                metric = tpl.metric
                target = if (cycle < tpl.steps.size) tpl.steps[cycle] else tpl.steps.last() + (cycle - tpl.steps.size + 1) * tpl.stepExtra
                title = "${tpl.titles[cycle % tpl.titles.size]} (دورة ${cycle + 1})"
                subtitle = tpl.subtitleFmt(target)
            }
            else -> {
                metric = metricFor(passKind, slot, cycle)
                val pair = buildStandardSpec(passKind, metric, cycle, variant)
                target = pair.first
                title = pair.second
                subtitle = pair.third
            }
        }

        val current = metricValue(profile, metric)
        val progress = max(0L, current - baseline)
        val scaleMult = 1f + cycle * 0.28f
        val passBoost = when (passKind) {
            PassKind.BONUS -> 1.35f
            PassKind.LEGEND -> 1.40f
            PassKind.PRIZE_PATH, PassKind.CYBER -> 1.28f
            PassKind.STORM, PassKind.HUNTER, PassKind.TITAN -> 1.22f
            PassKind.ROYALE -> 1f
        }
        val rewardPts = ((95L + cycle * 25L).coerceAtMost(380L) * (if (passKind == PassKind.BONUS) 1.15f else 1f)).toLong()
        val rewardCoins = ((180L + slot * 35L) * scaleMult * passBoost).toLong()
        val rewardZzc = ((2L + (cycle + slot) / 2) * (if (passKind == PassKind.BONUS || passKind == PassKind.LEGEND) 2L else 1L)).coerceAtMost(35L)
        val rewardMaterials = (1L + (cycle + 1) / 2 + (if (passKind == PassKind.PRIZE_PATH || passKind == PassKind.TITAN) 1L else 0L)).coerceAtMost(10L)

        return ActivePassMission(
            passKind = passKind,
            slot = slot,
            cycle = cycle,
            title = title,
            subtitle = subtitle,
            metric = metric,
            progress = progress,
            target = target,
            rewardRp = rewardPts,
            rewardCoins = rewardCoins,
            rewardZzc = rewardZzc,
            rewardMaterials = rewardMaterials
        )
    }

    private fun buildStandardSpec(
        passKind: PassKind,
        metric: MissionMetric,
        cycle: Int,
        variant: Int
    ): Triple<Long, String, String> {
        val prefix = when (passKind) {
            PassKind.BONUS -> "💎 "
            PassKind.PRIZE_PATH -> "🛤️ "
            else -> ""
        }
        return when (metric) {
            MissionMetric.KILLS -> {
                val steps = listOf(3L, 6L, 10L, 15L, 22L, 30L)
                val t = if (cycle < steps.size) steps[cycle] else 30L + (cycle - steps.size + 1) * 10L
                val labels = listOf("صياد المبتدئين", "مقاتل الساحة", "قاتل محترف", "كابوس الأعداء", "أسطورة القتال", "سيد المعركة")
                Triple(t, "$prefix☠️ ${labels[variant % labels.size]} (دورة ${cycle + 1})", "اقضِ على $t أعداء في أي طور")
            }
            MissionMetric.MATCHES -> {
                val steps = listOf(1L, 2L, 4L, 6L, 8L, 10L)
                val t = if (cycle < steps.size) steps[cycle] else 10L + (cycle - steps.size + 1) * 3L
                Triple(t, "${prefix}🎮 مخضرم الجبهة (دورة ${cycle + 1})", "أكمل $t مباريات في أي طور")
            }
            MissionMetric.WINS -> {
                val steps = listOf(1L, 2L, 3L, 4L, 5L)
                val t = if (cycle < steps.size) steps[cycle] else 5L + (cycle - steps.size + 1) * 2L
                Triple(t, "${prefix}🏆 ملوك الفوز Chicken Dinner (دورة ${cycle + 1})", "حقق الفوز بالمركز الأول $t مرة")
            }
            MissionMetric.HEADSHOTS -> {
                val steps = listOf(2L, 4L, 7L, 12L, 18L)
                val t = if (cycle < steps.size) steps[cycle] else 18L + (cycle - steps.size + 1) * 6L
                Triple(t, "${prefix}🎯 قناص الرؤوس Headshots (دورة ${cycle + 1})", "سجّل $t إصابات رأس قاتلة")
            }
            MissionMetric.DAMAGE -> {
                val steps = listOf(350L, 800L, 1500L, 2500L, 4000L)
                val t = if (cycle < steps.size) steps[cycle] else 4000L + (cycle - steps.size + 1) * 1500L
                Triple(t, "${prefix}💥 مدمّر الدروع (دورة ${cycle + 1})", "سبّب $t ضرر تراكمي للأعداء")
            }
            MissionMetric.ZOMBIES -> {
                val steps = listOf(5L, 12L, 22L, 34L, 48L)
                val t = if (cycle < steps.size) steps[cycle] else 48L + (cycle - steps.size + 1) * 14L
                Triple(t, "${prefix}🧟 مطهّر ليل الزومبي (دورة ${cycle + 1})", "اقضِ على $t زومبي في طور الزومبي")
            }
            MissionMetric.SNIPERS -> {
                val steps = listOf(2L, 5L, 9L, 15L, 22L)
                val t = if (cycle < steps.size) steps[cycle] else 22L + (cycle - steps.size + 1) * 7L
                Triple(t, "${prefix}🔭 سيد القناصة (دورة ${cycle + 1})", "سجّل $t قتلى بسلاح قناصة")
            }
            MissionMetric.DROPS -> {
                val steps = listOf(1L, 2L, 4L, 6L, 9L)
                val t = if (cycle < steps.size) steps[cycle] else 9L + (cycle - steps.size + 1) * 3L
                Triple(t, "${prefix}📦 غانم الدروبات الجوية (دورة ${cycle + 1})", "افتح $t صناديق إمداد جوية")
            }
            MissionMetric.ZOMBIE_SNIPER -> {
                val steps = listOf(4L, 10L, 18L, 28L, 40L)
                val t = if (cycle < steps.size) steps[cycle] else 40L + (cycle - steps.size + 1) * 12L
                Triple(t, "${prefix}🧟 صائد الزومبي والقناصات (دورة ${cycle + 1})", "اقتل $t زومبي أو بسلاح قناص")
            }
            MissionMetric.BATTLE_XP -> {
                val steps = listOf(100L, 250L, 450L, 750L, 1100L)
                val t = if (cycle < steps.size) steps[cycle] else 1100L + (cycle - steps.size + 1) * 350L
                Triple(t, "${prefix}⚡ تصعيد خبرة القتال (دورة ${cycle + 1})", "اكسب $t نقطة XP في المباريات")
            }
            MissionMetric.HEADSHOT_KILLS -> {
                val steps = listOf(4L, 10L, 18L, 28L, 40L)
                val t = if (cycle < steps.size) steps[cycle] else 40L + (cycle - steps.size + 1) * 12L
                Triple(t, "${prefix}💠 ضربات البونص القاتلة (دورة ${cycle + 1})", "حقق $t من القتلى وإصابات الرأس")
            }
            MissionMetric.DROP_WINS -> {
                val steps = listOf(2L, 4L, 7L, 11L, 15L)
                val t = if (cycle < steps.size) steps[cycle] else 15L + (cycle - steps.size + 1) * 4L
                Triple(t, "${prefix}👑 مفاتيح طريق الجائزة (دورة ${cycle + 1})", "افتح الدروبات أو حقق الانتصارات ($t نقطة)")
            }
        }
    }

    fun allActiveMissions(profile: PlayerProfile, passKind: PassKind = PassKind.ROYALE): List<ActivePassMission> =
        List(passKind.slotCount) { slot -> missionForSlot(profile, slot, passKind) }

    fun tierRewardFor(tier: Int, passKind: PassKind = PassKind.ROYALE, isBonusElite: Boolean = false): PassTierReward {
        val t = tier.coerceAtLeast(1)
        val isBig = (t % 5 == 0) || (passKind == PassKind.PRIZE_PATH && t % 3 == 0)
        return when (passKind) {
            PassKind.ROYALE -> {
                val milestoneSkin = when (t) {
                    3 -> "w4"
                    5 -> "c3"
                    8 -> "a2"
                    10 -> "w8"
                    15 -> "c10"
                    20 -> "wb"
                    25 -> "c12"
                    30 -> "we"
                    35 -> "k8w"
                    40 -> "c13"
                    else -> null
                }
                PassTierReward(
                    passKind = passKind,
                    tier = t,
                    title = if (isBig) "👑 جائزة مستوى RP $t الكبرى" else "🎖️ مستوى RP $t",
                    coins = 180L + t * 45L,
                    zzc = if (isBig) 12L + t / 2 else 3L + t / 6,
                    materials = if (isBig) 4L else 1L + (t % 3 == 0).compareTo(false),
                    bonusSkinId = milestoneSkin
                )
            }
            PassKind.BONUS -> {
                val milestoneSkin = when (t) {
                    2 -> "w7"
                    4 -> "a3"
                    6 -> "c13"
                    8 -> "k8w"
                    10 -> "c14"
                    15 -> "k11w"
                    else -> null
                }
                val mult = if (isBonusElite) 1.5f else 1f
                PassTierReward(
                    passKind = passKind,
                    tier = t,
                    title = if (isBonusElite) "💎 بونص النخبة BP $t" else "💠 مستوى البونص BP $t",
                    coins = ((220L + t * 55L) * mult).toLong(),
                    zzc = (((if (isBig) 16L else 6L) + t / 4) * mult).toLong(),
                    materials = ((if (isBig) 5L else 2L) * mult).toLong(),
                    bonusSkinId = milestoneSkin
                )
            }
            PassKind.PRIZE_PATH -> {
                val milestoneSkin = when (t) {
                    3 -> "w5"
                    5 -> "c15"
                    8 -> "k9w"
                    10 -> "k10w"
                    12 -> "k12w"
                    16 -> "c16"
                    else -> null
                }
                PassTierReward(
                    passKind = passKind,
                    tier = t,
                    title = if (isBig) "👑 محطة الكنز #$t (طريق الجائزة)" else "🛤️ خطوة الطريق #$t",
                    coins = 260L + t * 65L,
                    zzc = if (isBig) 18L + t / 3 else 5L + t / 5,
                    materials = if (isBig) 6L else 2L,
                    bonusSkinId = milestoneSkin
                )
            }
            PassKind.STORM -> {
                val milestoneSkin = when (t) {
                    2 -> "w2"
                    5 -> "c9"
                    8 -> "k5w"
                    12 -> "c11"
                    16 -> "k11w"
                    else -> null
                }
                PassTierReward(
                    passKind = passKind,
                    tier = t,
                    title = if (isBig) "⚡ صندوق العاصفة SP $t" else "⚡ مستوى العاصفة SP $t",
                    coins = 210L + t * 50L,
                    zzc = if (isBig) 14L + t / 3 else 4L + t / 5,
                    materials = if (isBig) 5L else 2L,
                    bonusSkinId = milestoneSkin
                )
            }
            PassKind.HUNTER -> {
                val milestoneSkin = when (t) {
                    2 -> "c1"
                    5 -> "a5"
                    8 -> "c14"
                    12 -> "k7w"
                    16 -> "k9w"
                    else -> null
                }
                PassTierReward(
                    passKind = passKind,
                    tier = t,
                    title = if (isBig) "🏹 كنز الصياد HP $t" else "🏹 مستوى الصياد HP $t",
                    coins = 200L + t * 48L,
                    zzc = if (isBig) 14L + t / 3 else 4L + t / 5,
                    materials = if (isBig) 5L else 2L,
                    bonusSkinId = milestoneSkin
                )
            }
            PassKind.LEGEND -> {
                val milestoneSkin = when (t) {
                    2 -> "w3"
                    5 -> "c5"
                    8 -> "k12w"
                    12 -> "c12"
                    16 -> "k18w"
                    else -> null
                }
                PassTierReward(
                    passKind = passKind,
                    tier = t,
                    title = if (isBig) "👑 خزينة الأسطورة LP $t" else "👑 مستوى الأسطورة LP $t",
                    coins = 280L + t * 60L,
                    zzc = if (isBig) 18L + t / 3 else 6L + t / 4,
                    materials = if (isBig) 6L else 2L,
                    bonusSkinId = milestoneSkin
                )
            }
            PassKind.CYBER -> {
                val milestoneSkin = when (t) {
                    2 -> "w1"
                    5 -> "c11"
                    8 -> "k14w"
                    12 -> "c4"
                    16 -> "k15w"
                    else -> null
                }
                PassTierReward(
                    passKind = passKind,
                    tier = t,
                    title = if (isBig) "🤖 نواة السايبر CP $t" else "🤖 مستوى السايبر CP $t",
                    coins = 230L + t * 52L,
                    zzc = if (isBig) 15L + t / 3 else 5L + t / 5,
                    materials = if (isBig) 5L else 2L,
                    bonusSkinId = milestoneSkin
                )
            }
            PassKind.TITAN -> {
                val milestoneSkin = when (t) {
                    2 -> "w6"
                    5 -> "c15"
                    8 -> "k13w"
                    12 -> "c16"
                    16 -> "k16w"
                    else -> null
                }
                PassTierReward(
                    passKind = passKind,
                    tier = t,
                    title = if (isBig) "🛡️ درع العمالقة TP $t" else "🛡️ مستوى العمالقة TP $t",
                    coins = 240L + t * 54L,
                    zzc = if (isBig) 15L + t / 3 else 5L + t / 5,
                    materials = if (isBig) 6L else 2L,
                    bonusSkinId = milestoneSkin
                )
            }
        }
    }

    fun buildLeaderboard(profile: PlayerProfile): List<LeaderboardEntry> {
        val playerScore = profile.totalKills * 18L + profile.totalWins * 140L + profile.careerHeadshots() * 12L + profile.totalMatches * 10L
        val rivals = listOf(
            Triple("⚡ سيف العرب (ACE)", 14200L, 480L to 42L),
            Triple("🔥 كينج مصر (Conqueror)", 11850L, 410L to 35L),
            Triple("🎯 قناص النيل", 8640L, 305L to 24L),
            Triple("💀 شبح الليل", 6120L, 215L to 17L),
            Triple("🛡️ نسر الصحراء", 3840L, 140L to 11L),
            Triple("🦅 صقر الشمال", 1920L, 74L to 5L),
            Triple("🎖️ مقاتل مبتدئ", 680L, 28L to 2L)
        )
        val combined = rivals.map { (name, score, kw) ->
            LeaderboardEntry(0, name, tierForScore(score), score, kw.first, kw.second, isPlayer = false)
        } + LeaderboardEntry(
            rank = 0,
            name = "${profile.displayName} (أنت)",
            tierTitle = profile.rankTierTitle(),
            score = playerScore,
            kills = profile.totalKills,
            wins = profile.totalWins,
            isPlayer = true
        )
        return combined.sortedByDescending { it.score }
            .mapIndexed { idx, entry -> entry.copy(rank = idx + 1) }
    }

    private fun tierForScore(score: Long): String = when {
        score >= 11000L -> "🔥 غازي Conqueror"
        score >= 7000L -> "⭐ متفوق Ace"
        score >= 4500L -> "👑 تاج Crown"
        score >= 2500L -> "💎 ماسي Diamond"
        score >= 1200L -> "💠 بلاتيني Platinum"
        else -> "🥇 ذهبي Gold"
    }
}
