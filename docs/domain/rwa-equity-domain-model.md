# RWA Equity Domain Model

> 本文定义 StockTokenDesk 的核心领域对象、关系和不变量。它是产品、数据库、Indexer、分析引擎和 API 的共同语义基础。
>
> 本文描述 MVP 的领域边界，不代表所有对象都已实现。

## 1. 目标与范围

StockTokenDesk 的 MVP 资产范围限定为部署在 Robinhood Chain 主网（`chainId=4663`）、由 Robinhood Assets (Jersey) Limited（RHJ）发行的 Stock Tokens。Uniswap 市场和链上成交是市场数据来源，不负责判定发行方或资产纳入范围。

本模型需要同时表达三类事实：

1. 现实市场中的底层证券；
2. 代表底层证券经济敞口的链上 Token；
3. Token 在 Uniswap 上的交易市场、流动性和成交。

核心设计决定：

- `UnderlyingSecurity` 与 `TokenizedAsset` 分开建模；
- 所有价格都使用带来源、时间、计价单位和新鲜度的 `PriceObservation`；
- LP 用户输入的分析区间 `AnalysisRange` 与真实链上仓位 `LiquidityPosition` 分开建模；
- `TokenizedAsset` 不等于底层证券；
- Uniswap 池内成交不等于底层证券市场成交。

## 2. 领域边界

### 2.1 我们描述什么

系统描述：

- Robinhood Stock Token 的身份和验证状态；
- Token 与底层股票或 ETF 的映射；
- Oracle、底层参考价和 Uniswap 市场价格；
- Robinhood 资产交易能力和 Tokenization Window；
- Uniswap Pool、Swap、流动性和 LP 区间；
- 分红、拆股、财报、开收盘等现实世界市场事件；
- 数据来源、数据质量和分析结论的适用边界。

### 2.2 我们不把什么混在一起

| 不应混用 | 正确区分 |
|---|---|
| Stock Token 与股票本体 | `TokenizedAsset` 与 `UnderlyingSecurity` |
| Oracle Price 与成交价 | `PriceObservation(source=ORACLE)` 与 `Quote/Swap` |
| Pool TVL 与可执行深度 | 资产规模指标与指定金额报价 |
| Trading Capability 与池可交易状态 | 资产交易能力、池状态和报价可用性 |
| Tokenization Window 与股票交易时段 | 铸造/销毁窗口与交易 Session |
| Uniswap Swap 与正股成交 | 链上池成交与底层证券市场成交 |
| 用户输入区间与链上仓位 | `AnalysisRange` 与 `LiquidityPosition` |
| multiplier 变化与分红 | 链上观察结果与已核实公司行动 |
| 交易提交成功与交易成交 | wallet submission 与链上 receipt |

## 3. 术语

### Underlying Security

现实金融市场中的股票或 ETF，例如 RBLX、TTWO、NVDA 或 SPY。它是现实市场身份，不是链上 ERC-20。

### Tokenized Asset / Stock Token

RHJ 在 Robinhood Chain 上发行的具体 ERC-20，代表某个底层证券的经济敞口。Robinhood 官方文档将 Stock Tokens 定义为代币化债务证券。它们不等于底层股票，也不赋予底层证券的法律或受益权。

### Liquidity Pool

链上具体的 Uniswap 流动性池，包含两个交易资产、池地址或 Pool ID、费率和流动性状态。

### Price Observation

在特定时间、区块和计价单位下，由明确来源产生的一次价格观察。系统禁止使用没有来源和时间语义的全局 `currentPrice` 作为核心事实。

### Quote

针对指定交易方向、数量、路径和时间生成的预估执行结果。Quote 不是已经发生的成交。

### Market Swap

由链上 Swap 事件解码并解释后的池内成交记录。它表示 Uniswap 池发生了什么，不自动表示底层股票市场发生了什么。

### Analysis Range

用户为 LP 分析输入的价格区间。它可以是拟建仓区间，也可以是匿名研究区间，不代表用户真实拥有流动性。

### Liquidity Position

链上真实存在的 LP 仓位及其生命周期，例如 Uniswap v3 NFT Position。MVP 只读 LP 分析可以不读取用户仓位，但领域模型保留该对象。

### Corporate Action

底层证券相关的分红、拆股、反向拆股、合并等公司行动。链上 multiplier 变化只能触发核查，不能单独证明某类公司行动。

### Market Event

影响或可能影响市场分析的更广泛事件，包括财报、开盘、收盘、盘后交易开始、Tokenization Window 开闭和 Corporate Action。

## 4. 核心对象

## 4.1 UnderlyingSecurity

现实市场中的底层股票或 ETF。

建议属性：

```text
underlyingSecurityId
identifierType
identifierValue
ticker
name
securityType       STOCK | ETF | OTHER
exchange
currency
country
marketTimezone
status
```

规则：

- `ticker` 不能单独作为唯一身份；
- 需要保留供应商证券 ID 或 FIGI、ISIN 等更稳定标识的扩展位；
- ticker 变更应作为历史属性或事件处理，不覆盖历史事实；
- 底层证券的公司行动归属于 `UnderlyingSecurity`。

## 4.2 TokenizedAsset

Robinhood Chain 上的具体 Stock Token。

建议属性：

```text
tokenizedAssetId
chainId
contractAddress
tokenStandard       ERC20
symbol
name
decimals
underlyingSecurityId
issuerId             required for in-scope assets
oracleFeedId
verificationStatus
status
createdAt
lastVerifiedAt
```

唯一身份：

```text
(chainId, contractAddress)
```

规则：

- `symbol` 不是唯一键；
- 必须保存完整合约地址和链 ID；
- 一个底层证券未来可以对应多个 TokenizedAsset；
- TokenizedAsset 的余额、multiplier 和交易能力属于链上 Token，不直接写入 UnderlyingSecurity。

### TokenMultiplierObservation

`uiMultiplier` 是会随区块变化的链上状态，不能只保存当前值。

```text
tokenizedAssetId
value
blockNumber
blockHash
blockTimestamp
observedAt
source
```

规则：

- multiplier 变化不自动等于分红；
- 历史分析必须使用事件发生时或目标区块时的 multiplier；
- Oracle 价格是否已包含 multiplier 必须由价格源语义明确说明，不能重复调整。

## 4.3 Issuer

MVP 范围内的发行方是 Robinhood Assets (Jersey) Limited（RHJ）。保存足以追溯该发行方的身份和目录来源。不要据此推断 custodian、broker、tokenizer 或 Authorized Participant 等其他角色。

建议属性：

```text
issuerId
legalName
displayName
jurisdiction
status
source
```

## 4.4 OracleFeed

某个 TokenizedAsset 的链上参考价格配置。

```text
oracleFeedId
provider
feedAddress
assetId
quoteCurrency
decimals
status
updatePolicy
```

OracleFeed 是价格源配置，不是价格本身。具体读数使用 `PriceObservation` 表达。

## 4.5 TradingCapability

表示某个 TokenizedAsset 在特定交易 Session 和数量类型下的资产级能力。

```text
tradingCapabilityId
tokenizedAssetId
sessionType         MARKET | EXTENDED | OVERNIGHT
quantityType        WHOLE | FRACTIONAL
status              TRADABLE | NOT_TRADABLE | UNKNOWN
effectiveFrom
effectiveTo
source
observedAt
```

规则：

```text
TradingCapability
!= PoolMarketAvailability
!= QuoteAvailability
!= UserEligibility
```

资产支持某个交易 Session，不代表 Uniswap 池有足够流动性，也不代表当前报价可执行。

## 4.6 TokenizationWindow

发行方支持 Stock Token 铸造或销毁的时间窗口。

```text
tokenizationWindowId
tokenizedAssetId
timezone
startRule
endRule
status
effectiveFrom
effectiveTo
source
```

规则：

- Tokenization Window 与底层证券交易 Session 分开建模；
- 链上二级市场可以有成交，不代表当前支持一级铸造或销毁；
- 具体时间必须记录时区和夏令时规则。

## 4.7 LiquidityMarket

表示一个 Token 在某个交易场所的市场关系。

```text
marketId
tokenizedAssetId
venueType           UNISWAP_V3 | UNISWAP_V4 | RFQ | OTHER
venueIdentifier
status
```

它是资产与交易场所的关系，不是具体池的完整状态。

## 4.8 LiquidityPool

表示一个具体的链上 Uniswap 池。

```text
poolId
chainId
poolAddress         nullable for v4 where Pool ID is primary
protocol            UNISWAP
protocolVersion     V3 | V4
poolKey             optional
poolManager         optional for V4
hooksAddress        optional for V4
token0Address
token1Address
feeTier
tickSpacing
createdAt
status
```

规则：

- 领域对象统一使用 `LiquidityPool`，不把核心模型锁死在 v3；
- v3 以 pool address 为重要身份；
- v4 需要保留 Pool ID、PoolManager 和 hooks 信息；
- 池存在不代表池有有效流动性或当前可报价；
- 一个 TokenizedAsset 可以对应多个 Pool 和多个报价资产。

## 4.9 PriceObservation

所有价格的统一模型。系统禁止用无来源的 `currentPrice` 作为核心价格事实。

```text
priceObservationId
subjectType         TOKEN | UNDERLYING | POOL
subjectId
poolId              optional
sourceType          UNDERLYING_REFERENCE
                    | CHAINLINK_ORACLE
                    | UNISWAP_SPOT
                    | UNISWAP_TWAP
                    | SWAP_EXECUTION
                    | RFQ
baseAsset
quoteAsset
value
rawValue
decimals
observedAt
blockNumber         optional
blockHash           optional
transactionHash     optional
sessionType         optional
freshnessStatus     FRESH | STALE | UNKNOWN
confidence
sourceReference
```

规则：

- 价格必须带来源、时间、计价资产和语义；
- `UNISWAP_SPOT` 不等于指定金额可执行报价；
- `SWAP_EXECUTION` 是历史成交价；
- `UNDERLYING_REFERENCE` 必须注明是实时、延迟、收盘或其他参考；
- 不同 Session 或时间不可比时，不生成看似精确的溢价/折价结论；
- 原始价格和展示价格的 decimals 必须可追溯。

## 4.10 Quote

针对一次潜在交易的估算结果。

```text
quoteId
chainId
routerAddress
path
inputToken
outputToken
amountIn
expectedAmountOut
minimumAmountOut
priceImpact
feeAmount
quotedAt
expiresAt
source
status
```

规则：

- Quote 不是成交；
- Quote 必须绑定输入数量、输出数量、路径和有效期；
- Quote 过期不能直接用于执行；
- 交易执行前要核验 Router、Token 和路径；
- 不用 Oracle Price 替代 Quote。

## 4.11 RawChainLog、DecodedSwapEvent 与 MarketSwap

链上事实和产品解释分层保存。

### RawChainLog

```text
chainId
blockNumber
blockHash
transactionHash
transactionIndex
logIndex
contractAddress
topics
data
observedAt
```

### DecodedSwapEvent

已识别为特定协议 Swap 事件，但仍接近链上事实。

### MarketSwap

```text
swapId
poolId
blockNumber
blockHash
transactionHash
logIndex
timestamp
tokenIn
tokenOut
amountIn
amountOut
executionPrice
volumeQuote
traderAddress       optional / privacy policy
sourceQuality
```

规则：

- `chainId + blockHash + transactionHash + logIndex` 用于定位日志事实；
- Swap 去重不能只使用 transactionHash；
- `poolSwapVolume` 不得直接命名为底层股票成交量；
- 事件重组后，派生状态必须可以重新计算。

## 4.12 AnalysisRange

用户输入或保存的 LP 分析区间。

```text
analysisRangeId
poolId
lowerTick
upperTick
lowerPrice
upperPrice
priceBasis          token0/token1 direction
createdBy           optional
createdAt
```

规则：

- AnalysisRange 不代表真实资金；
- 区间内历史成交不等于该用户的成交；
- 区间内成交额不等于个人手续费；
- 价格方向和 token0/token1 必须明确，不能只保存两个无语义数字。

## 4.13 LiquidityPosition

真实链上 LP 仓位。

```text
positionId
poolId
protocolVersion
ownerAddress
positionTokenId      optional for Uniswap v3 NFT
lowerTick
upperTick
liquidity
status               ACTIVE | CLOSED | UNKNOWN
openedAt
closedAt
```

生命周期事件可以包括：

```text
MINT
INCREASE_LIQUIDITY
DECREASE_LIQUIDITY
COLLECT
BURN
```

MVP 可以暂不提供完整个人 PnL，但不能把 AnalysisRange 当作 LiquidityPosition。

## 4.14 CorporateAction

底层证券相关的公司行动。

```text
actionId
underlyingSecurityId
tokenizedAssetId     optional until mapped
actionType           DIVIDEND
                    | STOCK_SPLIT
                    | REVERSE_SPLIT
                    | MERGER
                    | SPIN_OFF
                    | SYMBOL_CHANGE
                    | UNKNOWN_ADJUSTMENT
announcedAt
exDate
recordDate
effectiveAt
oldMultiplier
newMultiplier
source
status               UNCONFIRMED | CONFIRMED | CONFLICTING | CANCELLED
confidence
```

规则：

- 链上 multiplier 变化只能触发核查；
- 只有与可信公司行动来源匹配后，才能归类为分红或拆股；
- 拆股不是现金收益；
- 公司行动与 Token 余额变化、价格变化的关系必须保留解释来源。

## 4.15 MarketEvent

更广泛的现实世界或市场状态事件。

```text
eventId
underlyingSecurityId
tokenizedAssetId     optional
eventType            EARNINGS
                    | MARKET_OPEN
                    | MARKET_CLOSE
                    | EXTENDED_SESSION_START
                    | EXTENDED_SESSION_END
                    | TOKENIZATION_WINDOW_OPEN
                    | TOKENIZATION_WINDOW_CLOSE
                    | CORPORATE_ACTION
                    | NEWS
announcedAt
effectiveAt
source
status
confidence
observationWindow
```

`CorporateAction` 可以作为一种事件来源或事件类型，但公司行动本身仍保留更详细的领域模型。

## 4.16 DataQualityAssessment

数据质量是每个资产、池、价格或事件的可解释状态，而不是一个无法追溯的总分。

```text
assessmentId
subjectType
subjectId
assetIdentityStatus
oracleStatus
marketDataStatus
referencePriceStatus
corporateActionStatus
overallStatus        VERIFIED | PARTIAL | STALE | MISSING | CONFLICTING | UNSUPPORTED
reasons
assessedAt
```

示例原因：

```text
- oracle updated 18 minutes ago
- no verified Uniswap pool
- underlying reference price is previous close
- corporate action source is unavailable
- historical pool data is insufficient
```

## 5. 关系模型

```mermaid
erDiagram
    UNDERLYING_SECURITY ||--o{ TOKENIZED_ASSET : "has economic exposure token"
    ISSUER ||--o{ TOKENIZED_ASSET : issues
    TOKENIZED_ASSET ||--o{ ORACLE_FEED : "has price feed"
    TOKENIZED_ASSET ||--o{ TRADING_CAPABILITY : supports
    TOKENIZED_ASSET ||--o{ TOKENIZATION_WINDOW : governed_by
    TOKENIZED_ASSET ||--o{ LIQUIDITY_MARKET : traded_in
    LIQUIDITY_MARKET ||--o{ LIQUIDITY_POOL : represents
    LIQUIDITY_POOL ||--o{ MARKET_SWAP : contains
    LIQUIDITY_POOL ||--o{ LIQUIDITY_POSITION : has
    LIQUIDITY_POOL ||--o{ ANALYSIS_RANGE : analyzed_as
    TOKENIZED_ASSET ||--o{ PRICE_OBSERVATION : observed_by
    UNDERLYING_SECURITY ||--o{ CORPORATE_ACTION : affected_by
    MARKET_EVENT ||--o{ PRICE_OBSERVATION : contextualizes
    MARKET_EVENT ||--o{ MARKET_SWAP : contextualizes
```

## 6. 核心不变量

这些规则后续应转化为单元测试、集成测试和数据质量检查：

1. `TokenizedAsset` 的唯一身份是 `chainId + contractAddress`。
2. `ticker` 不能单独识别 `TokenizedAsset` 或 `UnderlyingSecurity`。
3. `TokenizedAsset` 不等于 `UnderlyingSecurity`。
4. 一个底层证券可以对应多个 TokenizedAsset；一个 TokenizedAsset 只能指向已确认或明确标记未确认的底层映射。
5. Oracle Price 不等于 Executable Quote。
6. Pool TVL 不等于指定金额可执行深度。
7. Uniswap Swap 是池内成交，不等于底层证券市场成交。
8. `uiMultiplier` 变化不自动等于分红。
9. `TradingCapability` 不等于 `PoolMarketAvailability`。
10. `TokenizationWindow` 不等于 `TradingSession`。
11. 用户 `AnalysisRange` 不等于真实 `LiquidityPosition`。
12. 没有个人仓位和有效流动性份额，不能计算个人 LP 手续费。
13. 没有来源、时间、计价单位和新鲜度的价格不能进入核心分析。
14. Quote 必须绑定交易方向、数量、路径和有效期。
15. 交易成功必须以链上 receipt 为准，不能以交易提交成功为准。
16. 数据不足时必须返回不确定、缺失或不可用状态，不能用估算值填充。
17. 原始链上事件和派生市场状态必须分层保存，派生状态可以从原始事实重放。
18. 发生链重组时，受影响的派生事件和分析结果必须可以撤销或重算。
19. MVP 纳入的 Token 必须出现在 RHJ 官方目录中，且目录 `id` 与该合约链上 `uid()` 相符。

## 7. 生命周期与状态

### 7.1 TokenizedAsset

```mermaid
stateDiagram-v2
    [*] --> DISCOVERED
    DISCOVERED --> VERIFIED
    VERIFIED --> ORACLE_READY
    ORACLE_READY --> MARKET_READY
    MARKET_READY --> TRADING
    TRADING --> STALE_DATA
    STALE_DATA --> TRADING
    TRADING --> PAUSED
    PAUSED --> TRADING
    TRADING --> DELISTED
```

状态含义：

- `DISCOVERED`：从官方或已配置来源发现，但尚未完成身份核验；
- `VERIFIED`：Token 地址和底层映射已核验；
- `ORACLE_READY`：存在已核验的价格源；
- `MARKET_READY`：发现可识别的 Uniswap 市场；
- `TRADING`：资产、市场和报价满足产品交易入口条件；
- `STALE_DATA`：关键数据超过新鲜度阈值；
- `PAUSED`：明确暂停交易或产品入口；
- `DELISTED`：不再作为当前可用资产，但保留历史数据。

资产状态不应代替具体的 `DataQualityAssessment`，因为资产可以处于已发现状态，同时拥有不同维度的数据质量。

## 8. 价格语义

一个完整价格至少包含：

```text
value
baseAsset
quoteAsset
sourceType
observedAt
blockNumber or sourceTimestamp
sessionType when applicable
freshnessStatus
```

产品中必须明确区分：

```text
Underlying Reference Price
Chainlink Oracle Price
Uniswap Spot Price
Uniswap TWAP
Historical Swap Execution Price
Current Quote
```

允许比较前必须确认：

- 计价资产一致；
- decimals 和价格方向一致；
- 时间窗口可比；
- 交易 Session 已标记；
- 来源新鲜度满足该指标要求。

## 9. LP 分析语义

MVP 的 LP 分析围绕 `AnalysisRange` 展开：

```text
AnalysisRange
    + historical MarketSwap
    + pool price/liquidity state
    + MarketEvent
    + PriceObservation
```

可以展示：

- 区间上下边界；
- 当前价格与边界距离；
- 区间内可观测成交；
- 正常盘、盘后和事件窗口差异；
- 真实成交点与无数据区间；
- 数据样本量和质量。

MVP 不应从上述数据直接推导：

- 用户个人手续费；
- 保证收益；
- 下一次事件的最佳区间；
- 自动撤资或调仓指令。

## 10. MVP 实现边界

### MVP 必须支持的领域能力

- `UnderlyingSecurity` 与 `TokenizedAsset` 双层资产目录；
- Token 合约地址、链 ID 和底层映射；
- `PriceObservation` 的来源和新鲜度；
- Uniswap Pool 与 MarketSwap 基础模型；
- TradingCapability 与 TokenizationWindow 的独立表达；
- `AnalysisRange` 与池历史成交的关联；
- MarketEvent 的基础事件窗口；
- DataQualityAssessment 和缺失原因。

### MVP 可以暂缓的领域能力

- 多发行方完整角色模型；
- 多链 TokenizedAsset 发行关系；
- RFQ 做市商身份和报价协议；
- 完整个人 LiquidityPosition PnL；
- LP 自动建仓、撤资、复投和调区间；
- 借贷抵押品和清算模型；
- 税务、会计和法律权利模型；
- 机构级结算和赎回模型。

## 11. 数据库映射建议

MVP 主表可以从以下边界开始：

```text
underlying_security
tokenized_asset
issuer
oracle_feed
token_multiplier_observation
trading_capability
tokenization_window
liquidity_market
liquidity_pool
raw_chain_log
decoded_event
market_swap
price_observation
analysis_range
liquidity_position       optional read-only phase
corporate_action
market_event
data_quality_assessment
```

数据库表是实现方式，不改变领域语义。原始链上事实、解码事件和派生分析结果应分层保存。

## 12. 待后续文档冻结的问题

以下问题不在本领域模型中擅自决定，留给数据源、功能需求和架构文档：

1. 正股参考价和公司行动的具体供应商及授权范围；
2. MVP 首批支持 Uniswap v3、v4 还是仅 v3；
3. Quote 使用的 Router 和可用路径；
4. TradingCapability 的同步频率和时区/夏令时规则；
5. Quote、Oracle 和底层参考价各自的新鲜度阈值；
6. 事件回放所需的最小历史窗口和样本量；
7. 是否在 MVP 保存匿名 AnalysisRange，还是仅前端临时计算；
8. 是否在 MVP 识别用户真实 LiquidityPosition；
9. 链重组后的数据修复和 replay 策略；
10. `currentPrice` 在 API 中是否完全禁止，或仅允许作为明确标注的展示字段。

## 13. 已冻结的设计结论

```text
采用 UnderlyingSecurity + TokenizedAsset 两层资产模型。
所有核心价格采用 PriceObservation，不使用无来源的 currentPrice。
AnalysisRange 与 LiquidityPosition 明确分开。
产品文案使用 Stock Token；领域模型使用 TokenizedAsset。
仅纳入 RHJ 发行且身份经官方目录与链上 `uid()` 核验的 Stock Tokens；同一底层证券的其他发行方 Token 不纳入。
按数据质量分级开放资产详情、分析和交易能力。
Uniswap Pool 与底层证券市场分开。
TradingCapability、TokenizationWindow、PoolMarketAvailability 分开。
```

## CompanyProfileObservation

`CompanyProfileObservation` 表示某个 RHJ Token 对应公司的可展示资料快照。它只描述公司事实，不承载页面视觉主题，也不替代 `UnderlyingSecurity` 的正式证券主数据。

字段包括：

- Token 身份 `(chainId, contractAddress)`；
- 展示名、法定名称、ticker、交易所、行业和细分行业；
- 可选官网地址；
- 来源名称、来源链接和观测时间；
- `qualityStatus`，用于区分 `CURATED`、`VERIFIED` 和 `UNAVAILABLE`。

`CURATED` 只表示项目维护者录入并审阅过展示资料，不表示已经取得外部数据再分发许可。只有具备可信来源证据时才能升级为 `VERIFIED`。缺少记录时返回 `UNAVAILABLE`，不得把缺失资料转换为空字符串或虚构事实。

## FinancialMetricObservation

`FinancialMetricObservation` 表示一项可以追溯到公司报告或获准财务数据来源的指标。值以十进制字符串保存，避免 JSON number 或二进制浮点丢失精度。每条记录必须带指标类型、单位、报告期结束日、来源和质量状态。

MVP 允许的指标枚举为 `REVENUE`、`NET_INCOME`、`EPS` 和 `OPERATING_MARGIN`。没有来源证据时不插入估算记录，API 返回空集合，页面显示“暂无已确认指标”。
