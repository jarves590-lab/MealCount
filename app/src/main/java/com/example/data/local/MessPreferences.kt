package com.example.data.local

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.domain.AppLanguage
import com.example.domain.MessDateUtils
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.messPreferencesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "mess_hisab_prefs"
)

class MessPreferences(private val context: Context) {
    private object Keys {
        val LANGUAGE = stringPreferencesKey("app_language")
        val SELECTED_MONTH = stringPreferencesKey("selected_month")
        val SAMPLE_DATA_SEEDED = booleanPreferencesKey("sample_data_seeded")
        val IS_SAMPLE_BANNER_VISIBLE = booleanPreferencesKey("is_sample_banner_visible")
        val CUSTOM_7_NAMES_MIGRATED = booleanPreferencesKey("custom_7_names_migrated")
        val NEUTRAL_RESET_V1_APPLIED = booleanPreferencesKey("neutral_reset_v1_applied")
    }

    val languageFlow: Flow<AppLanguage> = context.messPreferencesDataStore.data.map { prefs ->
        AppLanguage.fromCode(prefs[Keys.LANGUAGE])
    }

    val selectedMonthFlow: Flow<String> = context.messPreferencesDataStore.data.map { prefs ->
        prefs[Keys.SELECTED_MONTH] ?: MessDateUtils.currentMonthKey()
    }

    val isSampleBannerVisibleFlow: Flow<Boolean> = context.messPreferencesDataStore.data.map { prefs ->
        prefs[Keys.IS_SAMPLE_BANNER_VISIBLE] ?: true
    }

    suspend fun hasSeededInitialData(): Boolean {
        val prefs = context.messPreferencesDataStore.data.first()
        return prefs[Keys.SAMPLE_DATA_SEEDED] ?: false
    }

    suspend fun hasAppliedCustom7Names(): Boolean {
        val prefs = context.messPreferencesDataStore.data.first()
        return prefs[Keys.CUSTOM_7_NAMES_MIGRATED] ?: false
    }

    suspend fun markCustom7NamesApplied() {
        context.messPreferencesDataStore.edit { prefs ->
            prefs[Keys.CUSTOM_7_NAMES_MIGRATED] = true
        }
    }

    suspend fun hasAppliedNeutralResetV1(): Boolean {
        val prefs = context.messPreferencesDataStore.data.first()
        return prefs[Keys.NEUTRAL_RESET_V1_APPLIED] ?: false
    }

    suspend fun markNeutralResetV1Applied() {
        context.messPreferencesDataStore.edit { prefs ->
            prefs[Keys.NEUTRAL_RESET_V1_APPLIED] = true
        }
    }

    suspend fun markInitialDataSeeded(isSampleActive: Boolean) {
        context.messPreferencesDataStore.edit { prefs ->
            prefs[Keys.SAMPLE_DATA_SEEDED] = true
            prefs[Keys.IS_SAMPLE_BANNER_VISIBLE] = isSampleActive
            prefs[Keys.CUSTOM_7_NAMES_MIGRATED] = true
        }
    }

    suspend fun setSampleBannerVisible(visible: Boolean) {
        context.messPreferencesDataStore.edit { prefs ->
            prefs[Keys.IS_SAMPLE_BANNER_VISIBLE] = visible
        }
    }

    suspend fun setLanguage(language: AppLanguage) {
        context.messPreferencesDataStore.edit { prefs ->
            prefs[Keys.LANGUAGE] = language.code
        }
    }

    suspend fun setSelectedMonth(monthKey: String) {
        context.messPreferencesDataStore.edit { prefs ->
            prefs[Keys.SELECTED_MONTH] = monthKey
        }
    }
}
