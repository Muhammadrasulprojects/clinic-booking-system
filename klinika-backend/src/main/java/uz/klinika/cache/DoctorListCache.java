package uz.klinika.cache;

import com.fasterxml.jackson.core.type.TypeReference;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import uz.klinika.common.PageResponse;
import uz.klinika.config.AppProperties;
import uz.klinika.doctor.DoctorResponse;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * Ochiq shifokorlar ro'yxati keshi: saytning eng ko'p ochiladigan sahifasi, ma'lumoti esa kam o'zgaradi.
 *
 * Keshni tozalash "versiya" orqali: kalit ichida versiya raqami bor ("doctors:v7:..."). Shifokor, mutaxassislik,
 * xona yoki baho o'zgarsa, versiya bittaga oshadi va eski kalitlar endi o'qilmaydi (ular muddati tugab o'chadi).
 * Shunda Redis'da KEYS/SCAN bilan kalit qidirish kerak bo'lmaydi.
 */
@Component
@RequiredArgsConstructor
public class DoctorListCache {

    private static final String VERSION_KEY = "doctors:version";
    private static final TypeReference<PageResponse<DoctorResponse>> PAGE_TYPE = new TypeReference<>() {
    };

    private final JsonCache cache;
    private final AppProperties props;

    public PageResponse<DoctorResponse> get(Long specialtyId, int page, int size,
                                            Supplier<PageResponse<DoctorResponse>> loader) {
        String version = cache.read(VERSION_KEY);
        String key = "doctors:v" + (version == null ? "0" : version) + ":" + specialtyId + ":" + page + ":" + size;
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
