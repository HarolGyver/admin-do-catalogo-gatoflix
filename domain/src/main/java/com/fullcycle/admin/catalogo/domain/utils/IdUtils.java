package com.fullcycle.admin.catalogo.domain.utils;

import java.util.Objects;
import java.util.UUID;

public final class IdUtils {

    private IdUtils() {
    }

    public static String uuid() {
        return from(UUID.randomUUID());
    }

    public static String from(final UUID anId) {
        return Objects.requireNonNull(anId)
                .toString()
                .toLowerCase()
                .replace("-", "");
    }
}
