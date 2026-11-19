package uz.klinika.storage;

/**
 * Fayl ombori. Ilova qayerda saqlanishini bilmaydi: lokal papka yoki MinIO (S3) bo'lishi mumkin,
 * tanlov application.yml dagi app.storage.type orqali.
 */
public interface FileStorage {

    void put(String key, byte[] data, String contentType);

    byte[] get(String key);

    void delete(String key);
}
