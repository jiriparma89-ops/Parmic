package cz.parma.fit

import org.junit.Assert.*
import org.junit.Test

class DiaryArchiveTest {
    private val secret = "sample-test-phrase".toCharArray()
    private val rows: DiaryCopy = mapOf(
        "parma_fit" to mapOf("foods" to """[{"day":"2026-03-03","time":"00:01","name":"Řízek","kcal":331}]""",
            "shifts" to """{"2026-03-04":"SD"}""", "heavy.2026-03-03" to true, "freeUntil.2026-03-03" to 1190,
            "workouts" to """[{"day":"2026-03-04","minutes":27}]"""),
        "parmic_manual_weight_kg" to mapOf("2026-03-03" to "83.75"),
        "parmic_weight_target" to mapOf("kg" to "78"),
        "guided_session_v1" to mapOf("ended.1" to 1720000000000L,"voice" to false),
        "dinnerPlanV1" to mapOf("days" to 4,"OATS" to 125))
    @Test fun exactRoundTripIncludesTypesAndLargeHistory() {
        val long = rows + ("parma_fit" to rows.getValue("parma_fit").plus("text" to "Ž".repeat(68000)))
        val file = sealDiary(long,secret)
        assertFalse(file.decodeToString().contains("Řízek"))
        assertEquals(long,openDiary(file,secret))
        assertEquals(long,openDiary(file,secret))
    }
    @Test fun wrongPasswordChangedByteAndTruncationFailClosed() {
        val file = sealDiary(rows,secret)
        assertTrue(runCatching { openDiary(file,"wrong-test-secret".toCharArray()) }.isFailure)
        assertTrue(runCatching { openDiary(file.copyOf(file.size-1),secret) }.isFailure)
        file[40] = (file[40].toInt() xor 1).toByte()
        assertTrue(runCatching { openDiary(file,secret) }.isFailure)
    }
    @Test fun invalidStoreDamagedDiaryAndRunningTimerRefused() {
        assertTrue(runCatching { (rows - "parma_fit").checked() }.isFailure)
        assertTrue(runCatching { (rows + ("parma_fit" to mapOf("foods" to "{"))).checked() }.isFailure)
        assertTrue(runCatching { (rows + ("guided_session_v1" to mapOf("running" to "x"))).checked() }.isFailure)
        assertTrue(runCatching { (rows + ("guided_session_v1" to mapOf("voice" to "true"))).checked() }.isFailure)
    }
}
