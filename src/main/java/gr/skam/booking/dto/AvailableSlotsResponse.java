package gr.skam.booking.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/**
 * The start times at which one offering can still be booked on one day.
 *
 * @param date the day, in the shop's local calendar
 * @param serviceOfferingId the offering the times are for
 * @param startTimes the free start times in ascending order, in the shop's local time;
 *                   empty if the shop is closed or fully booked. The list is an
 *                   unmodifiable copy.
 */
public record AvailableSlotsResponse(LocalDate date, long serviceOfferingId,
        List<LocalTime> startTimes) {

    /**
     * Copies the start times so that later changes to the caller's list cannot leak in.
     *
     * @throws NullPointerException if {@code startTimes} is {@code null} or contains
     *         {@code null}
     */
    public AvailableSlotsResponse {
        startTimes = List.copyOf(startTimes);
    }
}
