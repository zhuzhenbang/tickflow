# TickFlow —— 高并发抢票与延迟关单微服务平台

基于 **JDK 21 + Spring Boot 3.2.5 + Spring Cloud 2023.0.1 + Spring Cloud Alibaba 2023.0.1.0 + Nacos + Spring Cloud Gateway + OpenFeign + Redis Lua + RocketMQ 延迟队列** 构建的分布式高并发抢票微服务系统。

## 模块与端口一览

| 模块名 | 端口 | 核心职责 |
| :--- | :---: | :--- |
| `tickflow-common` | - | 统一返回体、请求头/Redis/MQ 常量、JWT 签发与校验工具（不引入 Web 依赖） |
| `tickflow-gateway` | `8090` | 统一 API 网关、WebFlux 全局鉴权、Redis JWT 黑名单主动失效、身份请求头透传 |
| `tickflow-ticket` | `8091` | 演出票务查询、Redis Lua 一人一单防超卖预扣减、MySQL 乐观锁扣减与回滚 |
| `tickflow-order` | `8092` | 抢票下单、OpenFeign 远程调用票务服务、RocketMQ 延迟消息超时自动关单 |

## 目录说明

- `sql/tickflow_init.sql`：建库建表与初始演出票务样本脚本
- `tickflow-common/`：公共常量、DTO、工具类
- `tickflow-gateway/`：微服务统一网关
- `tickflow-ticket/`：票务与库存微服务
- `tickflow-order/`：订单与延迟关单微服务
