package com.tickflow.order.redis;

import com.tickflow.common.constant.RedisKeyConstant;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.core.io.ClassPathResource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.DefaultRedisScript;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Redis Lua 抢票预扣减与回滚执行器
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class SeckillStockLuaExecutor {

    public static final long CODE_NOT_PREHEATED = -1L;
    public static final long CODE_DUPLICATE_ORDER = -2L;
    public static final long CODE_SOLD_OUT = 0L;
    public static final long CODE_SUCCESS = 1L;

    private final StringRedisTemplate stringRedisTemplate;

    private DefaultRedisScript<Long> deductScript;
    private DefaultRedisScript<Long> rollbackScript;

    @PostConstruct
    public void init() {
        deductScript = new DefaultRedisScript<>();
        deductScript.setLocation(new ClassPathResource("lua/seckill_deduct.lua"));
        deductScript.setResultType(Long.class);

        rollbackScript = new DefaultRedisScript<>();
        rollbackScript.setLocation(new ClassPathResource("lua/seckill_rollback.lua"));
        rollbackScript.setResultType(Long.class);
    }

    /**
     * 原子预扣减库存 + 一人一单校验
     *
     * @return -1 未预热 | -2 重复抢购 | 0 已售罄 | 1 扣减成功
     */
    public long tryDeduct(Long ticketId, Long userId) {
        String stockKey = String.format(RedisKeyConstant.TICKET_STOCK_KEY, ticketId);
        String boughtKey = String.format(RedisKeyConstant.TICKET_BOUGHT_USERS_KEY, ticketId);
        Long code = stringRedisTemplate.execute(
                deductScript,
                List.of(stockKey, boughtKey),
                String.valueOf(userId));
        return code == null ? CODE_NOT_PREHEATED : code;
    }

    /**
     * 幂等回滚 Redis 抢票资格与库存（用于下游建单失败或超时关单补偿）
     */
    public boolean rollback(Long ticketId, Long userId) {
        String stockKey = String.format(RedisKeyConstant.TICKET_STOCK_KEY, ticketId);
        String boughtKey = String.format(RedisKeyConstant.TICKET_BOUGHT_USERS_KEY, ticketId);
        Long res = stringRedisTemplate.execute(
                rollbackScript,
                List.of(stockKey, boughtKey),
                String.valueOf(userId));
        boolean rolledBack = Long.valueOf(1L).equals(res);
        log.info("【Redis 抢票回滚】ticketId={}, userId={}, rolledBack={}", ticketId, userId, rolledBack);
        return rolledBack;
    }
}
