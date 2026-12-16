package cn.campuslife.assistant.planner

import android.content.Context
import android.content.ContextWrapper
import androidx.test.platform.app.InstrumentationRegistry
import cn.campuslife.assistant.data.AtomicJsonFile
import org.json.JSONObject
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.LocalDate

class PlannerStoreTest {
    private fun isolated(): Context {
        val base = InstrumentationRegistry.getInstrumentation().targetContext
        val dir = File(base.cacheDir, "planner-test-${PlannerRules.newId()}").apply { mkdirs() }
        return object : ContextWrapper(base) {
            override fun getApplicationContext(): Context = this
            override fun getFilesDir() = dir
        }
    }
    @Test fun roundTripPreservesStableIdsAndOptionalFields() {
        val context = isolated()
        val item = TodoItem(PlannerRules.newId(), "Fixture", LocalDate.of(2026,1,31), category="Fixture", repeat=Repeat.MONTHLY)
        val data = PlannerState(todos=listOf(item),countdowns=listOf(CountdownItem(PlannerRules.newId(),"Fixture",LocalDate.of(2024,2,29),yearly=true)))
        PlannerStore(context).write(data)
        assertEquals(data,PlannerStore(context).read())
        val edited = item.copy(title="Edited",revision=PlannerRules.newId())
        PlannerStore(context).write(data.copy(todos=listOf(edited)))
        assertEquals(item.id,PlannerStore(context).read().todos.single().id)
    }
    @Test fun malformedVersionTypesAndDatesAreNotSilentlyReset() {
        val context = isolated()
        val file = AtomicJsonFile(context,"planner-v1.json")
        listOf("""{"version":2,"todos":[],"countdowns":[],"delivered":{}}""",
            """{"version":1,"todos":"wrong","countdowns":[],"delivered":{}}""",
            """{"version":1,"todos":[],"countdowns":[{"id":"bad"}],"delivered":{}}""").forEach {
            file.write(JSONObject(it))
            assertThrows(Exception::class.java) { PlannerStore(context).read() }
            assertEquals(JSONObject(it).toString(), file.read()!!.toString())
        }
    }
}
