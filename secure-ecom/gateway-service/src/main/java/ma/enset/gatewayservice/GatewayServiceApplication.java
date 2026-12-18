package ma.enset.gatewayservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

/**
 * Passerelle API reactive (Spring Cloud Gateway) exposee sur le port 8080.
 *
 * <p>Roles :</p>
 * <ul>
 *   <li>point d'entree unique du frontend Angular ({@code http://localhost:8080/api/...}) ;</li>
 *   <li>serveur de ressources OAuth2 : chaque requete (hors endpoints publics) doit
 *       porter un JWT valide emis par Keycloak (signature verifiee via le JWK Set) ;</li>
 *   <li>routage vers les microservices declares dans Eureka :
 *       {@code /api/customers/** -> lb://customer-service},
 *       {@code /api/products/** -> lb://inventory-service}.</li>
 * </ul>
 *
 * <p>Le header {@code Authorization} est relaye automatiquement aux microservices
 * en aval, qui revalident eux-memes le JWT (defense en profondeur).</p>
 */
@SpringBootApplication
public class GatewayServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(GatewayServiceApplication.class, args);
    }
}
