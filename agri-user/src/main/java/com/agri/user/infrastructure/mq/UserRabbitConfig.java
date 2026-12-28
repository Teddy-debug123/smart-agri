package com.agri.user.infrastructure.mq;

import com.agri.contracts.event.EventTypes;
import org.springframework.amqp.core.ExchangeBuilder;
import org.springframework.amqp.core.TopicExchange;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * 用户域只声明交换器：登录态事件供 agri-data / agri-stress / agri-env-forecast / agri-alert 等按需订阅
 */
@Configuration
public class UserRabbitConfig {

    @Bean
    public TopicExchange agriUserDomainExchange() {
        return ExchangeBuilder.topicExchange(EventTypes.EXCHANGE).durable(true).build();
    }
}
