package com.sanddogfx.sdsound

import android.content.SharedPreferences
import androidx.core.content.edit
import com.sanddogfx.sdsound.core.KeyValueStore

class SharedPrefsStore(private val prefs: SharedPreferences) : KeyValueStore {
    override fun getString(key: String): String? = prefs.getString(key, null)
    override fun putString(key: String, value: String?) = prefs.edit {
        if (value == null) remove(key) else putString(key, value)
    }
    override fun keys(): Set<String> = prefs.all.keys
}
