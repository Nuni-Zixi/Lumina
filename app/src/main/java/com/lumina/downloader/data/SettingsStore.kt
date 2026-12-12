package com.lumina.downloader.data

import android.content.Context
import android.os.Build
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ThemeMode {
    SYSTEM,
    DARK,
    LIGHT
}

enum class LuminaAccent {
    PRISM,
    CYAN,
    EMERALD,
    AMBER,
    ROSE,
    GRAPHITE
}

enum class AppLanguage {
    SYSTEM,
    ZH_CN,
    EN
}

enum class ProxyType {
    NONE,
    HTTP,
    SOCKS,
    NODE
}

enum class PageTransitionStyle {
    SPRING_SLIDE,
    FADE_SLIDE,
    SCALE_FADE,
    VERTICAL_LIFT,
    ZOOM_IN,
    DEPTH_STACK,
    ELASTIC_BOUNCE,
    SOFT_PUSH,
    CROSSFADE,
    INSTANT
}

data class LuminaSettings(
    val themeMode: ThemeMode = ThemeMode.LIGHT,
    val pureBlackDark: Boolean = false,
    val customColorEnabled: Boolean = false,
    val customColorArgb: Long = 0xFF6461F2L,
    val liquidGlassEnabled: Boolean = true,
    val dynamicAuroraEnabled: Boolean = false,
    val auroraSpeed: Float = 1.0f,
    val auroraCustomColorEnabled: Boolean = true,
    val auroraColor1Argb: Long = 0xFFFF7F8FL,
    val auroraColor2Argb: Long = 0xFF2FCBE6L,
    val auroraColor3Argb: Long = 0xFF8B7BFFL,
    val wallpaperPath: String? = null,
    val wallpaperIsVideo: Boolean = false,
    val wallpaperDim: Float = 0f,
    val wallpaperBlurEnabled: Boolean = false,
    val wallpaperBlurDp: Float = 12f,
    val cardBlurEnabled: Boolean = true,
    val cardBlurDp: Float = 4f,
    val cardOpacity: Float = 0f,
    val subCardOpacity: Float = 0.35f,
    val subCardBlurDp: Float = 2f,
    val glassBlurDp: Float = 0f,
    val heroCardEnabled: Boolean = true,
    val heroMediaPath: String? = null,
    val heroMediaIsVideo: Boolean = false,
    val heroCornerRadiusDp: Float = 22f,
    val heroWidthFraction: Float = 1.0f,
    val heroHeightDp: Float = 160f,
    val customSaveDirUri: String? = null,
    val customSaveDirLabel: String? = null,
    val tapEffectEnabled: Boolean = true,
    val tapEffectText: String = "Lumina.",
    val tapEffectImagePath: String? = null,
    val confettiEnabled: Boolean = true,
    val hapticEnabled: Boolean = true,
    val accent: LuminaAccent = LuminaAccent.PRISM,
    val monetEnabled: Boolean = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S,
    val language: AppLanguage = AppLanguage.SYSTEM,
    val defaultConnections: Int = 16,
    val globalSpeedLimitBytesPerSec: Long = 0L,
    val clipboardMonitorEnabled: Boolean = true,
    val proxyType: ProxyType = ProxyType.NONE,
    val proxyHost: String = "",
    val proxyPort: Int = 7890,
    val proxyNodesJson: String = "[]",
    val activeNodeId: String? = null,
    val githubProxyEnabled: Boolean = false,
    val githubProxyUrl: String = "https://gh-proxy.com/",
    val customGithubMirrors: List<String> = emptyList(),
    val maskProxyAddress: Boolean = false,
    val pageTransitionStyle: PageTransitionStyle = PageTransitionStyle.SPRING_SLIDE,
    val pageTransitionSpeed: Float = 1.0f,
    val downloadProxyModesJson: String = "{}",
    val logRetentionDays: Int = 7,
    val hasRequestedInitialPermissions: Boolean = false,
    val hiddenFromHomeIds: Set<String> = emptySet(),
    val recentClipboardLinks: List<String> = emptyList(),
    val clipboardLinkLimit: Int = 5
)

class SettingsStore(context: Context) {
    private val prefs = context.getSharedPreferences("lumina_settings", Context.MODE_PRIVATE).also { target ->
        if (target.all.isEmpty()) {
            val legacy = context.getSharedPreferences("prism_settings", Context.MODE_PRIVATE)
            if (legacy.all.isNotEmpty()) {
                val ed = target.edit()
                for ((k, v) in legacy.all) {
                    when (v) {
                        is Boolean -> ed.putBoolean(k, v)
                        is Int -> ed.putInt(k, v)
                        is Long -> ed.putLong(k, v)
                        is Float -> ed.putFloat(k, v)
                        is String -> ed.putString(k, v)
                        is Set<*> -> @Suppress("UNCHECKED_CAST") ed.putStringSet(k, v as Set<String>)
                    }
                }
                ed.apply()
            }
        }
    }

    private val _settings = MutableStateFlow(load())
    val settings: StateFlow<LuminaSettings> = _settings.asStateFlow()

    private fun load(): LuminaSettings {
        val theme = runCatching {
            ThemeMode.valueOf(prefs.getString("theme_mode", ThemeMode.LIGHT.name)!!)
        }.getOrDefault(ThemeMode.LIGHT)

        val accent = runCatching {
            LuminaAccent.valueOf(prefs.getString("accent", LuminaAccent.PRISM.name)!!)
        }.getOrDefault(LuminaAccent.PRISM)

        val language = runCatching {
            AppLanguage.valueOf(prefs.getString("language", AppLanguage.SYSTEM.name)!!)
        }.getOrDefault(AppLanguage.SYSTEM)

        val proxyType = runCatching {
            ProxyType.valueOf(prefs.getString("proxy_type", ProxyType.NONE.name)!!)
        }.getOrDefault(ProxyType.NONE)

        val transitionStyle = runCatching {
            PageTransitionStyle.valueOf(prefs.getString("page_transition_style", PageTransitionStyle.SPRING_SLIDE.name)!!)
        }.getOrDefault(PageTransitionStyle.SPRING_SLIDE)

        val clipboardLimit = prefs.getInt("clipboard_link_limit", 5).coerceIn(1, 20)

        return LuminaSettings(
            themeMode = theme,
            pureBlackDark = prefs.getBoolean("pure_black_dark", false),
            customColorEnabled = prefs.getBoolean("custom_color_enabled", false),
            customColorArgb = prefs.getLong("custom_color_argb", 0xFF6461F2L),
            liquidGlassEnabled = prefs.getBoolean("liquid_glass_enabled", true),
            dynamicAuroraEnabled = prefs.getBoolean("dynamic_aurora_enabled", false),
            auroraSpeed = prefs.getFloat("aurora_speed", 1.0f).coerceIn(0.2f, 3.0f),
            auroraCustomColorEnabled = prefs.getBoolean("aurora_custom_color_enabled", true),
            auroraColor1Argb = prefs.getLong("aurora_color_1", 0xFFFF7F8FL),
            auroraColor2Argb = prefs.getLong("aurora_color_2", 0xFF2FCBE6L),
            auroraColor3Argb = prefs.getLong("aurora_color_3", 0xFF8B7BFFL),
            wallpaperPath = prefs.getString("wallpaper_path", null),
            wallpaperIsVideo = prefs.getBoolean("wallpaper_is_video", false),
            wallpaperDim = prefs.getFloat("wallpaper_dim", 0f).coerceIn(0f, 0.85f),
            wallpaperBlurEnabled = prefs.getBoolean("wallpaper_blur_enabled", false),
            wallpaperBlurDp = prefs.getFloat("wallpaper_blur_dp", 12f).coerceIn(0f, 36f),
            cardBlurEnabled = prefs.getBoolean("card_blur_enabled", true),
            cardBlurDp = prefs.getFloat("card_blur_dp", 4f).coerceIn(0f, 32f),
            cardOpacity = prefs.getFloat("card_opacity", 0f).coerceIn(0f, 1.0f),
            subCardOpacity = prefs.getFloat("sub_card_opacity", 0.35f).coerceIn(0f, 1.0f),
            subCardBlurDp = prefs.getFloat("sub_card_blur_dp", 2f).coerceIn(0f, 32f),
            glassBlurDp = prefs.getFloat("glass_blur_dp", 0f).coerceIn(0f, 32f),
            heroCardEnabled = prefs.getBoolean("hero_card_enabled", true),
            heroMediaPath = prefs.getString("hero_media_path", null),
            heroMediaIsVideo = prefs.getBoolean("hero_media_is_video", false),
            heroCornerRadiusDp = prefs.getFloat("hero_corner_radius_dp", 22f).coerceIn(4f, 40f),
            heroWidthFraction = prefs.getFloat("hero_width_fraction", 1.0f).coerceIn(0.55f, 1.0f),
            heroHeightDp = prefs.getFloat("hero_height_dp", 160f).coerceIn(80f, 320f),
            customSaveDirUri = prefs.getString("custom_save_dir_uri", null),
            customSaveDirLabel = prefs.getString("custom_save_dir_label", null),
            tapEffectEnabled = prefs.getBoolean("tap_effect_enabled", true),
            tapEffectText = prefs.getString("tap_effect_text", "Lumina.") ?: "Lumina.",
            tapEffectImagePath = prefs.getString("tap_effect_image_path", null),
            confettiEnabled = prefs.getBoolean("confetti_enabled", true),
            hapticEnabled = prefs.getBoolean("haptic_enabled", true),
            accent = accent,
            monetEnabled = prefs.getBoolean("monet_enabled", Build.VERSION.SDK_INT >= Build.VERSION_CODES.S),
            language = language,
            defaultConnections = prefs.getInt("default_connections", 16).coerceIn(1, 512),
            globalSpeedLimitBytesPerSec = prefs.getLong("global_speed_limit", 0L).coerceAtLeast(0L),
            clipboardMonitorEnabled = prefs.getBoolean("clipboard_monitor", true),
            proxyType = proxyType,
            proxyHost = prefs.getString("proxy_host", "") ?: "",
            proxyPort = prefs.getInt("proxy_port", 7890).coerceIn(1, 65535),
            proxyNodesJson = prefs.getString("proxy_nodes_json", "[]") ?: "[]",
            activeNodeId = prefs.getString("active_node_id", null),
            githubProxyEnabled = prefs.getBoolean("github_proxy_enabled", false),
            githubProxyUrl = prefs.getString("github_proxy_url", "https://gh-proxy.com/") ?: "https://gh-proxy.com/",
            customGithubMirrors = prefs.getString("custom_github_mirrors", "")
                .orEmpty().split('\n').map { it.trim() }.filter { it.isNotBlank() }.distinct(),
            maskProxyAddress = prefs.getBoolean("mask_proxy_address", false),
            pageTransitionStyle = transitionStyle,
            pageTransitionSpeed = prefs.getFloat("page_transition_speed", 1.0f).coerceIn(0.4f, 2.5f),
            downloadProxyModesJson = prefs.getString("download_proxy_modes_json", "{}") ?: "{}",
            logRetentionDays = prefs.getInt("log_retention_days", 7).coerceIn(1, 30),
            hasRequestedInitialPermissions = prefs.getBoolean("has_requested_initial_perms", false),
            hiddenFromHomeIds = prefs.getStringSet("hidden_home_ids", emptySet())?.toSet() ?: emptySet(),
            recentClipboardLinks = prefs.getString("recent_clipboard_links", "")
                .orEmpty()
                .split('\n')
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .take(clipboardLimit),
            clipboardLinkLimit = clipboardLimit
        )
    }

    fun update(transform: (LuminaSettings) -> LuminaSettings) {
        _settings.update { current ->
            val next = transform(current)
            prefs.edit()
                .putString("theme_mode", next.themeMode.name)
                .putBoolean("pure_black_dark", next.pureBlackDark)
                .putBoolean("custom_color_enabled", next.customColorEnabled)
                .putLong("custom_color_argb", next.customColorArgb)
                .putBoolean("liquid_glass_enabled", next.liquidGlassEnabled)
                .putBoolean("dynamic_aurora_enabled", next.dynamicAuroraEnabled)
                .putFloat("aurora_speed", next.auroraSpeed)
                .putBoolean("aurora_custom_color_enabled", next.auroraCustomColorEnabled)
                .putLong("aurora_color_1", next.auroraColor1Argb)
                .putLong("aurora_color_2", next.auroraColor2Argb)
                .putLong("aurora_color_3", next.auroraColor3Argb)
                .putString("wallpaper_path", next.wallpaperPath)
                .putBoolean("wallpaper_is_video", next.wallpaperIsVideo)
                .putFloat("wallpaper_dim", next.wallpaperDim)
                .putBoolean("wallpaper_blur_enabled", next.wallpaperBlurEnabled)
                .putFloat("wallpaper_blur_dp", next.wallpaperBlurDp)
                .putBoolean("card_blur_enabled", next.cardBlurEnabled)
                .putFloat("card_blur_dp", next.cardBlurDp)
                .putFloat("card_opacity", next.cardOpacity)
                .putFloat("sub_card_opacity", next.subCardOpacity)
                .putFloat("sub_card_blur_dp", next.subCardBlurDp)
                .putFloat("glass_blur_dp", next.glassBlurDp)
                .putBoolean("hero_card_enabled", next.heroCardEnabled)
                .putString("hero_media_path", next.heroMediaPath)
                .putBoolean("hero_media_is_video", next.heroMediaIsVideo)
                .putFloat("hero_corner_radius_dp", next.heroCornerRadiusDp)
                .putFloat("hero_width_fraction", next.heroWidthFraction)
                .putFloat("hero_height_dp", next.heroHeightDp)
                .putString("custom_save_dir_uri", next.customSaveDirUri)
                .putString("custom_save_dir_label", next.customSaveDirLabel)
                .putBoolean("tap_effect_enabled", next.tapEffectEnabled)
                .putString("tap_effect_text", next.tapEffectText)
                .putString("tap_effect_image_path", next.tapEffectImagePath)
                .putBoolean("confetti_enabled", next.confettiEnabled)
                .putBoolean("haptic_enabled", next.hapticEnabled)
                .putString("accent", next.accent.name)
                .putBoolean("monet_enabled", next.monetEnabled)
                .putString("language", next.language.name)
                .putInt("default_connections", next.defaultConnections)
                .putLong("global_speed_limit", next.globalSpeedLimitBytesPerSec)
                .putBoolean("clipboard_monitor", next.clipboardMonitorEnabled)
                .putString("proxy_type", next.proxyType.name)
                .putString("proxy_host", next.proxyHost)
                .putInt("proxy_port", next.proxyPort)
                .putString("proxy_nodes_json", next.proxyNodesJson)
                .putString("active_node_id", next.activeNodeId)
                .putBoolean("github_proxy_enabled", next.githubProxyEnabled)
                .putString("github_proxy_url", next.githubProxyUrl)
                .putString("custom_github_mirrors", next.customGithubMirrors.joinToString("\n"))
                .putBoolean("mask_proxy_address", next.maskProxyAddress)
                .putString("page_transition_style", next.pageTransitionStyle.name)
                .putFloat("page_transition_speed", next.pageTransitionSpeed)
                .putString("download_proxy_modes_json", next.downloadProxyModesJson)
                .putInt("log_retention_days", next.logRetentionDays)
                .putBoolean("has_requested_initial_perms", next.hasRequestedInitialPermissions)
                .putStringSet("hidden_home_ids", next.hiddenFromHomeIds)
                .putString("recent_clipboard_links", next.recentClipboardLinks.take(next.clipboardLinkLimit).joinToString("\n"))
                .putInt("clipboard_link_limit", next.clipboardLinkLimit)
                .apply()
            next
        }
    }
}
