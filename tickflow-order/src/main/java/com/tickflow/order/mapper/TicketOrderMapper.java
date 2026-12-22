package com.tickflow.order.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tickflow.order.entity.TicketOrderDO;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

public interface TicketOrderMapper extends BaseMapper<TicketOrderDO> {

    /**
     * 状态机 CAS 支付更新（仅待支付且归属本人可流转为已支付）
     */
    @Update("update t_ticket_order set status = 1, pay_time = NOW() where order_no = #{orderNo} and user_id = #{userId} and status = 0")
    int markOrderPaid(@Param("orderNo") String orderNo, @Param("userId") Long userId);

    /**
     * 状态机 CAS 超时关单更新（仅待支付订单可流转为超时关闭，与支付互斥）
     */
    @Update("update t_ticket_order set status = 2, close_time = NOW() where order_no = #{orderNo} and status = 0")
    int markOrderClosedTimeout(@Param("orderNo") String orderNo);
}
