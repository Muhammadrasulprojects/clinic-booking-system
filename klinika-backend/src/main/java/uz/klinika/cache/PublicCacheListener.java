package uz.klinika.cache;

import jakarta.persistence.PostPersist;
import jakarta.persistence.PostRemove;
import jakarta.persistence.PostUpdate;

/**
 * Ochiq sahifalar keshini (shifokorlar ro'yxati, profil, mutaxassisliklar) ma'lumot o'zgarganda tozalaydi.
 * Entity'larga @EntityListeners orqali ulanadi; versiya commit'dan keyin oshadi (DoctorListCache.evict).
 */
public class PublicCacheListener {

    @PostPersist
    @PostUpdate
    @PostRemove
    public void changed(Object entity) {
        DoctorListCache.evictFromListener();
    }
}
