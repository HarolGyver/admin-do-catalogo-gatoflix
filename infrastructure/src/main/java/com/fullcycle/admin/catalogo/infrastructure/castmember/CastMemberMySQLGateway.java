package com.fullcycle.admin.catalogo.infrastructure.castmember;

import com.fullcycle.admin.catalogo.domain.castmember.CastMember;
import com.fullcycle.admin.catalogo.domain.castmember.CastMemberGateway;
import com.fullcycle.admin.catalogo.domain.castmember.CastMemberId;
import com.fullcycle.admin.catalogo.domain.pagination.Pagination;
import com.fullcycle.admin.catalogo.domain.pagination.SearchQuery;
import com.fullcycle.admin.catalogo.infrastructure.castmember.persistence.CastMemberJpaEntity;
import com.fullcycle.admin.catalogo.infrastructure.castmember.persistence.CastMemberRepository;
import com.fullcycle.admin.catalogo.infrastructure.utils.SpecificationUtils;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.domain.Sort.Direction;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.StreamSupport;

@Component
@SuppressWarnings("null")
public class CastMemberMySQLGateway implements CastMemberGateway {

    private static final Set<String> ALLOWED_SORT_FIELDS = Set.of(
            "id",
            "name",
            "type",
            "createdAt",
            "updatedAt"
    );

    private final CastMemberRepository castMemberRepository;

    public CastMemberMySQLGateway(final CastMemberRepository castMemberRepository) {
        this.castMemberRepository = Objects.requireNonNull(castMemberRepository);
    }

    @Override
    public CastMember create(final CastMember aCastMember) {
        return save(aCastMember);
    }

    @Override
    public void deleteById(final CastMemberId anId) {
        final var aMemberId = anId.getValue();
        if (this.castMemberRepository.existsById(aMemberId)) {
            this.castMemberRepository.deleteById(aMemberId);
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<CastMember> findById(final CastMemberId anId) {
        return this.castMemberRepository.findById(anId.getValue())
                .map(CastMemberJpaEntity::toAggregate);
    }

    @Override
    public CastMember update(final CastMember aCastMember) {
        return save(aCastMember);
    }

    @Override
    @Transactional(readOnly = true)
    public Pagination<CastMember> findAll(final SearchQuery aQuery) {
        final var sortField = resolveSortField(aQuery.sort());
        final var sortDirection = resolveDirection(aQuery.direction());
        final var page = PageRequest.of(
                Math.max(aQuery.page(), 0),
                Math.min(Math.max(aQuery.perPage(), 1), 100),
                Sort.by(sortDirection, sortField)
        );

        final var where = buildTermsFilter(aQuery.terms());
        final var pageResult = this.castMemberRepository.findAll(where, page);

        return new Pagination<>(
                pageResult.getNumber(),
                pageResult.getSize(),
                pageResult.getTotalElements(),
                pageResult.stream().map(CastMemberJpaEntity::toAggregate).toList()
        );
    }

    @Override
    public List<CastMemberId> existsByIds(final Iterable<CastMemberId> memberIds) {
        final var ids = StreamSupport.stream(memberIds.spliterator(), false)
                .map(CastMemberId::getValue)
                .toList();
        if (ids.isEmpty()) {
            return Collections.emptyList();
        }
        return this.castMemberRepository.existsByIds(ids).stream()
                .map(CastMemberId::from)
                .toList();
    }

    private CastMember save(final CastMember aCastMember) {
        return this.castMemberRepository.save(CastMemberJpaEntity.from(aCastMember)).toAggregate();
    }

    private static String resolveSortField(final String sort) {
        if (sort != null && ALLOWED_SORT_FIELDS.contains(sort)) {
            return sort;
        }
        return "name";
    }

    private static Direction resolveDirection(final String direction) {
        return Direction.fromOptionalString(direction).orElse(Direction.ASC);
    }

    private static Specification<CastMemberJpaEntity> buildTermsFilter(final String terms) {
        if (terms == null || terms.isBlank()) {
            return null;
        }
        return SpecificationUtils.like("name", terms.trim());
    }
}
