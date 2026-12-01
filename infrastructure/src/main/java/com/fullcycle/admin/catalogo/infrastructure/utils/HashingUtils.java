package com.fullcycle.admin.catalogo.infrastructure.utils;

import java.util.zip.CRC32C;

public final class HashingUtils {

    private HashingUtils() {
    }

    public static String checksum(final byte[] content) {
        final var crc32c = new CRC32C();
        crc32c.update(content);
        return Long.toHexString(crc32c.getValue());
    }
}
