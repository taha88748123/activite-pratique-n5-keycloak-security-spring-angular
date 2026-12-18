package ma.enset.customerservice.services;

import ma.enset.customerservice.entities.Customer;
import ma.enset.customerservice.exceptions.CustomerNotFoundException;
import ma.enset.customerservice.repositories.CustomerRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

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
class CustomerServiceTest {

    @Mock
    private CustomerRepository customerRepository;

    @InjectMocks
    private CustomerService customerService;

    @Test
    void findAllRetourneTousLesClients() {
        given(customerRepository.findAll()).willReturn(List.of(
                Customer.builder().id(1L).name("Hassan").email("hassan@enset.ma").build(),
                Customer.builder().id(2L).name("Salma").email("salma@enset.ma").build()));

        List<Customer> result = customerService.findAll();

        assertThat(result).hasSize(2);
        assertThat(result.get(0).getName()).isEqualTo("Hassan");
    }

    @Test
    void findByIdRetourneLeClientExistant() {
        Customer customer = Customer.builder().id(1L).name("Hassan").email("hassan@enset.ma").build();
        given(customerRepository.findById(1L)).willReturn(Optional.of(customer));

        assertThat(customerService.findById(1L)).isSameAs(customer);
    }

    @Test
    void findByIdLeveUneExceptionSiAbsent() {
        given(customerRepository.findById(99L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.findById(99L))
                .isInstanceOf(CustomerNotFoundException.class)
                .hasMessageContaining("99");
    }

    @Test
    void saveIgnoreLIdFourniEtEnregistre() {
        Customer toSave = Customer.builder().id(55L).name("Nouveau").email("nouveau@enset.ma").build();
        given(customerRepository.save(any(Customer.class)))
                .willAnswer(invocation -> invocation.getArgument(0));

        Customer saved = customerService.save(toSave);

        assertThat(saved.getId()).isNull();
        assertThat(saved.getName()).isEqualTo("Nouveau");
        verify(customerRepository).save(toSave);
    }

    @Test
    void updateModifieLeClientExistant() {
        Customer existing = Customer.builder().id(1L).name("Ancien").email("ancien@enset.ma").build();
        given(customerRepository.findById(1L)).willReturn(Optional.of(existing));
        given(customerRepository.save(any(Customer.class))).willAnswer(invocation -> invocation.getArgument(0));

        Customer updated = customerService.update(1L,
                Customer.builder().name("Nouveau Nom").email("nouveau@enset.ma").build());

        assertThat(updated.getId()).isEqualTo(1L);
        assertThat(updated.getName()).isEqualTo("Nouveau Nom");
        assertThat(updated.getEmail()).isEqualTo("nouveau@enset.ma");
    }

    @Test
    void updateLeveUneExceptionSiClientAbsent() {
        given(customerRepository.findById(5L)).willReturn(Optional.empty());

        assertThatThrownBy(() -> customerService.update(5L,
                Customer.builder().name("X").email("x@enset.ma").build()))
                .isInstanceOf(CustomerNotFoundException.class);
        verify(customerRepository, never()).save(any());
    }

    @Test
    void deleteSupprimeLeClientExistant() {
        given(customerRepository.existsById(1L)).willReturn(true);

        customerService.delete(1L);

        verify(customerRepository).deleteById(1L);
    }

    @Test
    void deleteLeveUneExceptionSiClientAbsent() {
        given(customerRepository.existsById(7L)).willReturn(false);

        assertThatThrownBy(() -> customerService.delete(7L))
                .isInstanceOf(CustomerNotFoundException.class);
        verify(customerRepository, never()).deleteById(any());
    }
}
