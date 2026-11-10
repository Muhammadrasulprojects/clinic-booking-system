package uz.klinika.specialty;

public record SpecialtyResponse(Long id, String name) {

    public static SpecialtyResponse from(Specialty s) {
        return new SpecialtyResponse(s.getId(), s.getName());
    }
}
