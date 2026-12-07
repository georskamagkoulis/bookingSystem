package gr.skam.booking;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Entry point of the booking-system REST API.
 *
 * <p>Component scanning starts from this package, so every bean must live in
 * {@code gr.skam.booking} or one of its sub-packages. The class is not {@code final}
 * because {@code @SpringBootApplication} is also a {@code @Configuration} class, which
 * Spring subclasses with CGLIB.
 */
@SpringBootApplication
public class BookingSystemApplication {

    /**
     * Starts the embedded web server and the Spring application context.
     *
     * @param args command-line arguments, passed on to Spring for property overrides
     *             such as {@code --server.port=9090}
     */
    public static void main(String[] args) {
        SpringApplication.run(BookingSystemApplication.class, args);
    }
}
