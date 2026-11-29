package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import java.io.IOException

private const val RECENT_SEARCHES_STORE_NAME = "lumina_recent_searches"
private const val MAX_RECENT_SEARCHES = 10
private const val MAX_QUERY_LENGTH = 60

private val Context.recentSearchesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = RECENT_SEARCHES_STORE_NAME
)

/**
 * Local Jetpack Preferences DataStore manager for persisting recent search queries on-device.
 * Scoped per user account ID and stored in most-recently-used order.
 */
class RecentSearchesStore(private val context: Context) {

    private fun keyForUser(userId: String): Preferences.Key<String> {
        val safeScope = userId.trim().ifBlank { "default" }
        return stringPreferencesKey("recent_searches_v1_$safeScope")
    }

    fun observeRecentSearches(userId: String): Flow<List<String>> {
        val prefKey = keyForUser(userId)
        return context.recentSearchesDataStore.data
            .catch { error ->
                if (error is IOException) {
                    emit(emptyPreferences())
                } else {
                    throw error
                }
            }
            .map { prefs ->
                decodeQueries(prefs[prefKey])
            }
    }

    suspend fun addRecentSearch(userId: String, rawQuery: String) {
        val cleaned = rawQuery.trim().take(MAX_QUERY_LENGTH)
        if (cleaned.isBlank()) return
        val prefKey = keyForUser(userId)
        context.recentSearchesDataStore.edit { prefs ->
            val current = decodeQueries(prefs[prefKey]).toMutableList()
            current.removeAll { it.equals(cleaned, ignoreCase = true) }
            current.add(0, cleaned)
            prefs[prefKey] = encodeQueries(current.take(MAX_RECENT_SEARCHES))
        }
    }

    suspend fun removeRecentSearch(userId: String, rawQuery: String) {
        val cleaned = rawQuery.trim()
        if (cleaned.isBlank()) return
        val prefKey = keyForUser(userId)
        context.recentSearchesDataStore.edit { prefs ->
            val updated = decodeQueries(prefs[prefKey])
                .filterNot { it.equals(cleaned, ignoreCase = true) }
            if (updated.isEmpty()) {
                prefs.remove(prefKey)
            } else {
                prefs[prefKey] = encodeQueries(updated)
            }
        }
    }

    suspend fun clearRecentSearches(userId: String) {
        val prefKey = keyForUser(userId)
        context.recentSearchesDataStore.edit { prefs ->
            prefs.remove(prefKey)
        }
    }

    private fun encodeQueries(queries: List<String>): String {
        val array = JSONArray()
        queries.forEach { array.put(it) }
        return array.toString()
    }

    private fun decodeQueries(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList {
                for (i in 0 until array.length()) {
                    val value = array.optString(i, "").trim()
                    if (value.isNotBlank()) {
                        add(value)
                    }
                }
            }.take(MAX_RECENT_SEARCHES)
        } catch (_: Exception) {
            emptyList()
        }
    }
}
