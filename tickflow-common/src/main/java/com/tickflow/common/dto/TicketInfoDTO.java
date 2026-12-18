package com.tickflow.common.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * 跨服务票务基础信息 DTO（用于 OpenFeign 调用）
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TicketInfoDTO {

    private Long id;
    private String eventName;
    private String venue;
    private BigDecimal price;
    private Integer totalStock;
    private Integer availableStock;
    private Integer status;
}
