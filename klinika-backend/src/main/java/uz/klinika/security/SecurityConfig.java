package uz.klinika.security;

import jakarta.servlet.DispatcherType;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.header.writers.ReferrerPolicyHeaderWriter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;
import uz.klinika.config.AppProperties;
import uz.klinika.user.Permission;
import uz.klinika.user.UserRepository;

import java.time.ZoneId;
import java.util.List;

@Configuration
@EnableMethodSecurity
@RequiredArgsConstructor
public class SecurityConfig {

    private final JwtService jwtService;
    private final RestAuthEntryPoint restAuthEntryPoint;
    private final AppProperties props;
    private final UserRepository userRepository;
    private final StringRedisTemplate redis;

    @Value("${app.rate-limit.enabled:true}")
    private boolean rateLimitEnabled;
    @Value("${app.redis.enabled:true}")
    private boolean redisEnabled;
    @Value("${app.rate-limit.per-minute:300}")
    private int perMinute;
    @Value("${app.rate-limit.auth-per-minute:20}")
    private int authPerMinute;

    @Bean
    public SecurityFilterChain securityFilterChain(HttpSecurity http) throws Exception {
        JwtAuthFilter jwtFilter = new JwtAuthFilter(jwtService, userRepository, ZoneId.of(props.zone()));
        http
                // Standart sarlavhalar (X-Content-Type-Options, X-Frame-Options: DENY, Cache-Control) + referrer berilmaydi
                .headers(h -> h.referrerPolicy(r -> r.policy(ReferrerPolicyHeaderWriter.ReferrerPolicy.NO_REFERRER)))
                .csrf(AbstractHttpConfigurer::disable)          // Cookie emas, JWT ishlatamiz
                .cors(Customizer.withDefaults())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .exceptionHandling(e -> e
                        .authenticationEntryPoint(restAuthEntryPoint)
                        .accessDeniedHandler(restAuthEntryPoint))
                .authorizeHttpRequests(auth -> auth
                        // Jonli oqim (SSE) tugaganda Spring ichki ASYNC/ERROR dispatch qiladi: unda JWT filtri
                        // qayta ishlamaydi, ruxsat esa asl so'rovda tekshirilgan
                        .dispatcherTypeMatchers(DispatcherType.ASYNC, DispatcherType.ERROR).permitAll()
                        // Kirgan foydalanuvchi uchun: parol, seanslar (refresh cookie shu yo'lga keladi)
                        .requestMatchers("/api/auth/password", "/api/auth/sessions/**").authenticated()
                        // Ochiq manzillar
                        .requestMatchers("/api/auth/**", "/error").permitAll()
                        // Brauzer xatolari jurnali (16.6): kirmagan mehmonda ham sahifa buzilishi mumkin
                        .requestMatchers(HttpMethod.POST, "/api/errors").permitAll()
                        // Sayt tashriflari (16.12): anonim hisoblagich, mehmon ham sanaladi
                        .requestMatchers(HttpMethod.POST, "/api/visits").permitAll()
                        .requestMatchers("/swagger-ui.html", "/swagger-ui/**", "/v3/api-docs/**").permitAll()
                        .requestMatchers(HttpMethod.GET, "/api/specialties/**", "/api/doctors/**", "/api/queue/**",
                                "/api/verify/**", "/api/version", "/api/calendar/**").permitAll()

                        // Hisobotlar: admin yoki "REPORTS" ruxsati berilgan xodim (ish haqi bundan mustasno)
                        .requestMatchers("/api/admin/reports/**", "/api/admin/stats", "/api/admin/visits").hasAnyAuthority(ADMIN, perm(Permission.REPORTS))
                        .requestMatchers("/api/admin/**").hasRole("ADMIN")
                        .requestMatchers("/api/doctor/**").hasRole("DOCTOR")

                        // Registratura: rol + admin belgilagan ruxsatlar (Permission). Tartib muhim: aniqrog'i oldin.
                        .requestMatchers("/api/reception/crm/**").hasAnyAuthority(ADMIN, perm(Permission.CRM))
                        .requestMatchers(HttpMethod.POST, "/api/reception/invoices/*/refunds")
                        .hasAnyAuthority(ADMIN, perm(Permission.REFUNDS))
                        .requestMatchers("/api/reception/shifts/**", "/api/reception/cash")
                        .hasAnyAuthority(ADMIN, perm(Permission.CASH))
                        .requestMatchers(HttpMethod.POST, "/api/reception/invoices/**").hasAnyAuthority(ADMIN, perm(Permission.CASH))
                        .requestMatchers(HttpMethod.PATCH, "/api/reception/invoices/**").hasAnyAuthority(ADMIN, perm(Permission.CASH))
                        .requestMatchers(HttpMethod.DELETE, "/api/reception/invoices/**").hasAnyAuthority(ADMIN, perm(Permission.CASH))
                        .requestMatchers(HttpMethod.POST, "/api/reception/appointments/**", "/api/reception/patients",
                                "/api/reception/patients/*/family", "/api/reception/patients/*/temp-password")
                        .hasAnyAuthority(ADMIN, perm(Permission.APPOINTMENTS))
                        .requestMatchers(HttpMethod.PUT, "/api/reception/patients/*/family/*")
                        .hasAnyAuthority(ADMIN, perm(Permission.APPOINTMENTS))
                        .requestMatchers(HttpMethod.PATCH, "/api/reception/appointments/**")
                        .hasAnyAuthority(ADMIN, perm(Permission.APPOINTMENTS))
                        // Kassir (16.6) registratura ro'yxatini faqat ko'radi (kimdan pul olishni bilish uchun):
                        // yozish, bekor qilish, CRM va parol yuqoridagi ruxsatlar bilan yopiq
                        .requestMatchers("/api/reception/**").hasAnyRole("RECEPTIONIST", "CASHIER", "ADMIN")

                        .requestMatchers("/api/lab/**").hasAnyRole("LABORANT", "ADMIN")
                        // Bemor kartasi (16.4): barcha xodimlar ko'radi, har bir ochilish jurnalga yoziladi
                        .requestMatchers("/api/staff/**").hasAnyRole("DOCTOR", "RECEPTIONIST", "LABORANT", "ADMIN")
                        // Ombor: registrator va shifokor STOCK ruxsati bilan (metodlardagi @PreAuthorize qo'shimcha cheklaydi)
                        .requestMatchers("/api/stock/**").hasAnyAuthority(ADMIN, perm(Permission.STOCK))
                        .requestMatchers("/api/appointments/**").hasRole("PATIENT")
                        .anyRequest().authenticated())
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class)
                // So'rovlar chastotasi JWT tekshiruvidan oldin cheklanadi: botlar bazaga ham yetib bormaydi
                .addFilterBefore(new RateLimitFilter(redis, rateLimitEnabled, redisEnabled, perMinute, authPerMinute),
                        JwtAuthFilter.class);
        return http.build();
    }

    private static final String ADMIN = "ROLE_ADMIN";

    private static String perm(Permission p) {
        return p.authority();
    }

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder();
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource() {
        CorsConfiguration config = new CorsConfiguration();
        config.setAllowedOrigins(props.cors().allowedOrigins());
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("Authorization", "Content-Type", "Accept-Language"));
        config.setAllowCredentials(true); // refresh cookie (frontend boshqa portda ishlasa ham)
        config.setMaxAge(3600L);
        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/api/**", config);
        return source;
    }
}
