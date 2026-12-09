package gr.skam.booking.service;

import java.util.List;

import gr.skam.booking.dto.BusinessResponse;
import gr.skam.booking.dto.ServiceOfferingResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class DefaultCatalogService implements CatalogService {

    private final ShopLookup shop;

    DefaultCatalogService(ShopLookup shop) {
        this.shop = shop;
    }

    @Override
    @Transactional(readOnly = true)
    public BusinessResponse business(String slug) {
        return BusinessResponse.from(shop.business(slug));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ServiceOfferingResponse> offerings(String slug) {
        return shop.activeOfferings(shop.business(slug)).stream()
                .map(ServiceOfferingResponse::from)
                .toList();
    }
}
