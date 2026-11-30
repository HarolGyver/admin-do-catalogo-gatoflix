package com.fullcycle.admin.catalogo.domain.video;

import com.fullcycle.admin.catalogo.domain.Identifier;

import java.util.Objects;
import java.util.UUID;

public class VideoId extends Identifier {

    private final String value;

    private VideoId(final String value) {
        Objects.requireNonNull(value);
        this.value = value;
    }

    public static VideoId unique() {
        return VideoId.from(UUID.randomUUID());
    }

    public static VideoId from(final String anId) {
        return new VideoId(anId);
    }

    public static VideoId from(final UUID anId) {
        return new VideoId(anId.toString().toLowerCase());
    }

    @Override
    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final VideoId that = (VideoId) o;
        return Objects.equals(getValue(), that.getValue());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getValue());
    }
}
