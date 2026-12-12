package com.risorseartificiali.swipemute

/** The phone as a command finds it, for the log: whether the meeting's button could be in reach, and the volume step. */
data class PhoneState(val screenOn: Boolean, val locked: Boolean, val callVolume: Int) {
    override fun toString() = "screen=${if (screenOn) "on" else "off"} locked=${if (locked) "yes" else "no"} vol=$callVolume"
}
