package uz.klinika.security;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.io.Decoders;
import io.jsonwebtoken.security.Keys;
import org.springframework.stereotype.Service;
import uz.klinika.config.AppProperties;
import uz.klinika.user.Role;
import uz.klinika.user.User;

import javax.crypto.SecretKey;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * Ikki xil qisqa muddatli token:
 * - access: har bir API so'rovida (Authorization: Bearer ...), standart 15 daqiqa. Muddati tugasa, brauzer
 *   refresh cookie orqali yangisini oladi (SessionService).
 * - 2fa: parol to'g'ri, lekin ikki bosqichli kod hali kiritilmagan. 5 daqiqa yashaydi va API'ga kirish bermaydi.
 */
@Service
public class JwtService {

    private static final String TYPE = "typ";
    private static final String ACCESS = "access";
    private static final String CHALLENGE = "2fa";
    private static final long CHALLENGE_MINUTES = 5;

    private final SecretKey key;
    private final long expirationMinutes;

    public JwtService(AppProperties props) {
        this.key = Keys.hmacShaKeyFor(Decoders.BASE64.decode(props.jwt().secret()));
        this.expirationMinutes = props.jwt().expirationMinutes();
    }

    /** Parse natijasi: foydalanuvchi va token qachon berilgani (bekor qilingan tokenlarni ajratish uchun). */
    public record Access(CurrentUser user, Instant issuedAt) {
    }

    /** 2fa token ichidagi ma'lumot: kim va "meni eslab qol" belgisi. */
    public record Challenge(Long userId, boolean remember) {
    }

    public String generate(User user) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim("email", user.getEmail())
                .claim("role", user.getRole().name())
                .claim(TYPE, ACCESS)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(expirationMinutes, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    public long expirationSeconds() {
        return expirationMinutes * 60;
    }

    public String challenge(User user, boolean remember) {
        Instant now = Instant.now();
        return Jwts.builder()
                .subject(String.valueOf(user.getId()))
                .claim(TYPE, CHALLENGE)
                .claim("rem", remember)
                .issuedAt(Date.from(now))
                .expiration(Date.from(now.plus(CHALLENGE_MINUTES, ChronoUnit.MINUTES)))
                .signWith(key)
                .compact();
    }

    /** Imzo, muddat yoki turi noto'g'ri bo'lsa JwtException tashlaydi. */
    public CurrentUser parse(String token) {
        return parseAccess(token).user();
    }

    public Access parseAccess(String token) {
        Claims claims = claims(token);
        // Eski tokenlarda "typ" yo'q: ularni ham access deb qabul qilamiz. 2fa token esa API'ga kirmaydi.
        String type = claims.get(TYPE, String.class);
        if (type != null && !ACCESS.equals(type)) {
            throw new JwtException("Bu token API uchun emas");
        }
        try {
            CurrentUser user = new CurrentUser(
                    Long.valueOf(claims.getSubject()),
                    claims.get("email", String.class),
                    Role.valueOf(claims.get("role", String.class)));
            Date issued = claims.getIssuedAt();
            return new Access(user, issued == null ? Instant.EPOCH : issued.toInstant());
        } catch (RuntimeException e) {
            throw new JwtException("Token ichidagi ma'lumot noto'g'ri", e);
        }
    }

    public Challenge parseChallenge(String token) {
        Claims claims = claims(token);
        if (!CHALLENGE.equals(claims.get(TYPE, String.class))) {
            throw new JwtException("Bu token ikki bosqichli kirish uchun emas");
        }
        try {
            return new Challenge(Long.valueOf(claims.getSubject()), Boolean.TRUE.equals(claims.get("rem", Boolean.class)));
        } catch (RuntimeException e) {
            throw new JwtException("Token ichidagi ma'lumot noto'g'ri", e);
        }
    }

    private Claims claims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
