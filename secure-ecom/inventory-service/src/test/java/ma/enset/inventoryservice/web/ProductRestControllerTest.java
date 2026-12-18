package ma.enset.inventoryservice.web;

import com.fasterxml.jackson.databind.ObjectMapper;
import ma.enset.inventoryservice.entities.Product;
import ma.enset.inventoryservice.exceptions.ProductNotFoundException;
import ma.enset.inventoryservice.security.JwtAuthConverter;
import ma.enset.inventoryservice.security.SecurityConfig;
import ma.enset.inventoryservice.services.ProductService;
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

import java.math.BigDecimal;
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
@WebMvcTest(controllers = ProductRestController.class)
@Import({SecurityConfig.class, JwtAuthConverter.class})
class ProductRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private ProductService productService;

    /** Le decodeur JWT est mocke : les tests utilisent le post-processeur jwt() de spring-security-test. */
    @MockitoBean
    private JwtDecoder jwtDecoder;

    private Product product(Long id, String name, String price, int quantity) {
        return Product.builder().id(id).name(name).price(new BigDecimal(price)).quantity(quantity).build();
    }

    // ------------------------------------------------------------------
    // Lecture : GET /api/products/** -> USER ou ADMIN
    // ------------------------------------------------------------------

    @Test
    void getProductsSansJetonRenvoie401() throws Exception {
        mockMvc.perform(get("/api/products"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getProductsAvecJetonInvalideRenvoie401() throws Exception {
        // Le decodeur (mocke) rejette le jeton : le filtre Bearer doit repondre 401.
        given(jwtDecoder.decode("faux.jeton.invalide"))
                .willThrow(new BadJwtException("Jeton invalide"));

        mockMvc.perform(get("/api/products").header("Authorization", "Bearer faux.jeton.invalide"))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void getProductsAvecRoleUserRenvoie200() throws Exception {
        given(productService.findAll()).willReturn(List.of(
                product(1L, "Ordinateur portable HP ProBook", "8500.00", 12),
                product(2L, "Souris sans fil Logitech", "180.50", 60)));

        mockMvc.perform(get("/api/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].name").value("Ordinateur portable HP ProBook"))
                .andExpect(jsonPath("$[0].price").value(8500.00))
                .andExpect(jsonPath("$[1].quantity").value(60));
    }

    @Test
    void getProductsAvecRoleAdminRenvoie200() throws Exception {
        given(productService.findAll()).willReturn(List.of(product(1L, "Ecran Dell", "2300.00", 8)));

        mockMvc.perform(get("/api/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(1));
    }

    @Test
    void getProductsAvecRoleClientRenvoie403() throws Exception {
        mockMvc.perform(get("/api/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_CLIENT"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void getProductByIdRenvoieLeProduit() throws Exception {
        given(productService.findById(1L)).willReturn(product(1L, "Clavier mecanique", "950.00", 25));

        mockMvc.perform(get("/api/products/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.name").value("Clavier mecanique"))
                .andExpect(jsonPath("$.quantity").value(25));
    }

    @Test
    void getProductInconnuRenvoie404() throws Exception {
        given(productService.findById(999L)).willThrow(new ProductNotFoundException(999L));

        mockMvc.perform(get("/api/products/999")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.status").value(404))
                .andExpect(jsonPath("$.message").value("Produit introuvable avec l'id 999"));
    }

    // ------------------------------------------------------------------
    // Ecriture : POST / PUT / DELETE -> ADMIN uniquement
    // ------------------------------------------------------------------

    @Test
    void postProductAvecRoleUserRenvoie403() throws Exception {
        Product body = product(null, "Nouveau Produit", "100.00", 5);

        mockMvc.perform(post("/api/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());
    }

    @Test
    void postProductSansJetonRenvoie401() throws Exception {
        Product body = product(null, "Nouveau Produit", "100.00", 5);

        mockMvc.perform(post("/api/products")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isUnauthorized());
    }

    @Test
    void postProductAvecRoleAdminRenvoie201() throws Exception {
        Product body = product(null, "Nouveau Produit", "100.00", 5);
        given(productService.save(any(Product.class)))
                .willReturn(product(10L, "Nouveau Produit", "100.00", 5));

        mockMvc.perform(post("/api/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isCreated())
                .andExpect(header().string("Location", "/api/products/10"))
                .andExpect(jsonPath("$.id").value(10))
                .andExpect(jsonPath("$.name").value("Nouveau Produit"));
    }

    @Test
    void postProductInvalideRenvoie400() throws Exception {
        Product body = Product.builder().name("").price(null).quantity(-5).build();

        mockMvc.perform(post("/api/products")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.fieldErrors.name").exists())
                .andExpect(jsonPath("$.fieldErrors.price").exists())
                .andExpect(jsonPath("$.fieldErrors.quantity").exists());
    }

    @Test
    void putProductAvecRoleUserRenvoie403() throws Exception {
        Product body = product(null, "Nom Modifie", "120.00", 3);

        mockMvc.perform(put("/api/products/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isForbidden());
    }

    @Test
    void putProductAvecRoleAdminRenvoie200() throws Exception {
        Product body = product(null, "Nom Modifie", "120.00", 3);
        given(productService.update(eq(1L), any(Product.class)))
                .willReturn(product(1L, "Nom Modifie", "120.00", 3));

        mockMvc.perform(put("/api/products/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN")))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(body)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Nom Modifie"))
                .andExpect(jsonPath("$.price").value(120.00))
                .andExpect(jsonPath("$.quantity").value(3));
    }

    @Test
    void deleteProductAvecRoleUserRenvoie403() throws Exception {
        mockMvc.perform(delete("/api/products/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isForbidden());
    }

    @Test
    void deleteProductAvecRoleAdminRenvoie204() throws Exception {
        mockMvc.perform(delete("/api/products/1")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNoContent());

        verify(productService).delete(1L);
    }

    @Test
    void deleteProductInconnuRenvoie404() throws Exception {
        willThrow(new ProductNotFoundException(42L)).given(productService).delete(42L);

        mockMvc.perform(delete("/api/products/42")
                        .with(jwt().authorities(new SimpleGrantedAuthority("ROLE_ADMIN"))))
                .andExpect(status().isNotFound());
    }

    // ------------------------------------------------------------------
    // Endpoint de diagnostic /api/products/me
    // ------------------------------------------------------------------

    @Test
    void meRenvoieLIdentiteEtLesRoles() throws Exception {
        mockMvc.perform(get("/api/products/me")
                        .with(jwt()
                                .jwt(jwt -> jwt.subject("admin").claim("preferred_username", "admin"))
                                .authorities(new SimpleGrantedAuthority("ROLE_ADMIN"),
                                        new SimpleGrantedAuthority("ROLE_USER"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.authenticated").value(true))
                .andExpect(jsonPath("$.authorities.length()").value(2));
    }
}
