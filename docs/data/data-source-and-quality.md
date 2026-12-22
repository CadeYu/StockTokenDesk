# 数据来源与质量规则

本文供目录同步、链上索引、报价接口和股票市场页共用。MVP 资产范围限定为 RHJ 发行的 Stock Tokens。字段定义见[领域模型](../domain/rwa-equity-domain-model.md)，用户可见结果见[场景验收标准](../product/personas-and-use-cases.md)。以下为 MVP 设计，来源名称表示应接入的来源类别。具体供应商、授权范围、网络部署和时效数值待确认。

## 字段从哪里来

| 对象与字段 | 首选证据与同步方式 | 缺失或冲突时的结果 |
| --- | --- | --- |
| `UnderlyingSecurity` 的证券标识、ticker、名称、类型、交易所、币种、时区、状态 | 从获准使用的证券主数据同步，按稳定证券 ID 保存映射和生效区间；用 RHJ 目录核对 Token 对应证券 | 同名或 ticker 重用时保留发现记录，暂停相关映射的核验；没有类型证据时标为未知，不按 ticker 或名称猜测 |
| `Issuer`、`TokenizedAsset` 的发行方、目标证券、链与地址 | 仅从 RHJ 官方资产目录发现候选，保存目录快照和核验时间；按 `(chainId, contractAddress)` 匹配，并读取链上 `uid()` 核对目录 `id` | 其他来源只能补充 Uniswap 市场发现线索，不能将资产加入 RHJ 目录；目录拉取失败时保留上次有效快照和时间，单次缺席只触发复核 |
| `TokenizedAsset` 的名称、symbol、decimals；`TokenMultiplierObservation` 的值 | 在指定区块读取合约，保存地址、块高、块哈希、区块时间；历史换算使用目标块有效值 | 精度或单位不明时保留原始整数，停用依赖换算的展示和交易 |
| `TradingCapability`、`TokenizationWindow` | 按发行方规则版本同步 session、数量类型、时区、生效区间和状态 | 标明未知；分别评估资产能力、铸销窗口、池可用性、用户交易资格 |
| `OracleFeed` 与 `CHAINLINK_ORACLE` | 核对网络、feed 地址、标的、计价币、精度、更新策略及 multiplier 口径；按块读取答案和源更新时间 | 配置冲突时停用该 feed；可继续展示独立来源的价格 |
| `LiquidityMarket`、`LiquidityPool` 的身份、币对、费用配置和流动性状态 | 按已核验部署扫描建池事件，在指定块读取池状态。v3 按链和池地址定位；v4 按链、PoolManager、Pool ID 定位并核对 PoolKey 和 hooks | 未支持的版本标记 `UNSUPPORTED`。发现池后仍需验证具体交易路径 |
| `UNDERLYING_REFERENCE` | 按授权的行情源拉取或订阅，保存证券 ID、单位、实时／延迟／收盘口径、行情时间和 session | 回退源必须标明自身口径；昨日收盘可作为历史值展示 |
| `UNISWAP_SPOT`、`UNISWAP_TWAP` | 用同一池和指定块的状态计算 spot；TWAP 另存窗口起止及协议观测依据 | 窗口覆盖不足则隐藏 TWAP，保留可用的 spot |
| `RawChainLog`、`DecodedSwapEvent`、`MarketSwap`、`SWAP_EXECUTION` | 按块扫描日志，按部署版本解码；用该块的精度、币对方向和实际数量派生成交价及池成交额 | 保留解码失败的原始日志，把受影响的历史区间标为不完整 |
| `Quote` 的方向、数量、路径、Router、费用、预期与最低输出、有效期 | 按用户输入向已核验的报价适配器请求，记录报价块、报价时间及来源；按用户滑点计算最低输出并绑定交易参数 | 无路由或过期时返回具体原因；价格影响或费用无法可靠拆分时标为未知 |
| `MarketEvent` 的开收盘、财报与 `CorporateAction` | 交易所日历提供交易日与时段，按市场时区转换为 UTC，覆盖夏令时、节假日和提前收盘。财报与公司行动按公告或经授权的数据源增量同步，保留修订 | 无日历覆盖时 session 未知；保留公告时间、预定时间和实际生效时间的区别 |
| `AnalysisRange`、`LiquidityPosition` | 分析区间来自用户输入，绑定池和价格方向；若启用真实仓位读取，所有者、区间和流动性来自相应仓位合约 | 缺仓位证据时只返回区间分析；个人费用和收益留空 |
| `DataQualityAssessment`、内部 ID、记录时间 | 服务生成内部 ID、摄取时间与评估时间；按下述规则从各字段证据计算分项状态、总状态及原因 | 保留最近一次有效证据及其时间，向调用方返回受影响的用途 |

来源优先级按字段应用。RHJ 官方目录定义本项目的发行方纳入范围并提供 Token 与证券映射证据，合约负责指定块的状态，行情源负责其发布的证券价格。Uniswap 的 RWA 或股票分类不能证明发行方。同一语义有多个来源时，优先选身份已核验、授权覆盖当前用途且时效合格的主源。备用源须通过相同检查，并保留自己的 `sourceReference`。权威证据之间存在身份或单位冲突时保留双方记录，等待复核。每个链外来源分别记录内部存储、对用户展示、衍生指标和第三方再分发的授权依据；用途待确认时暂停对应输出。

## 时效判定

`observedAt` 记录观测时间，另存来源给出的事件或更新时间；摄取时间只衡量同步延迟。链上观测同时记录 `blockNumber`、`blockHash`。每次返回价格都带 `baseAsset`、`quoteAsset`、来源、时间、`freshnessStatus` 及适用的 session。链上报价资产用链和地址区分，法币使用币种代码。

| 数据 | 判定时钟和边界 | 过期后的行为 |
| --- | --- | --- |
| 正股参考价 | 按来源、报价类型和 session 配置最大年龄，从行情时间起算。收盘价另核对所属交易日 | 显示最后价格及其时段，停止当前溢折价计算 |
| Oracle | 按 feed 的源更新时间和已验证的更新策略配置最大年龄 | 标记 `STALE`，停止依赖此读数的比较 |
| 池状态与 spot | 同时检查来源块时间、距可信链头的块数及块哈希归属 | 显示最后观测块，刷新池状态 |
| TWAP 与历史成交 | TWAP 检查窗口末端时效与完整覆盖；历史成交按成交块时间展示，历史查询检查窗口覆盖及规范链归属 | 返回缺失窗口；老成交可用于对应日期的回放 |
| 可执行报价 | 取报价源有效期与本地报价 TTL 中较早的截止时间；只有本地提供期限时，使用已批准的本地 TTL。另检查报价块有效性和允许落后块数 | `now >= expiresAt` 或块失效时重新取价，用户重新确认变动后的结果 |

最大年龄和最大块差在等于阈值时仍合格，超出即 `STALE`。时间来自未来、缺少来源时间、所需策略未配置或无法核对链头时，新鲜度为 `UNKNOWN`。报价计算必须能确定截止时间。各阈值按网络、来源和用途配置并记录版本；冻结数值需要对应 feed 更新说明、行情延迟口径、RPC 落后样本和报价到签名的耗时样本。

## 同步失败与历史覆盖

索引器按块段拉取日志，以 `(chainId, blockHash, transactionHash, logIndex)` 去重。一个数据库事务保存该段日志及扫描 checkpoint；解码和派生分别记录已完成范围。RPC 超时或限流时重试同一范围，可缩小块段。失败范围保留为空洞。恢复时核对 checkpoint 的块哈希，遇到分叉则回到共同祖先，撤销孤块派生结果并重放。无法定位共同祖先时暂停发布受影响范围，等待从可信块恢复。确认深度与最大自动回退距离按网络待定。

LP 查询按池、区间方向和事件窗口报告覆盖范围。只有整个窗口扫描、解码及派生完成且无匹配成交，才显示零笔。部分覆盖时可显示已观测笔数、成交额及缺失时段；历史样本门槛未确定前，只展示观测记录和覆盖情况。

## 质量状态与功能开放条件

`DataQualityAssessment` 分别评估身份、Oracle、池与成交、参考价、公司行动。`VERIFIED` 表示该分项证据通过检查，`PARTIAL` 表示只覆盖部分字段或区间，`STALE` 表示超时，`MISSING` 表示缺少证据，`CONFLICTING` 表示证据矛盾，`UNSUPPORTED` 表示当前适配器无法解释该对象。按查询用途汇总：适用分项全通过为 `VERIFIED`，同一种失败覆盖所有适用分项时返回该状态，混合结果返回 `PARTIAL` 并列出每项原因。调用方依据所需分项决定动作，身份冲突始终阻断执行。

| 用途 | 开放条件 | 条件不足时 |
| --- | --- | --- |
| 股票页与目录 | 已有发现记录；只有可靠映射才能归到具体证券 | 身份待核验的记录可发现并标注原因 |
| 溢价／折价 | 明确两端的价格语义及报价方向；底层证券与 Token 映射有效；按观测时点换算每 Token 对应的股票单位；双方计价币一致，或有可追溯且同时有效的换汇观测；session 相容、双方新鲜、时间差在配置范围内 | 可展示各自获授权的原始价格，隐藏百分比并给出原因。USD、USDC、USDG 各自保留单位 |
| 买入或卖出 | 核验 Token、交易资格、该方向和数量、报价币、协议部署、路径与 Router。获取该金额的新鲜报价，绑定账户适用参数、滑点及最低输出；签名前复核网络、余额、gas、spender 和 allowance | 可查看报价或分析。缺授权时单独显示授权步骤，授权后重新检查报价。金额、账户、链、滑点或路径改变时原确认失效 |
| 交易回执 | 钱包广播后凭交易哈希追踪 receipt；按网络确认策略标注确认进度 | 拒签显示取消，等待 receipt 显示 pending，回执失败显示失败。成功回执后索引未到显示成功且明细同步中；回执所在块失效后重新跟踪 |

以买入为例，先将实际输入除以预计输出，得到每 Token 的报价成本。参考分母采用同计价币、同单位下大于零的参考价，溢折价等于报价成本除以参考价再减一。卖出使用预计输出除以实际输入。注明金额、费用口径和时间。时间差阈值、换算系数或 multiplier 是否已计入行情尚未明确时，关闭该比较。参考价或 Oracle 单独过期只影响依赖它的指标；交易入口由执行所需的证据决定。

## 公司行动确认

1. 在规范链上发现 multiplier 变化时记录前后值、区块和 Token，创建 `UNKNOWN_ADJUSTMENT`，状态为 `UNCONFIRMED`。
2. 用稳定证券 ID 匹配可信公告或经核验的数据记录，区分公告日、除权日、登记日及生效时间。证券层面的事件可独立确认。
3. 将已确认事件归因到具体 Token 还需发行方处理规则或明确映射，且生效窗口、比例或金额相符。证据不足时保留未确认关联。多项行动同时发生且无法区分时保留候选记录。
4. 来源矛盾时标记 `CONFLICTING`，撤回时标记 `CANCELLED`。保留前一版本及引用，重算受影响的时间窗。现金分红和拆股分别展示，个人收益需要独立仓位证据。

## 验收样例与待定项

| 输入 | 应观察到的结果 |
| --- | --- |
| 同一 ticker 对应两个不同地址，仅一个有发行方映射 | 目录保留两个地址，只有已核验地址可继续检查交易条件 |
| 周末有链上报价，参考价来自周五收盘 | 显示两端时间，隐藏当前溢折价；按链上报价和用户资格独立判断执行 |
| 授权成功时已到报价截止时间 | 保留授权结果，刷新报价后重新确认交易 |
| 索引器漏扫十个块，补扫后整段没有 Swap | 补扫前标注缺口，补扫并完成派生后显示零笔 |
| 已计入的 Swap 随孤块移除 | 重放后该笔从成交列表、区间笔数和成交额中一并移除 |
| multiplier 改变，只有相同 ticker 的分红新闻 | 展示链上调整和未确认原因，分红分类保持待核查 |

接入前需记录实际网络、发行方目录、行情及公司行动源、授权证据、交易资格依据、支持的协议版本和合约地址、报价资产与方向。上线对应功能前需冻结上述时效与重组参数、可比较的 session 组合、历史窗口及最少样本数。保存分析区间与读取真实仓位仍由产品范围决定。

### F06 v3 预览报价

`GET /api/chains/{chainId}/v3/pools/{pool}/quote` 接收 `direction`、`amountInRaw`、`slippageBps`。当前交易对为 Robinhood Chain 主网 RBLX/USDG，费率 `10000` pips。`BUY` 表示用 USDG 买 RBLX，`SELL` 表示卖 RBLX 得 USDG。输入金额使用十进制正整数字符串。滑点以整数 bps 表示，取值从 0 至 9999。

返回的 `tokenIn`、`tokenOut` 包含合约地址、符号和精度。`expectedOutRaw` 来自该方向和金额的 QuoterV2 调用。`minimumOutRaw` 等于预计输出乘以 `(10000 - slippageBps) / 10000` 后向下取整。两个字段都按输出资产最小单位编码为十进制字符串。`blockNumber`、`blockHash` 和 `quoter` 标明链上来源，`observedAt` 表示 API 完成观测的 UTC 时刻。相同区块适合复核，同一请求的不同区块可能给出不同金额。

此阶段 `executable` 固定为 `false`。生产报价 TTL、最大块差和账户级执行检查仍待冻结。客户端每次修改池、方向、金额或滑点都需重新请求。参数错误返回 400，未接入池返回 404，该金额无法获得完整报价或最低输出舍入为零返回 422，RPC 故障返回 503。

### F07 v4 预览报价

`GET /api/chains/{chainId}/v4/pools/{poolId}/quote` 按 32 字节 PoolId 选池。当前接入主网 `4663` 的 RBLX/USDG 静态费率池。`poolKey` 包含按地址顺序排列的 USDG、RBLX、费率 `10000` pips、tick spacing `100` 和零 hook 地址。请求参数与 F06 同名，`amountInRaw` 的范围为正 `uint128`。

成功时响应 `V4_EXACT_INPUT_PREVIEW`，保留 PoolManager、PoolId、PoolKey、Quoter、输入输出资产、最小单位金额、报价块、哈希和观测时间。最低输出沿用 F06 的整数舍入规则。`executable=false` 表示本次结果供审阅。

匹配该 PoolId 的 `NotEnoughLiquidity` 通过 HTTP 422 的 `reason=INSUFFICIENT_LIQUIDITY` 表示。该结果只适用于本次金额、方向和报价块。依赖故障返回 503，身份格式错误返回 400，未接入的 PoolId 返回 404。

### 本地分叉执行计划

计划引用 `4663` 部署的资产与池身份，报价状态与签名均取自本地 `31337` 分叉。签名前核验报价块哈希、区块差、最新块时间和本次请求经过时间。达到期限时重新询价，超过允许块差或发现报价块被替换时同样处理。授权回执成功会废弃原计划。`FORK_QUOTE_TTL_SECONDS` 和 `FORK_QUOTE_MAX_BLOCK_LAG` 只控制本地测试。

## LP 时间窗口的历史覆盖（F10.1）

区块时间取自目标链 RPC 块头的 `timestamp`，以 Unix 秒保存。用户选定时区后前端提交 UTC，时间接口也接受带明确偏移的整秒时间。服务在同一只读事务中解析时间并统计成交。起止秒相同时，该秒的所有区块都纳入分析。

按链与池查找严格早于起点和严格晚于终点的已索引区块。两者之间的每个高度都必须有窗口内的时间戳。如果两个边界区块高度相邻，可以证明窗口内没有区块，成交数为零。缺少任一边界、内部缺块或时间缺失时返回 `TIME_COVERAGE_UNKNOWN`，计数为空。池正在恢复重组时优先返回 `REORG_PENDING`。

部署先应用 Flyway V4，再启动索引器与 API。迁移前的块头保留空时间，原区块查询仍可复核历史。常规扫描从 checkpoint 续扫，重新提交已扫描范围不会回填时间。需要复核旧窗口时，可在独立库从包含两侧边界的块段重扫并与原账本核对。

## F11 申报事件来源与覆盖

首版内部研究样本来自 [SEC submissions](https://data.sec.gov/submissions/CIK0001315098.json) 的 `filings.recent`。以 accession number 标识申报，`acceptanceDateTime` 作为 SEC 接收时刻，`reportDate` 仅用于标识报告期。财报发布会、业绩公告另需各自的发生时间。2026-12-09 核对的 RHJ 目录记录显示 RBLX Token 的 ISIN 为 `US7710491033`。冻结映射将该合约、RHJ UID 与 Roblox 申报主体 CIK `1315098` 关联，仅供这些公司级事件使用。API 对当前目录的链、地址、UID 精确匹配后才返回样本。

[冻结样本](../../backend/src/main/resources/events/sec-quarterly-filings.json)收录三条 2026 年 10-Q，按接收时间倒序展示。新增申报和修订需要显式更新样本。列表为空表示本样本没有匹配记录。五分钟是观察窗口的界面默认值，不代表统计显著性门槛。窗口的成交覆盖沿用 F10.1 的按池证据。

### 事件窗口的历史回填

[采集脚本](../../scripts/research/capture-filing-window.py)按申报编号、已核验 v3 池和链 ID 定位窗口。时间范围覆盖前后各五分钟，额外保留两端各一个边界区块。逐块核对高度、时间与父哈希，分段按池和 Swap topic 获取日志，核对每条日志的块哈希，结束时重新读取末块。断点缓存可复用已拉取的块头批次，整段校验在每次续采时执行。全部成功后才发布压缩文件。

F10 索引器按池维护连续 checkpoint。复查与现有覆盖相隔较远的历史事件时，在独立研究库回放冻结样本，通过实际索引器写入块头与成交。浏览器验收依据原始日志独立解码成交金额，比较两个窗口的实际区块、成交分类与样本数。

## 公司资料观察值

资产首页将公司事实和品牌展示配置分开保存。`CompanyProfileObservation` 负责公司名称、法定名称、交易所、行业和来源；`AssetPresentation` 负责主题色、Logo、背景 motif 和页面文案。两者使用同一个 Token 主键，但可以独立更新和降级。

| 字段 | 当前来源 | 当前状态 | 生产要求 |
| --- | --- | --- | --- |
| 公司展示名、法定名称、交易所、行业 | 项目维护的 `PROJECT_CURATED` 记录 | `CURATED` | 接入获准证券主数据后，保存来源与证券 ID，并按证据升级为 `VERIFIED` |
| 官网 | 当前为空 | `UNAVAILABLE` | 只有在来源和展示授权确认后才写入 |
| `source`、`sourceUrl`、`observedAt` | 资料维护记录 | 必填来源名，可选来源链接 | 每次更新保留观测时间，不能把配置时间冒充财报时间 |

API：

```text
GET /api/catalog/{chainId}/{address}/company-profile
```

未知 Token 返回 `404`，目录快照不可用返回 `503`，已知 Token 但没有公司资料时返回 `200` 和 `qualityStatus=UNAVAILABLE`。前端必须展示质量状态，不得因为没有资料而猜测公司名称、交易所或行业。

## 财务指标观察值

财务指标使用独立的 `financial_metric_observation` 表，不从 UI 文案或 filing 标题推导数值。`value_decimal` 使用十进制字符串保存，`period_end` 是业务主键的一部分且必须存在。指标只有在来源、单位和报告期都能核验时才能写入并标记 `VERIFIED`。

API：

```text
GET /api/catalog/{chainId}/{address}/financial-metrics
```

F15.5 阶段没有获准且已核验的指标同步源，所以当时数据库保持空集合，页面明确展示不可用状态。F15.9 已接入受控的 SEC Company Facts 同步后，只有来源、期间、单位和质量状态完整的观察值才会进入数据库。

## F15.7 财务数据来源调研结论（2026-12-21）

本节记录财报指标接入前的外部调研结论。它是供应商选择和适配器设计依据，不代表已经取得商业数据授权，也不代表生产环境已经启用财务指标同步。

### 结论先行

首选方案是 **SEC 官方数据 + StockTokenDesk 自有标准化适配层**，而不是直接把某个聚合 API 的响应暴露给前端。SEC 的 submissions API 适合识别申报、报告期和 accession number；Company Facts API 适合读取公司级 XBRL facts。两者都属于外部证据，进入数据库前仍必须完成 CIK 映射、期间判断、单位换算、修订选择和质量评估。

商业聚合 API 可以作为后备源或加速源，但只有在明确确认以下事项后才能用于公开页面：生产访问、缓存和历史持久化、网页展示、派生指标、公开 API 返回以及第三方再分发。免费试用或能成功请求，不等于取得这些权利。

### 官方 SEC API

| API | 适合用途 | 不能直接假设的事项 |
| --- | --- | --- |
| `data.sec.gov/submissions/CIK##########.json` | 申报列表、form、filing date、report date、accession number、主文档定位 | 不提供已经统一口径的 Revenue、EPS 或 Operating margin |
| `data.sec.gov/api/xbrl/companyfacts/CIK##########.json` | 公司级 XBRL facts、单位、期间、form、frame、accession 和 filed 信息 | 不同公司不保证使用完全相同的 tag；不能把最新数组元素直接当作最新季度事实 |
| SEC filing/XBRL 文档 | 在 Company Facts 不足时核对原始申报和上下文 | HTML/XBRL 解析、修订和自定义 taxonomy 需要额外适配 |

SEC 的公开 API 访问需要遵守 User-Agent、请求频率和公平访问要求。生产接入应使用带身份标识的 HTTP Service Client、超时、有限退避和本地缓存，不应让页面请求直接访问 SEC。API 文档和公平访问说明应作为运行配置和运维检查的依据。

### 实际覆盖验证

本轮使用 SEC 公开 Company Facts 接口对 AAPL、RBLX 和 TTWO 做了真实读取验证，结果如下：

| 资产 | Revenue | Net income | EPS | Operating income | 结论 |
| --- | --- | --- | --- | --- | --- |
| AAPL | 存在 `RevenueFromContractWithCustomerExcludingAssessedTax` | 存在 `NetIncomeLoss` | 存在 diluted/basic EPS | 存在 `OperatingIncomeLoss` | 可进入标准化原型 |
| RBLX | 存在 revenue、net income、diluted/basic EPS | 存在 | 存在 | 存在 | 可进入标准化原型 |
| TTWO | 存在 revenue、net income、diluted/basic EPS | 存在 | 存在 | 存在 | 可进入标准化原型 |

这只证明三个样本在当前 SEC Company Facts 快照中存在可用事实，不证明 205 个 RHJ 资产都能用相同 tag，也不证明每个季度都能得到同样完整的事实。`Operating margin` 在首版应作为派生指标保存为 `OperatingIncomeLoss / Revenue`，并在模型中标记 `DERIVED`，不能伪装成公司直接申报的单独字段。

### 开源项目

| 项目 | 主要能力 | 适合 StockTokenDesk 的位置 | 限制 |
| --- | --- | --- | --- |
| `edgartools` | Python 读取 SEC filings、XBRL、Company Facts 和财务报表 | 研究脚本、离线映射、回归样本生成 | 不应把 Python 库直接放进 Java API；生产仍需审查版本、缓存和 SEC 访问策略 |
| `sec-edgar-downloader` | 下载 SEC filings | 原始申报归档或离线重放 | 不是标准化财务指标服务，需自行解析和归一化 |
| `sec-parser` | 解析 SEC filing 文档结构 | 需要从 filing 文本补充抽取时使用 | 不能替代 Company Facts 的事实选择和财务语义校验 |

开源项目可以降低研究和离线导入成本，但许可证只解决代码使用问题，不自动授予 SEC 数据的公开展示或再分发权，也不替代业务口径和质量规则。

### 商业聚合 API 的调研结论

| 来源 | 常见能力 | 对当前项目的判断 |
| --- | --- | --- |
| Financial Modeling Prep | income statement、balance sheet、cash flow、ratios 等标准化接口 | 适合作为候选后备源；需逐项确认套餐、缓存、公开展示和再分发许可 |
| Polygon/Massive | 股票基本面和财务报表接口，覆盖标准化财务数据 | 适合行情与基本面一体化评估；需要确认当前套餐是否包含财务数据和网页展示权 |
| Alpha Vantage | `INCOME_STATEMENT` 等基础财务接口，年报/季报形式清晰 | 适合快速原型和低频研究，不应在未核实限流与商业许可前作为生产唯一来源 |
| Financial Datasets | 面向程序使用的财务报表 API | 适合快速验证标准字段；需确认历史范围、修订语义及公开产品授权 |
| SimFin | 标准化财务数据集和 API | 适合离线研究和批量导入评估；需单独核对 API 与数据集的许可证边界 |
| Tiingo | 基本面和市场数据 API | 适合作为候选供应商比较，不应假设所有字段和用途包含在同一套餐 |
| Finnhub | 公司财务报表和基本面接口 | 可作为供应商适配器候选；需确认历史、限流和网页再分发条件 |
| Intrinio | 企业级基本面、报表和数据产品 | 数据质量和合同能力较强，但成本和授权谈判应作为独立项目评估 |

这些供应商的字段名称、历史修订、报告期定义和商业条款不同。不能在 `FinancialMetricObservation` 中直接存储供应商原始 JSON；必须先转换为内部契约，并保存供应商记录 ID、原始 tag/field、报告期、单位、来源 URL、observedAt、质量状态和 `reported/derived` 类型。

### 进入生产前的最小适配流程

```text
RHJ Token
    -> UnderlyingSecurity
    -> SecurityMaster(CIK, ticker, legalName)
    -> SEC Submissions
    -> FilingFact(raw tag, unit, period, accession)
    -> FinancialMetricNormalizer
    -> FinancialMetricObservation
    -> Asset homepage
```

标准化器至少需要处理：

- CIK 映射和证券主体核对；
- quarterly duration、year-to-date duration 和 annual duration 的区分；
- `10-Q`、`10-K`、amended filing 的优先级；
- `USD`、`USD/share`、百分比和 XBRL scale；
- diluted EPS 与 basic EPS 的选择；
- 同一事实的修订和重复投递；
- Revenue/Net income/Operating income 的 tag 候选顺序；
- Operating margin 的派生公式和分母为零处理；
- 事实无法核验时返回 `UNAVAILABLE` 或 `REVIEW_REQUIRED`，不得写入估算值。

### 推荐的下一步

1. 新增离线 `SecurityMaster` 样本，把 AAPL、RBLX、TTWO 与 CIK 绑定，并保存核对依据。
2. 编写只读 SEC Company Facts 适配原型，不接入公开 API，不写入 `VERIFIED` 生产数据。
3. 为每个指标建立 tag 候选和期间选择测试，固定 AAPL、RBLX、TTWO 样本。
4. 让标准化结果写入当前 `FinancialMetricObservation` 前先经过 `reported/derived` 和质量状态判定。
5. 完成 SEC 数据缓存、公开展示和再分发许可审查后，再决定是否启用生产同步。
6. 只有 SEC 适配覆盖不足或合规/运维成本不可接受时，再对商业供应商做同口径 PoC 比较。

在上述步骤完成前，资产首页继续显示明确的财务指标未接入状态，不恢复任何示例数字。

### F15.9 SEC Company Facts 离线同步原型

已完成首个真实数据闭环。后端使用 `SecCompanyFactsHttpClient` 通过 `ProviderHttp` 和 `WebClient` 请求 SEC Company Facts，`SecCompanyFactsNormalizer` 在边界内解析 XBRL facts，再由 `FinancialMetricPersistenceService` 以幂等 upsert 写入 `financial_metric_observation`。

当前受控映射仅包含：

```text
AAPL -> CIK 0000320193
RBLX -> CIK 0001315098
TTWO -> CIK 0000946581
```

同步命令：

```sh
CATALOG_DB_URL='jdbc:mysql://127.0.0.1:3306/stocktokendesk' \
CATALOG_DB_USER='root' \
CATALOG_DB_PASSWORD='<local-password>' \
SEC_USER_AGENT='StockTokenDesk/0.1 (contact=<contact-email>)' \
mvn -f backend/pom.xml -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli \
    -Dexec.args='financial-sync' exec:java
```

同步过程只处理 `security_master` 中质量状态为 `VERIFIED` 的证券，不自动遍历全部 205 个 Token。Revenue、Net income 和 EPS 保存为 `REPORTED`。Operating margin 使用相同报告期的 operating income / revenue 计算，并保存为 `DERIVED`。重复运行会更新相同业务主键，不产生重复观察值。

`GET /api/catalog/{chainId}/{address}/financial-metrics` 仍然只读数据库。资产首页选择最新报告期展示四项指标，并保留来源、报告期和数据类型。SEC 请求不会发生在浏览器中。

当前限制：

- 还没有定时调度、失败队列和供应商健康监控；
- 只配置 AAPL、RBLX、TTWO，其他资产继续显示明确空状态；
- 证券主数据和 CIK 映射仍需要正式审核流程；
- SEC 数据缓存、公开展示和再分发许可仍需要完成产品合规审查；
- 当前同步脚本是离线运维入口，不是公开用户可调用的 HTTP 写接口。

### F16.1 资产首页聚合契约

资产首页使用以下只读接口：

```text
GET /api/catalog/{chainId}/{address}/homepage
```

后端在这个接口中统一返回 Token 身份、资产主题、公司资料、财务指标和各模块状态。前端不再根据多个响应自行判断资料是否已核验。

每个状态块都保存：

- `status`：`VERIFIED`、`CURATED`、`FALLBACK`、`AVAILABLE`、`UNAVAILABLE`、`REVIEW_REQUIRED` 或 `STALE`；
- `source`：产生该判断的来源；
- `sourceUrl`：来源地址，没有来源时为 `null`；
- `observedAt`：来源观测时间，没有观测值时为 `null`；
- `reason`：用户可以理解的状态原因。

当前状态规则如下：

- `underlyingSecurity` 没有经过批准的证券主数据映射时返回 `REVIEW_REQUIRED`；
- `presentationStatus` 没有后端维护的主题资料时返回 `FALLBACK`，页面只能使用通用主题；
- `companyProfileStatus` 没有公司资料时返回 `UNAVAILABLE`；
- `financialMetricsStatus` 没有已保存的确认指标时返回 `UNAVAILABLE`；
- `poolDiscoveryStatus` 表示市场页可以运行池发现，不代表池有可执行流动性；
- `tradingCapabilityStatus` 在报价、选定池、用户资格和实时流动性都未完成检查前保持 `REVIEW_REQUIRED`。

这个接口不会触发 SEC 请求，不会写入数据库，也不会把缺失资料转成零值。页面可以进入全部目录资产，但每个未完成资料块都必须保留真实状态。

### F16.3 首页契约回归门禁

`scripts/verify/asset-homepage-coverage.cjs` 从目录接口读取当前快照，逐个调用 `homepage` 接口，并校验：

- Token 的链、地址、ticker、RHJ UID 和映射状态；
- 资产主题的身份、地址、ticker 和主题对象；
- 公司资料的身份；
- 财务观察值的指标、十进制字符串值、单位和来源类型；
- 所有状态块的状态枚举、来源、观测时间和原因；
- 总体数据质量状态和原因。

脚本默认使用 `http://127.0.0.1:8080`，可以用 `BASE_URL` 指向其他环境。并发数固定为 8，避免回归检查本身耗尽数据库连接。任何一个资产返回非 2xx、身份不匹配或状态块缺字段，脚本都会返回非零退出码。

### F16.4 通用视觉 fallback

未配置经维护者审核的资产展示资料时，后端仍为每个 RHJ Token 返回可渲染的通用主题。主题选择输入是规范化的 `(chainId, contractAddress)`，通过稳定的 SHA-256 摘要从有限色板中选择；它不使用 ticker，也不根据名称推断公司品牌。这样同一 Token 在不同请求中保持一致，同时不同 Token 可以获得不同的视觉调性。

通用主题的 `motif` 固定为 `GENERIC_MARKET`，`logoSrc` 保持为空，资料质量固定为 `FALLBACK`。主题颜色只服务于识别、层次和可读性，不表示官方品牌色、公司事实或数据质量。资料完成审核后，数据库中的 curated presentation 可以按同一 Token 身份替换 fallback，而不会改变 Token 主键或其他领域数据。

### F16.5 受控资产展示资料审核

`asset_presentation` 现在同时保存视觉资料和治理元数据：`source_name`、`source_url`、`review_status`、`reviewed_at` 与 `reviewed_by`。`review_status` 是闭集状态，不等同于 `quality_status`：前者表示发布审核阶段，后者表示资料质量语义。

公开资产首页只读取 `APPROVED` 记录。`DRAFT`、`REJECTED`、`RETIRED` 或不存在的记录都回到 F16.4 通用视觉 fallback。fallback 不暴露未审核的 Logo、颜色、公司文案或主题事实。

审核状态转换由后端维护：

```text
DRAFT   -> APPROVED | REJECTED
REJECTED -> DRAFT
APPROVED -> RETIRED
RETIRED -> DRAFT
```

目前通过受控 CLI 执行审核状态变更，避免在尚未建立身份认证和授权体系前开放匿名 HTTP 管理接口：

```sh
mvn -q -f backend/pom.xml exec:java \
  -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli \
  -Dexec.args='presentation-review 4663 <contract-address> APPROVED <reviewer>'
```

`reviewer`、状态转换和影响行数均在服务边界校验。审核动作记录在当前展示记录上，后续若需要完整审计历史，应新增不可变 review event 表，而不是覆盖现有字段。

### F16.6 不可变审核事件历史与运营审核界面

`asset_presentation.review_status` 只表达当前发布状态；它不是审计历史。F16.6 新增 `asset_presentation_review_event`，每次审核转换追加一条事件，保存：

- Token 身份：`chain_id` 与 `contract_address`；
- 转换前后的审核状态；
- 审核人；
- 必填的审核理由；
- 发生时间。

事件表只提供追加写入和读取能力，不提供更新或删除业务接口。数据库外键保证事件必须对应现有展示资料，状态值通过 `CHECK` 约束限制在 `DRAFT`、`APPROVED`、`REJECTED` 和 `RETIRED` 内。V10 会为迁移前已存在的展示资料写入一条初始事件，明确这是历史回填而不是一次新的人工审核。

审核服务在同一个事务中更新当前状态并插入事件。如果任一写入失败，当前状态和历史事件都回滚，避免出现“页面已发布但没有审计记录”或“有审核记录但当前状态未改变”的不一致。

审核状态机保持如下闭集转换：

```text
DRAFT      -> APPROVED | REJECTED
REJECTED   -> DRAFT
APPROVED   -> RETIRED
RETIRED    -> DRAFT
```

运营审核界面通过受控管理 API 读取队列、查看单个资产的完整事件历史并提交审核动作：

```text
GET  /api/admin/asset-presentations/queue
GET  /api/admin/asset-presentations/{chainId}/{address}
POST /api/admin/asset-presentations/{chainId}/{address}/review
```

当前版本使用 `X-Asset-Review-Token` 与 `ASSET_REVIEW_ADMIN_TOKEN` 做最小化管理边界。Token 缺失或不匹配时返回 `403`；审核人、目标状态和理由在服务边界校验。该机制不是完整身份系统，也不等同于 RBAC、多人复核或商标授权证明，后续需要替换为正式认证、角色权限和审计留存策略。

公开资产首页仍只消费 `APPROVED` presentation。`DRAFT`、`REJECTED`、`RETIRED` 以及没有展示记录的资产继续返回 F16.4 通用 fallback。

## F16.7A 公司资料候选发现第一纵切片

F16.7A 先发现候选资料，不直接修改公开的 `company_profile_observation`，也不把未审核结果发布到资产首页。同步读取 `CatalogService.latest()` 返回的最新 RHJ 目录快照，再读取 SEC 的 `company_tickers.json` 参考文件，按规范化 ticker 做确定性匹配。

候选结果写入 `company_profile_candidate`，身份主键仍是 `(chain_id, contract_address)`。每次同步使用幂等 upsert，同一 Token 不会因为重复运行产生重复记录。`observed_at`、来源 URL 和原因会随最新同步更新，便于运营审核和后续补充证券主数据。

候选状态含义如下：

| 状态 | 规则 |
| --- | --- |
| `VERIFIED` | SEC reference 中存在唯一精确 ticker 匹配。此状态只证明 CIK 和法定名称的身份候选，不代表 sector、industry、exchange 或 website 已补全。 |
| `REVIEW_REQUIRED` | ticker 不存在于 SEC reference，或出现多个匹配，需要人工证券映射。ETF-like 资产目前进入此状态并保留明确原因。 |
| `UNAVAILABLE` | 当前同步无法形成可审核候选时使用。必须保存失败原因，不能静默省略 Token。 |

SEC reference 的请求使用配置的 `SEC_USER_AGENT`，地址可用 `SEC_COMPANY_TICKERS_URL` 覆盖。同步 CLI 为：

```sh
mvn -q -f backend/pom.xml exec:java \
  -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli \
  -Dexec.args=company-profile-batch-sync
```

CLI 输出各候选状态的数量。HTTP fixture 和持久化测试覆盖数字键 JSON 解析、CIK 补零、精确匹配、缺失 ticker、重复同步和 V11 迁移。候选表是内部审核输入，不是公开公司资料表；只有后续人工审核和资料补全完成后，才允许写入或发布正式资料。

## F16.7A-2 证券主数据候选审核与公司资料发布

F16.7A-2 把候选发现和公开资料之间的审核边界正式落地。候选同步仍只写入 `company_profile_candidate`，不会直接改变资产首页。运营审核通过后，后端才在同一个事务中写入 `security_master` 和 `company_profile_observation`。

```text
company_profile_candidate
    -> security_master_review
    -> APPROVED
       -> security_master
       -> company_profile_observation
       -> security_master_review_event
```

`security_master_review` 保存当前审核草稿和状态。它保留候选的 CIK、法定名称和 SEC 来源，同时允许运营人员补充或修正展示名称。`sourceSet` 保留为 JSON 数组，但 MVP 只允许使用 `SEC_COMPANY_TICKERS`。没有 SEC 证据时不能把候选发布为已核验资料。

审核状态是闭集状态机：

```text
PENDING  -> APPROVED | REJECTED
REJECTED -> PENDING
APPROVED -> RETIRED
RETIRED  -> PENDING
```

`APPROVED` 的前置条件是十位 CIK、法定名称和至少一个来源证据。批准时：

- `security_master` 写入 `VERIFIED` 的 Token 到底层证券映射；
- `company_profile_observation` 写入 `VERIFIED` 的公开公司资料；
- `security_master_review` 更新为 `APPROVED`；
- `security_master_review_event` 追加不可变审核事件。

如果任一步失败，整个事务回滚。拒绝和待重新审核不会发布公司资料。退休已发布资料时，映射降级为 `REVIEW_REQUIRED`，公司资料降级为 `UNAVAILABLE`，不删除历史记录。

### 证券来源职责

MVP 只使用 SEC，避免多个供应商之间产生身份冲突和授权复杂度：

| 来源 | 本项目承担的职责 | 当前状态 |
| --- | --- | --- |
| SEC | CIK、法定名称、申报和 Company Facts 财务事实 | 唯一生产证券数据来源 |
| Robinhood | RHJ 发行目录和 Token 发行边界 | 发行方边界来源，不承担通用证券主数据 |
| IBKR | 交易所、本地 symbol 和合约描述 | 不纳入 MVP |
| Yahoo Finance | 研究或行情补充信息 | 不纳入 MVP |

来源名称不能代替来源内容。当前只有 SEC 的唯一 ticker 匹配可以作为审核依据。

审核 API 使用与展示资料审核相同的内部边界：

```text
GET  /api/admin/security-master-reviews/queue
GET  /api/admin/security-master-reviews/{chainId}/{address}
POST /api/admin/security-master-reviews/{chainId}/{address}/review
```

当前使用 `X-Asset-Review-Token` 与 `ASSET_REVIEW_ADMIN_TOKEN`。这是本地和受控内部环境的最小保护，不是公开部署的最终认证方案。运营页面位于 `/admin/security-reviews`，只负责展示候选、提交审核动作和显示历史，不复制后端审核规则。

## 证券主数据来源收敛决定（2026-12-22）

MVP 证券主数据只使用 SEC，不再为 IBKR、Robinhood 或 Yahoo Finance 建立补充适配器。这样可以减少供应商契约、授权、缓存和数据冲突带来的复杂度。

当前唯一生产来源：

```text
SEC company_tickers.json
    -> CIK
    -> legalName
    -> security identity candidate

SEC Company Facts
    -> filing-backed financial observations
```

SEC ticker reference 的唯一精确匹配可以证明当前候选的 CIK 和法定名称候选。它不能自动提供交易所、行业、网站，也不能证明 ETF 的完整分类。因此这些字段在没有 SEC 或人工证据时保持空值。

IBKR、Robinhood、Yahoo Finance 不纳入当前 MVP 的实现范围。它们不再作为待实现 feature，除非未来 SEC 数据不足以满足某个明确的产品需求，并且届时重新确认 API 访问和再分发权限。

## F16.7A-3 ETF-like 资产的 SEC 基金身份

普通 `SEC company_tickers.json` 适用于公司 ticker 候选；对 ETF-like 资产，使用 SEC 官方 mutual fund reference：

```text
https://www.sec.gov/files/company_tickers_mf.json
```

该文件的事实行按以下字段解释：

```text
[registrant CIK, series ID, class ID, ticker]
```

项目将它们写入 `security_fund_identity`：

| 字段 | 语义 |
| --- | --- |
| `registrant_cik` | 基金注册主体 CIK；不是基金系列的唯一身份 |
| `series_id` | SEC 基金系列身份 |
| `class_id` | SEC 份额类别身份 |
| `ticker` | SEC reference 中的 ticker 事实 |
| `quality_status` | 当前匹配仍为 `REVIEW_REQUIRED` |

基金身份的业务主键仍是 RHJ Token 的 `(chain_id, contract_address)`。`registrant_cik + series_id + class_id` 是外部证券事实，不替代 Token 主键，也不直接替代用户可读的基金展示名称。

同步边界：

```text
RHJ catalog
    -> company_profile_candidate.REVIEW_REQUIRED
    -> exact ticker match in SEC company_tickers_mf.json
    -> security_fund_identity
```

不能对全量 Token 直接匹配 mutual fund reference。SEC 文件中的 ticker 可能与普通股票 ticker 碰撞；例如 `SPCX` 在基金 reference 中有记录，但 RHJ `SPCX` Token 是 SpaceX 普通股票。只有已经进入 ETF-like 审核候选集合的 Token 才允许进入本同步路径。

缺失、多个匹配或目录中找不到对应 Token 时，不写入已核验身份；记录同步报告中的 `skipped` 或 `ambiguous` 数量。匹配成功也不自动发布基金名称、管理人、指数成分或公司主题。展示发布必须经过后续证券审核，并保留来源、观测时间和质量状态。

## F16.7A-4 基金身份审核与发布规则

`security_fund_identity` 是 SEC 基金身份证据表，不是公开证券主数据本身。它的 `quality_status` 表示基金系列身份证据的状态，不能单独代表资产首页已经获得可发布的基金资料。

审核队列将以下字段合并展示：

```text
registrant CIK
series ID
class ID
fund evidence source
fund evidence quality status
operator-provided legal name
operator-provided display name
```

ETF 的批准必须满足：

```text
securityType == ETF
request.cik == security_fund_identity.registrant_cik
sourceSet contains SEC_COMPANY_TICKERS_MF
fund identity exists
fund identity quality_status != UNAVAILABLE
legalName and displayName are explicitly supplied
```

`registrant_cik` 只能证明注册主体，不能自动产生基金系列名称。运营人员填写的展示资料必须与审核原因和 SEC 来源一起保存；系统不从 ticker、registrant 名称或 Token 名称推导 ETF 的完整展示身份。

批准和退休沿用现有审核事务边界。批准不会删除候选证据；退休不会删除历史事件，只会把当前基金身份质量降级为 `REVIEW_REQUIRED`。前端只显示后端审核结果，不复制这些审核条件。


### ETF 基金身份在资产首页的展示边界

`security_fund_identity` 是 SEC mutual fund reference 的证据表，不是普通公司主数据的替代品。资产首页将它映射为独立的 `fundIdentity` 上下文：

- `registrantCik`、`seriesId` 和 `classId` 只表达 SEC 基金注册与份额类别证据；
- `REVIEW_REQUIRED` 可以用于透明展示候选证据，但不能作为已确认基金名称或品牌的依据；
- `VERIFIED` 只表示通过现有审核流程发布的基金身份；
- 没有记录时返回 `null`，不能用空字符串、零值或普通股票公司资料填充；
- 基金身份不推断管理人、指数、成分股、Logo、主题色或背景 motif。


### SEC Company Facts 批量同步报告

财报同步必须区分四个结果：

- `eligibleAssets`：已经通过证券主数据审核、允许请求 SEC Company Facts 的资产；
- `synchronizedAssets`：成功归一化并写入至少一条财报观察值的资产；
- `noObservationAssets`：SEC 响应成功，但当前规范化器没有得到支持指标的资产；
- `failures`：请求、响应解析或供应商边界错误。失败列表包含 CIK 和稳定错误原因，不包含凭据或完整敏感请求信息。

批量命令只有在失败列表为空时才允许以成功结束。部分成功的数据保留，下一次运行通过幂等 upsert 继续收敛。没有观察值不能转换为零，也不能用其他公司的数据填充。


### 资产首页财报覆盖验收状态

`financial-coverage` 使用以下优先级生成每个资产的验收状态：

```text
FUND_REVIEW_REQUIRED
    > SECURITY_REVIEW_REQUIRED
    > NO_FINANCIAL_OBSERVATION
    > FINANCIAL_READY
```

基金身份待审核优先于普通财报数量，避免 ETF-like 资产因为其他表中存在数据而被误显示为已确认资产。`FINANCIAL_READY` 只表示数据库中存在至少一条 `VERIFIED` 财报观察值，不代表四项指标都齐全；页面仍须按每个指标的实际可用性展示。


## F16.7A-8 财报覆盖报告的运营展示

财报覆盖报告现在通过只读管理员接口提供给运营审核页面：

```text
GET /api/admin/financial-coverage
X-Asset-Review-Token: <ASSET_REVIEW_ADMIN_TOKEN>
```

接口读取最新 RHJ 目录快照，并返回每个资产的覆盖状态、已核验指标数量和最新报告期，同时返回状态汇总。它复用现有资产资料审核 token，不新增用户账户、RBAC 或独立的财报审核状态机。

运营页面 `/admin/financial-coverage` 只做观察和筛选：

- 搜索 ticker 或 Token 名称；
- 按 `FINANCIAL_READY`、`NO_FINANCIAL_OBSERVATION`、`SECURITY_REVIEW_REQUIRED` 和 `FUND_REVIEW_REQUIRED` 筛选；
- 查看证券身份质量、基金身份质量、指标数量和最新报告期；
- 不编辑财报，不批准证券身份，也不把无观察值转换成零。

前端在 API 边界校验状态集合和字段类型，但不复制后端的状态优先级。财报展示资格仍由后端 `FinancialCoverageService` 统一计算：基金审核优先于证券审核，证券审核优先于财报观察值可用性。


## F16.7A-9 财报覆盖记录与资产首页的联动

运营覆盖表中的每条资产记录都可以打开对应的资产首页：

```text
/market/{chainId}/{contractAddress}
```

链接使用 Token 的链 ID 和合约地址，而不是 ticker。这样即使 ticker 缺失、重复或发生变更，运营人员仍然会进入正确的 RHJ Token 页面。页面不为每个资产额外请求一次首页接口，也不在前端重新计算 `FINANCIAL_READY` 等状态。

覆盖报告负责回答“数据库中哪些已核验财报观察值可用于首页”，资产首页负责回答“这些观察值最终如何展示”。运营人员可以从一行记录直接检查首页的财报卡片、报告期、来源和数据状态。
