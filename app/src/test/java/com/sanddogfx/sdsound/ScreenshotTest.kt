package com.sanddogfx.sdsound

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.unit.Density
import androidx.compose.ui.platform.LocalDensity
import com.sanddogfx.sdsound.ui.LocalWebCoverPreview
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.LinearGradientShader
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.sanddogfx.sdsound.core.Bookmark
import com.sanddogfx.sdsound.core.InkPreset
import com.sanddogfx.sdsound.core.LastSession
import com.sanddogfx.sdsound.core.Episode
import com.sanddogfx.sdsound.core.HistoryEntry
import com.sanddogfx.sdsound.core.LibraryFolder
import com.sanddogfx.sdsound.core.NewEpisode
import com.sanddogfx.sdsound.core.Podcast
import com.sanddogfx.sdsound.core.QueueItem
import com.sanddogfx.sdsound.core.Settings
import com.sanddogfx.sdsound.core.ThemeMode
import com.sanddogfx.sdsound.core.NavStyle
import com.sanddogfx.sdsound.library.DocEntry
import com.sanddogfx.sdsound.ui.AppScaffold
import com.sanddogfx.sdsound.ui.BacklightActions
import com.sanddogfx.sdsound.ui.BacklightPanel
import com.sanddogfx.sdsound.ui.BookmarksScreen
import com.sanddogfx.sdsound.ui.LibraryScreen
import com.sanddogfx.sdsound.ui.PlayerScreen
import com.sanddogfx.sdsound.ui.PodcastMenu
import com.sanddogfx.sdsound.ui.PodcastsScreen
import com.sanddogfx.sdsound.ui.QueueScreen
import com.sanddogfx.sdsound.ui.SdTheme
import com.sanddogfx.sdsound.ui.SettingsScreen
import com.sanddogfx.sdsound.ui.Tab
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Renders the main screens on the JVM (Robolectric + Roborazzi), no emulator needed.
 * CI uploads the PNGs so they can be reviewed without installing the app.
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "ru-w411dp-h891dp-xxhdpi")
class ScreenshotTest {
    @get:Rule val compose = createComposeRule()

    private val now = 1_700_000_000_000L

    private val player = PlayerUiState(
        mediaId = "content://book/03",
        title = "Мастер и Маргарита — Глава 3",
        isPlaying = true,
        positionMs = 754_000,
        durationMs = 2_431_000,
        speed = 1.25f,
        index = 2,
        count = 32,
        sleepEndsAt = now + 1_380_000,
    )

    private val bookmarks = listOf(
        Bookmark("1", "content://book/03", "Мастер и Маргарита — Глава 3", 125_000, "Седьмое доказательство", "Воланд и Берлиоз на Патриарших", 3),
        Bookmark("2", "content://book/03", "Мастер и Маргарита — Глава 3", 754_000, "Аннушка уже разлила масло", "", 2),
        Bookmark("3", "content://pod/1", "Подкаст: Кофе и код #41", 1_830_000, "Про Kotlin Multiplatform", "Пересмотреть ссылки в описании", 1),
    )

    private val library = LibraryUiState(
        folders = listOf(
            LibraryFolder("t1", "Аудиокниги"),
            LibraryFolder("t2", "Подкасты"),
            LibraryFolder("t3", "Музыка"),
        ),
        lastSession = LastSession(listOf(QueueItem("content://book/03", "Мастер и Маргарита — Глава 3")), 0),
    )

    private val folder = LibraryUiState(
        path = listOf(PathEntry("t1", "root", "Аудиокниги"), PathEntry("t1", "mm", "Мастер и Маргарита")),
        entries = listOf(DocEntry("Иллюстрации", "f", "f", true)) + (1..9).map {
            DocEntry("%02d - Глава %d.mp3".format(it, it), "content://book/%02d".format(it), "d$it", false)
        },
    )

    private val folderError = LibraryUiState(
        path = listOf(PathEntry("t1", "root", "Аудиокниги")),
        error = true,
    )

    private val top = listOf(
        Podcast(1, null, "Радио-Т", "Umputun", "Технологии"),
        Podcast(2, null, "Страшные истории на ночь с продолжением и очень длинным названием", "Студия", "Художественная проза"),
        Podcast(3, null, "Дело в тренде", "Ivan Ivanov", "Общество и культура"),
        Podcast(4, null, "История государства", "Ольга", "История"),
    )
    private val episodes = listOf(
        Episode("a", "Выпуск 812: Новости недели", "https://x.test/812.mp3", 5_400_000, 1_700_000_000_000L),
        Episode("b", "Выпуск 811: Гость — разработчик Kotlin", "https://x.test/811.mp3", 4_980_000, 1_699_300_000_000L),
        Episode("c", "Выпуск 810", "https://x.test/810.mp3", 3_725_000, 1_698_700_000_000L),
    )
    private val topState = PodcastsUiState(section = PodcastSection.TOP, country = "PL", genreId = 1318, list = PodcastListState(top))
    private val subsState = PodcastsUiState(section = PodcastSection.SUBSCRIPTIONS)
    private val detailState = PodcastsUiState(detail = PodcastDetailState(top[0], episodes, loading = false, newSince = 1_699_000_000_000L))
    private val subs = top.mapIndexed { i, p -> p.copy(feedUrl = "https://x.test/feed$i") }
    private val newItems = listOf(
        NewEpisode(subs[0], episodes[0]),
        NewEpisode(subs[0], episodes[1]),
        NewEpisode(subs[3], Episode("d", "Лекция 5: Московская Русь", "https://x.test/h5.mp3", 3_100_000, 1_699_900_000_000L)),
    )
    private val newState = PodcastsUiState(section = PodcastSection.NEW, newItems = newItems)
    private val history = listOf(
        HistoryEntry("https://x.test/812.mp3", "Выпуск 812: Новости недели", "Радио-Т", 4_640_000, 5_400_000, updatedAt = 9),
        HistoryEntry("content://book/03", "Мастер и Маргарита — Глава 3", "", 754_000, 2_431_000, updatedAt = 8),
        HistoryEntry("content://book/02", "Мастер и Маргарита — Глава 2", "", 2_300_000, 2_300_000, finished = true, updatedAt = 7),
        HistoryEntry("https://x.test/811.mp3", "Выпуск 811: Гость — разработчик Kotlin", "Радио-Т", 4_980_000, 4_980_000, finished = true, updatedAt = 6),
        HistoryEntry("content://book/01", "Мастер и Маргарита — Глава 1", "", 2_100_000, 2_100_000, finished = true, updatedAt = 5),
        HistoryEntry("https://x.test/h5.mp3", "Лекция 5: Московская Русь", "История государства", 400_000, 3_100_000, updatedAt = 4),
    ).associateBy { it.uri }
    private val subsFullState = PodcastsUiState(section = PodcastSection.SUBSCRIPTIONS, newItems = newItems)

    private fun shot(
        name: String, dark: Boolean, hue: Int = 40, saturation: Int = 0, brightness: Int = -1,
        shadow: Int = 0, shadowAngle: Int = 135, inkTint: Int = 50, content: @Composable () -> Unit,
    ) {
        compose.setContent { SdTheme(dark, hue, saturation, brightness, inkTint = inkTint, shadow = shadow, shadowAngle = shadowAngle) { content() } }
        compose.onRoot().captureRoboImage("build/screenshots/${name}_${if (dark) "dark" else "light"}.png")
    }

    private val tinted = Settings(
        hue = 36,
        saturation = 55,
        brightness = 70,
        inkPresets = listOf(InkPreset(false, 36, 55, 70), InkPreset(true, 30, 80, 20), InkPreset(false, 120, 25, -1)),
    )


    private val queueItems = (1..12).map { QueueItem("content://book/%02d".format(it), "Мастер и Маргарита — Глава $it") }
    @Composable private fun queueScreen() = AppScaffold(Tab.PLAYER, player) { QueueScreen(queueItems, currentIndex = 2) }
    @Test fun queue_dark() = shot("20_queue", true) { queueScreen() }
    @Test fun queue_light() = shot("20_queue", false) { queueScreen() }

    @Test fun player_dark() = shot("1_player", true) { playerScreen() }
    @Test fun player_light() = shot("1_player", false) { playerScreen() }
    @Test fun library_dark() = shot("2_library", true) { libraryScreen(library) }
    @Test fun library_light() = shot("2_library", false) { libraryScreen(library) }
    @Test fun folder_dark() = shot("3_folder", true) { libraryScreen(folder) }
    @Test fun folder_light() = shot("3_folder", false) { libraryScreen(folder) }
    @Test fun bookmarks_dark() = shot("4_bookmarks", true) { bookmarksScreen() }
    @Test fun bookmarks_light() = shot("4_bookmarks", false) { bookmarksScreen() }
    @Test fun settings_dark() = shot("5_settings", true) { settingsScreen() }
    @Test fun settings_light() = shot("5_settings", false) { settingsScreen() }
    @Test fun folder_unavailable_light() = shot("46_folder_unavailable", false) { libraryScreen(folderError) }
    @Config(qualifiers = "de-w320dp-h640dp-xhdpi")
    @Test fun folder_unavailable_de_narrow_dark() = shot("46_folder_unavailable_de_narrow", true) { libraryScreen(folderError) }
    @Test fun empty_library_dark() = shot("6_empty", true) { libraryScreen(LibraryUiState()) }

    @Config(qualifiers = "pl-w411dp-h891dp-xxhdpi")
    @Test fun player_pl() = shot("7_player_pl", false) { playerScreen() }

    @Config(qualifiers = "be-w411dp-h891dp-xxhdpi")
    @Test fun player_be() = shot("7_player_be", true) { playerScreen() }

    @Config(qualifiers = "en-w411dp-h891dp-xxhdpi")
    @Test fun player_en() = shot("7_player_en", false) { playerScreen() }

    // Narrow phone (320dp) in every language: the bottom button row must stay on one line.
    @Config(qualifiers = "ru-w320dp-h640dp-xhdpi")
    @Test fun player_narrow_ru() = shot("19_player_narrow_ru", false) { playerScreen() }

    @Config(qualifiers = "be-w320dp-h640dp-xhdpi")
    @Test fun player_narrow_be() = shot("19_player_narrow_be", true) { playerScreen() }

    @Config(qualifiers = "pl-w320dp-h640dp-xhdpi")
    @Test fun player_narrow_pl() = shot("19_player_narrow_pl", false) { playerScreen() }

    @Config(qualifiers = "en-w320dp-h640dp-xhdpi")
    @Test fun player_narrow_en() = shot("19_player_narrow_en", true) { playerScreen() }

    @Config(qualifiers = "uk-w320dp-h640dp-xhdpi")
    @Test fun player_narrow_uk() = shot("19_player_narrow_uk", false) { playerScreen() }

    @Config(qualifiers = "de-w320dp-h640dp-xhdpi")
    @Test fun player_narrow_de() = shot("19_player_narrow_de", true) { playerScreen() }

    @Config(qualifiers = "es-w320dp-h640dp-xhdpi")
    @Test fun player_narrow_es() = shot("19_player_narrow_es", false) { playerScreen() }

    @Config(qualifiers = "lt-w320dp-h640dp-xhdpi")
    @Test fun player_narrow_lt() = shot("19_player_narrow_lt", true) { playerScreen() }

    @Test fun player_warm_light() = shot("8_player_warm", false, tinted.hue, tinted.saturation) { playerScreen() }
    @Test fun player_warm_dark() = shot("8_player_warm", true, tinted.hue, tinted.saturation) { playerScreen() }
    @Test fun player_dimmed_light() = shot("11_player_dim40", false, tinted.hue, tinted.saturation, 40) { playerScreen() }
    @Test fun player_dimmed_dark() = shot("11_player_dim40", true, tinted.hue, tinted.saturation, 40) { playerScreen() }
    @Test fun player_bookmarks_open() = shot("9_player_bookmarks", false) { playerScreen(showBookmarks = true) }
    @Test fun backlight_light() = shot("10_backlight", false, tinted.hue, tinted.saturation) {
        BacklightPanel(night = false, settings = tinted, actions = BacklightActions(), onDone = {})
    }
    @Test fun backlight_dark() = shot("10_backlight", true, 30, 80) {
        BacklightPanel(night = true, settings = tinted.copy(hue = 30, saturation = 80, brightness = -1), actions = BacklightActions(), onDone = {})
    }

    @Test fun podcasts_top_dark() = shot("12_podcasts_top", true) { podcastsScreen(topState) }
    @Test fun podcasts_top_light() = shot("12_podcasts_top", false) { podcastsScreen(topState) }
    @Test fun podcasts_detail_dark() = shot("13_podcast_detail", true) { podcastsScreen(detailState) }
    @Test fun podcasts_detail_light() = shot("13_podcast_detail", false) { podcastsScreen(detailState) }
    @Test fun podcasts_menu_country_light() = shot("15_podcasts_menu_country", false) { podcastsScreen(topState, menu = PodcastMenu.COUNTRY) }
    @Test fun podcasts_menu_topic_dark() = shot("16_podcasts_menu_topic", true) { podcastsScreen(topState, menu = PodcastMenu.TOPIC) }
    @Test fun podcasts_new_dark() = shot("17_podcasts_new", true) { podcastsScreen(newState, subscriptions = subs) }
    @Test fun podcasts_new_light() = shot("17_podcasts_new", false) { podcastsScreen(newState, subscriptions = subs) }
    @Test fun podcasts_subs_badges_light() = shot("18_podcasts_subs", false) { podcastsScreen(subsFullState, subscriptions = subs) }
    @Config(qualifiers = "pl-w411dp-h891dp-xxhdpi")
    @Test fun podcasts_new_pl() = shot("19_podcasts_new_pl", false) { podcastsScreen(newState, subscriptions = subs) }
    @Config(qualifiers = "be-w411dp-h891dp-xxhdpi")
    @Test fun podcasts_new_be() = shot("19_podcasts_new_be", true) { podcastsScreen(newState, subscriptions = subs) }
    @Test fun podcasts_subs_empty_light() = shot("14_podcasts_subs_empty", false) { podcastsScreen(subsState) }

    @Composable private fun podcastsScreen(
        state: PodcastsUiState,
        subscriptions: List<Podcast> = emptyList(),
        menu: PodcastMenu? = null,
    ) = AppScaffold(Tab.PODCASTS, player, podcastsBadge = state.newItems.isNotEmpty()) {
        PodcastsScreen(
            state,
            initialMenu = menu,
            subscriptions = subscriptions,
            downloads = mapOf(
                "https://x.test/811.mp3" to EpisodeDownload.Done,
                "https://x.test/810.mp3" to EpisodeDownload.Active(37),
            ),
            currentMediaId = "https://x.test/812.mp3",
            history = history,
        )
    }

    @Composable private fun playerScreen(
        showBookmarks: Boolean = false,
        scrub: Pair<Float, Int>? = null,
        state: PlayerUiState = player,
        cover: ImageBitmap? = null,
    ) = AppScaffold(Tab.PLAYER, state) {
        PlayerScreen(state, bookmarks.filter { it.mediaUri == state.mediaId }, now, cover = cover, initiallyShowBookmarks = showBookmarks, previewScrub = scrub)
    }

    // Fine scrubbing: the time bubble with the slow-down mode, and the hint at normal speed.
    /** A colourful stand-in for a real cover: sky gradient, sun, hills. */
    private val testCover: ImageBitmap by lazy {
        val img = ImageBitmap(300, 300)
        val c = androidx.compose.ui.graphics.Canvas(img)
        val paint = Paint()
        paint.shader = LinearGradientShader(Offset.Zero, Offset(0f, 300f), listOf(Color(0xFF1F2B6E), Color(0xFFC8506A), Color(0xFFF39A4B), Color(0xFFF8D98A)))
        c.drawRect(0f, 0f, 300f, 300f, paint)
        paint.shader = null
        paint.color = Color(0xFFFFF3C4)
        c.drawCircle(Offset(150f, 190f), 52f, paint)
        paint.color = Color(0xFF3D1D3F)
        c.drawPath(Path().apply { moveTo(0f, 300f); lineTo(0f, 220f); lineTo(90f, 175f); lineTo(170f, 230f); lineTo(240f, 190f); lineTo(300f, 215f); lineTo(300f, 300f); close() }, paint)
        paint.color = Color(0xFF14091A)
        c.drawRect(0f, 262f, 300f, 300f, paint)
        img
    }
    private val podcast = player.copy(mediaId = "https://x.test/812.mp3", title = "Выпуск 812: Новости недели", durationMs = 5_400_000, index = 0, count = 3)

    // Book of 32 × 40 min ≈ 21 h: four page lines. Podcast: one 1.5 h episode, one line.
    @Test fun cover_book_light() = shot("36_cover_book", false) { playerScreen(cover = testCover) }
    @Test fun cover_book_dark() = shot("36_cover_book", true) { playerScreen(cover = testCover) }
    @Test fun cover_book_tinted_light() = shot("37_cover_tinted", false, tinted.hue, tinted.saturation, shadow = 15) { playerScreen(cover = testCover) }
    @Test fun cover_book_tinted_dark() = shot("37_cover_tinted", true, 30, 80, shadow = 15) { playerScreen(cover = testCover) }
    @Test fun cover_podcast_light() = shot("38_cover_podcast", false) { playerScreen(state = podcast, cover = testCover) }
    @Test fun cover_short_light() = shot("39_cover_short", false) { playerScreen(state = player.copy(count = 1)) }

    // Podcast covers: the same picture stands in for every downloaded cover.
    private val artTop = top.map { it.copy(artworkUrl = "https://x.test/art.jpg") }
    private val artDetail = detailState.copy(detail = detailState.detail?.copy(podcast = top[0].copy(artworkUrl = "https://x.test/art.jpg")))
    private val artNew = newItems.map { NewEpisode(it.podcast, it.episode.copy(imageUrl = "https://x.test/art.jpg")) }
    @Test fun podcast_art_top_light() = shot("40_podcast_art_top", false) {
        CompositionLocalProvider(LocalWebCoverPreview provides testCover) { podcastsScreen(topState.copy(list = PodcastListState(artTop))) }
    }
    @Test fun podcast_art_detail_dark() = shot("41_podcast_art_detail", true, 30, 80, shadow = 15) {
        CompositionLocalProvider(LocalWebCoverPreview provides testCover) { podcastsScreen(artDetail) }
    }
    @Test fun podcast_art_new_light() = shot("42_podcast_art_new", false, tinted.hue, tinted.saturation) {
        CompositionLocalProvider(LocalWebCoverPreview provides testCover) { podcastsScreen(newState.copy(newItems = artNew), subscriptions = subs) }
    }
    @Test fun podcast_art_player_light() = shot("43_podcast_art_player", false) { playerScreen(state = podcast, cover = testCover) }

    // Long title (two lines), a book of 32 × 40 min (five page lines) and a large system font:
    // the text must stay above the bookmarks row; the cover takes only the space that is left.
    private val longTitle = player.copy(title = "Мастер и Маргарита — Глава 3. Никогда не разговаривайте с неизвестными")
    @Composable private fun bigFont(scale: Float, content: @Composable () -> Unit) {
        val d = LocalDensity.current
        CompositionLocalProvider(LocalDensity provides Density(d.density, scale)) { content() }
    }
    @Test fun player_long_title_font13_light() = shot("44_player_long_title_font13", false) { bigFont(1.3f) { playerScreen(state = longTitle, cover = testCover) } }
    @Test fun player_long_title_font15_dark() = shot("44_player_long_title_font15", true) { bigFont(1.5f) { playerScreen(state = longTitle, cover = testCover) } }
    @Config(qualifiers = "ru-w360dp-h640dp-xxhdpi")
    @Test fun player_long_title_small_screen_light() = shot("45_player_long_title_small", false) { bigFont(1.3f) { playerScreen(state = longTitle, cover = testCover) } }

    // Landscape phone: the player is a fixed column, so check that its controls still fit (and stay reachable).
    @Config(qualifiers = "ru-w891dp-h411dp-land-xxhdpi")
    @Test fun player_landscape_light() = shot("47_player_landscape", false) { playerScreen(cover = testCover) }
    @Config(qualifiers = "ru-w891dp-h411dp-land-xxhdpi")
    @Test fun player_landscape_dark() = shot("47_player_landscape", true) { playerScreen(cover = testCover) }
    @Config(qualifiers = "ru-w740dp-h360dp-land-xxhdpi")
    @Test fun player_landscape_small_font13_light() = shot("48_player_landscape_small_font13", false) { bigFont(1.3f) { playerScreen(state = longTitle, cover = testCover) } }
    @Config(qualifiers = "ru-w891dp-h411dp-land-xxhdpi")
    @Test fun library_landscape_light() = shot("49_library_landscape", false) { libraryScreen(library) }

    @Test fun scrub_fine_light() = shot("33_scrub_fine", false) { playerScreen(scrub = 0.42f to 4) }
    @Test fun scrub_fine_dark() = shot("33_scrub_fine", true) { playerScreen(scrub = 0.42f to 4) }
    @Test fun scrub_hint_light() = shot("34_scrub_hint", false) { playerScreen(scrub = 0.42f to 1) }

    @Config(qualifiers = "pl-w320dp-h640dp-xhdpi")
    @Test fun scrub_fine_pl_narrow() = shot("35_scrub_fine_pl_narrow", false) { playerScreen(scrub = 0.97f to 16) }

    @Config(qualifiers = "be-w320dp-h640dp-xhdpi")
    @Test fun scrub_fine_be_narrow() = shot("35_scrub_fine_be_narrow", true) { playerScreen(scrub = 0.03f to 8) }

    @Composable private fun libraryScreen(state: LibraryUiState, expanded: Boolean = false) = AppScaffold(Tab.LIBRARY, player) {
        val empty = state.folders.isEmpty() && state.path.isEmpty() && state.lastSession == null
        LibraryScreen(
            state,
            currentMediaId = if (state.path.isEmpty()) null else "content://book/03",
            history = if (empty) emptyMap() else history,
            recentExpanded = expanded,
        )
    }
    @Test fun recent_all_dark() = shot("24_recent_all", true) { libraryScreen(library, expanded = true) }
    @Test fun recent_all_light() = shot("24_recent_all", false) { libraryScreen(library, expanded = true) }
    @Config(qualifiers = "pl-w320dp-h700dp-xxhdpi")
    @Test fun recent_pl_narrow() = shot("25_recent_pl_narrow", false) { libraryScreen(library) }
    @Config(qualifiers = "be-w320dp-h700dp-xxhdpi")
    @Test fun recent_be_narrow() = shot("25_recent_be_narrow", true) { libraryScreen(library) }
    @Config(qualifiers = "en-w320dp-h700dp-xxhdpi")
    @Test fun recent_en_narrow() = shot("25_recent_en_narrow", false) { libraryScreen(library) }
    @Config(qualifiers = "de-w320dp-h700dp-xxhdpi")
    @Test fun recent_de_narrow() = shot("25_recent_de_narrow", false) { libraryScreen(library) }
    @Config(qualifiers = "lt-w320dp-h700dp-xxhdpi")
    @Test fun recent_lt_narrow() = shot("25_recent_lt_narrow", true) { libraryScreen(library) }

    // Language list: English, Belarusian second, then the rest by their own names. Tall so the list is visible.
    @Config(qualifiers = "uk-w411dp-h1500dp-xxhdpi")
    @Test fun settings_languages_uk() = shot("36_settings_languages_uk", false) { settingsScreen() }
    @Config(qualifiers = "es-w411dp-h1500dp-xxhdpi")
    @Test fun settings_languages_es() = shot("36_settings_languages_es", true) { settingsScreen() }

    @Composable private fun bookmarksScreen() = AppScaffold(Tab.BOOKMARKS, player) {
        BookmarksScreen(bookmarks)
    }

    @Composable private fun settingsScreen() = AppScaffold(Tab.SETTINGS, player) {
        SettingsScreen(Settings(theme = ThemeMode.SYSTEM), UpdateState.UpToDate, "0.1.1")
    }

    // LCD shadow: every ink stroke casts a faint copy of itself, shifted down and right.
    @Test fun lcd_player_light() = shot("26_lcd_player", false, shadow = 25) { playerScreen() }
    @Test fun lcd_player_dark() = shot("26_lcd_player", true, shadow = 25) { playerScreen() }
    @Test fun lcd_player_warm_light() = shot("27_lcd_player_warm", false, tinted.hue, tinted.saturation, shadow = 25) { playerScreen() }
    @Test fun lcd_library_light() = shot("28_lcd_library", false, shadow = 25) { libraryScreen(library) }
    @Test fun lcd_settings_light() = shot("29_lcd_settings", false, shadow = 25) { settingsScreen() }
    // Full saturation: a real colour, not a pastel.
    @Test fun saturated_light() = shot("31_saturated", false, 30, 100, shadow = 25) { playerScreen() }
    @Test fun saturated_dark() = shot("31_saturated", true, 200, 100, shadow = 25) { playerScreen() }
    @Test fun lcd_angle_up_left() = shot("32_lcd_angle_315", false, shadow = 35, shadowAngle = 315) { playerScreen() }
    // Ink tint slider: yellow paper with neutral, default and full-tint ink.
    @Test fun ink_tint_0() = shot("33_ink_tint_000", false, 64, 100, shadow = 25, inkTint = 0) { playerScreen() }
    @Test fun ink_tint_50() = shot("33_ink_tint_050", false, 64, 100, shadow = 15, inkTint = 50) { playerScreen() }
    @Test fun ink_tint_orange_0() = shot("35_ink_orange_000", false, 30, 100, shadow = 15, inkTint = 0) { playerScreen() }
    @Test fun ink_tint_orange_50() = shot("35_ink_orange_050", false, 30, 100, shadow = 15, inkTint = 50) { playerScreen() }
    @Test fun ink_tint_orange_100() = shot("35_ink_orange_100", false, 30, 100, shadow = 15, inkTint = 100) { playerScreen() }
    @Test fun ink_tint_100() = shot("33_ink_tint_100", false, 64, 100, shadow = 25, inkTint = 100) { playerScreen() }
    @Test fun ink_tint_100_night() = shot("33_ink_tint_100", true, 30, 100, shadow = 25, inkTint = 100) { playerScreen() }
    // Other paper colours at full tint, day and night, with the LCD shadow.
    @Test fun ink_blue_100() = shot("37_ink_blue_100", false, 220, 100, shadow = 15, inkTint = 100) { playerScreen() }
    @Test fun ink_green_100() = shot("37_ink_green_100", false, 120, 100, shadow = 15, inkTint = 100) { playerScreen() }
    @Test fun ink_pink_100() = shot("37_ink_pink_100", false, 330, 100, shadow = 15, inkTint = 100) { playerScreen() }
    @Test fun ink_orange_100_night() = shot("37_ink_orange_100", true, 30, 100, shadow = 15, inkTint = 100) { playerScreen() }
    @Test fun ink_blue_100_night() = shot("37_ink_blue_100", true, 220, 100, shadow = 15, inkTint = 100) { playerScreen() }
    @Test fun ink_orange_50_night() = shot("37_ink_orange_050", true, 30, 100, shadow = 15, inkTint = 50) { playerScreen() }
    @Test fun ink_tint_panel() = shot("34_ink_tint_panel", false, 64, 100, inkTint = 100) {
        BacklightPanel(night = false, settings = Settings(hue = 64, saturation = 100, inkTint = 100), actions = BacklightActions(), onDone = {})
    }
    @Test fun lcd_backlight_light() = shot("30_lcd_backlight", false, shadow = 25) {
        BacklightPanel(night = false, settings = Settings(), actions = BacklightActions(), onDone = {})
    }

    // Bottom bar styles: icons with label, icons only, text only; plus narrow screen and big system font.
    @Composable private fun navShot(style: NavStyle, tab: Tab = Tab.LIBRARY) = AppScaffold(tab, player, navStyle = style, podcastsBadge = true) {
        LibraryScreen(library, currentMediaId = null)
    }
    @Test fun nav_icons_light() = shot("20_nav_icons", false) { navShot(NavStyle.ICONS) }
    @Test fun nav_icons_dark() = shot("20_nav_icons", true) { navShot(NavStyle.ICONS) }
    @Test fun nav_text_light() = shot("21_nav_text", false) { navShot(NavStyle.TEXT) }
    @Test fun nav_text_dark() = shot("21_nav_text", true) { navShot(NavStyle.TEXT) }

    @Config(qualifiers = "pl-w360dp-h780dp-xxhdpi")
    @Test fun nav_text_pl_narrow() = shot("22_nav_text_pl_narrow", false) { navShot(NavStyle.TEXT, Tab.PLAYER) }

    @Config(qualifiers = "de-w360dp-h780dp-xxhdpi")
    @Test fun nav_text_de_narrow() = shot("22_nav_text_de_narrow", false) { navShot(NavStyle.TEXT, Tab.PLAYER) }

    @Config(qualifiers = "de-w320dp-h700dp-xxhdpi")
    @Test fun nav_label_de_narrow() = shot("22_nav_label_de_narrow", false) { navShot(NavStyle.ICONS_LABEL) }

    @Config(qualifiers = "ru-w360dp-h780dp-xxhdpi", fontScale = 1.3f)
    @Test fun nav_label_bigfont() = shot("23_nav_label_bigfont", false) { navShot(NavStyle.ICONS_LABEL) }

}
