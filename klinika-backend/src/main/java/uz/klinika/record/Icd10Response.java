package uz.klinika.record;

/** name: so'rov tilida; nameUz/nameRu/nameEn: tanlanganda kartaga qaysi tilda yozish kerakligi uchun. */
public record Icd10Response(String code, String name, String nameUz, String nameRu, String nameEn) {
}
