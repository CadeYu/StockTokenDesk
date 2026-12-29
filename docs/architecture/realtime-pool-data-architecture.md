# 实时池数据架构

## 1. 目标

StockTokenDesk 把“当前池状态”和“历史活动”分成两条数据路径：

- 当前池状态：用户打开页面时通过 RPC 读取最新链上状态。
- 历史活动：轻量 Worker 从 RPC 扫描 Swap 日志，写入 MySQL；页面只读取已经提交的历史数据。

页面不等待历史回填。已有数据立即展示，未覆盖区间显示同步状态，不把缺失数据显示为零成交。

## 2. MVP 架构结论

```text
当前池状态：Spring Boot API -> RPC eth_call
历史活动：Scheduler -> MySQL task lease -> RPC eth_getLogs -> MySQL
页面：Next.js -> Spring Boot API
```

MVP 不使用第三方托管索引、Kafka、RabbitMQ 或 Redis Streams。MySQL 既是历史账本，也是持久化任务队列。未来数据规模超过单体 Worker 的边界时，可以在任务表和 RPC 扫描器之间增加 MQ，不改变 API 和领域模型。

## 3. 页面打开流程

```mermaid
flowchart TD
    U[用户打开市场页] --> API[Spring Boot API]
    API --> LIVE[读取当前池状态]
    LIVE --> RPC1[RPC eth_call]
    RPC1 --> UI1[立即展示价格、流动性、当前区块]
    API --> HISTORY[读取历史活动]
    HISTORY --> DB[(MySQL pool_swap_event)]
    DB --> UI2[立即展示已有图表和成交]
    HISTORY --> COVERAGE{覆盖是否足够}
    COVERAGE -- 否 --> JOB[创建或唤醒同步任务]
    JOB --> UI3[显示 SYNCING 和 indexed through block]
    COVERAGE -- 是 --> UI4[显示 AVAILABLE]
```

这不是三个任务并行阻塞页面。API 请求只负责两个短读操作；历史同步是后台异步任务。当前状态和历史读取可以由服务器线程并发处理，但它们不共享可变内存状态，也不依赖 JVM 锁保证一致性。

## 4. 历史索引流程

```mermaid
flowchart LR
    S[定时调度器] --> C[领取任务租约]
    C --> R[RPC eth_getLogs]
    R --> D[V3/V4 解码器]
    D --> T[(pool_swap_event)]
    T --> K[(pool_activity_checkpoint)]
    K --> C
    C --> E[任务成功或有限退避重试]
```

事件写入和 checkpoint 更新在同一个数据库事务中提交。事件唯一键防止重复扫描产生重复 Swap；checkpoint 使用预期旧值更新，避免两个 Worker 覆盖扫描进度。租约过期后任务可以被其他 Worker 重新领取，因此进程崩溃不会永久卡住任务。

## 5. 数据表职责

| 表 | 业务意义 |
| --- | --- |
| `pool_swap_event` | 已确认并解码的 V3/V4 Swap 原始事实，保存交易哈希、日志序号、区块、时间和原始金额 |
| `pool_activity_checkpoint` | 每个链、协议和池已经扫描到的区块、该区块的链上时间及写入时间 |
| `pool_activity_sync_job` | 历史回填和增量扫描任务，保存状态、租约、重试次数和错误 |

`pool_id` 与 `protocol` 一起表达池身份：V3 使用 20 字节池地址，V4 使用 32 字节 PoolId。原始金额以十进制字符串保存，禁止使用 JavaScript Number 或数据库浮点数。

## 6. 并发与线程安全

- Worker 使用有界线程池，不为每个请求创建新线程。
- Worker 用 `Semaphore` 把数据库租约数量限制在实际 worker 数以内；任务只有在拿到线程执行名额后才会从 `PENDING` 变为 `RUNNING`，避免已领取但排不上线程的任务。
- 页面触发的任务切分使用独立的 enqueue executor，不与 RPC 扫描 executor 争抢线程。
- 跨进程互斥依赖数据库租约和唯一约束，不依赖 JVM 内存锁。
- 同一池、同一任务窗口有唯一键，重复投递是幂等的。
- 同一事件使用 `(chain_id, protocol, pool_id, transaction_hash, log_index)` 唯一键。
- RPC 调用有端到端超时；临时错误只做有限退避重试。
- 页面读取永远不等待 Worker 完成；Worker 失败只影响历史覆盖，不影响当前池状态展示。
- MySQL 任务表承担持久化队列职责；MVP 不要求 MQ。只有当任务生产者、消费者或部署规模超过单体 Worker 边界时，才考虑把该边界替换为 MQ。

## 7. 新鲜度语义

- `Current state` 表示本次请求从 RPC 读取的链上状态。
- `Historical activity` 表示 MySQL 已提交的索引结果。
- `indexed through block` 表示 checkpoint，不等同于当前链头。
- 覆盖时间使用 checkpoint 的 `last_scanned_at`（目标区块的链上时间），不使用任务写入时间 `updated_at` 推断历史已覆盖。
- 覆盖不足时显示 `SYNCING` 或 `GAP`；只有完整覆盖窗口才允许显示零笔成交。

## 8. 演进边界

当前实现将 RPC 日志读取、V3/V4 解码、MySQL 账本、任务领取和 API 查询分开。将来更换 RPC、增加 MQ、迁移到其他索引存储或增加 WebSocket，只替换对应适配器和 Worker 调度边界，不让前端依赖具体供应商。

## 9. 最近 24 小时优先调度

历史回填和最近活动使用不同的任务类型，但仍共用 MySQL 任务表和 RPC Worker：

```text
页面读取 24h 活动
        |
        v
Coordinator 读取当前链头并定位 24h 起始区块
        |
        +--> RECENT: 24h 区块窗口，优先领取
        |
        +--> BACKFILL / INCREMENTAL: 旧历史，后台继续回填
        |
        v
Worker -> RPC eth_getLogs -> V3/V4 decoder -> MySQL
```

- `RECENT` 任务按整点窗口生成，窗口由 `window_start` 和 `window_end` 稳定标识；重复刷新不会因当前秒数变化而无限产生新任务。
- 当 24 小时跨度超过单次 RPC 日志范围时，`RECENT` 仍按区块分段。API 只有在每个池的成功分段连续覆盖完整区块范围后，才把 24h coverage 标为完整。
- `RECENT` 写入 Swap 事件，但不推进全局 `pool_activity_checkpoint`。因此最近旁路扫描不会把“最近完成”误认为“历史连续完成”。
- `BACKFILL` 和 `INCREMENTAL` 继续推进池 checkpoint，最终负责证明 7d 或更长历史窗口的连续覆盖。
- 最近窗口完成不等于全历史完成；`indexed through block` 是 API 已知的最大成功区块，不替代历史 checkpoint 的连续覆盖语义。
- 即使历史 checkpoint 已经追平当前链头，Coordinator 仍会为当前整点窗口确保 `RECENT` 任务；否则历史回填完成后就不会继续索引新产生的 Swap。数据库唯一键使重复页面请求保持幂等。

不引入 MQ。MySQL 任务表继续承担持久化队列职责，RECENT 优先级通过 SQL `ORDER BY` 表达，跨进程安全仍由租约、唯一键和事务保证。

## 10. 滚动查询与稳定索引窗口

24 小时和 7 天页面查询窗口以本次 API 请求时刻为右开边界：`end_time = now`，`start_time = now - duration`。因此页面展示的是用户打开或刷新页面时往前倒推的真实时间范围，不会停在上一整点。

为了避免每次刷新都生成一个新的任务，RECENT 的持久化覆盖窗口仍使用当前 UTC 整点作为稳定任务身份：

- API 查询窗口：精确到请求时刻，成交 SQL 使用精确的 `start_time` 和 `end_time`；
- RECENT 任务窗口：`floor(now, hour) - 24h` 到 `floor(now, hour)`，由数据库唯一键去重；
- 当前整点之后的部分小时可以展示已写入的成交，但在完成扫描前保持未覆盖，不被伪装成零成交。

服务读取与当前整点对应的 RECENT 覆盖记录，并把状态分成两类：

- `recentWindowComplete`：当前整点之前的 24 小时区块范围已由成功分段连续覆盖；
- `recentWindowPending`：该稳定覆盖窗口尚未完整覆盖，或者当前请求仍包含未完成的部分小时。

API 先返回已经提交的 MySQL 数据，再异步调用 Coordinator。`lastIndexedAt` 表示覆盖到的链上时间，`lastSyncedAt` 表示 Worker 最近一次成功写入 MySQL 的时间。`indexedThroughBlock` 和 coverage 说明索引实际追到哪里；旧 checkpoint 不会把当前滚动窗口错误标记为完整。7 天查询不会因为 RECENT 任务完成而误标为完整。

Coordinator 使用本次 API 请求的 `query.endTime` 计算 RECENT 的 UTC 整点 `window_start` 和 `window_end`，而不是在异步线程中重新读取系统时间。这样即使请求与任务入队跨过整点，API 查询窗口和索引任务仍然属于同一个时间窗口；数据库唯一键继续负责重复请求去重。

### RECENT 扫描终点

RECENT 任务的 `window_start` 和 `window_end` 仍按 UTC 整点保存，只用于任务身份和重复投递去重。任务成功时，Worker 另外保存 `scanned_through_at`，其值来自 `toBlock` 的链上时间，而不是数据库提交时间或稳定窗口的 `window_end`。

API 在 RECENT 覆盖完整后使用 `scanned_through_at` 计算 `lastIndexedAt`。因此任务可以在 12:34 扫描到当前链头，页面会显示实际链上覆盖时间，而不会停在 12:00。旧任务没有该值时回退到稳定窗口末端，保持迁移兼容。
