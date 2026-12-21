package uz.klinika;

import java.util.concurrent.ThreadLocalRandom;

/** Testlar uchun takrorlanmaydigan to'g'ri telefon raqami (16.13: bitta raqam bitta bemorda). */
public final class TestPhones {

    private TestPhones() {
    }

    public static String next() {
        ThreadLocalRandom r = ThreadLocalRandom.current();
        return String.format("+998 9%d %03d %02d %02d", r.nextInt(3) * 3 + 1, r.nextInt(200, 1000), r.nextInt(100), r.nextInt(100));
    }
}
