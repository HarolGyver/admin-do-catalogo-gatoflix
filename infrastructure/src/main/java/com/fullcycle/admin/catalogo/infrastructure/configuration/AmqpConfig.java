package com.fullcycle.admin.catalogo.infrastructure.configuration;

import com.fullcycle.admin.catalogo.infrastructure.configuration.annotations.VideoCreatedQueue;
import com.fullcycle.admin.catalogo.infrastructure.configuration.annotations.VideoEncodedQueue;
import com.fullcycle.admin.catalogo.infrastructure.configuration.annotations.VideoEvents;
import com.fullcycle.admin.catalogo.infrastructure.configuration.properties.amqp.QueueProperties;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.Exchange;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class AmqpConfig {

    @Bean
    @ConfigurationProperties("amqp.queues.video-created")
    @VideoCreatedQueue
    public QueueProperties videoCreatedQueueProperties() {
        return new QueueProperties();
    }

    @Bean
    @ConfigurationProperties("amqp.queues.video-encoded")
    @VideoEncodedQueue
    public QueueProperties videoEncodedQueueProperties() {
        return new QueueProperties();
    }

    @Configuration
    @ConditionalOnProperty(prefix = "amqp", name = "enabled", havingValue = "true")
    static class Admin {

        @Bean
        @VideoEvents
        public Exchange videoEventsExchange(@VideoCreatedQueue final QueueProperties props) {
            return new DirectExchange(props.getExchange());
        }

        @Bean
        @VideoCreatedQueue
        public Queue videoCreatedQueue(@VideoCreatedQueue final QueueProperties props) {
            return new Queue(props.getQueue());
        }

        @Bean
        @VideoCreatedQueue
        public Binding videoCreatedQueueBinding(
                @VideoEvents final DirectExchange exchange,
                @VideoCreatedQueue final Queue queue,
                @VideoCreatedQueue final QueueProperties props
        ) {
            return BindingBuilder.bind(queue).to(exchange).with(props.getRoutingKey());
        }

        @Bean
        @VideoEncodedQueue
        public Queue videoEncodedQueue(@VideoEncodedQueue final QueueProperties props) {
            return QueueBuilder.durable(props.getQueue())
                    .deadLetterExchange(props.getExchange() + ".dlx")
                    .deadLetterRoutingKey(props.getRoutingKey() + ".dlq")
                    .build();
        }

        @Bean
        @VideoEncodedQueue
        public Binding videoEncodedQueueBinding(
                @VideoEvents final DirectExchange exchange,
                @VideoEncodedQueue final Queue queue,
                @VideoEncodedQueue final QueueProperties props
        ) {
            return BindingBuilder.bind(queue).to(exchange).with(props.getRoutingKey());
        }

        @Bean
        public DirectExchange videoEventsDeadLetterExchange(@VideoEncodedQueue final QueueProperties props) {
            return new DirectExchange(props.getExchange() + ".dlx");
        }

        @Bean
        public Queue videoEncodedDeadLetterQueue(@VideoEncodedQueue final QueueProperties props) {
            return QueueBuilder.durable(props.getQueue() + ".dlq").build();
        }

        @Bean
        public Binding videoEncodedDeadLetterBinding(
                final DirectExchange videoEventsDeadLetterExchange,
                final Queue videoEncodedDeadLetterQueue,
                @VideoEncodedQueue final QueueProperties props
        ) {
            return BindingBuilder.bind(videoEncodedDeadLetterQueue)
                    .to(videoEventsDeadLetterExchange)
                    .with(props.getRoutingKey() + ".dlq");
        }
    }
}
