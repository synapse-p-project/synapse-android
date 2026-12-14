package com.example.synapse.feature.auth

import android.content.SharedPreferences

// Call under the file lock. Android updates the in-memory map even when disk commit fails.
internal fun SharedPreferences.Editor.persist(file: SharedPreferences): Boolean {
    val before = runCatching { file.all }.getOrNull()
    if (runCatching { commit() }.getOrDefault(false)) return true
    if (before != null) runCatching {
        val after = file.all
        val undo = file.edit()
        for (key in before.keys + after.keys) {
            if (before[key] == after[key]) continue
            when (val value = before[key]) {
                null -> undo.remove(key)
                is String -> undo.putString(key, value)
                is Boolean -> undo.putBoolean(key, value)
                is Long -> undo.putLong(key, value)
                is Int -> undo.putInt(key, value)
                is Float -> undo.putFloat(key, value)
                is Set<*> -> undo.putStringSet(key, value.filterIsInstance<String>().toSet())
            }
        }
        undo.commit()
    }
    return false
}
