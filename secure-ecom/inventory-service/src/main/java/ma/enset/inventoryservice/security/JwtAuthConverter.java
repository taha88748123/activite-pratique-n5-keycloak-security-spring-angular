package ma.enset.inventoryservice.security;

import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Convertisseur JWT -> Authentication pour les jetons emis par Keycloak.
 *
 * <p>Keycloak place les roles de realm dans le claim
 * {@code realm_access.roles} (ex. {@code ["USER", "ADMIN", "default-roles-enset-realm"]}).
 * Spring Security attend des autorites prefixees par {@code ROLE_} pour que
 * {@code hasRole("ADMIN")} / {@code hasAnyRole("USER", "ADMIN")} fonctionnent :
 * chaque role est donc transforme en {@code ROLE_<role>} (sans doubler le prefixe
 * si le role commence deja par {@code ROLE_}).</p>
 *
 * <p>Le nom du principal est le claim {@code preferred_username} (a defaut {@code sub}).</p>
 */
@Component
public class JwtAuthConverter implements Converter<Jwt, AbstractAuthenticationToken> {

    private static final String REALM_ACCESS_CLAIM = "realm_access";
    private static final String ROLES_CLAIM = "roles";
    private static final String ROLE_PREFIX = "ROLE_";
    private static final String PRINCIPAL_CLAIM = "preferred_username";

    /** Convertit les scopes OAuth2 ({@code scope} / {@code scp}) en autorites SCOPE_xxx. */
    private final JwtGrantedAuthoritiesConverter defaultAuthoritiesConverter = new JwtGrantedAuthoritiesConverter();

    @Override
    public AbstractAuthenticationToken convert(Jwt jwt) {
        Collection<GrantedAuthority> authorities = new LinkedHashSet<>();
        authorities.addAll(defaultAuthoritiesConverter.convert(jwt));
        authorities.addAll(extractRealmRoles(jwt));
        String principalName = extractPrincipalName(jwt);
        return new JwtAuthenticationToken(jwt, authorities, principalName);
    }

    /**
     * Extrait les roles de realm du JWT et les convertit en autorites ROLE_xxx.
     */
    private Collection<GrantedAuthority> extractRealmRoles(Jwt jwt) {
        Map<String, Object> realmAccess = jwt.getClaimAsMap(REALM_ACCESS_CLAIM);
        if (realmAccess == null) {
            return Set.of();
        }
        Object rolesClaim = realmAccess.get(ROLES_CLAIM);
        if (!(rolesClaim instanceof Collection<?> roles)) {
            return Set.of();
        }
        return roles.stream()
                .filter(String.class::isInstance)
                .map(String.class::cast)
                .map(this::toGrantedAuthority)
                .collect(Collectors.toSet());
    }

    /**
     * Ajoute le prefixe ROLE_ si necessaire (evite ROLE_ROLE_ADMIN).
     */
    private GrantedAuthority toGrantedAuthority(String role) {
        String authority = role.startsWith(ROLE_PREFIX) ? role : ROLE_PREFIX + role;
        return new SimpleGrantedAuthority(authority);
    }

    /**
     * Nom du principal : claim preferred_username, sinon subject.
     */
    private String extractPrincipalName(Jwt jwt) {
        String username = jwt.getClaimAsString(PRINCIPAL_CLAIM);
        if (username != null && !username.isBlank()) {
            return username;
        }
        return jwt.getSubject();
    }
}
