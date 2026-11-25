package io.github.degipe.youtubewhitelist.feature.kid.ui.xtream

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class WatchTimeTrackerTest {

    private var clock = 0L
    private val tracker = WatchTimeTracker { clock }

    @Test
    fun `accumulates only while playing`() {
        tracker.start(); clock += 5_000; tracker.stop()
        clock += 60_000 // paused
        tracker.start(); clock += 7_000
        assertThat(tracker.takeSeconds()).isEqualTo(12)
    }

    @Test
    fun `take resets the counter`() {
        tracker.start(); clock += 3_000
        assertThat(tracker.takeSeconds()).isEqualTo(3)
        assertThat(tracker.takeSeconds()).isEqualTo(0)
    }

    @Test
    fun `double start does not double count`() {
        tracker.start(); clock += 1_000; tracker.start(); clock += 1_000
        assertThat(tracker.takeSeconds()).isEqualTo(2)
    }
}
