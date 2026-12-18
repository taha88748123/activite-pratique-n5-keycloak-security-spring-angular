package ma.enset.inventoryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Microservice inventory-service (port 8082).
 *
 * <p>Expose une API REST CRUD {@code /api/products} protegee par OAuth2
 * (JWT Keycloak). Les donnees sont stockees dans une base H2 en memoire.</p>
 */
@SpringBootApplication
public class InventoryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(InventoryServiceApplication.class, args);
    }
}
