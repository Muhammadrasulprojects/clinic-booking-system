package uz.klinika.room;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EntityListeners;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import uz.klinika.cache.PublicCacheListener;

/** Qabul xonasi. Navbat ekranida bemorga qaysi xonaga kirishi ko'rsatiladi. */
@Entity
@EntityListeners(PublicCacheListener.class)
@Table(name = "rooms")
@Getter
@Setter
@NoArgsConstructor
public class Room {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String name;

    private String description;

    public Room(String name, String description) {
        this.name = name;
        this.description = description;
    }
}
