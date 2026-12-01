package cn.campuslife.assistant.journal

import android.app.Activity
import android.content.Intent
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.EditText
import android.widget.ListView
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import androidx.test.filters.SdkSuppress
import cn.campuslife.assistant.home.ToolNavigation
import cn.campuslife.assistant.planner.PlannerActivity
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.time.LocalDate
import java.util.UUID

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = 29)
class SuccessJournalDeviceTest {
    private val instrumentation = InstrumentationRegistry.getInstrumentation()
    private val app = instrumentation.targetContext

    @Test fun homeSlotAndLegacyRoutesStaySeparate() {
        ActivityScenario.launch(cn.campuslife.assistant.home.ToolManagementActivity::class.java).use { scenario ->
            val monitor = instrumentation.addMonitor("cn.campuslife.assistant.journal.SuccessJournalActivity", null, false)
            try {
                scenario.onActivity { ToolNavigation.open(it, "planner") }
                val journal = requireNotNull(monitor.waitForActivityWithTimeout(5_000))
                val legacy = instrumentation.addMonitor(PlannerActivity::class.java.name, null, false)
                try {
                    instrumentation.runOnMainSync { click(journal.window.decorView, "旧倒数日") }
                    val old = requireNotNull(legacy.waitForActivityWithTimeout(5_000))
                    instrumentation.runOnMainSync { old.finish(); journal.finish() }
                } finally { instrumentation.removeMonitor(legacy) }
            } finally { instrumentation.removeMonitor(monitor) }
        }
    }

    @Test fun blankSaveDraftRecreationPersistenceEditHistoryAndDelete() {
        val original = "整理了一份课堂笔记 ${UUID.randomUUID()}"
        val edited = "整理好笔记，还帮同学复习了"
        val yesterday = LocalDate.now().minusDays(1).toString()
        val history = "跑了两圈"
        val prefs = app.getSharedPreferences("success_journal", 0)
        val saved = prefs.all
        val route = Intent().setClassName(app, "cn.campuslife.assistant.journal.SuccessJournalActivity")
        try {
            assertTrue(prefs.edit().clear().putString(yesterday, "[\"$history\"]").commit())
            ActivityScenario.launch<Activity>(route).use { scenario ->
                scenario.onActivity { click(it.window.decorView, "写一件") }
                fun tap(label: String) = scenario.onActivity {
                    val dialog = windows().first { root -> contains(root, label) }
                    click(dialog, label)
                }
                fun setInput(value: String) = scenario.onActivity {
                    windows().asSequence().flatMap(::walk).filterIsInstance<EditText>()
                        .first { it.isShown }.setText(value)
                }
                tap("保存")
                assertFalse(prefs.contains(LocalDate.now().toString()))
                setInput(original)
                scenario.recreate()
                tap("保存")
                scenario.onActivity { assertTrue(contains(it.window.decorView, original)) }
                scenario.recreate()
                scenario.onActivity { click(it.window.decorView, original) }
                setInput(edited)
                tap("保存")
                scenario.onActivity { assertTrue(contains(it.window.decorView, edited)) }
                scenario.onActivity { click(it.window.decorView, "往日") }
                scenario.onActivity {
                    val days = windows().asSequence().flatMap(::walk).filterIsInstance<ListView>().first { it.isShown }
                    assertEquals(1, days.count)
                    assertTrue(days.performItemClick(null, 0, days.adapter.getItemId(0)))
                }
                scenario.onActivity { assertTrue(contains(it.window.decorView, history)); assertFalse(contains(it.window.decorView, edited)) }
                scenario.onActivity { click(it.window.decorView, "回到今天") }
                scenario.onActivity { click(it.window.decorView, edited) }
                tap("删除")
                tap("确认删除")
                scenario.onActivity { assertFalse(contains(it.window.decorView, edited)) }
                assertEquals("[\"$history\"]", prefs.getString(yesterday, null))
            }
        } finally {
            val editor = prefs.edit().clear()
            saved.forEach { (k, v) -> editor.putString(k, v as String) }
            assertTrue(editor.commit())
        }
    }

    private fun windows() = WindowInspector.getGlobalWindowViews().asReversed()

    private fun contains(root: View, label: String) = walk(root).any { it is TextView && it !is EditText && it.text.toString() == label }

    private fun click(root: View, label: String) {
        val text = walk(root).first { it is TextView && it.text.toString() == label }
        val target = generateSequence(text) { it.parent as? View }.first { it.isClickable }
        assertTrue(target.performClick())
    }

    private fun walk(view: View): Sequence<View> = sequence {
        yield(view)
        if (view is ViewGroup) for (i in 0 until view.childCount) yieldAll(walk(view.getChildAt(i)))
    }
}
