package cn.campuslife.assistant.home

import cn.campuslife.assistant.schedule.*
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.time.LocalDate
import java.time.LocalTime

data class HomeLesson(val date: LocalDate,val course: Course)

/** Display-only summary. Never guesses a semester, edits a course or loads online data. */
object HomeSchedulePreview {
    data class Card(val heading:String, val title:String, val time:String="", val room:String="", val countdown:String="")
    data class Check(val label:String, val confirmed:Boolean=false, val needsLogin:Boolean=false)

    fun card(data:ScheduleData?, now:LocalDateTime):Card {
        val day=now.toLocalDate()
        val time=now.toLocalTime()
        val courses=data?.let { ScheduleCalendar.today(it,day) }.orEmpty()
        val current=data?.let { remainingToday(it,courses,time) }
        if (data==null || current==null) {
            val title=when {
                data==null -> "课表读取失败"
                data.semester==null -> "添加或导入课表"
                ScheduleCalendar.position(data.semester,day).week==null -> "非教学周"
                courses.isEmpty() -> "今日无课"
                else -> "今日课程已结束"
            }
            return Card("今日课表",title)
        }
        val start=data.periods[current.startPeriod-1].start
        val end=data.periods[current.endPeriod-1].end
        val timed=start!=null && end!=null
        val period=schoolRange(current.startPeriod,current.endPeriod)
        val heading=when {
            !timed -> "今日课程"
            time>=start -> "正在上课"
            else -> "下一节课"
        }
        return Card(heading,current.name,if(timed) "$start–$end  ·  $period" else "$period  ·  时间未设",
            current.classroom.ifBlank { "教室未填" },
            if(timed && time<start) {
                val minutes=minutesUntil(start,time)
                when {
                    minutes<60 -> "$minutes 分钟后"
                    minutes%60==0L -> "${minutes/60} 小时后"
                    else -> "${minutes/60} 小时 ${minutes%60} 分后"
                }
            } else "")
    }

    /** A completed comparison isn't a write. Only dated results can earn a success mark. */
    fun check(auto:DailySyncState?, record:SchoolCheckRecord?, today:LocalDate, zone:ZoneId):Check {
        if(auto==null) return Check("状态读取失败")
        if(record==null || record.at<=0) return Check(when {
            auto.enabled && auto.result==SyncResult.NEEDS_LOGIN -> "需重新登录"
            auto.enabled -> "尚未检查"
            else -> "自动检查已关"
        },needsLogin=auto.enabled && auto.result==SyncResult.NEEDS_LOGIN)
        val at=Instant.ofEpochMilli(record.at).atZone(zone)
        val sameDay=at.toLocalDate()==today
        val stamp=at.format(DateTimeFormatter.ofPattern(if(sameDay) "HH:mm" else "MM-dd HH:mm"))
        val outcome=SchoolCheckOutcome.legacy(record)
        val daily=auto.lastAttempt==record.at
        val login=auto.enabled && auto.result==SyncResult.NEEDS_LOGIN
        val message=when {
            daily && login -> "登录过期"
            daily && auto.result==SyncResult.NETWORK_ERROR -> "网络异常"
            outcome.phase==SchoolCheckPhase.CHECKING -> "正在检查"
            outcome.phase==SchoolCheckPhase.FAILED -> "检查失败"
            outcome.phase==SchoolCheckPhase.INTERRUPTED -> "检查中断"
            outcome.phase==SchoolCheckPhase.REVIEW -> "待确认"
            outcome.protectedGroups>0 -> if(outcome.applied==true) "部分更新" else "有差异未更新"
            outcome.applied==true -> if(sameDay) "今日已更新" else "已更新"
            outcome.differences==false -> if(sameDay) "今日无变化" else "无变化"
            outcome.differences==true -> "未更新"
            else -> "待核对"
        }
        val confirmed=sameDay && !login && outcome.phase==SchoolCheckPhase.COMPLETE &&
            outcome.protectedGroups==0 && (outcome.applied==true || outcome.differences==false) &&
            !(daily && auto.result==SyncResult.NETWORK_ERROR)
        return Check("$message · $stamp",confirmed,login)
    }

    fun remainingToday(data:ScheduleData, courses:List<Course>, now:LocalTime):Course? {
        // Today's list is in slot order. A slot with missing times is a fallback, not a live lesson.
        var untimed:Course?=null
        for(course in courses) {
            val start=data.periods.getOrNull(course.startPeriod-1)?.start
            val end=data.periods.getOrNull(course.endPeriod-1)?.end
            if(end!=null && end<=now) continue
            if(start!=null && end!=null) return course
            if(untimed==null) untimed=course
        }
        return untimed
    }

    fun minutesUntil(start:LocalTime, now:LocalTime):Long =
        ((java.time.Duration.between(now,start).toNanos().coerceAtLeast(0)+59_999_999_999L)/60_000_000_000L)

    fun next(data: ScheduleData,today: LocalDate,now: LocalTime): HomeLesson? {
        val semester=data.semester ?: return null
        val end=semester.startMonday.plusDays(semester.totalWeeks*7L-1)
        var date=maxOf(today,semester.startMonday)
        while(date<=end) {
            val courses=ScheduleCalendar.today(data,date)
            val course=if(date==today) remainingToday(data,courses,now) else courses.firstOrNull()
            if(course!=null) return HomeLesson(date,course)
            date=date.plusDays(1)
        }
        return null
    }
}
