package com.tickflow.order.mq;

import cn.hutool.core.util.StrUtil;
import com.tickflow.common.constant.MqConstant;
import com.tickflow.common.result.Result;
import com.tickflow.order.dto.OrderCloseMsgDTO;
import com.tickflow.order.feign.TicketFeignClient;
import com.tickflow.order.mapper.TicketOrderMapper;
import com.tickflow.order.redis.SeckillStockLuaExecutor;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.apache.rocketmq.spring.annotation.RocketMQMessageListener;
import org.apache.rocketmq.spring.core.RocketMQListener;
import org.springframework.stereotype.Component;

/**
 * RocketMQ 订单超时自动关单消费者（状态机 CAS 幂等关单 + MySQL/Redis 双端库存回补）
 */
@Slf4j
@Component
@RequiredArgsConstructor
@RocketMQMessageListener(topic = MqConstant.ORDER_CLOSE_TOPIC, consumerGroup = MqConstant.ORDER_CLOSE_CONSUMER_GROUP)
public class OrderCloseDelayConsumer implements RocketMQListener<OrderCloseMsgDTO> {

    private final TicketOrderMapper ticketOrderMapper;
    private final TicketFeignClient ticketFeignClient;
    private final SeckillStockLuaExecutor seckillStockLuaExecutor;

    /**
     * 消费延迟关单消息：CAS 状态流转（0 -> 2）成功后，独立回补 MySQL 与 Redis 库存
     */
    @Override
    public void onMessage(OrderCloseMsgDTO msg) {
        if (msg == null || StrUtil.isBlank(msg.getOrderNo()) || msg.getTicketId() == null || msg.getUserId() == null) {
            log.warn("必须传入的信息为空，msg={}", msg);
            return;
        }
        int influencedRows = ticketOrderMapper.markOrderClosedTimeout(msg.getOrderNo());
        if (influencedRows == 0) {
            log.info("该订单已被用户支付或此前已经关闭, orderNo={}", msg.getOrderNo());
            return;
        }
        if (influencedRows == 1) {
            Result<Boolean> restoreDbStock;
            try {
                restoreDbStock = ticketFeignClient.restoreDbStock(msg.getTicketId());
                if (restoreDbStock == null || !Boolean.valueOf(true).equals(restoreDbStock.getData())) {
                    log.error("回补MySQL库存错误(失败)，ticketId={}", msg.getTicketId());
                }
            } catch (Exception e) {
                log.error("回补MySQL库存异常，ticketId={}", msg.getTicketId(), e);
            }

            try {
                boolean rollback = seckillStockLuaExecutor.rollback(msg.getTicketId(), msg.getUserId());
                if (!rollback) {
                    log.error("回补Redis库存错误(失败), ticketId={}, userId={}", msg.getTicketId(), msg.getUserId());
                }
            } catch (Exception e) {
                log.error("回补Redis库存异常，ticketId={}, userId={}", msg.getTicketId(), msg.getUserId(), e);
            }
            log.info("该订单超时未支付，已关单并释放库存成功，msg={}", msg);
        }
    }
}
