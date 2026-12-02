package io.github.agilesoftware5.systemacademy.identity.infrastructure.security;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import io.github.agilesoftware5.systemacademy.identity.domain.model.valueobjects.AuthenticatedToken;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.RevokedTokenRepository;
import io.github.agilesoftware5.systemacademy.identity.domain.repositories.UserRepository;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/** Lee el Bearer token, valida la firma y puebla el SecurityContext con userId + ROLE_&lt;rol&gt;. */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final String BEARER_PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final RevokedTokenRepository revokedTokenRepository;
    private final UserRepository userRepository;

    public JwtAuthenticationFilter(JwtService jwtService, RevokedTokenRepository revokedTokenRepository, UserRepository userRepository) {
        this.jwtService = jwtService;
        this.revokedTokenRepository = revokedTokenRepository;
        this.userRepository = userRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain filterChain)
            throws ServletException, IOException {
        String header = request.getHeader("Authorization");
        if (header != null && header.startsWith(BEARER_PREFIX)) {
            try {
                var claims = jwtService.parse(header.substring(BEARER_PREFIX.length()));
                if (JwtService.isMfaChallenge(claims)) {
                    throw new IllegalStateException("un desafío de segundo factor no es una sesión");
                }
                String tokenId = claims.getId();
                if (tokenId != null && revokedTokenRepository.isRevoked(tokenId)) {
                    // sesión cerrada: la firma sigue siendo válida pero el token ya no se acepta.
                    throw new IllegalStateException("token revocado");
                }
                String userId = claims.getSubject();
                var session = userRepository.findSessionState(java.util.UUID.fromString(userId));
                if (session.isEmpty() || !session.get().accepts(claims.getIssuedAt().toInstant())) {
                    throw new IllegalStateException("cuenta suspendida, inexistente o con la contraseña cambiada después de iniciar sesión");
                }
                String role = claims.get("role", String.class);
                var authorities = List.of(new SimpleGrantedAuthority("ROLE_" + role));
                var authentication = new UsernamePasswordAuthenticationToken(userId, null, authorities);
                authentication.setDetails(new AuthenticatedToken(tokenId, claims.getExpiration().toInstant()));
                SecurityContextHolder.getContext().setAuthentication(authentication);
            } catch (Exception ex) {
                // token inválido/expirado: seguimos sin autenticar, Security responde 401 más abajo.
                SecurityContextHolder.clearContext();
            }
        }
        filterChain.doFilter(request, response);
    }
}
