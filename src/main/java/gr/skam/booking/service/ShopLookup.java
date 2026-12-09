package gr.skam.booking.service;

import java.time.DayOfWeek;
import java.util.List;

import gr.skam.booking.entity.Business;
import gr.skam.booking.entity.OpeningHours;
import gr.skam.booking.entity.ServiceOffering;
import gr.skam.booking.exception.ResourceNotFoundException;
import gr.skam.booking.repository.BusinessRepository;
import gr.skam.booking.repository.OpeningHoursRepository;
import gr.skam.booking.repository.ServiceOfferingRepository;
import org.springframework.stereotype.Component;

/**
 * Loads the shop data that every service needs and turns "missing" into a 404.
 *
 * <p>Kept in one place so that the services agree on what "not found" means, for
 * example that an inactive offering counts as missing. It has no transaction of its
 * own: it always runs inside the transaction of the service that calls it.
 */
@Component
class ShopLookup {

    private final BusinessRepository businesses;
    private final ServiceOfferingRepository offerings;
    private final OpeningHoursRepository openingHours;

    ShopLookup(BusinessRepository businesses, ServiceOfferingRepository offerings,
            OpeningHoursRepository openingHours) {
        this.businesses = businesses;
        this.offerings = offerings;
        this.openingHours = openingHours;
    }

    Business business(String slug) {
        return businesses.findBySlug(slug).orElseThrow(ShopLookup::businessNotFound);
    }

    // Locks the row until the caller's transaction ends; see findBySlugForUpdate.
    Business lockedBusiness(String slug) {
        return businesses.findBySlugForUpdate(slug).orElseThrow(ShopLookup::businessNotFound);
    }

    ServiceOffering activeOffering(Business business, long offeringId) {
        return offerings.findByIdAndBusinessId(offeringId, business.getId())
                .filter(ServiceOffering::isActive)
                .orElseThrow(() -> new ResourceNotFoundException("Service not found"));
    }

    List<ServiceOffering> activeOfferings(Business business) {
        return offerings.findActiveByBusinessId(business.getId());
    }

    List<OpeningHours> openingPeriods(Business business, DayOfWeek dayOfWeek) {
        return openingHours.findByBusinessIdAndDayOfWeekOrderByOpensAt(business.getId(),
                dayOfWeek);
    }

    private static ResourceNotFoundException businessNotFound() {
        return new ResourceNotFoundException("Business not found");
    }
}
