package com.risorseartificiali.swipemute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class NoticeDueTest {
    @Test fun `with none pending, the notice waits the event's delay`() {
        assertEquals(1_300L, noticeDue(null, now = 1_000, delay = 300))
    }

    @Test fun `a stream of content changes never postpones the pending notice`() {
        assertNull(noticeDue(pending = 2_000, now = 1_500, delay = 1_000))
    }

    @Test fun `a window change brings a slow pending notice forward`() {
        assertEquals(1_800L, noticeDue(pending = 2_400, now = 1_500, delay = 300))
    }

    @Test fun `an event due at the same time as the pending notice changes nothing`() {
        assertNull(noticeDue(pending = 1_300, now = 1_000, delay = 300))
    }
}
