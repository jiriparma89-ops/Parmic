package cz.parma.fit

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

// Only the running session owns this snapshot. Neither a refresh nor midnight rebuilds it.
@ConsistentCopyVisibility
internal data class GuidedSession private constructor(
    val plan: GuidedPlan,
    val day: LocalDate,
    private val savedMillis: Long,
    private val since: Long?,
    private val boot: Int,
    val skippedIndices: Set<Int> = emptySet(),
    val startedAt: Long? = null
) {
    val paused get() = since == null
    private val duration = plan.steps.sumOf { it.seconds.toLong() } * 1000

    init {
        require(plan.steps.isNotEmpty() && plan.steps.all { it.seconds > 0 })
        require(duration / 1000 <= Int.MAX_VALUE && savedMillis in 0..duration)
        require(since == null || since >= 0)
    }

    private fun elapsedMillis(now: Long): Long {
        val anchor = since ?: return savedMillis
        if (now <= anchor) return savedMillis
        return savedMillis + (now - anchor).coerceAtMost(duration - savedMillis)
    }

    fun elapsed(now: Long) = (elapsedMillis(now) / 1000).toInt()

    fun toggle(now: Long) = if (paused) copy(since = now)
        else copy(savedMillis = elapsedMillis(now), since = null)

    // A skip advances the cursor, never evidence of a completed interval.
    fun skipMove(now: Long): GuidedSession {
        val index = plan.intervalIndex(elapsed(now))
        if (plan.steps.getOrNull(index)?.moveId == null) return this
        val end = plan.steps.take(index+1).sumOf { it.seconds.toLong() } * 1000
        return copy(savedMillis = end, since = if (paused) null else now, skippedIndices = skippedIndices + index)
    }

    fun replaceMove(now: Long, move: Move): GuidedSession {
        if (!paused || !move.safe) return this
        val index = plan.intervalIndex(elapsed(now))
        val id = plan.steps.getOrNull(index)?.moveId ?: return this
        if (moves.none { it.id == id && it.position == move.position }) return this
        val steps = plan.steps.mapIndexed { i, step ->
            if (i >= index && step.moveId == id) step.replaceWith(move) else step
        }
        return copy(plan = plan.copy(steps = steps))
    }

    fun encode(): String = JSONObject().apply {
        put("version", 1)
        startedAt?.let { put("startedAt",it) }
        plan.target?.let { put("low",it.first); put("high",it.last) }
        put("day", day.toString())
        put("boot", boot)
        put("saved", savedMillis)
        put("since", since ?: -1L)
        put("title", plan.title)
        put("note", plan.note)
        if (plan.activeRecovery) put("activeRecovery",true)
        plan.mix?.let { put("mix",it.encode()) }
        plan.focus?.let { put("focus",it) }
        put("easy",plan.easy)
        put("skipped",JSONArray(skippedIndices.toList()))
        plan.mode?.let { put("mode", it.name) }
        val rows = JSONArray()
        plan.steps.forEach { step ->
            rows.put(JSONObject().put("title", step.title)
                .put("seconds", step.seconds).put("description", step.description).put("move",step.moveId).put("cardioPhase",step.cardio?.name))
        }
        put("steps", rows)
    }.toString()

    companion object {
        fun start(plan: GuidedPlan, day: LocalDate, now: Long, boot: Int = 0, startedAt: Long? = null) =
            GuidedSession(plan.copy(steps = plan.steps.toList()), day, 0, now, boot, startedAt = startedAt)

        fun decode(raw: String, boot: Int = 0): GuidedSession? = runCatching {
            val obj = JSONObject(raw)
            require(obj.getInt("version") == 1)
            val rows = obj.getJSONArray("steps")
            val steps = List(rows.length()) { i ->
                val row = rows.getJSONObject(i)
                GuidedStep(row.getString("title"), row.getInt("seconds"), row.getString("description"), row.optString("move").ifBlank { null },
                    CardioPhase.entries.find { it.name==row.optString("cardioPhase") })
            }
            val plan = GuidedPlan(obj.getString("title"), steps, obj.getString("note"),
                CoachMode.entries.find { it.name == obj.optString("mode") }, Mix.parse(obj.optString("mix")),
                obj.optInt("focus",-1).takeIf { it in 0..3 }, obj.optBoolean("easy",true),
                coachRange(obj.optString("low"),obj.optString("high")),obj.optBoolean("activeRecovery",false))
            val skipped = obj.optJSONArray("skipped") ?: JSONArray()
            val indices = (0 until skipped.length()).map { skipped.getInt(it) }.toSet()
            require(indices.all { it in steps.indices && steps[it].moveId != null })
            val since = obj.getLong("since")
            require(since >= -1L)
            // elapsedRealtime is valid only on the same boot. Never count shutdown as exercise.
            val sameBoot = obj.getInt("boot") == boot
            GuidedSession(plan, LocalDate.parse(obj.getString("day")), obj.getLong("saved"),
                since.takeIf { sameBoot && it >= 0 }, boot, indices, obj.optLong("startedAt",-1L).takeIf { it > 0 })
        }.getOrNull()
    }
}
