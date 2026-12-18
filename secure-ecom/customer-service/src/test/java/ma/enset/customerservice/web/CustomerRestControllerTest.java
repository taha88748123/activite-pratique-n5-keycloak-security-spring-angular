package ma.enset.customerservice.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.customerservice.entities.Customer;
import ma.enset.customerservice.exceptions.CustomerNotFoundException;
import ma.enset.customerservice.security.JwtAuthConverter;
import ma.enset.customerservice.security.SecurityConfig;
import ma.enset.customerservice.services.CustomerService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.BDDMockito.given;
import static org.mockito.BDDMockito.willThrow;
import static org.mockito.Mockito.verify;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.jwt;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Tests de la couche web + regles de securite (SecurityConfig reelle, service et decodeur mockes).
 * Aucun Keycloak ni Eureka n'est demarre.
 */
@WebMvcTest(controllers = CustomerRestController.class)
@Import({SecurityConfig.class, JwtAuthConverter.class})
class CustomerRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private CustomerService customerService;

    /** Le decodeur JWT est mocke : les tests utilisent le post-processeur jwt() de spring-security-test. */
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private Customer customer(Long id, String name, String email) {
        return Customer.builder().id(id).name(name).email(email).build();
    }

    // ------------------------------------------------------------------
    // Lecture : GET /api/customers/** -> USER ou ADMIN
    // ------------------------------------------------------------------

    @Test
    void getCustomersSansJetonRenvoie401() throws Exception {
        mockMvc.perform(get("/api/customers"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getCustomersAvecJetonInvalideRenvoie401() throws Exception {
        // Le decodeur (mocke) rejette le jeton : le filtre Bearer doit repondre 401.
        given(jwtDecoder.decode("faux.jeton.invalide"))
                .willThrow(new BadJwtException("Jeton invalide"));

        mockMvc.perform(get("/api/customers").header("Authorization", "Bearer faux.jeton.invalide"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getCustomersAvecRoleUserRenvoie200() throws Exception {
        given(customerService.findAll()).willReturn(List.of(
                customer(1L, "Hassan El Amrani", "hassan@enset.ma"),
                customer(2L, "Salma Benali", "salma@enset.ma")));

        mockMvc.perform(get("/api/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Hassan El Amrani"))
                .andExpect(jsonPath("$[1].email").value("salma@enset.ma"));
    }

    @Test
    void getCustomersAvecRoleAdminRenvoie200() throws Exception {
        given(customerService.findAll()).willReturn(List.of(customer(1L, "Hassan", "hassan@enset.ma")));

        mockMvc.perform(get("/api/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));
    }

    @Test
    void getCustomersAvecRoleClientRenvoie403() throws Exception {
        mockMvc.perform(get("/api/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void getCustomerByIdRenvoieLeClient() throws Exception {
        given(customerService.findById(1L)).willReturn(customer(1L, "Hassan El Amrani", "hassan@enset.ma"));

        mockMvc.perform(get("/api/customers/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Hassan El Amrani"));
    }

    @Test
    void getCustomerInconnuRenvoie404() throws Exception {
        given(customerService.findById(999L)).willThrow(new CustomerNotFoundException(999L));

        mockMvc.perform(get("/api/customers/999")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Client introuvable avec l'id 999"));
    }

    // ------------------------------------------------------------------
    // Ecriture : POST / PUT / DELETE -> ADMIN uniquement
    // ------------------------------------------------------------------

    @Test
    void postCustomerAvecRoleUserRenvoie403() throws Exception {
        Customer body = customer(null, "Nouveau Client", "nouveau@enset.ma");

        mockMvc.perform(post("/api/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());
    }

    @Test
    void postCustomerSansJetonRenvoie401() throws Exception {
        Customer body = customer(null, "Nouveau Client", "nouveau@enset.ma");

        mockMvc.perform(post("/api/customers")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void postCustomerAvecRoleAdminRenvoie201() throws Exception {
        Customer body = customer(null, "Nouveau Client", "nouveau@enset.ma");
        given(customerService.save(any(Customer.class)))
                .willReturn(customer(10L, "Nouveau Client", "nouveau@enset.ma"));

        mockMvc.perform(post("/api/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/customers/10"))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.name").value("Nouveau Client"));
    }

    @Test
    void postCustomerInvalideRenvoie400() throws Exception {
        Customer body = customer(null, "", "pas-un-email");

        mockMvc.perform(post("/api/customers")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
    }

    @Test
    void putCustomerAvecRoleUserRenvoie403() throws Exception {
        Customer body = customer(null, "Nom Modifie", "modifie@enset.ma");

        mockMvc.perform(put("/api/customers/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());
    }

    @Test
    void putCustomerAvecRoleAdminRenvoie200() throws Exception {
        Customer body = customer(null, "Nom Modifie", "modifie@enset.ma");
        given(customerService.update(eq(1L), any(Customer.class)))
                .willReturn(customer(1L, "Nom Modifie", "modifie@enset.ma"));

        mockMvc.perform(put("/api/customers/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nom Modifie"))
                .andExpect(jsonPath("$.email").value("modifie@enset.ma"));
    }

    @Test
    void deleteCustomerAvecRoleUserRenvoie403() throws Exception {
        mockMvc.perform(delete("/api/customers/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteCustomerAvecRoleAdminRenvoie204() throws Exception {
        mockMvc.perform(delete("/api/customers/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNoContent());

        verify(customerService).delete(1L);
    }

    @Test
    void deleteCustomerInconnuRenvoie404() throws Exception {
        willThrow(new CustomerNotFoundException(42L)).given(customerService).delete(42L);

        mockMvc.perform(delete("/api/customers/42")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------
    // Endpoint de diagnostic /api/customers/me
    // ------------------------------------------------------------------

    @Test
    void meRenvoieLIdentiteEtLesRoles() throws Exception {
        mockMvc.perform(get("/api/customers/me")
                        .with(jwt()
                                .jwt(jwt -> jwt.subject("admin").claim("preferred_username", "admin"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"),
                                        new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.authorities.length()").value(2));
    }
}
