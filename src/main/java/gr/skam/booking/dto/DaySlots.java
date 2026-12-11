package gr.skam.booking.dto;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;

/**
 * The free start times of one day, as one entry of a {@link SlotCalendarResponse}.
 *
 * @param date the day, in the shop's local calendar; never {@code null}
 * @param startTimes the free start times in ascending order, in the shop's local time;
 *                   empty if the shop is closed or fully booked that day. The list is an
 *                   unmodifiable copy.
 */
public record DaySlots(LocalDate date, List<LocalTime> startTimes) {

    /**
     * Checks the date and copies the start times, so later changes to the caller's list
     * cannot leak in.
     *
     * @throws NullPointerException if {@code date} or {@code startTimes} is {@code null},
     *         or the list contains {@code null}
     */
    public DaySlots {
        Objects.requireNonNull(date, "date");
        startTimes = List.copyOf(startTimes);
    }
}
