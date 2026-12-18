package com.tickflow.order.service;

import com.tickflow.order.entity.TicketOrderDO;

import java.util.List;

public interface OrderService {

    TicketOrderDO seckillCreateOrder(Long userId, Long ticketId);

    List<TicketOrderDO> listMyOrders(Long userId);
}
