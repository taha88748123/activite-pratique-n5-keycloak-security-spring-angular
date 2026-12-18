package ma.enset.gatewayservice.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;

import java.util.List;

/**
 * Configuration de securite reactive de la passerelle.
 *
 * <p>La passerelle se comporte comme un <b>resource server OAuth2</b> : elle verifie
 * la signature et la validite (expiration) du JWT presente dans le header
 * {@code Authorization: Bearer ...} en recuperant les cles publiques de Keycloak
 * sur le JWK Set ({@code /realms/enset-realm/protocol/openid-connect/certs}).</p>
 *
 * <p>Regles :</p>
 * <ul>
 *   <li>{@code /actuator/health}, {@code /actuator/info} et {@code /auth/**} : acces public ;</li>
 *   <li>documentation OpenAPI ({@code /v3/api-docs/**}, {@code /swagger-ui/**}) : acces public ;</li>
 *   <li>toute autre requete (dont {@code /api/**}) : authentification obligatoire.</li>
 * </ul>
 *
 * <p>Les autorisations fines par role (USER / ADMIN) sont appliquees dans les
 * microservices customer-service et inventory-service.</p>
 */
@Configuration
@EnableWebFluxSecurity
public class SecurityConfig {

    /**
     * Chaine de filtres de securite reactive.
     */
    @Bean
    public SecurityWebFilterChain securityWebFilterChain(ServerHttpSecurity http,
                                                         CorsConfigurationSource corsConfigurationSource) {
        return http
                // API stateless : pas de session, pas de CSRF, pas de formulaire de login
                .csrf(ServerHttpSecurity.CsrfSpec::disable)
                .httpBasic(ServerHttpSecurity.HttpBasicSpec::disable)
                .formLogin(ServerHttpSecurity.FormLoginSpec::disable)
                .logout(ServerHttpSecurity.LogoutSpec::disable)
                // CORS pour le frontend Angular (http://localhost:4200)
                .cors(cors -> cors.configurationSource(corsConfigurationSource))
                .authorizeExchange(exchanges -> exchanges
                        // Requetes preflight CORS
                        .pathMatchers(HttpMethod.OPTIONS, "/**").permitAll()
                        // Endpoints publics
                        .pathMatchers("/actuator/health", "/actuator/info").permitAll()
                        .pathMatchers("/auth/**").permitAll()
                        // Documentation OpenAPI / Swagger UI
                        .pathMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html", "/webjars/**").permitAll()
                        // Tout le reste necessite un JWT valide
                        .anyExchange().authenticated())
                // Validation du JWT via le decodeur reactive (JWK Set Keycloak)
                .oauth2ResourceServer(oauth2 -> oauth2.jwt(Customizer.withDefaults()))
                .build();
    }

    /**
     * Decodeur JWT reactif base sur le JWK Set de Keycloak.
     * L'URI est surchargeable par la variable d'environnement {@code JWK_SET_URI}
     * (utile dans Docker ou Keycloak est joignable via http://keycloak:8080).
     */
    @Bean
    public ReactiveJwtDecoder reactiveJwtDecoder(
            @Value("${spring.security.oauth2.resourceserver.jwt.jwk-set-uri}") String jwkSetUri) {
        return NimbusReactiveJwtDecoder.withJwkSetUri(jwkSetUri).build();
    }

    /**
     * Configuration CORS reactive appliquee a toutes les routes de la passerelle.
     */
    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration configuration = new CorsConfiguration();
        configuration.setAllowedOriginPatterns(List.of("http://localhost:4200"));
        configuration.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "PATCH", "OPTIONS"));
        configuration.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept", "Origin", "X-Requested-With"));
        configuration.setExposedHeaders(List.of("WWW-Authenticate", "Location"));
        configuration.setAllowCredentials(true);
        configuration.setMaxAge(3600L);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", configuration);
        return source;
    }
}
