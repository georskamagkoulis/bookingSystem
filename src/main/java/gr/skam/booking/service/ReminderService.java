package gr.skam.booking.service;

import java.util.List;

import gr.skam.booking.dto.ReminderMessage;

/**
 * The database side of appointment reminders: which are due, and which were sent.
 *
 * <p>Each method is its own short transaction. Sending happens between the two calls,
 * outside any transaction, so a slow mail server never holds a database connection
 * and a failure of one reminder never rolls back the others.
 */
public interface ReminderService {

    /**
     * Lists the reminders that should be sent now.
     *
     * <p>A reminder is due for every confirmed booking with a contact email that starts
     * after now and at most 24 hours from now, and whose reminder was not sent yet.
     * Cancelled bookings and bookings that have already started are never included. A
     * booking made less than 24 hours ahead is due at once.
     *
     * <p>Each due booking gets a new secret cancel token; only its hash is saved, when
     * this method's transaction commits, so before any reminder is sent. Preparing the
     * same reminder again replaces the hash: a resent reminder gets a new token, and the
     * link of any earlier email for that booking stops working. This happens after a
     * failed attempt, and also when an email went out but could not be marked as sent.
     *
     * @return the due reminders, earliest appointment first; empty if there are none
     */
    List<ReminderMessage> dueReminders();

    /**
     * Records that the reminder of a booking was sent, so it is not sent again.
     *
     * <p>Does nothing if the booking no longer exists, and keeps the first instant if it
     * was already marked.
     *
     * @param bookingId the booking whose reminder the channel accepted
     */
    void markSent(long bookingId);
}
