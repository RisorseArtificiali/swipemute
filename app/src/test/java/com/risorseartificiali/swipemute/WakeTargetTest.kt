package com.risorseartificiali.swipemute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WakeTargetTest {
    private val meet = MeetingApp("com.google.android.apps.tachyon", "mic", setOf("Turn microphone on"), setOf("Turn microphone off"))
    private val teams = MeetingApp("com.microsoft.teams", "mute", setOf("Unmute"), setOf("Mute"))
    private val apps = listOf(teams, meet)

    @Test fun `Meet in the call without a notification mute wakes the screen`() {
        assertEquals(meet, wakeTarget(apps, { true }, { false }))
    }

    @Test fun `Meet with a notification mute does not wake the screen`() {
        assertNull(wakeTarget(apps, { it == meet }, { true }))
    }

    @Test fun `no meeting in the call, no wake`() {
        assertNull(wakeTarget(apps, { false }, { false }))
    }

    @Test fun `an app not measured over the lock screen never wakes it`() {
        assertNull(wakeTarget(apps, { it == teams }, { false }))
    }
}
