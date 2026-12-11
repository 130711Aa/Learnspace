package com.lernspace.app

import com.lernspace.app.core.ai.agent.MimoAgentSessionStore
import com.lernspace.app.core.ai.agent.MimoAutonomyMode
import com.lernspace.app.core.scheduling.ScheduleMathUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MimoAgentTest {

    @Test
    fun autonomyMode_hasAllThreeLevels() {
        assertEquals(3, MimoAutonomyMode.entries.size)
        assertEquals("Always Ask", MimoAutonomyMode.ALWAYS_ASK.label)
        assertEquals("Review for Me", MimoAutonomyMode.REVIEW_FOR_ME.label)
        assertEquals("Skip All Approvals", MimoAutonomyMode.SKIP_ALL_APPROVALS.label)
    }

    @Test
    fun createNewSession_initializesWelcomeAndMode() {
        val session = MimoAgentSessionStore.createNewSession(
            autonomyMode = MimoAutonomyMode.ALWAYS_ASK,
            title = "Jadwal UAS"
        )
        assertEquals("Jadwal UAS", session.title)
        assertEquals(MimoAutonomyMode.ALWAYS_ASK, session.autonomyMode)
        assertEquals(1, session.messages.size)
        assertEquals("model", session.messages.first().role)
    }

    @Test
    fun scheduleConflictDetection_matchesStudyPlanLogic() {
        val busyStart = ScheduleMathUtils.parseTimeHHmm("19:00")
        val busyEnd = ScheduleMathUtils.parseTimeHHmm("20:00")
        val proposedStart = ScheduleMathUtils.parseTimeHHmm("19:30")
        val proposedEnd = ScheduleMathUtils.parseTimeHHmm("20:30")
        assertTrue(ScheduleMathUtils.hasOverlap(busyStart, busyEnd, proposedStart, proposedEnd))

        val freeStart = ScheduleMathUtils.parseTimeHHmm("20:00")
        val freeEnd = ScheduleMathUtils.parseTimeHHmm("21:00")
        assertFalse(ScheduleMathUtils.hasOverlap(busyStart, busyEnd, freeStart, freeEnd))
        assertEquals("20:00", ScheduleMathUtils.formatTimeHHmm(freeStart))
    }
}
