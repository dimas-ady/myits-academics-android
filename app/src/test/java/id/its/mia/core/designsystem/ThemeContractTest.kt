package id.its.mia.core.designsystem

import org.junit.Assert.assertNotEquals
import org.junit.Test

class ThemeContractTest {
    @Test
    fun fallbackSchemes_haveDistinctPrimaryAndSurfaceContrast() {
        assertNotEquals(ItsLightColorScheme.primary, ItsLightColorScheme.onPrimary)
        assertNotEquals(ItsDarkColorScheme.primary, ItsDarkColorScheme.onPrimary)
        assertNotEquals(ItsLightColorScheme.surface, ItsDarkColorScheme.surface)
    }
}
