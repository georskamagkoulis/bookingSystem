package gr.skam.booking.controller;

import java.time.Clock;

import gr.skam.booking.dto.HealthResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Reports whether the API is running, for uptime monitors and quick manual checks.
 *
 * <p>Package-private: only Spring calls this class (through reflection), no other class
 * of ours depends on it, so it does not need to be public.
 */
@RestController
@RequestMapping("/api/health")
class HealthController {

    private final Clock clock;

    /**
     * Creates the controller with the application clock.
     *
     * @param clock the clock used to timestamp each health check
     */
    HealthController(Clock clock) {
        this.clock = clock;
    }

    /**
     * Returns the current status of the API.
     *
     * @return status {@code "UP"} and the instant of the check, serialized as JSON
     */
    @GetMapping
    HealthResponse health() {
        return new HealthResponse("UP", clock.instant());
    }
}
