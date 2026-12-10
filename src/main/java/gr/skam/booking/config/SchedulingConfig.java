package gr.skam.booking.config;

import org.springframework.boot.autoconfigure.condition.ConditionalOnBooleanProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.EnableScheduling;

/**
 * Turns on {@code @Scheduled} methods, such as the reminder scheduler, unless
 * {@code booking.reminders.enabled} is {@code false}.
 *
 * <p>Tests switch it off, so no background thread sends reminders while they run; the
 * scheduler bean still exists and tests call it directly. Turning it off on all but one
 * instance also stops two servers from sending the same reminders.
 */
@Configuration(proxyBeanMethods = false)
@EnableScheduling
@ConditionalOnBooleanProperty(name = "booking.reminders.enabled", matchIfMissing = true)
class SchedulingConfig {
}
