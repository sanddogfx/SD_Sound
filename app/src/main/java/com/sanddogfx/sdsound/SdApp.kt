package com.sanddogfx.sdsound

import android.app.Application
import android.content.Context
import com.sanddogfx.sdsound.core.BookmarkRepository
import com.sanddogfx.sdsound.core.KeyValueStore
import com.sanddogfx.sdsound.core.LibraryStore
import com.sanddogfx.sdsound.core.ListeningHistory
import com.sanddogfx.sdsound.core.PodcastStore
import com.sanddogfx.sdsound.core.PositionStore
import com.sanddogfx.sdsound.core.SettingsStore

/** Simple manual dependency container (no DI framework, keeps the app small). */
class AppContainer(context: Context) {
    private val kv: KeyValueStore = SharedPrefsStore(context.getSharedPreferences("sd_sound", Context.MODE_PRIVATE))
    private val positionsKv: KeyValueStore =
        SharedPrefsStore(context.getSharedPreferences("sd_sound_positions", Context.MODE_PRIVATE))

    val settings = SettingsStore(kv)
    val library = LibraryStore(kv)
    val bookmarks = BookmarkRepository(kv)
    val positions = PositionStore(positionsKv)
    val history = ListeningHistory(positionsKv)
    val podcasts = PodcastStore(kv)
}

class SdApp : Application() {
    val container: AppContainer by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        MainViewModel.applyNightMode(container.settings.settings.value.theme)
    }
}

val Context.container: AppContainer get() = (applicationContext as SdApp).container
