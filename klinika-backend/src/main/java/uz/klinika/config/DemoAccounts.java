package uz.klinika.config;

import uz.klinika.user.Role;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Namunaviy (demo) akkauntlar: "Demo sifatida kirish" tugmalari shularga kiradi.
 * Admin demo yo'q: u boshqa foydalanuvchilarni bloklashi, haqiqiy adminning sozlamalarini buzishi mumkin edi.
 */
public final class DemoAccounts {

    private DemoAccounts() {
    }

    public static final String PATIENT = "bemor@baxamed.uz";
    public static final String DOCTOR = "aziz.karimov@baxamed.uz";
    public static final String RECEPTIONIST = "registrator@baxamed.uz";
    public static final String LABORANT = "laborant@baxamed.uz";

    /** Rol -> demo akkaunt (tugmalar shu tartibda). */
    public static final Map<Role, String> BY_ROLE = new LinkedHashMap<>();

    static {
        BY_ROLE.put(Role.PATIENT, PATIENT);
        BY_ROLE.put(Role.DOCTOR, DOCTOR);
        BY_ROLE.put(Role.RECEPTIONIST, RECEPTIONIST);
        BY_ROLE.put(Role.LABORANT, LABORANT);
    }
}
