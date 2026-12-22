# TickFlow —— 基于 Spring Cloud Alibaba 的高并发抢票、延迟关单与 RAG 智能客服微服务平台

基于 **JDK 21 + Spring Boot 3.2.5 + Spring Cloud 2023.0.1 + Spring Cloud Alibaba 2023.0.1.0 + Nacos + Spring Cloud Gateway + OpenFeign + MySQL 8.0 + Redis Lua + RocketMQ 4.x + DeepSeek RAG** 构建的分布式演出抢票微服务系统。

项目围绕高并发票务交易场景的核心分布式难题构建：**WebFlux 网关统一鉴权与 JWT 主动拉黑**、**Redis Lua + MySQL 条件更新双重防超卖与一人一单**、**跨服务失败独立补偿回滚**、**RocketMQ 延迟队列超时关单与状态机 CAS 防并发冲突**，以及**基于 BM25 标题感知切片与实时订单融合的防幻觉 RAG 退改签智能客服**。

---

## 一、 微服务划分与核心技术栈

| 模块名 | 端口 | 核心技术与职责 |
| :--- | :---: | :--- |
| `tickflow-common` | - | 统一响应体、跨服务 DTO、常量规范、Hutool HS256 JWT 工具（零 Web 依赖，兼容 WebFlux 与 Servlet） |
| `tickflow-gateway` | `8090` | Spring Cloud Gateway（Reactor Netty）、Nacos 动态负载均衡路由、非阻塞 Redis 黑名单校验、防伪造身份头透传 |
| `tickflow-ticket` | `8091` | MySQL 8.0 票务库存管理、Redis 库存预热、防超卖/防超回补原子条件更新、内部库存扣减与回补 RPC 接口 |
| `tickflow-order` | `8092` | Redis Lua 原子预扣减与幂等回滚、OpenFeign 跨服务编排、RocketMQ 延迟自动关单、状态机 CAS 支付、BM25 + DeepSeek RAG 退改签客服 |

---

## 二、 微服务系统架构图

```mermaid
flowchart TD
    Client["用户 / JMeter 压测集群"]

    subgraph GatewayLayer["统一网关层 tickflow-gateway :8090 (WebFlux)"]
        GW1["白名单路由放行 (/auth/login, /api/tickets/public/**)"]
        GW2["AuthGlobalFilter: JWT 验签 + Reactive Redis 黑名单校验"]
        GW3["清理同名伪造头 -> 注入 X-User-Id / X-Username -> LoadBalancer 转发"]
        GW1 --> GW2 --> GW3
    end

    subgraph OrderService["订单与智能客服微服务 tickflow-order :8092"]
        O1["抢票下单: Redis Lua 原子校验 (库存预热 / 一人一单 / 预扣库存)"]
        O2["订单落库 t_ticket_order + 失败双端独立 try-catch 补偿回滚"]
        O3["支付接口: 状态机 CAS 更新 (0 待支付 -> 1 已支付, 防水平越权)"]
        O4["延迟关单消费者: 状态机 CAS (0 -> 2) 幂等关单 + 双端库存回补"]
        RAG1["RAG 退改签客服: Markdown 二级标题切片 + BM25 Top-K 阈值检索"]
        RAG2["零命中短路拒答 / 融合用户实时订单上下文 + DeepSeek (temp=0.1)"]
    end

    subgraph TicketService["票务库存微服务 tickflow-ticket :8091"]
        T1["库存预热 -> Redis DB1"]
        T2["原子条件扣减 (status=1 AND available_stock > 0)"]
        T3["原子条件回补 (available_stock < total_stock)"]
    end

    Redis[("Redis (JWT 黑名单 / 抢票库存 / 已购 Set)")]
    MQ["RocketMQ 延迟队列 (tickflow-order-close-topic)"]
    MySQL[("MySQL 8.0 (t_ticket / t_ticket_order)")]

    Client --> GW1
    GW2 <--> Redis
    GW3 --> O1
    GW3 --> O3
    GW3 --> RAG1
    GW3 --> T1
    O1 <--> Redis
    O1 -- "OpenFeign 同步扣减" --> T2
    O1 --> O2
    O2 --> MySQL
    O2 -. "投递延迟消息 (独立降级不回滚主单)" .-> MQ
    MQ --> O4
    O4 -- "OpenFeign 回补 DB" --> T3
    O4 <--> Redis
    T2 --> MySQL
    T3 --> MySQL
    RAG1 --> RAG2
```

---

## 三、 五大核心分布式与 AI 工程亮点

1. **WebFlux 非阻塞网关统一鉴权与 JWT 秒级主动失效**（`JwtUtil`、`AuthController`、`AuthGlobalFilter`）
   - 签发 JWT 时注入全局唯一令牌标识 `jti`；用户注销时将 `jti` 写入 Redis 黑名单，**TTL 精确设为该 Token 剩余有效秒数**，兼顾无状态验签性能与主动踢人能力；
   - 网关过滤器全程基于 `ReactiveStringRedisTemplate` + `Mono.flatMap` 响应式非阻塞执行，严禁 `.block()` 卡死 Netty 事件循环线程；向下游注入 `X-User-Id` 前主动剥离外部同名请求头，杜绝身份伪造，且支付 SQL 强制校验 `user_id` 防止水平越权（IDOR）。
2. **Redis Lua + MySQL 条件更新双重防超卖与跨服务补偿**（`seckill_deduct.lua`、`seckill_rollback.lua`、`OrderServiceImpl`、`TicketMapper`）
   - **第一层（Redis Lua 内存护盾）**：单脚本原子完成库存预热检查、`SISMEMBER` 一人一单判重、`DECR` 预扣库存与 `SADD` 写入已购集合，在内存层挡掉 99% 售罄后与重复点击流量；
   - **第二层（MySQL 最终底线）**：OpenFeign 调用票务服务执行 `available_stock > 0` 原子条件扣减，死守数据库库存不为负；
   - **异常独立补偿**：若下游 Feign 超时或订单落库失败，通过各自独立的 `try-catch` 幂等回滚 Redis（校验 `SISMEMBER` 后才 `SREM + INCR`）与回补 MySQL（限定 `available_stock < total_stock`），避免单边补偿异常互相阻断造成“少卖”。
3. **RocketMQ 延迟关单与并发状态机 CAS 幂等设计**（`OrderCloseDelayProducer`、`OrderCloseDelayConsumer`、`TicketOrderMapper`）
   - 下单落库后投递 RocketMQ 延迟消息（独立 `try-catch` 告警降级，防止 MQ 瞬时抖动误回滚已成交订单）；
   - 针对“最后一秒用户支付与延迟关单同时到达”的经典并发冲突，通过数据库行锁状态机 CAS（支付 `0 -> 1` 与关单 `0 -> 2` 均限定 `WHERE status = 0`）实现严格互斥；关单消费者**仅在 CAS 影响行数 `== 1` 时触发双端库存回补**，顺手解决 MQ 重复投递的消费幂等性。
4. **网关/多网卡真实连接治理优化**
   - 显式对齐上游 Spring Cloud Gateway 连接池 `max-idle-time: 15s` 小于下游 Tomcat `keep-alive-timeout: 30s`，并配置 Nacos 网卡绑定与 HTTP 客户端空闲断连透明重试，根治多虚拟网卡误注册轮询超时与半关闭死连接报错。
5. **零向量库依赖的轻量 RAG 智能退改签客服**（`RagKnowledgeIndex`、`ChineseTokenizer`、`RagCustomerService`、`DeepSeekChatClient`）
   - **标题感知切片 + BM25 检索**：针对包含大量精确天数、百分比与场次名的票务规则手册，按 Markdown 二级标题语义完整切分，基于中文 2-gram + 特征单字实现标准 **BM25（IDF 逆文档频率 + TF 长度归一化）** Top-3 检索；
   - **五重防幻觉闭环**：① 语义完整切片防规则截断；② BM25 最低相关性阈值（`1.8`）过滤噪音；③ **检索 0 命中代码层短路直接拒答**（零 Token 消耗、100% 零幻觉）；④ 融合当前登录用户实时订单状态与 `temperature=0.1` 低温度强约束 Prompt；⑤ 返回命中的官方条款标题列表 `references` 实现可解释溯源。

---

## 四、 JMeter 真实压测报告（一致性核验 + 微服务全链路吞吐）

### 1. 200 独立用户整点脉冲抢 100 张票 + 连击刷单 + 30 秒并发超时关单一致性实测
> **测试方案**（`benchmark/01_seckill_200users_100tickets.jmx`）：200 个独立虚拟用户（`userId: 10001~10200`）各自经网关登录签发真实 JWT，通过 JMeter **`SyncTimer`（200 人集合点发令枪）** 在同一毫秒冲击 `POST /api/orders/seckill?ticketId=1` 争抢 100 张周杰伦演唱会门票，且每人紧接着发起第 2 次重复抢购（共 600 次网关请求），分别在**抢购结束瞬间**与 **35 秒延迟关单触发后**采集三方对账快照。

| 核验指标 | 初始状态 | 200 人脉冲开抢 + 连击后瞬间 | 35 秒 RocketMQ 自动超时关单后 | 一致性结论 |
| :--- | :---: | :---: | :---: | :--- |
| **MySQL `available_stock`** | 100 | **0** | **100** | **0 超卖、0 少卖、100% 精准回补** |
| **Redis `ticket:stock:1`** | 100 | **0** | **100** | **双端库存全程严格一致** |
| **Redis 已购集合人数** | 0 | **100** | **0** | **超时关单后限购资格完整释放** |
| **MySQL 订单总行数** | 0 | **100** | **100** | **无任何多余脏单** |
| **下单去重用户数 (`DISTINCT user_id`)** | 0 | **100** | **100** | **0 重复下单（一人一单 100% 拦截）** |
| **订单状态分布（待支付 / 超时关闭）** | `0 / 0` | **`100 / 0`** | **`0 / 100`** | **100 笔并发延迟关单状态流转 100% 准确** |
| **网关 HTTP 5xx 错误率** | - | **0.0%（600 采样 0 错误）** | - | **全链路稳定无异常** |

### 2. 微服务跨网关鉴权 + Redis Lua 防刷护盾峰值吞吐压测
> **测试方案**（`benchmark/02_seckill_gateway_lua_qps.jmx`）：100 并发线程（真实携带 Bearer JWT）持续 15 秒高频冲击完整微服务链路：`Client -> Gateway (WebFlux JWT 验签 + Reactive Redis 黑名单检查 + 路由转发) -> Order (Redis Lua 原子拦截)`。

| 压测链路 | 15s 总请求数 | 吞吐量 (QPS) | 平均耗时 | 中位数 (P50) | P95 耗时 | P99 耗时 | 错误率 |
| :--- | :---: | :---: | :---: | :---: | :---: | :---: | :---: |
| **`POST /api/orders/seckill` 全链路** | **102,628** | **6,883.2 req/s** | **13.1 ms** | **13.0 ms** | **15.0 ms** | **17.0 ms** | **0.0%** |

> **工程结论**：即便在余票售罄后遭遇每秒近 7,000 次的持续黄牛刷票洪峰，流量在穿过 WebFlux 网关响应式鉴权后被 Redis Lua 在内存层 100% 原子拦下（P95 仅 15 ms），**MySQL 票务库与订单库全程 0 无效写入穿透**。

---

## 五、 核心 API 一览与本地启动指南

### 核心接口（统一走网关 `http://127.0.0.1:8090`）

| 方法与路径 | 鉴权 | 说明 |
| :--- | :---: | :--- |
| `POST /auth/login?userId=1001&username=alice` | 免登 | 签发带 `jti` 的 HS256 JWT Token |
| `POST /auth/logout` | Bearer JWT | 将当前 Token `jti` 写入 Redis 黑名单（按剩余有效期自动过期） |
| `GET /api/tickets/public/{ticketId}` | 免登 | 查询演出票务详情与实时余票 |
| `POST /api/tickets/public/{ticketId}/preheat` | 免登 | 将 MySQL 票务库存预热至 Redis（DB 1） |
| `POST /api/orders/seckill?ticketId=1` | Bearer JWT | 高并发抢票下单（Lua 一人一单预扣 + Feign 扣库 + 投递延迟关单消息） |
| `POST /api/orders/{orderNo}/pay` | Bearer JWT | 订单支付（状态机 CAS `0 -> 1`，防水平越权与超时并发冲突） |
| `GET /api/orders/my` | Bearer JWT | 查询当前登录用户的抢票订单列表 |
| `POST /api/orders/rag/ask` | Bearer JWT | RAG 智能退改签客服（BM25 规则检索 + 实时订单融合 + 条款引用溯源） |

### 本地快速启动

1. 启动本机 **MySQL 8.0**、**Redis**、**Nacos（`127.0.0.1:8848` 单机模式）**、**RocketMQ 4.x（NameServer `127.0.0.1:9876` + Broker）**。
2. 执行 [sql/tickflow_init.sql](file:///D:/code/tickflow/sql/tickflow_init.sql) 初始化 `tickflow` 数据库及初始演唱会票务数据。
3. 分别复制 `tickflow-ticket` 与 `tickflow-order` 下的 `application-local.yml.example` 为 `application-local.yml`（已被 `.gitignore` 忽略，**切勿提交真实密码与 API Key**），填入本地 MySQL 密码与 DeepSeek `api-key`。
4. 依次启动 `TickFlowGatewayApplication`（`8090`）、`TickFlowTicketApplication`（`8091`）、`TickFlowOrderApplication`（`8092`）。
