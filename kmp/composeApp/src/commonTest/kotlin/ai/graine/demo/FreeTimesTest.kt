package ai.graine.demo

import ai.graine.demo.domain.FreeTimes
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration.Companion.minutes

/** The times an app's own picker offers: bookingSlots without the ones within 10 minutes of a call already booked. */
class FreeTimesTest {
    /** 13:30 … 14:10 on 14 Oct, every 5 minutes, as bookingSlots offers them. */
    private val times = (0..8).map { TestClock.instant(13, 30) + (it * 5).minutes }

    @Test
    fun aCallAt150TakesEveryTimeWithinTenMinutesEitherSide() {
        assertEquals(
            listOf(TestClock.instant(13, 30), TestClock.instant(13, 35), TestClock.instant(13, 40),
                TestClock.instant(14), TestClock.instant(14, 5), TestClock.instant(14, 10)),
            FreeTimes.free(times, listOf(TestClock.instant(13, 50))),
        )
    }

    @Test
    fun aCallOffTheFiveMinuteGridTakesTheTimesAroundIt() {
        // 13:52, booked by the agent in a conversation: 13:45, 13:50, 13:55 and 14:00 are within 10 minutes of it.
        assertEquals(
            listOf(TestClock.instant(13, 30), TestClock.instant(13, 35), TestClock.instant(13, 40),
                TestClock.instant(14, 5), TestClock.instant(14, 10)),
            FreeTimes.free(times, listOf(TestClock.instant(13, 52))),
        )
    }

    @Test
    fun exactlyTenMinutesApartIsFreeAndNothingBookedLeavesEveryTime() {
        assertEquals(times, FreeTimes.free(times, emptyList()))
        val free = FreeTimes.free(times, listOf(TestClock.instant(13, 30), TestClock.instant(14, 10)))
        assertEquals(TestClock.instant(13, 40), free.first(), "13:40 is exactly 10 minutes after 13:30")
        assertEquals(TestClock.instant(14), free.last(), "14:00 is exactly 10 minutes before 14:10")
    }
}
