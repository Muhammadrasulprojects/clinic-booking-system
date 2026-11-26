package uz.klinika.session;

import uz.klinika.common.ConflictException;

/** Ikki tab bir vaqtda seansni yangiladi: 409, brauzer bir zumdan keyin yangi cookie bilan qayta urinadi. */
public class SessionRetryException extends ConflictException {

    public SessionRetryException() {
        super("Seans yangilanmoqda, qayta urinib ko'ring");
    }
}
