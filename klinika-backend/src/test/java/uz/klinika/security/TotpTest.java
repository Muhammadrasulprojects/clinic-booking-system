package uz.klinika.security;

import org.junit.jupiter.api.Test;

import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class TotpTest {

    // RFC 6238, A ilova: kalit "12345678901234567890" (ASCII), 8 xonali kodning oxirgi 6 raqami
    private static final String SECRET = Totp.base32("12345678901234567890".getBytes(StandardCharsets.US_ASCII));

    @Test
    void matchesRfc6238TestVectors() {
        assertThat(SECRET).isEqualTo("GEZDGNBVGY3TQOJQGEZDGNBVGY3TQOJQ");
        assertThat(Totp.codeAt(SECRET, 59)).isEqualTo("287082");
        assertThat(Totp.codeAt(SECRET, 1111111109L)).isEqualTo("081804");
        assertThat(Totp.codeAt(SECRET, 20000000000L)).isEqualTo("353130");
    }

    @Test
    void acceptsNeighbourStepButNotReplayOrGarbage() {
        long now = 1_700_000_000L;
        String previous = Totp.codeAt(SECRET, now - 30);
        long step = Totp.verify(SECRET, previous, now, null);
        assertThat(step).isEqualTo((now - 30) / 30);
        // Xuddi shu kod ikkinchi marta qabul qilinmaydi
        assertThat(Totp.verify(SECRET, previous, now, step)).isEqualTo(-1);
        assertThat(Totp.verify(SECRET, Totp.codeAt(SECRET, now - 300), now, null)).isEqualTo(-1);
        assertThat(Totp.verify(SECRET, "abc123", now, null)).isEqualTo(-1);
        assertThat(Totp.verify(SECRET, null, now, null)).isEqualTo(-1);
    }

    @Test
    void base32RoundTrip() {
        String secret = Totp.newSecret();
        assertThat(secret).hasSize(32);
        assertThat(Totp.base32(Totp.decodeBase32(secret))).isEqualTo(secret);
        assertThat(Totp.uri("BaxaMed", "a@b.uz", secret)).startsWith("otpauth://totp/BaxaMed:a%40b.uz?secret=" + secret);
    }
}
