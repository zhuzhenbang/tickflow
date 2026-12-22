package com.tickflow.ticket.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tickflow.ticket.entity.TicketDO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface TicketMapper extends BaseMapper<TicketDO> {

    /**
     * 原子条件扣减票务库存（防超卖兜底）
     */
    @Update("update t_ticket set available_stock = available_stock - 1 where id = #{ticketId} and status = 1 and available_stock > 0")
    int deductStock(@Param("ticketId") Long ticketId);

    /**
     * 原子条件回补票务库存（用于异常补偿与超时关单，防止超回补）
     */
    @Update("update t_ticket set available_stock = available_stock + 1 where id = #{ticketId} and available_stock < total_stock")
    int restoreStock(@Param("ticketId") Long ticketId);

    /**
     * 压测重置：将可用库存恢复为初始总库存
     */
    @Update("update t_ticket set available_stock = total_stock where id = #{ticketId}")
    int resetStockToFull(@Param("ticketId") Long ticketId);
}
