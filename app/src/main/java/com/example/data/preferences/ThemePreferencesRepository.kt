package com.example.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.WallpaperPreset
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "wesal_prefs")

class ThemePreferencesRepository(private val context: Context) {
    private val wallpaperPresetKey = stringPreferencesKey("wallpaper_preset")
    private val notificationsEnabledKey = booleanPreferencesKey("notifications_enabled")
    private val inAppSoundsEnabledKey = booleanPreferencesKey("in_app_sounds_enabled")
    private val autoBackupEnabledKey = booleanPreferencesKey("auto_backup_enabled")
    private val lastBackupMillisKey = longPreferencesKey("last_backup_millis")
    private val deviceSessionIdKey = stringPreferencesKey("device_session_id")

    val wallpaperPresetFlow: Flow<WallpaperPreset> = context.dataStore.data.map { prefs ->
        WallpaperPreset.fromRaw(prefs[wallpaperPresetKey])
    }

    val notificationsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[notificationsEnabledKey] ?: true
    }

    val inAppSoundsEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[inAppSoundsEnabledKey] ?: true
    }

    val autoBackupEnabledFlow: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[autoBackupEnabledKey] ?: true
    }

    val lastBackupMillisFlow: Flow<Long> = context.dataStore.data.map { prefs ->
        prefs[lastBackupMillisKey] ?: 0L
    }

    suspend fun getOrCreateDeviceSessionId(): String {
        val existing = context.dataStore.data.first()[deviceSessionIdKey]
        if (!existing.isNullOrBlank()) return existing
        val generated = "sess_${UUID.randomUUID().toString().replace("-", "").take(18)}"
        context.dataStore.edit { prefs ->
            prefs[deviceSessionIdKey] = generated
        }
        return generated
    }

    suspend fun setWallpaperPreset(preset: WallpaperPreset) {
        context.dataStore.edit { prefs ->
            prefs[wallpaperPresetKey] = preset.name
        }
    }

    suspend fun setNotificationsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[notificationsEnabledKey] = enabled
        }
    }

    suspend fun setInAppSoundsEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[inAppSoundsEnabledKey] = enabled
        }
    }

    suspend fun setAutoBackupEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[autoBackupEnabledKey] = enabled
        }
    }

    suspend fun setLastBackupMillis(millis: Long) {
        context.dataStore.edit { prefs ->
            prefs[lastBackupMillisKey] = millis
        }
    }
}
