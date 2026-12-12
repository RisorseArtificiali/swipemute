package com.risorseartificiali.swipemute

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File
import java.io.IOException

class EventLogTest {
    @get:Rule val tmp = TemporaryFolder()

    private val log get() = File(tmp.root, "events.log")
    private val dir get() = File(tmp.root, "export")

    @Test fun `no log exports nothing`() = assertNull(EventLog.join(log, dir))

    @Test fun `the rotated part comes before the current file`() {
        EventLog.rotated(log).writeText("09:00 old\n")
        log.writeText("10:00 new\n")
        assertEquals("09:00 old\n10:00 new\n", EventLog.join(log, dir)!!.readText())
    }

    @Test fun `an empty log exports nothing`() {
        log.writeText("")
        assertNull(EventLog.join(log, dir))
    }

    @Test fun `a failed copy throws and leaves no partial file`() {
        log.writeText("a\n")
        dir.writeText("not a folder")
        assertThrows(IOException::class.java) { EventLog.join(log, dir) }
        assertFalse(File(dir, "swipemute-events.txt.part").exists())
    }

    @Test fun `a log never rotated exports alone`() {
        log.writeText("10:00 new\n")
        assertEquals("10:00 new\n", EventLog.join(log, dir)!!.readText())
    }

    @Test fun `a new export replaces the last and leaves no partial file`() {
        log.writeText("a\n")
        EventLog.join(log, dir)
        log.writeText("b\n")
        assertEquals("b\n", EventLog.join(log, dir)!!.readText())
        assertEquals(listOf("swipemute-events.txt"), dir.list()!!.toList())
    }
}
