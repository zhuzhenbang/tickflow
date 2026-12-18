package com.tickflow.ticket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tickflow.ticket.entity.TicketDO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface TicketMapper extends BaseMapper<TicketDO> {

    /**
     * TODO (Day 2 - 独立手写 #1) 原子条件扣减票务库存（防超卖兜底）：
     * 需求要求：
     * 1. 目标表：t_ticket，针对指定 ticketId 将 available_stock 减 1；
     * 2. 必须同时满足：记录在售（status = 1）且剩余库存大于 0，避免并发下扣成负数；
     * 3. 返回值为 MySQL 受影响行数（1 表示扣减成功，0 表示已售罄或已下架）。
     */
    @Update("/* 请替换为你自己写的防超卖 UPDATE SQL */ SELECT 1")
    int deductStock(@Param("ticketId") Long ticketId);

    /**
     * TODO (Day 2 - 独立手写 #1) 原子条件回补票务库存（用于异常补偿与超时关单）：
     * 需求要求：
     * 1. 目标表：t_ticket，针对指定 ticketId 将 available_stock 加 1；
     * 2. 必须加安全边界条件：剩余库存严格小于总库存 total_stock（防止异常重试导致库存超回补）；
     * 3. 返回值为 MySQL 受影响行数。
     */
    @Update("/* 请替换为你自己写的防超回补 UPDATE SQL */ SELECT 1")
    int restoreStock(@Param("ticketId") Long ticketId);
}
