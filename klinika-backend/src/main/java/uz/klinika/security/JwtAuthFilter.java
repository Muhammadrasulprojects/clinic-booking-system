package uz.klinika.security;

import io.jsonwebtoken.JwtException;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;
import uz.klinika.user.Permission;
import uz.klinika.common.World;
import uz.klinika.user.UserRepository;

import java.io.IOException;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Har bir so'rovda "Authorization: Bearer ..." sarlavhasini tekshiradi.
 * Token yaroqli bo'lsa, foydalanuvchining joriy holati bazadan olinadi (bitta kichik so'rov):
 * - akkaunt bloklangan bo'lsa, kirish darhol to'xtaydi;
 * - rol va ruxsatlar bazadagi qiymatdan olinadi: admin ruxsatni olib qo'ysa, token muddatini kutish shart emas;
 * - "barcha qurilmalardan chiqish" yoki parol almashgandan oldin berilgan tokenlar rad etiladi.
 */
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String PREFIX = "Bearer ";

    private final JwtService jwtService;
    private final UserRepository userRepository;
    private final ZoneId zone;

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (header != null && header.startsWith(PREFIX)) {
            try {
                JwtService.Access access = jwtService.parseAccess(header.substring(PREFIX.length()));
                CurrentUser token = access.user();
                userRepository.findAuthState(token.id())
                        .filter(AuthState::enabled)
                        .filter(state -> state.tokensValidAfter() == null
                                // iat soniyagacha yaxlitlanadi, shuning uchun taqqoslash ham soniyada
                                || !access.issuedAt().isBefore(state.tokensValidAfter().atZone(zone).toInstant()
                                .truncatedTo(ChronoUnit.SECONDS)))
                        .ifPresent(state -> {
                            CurrentUser user = new CurrentUser(token.id(), token.email(), state.role());
                            List<GrantedAuthority> authorities = new ArrayList<>();
                            authorities.add(new SimpleGrantedAuthority("ROLE_" + state.role().name()));
                            Permission.effective(state.role(), state.permissions())
                                    .forEach(p -> authorities.add(new SimpleGrantedAuthority(p.authority())));
                            SecurityContextHolder.getContext().setAuthentication(
                                    new UsernamePasswordAuthenticationToken(user, null, authorities));
                            request.setAttribute(World.DEMO_ATTRIBUTE, state.demo());
                        });
            } catch (JwtException | IllegalArgumentException e) {
                SecurityContextHolder.clearContext();
            }
        }
        chain.doFilter(request, response);
    }
}
