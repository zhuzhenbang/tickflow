package com.tickflow.ticket.service;

import com.tickflow.common.dto.TicketInfoDTO;

public interface TicketService {

    TicketInfoDTO getTicketInfo(Long ticketId);

    /**
     * 将 MySQL 中的剩余库存预热到 Redis，并清空历史已购集合，便于开始新一轮抢票或压测
     */
    Integer preheatStock(Long ticketId);

    boolean deductDbStock(Long ticketId);

    boolean restoreDbStock(Long ticketId);

    Integer resetAndPreheat(Long ticketId);
}
