package gr.skam.booking.dto;

import java.time.Instant;

/**
 * Body returned by the health endpoint.
 *
 * <p>Serialized to JSON as {@code {"status":"UP","checkedAt":"2026-01-15T10:00:00Z"}}.
 *
 * @param status the service state; currently always {@code "UP"} when the API can answer
 * @param checkedAt the instant the check ran, in UTC, taken from the injected clock
 */
public record HealthResponse(String status, Instant checkedAt) {
}
