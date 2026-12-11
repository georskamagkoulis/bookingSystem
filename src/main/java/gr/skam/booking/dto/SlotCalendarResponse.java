package gr.skam.booking.dto;

import java.util.List;

/**
 * The free start times of one offering over several consecutive days.
 *
 * <p>Lets the booking page show a week or two with one request instead of one request
 * per day.
 *
 * @param serviceOfferingId the offering the times are for
 * @param days one entry per day of the requested range, in date order, including days
 *             without free times. The list is an unmodifiable copy.
 */
public record SlotCalendarResponse(long serviceOfferingId, List<DaySlots> days) {

    /**
     * Copies the days so that later changes to the caller's list cannot leak in.
     *
     * @throws NullPointerException if {@code days} is {@code null} or contains
     *         {@code null}
     */
    public SlotCalendarResponse {
        days = List.copyOf(days);
    }
}
