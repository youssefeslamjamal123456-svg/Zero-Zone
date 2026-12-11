package com.example.game

import com.example.data.PlayerProfile
import kotlin.math.max

enum class MissionMetric {
    KILLS,
    MATCHES,
    WINS,
    HEADSHOTS,
    DAMAGE,
    ZOMBIES
}

data class ActivePassMission(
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
    const val SLOT_COUNT = 6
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

    fun metricValue(profile: PlayerProfile, metric: MissionMetric): Long = when (metric) {
        MissionMetric.KILLS -> profile.totalKills
        MissionMetric.MATCHES -> profile.totalMatches
        MissionMetric.WINS -> profile.totalWins
        MissionMetric.HEADSHOTS -> profile.careerHeadshots()
        MissionMetric.DAMAGE -> profile.careerDamage()
        MissionMetric.ZOMBIES -> profile.careerZombieKills() + profile.careerSniperKills()
    }

    fun missionForSlot(profile: PlayerProfile, slot: Int): ActivePassMission {
        val cycle = profile.missionCycle(slot)
        val baseline = profile.missionBaseline(slot)
        val variant = (slot + cycle) % 6
        val metric = when (slot) {
            0 -> MissionMetric.KILLS
            1 -> MissionMetric.MATCHES
            2 -> MissionMetric.WINS
            3 -> MissionMetric.HEADSHOTS
            4 -> MissionMetric.DAMAGE
            else -> MissionMetric.ZOMBIES
        }
        val current = metricValue(profile, metric)
        val progress = max(0L, current - baseline)

        val target: Long
        val title: String
        val subtitle: String
        when (metric) {
            MissionMetric.KILLS -> {
                val steps = listOf(3L, 6L, 10L, 15L, 22L, 30L)
                target = if (cycle < steps.size) steps[cycle] else 30L + (cycle - steps.size + 1) * 10L
                val labels = listOf("صياد المبتدئين", "مقاتل الساحة", "قاتل محترف", "كابوس الأعداء", "أسطورة القتال", "سيد المعركة")
                title = "☠️ ${labels[variant % labels.size]} (دورة ${cycle + 1})"
                subtitle = "اقضِ على $target أعداء في أي طور"
            }
            MissionMetric.MATCHES -> {
                val steps = listOf(1L, 2L, 4L, 6L, 8L, 10L)
                target = if (cycle < steps.size) steps[cycle] else 10L + (cycle - steps.size + 1) * 3L
                title = "🎮 مخضرم الجبهة (دورة ${cycle + 1})"
                subtitle = "أكمل $target مباريات في أي طور (باتل رويال / 4v4 / زومبي)"
            }
            MissionMetric.WINS -> {
                val steps = listOf(1L, 2L, 3L, 4L, 5L)
                target = if (cycle < steps.size) steps[cycle] else 5L + (cycle - steps.size + 1) * 2L
                title = "🏆 ملوك الفوز Chicken Dinner (دورة ${cycle + 1})"
                subtitle = "حقق الفوز بالمركز الأول $target مرة"
            }
            MissionMetric.HEADSHOTS -> {
                val steps = listOf(2L, 4L, 7L, 12L, 18L)
                target = if (cycle < steps.size) steps[cycle] else 18L + (cycle - steps.size + 1) * 6L
                title = "🎯 قناص الرؤوس Headshots (دورة ${cycle + 1})"
                subtitle = "سجّل $target إصابات رأس قاتلة (Headshot)"
            }
            MissionMetric.DAMAGE -> {
                val steps = listOf(350L, 800L, 1500L, 2500L, 4000L)
                target = if (cycle < steps.size) steps[cycle] else 4000L + (cycle - steps.size + 1) * 1500L
                title = "💥 مدمّر الدروع (دورة ${cycle + 1})"
                subtitle = "سبّب $target ضرر تراكمي للأعداء والزومبي"
            }
            MissionMetric.ZOMBIES -> {
                val steps = listOf(4L, 10L, 18L, 28L, 40L)
                target = if (cycle < steps.size) steps[cycle] else 40L + (cycle - steps.size + 1) * 12L
                title = "🧟 صائد الزومبي والقناصات (دورة ${cycle + 1})"
                subtitle = "اقتل $target زومبي أو بسلاح قناص"
            }
        }

        val scaleMult = 1f + cycle * 0.28f
        val rewardRp = (90L + cycle * 25L).coerceAtMost(350L)
        val rewardCoins = ((180L + slot * 40L) * scaleMult).toLong()
        val rewardZzc = (2L + (cycle + slot) / 2).coerceAtMost(25L)
        val rewardMaterials = (1L + (cycle + 1) / 2).coerceAtMost(8L)

        return ActivePassMission(
            slot = slot,
            cycle = cycle,
            title = title,
            subtitle = subtitle,
            metric = metric,
            progress = progress,
            target = target,
            rewardRp = rewardRp,
            rewardCoins = rewardCoins,
            rewardZzc = rewardZzc,
            rewardMaterials = rewardMaterials
        )
    }

    fun allActiveMissions(profile: PlayerProfile): List<ActivePassMission> =
        List(SLOT_COUNT) { slot -> missionForSlot(profile, slot) }

    fun tierRewardFor(tier: Int): PassTierReward {
        val t = tier.coerceAtLeast(1)
        val milestoneSkin = when (t) {
            3 -> "w4"
            5 -> "c3"
            8 -> "a2"
            10 -> "w8"
            15 -> "c10"
            20 -> "wb"
            25 -> "c12"
            30 -> "we"
            else -> null
        }
        val isBig = (t % 5 == 0)
        return PassTierReward(
            tier = t,
            title = if (isBig) "👑 جائزة مستوى RP $t الكبرى" else "🎖️ مستوى RP $t",
            coins = 180L + t * 45L,
            zzc = if (isBig) 12L + t / 2 else 3L + t / 6,
            materials = if (isBig) 4L else 1L + (t % 3 == 0).compareTo(false),
            bonusSkinId = milestoneSkin
        )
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
