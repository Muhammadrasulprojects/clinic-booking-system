package uz.klinika.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import uz.klinika.user.UserRepository;

import java.io.IOException;
import java.util.List;

/**
 * Har bir so'rovda "Authorization: Bearer ..." sarlavhasini tekshiradi.
 * Token yaroqli VA foydalanuvchi hali faol bo'lsa, uni SecurityContext'ga joylaydi.
 * Faollik har safar bazadan tekshiriladi: admin foydalanuvchini bloklasa,
 * token muddati tugashini kutmasdan kirish darhol to'xtaydi.
 */
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(PREFIX)) {
            try {
                CurrentUser user = jwtService.parse(header.substring(PREFIX.length()));
                boolean enabled = userRepository.findEnabledById(user.id()).orElse(false);
                if (enabled) {
                    var auth = new UsernamePasswordAuthenticationToken(
                            user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role().name())));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                }
            } catch (JwtException | IllegalArgumentException e) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
