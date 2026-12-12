package com.risorseartificiali.swipemute

import org.junit.Assert.assertEquals
import org.junit.Test

class NotificationButtonFinderTest {
    private val teams = MeetingApp("com.microsoft.teams", "call_control_mute", setOf("Unmute"), setOf("Mute"))

    @Test
    fun theMuteActionIsFoundWhicheverStateItShows() {
        assertEquals(0, muteActionIndex(teams, listOf("Unmute", "Hang up")))
        assertEquals(0, muteActionIndex(teams, listOf("Mute", "Hang up")))
    }

    @Test
    fun aNotificationWithoutAKnownLabelHasNoMuteAction() {
        // Meet's call notification, and Teams' while the call is still connecting.
        assertEquals(-1, muteActionIndex(teams, listOf("Hang up")))
        // Labels this app does not know, as when the meeting app's own strings cannot be read.
        assertEquals(-1, muteActionIndex(teams, listOf(null, "Riattiva audio")))
    }

    private class Control(var delivered: Boolean) {
        var presses = 0
        fun finder(present: Boolean) = ButtonFinder { if (present) MeetingButton("Mute") { presses++; delivered } else null }
    }

    @Test
    fun theNotificationComesFirstAndTheScreenButtonOnlyWhenItIsMissing() {
        val notification = Control(delivered = true)
        val screen = Control(delivered = true)
        notification.finder(present = true).orElse(screen.finder(present = true)).find(teams)!!.click()
        assertEquals(1 to 0, notification.presses to screen.presses)
        assertEquals(true, notification.finder(present = false).orElse(screen.finder(present = true)).find(teams)!!.click())
        assertEquals(1 to 1, notification.presses to screen.presses)
    }

    @Test
    fun aPressTheNotificationCannotDeliverGoesToTheScreenButton() {
        val notification = Control(delivered = false)
        val screen = Control(delivered = true)
        assertEquals(true, notification.finder(present = true).orElse(screen.finder(present = true)).find(teams)!!.click())
        assertEquals(1 to 1, notification.presses to screen.presses)
        assertEquals(false, notification.finder(present = true).orElse(ButtonFinder { null }).find(teams)!!.click())
    }
}
