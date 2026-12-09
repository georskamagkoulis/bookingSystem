package gr.skam.booking.dto;

import java.time.LocalDateTime;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;

/**
 * What a customer sends from the booking page to book an appointment.
 *
 * <p>The annotations only check the shape of each field. Rules that need the database,
 * such as "the slot is free", belong to the service layer.
 *
 * @param serviceOfferingId the offering to book
 * @param startsAt the requested start in the shop's local time, for example
 *                 {@code "2026-03-02T10:30:00"}. Not checked against "now" here,
 *                 because {@code @Future} would read the system clock instead of the
 *                 injected {@code Clock}; the service layer checks it
 * @param fullName the customer's name
 * @param phone the customer's phone: an optional {@code +} and 10 to 15 digits
 * @param email the address reminders are sent to
 */
public record BookingRequest(
        @NotNull @Positive Long serviceOfferingId,
        @NotNull LocalDateTime startsAt,
        @NotBlank @Size(max = 100) String fullName,
        @NotBlank @Pattern(regexp = "\\+?[0-9]{10,15}") String phone,
        @NotBlank @Email @Size(max = 254) String email) {
}
