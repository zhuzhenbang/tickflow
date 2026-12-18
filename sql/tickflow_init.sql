CREATE DATABASE IF NOT EXISTS tickflow DEFAULT CHARACTER SET utf8mb4 COLLATE utf8mb4_unicode_ci;
USE tickflow;

-- 1. 演出票务库存表
CREATE TABLE IF NOT EXISTS `t_ticket` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '票务ID',
  `event_name` varchar(128) NOT NULL COMMENT '演出名称',
  `venue` varchar(128) NOT NULL COMMENT '演出场馆',
  `show_time` datetime NOT NULL COMMENT '演出时间',
  `price` decimal(10,2) NOT NULL COMMENT '单张票价',
  `total_stock` int NOT NULL COMMENT '总库存',
  `available_stock` int NOT NULL COMMENT '剩余可用库存',
  `version` int NOT NULL DEFAULT '0' COMMENT '乐观锁版本号',
  `status` tinyint NOT NULL DEFAULT '1' COMMENT '状态：1售卖中 0下架',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='演出票务库存表';

INSERT IGNORE INTO `t_ticket` (`id`, `event_name`, `venue`, `show_time`, `price`, `total_stock`, `available_stock`, `version`, `status`)
VALUES
  (1, '周杰伦嘉年华巡回演唱会', '上海体育场', DATE_ADD(NOW(), INTERVAL 30 DAY), 880.00, 100, 100, 0, 1),
  (2, '跨年狂欢音乐节', '杭州奥体中心', DATE_ADD(NOW(), INTERVAL 15 DAY), 380.00, 500, 500, 0, 1);

-- 2. 抢票订单表
CREATE TABLE IF NOT EXISTS `t_ticket_order` (
  `id` bigint NOT NULL AUTO_INCREMENT COMMENT '主键ID',
  `order_no` varchar(64) NOT NULL COMMENT '全局唯一订单号',
  `user_id` bigint NOT NULL COMMENT '下单用户ID',
  `ticket_id` bigint NOT NULL COMMENT '票务ID',
  `quantity` int NOT NULL DEFAULT '1' COMMENT '购买数量（限购1张）',
  `pay_amount` decimal(10,2) NOT NULL COMMENT '应付金额',
  `status` tinyint NOT NULL DEFAULT '0' COMMENT '订单状态：0待支付 1已支付 2超时已关闭',
  `pay_time` datetime DEFAULT NULL COMMENT '支付时间',
  `close_time` datetime DEFAULT NULL COMMENT '关单时间',
  `create_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP COMMENT '创建时间',
  `update_time` datetime NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP COMMENT '更新时间',
  PRIMARY KEY (`id`),
  UNIQUE KEY `uk_order_no` (`order_no`),
  KEY `idx_user_ticket_status` (`user_id`, `ticket_id`, `status`),
  KEY `idx_status_create_time` (`status`, `create_time`)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='抢票订单表';
