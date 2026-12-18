package uz.klinika.system;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.common.FieldException;
import uz.klinika.common.I18n;
import uz.klinika.notification.MailSettingsService;
import uz.klinika.security.CurrentUser;

/**
 * Admin → Tizim → Email (16.9): SMTP sozlamasini saytning o'zida ko'rish, sinash va saqlash.
 * .env faylini tahrirlash va konteynerni qayta ishga tushirish shart emas; saqlangan sozlama darhol ishlaydi.
 */
@RestController
@RequiredArgsConstructor
public class MailSettingsController {

    private final MailSettingsService mail;
    private final AuditService auditService;

    public record MailSettingsRequest(
            boolean enabled,
            @Size(max = 200) @Pattern(regexp = "[^\\r\\n]*") String host,
            @Min(1) @Max(65535) Integer port,
            MailSettingsService.Security security,
            @Size(max = 200) @Pattern(regexp = "[^\\r\\n]*") String username,
            @Size(max = 200) @Pattern(regexp = "[^\\r\\n]*") String password,
            @Size(max = 100) @Pattern(regexp = "[^\\r\\n\"<>]*", message = "Nomda qo'shtirnoq va < > belgilari bo'lmasin") String fromName,
            @Size(max = 200) @Email(message = "Email noto'g'ri") String fromAddress
    ) {
        MailSettingsService.Input input() {
            return new MailSettingsService.Input(enabled, host, port, security, username, password, fromName, fromAddress);
        }
    }

    /** to bo'sh bo'lsa, sinov xati adminning o'ziga boradi. */
    public record MailTestRequest(@Valid @NotNull MailSettingsRequest settings,
                                  @Size(max = 200) @Email(message = "Email noto'g'ri") String to) {
    }

    @GetMapping("/api/admin/system/mail")
    public MailSettingsService.View get() {
        return mail.view();
    }

    @PutMapping("/api/admin/system/mail")
    public MailSettingsService.View save(@Valid @RequestBody MailSettingsRequest req, @AuthenticationPrincipal CurrentUser me) {
        if (req.enabled() && (req.host() == null || req.host().isBlank())) {
            throw new FieldException("host", "Pochta serveri (host) kiritilmagan");
        }
        mail.save(req.input(), me.id());
        auditService.log(AuditAction.MAIL_SETTINGS_CHANGED, null, null,
                (req.enabled() ? "yoqildi: " : "o'chirildi: ") + (req.host() == null ? "" : req.host().strip()));
        return mail.view();
    }

    @PostMapping("/api/admin/system/mail/test")
    public MailSettingsService.TestResult test(@Valid @RequestBody MailTestRequest req, @AuthenticationPrincipal CurrentUser me,
                                               HttpServletRequest http) {
        String to = req.to() == null || req.to().isBlank() ? me.email() : req.to().strip();
        String lang = I18n.fromHeader(http);
        MailSettingsService.TestResult r = mail.test(req.settings().input(), to,
                I18n.pick(lang, "BaxaMed: sinov xati", "BaxaMed: тестовое письмо", "BaxaMed: test email"),
                I18n.pick(lang,
                        "Bu BaxaMed saytidan sinov xati. Uni olgan bo'lsangiz, email sozlamasi to'g'ri: ro'yxatdan o'tish kodlari va parolni tiklash havolalari shu manzildan yuboriladi.",
                        "Это тестовое письмо с сайта BaxaMed. Если вы его получили, почта настроена верно: коды регистрации и ссылки для восстановления пароля будут приходить с этого адреса.",
                        "This is a test email from the BaxaMed website. If you received it, email is set up correctly: sign-up codes and password reset links will be sent from this address."));
        return new MailSettingsService.TestResult(r.ok(), r.to(), I18n.tr(r.message(), lang), r.detail());
    }

    /** Admin panelidagi sozlamani o'chiradi: .env (docker-compose) dagi qiymatlar yana ishlaydi. */
    @DeleteMapping("/api/admin/system/mail")
    public MailSettingsService.View reset() {
        mail.resetToEnv();
        auditService.log(AuditAction.MAIL_SETTINGS_CHANGED, null, null, ".env sozlamasiga qaytarildi");
        return mail.view();
    }
}
