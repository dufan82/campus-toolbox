package cn.campuslife.assistant.home

data class ToolboxTool(val id: String,val title: String,val subtitle: String,val glyph: String,val defaultVisible: Boolean=true)

object ToolCatalog {
    val tools=listOf(
        ToolboxTool("map","校园地图","平潭校区 · 搜楼栋","map"),
        ToolboxTool("schedule","课程表","本周安排与今日课程","calendar"),
        ToolboxTool("watermark","照片水印","单张制作 · 高清另存","image"),
        ToolboxTool("planner","成功日记","记下今天做成的小事","journal"),
        ToolboxTool("story","随记","生活故事与个人随笔","book"),
        ToolboxTool("daily60","每日60秒","每日简报","news")
    )
}

data class HomeLayout(val order: List<String>,val hidden: Set<String>) {
    fun normalized(): HomeLayout {
        val ids=ToolCatalog.tools.map { it.id }
        val known=order.filter { it in ids }.distinct()
        val added=ids-known.toSet()
        return HomeLayout(known+added,hidden.intersect(ids.toSet())+ToolCatalog.tools.filter { it.id in added && !it.defaultVisible }.map { it.id })
    }
    fun visible(): List<String> { val state=normalized();return state.order.filterNot { it in state.hidden } }
    fun move(id: String,delta: Int): HomeLayout {
        val state=normalized();val from=state.order.indexOf(id);if(from<0) return state
        val items=state.order.toMutableList();items.removeAt(from);items.add((from+delta).coerceIn(0,items.size),id)
        return state.copy(order=items)
    }
    fun moveTo(source: String,target: String,visibleOnly: Boolean=false): HomeLayout {
        val state=normalized()
        val slots=state.order.filterNot { visibleOnly && it in state.hidden }
        val from=slots.indexOf(source);val to=slots.indexOf(target)
        if(from<0 || to<0 || from==to)return state
        val reordered=slots.toMutableList().apply { removeAt(from);add(to,source) }.iterator()
        return state.copy(order=state.order.map { if(visibleOnly && it in state.hidden)it else reordered.next() })
    }
    fun hide(id: String,value: Boolean): HomeLayout {
        val state=normalized();if(id !in state.order) return state
        return state.copy(hidden=if(value) state.hidden+id else state.hidden-id)
    }
    companion object { fun defaults()=HomeLayout(ToolCatalog.tools.map { it.id },ToolCatalog.tools.filterNot { it.defaultVisible }.map { it.id }.toSet()) }
}
