package com.codenong.xiaozhi.data

import android.content.Context
import com.codenong.xiaozhi.model.DeviceIdentity
import java.security.SecureRandom
import java.util.UUID

class DeviceIdentityStore(context: Context) {

    private val prefs = context.getSharedPreferences("xiaozhi_identity", Context.MODE_PRIVATE)

    fun getIdentity(): DeviceIdentity {
        val clientId = prefs.getString(KEY_CLIENT_ID, null) ?: UUID.randomUUID().toString().also {
            prefs.edit().putString(KEY_CLIENT_ID, it).apply()
        }
        val deviceId = prefs.getString(KEY_DEVICE_ID, null) ?: generateVirtualMac().also {
            prefs.edit().putString(KEY_DEVICE_ID, it).apply()
        }
        val otaUrl = prefs.getString(KEY_OTA_URL, DEFAULT_OTA_URL) ?: DEFAULT_OTA_URL
        return DeviceIdentity(deviceId = deviceId, clientId = clientId, otaUrl = otaUrl)
    }

    fun updateOtaUrl(url: String) {
        val normalized = url.trim().ifEmpty { DEFAULT_OTA_URL }
        prefs.edit().putString(KEY_OTA_URL, normalized).apply()
    }

    fun getSelectedWakeWord(): String? = prefs.getString(KEY_WAKE_WORD, null)

    fun setSelectedWakeWord(wakeWord: String?) {
        if (wakeWord.isNullOrBlank()) {
            prefs.edit().remove(KEY_WAKE_WORD).apply()
        } else {
            prefs.edit().putString(KEY_WAKE_WORD, wakeWord).apply()
        }
    }

    fun getCustomExitWord(): String = prefs.getString(KEY_CUSTOM_EXIT_WORD, DEFAULT_EXIT_WORD) ?: DEFAULT_EXIT_WORD

    fun setCustomExitWord(exitWord: String?) {
        val clean = exitWord?.trim().orEmpty()
        if (clean.isEmpty()) {
            prefs.edit().remove(KEY_CUSTOM_EXIT_WORD).apply()
        } else {
            prefs.edit().putString(KEY_CUSTOM_EXIT_WORD, clean).apply()
        }
    }

    fun getCustomWakeTokens(): String = prefs.getString(KEY_CUSTOM_WAKE_TOKENS, "") ?: ""

    fun setCustomWakeTokens(tokens: String?) {
        val clean = tokens?.trim().orEmpty()
        if (clean.isEmpty()) {
            prefs.edit().remove(KEY_CUSTOM_WAKE_TOKENS).apply()
        } else {
            prefs.edit().putString(KEY_CUSTOM_WAKE_TOKENS, clean).apply()
        }
    }

    fun getCustomExitTokens(): String = prefs.getString(KEY_CUSTOM_EXIT_TOKENS, "") ?: ""

    fun setCustomExitTokens(tokens: String?) {
        val clean = tokens?.trim().orEmpty()
        if (clean.isEmpty()) {
            prefs.edit().remove(KEY_CUSTOM_EXIT_TOKENS).apply()
        } else {
            prefs.edit().putString(KEY_CUSTOM_EXIT_TOKENS, clean).apply()
        }
    }

    fun getUpdateCheckUrl(): String =
        prefs.getString(KEY_UPDATE_URL, DEFAULT_UPDATE_URL)?.ifBlank { DEFAULT_UPDATE_URL } ?: DEFAULT_UPDATE_URL

    fun getGuideUrl(): String =
        prefs.getString(KEY_GUIDE_URL, DEFAULT_GUIDE_URL)?.ifBlank { DEFAULT_GUIDE_URL } ?: DEFAULT_GUIDE_URL

    fun setUpdateCheckUrl(url: String) {
        prefs.edit().putString(KEY_UPDATE_URL, url.trim()).apply()
    }

    fun setGuideUrl(url: String) {
        prefs.edit().putString(KEY_GUIDE_URL, url.trim()).apply()
    }

    fun hasSeenGuide(): Boolean = prefs.getBoolean(KEY_GUIDE_SEEN, false)

    fun setGuideSeen(seen: Boolean = true) {
        prefs.edit().putBoolean(KEY_GUIDE_SEEN, seen).apply()
    }

    fun getMusicDuckThreshold(): Int =
        prefs.getInt(KEY_MUSIC_DUCK_THRESHOLD, DEFAULT_MUSIC_DUCK_THRESHOLD).coerceIn(100, 1500)

    fun setMusicDuckThreshold(threshold: Int) {
        prefs.edit().putInt(KEY_MUSIC_DUCK_THRESHOLD, threshold.coerceIn(100, 1500)).apply()
    }

    fun getMusicDuckVolumePercent(): Int =
        prefs.getInt(KEY_MUSIC_DUCK_VOLUME_PERCENT, DEFAULT_MUSIC_DUCK_VOLUME_PERCENT).coerceIn(5, 50)

    fun setMusicDuckVolumePercent(percent: Int) {
        prefs.edit().putInt(KEY_MUSIC_DUCK_VOLUME_PERCENT, percent.coerceIn(5, 50)).apply()
    }

    fun isPowerSaveEnabled(): Boolean = prefs.getBoolean(KEY_POWER_SAVE_ENABLED, false)

    fun setPowerSaveEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_POWER_SAVE_ENABLED, enabled).apply()
    }

    private fun generateVirtualMac(): String {
        val random = SecureRandom()
        val bytes = ByteArray(6)
        random.nextBytes(bytes)
        // Locally administered unicast MAC: bit 1 = 1, bit 0 = 0
        bytes[0] = ((bytes[0].toInt() and 0xFC) or 0x02).toByte()
        return bytes.joinToString(":") { "%02x".format(it) }
    }

    companion object {
        const val DEFAULT_OTA_URL = "https://api.tenclass.net/xiaozhi/ota/"
        const val DEFAULT_UPDATE_URL = "https://xiaozhi-android.pages.dev/version.json"
        const val DEFAULT_GUIDE_URL = "https://xiaozhi-android.pages.dev/guide.html" // 留空也可，会自动按 updateUrl 同目录推导
        private const val KEY_CLIENT_ID = "client_id"
        private const val KEY_DEVICE_ID = "device_id"
        private const val KEY_OTA_URL = "ota_url"
        private const val KEY_WAKE_WORD = "selected_wake_word"
        private const val KEY_UPDATE_URL = "update_check_url"
        private const val KEY_GUIDE_URL = "guide_url"
        private const val KEY_GUIDE_SEEN = "guide_seen"
        private const val KEY_POWER_SAVE_ENABLED = "power_save_enabled"
        private const val KEY_MUSIC_DUCK_THRESHOLD = "music_duck_threshold"
        const val DEFAULT_MUSIC_DUCK_THRESHOLD = 300
        private const val KEY_MUSIC_DUCK_VOLUME_PERCENT = "music_duck_volume_percent"
        const val DEFAULT_MUSIC_DUCK_VOLUME_PERCENT = 15
        private const val KEY_CUSTOM_EXIT_WORD = "custom_exit_word"
        private const val KEY_CUSTOM_WAKE_TOKENS = "custom_wake_tokens"
        private const val KEY_CUSTOM_EXIT_TOKENS = "custom_exit_tokens"
        const val DEFAULT_EXIT_WORD = "小智退下"
    }
}
