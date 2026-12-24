package com.anwaa.catchapp.data

import android.content.Context
import android.content.SharedPreferences

class CatchPrefs(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences("catch_prefs", Context.MODE_PRIVATE)

    var quietHoursEnabled: Boolean
        get() = prefs.getBoolean(KEY_QUIET_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_QUIET_ENABLED, value).apply()

    var quietStartMinute: Int
        get() = prefs.getInt(KEY_QUIET_START, 22 * 60)
        set(value) = prefs.edit().putInt(KEY_QUIET_START, value.coerceIn(0, 1439)).apply()

    var quietEndMinute: Int
        get() = prefs.getInt(KEY_QUIET_END, 7 * 60)
        set(value) = prefs.edit().putInt(KEY_QUIET_END, value.coerceIn(0, 1439)).apply()

    var dismissedResurfaceKey: String?
        get() = prefs.getString(KEY_DISMISSED_RESURFACE, null)
        set(value) = prefs.edit().putString(KEY_DISMISSED_RESURFACE, value).apply()

    var exactAlarmPromptSeen: Boolean
        get() = prefs.getBoolean(KEY_EXACT_PROMPT_SEEN, false)
        set(value) = prefs.edit().putBoolean(KEY_EXACT_PROMPT_SEEN, value).apply()

    var dailyBriefEnabled: Boolean
        get() = prefs.getBoolean(KEY_DAILY_BRIEF_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_DAILY_BRIEF_ENABLED, value).apply()

    var dailyBriefMinute: Int
        get() = prefs.getInt(KEY_DAILY_BRIEF_MINUTE, 8 * 60)
        set(value) = prefs.edit().putInt(KEY_DAILY_BRIEF_MINUTE, value.coerceIn(0, 1439)).apply()

    var eveningPromptEnabled: Boolean
        get() = prefs.getBoolean(KEY_EVENING_PROMPT_ENABLED, false)
        set(value) = prefs.edit().putBoolean(KEY_EVENING_PROMPT_ENABLED, value).apply()

    var eveningPromptMinute: Int
        get() = prefs.getInt(KEY_EVENING_PROMPT_MINUTE, 21 * 60)
        set(value) = prefs.edit().putInt(KEY_EVENING_PROMPT_MINUTE, value.coerceIn(0, 1439)).apply()

    var lastBackupAt: Long
        get() = prefs.getLong(KEY_LAST_BACKUP, 0L)
        set(value) = prefs.edit().putLong(KEY_LAST_BACKUP, value).apply()

    private companion object {
        const val KEY_QUIET_ENABLED = "quiet_hours_enabled"
        const val KEY_QUIET_START = "quiet_start_minute"
        const val KEY_QUIET_END = "quiet_end_minute"
        const val KEY_DISMISSED_RESURFACE = "dismissed_resurface_key"
        const val KEY_EXACT_PROMPT_SEEN = "exact_alarm_prompt_seen"
        const val KEY_DAILY_BRIEF_ENABLED = "daily_brief_enabled"
        const val KEY_DAILY_BRIEF_MINUTE = "daily_brief_minute"
        const val KEY_EVENING_PROMPT_ENABLED = "evening_prompt_enabled"
        const val KEY_EVENING_PROMPT_MINUTE = "evening_prompt_minute"
        const val KEY_LAST_BACKUP = "last_backup_at"
    }
}
