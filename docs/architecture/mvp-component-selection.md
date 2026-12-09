# MVP 组件选型

已确认 Java 后端、API 询价、前端核对交易和钱包签名。下列组件包括已落地实现与后续选型建议。系统交互图和恢复流程见[系统架构](mvp-system-design.md)。精确版本随第一份可构建的 Maven 工程与前端锁文件一起固定。

## Web 与用户界面

| 用途 | 建议组件 | 在本项目中的用法 |
| --- | --- | --- |
| 路由和首屏 | Next.js App Router、React、TypeScript | 服务端加载目录和股票页首屏。搜索词进入 URL，股票页用稳定证券 ID 定位。交互区、钱包和图表使用 Client Component |
| 外观与可访问性 | CSS Modules、CSS 自定义属性、原生表格和表单控件 | 定义石墨底色、焦点、字体及数值对齐。股票名称使用可聚焦链接。移动端保留价格口径，错误提示与输入关联 |
| 远端与本地状态 | TanStack Query、React `useReducer` | 池活动按池、方向和时间窗组成查询键。交易面板用 reducer 管理审阅、待授权、待签、已广播。每次询价绑定意图快照，旧响应只可更新对应请求 |
| LP 与事件可视化 | Apache ECharts 按需导入，浏览器端加载 | `scatter` 表示真实成交，区间标记表示事件和覆盖缺口，旁列成交笔数、时间范围与文本摘要。图表展示值与签名用的精确数量分开保存 |
| 钱包连接与签名 | wagmi connectors、viem | 首个验收连接方式选浏览器注入钱包。用 `decodeFunctionData` 核对方法和参数，多步调用继续解码内部命令。用 public client 查余额、allowance、receipt，wallet client 提交用户审阅的调用。移动钱包连接方式随目标设备实测确定 |
| 前后端契约 | 版本化 OpenAPI YAML、`openapi-typescript`、`openapi-fetch` | 从同一份规范生成 TS 类型并调用 Java API。金额以最小单位十进制字符串跨边界，状态使用可辨识的结果类型。CI 校验实际响应与契约样例 |

## Java API、供应商与链访问

| 用途 | 建议组件 | 在本项目中的用法 |
| --- | --- | --- |
| 入站 API | Spring MVC、`@RestController`、Jakarta Bean Validation、`ProblemDetail` | 校验分页、时间窗口、金额及滑点。错误体区分无效输入和供应商故障。正常业务结果可表达无池、过期及无路由 |
| 第三方 HTTP | Spring HTTP Service Clients、`WebClient.Builder`、Reactor Netty、Jackson | `JsonRpcHttpClient` 和 `EligibilityHttpClient` 声明出站契约。`HttpServiceProxyFactory` 通过 `WebClientAdapter` 创建代理。MVC 服务注入 Boot 配置的 builder。链上 JSON-RPC 与账户资格服务分别复用客户端，独立设置连接超时、响应大小和请求截止时间。同步等待集中在 `ProviderHttp`；RPC 信封与资格判定由各适配器校验。 |
| 超时与退避 | HTTP 连接和响应超时、Resilience4j Retry、单调时钟计算请求剩余预算 | 每次请求在剩余预算内执行。仅对可安全重试的临时失败退避，识别供应商限流。检查底层客户端重试以控制总尝试次数。报价排队耗尽预算时返回不可用原因 |
| 链上 RPC | web3j `HttpService`、`ethGetLogs`、`ethCall`、区块与回执读取 | Worker 按范围扫描，报价服务按指定块调用已核验合约。两者独立计量 RPC 用量。ABI 和分环境部署清单由 Java 与浏览器共用 |
| 交易报价 | Java 协议适配器、web3j ABI 编解码、`BigInteger` | API 通过统一交易意图选择 v3 或 v4 适配器。v3 负责 Quoter、path 和 Router，v4 负责 PoolManager、PoolKey、hooks 与 unlock/settle/take 调用。适配器返回协议专属执行计划，前端按协议 ABI 解码核对 |
| 同步调度 | Spring `TaskScheduler`、按任务限定并发、MySQL checkpoint | 单 Worker 实例按固定延迟触发。实时扫描优先于补扫。发布交接时保证单写者退出或通过带版本条件的 checkpoint 更新拒绝旧写者；失败更新连同该块段事务回滚 |
| 配置与时间 | `@ConfigurationProperties`、`Clock`、`Instant`、`ZoneId` | 启动时校验按环境配置的来源与部署。时效计算注入时钟，开收盘依赖带生效日期的交易日历。生产密钥通过运行环境的密钥存储注入 |

## 数据、检索与发布

| 用途 | 建议组件 | 在本项目中的用法 |
| --- | --- | --- |
| 事务与查询（已实现） | MyBatis-Plus 3.5.17、MyBatis-Spring 3.0.4、Spring JDBC 6.2.19、Connector/J `MysqlDataSource` | API 共享一个 `SqlSessionFactory`。目录与池账本的查询和批写位于各自 Mapper XML。目录使用 Spring 管理事务，账本在同一连接上按块提交。本地验证数据库为 MySQL 9.7.1 |
| 成交金额（已实现） | Java `BigInteger`、MySQL `VARCHAR(79)` ASCII | v3 Swap 两侧的有符号最小单位数量以十进制字符串保存。覆盖完整时，Java 按各侧绝对值分别汇总 |
| 目录搜索与缓存 | MySQL 证券标识索引、参数化 SQL、HTTP 缓存控制 | 当前对 ticker 与名称做字面子串匹配，精确 ticker 优先，其余按 ticker、名称、地址排序。行情按来源时间判定可用性，账户相关报价响应使用 `Cache-Control: no-store` |
| 迁移与恢复 | Flyway SQL 迁移、MySQL 备份与 binlog | 发布任务统一执行迁移，按可兼容次序切换 API 与 Worker。恢复演练先还原数据库，再按规范链验证 checkpoint 并恢复扫描 |

### Java 模块与调用方向

`market.quote` 管理已核验路线、报价与报价区块锚点。`market.execution` 依赖报价服务，处理执行计划、授权对象、账户资格与 calldata。`market.poolindex` 包含扫描器、账本、Mapper 和扫描命令。三者通过 `market.rpc` 访问 JSON-RPC。

Controller 处理 HTTP 参数、响应和缓存头，通过构造器接收应用 Service。Service 表达用例和业务状态。需要数据库的操作通过 DAO 或 Mapper 读写，报价操作通过对应协议的 Quoter 调用 RPC。Spring 的 Bean 与运行 profile 由启动配置装配。

```mermaid
flowchart LR
    CatalogController --> CatalogService --> CatalogDao --> CatalogMapper
    CatalogCli --> CatalogService
    SwapIndexController --> SwapIndexService --> SwapIndexMapper
    V3QuoteController --> V3QuoteService --> V3Quoter
    V4QuoteController --> V4QuoteService --> V4Quoter
    MainnetExecutionController --> MainnetExecutionService --> ExecutionPlans
    ForkExecutionController --> ForkExecutionService --> ExecutionPlans
    QuoteRoutesController --> QuoteRoutesService
```

`swapindex` 负责按回执查询成交索引状态。Mapper 用一条普通 SELECT 读取已提交的重组标记、池最新高度和成交匹配结果。写入方持锁时，已提交成交仍可查询。Service 优先处理重组，再判断成交匹配与索引落后。`market` 中的扫描器继续通过池账本在同一连接上持有写锁并逐块提交。

### 持久化边界

- 目录发布通过 `BaseMapper.insert` 写入快照头，在同一 `TransactionTemplate` 中分批插入条目。重复指纹返回已有版本，条目约束冲突回滚整个新版本。读请求一次查询选出最新版本及其匹配条目。[目录 Mapper](../../backend/src/main/resources/mapper/CatalogMapper.xml)
- 池账本按数据库、链和池申请 MySQL 命名锁。一次 `PoolLedger.Session` 从获取锁到释放锁持有同一连接，区块与该块全部成交一起提交。批写失败时只回滚当前块，前一块仍可读。[池账本](../../backend/src/main/java/dev/stocktokendesk/market/poolindex/PoolLedger.java) · [账本 Mapper](../../backend/src/main/resources/mapper/PoolLedgerMapper.xml)
- 表结构与存量数据迁移由 Flyway 的版本化 SQL 管理，通过 `CatalogCli migrate` 显式执行。[迁移目录](../../backend/src/main/resources/db/migration)

## 测试、构建与运维

| 用途 | 建议组件 | 交付与验收 |
| --- | --- | --- |
| Java 与供应商测试 | JUnit Jupiter、WireMock、Testcontainers MySQL | 固定时钟测到期边界，模拟供应商超时、限流和契约变化，在真实数据库引擎测重复块段、崩溃恢复与聚合结果 |
| 前端与端到端 | Vitest、React Testing Library、Playwright、Foundry Anvil | 验证旧报价晚到、键盘搜索、移动视口和拒签。Anvil 配合测试合约覆盖授权与 Swap 回执，目标网络用独立样本复核部署和报价路线 |
| 构建、CI、部署 | Maven Wrapper、pnpm 锁文件、Docker、Compose | CI 顺序执行契约检查、类型检查、测试和镜像构建。Web 单独发布，Java 同一镜像按角色启动。Compose 提供本地 MySQL、API、Worker、Web。CI 托管与生产运行平台跟随实际代码和部署位置确定 |
| 指标、日志与告警 | Spring Boot Actuator、Micrometer、Prometheus、Grafana、SLF4J/Logback | 关联请求 ID、块段和报价错误。监测 RPC 限流、两级 checkpoint 差、报价延迟、拒绝原因及连接池等待。地址、交易哈希和报价 ID 放入适当权限的诊断记录，指标使用有限标签集合 |
| 服务入口与凭据 | TLS 反向代理或托管入口、同源 `/api` 转发、Java 环境密钥 | 浏览器只获得公开网络配置，服务端保存供应商密钥。报价接口按来源限流，签名前执行交易资格规则。匿名浏览与用户资格分别建模 |

## 外部组件的接入条件

| 依赖 | 当前选择与缺少的证据 | 影响的功能 |
| --- | --- | --- |
| Robinhood Chain RPC | 托管 HTTP RPC，Alchemy 为候选。记录网络、归档能力、日志区间限制、配额和真实块段成本后确定服务档位 | 链上读取、索引与报价 |
| 发行方目录、行情、日历与公司行动 | 分别接适配器。需验证全量枚举、证券映射、时延、历史覆盖及具体展示授权 | 全量目录、价格比较与事件分析 |
| Oracle | 按资产核验 Chainlink feed 地址、单位、更新时间和 multiplier 口径 | 对应资产的 Oracle 观测 |
| Uniswap 部署与用户资格 | 按链分别冻结 v3 Factory、Quoter、Router，以及 v4 PoolManager、Router、Quoter、hooks 支持范围、spender、ABI、币对和方向。用同一笔交易意图分别比对报价、模拟与钱包调用 | 可执行交易入口；研究页面按各自证据开放。v3 通过不代表 v4 hooks 可用 |
| 协议执行计划 | Java API 生成带协议标签的 `ExecutionPlan`，前端使用对应 ABI 解码器 | 共享用户审阅语义，隔离 v3 path 与 v4 PoolKey、命令序列和结算参数 |

首个纵向验收从本地发行方目录快照导入，经Flyway 管理的 MySQL、Spring MVC 和类型化 Web 客户端，到首页可搜索的一条记录。第二个验收贯通真实池的扫描、去重、覆盖区间和 ECharts。交易验收随后贯通 web3j 报价编码、viem 审阅核对和钱包回执。版本兼容性、RPC 预算和供应商授权依据随各自验收记录归档。

## 组件参考

- [Spring Boot WebClient 配置](https://docs.spring.io/spring-boot/3.5/reference/io/rest-client.html)与[WebClient 构造与资源管理](https://docs.spring.io/spring-framework/reference/6.2/web/webflux-webclient/client-builder.html)
- [Spring HTTP 客户端](https://docs.spring.io/spring-framework/reference/integration/rest-clients.html)与[Spring JDBC](https://docs.spring.io/spring-framework/reference/data-access/jdbc/core.html)
- [viem 调用解码](https://viem.sh/docs/contract/decodeFunctionData)与[ECharts 散点图](https://echarts.apache.org/handbook/en/how-to/chart-types/scatter/basic-scatter/)
