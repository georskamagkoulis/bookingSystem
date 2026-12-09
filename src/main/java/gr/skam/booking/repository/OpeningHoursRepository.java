package gr.skam.booking.repository;

import java.time.DayOfWeek;
import java.util.List;

import gr.skam.booking.entity.OpeningHours;
import org.springframework.data.jpa.repository.JpaRepository;

/** Stores and finds {@link OpeningHours} rows. */
public interface OpeningHoursRepository extends JpaRepository<OpeningHours, Long> {

    /**
     * Lists the opening periods of a business on one weekday.
     *
     * @param businessId the id of the business
     * @param dayOfWeek the weekday
     * @return the periods sorted by opening time; empty if the business is closed that day
     */
    List<OpeningHours> findByBusinessIdAndDayOfWeekOrderByOpensAt(long businessId,
            DayOfWeek dayOfWeek);
}
