package gr.skam.booking.service;

import java.net.URI;
import java.net.URISyntaxException;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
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
 *
 * <p>When {@code booking.cancel.page-url} is set, the email also carries the customer's
 * cancel link: that page plus {@code #} and the token. The token travels in the URL
 * fragment, which browsers never send to the page's server, so it does not end up in
 * that server's logs or in {@code Referer} headers.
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
    private final String cancelPageUrl;

    EmailNotificationSender(JavaMailSender mailSender,
            @Value("${booking.mail.from:}") String fromAddress,
            @Value("${booking.cancel.page-url:}") String cancelPageUrl) {
        // Fail at startup, not at the first reminder hours later.
        if (fromAddress.isBlank()) {
            throw new IllegalStateException(
                    "BOOKING_MAIL_FROM must be set when SPRING_MAIL_HOST is set");
        }
        this.mailSender = mailSender;
        this.fromAddress = fromAddress;
        this.cancelPageUrl = requireValidPageUrl(cancelPageUrl.strip());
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
            String message = "Reminder email for booking " + reminder.bookingId()
                    + " failed: " + e.getClass().getSimpleName();
            throw MailFailures.isPermanent(e)
                    ? NotificationFailedException.permanent(message, e)
                    : NotificationFailedException.temporary(message, e);
        }
    }

    // Joined with "\n" whatever the OS; Jakarta Mail turns it into the CRLF that SMTP uses.
    private String text(ReminderMessage reminder) {
        List<String> lines = new ArrayList<>(List.of(
                "Γεια σας " + reminder.recipientName() + ",",
                "",
                "σας υπενθυμίζουμε το ραντεβού σας:",
                "",
                "Κατάστημα: " + reminder.shopName(),
                "Υπηρεσία: " + reminder.serviceName(),
                "Πότε: " + WHEN.format(reminder.startsAt()) + " (ώρα Ελλάδας)",
                ""));
        if (cancelPageUrl.isEmpty()) {
            lines.add("Αν δεν μπορείτε να έρθετε, παρακαλούμε ενημερώστε το κατάστημα στο "
                    + reminder.shopPhone() + ".");
        } else {
            lines.add("Αν δεν μπορείτε να έρθετε, ακυρώστε το ραντεβού σας εδώ:");
            lines.add(cancelPageUrl + "#" + reminder.cancelToken());
            lines.add("ή ενημερώστε το κατάστημα στο " + reminder.shopPhone() + ".");
        }
        lines.addAll(List.of("", "Ευχαριστούμε!", ""));
        return String.join("\n", lines);
    }

    // Empty means "no link". Otherwise https (http only for localhost), and no fragment
    // of its own, since the token becomes the fragment.
    private static String requireValidPageUrl(String pageUrl) {
        if (pageUrl.isEmpty()) {
            return pageUrl;
        }
        URI uri = parse(pageUrl);
        boolean secure = "https".equals(uri.getScheme())
                || ("http".equals(uri.getScheme()) && "localhost".equals(uri.getHost()));
        if (!secure || uri.getHost() == null || uri.getRawFragment() != null) {
            throw invalidPageUrl(pageUrl, null);
        }
        return pageUrl;
    }

    private static URI parse(String pageUrl) {
        try {
            return new URI(pageUrl);
        } catch (URISyntaxException e) {
            throw invalidPageUrl(pageUrl, e);
        }
    }

    private static IllegalStateException invalidPageUrl(String pageUrl, Throwable cause) {
        return new IllegalStateException("BOOKING_CANCEL_PAGE_URL must be an https URL "
                + "without '#' (http only for localhost), but got: " + pageUrl, cause);
    }
}
