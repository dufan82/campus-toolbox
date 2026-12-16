package cn.campuslife.assistant.home

import cn.campuslife.assistant.schedule.*
import org.junit.Assert.*
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class HomeSchedulePreviewTest {
    private val monday=LocalDate.of(2026,11,2)
    private val course=Course("00000000-0000-0000-0000-000000000001","课程","教师","教室",1,1,1,1,2,WeekPattern.EVERY,null)
    private val data=ScheduleData(Semester(monday,2),listOf(SchedulePeriod("第一节",LocalTime.of(8,30),LocalTime.of(9,15))),listOf(course))
    @Test fun todayNeverShowsTomorrowOrPretendsToHaveLoaded() {
        val noon=monday.atTime(12,0)
        assertEquals("课表读取失败",HomeSchedulePreview.card(null,noon).title)
        assertEquals("添加或导入课表",HomeSchedulePreview.card(ScheduleData(),noon).title)
        assertEquals("今日课程已结束",HomeSchedulePreview.card(data,noon).title)
        assertEquals("今日无课",HomeSchedulePreview.card(data,noon.plusDays(1)).title)
        assertEquals("非教学周",HomeSchedulePreview.card(data,noon.plusWeeks(2)).title)
    }

    @Test fun cardUsesActualTimesSchoolLabelsAndExactBoundaries() {
        val day=data.copy(periods=campusPeriods,courses=listOf(course.copy(startPeriod=7,endPeriod=8),course.copy(
            id="00000000-0000-0000-0000-000000000002",name="晚课",startPeriod=11,endPeriod=12)))
        val first=HomeSchedulePreview.card(day,monday.atTime(13,59,59))
        assertEquals("下一节课",first.heading)
        assertEquals("1 分钟后",first.countdown)
        assertEquals("14:00–15:35  ·  第5–6节",first.time)
        assertEquals(course.classroom,first.room)
        val active=HomeSchedulePreview.card(day,monday.atTime(14,0))
        assertEquals("正在上课",active.heading);assertEquals("",active.countdown)
        val next=HomeSchedulePreview.card(day,monday.atTime(15,35))
        assertEquals("晚课",next.title);assertEquals("18:30–20:00  ·  第9–10节",next.time)
        assertEquals("2 小时 55 分后",next.countdown)
    }

    @Test fun unknownMorningSlotCannotMaskTimedAfternoonCourse() {
        val afternoon=course.copy(id="00000000-0000-0000-0000-000000000002",name="下午课",startPeriod=7,endPeriod=7)
        val day=data.copy(periods=campusPeriods.toMutableList().apply { this[0]=SchedulePeriod("上午",null,null) },
            courses=listOf(course,afternoon))
        assertEquals("下午课",HomeSchedulePreview.card(day,monday.atTime(13,59)).title)
        assertEquals("正在上课",HomeSchedulePreview.card(day,monday.atTime(14,10)).heading)
        val untimed=HomeSchedulePreview.card(day.copy(courses=listOf(course)),monday.atTime(14,10))
        assertTrue(untimed.time.contains("时间未设"));assertEquals("",untimed.countdown)
    }
    @Test fun badgeOnlyConfirmsAnActualDatedResult() {
        val zone=java.time.ZoneId.of("Asia/Shanghai")
        val at=monday.atTime(7,0).atZone(zone).toInstant().toEpochMilli()
        val auto=DailySyncState(enabled=true,lastAttempt=at)
        val updated=SchoolCheckRecord(at,"","",SchoolCheckOutcome(SchoolCheckPhase.COMPLETE,true,true))
        assertEquals("自动检查已关",HomeSchedulePreview.check(DailySyncState(),null,monday,zone).label)
        assertFalse(HomeSchedulePreview.check(auto,null,monday,zone).confirmed)
        assertTrue(HomeSchedulePreview.check(auto,updated,monday,zone).confirmed)
        assertFalse(HomeSchedulePreview.check(auto,updated,monday.plusDays(1),zone).confirmed)
        assertEquals("今日已更新 · 07:00",HomeSchedulePreview.check(auto,updated,monday,zone).label)
        val unchanged=updated.copy(outcome=SchoolCheckOutcome(SchoolCheckPhase.COMPLETE,false,false))
        assertEquals("今日无变化 · 07:00",HomeSchedulePreview.check(auto,unchanged,monday,zone).label)
        val conflict=updated.copy(outcome=SchoolCheckOutcome(SchoolCheckPhase.COMPLETE,true,false,protectedGroups=1))
        val skipped=HomeSchedulePreview.check(auto,conflict,monday,zone)
        assertFalse(skipped.confirmed);assertTrue(skipped.label.startsWith("有差异未更新"))
        assertTrue(HomeSchedulePreview.check(auto.copy(result=SyncResult.NEEDS_LOGIN),null,monday,zone).needsLogin)
        assertFalse(HomeSchedulePreview.check(auto.copy(result=SyncResult.NETWORK_ERROR),updated,monday,zone).confirmed)
    }
    @Test fun emptyDataDoesNotInventLesson() { assertNull(HomeSchedulePreview.next(ScheduleData(),monday,LocalTime.NOON)) }
    @Test fun findsActualTodayAndDoesNotMutate() { assertEquals(HomeLesson(monday,course),HomeSchedulePreview.next(data,monday,LocalTime.of(8,0)));assertEquals(listOf(course),data.courses) }
    @Test fun skipsFinishedLessonAndFindsNextWeek() { assertEquals(monday.plusDays(7),HomeSchedulePreview.next(data,monday,LocalTime.of(10,0))?.date) }
    @Test fun semesterEndHasNoFutureLesson() { assertNull(HomeSchedulePreview.next(data,monday.plusDays(14),LocalTime.NOON)) }
    @Test fun unknownTimesStayVisibleRatherThanGuessedFinished() { assertEquals(monday,HomeSchedulePreview.next(data.copy(periods=listOf(SchedulePeriod("第一节"))),monday,LocalTime.NOON)?.date) }
    @Test fun countdownAndExactEndRespectCustomTimes() {
        assertEquals(1L,HomeSchedulePreview.minutesUntil(LocalTime.of(8,30),LocalTime.of(8,29,59)))
        assertEquals(0L,HomeSchedulePreview.minutesUntil(LocalTime.of(8,30),LocalTime.of(8,30)))
        assertEquals(course,HomeSchedulePreview.remainingToday(data,data.courses,LocalTime.of(9,14)))
        assertNull(HomeSchedulePreview.remainingToday(data,data.courses,LocalTime.of(9,15)))
    }
}
