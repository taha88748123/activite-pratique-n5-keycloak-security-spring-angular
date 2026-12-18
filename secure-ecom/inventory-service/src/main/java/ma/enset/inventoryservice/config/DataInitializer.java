package ma.enset.inventoryservice.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import ma.enset.inventoryservice.entities.Product;
import ma.enset.inventoryservice.repositories.ProductRepository;
import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.math.BigDecimal;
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
    CommandLineRunner initProducts(ProductRepository productRepository) {
        return args -> {
            if (productRepository.count() == 0) {
                productRepository.saveAll(List.of(
                        Product.builder().name("Ordinateur portable HP ProBook").price(new BigDecimal("8500.00")).quantity(12).build(),
                        Product.builder().name("Souris sans fil Logitech").price(new BigDecimal("180.50")).quantity(60).build(),
                        Product.builder().name("Clavier mecanique Keychron").price(new BigDecimal("950.00")).quantity(25).build(),
                        Product.builder().name("Ecran Dell 27 pouces").price(new BigDecimal("2300.00")).quantity(8).build()
                ));
                log.info("donnees initiales : 4 produits inseres dans la base H2");
            }
        };
    }
}
