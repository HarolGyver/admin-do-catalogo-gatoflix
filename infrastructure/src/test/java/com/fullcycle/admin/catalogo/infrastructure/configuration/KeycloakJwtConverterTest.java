package com.fullcycle.admin.catalogo.infrastructure.configuration;

import com.fullcycle.admin.catalogo.domain.UnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

class KeycloakJwtConverterTest extends UnitTest {

    private final SecurityConfig.KeycloakJwtConverter converter = new SecurityConfig.KeycloakJwtConverter();

    @Test
    void givenJwtWithRealmAndResourceRoles_whenConvert_shouldExtractAllNormalizedAuthorities() {
        final var jwt = Jwt.withTokenValue("mock-token")
                .header("alg", "RS256")
                .subject("user-123")
                .claim("preferred_username", "haroldo")
                .claim("realm_access", Map.of("roles", List.of("catalogo_admin", "catalogo_categories")))
                .claim("resource_access", Map.of(
                        "gatoflix-admin", Map.of("roles", List.of("catalogo_videos")),
                        "other-client", Map.of("roles", List.of("catalogo_genres", "catalogo_admin"))
                ))
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        final var auth = this.converter.convert(jwt);

        Assertions.assertNotNull(auth);
        Assertions.assertEquals("haroldo", auth.getName());

        final var authorities = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority)
                .collect(Collectors.toSet());

        Assertions.assertEquals(
                Set.of(
                        "ROLE_CATALOGO_ADMIN",
                        "ROLE_CATALOGO_CATEGORIES",
                        "ROLE_CATALOGO_GENRES",
                        "ROLE_CATALOGO_VIDEOS"
                ),
                authorities
        );
    }

    @Test
    void givenJwtWithoutRolesOrPreferredUsername_whenConvert_shouldFallbackToSubAndEmptyAuthorities() {
        final var jwt = Jwt.withTokenValue("mock-token")
                .header("alg", "RS256")
                .subject("sub-999")
                .issuedAt(Instant.now())
                .expiresAt(Instant.now().plusSeconds(300))
                .build();

        final var auth = this.converter.convert(jwt);

        Assertions.assertNotNull(auth);
        Assertions.assertEquals("sub-999", auth.getName());
        Assertions.assertTrue(auth.getAuthorities().isEmpty());
    }
}
