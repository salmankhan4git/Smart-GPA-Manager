package com.salman.gpamanager.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.salman.gpamanager.domain.model.AppThemeMode
import com.salman.gpamanager.domain.model.UserPreferencesState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "smart_gpa_prefs")

class UserPreferencesDataStore(private val context: Context) {
    private object Keys {
        val ACTIVE_USER_ID = longPreferencesKey("active_user_id")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLORS = booleanPreferencesKey("use_dynamic_colors")
        val GPA_DECIMAL_PLACES = intPreferencesKey("gpa_decimal_places")
        val COMPACT_DASHBOARD = booleanPreferencesKey("compact_dashboard")
        val ASSISTANT_FAB_Y_RATIO = androidx.datastore.preferences.core.floatPreferencesKey("assistant_fab_y_ratio")
        val REMEMBERED_ACCOUNTS_JSON = stringPreferencesKey("remembered_accounts_json")
        val HAS_SEEN_ASSISTANT_GUIDE = booleanPreferencesKey("has_seen_assistant_guide")
    }

    private val json = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    val activeUserId: Flow<Long?> = context.dataStore.data.map { prefs ->
        prefs[Keys.ACTIVE_USER_ID]?.takeIf { it > 0L }
    }

    val hasSeenAssistantGuide: Flow<Boolean> = context.dataStore.data.map { prefs ->
        prefs[Keys.HAS_SEEN_ASSISTANT_GUIDE] ?: false
    }

    val rememberedAccounts: Flow<List<com.salman.gpamanager.domain.model.RememberedAccount>> = context.dataStore.data.map { prefs ->
        val raw = prefs[Keys.REMEMBERED_ACCOUNTS_JSON]
        if (raw.isNullOrBlank()) emptyList()
        else runCatching { json.decodeFromString<List<com.salman.gpamanager.domain.model.RememberedAccount>>(raw) }.getOrDefault(emptyList())
            .sortedByDescending { it.lastLoginMillis }
    }

    val userPreferences: Flow<UserPreferencesState> = context.dataStore.data.map { prefs ->
        val theme = prefs[Keys.THEME_MODE]?.let {
            runCatching { AppThemeMode.valueOf(it) }.getOrNull()
        } ?: AppThemeMode.SYSTEM

        UserPreferencesState(
            themeMode = theme,
            useDynamicColors = prefs[Keys.USE_DYNAMIC_COLORS] ?: false,
            gpaDecimalPlaces = (prefs[Keys.GPA_DECIMAL_PLACES] ?: 2).coerceIn(2, 3),
            compactDashboard = prefs[Keys.COMPACT_DASHBOARD] ?: false,
            assistantFabYRatio = prefs[Keys.ASSISTANT_FAB_Y_RATIO] ?: 0.78f
        )
    }

    suspend fun saveRememberedAccount(email: String, displayName: String) {
        val cleanEmail = email.trim().lowercase()
        if (cleanEmail.isBlank()) return
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.REMEMBERED_ACCOUNTS_JSON]
            val current = if (raw.isNullOrBlank()) emptyList()
            else runCatching { json.decodeFromString<List<com.salman.gpamanager.domain.model.RememberedAccount>>(raw) }.getOrDefault(emptyList())

            val filtered = current.filterNot { it.email.equals(cleanEmail, ignoreCase = true) }
            val updated = (listOf(
                com.salman.gpamanager.domain.model.RememberedAccount(
                    email = cleanEmail,
                    displayName = displayName.ifBlank { cleanEmail.substringBefore("@") },
                    lastLoginMillis = System.currentTimeMillis()
                )
            ) + filtered).take(5)

            prefs[Keys.REMEMBERED_ACCOUNTS_JSON] = json.encodeToString(updated)
        }
    }

    suspend fun removeRememberedAccount(email: String) {
        val cleanEmail = email.trim().lowercase()
        context.dataStore.edit { prefs ->
            val raw = prefs[Keys.REMEMBERED_ACCOUNTS_JSON]
            if (raw.isNullOrBlank()) return@edit
            val current = runCatching { json.decodeFromString<List<com.salman.gpamanager.domain.model.RememberedAccount>>(raw) }.getOrDefault(emptyList())
            val updated = current.filterNot { it.email.equals(cleanEmail, ignoreCase = true) }
            if (updated.isEmpty()) {
                prefs.remove(Keys.REMEMBERED_ACCOUNTS_JSON)
            } else {
                prefs[Keys.REMEMBERED_ACCOUNTS_JSON] = json.encodeToString(updated)
            }
        }
    }

    suspend fun setActiveUserId(userId: Long?) {
        context.dataStore.edit { prefs ->
            if (userId == null || userId <= 0L) {
                prefs.remove(Keys.ACTIVE_USER_ID)
            } else {
                prefs[Keys.ACTIVE_USER_ID] = userId
            }
        }
    }

    suspend fun setThemeMode(mode: AppThemeMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = mode.name
        }
    }

    suspend fun setUseDynamicColors(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_DYNAMIC_COLORS] = enabled
        }
    }

    suspend fun setGpaDecimalPlaces(places: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.GPA_DECIMAL_PLACES] = places.coerceIn(2, 3)
        }
    }

    suspend fun setCompactDashboard(compact: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.COMPACT_DASHBOARD] = compact
        }
    }

    suspend fun setAssistantFabYRatio(ratio: Float) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ASSISTANT_FAB_Y_RATIO] = ratio.coerceIn(0.1f, 0.9f)
        }
    }

    suspend fun setHasSeenAssistantGuide(seen: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.HAS_SEEN_ASSISTANT_GUIDE] = seen
        }
    }
}
