package com.fullcycle.admin.catalogo.application.castmember.retrieve.list;

import com.fullcycle.admin.catalogo.IntegrationTest;
import com.fullcycle.admin.catalogo.domain.castmember.CastMember;
import com.fullcycle.admin.catalogo.domain.castmember.CastMemberGateway;
import com.fullcycle.admin.catalogo.domain.castmember.CastMemberType;
import com.fullcycle.admin.catalogo.domain.pagination.SearchQuery;
import com.fullcycle.admin.catalogo.infrastructure.castmember.persistence.CastMemberJpaEntity;
import com.fullcycle.admin.catalogo.infrastructure.castmember.persistence.CastMemberRepository;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;

import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;

@IntegrationTest
public class ListCastMembersUseCaseIT {

    @Autowired
    private ListCastMembersUseCase useCase;

    @Autowired
    private CastMemberRepository castMemberRepository;

    @MockitoSpyBean
    private CastMemberGateway castMemberGateway;

    @Test
    public void givenAValidQuery_whenCallsListCastMembers_shouldReturnAll() {
        final var members = List.of(
                CastMember.newMember("Vin Diesel", CastMemberType.ACTOR),
                CastMember.newMember("Quentin Tarantino", CastMemberType.DIRECTOR)
        );
        castMemberRepository.saveAllAndFlush(members.stream().map(CastMemberJpaEntity::from).toList());

        final var aQuery = new SearchQuery(0, 10, "", "name", "asc");
        final var actualOutput = useCase.execute(aQuery);

        Assertions.assertEquals(0, actualOutput.currentPage());
        Assertions.assertEquals(10, actualOutput.perPage());
        Assertions.assertEquals(2, actualOutput.total());
        Assertions.assertEquals(2, actualOutput.items().size());
        Assertions.assertEquals("Quentin Tarantino", actualOutput.items().get(0).name());
        Assertions.assertEquals("Vin Diesel", actualOutput.items().get(1).name());

        verify(castMemberGateway).findAll(any());
    }

    @Test
    public void givenAValidQuery_whenCallsListCastMembersAndIsEmpty_shouldReturnEmpty() {
        final var aQuery = new SearchQuery(0, 10, "", "name", "asc");
        final var actualOutput = useCase.execute(aQuery);

        Assertions.assertEquals(0, actualOutput.currentPage());
        Assertions.assertEquals(10, actualOutput.perPage());
        Assertions.assertEquals(0, actualOutput.total());
        Assertions.assertTrue(actualOutput.items().isEmpty());

        verify(castMemberGateway).findAll(any());
    }
}
