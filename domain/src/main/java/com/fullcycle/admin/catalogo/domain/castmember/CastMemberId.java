package com.fullcycle.admin.catalogo.domain.castmember;

import com.fullcycle.admin.catalogo.domain.Identifier;
import com.fullcycle.admin.catalogo.domain.utils.IdUtils;

import java.util.Objects;
import java.util.UUID;

public class CastMemberId extends Identifier {

    private final String value;

    private CastMemberId(final String value) {
        Objects.requireNonNull(value);
        this.value = value;
    }

    public static CastMemberId unique() {
        return CastMemberId.from(IdUtils.uuid());
    }

    public static CastMemberId from(final String anId) {
        return new CastMemberId(anId);
    }

    public static CastMemberId from(final UUID anId) {
        return new CastMemberId(IdUtils.from(anId));
    }

    @Override
    public String getValue() {
        return value;
    }

    @Override
    public boolean equals(final Object o) {
        if (this == o) return true;
        if (o == null || getClass() != o.getClass()) return false;
        final CastMemberId that = (CastMemberId) o;
        return Objects.equals(getValue(), that.getValue());
    }

    @Override
    public int hashCode() {
        return Objects.hash(getValue());
    }
}
