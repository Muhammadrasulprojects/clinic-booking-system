package uz.klinika.auth;

/**
 * Parol to'g'ri, lekin email hali tasdiqlanmagan. Javob 403 va error = "EMAIL_NOT_VERIFIED":
 * frontend shunda kod kiritish sahifasini ochadi.
 */
public class EmailNotVerifiedException extends RuntimeException {

    public static final String CODE = "EMAIL_NOT_VERIFIED";

    public EmailNotVerifiedException() {
        super("Emailingiz hali tasdiqlanmagan. Pochtangizga kelgan 6 xonali kodni kiriting");
    }
}
