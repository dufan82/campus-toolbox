package cn.campuslife.assistant.schedule

import java.time.LocalTime

// Only presentation changes. Existing records and 12-node H5 schedules store one-based slots.
fun schoolSlot(slot: Int) = when (slot) {
    5, 6 -> "中午${slot - 4}"
    in 7..12 -> "第${slot - 2}节"
    else -> "第${slot}节"
}

fun schoolRange(start: Int, end: Int): String = when {
    start == end -> schoolSlot(start)
    start >= 7 && end <= 12 -> "第${start - 2}–${end - 2}节"
    end <= 4 || start > 12 -> "第$start–${end}节"
    else -> "${schoolSlot(start)}–${schoolSlot(end)}"
}

internal val campusPeriods = listOf("08:30","09:20","10:25","11:15","12:10","13:05",
    "14:00","14:50","15:55","16:45","18:30","19:15").mapIndexed { index, time ->
    val start = LocalTime.parse(time)
    SchedulePeriod(schoolSlot(index+1),start,start.plusMinutes(45))
}

// A compact timetable is only identifiable by its clock, never by a bare node number.
internal fun normalizeSchoolSlots(periods: List<SchedulePeriod>, rows: List<SchoolLesson>):
    Pair<List<SchedulePeriod>, List<SchoolLesson>> {
    if (periods.size != 10 || periods[4].start != LocalTime.of(14,0)) return periods to rows
    val slots = (1..4).toList() + (7..12).toList()
    require(slots.indices.all { periods[it].start == campusPeriods[slots[it]-1].start &&
        periods[it].end == campusPeriods[slots[it]-1].end }) { "学校作息与标准节次不符，请核对课表" }
    return campusPeriods to rows.map {
        require(it.startPeriod in 1..10 && it.endPeriod in it.startPeriod..10 &&
            !(it.startPeriod <= 4 && it.endPeriod >= 5)) { "无法确认跨午间节次，请核对学校课表" }
        it.copy(startPeriod=slots[it.startPeriod-1],endPeriod=slots[it.endPeriod-1])
    }
}

// Labels may change independently from bell times; a time edit must still block automatic writes.
internal fun List<SchedulePeriod>.sameClockAs(other: List<SchedulePeriod>) =
    this == other || (size == 12 && other.size == 12 && indices.all {
        this[it].start == other[it].start && this[it].end == other[it].end
    })
