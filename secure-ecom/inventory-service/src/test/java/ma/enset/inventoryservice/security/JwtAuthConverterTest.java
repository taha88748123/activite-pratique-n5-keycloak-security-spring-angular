package ma.enset.inventoryservice.security;

import org.junit.jupiter.api.Test;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Tests unitaires du convertisseur JWT -> Authentication (aucun serveur Keycloak requis).
 */
class JwtAuthConverterTest {

    private final JwtAuthConverter converter = new JwtAuthConverter();

    private Jwt.Builder jwtBuilder() {
        Instant now = Instant.now();
        return Jwt.withTokenValue("jeton-test")
                .header("alg", "RS256")
                .issuedAt(now)
                .expiresAt(now.plusSeconds(300));
    }

    private List<String> authorities(AbstractAuthenticationToken token) {
        return token.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .toList();
    }

    @Test
    void convertitUnRoleDeRealmEnAutoriteRolePrefixee() {
        Jwt jwt = jwtBuilder()
                .subject("22222222-2222-4222-8222-222222222222")
                .claim("preferred_username", "user")
                .claim("realm_access", Map.of("roles", List.of("USER")))
                .claim("scope", "openid profile email")
                .build();

        AbstractAuthenticationToken token = converter.convert(jwt);

        assertThat(token).isInstanceOf(JwtAuthenticationToken.class);
        assertThat(token.getName()).isEqualTo("user");
        assertThat(token.isAuthenticated()).isTrue();
        assertThat(authorities(token))
                .contains("ROLE_USER", "SCOPE_openid", "SCOPE_profile", "SCOPE_email")
                .doesNotContain("USER");
    }

    @Test
    void convertitPlusieursRolesDontAdmin() {
        Jwt jwt = jwtBuilder()
                .subject("11111111-1111-4111-8111-111111111111")
                .claim("preferred_username", "admin")
                .claim("realm_access", Map.of("roles", List.of("ADMIN", "USER", "offline_access")))
                .build();

        AbstractAuthenticationToken token = converter.convert(jwt);

        assertThat(token.getName()).isEqualTo("admin");
        assertThat(authorities(token))
                .contains("ROLE_ADMIN", "ROLE_USER", "ROLE_offline_access");
    }

    @Test
    void neDoublePasLePrefixeRoleDejaPresent() {
        Jwt jwt = jwtBuilder()
                .subject("sub-1")
                .claim("preferred_username", "admin")
                .claim("realm_access", Map.of("roles", List.of("ROLE_ADMIN", "USER")))
                .build();

        AbstractAuthenticationToken token = converter.convert(jwt);

        assertThat(authorities(token))
                .contains("ROLE_ADMIN", "ROLE_USER")
                .doesNotContain("ROLE_ROLE_ADMIN", "ROLE_ROLE_USER");
    }

    @Test
    void utiliseLeSubjectCommePrincipalSiPreferredUsernameAbsent() {
        Jwt jwt = jwtBuilder()
                .subject("service-account-enset-client")
                .claim("realm_access", Map.of("roles", List.of("CLIENT")))
                .build();

        AbstractAuthenticationToken token = converter.convert(jwt);

        assertThat(token.getName()).isEqualTo("service-account-enset-client");
        assertThat(authorities(token)).contains("ROLE_CLIENT");
    }

    @Test
    void tokenSansRealmAccessNeProduitAucunRole() {
        Jwt jwt = jwtBuilder()
                .subject("sub-sans-roles")
                .claim("preferred_username", "invite")
                .build();

        AbstractAuthenticationToken token = converter.convert(jwt);

        assertThat(token.getName()).isEqualTo("invite");
        assertThat(authorities(token)).noneMatch(authority -> authority.startsWith("ROLE_"));
    }

    @Test
    void ignoreLesValeursNonTextuellesDansLesRoles() {
        Jwt jwt = jwtBuilder()
                .subject("sub-2")
                .claim("preferred_username", "admin")
                .claim("realm_access", Map.of("roles", List.of("ADMIN", 42, true)))
                .build();

        AbstractAuthenticationToken token = converter.convert(jwt);

        assertThat(authorities(token)).containsExactly("ROLE_ADMIN");
    }
}
