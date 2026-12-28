package com.agri.suitability.infrastructure.mq;

import com.agri.contracts.event.EventTypes;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 领域事件拓扑：监听 resource.parcel.updated / resource.env.updated 触发自动重算
 */
@Configuration
public class RabbitConfig {

    public static final String RESOURCE_EVENT_QUEUE = "agri.suitability.resource.queue";
    public static final String RESOURCE_EVENT_DLQ = "agri.suitability.resource.dlq";

    @Bean
    public TopicExchange agriDomainExchange() {
        return ExchangeBuilder.topicExchange(EventTypes.EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange agriDomainDlx() {
        return ExchangeBuilder.directExchange(EventTypes.DLX).durable(true).build();
    }

    @Bean
    public Queue suitabilityResourceQueue() {
        return QueueBuilder.durable(RESOURCE_EVENT_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTypes.DLX)
                .withArgument("x-dead-letter-routing-key", RESOURCE_EVENT_DLQ)
                .build();
    }

    @Bean
    public Queue suitabilityResourceDlq() {
        return QueueBuilder.durable(RESOURCE_EVENT_DLQ).build();
    }

    @Bean
    public Binding suitabilityParcelUpdatedBinding(Queue suitabilityResourceQueue, TopicExchange agriDomainExchange) {
        return BindingBuilder.bind(suitabilityResourceQueue).to(agriDomainExchange).with(EventTypes.PARCEL_UPDATED);
    }

    @Bean
    public Binding suitabilityEnvUpdatedBinding(Queue suitabilityResourceQueue, TopicExchange agriDomainExchange) {
        return BindingBuilder.bind(suitabilityResourceQueue).to(agriDomainExchange).with(EventTypes.ENV_METRIC_UPDATED);
    }

    @Bean
    public Binding suitabilityDlqBinding(Queue suitabilityResourceDlq, DirectExchange agriDomainDlx) {
        return BindingBuilder.bind(suitabilityResourceDlq).to(agriDomainDlx).with(RESOURCE_EVENT_DLQ);
    }
}
