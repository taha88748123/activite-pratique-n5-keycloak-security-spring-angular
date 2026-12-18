package ma.enset.inventoryservice.services;

import ma.enset.inventoryservice.entities.Product;
import ma.enset.inventoryservice.exceptions.ProductNotFoundException;
import ma.enset.inventoryservice.repositories.ProductRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.BDDMockito.given;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

/**
 * Tests unitaires de la couche metier (Mockito, aucune base de donnees).
 */
@ExtendWith(MockitoExtension.class)
class ProductServiceTest {

    @Mock
    private ProductRepository productRepository;

    @InjectMocks
    private ProductService productService;

    private Product product(Long id, String name, String price, int quantity) {
        return Product.builder().id(id).name(name).price(new BigDecimal(price)).quantity(quantity).build();
    }

    @Test
    void findAllRetourneTousLesProduits() {
        given(productRepository.findAll()).willReturn(List.of(
                product(1L, "Ordinateur portable", "8500.00", 12),
                product(2L, "Souris sans fil", "180.50", 60)));

        List<Product> result = productService.findAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getName()).isEqualTo("Ordinateur portable");
    }

    @Test
    void findByIdRetourneLeProduitExistant() {
        Product product = product(1L, "Ordinateur portable", "8500.00", 12);
        given(productRepository.findById(1L)).willReturn(Optional.of(product));

        assertThat(productService.findById(1L)).isSameAs(product);
    }

    @Test
    void findByIdLeveUneExceptionSiAbsent() {
        given(productRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> productService.findById(99L))
                .isInstanceOf(ProductNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void saveIgnoreLIdFourniEtEnregistre() {
        Product toSave = product(55L, "Nouveau produit", "99.90", 4);
        given(productRepository.save(any(Product.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        Product saved = productService.save(toSave);

        assertThat(saved.getId()).isNull();
        assertThat(saved.getName()).isEqualTo("Nouveau produit");
        verify(productRepository).save(toSave);
    }

    @Test
    void updateModifieLeProduitExistant() {
        Product existing = product(1L, "Ancien nom", "10.00", 1);
        given(productRepository.findById(1L)).willReturn(Optional.of(existing));
        given(productRepository.save(any(Product.class))).willAnswer(invocation -> invocation.getArgument(0));

        Product updated = productService.update(1L, product(null, "Nouveau nom", "25.50", 7));

        assertThat(updated.getId()).isEqualTo(1L);
        assertThat(updated.getName()).isEqualTo("Nouveau nom");
        assertThat(updated.getPrice()).isEqualByComparingTo("25.50");
        assertThat(updated.getQuantity()).isEqualTo(7);
    }

    @Test
    void updateLeveUneExceptionSiProduitAbsent() {
        given(productRepository.findById(5L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> productService.update(5L, product(null, "X", "1.00", 1)))
                .isInstanceOf(ProductNotFoundException.class);
        verify(productRepository, never()).save(any());
    }

    @Test
    void deleteSupprimeLeProduitExistant() {
        given(productRepository.existsById(1L)).willReturn(true);

        productService.delete(1L);

        verify(productRepository).deleteById(1L);
    }

    @Test
    void deleteLeveUneExceptionSiProduitAbsent() {
        given(productRepository.existsById(7L)).willReturn(false);

        assertThatThrownBy(() -> productService.delete(7L))
                .isInstanceOf(ProductNotFoundException.class);
        verify(productRepository, never()).deleteById(any());
    }
}
