package com.fullcycle.admin.catalogo;

import com.fullcycle.admin.catalogo.infrastructure.configuration.SecurityConfig;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors;
import org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.JwtRequestPostProcessor;

public final class ApiTest {

    private ApiTest() {
    }

    public static JwtRequestPostProcessor admin() {
        return jwtWithRole(SecurityConfig.ROLE_ADMIN);
    }

    public static JwtRequestPostProcessor categories() {
        return jwtWithRole(SecurityConfig.ROLE_CATEGORIES);
    }

    public static JwtRequestPostProcessor genres() {
        return jwtWithRole(SecurityConfig.ROLE_GENRES);
    }

    public static JwtRequestPostProcessor castMembers() {
        return jwtWithRole(SecurityConfig.ROLE_CAST_MEMBERS);
    }

    public static JwtRequestPostProcessor videos() {
        return jwtWithRole(SecurityConfig.ROLE_VIDEOS);
    }

    private static JwtRequestPostProcessor jwtWithRole(final String role) {
        return SecurityMockMvcRequestPostProcessors.jwt()
                .authorities(new SimpleGrantedAuthority("ROLE_" + role));
    }
}
