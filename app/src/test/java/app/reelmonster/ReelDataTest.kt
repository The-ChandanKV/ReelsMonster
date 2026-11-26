package app.reelmonster

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.LocalDate

class ReelDataTest {
    private val today = LocalDate.of(2026, 11, 26)

    @Test
    fun evolutionIncludesBothEndsOfEveryStage() {
        val expected = mapOf(
            0 to Stage.BABY, 10 to Stage.BABY,
            11 to Stage.HUNGRY, 25 to Stage.HUNGRY,
            26 to Stage.GROWING, 50 to Stage.GROWING,
            51 to Stage.GIANT, 100 to Stage.GIANT, 101 to Stage.OVERFED
        )
        expected.forEach { (count, stage) -> assertEquals(stage, Stage.forCount(count)) }
        listOf(1, 11, 26, 51, 75, 101, 120).forEach { assertNotNull(Stage.milestone(it)) }
        assertNull(Stage.milestone(12))
    }

    @Test
    fun rollingWeekIncludesZeroDaysAndExcludesOlderRecords() {
        val counts = mapOf(today.minusDays(7) to 90, today.minusDays(6) to 5, today to 8)
        val snapshot = Snapshot(today, counts, Preferences())
        assertEquals(listOf(5, 0, 0, 0, 0, 0, 8), snapshot.week.map(Day::count))
        assertEquals(8, snapshot.today)
        assertEquals(13L, snapshot.weeklyTotal)
        assertEquals(Day(today, 8), snapshot.mostActive)
        assertEquals(103L, snapshot.total)
        assertEquals(90, snapshot.record)
        assertEquals(390L, snapshot.estimate(snapshot.weeklyTotal))
    }

    @Test
    fun dateRolloverStartsAtZeroAndKeepsPriorDays() {
        val before = Snapshot(today, mapOf(today to 8), Preferences())
        val after = before.copy(date = today.plusDays(1))
        assertEquals(0, after.today)
        assertEquals(8, after.week[5].count)
        assertEquals(8L, after.total)
    }

    @Test
    fun activeDayUsesLatestTieAndEmptyWeekHasNoWinner() {
        val previous = today.minusDays(2)
        val snapshot = Snapshot(today, mapOf(previous to 7, today to 7), Preferences(seconds = 45))
        assertEquals(Day(today, 7), snapshot.mostActive)
        assertEquals(630L, snapshot.estimate(14))
        assertNull(snapshot.copy(counts = emptyMap()).mostActive)
    }

    @Test
    fun formatsViewingEstimates() {
        assertEquals("0s", duration(0))
        assertEquals("30s", duration(30))
        assertEquals("1m", duration(60))
        assertEquals("1m 30s", duration(90))
        assertEquals("1h", duration(3600))
        assertEquals("1h 1m", duration(3690))
    }
}
