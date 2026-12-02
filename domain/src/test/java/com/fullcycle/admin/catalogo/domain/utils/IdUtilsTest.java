package com.fullcycle.admin.catalogo.domain.utils;

import com.fullcycle.admin.catalogo.domain.UnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;

import java.util.UUID;

class IdUtilsTest extends UnitTest {

    @Test
    void givenUniqueUuid_whenCallsUuid_shouldReturn32LowercaseHexCharsWithoutHyphens() {
        final var actualId = IdUtils.uuid();

        Assertions.assertNotNull(actualId);
        Assertions.assertEquals(32, actualId.length());
        Assertions.assertFalse(actualId.contains("-"));
        Assertions.assertEquals(actualId.toLowerCase(), actualId);
        Assertions.assertTrue(actualId.matches("^[0-9a-f]{32}$"));
    }

    @Test
    void givenValidUuid_whenCallsFrom_shouldStripHyphensAndLowercase() {
        final var uuid = UUID.fromString("A1B2C3D4-E5F6-4789-ABCD-0123456789EF");

        final var actualId = IdUtils.from(uuid);

        Assertions.assertEquals("a1b2c3d4e5f64789abcd0123456789ef", actualId);
    }

    @Test
    void givenNullUuid_whenCallsFrom_shouldThrowNullPointerException() {
        Assertions.assertThrows(NullPointerException.class, () -> IdUtils.from(null));
    }
}
