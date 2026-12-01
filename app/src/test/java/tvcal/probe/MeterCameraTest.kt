package tvcal.probe

import org.junit.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

class MeterCameraTest {
    private val cameras = listOf("0", "2", "4")

    @Test fun `the picked camera is the meter`() = assertEquals("2", CameraFacts.meterCamera(cameras, "2"))

    @Test fun `nothing picked is the best camera`() = assertEquals("0", CameraFacts.meterCamera(cameras, null))

    @Test fun `a picked camera that can't be a meter any more falls back to the best`() =
        assertEquals("0", CameraFacts.meterCamera(cameras, "7"))

    @Test fun `no camera, no meter`() = assertNull(CameraFacts.meterCamera(emptyList(), "2"))
}

class BrandTest {
    @Test fun `brands come back from their saved names`() {
        for (b in Brand.entries) assertEquals(b, Brand.fromName(b.name))
    }

    @Test fun `unknown or missing names are no brand`() {
        assertNull(Brand.fromName(null))
        assertNull(Brand.fromName("lg"))
        assertNull(Brand.fromName(""))
    }
}
