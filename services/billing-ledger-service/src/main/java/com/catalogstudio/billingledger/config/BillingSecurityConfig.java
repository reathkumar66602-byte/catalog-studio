package com.catalogstudio.billingledger.config;

import com.catalogstudio.security.JsonAuthEntryPoint;
import com.catalogstudio.security.JwtProperties;
import com.catalogstudio.security.SharedJwtService;
import com.catalogstudio.security.StatelessJwtAuthFilter;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

@Configuration
@EnableMethodSecurity
public class BillingSecurityConfig {

    @Bean
    public JwtProperties jwtProperties(
            @Value("${catalogstudio.jwt.secret}") String secret) {
        return new JwtProperties(secret, 15, 30);
    }

    @Bean
    public SharedJwtService sharedJwtService(JwtProperties jwtProperties) {
        return new SharedJwtService(jwtProperties);
    }

    @Bean
    public StatelessJwtAuthFilter statelessJwtAuthFilter(SharedJwtService sharedJwtService) {
        return new StatelessJwtAuthFilter(sharedJwtService);
    }

    @Bean
    public JsonAuthEntryPoint jsonAuthEntryPoint(ObjectMapper objectMapper) {
        return new JsonAuthEntryPoint(objectMapper);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(
            HttpSecurity http,
            StatelessJwtAuthFilter jwtAuthFilter,
            JsonAuthEntryPoint jsonAuthEntryPoint) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(ex -> ex.authenticationEntryPoint(jsonAuthEntryPoint))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/info").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(jwtAuthFilter, UsernamePasswordAuthenticationFilter.class);
        return http.build();
    }
}
