package cn.campuslife.assistant

import android.graphics.Bitmap
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import cn.campuslife.assistant.home.HomeLayout
import cn.campuslife.assistant.home.HomeLayoutStore
import cn.campuslife.assistant.schedule.*
import cn.campuslife.assistant.testing.TestFilesSnapshot
import cn.campuslife.assistant.ui.MainActivity
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime

/** Offline, isolated test installation. No school requests or simulated sync history. */
class HomeDesignDeviceTest {
    private val inst=InstrumentationRegistry.getInstrumentation()
    private val app=inst.targetContext

    private fun await(scenario:ActivityScenario<MainActivity>, ready:(View)->Boolean) {
        val until=SystemClock.uptimeMillis()+8000
        while(SystemClock.uptimeMillis()<until) {
            var found=false
            scenario.onActivity { found=it.hasWindowFocus() && ready(it.window.decorView) }
            if(found) return
            SystemClock.sleep(50)
        }
        fail("Home didn't settle")
    }

    private fun assertLines(view:View) {
        if(view.visibility!=View.VISIBLE) return
        if(view is TextView && view.text.isNotEmpty()) {
            val lines=checkNotNull(view.layout)
            assertTrue(view.text.toString(), lines.height<=view.height-view.compoundPaddingTop-view.compoundPaddingBottom+1)
            for(i in 0 until lines.lineCount) {
                assertEquals(view.text.toString(),0,lines.getEllipsisCount(i))
                assertTrue(view.text.toString(),lines.getLineMax(i)<=lines.width+2)
            }
        }
        if(view is ViewGroup) for(i in 0 until view.childCount) assertLines(view.getChildAt(i))
    }

    @Test fun localLessonAndRealPoemInReflowingHome() {
        val files=TestFilesSnapshot.capture(app.filesDir,listOf(ScheduleStore.FILE_NAME,ScheduleStore.FILE_NAME+".bak",
            ScheduleStore.IMPORT_UNDO_FILE,ScheduleStore.IMPORT_UNDO_FILE+".bak"))
        val store=ScheduleStore(app)
        val prefs=HomeLayoutStore(app);val saved=prefs.load()
        val today=LocalDate.now()
        val slot=when {
            LocalTime.now()<LocalTime.of(8,30) -> 1
            LocalTime.now()<LocalTime.of(14,0) -> 7
            LocalTime.now()<LocalTime.of(15,55) -> 9
            else -> 11
        }
        val course=Course("00000000-0000-0000-0000-000000000051","平面专题实践","","基础实训平台201",
            today.dayOfWeek.value,slot,slot+1,1,2,WeekPattern.EVERY,null)
        val data=ScheduleData(Semester(today.with(DayOfWeek.MONDAY),2),courses=listOf(course))
        try {
            store.replaceWithBackup(store.load(),data,true)
            prefs.save(HomeLayout.defaults())
            ActivityScenario.launch(MainActivity::class.java).use { screen ->
                await(screen) { root ->
                    root.findViewWithTag<View>("home_tool_sync")?.width?.let {it>0}==true &&
                    root.findViewWithTag<TextView>("home_course_title").text.isNotEmpty() &&
                    root.findViewWithTag<TextView>("home_poem_text").text.isNotBlank()
                }
                inst.waitForIdleSync()
                SystemClock.sleep(450)
                var before=""
                screen.onActivity { a ->
                    val root=a.window.decorView
                    val card=root.findViewWithTag<View>("home_next_lesson")
                    val expected=cn.campuslife.assistant.home.HomeSchedulePreview.card(data,java.time.LocalDateTime.now())
                    assertTrue(card.isClickable)
                    assertEquals(expected.title,root.findViewWithTag<TextView>("home_course_title").text.toString())
                    if(expected.time.isNotEmpty()) {
                        assertTrue(card.contentDescription.contains(expected.time))
                        assertTrue(card.contentDescription.contains(course.classroom))
                    }
                    val tiles=listOf("daily60","watermark","sync","planner").map {root.findViewWithTag<View>("home_tool_"+it)}
                    assertTrue(tiles.all {it.isClickable && it.isLongClickable})
                    assertTrue(tiles[0].left<tiles[1].left)
                    assertTrue(tiles.all { kotlin.math.abs(tiles[0].width-it.width)<=1 })
                    assertTrue(tiles.all { tiles[0].height==it.height })
                    assertNull(root.findViewWithTag<View>("home_tool_map"))
                    assertNull(root.findViewWithTag<View>("home_tool_story"))
                    assertLines(root.findViewWithTag<View>("home_scroll"))
                    assertLines(root.findViewWithTag<View>("main_bottom_navigation"))
                    before=root.findViewWithTag<TextView>("home_poem_text").text.toString()
                }
                if(InstrumentationRegistry.getArguments().getString("captureHome")=="true") {
                    val picture=inst.uiAutomation.takeScreenshot()
                    val file=File(app.getExternalFilesDir("verification"),"home-local-course.png")
                    file.outputStream().use {assertTrue(picture.compress(Bitmap.CompressFormat.PNG,100,it))}
                    picture.recycle()
                }
                screen.onActivity { assertTrue(it.window.decorView.findViewWithTag<View>("home_poem_content").performClick()) }
                await(screen) { root -> root.findViewWithTag<TextView>("home_poem_text").text.toString()!=before }
            }
        } finally {
            files.restore()
            prefs.save(saved)
        }
    }

    @Test fun homeShortcutsLaunchActualDestinations() {
        val prefs=HomeLayoutStore(app);val saved=prefs.load()
        val routes=mapOf("home_settings" to "ui.SettingsActivity","home_next_lesson" to "schedule.ScheduleActivity",
            "home_tool_daily60" to "daily.Daily60Activity","home_tool_watermark" to "ui.WatermarkActivity",
            "home_tool_sync" to "schedule.ScheduleTransferActivity","home_tool_planner" to "journal.SuccessJournalActivity",
            "home_all_tools" to "home.ToolManagementActivity")
        try {
            prefs.save(HomeLayout.defaults())
            ActivityScenario.launch(MainActivity::class.java).use { screen ->
                for((tag,suffix) in routes) {
                    await(screen) { it.findViewWithTag<View>(tag)?.isClickable==true }
                    val monitor=inst.addMonitor("cn.campuslife.assistant."+suffix,null,false)
                    try {
                        screen.onActivity { assertTrue(it.window.decorView.findViewWithTag<View>(tag).performClick()) }
                        val actual=inst.waitForMonitorWithTimeout(monitor,5000)
                        assertNotNull(tag,actual)
                        inst.waitForIdleSync()
                        inst.runOnMainSync { actual!!.finish() }
                        inst.waitForIdleSync()
                    } finally { inst.removeMonitor(monitor) }
                }
            }
        } finally { prefs.save(saved) }
    }
}
