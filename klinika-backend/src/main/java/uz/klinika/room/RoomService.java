package uz.klinika.room;

import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import uz.klinika.cache.DoctorListCache;
import uz.klinika.common.ConflictException;
import uz.klinika.common.NotFoundException;
import uz.klinika.doctor.DoctorRepository;

import java.util.List;

@Service
@RequiredArgsConstructor
public class RoomService {

    private final RoomRepository roomRepository;
    private final DoctorRepository doctorRepository;
    private final DoctorListCache doctorListCache;

    @Transactional(readOnly = true)
    public List<RoomResponse> findAll() {
        return roomRepository.findAllByOrderByNameAsc().stream().map(RoomResponse::from).toList();
    }

    @Transactional
    public RoomResponse create(RoomRequest req) {
        String name = req.name().trim();
        if (roomRepository.findByNameIgnoreCase(name).isPresent()) {
            throw new ConflictException("Bunday xona allaqachon bor");
        }
        return RoomResponse.from(roomRepository.save(new Room(name, blankToNull(req.description()))));
    }

    @Transactional
    public RoomResponse update(Long id, RoomRequest req) {
        Room room = get(id);
        String name = req.name().trim();
        roomRepository.findByNameIgnoreCase(name)
                .filter(other -> !other.getId().equals(id))
                .ifPresent(other -> {
                    throw new ConflictException("Bunday xona allaqachon bor");
                });
        room.setName(name);
        room.setDescription(blankToNull(req.description()));
        doctorListCache.evict(); // shifokorlar ro'yxatida shu nom ko'rinadi
        return RoomResponse.from(room);
    }

    @Transactional
    public void delete(Long id) {
        Room room = get(id);
        if (doctorRepository.existsByRoomId(id)) {
            throw new ConflictException("Bu xonaga shifokor biriktirilgan, avval shifokorning xonasini o'zgartiring");
        }
        roomRepository.delete(room);
    }

    public Room get(Long id) {
        return roomRepository.findById(id).orElseThrow(() -> new NotFoundException("Xona topilmadi"));
    }

    private static String blankToNull(String value) {
        return value == null || value.isBlank() ? null : value.trim();
    }
}
