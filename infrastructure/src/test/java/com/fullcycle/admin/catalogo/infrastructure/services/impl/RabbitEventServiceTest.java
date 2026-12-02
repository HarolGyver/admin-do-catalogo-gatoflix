package com.fullcycle.admin.catalogo.infrastructure.services.impl;

import com.fullcycle.admin.catalogo.domain.UnitTest;
import com.fullcycle.admin.catalogo.domain.utils.IdUtils;
import com.fullcycle.admin.catalogo.domain.video.VideoMediaCreated;
import org.junit.jupiter.api.Assertions;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import tools.jackson.databind.ObjectMapper;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

public class RabbitEventServiceTest extends UnitTest {

    private static final String EXCHANGE = "video.events";
    private static final String ROUTING_KEY = "video.created";

    private RabbitOperations ops;
    private ObjectMapper mapper;
    private RabbitEventService eventService;

    @BeforeEach
    void setUp() {
        this.ops = Mockito.mock(RabbitOperations.class);
        this.mapper = new ObjectMapper();
        this.eventService = new RabbitEventService(EXCHANGE, ROUTING_KEY, ops, mapper);
    }

    @Test
    void givenValidEvent_whenCallsSend_shouldSerializeAndPublishToRabbit() {
        final var expectedEvent = new VideoMediaCreated(IdUtils.uuid(), "/videos/file.mp4");

        this.eventService.send(expectedEvent);

        final var payloadCaptor = ArgumentCaptor.forClass(String.class);
        verify(this.ops, times(1)).convertAndSend(eq(EXCHANGE), eq(ROUTING_KEY), payloadCaptor.capture());

        final var actualPayload = payloadCaptor.getValue();
        Assertions.assertTrue(actualPayload.contains(expectedEvent.resourceId()));
        Assertions.assertTrue(actualPayload.contains(expectedEvent.filePath()));
    }
}
