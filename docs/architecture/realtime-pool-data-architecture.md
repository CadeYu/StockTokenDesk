# 实时池数据架构

## 1. 目标

让用户看到两类可靠数据：

- 当前池状态，例如价格、tick、流动性和观察区块。
- 历史成交，例如交易量、成交笔数和时间序列。

当前池状态和历史成交不是同一类数据。它们使用不同的数据源和新鲜度规则。

本设计采用 RPC + Goldsky Subgraph。StockTokenDesk 不在 MVP 阶段自建 Graph Node 或通用链上数据平台。

## 2. MVP 结论

```text
当前池状态       RPC
历史成交与图表   Goldsky Subgraph
RHJ 过滤         StockTokenDesk
报价与交易模拟   RPC 和 Uniswap 合约
页面展示         StockTokenDesk API
```

页面不直接访问 RPC，也不直接访问 Subgraph。前端只访问 StockTokenDesk API。

### 历史索引方案决定

MVP 选用 **Goldsky Subgraph** 作为历史成交和图表的索引方案。这个决定表示：

- 我们维护自己的 Subgraph schema、实体筛选和 RHJ/USDG 业务查询；
- Goldsky 托管索引节点、历史回填和 GraphQL endpoint；
- Spring Boot 通过 HTTP Service Client 调用 Goldsky，不让浏览器直接暴露第三方 endpoint；
- 当前池价格、tick、流动性和交易前报价仍然直接读取 RPC 或调用 Uniswap 合约。

这个方案已经确定为目标架构。Goldsky deployment 和标准实体 schema 已经获得真实响应证据，但 deployment 仍在历史回填，数据延迟和当前窗口浏览器验收完成前，不能把内置快照称为 Goldsky 实时数据。

## 3. 删除的复杂度

原方案包含一套完整的自有链上索引基础设施。对于当前 MVP，它们没有足够的产品收益。

| 原方案 | MVP 处理 | 原因 |
| --- | --- | --- |
| `pool_swap_event` 原始事件表 | 删除 | 历史原始事件由索引服务维护 |
| `pool_activity_hourly` 小时聚合表 | 删除 | 历史图表直接查询索引服务 |
| `pool_indexer_checkpoint` | 删除 | MVP 不运行自有扫描 Worker |
| 区块重组回退与重放 | 删除 | 由索引服务负责；我们只消费已确认结果 |
| RPC 日志扫描 Worker | 删除 | 避免维护限流、分段扫描和恢复逻辑 |
| Kafka、Flink、ClickHouse | 删除 | 当前数据量和查询模式不需要 |
| WebSocket 推送 | 延后 | 先用短轮询和明确的新鲜度 |
| 统一多供应商抽象 | 已完成 | `PoolActivityProvider` 隔离索引供应商，Goldsky 只是一个 adapter |

如果 Goldsky Subgraph 无法覆盖 Robinhood Chain，或其覆盖和延迟无法满足页面需求，才重新评估一个只覆盖 RHJ/USDG、V3/V4 Swap 的最小索引器。这个索引器不是当前架构的默认组成部分。

## 4. 目标架构

MVP 只保留三条清晰的数据路径：

1. 当前池状态：StockTokenDesk API 通过 RPC 读取链上最新状态。
2. 历史活动：StockTokenDesk API 查询 Goldsky Subgraph。
3. 资产资料：StockTokenDesk API 从 MySQL 读取 RHJ 目录、证券映射和公司资料。

前端不直接访问 RPC、Goldsky Subgraph 或 MySQL。所有外部数据先经过 API 的身份过滤、单位转换和新鲜度判断。

```mermaid
flowchart TB
    subgraph Browser[User browser]
        UI[Next.js market page]
    end

    subgraph App[StockTokenDesk application]
        API[Spring Boot API]
        FILTER[RHJ and USDG rules<br/>protocol and freshness checks]
        STATE[Current pool state adapter]
        HISTORY[Goldsky history adapter]
        CATALOG[Catalog and company profile service]
    end

    subgraph Sources[External data sources]
        RPC[RPC provider]
        INDEXER[Activity provider]
        CHAIN[Robinhood Chain 4663<br/>Uniswap V3 and V4]
    end

    subgraph Store[Application database]
        MYSQL[(MySQL<br/>RHJ catalog and reviewed metadata)]
    end

    UI -->|HTTP JSON| API
    API --> STATE
    API --> HISTORY
    API --> CATALOG
    STATE --> FILTER
    HISTORY --> FILTER
    CATALOG --> FILTER
    STATE -->|read current slot and liquidity| RPC
    RPC --> CHAIN
    HISTORY -->|read swaps and aggregates| INDEXER
    INDEXER --> CHAIN
    CATALOG -->|read published records| MYSQL
    FILTER --> API
    API -->|normalized response| UI
```

### 数据真相和责任边界

```mermaid
flowchart LR
    RPC[RPC] --> CURRENT[CurrentPoolState]
    INDEXER[Goldsky Subgraph] --> ACTIVITY[PoolActivityResult]
    MYSQL[MySQL] --> ASSET[AssetIdentity and company profile]

    CURRENT --> API[StockTokenDesk API]
    ACTIVITY --> API
    ASSET --> API

    API --> RULES[Validate chain, issuer, quote token, protocol, freshness]
    RULES --> RESPONSE[One API response for the page]
    RESPONSE --> UI[Frontend presentation]
```

- RPC 是当前池状态的来源，不负责提供页面历史图表。
- 历史索引通过 `PoolActivityProvider` 接入。Goldsky 是当前实现，未来可以替换为其他索引服务或自建 Worker，而不改变 `PoolActivityService`、站内活动模型或前端 API。
- Goldsky Subgraph 是当前历史成交和聚合数据来源。Spring Boot 通过 Goldsky adapter、结果适配器和新鲜度状态接入；真实 endpoint 已部署，但同步和浏览器验收完成前，生产环境仍保持静态快照降级，不视为已启用实时数据。
- MySQL 是应用已发布资产资料的来源，不是链上池状态的来源。
- API 是唯一的业务过滤和对外展示边界。

## 5. 当前池状态

当前池状态使用 RPC 读取。API 返回原始值、单位、观察区块和观察时间。

```json
{
  "poolId": "0x...",
  "protocol": "V3",
  "price": {
    "value": "4891.7",
    "baseSymbol": "MU",
    "quoteSymbol": "USDG"
  },
  "activeLiquidityRaw": "123456789",
  "tick": "12345",
  "observedBlock": 145631578,
  "observedAt": "2026-12-24T12:24:30Z"
}
```

V3 使用池地址读取状态。V4 使用 Pool ID 和已核验的 PoolManager 或 StateView 读取状态。RPC 适配器负责精度、单位和协议字段转换。领域层不接收未解释的十六进制字段。

## 6. 历史成交

历史成交通过 `PoolActivityProvider` 接入，当前实现是 Goldsky Subgraph。Spring Boot 已具备 HTTP Service Client 和站内适配边界；deployment 仍在历史回填且尚未完成当前窗口浏览器验收，生产环境继续使用明确标记为 `STALE` 的静态快照。Goldsky 返回标准 `swaps` 实体和 `_meta` 区块信息，StockTokenDesk API 在边界校验后按小时聚合，不依赖供应商提供不存在的自定义 `poolActivity` 根字段。StockTokenDesk 只查询 RHJ Token 和 USDG 的目标池，并在 API 边界重新核对：

- 链必须是 Robinhood Chain `4663`。
- Token 必须来自 RHJ 目录。
- 结算资产必须是 USDG。
- 协议必须是已支持的 V3 或 V4。
- 池身份必须与已核验的池记录一致。

索引服务返回的历史数据不能直接等同于可执行流动性，也不能替代交易前的 RPC 读取和报价模拟。

## 7. 请求流程

### 7.1 当前池状态读取流程

```mermaid
sequenceDiagram
    autonumber
    participant Browser
    participant API as Spring Boot API
    participant Adapter as Pool state adapter
    participant RPC
    participant Chain as Robinhood Chain

    Browser->>API: GET market page data
    API->>Adapter: Read pool state(pool identity)
    Adapter->>RPC: eth_call at latest safe block
    RPC->>Chain: Read slot, tick, liquidity or StateView
    Chain-->>RPC: Raw protocol fields
    RPC-->>Adapter: Raw response and block number
    Adapter->>Adapter: Convert units and validate protocol fields
    Adapter-->>API: CurrentPoolState or unavailable result
```

当前池状态返回 `observedBlock` 和 `observedAt`。如果 RPC 超时，API 不用历史活动数据伪造当前价格，而是单独返回当前状态不可用。

### 7.2 历史活动查询流程

```mermaid
sequenceDiagram
    autonumber
    participant Browser
    participant API as Spring Boot API
    participant Adapter as History adapter
    participant Indexer as Goldsky Subgraph
    participant Rules as Domain validation

    Browser->>API: Request activity(window, pool, protocol)
    API->>Adapter: Query history
    Adapter->>Indexer: Query swaps and aggregates
    Indexer-->>Adapter: Rows, aggregates, last indexed block and time
    Adapter->>Rules: Validate pool, token pair and chain
    Rules->>Rules: Evaluate freshness and completeness
    Rules-->>API: PoolActivityResult
    API-->>Browser: Activity data plus status and timestamps
```

供应商结果必须携带可用的索引区块号。若 `_meta.block.timestamp` 为空，adapter 使用当前响应中最大 Swap 事件时间作为新鲜度锚点；空响应不能伪造索引时间。每条 `Swap` 实体必须包含池身份、协议、事件时间、区块号和已按 USDG 精度转换的 `settlementAmountRaw`。API 根据 `_meta` 时间计算覆盖桶，再聚合成页面需要的成交量和 Swap 数量。`24h` 是查询窗口，不等于数据一定已经覆盖到当前时刻。

### 7.3 一次市场页请求的合并流程

```mermaid
flowchart TD
    START[User opens a market page] --> REQUEST[Frontend calls StockTokenDesk API]
    REQUEST --> PARALLEL{API loads three sources in parallel}

    PARALLEL --> POOL[RPC: current pool state]
    PARALLEL --> HISTORY[Goldsky Subgraph: swaps and volume]
    PARALLEL --> ASSET[MySQL: RHJ identity and company profile]

    POOL --> POOL_RESULT[Current state with observed block and time]
    HISTORY --> HISTORY_RESULT[Activity with window and indexed time]
    ASSET --> ASSET_RESULT[Published asset context]

    POOL_RESULT --> VALIDATE[API validates identity, pair, protocol and freshness]
    HISTORY_RESULT --> VALIDATE
    ASSET_RESULT --> VALIDATE

    VALIDATE --> RESPONSE[Return one normalized page response]
    RESPONSE --> RENDER[Render each card with its own status]

    VALIDATE -->|RPC unavailable| CURRENT_ERROR[Current state unavailable]
    VALIDATE -->|History stale| STALE[Show stale activity and indexed time]
    VALIDATE -->|No pool or no swaps| EMPTY[Show explicit empty state]
```

页面可以同时展示当前状态和历史活动，但不能把它们混成一个“实时数据”字段。每一块数据都必须保留自己的来源、时间和状态。

## 8. API 数据契约

API 必须区分当前状态和历史索引结果。

```json
{
  "currentState": {
    "source": "RPC",
    "observedBlock": 145631578,
    "observedAt": "2026-12-24T12:24:30Z",
    "status": "AVAILABLE"
  },
  "activity": {
    "source": "MANAGED_INDEXER",
    "window": "24h",
    "startTime": "2026-12-23T12:00:00Z",
    "endTime": "2026-12-24T12:00:00Z",
    "lastIndexedBlock": 145631200,
    "lastIndexedAt": "2026-12-24T12:20:00Z",
    "freshness": "LIVE",
    "status": "AVAILABLE"
  }
}
```

`24h` 只表示索引服务返回的时间范围。页面必须同时显示 `lastIndexedAt` 或等价的新鲜度信息。

建议状态：

```text
AVAILABLE
STALE
UNAVAILABLE
```

MVP 不引入 `REORG_RECOVERY` 等内部状态。索引服务未提供可信结果时，API 返回 `STALE` 或 `UNAVAILABLE`，不把缺失数据转成零成交。

## 9. 数据源接入边界

第三方 HTTP 服务使用现有的 Spring HTTP Service Clients 和 `WebClient`。业务模块只负责解释响应，不把供应商的 GraphQL 类型泄漏到领域模型。

MVP 只接入一个经过验证的历史数据供应商。只有出现第二个真实供应商，或者确实需要故障切换时，才抽取稳定的供应商端口接口。

```text
ManagedHistoryHttpClient
        ↓
ManagedHistoryAdapter
        ↓
PoolActivityResult
        ↓
PoolActivityService
        ↓
HTTP response
```

不要预先创建以下接口：

```text
EventIndexer
RawEventRepository
AggregateRepository
ReorgRecoveryService
```

在没有自建索引器之前，这些接口没有真实实现，也没有第二个调用方。

## 10. 缓存策略

MVP 不新增 Redis、Kafka 或独立缓存服务。

- 当前池状态使用短生命周期缓存，或者按请求读取 RPC。
- 历史图表由索引供应商缓存和聚合。
- API 使用供应商返回的时间戳判断新鲜度。
- 如果后续验证出供应商延迟或限流，再在 Spring API 内增加有上限的 Caffeine 缓存。

缓存不是数据真相。缓存条目必须带 `observedAt` 或 `lastIndexedAt`。

## 11. 不可用时的行为

| 场景 | API 行为 | 页面行为 |
| --- | --- | --- |
| RPC 暂时超时 | 返回当前状态不可用 | 保留历史图表，并显示当前状态不可用 |
| 历史供应商超时 | 返回历史数据不可用 | 显示当前池状态，图表显示错误和重试 |
| 历史数据过期 | 返回 `STALE` 和最后索引时间 | 显示数据延迟，不称为实时 |
| RHJ 身份无法核验 | 阻断市场数据 | 不展示为可交易 RHJ 资产 |
| 没有池或没有成交 | 返回明确空结果 | 显示“没有观察到成交”，不显示零值伪装成功 |

## 12. 什么时候才自建索引器

只有同时满足以下条件，才启动自建索引器设计：

1. Robinhood Chain 没有可用的 V3/V4 历史索引服务。
2. 现成服务的延迟或覆盖不足以支持产品页面。
3. 已经有一个明确的历史查询用例，而不是为了未来可能需要。
4. 已经确认 RPC 能够稳定覆盖日志范围，并有生产限额或备用供应商。

届时只实现最小范围：

```text
RHJ Token / USDG
V3 Swap
V4 Swap
hourly volume
swap count
last indexed block
```

不要直接实现通用事件数据湖。先使用单个增量 Worker 和单个 MySQL 聚合表验证需求。

## 13. MVP 验收标准

- 当前池状态来自 RPC，并返回观察区块和观察时间。
- 历史成交来自已验证的 Goldsky Subgraph，或明确显示不可用。
- 前端不直接调用 RPC 或 Goldsky Subgraph。
- `24h` 页面显示真实的开始时间、结束时间和最后索引时间。
- 数据过期时显示 `STALE`，不显示 `LIVE`。
- RHJ 过滤在服务端执行。
- V3 和 V4 的池身份不会互相转换。
- 交易报价和交易模拟不使用历史聚合数据替代当前 RPC 状态。
- 没有为尚未需要的自有索引器创建空的 Worker、Repository 或恢复服务。

## 14. 后续顺序

1. 获取并验证 Goldsky 项目 endpoint、访问凭据和实际 schema。已完成。
2. 用 schema 探针确认 query root、V3/V4 实体、Swap 字段和 `_meta` 索引信息。已完成。
3. 用已核验 RHJ Token、V3 池和 V4 Pool ID 做只读查询样本。已完成。
4. 保存真实响应 fixture，并把供应商字段映射到 `PoolActivityResult`。已完成。
5. 部署 rolling Subgraph，等待它追平当前链头后，在临时 Spring Boot 端口开启 Goldsky。
6. 用浏览器验收 24h、7d、V3/V4、自动刷新、`STALE`、`EMPTY` 和 `UNAVAILABLE` 状态。
7. 只有 Goldsky 覆盖或延迟无法满足 MVP 时，才建立最小自有索引器。

## Goldsky 配置边界

### 当前实现状态

```text
Goldsky HTTP Service Client       已完成
外部响应边界校验                 已完成
标准 swaps + _meta 响应契约        已完成
站内 PoolActivity 适配器          已完成
静态快照 stale 语义               已完成
Goldsky 来源自动刷新              已完成
真实 Robinhood Chain endpoint     已部署
真实 V3/V4 GraphQL schema         已核验
rolling deployment 历史回填       进行中
生产实时数据切换                  待完成
```

当 `source=GOLDSKY` 时，前端每 30 秒重新请求活动数据；当 `source=STATIC_SNAPSHOT` 时，不轮询，并明确显示 `STALE`。Goldsky 查询失败不会回退成静态成功，而是返回历史活动不可用。

Goldsky 客户端是显式 opt-in 的。只有同时设置以下环境变量，Spring Boot 才会创建客户端：

```text
GOLDSKY_POOL_ACTIVITY_ENABLED=true
GOLDSKY_SUBGRAPH_URL=https://api.goldsky.com/api/public/.../gn
GOLDSKY_POOL_ACTIVITY_QUERY=<validated GraphQL query>
```

私有 Goldsky endpoint 还可以设置 `GOLDSKY_SUBGRAPH_API_KEY`。API key 只作为 `Authorization: Bearer` 请求头发送，不进入日志、JSON 响应或前端。未启用或配置不完整时，应用继续使用当前受校验的静态快照，并且不能把该快照称为实时数据。

Robinhood Chain `4663` 已在 Goldsky 官方支持网络列表中标记为支持 Subgraphs，但这只证明网络可用，不证明某个 Uniswap V3/V4 subgraph 已经部署、覆盖目标池或具备所需实体字段。真实 endpoint、schema 和 V3/V4 响应 fixture 已经验证。当前 rolling deployment `stocktokendesk-rhj-pool-activity-rolling/1.0.1` 已创建并处于 `healthy`，但仍在从区块 `143034890` 回填；历史回填完成并通过当前窗口验收后，才能切换 `PoolActivityService` 的生产开关。

## 8. F17.12 运行时配置与真实窗口验收

Provider 配置边界保持在 Spring Boot。默认配置不包含真实 endpoint、API key 或查询文本；本地运行时通过环境变量注入，前端仍然只请求 StockTokenDesk API。推荐使用 `infra/goldsky/pool-activity-subgraph/query.graphql` 作为唯一查询文件，并通过命令替换设置 `GOLDSKY_POOL_ACTIVITY_QUERY`，避免把多行 GraphQL 复制到多个配置文件。

真实验收脚本是 `scripts/verify-goldsky-pool-activity.mjs`。它对指定池和当前完整小时窗口执行一次真实 GraphQL 请求，并输出：

- 查询窗口和 Swap 数量；
- Goldsky `_meta.block.number`；
- 新鲜度锚点及其依据；
- `CURRENT`、`PARTIAL_WINDOW`、`STALE` 或 `UNPROVEN` 状态。

`UNPROVEN` 表示没有足够证据判断窗口新鲜度，不能降级为成功的 `EMPTY`。当 `_meta.block.timestamp` 缺失时，后端只在本页存在 Swap 时使用最新事件时间；没有 Swap 时拒绝响应。Goldsky deployment 追平当前链头、24h/7d 窗口查询有可证明的新鲜度、Spring Boot API 和浏览器验收全部通过前，`GOLDSKY_POOL_ACTIVITY_ENABLED` 继续为 `false`。

## 9. F17.13 新鲜度锚点语义

活动响应中的 `lastIndexedAt` 保留兼容字段，但必须同时读取 `freshnessBasis`：

| `freshnessBasis` | 含义 | 页面文案 |
| --- | --- | --- |
| `INDEXED_BLOCK` | 供应商返回了索引头区块时间 | `Indexed at` |
| `LATEST_SWAP` | 供应商没有索引头时间，只能使用本窗口最新 Swap | `Latest observed swap` |
| `STATIC_SNAPSHOT` | 使用固定证据快照的结束时间 | `Snapshot captured at` |

这样不会把“最近一笔观测成交”误称为“索引已经追平到的时间”。当使用 `LATEST_SWAP` 时，页面还必须显示这是保守的新鲜度锚点；当无法得到任何锚点时，API 继续返回不可用，而不是空成交成功。
