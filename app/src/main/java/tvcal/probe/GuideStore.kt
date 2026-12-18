package tvcal.probe

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import tvcal.kit.Measurements
import tvcal.kit.MissedPatch
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

// Saved guided calibrations, one file per meter (the camera on the real TV, the demo TV), like upstream's
// TVStore keeps one guide state per TV and format. Plain JSON, readable with adb:
// Android/data/br.camarda.tvcal.probe/files/guided/camera.json

/** One calibration session: the Before round, and the After round once finished. Times in ms since 1970. */
data class GuideSession(
    val started: Long = System.currentTimeMillis(),
    val before: Measurements? = null,
    val after: Measurements? = null,
    val finished: Long? = null,
    /** The camera this session was measured with (Camera2 id); null on the demo TV and in files saved before 0.2.2. */
    val cameraId: String? = null,
)

/**
 * The cameras the finished sessions in the history were measured with (unknown ones left out). More than one
 * means comparing those sessions would mix two sensors and their colour matrices.
 */
internal fun historyCameras(sessions: List<GuideSession>): Set<String> =
    sessions.filter { it.after != null }.mapNotNullTo(LinkedHashSet()) { it.cameraId }

/** Everything a guided calibration needs to carry on where it was left. */
data class GuideState(
    val step: GuideStep = GuideStep.SETUP,
    val done: List<GuideStep> = emptyList(),
    /** Steps and colours at the TV's limit ("bright", "dark", "RED"...). */
    val limits: List<String> = emptyList(),
    val coloursDone: List<String> = emptyList(),
    val colour: String = "RED",
    /** The latest Check round. */
    val check: Measurements? = null,
    /** Oldest first; the last one is the current session. */
    val sessions: List<GuideSession> = emptyList(),
    /** The demo TV: its seed and the menu changes made on it. */
    val demoSeed: Long = 7,
    val demoCtrl: Map<String, Double> = emptyMap(),
    /** The TV: its brand (null until chosen) and its menus, when the user changed them from the brand's usual. */
    val brand: Brand? = null,
    val colourMenu: ColourMenu? = null,
    val multipoint: Multipoint? = null,
    /** The camera the rounds were measured with (Camera2 id); null on the demo TV and in files saved before 0.2.1. */
    val cameraId: String? = null,
)

/**
 * True when the camera opened now isn't the one the calibration in progress was measured with: its readings
 * would mix two sensors and their colour matrices. Unknown (older file) or nothing measured yet is no change.
 */
internal fun mixesCameras(saved: String?, opened: String?, inProgress: Boolean): Boolean =
    inProgress && saved != null && opened != null && saved != opened

object GuideStore {
    private const val FORMAT = 1

    fun file(context: Context, demo: Boolean) = File(outDir(context, "guided"), if (demo) "demo.json" else "camera.json")

    /** A saved state, and what went wrong reading it, for the screen to say. */
    data class Loaded(val state: GuideState, val problem: String? = null)

    fun load(context: Context, demo: Boolean): Loaded = read(file(context, demo))

    /**
     * Reads a saved state; none yet is a fresh start. A file that can't be read is kept aside as
     * "<name>.bad-<date>-<time>" (so the next save can't overwrite it) and the calibration starts over.
     * An older .bad file is never replaced: it may be the only copy of a good calibration. Only the
     * [KEEP_BAD] newest are kept, so a file that stays unreadable doesn't pile them up.
     */
    fun read(f: File, now: Long = System.currentTimeMillis()): Loaded {
        if (!f.exists()) return Loaded(GuideState())
        return runCatching { Loaded(decode(JSONObject(f.readText()))) }.getOrElse { e ->
            val bad = badFile(f, now)
            val kept = runCatching { Files.move(f.toPath(), bad.toPath()) }.isSuccess
            if (kept) pruneBad(f)
            Loaded(GuideState(), "The saved calibration couldn't be read (${e.message}), so it starts over." +
                if (kept) " The old file is kept as ${bad.name}." else "")
        }
    }

    /** How many files kept aside (".bad-...") each saved calibration keeps. */
    const val KEEP_BAD = 5

    /** Deletes all but the [keep] newest files kept aside for [f], by the date, time and number in their names. */
    fun pruneBad(f: File, keep: Int = KEEP_BAD) {
        val prefix = "${f.name}.bad-"
        val bad = f.parentFile?.listFiles { x -> x.isFile && x.name.startsWith(prefix) } ?: return
        // "20261215-090000", then "20261215-090000-2", "-3"... ("-10" must come after "-9")
        fun order(x: File): Pair<String, Int> {
            val rest = x.name.removePrefix(prefix)
            return rest.take(15) to (rest.drop(16).toIntOrNull() ?: 1)
        }
        bad.sortedWith(compareBy<File>({ order(it).first }, { order(it).second })).dropLast(keep).forEach { it.delete() }
    }

    /** A name for a file kept aside that no other file has: "camera.json.bad-20261215-090000", then "-2", "-3"... */
    fun badFile(f: File, now: Long): File {
        val stamp = SimpleDateFormat("yyyyMMdd-HHmmss", Locale.ROOT).format(Date(now))
        val first = File(f.parentFile, "${f.name}.bad-$stamp")
        return generateSequence(2) { it + 1 }.map { File(f.parentFile, "${first.name}-$it") }
            .let { sequenceOf(first) + it }.first { !it.exists() }
    }

    /** Writes the whole state (small: a few rounds of ~13 readings); null when saved, else what went wrong. */
    fun save(context: Context, demo: Boolean, state: GuideState): String? =
        runCatching { write(file(context, demo), state) }.exceptionOrNull()?.let { it.message ?: it.toString() }

    /** Writes to a temporary file, then moves it over the old one in one step: a failed write keeps the old file. */
    fun write(f: File, state: GuideState) {
        val tmp = File(f.parentFile, f.name + ".tmp")
        try {
            tmp.writeText(encode(state).toString(1))
            Files.move(tmp.toPath(), f.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE)
        } finally {
            tmp.delete()
        }
    }

    fun encode(s: GuideState): JSONObject = JSONObject().apply {
        put("format", FORMAT)
        put("step", s.step.name)
        put("done", JSONArray(s.done.map { it.name }))
        put("limits", JSONArray(s.limits))
        put("coloursDone", JSONArray(s.coloursDone))
        put("colour", s.colour)
        s.check?.let { put("check", encode(it)) }
        put("sessions", JSONArray(s.sessions.map { ss ->
            JSONObject().apply {
                put("started", ss.started)
                ss.before?.let { put("before", encode(it)) }
                ss.after?.let { put("after", encode(it)) }
                ss.finished?.let { put("finished", it) }
                ss.cameraId?.let { put("cameraId", it) }
            }
        }))
        put("demoSeed", s.demoSeed)
        put("demoCtrl", JSONObject(s.demoCtrl))
        s.brand?.let { put("brand", it.name) }
        s.colourMenu?.let { put("colourMenu", it.name) }
        s.multipoint?.let { put("multipoint", it.name) }
        s.cameraId?.let { put("cameraId", it) }
    }

    fun decode(o: JSONObject): GuideState {
        fun strings(key: String) = o.optJSONArray(key)?.let { a -> List(a.length()) { a.getString(it) } } ?: emptyList()
        fun step(name: String) = GuideStep.entries.firstOrNull { it.name == name }
        val sessions = o.optJSONArray("sessions")?.let { a ->
            List(a.length()) { i ->
                val ss = a.getJSONObject(i)
                GuideSession(
                    started = ss.optLong("started"),
                    before = ss.optJSONObject("before")?.let(::decodeMeasurements),
                    after = ss.optJSONObject("after")?.let(::decodeMeasurements),
                    finished = if (ss.has("finished")) ss.getLong("finished") else null,
                    cameraId = ss.optString("cameraId").ifEmpty { null },
                )
            }
        } ?: emptyList()
        val ctrl = o.optJSONObject("demoCtrl")?.let { c -> c.keys().asSequence().associateWith { c.getDouble(it) } } ?: emptyMap()
        return GuideState(
            step = step(o.optString("step")) ?: GuideStep.SETUP,
            done = strings("done").mapNotNull(::step),
            limits = strings("limits"),
            coloursDone = strings("coloursDone"),
            colour = o.optString("colour", "RED"),
            check = o.optJSONObject("check")?.let(::decodeMeasurements),
            sessions = sessions,
            demoSeed = o.optLong("demoSeed", 7),
            demoCtrl = ctrl,
            brand = Brand.fromName(o.optString("brand").ifEmpty { null }),
            colourMenu = ColourMenu.entries.firstOrNull { it.name == o.optString("colourMenu") },
            multipoint = Multipoint.entries.firstOrNull { it.name == o.optString("multipoint") },
            cameraId = o.optString("cameraId").ifEmpty { null },
        )
    }

    /** Upstream's shape: {"W0": [X, Y, Z], ..., "_missed": {"G5": {"name", "readings", "hold"}}}. */
    fun encode(m: Measurements): JSONObject = JSONObject().apply {
        for ((id, v) in m.values) put(id, JSONArray(v.toList()))
        if (m.missed.isNotEmpty()) {
            put("_missed", JSONObject().apply {
                for ((id, mp) in m.missed) put(id, JSONObject().apply {
                    put("name", mp.name)
                    put("readings", JSONArray(mp.readings))
                    put("hold", mp.hold)
                })
            })
        }
    }

    fun decodeMeasurements(o: JSONObject): Measurements {
        val m = Measurements()
        for (id in o.keys()) {
            if (id == "_missed") continue
            val a = o.optJSONArray(id) ?: continue
            if (a.length() == 3) m[id] = DoubleArray(3) { a.getDouble(it) }
        }
        o.optJSONObject("_missed")?.let { mo ->
            for (id in mo.keys()) {
                val x = mo.getJSONObject(id)
                val r = x.optJSONArray("readings")
                m.missed[id] = MissedPatch(x.optString("name", id), r?.let { a -> List(a.length()) { a.getDouble(it) } } ?: emptyList(), x.optDouble("hold"))
            }
        }
        return m
    }
}
