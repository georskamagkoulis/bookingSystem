package gr.skam.booking.service;

import java.time.LocalDateTime;
import java.util.Map;

import gr.skam.booking.dto.ReminderMessage;
import gr.skam.booking.exception.NotificationFailedException;
import jakarta.mail.Address;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.mail.MailSendException;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

/** Tests the reminder email with a mocked {@link JavaMailSender}: no SMTP server. */
class EmailNotificationSenderTest {

    private static final String FROM = "Κράτηση <no-reply@booking.test>";
    private static final String TOKEN = "Zm9yLXRlc3RzLW9ubHktbm90LWEtcmVhbC10b2tlbiE";
    private static final String CANCEL_PAGE = "https://shop.example/cancel.html";
    private static final ReminderMessage REMINDER = new ReminderMessage(7L, "Nikos P",
            "nikos@example.com", "Kostas Barber", "2101234567", "Haircut",
            LocalDateTime.of(2026, 3, 3, 9, 5), TOKEN);

    private final JavaMailSender mailSender = mock(JavaMailSender.class);
    private final EmailNotificationSender emailSender =
            new EmailNotificationSender(mailSender, FROM, "");

    @Test
    void sendsPlainTextReminderInGreekToTheBookingsEmail() {
        SimpleMailMessage mail = sentBy(emailSender);

        assertThat(mail.getFrom()).isEqualTo(FROM);
        assertThat(mail.getTo()).containsExactly("nikos@example.com");
        assertThat(mail.getSubject()).isEqualTo("Υπενθύμιση ραντεβού: Kostas Barber");
        assertThat(mail.getText())
                .contains("Γεια σας Nikos P")
                .contains("Κατάστημα: Kostas Barber")
                .contains("Υπηρεσία: Haircut")
                .contains("Πότε: Τρίτη 3 Μαρτίου 2026, 09:05 (ώρα Ελλάδας)")
                .contains("ενημερώστε το κατάστημα στο 2101234567");
    }

    @Test
    void hasNoCancelLinkWithoutACancelPage() {
        assertThat(sentBy(emailSender).getText())
                .doesNotContain(TOKEN)
                .doesNotContain("ακυρώστε");
    }

    @Test
    void carriesTheCancelLinkWithTheTokenAsFragmentWhenThePageIsSet() {
        EmailNotificationSender withLink =
                new EmailNotificationSender(mailSender, FROM, CANCEL_PAGE);

        assertThat(sentBy(withLink).getText())
                .contains("ακυρώστε το ραντεβού σας εδώ:\n" + CANCEL_PAGE + "#" + TOKEN + "\n")
                .contains("ή ενημερώστε το κατάστημα στο 2101234567");
    }

    @Test
    void refusesToStartWithAnUnsafeCancelPage() {
        for (String page : new String[] {"http://shop.example/cancel", "ftp://shop.example",
                "https://shop.example/cancel#x", "cancel.html", "https://bad host/"}) {
            assertThatThrownBy(() -> new EmailNotificationSender(mailSender, FROM, page))
                    .isInstanceOf(IllegalStateException.class)
                    .hasMessageContaining("BOOKING_CANCEL_PAGE_URL");
        }
    }

    @Test
    void acceptsALocalCancelPageForDevelopment() {
        EmailNotificationSender local = new EmailNotificationSender(mailSender, FROM,
                "http://localhost:5500/cancel.html");

        assertThat(sentBy(local).getText())
                .contains("http://localhost:5500/cancel.html#" + TOKEN);
    }

    @Test
    void mailFailureBecomesNotificationFailureWithoutTheAddress() {
        willThrow(new MailSendException("Invalid address nikos@example.com"))
                .given(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> emailSender.sendReminder(REMINDER))
                .isInstanceOf(NotificationFailedException.class)
                .hasMessage("Reminder email for booking 7 failed: MailSendException")
                .hasCauseInstanceOf(MailSendException.class)
                .isInstanceOfSatisfying(NotificationFailedException.class,
                        failure -> assertThat(failure.isPermanent()).isFalse());
    }

    @Test
    void rejectedAddressBecomesPermanentFailure() throws AddressException {
        InternetAddress nikos = new InternetAddress("nikos@example.com");
        SendFailedException rejected = new SendFailedException("Invalid Addresses", null,
                new Address[0], new Address[0], new Address[] {nikos});
        Map<Object, Exception> failedMessages = Map.of("message", rejected);
        willThrow(new MailSendException(failedMessages))
                .given(mailSender).send(any(SimpleMailMessage.class));

        assertThatThrownBy(() -> emailSender.sendReminder(REMINDER))
                .isInstanceOfSatisfying(NotificationFailedException.class,
                        failure -> assertThat(failure.isPermanent()).isTrue());
    }

    @Test
    void refusesToStartWithoutFromAddress() {
        assertThatThrownBy(() -> new EmailNotificationSender(mailSender, " ", ""))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("BOOKING_MAIL_FROM");
    }

    @Test
    void reminderToStringHidesPersonalDataAndTheToken() {
        assertThat(REMINDER.toString()).isEqualTo("ReminderMessage[bookingId=7]");
    }

    private SimpleMailMessage sentBy(EmailNotificationSender sender) {
        sender.sendReminder(REMINDER);
        ArgumentCaptor<SimpleMailMessage> captor =
                ArgumentCaptor.forClass(SimpleMailMessage.class);
        verify(mailSender).send(captor.capture());
        return captor.getValue();
    }
}
