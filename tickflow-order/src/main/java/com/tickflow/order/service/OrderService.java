package com.tickflow.order.service;

import com.tickflow.order.entity.TicketOrderDO;

import java.util.List;

public interface OrderService {

    TicketOrderDO seckillCreateOrder(Long userId, Long ticketId);

    void payOrder(Long userId, String orderNo);

    List<TicketOrderDO> listMyOrders(Long userId);
}
