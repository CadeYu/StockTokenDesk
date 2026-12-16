# MVP 系统架构与运行流程

已确认采用 Java 后端。Java API 负责按用户输入的金额询价并生成待审阅报价。前端在调用钱包之前核对待签交易与已审阅报价。钱包负责用户授权、签名和广播。

下文的组件与部署方式为实施设计。v3 与 v4 的具体执行合约、报价方向、资格来源、报价与确认阈值仍须结合接入证据确定。领域对象见[领域模型](../domain/rwa-equity-domain-model.md)，页面状态见[功能与交互流程](../product/mvp-functional-requirements.md)。

F13 将目录、报价审阅、钱包与 LP 研究放在同一独立前端。浏览器入口、同源 API 转发和本地验收步骤见[前端工程](frontend.md)。

## 系统架构图

```mermaid
flowchart LR
    U[User] --> Web[Next.js market page]
    Web -->|Search and market queries| API[Java API]
    Web -->|Trade intent| API
    API -->|Reviewed fields and unsigned call| Web
    Source[Issuer and market data feeds] --> Worker[Java Worker]
    Worker -->|Scan logs and read feeds| RPC[Provider RPC]
    Worker -->|Commit facts and coverage| DB[(MySQL)]
    API -->|Read published data| DB
    API -->|Read pool and request quote| RPC
    Web -->|Verified approval or swap| Wallet[User wallet]
    Wallet -->|Sign and broadcast| Chain[Robinhood Chain]
    RPC <-->|Blocks, logs and calls| Chain
    Web -->|Read receipt by chain and hash| RPC
```

API 与 Worker 共享 Java 构建产物，通过启动角色选择入口。本地开发可合并启动，部署时可独立限制线程、数据库连接与 RPC 请求。面向浏览器的链读取使用公开可用的连接或受限的读取代理，服务商私密凭据只由服务端持有。

## 技术栈与部署

各层具体库、使用位置和验收条件见[全项目 MVP 组件选型](mvp-component-selection.md)。

| 位置 | 首选 | 使用范围 |
| --- | --- | --- |
| Web | Next.js、React、TypeScript | 目录和股票市场页；浏览器通过注入钱包连接账户和提交经核对的交易，目录查询用 TanStack Query |
| API 与 Worker | Java 21、Spring Boot、Maven、web3j | HTTP 查询与报价、调度和只读 RPC；首版运行一个索引写入实例 |
| 存储 | MySQL、Flyway | 原始记录与派生状态用事务提交；版本化迁移随应用维护 |
| 验证 | JUnit、真实 MySQL 测试实例或 Testcontainers、Anvil、浏览器流程测试 | 分别验证领域规则、恢复过程、合约调用和用户可见结果 |

部署初期 API 与 Worker 共享数据库。为补扫设批量与速率上限，观测数据库等待、API 延迟与实时扫描落后程度。前端与 Java 可共享版本化 ABI、合约部署清单与 HTTP 契约样例。

## 业务边界与状态归属

| 模块 | 负责的决定和数据 | 调用方得到什么 |
| --- | --- | --- |
| 资产目录 | Worker 对账发行方目录并核验链与地址，维护底层证券映射及核验时间 | 按证券搜索的目录、候选合约、映射依据 |
| 市场数据 | Worker 保存来源观测、规范链日志、池状态、Swap、事件及历史覆盖；按领域规则判断单位和时间可比性 | 带来源的价格、按池与窗口查询的成交、覆盖范围 |
| 交易报价 | API 针对输入金额向核验路径询价，绑定链、资产、路径、最低输出、有效期和适用账户。服务端决定资格与执行路径策略 | 当前请求的 Quote、签名所需参数或具体阻断原因 |
| 页面与钱包 | 前端维护搜索、选池、分析区间、用户审阅和交易 hash；钱包签名广播。链上 receipt 决定执行结果 | 取消、pending、失败、成功及独立的明细同步状态 |

## 组件协作与依赖方向

```mermaid
flowchart TB
    Http[HTTP handlers] --> Market[Market queries]
    Http --> Quote[Quote service]
    Schedule[Worker scheduler] --> Catalog[Catalog sync]
    Schedule --> Scan[Chain scanner]
    Schedule --> Feeds[Reference and event sync]
    Scan --> Raw[(Raw logs and scan checkpoint)]
    Raw --> Derive[Swap and pool projection]
    Derive --> Read[(Facts and published coverage)]
    Feeds --> Read
    Catalog --> Read
    Market --> Read
    Quote --> Read
    Market --> Rules[Identity, units and price rules]
    Quote --> Rules
    Quote --> Protocol[Protocol transaction boundary]
    Protocol --> V3[V3 quote and execution adapter]
    Protocol --> V4[V4 quote and execution adapter]
```

图中的两个存储节点表示同一 MySQL 实例中的数据集合。领域计算接收带单位和时间的值。HTTP、web3j 和持久化适配器在各自入口完成协议转换。各组件的名称表示职责，Java 包和类名可随实现调整。

| 组件 | 输入与输出 | 故障处理与观测 |
| --- | --- | --- |
| 目录与搜索 | 发行方目录快照、链 ID 与合约元数据形成证券映射。API 按证券聚合已核验记录，保留待核验候选 | 记录目录最近成功时间与未映射数量。一次拉取失败继续提供旧快照 |
| 行情、Oracle 与事件同步 | 证券 ID、feed 配置和日历生成 `PriceObservation`、`MarketEvent` 与公司行动证据 | 保留源时间及采集时间。授权、单位或 session 缺失时返回受影响的用途和原因 |
| 链扫描器 | 从规范链 checkpoint 分段读取区块与日志，在同一事务保存原始日志、块标识与扫描进度 | 记录 RPC 限流、失败块段及落后块数。空块段也须有成功扫描证据 |
| 池与成交派生 | 依据已核验部署解码规范链日志，按池发布成交、价格方向、状态与覆盖区间 | 解析失败保留原始日志。派生事务同时提交结果和进度，供重启后续跑 |
| 市场页与 LP 查询 | 按证券返回 Token、池和价格。按池、方向、分析区间与时间窗返回成交和覆盖 | 聚合与覆盖使用同一读取快照。返回缺口起止、样本数和不可比原因 |
| 报价服务 | 校验交易意图与可用路径，选择 v3 或 v4 适配器，生成协议专属执行计划、金额、截止时间与未签名调用 | RPC 超时、路径不支持、hooks 未核验或无法确定部署时返回具体不可询价原因。监测协议、池、适配器和错误状态 |
| 前端与钱包 | 前端保存用户审阅的字段及当前请求标识，核对后请求钱包操作。钱包维护账户、出示签名界面并广播 | 切链、切账户或修改输入即失效。记录链和交易哈希，使刷新后可恢复回执查询 |

## Uniswap v3 与 v4 的协议边界

MVP 同时支持 Uniswap v3 和 v4，但两种协议只共享交易意图和用户可审阅的结果，不共享假定相同的池状态、路由参数或调用步骤。协议差异由各自适配器封装，领域层不直接依赖 Router、Quoter、PoolManager 或 hooks 的 ABI。

### 共享的交易意图

`TradeIntent` 表达用户想完成的业务动作，包含链、输入资产、输出资产、输入数量、方向、收款账户和滑点约束。它不包含 v3 fee、v3 path、v4 PoolKey、hooks 或具体 Router calldata。

`Quote` 表达一次针对交易意图的可审阅结果，包含报价 ID、报价区块、预期输出、最低输出、有效期、价格影响、协议标识、路线摘要、授权对象和未签名调用。协议适配器负责产生这些字段，API 负责绑定输入条件和失效条件。

### 协议专属的执行计划

| 协议 | 适配器负责的内容 | 不能泄漏到通用领域模型的内容 |
| --- | --- | --- |
| Uniswap v3 | 池地址、fee、tick spacing、单池 path、Quoter 调用、Router 方法和 calldata | `sqrtPriceLimitX96`、ABI 编码细节、Router 版本字段 |
| Uniswap v4 | PoolManager、PoolKey、currency 排序、fee、tick spacing、hooks、动态费率、unlock/settle/take 调用和 calldata | hooks 行为、作用域、命令序列和 v4 特有结算参数 |

两种适配器都必须返回一个可审阅的 `ExecutionPlan`。该结果包含目标合约、调用方法、原生币 value、精确 calldata、授权对象、报价块和到期时间。前端按链、目标 Router 地址和部署版本选择 ABI，再按路线核对内部命令，不能用 v3 解码器解释 v4 调用。

```mermaid
flowchart TB
    Intent[Trade intent] --> QuoteService[Quote service]
    QuoteService --> Resolver[Verified route resolver]
    Resolver --> V3Quote[V3 quote adapter]
    Resolver --> V4Quote[V4 quote adapter]
    V3Quote --> V3Plan[V3 execution plan]
    V4Quote --> V4Plan[V4 execution plan]
    V3Plan --> Review[V3 or V4 frontend review]
    V4Plan --> Review
    Review --> Wallet[User wallet]
```

### 适配器接口形状

下面的接口只描述边界语义，实际 Java 类型应在建立工程骨架时根据 OpenAPI 和领域模型落地。

```text
QuoteResult quote(TradeIntent intent, QuoteContext context)
SimulationResult simulate(ExecutionPlan plan, SimulationContext context)
ProtocolIdentity protocol()
AllowanceRequirement allowance(ExecutionPlan plan)

V3QuoteAdapter implements QuoteAdapter
V4QuoteAdapter implements QuoteAdapter
```

`QuoteResult` 必须能表达可用报价、无流动性、部署未核验、hooks 不支持、报价过期和依赖故障。适配器不能把 v4 hooks 不支持转换成普通的无流动性。

### 路由选择

交易面板请求同一区块的逐池报价。每个结果绑定链、协议和池身份（v3 为池地址，v4 为 PoolManager 与 PoolId）。前端以该身份保存选择，展示排序独立于选择。适配器仅为所选单池生成执行计划，前端从待签调用及核验部署还原实际池身份并与用户选择核对。选中池失效时仅该池可重新询价，改选需要用户操作和重新审阅。

路由解析器只从已核验的部署清单和池状态中选择路径。它先筛选协议、报价资产、交易方向、池状态和 hooks 支持，再将候选路径交给对应适配器询价。路由解析器不能根据池数量、ticker 或 Uniswap 分类推断可执行性。

首个交易样本仍然使用 RBLX，但需要分别建立一个 v3 候选和一个 v4 候选的只读核验记录。通过 v3 不能自动开放 v4，通过 v4 也不能自动开放所有 hooks。

## 目录发现与浏览流程

```mermaid
sequenceDiagram
    participant W as Worker
    participant F as Issuer directory
    participant D as MySQL
    participant A as Java API
    participant B as Browser
    W->>F: Fetch directory snapshot
    F-->>W: Securities and token references
    W->>W: Verify chain, address and security mapping
    W->>D: Publish versioned catalog and verification evidence
    B->>A: Search by ticker or company name
    A->>D: Read published catalog
    A-->>B: Securities, candidates and verification states
    B->>A: Open market by security ID
    A-->>B: Tokens, pools, observations and missing reasons
```

用户访问首页时读取已发布目录。行情读取与发现分开调度，缺池资产仍可进入股票页。切换股票页时使用稳定证券 ID，同名候选由用户选择。

## 链上索引、恢复与 LP 流程

```mermaid
flowchart TD
    Start[Load checkpoint] --> Check{Canonical hash matches?}
    Check -->|Yes| Scan[Read next block range]
    Check -->|No| Ancestor{Common ancestor found?}
    Ancestor -->|Yes| Rewind[Invalidate affected coverage and orphaned results]
    Rewind --> Scan
    Ancestor -->|No| Hold[Mark affected range unavailable and recover from trusted block]
    Scan --> Commit[Commit raw logs and scan checkpoint]
    Commit --> Decode[Decode canonical logs by deployment]
    Decode --> Publish[Commit swaps and derived coverage]
    Publish --> LP[Read pool activity and event window]
```

扫描去重键采用 `(chainId, blockHash, transactionHash, logIndex)`。扫描已到第 1000 块而派生仅到 980 块时，窗口内 981 至 1000 块显示待同步。重组一经识别，查询侧立即排除受影响窗口，随后按共同祖先重放。恢复验收比较无故障运行与中断重启后的成交笔数、成交额及覆盖区间。

LP 先选池和计价方向，再选研究区间、时间窗或已确认事件。查询服务在同一快照中读取成交、覆盖与事件证据。完整窗口可以显示零笔，部分窗口显示已观测笔数和缺口。页面保留事件来源与时间，分析区间只用于筛选和比较。

## 询价、审阅、签名与回执流程

```mermaid
sequenceDiagram
    actor U as User
    participant B as Browser
    participant A as Java API
    participant R as RPC and Quoter
    participant W as Wallet
    U->>B: Choose assets, direction, amount and slippage
    B->>A: Request per-pool quotes for current intent
    A->>R: Quote eligible pools at one block
    A-->>B: Pool identities and quote results
    U->>B: Select a pool
    B->>A: Request reviewed call for selected pool
    A->>R: Read verified route at quote block
    R-->>A: Expected output and route
    A-->>B: Quote, limits, expiry and unsigned call
    B->>U: Show terms and route for review
    opt Allowance required
        B->>W: Request reviewed token approval
        W-->>B: Approval transaction hash
        B->>R: Check approval receipt and allowance
    end
    B->>B: Recheck intent, account, quote and call
    alt Quote expired or context changed
        B->>A: Request fresh quote
        A-->>B: Updated terms for new review
    else Checks pass and user confirms
        B->>W: Request signature for verified call
        W-->>B: Swap transaction hash or user rejection
        opt Hash available
            B->>R: Track receipt by chain and hash
            R-->>B: Pending, success or failure
            B->>A: Read indexed execution details
        end
    end
```

### 前端如何核对待签交易

1. 收到报价时关联本次请求与用户意图。保留用户已审阅的链、账户、收款人、输入与输出 Token、原始输入量、最低输出、路径、滑点和期限。晚到的旧请求结果丢弃。
2. 根据目标链的已核验部署清单检查 `to`、允许的调用方法和原生币 `value`。用该版本 ABI 解码 `data`，对照已审阅的金额、收款人、路径和期限，对多步调用逐项核对。只有完整识别且参数相符的调用可以交给钱包。`expectedAmountOut` 用于审阅，执行时由交易中编码的最低输出提供约束。
3. 授权步骤单独展示 Token、spender 和额度。授权回执成功后读取实际 allowance，再检查余额、gas、账户、网络、报价截止时间与报价块。报价变化时重新展示并取得确认。钱包签名等待期间可能越过期限，合约期限与输出下限需在所选路径接入时验证。
4. 用户拒签时保留输入并显示取消。拿到哈希后展示 pending。广播结果未知时先恢复钱包记录并查询已有哈希。失败回执展示可验证原因，成功回执展示链上成功。实际收到数量来自已核对的链上明细，索引追平前显示同步中。回执块被重组移除时恢复跟踪。

## 最小接口形状

```text
searchSecurities(query, cursor) -> SecurityPage
getMarket(securityId) -> MarketView
getPoolActivity(poolId, analysisRange, timeWindow) -> SwapsAndCoverage
listPoolQuotes(tradeIntent) -> PoolQuoteResults
quoteExactInput(tradeIntent, selectedPool) -> Quote | QuoteUnavailable
```

| 接口 | 请求边界 | 调用方需要的结果 |
| --- | --- | --- |
| `searchSecurities` | 关键词、分页游标 | 稳定证券 ID、市场标识、核验状态、下一页游标 |
| `getMarket` | 证券 ID | 各 Token 及其市场、带口径价格、来源、观测时间与降级原因 |
| `getPoolActivity` | 池身份、上下界、计价方向、起止时间 | 窗口内成交、区间汇总、已覆盖时段、缺口及事件证据 |
| `listPoolQuotes` | 同一交易意图 | 逐池身份、共同报价块、预计输出、费率、可用费用估计或该池不可报价原因 |
| `quoteExactInput` | 选中池、链、币对、数量、滑点及适用的账户上下文 | 报价标识、报价块、预期与最低输出、到期时间、路径、spender、未签名调用或具体阻断原因 |

原始金额使用十进制字符串。市场快照允许按用途缓存。一次报价的输入、返回条件及失效规则见[数据来源与质量规则](../data/data-source-and-quality.md)。

## 实施与验收顺序

1. 目录走通发行方发现、按链核验、数据库、HTTP、页面搜索。用已核验样本与缺池分支验收；采集失败仍能看到上次成功时间。
2. 让一个真实池进入索引，重放相同区块及中断后的区间，核对成交笔数、金额与覆盖范围。观察扫描及派生各自的块高差、RPC 限流和重放耗时。
3. 为 v3 和 v4 各选一个候选池，优先固定相同区块、输入资产、金额和方向，分别完成只读询价和模拟，核对实际返回的路线类型、Router、spender、最低输出与期限。通过后在测试环境验证授权期间报价过期、拒签、失败回执与索引延迟。
4. 用同一段历史验收 LP 事件窗口，覆盖有成交、确认零笔和数据缺口三种结果。
