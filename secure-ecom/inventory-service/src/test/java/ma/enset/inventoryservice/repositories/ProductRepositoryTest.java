package ma.enset.inventoryservice.repositories;

import ma.enset.inventoryservice.entities.Product;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.math.BigDecimal;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests du depot JPA sur la base H2 en memoire (aucune base externe requise).
 */
@DataJpaTest
class ProductRepositoryTest {

    @Autowired
    private ProductRepository productRepository;

    @Test
    void enregistreEtRetrouveUnProduit() {
        Product saved = productRepository.save(Product.builder()
                .name("Ordinateur portable HP ProBook")
                .price(new BigDecimal("8500.00"))
                .quantity(12)
                .build());

        assertThat(saved.getId()).isNotNull();
        assertThat(productRepository.findById(saved.getId()))
                .isPresent()
                .get()
                .extracting(Product::getName)
                .isEqualTo("Ordinateur portable HP ProBook");
    }

    @Test
    void rechercheParMotCleSansTenirCompteDeLaCasse() {
        productRepository.saveAll(List.of(
                Product.builder().name("Souris sans fil Logitech").price(new BigDecimal("180.50")).quantity(60).build(),
                Product.builder().name("Clavier mecanique Keychron").price(new BigDecimal("950.00")).quantity(25).build(),
                Product.builder().name("Ecran Dell 27 pouces").price(new BigDecimal("2300.00")).quantity(8).build()));

        List<Product> result = productRepository.findByNameContainingIgnoreCase("LOGITECH");

        assertThat(result).hasSize(1);
        assertThat(result.get(0).getName()).isEqualTo("Souris sans fil Logitech");
    }

    @Test
    void supprimeUnProduitExistant() {
        Product saved = productRepository.save(Product.builder()
                .name("Produit temporaire")
                .price(new BigDecimal("10.00"))
                .quantity(1)
                .build());

        productRepository.deleteById(saved.getId());

        assertThat(productRepository.findById(saved.getId())).isEmpty();
    }
}
