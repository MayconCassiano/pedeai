package com.hamburgueria.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.hamburgueria.domain.Role;
import com.hamburgueria.domain.User;
import com.hamburgueria.repository.StoreMembershipRepository;
import com.hamburgueria.repository.UserRepository;
import com.hamburgueria.web.dto.ErrorResponse;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

@Component
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final StoreMembershipRepository storeMembershipRepository;
    private final ObjectMapper objectMapper;

    public JwtAuthFilter(
            JwtService jwtService,
            UserRepository userRepository,
            StoreMembershipRepository storeMembershipRepository,
            ObjectMapper objectMapper) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.storeMembershipRepository = storeMembershipRepository;
        this.objectMapper = objectMapper;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header == null || !header.startsWith("Bearer ")) {
            filterChain.doFilter(request, response);
            return;
        }
        String token = header.substring(7);
        try {
            Claims claims = jwtService.parse(token);
            String email = claims.getSubject();
            int tokenVersion = jwtService.tokenVersion(claims);
            User user = userRepository.findByEmailIgnoreCase(email).orElse(null);
            if (user == null || !user.isEnabled() || user.getTokenVersion() != tokenVersion) {
                reject(response);
                return;
            }
            Role role = user.getRole();
            if (role != Role.ADMIN && role != Role.PLATFORM_ADMIN && role != Role.STORE_ADMIN) {
                reject(response);
                return;
            }
            List<Long> storeIds = role == Role.STORE_ADMIN
                    ? storeMembershipRepository.findStoreIdsByUserId(user.getId())
                    : List.of();
            if (role == Role.STORE_ADMIN && storeIds.isEmpty()) {
                reject(response);
                return;
            }
            String authority = switch (role) {
                case ADMIN -> "ROLE_ADMIN";
                case PLATFORM_ADMIN -> "ROLE_PLATFORM_ADMIN";
                case STORE_ADMIN -> "ROLE_STORE_ADMIN";
                case USER -> null;
            };
            var auth = new UsernamePasswordAuthenticationToken(
                    user.getEmail(),
                    null,
                    List.of(new SimpleGrantedAuthority(authority)));
            auth.setDetails(new StorePrincipal(user.getId(), role, Set.copyOf(storeIds)));
            SecurityContextHolder.getContext().setAuthentication(auth);
        } catch (JwtException ignored) {
            SecurityContextHolder.clearContext();
            reject(response);
            return;
        }
        filterChain.doFilter(request, response);
    }

    private void reject(HttpServletResponse response) throws IOException {
        SecurityContextHolder.clearContext();
        response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        objectMapper.writeValue(response.getWriter(), new ErrorResponse("Não autenticado"));
    }
}
