package in.tekmaan.nagrik.config;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.List;

/**
 * Lightweight admin authentication filter.
 * Production deployments should validate signed JWTs with admin role claims.
 * In dev mode or when X-Admin-Key matches NAGRIK_ADMIN_API_KEY, grants ROLE_ADMIN.
 */
@Component
public class AdminAuthFilter extends OncePerRequestFilter {

    private final NagrikProperties properties;

    public AdminAuthFilter(NagrikProperties properties) {
        this.properties = properties;
    }

    @Override
    protected void doFilterInternal(
            HttpServletRequest request,
            HttpServletResponse response,
            FilterChain filterChain
    ) throws ServletException, IOException {
        String configuredKey = properties.admin() != null ? properties.admin().apiKey() : null;
        String providedKey = request.getHeader("X-Admin-Key");

        if (configuredKey != null && !configuredKey.isBlank() && providedKey != null) {
            boolean matches = MessageDigest.isEqual(
                    configuredKey.getBytes(StandardCharsets.UTF_8),
                    providedKey.getBytes(StandardCharsets.UTF_8)
            );
            if (matches) {
                var auth = new UsernamePasswordAuthenticationToken(
                        "nagrik-admin",
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
                );
                SecurityContextHolder.getContext().setAuthentication(auth);
            }
        } else if (properties.admin() != null
                && properties.admin().devEnabled()
                && "dev-admin".equals(request.getHeader("X-Dev-Role"))) {
            var auth = new UsernamePasswordAuthenticationToken(
                    "dev-admin",
                    null,
                    List.of(new SimpleGrantedAuthority("ROLE_ADMIN"))
            );
            SecurityContextHolder.getContext().setAuthentication(auth);
        }

        filterChain.doFilter(request, response);
    }
}
