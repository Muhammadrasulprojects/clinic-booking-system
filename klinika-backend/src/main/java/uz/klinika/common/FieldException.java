package uz.klinika.common;

/**
 * Bitta maydonga tegishli xato (16.9): javobda fieldErrors = {maydon: xabar} bo'lib keladi va forma uni
 * o'sha maydon ostida ko'rsatadi (masalan, ro'yxatdan o'tishda zaif parol yoki noto'g'ri taklif kodi).
 */
public class FieldException extends BadRequestException {

    private final String field;

    public FieldException(String field, String message) {
        super(message);
        this.field = field;
    }

    public String getField() {
        return field;
    }
}
