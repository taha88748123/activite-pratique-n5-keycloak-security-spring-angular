package ma.enset.discoveryservice;

import org.junit.jupiter.api.Test;
import org.springframework.boot.test.context.SpringBootTest;

/**
 * Test de chargement du contexte Spring du serveur Eureka.
 *
 * <p>Aucune dependance externe n'est requise : le serveur Eureka est
 * autonome et ne s'enregistre pas aupres de lui-meme.</p>
 */
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "eureka.client.register-with-eureka=false",
                "eureka.client.fetch-registry=false",
                "eureka.server.wait-time-in-ms-when-sync-empty=0"
        }
)
class DiscoveryServiceApplicationTests {

    @Test
    void contextLoads() {
        // Le seul fait que le contexte demarre prouve que la configuration Eureka est valide.
    }
}
