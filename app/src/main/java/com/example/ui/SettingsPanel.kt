package com.example.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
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
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.ManageAccounts
import androidx.compose.material.icons.filled.SportsEsports
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.GameSettings
import com.example.data.PlayerProfile
import com.example.game.GameCatalog
import com.example.ui.theme.AmberGold
import com.example.ui.theme.HealthGreen
import com.example.ui.theme.TacticalCrimson
import com.example.ui.theme.TacticalTeal
import kotlin.math.roundToInt

internal fun tr(lang: Int, ar: String, en: String, fr: String): String = when (lang) {
    1 -> en
    2 -> fr
    else -> ar
}

private enum class SettingsSubMenu(
    val code: String,
    val icon: ImageVector,
    val ar: String,
    val en: String,
    val fr: String
) {
    LANGUAGE("lang", Icons.Default.Language, "🌐 اللغة", "🌐 Language", "🌐 Langue"),
    AUDIO("audio", Icons.Default.GraphicEq, "🔊 الصوت", "🔊 Audio", "🔊 Audio"),
    GRAPHICS("gfx", Icons.Default.Tune, "🎨 الجرافيك", "🎨 Graphics", "🎨 Graphismes"),
    CONTROLS("ctrl", Icons.Default.SportsEsports, "🎮 التحكمات", "🎮 Controls", "🎮 Contrôles"),
    ACCOUNT("acct", Icons.Default.ManageAccounts, "👤 الحساب", "👤 Account", "👤 Compte"),
    PRIVACY("priv", Icons.Default.Lock, "🔒 الخصوصية", "🔒 Privacy", "🔒 Confidentialité")
}

@Composable
internal fun SettingsTab(
    profile: PlayerProfile,
    viewModel: GameViewModel,
    onSignOut: (() -> Unit)?,
    onSwitchToOffline: (() -> Unit)?
) {
    val st: GameSettings = profile.settingsObj()
    val lang = st.language
    var activeSub by remember { mutableIntStateOf(0) }
    val subMenus = SettingsSubMenu.entries

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 6 Organized Settings Sub-Menus Strip
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            subMenus.forEachIndexed { idx, item ->
                val selected = activeSub == idx
                Surface(
                    color = if (selected) AmberGold else Color(0x33161E1C),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .defaultMinSize(minHeight = 48.dp)
                        .border(
                            width = if (selected) 2.dp else 1.dp,
                            color = if (selected) Color.White else AmberGold.copy(alpha = 0.4f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { activeSub = idx }
                        .testTag("settings_submenu_${item.code}")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = item.icon,
                            contentDescription = tr(lang, item.ar, item.en, item.fr),
                            tint = if (selected) Color.Black else AmberGold,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = tr(lang, item.ar, item.en, item.fr),
                            color = if (selected) Color.Black else Color.White,
                            fontWeight = FontWeight.ExtraBold,
                            fontSize = 12.sp
                        )
                    }
                }
            }
        }

        when (subMenus[activeSub.coerceIn(0, subMenus.lastIndex)]) {
            SettingsSubMenu.LANGUAGE -> LanguageSettingsSection(profile, st, viewModel)
            SettingsSubMenu.AUDIO -> AudioSettingsSection(profile, st, viewModel)
            SettingsSubMenu.GRAPHICS -> GraphicsSettingsSection(profile, st, viewModel)
            SettingsSubMenu.CONTROLS -> ControlsSettingsSection(profile, st, viewModel)
            SettingsSubMenu.ACCOUNT -> AccountSettingsSection(profile, st, viewModel, onSignOut, onSwitchToOffline)
            SettingsSubMenu.PRIVACY -> PrivacySettingsSection(profile, st, viewModel)
        }
    }
}

@Composable
private fun LanguageSettingsSection(
    profile: PlayerProfile,
    st: GameSettings,
    viewModel: GameViewModel
) {
    val lang = st.language
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = tr(lang, "🌐 لغة اللعبة واتجاه الواجهة", "🌐 Game Language & Layout", "🌐 Langue et Interface"),
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )
        SettingRow(
            label = tr(lang, "اختر اللغة الأساسية", "Select Primary Language", "Choisir la langue"),
            options = listOf("🇸🇦 العربية (RTL)", "🇺🇸 English (LTR)", "🇫🇷 Français (LTR)"),
            selectedIndex = st.language,
            tagPrefix = "lang_opt"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(language = v) }
            val msg = when (v) {
                1 -> "🇺🇸 Language switched to English"
                2 -> "🇫🇷 Langue changée en Français"
                else -> "🇸🇦 تم تحويل لغة اللعبة إلى العربية"
            }
            viewModel.showBanner(msg)
        }
        Surface(
            color = Color(0x281B3022),
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, TacticalTeal.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
        ) {
            Text(
                text = tr(
                    lang,
                    "✨ يتغيّر اتجاه الواجهة تلقائياً (يمين لليسار للعربية، ويسار لليمين للإنجليزية والفرنسية) مع ترجمة فورية للقوائم والإعدادات.",
                    "✨ Layout direction adapts automatically (RTL for Arabic, LTR for English/French) with instant menu translation.",
                    "✨ La direction de l'interface s'adapte automatiquement avec traduction instantanée des menus."
                ),
                color = Color.White.copy(alpha = 0.88f),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(12.dp)
            )
        }
    }
}

@Composable
private fun AudioSettingsSection(
    profile: PlayerProfile,
    st: GameSettings,
    viewModel: GameViewModel
) {
    val lang = st.language
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = tr(lang, "🔊 إعدادات الصوت والمؤثرات القتالية", "🔊 Audio & Combat Sound Effects", "🔊 Audio et Effets Sonores"),
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )
        SettingRow(
            label = tr(lang, "🔊 الصوت العام", "🔊 Master Audio", "🔊 Son Principal"),
            options = listOf(tr(lang, "كتم", "Mute", "Muet"), tr(lang, "تشغيل", "On", "Activé")),
            selectedIndex = if (st.soundEnabled) 1 else 0,
            tagPrefix = "audio_master"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(soundEnabled = v == 1) }
        }
        SettingRow(
            label = tr(lang, "🎚️ مستوى الصوت", "🎚️ Master Volume", "🎚️ Volume Principal"),
            options = listOf("35%", "70%", "100%", "120%"),
            selectedIndex = st.masterVolume,
            tagPrefix = "audio_vol"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(masterVolume = v) }
        }
        SettingRow(
            label = tr(lang, "🎧 طابع الصوت (SFX)", "🎧 SFX Profile", "🎧 Profil Audio"),
            options = listOf(
                tr(lang, "متوازن", "Balanced", "Équilibré"),
                tr(lang, "حاد Pro", "Crisp Pro", "Précis Pro"),
                tr(lang, "سينمائي", "Cinema", "Cinéma")
            ),
            selectedIndex = st.sfxProfile,
            tagPrefix = "audio_profile"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(sfxProfile = v) }
        }
        SettingRow(
            label = tr(lang, "☠️ صوت تأكيد القتلة والهيدشوت", "☠️ Kill & Headshot Confirm SFX", "☠️ Son de Confirmation"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "تشغيل", "On", "On")),
            selectedIndex = if (st.killSoundEnabled) 1 else 0,
            tagPrefix = "audio_kill"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(killSoundEnabled = v == 1) }
        }
    }
}

@Composable
private fun GraphicsSettingsSection(
    profile: PlayerProfile,
    st: GameSettings,
    viewModel: GameViewModel
) {
    val lang = st.language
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
        Text(
            text = tr(lang, "🔥 الجرافيك والرسومات والأداء", "🔥 Graphics, Visuals & Performance", "🔥 Graphismes & Performance"),
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )
        SettingRow(
            label = tr(lang, "🖼️ جودة الرسومات", "🖼️ Graphics Quality", "🖼️ Qualité Graphique"),
            options = listOf(
                tr(lang, "سلسة", "Smooth", "Fluide"),
                tr(lang, "متوازنة", "Balanced", "Équilibré"),
                tr(lang, "HD عالية", "High HD", "HD Élevée"),
                tr(lang, "🔥 فائقة Ultra", "🔥 Ultra", "🔥 Ultra")
            ),
            selectedIndex = st.graphicsQuality,
            tagPrefix = "gfx_quality"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(graphicsQuality = v) }
        }
        SettingRow(
            label = tr(lang, "🎨 نمط الألوان (Style)", "🎨 Color Style", "🎨 Style de Couleur"),
            options = listOf(
                tr(lang, "كلاسيك", "Classic", "Classique"),
                tr(lang, "ملون Vivid", "Vivid", "Vif"),
                tr(lang, "واقعي", "Realistic", "Réaliste"),
                tr(lang, "سينمائي", "Cinematic", "Cinématique")
            ),
            selectedIndex = st.graphicsStyle,
            tagPrefix = "gfx_style"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(graphicsStyle = v) }
        }
        SettingRowValues(
            label = tr(lang, "🎞️ الفريمات (FPS)", "🎞️ Frame Rate Cap (FPS)", "🎞️ Limite FPS"),
            options = fpsOptions,
            selected = st.fpsCap
        ) { v ->
            viewModel.updateSettings(profile) {
                it.copy(fpsCap = v, fpsBoostMode = if (v >= 120) 1 else it.fpsBoostMode)
            }
        }
        Text(
            text = if (displayMaxHz >= 140) {
                tr(lang, "🖥️ شاشة جهازك تدعم حتى ${displayMaxHz}Hz — أوضاع التردد الفائق مفعّلة", "🖥️ Your display supports ${displayMaxHz}Hz — High-FPS active", "🖥️ Écran ${displayMaxHz}Hz détecté — FPS élevés actifs")
            } else {
                tr(lang, "🖥️ تردد الشاشة: ${displayMaxHz}Hz • 144/165/360 تتفعل على الشاشات الداعمة", "🖥️ Display rate: ${displayMaxHz}Hz • 144+ unlocks on supported screens", "🖥️ Écran: ${displayMaxHz}Hz")
            },
            color = Color(0xFF5CE1FF),
            style = MaterialTheme.typography.labelSmall
        )
        SettingRow(
            label = tr(lang, "⚡ محرك السلاسة (FPS Boost)", "⚡ FPS Boost Mode", "⚡ Mode Fluidité"),
            options = listOf(
                tr(lang, "تلقائي Auto", "Smart Auto", "Auto"),
                tr(lang, "🚀 أقصى فريمات", "🚀 Max FPS", "🚀 Max FPS"),
                tr(lang, "🖼️ دقة أصلية", "🖼️ Native Res", "🖼️ Rés. Native")
            ),
            selectedIndex = st.fpsBoostMode,
            tagPrefix = "gfx_boost"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(fpsBoostMode = v) }
        }
        SettingRow(
            label = tr(lang, "🌑 الظلال الأرضية (Shadows)", "🌑 Ground Shadows", "🌑 Ombres au Sol"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "تشغيل", "On", "On")),
            selectedIndex = if (st.shadowsEnabled) 1 else 0,
            tagPrefix = "gfx_shadows"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(shadowsEnabled = v == 1) }
        }
        SettingRow(
            label = tr(lang, "✨ كثافة الجزيئات والانفجارات", "✨ Particle Effects Level", "✨ Niveau de Particules"),
            options = listOf(tr(lang, "منخفض", "Low", "Bas"), tr(lang, "متوسط", "Medium", "Moyen"), tr(lang, "فائق", "High", "Élevé")),
            selectedIndex = st.particlesLevel,
            tagPrefix = "gfx_particles"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(particlesLevel = v) }
        }
        SettingRow(
            label = tr(lang, "💫 التوهج والإضاءة (Bloom)", "💫 Emissive Bloom", "💫 Éclat / Bloom"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "تشغيل", "On", "On")),
            selectedIndex = if (st.bloomEffects) 1 else 0,
            tagPrefix = "gfx_bloom"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(bloomEffects = v == 1) }
        }
        SettingRow(
            label = tr(lang, "📳 اهتزاز الكاميرا والارتداد البصري", "📳 Camera Shake on Fire/Hit", "📳 Secousse Caméra"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "تشغيل", "On", "On")),
            selectedIndex = if (st.cameraShakeEnabled) 1 else 0,
            tagPrefix = "gfx_shake"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(cameraShakeEnabled = v == 1) }
        }
        SettingRow(
            label = tr(lang, "🌤️ الطقس ووقت المعركة", "🌤️ Weather & Time", "🌤️ Météo & Heure"),
            options = listOf("☀️ مشمس", "🌅 غروب", "🌙 ليل", "🌧️ مطر", "🎲 تلقائي"),
            selectedIndex = st.weatherMode,
            tagPrefix = "gfx_weather"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(weatherMode = v) }
        }
        SettingRow(
            label = tr(lang, "📊 عرض عداد الفريمات", "📊 Show FPS Counter", "📊 Afficher FPS"),
            options = listOf(tr(lang, "إخفاء", "Hide", "Masquer"), tr(lang, "إظهار", "Show", "Afficher")),
            selectedIndex = if (st.showFps) 1 else 0,
            tagPrefix = "gfx_showfps"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(showFps = v == 1) }
        }
    }
}

@Composable
private fun ControlsSettingsSection(
    profile: PlayerProfile,
    st: GameSettings,
    viewModel: GameViewModel
) {
    val lang = st.language
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = tr(lang, "🎯 التحكمات والتصويب والحركة", "🎯 Controls, Aim & Movement", "🎯 Contrôles & Mouvement"),
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )
        SettingRow(
            label = tr(lang, "🎯 مساعد التصويب", "🎯 Aim Assist", "🎯 Aide à la Visée"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "متوسط", "Medium", "Moyen"), tr(lang, "قوي", "Strong", "Fort")),
            selectedIndex = st.aimAssist,
            tagPrefix = "ctrl_aim"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(aimAssist = v) }
        }
        SettingRow(
            label = tr(lang, "🧭 الجيروسكوب (Gyroscope)", "🧭 Gyroscope", "🧭 Gyroscope"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "مع المنظار ADS", "ADS Only", "Visée ADS"), tr(lang, "مفعّل دائماً", "Always On", "Toujours")),
            selectedIndex = st.gyroMode,
            tagPrefix = "ctrl_gyro"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(gyroMode = v) }
        }
        SettingRow(
            label = tr(lang, "🔫 ضرب تلقائي على العدو", "🔫 Auto Fire", "🔫 Tir Auto"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "تشغيل", "On", "On")),
            selectedIndex = if (st.autoFire) 1 else 0,
            tagPrefix = "ctrl_autofire"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(autoFire = v == 1) }
        }
        SettingRow(
            label = tr(lang, "🖐️ حساسية الكاميرا", "🖐️ Camera Sensitivity", "🖐️ Sensibilité Caméra"),
            options = listOf(tr(lang, "بطيئة", "Low", "Lente"), tr(lang, "عادية", "Normal", "Normale"), tr(lang, "سريعة", "High", "Rapide")),
            selectedIndex = st.sensitivity,
            tagPrefix = "ctrl_sens"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(sensitivity = v) }
        }
        SettingRow(
            label = tr(lang, "🔭 حساسية المنظار (ADS)", "🔭 ADS Sensitivity", "🔭 Sensibilité ADS"),
            options = listOf(tr(lang, "بطيئة", "Low", "Lente"), tr(lang, "متوازنة", "Balanced", "Moyenne"), tr(lang, "سريعة", "Fast", "Rapide")),
            selectedIndex = st.adsSensitivity,
            tagPrefix = "ctrl_adssens"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(adsSensitivity = v) }
        }
        SettingRow(
            label = tr(lang, "🏃 الجري التلقائي (Auto Sprint)", "🏃 Auto Sprint on Full Stick", "🏃 Sprint Auto"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "تشغيل", "On", "On")),
            selectedIndex = if (st.autoSprint) 1 else 0,
            tagPrefix = "ctrl_sprint"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(autoSprint = v == 1) }
        }
        SettingRow(
            label = tr(lang, "🔭 وضع المنظار (ADS)", "🔭 ADS Mode", "🔭 Mode Visée"),
            options = listOf(tr(lang, "ضغطة للتبديل", "Tap Toggle", "Appui"), tr(lang, "ضغط مطوّل", "Hold to Aim", "Maintenir")),
            selectedIndex = if (st.holdToAim) 1 else 0,
            tagPrefix = "ctrl_holdaim"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(holdToAim = v == 1) }
        }
        SettingRow(
            label = tr(lang, "↕️ عكس محور النظر الرأسي", "↕️ Invert Look Y-Axis", "↕️ Inverser Axe Y"),
            options = listOf(tr(lang, "عادي", "Normal", "Normal"), tr(lang, "معكوس", "Inverted", "Inversé")),
            selectedIndex = if (st.invertLookY) 1 else 0,
            tagPrefix = "ctrl_inverty"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(invertLookY = v == 1) }
        }
        SettingRow(
            label = tr(lang, "🔥 زر ضرب إضافي باليد اليسرى", "🔥 Left-Hand Fire Button", "🔥 Bouton Tir Gauche"),
            options = listOf(tr(lang, "إخفاء", "Hide", "Masquer"), tr(lang, "إظهار", "Show", "Afficher")),
            selectedIndex = if (st.leftHandFireButton) 1 else 0,
            tagPrefix = "ctrl_leftfire"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(leftHandFireButton = v == 1) }
        }
        SettingRow(
            label = tr(lang, "➕ لون مؤشر التصويب (Crosshair)", "➕ Crosshair Color", "➕ Couleur Viseur"),
            options = listOf(
                tr(lang, "⚪ أبيض", "⚪ White", "⚪ Blanc"),
                tr(lang, "🟢 أخضر", "🟢 Green", "🟢 Vert"),
                tr(lang, "🩵 سماوي", "🩵 Cyan", "🩵 Cyan"),
                tr(lang, "🟡 ذهبي", "🟡 Gold", "🟡 Or")
            ),
            selectedIndex = st.crosshairColor,
            tagPrefix = "ctrl_crosshair"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(crosshairColor = v) }
        }
        SettingRow(
            label = tr(lang, "📦 الالتقاط التلقائي", "📦 Auto Loot", "📦 Ramassage Auto"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "تشغيل", "On", "On")),
            selectedIndex = if (st.autoLoot) 1 else 0,
            tagPrefix = "ctrl_loot"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(autoLoot = v == 1) }
        }
        SettingRow(
            label = tr(lang, "👀 أزرار الميل (Peek L/R)", "👀 Peek L/R Buttons", "👀 Boutons Pencher"),
            options = listOf(tr(lang, "إخفاء", "Hide", "Masquer"), tr(lang, "إظهار", "Show", "Afficher")),
            selectedIndex = if (st.peekEnabled) 1 else 0,
            tagPrefix = "ctrl_peek"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(peekEnabled = v == 1) }
        }
        SettingRow(
            label = tr(lang, "⚡ زر التزحلق التكتيكي (Slide)", "⚡ Tactical Slide Button", "⚡ Bouton Glissade"),
            options = listOf(tr(lang, "إخفاء", "Hide", "Masquer"), tr(lang, "إظهار", "Show", "Afficher")),
            selectedIndex = if (st.slideButtonEnabled) 1 else 0,
            tagPrefix = "ctrl_slide"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(slideButtonEnabled = v == 1) }
        }
        SettingRow(
            label = tr(lang, "💠 تصميم أزرار التحكم (HUD)", "💠 HUD Button Style", "💠 Style HUD"),
            options = listOf("نيون Pro", "مشطوف CODM", "كلاسيك PUBG"),
            selectedIndex = st.hudStyle,
            tagPrefix = "ctrl_hudstyle"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(hudStyle = v) }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
            Button(
                onClick = { viewModel.startHudEditor() },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("edit_hud_button")
            ) {
                Text(tr(lang, "تعديل أماكن الأزرار", "Edit HUD Layout", "Éditer HUD"), fontWeight = FontWeight.Bold)
            }
            OutlinedButton(
                onClick = { viewModel.resetHudOffsets() },
                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("reset_hud_button")
            ) {
                Text(tr(lang, "إعادة ضبط HUD", "Reset HUD", "Réinit. HUD"), color = Color.White)
            }
        }
    }
}

@Composable
private fun AccountSettingsSection(
    profile: PlayerProfile,
    st: GameSettings,
    viewModel: GameViewModel,
    onSignOut: (() -> Unit)?,
    onSwitchToOffline: (() -> Unit)?
) {
    val lang = st.language
    val context = LocalContext.current
    var nameDraft by remember(profile.displayName) { mutableStateOf(profile.displayName) }
    val friendCode = profile.resolvedFriendCode()

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = tr(lang, "👤 إدارة الحساب والملف الشخصي", "👤 Account & Profile Management", "👤 Gestion du Compte"),
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )

        // Account Info Card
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
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "${profile.displayName} • Lv.${profile.accountLevel()}",
                            color = AmberGold,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Text(
                            text = "${profile.rankTierTitle()} • ID: ${profile.userId.take(12)} • $friendCode",
                            color = Color.White.copy(alpha = 0.8f),
                            style = MaterialTheme.typography.labelSmall
                        )
                        Text(
                            text = if (viewModel.isOnlineAvailable) {
                                tr(lang, "☁️ حساب سحابي متصل", "☁️ Cloud Account Connected", "☁️ Compte Cloud Connecté")
                            } else {
                                tr(lang, "📱 حساب محلي أوفلاين", "📱 Local Offline Profile", "📱 Profil Hors-Ligne")
                            },
                            color = if (viewModel.isOnlineAvailable) HealthGreen else Color(0xFF5CE1FF),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold
                        )
                    }
                    IconButton(
                        onClick = {
                            val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                            cm?.setPrimaryClip(ClipData.newPlainText("ZoneZeroUID", friendCode))
                            viewModel.showBanner("📋 $friendCode")
                        },
                        modifier = Modifier.size(48.dp).testTag("account_copy_code_button")
                    ) {
                        Icon(Icons.Default.ContentCopy, contentDescription = "نسخ كود الحساب", tint = TacticalTeal)
                    }
                }
            }
        }

        // Rename Display Name
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            OutlinedTextField(
                value = nameDraft,
                onValueChange = { nameDraft = it.take(24) },
                label = { Text(tr(lang, "اسم القائد الجديد", "Commander Display Name", "Nom du Joueur"), fontSize = 12.sp) },
                singleLine = true,
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = AmberGold,
                    unfocusedBorderColor = Color.White.copy(alpha = 0.35f),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    focusedLabelColor = AmberGold,
                    unfocusedLabelColor = Color.White.copy(alpha = 0.7f)
                ),
                modifier = Modifier.weight(1f).testTag("account_name_input")
            )
            Button(
                onClick = { viewModel.updateDisplayName(nameDraft) },
                colors = ButtonDefaults.buttonColors(containerColor = AmberGold, contentColor = Color.Black),
                modifier = Modifier.heightIn(min = 48.dp).testTag("save_display_name_button")
            ) {
                Text(tr(lang, "حفظ", "Save", "Sauver"), fontWeight = FontWeight.ExtraBold)
            }
        }

        SettingRow(
            label = tr(lang, "📡 المهارة الخاصة الافتراضية", "📡 Default Operator Skill", "📡 Compétence Opérateur"),
            options = listOf("📡 درون UAV", "🛡️ الدرع الحركي"),
            selectedIndex = st.operatorSkill,
            tagPrefix = "acct_skill"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(operatorSkill = v) }
        }
        SettingRow(
            label = tr(lang, "🕺 الرقصة الافتراضية", "🕺 Default Emote", "🕺 Emote par Défaut"),
            options = GameCatalog.EMOTE_NAMES,
            selectedIndex = st.equippedEmote,
            tagPrefix = "acct_emote"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(equippedEmote = v) }
        }

        Spacer(modifier = Modifier.height(2.dp))
        OutlinedButton(
            onClick = { viewModel.resetSettingsToDefaults() },
            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("reset_all_settings_button")
        ) {
            Text(tr(lang, "🔄 استعادة كل الإعدادات الافتراضية", "🔄 Reset All Settings to Default", "🔄 Réinitialiser tous les paramètres"), color = AmberGold, fontWeight = FontWeight.Bold)
        }
        if (onSwitchToOffline != null) {
            OutlinedButton(
                onClick = onSwitchToOffline,
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("account_switch_offline_button")
            ) {
                Text(tr(lang, "📱 التبديل للحساب المحلي (أوفلاين)", "📱 Switch to Local Offline Profile", "📱 Passer au mode Hors-ligne"), color = TacticalTeal, fontWeight = FontWeight.Bold)
            }
        }
        if (onSignOut != null) {
            Button(
                onClick = onSignOut,
                colors = ButtonDefaults.buttonColors(containerColor = TacticalCrimson, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("account_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Text("  " + tr(lang, "تسجيل الخروج / تبديل الحساب", "Sign Out / Switch Account", "Déconnexion"), fontWeight = FontWeight.ExtraBold)
            }
        }
    }
}

@Composable
private fun PrivacySettingsSection(
    profile: PlayerProfile,
    st: GameSettings,
    viewModel: GameViewModel
) {
    val lang = st.language
    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = tr(lang, "🔒 الخصوصية والأمان", "🔒 Privacy & Security", "🔒 Confidentialité"),
            style = MaterialTheme.typography.titleMedium,
            color = AmberGold
        )
        SettingRow(
            label = tr(lang, "👻 إخفاء حالة الاتصال (أونلاين)", "👻 Hide Online Status", "👻 Masquer Statut en Ligne"),
            options = listOf(tr(lang, "ظاهر", "Visible", "Visible"), tr(lang, "مخفي", "Hidden", "Masqué")),
            selectedIndex = if (st.hideOnlineStatus) 1 else 0,
            tagPrefix = "priv_online"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(hideOnlineStatus = v == 1) }
        }
        SettingRow(
            label = tr(lang, "👥 السماح بطلبات الصداقة", "👥 Allow Friend Requests", "👥 Demandes d'Amis"),
            options = listOf(tr(lang, "منع", "Block", "Bloquer"), tr(lang, "سماح", "Allow", "Autoriser")),
            selectedIndex = if (st.allowFriendRequests) 1 else 0,
            tagPrefix = "priv_friends"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(allowFriendRequests = v == 1) }
        }
        SettingRow(
            label = tr(lang, "📩 السماح بدعوات الرومات", "📩 Allow Room Invites", "📩 Invitations de Salon"),
            options = listOf(tr(lang, "منع", "Block", "Bloquer"), tr(lang, "سماح", "Allow", "Autoriser")),
            selectedIndex = if (st.allowRoomInvites) 1 else 0,
            tagPrefix = "priv_invites"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(allowRoomInvites = v == 1) }
        }
        SettingRow(
            label = tr(lang, "📊 إخفاء إحصائيات المباريات بالسجل", "📊 Hide Match Career Stats", "📊 Masquer Stats Carrière"),
            options = listOf(tr(lang, "ظاهرة", "Visible", "Visibles"), tr(lang, "مخفية", "Hidden", "Masquées")),
            selectedIndex = if (st.hideMatchStats) 1 else 0,
            tagPrefix = "priv_stats"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(hideMatchStats = v == 1) }
        }
        SettingRow(
            label = tr(lang, "🎥 وضع البث المباشر (إخفاء الاسم الحقيقي)", "🎥 Streamer Mode (Mask Name)", "🎥 Mode Streamer"),
            options = listOf(tr(lang, "إيقاف", "Off", "Off"), tr(lang, "تشغيل", "On", "On")),
            selectedIndex = if (st.streamerMode) 1 else 0,
            tagPrefix = "priv_streamer"
        ) { v ->
            viewModel.updateSettings(profile) { it.copy(streamerMode = v == 1) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingRow(
    label: String,
    options: List<String>,
    selectedIndex: Int,
    tagPrefix: String? = null,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEachIndexed { idx, name ->
                val tag = if (tagPrefix != null) "${tagPrefix}_$idx" else null
                ChoiceChip(name, selectedIndex == idx, tag = tag) { onSelect(idx) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SettingRowValues(
    label: String,
    options: List<Pair<String, Int>>,
    selected: Int,
    onSelect: (Int) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = Color.White)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            options.forEach { (name, value) ->
                ChoiceChip(name, selected == value, tag = "fps_opt_$value") { onSelect(value) }
            }
        }
    }
}

@Composable
internal fun ChoiceChip(
    label: String,
    selected: Boolean,
    tag: String? = null,
    onClick: () -> Unit
) {
    Box(
        contentAlignment = Alignment.Center,
        modifier = Modifier
            .defaultMinSize(minHeight = 48.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(if (selected) AmberGold else Color(0x33FFFFFF))
            .border(if (selected) 2.dp else 1.dp, if (selected) Color.White else Color.White.copy(alpha = 0.25f), RoundedCornerShape(10.dp))
            .clickable { onClick() }
            .padding(horizontal = 12.dp, vertical = 10.dp)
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
