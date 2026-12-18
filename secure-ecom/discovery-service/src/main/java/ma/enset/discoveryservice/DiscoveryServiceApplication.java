package ma.enset.discoveryservice;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

/**
 * Point d'entree du serveur d'annuaire Eureka.
 *
 * <p>Le serveur ecoute sur le port 8761 et permet aux microservices
 * (gateway-service, customer-service, inventory-service) de s'enregistrer
 * et de se decouvrir mutuellement par leur nom logique.</p>
 */
@SpringBootApplication
@EnableEurekaServer
public class DiscoveryServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(DiscoveryServiceApplication.class, args);
    }
}
