package uz.klinika.room;

public record RoomResponse(Long id, String name, String description) {

    public static RoomResponse from(Room r) {
        return new RoomResponse(r.getId(), r.getName(), r.getDescription());
    }
}
