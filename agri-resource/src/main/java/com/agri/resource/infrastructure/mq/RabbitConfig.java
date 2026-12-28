package com.agri.resource.infrastructure.mq;

import com.agri.contracts.event.EventTypes;
import org.springframework.amqp.core.Binding;
import org.springframework.amqp.core.BindingBuilder;
import org.springframework.amqp.core.Queue;
import org.springframework.amqp.core.QueueBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.amqp.core.DirectExchange;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * RabbitMQ 领域事件拓扑：topic 交换器 + 业务队列 + 死信队列
 */
@Configuration
public class RabbitConfig {

    public static final String RESULT_QUEUE = "agri.resource.suitability.queue";
    public static final String RESULT_DLQ = "agri.resource.suitability.dlq";

    @Bean
    public TopicExchange agriDomainExchange() {
        return ExchangeBuilder.topicExchange(EventTypes.EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange agriDomainDlx() {
        return ExchangeBuilder.directExchange(EventTypes.DLX).durable(true).build();
    }

    @Bean
    public Queue resourceResultQueue() {
        return QueueBuilder.durable(RESULT_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTypes.DLX)
                .withArgument("x-dead-letter-routing-key", RESULT_DLQ)
                .build();
    }

    @Bean
    public Queue resourceResultDlq() {
        return QueueBuilder.durable(RESULT_DLQ).build();
    }

    @Bean
    public Binding resourceEvaluatedBinding(Queue resourceResultQueue, TopicExchange agriDomainExchange) {
        return BindingBuilder.bind(resourceResultQueue).to(agriDomainExchange).with(EventTypes.SUITABILITY_EVALUATED);
    }

    @Bean
    public Binding resourceRiskBinding(Queue resourceResultQueue, TopicExchange agriDomainExchange) {
        return BindingBuilder.bind(resourceResultQueue).to(agriDomainExchange).with(EventTypes.RISK_WARNING);
    }

    @Bean
    public Binding resourceDlqBinding(Queue resourceResultDlq, DirectExchange agriDomainDlx) {
        return BindingBuilder.bind(resourceResultDlq).to(agriDomainDlx).with(RESULT_DLQ);
    }
}
