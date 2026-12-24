package cz.parma.fit

import java.time.LocalDate
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test

class Preview72Test {
    private val url = "https://github.com/jiriparma89-ops/Parmic/releases"
    private fun release(tag: String, checksum: Boolean = true): JSONObject {
        val name = if (tag.startsWith("stable-v")) "Parmic.apk" else "Parmic-Preview.apk"
        fun asset(file:String) = JSONObject().put("name",file).put("browser_download_url","$url/download/$tag/$file")
        val assets = JSONArray().put(asset(name))
        if (checksum) assets.put(asset("$name.sha256"))
        return JSONObject().put("tag_name",tag).put("assets",assets).put("html_url","$url/tag/$tag")
    }

    @Test fun numericOrderNeedsCompletedMatchingPairAndCorrectChannel() {
        val rows = JSONArray().put(release("preview-v0.7.11",false))
            .put(release("preview-v0.8.0").put("draft",true)).put(release("stable-v1.2.3"))
            .put(release("preview-v0.7.2")).put(release("preview-v0.7.10")).put(release("preview-v0.7.9"))
        assertEquals("preview-v0.7.10",latestRelease(rows,true)!!.tag)
        assertEquals("stable-v1.2.3",latestRelease(rows,false)!!.tag)
        val bad = release("preview-v0.7.3")
        bad.getJSONArray("assets").getJSONObject(1).put("browser_download_url","https://example.org/Parmic-Preview.apk.sha256")
        assertNull(latestRelease(JSONArray().put(bad),true))
    }

    @Test fun previewUpdatesPreserveReadOnlyHistoryAndRejectSameCode() {
        val old = UpdateIdentity("cz.parma.fit.preview",19,"0.7.1-preview",setOf("preview"))
        val next = old.copy(versionCode=20,versionName="0.7.2-preview")
        val tag = latestRelease(JSONArray().put(release("preview-v0.7.2")).put(release("preview-v0.7.1")),true)!!.tag
        val row = """[{"day":"2026-12-24","name":"test"}]"""
        val diary = mapOf("foods" to row,"workouts" to row,"shifts" to """{"2026-12-24":"N"}""")
        val weights = mapOf("2026-12-24" to "84.5")
        val oldCheck = historyCheck(19,diary,weights,setOf("READ_STEPS","READ_SLEEP"))
        verifyUpdate(old,next,tag)
        assertThrows(IllegalArgumentException::class.java) { verifyUpdate(next,next,tag) }
        assertEquals(oldCheck.copy(version=20),historyCheck(20,diary,weights,oldCheck.permissions))
    }

    @Test fun dashboardDoesNotCountSuggestedFoodOrInventSleep() {
        val day = LocalDate.of(2026,12,24)
        val settings = mapOf(MealSlot.SNACK.key(day) to DinnerBatch(Dinner.APPLE_CUP).encode(),
            MealSlot.DINNER.key(day) to DinnerBatch(Dinner.BOWL).encode())
        assertTrue(nextMealLine(day,emptySet(),settings).startsWith("Svačina"))
        assertTrue(nextMealLine(day,setOf("Svačina"),settings).startsWith("Večeře"))
        assertFalse(nextMealLine(day.plusDays(1),emptySet(),settings).contains("kcal"))
        assertFalse(sleepLine(null,false).contains("0"))
        assertTrue(sleepLine(CoachSleep(405,"Garmin"),false).contains("6 h 45 min"))
    }

    @Test fun shoppingCheckmarksExpireOnChangedOrRemovedAmountsWithoutTouchingInventory() {
        val checks = ShoppingChecks()
        val original = mapOf(PantryItem.APPLE to 150, PantryItem.RYE to 90)
        original.forEach { (item,g) -> checks.mark(item,g,true) }
        assertEquals(original.keys,checks.reconcile(original))
        assertEquals(setOf(PantryItem.APPLE),checks.reconcile(original + (PantryItem.RYE to 150)))
        assertTrue(checks.reconcile(emptyMap()).isEmpty())
        assertTrue(checks.reconcile(original).isEmpty())
        assertEquals(90,original[PantryItem.RYE])
    }
}
