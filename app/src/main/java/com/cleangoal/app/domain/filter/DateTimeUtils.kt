package com.cleangoal.app.domain.filter

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

object DateTimeUtils {
    private val SHANGHAI_ZONE: ZoneId = ZoneId.of("Asia/Shanghai")
    private val FULL_DATE_TIME_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss")
    private val SHORT_DATE_TIME_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    private val COMPACT_START_PARAM_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-ddHH:mm:ss")
    private val TIME_ONLY_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm")
    private val MONTH_DAY_TIME_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MM-dd HH:mm")
    private val MONTH_DAY_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MM-dd")
    private val YEAR_MONTH_DAY_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd")

    /**
     * Parses UTC `start_play` strings ("yyyy-MM-dd HH:mm:ss") into UTC epoch milliseconds.
     */
    fun parseUtcDateTime(str: String?): Long {
        if (str.isNullOrBlank()) return 0L
        val trimmed = str.trim()
        return runCatching {
            LocalDateTime.parse(trimmed, FULL_DATE_TIME_FORMATTER)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()
        }.recoverCatching {
            LocalDateTime.parse(trimmed, SHORT_DATE_TIME_FORMATTER)
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()
        }.recoverCatching {
            Instant.parse(trimmed).toEpochMilli()
        }.getOrDefault(0L)
    }

    /**
     * Parses Asia/Shanghai (UTC+8) timestamps such as article `time` or comment `created_at`.
     */
    fun parseShanghaiDateTime(str: String?): Long {
        if (str.isNullOrBlank()) return 0L
        val trimmed = str.trim()
        return runCatching {
            LocalDateTime.parse(trimmed, FULL_DATE_TIME_FORMATTER)
                .atZone(SHANGHAI_ZONE)
                .toInstant()
                .toEpochMilli()
        }.recoverCatching {
            LocalDateTime.parse(trimmed, SHORT_DATE_TIME_FORMATTER)
                .atZone(SHANGHAI_ZONE)
                .toInstant()
                .toEpochMilli()
        }.getOrDefault(0L)
    }

    fun parseShanghaiDateTimeSec(str: String?): Long = parseShanghaiDateTime(str) / 1000L

    /**
     * Formats a UTC epoch millisecond timestamp into a friendly device-local kickoff string.
     */
    fun formatLocalKickoff(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        if (epochMillis <= 0L) return ""
        val target = Instant.ofEpochMilli(epochMillis).atZone(zoneId)
        val now = Instant.ofEpochMilli(nowMillis).atZone(zoneId)
        val targetDate = target.toLocalDate()
        val today = now.toLocalDate()
        return when (targetDate) {
            today -> target.format(TIME_ONLY_FORMATTER)
            today.plusDays(1) -> "明天 ${target.format(TIME_ONLY_FORMATTER)}"
            today.minusDays(1) -> "昨天 ${target.format(TIME_ONLY_FORMATTER)}"
            else -> if (target.year == now.year) {
                target.format(MONTH_DAY_TIME_FORMATTER)
            } else {
                target.format(SHORT_DATE_TIME_FORMATTER)
            }
        }
    }

    fun formatLocalTimeOnly(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (epochMillis <= 0L) return ""
        return Instant.ofEpochMilli(epochMillis).atZone(zoneId).format(TIME_ONLY_FORMATTER)
    }

    fun formatLocalDateHeader(
        epochMillis: Long,
        zoneId: ZoneId = ZoneId.systemDefault(),
        nowMillis: Long = System.currentTimeMillis(),
    ): String {
        if (epochMillis <= 0L) return ""
        val targetDate = Instant.ofEpochMilli(epochMillis).atZone(zoneId).toLocalDate()
        val today = Instant.ofEpochMilli(nowMillis).atZone(zoneId).toLocalDate()
        val weekday = when (targetDate.dayOfWeek) {
            DayOfWeek.MONDAY -> "周一"
            DayOfWeek.TUESDAY -> "周二"
            DayOfWeek.WEDNESDAY -> "周三"
            DayOfWeek.THURSDAY -> "周四"
            DayOfWeek.FRIDAY -> "周五"
            DayOfWeek.SATURDAY -> "周六"
            DayOfWeek.SUNDAY -> "周日"
        }
        val base = "${targetDate.monthValue}月${targetDate.dayOfMonth}日 $weekday"
        return when (targetDate) {
            today -> "$base · 今天"
            today.plusDays(1) -> "$base · 明天"
            today.minusDays(1) -> "$base · 昨天"
            else -> base
        }
    }

    /**
     * Converts a local calendar date into the UTC `start` parameter expected by `/data/tab/new/` endpoints.
     */
    fun toUtcStartParam(
        localDate: LocalDate,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        val utcDateTime = localDate.atStartOfDay(zoneId).withZoneSameInstant(ZoneOffset.UTC)
        return utcDateTime.format(COMPACT_START_PARAM_FORMATTER)
    }

    /**
     * Formats Unix epoch seconds into relative Chinese time ("刚刚", "12分钟前", "3小时前", "12-26").
     */
    fun formatRelativeTime(
        epochSec: Long,
        nowEpochSec: Long = System.currentTimeMillis() / 1000L,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ): String {
        if (epochSec <= 0L) return ""
        val diff = nowEpochSec - epochSec
        val target = Instant.ofEpochSecond(epochSec).atZone(zoneId)
        val now = Instant.ofEpochSecond(nowEpochSec).atZone(zoneId)
        return when {
            diff < 0L -> target.format(MONTH_DAY_TIME_FORMATTER)
            diff < 60L -> "刚刚"
            diff < 3600L -> "${diff / 60L}分钟前"
            diff < 86400L -> "${diff / 3600L}小时前"
            target.year == now.year -> target.format(MONTH_DAY_FORMATTER)
            else -> target.format(YEAR_MONTH_DAY_FORMATTER)
        }
    }
}
