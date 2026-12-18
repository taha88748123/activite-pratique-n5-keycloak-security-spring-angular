package ma.enset.gatewayservice;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Tests d'integration legers de la passerelle :
 * verification des regles d'acces (endpoints publics vs proteges) sans Keycloak ni Eureka.
 *
 * <p>Le decodeur JWT est cree avec une URI JWK factice mais n'est jamais appele
 * puisqu'aucun jeton n'est presente dans ces tests.</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.enabled=false",
                "spring.cloud.discovery.enabled=false",
                "spring.cloud.gateway.discovery.locator.enabled=false",
                "spring.security.oauth2.resourceserver.jwt.jwk-set-uri=http://localhost:9999/realms/enset-realm/protocol/openid-connect/certs"
        }
)
class GatewaySecurityTests {

    @LocalServerPort
    private int port;

    private WebTestClient webTestClient;

    @BeforeEach
    void setUp() {
        this.webTestClient = WebTestClient.bindToServer()
                .baseUrl("http://localhost:" + port)
                .build();
    }

    @Test
    void actuatorHealthEstPublic() {
        webTestClient.get().uri("/actuator/health")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void apiCustomersSansJetonRenvoie401() {
        webTestClient.get().uri("/api/customers")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void apiProductsSansJetonRenvoie401() {
        webTestClient.get().uri("/api/products")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void apiCustomersAvecJetonInvalideRenvoie401() {
        webTestClient.get().uri("/api/customers")
                .header("Authorization", "Bearer jeton.invalide.xxx")
                .exchange()
                .expectStatus().isUnauthorized();
    }

    @Test
    void documentationOpenApiEstPublique() {
        webTestClient.get().uri("/v3/api-docs")
                .exchange()
                .expectStatus().isOk();
    }

    @Test
    void prefixeAuthEstPublic() {
        // /auth/** est permitAll : aucune route n'existe -> 404 (et non 401)
        webTestClient.get().uri("/auth/ping")
                .exchange()
                .expectStatus().isNotFound();
    }
}
