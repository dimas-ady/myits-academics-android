package id.its.mia.feature.profile

import org.junit.Assert.assertEquals
import org.junit.Test

class SensitiveMaskingTest {

    @Test
    fun maskNik_keepsFirst4AndLast4Digits() {
        assertEquals("3578••••••••0001", maskNik("3578012345670001"))
    }

    @Test
    fun maskNik_handlesNullOrShortInput() {
        assertEquals("—", maskNik(null))
        assertEquals("••••", maskNik("1234"))
    }
}
