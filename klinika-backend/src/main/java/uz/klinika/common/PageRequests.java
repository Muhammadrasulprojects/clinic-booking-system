package uz.klinika.common;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;

public final class PageRequests {

    private static final int MAX_SIZE = 100;

    private PageRequests() {
    }

    /** Manfiy sahifa yoki juda katta size kelsa ham xavfsiz qiymatga keltiradi. */
    public static PageRequest of(int page, int size, Sort sort) {
        int safePage = Math.max(page, 0);
        int safeSize = Math.min(Math.max(size, 1), MAX_SIZE);
        return PageRequest.of(safePage, safeSize, sort);
    }
}
