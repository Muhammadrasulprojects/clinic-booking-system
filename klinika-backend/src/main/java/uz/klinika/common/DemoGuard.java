package uz.klinika.common;

import uz.klinika.user.User;

/** Demo akkauntga hamma kiradi: kirishni buzadigan yoki boshqalarga xalaqit beradigan amallar taqiqlanadi. */
public final class DemoGuard {

    private DemoGuard() {
    }

    public static void deny(User user) {
        if (user != null && user.isDemo()) {
            throw new ForbiddenException("Demo akkauntda bu amal o'chirilgan. O'zingizning akkauntingiz bilan sinab ko'ring");
        }
    }
}
