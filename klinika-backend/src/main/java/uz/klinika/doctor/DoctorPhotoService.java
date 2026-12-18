package uz.klinika.doctor;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.multipart.MultipartFile;
import uz.klinika.audit.AuditAction;
import uz.klinika.audit.AuditService;
import uz.klinika.cache.DoctorListCache;
import uz.klinika.common.BadRequestException;
import uz.klinika.common.NotFoundException;
import uz.klinika.storage.FileStorage;
import uz.klinika.storage.StorageException;

import java.io.IOException;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

/**
 * Shifokor rasmi (16.9): admin kompyuter yoki telefondan yuklaydi, rasm fayl omborida (zaxira nusxaga kiradi).
 * Brauzer rasmni yuborishdan oldin kvadrat qilib kichraytiradi (~600x600 JPEG), server esa faqat turini va hajmini
 * tekshiradi: JPG, PNG yoki WebP, 5 MB gacha. Turi fayl nomidan emas, birinchi baytlaridan aniqlanadi.
 *
 * Manzil "/api/doctors/{id}/photo?v=<xesh>": rasm almashsa, manzil ham o'zgaradi, shuning uchun brauzer va
 * Cloudflare eski rasmni keshdan ko'rsatib qolmaydi, bir xil rasm esa bir yil keshlanadi.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class DoctorPhotoService {

    static final int MAX_BYTES = 5 * 1024 * 1024;

    public record Photo(byte[] data, String contentType, String version) {
    }

    private final DoctorRepository doctorRepository;
    private final FileStorage storage;
    private final DoctorListCache doctorListCache;
    private final AuditService auditService;

    @Transactional
    public DoctorResponse upload(Long doctorId, MultipartFile file) {
        Doctor doctor = find(doctorId);
        byte[] data;
        try {
            data = file.getBytes();
        } catch (IOException e) {
            throw new BadRequestException("Faylni o'qib bo'lmadi");
        }
        if (data.length == 0) throw new BadRequestException("Rasm fayli bo'sh");
        if (data.length > MAX_BYTES) throw new BadRequestException("Rasm hajmi 5 MB dan oshmasin");
        String type = sniff(data);
        if (type == null) throw new BadRequestException("Faqat JPG, PNG yoki WebP rasm yuklang");
        String version = hash(data);
        String key = "doctors/" + doctorId + "/photo-" + version + extension(type);
        storage.put(key, data, type);
        String oldKey = doctor.getPhotoKey();
        doctor.setPhotoKey(key);
        doctor.setPhotoType(type);
        doctor.setPhotoUrl(url(doctorId, version));
        if (oldKey != null && !oldKey.equals(key)) deleteAfterCommit(oldKey);
        doctorListCache.evict();
        auditService.log(AuditAction.DOCTOR_UPDATED, "doctor", doctorId, "rasm yuklandi");
        return DoctorResponse.from(doctor);
    }

    @Transactional
    public void remove(Long doctorId) {
        Doctor doctor = find(doctorId);
        if (doctor.getPhotoKey() != null) deleteAfterCommit(doctor.getPhotoKey());
        doctor.setPhotoKey(null);
        doctor.setPhotoType(null);
        doctor.setPhotoUrl(null);
        doctorListCache.evict();
        auditService.log(AuditAction.DOCTOR_UPDATED, "doctor", doctorId, "rasm o'chirildi");
    }

    /** Admin formasida manzil boshqa qiymatga o'zgarsa (masalan, tashqi havola): yuklangan fayl endi kerak emas. */
    public void applyUrl(Doctor doctor, String newUrl) {
        String url = newUrl == null || newUrl.isBlank() ? null : newUrl.strip();
        if (Objects.equals(doctor.getPhotoUrl(), url)) return;
        if (doctor.getPhotoKey() != null) {
            deleteAfterCommit(doctor.getPhotoKey());
            doctor.setPhotoKey(null);
            doctor.setPhotoType(null);
        }
        doctor.setPhotoUrl(url);
    }

    @Transactional(readOnly = true)
    public Photo load(Long doctorId) {
        Doctor doctor = doctorRepository.findById(doctorId).orElseThrow(() -> new NotFoundException("Rasm topilmadi"));
        if (doctor.getPhotoKey() == null) throw new NotFoundException("Rasm topilmadi");
        try {
            byte[] data = storage.get(doctor.getPhotoKey());
            String type = doctor.getPhotoType() == null ? "image/jpeg" : doctor.getPhotoType();
            return new Photo(data, type, versionOf(doctor.getPhotoKey()));
        } catch (StorageException e) {
            // Masalan, baza nusxadan tiklangan, fayllar esa yo'q: sahifa ism bosh harflarini ko'rsatadi
            log.warn("Shifokor #{} rasmi omborda topilmadi: {}", doctorId, doctor.getPhotoKey());
            throw new NotFoundException("Rasm topilmadi");
        }
    }

    private Doctor find(Long id) {
        return doctorRepository.findById(id).orElseThrow(() -> new NotFoundException("Shifokor topilmadi"));
    }

    /** Eski fayl faqat tranzaksiya muvaffaqiyatli tugagach o'chiriladi: xato bo'lsa, eski rasm joyida qoladi. */
    private void deleteAfterCommit(String key) {
        Runnable delete = () -> {
            try {
                storage.delete(key);
            } catch (RuntimeException e) {
                log.warn("Eski rasm o'chirilmadi: {} ({})", key, e.getMessage());
            }
        };
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    delete.run();
                }
            });
        } else {
            delete.run();
        }
    }

    static String sniff(byte[] d) {
        if (d.length >= 3 && (d[0] & 0xFF) == 0xFF && (d[1] & 0xFF) == 0xD8 && (d[2] & 0xFF) == 0xFF) return "image/jpeg";
        if (d.length >= 8 && (d[0] & 0xFF) == 0x89 && d[1] == 'P' && d[2] == 'N' && d[3] == 'G'
                && d[4] == 0x0D && d[5] == 0x0A && d[6] == 0x1A && d[7] == 0x0A) return "image/png";
        if (d.length >= 12 && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
                && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P') return "image/webp";
        return null;
    }

    private static String extension(String type) {
        return switch (type) {
            case "image/png" -> ".png";
            case "image/webp" -> ".webp";
            default -> ".jpg";
        };
    }

    static String url(Long doctorId, String version) {
        return "/api/doctors/" + doctorId + "/photo?v=" + version;
    }

    /** "doctors/5/photo-<xesh>.jpg" -> "<xesh>" */
    static String versionOf(String key) {
        String name = key.substring(key.lastIndexOf('/') + 1);
        int dash = name.indexOf('-');
        int dot = name.lastIndexOf('.');
        return dash >= 0 && dot > dash ? name.substring(dash + 1, dot) : name;
    }

    private static String hash(byte[] data) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(data)).substring(0, 16);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
