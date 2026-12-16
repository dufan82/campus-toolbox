package cn.campuslife.assistant.schedule

import org.junit.Assert.*
import org.junit.Test

class SchedulePresentationTest {
    private fun course(id: Int, start: Int, end: Int, day: Int = 1) = Course("00000000-0000-0000-0000-${id.toString().padStart(12, '0')}", "设计课", "", "", day, start, end, 1, 20, WeekPattern.EVERY, null)
    @Test fun consecutivePeriodsAreOneBlockAndAdjacentCoursesRemainSeparate() {
        val first = course(1, 1, 2); val second = course(2, 3, 4)
        val blocks = SchedulePresentation.blocks(listOf(second, first))
        assertEquals(listOf(1, 3), blocks.map { it.startPeriod })
        assertEquals(listOf(2, 4), blocks.map { it.endPeriod })
        assertEquals(listOf(first, second), blocks.flatMap { it.courses })
    }
    @Test fun connectedOverlapsAreGroupedButNeverDiscardedOrMergedInStorage() {
        val courses = listOf(course(1, 1, 2), course(2, 2, 3), course(3, 3, 4), course(4, 1, 2, 2))
        val blocks = SchedulePresentation.blocks(courses.reversed())
        assertEquals(2, blocks.size)
        assertEquals(1, blocks.first().startPeriod); assertEquals(4, blocks.first().endPeriod)
        assertEquals(courses.take(3), blocks.first().courses)
        assertEquals(courses.map { it.id }.toSet(), blocks.flatMap { it.courses }.map { it.id }.toSet())
        assertEquals(blocks, SchedulePresentation.blocks(courses))
    }
    @Test fun emptyAndSinglePeriodHaveNoDuplicateNumbering() {
        assertTrue(SchedulePresentation.blocks(emptyList()).isEmpty())
        assertEquals("第1节", SchedulePresentation.periodLabel(1))
        assertEquals("第1节", SchedulePresentation.periodRange(course(1, 1, 1)))
        assertEquals("第1–2节", SchedulePresentation.periodRange(course(1, 1, 2)))
        assertEquals("第23–24节", SchedulePresentation.periodRange(course(1, 23, 24)))
    }
    @Test fun courseColorIsStableAcrossWeeksAndNamesAlwaysMapToThePalette() {
        listOf("设计课", "", "A".repeat(80), "高级数字绘画", "\uFFFF".repeat(40)).forEach {
            assertTrue(SchedulePresentation.colorIndex(it) in 0..5)
            assertEquals(SchedulePresentation.colorIndex(it), SchedulePresentation.colorIndex(String(it.toCharArray())))
        }
    }
    @Test fun campusLabelsKeepTheOriginalGridCoordinates() {
        val rows = listOf(course(1,5,6), course(2,7,10), course(3,11,12))
        assertEquals(listOf("中午1–中午2", "第5–8节", "第9–10节"), rows.map(SchedulePresentation::periodRange))
        assertEquals(listOf(5,7,11), SchedulePresentation.blocks(rows).map { it.startPeriod })
        assertEquals("中午2–第5节", SchedulePresentation.periodRange(course(4,6,7)))
        assertEquals("第5节", SchedulePresentation.periodLabel(7))
        assertEquals("第10节", SchedulePresentation.periodLabel(12))
    }

    @Test fun clocksUseConfiguredTimesNotDisplayNumbers() {
        assertEquals("14:00–17:30", SchedulePresentation.clock(campusPeriods,7,10))
        assertEquals("18:30–20:00", SchedulePresentation.clock(campusPeriods,11,12))
        val custom = listOf(SchedulePeriod("自定义",java.time.LocalTime.of(8,5),java.time.LocalTime.of(9,0)))
        assertEquals("08:05–09:00", SchedulePresentation.clock(custom,1,1))
        assertEquals("时间未设置", SchedulePresentation.clock(listOf(SchedulePeriod("自习")),1,1))
        assertEquals("文科楼205", SchedulePresentation.compactRoom("文科楼205(平潭校区文科楼)"))
        assertEquals("体育馆（室内）", SchedulePresentation.compactRoom("体育馆（室内）"))
    }

    @Test fun checksAreNotUpdatesWithoutEvidence() {
        fun status(value: SchoolCheckOutcome) = SchedulePresentation.checkLabel(SchoolCheckRecord(1L,"","",value))
        assertEquals("尚未检查", SchedulePresentation.checkLabel(null))
        assertEquals("课表无变化", status(SchoolCheckOutcome.completed(SchoolChanges(),0)))
        assertEquals("有差异，未更新", status(SchoolCheckOutcome.completed(SchoolChanges(),8)))
        assertEquals("发现变化，待确认", status(SchoolCheckOutcome.preview(SchoolChanges(1),0,true)))
        assertEquals("部分已更新，2组保留", status(SchoolCheckOutcome.completed(SchoolChanges(1),2)))
        assertEquals("检查失败", status(SchoolCheckOutcome.failed(true)))
    }
}
