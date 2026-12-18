package com.tickflow.common.constant;

/**
 * Redis Key 规范常量（使用 database 1 与其他项目隔离）
 */
public final class RedisKeyConstant {

    private RedisKeyConstant() {
    }

    /**
     * JWT 主动注销黑名单（%s 为 jti），TTL 为该 Token 剩余有效期
     */
    public static final String JWT_BLACKLIST_KEY = "tickflow:jwt:blacklist:%s";

    /**
     * 票务剩余库存 Key（%d 为 ticketId）
     */
    public static final String TICKET_STOCK_KEY = "tickflow:ticket:stock:%d";

    /**
     * 票务已购用户集合 Set Key（%d 为 ticketId），用于一人一单校验
     */
    public static final String TICKET_BOUGHT_USERS_KEY = "tickflow:ticket:bought:%d";
}
