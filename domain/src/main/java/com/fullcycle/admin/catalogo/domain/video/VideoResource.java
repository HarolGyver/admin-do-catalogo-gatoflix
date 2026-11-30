package com.fullcycle.admin.catalogo.domain.video;

import com.fullcycle.admin.catalogo.domain.ValueObject;
import com.fullcycle.admin.catalogo.domain.resource.Resource;

import java.util.Objects;

public class VideoResource extends ValueObject {

    private final VideoMediaType type;
    private final Resource resource;

    private VideoResource(final VideoMediaType type, final Resource resource) {
        this.type = Objects.requireNonNull(type);
        this.resource = Objects.requireNonNull(resource);
    }

    public static VideoResource with(final VideoMediaType type, final Resource resource) {
        return new VideoResource(type, resource);
    }

    public VideoMediaType type() {
        return type;
    }

    public Resource resource() {
        return resource;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final VideoResource that = (VideoResource) o;
        return type == that.type && Objects.equals(resource, that.resource);
    }

    @Override
    public int hashCode() {
        return Objects.hash(type, resource);
    }
}
