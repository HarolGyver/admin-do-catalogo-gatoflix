package com.fullcycle.admin.catalogo.infrastructure.services.impl;

import com.fullcycle.admin.catalogo.infrastructure.services.EventService;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import tools.jackson.databind.ObjectMapper;

import java.util.Objects;

public class RabbitEventService implements EventService {

    private final String exchange;
    private final String routingKey;
    private final RabbitOperations ops;
    private final ObjectMapper mapper;

    public RabbitEventService(
            final String exchange,
            final String routingKey,
            final RabbitOperations ops,
            final ObjectMapper mapper
    ) {
        this.exchange = Objects.requireNonNull(exchange);
        this.routingKey = Objects.requireNonNull(routingKey);
        this.ops = Objects.requireNonNull(ops);
        this.mapper = Objects.requireNonNull(mapper);
    }

    @Override
    public void send(final Object event) {
        this.ops.convertAndSend(this.exchange, this.routingKey, this.mapper.writeValueAsString(event));
    }
}
