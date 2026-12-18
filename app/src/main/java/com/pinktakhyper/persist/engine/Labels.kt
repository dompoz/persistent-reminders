package com.pinktakhyper.persist.engine

import com.pinktakhyper.persist.domain.Stage
import com.pinktakhyper.persist.domain.StageStyle
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

object Labels {
    private val hm = DateTimeFormatter.ofPattern("HH:mm")

    private val dm = DateTimeFormatter.ofPattern("EEE d MMM")

    fun time(at: Instant, zone: ZoneId): String = hm.format(at.atZone(zone))

    fun date(at: Instant, zone: ZoneId): String = dm.format(at.atZone(zone))

    fun duration(minutes: Int): String = when {
        minutes % 60 == 0 -> "${minutes / 60} h"
        minutes > 60 -> "${minutes / 60} h ${minutes % 60} min"
        else -> "$minutes min"
    }

    fun snoozeAction(minutes: Int): String = "Snooze ${duration(minutes)}"

    fun styleName(style: StageStyle): String = when (style) {
        StageStyle.QUIET -> "Quiet"
        StageStyle.UNLOCK -> "On unlock"
        StageStyle.UNLOCK_INTERVAL -> "On unlock + repeat"
    }

    fun stageLine(stage: Stage, since: Instant, zone: ZoneId): String = when (stage.style) {
        StageStyle.QUIET -> "Quiet reminder since ${time(since, zone)}"
        StageStyle.UNLOCK -> "Pops on every unlock since ${time(since, zone)}"
        StageStyle.UNLOCK_INTERVAL ->
            "Pops on unlock and every ${duration(stage.intervalMinutes)} since ${time(since, zone)}"
    }
}
