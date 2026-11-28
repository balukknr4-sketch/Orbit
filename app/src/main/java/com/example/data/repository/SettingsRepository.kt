package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.BrowserSettings
import com.example.model.SearchEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.browserDataStore: DataStore<Preferences> by preferencesDataStore(name = "orbit_settings")

class SettingsRepository(private val context: Context) {
    private object Keys {
        val SEARCH_ENGINE = stringPreferencesKey("search_engine")
        val JAVASCRIPT_ENABLED = booleanPreferencesKey("javascript_enabled")
        val BLOCK_THIRD_PARTY_COOKIES = booleanPreferencesKey("block_third_party_cookies")
        val FORCE_DARK_WEB_PAGES = booleanPreferencesKey("force_dark_web_pages")
        val DO_NOT_TRACK = booleanPreferencesKey("do_not_track")
        val LITE_MODE_ENABLED = booleanPreferencesKey("lite_mode_enabled")
        val BLOCK_IMAGES = booleanPreferencesKey("block_images")
    }

    val settingsFlow: Flow<BrowserSettings> = context.browserDataStore.data.map { prefs ->
        val engineName = prefs[Keys.SEARCH_ENGINE] ?: SearchEngine.GOOGLE.name
        val engine = SearchEngine.entries.firstOrNull { it.name == engineName } ?: SearchEngine.GOOGLE
        BrowserSettings(
            searchEngine = engine,
            javaScriptEnabled = prefs[Keys.JAVASCRIPT_ENABLED] ?: true,
            blockThirdPartyCookies = prefs[Keys.BLOCK_THIRD_PARTY_COOKIES] ?: true,
            forceDarkWebPages = prefs[Keys.FORCE_DARK_WEB_PAGES] ?: false,
            doNotTrack = prefs[Keys.DO_NOT_TRACK] ?: true,
            liteModeEnabled = prefs[Keys.LITE_MODE_ENABLED] ?: true,
            blockImages = prefs[Keys.BLOCK_IMAGES] ?: false
        )
    }

    suspend fun setSearchEngine(engine: SearchEngine) {
        context.browserDataStore.edit { it[Keys.SEARCH_ENGINE] = engine.name }
    }

    suspend fun setJavaScriptEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.JAVASCRIPT_ENABLED] = enabled }
    }

    suspend fun setBlockThirdPartyCookies(blocked: Boolean) {
        context.browserDataStore.edit { it[Keys.BLOCK_THIRD_PARTY_COOKIES] = blocked }
    }

    suspend fun setForceDarkWebPages(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.FORCE_DARK_WEB_PAGES] = enabled }
    }

    suspend fun setDoNotTrack(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.DO_NOT_TRACK] = enabled }
    }

    suspend fun setLiteModeEnabled(enabled: Boolean) {
        context.browserDataStore.edit { it[Keys.LITE_MODE_ENABLED] = enabled }
    }

    suspend fun setBlockImages(blocked: Boolean) {
        context.browserDataStore.edit { it[Keys.BLOCK_IMAGES] = blocked }
    }
}
