package com.tickflow.order.controller;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.tickflow.common.constant.RedisKeyConstant;
import com.tickflow.common.dto.TicketInfoDTO;
import com.tickflow.common.result.Result;
import com.tickflow.order.entity.TicketOrderDO;
import com.tickflow.order.feign.TicketFeignClient;
import com.tickflow.order.mapper.TicketOrderMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 压测一键重置与三方数据一致性（MySQL 库存 + Redis 库存/已购集合 + 订单表）核账控制器
 */
@RestController
@RequestMapping("/bench")
@RequiredArgsConstructor
public class BenchmarkVerifyController {

    private final TicketOrderMapper ticketOrderMapper;
    private final TicketFeignClient ticketFeignClient;
    private final StringRedisTemplate stringRedisTemplate;

    /**
     * 压测前一键重置：清空该场次测试订单，并将 MySQL 与 Redis 库存恢复为满库存（如 100 张）
     */
    @PostMapping("/reset")
    public Result<Map<String, Object>> reset(@RequestParam(value = "ticketId", defaultValue = "1") Long ticketId) {
        int deletedOrders = ticketOrderMapper.delete(
                new LambdaQueryWrapper<TicketOrderDO>().eq(TicketOrderDO::getTicketId, ticketId));
        Result<Integer> stockResp = ticketFeignClient.resetAndPreheat(ticketId);

        Map<String, Object> res = new LinkedHashMap<>();
        res.put("ticketId", ticketId);
        res.put("deletedOldOrders", deletedOrders);
        res.put("resetFullStock", stockResp == null ? null : stockResp.getData());
        return Result.success(res);
    }

    /**
     * 压测后一键三方对账：核验是否 0 超卖、0 少卖、0 一人多单，以及超时关单后是否 100% 回补一致
     */
    @GetMapping("/summary")
    public Result<Map<String, Object>> summary(@RequestParam(value = "ticketId", defaultValue = "1") Long ticketId) {
        TicketInfoDTO ticket = ticketFeignClient.getTicketInfo(ticketId).getData();
        String stockKey = String.format(RedisKeyConstant.TICKET_STOCK_KEY, ticketId);
        String boughtKey = String.format(RedisKeyConstant.TICKET_BOUGHT_USERS_KEY, ticketId);

        String redisStockStr = stringRedisTemplate.opsForValue().get(stockKey);
        Long redisBoughtCount = stringRedisTemplate.opsForSet().size(boughtKey);

        List<TicketOrderDO> orders = ticketOrderMapper.selectList(
                new LambdaQueryWrapper<TicketOrderDO>().eq(TicketOrderDO::getTicketId, ticketId));
        long distinctUsers = orders.stream().map(TicketOrderDO::getUserId).distinct().count();
        long unpaidCount = orders.stream().filter(o -> Integer.valueOf(TicketOrderDO.STATUS_UNPAID).equals(o.getStatus())).count();
        long paidCount = orders.stream().filter(o -> Integer.valueOf(TicketOrderDO.STATUS_PAID).equals(o.getStatus())).count();
        long closedCount = orders.stream().filter(o -> Integer.valueOf(TicketOrderDO.STATUS_CLOSED_TIMEOUT).equals(o.getStatus())).count();

        Map<String, Object> report = new LinkedHashMap<>();
        report.put("ticketId", ticketId);
        report.put("mysqlTotalStock", ticket == null ? null : ticket.getTotalStock());
        report.put("mysqlAvailableStock", ticket == null ? null : ticket.getAvailableStock());
        report.put("redisStock", redisStockStr == null ? null : Integer.parseInt(redisStockStr));
        report.put("redisBoughtUsersCount", redisBoughtCount);
        report.put("totalOrdersInDb", orders.size());
        report.put("distinctOrderUsersInDb", distinctUsers);
        report.put("unpaidOrders", unpaidCount);
        report.put("paidOrders", paidCount);
        report.put("closedTimeoutOrders", closedCount);
        return Result.success(report);
    }
}
