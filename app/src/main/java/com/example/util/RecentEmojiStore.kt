package com.example.util

import android.content.Context
import org.json.JSONArray

/**
 * Persists the user's recently used emojis locally in SharedPreferences for instant display
 * inside the Telegram-style emoji drawer.
 */
object RecentEmojiStore {
    private const val PREFS_NAME = "famichat_emoji_prefs"
    private const val KEY_RECENT_EMOJIS = "recent_emojis_json"
    const val MAX_RECENTS = 24

    fun load(context: Context): List<String> {
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = sp.getString(KEY_RECENT_EMOJIS, null)
        val decoded = decodeList(raw)
        return if (decoded.isNotEmpty()) decoded else EmojiCatalog.DefaultRecentEmojis
    }

    fun record(context: Context, emoji: String): List<String> {
        if (emoji.isBlank()) return load(context)
        val current = load(context)
        val updated = mergeRecent(current, emoji)
        val sp = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        sp.edit().putString(KEY_RECENT_EMOJIS, encodeList(updated)).apply()
        return updated
    }

    internal fun mergeRecent(current: List<String>, emoji: String): List<String> {
        if (emoji.isBlank()) return current
        val next = ArrayList<String>(MAX_RECENTS)
        next.add(emoji)
        for (item in current) {
            if (item != emoji && item.isNotBlank()) {
                next.add(item)
                if (next.size >= MAX_RECENTS) break
            }
        }
        return next
    }

    private fun encodeList(items: List<String>): String {
        val arr = JSONArray()
        items.forEach { arr.put(it) }
        return arr.toString()
    }

    private fun decodeList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val value = arr.optString(i, "").trim()
                    if (value.isNotBlank()) add(value)
                }
            }
        }.getOrDefault(emptyList())
    }
}
