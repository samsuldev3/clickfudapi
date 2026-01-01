package com.clickfud.fudadmin.config;

import com.clickfud.fudadmin.security.FirebaseAuthFilter;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@RequiredArgsConstructor
@EnableMethodSecurity
public class SecurityConfig {

    private final FirebaseAuthFilter firebaseAuthFilter;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        http
                // -------------------------
                // CORS + CSRF
                // -------------------------
                .cors(cors -> {})
                .csrf(csrf -> csrf.disable())

                // -------------------------
                // STATELESS API
                // -------------------------
                .sessionManagement(sm ->
                        sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS)
                )

                // -------------------------
                // AUTHORIZATION RULES
                // -------------------------
                .authorizeHttpRequests(auth -> auth

                        // 🔓 WEBHOOKS (Razorpay calls, no Firebase token)
                        .requestMatchers("/api/webhooks/**").permitAll()

                        // 🔓 HEALTH / MONITORING
                        .requestMatchers("/actuator/**").permitAll()

                        // 🔐 ANDROID PAYMENT FLOW (Firebase token REQUIRED)
                        .requestMatchers(
                                "/api/payments/create",
                                "/api/payments/verify-and-place"
                        ).authenticated()

                        // 🔐 ADMIN APIs (JWT / Firebase / future role-based)
                        .requestMatchers("/api/admin/**").authenticated()

                        // ⬇️ EVERYTHING ELSE
                        .anyRequest().authenticated()
                )

                // -------------------------
                // FIREBASE TOKEN FILTER
                // -------------------------
                .addFilterBefore(
                        firebaseAuthFilter,
                        UsernamePasswordAuthenticationFilter.class
                );

        return http.build();
    }


}
