package gr.skam.booking.service;

import java.time.format.DateTimeFormatter;
import java.util.Locale;

import gr.skam.booking.dto.ReminderMessage;
import gr.skam.booking.exception.NotificationFailedException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/**
 * Sends reminders as plain-text emails in Greek through the configured SMTP server.
 *
 * <p>Active only when {@code spring.mail.host} is set (environment variable
 * {@code SPRING_MAIL_HOST}): the same condition under which Spring Boot creates the
 * {@link JavaMailSender}, so the two always exist together.
 */
@Component
@ConditionalOnProperty(prefix = "spring.mail", name = "host")
class EmailNotificationSender implements NotificationSender {

    private static final Locale GREEK = Locale.forLanguageTag("el-GR");

    // For example "Δευτέρα 9 Μαρτίου 2026, 10:00"; CLDR gives the genitive month name.
    private static final DateTimeFormatter WHEN =
            DateTimeFormatter.ofPattern("EEEE d MMMM yyyy, HH:mm", GREEK);

    private final JavaMailSender mailSender;
    private final String fromAddress;

    EmailNotificationSender(JavaMailSender mailSender,
            @Value("${booking.mail.from:}") String fromAddress) {
        // Fail at startup, not at the first reminder hours later.
        if (fromAddress.isBlank()) {
            throw new IllegalStateException(
                    "BOOKING_MAIL_FROM must be set when SPRING_MAIL_HOST is set");
        }
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
    }

    @Override
    public void sendReminder(ReminderMessage reminder) {
        SimpleMailMessage mail = new SimpleMailMessage();
        mail.setFrom(fromAddress);
        mail.setTo(reminder.recipientEmail());
        mail.setSubject("Υπενθύμιση ραντεβού: " + reminder.shopName());
        mail.setText(text(reminder));
        try {
            mailSender.send(mail);
        } catch (MailException e) {
            // The mail exception's message may contain the recipient's address, so the
            // new message names only the booking and the kind of failure (for example
            // MailAuthenticationException); the cause stays attached for debugging.
            throw new NotificationFailedException("Reminder email for booking "
                    + reminder.bookingId() + " failed: " + e.getClass().getSimpleName(), e);
        }
    }

    // Joined with "\n" whatever the OS; Jakarta Mail turns it into the CRLF that SMTP uses.
    private static String text(ReminderMessage reminder) {
        return String.join("\n",
                "Γεια σας " + reminder.recipientName() + ",",
                "",
                "σας υπενθυμίζουμε το ραντεβού σας:",
                "",
                "Κατάστημα: " + reminder.shopName(),
                "Υπηρεσία: " + reminder.serviceName(),
                "Πότε: " + WHEN.format(reminder.startsAt()) + " (ώρα Ελλάδας)",
                "",
                "Αν δεν μπορείτε να έρθετε, παρακαλούμε ενημερώστε το κατάστημα στο "
                        + reminder.shopPhone() + ".",
                "",
                "Ευχαριστούμε!",
                "");
    }
}
