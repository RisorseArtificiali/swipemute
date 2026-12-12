package com.risorseartificiali.swipemute

import android.content.Intent
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AutoStartTest {
    @Test fun `an update or a restart brings back listening the user left on`() {
        assertTrue(restartsListening(Intent.ACTION_MY_PACKAGE_REPLACED, leftOn = true))
        assertTrue(restartsListening(Intent.ACTION_BOOT_COMPLETED, leftOn = true))
    }

    @Test fun `listening the user turned off stays off`() {
        assertFalse(restartsListening(Intent.ACTION_MY_PACKAGE_REPLACED, leftOn = false))
        assertFalse(restartsListening(Intent.ACTION_BOOT_COMPLETED, leftOn = false))
    }

    @Test fun `any other broadcast is ignored`() {
        assertFalse(restartsListening(Intent.ACTION_SCREEN_ON, leftOn = true))
        assertFalse(restartsListening(null, leftOn = true))
    }
}
