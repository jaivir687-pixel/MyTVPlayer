package com.example.mytvplayer.util

import android.content.Context

object MyListManager {
    private const val PREFS_NAME = "mytv_my_list"
    private const val KEY_IDS = "saved_movie_ids"

    fun ids(context: Context): Set<String> = context
        .getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        .getStringSet(KEY_IDS, emptySet())
        ?.toSet() ?: emptySet()

    fun toggle(context: Context, id: String): Set<String> {
        val updated = ids(context).toMutableSet()
        if (!updated.add(id)) updated.remove(id)
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit().putStringSet(KEY_IDS, updated).apply()
        return updated
    }
}
