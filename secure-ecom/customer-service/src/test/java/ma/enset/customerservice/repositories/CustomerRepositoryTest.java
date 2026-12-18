package ma.enset.customerservice.repositories;

import ma.enset.customerservice.entities.Customer;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests du depot JPA sur la base H2 en memoire (aucune base externe requise).
 */
@DataJpaTest
class CustomerRepositoryTest {

    @Autowired
    private CustomerRepository customerRepository;

    @Test
    void enregistreEtRetrouveUnClient() {
        Customer saved = customerRepository.save(
                Customer.builder().name("Hassan El Amrani").email("hassan@enset.ma").build());

        assertThat(saved.getId()).isNotNull();
        assertThat(customerRepository.findById(saved.getId()))
                .isPresent()
                .get()
                .extracting(Customer::getName)
                .isEqualTo("Hassan El Amrani");
    }

    @Test
    void rechercheParMotCleSansTenirCompteDeLaCasse() {
        customerRepository.saveAll(List.of(
                Customer.builder().name("Salma Benali").email("salma@enset.ma").build(),
                Customer.builder().name("Youssef Idrissi").email("youssef@enset.ma").build(),
                Customer.builder().name("Amine Berrada").email("amine@enset.ma").build()));

        List<Customer> result = customerRepository.findByNameContainingIgnoreCase("BEN");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Salma Benali");
    }

    @Test
    void detecteUnEmailDejaUtilise() {
        customerRepository.save(
                Customer.builder().name("Salma Benali").email("salma@enset.ma").build());

        assertThat(customerRepository.existsByEmail("salma@enset.ma")).isTrue();
        assertThat(customerRepository.existsByEmail("inconnu@enset.ma")).isFalse();
    }
}
