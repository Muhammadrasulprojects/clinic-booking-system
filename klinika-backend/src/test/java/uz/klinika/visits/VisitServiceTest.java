package uz.klinika.visits;

import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class VisitServiceTest {

    @Test
    void normalizesPathsWithoutPersonalIds() {
        assertThat(VisitService.normalize("/patients/123?member=4")).isEqualTo("/patients/:id");
        assertThat(VisitService.normalize("/verify/a1b2c3d4e5f60718293a4b5c6d7e8f90")).isEqualTo("/verify/:token");
        assertThat(VisitService.normalize("/doctors/7/")).isEqualTo("/doctors/:id");
        assertThat(VisitService.normalize("/")).isEqualTo("/");
        assertThat(VisitService.normalize("javascript:alert(1)")).isEqualTo("/");
        assertThat(VisitService.normalize(null)).isEqualTo("/");
    }

    @Test
    void detectsDeviceAndReferrerHost() {
        assertThat(VisitService.device("Mozilla/5.0 (iPhone; CPU iPhone OS 17_0 like Mac OS X) Mobile/15E148")).isEqualTo("mobile");
        assertThat(VisitService.device("Mozilla/5.0 (Linux; Android 14; SM-X710) Safari/537.36")).isEqualTo("tablet");
        assertThat(VisitService.device("Mozilla/5.0 (Windows NT 10.0; Win64; x64) Chrome/131.0")).isEqualTo("desktop");
        assertThat(VisitService.host("https://www.google.com/search?q=klinika")).isEqualTo("google.com");
        assertThat(VisitService.host("https://m.facebook.com/")).isEqualTo("facebook.com");
        assertThat(VisitService.host("not a url")).isNull();
        assertThat(VisitService.host("")).isNull();
    }
}
