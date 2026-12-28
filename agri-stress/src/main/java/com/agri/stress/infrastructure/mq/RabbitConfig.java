package com.agri.stress.infrastructure.mq;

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
 * RabbitMQ 拓扑：订阅资源域环境时序事件，发布胁迫域事件
 */
@Configuration
public class RabbitConfig {

    public static final String ENV_EVENT_QUEUE = "agri.stress.env.queue";
    public static final String ENV_EVENT_DLQ = "agri.stress.env.dlq";

    @Bean
    public TopicExchange agriStressDomainExchange() {
        return ExchangeBuilder.topicExchange(EventTypes.EXCHANGE).durable(true).build();
    }

    @Bean
    public DirectExchange agriStressDomainDlx() {
        return ExchangeBuilder.directExchange(EventTypes.DLX).durable(true).build();
    }

    @Bean
    public Queue stressEnvQueue() {
        return QueueBuilder.durable(ENV_EVENT_QUEUE)
                .withArgument("x-dead-letter-exchange", EventTypes.DLX)
                .withArgument("x-dead-letter-routing-key", ENV_EVENT_DLQ)
                .build();
    }

    @Bean
    public Queue stressEnvDlq() {
        return QueueBuilder.durable(ENV_EVENT_DLQ).build();
    }

    @Bean
    public Binding stressEnvBinding(Queue stressEnvQueue, TopicExchange agriStressDomainExchange) {
        return BindingBuilder.bind(stressEnvQueue).to(agriStressDomainExchange).with(EventTypes.ENV_METRIC_UPDATED);
    }

    @Bean
    public Binding stressDlqBinding(Queue stressEnvDlq, DirectExchange agriStressDomainDlx) {
        return BindingBuilder.bind(stressEnvDlq).to(agriStressDomainDlx).with(ENV_EVENT_DLQ);
    }
}
