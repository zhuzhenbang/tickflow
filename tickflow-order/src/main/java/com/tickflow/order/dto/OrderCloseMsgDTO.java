package com.tickflow.order.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 订单超时自动关单延迟消息载荷
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class OrderCloseMsgDTO {

    private String orderNo;
    private Long userId;
    private Long ticketId;
}
