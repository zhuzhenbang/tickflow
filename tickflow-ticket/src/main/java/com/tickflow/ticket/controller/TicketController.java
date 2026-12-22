package com.tickflow.ticket.controller;

import com.tickflow.common.constant.HeaderConstant;
import com.tickflow.common.dto.TicketInfoDTO;
import com.tickflow.common.result.Result;
import com.tickflow.ticket.service.TicketService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * 票务服务控制器（对外公开查票/预热 + 对内供 OpenFeign 扣减/回补库存）
 */
@RestController
@RequestMapping("/api/tickets")
@RequiredArgsConstructor
public class TicketController {

    private final TicketService ticketService;

    @GetMapping("/public/ping")
    public Result<String> ping() {
        return Result.success("tickflow-ticket pong");
    }

    @GetMapping("/me")
    public Result<Map<String, Object>> currentUser(
            @RequestHeader(value = HeaderConstant.USER_ID, required = false) String userId,
            @RequestHeader(value = HeaderConstant.USERNAME, required = false) String username) {
        Map<String, Object> info = new LinkedHashMap<>();
        info.put("userId", userId);
        info.put("username", username);
        info.put("fromService", "tickflow-ticket:8091");
        return Result.success(info);
    }

    /**
     * 公开查票接口（网关白名单放行）
     */
    @GetMapping("/public/{ticketId}")
    public Result<TicketInfoDTO> getTicketInfo(@PathVariable("ticketId") Long ticketId) {
        return Result.success(ticketService.getTicketInfo(ticketId));
    }

    /**
     * 将 MySQL 剩余库存预热到 Redis（抢票/压测前调用一次）
     */
    @PostMapping("/public/{ticketId}/preheat")
    public Result<Integer> preheatStock(@PathVariable("ticketId") Long ticketId) {
        return Result.success(ticketService.preheatStock(ticketId));
    }

    /**
     * 内部扣减 MySQL 库存接口（供 tickflow-order 通过 OpenFeign 调用）
     */
    @PostMapping("/internal/{ticketId}/deduct")
    public Result<Boolean> deductDbStock(@PathVariable("ticketId") Long ticketId) {
        return Result.success(ticketService.deductDbStock(ticketId));
    }

    /**
     * 内部回补 MySQL 库存接口（供异常补偿或超时关单通过 OpenFeign 调用）
     */
    @PostMapping("/internal/{ticketId}/restore")
    public Result<Boolean> restoreDbStock(@PathVariable("ticketId") Long ticketId) {
        return Result.success(ticketService.restoreDbStock(ticketId));
    }

    @PostMapping("/internal/{ticketId}/reset")
    public Result<Integer> resetAndPreheat(@PathVariable("ticketId") Long ticketId) {
        return Result.success(ticketService.resetAndPreheat(ticketId));
    }
}
