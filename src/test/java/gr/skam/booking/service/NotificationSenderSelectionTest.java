package gr.skam.booking.service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

/**
 * Tests that exactly one {@link NotificationSender} exists, chosen by whether an SMTP
 * host is configured. A small context with only the two senders, so no mail server and
 * no full application start are needed.
 */
class NotificationSenderSelectionTest {

    private final ApplicationContextRunner runner = new ApplicationContextRunner()
            .withBean(JavaMailSender.class, () -> mock(JavaMailSender.class))
            .withUserConfiguration(EmailNotificationSender.class,
                    LoggingNotificationSender.class);

    @Test
    void withoutMailHostRemindersAreOnlyLogged() {
        runner.run(context -> assertThat(context)
                .hasSingleBean(NotificationSender.class)
                .hasSingleBean(LoggingNotificationSender.class));
    }

    @Test
    void withMailHostRemindersAreEmailed() {
        runner.withPropertyValues("spring.mail.host=smtp.example.com",
                        "booking.mail.from=no-reply@booking.test")
                .run(context -> assertThat(context)
                        .hasSingleBean(NotificationSender.class)
                        .hasSingleBean(EmailNotificationSender.class));
    }

    @Test
    void withMailHostButNoFromAddressTheApplicationDoesNotStart() {
        runner.withPropertyValues("spring.mail.host=smtp.example.com")
                .run(context -> assertThat(context).hasFailed());
    }
}
