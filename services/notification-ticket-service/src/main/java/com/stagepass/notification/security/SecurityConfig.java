package com.stagepass.notification.security;

import com.stagepass.common.domain.UserRole;
import com.stagepass.common.security.JwtTokenProvider;
import com.stagepass.common.security.SecurityHeaders;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

@Configuration
public class SecurityConfig {

    @Bean
    public JwtTokenProvider jwtTokenProvider(@Value("${stagepass.jwt.secret}") String secret) {
        return new JwtTokenProvider(secret, 900);
    }

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http, JwtTokenProvider jwtTokenProvider) throws Exception {
        OncePerRequestFilter authFilter = new OncePerRequestFilter() {
            @Override
            protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
                    throws ServletException, IOException {
                String uid = req.getHeader(SecurityHeaders.USER_ID);
                String role = req.getHeader(SecurityHeaders.USER_ROLE);
                if (StringUtils.hasText(uid) && StringUtils.hasText(role)) {
                    setAuth(Long.parseLong(uid), UserRole.valueOf(role));
                } else {
                    String header = req.getHeader(HttpHeaders.AUTHORIZATION);
                    if (header != null && header.startsWith("Bearer ")) {
                        try {
                            JwtTokenProvider.ParsedUser parsed = jwtTokenProvider.parseAndValidate(header.substring(7));
                            setAuth(parsed.userId(), parsed.role());
                        } catch (Exception ex) {
                            SecurityContextHolder.clearContext();
                        }
                    }
                }
                chain.doFilter(req, res);
            }

            private void setAuth(Long userId, UserRole role) {
                SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                        userId, null, List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))));
            }
        };

        return http
                .csrf(AbstractHttpConfigurer::disable)
                .sessionManagement(sm -> sm.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health/**", "/actuator/prometheus",
                                "/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .anyRequest().authenticated()
                )
                .addFilterBefore(authFilter, UsernamePasswordAuthenticationFilter.class)
                .build();
    }
}
