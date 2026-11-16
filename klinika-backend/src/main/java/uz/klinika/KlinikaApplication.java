package uz.klinika;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.autoconfigure.security.servlet.UserDetailsServiceAutoConfiguration;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

// Standart "user / generated password" foydalanuvchisi kerak emas: autentifikatsiyani o'zimiz JWT bilan qilamiz
@SpringBootApplication(exclude = UserDetailsServiceAutoConfiguration.class)
@ConfigurationPropertiesScan
@EnableAsync        // xatlar fonda yuboriladi, foydalanuvchi kutib qolmaydi
@EnableScheduling   // eslatma xatlari uchun davriy vazifa
public class KlinikaApplication {

    public static void main(String[] args) {
        SpringApplication.run(KlinikaApplication.class, args);
    }
}
