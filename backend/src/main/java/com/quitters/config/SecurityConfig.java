package com.quitters.config;

import com.quitters.auth.JwtFilter;
import com.quitters.auth.JwtService;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

/**
 * Who may call what.
 * Public: /auth/** (register, login) and /ws (WebSocket handshake,
 * the JWT is checked in the STOMP CONNECT frame).
 * Everything else needs "Authorization: Bearer <token>".
 */
@Configuration
public class SecurityConfig {

    @Bean
    SecurityFilterChain securityFilterChain(HttpSecurity http, JwtService jwtService)
            throws Exception {
        http
                // uses the CorsConfigurationSource bean from CorsConfig
                .cors(Customizer.withDefaults())
                // no cookies, so no CSRF risk; the token is sent by our own JS
                .csrf(AbstractHttpConfigurer::disable)
                .formLogin(AbstractHttpConfigurer::disable)
                .httpBasic(AbstractHttpConfigurer::disable)
                .logout(AbstractHttpConfigurer::disable)
                // no server sessions: every request carries its own JWT
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/auth/**", "/ws", "/ws/**", "/error").permitAll()
                        .anyRequest().authenticated())
                .addFilterBefore(new JwtFilter(jwtService),
                        UsernamePasswordAuthenticationFilter.class)
                // same {error, message} JSON as ErrorHandler
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) ->
                                writeError(res, HttpStatus.UNAUTHORIZED,
                                        "UNAUTHORIZED", "Login required"))
                        .accessDeniedHandler((req, res, ex) ->
                                writeError(res, HttpStatus.FORBIDDEN,
                                        "FORBIDDEN", "Access denied")));
        return http.build();
    }

    // bcrypt with a random salt per password (the salt is stored inside the hash)
    @Bean
    PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    private static void writeError(HttpServletResponse res, HttpStatus status,
            String code, String message) throws IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.getWriter().write("{\"error\":\"" + code + "\",\"message\":\"" + message + "\"}");
    }
}
