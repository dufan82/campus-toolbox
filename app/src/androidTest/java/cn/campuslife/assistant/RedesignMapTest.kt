package cn.campuslife.assistant

import android.app.Activity
import android.content.Intent
import android.graphics.Rect
import android.os.Build
import android.view.View
import android.view.ViewGroup
import android.view.inspector.WindowInspector
import android.widget.*
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import cn.campuslife.assistant.map.*
import cn.campuslife.assistant.ui.Ui
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test

/** Dedicated-emulator, native Views only. No SDK initialization or external navigation. */
class RedesignMapTest {
    private val instrumentation get()=InstrumentationRegistry.getInstrumentation()
    private val context get()=instrumentation.targetContext
    private fun all(view: View): List<View> = listOf(view)+if(view is ViewGroup) (0 until view.childCount).flatMap { all(view.getChildAt(it)) } else emptyList()
    private fun tagged(activity: Activity,tag: String): View = requireNotNull(activity.window.decorView.findViewWithTag<View>(tag)) { "Missing $tag" }
    private fun emulatorOnly() { assumeTrue(Build.VERSION.SDK_INT>=29 && Build.HARDWARE in setOf("ranchu","goldfish")) }
    private fun field(activity: Activity,name: String,value: Any?) {
        activity.javaClass.getDeclaredField(name).apply { isAccessible=true }.set(activity,value)
    }
    private fun dialogView(match: (View)->Boolean): View = requireNotNull(
        WindowInspector.getGlobalWindowViews().asReversed().firstNotNullOfOrNull { all(it).firstOrNull(match) })

    private fun mapFixture(block: (CampusMapActivity,MapScreen)->Unit) {
        emulatorOnly()
        val prefs=context.getSharedPreferences("campus_map",0)
        val existed=prefs.contains("privacy_consent_v1");val consent=prefs.getBoolean("privacy_consent_v1",false)
        try {
            assertTrue(prefs.edit().putBoolean("privacy_consent_v1",false).commit())
            ActivityScenario.launch<CampusMapActivity>(Intent(context,CampusMapActivity::class.java)).use { scenario ->
                scenario.onActivity { activity ->
                    assertNull(activity.javaClass.getDeclaredField("mapView").apply { isAccessible=true }.get(activity))
                    val screen=MapScreen(activity)
                    val chrome=CampusMapChrome(activity,screen);chrome.addMapControls()
                    field(activity,"screen",screen);field(activity,"mapChrome",chrome)
                    block(activity,screen)
                }
            }
        } finally {
            val editor=prefs.edit()
            if(existed) editor.putBoolean("privacy_consent_v1",consent) else editor.remove("privacy_consent_v1")
            assertTrue(editor.commit())
        }
    }

    @Test fun mapFloatingSearchUsesRealLocalResultsAndOnlyOneSelectedNavigation() = mapFixture { activity,screen ->
        fun search() { activity.javaClass.getDeclaredMethod("search").apply { isAccessible=true }.invoke(activity) }
        screen.onSearch={ search() }
        screen.onChoose={ place ->
            activity.javaClass.getDeclaredMethod("selectPlace",MapPlace::class.java,VisitReason::class.java)
                .apply { isAccessible=true }.invoke(activity,place,VisitReason.USER_SELECTION)
        }
        screen.query.setText("食堂");tagged(activity,"map_search").performClick()
        val rows=all(screen.root).filter { it.tag?.toString()?.startsWith("campus_place_")==true && it.isClickable }
        assertTrue("Use the real local campus directory",rows.isNotEmpty())
        assertEquals(View.GONE,tagged(activity,"map_results").visibility)
        assertTrue(generateSequence(rows.first().parent) { it.parent }.any { it===screen.query.parent.parent.parent })
        rows.first().performClick()
        val bottom=tagged(activity,"map_results")
        assertEquals(View.VISIBLE,bottom.visibility)
        assertEquals(1,all(bottom).filterIsInstance<Button>().size)
        assertNotNull(bottom.findViewWithTag<View>("map_navigate"))
        assertTrue(all(screen.root).none { it.tag?.toString()?.startsWith("campus_place_")==true })
        var navigated: MapPlace?=null
        screen.onNavigate={ navigated=it };tagged(activity,"map_navigate").performClick()
        assertNotNull(navigated)
        screen.query.setText("");tagged(activity,"map_search").performClick()
        assertEquals(View.GONE,tagged(activity,"map_results").visibility)
        assertEquals(View.GONE,tagged(activity,"map_search_choices").visibility)
        val removed=setOf("附近","全部","教学","宿舍","食堂","运动","服务","收藏","店铺")
        assertTrue(all(screen.root).filterIsInstance<Button>().none { it.text.toString() in removed })
        assertNull(screen.root.findViewWithTag<View>("map_favorites"))
        assertNull(activity.javaClass.getDeclaredField("sdk").apply { isAccessible=true }.get(activity))
    }

    @Test fun mapControlsAndReferencePrivacyCallbacksRemainAvailableWithoutSdk() = mapFixture { activity,screen ->
        var located=0;var campus=0;var reference=0;var privacy=0;var maintenance=0
        screen.onLocate={ located++ };screen.onCampus={ campus++ };screen.onReference={ reference++ };screen.onPrivacy={ privacy++ }
        tagged(activity,"map_locate").performClick();tagged(activity,"map_campus").performClick()
        assertEquals(1,located);assertEquals(1,campus)
        tagged(activity,"map_options").performClick()
        assertTrue(dialogView { it.tag=="map_reference" }.performClick());assertEquals(1,reference)
        screen.onMaintenance={ maintenance++ }
        tagged(activity,"map_options").performClick()
        assertTrue(dialogView { it.tag=="map_maintenance" }.performClick());assertEquals(1,maintenance)
        tagged(activity,"map_options").performClick()
        assertTrue(dialogView { it is TextView && it.text.toString()=="地图说明与隐私设置" }.performClick());assertEquals(1,privacy)
        for(tag in listOf("map_locate","map_campus","map_options","map_search")) {
            val button=tagged(activity,tag)
            assertTrue(button.minimumHeight>=Ui.dp(activity,48))
        }
    }
}
