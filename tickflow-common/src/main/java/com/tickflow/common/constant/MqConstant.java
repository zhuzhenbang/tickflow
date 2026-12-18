package com.tickflow.common.constant;

/**
 * RocketMQ Topic 与消费组常量
 */
public final class MqConstant {

    private MqConstant() {
    }

    public static final String ORDER_CLOSE_TOPIC = "tickflow-order-close-topic";
    public static final String ORDER_CLOSE_CONSUMER_GROUP = "tickflow-order-close-consumer-group";
}
