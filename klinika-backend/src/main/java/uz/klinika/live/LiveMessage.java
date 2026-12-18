package uz.klinika.live;

import uz.klinika.user.Role;

import java.util.Map;
import java.util.Set;

/**
 * Jonli xabar: "nima o'zgardi" (topic) va kimga yuborish (rollar va/yoki aniq foydalanuvchilar).
 * Ichida ma'lumotning o'zi yo'q, faqat identifikatorlar: brauzer kerakli ro'yxatni odatdagi API orqali qayta oladi.
 * Shu sababli xabar huquqi bo'lmagan odamga ketib qolsa ham, u hech narsa ko'rmaydi.
 */
public record LiveMessage(String topic, Set<Role> roles, Set<Long> userIds, Map<String, Object> data) {

    public static final String APPOINTMENTS = "appointments";
    public static final String BILLING = "billing";
    public static final String LAB = "lab";
    public static final String STOCK = "stock";
    public static final String REQUESTS = "requests";
    public static final String CHAT = "chat";
    /** 16.12: akkaunt ruxsatlari yoki holati o'zgardi — brauzer /api/me ni qayta oladi va menyuni yangilaydi. */
    public static final String ACCOUNT = "account";

    /** Faqat bitta foydalanuvchiga: uning akkaunti o'zgardi. */
    public static LiveMessage account(Long userId) {
        return new LiveMessage(ACCOUNT, java.util.Set.of(), java.util.Set.of(userId), java.util.Map.of("userId", userId));
    }

    public boolean isFor(Long userId, Role role) {
        return roles.contains(role) || userIds.contains(userId);
    }

    /** Bir tranzaksiya ichida bir xil xabar bir marta yuborilsin. */
    String key() {
        return topic + "|" + roles + "|" + userIds + "|" + data;
    }
}
