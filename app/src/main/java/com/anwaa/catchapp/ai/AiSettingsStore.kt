package com.anwaa.catchapp.ai

import android.content.Context

class AiSettingsStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences("catch_ai", Context.MODE_PRIVATE)

    fun load(): AiConfig {
        val storedKey = SecureKeyStore.decrypt(prefs.getString(KEY_ENCRYPTED_API_KEY, null)).orEmpty()
        return AiConfig(
            enabled = prefs.getBoolean(KEY_ENABLED, false),
            autoProcess = prefs.getBoolean(KEY_AUTO_PROCESS, true),
            baseUrl = prefs.getString(KEY_BASE_URL, null)?.takeIf { it.isNotBlank() } ?: AiConfig.DEFAULT_BASE_URL,
            apiKey = storedKey,
            chatModel = prefs.getString(KEY_CHAT_MODEL, null)?.takeIf { it.isNotBlank() } ?: AiConfig.DEFAULT_CHAT_MODEL,
            transcriptionModel = prefs.getString(KEY_TRANSCRIBE_MODEL, null)?.takeIf { it.isNotBlank() } ?: AiConfig.DEFAULT_TRANSCRIBE_MODEL,
        )
    }

    fun save(
        enabled: Boolean,
        autoProcess: Boolean,
        baseUrl: String,
        chatModel: String,
        transcriptionModel: String,
        newApiKey: String?,
    ): AiConfig {
        val editor = prefs.edit()
        editor.putBoolean(KEY_ENABLED, enabled)
        editor.putBoolean(KEY_AUTO_PROCESS, autoProcess)
        editor.putString(KEY_BASE_URL, AiConfig.normalizeBaseUrl(baseUrl))
        editor.putString(KEY_CHAT_MODEL, chatModel.trim().ifBlank { AiConfig.DEFAULT_CHAT_MODEL })
        editor.putString(KEY_TRANSCRIBE_MODEL, transcriptionModel.trim().ifBlank { AiConfig.DEFAULT_TRANSCRIBE_MODEL })
        if (!newApiKey.isNullOrBlank()) {
            val encrypted = SecureKeyStore.encrypt(newApiKey.trim())
            if (encrypted != null) editor.putString(KEY_ENCRYPTED_API_KEY, encrypted)
        }
        editor.apply()
        return load()
    }

    fun clearKey(): AiConfig {
        prefs.edit()
            .remove(KEY_ENCRYPTED_API_KEY)
            .putBoolean(KEY_ENABLED, false)
            .apply()
        return load()
    }

    private companion object {
        const val KEY_ENABLED = "enabled"
        const val KEY_AUTO_PROCESS = "auto_process"
        const val KEY_BASE_URL = "base_url"
        const val KEY_CHAT_MODEL = "chat_model"
        const val KEY_TRANSCRIBE_MODEL = "transcribe_model"
        const val KEY_ENCRYPTED_API_KEY = "encrypted_api_key"
    }
}
