package id.its.mia.feature.attendance

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class OsmTileMathTest {

    @Test
    fun latLngToTile_computesValidTileAndFractionsForItsSurabaya() {
        val pos = OsmTileMath.latLngToTile(lat = -7.27964, lng = 112.79749, zoom = 17)

        assertEquals(17, pos.zoom)
        assertTrue(pos.tileX in 106_000..107_000)
        assertTrue(pos.tileY in 68_000..69_000)
        assertTrue(pos.fractionX in 0.0..1.0)
        assertTrue(pos.fractionY in 0.0..1.0)
        assertEquals(
            "https://tile.openstreetmap.org/17/${pos.tileX}/${pos.tileY}.png",
            pos.tileUrl,
        )
    }
}
