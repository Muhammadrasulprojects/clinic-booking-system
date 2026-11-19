package uz.klinika.record;

import com.fasterxml.jackson.databind.JsonNode;

import java.time.LocalDateTime;

/** before: tuzatishdan oldingi yozuv (faqat shifokorga beriladi). */
public record RevisionResponse(Long id, String editedByName, String reason, LocalDateTime createdAt, JsonNode before) {
}
