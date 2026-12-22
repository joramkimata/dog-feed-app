package tz.co.izwebgroup.dogfeed.ui.editor

import java.time.DayOfWeek

/**
 * Bit-mask <-> day-set conversions for [tz.co.izwebgroup.dogfeed.data.local.entity.FeedingSchedule.repeatDays]:
 * bit 0 = Sunday ... bit 6 = Saturday, matching SQLite's `strftime('%w')`
 * (map from [DayOfWeek] with `value % 7`, so Mon=1 ... Sun=0).
 */
fun Set<DayOfWeek>.toRepeatDayBits(): Int =
    fold(0) { bits, day -> bits or (1 shl (day.value % 7)) }

fun repeatDaysFromBits(bits: Int): Set<DayOfWeek> =
    DayOfWeek.entries.filterTo(linkedSetOf()) { day -> bits and (1 shl (day.value % 7)) != 0 }
