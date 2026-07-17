package com.smart.attendance.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.Collections;

@Component
public class JwtFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;

    public JwtFilter(JwtUtils jwtUtils) {
        this.jwtUtils = jwtUtils;
    }

    /**
     * Skip JWT validation for WebSocket upgrade requests.
     * Browsers cannot send Authorization headers on native WebSocket connections,
     * so running this filter on /ws would always result in an unauthenticated request.
     */
    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return request.getRequestURI().startsWith("/ws");
    }

    @Override
    protected void doFilterInternal(
            @NonNull HttpServletRequest request,
            @NonNull HttpServletResponse response,
            @NonNull FilterChain filterChain) throws ServletException, IOException {

        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

System.out.println("===== JWT FILTER =====");
System.out.println("Header: " + header);

if (header != null && header.startsWith("Bearer ")) {

    String token = header.substring(7);
    System.out.println("Token: " + token);

    boolean valid = jwtUtils.validateToken(token);
    System.out.println("Token Valid: " + valid);

    if (valid) {

        String username = jwtUtils.extractUsername(token);
        System.out.println("Username: " + username);

        var auth = new UsernamePasswordAuthenticationToken(
                username,
                null,
                Collections.emptyList()
        );

        auth.setDetails(
                new WebAuthenticationDetailsSource().buildDetails(request)
        );

        SecurityContextHolder.getContext().setAuthentication(auth);

        System.out.println("Authentication Set Successfully");
    }
}
        filterChain.doFilter(request, response);
    }
}