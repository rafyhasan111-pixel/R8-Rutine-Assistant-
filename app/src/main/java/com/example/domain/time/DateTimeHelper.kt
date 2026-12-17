package com.example.domain.time

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

object DateTimeHelper {

    private val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    private val bengaliDays = arrayOf(
        "রবিবার", "সোমবার", "মঙ্গলবার", "বুধবার", "বৃহস্পতিবার", "শুক্রবার", "শনিবার"
    )

    private val englishDays = arrayOf(
        "Sunday", "Monday", "Tuesday", "Wednesday", "Thursday", "Friday", "Saturday"
    )

    private val bengaliGregorianMonths = arrayOf(
        "জানুয়ারি", "ফেব্রুয়ারি", "মার্চ", "এপ্রিল", "মে", "জুন",
        "জুলাই", "আগস্ট", "সেপ্টেম্বর", "অক্টোবর", "নভেম্বর", "ডিসেম্বর"
    )

    private val banglaSeasonMonths = arrayOf(
        "বৈশাখ", "জ্যৈষ্ঠ", "আষাঢ়", "শ্রাবণ", "ভাদ্র", "আশ্বিন",
        "কার্তিক", "অগ্রহায়ণ", "পৌষ", "মাঘ", "ফাল্গুন", "চৈত্র"
    )

    fun toBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bengaliDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toBengaliNumber(value: Int): String = toBengaliDigits(value.toString())

    fun currentEpochDay(timeMillis: Long = System.currentTimeMillis()): Long {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return TimeUnit.MILLISECONDS.toDays(cal.timeInMillis)
    }

    fun epochDayFromCalendar(cal: Calendar): Long {
        val copy = (cal.clone() as Calendar).apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }
        return TimeUnit.MILLISECONDS.toDays(copy.timeInMillis)
    }

    fun calendarFromEpochDay(epochDay: Long): Calendar {
        return Calendar.getInstance().apply {
            timeInMillis = TimeUnit.DAYS.toMillis(epochDay) + 12 * 3600_000L
        }
    }

    /**
     * Converts Calendar.DAY_OF_WEEK (Sun=1 .. Sat=7) into our bitmask index (Mon=0 .. Sun=6).
     */
    fun dayBitIndexFromCalendar(cal: Calendar): Int {
        return when (cal.get(Calendar.DAY_OF_WEEK)) {
            Calendar.MONDAY -> 0
            Calendar.TUESDAY -> 1
            Calendar.WEDNESDAY -> 2
            Calendar.THURSDAY -> 3
            Calendar.FRIDAY -> 4
            Calendar.SATURDAY -> 5
            else -> 6
        }
    }

    fun isDayIncludedInMask(mask: Int, cal: Calendar): Boolean {
        if (mask == 0) return true
        val bit = 1 shl dayBitIndexFromCalendar(cal)
        return (mask and bit) != 0
    }

    fun formatTime(hour: Int, minute: Int, use24Hour: Boolean, bengaliDigitsOutput: Boolean = false): String {
        val raw = if (use24Hour) {
            String.format(Locale.US, "%02d:%02d", hour, minute)
        } else {
            val period = if (hour < 12) "AM" else "PM"
            val h12 = when {
                hour == 0 -> 12
                hour > 12 -> hour - 12
                else -> hour
            }
            String.format(Locale.US, "%02d:%02d %s", h12, minute, period)
        }
        return if (bengaliDigitsOutput) toBengaliDigits(raw) else raw
    }

    fun formatMinutesOfDay(minutesOfDay: Int, use24Hour: Boolean, bengaliDigitsOutput: Boolean = false): String {
        val safe = ((minutesOfDay % 1440) + 1440) % 1440
        return formatTime(safe / 60, safe % 60, use24Hour, bengaliDigitsOutput)
    }

    fun formatEnglishDate(timeMillis: Long = System.currentTimeMillis()): String {
        val sdf = SimpleDateFormat("EEEE, d MMM yyyy", Locale.ENGLISH)
        return sdf.format(Date(timeMillis))
    }

    fun formatBengaliGregorianDate(timeMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val dayName = bengaliDays[cal.get(Calendar.DAY_OF_WEEK) - 1]
        val day = toBengaliNumber(cal.get(Calendar.DAY_OF_MONTH))
        val month = bengaliGregorianMonths[cal.get(Calendar.MONTH)]
        val year = toBengaliNumber(cal.get(Calendar.YEAR))
        return "$dayName, $day $month $year"
    }

    /**
     * Approximate Bangla (Revised Bangladesh) calendar date for bilingual display.
     */
    fun formatBanglaCalendarDate(timeMillis: Long = System.currentTimeMillis()): String {
        val cal = Calendar.getInstance().apply { timeInMillis = timeMillis }
        val gYear = cal.get(Calendar.YEAR)
        val gMonth = cal.get(Calendar.MONTH) + 1 // 1..12
        val gDay = cal.get(Calendar.DAY_OF_MONTH)
        val isLeap = (gYear % 4 == 0 && gYear % 100 != 0) || (gYear % 400 == 0)

        val dayOfYear = cal.get(Calendar.DAY_OF_YEAR)
        val pohelaBoishakhDoy = if (isLeap) 105 else 104 // April 14

        val banglaYear = if (gMonth > 4 || (gMonth == 4 && gDay >= 14)) gYear - 593 else gYear - 594
        val daysSincePohela = if (dayOfYear >= pohelaBoishakhDoy) {
            dayOfYear - pohelaBoishakhDoy
        } else {
            val prevYearDays = if (((gYear - 1) % 4 == 0 && (gYear - 1) % 100 != 0) || ((gYear - 1) % 400 == 0)) 366 else 365
            prevYearDays - (if (((gYear - 1) % 4 == 0)) 105 else 104) + dayOfYear
        }

        val monthLengths = intArrayOf(31, 31, 31, 31, 31, 31, 30, 30, 30, 30, if (isLeap) 30 else 29, 30)
        var remaining = daysSincePohela
        var mIdx = 0
        while (mIdx < 11 && remaining >= monthLengths[mIdx]) {
            remaining -= monthLengths[mIdx]
            mIdx++
        }
        val bDay = remaining + 1
        return "${toBengaliNumber(bDay)} ${banglaSeasonMonths[mIdx]} ${toBengaliNumber(banglaYear)} বঙ্গাব্দ"
    }

    fun getGreeting(isBengali: Boolean, hour: Int = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)): String {
        return if (isBengali) {
            when (hour) {
                in 4..11 -> "সুপ্রভাত! দিনটি শুভ হোক"
                in 12..15 -> "শুভ দুপুর! লক্ষ্য অটুট রাখো"
                in 16..18 -> "শুভ বিকাল! এগিয়ে চলো"
                in 19..21 -> "শুভ সন্ধ্যা! প্রস্তুতির সেরা সময়"
                else -> "শুভ রাত্রি! বিশ্রাম ও আগামী দিনের পরিকল্পনা"
            }
        } else {
            when (hour) {
                in 4..11 -> "Good Morning! Ready to conquer today"
                in 12..15 -> "Good Afternoon! Stay locked on your goals"
                in 16..18 -> "Good Evening! Keep the momentum"
                in 19..21 -> "Good Evening! Focus mode active"
                else -> "Good Night! Wrap up and recharge"
            }
        }
    }

    fun formatCountdown(targetMillis: Long, nowMillis: Long = System.currentTimeMillis(), isBengali: Boolean = false): String {
        val diff = (targetMillis - nowMillis).coerceAtLeast(0L)
        val totalMinutes = TimeUnit.MILLISECONDS.toMinutes(diff)
        val hours = totalMinutes / 60
        val mins = totalMinutes % 60
        val secs = TimeUnit.MILLISECONDS.toSeconds(diff) % 60
        return if (isBengali) {
            when {
                hours > 0 -> "${toBengaliNumber(hours.toInt())} ঘণ্টা ${toBengaliNumber(mins.toInt())} মিনিট"
                mins > 0 -> "${toBengaliNumber(mins.toInt())} মিনিট ${toBengaliNumber(secs.toInt())} সেকেন্ড"
                else -> "${toBengaliNumber(secs.toInt())} সেকেন্ড"
            }
        } else {
            when {
                hours > 0 -> "${hours}h ${mins}m"
                mins > 0 -> "${mins}m ${secs}s"
                else -> "${secs}s"
            }
        }
    }

    fun formatDayMaskShort(mask: Int, isBengali: Boolean): String {
        if (mask == 0) return if (isBengali) "একবার" else "Once"
        if (mask == 127) return if (isBengali) "প্রতিদিন" else "Every day"
        val labels = if (isBengali) {
            listOf("সোম", "মঙ্গল", "বুধ", "বৃহঃ", "শুক্র", "শনি", "রবি")
        } else {
            listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
        }
        return labels.filterIndexed { idx, _ -> (mask and (1 shl idx)) != 0 }.joinToString(", ")
    }

    fun dayNameForVoice(isBengali: Boolean): String {
        val dow = Calendar.getInstance().get(Calendar.DAY_OF_WEEK) - 1
        return if (isBengali) bengaliDays[dow] else englishDays[dow]
    }
}
