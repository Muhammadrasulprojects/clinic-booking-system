package uz.klinika.family;

import java.time.LocalDate;

public record FamilyMemberResponse(Long id, String fullName, LocalDate birthDate, Relation relation) {

    public static FamilyMemberResponse from(FamilyMember m) {
        return new FamilyMemberResponse(m.getId(), m.getFullName(), m.getBirthDate(), m.getRelation());
    }
}
