package com.fullcycle.admin.catalogo.infrastructure.configuration;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnWebApplication;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.annotation.web.configurers.HeadersConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimNames;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Collection;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

@Configuration
@ConditionalOnWebApplication(type = ConditionalOnWebApplication.Type.SERVLET)
@EnableWebSecurity
@EnableMethodSecurity(securedEnabled = true, jsr250Enabled = true)
public class SecurityConfig {

    public static final String ROLE_ADMIN = "CATALOGO_ADMIN";
    public static final String ROLE_CATEGORIES = "CATALOGO_CATEGORIES";
    public static final String ROLE_GENRES = "CATALOGO_GENRES";
    public static final String ROLE_CAST_MEMBERS = "CATALOGO_CAST_MEMBERS";
    public static final String ROLE_VIDEOS = "CATALOGO_VIDEOS";

    private final List<String> allowedOrigins;
    private final String clientId;

    public SecurityConfig(
            @Value("${cors.allowed-origins:http://localhost:3000}") final List<String> allowedOrigins,
            @Value("${spring.security.oauth2.resourceserver.jwt.audiences:gatoflix-admin-api}") final String clientId
    ) {
        this.allowedOrigins = allowedOrigins != null ? allowedOrigins : List.of();
        this.clientId = clientId != null && !clientId.isBlank() ? clientId : "gatoflix-admin-api";
    }

    @Bean
    public SecurityFilterChain securityFilterChain(final HttpSecurity http) throws Exception {
        // Stateless Bearer JWT REST API (no session cookies), so cookie-based CSRF is not applicable.
        // TODO(security): Enforce API rate limiting at the API Gateway / reverse proxy layer.
        return http
                .csrf(AbstractHttpConfigurer::disable)
                .cors(cors -> cors.configurationSource(corsConfigurationSource()))
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .headers(headers -> headers
                        .frameOptions(HeadersConfigurer.FrameOptionsConfig::deny)
                )
                .authorizeHttpRequests(authorize -> authorize
                        .requestMatchers(
                                "/actuator/health",
                                "/actuator/health/**",
                                "/actuator/info",
                                "/swagger-ui.html",
                                "/swagger-ui/**",
                                "/v3/api-docs/**"
                        ).permitAll()
                        .requestMatchers("/categories/**").hasAnyRole(ROLE_ADMIN, ROLE_CATEGORIES)
                        .requestMatchers("/genres/**").hasAnyRole(ROLE_ADMIN, ROLE_GENRES)
                        .requestMatchers("/cast_members/**").hasAnyRole(ROLE_ADMIN, ROLE_CAST_MEMBERS)
                        .requestMatchers("/videos/**").hasAnyRole(ROLE_ADMIN, ROLE_VIDEOS)
                        .anyRequest().hasRole(ROLE_ADMIN)
                )
                .oauth2ResourceServer(oauth2 -> oauth2
                        .jwt(jwt -> jwt.jwtAuthenticationConverter(new KeycloakJwtConverter(this.clientId)))
                )
                .build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        final var config = new CorsConfiguration();
        config.setAllowedOrigins(this.allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept"));
        config.setAllowCredentials(false);
        config.setMaxAge(3600L);

        final var source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    static class KeycloakJwtConverter implements Converter<Jwt, AbstractAuthenticationToken> {

        private final KeycloakAuthoritiesConverter authoritiesConverter;

        KeycloakJwtConverter() {
            this("gatoflix-admin-api");
        }

        KeycloakJwtConverter(final String clientId) {
            this.authoritiesConverter = new KeycloakAuthoritiesConverter(clientId);
        }

        @Override
        public AbstractAuthenticationToken convert(final Jwt jwt) {
            return new JwtAuthenticationToken(jwt, extractAuthorities(jwt), extractPrincipal(jwt));
        }

        private String extractPrincipal(final Jwt jwt) {
            final var preferredUsername = jwt.getClaimAsString("preferred_username");
            return preferredUsername != null && !preferredUsername.isBlank()
                    ? preferredUsername
                    : jwt.getClaimAsString(JwtClaimNames.SUB);
        }

        private Collection<? extends GrantedAuthority> extractAuthorities(final Jwt jwt) {
            return this.authoritiesConverter.convert(jwt);
        }
    }

    static class KeycloakAuthoritiesConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

        private static final String REALM_ACCESS = "realm_access";
        private static final String RESOURCE_ACCESS = "resource_access";
        private static final String ROLES = "roles";
        private static final String ROLE_PREFIX = "ROLE_";

        private final String clientId;

        KeycloakAuthoritiesConverter() {
            this("gatoflix-admin-api");
        }

        KeycloakAuthoritiesConverter(final String clientId) {
            this.clientId = Objects.requireNonNull(clientId);
        }

        @Override
        public Collection<GrantedAuthority> convert(final Jwt jwt) {
            final var realmRoles = extractRealmRoles(jwt);
            final var resourceRoles = extractResourceRoles(jwt);

            return Stream.concat(realmRoles, resourceRoles)
                    .filter(Objects::nonNull)
                    .filter(role -> !role.isBlank())
                    .map(role -> ROLE_PREFIX + role.toUpperCase())
                    .distinct()
                    .map(SimpleGrantedAuthority::new)
                    .collect(Collectors.toSet());
        }

        @SuppressWarnings("unchecked")
        private Stream<String> extractRealmRoles(final Jwt jwt) {
            return Optional.ofNullable(jwt.getClaimAsMap(REALM_ACCESS))
                    .map(map -> map.get(ROLES))
                    .filter(Collection.class::isInstance)
                    .map(roles -> ((Collection<Object>) roles).stream().map(String::valueOf))
                    .orElseGet(Stream::empty);
        }

        @SuppressWarnings("unchecked")
        private Stream<String> extractResourceRoles(final Jwt jwt) {
            return Optional.ofNullable(jwt.getClaimAsMap(RESOURCE_ACCESS))
                    .map(resources -> resources.get(this.clientId))
                    .filter(Map.class::isInstance)
                    .map(clientMap -> ((Map<String, Object>) clientMap).get(ROLES))
                    .filter(Collection.class::isInstance)
                    .map(roles -> ((Collection<Object>) roles).stream().map(String::valueOf))
                    .orElseGet(Stream::empty);
        }
    }
}
