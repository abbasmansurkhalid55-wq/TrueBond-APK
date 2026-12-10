package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.settingsDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "truebond_settings"
)

class SettingsStore(private val context: Context) {

    private object Keys {
        val DARK_THEME = booleanPreferencesKey("dark_theme")
        val AUTO_PLAY_SHOTS = booleanPreferencesKey("auto_play_shots")
        val MUTE_SHOTS_BY_DEFAULT = booleanPreferencesKey("mute_shots_by_default")
        val NOTIFY_LIKES_COMMENTS = booleanPreferencesKey("notify_likes_comments")
        val NOTIFY_FRIEND_REQUESTS = booleanPreferencesKey("notify_friend_requests")
        val NOTIFY_CHAT_MESSAGES = booleanPreferencesKey("notify_chat_messages")
        val DEFAULT_POST_AUDIENCE = stringPreferencesKey("default_post_audience")
        val SHOW_STORIES_STRIP = booleanPreferencesKey("show_stories_strip")
        val COMPACT_POST_CARDS = booleanPreferencesKey("compact_post_cards")
        val SHOW_TRANSLATE_ON_POSTS = booleanPreferencesKey("show_translate_on_posts")
        val LANGUAGE_CODE = stringPreferencesKey("language_code")
        val LANGUAGE_NAME = stringPreferencesKey("language_name")
    }

    val settingsFlow: Flow<AppSettings> = context.settingsDataStore.data.map { prefs ->
        AppSettings(
            darkTheme = prefs[Keys.DARK_THEME] ?: false,
            autoPlayShots = prefs[Keys.AUTO_PLAY_SHOTS] ?: true,
            muteShotsByDefault = prefs[Keys.MUTE_SHOTS_BY_DEFAULT] ?: false,
            notifyLikesComments = prefs[Keys.NOTIFY_LIKES_COMMENTS] ?: true,
            notifyFriendRequests = prefs[Keys.NOTIFY_FRIEND_REQUESTS] ?: true,
            notifyChatMessages = prefs[Keys.NOTIFY_CHAT_MESSAGES] ?: true,
            defaultPostAudience = prefs[Keys.DEFAULT_POST_AUDIENCE] ?: "public",
            showStoriesStrip = prefs[Keys.SHOW_STORIES_STRIP] ?: true,
            compactPostCards = prefs[Keys.COMPACT_POST_CARDS] ?: false,
            showTranslateOnPosts = prefs[Keys.SHOW_TRANSLATE_ON_POSTS] ?: true,
            languageCode = prefs[Keys.LANGUAGE_CODE] ?: "en",
            languageName = prefs[Keys.LANGUAGE_NAME] ?: "English"
        )
    }

    suspend fun setDarkTheme(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.DARK_THEME] = enabled }
    }

    suspend fun setAutoPlayShots(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.AUTO_PLAY_SHOTS] = enabled }
    }

    suspend fun setMuteShotsByDefault(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.MUTE_SHOTS_BY_DEFAULT] = enabled }
    }

    suspend fun setNotifyLikesComments(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.NOTIFY_LIKES_COMMENTS] = enabled }
    }

    suspend fun setNotifyFriendRequests(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.NOTIFY_FRIEND_REQUESTS] = enabled }
    }

    suspend fun setNotifyChatMessages(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.NOTIFY_CHAT_MESSAGES] = enabled }
    }

    suspend fun setDefaultPostAudience(audience: String) {
        context.settingsDataStore.edit { it[Keys.DEFAULT_POST_AUDIENCE] = audience }
    }

    suspend fun setShowStoriesStrip(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_STORIES_STRIP] = enabled }
    }

    suspend fun setCompactPostCards(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.COMPACT_POST_CARDS] = enabled }
    }

    suspend fun setShowTranslateOnPosts(enabled: Boolean) {
        context.settingsDataStore.edit { it[Keys.SHOW_TRANSLATE_ON_POSTS] = enabled }
    }

    suspend fun setLanguage(code: String, name: String) {
        context.settingsDataStore.edit {
            it[Keys.LANGUAGE_CODE] = code
            it[Keys.LANGUAGE_NAME] = name
        }
    }
}
