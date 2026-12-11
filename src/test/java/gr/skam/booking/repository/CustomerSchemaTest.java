package gr.skam.booking.repository;

import java.util.List;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import org.junit.jupiter.api.Test;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards data minimisation: the customer table must hold no personal data except the
 * phone, so adding a name or email column there has to be a conscious change.
 */
@DataJpaTest
class CustomerSchemaTest {

    private final EntityManager entityManager;

    CustomerSchemaTest(EntityManager entityManager) {
        this.entityManager = entityManager;
    }

    @Test
    void customerTableHoldsOnlyIdBusinessAndPhone() {
        Query query = entityManager.createNativeQuery(
                "select column_name from information_schema.columns where table_name = 'CUSTOMER'");

        List<?> columns = query.getResultList();

        assertThat(columns).map(Object::toString)
                .containsExactlyInAnyOrder("ID", "BUSINESS_ID", "PHONE");
    }
}
