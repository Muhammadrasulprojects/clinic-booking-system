package uz.klinika.user;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Xodimning rolidan tashqari nozik ruxsatlari. Admin har bir xodim uchun ularni yoqib-o'chiradi
 * (masalan, "kassir hisobotni ko'rmasin" yoki "registrator to'lovni qaytara olmasin").
 *
 * Har bir ruxsat qaysi rollarga berilishi mumkinligi va standart holati shu yerda belgilanadi.
 * Admin har doim hamma narsaga ruxsatga ega: uni cheklab bo'lmaydi (tizim boshqaruvsiz qolmasin).
 * Bemorlarda ruxsat yo'q. Spring Security'da ruxsat "PERM_" + nom ko'rinishidagi authority bo'ladi.
 */
public enum Permission {

    /** Qabulga yozish, bekor qilish, "keldi" belgilash, yangi bemor qo'shish, tahlil faylini yuklash. */
    APPOINTMENTS(Set.of(Role.RECEPTIONIST), Set.of(Role.RECEPTIONIST)),
    /** Kassa: hisob ochish, to'lov qabul qilish, smena, kunlik kassa hisoboti. */
    CASH(Set.of(Role.RECEPTIONIST, Role.CASHIER), Set.of(Role.RECEPTIONIST, Role.CASHIER)),
    /** To'lovni va paketni qaytarish (pul qaytadi, shuning uchun alohida). */
    REFUNDS(Set.of(Role.RECEPTIONIST, Role.CASHIER), Set.of(Role.RECEPTIONIST, Role.CASHIER)),
    /** Mijozlar bilan ishlash (CRM): qo'ng'iroqlar, xabarlar. */
    CRM(Set.of(Role.RECEPTIONIST), Set.of(Role.RECEPTIONIST)),
    /** Ombor: registrator va omborchi uchun to'liq boshqaruv, shifokor uchun dori berish. */
    STOCK(Set.of(Role.RECEPTIONIST, Role.DOCTOR, Role.WAREHOUSE), Set.of(Role.RECEPTIONIST, Role.DOCTOR, Role.WAREHOUSE)),
    /** Rahbar hisoboti, statistika va moliyaviy hisobotlarni ko'rish (ish haqisiz). Standart: faqat admin. */
    REPORTS(Set.of(Role.RECEPTIONIST, Role.DOCTOR, Role.LABORANT, Role.CASHIER, Role.WAREHOUSE), Set.of());

    private final Set<Role> applicable;
    private final Set<Role> byDefault;

    Permission(Set<Role> applicable, Set<Role> byDefault) {
        this.applicable = applicable;
        this.byDefault = byDefault;
    }

    public boolean appliesTo(Role role) {
        return applicable.contains(role);
    }

    public boolean defaultFor(Role role) {
        return byDefault.contains(role);
    }

    public String authority() {
        return "PERM_" + name();
    }

    /** Shu rolga berilishi mumkin bo'lgan ruxsatlar (admin sahifasida ko'rsatish uchun). */
    public static List<Permission> applicableTo(Role role) {
        return Arrays.stream(values()).filter(p -> p.appliesTo(role)).toList();
    }

    public static Set<Permission> defaults(Role role) {
        return Arrays.stream(values()).filter(p -> p.defaultFor(role))
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(Permission.class)));
    }

    /**
     * Haqiqiy ruxsatlar: admin uchun hammasi; boshqalar uchun saqlangan ro'yxat (yo'q bo'lsa standart),
     * rolga tegishli bo'lmaganlari tashlab yuboriladi.
     */
    public static Set<Permission> effective(Role role, String stored) {
        if (role == Role.ADMIN) return EnumSet.allOf(Permission.class);
        Set<Permission> chosen = stored == null ? defaults(role) : parse(stored);
        chosen.removeIf(p -> !p.appliesTo(role));
        return chosen;
    }

    public static Set<Permission> parse(String stored) {
        Set<Permission> out = EnumSet.noneOf(Permission.class);
        if (stored == null || stored.isBlank()) return out;
        for (String part : stored.split(",")) {
            String name = part.trim().toUpperCase(Locale.ROOT);
            Arrays.stream(values()).filter(p -> p.name().equals(name)).findFirst().ifPresent(out::add);
        }
        return out;
    }

    public static String format(Set<Permission> permissions) {
        return permissions.stream().sorted().map(Enum::name).collect(Collectors.joining(","));
    }
}
