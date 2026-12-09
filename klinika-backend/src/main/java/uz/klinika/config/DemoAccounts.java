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
    public static final String DOCTOR = "shifokor@baxamed.uz";
    public static final String RECEPTIONIST = "registrator@baxamed.uz";
    public static final String LABORANT = "laborant@baxamed.uz";
    public static final String CASHIER = "kassir@baxamed.uz";
    public static final String WAREHOUSE = "omborchi@baxamed.uz";

    /** Rol -> demo akkaunt (tugmalar shu tartibda). */
    public static final Map<Role, String> BY_ROLE = new LinkedHashMap<>();
    /** Rol -> demo akkaunt nomi (ism va familiya o'rnida). */
    public static final Map<Role, String> NAMES = new LinkedHashMap<>();

    static {
        BY_ROLE.put(Role.PATIENT, PATIENT);
        BY_ROLE.put(Role.DOCTOR, DOCTOR);
        BY_ROLE.put(Role.RECEPTIONIST, RECEPTIONIST);
        BY_ROLE.put(Role.LABORANT, LABORANT);
        BY_ROLE.put(Role.CASHIER, CASHIER);
        BY_ROLE.put(Role.WAREHOUSE, WAREHOUSE);
        NAMES.put(Role.PATIENT, "Demo Bemor");
        NAMES.put(Role.DOCTOR, "Demo Shifokor");
        NAMES.put(Role.RECEPTIONIST, "Demo Registrator");
        NAMES.put(Role.LABORANT, "Demo Laborant");
        NAMES.put(Role.CASHIER, "Demo Kassir");
        NAMES.put(Role.WAREHOUSE, "Demo Omborchi");
    }
}
