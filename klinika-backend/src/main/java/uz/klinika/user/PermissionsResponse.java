package uz.klinika.user;

import java.util.List;
import java.util.Set;

/**
 * Admin sahifasi uchun: xodimga berilishi mumkin bo'lgan ruxsatlar, hozirgi holati va standart qiymati.
 * custom = true: admin standartdan farqli belgilagan.
 */
public record PermissionsResponse(Long userId, Role role, boolean custom, List<Item> items) {

    public record Item(Permission permission, boolean enabled, boolean byDefault) {
    }

    static PermissionsResponse of(User u) {
        Set<Permission> effective = Permission.effective(u.getRole(), u.getPermissions());
        List<Item> items = Permission.applicableTo(u.getRole()).stream()
                .map(p -> new Item(p, effective.contains(p), p.defaultFor(u.getRole())))
                .toList();
        return new PermissionsResponse(u.getId(), u.getRole(), u.getPermissions() != null, items);
    }
}
