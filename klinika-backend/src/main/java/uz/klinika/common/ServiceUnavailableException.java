package uz.klinika.common;

/** Tashqi xizmat (masalan, pochta serveri) hozir ishlamayapti: foydalanuvchi xatosi emas, javob 503. */
public class ServiceUnavailableException extends RuntimeException {

    public ServiceUnavailableException(String message) {
        super(message);
    }
}
