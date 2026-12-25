package com.codesprint.ide.core

/**
 * Pure, timestamp-based stopwatch state machine. Like [TimerEngine], it owns no
 * threads or timers: elapsed time is always derived from stored timestamps, so it
 * survives IDE restarts, system sleep and backwards clock jumps cleanly.
 *
 * Not thread-safe by design; the owning service confines it to the UI thread.
 */
class StopwatchEngine(
    private val clock: Clock = SystemClock,
    initial: StopwatchState? = null,
) {
    var state: StopwatchState = initial ?: idleStopwatchState()
        private set

    val status: TimerStatus get() = state.status

    fun elapsedMs(now: Long = clock.now()): Long {
        val s = state
        if (s.status == TimerStatus.IDLE) return 0L
        val started = s.segmentStartedAt
        if (s.status == TimerStatus.RUNNING && started != null) {
            // A clock that moved backwards must never subtract elapsed time.
            val segment = maxOf(0L, now - started)
            return minOf(MAX_ELAPSED_MS, s.elapsedMs + segment)
        }
        return s.elapsedMs.coerceIn(0L, MAX_ELAPSED_MS)
    }

    fun currentLapMs(now: Long = clock.now()): Long {
        val total = elapsedMs(now)
        val lastTotal = state.laps.lastOrNull()?.totalMs ?: 0L
        return maxOf(0L, total - lastTotal)
    }

    fun snapshot(now: Long = clock.now()): StopwatchSnapshot {
        val s = state
        val elapsed = elapsedMs(now)
        val lastTotal = s.laps.lastOrNull()?.totalMs ?: 0L
        return StopwatchSnapshot(
            status = s.status,
            elapsedMs = elapsed,
            laps = s.laps,
            canSave = s.status != TimerStatus.IDLE && elapsed >= MIN_SAVE_MS,
            currentLapMs = maxOf(0L, elapsed - lastTotal),
        )
    }

    /** Starts from idle, or resumes when paused. */
    fun start(): Boolean {
        val s = state
        if (s.status == TimerStatus.RUNNING) return false
        if (s.status == TimerStatus.PAUSED) return resume()
        val now = clock.now()
        state = StopwatchState(
            status = TimerStatus.RUNNING,
            elapsedMs = 0L,
            segmentStartedAt = now,
            sessionStartedAt = now,
            laps = emptyList(),
        )
        return true
    }

    fun pause(): Boolean {
        val s = state
        if (s.status != TimerStatus.RUNNING) return false
        val now = clock.now()
        state = s.copy(
            status = TimerStatus.PAUSED,
            elapsedMs = elapsedMs(now),
            segmentStartedAt = null,
        )
        return true
    }

    fun resume(): Boolean {
        val s = state
        if (s.status != TimerStatus.PAUSED) return false
        val now = clock.now()
        state = s.copy(
            status = TimerStatus.RUNNING,
            segmentStartedAt = now,
        )
        return true
    }

    /** Records a lap split when running or paused with new elapsed time since the previous lap. */
    fun lap(): StopwatchLap? {
        val s = state
        if (s.status == TimerStatus.IDLE) return null
        val now = clock.now()
        val total = elapsedMs(now)
        val prev = s.laps.lastOrNull()
        val prevTotal = prev?.totalMs ?: 0L
        val split = total - prevTotal
        if (split <= 0L) return null
        val nextIndex = (prev?.index ?: 0) + 1
        val lap = StopwatchLap(index = nextIndex, lapMs = split, totalMs = total)
        val updated = (s.laps + lap).let { if (it.size > MAX_LAPS) it.takeLast(MAX_LAPS) else it }
        state = s.copy(laps = updated)
        return lap
    }

    /** Discards the current stopwatch time and laps, returning to idle. */
    fun reset(): Boolean {
        if (state.status == TimerStatus.IDLE) return false
        state = idleStopwatchState()
        return true
    }

    /**
     * Logs the elapsed stopwatch duration as a completed focus session and resets to idle.
     * Returns null (and leaves state untouched) if less than [MIN_SAVE_MS] has elapsed.
     */
    fun saveAndReset(): CompletedSession? {
        val s = state
        if (s.status == TimerStatus.IDLE) return null
        val now = clock.now()
        val elapsed = elapsedMs(now)
        if (elapsed < MIN_SAVE_MS) return null
        val endedAt = now
        val rawStart = s.sessionStartedAt ?: (endedAt - elapsed)
        val startedAt = minOf(rawStart, endedAt)
        val session = CompletedSession(
            id = "$startedAt-stopwatch",
            mode = SessionMode.FOCUS,
            plannedMs = elapsed,
            startedAt = startedAt,
            endedAt = endedAt,
        )
        state = idleStopwatchState()
        return session
    }

    /** Returns to a pristine idle state (used when stored data is cleared). */
    fun restart() {
        state = idleStopwatchState()
    }

    companion object {
        const val MIN_SAVE_MS: Long = 60_000L
        const val MAX_ELAPSED_MS: Long = TimerLimits.MAX_DURATION_MS
        const val MAX_LAPS: Int = 100

        fun idleStopwatchState(): StopwatchState = StopwatchState(
            status = TimerStatus.IDLE,
            elapsedMs = 0L,
            segmentStartedAt = null,
            sessionStartedAt = null,
            laps = emptyList(),
        )
    }
}
