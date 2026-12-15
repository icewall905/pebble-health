package org.tdgs.ph.checkin

import androidx.annotation.StringRes
import java.time.ZonedDateTime
import org.tdgs.ph.R
import org.tdgs.ph.Str

internal val defaultCheckInTimes = setOf(6 * 60, 12 * 60, 18 * 60)

internal data class CheckInSettings(
    val enabled: Boolean = false,
    val times: Set<Int> = defaultCheckInTimes,
    val sentSlots: Set<Int> = emptySet(),
)

internal fun dueCheckIn(now: ZonedDateTime, settings: CheckInSettings): Int? {
    if (!settings.enabled || settings.sentSlots.size >= settings.times.size) return null
    return settings.times.sorted().firstOrNull { minute ->
        val time = now.toLocalDate().atStartOfDay().plusMinutes(minute.toLong()).atZone(now.zone)
        val age = java.time.Duration.between(time, now).seconds
        age in 0 until 90 * 60L && minute !in settings.sentSlots
    }
}

internal data class CheckInProgress(
    val steps: Int?,
    val stepGoal: Int,
    val weeklyMinutes: Double?,
    val weeklyGoal: Double,
    val minuteOfDay: Int,
) {
    val stepsLeft = steps?.let { (stepGoal - it).coerceAtLeast(0) }
    val weeklyMet = weeklyMinutes?.let { it >= weeklyGoal }
    val moveBehind = steps != null && steps < stepGoal * ((minuteOfDay - 9 * 60) / (12 * 60.0)).coerceIn(0.0, 1.0)

    fun contextLine(format: (Number) -> String): String = buildList {
        steps?.let { add(Str.get(R.string.checkin_steps_today, format(it), format(stepGoal))) }
        weeklyMinutes?.let { add(Str.get(R.string.checkin_intensity_week, format(it), format(weeklyGoal))) }
    }.joinToString(" · ")

    @StringRes
    fun fallbackRes() = when {
        stepsLeft == 0 && weeklyMet == true -> R.string.checkin_fb_both_met
        moveBehind -> R.string.checkin_fb_behind
        weeklyMet == true -> R.string.checkin_fb_weekly_met
        stepsLeft == 0 -> R.string.checkin_fb_steps_done
        minuteOfDay < 9 * 60 -> R.string.checkin_fb_early
        weeklyMinutes != null -> R.string.checkin_fb_weekly
        stepsLeft != null -> R.string.checkin_fb_building
        else -> R.string.checkin_fb_nodata
    }
}
