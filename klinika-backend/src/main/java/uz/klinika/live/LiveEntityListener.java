package uz.klinika.live;

import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;
import uz.klinika.appointment.Appointment;
import uz.klinika.billing.CashShift;
import uz.klinika.billing.Invoice;
import uz.klinika.billing.Payment;
import uz.klinika.changerequest.ChangeRequest;
import uz.klinika.lab.LabResult;
import uz.klinika.labvalue.LabValue;
import uz.klinika.orders.ClinicalOrder;
import uz.klinika.stock.StockBatch;
import uz.klinika.stock.StockItem;
import uz.klinika.stock.StockMovement;
import uz.klinika.timeoff.TimeOff;
import uz.klinika.user.Role;
import uz.klinika.user.User;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;

/**
 * Muhim jadvallardagi o'zgarishlarni jonli xabarga aylantiradi. Har bir servisga qo'lda yozish o'rniga bitta joy:
 * yangi amal qo'shilsa ham ekranlar o'zi yangilanadi. Entity'larga @EntityListeners(LiveEntityListener.class) bilan ulanadi.
 *
 * Diqqat: callback ichida bazaga murojaat qilinmaydi. Bog'langan obyektlardan faqat id olinadi
 * (Hibernate proxy'si id'ni bazaga bormasdan qaytaradi).
 */
public class LiveEntityListener {

    private static final Set<Role> FRONT_DESK = Set.of(Role.ADMIN, Role.RECEPTIONIST, Role.CASHIER);

    @PostPersist
    @PostUpdate
    @PostRemove
    public void changed(Object entity) {
        LiveMessage message = toMessage(entity);
        if (message != null) LiveEvents.publish(message);
    }

    static LiveMessage toMessage(Object entity) {
        if (entity instanceof Appointment a) {
            // Shifokor sahifasi faqat o'z qabullarini qayta yuklaydi (doctorId bo'yicha frontend filtrlaydi)
            return new LiveMessage(LiveMessage.APPOINTMENTS, Set.of(Role.ADMIN, Role.RECEPTIONIST, Role.CASHIER, Role.DOCTOR),
                    ids(a.getPatient()), data("id", a.getId(), "doctorId", a.getDoctor() == null ? null : a.getDoctor().getId()));
        }
        if (entity instanceof Invoice i) {
            return new LiveMessage(LiveMessage.BILLING, FRONT_DESK, ids(i.getPatient()), data("id", i.getId()));
        }
        if (entity instanceof Payment || entity instanceof CashShift) {
            return new LiveMessage(LiveMessage.BILLING, FRONT_DESK, Set.of(), Map.of());
        }
        if (entity instanceof ClinicalOrder o) {
            return new LiveMessage(LiveMessage.LAB, Set.of(Role.LABORANT, Role.DOCTOR, Role.RECEPTIONIST),
                    ids(o.getPatient()), data("id", o.getId()));
        }
        if (entity instanceof LabResult r) {
            return new LiveMessage(LiveMessage.LAB, Set.of(Role.LABORANT, Role.DOCTOR), ids(r.getPatient()), Map.of());
        }
        if (entity instanceof LabValue v) {
            return new LiveMessage(LiveMessage.LAB, Set.of(Role.LABORANT, Role.DOCTOR),
                    v.getPatientId() == null ? Set.of() : Set.of(v.getPatientId()), Map.of());
        }
        if (entity instanceof StockItem || entity instanceof StockBatch || entity instanceof StockMovement) {
            return new LiveMessage(LiveMessage.STOCK, Set.of(Role.ADMIN, Role.RECEPTIONIST, Role.WAREHOUSE, Role.DOCTOR), Set.of(), Map.of());
        }
        if (entity instanceof ChangeRequest || entity instanceof TimeOff) {
            return new LiveMessage(LiveMessage.REQUESTS, Set.of(Role.ADMIN, Role.DOCTOR), Set.of(), Map.of());
        }
        return null;
    }

    private static Set<Long> ids(User user) {
        return user == null || user.getId() == null ? Set.of() : Set.of(user.getId());
    }

    private static Map<String, Object> data(Object... pairs) {
        Map<String, Object> map = new HashMap<>();
        for (int i = 0; i + 1 < pairs.length; i += 2) {
            if (pairs[i + 1] != null) map.put((String) pairs[i], pairs[i + 1]);
        }
        return map;
    }
}
