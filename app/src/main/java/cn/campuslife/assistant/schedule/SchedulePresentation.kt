package cn.campuslife.assistant.schedule

data class ScheduleBlock(val weekday: Int, val startPeriod: Int, val endPeriod: Int, val courses: List<Course>)

/** Display rules only: never modifies the stored timetable or merges course records. */
object SchedulePresentation {
    fun periodLabel(index: Int) = schoolSlot(index)
    fun periodRange(course: Course) = schoolRange(course.startPeriod, course.endPeriod)

    fun clock(periods: List<SchedulePeriod>, start: Int, end: Int): String {
        val from = periods.getOrNull(start - 1)?.start ?: return "时间未设置"
        val to = periods.getOrNull(end - 1)?.end ?: return "时间未设置"
        return "$from–$to"
    }

    fun compactRoom(room: String): String {
        val prefix = room.substringBefore('(').substringBefore('（').trim()
        return if (prefix.any { it.isDigit() }) prefix else room.trim()
    }

    fun checkLabel(record: SchoolCheckRecord?): String {
        if (record == null) return "尚未检查"
        val outcome = SchoolCheckOutcome.legacy(record)
        return when (outcome.phase) {
            SchoolCheckPhase.CHECKING -> "正在检查…"
            SchoolCheckPhase.INTERRUPTED -> "检查中断"
            SchoolCheckPhase.FAILED -> record.result.ifBlank { "检查失败" }
            SchoolCheckPhase.REVIEW -> "发现变化，待确认"
            SchoolCheckPhase.COMPLETE -> when {
                outcome.applied == true && outcome.protectedGroups > 0 -> "部分已更新，${outcome.protectedGroups}组保留"
                outcome.applied == true -> "本机已更新"
                outcome.differences == false -> "课表无变化"
                outcome.applied == false && outcome.differences == true -> "有差异，未更新"
                else -> "更新结果待确认"
            }
        }
    }

    fun colorIndex(name: String) = Math.floorMod(name.hashCode(), 6)
    fun blocks(courses: List<Course>): List<ScheduleBlock> {
        val result = mutableListOf<ScheduleBlock>()
        for ((day, entries) in courses.groupBy { it.weekday }.toSortedMap()) {
            var members = mutableListOf<Course>()
            var end = 0
            fun flush() { if (members.isNotEmpty()) result.add(ScheduleBlock(day, members.first().startPeriod, end, members.toList())) }
            for (course in entries.sortedWith(compareBy({ it.startPeriod }, { it.endPeriod }, { it.id }))) {
                if (members.isNotEmpty() && course.startPeriod > end) { flush(); members = mutableListOf(); end = 0 }
                members.add(course); end = maxOf(end, course.endPeriod)
            }
            flush()
        }
        return result
    }
}
