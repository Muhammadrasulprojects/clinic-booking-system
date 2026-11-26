package uz.klinika.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;

/**
 * Ishga tushishda xavfli standart sozlamalarni tekshiradi. Lokal ishlab chiqishda faqat ogohlantiradi,
 * APP_ENV=production bo'lsa esa ilovani to'xtatadi: repozitoriyda ochiq turgan JWT kaliti yoki admin paroli bilan
 * haqiqiy klinika serveri ishlamasligi kerak.
 */
@Slf4j
@Component
public class StartupSafetyCheck {

    static final String DEV_JWT_SECRET = "fpy6zjpI2Dcdt6Dsi+RIvhHc4ulBqUjqh0ZwZlT53CCxVjMoV0tr34Inm8M+dcJh";
    static final String DEV_ADMIN_PASSWORD = "Admin12345";

    private final String env;
    private final String jwtSecret;
    private final String adminPassword;
    private final boolean swagger;
    private final String dbPassword;

    public StartupSafetyCheck(@Value("${app.env:dev}") String env,
                              @Value("${app.jwt.secret}") String jwtSecret,
                              @Value("${app.init.admin-password}") String adminPassword,
                              @Value("${springdoc.swagger-ui.enabled:true}") boolean swagger,
                              @Value("${spring.datasource.password:}") String dbPassword) {
        this.env = env;
        this.jwtSecret = jwtSecret;
        this.adminPassword = adminPassword;
        this.swagger = swagger;
        this.dbPassword = dbPassword;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void check() {
        List<String> problems = problems();
        if (problems.isEmpty()) return;
        if ("production".equalsIgnoreCase(env)) {
            throw new IllegalStateException("Production uchun xavfsiz bo'lmagan sozlamalar: " + String.join("; ", problems));
        }
        problems.forEach(p -> log.warn("XAVFSIZLIK (lokal muhitda ruxsat etiladi): {}", p));
    }

    List<String> problems() {
        List<String> out = new ArrayList<>();
        if (DEV_JWT_SECRET.equals(jwtSecret)) out.add("JWT_SECRET standart qiymatda");
        if (jwtSecret.length() < 32) out.add("JWT_SECRET juda qisqa (kamida 32 belgi)");
        if (DEV_ADMIN_PASSWORD.equals(adminPassword)) out.add("ADMIN_PASSWORD standart qiymatda");
        if ("klinika".equals(dbPassword)) out.add("DB_PASSWORD standart qiymatda");
        if (swagger && "production".equalsIgnoreCase(env)) out.add("Swagger ochiq (SWAGGER_ENABLED=false qiling)");
        return out;
    }
}
