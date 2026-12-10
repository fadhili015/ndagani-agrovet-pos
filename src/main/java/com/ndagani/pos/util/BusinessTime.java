package com.ndagani.pos.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;

/** Business calendar and wall-clock time used by POS sales and reports. */
public final class BusinessTime {

    public static final ZoneId ZONE = ZoneId.of("Africa/Nairobi");

    private BusinessTime() {
    }

    public static LocalDate today() {
        return LocalDate.now(ZONE);
    }

    public static LocalDateTime now() {
        return LocalDateTime.now(ZONE).withNano(0);
    }
}
