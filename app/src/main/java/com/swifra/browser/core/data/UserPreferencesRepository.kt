package com.swifra.browser.core.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.swifraDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "swifra_user_preferences"
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class SearchEngine(val displayName: String, val searchUrlTemplate: String) {
    GOOGLE("Google", "https://www.google.com/search?q=%s"),
    DUCKDUCKGO("DuckDuckGo", "https://duckduckgo.com/?q=%s"),
    BING("Bing", "https://www.bing.com/search?q=%s"),
    BRAVE("Brave Search", "https://search.brave.com/search?q=%s")
}

data class UserPreferences(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val amoledDarkEnabled: Boolean = true,
    val forceWebDarkEnabled: Boolean = true,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val adBlockEnabled: Boolean = true,
    val syncBookmarks: Boolean = true,
    val syncHistory: Boolean = true,
    val syncTabs: Boolean = true,
    val syncSettings: Boolean = true,
    val syncPasswords: Boolean = false
)

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val AMOLED_DARK = booleanPreferencesKey("amoled_dark")
        val FORCE_WEB_DARK = booleanPreferencesKey("force_web_dark")
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val ADBLOCK_ENABLED = booleanPreferencesKey("adblock_enabled")
        val SYNC_BOOKMARKS = booleanPreferencesKey("sync_bookmarks")
        val SYNC_HISTORY = booleanPreferencesKey("sync_history")
        val SYNC_TABS = booleanPreferencesKey("sync_tabs")
        val SYNC_SETTINGS = booleanPreferencesKey("sync_settings")
        val SYNC_PASSWORDS = booleanPreferencesKey("sync_passwords")
        val SAVED_TABS_JSON = stringPreferencesKey("saved_tabs_json")
    }

    val preferencesFlow: Flow<UserPreferences> = context.swifraDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { runCatching { ThemeMode.valueOf(it) }.getOrNull() }
                ?: ThemeMode.DARK,
            amoledDarkEnabled = prefs[Keys.AMOLED_DARK] ?: true,
            forceWebDarkEnabled = prefs[Keys.FORCE_WEB_DARK] ?: true,
            searchEngine = prefs[Keys.SEARCH_ENGINE]?.let { runCatching { SearchEngine.valueOf(it) }.getOrNull() }
                ?: SearchEngine.GOOGLE,
            adBlockEnabled = prefs[Keys.ADBLOCK_ENABLED] ?: true,
            syncBookmarks = prefs[Keys.SYNC_BOOKMARKS] ?: true,
            syncHistory = prefs[Keys.SYNC_HISTORY] ?: true,
            syncTabs = prefs[Keys.SYNC_TABS] ?: true,
            syncSettings = prefs[Keys.SYNC_SETTINGS] ?: true,
            syncPasswords = prefs[Keys.SYNC_PASSWORDS] ?: false
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.swifraDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAmoledDark(enabled: Boolean) {
        context.swifraDataStore.edit { it[Keys.AMOLED_DARK] = enabled }
    }

    suspend fun setForceWebDark(enabled: Boolean) {
        context.swifraDataStore.edit { it[Keys.FORCE_WEB_DARK] = enabled }
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.swifraDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun setAdBlockEnabled(enabled: Boolean) {
        context.swifraDataStore.edit { it[Keys.ADBLOCK_ENABLED] = enabled }
    }

    suspend fun updateSyncToggles(
        bookmarks: Boolean? = null,
        history: Boolean? = null,
        tabs: Boolean? = null,
        settings: Boolean? = null,
        passwords: Boolean? = null
    ) {
        context.swifraDataStore.edit { prefs ->
            bookmarks?.let { prefs[Keys.SYNC_BOOKMARKS] = it }
            history?.let { prefs[Keys.SYNC_HISTORY] = it }
            tabs?.let { prefs[Keys.SYNC_TABS] = it }
            settings?.let { prefs[Keys.SYNC_SETTINGS] = it }
            passwords?.let { prefs[Keys.SYNC_PASSWORDS] = it }
        }
    }

    suspend fun getSavedTabsJson(): String? =
        context.swifraDataStore.data.first()[Keys.SAVED_TABS_JSON]

    suspend fun saveTabsJson(json: String) {
        context.swifraDataStore.edit { it[Keys.SAVED_TABS_JSON] = json }
    }
}
