package ai.graine.demo.domain

import kotlinx.datetime.Instant
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes

/**
 * THE TIMES WORTH OFFERING. `bookingSlots(day)` lists the times an agent's
 * calling hours allow; it does not know which of them the user has already
 * booked. Graine keeps one person's calls at least [CALL_GAP] apart, counting
 * their calls with every agent of the workspace, and declines a booking closer
 * than that with [SLOT_TAKEN] (a booking from an app is never moved by itself). So an app
 * drawing its own time picker leaves those times out ([free]), reads the
 * user's calls again after every booking or cancellation, and again when a
 * booking is declined: another call may have been booked meanwhile (by the
 * agent in a conversation, or on another phone).
 */
object FreeTimes {
    /** How far apart Graine keeps one person's calls. */
    val CALL_GAP: Duration = 10.minutes

    /** The code of a booking declined because another of the user's calls is within [CALL_GAP] of it. */
    const val SLOT_TAKEN = "slot_taken"

    /** [times], in their order, without each one within [CALL_GAP] of one of [booked] (either side). */
    fun free(times: List<Instant>, booked: List<Instant>): List<Instant> =
        if (booked.isEmpty()) times else times.filter { t -> booked.none { (t - it).absoluteValue < CALL_GAP } }
}
