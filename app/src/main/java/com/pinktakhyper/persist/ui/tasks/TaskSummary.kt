package com.pinktakhyper.persist.ui.tasks

import com.pinktakhyper.persist.domain.ScheduleKind
import com.pinktakhyper.persist.domain.StageStyle
import com.pinktakhyper.persist.domain.Task
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

object TaskSummary {
    private val hm = DateTimeFormatter.ofPattern("HH:mm")
    private val date = DateTimeFormatter.ofPattern("EEE d MMM")

    private fun clock(minutes: Int?): String = minutes?.let { LocalTime.of(it / 60, it % 60).format(hm) } ?: "day start"

    fun schedule(task: Task): String {
        val s = task.schedule
        val base = when (s.kind) {
            ScheduleKind.DAILY -> "Daily"
            ScheduleKind.EVERY_N_DAYS -> "Every ${s.everyNDays} days"
            ScheduleKind.EVERY_N_WEEKS -> {
                val day = s.startDate.dayOfWeek.getDisplayName(TextStyle.SHORT, Locale.getDefault())
                if (s.everyNWeeks == 1) "Weekly on $day" else "Every ${s.everyNWeeks} weeks on $day"
            }
            ScheduleKind.DAYS_OF_WEEK -> s.weekdays.sorted()
                .joinToString(", ") { it.getDisplayName(TextStyle.SHORT, Locale.getDefault()) }
            ScheduleKind.TIMES_PER_DAY -> s.doseTimes.sorted().joinToString(", ") { it.format(hm) }
            ScheduleKind.ONE_OFF -> "Once, ${s.startDate.format(date)}"
        }
        return if (s.endDate != null && s.kind != ScheduleKind.ONE_OFF) "$base until ${s.endDate.format(date)}" else base
    }

    fun plan(task: Task): String = task.stages.joinToString(" → ") { st ->
        val style = when (st.style) {
            StageStyle.QUIET -> "Quiet"
            StageStyle.UNLOCK -> "Unlock"
            StageStyle.UNLOCK_INTERVAL -> "Repeat ${st.intervalMinutes} min"
        }
        val start = if (task.schedule.kind == ScheduleKind.TIMES_PER_DAY) {
            val m = st.startMinutes ?: 0
            if (m == 0) "" else " +${if (m % 60 == 0) "${m / 60} h" else "$m min"}"
        } else " ${clock(st.startMinutes)}"
        "$style$start"
    }
}
