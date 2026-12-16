package cn.campuslife.assistant.schedule

import android.content.Context
import android.widget.HorizontalScrollView

class ScheduleWeekView(
    context: Context, data: ScheduleData, week: Int, enabled: Boolean, choose: (List<Course>) -> Unit
) : HorizontalScrollView(context) {
    init { populateWeek(data, week, enabled, choose) }
}
