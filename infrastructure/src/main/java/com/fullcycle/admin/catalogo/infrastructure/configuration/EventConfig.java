package com.fullcycle.admin.catalogo.infrastructure.configuration;

import com.fullcycle.admin.catalogo.infrastructure.configuration.annotations.VideoCreatedQueue;
import com.fullcycle.admin.catalogo.infrastructure.configuration.properties.amqp.QueueProperties;
import com.fullcycle.admin.catalogo.infrastructure.services.EventService;
import com.fullcycle.admin.catalogo.infrastructure.services.impl.RabbitEventService;
import com.fullcycle.admin.catalogo.infrastructure.services.local.InMemoryEventService;
import org.springframework.amqp.rabbit.core.RabbitOperations;
import org.springframework.boot.autoconfigure.condition.ConditionalOnMissingBean;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import tools.jackson.databind.ObjectMapper;

@Configuration
public class EventConfig {

    @Bean
    @VideoCreatedQueue
    @ConditionalOnProperty(prefix = "amqp", name = "enabled", havingValue = "true")
    public EventService videoCreatedEventService(
            @VideoCreatedQueue final QueueProperties props,
            final RabbitOperations ops,
            final ObjectMapper mapper
    ) {
        return new RabbitEventService(props.getExchange(), props.getRoutingKey(), ops, mapper);
    }

    @Bean
    @VideoCreatedQueue
    @ConditionalOnMissingBean(name = "videoCreatedEventService")
    public EventService localVideoCreatedEventService() {
        return new InMemoryEventService();
    }
}
