package id.its.mia.navigation

import org.junit.Assert.assertEquals
import org.junit.Test

class StartupGateTest {

    @Test
    fun resolveStartDestination_opensMainWhenCachedProfileExistsEvenWithoutActiveSession() {
        assertEquals(
            StartDestination.MAIN,
            resolveStartDestination(hasSessionCookie = false, hasCachedProfile = true),
        )
        assertEquals(
            StartDestination.MAIN,
            resolveStartDestination(hasSessionCookie = true, hasCachedProfile = false),
        )
        assertEquals(
            StartDestination.LOGIN,
            resolveStartDestination(hasSessionCookie = false, hasCachedProfile = false),
        )
    }
}
