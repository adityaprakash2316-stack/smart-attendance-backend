package com.smart.attendance.security;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.util.List;

@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtFilter jwtFilter) throws Exception {
        http
            .cors(cors -> cors.configurationSource(corsConfigurationSource()))
            .csrf(csrf -> csrf.disable())
            .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
            .authorizeHttpRequests(auth -> auth

                // ── WebSocket endpoints ────────────────────────────────────
                .requestMatchers("/ws/**").permitAll()
                .requestMatchers("/ws/verification").permitAll()

                // ── Verification REST endpoints ────────────────────────────
                .requestMatchers("/api/verification/**").permitAll()

                // ── Auth endpoints ─────────────────────────────────────────
                .requestMatchers("/api/auth/**").permitAll()

                // ── Admin (login + register) ───────────────────────────────
                .requestMatchers("/admin/**").permitAll()

                // ── Teacher auth ───────────────────────────────────────────
                .requestMatchers("/teachers/login").permitAll()
                .requestMatchers("/teachers/register").permitAll()

                // ── Student auth ───────────────────────────────────────────
                .requestMatchers("/students/login").permitAll()
                .requestMatchers("/students/register").permitAll()

                // ── Everything else requires JWT ───────────────────────────
                .anyRequest().authenticated()
            )
            .headers(h -> h.frameOptions(fo -> fo.sameOrigin()))
            .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();

        // ── Origins ────────────────────────────────────────────────────────
        // Lock down to specific origins in production
        config.setAllowedOriginPatterns(List.of("*"));

        // ── Methods ────────────────────────────────────────────────────────
        config.setAllowedMethods(List.of(
            "GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"
        ));

        // ── Headers ────────────────────────────────────────────────────────
        config.setAllowedHeaders(List.of(
            "Authorization",
            "Content-Type",
            "X-Requested-With",
            "ngrok-skip-browser-warning",   // ngrok tunnel support
            // WebSocket handshake headers
            "Upgrade",
            "Connection",
            "Sec-WebSocket-Key",
            "Sec-WebSocket-Version",
            "Sec-WebSocket-Extensions"
        ));

        config.setAllowCredentials(false);

        config.setExposedHeaders(List.of(
            "Authorization",
            "Content-Disposition"
        ));

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }
}