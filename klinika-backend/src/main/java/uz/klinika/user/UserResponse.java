package uz.klinika.user;

public record UserResponse(Long id, String email, String fullName, String phone, Role role, String lang,
                           boolean telegramLinked) {

    public static UserResponse from(User u) {
        return new UserResponse(u.getId(), u.getEmail(), u.getFullName(), u.getPhone(), u.getRole(), u.getLang(),
                u.getTelegramChatId() != null);
    }
}
