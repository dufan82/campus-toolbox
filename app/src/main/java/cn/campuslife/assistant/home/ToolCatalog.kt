package cn.campuslife.assistant.home

data class ToolboxTool(val id: String,val title: String,val subtitle: String,val glyph: String,val defaultVisible: Boolean=true)

object ToolCatalog {
    val tools=listOf(
        ToolboxTool("daily60","每日60秒","一分钟看简报","news"),
        ToolboxTool("watermark","照片水印","选照片，加水印","image"),
        ToolboxTool("sync","课表同步","查看课程变动","sync"),
        ToolboxTool("planner","成功日记","记录今天的小事","journal"),
        ToolboxTool("map","校园地图","平潭校区 · 搜楼栋","map",false),
        ToolboxTool("schedule","课程表","本周安排与今日课程","calendar",false)
    )
    // Keep the two legacy slots in the persisted list, including any existing visibility choices.
    val libraryOnly = setOf("map","schedule")
}

data class HomeLayout(val order: List<String>,val hidden: Set<String>) {
    fun normalized(): HomeLayout {
        val ids=ToolCatalog.tools.map { it.id }
        val known=order.filter { it in ids }.distinct()
        val added=ids-known.toSet()
        return HomeLayout(known+added,hidden.intersect(ids.toSet())+ToolCatalog.tools.filter { it.id in added && !it.defaultVisible }.map { it.id })
    }
    fun editable() = normalized().order.filterNot { it in ToolCatalog.libraryOnly }
    fun visible() = editable().filterNot { it in hidden }
    fun move(id: String,delta: Int): HomeLayout {
        val state=normalized()
        val slots=state.editable()
        val from=slots.indexOf(id)
        if(from<0) return state
        return state.moveTo(id,slots[(from+delta).coerceIn(slots.indices)])
    }
    fun moveTo(source: String,target: String,visibleOnly: Boolean=false): HomeLayout {
        val state=normalized()
        val slots=if (visibleOnly) state.visible() else state.editable()
        val from=slots.indexOf(source);val to=slots.indexOf(target)
        if(from<0 || to<0 || from==to)return state
        val reordered=slots.toMutableList().apply { removeAt(from);add(to,source) }.iterator()
        return state.copy(order=state.order.map { if(it in slots) reordered.next() else it })
    }
    fun hide(id: String,value: Boolean): HomeLayout {
        val state=normalized();if(id !in state.order) return state
        return state.copy(hidden=if(value) state.hidden+id else state.hidden-id)
    }
    companion object { fun defaults()=HomeLayout(ToolCatalog.tools.map { it.id },ToolCatalog.tools.filterNot { it.defaultVisible }.map { it.id }.toSet()) }
}
