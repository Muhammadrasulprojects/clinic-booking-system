package uz.klinika.lab;

/** Yuklab olish uchun: fayl mazmuni va nomi. */
public record LabFile(byte[] data, String fileName, String contentType) {
}
