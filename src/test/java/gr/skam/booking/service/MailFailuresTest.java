package gr.skam.booking.service;

import java.net.ConnectException;
import java.util.Map;

import jakarta.mail.Address;
import jakarta.mail.MessagingException;
import jakarta.mail.SendFailedException;
import jakarta.mail.internet.AddressException;
import jakarta.mail.internet.InternetAddress;
import org.eclipse.angus.mail.smtp.SMTPAddressFailedException;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailAuthenticationException;
import org.springframework.mail.MailParseException;
import org.springframework.mail.MailSendException;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Classifies real Jakarta Mail and Angus SMTP exceptions, built the way the SMTP
 * transport and Spring's {@code JavaMailSenderImpl} build them, so no mail server is
 * needed.
 */
class MailFailuresTest {

    private static final Address[] NONE = new Address[0];

    @Test
    void recipientRejectedWith5xxIsPermanent() throws AddressException {
        InternetAddress nikos = new InternetAddress("nikos@example.com");
        // What Angus throws when RCPT TO is answered with 550 for the only recipient.
        SendFailedException rejected = new SendFailedException("Invalid Addresses",
                new SMTPAddressFailedException(nikos, "RCPT TO:<nikos@example.com>", 550,
                        "550 5.1.1 User unknown"),
                NONE, NONE, new Address[] {nikos});

        assertThat(MailFailures.isPermanent(failedSend(rejected))).isTrue();
    }

    @Test
    void recipientDeferredWith4xxIsTemporary() throws AddressException {
        InternetAddress nikos = new InternetAddress("nikos@example.com");
        // 452 (mailbox full, too many recipients): the address is valid but unsent.
        SendFailedException deferred = new SendFailedException("Invalid Addresses",
                new SMTPAddressFailedException(nikos, "RCPT TO:<nikos@example.com>", 452,
                        "452 4.2.2 Mailbox full"),
                NONE, new Address[] {nikos}, NONE);

        assertThat(MailFailures.isPermanent(failedSend(deferred))).isFalse();
    }

    @Test
    void rejectedRecipientDeeperInTheChainIsStillFound() throws AddressException {
        InternetAddress nikos = new InternetAddress("nikos@example.com");
        SendFailedException rejected = new SendFailedException("Invalid Addresses", null,
                NONE, NONE, new Address[] {nikos});
        MessagingException wrapper = new MessagingException("Sending failed", rejected);

        assertThat(MailFailures.isPermanent(failedSend(wrapper))).isTrue();
        assertThat(MailFailures.isPermanent(new MailSendException("failed", wrapper))).isTrue();
    }

    @Test
    void unreachableServerIsTemporary() {
        // JavaMailSenderImpl's answer when it cannot connect to the server.
        MessagingException noConnection = new MessagingException("Couldn't connect to host",
                new ConnectException("Connection refused"));
        MailSendException failure = new MailSendException("Mail server connection failed",
                noConnection, Map.of("message", noConnection));

        assertThat(MailFailures.isPermanent(failure)).isFalse();
    }

    @Test
    void refusedLoginIsTemporaryBecauseTheOperatorCanFixIt() {
        assertThat(MailFailures.isPermanent(
                new MailAuthenticationException("535 Authentication failed"))).isFalse();
    }

    @Test
    void addressThatCannotBeWrittenIsPermanent() {
        MailParseException unparsable = new MailParseException(
                new AddressException("Local address contains control or whitespace"));

        assertThat(MailFailures.isPermanent(unparsable)).isTrue();
    }

    @Test
    void cyclicCauseChainEndsAsTemporary() {
        IllegalStateException first = new IllegalStateException("first");
        IllegalStateException second = new IllegalStateException("second", first);
        first.initCause(second);

        assertThat(MailFailures.isPermanent(new MailSendException("failed", first))).isFalse();
    }

    // How JavaMailSenderImpl reports a message the transport refused.
    private static MailSendException failedSend(Exception perMessage) {
        Map<Object, Exception> failedMessages = Map.of("message", perMessage);
        return new MailSendException(failedMessages);
    }
}
