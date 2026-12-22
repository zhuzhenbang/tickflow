package com.tickflow.order.controller;

import com.tickflow.common.constant.HeaderConstant;
import com.tickflow.common.result.Result;
import com.tickflow.order.entity.TicketOrderDO;
import com.tickflow.order.service.OrderService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 抢票订单控制器（从 Gateway 透传头获取当前用户身份，调用高并发抢票与支付链路）
 */
@RestController
@RequestMapping("/api/orders")
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;

    @PostMapping("/seckill")
    public Result<TicketOrderDO> seckill(
            @RequestHeader(HeaderConstant.USER_ID) Long userId,
            @RequestParam("ticketId") Long ticketId) {
        return Result.success(orderService.seckillCreateOrder(userId, ticketId));
    }

    /**
     * 模拟订单支付接口（状态机 CAS：仅待支付订单可支付成功，与延迟关单互斥）
     */
    @PostMapping("/{orderNo}/pay")
    public Result<String> pay(
            @RequestHeader(HeaderConstant.USER_ID) Long userId,
            @PathVariable("orderNo") String orderNo) {
        orderService.payOrder(userId, orderNo);
        return Result.success("支付成功，出票完成");
    }

    @GetMapping("/my")
    public Result<List<TicketOrderDO>> myOrders(
            @RequestHeader(HeaderConstant.USER_ID) Long userId) {
        return Result.success(orderService.listMyOrders(userId));
    }
}
