package com.sanddogfx.sdsound.core

import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class CoreTest {
    @Test fun timeFormat() {
        assertEquals("0:00", TimeFormat.format(0))
        assertEquals("1:05", TimeFormat.format(65_000))
        assertEquals("1:02:05", TimeFormat.format(3_725_000))
    }

    @Test fun naturalOrder() {
        val sorted = listOf("Chapter 10", "chapter 2", "Chapter 1", "Intro").sortedWith(NaturalOrder)
        assertEquals(listOf("Chapter 1", "chapter 2", "Chapter 10", "Intro"), sorted)
    }

    @Test fun positions() {
        val store = PositionStore(InMemoryKeyValueStore())
        store.save("a", 60_000, 120_000)
        assertEquals(60_000, store.get("a"))
        store.save("a", 119_000, 120_000) // finished
        assertEquals(0, store.get("a"))
        store.save("b", 500, 120_000) // too early
        assertEquals(0, store.get("b"))
        store.saveSession(LastSession(listOf(QueueItem("a", "A")), 0))
        assertEquals("A", store.lastSession()?.current?.title)
    }

    @Test fun bookmarks() {
        val kv = InMemoryKeyValueStore()
        var id = 0
        val repo = BookmarkRepository(kv, clock = { 1000L + id }, idGenerator = { "id${id++}" })
        repo.add("u1", "Book", 5000, " Start ", "note")
        repo.add("u1", "Book", 1000, "Earlier", "")
        repo.add("u2", "Other", 1000, "X", "")
        assertEquals(listOf("Earlier", "Start"), repo.forMedia("u1").map { it.title })
        repo.update("id0", "Renamed", "n2")
        repo.delete("id2")
        val reloaded = BookmarkRepository(kv)
        assertEquals(2, reloaded.bookmarks.value.size)
        assertEquals("Renamed", reloaded.forMedia("u1").last().title)
    }

    @Test fun versions() {
        assertTrue(AppVersion.parse("v0.1.10")!! > AppVersion.parse("0.1.9")!!)
        assertEquals(0, AppVersion.parse("0.1")!!.compareTo(AppVersion.parse("0.1.0")!!))
        assertNull(AppVersion.parse("abc"))
    }

    @Test fun pickUpdate() {
        val json = """{"tag_name":"v0.1.5","body":"notes","assets":[
            {"name":"SD_Sound-0.1.5.apk","browser_download_url":"https://x/a.apk","size":10}],"extra":1}"""
        val release = UpdateLogic.parseRelease(json)
        assertNotNull(UpdateLogic.pickUpdate("0.1.4", release))
        assertNull(UpdateLogic.pickUpdate("0.1.5", release))
    }

    @Test fun speeds() {
        assertEquals(1.05f, PlaybackSpeeds.step(1.0f, true))
        assertEquals(0.5f, PlaybackSpeeds.step(0.5f, false))
        assertEquals("1.0×", PlaybackSpeeds.label(1f))
        assertEquals("1.25×", PlaybackSpeeds.label(1.25f))
        assertEquals("1.5×", PlaybackSpeeds.label(1.5f))
    }

    @Test fun audioFiles() {
        assertTrue(AudioFiles.isAudio("a.m4b", null))
        assertTrue(!AudioFiles.isAudio("a.txt", "text/plain"))
        assertEquals("01 Intro", AudioFiles.displayTitle("01 Intro.mp3"))
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    @Test fun sleepTimerFadesAndExpires() = runTest {
        val volumes = mutableListOf<Float>()
        var expired = false
        val timer = SleepTimer(this, { testScheduler.currentTime }, { volumes += it }, { expired = true }, fadeMs = 1000)
        timer.start(5000)
        advanceTimeBy(3900); runCurrent()
        assertTrue(volumes.isEmpty())
        advanceTimeBy(600); runCurrent()
        assertTrue(volumes.isNotEmpty() && volumes.last() < 1f)
        advanceTimeBy(1000); runCurrent()
        assertTrue(expired)
        assertEquals(1f, volumes.last())
        assertNull(timer.endsAt.value)
    }

    @Test fun seek() {
        assertEquals(0, SeekSteps.target(5000, -10_000, 60_000))
        assertEquals(60_000, SeekSteps.target(50_000, 30_000, 60_000))
    }

    @Test fun fineScrub() {
        assertEquals(1, FineScrub.factor(-50f))
        assertEquals(1, FineScrub.factor(39f))
        assertEquals(2, FineScrub.factor(40f))
        assertEquals(4, FineScrub.factor(85f))
        assertEquals(8, FineScrub.factor(130f))
        assertEquals(16, FineScrub.factor(500f))
        assertEquals(0.6f, FineScrub.move(0.5f, 100f, 1000f, 1), 1e-6f)
        assertEquals(0.525f, FineScrub.move(0.5f, 100f, 1000f, 4), 1e-6f)
        assertEquals(0f, FineScrub.move(0.01f, -500f, 1000f, 1), 1e-6f)
        assertEquals(1f, FineScrub.move(0.99f, 500f, 1000f, 1), 1e-6f)
    }

    @Test fun holdSeek() {
        assertEquals(10_000, HoldSeek.step(10_000, 0))
        assertEquals(60_000, HoldSeek.step(30_000, 2_000))
        assertEquals(40_000, HoldSeek.step(10_000, 4_000))
        assertEquals(240_000, HoldSeek.step(30_000, 60_000))
    }

    @Test fun inkColors() {
        assertEquals(0xFFFF0000.toInt(), InkColors.hsl(0f, 1f, 0.5f))
        assertEquals(0xFF00FF00.toInt(), InkColors.hsl(120f, 1f, 0.5f))
        // No tint: neutral paper by day, fixed dark ink.
        assertEquals(0xFFF2F2F2.toInt(), InkColors.paper(night = false, hue = 40, saturation = 0))
        assertEquals(InkColors.DAY_INK, InkColors.ink(night = false, hue = 200, saturation = 100, inkTint = 0))
        assertEquals(InkColors.NIGHT_PAPER, InkColors.paper(night = true, hue = 200, saturation = 100, inkTint = 0))
        // With a tint, the dark colour takes the hue too: dark orange instead of black, stronger with more tint.
        val weak = InkColors.ink(night = false, hue = 30, saturation = 100, inkTint = 30)
        val strong = InkColors.ink(night = false, hue = 30, saturation = 100, inkTint = 100)
        assertTrue(((weak shr 16) and 0xFF) > (weak and 0xFF))
        assertTrue(((strong shr 16) and 0xFF) - (strong and 0xFF) > ((weak shr 16) and 0xFF) - (weak and 0xFF) + 30)
        // Ink is black lit by the paper's light: grey paper gives neutral ink, less colourful paper gives less colourful ink.
        assertEquals(InkColors.DAY_INK, InkColors.ink(night = false, hue = 30, saturation = 0, inkTint = 100))
        val pale = InkColors.ink(night = false, hue = 30, saturation = 40, inkTint = 100)
        assertTrue(((pale shr 16) and 0xFF) - (pale and 0xFF) < ((strong shr 16) and 0xFF) - (strong and 0xFF))
        // Tinted paper is warmer: more red than blue.
        val warm = InkColors.paper(night = false, hue = 40, saturation = 60)
        assertTrue(((warm shr 16) and 0xFF) > (warm and 0xFF))
        // App-side backlight: full and "-1" leave the colour, 50 % halves it, never below the minimum.
        assertEquals(0xFFF2F2F2.toInt(), InkColors.dim(0xFFF2F2F2.toInt(), -1))
        assertEquals(0xFFF2F2F2.toInt(), InkColors.dim(0xFFF2F2F2.toInt(), 100))
        assertEquals(0xFF797979.toInt(), InkColors.dim(0xFFF2F2F2.toInt(), 50))
        assertEquals(InkColors.dim(0xFFFFFFFF.toInt(), InkColors.MIN_BRIGHTNESS), InkColors.dim(0xFFFFFFFF.toInt(), 0))
    }

    @Test fun inkSettingsPersist() {
        val kv = InMemoryKeyValueStore()
        val store = SettingsStore(kv)
        store.update { it.copy(hue = 95, saturation = 40, brightness = 30, inkTint = 80, inkPresets = listOf(InkPreset(true, 95, 40, 30, 80))) }
        val again = SettingsStore(kv).settings.value
        assertEquals(95, again.hue)
        assertEquals(40, again.saturation)
        assertEquals(30, again.brightness)
        assertEquals(80, again.inkTint)
        assertEquals(listOf(InkPreset(true, 95, 40, 30, 80)), again.inkPresets)
    }

    @Test fun navStylePersists() {
        val kv = InMemoryKeyValueStore()
        assertEquals(NavStyle.ICONS_LABEL, SettingsStore(kv).settings.value.navStyle)
        SettingsStore(kv).update { it.copy(navStyle = NavStyle.TEXT) }
        assertEquals(NavStyle.TEXT, SettingsStore(kv).settings.value.navStyle)
    }

    @Test fun lcdShadowPersistsAndClamps() {
        val kv = InMemoryKeyValueStore()
        val first = SettingsStore(kv).settings.value
        assertEquals(true, first.lcdShadow)
        assertEquals(LcdShadow.DEFAULT_STRENGTH, first.lcdStrength)
        assertEquals(135, first.lcdAngle)
        SettingsStore(kv).update { it.copy(lcdShadow = false, lcdStrength = 20, lcdOffset = 5, lcdAngle = 270) }
        val again = SettingsStore(kv).settings.value
        assertEquals(false, again.lcdShadow)
        assertEquals(20, again.lcdStrength)
        assertEquals(5, again.lcdOffset)
        assertEquals(270, again.lcdAngle)
        kv.putString("lcd_strength", "500")
        kv.putString("lcd_offset", "-3")
        kv.putString("lcd_angle", "-90")
        val clamped = SettingsStore(kv).settings.value
        assertEquals(LcdShadow.MAX_STRENGTH, clamped.lcdStrength)
        assertEquals(LcdShadow.MIN_OFFSET, clamped.lcdOffset)
        assertEquals(270, clamped.lcdAngle)
    }

    @Test fun fullSaturationIsVividButReadable() {
        fun contrast(a: Int, b: Int): Float {
            return InkColors.contrast(a, b)
        }
        for (hue in 0..360 step 10) for (sat in 0..100 step 20) for (tint in 0..100 step 25) {
            val day = contrast(InkColors.paper(false, hue, sat, tint), InkColors.ink(false, hue, sat, tint))
            assertTrue(day >= 2.95f, "day hue $hue sat $sat tint $tint: $day")
            val night = contrast(InkColors.paper(true, hue, sat, tint), InkColors.ink(true, hue, sat, tint))
            assertTrue(night >= 3.95f, "night hue $hue sat $sat tint $tint: $night")
        }
        // Yellow can be a pure colour: no grey mixed in.
        assertEquals(InkColors.hsl(60f, 1f, 0.5f), InkColors.paper(night = false, hue = 60, saturation = 100))
    }

    @Test fun fullInkTintIsClearlyColouredButMiddleIsKept() {
        fun red(c: Int) = (c shr 16) and 0xFF
        // Orange paper by day: at 50 % the ink is still a dark brown, as before; at 100 % it is clearly orange-brown.
        val half = InkColors.ink(night = false, hue = 30, saturation = 100, inkTint = 50)
        val full = InkColors.ink(night = false, hue = 30, saturation = 100, inkTint = 100)
        assertTrue(red(half) < 0x40, "50 %: ${half.toUInt().toString(16)}")
        assertTrue(red(full) >= 0x80, "100 %: ${full.toUInt().toString(16)}")
        // Night: the coloured background is darker than the day ink at full tint (easier on eyes and battery).
        val night = InkColors.paper(night = true, hue = 30, saturation = 100, inkTint = 100)
        assertTrue(red(night) < red(full))
        assertTrue(red(night) >= 0x60, "night 100 %: ${night.toUInt().toString(16)}")
    }
}
