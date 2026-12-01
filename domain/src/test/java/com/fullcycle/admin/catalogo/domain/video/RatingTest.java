package com.fullcycle.admin.catalogo.domain.video;

import com.fullcycle.admin.catalogo.domain.UnitTest;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

public class RatingTest extends UnitTest {

    @ParameterizedTest
    @CsvSource({
            "ER,ER",
            "L,L",
            "10,AGE_10",
            "12,AGE_12",
            "14,AGE_14",
            "16,AGE_16",
            "18,AGE_18",
    })
    public void givenValidLabel_whenCallsOf_shouldReturnRating(final String label, final Rating expected) {
        final var actual = Rating.of(label);

        Assertions.assertTrue(actual.isPresent());
        Assertions.assertEquals(expected, actual.get());
        Assertions.assertEquals(label, actual.get().getName());
    }

    @Test
    public void givenInvalidLabel_whenCallsOf_shouldReturnEmpty() {
        Assertions.assertTrue(Rating.of("INVALID").isEmpty());
        Assertions.assertTrue(Rating.of(null).isEmpty());
    }
}
