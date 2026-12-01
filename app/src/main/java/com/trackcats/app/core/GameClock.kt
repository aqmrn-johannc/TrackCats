package com.trackcats.app.core

import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * The app's sense of time. Everything runs on Philippine time, whatever the phone is set to.
 *
 * The banner schedule only carries dates, but the game switches banners at 11:00 AM on those
 * dates, not at midnight. [gameDay] is the schedule day in effect: before 11:00 AM it is still
 * the previous day's line-up. A banner that "ends" on a date stops at 11:00 AM that day.
 */
object GameClock {
    val zone: ZoneId = ZoneId.of("Asia/Manila")
    const val CHANGE_HOUR = 11

    fun now(): ZonedDateTime = ZonedDateTime.now(zone)

    fun gameDay(now: ZonedDateTime = now()): LocalDate = now.withZoneSameInstant(zone).minusHours(CHANGE_HOUR.toLong()).toLocalDate()

    /** The moment a schedule date takes effect: 11:00 AM Philippine time on that date. */
    fun changeover(date: LocalDate): ZonedDateTime = date.atTime(CHANGE_HOUR, 0).atZone(zone)
}
