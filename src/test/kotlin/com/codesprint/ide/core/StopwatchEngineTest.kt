package com.codesprint.ide.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class StopwatchEngineTest {
    private val clock = FakeClock()
    private fun stopwatch(initial: StopwatchState? = null) = StopwatchEngine(clock, initial)

    @Test
    fun `starts idle at zero`() {
        val sw = stopwatch()
        assertEquals(TimerStatus.IDLE, sw.status)
        assertEquals(0L, sw.elapsedMs())
        assertTrue(sw.state.laps.isEmpty())
        assertFalse(sw.snapshot().canSave)
    }

    @Test
    fun `counts up from timestamps accurately`() {
        val sw = stopwatch()
        assertTrue(sw.start())
        clock.advance(2 * MIN + 15_000)
        assertEquals(2 * MIN + 15_000, sw.elapsedMs())
        assertTrue(sw.snapshot().canSave)
    }

    @Test
    fun `pause freezes elapsed time and resume continues from it`() {
        val sw = stopwatch()
        sw.start()
        clock.advance(3 * MIN)
        assertTrue(sw.pause())
        clock.advance(45 * MIN)
        assertEquals(3 * MIN, sw.elapsedMs())
        assertTrue(sw.resume())
        clock.advance(30_000)
        assertEquals(3 * MIN + 30_000, sw.elapsedMs())
    }

    @Test
    fun `invalid transitions are ignored`() {
        val sw = stopwatch()
        assertFalse(sw.pause())
        assertFalse(sw.resume())
        assertFalse(sw.reset())
        assertNull(sw.lap())
        assertNull(sw.saveAndReset())
        assertTrue(sw.start())
        assertFalse(sw.start())
    }

    @Test
    fun `records lap splits and computes current lap duration`() {
        val sw = stopwatch()
        sw.start()
        clock.advance(1 * MIN + 10_000)
        val lap1 = sw.lap()
        assertNotNull(lap1)
        assertEquals(1, lap1!!.index)
        assertEquals(1 * MIN + 10_000, lap1.lapMs)
        assertEquals(1 * MIN + 10_000, lap1.totalMs)

        // Immediate duplicate lap with zero delta is ignored.
        assertNull(sw.lap())

        clock.advance(45_000)
        assertEquals(45_000, sw.currentLapMs())
        val lap2 = sw.lap()
        assertNotNull(lap2)
        assertEquals(2, lap2!!.index)
        assertEquals(45_000, lap2.lapMs)
        assertEquals(1 * MIN + 55_000, lap2.totalMs)
    }

    @Test
    fun `lap list is capped at MAX_LAPS while keeping sequential indices`() {
        val sw = stopwatch()
        sw.start()
        repeat(StopwatchEngine.MAX_LAPS + 10) {
            clock.advance(1_000)
            assertNotNull(sw.lap())
        }
        assertEquals(StopwatchEngine.MAX_LAPS, sw.state.laps.size)
        assertEquals(StopwatchEngine.MAX_LAPS + 10, sw.state.laps.last().index)
    }

    @Test
    fun `saveAndReset requires at least one minute and logs a focus session`() {
        val sw = stopwatch()
        val startedAt = clock.now()
        sw.start()
        clock.advance(59_000)
        assertNull(sw.saveAndReset())
        assertEquals(TimerStatus.RUNNING, sw.status) // state untouched

        clock.advance(1_000)
        val saved = sw.saveAndReset()
        assertNotNull(saved)
        assertEquals(SessionMode.FOCUS, saved!!.mode)
        assertEquals(1 * MIN, saved.plannedMs)
        assertEquals(startedAt, saved.startedAt)
        assertEquals(startedAt + 1 * MIN, saved.endedAt)
        assertEquals("$startedAt-stopwatch", saved.id)
        assertEquals(TimerStatus.IDLE, sw.status)
        assertEquals(0L, sw.elapsedMs())
        assertTrue(sw.state.laps.isEmpty())
    }

    @Test
    fun `reset clears elapsed time and laps`() {
        val sw = stopwatch()
        sw.start()
        clock.advance(2 * MIN)
        sw.lap()
        assertTrue(sw.reset())
        assertEquals(TimerStatus.IDLE, sw.status)
        assertEquals(0L, sw.elapsedMs())
        assertTrue(sw.state.laps.isEmpty())
    }

    @Test
    fun `clock moving backwards never subtracts time`() {
        val sw = stopwatch()
        sw.start()
        clock.advance(-5 * MIN)
        assertEquals(0L, sw.elapsedMs())

        clock.advance(5 * MIN + 30_000)
        assertTrue(sw.pause())
        assertTrue(sw.resume())
        clock.advance(-2 * MIN)
        assertEquals(30_000L, sw.elapsedMs())
    }

    @Test
    fun `elapsed time is capped at MAX_ELAPSED_MS`() {
        val sw = stopwatch()
        sw.start()
        clock.advance(StopwatchEngine.MAX_ELAPSED_MS + 10 * MIN)
        assertEquals(StopwatchEngine.MAX_ELAPSED_MS, sw.elapsedMs())
    }

    @Test
    fun `restores running stopwatch across IDE restarts`() {
        val first = stopwatch()
        first.start()
        clock.advance(1 * MIN)
        first.lap()
        val bean = StopwatchBean.from(first.state)
        clock.advance(4 * MIN) // IDE was closed

        val restoredState = StorageCodec.restoreStopwatch(bean, clock.now())
        assertNotNull(restoredState)
        val restored = stopwatch(restoredState)
        assertEquals(TimerStatus.RUNNING, restored.status)
        assertEquals(5 * MIN, restored.elapsedMs())
        assertEquals(1, restored.state.laps.size)
        assertEquals(4 * MIN, restored.currentLapMs())
    }

    @Test
    fun `corrupted stopwatch data falls back to null and filters bad laps`() {
        assertNull(StorageCodec.restoreStopwatch(null, T0))
        assertNull(StorageCodec.restoreStopwatch(StopwatchBean().apply { status = "INVALID" }, T0))
        assertNull(StorageCodec.restoreStopwatch(StopwatchBean().apply { status = "PAUSED"; elapsedMs = -10 }, T0))
        assertNull(StorageCodec.restoreStopwatch(StopwatchBean().apply { status = "RUNNING"; segmentStartedAt = 0 }, T0))

        val bean = StopwatchBean().apply {
            status = "RUNNING"
            elapsedMs = 1_000
            segmentStartedAt = T0 + 999 * MIN // future timestamp must be clamped
            sessionStartedAt = T0 + 999 * MIN
            laps.add(StopwatchLapBean().apply { index = 1; lapMs = 1_000; totalMs = 1_000 })
            laps.add(StopwatchLapBean().apply { index = 0; lapMs = 500; totalMs = 500 }) // invalid index
            laps.add(StopwatchLapBean().apply { index = 2; lapMs = 2_000; totalMs = 1_000 }) // total < lap
        }
        val state = StorageCodec.restoreStopwatch(bean, T0)
        assertNotNull(state)
        assertEquals(T0, state!!.segmentStartedAt)
        assertEquals(T0, state.sessionStartedAt)
        assertEquals(1, state.laps.size)
    }

    @Test
    fun `stopwatch formatting and tab restoration work as expected`() {
        assertEquals("00:00", TimeUtil.formatStopwatch(0))
        assertEquals("00:00", TimeUtil.formatStopwatch(999))
        assertEquals("00:01", TimeUtil.formatStopwatch(1_000))
        assertEquals("04:05", TimeUtil.formatStopwatch(4 * MIN + 5_000))
        assertEquals("1:02:03", TimeUtil.formatStopwatch(62 * MIN + 3_000))

        assertEquals(DashboardTab.STOPWATCH, StorageCodec.restoreTab("STOPWATCH"))
        assertEquals(DashboardTab.POMODORO, StorageCodec.restoreTab("POMODORO"))
        assertEquals(DashboardTab.POMODORO, StorageCodec.restoreTab("UNKNOWN"))
        assertEquals(DashboardTab.POMODORO, StorageCodec.restoreTab(null))
    }

    @Test
    fun `saved stopwatch session integrates with history and stats`() {
        val sw = stopwatch()
        sw.start()
        clock.advance(45 * MIN)
        val saved = sw.saveAndReset()!!
        val h = History()
        assertTrue(h.addSession(saved, UTC))
        val stats = StatsCalculator.compute(h, clock.now(), 120 * MIN, UTC)
        assertEquals(45 * MIN, stats.todayFocusMs)
        assertEquals(1, stats.totalSessions)
        assertEquals(1, stats.currentStreak)
    }
}
