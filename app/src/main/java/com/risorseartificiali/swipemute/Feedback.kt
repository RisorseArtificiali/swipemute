package com.risorseartificiali.swipemute

import com.risorseartificiali.swipemute.MuteCoordinator.Outcome
import com.risorseartificiali.swipemute.MuteCoordinator.Result

/**
 * What a swipe's vibration tells the user, who often cannot see the screen: one long pulse for muted, two short for
 * open, three short when the swipe could not do what it asked.
 */
enum class Feedback(val pattern: LongArray) {
    MUTED(longArrayOf(0, 300)),
    UNMUTED(longArrayOf(0, 80, 120, 80)),
    REFUSED(longArrayOf(0, 80, 80, 80, 80, 80));

    companion object {
        /**
         * A mute out of reach (pending) is refused even when another mute was lifted: the microphone is still muted.
         * Otherwise the state after the command decides, so a swipe down that cancels a waiting unmute reads muted.
         */
        fun of(outcome: Outcome, mutedAfter: Boolean) = when {
            outcome.result == Result.FAILED || outcome.result == Result.UNAVAILABLE || outcome.pending.isNotEmpty() -> REFUSED
            mutedAfter -> MUTED
            else -> UNMUTED
        }
    }
}
