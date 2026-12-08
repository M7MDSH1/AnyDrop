package com.anydrop.app.data.repository

import android.content.Context
import com.anydrop.app.engine.YtDlpEngine.FormatInfo
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import org.json.JSONArray

/**
 * Persists the deck's working session (last URL, fetched format list, selected
 * format), the last active bottom-nav tab, and the last played media id, so a
 * closed or killed app reopens looking the way the user left it. SharedPreferences
 * (not DataStore) so the last tab is readable synchronously for the NavHost
 * start destination.
 */
@Singleton
class DeckSessionRepository @Inject constructor(
    @ApplicationContext context: Context
) {
    private val prefs = context.getSharedPreferences("anydrop_deck_session", Context.MODE_PRIVATE)

    fun lastUrl(): String = prefs.getString(KEY_URL, "").orEmpty()

    fun saveUrl(url: String) {
        prefs.edit().putString(KEY_URL, url).apply()
    }

    /** Persist URL + the freshly fetched format list (raw, uncapped) + selection + the page's title. */
    fun saveSession(
        url: String, formats: List<FormatInfo>, selectedFormatId: String, title: String = "", uploader: String = ""
    ) {
        prefs.edit()
            .putString(KEY_URL, url)
            .putString(KEY_FORMATS, formatsToJson(formats))
            .putString(KEY_SELECTED_ID, selectedFormatId)
            .putString(KEY_TITLE, title)
            .putString(KEY_UPLOADER, uploader)
            .apply()
    }

    fun lastTitle(): String = prefs.getString(KEY_TITLE, "").orEmpty()

    /** Who made the fetched video (goes on the download as its creator / a song's artist). */
    fun lastUploader(): String = prefs.getString(KEY_UPLOADER, "").orEmpty()

    fun loadFormats(): List<FormatInfo> {
        val raw = prefs.getString(KEY_FORMATS, "").orEmpty()
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            List(arr.length()) { i -> FormatJson.fromJson(arr.getJSONObject(i)) }
        }.getOrDefault(emptyList())
    }

    fun selectedFormatId(): String = prefs.getString(KEY_SELECTED_ID, "").orEmpty()

    fun lastTab(default: String): String = prefs.getString(KEY_LAST_TAB, default) ?: default

    fun saveTab(route: String) {
        prefs.edit().putString(KEY_LAST_TAB, route).apply()
    }

    fun lastPlayedMediaId(): String = prefs.getString(KEY_LAST_PLAYED, "").orEmpty()

    fun saveLastPlayedMediaId(mediaId: String) {
        prefs.edit().putString(KEY_LAST_PLAYED, mediaId).apply()
    }

    /** Whether [link] is the one that opened the app's task [taskId] (see [saveTaskLink]). */
    fun isTaskLink(taskId: Int, link: String): Boolean = prefs.getString(KEY_TASK_LINK, null) == taskLinkKey(taskId, link)

    /**
     * Remembers the link that opened task [taskId]: a task keeps the intent it was started with, and
     * after an app update the system starts the screen afresh from it, with no saved state. A hash, no address.
     */
    fun saveTaskLink(taskId: Int, link: String) {
        prefs.edit().putString(KEY_TASK_LINK, taskLinkKey(taskId, link)).apply()
    }

    companion object {
        private const val KEY_URL = "last_url"
        private const val KEY_FORMATS = "last_formats"
        private const val KEY_SELECTED_ID = "last_selected_format"
        private const val KEY_TITLE = "last_title"
        private const val KEY_UPLOADER = "last_uploader"
        private const val KEY_LAST_TAB = "last_tab"
        private const val KEY_LAST_PLAYED = "last_played_media"
        private const val KEY_TASK_LINK = "task_link"

        internal fun taskLinkKey(taskId: Int, link: String) = "$taskId:${link.hashCode()}"

        private fun formatsToJson(formats: List<FormatInfo>): String =
            JSONArray().apply { formats.forEach { put(FormatJson.toJson(it)) } }.toString()
    }
}