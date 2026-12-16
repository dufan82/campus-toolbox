package cn.campuslife.assistant.schedule

import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate

class SchoolSlotsTest {
    @Test fun labelsDoNotShiftStoredLessons() {
        assertEquals("中午1–中午2",schoolRange(5,6))
        assertEquals("第5–8节",schoolRange(7,10))
        assertEquals("第9–10节",schoolRange(11,12))
        assertEquals("中午2–第5节",schoolRange(6,7))
        assertEquals("20:00",ScheduleData().checked().periods.last().end.toString())
        val rows = listOf(5,7,11).map { SchoolLesson("课程$it","","",1,it,it+1,1) }
        val (slots, lessons)=normalizeSchoolSlots(campusPeriods,rows)
        val result=SchoolScheduleConverter.convert(Semester(LocalDate.of(2026,9,7),16),slots,lessons+lessons)
        assertEquals(listOf(5,7,11),result.courses.map { it.startPeriod })
    }
    @Test fun labelsAloneDoNotBlockButClockEditsDo() {
        val old = campusPeriods.mapIndexed { i,p -> p.copy(label="第${i+1}节") }
        assertTrue(old.sameClockAs(campusPeriods))
        assertFalse(old.sameClockAs(campusPeriods.map { it.copy(start=null,end=null) }))
    }
    @Test fun compactOfficialClockOnlyMapsOnce() {
        val ten = campusPeriods.take(4)+campusPeriods.drop(6)
        val (slots, rows) = normalizeSchoolSlots(ten,listOf(SchoolLesson("设计","","",2,5,8,2),SchoolLesson("晚课","","",3,9,10,2)))
        assertEquals(listOf(7,11),rows.map { it.startPeriod })
        assertEquals(listOf(10,12),rows.map { it.endPeriod })
        assertEquals(rows,normalizeSchoolSlots(slots,rows).second)
    }
}
