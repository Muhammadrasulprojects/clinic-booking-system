package uz.klinika.config;

import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * Qaysi backend versiyasi ishlayotganini ko'rsatadi. Frontend shu orqali "backend eski versiyada" ekanini aniqlaydi
 * (masalan, yangi kod yuklangan, lekin Docker image qayta yig'ilmagan bo'lsa).
 */
@RestController
@RequiredArgsConstructor
public class VersionController {

    /** Frontend kutadigan qiymat bilan bir xil bo'lishi kerak (src/api/version.js). */
    public static final String VERSION = "16.12";

    private final JdbcTemplate jdbc;

    @GetMapping("/api/version")
    public Map<String, Object> version() {
        Integer schema = null;
        try {
            schema = jdbc.queryForObject(
                    "SELECT max(CAST(version AS integer)) FROM flyway_schema_history WHERE success AND version IS NOT NULL",
                    Integer.class);
        } catch (RuntimeException ignored) {
            // jadval bo'lmasa ham versiya qaytaveradi
        }
        return Map.of("version", VERSION, "schema", schema == null ? 0 : schema);
    }
}
