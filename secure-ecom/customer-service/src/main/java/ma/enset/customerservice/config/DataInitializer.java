package ma.enset.customerservice.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.enset.customerservice.entities.Customer;
import ma.enset.customerservice.repositories.CustomerRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * Initialisation de donnees de demonstration au demarrage
 * (uniquement si la base est vide).
 */
@Configuration
@RequiredArgsConstructor
@Slf4j
public class DataInitializer {

    @Bean
    CommandLineRunner initCustomers(CustomerRepository customerRepository) {
        return args -> {
            if (customerRepository.count() == 0) {
                customerRepository.saveAll(List.of(
                        Customer.builder().name("Hassan El Amrani").email("hassan.elamrani@enset.ma").build(),
                        Customer.builder().name("Salma Benali").email("salma.benali@enset.ma").build(),
                        Customer.builder().name("Youssef Idrissi").email("youssef.idrissi@enset.ma").build()
                ));
                log.info("donnees initiales : 3 clients inseres dans la base H2");
            }
        };
    }
}
