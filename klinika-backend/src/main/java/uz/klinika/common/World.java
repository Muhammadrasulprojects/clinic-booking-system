package uz.klinika.common;

import lombok.RequiredArgsConstructor;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestAttributes;
import org.springframework.web.context.request.RequestContextHolder;
import uz.klinika.security.CurrentUser;
import uz.klinika.user.Role;
import uz.klinika.user.User;
import uz.klinika.user.UserRepository;

/**
 * Ikki dunyo: haqiqiy klinika va demo (namunaviy akkauntlar, "Demo sifatida kirish").
 * Qoida oddiy: demo akkaunt faqat demo ma'lumotni ko'radi va o'zgartiradi, haqiqiy foydalanuvchi esa faqat haqiqiysini.
 * Ma'lumotning dunyosi bemor (users.demo) bo'yicha aniqlanadi; demo bemor faqat demo shifokorga yoziladi.
 * Admin hisobot va jurnalda "Demo"ni tanlab demo dunyoni alohida ko'ra oladi.
 *
 * Fon vazifalari (eslatmalar va h.k.) so'rovsiz ishlaydi: ularda cheklov yo'q.
 */
@Component
@RequiredArgsConstructor
public class World {

    /** JwtAuthFilter har so'rovda yozadi (AuthState.demo), qo'shimcha so'rov kerak emas. */
    public static final String DEMO_ATTRIBUTE = World.class.getName() + ".demo";

    private final UserRepository userRepository;
    private final org.springframework.jdbc.core.JdbcTemplate jdbc;

    /** Joriy foydalanuvchi demo akkauntmi. Kirmagan foydalanuvchi va fon vazifasi: yo'q (haqiqiy dunyo). */
    public boolean demo() {
        CurrentUser user = current();
        if (user == null) return false;
        RequestAttributes attrs = RequestContextHolder.getRequestAttributes();
        if (attrs != null && attrs.getAttribute(DEMO_ATTRIBUTE, RequestAttributes.SCOPE_REQUEST) instanceof Boolean b) {
            return b;
        }
        boolean demo = userRepository.findDemoById(user.id()).orElse(false);
        if (attrs != null) attrs.setAttribute(DEMO_ATTRIBUTE, demo, RequestAttributes.SCOPE_REQUEST);
        return demo;
    }

    /**
     * Hisobot va jurnal uchun: demo foydalanuvchi har doim demo dunyoni ko'radi; haqiqiy admin "demo=true" bilan
     * demo dunyoni tanlay oladi; qolganlar haqiqiy dunyoni.
     */
    public boolean demo(Boolean requested) {
        if (demo()) return true;
        CurrentUser user = current();
        return Boolean.TRUE.equals(requested) && user != null && user.role() == Role.ADMIN;
    }

    /** So'rov foydalanuvchisi bormi (fon vazifasi emas). */
    public boolean active() {
        return current() != null;
    }

    /**
     * Obyekt (bemor, shifokor) boshqa dunyoga tegishli bo'lsa: "topilmadi". Shunday qilib demo foydalanuvchi
     * raqamni taxmin qilib haqiqiy ma'lumotga kira olmaydi (va aksincha). Fon vazifasida tekshirilmaydi.
     */
    public void check(User owner) {
        if (owner == null || !active()) return;
        if (owner.isDemo() != demo()) throw new NotFoundException("Topilmadi");
    }

    /**
     * Xodim bemor kartasiga murojaat qilganda: bemor bormi va shu dunyodami. Aks holda "Bemor topilmadi".
     * 16.4: bemorning tibbiy kartasini barcha xodimlar (shifokor, registrator, laborant, admin) ko'radi,
     * har bir ko'rish audit jurnaliga yoziladi.
     */
    public User patient(Long patientId) {
        User u = userRepository.findById(patientId)
                .filter(p -> p.getRole() == Role.PATIENT)
                .orElseThrow(() -> new NotFoundException("Bemor topilmadi"));
        if (active() && u.isDemo() != demo()) throw new NotFoundException("Bemor topilmadi");
        return u;
    }

    /** Demo dunyoda bu amal yo'q (masalan, haqiqiy ombordagi dori qoldig'ini o'zgartirish). */
    public void denyDemo(String message) {
        if (demo()) throw new ForbiddenException(message);
    }

    /**
     * Hisobot, statistika, maosh va jurnal tranzaksiyasi boshida chaqiriladi: shu tranzaksiyadagi barcha so'rovlar
     * (SQL va JPA) faqat bitta dunyo ma'lumotini ko'radi (V22 dagi world_real / world_demo ko'rinishlari).
     * Haqiqiy admin so'rovga "?demo=true" qo'shsa demo dunyo, aks holda haqiqiy; demo foydalanuvchi har doim demo.
     * Tranzaksiya tugashi bilan sozlama o'zi bekor bo'ladi. Faqat o'qish tranzaksiyasida ishlating.
     */
    public boolean enterReports() {
        if (!org.springframework.transaction.support.TransactionSynchronizationManager.isActualTransactionActive()) {
            throw new IllegalStateException("World.enterReports() faqat tranzaksiya ichida chaqiriladi");
        }
        boolean demo = demo(requestedDemo());
        jdbc.execute("SET LOCAL search_path = " + (demo ? "world_demo" : "world_real") + ", public");
        return demo;
    }

    /** So'rovdagi "demo" parametri (hisobot va jurnal sahifalaridagi Haqiqiy/Demo almashtirgich). */
    private static Boolean requestedDemo() {
        if (RequestContextHolder.getRequestAttributes() instanceof org.springframework.web.context.request.ServletRequestAttributes attrs) {
            String value = attrs.getRequest().getParameter("demo");
            return value == null ? null : Boolean.valueOf(value);
        }
        return null;
    }

    private static CurrentUser current() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof CurrentUser user ? user : null;
    }
}
