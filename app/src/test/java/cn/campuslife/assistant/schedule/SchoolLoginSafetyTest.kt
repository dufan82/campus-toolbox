package cn.campuslife.assistant.schedule

import org.junit.Assert.*
import org.junit.Test

class SchoolLoginSafetyTest {
    private val portal = "https://m.fjpit.com/#/pages/student/StudentSchedule/scheduleTable"

    @Test fun fillRequiresConsentAndCommittedOrigin() {
        assertFalse(SchoolLoginSafety.allowFill(portal, portal, false))
        assertTrue(SchoolLoginSafety.allowFill(portal, "https://m.fjpit.com:443/", true))
        listOf(null, "", "http://m.fjpit.com", "https://m.fjpit.com:444",
            "https://m.fjpit.com.example.org", "https://m.fjpit.com@other.example",
            "https://other@m.fjpit.com", "https://jw-api.fjpit.com", "file:///m.fjpit.com",
            "https://m.fjpit.com\\@other.example", "about:blank").forEach { invalid ->
            assertFalse(SchoolLoginSafety.allowFill(invalid, portal, true))
            assertFalse(SchoolLoginSafety.allowFill(portal, invalid, true))
        }
    }

    @Test fun noStaleSessionReplayOrDuplicateAutomaticAttempt() {
        assertTrue(SchoolLoginSafety.accept("a", null, false, false))
        assertFalse(SchoolLoginSafety.accept("a", null, false, true))
        assertFalse(SchoolLoginSafety.accept("a", "a", false, false))
        assertFalse(SchoolLoginSafety.accept("a", "a", true, true))
        assertTrue(SchoolLoginSafety.accept("b", "a", false, false))
        assertTrue(SchoolLoginSafety.accept("b", "a", true, true))
    }
}
