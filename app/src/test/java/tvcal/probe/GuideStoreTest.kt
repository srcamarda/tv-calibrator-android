package tvcal.probe

import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import tvcal.kit.Measurements
import tvcal.kit.MissedPatch
import java.io.File
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GuideStoreTest {
    @get:Rule val tmp = TemporaryFolder()

    private fun measurements() = Measurements().apply {
        this["W0"] = doubleArrayOf(95.0, 100.0, 108.9)
        this["RED"] = doubleArrayOf(41.2, 21.3, 1.9)
        missed["G5"] = MissedPatch("Grey 5", listOf(0.4, 0.5), 2.0)
    }

    private fun state() = GuideState(
        step = GuideStep.COLOURS,
        done = listOf(GuideStep.SETUP, GuideStep.BEFORE),
        limits = listOf("bright", "RED"),
        coloursDone = listOf("RED"),
        colour = "GREEN",
        check = measurements(),
        sessions = listOf(GuideSession(started = 1000, before = measurements(), after = measurements(), finished = 2000)),
        demoSeed = 42,
        demoCtrl = mapOf("gain" to 1.5),
        brand = Brand.entries.last(),
        colourMenu = ColourMenu.entries.last(),
        multipoint = Multipoint.entries.last(),
        cameraId = "2",
    )

    private fun assertSame(a: Measurements?, b: Measurements?) {
        assertNotNull(a); assertNotNull(b)
        assertEquals(a.values.keys, b.values.keys)
        for (k in a.values.keys) assertContentEquals(a[k], b[k])
        assertEquals(a.missed, b.missed)
    }

    @Test fun `a state survives encoding and decoding`() {
        val s = state()
        val back = GuideStore.decode(GuideStore.encode(s))
        assertEquals(s.step, back.step)
        assertEquals(s.done, back.done)
        assertEquals(s.limits, back.limits)
        assertEquals(s.coloursDone, back.coloursDone)
        assertEquals(s.colour, back.colour)
        assertSame(s.check, back.check)
        assertEquals(1, back.sessions.size)
        assertEquals(1000, back.sessions[0].started)
        assertEquals(2000, back.sessions[0].finished)
        assertSame(s.sessions[0].before, back.sessions[0].before)
        assertSame(s.sessions[0].after, back.sessions[0].after)
        assertEquals(42, back.demoSeed)
        assertEquals(s.demoCtrl, back.demoCtrl)
        assertEquals(s.brand, back.brand)
        assertEquals(s.colourMenu, back.colourMenu)
        assertEquals(s.multipoint, back.multipoint)
        assertEquals("2", back.cameraId)
    }

    @Test fun `an unfinished session and no brand stay that way`() {
        val back = GuideStore.decode(GuideStore.encode(GuideState(sessions = listOf(GuideSession(started = 5)))))
        assertNull(back.sessions.single().finished)
        assertNull(back.sessions.single().after)
        assertNull(back.brand)
        assertNull(back.colourMenu)
        assertNull(back.cameraId)
    }

    @Test fun `unknown names fall back to defaults`() {
        val o = GuideStore.encode(state()).apply {
            put("step", "NO_SUCH_STEP")
            put("brand", "NO_SUCH_BRAND")
            put("done", org.json.JSONArray(listOf("BEFORE", "GONE")))
        }
        val back = GuideStore.decode(o)
        assertEquals(GuideStep.SETUP, back.step)
        assertNull(back.brand)
        assertEquals(listOf(GuideStep.BEFORE), back.done)
    }

    @Test fun `write then read gives the state back`() {
        val f = File(tmp.root, "camera.json")
        GuideStore.write(f, state())
        val loaded = GuideStore.read(f)
        assertNull(loaded.problem)
        assertEquals(GuideStep.COLOURS, loaded.state.step)
        assertFalse(File(tmp.root, "camera.json.tmp").exists())
    }

    @Test fun `writing again replaces the file`() {
        val f = File(tmp.root, "camera.json")
        GuideStore.write(f, state())
        GuideStore.write(f, GuideState(step = GuideStep.AFTER))
        assertEquals(GuideStep.AFTER, GuideStore.read(f).state.step)
    }

    @Test fun `no file is a fresh start, not a problem`() {
        val loaded = GuideStore.read(File(tmp.root, "none.json"))
        assertNull(loaded.problem)
        assertEquals(GuideState().step, loaded.state.step)
    }

    @Test fun `a damaged file is kept aside and reported`() {
        val f = File(tmp.root, "camera.json").apply { writeText("{ not json") }
        val bad = GuideStore.badFile(f, 0)  // before read(): after it the name is taken
        val loaded = GuideStore.read(f, now = 0)
        assertNotNull(loaded.problem)
        assertTrue(bad.name.startsWith("camera.json.bad-"))
        assertTrue(bad.name in loaded.problem!!)
        assertFalse(f.exists())
        assertEquals("{ not json", File(tmp.root, bad.name).readText())
    }

    @Test fun `a second damaged file doesn't replace the first one kept aside`() {
        val f = File(tmp.root, "camera.json")
        f.writeText("first")
        GuideStore.read(f, now = 0)
        f.writeText("second")
        GuideStore.read(f, now = 0)  // same second: the name gets a number
        val kept = tmp.root.listFiles()!!.filter { it.name.startsWith("camera.json.bad-") }.map { it.readText() }.sorted()
        assertEquals(listOf("first", "second"), kept)
    }

    @Test fun `files from before the camera was saved have none`() {
        val o = GuideStore.encode(state()).apply { remove("cameraId") }
        assertNull(GuideStore.decode(o).cameraId)
    }

    @Test fun `only a calibration in progress with another camera mixes cameras`() {
        assertTrue(mixesCameras("0", "2", inProgress = true))
        assertFalse(mixesCameras("0", "0", inProgress = true))
        assertFalse(mixesCameras("0", "2", inProgress = false))
        assertFalse(mixesCameras(null, "2", inProgress = true))
        assertFalse(mixesCameras("0", null, inProgress = true))
    }

    @Test fun `a failed write throws and keeps the old file`() {
        val f = File(tmp.root, "camera.json")
        GuideStore.write(f, state())
        val before = f.readText()
        // a directory where the temporary file goes: the write can't happen
        File(tmp.root, "camera.json.tmp").mkdir()
        File(tmp.root, "camera.json.tmp/x").writeText("keeps the directory non-empty")
        assertFailsWith<Exception> { GuideStore.write(f, GuideState(step = GuideStep.AFTER)) }
        assertEquals(before, f.readText())
    }
}
