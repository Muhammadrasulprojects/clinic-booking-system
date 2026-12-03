package uz.klinika.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import uz.klinika.common.PageResponse;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.DoctorResponse;
import uz.klinika.specialty.SpecialtyResponse;

import java.time.Duration;
import java.util.List;
import java.util.function.Supplier;

/**
 * Ochiq shifokorlar ro'yxati keshi: saytning eng ko'p ochiladigan sahifasi, ma'lumoti esa kam o'zgaradi.
 *
 * Keshni tozalash "versiya" orqali: kalit ichida versiya raqami bor ("doctors:v7:..."). Shifokor, mutaxassislik,
 * xona yoki baho o'zgarsa, versiya bittaga oshadi va eski kalitlar endi o'qilmaydi (ular muddati tugab o'chadi).
 * Shunda Redis'da KEYS/SCAN bilan kalit qidirish kerak bo'lmaydi.
 *
 * Shu versiya ostida shifokor profili va mutaxassisliklar ro'yxati ham keshlanadi.
 * Versiyani PublicCacheListener avtomatik oshiradi (shifokor, mutaxassislik, ish jadvali, dam olish, baho, xona
 * jadvallaridagi har qanday o'zgarishda), shuning uchun yangi kod yozilganda evict() chaqirishni unutib bo'lmaydi.
 * Bo'sh vaqtlar (slotlar) keshlanmaydi: ular doim jonli.
 */
@Component
@RequiredArgsConstructor
public class DoctorListCache {

    private static final String VERSION_KEY = "doctors:version";
    private static final TypeReference<PageResponse<DoctorResponse>> PAGE_TYPE = new TypeReference<>() {
    };

    private static final TypeReference<DoctorResponse> PROFILE_TYPE = new TypeReference<>() {
    };
    private static final TypeReference<List<SpecialtyResponse>> SPECIALTIES_TYPE = new TypeReference<>() {
    };

    /** JPA entity listener Spring bean emas: unga statik kirish nuqtasi kerak. */
    private static volatile DoctorListCache instance;

    private final JsonCache cache;
    private final AppProperties props;

    @PostConstruct
    void register() {
        instance = this;
    }

    /** Entity listener uchun: ilova hali ishga tushmagan bo'lsa (yoki unit test), hech narsa qilmaydi. */
    public static void evictFromListener() {
        DoctorListCache current = instance;
        if (current != null) current.evict();
    }

    public DoctorResponse profile(Long doctorId, Supplier<DoctorResponse> loader) {
        return cache.get(prefix() + "profile:" + doctorId, PROFILE_TYPE,
                Duration.ofSeconds(props.redis().doctorsTtlSeconds()), loader);
    }

    public List<SpecialtyResponse> specialties(Supplier<List<SpecialtyResponse>> loader) {
        return cache.get(prefix() + "specialties", SPECIALTIES_TYPE,
                Duration.ofSeconds(props.redis().doctorsTtlSeconds()), loader);
    }

    private String prefix() {
        String version = cache.read(VERSION_KEY);
        return "doctors:v" + (version == null ? "0" : version) + ":";
    }

    /** demo: demo dunyo ro'yxati alohida keshlanadi (demo shifokor haqiqiy saytda ko'rinmaydi). */
    public PageResponse<DoctorResponse> get(boolean demo, Long specialtyId, int page, int size,
                                            Supplier<PageResponse<DoctorResponse>> loader) {
        String key = prefix() + (demo ? "demo:" : "") + specialtyId + ":" + page + ":" + size;
        return cache.get(key, PAGE_TYPE, Duration.ofSeconds(props.redis().doctorsTtlSeconds()), loader);
    }

    /**
     * Ro'yxatga ta'sir qiladigan har qanday o'zgarishdan keyin chaqiriladi.
     * Tranzaksiya ichida bo'lsak, versiya faqat commit'dan keyin oshadi: aks holda boshqa so'rov
     * hali saqlanmagan (eski) ma'lumotni yangi versiya ostida keshlab qo'yishi mumkin edi.
     */
    public void evict() {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    cache.increment(VERSION_KEY);
                }
            });
        } else {
            cache.increment(VERSION_KEY);
        }
    }
}
