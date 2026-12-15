package com.clearpay.app.domain.schedule

import com.clearpay.app.domain.payroll.AlbertaHolidayRules
import com.clearpay.app.domain.payroll.CanadianPayrollEngine
import com.clearpay.app.domain.statement.BankStatementParser
import com.clearpay.app.domain.statement.OcrFragment
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.roundToInt

enum class BreakDetectionSource(val label: String) {
    EXPLICIT_TEXT("Detected break"),
    MEAL_WINDOW("Detected meal gap"),
    SPLIT_SEGMENTS("Merged split shift break"),
    NONE("No break listed")
}

data class ParsedScheduleShift(
    val tempId: String,
    val date: LocalDate,
    val clockInMinutes: Int,
    val clockOutMinutes: Int,
    val breakMinutes: Int,
    val breakSource: BreakDetectionSource,
    val totalHours: Double,
    val isStatHoliday: Boolean,
    val holidayName: String?,
    val notes: String = "",
    val selected: Boolean = true
)

data class ScheduleParseResult(
    val sourceName: String,
    val shifts: List<ParsedScheduleShift>,
    val warningMessage: String? = null
)

/**
 * On-device work schedule OCR parser supporting McDonald's / Workforce / 7shifts / When I Work
 * list views and weekly grids, including explicit, meal-window, and split-block break detection.
 */
object ScheduleOcrParser {

    private val timeRangeRegex = Regex(
        """(\d{1,2})(?::(\d{2}))?\s*(am|pm|a|p)?\s*(?:-|–|—|to|until|->|~)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm|a|p)?""",
        RegexOption.IGNORE_CASE
    )
    private val militaryRangeRegex = Regex(
        """\b([01]\d|2[0-3])([0-5]\d)\s*(?:-|–|—|to)\s*([01]\d|2[0-3])([0-5]\d)\b""",
        RegexOption.IGNORE_CASE
    )
    private val singleClockRegex = Regex(
        """\b(\d{1,2})(?::(\d{2}))?\s*(am|pm|a|p)\b""",
        RegexOption.IGNORE_CASE
    )
    private val durationHoursRegex = Regex(
        """\b(\d{1,2}(?:\.\d{1,2})?)\s*(?:h|hr|hrs|hour|hours)\b""",
        RegexOption.IGNORE_CASE
    )
    private val breakMinRegex = Regex(
        """(?:break|brk|meal|lunch|unpaid)\s*[:\-]?\s*(\d{1,3})\s*(?:m|min|mins|minutes)\b|\b(\d{1,3})\s*(?:m|min|mins|minutes)\s*(?:break|brk|meal|lunch|unpaid)""",
        RegexOption.IGNORE_CASE
    )
    private val breakHourRegex = Regex(
        """(?:break|brk|meal|lunch|unpaid)\s*[:\-]?\s*(\d+(?:\.\d+)?)\s*(?:h|hr|hrs|hour|hours)\b|\b(\d+(?:\.\d+)?)\s*(?:h|hr|hrs)\s*(?:break|brk|meal|lunch)""",
        RegexOption.IGNORE_CASE
    )
    private val mealRangeRegex = Regex(
        """(?:meal|lunch|break|brk)\s*[:\-]?\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm|a|p)?\s*(?:-|–|—|to)\s*(\d{1,2})(?::(\d{2}))?\s*(am|pm|a|p)?""",
        RegexOption.IGNORE_CASE
    )

    private fun normalizeOcrTimeText(raw: String): String {
        return raw
            .replace(Regex("""\b([ap])\.\s*m\.?""", RegexOption.IGNORE_CASE)) { "${it.groupValues[1].uppercase(Locale.ROOT)}M" }
            .replace(Regex("""(\d{1,2});(\d{2})"""), "$1:$2")
            .replace(Regex("""(\d{1,2})\.(\d{2})\s*(?=[ap]m?\b)""", RegexOption.IGNORE_CASE), "$1:$2")
    }

    private data class RawTimeBlock(
        val date: LocalDate,
        val startMin: Int,
        val endMin: Int,
        val explicitBreakMins: Int?,
        val breakSource: BreakDetectionSource?,
        val lineNote: String,
        val isMealOnly: Boolean
    )

    fun parseOcrFragments(
        sourceName: String,
        fragments: List<OcrFragment>,
        referenceDate: LocalDate = LocalDate.now()
    ): ScheduleParseResult {
        if (fragments.isEmpty()) {
            return ScheduleParseResult(sourceName, emptyList(), "No readable text found in $sourceName.")
        }

        // Fast path for iCalendar (.ics) exports
        val rawJoined = fragments.joinToString("\n") { it.text }
        if (rawJoined.contains("BEGIN:VEVENT", ignoreCase = true) || rawJoined.contains("DTSTART", ignoreCase = true)) {
            val icsShifts = parseIcsEvents(rawJoined)
            if (icsShifts.isNotEmpty()) {
                return ScheduleParseResult(sourceName, icsShifts)
            }
        }

        val rows = BankStatementParser.reconstructOcrRows(fragments)

        // Anchor reference week from any "Dec 14 - Dec 20" / "Week of Dec 14" banner on screen
        var weekAnchorDate = referenceDate
        for (row in rows.take(8)) {
            val rowText = row.joinToString(" ") { it.text }
            val embedded = BankStatementParser.findLeadingOrEmbeddedDate(rowText)?.first
            if (embedded != null && (rowText.contains("week", true) || rowText.contains("-") || rowText.contains("–"))) {
                weekAnchorDate = embedded
                break
            }
        }

        // Track column headers in weekly calendar grid layouts (single-row OR 2-row "Mon / 14")
        val columnDates = mutableListOf<Pair<ClosedFloatingPointRange<Float>, LocalDate>>()
        for (rIdx in 0 until minOf(12, rows.size)) {
            val row = rows[rIdx]
            val rowMatches = mutableListOf<Pair<ClosedFloatingPointRange<Float>, LocalDate>>()
            for (frag in row) {
                val d = parseDateOrDayToken(frag.text, weekAnchorDate)
                if (d != null) {
                    val pad = max(35f, (frag.right - frag.left) * 0.40f)
                    rowMatches.add(((frag.left - pad)..(frag.right + pad)) to d)
                }
            }
            if (rowMatches.size >= 3) {
                columnDates.clear()
                columnDates.addAll(rowMatches)
                break
            }
        }

        val blocks = mutableListOf<RawTimeBlock>()
        var currentSectionDate: LocalDate? = null
        var pendingMonthToken: String? = null
        var pendingDayNum: Int? = null
        var pendingStartMin: Int? = null
        var pendingStartDate: LocalDate? = null

        for (idx in rows.indices) {
            val row = rows[idx]
            val rawLineText = row.joinToString(" ") { it.text }.replace(Regex("\\s+"), " ").trim()
            if (rawLineText.isBlank()) continue
            val lineText = normalizeOcrTimeText(rawLineText)

            // Combine split stacked vertical Month + Day tiles (e.g. "DEC" above "14" or "14" above "DEC")
            val soloMonth = Regex("""^(Jan|Feb|Mar|Apr|May|Jun|Jul|Aug|Sep|Sept|Oct|Nov|Dec)[a-z]*$""", RegexOption.IGNORE_CASE).find(lineText)?.groupValues?.get(1)
            val soloDay = Regex("""^(\d{1,2})$""").find(lineText)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..31 }
            if (soloMonth != null) {
                if (pendingDayNum != null) {
                    BankStatementParser.parseFlexibleDate("$soloMonth $pendingDayNum")?.let {
                        currentSectionDate = it
                    }
                    pendingDayNum = null
                } else {
                    pendingMonthToken = soloMonth
                }
                continue
            }
            if (soloDay != null && pendingMonthToken != null) {
                BankStatementParser.parseFlexibleDate("$pendingMonthToken $soloDay")?.let {
                    currentSectionDate = it
                }
                pendingMonthToken = null
                continue
            }
            if (soloDay != null) {
                pendingDayNum = soloDay
            }

            val inlineDateMatch = BankStatementParser.findLeadingOrEmbeddedDate(lineText)
            val sectionDate = inlineDateMatch?.first
                ?: (if (pendingMonthToken != null) {
                    Regex("""\b(\d{1,2})\b""").find(lineText)?.groupValues?.get(1)?.toIntOrNull()?.takeIf { it in 1..31 }?.let { d ->
                        BankStatementParser.parseFlexibleDate("$pendingMonthToken $d")
                    }
                } else null)
                ?: parseWeekdayOnly(lineText, weekAnchorDate)
            if (sectionDate != null) {
                pendingMonthToken = null
                pendingDayNum = null
            }

            val searchLine = if (inlineDateMatch != null) {
                lineText.removeRange(inlineDateMatch.second).replace(Regex("\\s+"), " ").trim()
            } else {
                lineText
            }
            val timeMatch = findValidTimeMatch(searchLine)
            val milMatch = if (timeMatch == null) militaryRangeRegex.find(searchLine) else null

            val nextLine = normalizeOcrTimeText(rows.getOrNull(idx + 1)?.joinToString(" ") { it.text }.orEmpty())
            val nextHasOwnTime = (findValidTimeMatch(nextLine) != null || militaryRangeRegex.containsMatchIn(nextLine)) && !mealRangeRegex.containsMatchIn(nextLine)

            if (timeMatch == null && milMatch == null) {
                // Check stacked two-line start / end clock times (e.g. Row i: "4:00 PM", Row i+1: "8:30 PM")
                val singleClock = singleClockRegex.find(searchLine)
                if (singleClock != null && !searchLine.contains("meal", true) && !searchLine.contains("break", true)) {
                    val cMin = parseSingleClockMinutes(singleClock)
                    if (cMin != null) {
                        val resolvedHere = inlineDateMatch?.first ?: sectionDate ?: currentSectionDate
                        if (pendingStartMin != null && (resolvedHere == null || resolvedHere == pendingStartDate)) {
                            val span = rawSpanMinutes(pendingStartMin, cMin)
                            if (span in 60..(16 * 60)) {
                                val finalDate = resolvedHere ?: pendingStartDate ?: weekAnchorDate
                                val (detBreak, detSource) = detectBreakFromText(searchLine)
                                blocks.add(
                                    RawTimeBlock(
                                        date = finalDate,
                                        startMin = pendingStartMin,
                                        endMin = cMin,
                                        explicitBreakMins = detBreak,
                                        breakSource = detSource,
                                        lineNote = "Schedule OCR",
                                        isMealOnly = false
                                    )
                                )
                                pendingStartMin = null
                                pendingStartDate = null
                                continue
                            }
                        } else if (resolvedHere != null || nextHasOwnTime || singleClockRegex.containsMatchIn(nextLine)) {
                            pendingStartMin = cMin
                            pendingStartDate = resolvedHere ?: currentSectionDate
                            if (resolvedHere != null) currentSectionDate = resolvedHere
                            continue
                        }
                    }
                }

                // Duration-only schedule row fallback (e.g. "Dec 14 · 5.5 hrs")
                val durMatch = durationHoursRegex.find(searchLine)
                val durHours = durMatch?.groupValues?.get(1)?.toDoubleOrNull()?.takeIf { it in 1.0..16.0 }
                val durDate = inlineDateMatch?.first ?: sectionDate ?: currentSectionDate
                if (durHours != null && durDate != null && !searchLine.contains("break", true) && !searchLine.contains("total", true)) {
                    val startMin = 12 * 60
                    val endMin = (startMin + (durHours * 60).roundToInt()).coerceAtMost(23 * 60 + 59)
                    val (detBreak, detSource) = detectBreakFromText(searchLine)
                    blocks.add(
                        RawTimeBlock(
                            date = durDate,
                            startMin = startMin,
                            endMin = endMin,
                            explicitBreakMins = detBreak,
                            breakSource = detSource,
                            lineNote = "Detected ${String.format(Locale.US, "%.2f", durHours)}h duration",
                            isMealOnly = false
                        )
                    )
                    currentSectionDate = durDate
                    continue
                }

                // Pure date header row (e.g. "Monday, Dec 14")
                if (sectionDate != null && lineText.length <= 42) {
                    currentSectionDate = sectionDate
                }
                continue
            }

            pendingStartMin = null
            pendingStartDate = null

            val mealMatchHere = mealRangeRegex.find(searchLine)
            val isStandaloneMeal = timeMatch != null && mealMatchHere != null && mealMatchHere.range.first <= timeMatch.range.first + 12

            val parsedRange = if (timeMatch != null) parseTimePair(timeMatch) else parseMilitaryPair(milMatch!!)
            if (parsedRange == null) continue
            val (startMin, endMin) = parsedRange
            val span = rawSpanMinutes(startMin, endMin)
            if (span !in 30..(16 * 60)) continue

            // Resolve date: inline date -> grid column X -> section date
            val midX = row.map { it.centerX }.average().toFloat()
            val colDate = columnDates.firstOrNull { midX in it.first }?.second
            val resolvedDate = inlineDateMatch?.first
                ?: colDate
                ?: sectionDate
                ?: currentSectionDate
                ?: continue
            currentSectionDate = resolvedDate

            val combinedBreakText = if (!nextHasOwnTime && nextLine.isNotBlank()) {
                "$searchLine $nextLine"
            } else {
                searchLine
            }
            val (detBreak, detSource) = detectBreakFromText(combinedBreakText)

            val matchedStr = timeMatch?.value ?: milMatch!!.value
            val noteCandidate = searchLine
                .replace(matchedStr, "")
                .replace(Regex("""\s+"""), " ")
                .trim(' ', '-', '·', '|', ',')
                .take(40)

            blocks.add(
                RawTimeBlock(
                    date = resolvedDate,
                    startMin = startMin,
                    endMin = endMin,
                    explicitBreakMins = detBreak,
                    breakSource = detSource,
                    lineNote = if (noteCandidate.length in 3..32) noteCandidate else "Schedule OCR",
                    isMealOnly = isStandaloneMeal
                )
            )
        }

        // Merge meal-only rows or split-shift blocks on the same date into a single shift with break detected!
        val grouped = blocks.groupBy { it.date }.toSortedMap()
        val finalShifts = mutableListOf<ParsedScheduleShift>()

        for ((date, dayBlocks) in grouped) {
            val mealBlocks = dayBlocks.filter { it.isMealOnly }
            val workBlocks = dayBlocks.filter { !it.isMealOnly }.sortedBy { it.startMin }
            if (workBlocks.isEmpty()) continue

            val holidayName = AlbertaHolidayRules.holidayNameOn(date)
            val isStat = holidayName != null

            if (workBlocks.size == 2 && mealBlocks.isEmpty()) {
                val first = workBlocks[0]
                val second = workBlocks[1]
                val gap = second.startMin - first.endMin
                if (gap in 15..90) {
                    val totalSpan = rawSpanMinutes(first.startMin, second.endMin)
                    val hours = CanadianPayrollEngine.round2(max(0, totalSpan - gap) / 60.0)
                    finalShifts.add(
                        ParsedScheduleShift(
                            tempId = "${date}_${first.startMin}_${second.endMin}",
                            date = date,
                            clockInMinutes = first.startMin,
                            clockOutMinutes = second.endMin,
                            breakMinutes = gap,
                            breakSource = BreakDetectionSource.SPLIT_SEGMENTS,
                            totalHours = hours,
                            isStatHoliday = isStat,
                            holidayName = holidayName,
                            notes = first.lineNote
                        )
                    )
                    continue
                }
            }

            for (wb in workBlocks) {
                val matchedMeal = mealBlocks.firstOrNull { mb ->
                    mb.startMin >= wb.startMin && mb.endMin <= wb.endMin
                }
                val (brk, src) = when {
                    wb.explicitBreakMins != null && wb.breakSource != null -> wb.explicitBreakMins to wb.breakSource
                    matchedMeal != null -> rawSpanMinutes(matchedMeal.startMin, matchedMeal.endMin) to BreakDetectionSource.MEAL_WINDOW
                    else -> 0 to BreakDetectionSource.NONE
                }
                val span = rawSpanMinutes(wb.startMin, wb.endMin)
                val netMins = max(0, span - brk)
                val hours = CanadianPayrollEngine.round2(netMins / 60.0)
                finalShifts.add(
                    ParsedScheduleShift(
                        tempId = "${date}_${wb.startMin}_${wb.endMin}",
                        date = date,
                        clockInMinutes = wb.startMin,
                        clockOutMinutes = wb.endMin,
                        breakMinutes = brk,
                        breakSource = src,
                        totalHours = hours,
                        isStatHoliday = isStat,
                        holidayName = holidayName,
                        notes = wb.lineNote
                    )
                )
            }
        }

        val warn = if (finalShifts.isEmpty()) {
            "No date + shift time ranges recognized in $sourceName. Try a clearer crop showing dates and times (e.g. Dec 14 4:00 PM - 8:30 PM)."
        } else null

        return ScheduleParseResult(sourceName, finalShifts, warn)
    }

    internal fun detectBreakFromText(text: String): Pair<Int?, BreakDetectionSource?> {
        val lower = text.lowercase(Locale.ROOT)
        if (Regex("""\bno\s+break\b|\b0\s*(?:m|min|mins|minutes)\s*break\b""", RegexOption.IGNORE_CASE).containsMatchIn(lower)) {
            return 0 to BreakDetectionSource.EXPLICIT_TEXT
        }
        val mealRange = mealRangeRegex.find(text)
        if (mealRange != null) {
            val pair = parseTimePair(mealRange)
            if (pair != null) {
                val mins = rawSpanMinutes(pair.first, pair.second)
                if (mins in 10..90) return mins to BreakDetectionSource.MEAL_WINDOW
            }
        }
        val minMatch = breakMinRegex.find(text)
        if (minMatch != null) {
            val v = (minMatch.groupValues[1].ifBlank { minMatch.groupValues[2] }).toIntOrNull()
            if (v != null && v in 0..120) return v to BreakDetectionSource.EXPLICIT_TEXT
        }
        val hrMatch = breakHourRegex.find(text)
        if (hrMatch != null) {
            val v = (hrMatch.groupValues[1].ifBlank { hrMatch.groupValues[2] }).toDoubleOrNull()
            if (v != null && v in 0.0..2.0) return (v * 60.0).roundToInt() to BreakDetectionSource.EXPLICIT_TEXT
        }
        return null to null
    }

    private fun findValidTimeMatch(text: String): MatchResult? {
        for (m in timeRangeRegex.findAll(text)) {
            val raw = m.value.lowercase(Locale.ROOT)
            val hasClockIndicator = raw.contains(":") || raw.contains("a") || raw.contains("p")
            if (!hasClockIndicator) continue
            if (parseTimePair(m) != null) return m
        }
        return null
    }

    private fun parseTimePair(m: MatchResult): Pair<Int, Int>? {
        val h1 = m.groupValues[1].toIntOrNull() ?: return null
        val m1 = m.groupValues[2].toIntOrNull() ?: 0
        val ap1 = m.groupValues[3].lowercase(Locale.ROOT)
        val h2 = m.groupValues[4].toIntOrNull() ?: return null
        val m2 = m.groupValues[5].toIntOrNull() ?: 0
        val ap2 = m.groupValues[6].lowercase(Locale.ROOT)
        if (m1 !in 0..59 || m2 !in 0..59) return null

        val in24 = normalizeToMinutes(h1, m1, ap1, siblingAmPm = ap2, isStart = true, endHourRaw = h2) ?: return null
        var out24 = normalizeToMinutes(h2, m2, ap2, siblingAmPm = ap1, isStart = false, endHourRaw = h2) ?: return null
        // Handle typical unannotated afternoon shifts (e.g. "4:00 - 8:30" or "12:00 - 4:30")
        if (ap1.isBlank() && ap2.isBlank() && out24 < in24 && h2 < 12) {
            out24 += 12 * 60
        }
        return in24 to out24
    }

    private fun normalizeToMinutes(
        hour: Int,
        minute: Int,
        amPm: String,
        siblingAmPm: String,
        isStart: Boolean,
        endHourRaw: Int
    ): Int? {
        if (hour > 24 || hour < 0) return null
        val h = when {
            amPm.startsWith("p") -> if (hour < 12) hour + 12 else hour
            amPm.startsWith("a") -> if (hour == 12) 0 else hour
            // Infer from sibling AM/PM when only end time carries "PM" (e.g. "12:00 - 4:30 PM" or "4:00 - 8:30 PM")
            isStart && siblingAmPm.startsWith("p") -> {
                if (hour == 12) 12
                else if (hour <= endHourRaw && hour in 1..11) hour + 12
                else hour
            }
            else -> hour % 24
        }
        return h * 60 + minute
    }

    private fun parseMilitaryPair(m: MatchResult): Pair<Int, Int>? {
        val h1 = m.groupValues[1].toIntOrNull() ?: return null
        val m1 = m.groupValues[2].toIntOrNull() ?: return null
        val h2 = m.groupValues[3].toIntOrNull() ?: return null
        val m2 = m.groupValues[4].toIntOrNull() ?: return null
        return (h1 * 60 + m1) to (h2 * 60 + m2)
    }

    private fun parseSingleClockMinutes(m: MatchResult): Int? {
        val h = m.groupValues[1].toIntOrNull() ?: return null
        val min = m.groupValues[2].toIntOrNull() ?: 0
        val ap = m.groupValues[3].lowercase(Locale.ROOT)
        if (h !in 1..12 || min !in 0..59) return null
        val h24 = when {
            ap.startsWith("p") -> if (h < 12) h + 12 else 12
            ap.startsWith("a") -> if (h == 12) 0 else h
            else -> h
        }
        return h24 * 60 + min
    }

    private fun parseIcsEvents(icsText: String): List<ParsedScheduleShift> {
        val blocks = icsText.split(Regex("BEGIN:VEVENT", RegexOption.IGNORE_CASE)).drop(1)
        val out = mutableListOf<ParsedScheduleShift>()
        val dtRgx = Regex("""DTSTART(?:;[^:]*)?:(\d{8})T(\d{2})(\d{2})\d{0,2}Z?""", RegexOption.IGNORE_CASE)
        val endRgx = Regex("""DTEND(?:;[^:]*)?:(\d{8})T(\d{2})(\d{2})\d{0,2}Z?""", RegexOption.IGNORE_CASE)
        val sumRgx = Regex("""SUMMARY:([^\r\n]+)""", RegexOption.IGNORE_CASE)
        for (blk in blocks) {
            val sMatch = dtRgx.find(blk) ?: continue
            val eMatch = endRgx.find(blk) ?: continue
            val date = BankStatementParser.parseFlexibleDate(sMatch.groupValues[1]) ?: continue
            val sMin = sMatch.groupValues[2].toInt() * 60 + sMatch.groupValues[3].toInt()
            val eMin = eMatch.groupValues[2].toInt() * 60 + eMatch.groupValues[3].toInt()
            val span = rawSpanMinutes(sMin, eMin)
            if (span !in 30..(16 * 60)) continue
            val brk = AlbertaHolidayRules.recommendedBreakMinutes(span)
            val holidayName = AlbertaHolidayRules.holidayNameOn(date)
            val hours = CanadianPayrollEngine.round2(max(0, span - brk) / 60.0)
            val summary = sumRgx.find(blk)?.groupValues?.get(1)?.trim()?.take(36) ?: "Calendar Shift"
            out.add(
                ParsedScheduleShift(
                    tempId = "${date}_${sMin}_${eMin}",
                    date = date,
                    clockInMinutes = sMin,
                    clockOutMinutes = eMin,
                    breakMinutes = brk,
                    breakSource = if (brk > 0) BreakDetectionSource.MEAL_WINDOW else BreakDetectionSource.NONE,
                    totalHours = hours,
                    isStatHoliday = holidayName != null,
                    holidayName = holidayName,
                    notes = summary
                )
            )
        }
        return out
    }

    private fun rawSpanMinutes(startMin: Int, endMin: Int): Int {
        return if (endMin >= startMin) endMin - startMin else (24 * 60 - startMin + endMin)
    }

    private fun parseDateOrDayToken(text: String, ref: LocalDate): LocalDate? {
        return BankStatementParser.findLeadingOrEmbeddedDate(text)?.first ?: parseWeekdayOnly(text, ref)
    }

    private fun parseWeekdayOnly(text: String, ref: LocalDate): LocalDate? {
        val lower = text.lowercase(Locale.ROOT)
        val dow = when {
            Regex("\\b(sun|sunday)\\b").containsMatchIn(lower) -> DayOfWeek.SUNDAY
            Regex("\\b(mon|monday)\\b").containsMatchIn(lower) -> DayOfWeek.MONDAY
            Regex("\\b(tue|tues|tuesday)\\b").containsMatchIn(lower) -> DayOfWeek.TUESDAY
            Regex("\\b(wed|wednesday)\\b").containsMatchIn(lower) -> DayOfWeek.WEDNESDAY
            Regex("\\b(thu|thur|thurs|thursday)\\b").containsMatchIn(lower) -> DayOfWeek.THURSDAY
            Regex("\\b(fri|friday)\\b").containsMatchIn(lower) -> DayOfWeek.FRIDAY
            Regex("\\b(sat|saturday)\\b").containsMatchIn(lower) -> DayOfWeek.SATURDAY
            else -> null
        } ?: return null
        val weekStart = ref.with(TemporalAdjusters.previousOrSame(DayOfWeek.SUNDAY))
        return (0..6).map { weekStart.plusDays(it.toLong()) }.firstOrNull { it.dayOfWeek == dow }
    }
}
