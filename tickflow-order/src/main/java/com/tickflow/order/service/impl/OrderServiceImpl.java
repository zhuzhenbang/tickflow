package com.tickflow.order.service.impl;

import cn.hutool.core.util.IdUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tickflow.common.dto.TicketInfoDTO;
import com.tickflow.common.result.Result;
import com.tickflow.order.entity.TicketOrderDO;
import com.tickflow.order.feign.TicketFeignClient;
import com.tickflow.order.mapper.TicketOrderMapper;
import com.tickflow.order.redis.SeckillStockLuaExecutor;
import com.tickflow.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final SeckillStockLuaExecutor seckillStockLuaExecutor;
    private final TicketFeignClient ticketFeignClient;
    private final TicketOrderMapper ticketOrderMapper;

    /**
     * TODO (Day 2 - 独立手写 #3) 高并发抢票下单核心编排与失败补偿
     *
     * 业务需求与边界条件（请独立思考后编码）：
     * 1. 参数校验：userId 或 ticketId 为空时抛出 IllegalArgumentException；
     * 2. Redis 原子预扣减：调用 seckillStockLuaExecutor.tryDeduct(ticketId, userId)，
     *    针对未预热(-1)、重复抢购(-2)、已售罄(0) 分别抛出清晰文案的 IllegalStateException；
     * 3. 远程查票与 DB 扣库存（OpenFeign）：
     *    - 通过 ticketFeignClient.getTicketInfo(ticketId) 拿到票务信息，校验返回成功、数据非空且处于在售状态(status == 1)；
     *    - 通过 ticketFeignClient.deductDbStock(ticketId) 扣减 MySQL 真实库存，若返回 false 说明 DB 已无余票，抛异常；
     * 4. 订单落库：
     *    - 组装 TicketOrderDO（用 IdUtil 生成全局唯一 orderNo，quantity=1，payAmount=票价，status=TicketOrderDO.STATUS_UNPAID）
     *      并写入 t_ticket_order，返回该订单对象；
     * 5. 分布式失败补偿（最核心面试考点！）：
     *    - 思考：第 2 步 Redis 已经扣掉了 1 张库存并记了已购用户；如果第 3 步或第 4 步中途报错（例如 Feign 超时、票已下架、插订单失败），
     *      你应该如何补偿 Redis 库存？如果第 3 步 DB 已经扣成功，但第 4 步插订单失败，又该如何补偿 DB 库存？
     *    - 提示：用一个 boolean 标记 DB 是否已扣减成功，在 catch 块中按需补偿后再把原异常抛出！
     */
    @Override
    public TicketOrderDO seckillCreateOrder(Long userId, Long ticketId) {
        throw new UnsupportedOperationException("请完成 Day 2 TODO: OrderServiceImpl.seckillCreateOrder");
    }

    @Override
    public List<TicketOrderDO> listMyOrders(Long userId) {
        return ticketOrderMapper.selectList(
                new LambdaQueryWrapper<TicketOrderDO>()
                        .eq(TicketOrderDO::getUserId, userId)
                        .orderByDesc(TicketOrderDO::getId));
    }
}
