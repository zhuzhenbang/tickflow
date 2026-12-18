package com.tickflow.ticket.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("t_ticket")
public class TicketDO {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String eventName;
    private String venue;
    private LocalDateTime showTime;
    private BigDecimal price;
    private Integer totalStock;
    private Integer availableStock;
    private Integer version;
    private Integer status;
    private LocalDateTime createTime;
    private LocalDateTime updateTime;
}
