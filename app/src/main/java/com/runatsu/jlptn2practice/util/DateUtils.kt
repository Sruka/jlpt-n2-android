package com.runatsu.jlptn2practice.util

import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale

/** 与 iOS AppConfig 的日期格式一致（zh_CN）。 */
object DateUtils {
    private val setDateFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd")
    private val displayFormatter =
        DateTimeFormatter.ofPattern("yyyy年M月d日 EEEE", Locale.CHINA)
    private val monthDayFormatter = DateTimeFormatter.ofPattern("M月d日", Locale.CHINA)

    private val monthFormatter =
        DateTimeFormatter.ofPattern("yyyy年M月", Locale.CHINA)

    /** 今天的 setDate key（yyyy-MM-dd，本地时区）。 */
    fun todayKey(): String = LocalDate.now().format(setDateFormatter)

    /** "2026年12月5日 星期六" */
    fun formatDisplayDate(date: LocalDate): String = date.format(displayFormatter)

    /** "12月5日" */
    fun formatMonthDay(date: LocalDate): String = date.format(monthDayFormatter)

    fun parseSetDate(setDate: String): LocalDate? = try {
        LocalDate.parse(setDate, setDateFormatter)
    } catch (e: Exception) {
        null
    }

    /** setDate → "2026年11月22日 星期日"，解析失败时原样返回。 */
    fun displaySetDate(setDate: String): String =
        parseSetDate(setDate)?.let { formatDisplayDate(it) } ?: setDate

    /** setDate → "2025年7月"（真题套卷标题，与 iOS PastPapersView 同一格式），解析失败时原样返回。 */
    fun displaySetMonth(setDate: String): String =
        parseSetDate(setDate)?.format(monthFormatter) ?: setDate

    /** setDate → "11月22日"，解析失败时原样返回。 */
    fun shortMonthDay(setDate: String): String =
        parseSetDate(setDate)?.let { formatMonthDay(it) } ?: setDate
}
