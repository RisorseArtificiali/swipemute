package com.risorseartificiali.swipemute

import com.risorseartificiali.swipemute.MuteCoordinator.Outcome
import com.risorseartificiali.swipemute.MuteCoordinator.Result
import org.junit.Assert.assertEquals
import org.junit.Test

class FeedbackTest {

    private val button = "button:com.microsoft.teams"

    @Test
    fun aMuteThatTookFeelsMuted() {
        assertEquals(Feedback.MUTED, Feedback.of(Outcome(Result.MUTED, listOf("api")), mutedAfter = true))
    }

    @Test
    fun anUnmuteThatTookFeelsOpen() {
        assertEquals(Feedback.UNMUTED, Feedback.of(Outcome(Result.UNMUTED, listOf(button)), mutedAfter = false))
    }

    // 2026-12-09 10:04 to 10:07: six swipes up with the phone locked, each one waiting for Teams' button.
    @Test
    fun anUnmuteWaitingForTheMeetingIsRefused() {
        assertEquals(Feedback.REFUSED, Feedback.of(Outcome(Result.UNAVAILABLE, pending = setOf(button)), mutedAfter = true))
    }

    @Test
    fun liftingTheSystemMuteWhileTheMeetingsStaysOnIsRefused() {
        val outcome = Outcome(Result.UNMUTED, listOf("api"), pending = setOf(button))
        assertEquals(Feedback.REFUSED, Feedback.of(outcome, mutedAfter = true))
    }

    @Test
    fun aFailedChangeIsRefused() {
        assertEquals(Feedback.REFUSED, Feedback.of(Outcome(Result.FAILED, listOf(button)), mutedAfter = false))
    }

    // 2026-12-09 10:07:29: a swipe down while an unmute waits only cancels the wait, and the meeting stays muted.
    @Test
    fun aSwipeDownThatCancelsTheWaitFeelsMuted() {
        assertEquals(Feedback.MUTED, Feedback.of(Outcome(Result.UNCHANGED), mutedAfter = true))
    }

    @Test
    fun theThreePatternsDiffer() {
        assertEquals(3, Feedback.entries.map { it.pattern.toList() }.toSet().size)
    }
}
