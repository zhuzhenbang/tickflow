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
     * 高并发抢票下单：Redis Lua 原子预扣减 -> OpenFeign 扣减 DB 库存 -> 订单落库 -> 异常补偿回滚
     */
    @Override
    public TicketOrderDO seckillCreateOrder(Long userId, Long ticketId) {
        if (userId == null || ticketId == null) {
            throw new IllegalArgumentException("userId 和 ticketId 不能为空");
        }

        // 1. Redis Lua 原子预扣减库存 + 一人一单校验
        long tryDeduct = seckillStockLuaExecutor.tryDeduct(ticketId, userId);
        if (tryDeduct == SeckillStockLuaExecutor.CODE_NOT_PREHEATED) {
            throw new IllegalStateException("该票库存未预热");
        }
        if (tryDeduct == SeckillStockLuaExecutor.CODE_DUPLICATE_ORDER) {
            throw new IllegalStateException("你已下过一单，请勿重复抢购");
        }
        if (tryDeduct == SeckillStockLuaExecutor.CODE_SOLD_OUT) {
            throw new IllegalStateException("该票已售罄");
        }
        if (tryDeduct != SeckillStockLuaExecutor.CODE_SUCCESS) {
            throw new IllegalStateException("抢票资格校验异常");
        }

        // 2. OpenFeign 查票并扣减 MySQL 库存 + 创建订单，失败则执行独立补偿回滚
        boolean dbDeducted = false;
        try {
            Result<TicketInfoDTO> ticketInfo = ticketFeignClient.getTicketInfo(ticketId);
            if (ticketInfo == null || !Integer.valueOf(200).equals(ticketInfo.getCode())
                    || ticketInfo.getData() == null
                    || !Integer.valueOf(1).equals(ticketInfo.getData().getStatus())) {
                throw new IllegalStateException("票务信息不可用或已下架");
            }

            Result<Boolean> deductDbStock = ticketFeignClient.deductDbStock(ticketId);
            if (deductDbStock == null || !Boolean.TRUE.equals(deductDbStock.getData())) {
                throw new IllegalStateException("该票已售罄");
            }
            dbDeducted = true;

            TicketOrderDO ticketOrderDO = new TicketOrderDO();
            ticketOrderDO.setQuantity(1);
            ticketOrderDO.setOrderNo(IdUtil.fastSimpleUUID());
            ticketOrderDO.setPayAmount(ticketInfo.getData().getPrice());
            ticketOrderDO.setStatus(TicketOrderDO.STATUS_UNPAID);
            ticketOrderDO.setUserId(userId);
            ticketOrderDO.setTicketId(ticketId);
            ticketOrderMapper.insert(ticketOrderDO);
            return ticketOrderDO;
        } catch (Exception e) {
            try {
                seckillStockLuaExecutor.rollback(ticketId, userId);
            } catch (Exception e1) {
                log.error("Redis回滚补偿失败，需人工/定时任务对账：ticketId={}, userId={}", ticketId, userId, e1);
            }
            if (dbDeducted) {
                try {
                    ticketFeignClient.restoreDbStock(ticketId);
                } catch (Exception e1) {
                    log.error("DB回补补偿失败，需人工/定时任务对账：ticketId={}, userId={}", ticketId, userId, e1);
                }
            }
            throw e;
        }
    }

    @Override
    public List<TicketOrderDO> listMyOrders(Long userId) {
        return ticketOrderMapper.selectList(
                new LambdaQueryWrapper<TicketOrderDO>()
                        .eq(TicketOrderDO::getUserId, userId)
                        .orderByDesc(TicketOrderDO::getId));
    }
}
