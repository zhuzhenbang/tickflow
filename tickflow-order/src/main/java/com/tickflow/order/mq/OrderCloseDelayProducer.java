package com.tickflow.order.mq;

import com.tickflow.common.constant.MqConstant;
import com.tickflow.order.dto.OrderCloseMsgDTO;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.client.producer.SendResult;
import org.apache.rocketmq.spring.core.RocketMQTemplate;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.messaging.Message;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Component;

/**
 * RocketMQ 订单超时延迟消息生产者
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderCloseDelayProducer {

    private final RocketMQTemplate rocketMQTemplate;

    @Value("${tickflow.order.close-delay-level:4}")
    private int closeDelayLevel;

    /**
     * 发送延迟关单消息（默认 level=4 即 30 秒后投递，便于本地联调验证）
     */
    public void sendDelayCloseMessage(String orderNo, Long userId, Long ticketId) {
        OrderCloseMsgDTO payload = OrderCloseMsgDTO.builder()
                .orderNo(orderNo)
                .userId(userId)
                .ticketId(ticketId)
                .build();
        Message<OrderCloseMsgDTO> message = MessageBuilder.withPayload(payload).build();
        SendResult sendResult = rocketMQTemplate.syncSend(
                MqConstant.ORDER_CLOSE_TOPIC,
                message,
                3000L,
                closeDelayLevel);
        log.info("【延迟关单消息已投递】orderNo={}, delayLevel={}, msgId={}, status={}",
                orderNo, closeDelayLevel, sendResult.getMsgId(), sendResult.getSendStatus());
    }
}
