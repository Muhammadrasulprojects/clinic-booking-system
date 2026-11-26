package uz.klinika.security;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import static org.assertj.core.api.Assertions.assertThat;

/** Redis'siz (xotiradagi hisob) rejimda chastota cheklovi. */
class RateLimitFilterTest {

    @Test
    void blocksTooManyLoginAttemptsFromOneIpButNotOtherIps() throws Exception {
        RateLimitFilter filter = new RateLimitFilter(null, true, false, 100, 3);
        for (int i = 0; i < 3; i++) {
            assertThat(send(filter, "POST", "/api/auth/login", "10.0.0.1").getStatus()).isEqualTo(200);
        }
        MockHttpServletResponse blocked = send(filter, "POST", "/api/auth/login", "10.0.0.1");
        assertThat(blocked.getStatus()).isEqualTo(429);
        assertThat(blocked.getHeader("Retry-After")).isNotNull();
        assertThat(blocked.getContentAsString()).contains("\"message\"");
        // Boshqa IP va oddiy GET so'rovlari bunga ta'sir qilmaydi
        assertThat(send(filter, "POST", "/api/auth/login", "10.0.0.2").getStatus()).isEqualTo(200);
        assertThat(send(filter, "GET", "/api/doctors", "10.0.0.1").getStatus()).isEqualTo(200);
    }

    @Test
    void addsStrictSecurityHeadersToApiResponses() throws Exception {
        MockHttpServletResponse res = send(new RateLimitFilter(null, true, false, 100, 3), "GET", "/api/doctors", "10.0.0.9");
        assertThat(res.getHeader("Content-Security-Policy")).contains("default-src 'none'");
        assertThat(res.getHeader("Referrer-Policy")).isEqualTo("no-referrer");
    }

    private static MockHttpServletResponse send(RateLimitFilter filter, String method, String uri, String ip) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest(method, uri);
        req.setRemoteAddr(ip);
        MockHttpServletResponse res = new MockHttpServletResponse();
        filter.doFilter(req, res, new MockFilterChain());
        return res;
    }
}
