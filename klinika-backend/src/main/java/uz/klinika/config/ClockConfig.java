package uz.klinika.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * "Hozir" vaqtini bitta joydan olamiz:
 * 1) server qaysi zonada turmasin, vaqt klinika zonasida hisoblanadi;
 * 2) testlarda vaqtni bemalol almashtirish mumkin.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(AppProperties props) {
        return Clock.system(ZoneId.of(props.zone()));
    }
}
