package vn.nguyenbao.bakery.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId
import java.time.format.DateTimeFormatter

/** Thời gian theo giờ Việt Nam, dùng cho giờ nhận bánh và thống kê. */
object TimeUtil {
    val zone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    private val dm = DateTimeFormatter.ofPattern("dd/MM")
    private val hm = DateTimeFormatter.ofPattern("HH:mm")
    private val weekdays = listOf("Thứ Hai", "Thứ Ba", "Thứ Tư", "Thứ Năm", "Thứ Sáu", "Thứ Bảy", "Chủ Nhật")
    private val shortWeekdays = listOf("T2", "T3", "T4", "T5", "T6", "T7", "CN")

    fun now(): Long = System.currentTimeMillis()
    fun today(): LocalDate = LocalDate.now(zone)
    fun toDateTime(millis: Long): LocalDateTime = LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), zone)
    fun toMillis(date: LocalDate, time: LocalTime): Long = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
    fun dateOf(millis: Long): LocalDate = toDateTime(millis).toLocalDate()

    fun dayLabel(date: LocalDate): String = when {
        date == today() -> "Hôm nay"
        date == today().plusDays(1) -> "Mai " + date.format(dm)
        date.year != today().year && kotlin.math.abs(java.time.temporal.ChronoUnit.DAYS.between(date, today())) > 60 -> date.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
        else -> date.format(dm)
    }

    /** "Hôm nay · 17:00", "Mai 23/12 · 10:00", "24/12 · 09:00" */
    fun receiveLabel(millis: Long): String {
        val t = toDateTime(millis)
        return dayLabel(t.toLocalDate()) + " · " + t.format(hm)
    }

    fun timeLabel(millis: Long): String = toDateTime(millis).format(hm)
    fun shortDate(millis: Long): String = toDateTime(millis).format(dm)
    fun shortDate(date: LocalDate): String = date.format(dm)

    /** "Thứ Ba, 22/12/2026" */
    fun longToday(): String {
        val d = today()
        return weekdays[d.dayOfWeek.value - 1] + ", " + d.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"))
    }

    fun shortWeekday(date: LocalDate): String = shortWeekdays[date.dayOfWeek.value - 1]

    /**
     * Các khung giờ nhận cho đơn có sẵn: khung sớm nhất cách hiện tại ít nhất 2 giờ.
     * Các khung đều nằm trong giờ mở cửa của tiệm.
     */
    fun pickupSlots(nowMillis: Long = now(), leadHours: Int = 2): List<Long> {
        val earliest = toDateTime(nowMillis).plusHours(maxOf(leadHours, 2).toLong())
        val candidates = listOf(10, 14, 17, 19).map { LocalTime.of(it, 0) }
        val result = mutableListOf<Long>()
        var day = earliest.toLocalDate()
        while (result.size < 8) {
            for (t in candidates) {
                val dt = day.atTime(t)
                if (!dt.isBefore(earliest) && result.size < 8) result += dt.atZone(zone).toInstant().toEpochMilli()
            }
            day = day.plusDays(1)
        }
        return result
    }

    /** Các ngày nhận cho bánh đặt riêng: từ hôm nay + 2 ngày, 4 lựa chọn. */
    fun customDates(): List<LocalDate> = (0L until 4L).map { today().plusDays(2 + it) }
}
