package com.Miproyecto.ZFlow.shared.config;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.config.annotation.authentication.configuration.AuthenticationConfiguration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.Arrays;
import java.util.List;

/**
 * Wires JWT-based authentication into the Spring Security filter chain.
 *
 * <ul>
 *   <li>CSRF disabled (REST API, no browser sessions).</li>
 *   <li>Session policy STATELESS (JWT-only).</li>
 *   <li>CORS from {@code zflow.cors.*} properties.</li>
 *   <li>{@code POST /api/v1/auth/register|login|refresh} are public; everything
 *       else under {@code /api/v1/**} requires a valid JWT.</li>
 *   <li>Unauthenticated requests get a JSON {@code ErrorResponse} 401
 *       (via {@link JsonAuthenticationEntryPoint}). Authenticated but
 *       unauthorized requests get a JSON 403
 *       (via {@link JsonAccessDeniedHandler}).</li>
 * </ul>
 *
 * <p>Replaces the skeleton {@code permitAll} config from Paso 2.
 */
@Configuration
@EnableMethodSecurity   // enables @PreAuthorize / @PostAuthorize on controllers
@RequiredArgsConstructor
@Slf4j
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtAuthenticationFilter;
    private final JsonAuthenticationEntryPoint authenticationEntryPoint;
    private final JsonAccessDeniedHandler accessDeniedHandler;

    @Value("${zflow.cors.allowed-origins}")
    private String allowedOrigins;

    @Value("${zflow.cors.allowed-methods}")
    private String allowedMethods;

    @Value("${zflow.cors.allowed-headers}")
    private String allowedHeaders;

    @Value("${zflow.cors.allow-credentials}")
    private boolean allowCredentials;

    @Value("${zflow.cors.max-age}")
    private long maxAge;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(AbstractHttpConfigurer::disable)
            .formLogin(AbstractHttpConfigurer::disable)
            .httpBasic(AbstractHttpConfigurer::disable)
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .exceptionHandling(eh -> eh
                .authenticationEntryPoint(authenticationEntryPoint)
                .accessDeniedHandler(accessDeniedHandler)
            )
            .authorizeHttpRequests(auth -> auth
                .requestMatchers(HttpMethod.POST,
                    "/api/v1/auth/register",
                    "/api/v1/auth/login",
                    "/api/v1/auth/refresh"
                ).permitAll()
                // /auth/me and any other /api/v1/** endpoint requires auth
                .requestMatchers("/api/v1/**").authenticated()
                // Springdoc + actuator are open (they were open in dev before)
                .requestMatchers(
                    "/v3/api-docs/**",
                    "/swagger-ui/**",
                    "/swagger-ui.html",
                    "/actuator/health",
                    "/actuator/health/**",
                    "/actuator/info",
                    "/actuator/metrics/**"
                ).permitAll()
                .anyRequest().permitAll()  // open outside /api/v1 (defensive default)
            )
            .addFilterBefore(jwtAuthenticationFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration cfg = new CorsConfiguration();
        cfg.setAllowedOrigins(Arrays.asList(allowedOrigins.split("\\s*,\\s*")));
        cfg.setAllowedMethods(Arrays.asList(allowedMethods.split("\\s*,\\s*")));
        cfg.setAllowedHeaders(Arrays.asList(allowedHeaders.split("\\s*,\\s*")));
        cfg.setAllowCredentials(allowCredentials);
        cfg.setMaxAge(maxAge);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cfg);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public AuthenticationManager authenticationManager(AuthenticationConfiguration cfg) throws Exception {
        return cfg.getAuthenticationManager();
    }

    /** Exposed for tests / health checks that want to inspect the CORS list. */
    public List<String> getAllowedOriginsList() {
        return Arrays.asList(allowedOrigins.split("\\s*,\\s*"));
    }
}
