package com.tickflow.ticket.service.impl;

import com.tickflow.common.constant.RedisKeyConstant;
import com.tickflow.common.dto.TicketInfoDTO;
import com.tickflow.ticket.entity.TicketDO;
import com.tickflow.ticket.mapper.TicketMapper;
import com.tickflow.ticket.service.TicketService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

@Slf4j
@Service
@RequiredArgsConstructor
public class TicketServiceImpl implements TicketService {

    private final TicketMapper ticketMapper;
    private final StringRedisTemplate stringRedisTemplate;

    @Override
    public TicketInfoDTO getTicketInfo(Long ticketId) {
        TicketDO ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new IllegalArgumentException("票务场次不存在，ticketId=" + ticketId);
        }
        return TicketInfoDTO.builder()
                .id(ticket.getId())
                .eventName(ticket.getEventName())
                .venue(ticket.getVenue())
                .price(ticket.getPrice())
                .totalStock(ticket.getTotalStock())
                .availableStock(ticket.getAvailableStock())
                .status(ticket.getStatus())
                .build();
    }

    @Override
    public Integer preheatStock(Long ticketId) {
        TicketDO ticket = ticketMapper.selectById(ticketId);
        if (ticket == null) {
            throw new IllegalArgumentException("票务场次不存在，ticketId=" + ticketId);
        }
        String stockKey = String.format(RedisKeyConstant.TICKET_STOCK_KEY, ticketId);
        String boughtKey = String.format(RedisKeyConstant.TICKET_BOUGHT_USERS_KEY, ticketId);

        stringRedisTemplate.opsForValue().set(stockKey, String.valueOf(ticket.getAvailableStock()));
        stringRedisTemplate.delete(boughtKey);
        log.info("【库存预热完成】ticketId={}, stockKey={}, availableStock={}",
                ticketId, stockKey, ticket.getAvailableStock());
        return ticket.getAvailableStock();
    }

    @Override
    public boolean deductDbStock(Long ticketId) {
        int rows = ticketMapper.deductStock(ticketId);
        log.info("【DB 扣减库存】ticketId={}, affectedRows={}", ticketId, rows);
        return rows > 0;
    }

    @Override
    public boolean restoreDbStock(Long ticketId) {
        int rows = ticketMapper.restoreStock(ticketId);
        log.info("【DB 回补库存】ticketId={}, affectedRows={}", ticketId, rows);
        return rows > 0;
    }

    @Override
    public Integer resetAndPreheat(Long ticketId) {
        ticketMapper.resetStockToFull(ticketId);
        return preheatStock(ticketId);
    }
}
