package uz.klinika.storage;

import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import uz.klinika.config.AppProperties;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/** Fayllar oddiy papkada saqlanadi. Docker'siz ishga tushirish va testlar uchun. */
@Component
@ConditionalOnProperty(name = "app.storage.type", havingValue = "local", matchIfMissing = true)
public class LocalFileStorage implements FileStorage {

    private final Path root;

    public LocalFileStorage(AppProperties props) {
        this.root = Path.of(props.storage().localDir()).toAbsolutePath().normalize();
    }

    @Override
    public void put(String key, byte[] data, String contentType) {
        try {
            Path target = resolve(key);
            Files.createDirectories(target.getParent());
            Files.write(target, data);
        } catch (IOException e) {
            throw new StorageException("Faylni saqlab bo'lmadi", e);
        }
    }

    @Override
    public byte[] get(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            throw new StorageException("Faylni o'qib bo'lmadi", e);
        }
    }

    @Override
    public void delete(String key) {
        try {
            Files.deleteIfExists(resolve(key));
        } catch (IOException e) {
            throw new StorageException("Faylni o'chirib bo'lmadi", e);
        }
    }

    /** Kalit ombor papkasidan tashqariga chiqib ketmasligini tekshiradi ("../" hujumiga qarshi). */
    private Path resolve(String key) {
        Path target = root.resolve(key).normalize();
        if (!target.startsWith(root)) {
            throw new IllegalArgumentException("Noto'g'ri fayl kaliti");
        }
        return target;
    }
}
