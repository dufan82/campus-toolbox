package cn.campuslife.assistant.home

import org.junit.Assert.*
import org.junit.Test

class HomeLayoutTest {
    @Test fun removedGateDoesNotReturnAndExistingChoicesSurviveUpgrade() {
        val result=HomeLayout(listOf("planner","gate","map","schedule","watermark"),setOf("gate","map")).normalized()
        assertEquals(listOf("planner","map","schedule","watermark","daily60","sync"),result.order)
        assertEquals(setOf("map"),result.hidden)
        assertEquals(listOf("planner","watermark","daily60","sync"),result.visible())
        assertFalse(ToolCatalog.tools.any { it.id=="gate" })
    }
    @Test fun retiredToolsDisappearWhileLegacySurvivorOrderAndHiddenChoiceRemain() {
        val result=HomeLayout(listOf("batch","watermark","favorites","planner","map","schedule"),
            setOf("favorites","batch","planner")).normalized()
        assertEquals(listOf("watermark","planner","map","schedule","daily60","sync"),result.order)
        assertEquals(setOf("planner"),result.hidden)
        assertEquals(listOf("watermark","daily60","sync"),result.visible())
        assertEquals("成功日记",ToolCatalog.tools.single { it.id=="planner" }.title)
    }
    @Test fun normalizationKeepsOrderAddsNewToolsAndRejectsExpressIds() {
        val result=HomeLayout(listOf("planner","pdd_code","map","planner","gone"),setOf("map","pdd_code" )).normalized()
        assertEquals(listOf("planner","map","daily60","watermark","sync","schedule"),result.order)
        assertEquals(setOf("map","schedule"),result.hidden)
        assertFalse(result.visible().contains("pdd_code"))
    }
    @Test fun draggingVisibleToolsKeepsHiddenSlotsAndRejectsUnavailableTargets() {
        val home=HomeLayout(listOf("planner","map","sync","schedule","watermark","daily60"),setOf("sync"))
        val moved=home.moveTo("planner","daily60",visibleOnly=true)
        assertEquals(listOf("watermark","map","sync","schedule","daily60","planner"),moved.order)
        assertEquals(home.hidden,moved.hidden)
        for (id in listOf("sync","map","schedule","pdd_packages","planner")) {
            assertEquals(home,home.moveTo("planner",id,visibleOnly=true))
        }
        assertEquals(home,home.moveTo("map","planner"))
        assertEquals("sync",home.moveTo("sync","planner").order.first())
    }
    @Test fun moveAndHideNeverLoseOtherTools() {
        val state=HomeLayout.defaults().hide("schedule",false).move("watermark",-1).hide("planner",true)
        assertEquals(listOf("watermark","daily60","sync"),state.visible())
        assertEquals(listOf("watermark","daily60","sync","planner","map","schedule"),state.order)
        assertEquals(listOf("daily60","watermark","sync","planner"),HomeLayout.defaults().visible())
        assertTrue(ToolCatalog.tools.map {it.id}.containsAll(listOf("map","schedule")))
        assertEquals(state,state.normalized())
    }
    @Test fun retiredStoryDoesNotReappear() {
        val old=HomeLayout(listOf("story","planner","map","schedule","watermark"),setOf("map","story"))
        assertEquals(listOf("planner","watermark","daily60","sync"),old.visible())
        assertEquals(setOf("map"),old.normalized().hidden)
        assertFalse(old.hide("story",false).visible().contains("story"))
    }
    @Test fun unknownMoveCannotChangeLayoutAndAllHiddenIsAllowed() {
        val state=HomeLayout.defaults()
        assertEquals(state,state.move("pdd_packages",1))
        assertTrue(state.copy(hidden=state.order.toSet()).visible().isEmpty())
    }
    @Test fun daily60AppendsWithoutChangingSavedChoicesAndCanMoveHideRestore() {
        val old=HomeLayout(listOf("story","planner","map","schedule","watermark"),setOf("map","story"))
        val upgraded=old.normalized()
        assertEquals(old.order-"story",upgraded.order.dropLast(2));assertEquals(listOf("daily60","sync"),upgraded.order.takeLast(2))
        assertEquals(old.hidden-"story",upgraded.hidden)
        assertFalse("daily60" in upgraded.hide("daily60",true).visible())
        assertTrue("daily60" in upgraded.hide("daily60",true).hide("daily60",false).visible())
        assertEquals("daily60",upgraded.move("daily60",-5).order.first())
        assertFalse(ToolCatalog.tools.any {it.id in setOf("pdd_packages","pdd_code","douyin")})
    }
}
