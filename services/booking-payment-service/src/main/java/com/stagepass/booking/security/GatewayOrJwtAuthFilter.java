package com.stagepass.booking.security;

import com.stagepass.common.domain.UserRole;
import com.stagepass.common.security.JwtTokenProvider;
import com.stagepass.common.security.SecurityHeaders;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.util.StringUtils;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

public class GatewayOrJwtAuthFilter extends OncePerRequestFilter {

    public record AuthenticatedPrincipal(Long userId, String email) {
    }

    private final JwtTokenProvider jwtTokenProvider;

    public GatewayOrJwtAuthFilter(JwtTokenProvider jwtTokenProvider) {
        this.jwtTokenProvider = jwtTokenProvider;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain) throws ServletException, IOException {
        String userIdHeader = request.getHeader(SecurityHeaders.USER_ID);
        String emailHeader = request.getHeader(SecurityHeaders.USER_EMAIL);
        String roleHeader = request.getHeader(SecurityHeaders.USER_ROLE);

        if (StringUtils.hasText(userIdHeader) && StringUtils.hasText(roleHeader)) {
            setAuth(Long.parseLong(userIdHeader), emailHeader != null ? emailHeader : "unknown@stagepass.dev",
                    UserRole.valueOf(roleHeader));
        } else {
            String authHeader = request.getHeader(HttpHeaders.AUTHORIZATION);
            if (authHeader != null && authHeader.startsWith("Bearer ")) {
                try {
                    JwtTokenProvider.ParsedUser parsed = jwtTokenProvider.parseAndValidate(authHeader.substring(7));
                    setAuth(parsed.userId(), parsed.email(), parsed.role());
                } catch (Exception ex) {
                    SecurityContextHolder.clearContext();
                }
            }
        }
        filterChain.doFilter(request, response);
    }

    private void setAuth(Long userId, String email, UserRole role) {
        var auth = new UsernamePasswordAuthenticationToken(
                new AuthenticatedPrincipal(userId, email),
                null,
                List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))
        );
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}
