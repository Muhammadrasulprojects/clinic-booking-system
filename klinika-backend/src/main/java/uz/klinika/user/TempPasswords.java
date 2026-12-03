package uz.klinika.user;

import java.security.SecureRandom;

/** Admin beradigan vaqtinchalik parol: telefonda aytish oson (o/0, l/1 kabi adashadigan belgilar yo'q). */
final class TempPasswords {

    private static final String LETTERS = "abcdefghjkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final SecureRandom RANDOM = new SecureRandom();

    private TempPasswords() {
    }

    /** Masalan: Bx-k7m4-p9t2 (harf va raqam bor, parol talablariga mos). */
    static String generate() {
        StringBuilder sb = new StringBuilder("Bx");
        for (int group = 0; group < 2; group++) {
            sb.append('-');
            for (int i = 0; i < 4; i++) {
                String from = i % 2 == 0 ? LETTERS : DIGITS;
                sb.append(from.charAt(RANDOM.nextInt(from.length())));
            }
        }
        return sb.toString();
    }
}
