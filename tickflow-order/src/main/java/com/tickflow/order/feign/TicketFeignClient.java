package com.tickflow.order.feign;

import com.tickflow.common.dto.TicketInfoDTO;
import com.tickflow.common.result.Result;
import org.springframework.cloud.openfeign.FeignClient;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;

/**
 * 票务服务 OpenFeign 客户端（通过 Nacos 服务发现自动负载均衡调用 tickflow-ticket）
 */
@FeignClient(name = "tickflow-ticket")
public interface TicketFeignClient {

    @GetMapping("/api/tickets/public/{ticketId}")
    Result<TicketInfoDTO> getTicketInfo(@PathVariable("ticketId") Long ticketId);

    @PostMapping("/api/tickets/internal/{ticketId}/deduct")
    Result<Boolean> deductDbStock(@PathVariable("ticketId") Long ticketId);

    @PostMapping("/api/tickets/internal/{ticketId}/restore")
    Result<Boolean> restoreDbStock(@PathVariable("ticketId") Long ticketId);

    @PostMapping("/api/tickets/internal/{ticketId}/reset")
    Result<Integer> resetAndPreheat(@PathVariable("ticketId") Long ticketId);
}
