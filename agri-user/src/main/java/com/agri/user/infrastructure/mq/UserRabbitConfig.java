package com.agri.user.infrastructure.mq;

import com.agri.contracts.event.EventTypes;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class UserRabbitConfig {

    @Bean
    public TopicExchange agriUserDomainExchange() {
        return ExchangeBuilder.topicExchange(EventTypes.EXCHANGE).durable(true).build();
    }
}
