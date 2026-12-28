package com.agri.resource.infrastructure.mq;

import com.agri.contracts.event.EventTypes;
import com.agri.resource.domain.model.EventOutbox;
import com.agri.resource.infrastructure.persistence.mapper.EventOutboxMapper;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.amqp.core.Message;
import org.springframework.amqp.core.MessageBuilder;
import org.springframework.amqp.core.MessageDeliveryMode;
import org.springframework.amqp.rabbit.core.RabbitTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.List;

/**
 * Outbox 定时投递器：补偿失败事件，指数退避重试，超过上限标记失败
 */
@Slf4j
@Component
public class OutboxRelay {

    private final EventOutboxMapper outboxMapper;
    private final RabbitTemplate rabbitTemplate;

    @Value("${agri.resource.outbox.max-retry:10}")
    private int maxRetry;

    public OutboxRelay(EventOutboxMapper outboxMapper, RabbitTemplate rabbitTemplate) {
        this.outboxMapper = outboxMapper;
        this.rabbitTemplate = rabbitTemplate;
    }

    @Scheduled(fixedDelayString = "${agri.resource.outbox.relay-interval-ms:3000}")
    public void relayPending() {
        List<EventOutbox> list = outboxMapper.selectList(new LambdaQueryWrapper<EventOutbox>()
                .eq(EventOutbox::getStatus, 0)
                .and(w -> w.isNull(EventOutbox::getNextRetryTime).or().le(EventOutbox::getNextRetryTime, LocalDateTime.now()))
                .orderByAsc(EventOutbox::getId)
                .last("limit 50"));
        for (EventOutbox outbox : list) {
            dispatch(outbox);
        }
    }

    public void dispatchById(Long outboxId) {
        EventOutbox outbox = outboxMapper.selectById(outboxId);
        if (outbox == null || outbox.getStatus() != 0) {
            return;
        }
        dispatch(outbox);
    }

    private void dispatch(EventOutbox outbox) {
        try {
            Message message = MessageBuilder.withBody(outbox.getPayload().getBytes(StandardCharsets.UTF_8))
                    .setContentType("application/json")
                    .setContentEncoding(StandardCharsets.UTF_8.name())
                    .setMessageId(outbox.getEventId())
                    .setDeliveryMode(MessageDeliveryMode.PERSISTENT)
                    .setHeader("agri_event_id", outbox.getEventId())
                    .setHeader("agri_event_type", outbox.getEventType())
                    .setHeader("agri_trace_id", outbox.getTraceId() == null ? "" : outbox.getTraceId())
                    .build();
            rabbitTemplate.send(EventTypes.EXCHANGE, outbox.getRoutingKey(), message);
            outboxMapper.updateStatus(outbox.getEventId(), 1, outbox.getRetryCount(), null, null);
            log.info("领域事件已投递 eventId={}, type={}, routingKey={}",
                    outbox.getEventId(), outbox.getEventType(), outbox.getRoutingKey());
        } catch (Exception e) {
            int retry = (outbox.getRetryCount() == null ? 0 : outbox.getRetryCount()) + 1;
            int status = retry >= maxRetry ? 2 : 0;
            long delaySeconds = Math.min(300L, 30L * (long) Math.pow(2, Math.min(retry - 1, 3)));
            outboxMapper.updateStatus(outbox.getEventId(), status, retry,
                    truncate(e.getMessage(), 480), LocalDateTime.now().plusSeconds(delaySeconds));
            log.error("领域事件投递失败 eventId={}, retry={}, status={}, err={}",
                    outbox.getEventId(), retry, status, e.getMessage());
        }
    }

    private String truncate(String value, int max) {
        if (value == null) {
            return null;
        }
        return value.length() <= max ? value : value.substring(0, max);
    }
}
