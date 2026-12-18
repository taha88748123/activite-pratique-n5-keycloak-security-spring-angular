package ma.enset.customerservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Microservice customer-service (port 8081).
 *
 * <p>Expose une API REST CRUD {@code /api/customers} protegee par OAuth2
 * (JWT Keycloak). Les donnees sont stockees dans une base H2 en memoire
 * (reinitialisee a chaque demarrage).</p>
 */
@SpringBootApplication
public class CustomerServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(CustomerServiceApplication.class, args);
    }
}
