package io.github.csn8079.moodtracker.ui.util

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale

private val MONTH_DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)
private val FULL_DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy年M月d日", Locale.CHINA)
private val CLOCK_TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.CHINA)

private val WEEKDAY_NAMES = listOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")

fun LocalDate.monthDay(): String = format(MONTH_DAY)

fun LocalDate.fullDate(): String = format(FULL_DATE)

/** 形如“周三”。固定用中文写法，不受系统语言影响。 */
fun LocalDate.weekdayName(): String = WEEKDAY_NAMES[dayOfWeek.value - 1]

/** 形如“12月9日 周三”。 */
fun LocalDate.monthDayWeekday(): String = "${monthDay()} ${weekdayName()}"

fun LocalDate.toUtcMillis(): Long = atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

/** Material 3 的日期选择器用“UTC 当天零点”的毫秒数表示日期，这里按同样的约定还原。 */
fun Long.toUtcLocalDate(): LocalDate = Instant.ofEpochMilli(this).atZone(ZoneOffset.UTC).toLocalDate()

/** 形如“14:32”。 */
fun formatTime(epochMillis: Long, zone: ZoneId): String =
    Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalTime().format(CLOCK_TIME)
