# 项目进度

**更新日期：2026-12-16**
**当前阶段：F13 独立前端已完成现有 MVP 迁移和本地验收。用户从端口 3000 完成目录搜索、报价与钱包审阅、LP 回放和事件对照。生产主网交易仍按 F09 条件独立发布。**

本文件追踪项目阶段、已确认决策、待解决事项和下一里程碑。产品行为、领域规则和组件细节仍以各自的规格文档为准。完成里程碑、确认重要决策或发现阻塞时更新本文件，不记录日常琐事。


## 当前状态

2026-12-16，独立前端通过类型检查、生产构建和 Playwright 回归。205 个目录资产的路线已逐项读取。Chrome 在独立市场页完成 TTWO v3 买入、RBLX v3 买卖和 RBLX v4 卖出的本地分叉交易。RBLX v4 买入在无有效流动性时停在审阅前。十月 SEC 样本经 Java 和 MySQL 返回，申报前五分钟 1 笔、后五分钟 27 笔。旧 Java 静态工作台已退役。详见[前端架构与验收](../architecture/frontend.md)。

2026-12-09 完成 API 请求编号、脱敏访问日志、报价和资格错误码及 CLI 失败诊断。本地回环 API 已验证 v3 报价超时、RPC 响应编号错配及 v4 流动性错误兼容。复验步骤见[API 异常与日志排查](../architecture/api-diagnostics.md)。

| 领域 | 状态 | 说明 |
| --- | --- | --- |
| 产品范围 | 发行方边界已确认 | MVP 只收录 RHJ 发行的 Stock Tokens；目录覆盖、股票市场页、钱包交易和只读 LP 分析仍按各自规格推进 |
| 领域与数据 | 已形成规格 | 证券与 Token 身份、价格语义、数据来源、质量和降级行为已有文档 |
| 交互与视觉 | 已形成可评审稿 | 首页有深色目录交互样稿；交易和 LP 流程已有验收场景 |
| 系统架构 | 讨论稿 | Java 后端、API 与 Worker 职责、索引恢复及交易签名路径已有架构图和时序图 |
| 组件选型 | 候选方案 | Web、Java、数据库、链上客户端、测试、部署和观测组件已列出；外部部署和依赖版本未全部冻结 |
| 地址级目录对账 | 已完成只读快照 | 2026-12-07 对账：RHJ 205 条、Uniswap Stocks 245 个地址；双方都有 185 个、仅 RHJ 有 20 个、仅 Uniswap 分类有 60 个。后续池事件发现见下行 |
| Uniswap 部署与池发现 | 只读发现完成 | 截至块 `132063868`，185 个共同地址和 20 个 RHJ-only 地址均有 v3、v4 池创建事件；请求范围补扫后均返回。未核验当前流动性或报价，详见[核验记录](../data/robinhood-uniswap-pool-discovery-2026-12-07.md) |
| 主网只读连通 | 目录身份样本通过 | 2026-12-04 读取 205 条 RHJ 目录记录，并通过只读 RPC 对全部地址核对 `uid()`、`symbol()`、`decimals()`；生产 RPC SLA 仍待核验 |
| 应用实现 | M4 进行中 | 目录、搜索和 v3 单池索引已接通，功能状态与验收入口见下方里程碑表 |

## 已确认的产品和架构决策

- Java 后端的链上 JSON-RPC 和交易资格 HTTP 请求已迁移至两个声明式 HTTP Service Client 接口，底层使用 Spring `WebClient`。MVC 与索引 CLI 共用传输实现。RHJ 目录及 SEC 事件仍从文件导入。配置见[组件选型](../architecture/mvp-component-selection.md)。

- **资产范围：** 仅纳入 Robinhood Assets (Jersey) Limited（RHJ）发行的 Stock Tokens。按官方目录发现资产，以 `(chainId, contractAddress)` 标识 Token，并用链上 `uid()` 核对目录身份。其他发行方的同标的 Token 不纳入。
- 首页以已发现的 Robinhood 代币化美股目录为入口，支持按 ticker 或公司名称搜索，并按底层证券组织市场页。
- 产品同时服务交易者和 Uniswap LP。交易由用户在自己的钱包中确认；平台不保管私钥或代用户签名。LP 功能首版为只读分析，不自动操作仓位或推算无仓位依据的个人收益。
- 后端采用 Java。Java API 根据用户的交易意图询价并生成待审阅的调用。前端核对调用参数与报价。用户钱包负责签名和广播，已核验的 Uniswap 合约在链上执行兑换。
- 链上事实、派生成交、扫描覆盖和交易回执分开处理。数据缺失或过期时明确显示状态，不用估算值填空。

## 已完成的定义工作

- 产品愿景和交易者、LP 用户画像与使用场景。
- RWA 股票领域模型，覆盖证券、Stock Token、价格观测、报价、池、Swap、分析区间和公司行动。
- 数据来源与质量规则，覆盖同步、新鲜度、失败降级、索引重组和功能开放条件。
- MVP 功能与交互流程，包含目录搜索、交易签名、LP 分析及验收场景。
- 首页交互样稿，包含搜索、键盘操作、详情预览和窄屏布局。
- MVP 系统架构图、组件职责、目录发现、索引恢复、交易询价与签名流程图。
- 项目 `AGENTS.md` 中的领域命名、模块边界、复用、错误处理、副作用、数据库、测试和注释约定。

## 主网只读验证记录

**验证日期：2026-12-04。** 本次只读，没有发送交易或使用钱包签名。

- 官方 `GET /rhj/assets` 成功返回 205 条记录。该快照中所有记录为 `ASSET_STATUS_ACTIVE`，每条都有 `id`、`tokenSymbol`、`isin`、`tokenDecimals` 和一个 `chainId=4663` 部署；UID、链地址与 ISIN 均无重复。该数量是一次快照，不是完整性或更新 SLA 的保证。官方 API 规格将此类端点定义为只读 REST，并注明 60 req/s 限流及缓存；生产同步仍应遵守端点缓存规则并具备限速。
- 只读 RPC 返回 `eth_chainId = 0x1237`。2026-12-04 对目录快照中的 205 个地址分别读取 `uid()`、`symbol()` 和 `decimals()`；全部与目录 `id`、`tokenSymbol` 和 `tokenDecimals` 相符。该核验确认快照记录与链上合约读数一致，不代表目录完整性、生产 RPC SLA 或数据再分发权限。
- 2026-12-04，Robinhood 官方公开 RPC 和 Blockscout API 从当时环境请求时返回 HTTP 403。2026-12-07，官方公开 RPC 已可返回链 ID、截止块和样本回执；Blockscout API 仍返回 HTTP 403。端点可用性会变化，这两次烟测均未选出生产依赖。生产 RPC、日志限制、全归档能力和 SLA 仍待核定。
- 官方合约目录页的浏览器脚本也从 `/rhj/assets` 取数据，因此页面列表与 API 不是两个独立来源。本次验证了 API 地址与合约自报 UID 一致，没有直接读取资产注册表的成员关系。
- 当前 API 响应的 205 条记录都含 `isin`，但公开 schema 字段表没有列出它。将 `isin` 作为必需字段前，需要 Robinhood 确认其稳定性或在同步契约中覆盖字段缺失。
- 该快照未列出 `chainId=46630` 的部署。这不证明测试网上绝无部署，只说明本次目录 API 快照没有提供测试网 Token 地址。
- Robinhood 官方 API 文档现将目录 `id` 明确定义为链上 `uid()`，并说明该 UID 在同一资产的不同链部署间保持一致；样本链上核验与此契约相符。UID 是发行方资产标识，仍不代替本项目的 `UnderlyingSecurity` 稳定身份。[Stock Token API 文档](https://docs.robinhood.com/chain/stock-token-apis/)
- 官方披露说明 Stock Tokens 不得在美国境内或向美国人士（含为其账户或利益）直接或间接提供、出售或交付，并指出加拿大、英国、瑞士等地存在限制。[Robinhood Chain 风险披露](https://robinhood.com/us/en/support/articles/robinhood-chain-mainnet/) 这构成交易功能上线前的地域与用户资格核验项；公开研究页面是否也需要限制、完整受限司法辖区清单和适用判定方式仍需法律审查。技术上能够连接钱包或读取合约不代表用户具备交易资格。

## 上线前阻断项：服务条款、数据许可与资格

- Robinhood Chain 条款（页面标注更新于 2026-08-24）将公共 RPC、开发文档和开发工具纳入服务范围；条款限制将服务或材料提供给第三方、用于开发或运营竞争性产品，并要求仅用于合法测试、评估和开发。官方公共 RPC 也明确不面向生产级、高吞吐或低延迟应用，且无可用性和数据完整性保证。[Robinhood Chain Terms of Service](https://docs.robinhood.com/chain/terms-of-service/)
- StockTokenDesk 是独立的市场分析与交易界面。现有公开文档不足以判定本产品是否落入上述竞争产品限制，也未明确 `/rhj/assets` 数据能否在生产环境持久化、展示、衍生或再分发。另一方面，Stock Tokens 开发指南明确列出钱包/组合/交易界面展示和启用交易作为构建示例；这使条款对本产品与具体 API 的适用边界需要 Robinhood 书面澄清，不能据此自行断言已禁止或已获准。取得许可或法律审查结论前，不把公共 RPC 或 `/rhj/assets` 作为生产可用依赖。技术烟测成功不代表获得运营或数据使用授权。
- 条款中的对外术语/品牌条件要求使用 “Stock Tokens” 或 “tokenized real-world assets such as Stock Tokens”，并禁止将其描述为 “tokenized stocks” 或 “tokenized equities”。外部产品文案及最终品牌需在发布前审查；本项目内部领域模型仍按其业务语义命名。
- Robinhood 风险披露称 Stock Tokens 不得在美国境内或向美国人士（包括为其账户或利益）直接或间接提供、出售或交付，并列举加拿大、英国、瑞士等限制；完整名单需以发行方当前发行文件为准。交易功能上线前必须确认目标国家/地区、用户资格判定依据及限制执行方式。公开研究页面是否需要地域限制，也须单独审查。[Robinhood Chain 风险披露](https://robinhood.com/us/en/support/articles/robinhood-chain-mainnet/) [Stock Tokens 文档](https://docs.robinhood.com/chain/stock-tokens/)

## 2026-12-07 地址级目录对账

只按 `(chainId, contractAddress)` 对比 RHJ 官方目录和 Uniswap Stocks 分类页。地址统一转为小写后比较。没有用 ticker 或名称建立匹配。

| 分组 | 数量 | 后续处理 |
| --- | ---: | --- |
| 双方都有 | 185 | 作为优先候选，分别核验池、流动性和指定金额的报价；本次未证明可交易 |
| 仅 RHJ 目录有 | 20 | 保留在 RHJ 产品范围；未出现在该分类页不代表没有 Uniswap 池 |
| 仅 Uniswap Stocks 分类有 | 60 | 暂不纳入 RHJ 发行资产范围；须先取得独立的 RHJ 发行证据 |

RHJ API 快照含 205 个地址，源文件修改时间为 2026-12-07 11:08:27（UTC+08:00）。Uniswap Stocks 分类页显示 196 个顶层行，其中 40 个多 Token 分组已逐一展开，得到 245 个去重地址；页面观测时间只精确到日期。三组互斥，且满足 `185 + 20 = 205`、`185 + 60 = 245`。

三组完整地址及其来源和计数见[带日期的机器可读快照](snapshots/2026-12-07-rhj-uniswap-stocks-address-reconciliation.json)。RHJ 目录命中的记录附有 UID、ticker 和目录名称。分类页只用于发现 Uniswap 页面列出的 Token，不用于确认发行方。快照没有保存行情数值，也没有验证池、流动性或报价。

地址 `0xc6Cbad1016b38B797610c25E1dc7D95988B1f362` 在双方集合中。RHJ 目录 ticker 为 `MOD`，Token 名称为 `Modexus Solutions, Inc.`，Uniswap 页面显示 `Modine`。该地址按地址规则保留为匹配项；底层证券映射仍需独立核验。

本次只读，没有连接钱包、签名或发送交易。RHJ 数据的生产访问、展示、缓存和再分发权限仍待确认；本快照仅作内部研究记录，不构成生产使用许可。

## 2026-12-07 Uniswap 部署与池发现

已核对官方部署表和历史代码：v3 Factory 为 `0x1f7d7550B1b028f7571E69A784071F0205FD2EfA`，v4 PoolManager 为 `0x8366a39CC670B4001A1121B8F6A443A643e40951`。固定截止块为 `132063868`，区块时间为 2026-12-07 14:53:42（Asia/Kuala_Lumpur）。

185 个共同地址和 20 个 RHJ-only 地址均发现两种协议的池创建事件。去重后涉及 2,683 个 v3 池和 142,772 个 v4 池。347 个最终请求区间经重试或补扫后均返回日志数组，但未证明供应商无遗漏或历史已最终确认。大量 v4 结果包含 hooks 或动态费率，池数不能作为有效市场数。

详细地址、独立分组计数、RPC 504/429 观察、覆盖边界和样本复核见[部署与池发现记录](../data/robinhood-uniswap-pool-discovery-2026-12-07.md)。[逐资产摘要](snapshots/2026-12-07-rhj-uniswap-pool-discovery.json)及压缩原始目标事件已留档，可用离线脚本复算。本轮未核验流动性或报价，未冻结生产 RPC，也未取得生产数据使用与再分发许可。

### RBLX / USDG 历史报价与 Router 模拟

[Paxos 主网地址表](https://docs.paxos.com/guides/stablecoin/usdg/mainnet.md)列出 USDG 地址 `0x5fc5360D0400a0Fd4f2af552ADD042D716F1d168`。块 `132063868` 的合约元数据为 Global Dollar、USDG、6 位小数，RBLX 为 18 位小数，链上 UID 匹配 RHJ 目录快照。Pinax 提供该历史状态，Robinhood 公共 RPC 对该块的 USDG 状态调用报告历史状态不可用。

| 协议与样本池 | 输入 100 USDG 买入 | 输入 1 RBLX 卖出 |
| --- | --- | --- |
| v3，1% 费率，`0x2ef5945cd5664876b6481fdacfaa2942995a4da8` | 1.643513297310971270 RBLX | 59.471825 USDG |
| v4，1% 静态费率、无 hook，PoolId `0x8e0915e4860ad0426dd2f740f44cf6f4f675ae8c9f6a0ad42e323aba809a6149` | Quoter 返回 `NotEnoughLiquidity(poolId)`，停止构造调用 | 50.041252 USDG |

三个成功方向均核对模拟账户的实际输入扣减与输出余额增量。v3 向 SwapRouter02 授权，v4 先向 Permit2 授权，再由 Permit2 给 Universal Router 限额。`eth_simulateV1` 以同一历史块为父块，为每个方向单独创建测试资金与授权，模拟滑点 50 bps、截止时间为父块时间加 600 秒。结果仅适用于样本池与金额。钱包交互和真实回执仍待验收。[原始调用、错误、合约地址与余额核对](snapshots/2026-12-07-rblx-usdg-routes.json)

## 已确认的交易协议方向

- MVP 同时支持 Uniswap v3 和 v4 单池直兑。交易面板逐池展示报价，用户手动选择，刷新保留选中池。详见[选池交互与验收](../product/mvp-functional-requirements.md#交易面板如何选池)。
- 统一边界只承载交易意图、报价结果和用户审阅语义，不把 v3 path 或 v4 PoolKey、hooks、unlock/settle/take 命令序列放进同一个协议无关字段。
- v3 和 v4 分别需要完成部署、报价、授权、模拟和钱包调用核验。一个协议的样本通过不开放另一个协议，也不代表其他池或其他 Token 可执行。

## 待确认事项

| 事项 | 需要的证据或决定 | 影响 |
| --- | --- | --- |
| RHJ 资产目录 | 发行方范围已定，API 可返回当前目录快照；仍需确认目录完整性保证、变更/下架语义及 `isin` 字段契约。目录页复用同一 API，不能作为独立交叉源 | 首页目录完整性、证券映射与核验状态 |
| 链与部署 | 主网 `4663`、205 个目录 Token 的只读身份记录，以及 v3 Factory、v4 PoolManager 和分段历史日志已核验；生产 RPC、全归档能力、服务限额、SLA 和测试网部署仍待确认 | Worker、报价和交易的可用范围 |
| Robinhood 服务条款与数据许可 | 需确认使用 `/rhj/assets` 的生产访问、缓存/持久化、面向用户展示、派生和再分发权限，以及本项目是否需额外许可 | 目录同步、公开页面与产品上线 |
| 目标用户地域与资格 | 核实最新受限司法辖区清单、用户资格定义和可执行判定流程；评估公开分析页面与交易入口各自的适用要求 | 交易开放及产品发布范围 |
| Uniswap 接入 | MVP 已决定同时支持 v3 和 v4；两种协议的部署与池事件发现已核验。有效流动性、v3 Router/Quoter、v4 Router/Quoter、spender 或 Permit2 路径、其他池与金额的可执行性仍待核验。USDG 身份及 RBLX 两个样本池的结果见上表。v4 首轮优先验证无 hook、静态费率池 | 可报价资产、授权流程和协议专属交易参数核对 |
| 市场数据授权 | 正股参考价、日历、财报和公司行动来源及展示/衍生授权 | 原始数据展示、价格比较和事件分析 |
| 时效与历史范围 | 报价 TTL、新鲜度和块差阈值、重组回退范围、历史窗口及样本门槛 | 报价可用性、图表覆盖和历史结论 |
| 用户级功能 | 是否登录、保存自选、保存分析区间、提醒或分享 | 认证、个人数据和后续 API 边界 |
| 工程基线 | 依赖版本、CI 托管、部署位置和密钥管理方案 | 构建、测试和运维配置 |

待确认事项不阻止先搭建无供应商密钥的工程骨架。涉及真实交易和行情展示的功能，必须先满足各自的数据和部署核验条件。

## 开发里程碑与功能进度

一次推进一个功能，以表中的可观察行为验收。当前实现使用内部冻结样本。

| 里程碑 | 功能 | 状态 | 验收行为 |
| --- | --- | --- | --- |
| M1 可浏览的资产目录 | F01 离线读取 RHJ 目录对账快照 | 已实现，2026-12-07 | 读取两个含 RHJ 的分组，校验链、地址、UID 格式与记录总数，重复地址使整份输入失败 |
| M1 | F02 持久化最近成功的目录快照 | 已实现，2026-12-07 | 相同快照重复导入时 Token 唯一；中途失败后仍可读取上次成功版本与日期 |
| M1 | F03 证券映射状态与目录查询 | 已实现，2026-12-08 | 只查最近发布快照，按 ticker 或名称不区分大小写搜索，精确 ticker 优先，结果保留 `REVIEW_REQUIRED` 映射状态，最多 50 条 |
| M1 | F04 首页搜索与市场详情入口 | 已实现，2026-12-08 | 搜索 RBLX、查看详情、返回恢复查询；缺价与缺池状态清晰 |
| M2 链上市场数据 | F05 单池索引与恢复 | 已实现，2026-12-08 | 重放、重组与漏扫后的成交数和覆盖状态正确 |
| M3 钱包交易 | F06 v3 单池报价 | 已实现，2026-12-08 | RBLX/USDG 1% 池双向精确输入，返回可复核的区块与最小单位金额 |
| M3 | F07 v4 单池报价 | 已实现，2026-12-08 | RBLX/USDG 无 hook 静态费率池，按 PoolId 询价，区分流动性不足和依赖故障 |
| M3 | F08 逐池选价与审阅 | 已实现，2026-12-08 | 详情页手动选池，同块报价可排序，输入变化和旧请求不会复用已审阅结果 |
| M3 | F09 钱包授权与回执 | 工程验收完成，生产发布待定，2026-12-08 | 两种协议分别通过报价与模拟，换池重新审阅，授权、拒签与回执各有状态 |
| M4 LP 研究 | F10 只读区间分析 | 本地验收通过，2026-12-08 | 覆盖完整成交、零成交、缺块、重组和跨池隔离 |
| M4 LP 研究 | F10.1 按时间分析 | 本地验收通过，2026-12-09 | 纽约、UTC 与吉隆坡时间输入，同秒多块、未知覆盖和重组 |
| M4 | F11 市场事件对照 | 首版通过本地验收，2026-12-09 | RBLX 三条 SEC 10-Q 接收事件，前后各五分钟，沿用按池覆盖规则 |
| M4 | F11.1 事件窗口历史回填 | 本地验收通过，2026-12-09 | 十月 RBLX/USDG v3 申报前五分钟 1 笔，后五分钟 27 笔 |
| M4 | F11.2 事件前后成交对照 | 本地验收通过，2026-12-09 | 同池同价格带双窗对比，逐窗标明覆盖和样本数 |
| M4 | F11.3 事件前后成交量 | 本地验收通过，2026-12-09 | 双窗显示按资产计量的总成交量，覆盖未知时隐藏汇总 |
| M5 全量市场页 | F12 RHJ 目录报价预览 | 本地验收通过，2026-12-09 | 205 个 Token 均有历史池发现及 USDG 预览路线，执行与历史覆盖按证据开放 |
| 前端工程化 | F13 独立 MVP 前端 | 本地验收通过，2026-12-16 | 3000 端口承载目录、历史发现、池报价、钱包、LP 历史与事件对照；见[架构与复验步骤](../architecture/frontend.md) |

历史复验命令中的 `18645`、`18647`、`18648` 为各验收库的 Java API 端口。使用该组数据时，以对应的 `JAVA_API_ORIGIN` 启动前端，再将浏览器脚本的 `STOCKDESK_URL` 指向前端。

F01 使用 2026-12-07 地址对账研究文件的 v1 格式，输出带快照日期的发现记录。证券映射与链上核验状态由后续数据证据提供。从项目根目录复核：

```sh
cd backend
mvn test
mvn -q compile exec:java -Dexec.args=../docs/project/snapshots/2026-12-07-rhj-uniswap-stocks-address-reconciliation.json
```

### F02 导入与读取

准备一个专用的空 MySQL 数据库。在终端或 IDEA 的环境变量中设置 `CATALOG_DB_URL`（例如 `jdbc:mysql://localhost:3306/stocktokendesk`）、`CATALOG_DB_USER` 和 `CATALOG_DB_PASSWORD`。`migrate` 使用 Flyway 创建快照和条目两张业务表。已有 F01 文件检查入口继续可用。

从 `backend` 目录依次执行以下命令。在 IDEA 中也可直接运行 `CatalogCli`，将对应子命令和路径填入 Program arguments。

```sh
mvn -q compile exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli -Dexec.args=migrate
mvn -q exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli -Dexec.args='import ../docs/project/snapshots/2026-12-07-rhj-uniswap-stocks-address-reconciliation.json'
mvn -q exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli -Dexec.args=latest
```

单 Worker 发布时，在同一事务提交版本头和全部条目。读取端取已提交的最大版本 ID，按首次导入顺序返回条目。观测日期和排序后的条目决定指纹，重放旧版本时返回原 ID。`imported_at` 单独记录导入时间。失败回滚可产生版本号空隙。

集成验收使用独立 MySQL 实例，设置 `CATALOG_TEST_SERVER_URL`（如 `jdbc:mysql://127.0.0.1:3306/`，以斜线结尾）、`CATALOG_TEST_USER`、`CATALOG_TEST_PASSWORD`。测试账户需要创建和清理随机命名的测试库。执行 `mvn -Dtest=RhjSnapshotTest,CatalogPublicationIT test`。本次验证使用临时 MySQL 9.7.1，目标 8.4 环境的复验待完成。

### F03 证券映射与搜索

`CatalogService.directory(String)`只读取最近一次完整发布的目录快照，按 ticker 或 Token 名称不区分大小写匹配。精确 ticker 排在名称和部分匹配之前，结果按 ticker、名称和合约地址稳定排序，单次最多 50 条。当前没有获准的证券主数据源，候选的底层证券映射状态统一为 `REVIEW_REQUIRED`，系统不根据 ticker 或名称猜测 `UnderlyingSecurity`。

```sh
mvn -q -f backend/pom.xml -Dtest=RhjSnapshotTest,CatalogPublicationIT,CatalogSearchTest test
```

### F04 本地首页与市场入口

按 F02 设置 `CATALOG_DB_URL`、`CATALOG_DB_USER`、`CATALOG_DB_PASSWORD`，执行迁移和导入。HTTP 进程只读取目录。默认在本机 `127.0.0.1:8080` 提供目录 API，首页由 `3000` 提供，可以通过 `SERVER_PORT` 更改端口。从项目根目录启动：

```sh
mvn -f backend/pom.xml compile exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogApplication
```

打开首页，按 `/` 输入 `RBLX`。候选行显示证券映射状态。回车进入详情，刷新后仍按链 ID 和合约地址查询。返回目录可恢复查询、滚动和原行焦点。参考价缺失和池尚未核验分别展示。此入口使用内部研究快照。

| HTTP 入口 | 行为 |
| --- | --- |
| `GET /api/catalog` | 最新已发布快照的全部 Token 候选 |
| `GET /api/catalog?q=RBLX` | 按字面搜索，最多返回前 50 条；已发布但无匹配为 `NO_MATCH`，保留快照日期 |
| `GET /api/catalog/{chainId}/{address}` | 查询指定 Token。当前快照无此记录返回 404，身份格式错误返回 400 |

尚未发布快照时两个入口均返回 `NO_SNAPSHOT`。数据库读取失败返回 503，页面提供重试。

### F05 单池索引与恢复

`PoolIndexCli` 在 Robinhood Chain 主网 `4663` 上按区块哈希读取 RBLX/USDG v3 池 `0x2ef5945cd5664876b6481fdacfaa2942995a4da8`。本次实现面向显式指定的闭区间。在 F02 的数据库环境变量外设置 `ROBINHOOD_RPC_URL`。RPC 需支持历史块头和按 `blockHash` 过滤日志。以下命令从项目根目录运行。`migrate` 会在指定数据库应用待执行的 Flyway 迁移，V2 创建单池索引表。本地验收使用独立 schema。

```sh
export ROBINHOOD_RPC_URL=https://robinhood.rpc.pinax.network
mvn -q -f backend/pom.xml compile exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli -Dexec.args=migrate
mvn -q -f backend/pom.xml exec:java -Dexec.mainClass=dev.stocktokendesk.market.poolindex.PoolIndexCli -Dexec.args='scan 132880161 132880163'
mvn -q -f backend/pom.xml exec:java -Dexec.mainClass=dev.stocktokendesk.market.poolindex.PoolIndexCli -Dexec.args='report 132880161 132880163'
```

- **成交核对**。样本窗口完整覆盖三个区块。一笔成交位于 `132880162` 的日志 `4`。池收入 `131903818` 个 USDG 最小单位，支出 `2027978349986275726` 个 RBLX 最小单位。每条成交保留交易哈希、区块哈希、日志序号、有符号整数和原始日志。[成功回执和 Token 顺序](../../backend/src/test/resources/market/rblx-usdg-v3-receipt.json)
- **恢复**。单写者锁保护连续扫描区间。每块成功后，块头、原始日志及解码数量在同一事务提交。最后提交的块头就是 checkpoint。恢复时先核对其哈希。发现分叉后持久化重组标记，定位共同祖先，再撤销孤块并重放。分叉超出可核对的历史时保留暂停状态，可从可信起点在新库重建。
- **读取**。`report` 读取上次提交的本地观察，不发 RPC。完整窗口返回 `COMPLETE`、成交笔数及两种资产各自的绝对成交量之和。缺块时返回 `PARTIAL`、缺失区间和已覆盖的明细，总数与总量为 `null`。重组核对中暂停整个窗口的明细和汇总。生产最终性参数仍待确定。
- **回归**。在 F02 的隔离测试库环境中执行 `mvn -f backend/pom.xml -Dtest=PoolRpcTest,PoolScannerIT test`。覆盖真实回执解码、重复扫描、整块回滚、RPC 中断及分叉恢复。

### F06 v3 单池报价

F04 的本地 HTTP 服务提供 RBLX/USDG 单池询价。启动时设置 `ROBINHOOD_RPC_URL` 和 F04 的数据库环境变量。买入以 USDG 最小单位输入，卖出以 RBLX 最小单位输入。示例使用 50 bps 滑点，调用方须显式传入该值。

```sh
export ROBINHOOD_RPC_URL=https://robinhood.rpc.pinax.network
mvn -f backend/pom.xml compile exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogApplication
```

```sh
pool=0x2ef5945cd5664876b6481fdacfaa2942995a4da8
base="http://127.0.0.1:8080/api/chains/4663/v3/pools/$pool/quote"
curl -fsS "$base?direction=BUY&amountInRaw=100000000&slippageBps=50"
curl -fsS "$base?direction=SELL&amountInRaw=1000000000000000000&slippageBps=50"
```

响应为 `V3_EXACT_INPUT_PREVIEW`。来源和口径见[数据质量规则](../data/data-source-and-quality.md#f06-v3-预览报价)。2026-12-08 的双向 HTTP 验收返回 200。区块 `132899651` 上输入 100 USDG，预计收到 `1.533777760798379946` RBLX。区块 `132899665` 上输入 1 RBLX，预计收到 `63.792303` USDG。[完整响应与区块哈希](snapshots/2026-12-08-rblx-usdg-v3-quote-previews.json)。本地回归入口为 `mvn -f backend/pom.xml -Dtest=V3QuoterTest,V3QuoteControllerTest test`。

### F07 v4 单池报价

2026-12-08 主网 HTTP 验收中，100 USDG 买入返回 `422 INSUFFICIENT_LIQUIDITY`。区块 `132902602` 上卖出 1 RBLX，预计输出 `50.041252` USDG，50 bps 滑点下最低输出 `49.791045` USDG。[双向请求和响应](snapshots/2026-12-08-rblx-usdg-v4-quote-previews.json)。

启动方式沿用 F06。查询对象为 PoolManager 上的 RBLX/USDG PoolId。历史块 `132063868` 的回归样本中，买入 100 USDG 的输入量遇到 `NotEnoughLiquidity`，卖出 1 RBLX 的预计输出为 `50.041252` USDG。[固定块样本](snapshots/2026-12-07-rblx-usdg-routes.json) · [接口与数据规则](../data/data-source-and-quality.md#f07-v4-预览报价)

```sh
pool_id=0x8e0915e4860ad0426dd2f740f44cf6f4f675ae8c9f6a0ad42e323aba809a6149
base="http://127.0.0.1:8080/api/chains/4663/v4/pools/$pool_id/quote"
curl -sS -i "$base?direction=BUY&amountInRaw=100000000&slippageBps=50"
curl -sS -i "$base?direction=SELL&amountInRaw=1000000000000000000&slippageBps=50"
mvn -f backend/pom.xml -Dtest=V4QuoterTest,V4QuoteControllerTest test
```

### F08 逐池选价与审阅

使用 F04 的目录库和 F06 的 RPC 配置启动 HTTP 服务。从首页搜索 `RBLX` 并进入详情，选择卖出、输入 `1` RBLX 和 `50` bps，询价后手动选一个池并查看最低到账量。刷新报价或修改金额，检查旧审阅关闭。`GET /api/chains/{chainId}/tokens/{address}/quote-routes` 返回这个 Token 已接入的报价路径。空列表表示当前没有接入询价路径。两条 RBLX 路径分别调用 F06 和 F07 的接口。[交互与验收](../product/mvp-functional-requirements.md#f08-只读审阅)

浏览器回归脚本使用 Chrome 和 Playwright。在可解析 `playwright` 的 Node 环境下，从项目根目录执行以下命令。第一条使用留档报价控制失败与乱序，第二条通过应用访问真实 RPC。`STOCKDESK_URL` 指向独立前端，默认本地端口为 `3000`。

```sh
node scripts/verify/pool-review.cjs
node scripts/verify/pool-review.cjs --live
```

### 工程改造 · Java 模块分层（2026-12-08）

市场 Java 代码已拆为 `market.quote`、`market.execution`、`market.poolindex`，共用 `market.rpc`。池索引 CLI 的完整类名为 `dev.stocktokendesk.market.poolindex.PoolIndexCli`。

目录、回执索引、报价、可选路线和执行计划均从 Controller 进入应用 Service。目录发布与 CLI 共用发布用例。回执查询读已提交证据，扫描器持锁期间可返回 `INDEXED`。运行配置负责装配主网与本地分叉的 Service。`UniswapProtocol` 管理协议和池身份长度，外部使用 `v3`、`v4`。[调用图](../architecture/mvp-component-selection.md#java-模块与调用方向) · [Controller 依赖检查](../../backend/src/test/java/dev/stocktokendesk/architecture/ControllerBoundaryTest.java) · [并发读取验收](../../backend/src/test/java/dev/stocktokendesk/swapindex/SwapIndexControllerIT.java)

### 工程改造 · MyBatis-Plus 持久化（2026-12-08 完成）

目录快照、搜索和 v3 池账本已接入 MyBatis-Plus。API 复用会话工厂，目录发布以快照为事务单位，池索引以区块为事务单位并跨提交持有同池写锁。本次沿用 Flyway V1–V3 与现有 HTTP 契约。[组件与事务边界](../architecture/mvp-component-selection.md#持久化边界)

本地 MySQL 9.7.1 验收覆盖重复快照、失败回滚、同池锁竞争、释放后接手、跨池隔离和重组恢复。启动 API 后，`GET /api/catalog?q=RBLX` 从已有快照返回链 `4663` 的候选记录，映射状态为 `REVIEW_REQUIRED`。复验时指向允许创建临时 schema 的测试实例，显式包含集成测试。

```sh
CATALOG_TEST_SERVER_URL=jdbc:mysql://127.0.0.1:33763/ CATALOG_TEST_USER=root CATALOG_TEST_PASSWORD='' \
  mvn -f backend/pom.xml '-Dtest=*Test,*IT' test
```

### F10 只读区间分析验收

RBLX 市场页选 v3 池，输入区块 `132880161` 至 `132880163`、价格 `60` 至 `70` USDG/RBLX。[F05 历史回执](../../backend/src/test/resources/market/rblx-usdg-v3-receipt.json)在中间块有一笔成交，执行价约为 `65.042024734`，页面显示区间内 1 笔、区间外 0 笔。把价格改为 `70` 至 `80` 后结果反转。完整的首块显示零笔，将窗口扩大到未覆盖的 `132880164` 后显示缺块且隐藏全窗统计。切换 TTWO 后显示该池自己的覆盖状态。

### F10.1 按时间分析验收（2026-12-09）

独立 MySQL 库应用 V4 并导入 RHJ 目录后，使用[冻结的 RBLX 块头与成交](../../backend/src/test/resources/market/rblx-time-window.json)重放 `132880144..132880180`，由实际索引器写入。Chrome 通过市场页提交纽约时间 `2026-12-08 01:53:37`，解析到 UTC `06:53:37`，包含 `132880161..132880170` 的全部 10 块。在 60 至 70 USDG/RBLX 内有一笔成交，改为 70 至 80 后该笔归入区间外。前一秒完整覆盖且零成交，两侧边缘与未扫描的 TTWO 池返回未知。

[浏览器验收](../../scripts/verify/lp-range.cjs)还覆盖快捷时间、夏令时歧义、过时响应和重组状态。全套 Java 测试含 MySQL 集成用例共 41 项通过。复验时在独立库迁移并导入目录，设置 `CATALOG_DB_*` 与 Java classpath，分终端启动回放、索引和 HTTP 服务。

```sh
node scripts/verify/lp-time-replay.cjs
ROBINHOOD_RPC_URL=http://127.0.0.1:18646 java -cp "$CLASSPATH" dev.stocktokendesk.market.poolindex.PoolIndexCli scan 132880144 132880180
java -cp "$CLASSPATH" dev.stocktokendesk.catalog.CatalogApplication --server.port=18645
STOCKDESK_URL=http://127.0.0.1:3000 node scripts/verify/lp-range.cjs
```

重组验收仅在独立库将该池 `v3_pool_reconciliation.pending` 临时设为 1，运行同一脚本并追加 `--reorg`，随后恢复为 0。

### F10 前置功能 · 多资产路线与按池历史（2026-12-08 完成）

第二只 RHJ Token 为 TTWO。固定区块 `132063868` 上的 `uid()` 与 RHJ 目录一致，精度为 18。首页搜索 TTWO 后进入市场页，选择 TTWO/USDG v3 的 0.30% 池，输入 1 USDG，经授权与重报，在本地分叉收到 0.004322193673692784 TTWO。回执到账量与钱包余额差一致。原 RBLX 四条路径也通过相同的市场页入口验收。[身份与报价快照](snapshots/2026-12-08-ttwo-usdg-route.json) · [浏览器验收](../../scripts/verify/fork-market.cjs)

对同一支持范围内的新资产，每个已核验池在[注册表](../../backend/src/main/resources/trading/verified-routes.json)增加一条记录，重新构建并启动服务即可。每只股票当前使用一种结算币。v3 在报价块核对 Factory，v4 在注册时从有序币对、费率、tick spacing 和 hooks 重算 PoolId，浏览器签名前独立重算。本次 TTWO 的分叉成交覆盖 v3 买入。

v3 索引按链和池分别记录覆盖、成交和重组状态。[V3 迁移](../../backend/src/main/resources/db/migration/V3__scope_v3_pool_history.sql)将旧记录复制到 RBLX 池并保留旧表。部署时先停旧版扫描器，再迁移并启动新版。集成测试在独立测试库验证了存量迁移、同高度双池隔离和单池回退。项目开发库的迁移留给部署步骤。

### F09 钱包授权与回执

打开 F08 的选池审阅，连接钱包后可检查账户、网络、两种协议的授权额度并查询回执。浏览器回归使用可控钱包覆盖连接被拒、切链、双层额度、待确认与终态，修改输入后销毁钱包面板。[交互验收](../product/mvp-functional-requirements.md#f09-钱包检查与回执查询)

```sh
node scripts/verify/wallet-review.cjs
```

固定块 `132063868` 的本地 Anvil 分叉验收涵盖 v3 买入、v3 卖出和 v4 卖出的逐笔授权、重报、Router 回执和余额差。v4 买入在询价阶段因流动性不足停止。测试交易使用本地链 `31337`。[复现命令和交易证据](../../scripts/verify/wallet-fork.md)

主网后端在签发计划和签名前复核时，分别查询当前账户的资格、报价块及截止时间。资格必须覆盖计划截止时刻。工程证据按分叉成交、钱包参数检查和主网接口分别记录。三条分叉成交在页面刷新后均能恢复回执、Gas 与到账量。主网模式的受控浏览器检查覆盖复核拒绝、钱包接受和拒签。生产资格服务及判定依据、报价 TTL 和最大块差仍待确认。[主网契约及验收范围](../../scripts/verify/wallet-fork.md#主网计划与资格)

## M1 验收依据：工程骨架与目录纵向切片

**目标：** 先用冻结的官方目录样本或已获准的数据源，走通可替换的目录适配器、Worker、MySQL、Java API 和首页搜索，并保留缺失和待核验状态。Robinhood `/rhj/assets` 的生产使用权限确认前，不将其作为已获准的数据供应商。

**完成标准：**

1. 建立 Git 仓库及前端、后端构建入口，锁定依赖版本，并提供本地开发环境和 CI 基线。
2. 目录同步可重复执行；相同来源记录不会产生重复证券或 Token。先以冻结样本或已获准来源验收；同步失败时 API 仍返回上次成功快照及更新时间。
3. 搜索结果按证券聚合，不能仅凭 ticker 选择 Token；映射未核验和没有池的资产仍可浏览，但不开放交易。
4. 用测试覆盖目录映射、重复同步、来源暂时不可用和搜索验收流程。

完成该切片后，再分别推进单池索引与重放、交易路径模拟与钱包流程、LP 历史事件分析。生产目录和主网交易能力仍须先解决条款、数据许可、RPC 服务级别及用户资格门槛；每个阶段应先用一个可复核样本验证真实集成，再扩大覆盖范围。

## 更新方式

- 完成一项里程碑后更新其状态、完成日期和验收证据。
- 决策变化时更新“已确认”或“待确认”表，并链接到对应设计文档。
- 记录阻塞时写明需要的外部输入、影响范围和解除条件。
- 不在本文件复制接口字段、领域规则或完整操作步骤。

### F11 市场事件对照验收（2026-12-09）

在 F10.1 验收库上启动当前 API。Chrome 从目录进入 RBLX，选择报告期为 2026-09-30 的申报，核对 SEC 链接、接收时刻以及两次实际请求的 UTC 窗口。该验收库仅有 12 月块头，10 月前后窗均显示覆盖未知并隐藏样本量。切换 TTWO 显示事件列表为空。验收脚本另检查快捷时间解除事件关联。F10.1 浏览器回归与 41 项 Java 测试通过。生产事件同步、更多事件类型以及这些申报前后的历史回填仍待推进。

```sh
STOCKDESK_URL=http://127.0.0.1:3000 node scripts/verify/lp-events.cjs
STOCKDESK_URL=http://127.0.0.1:3000 node scripts/verify/lp-range.cjs
```

### F11.1 事件窗口历史回填验收（2026-12-09）

[十月申报样本](../../backend/src/test/resources/market/rblx-october-filing.json.gz)包含 5,805 个连续块头和 28 条 Swap。主网 RPC 采集，Pinax 独立查询核对了全部日志的交易、区块、日志序号及原始载荷。区间为 60 至 70 USDG/RBLX，两个窗口均完整覆盖。申报前区块 `101170939..101173786` 共 1 笔区间外成交，申报后 `101173787..101176741` 共 27 笔区间外成交。上下两个边界块用于时间解析。

复验时使用已迁移并导入 RHJ 目录的独立研究库，在项目根目录执行以下命令。回放服务与市场服务分别使用独立终端，后两者指向同一研究库。Java classpath 和数据库连接沿用 F10.1 配置。

```sh
REPLAY_PORT=18649 node scripts/verify/lp-time-replay.cjs backend/src/test/resources/market/rblx-october-filing.json.gz
ROBINHOOD_RPC_URL=http://127.0.0.1:18649 java -cp "$CLASSPATH" dev.stocktokendesk.market.poolindex.PoolIndexCli scan 101170938 101176742
java -cp "$CLASSPATH" dev.stocktokendesk.catalog.CatalogApplication --server.port=18648
STOCKDESK_URL=http://127.0.0.1:3000 node scripts/verify/lp-events.cjs --covered
```

### F11.2 事件前后成交对照验收（2026-12-09）

Chrome 在十月研究库选择 RBLX 申报后，一次提交两个窗口。60 至 70 USDG/RBLX 的前后窗分别有 1 笔和 27 笔成交，全部在区间外。修改为 45 至 55 后，旧表清空，重新比较显示前窗的同一笔成交归入区间内。十二月研究库验证了两个窗口覆盖未知时的计数展示。复验沿用 F11 和 F11.1 的 `lp-events.cjs` 命令。

### F11.3 事件前后成交量验收（2026-12-09）

Chrome 在十月验收库核对了两个窗口。独立解码冻结的 Swap 日志得到前窗 2.22874340043754688 RBLX 和 111.272399 USDG，后窗 381.676799725922803046 RBLX 和 18560.69548 USDG。两行显示与链上样本一致。十二月验收库的未知窗口保持无成交量。复验命令沿用 F11.2。

### F12 全量目录路线覆盖（2026-12-09）

对 205 个活跃 RHJ 主网 Token 的合约逐一读取 UID 和 decimals，与本次 `/rhj/assets` 记录核对。固定区块 `133580834`（`0xaaab6e3fe77de094cd0fc3cdeb3e5b22c50cad1db09a7de3d9b1256178e0a80d`）核对 v3 Factory 的 USDG 配对。先查询 10000 费率档，其余按 3000、500、100 查询。共 203 个资产在这些费率档命中，既有执行审阅资产沿用原路线。ORCL 和 GDX 通过冻结的 v4 Initialize 事件、主网回执以及 PoolId 重算接入静态费率无 hook 的 USDG 预览。该选择覆盖一条可请求路线，成交能力需按金额、方向和报价区块判断。

历史池计数来自 12 月 7 日冻结发现快照。事件与归档成交沿用池级覆盖规则，钱包执行仅按现有独立审阅名单开放。浏览器覆盖 NVDA、ORCL，HTTP 验收逐一比对目录 205 条记录与报价路由。复验入口为 `scripts/verify/catalog-coverage.cjs`。

### MVP 综合验收（2026-12-09）

本地工作区基于 `98a8a32`，包含 F12、Java 显式类型改动及未提交文件。Java 21、MySQL 9.7.1、Chrome 和本地 Anvil 31337。当前工程范围可交给内部验收。公开主网交易仍需完成数据许可、用户资格及归档 RPC 可靠性验收。

| 范围 | 本轮实测结果 |
| --- | --- |
| 构建与基础回归 | Maven clean 编译、42 项含 MySQL 的测试及 package 通过，Node 11 项检查通过 |
| 从空库恢复 | Flyway V1–V4、空目录 API、两次导入同一 205 条快照均得到版本 1。37 块样本重复扫描结果一致。重组待处理、恢复后重新统计均通过 Chrome 验证 |
| 目录与发现 | 205 个地址及 UID 对账，203 个有 v3 路线、2 个仅有 v4。Chrome 验证 NVDA、ORCL、键盘搜索与返回、无匹配、模拟 503 后重试、未知合约 |
| 只读报价 | RBLX 实际 RPC 页面询价和审阅通过。冻结报价验证同块排序、旧响应丢弃、单池失败、窄屏布局 |
| 钱包与回执 | 本地分叉实测 RBLX v3 买卖、v4 卖出、v4 买入流动性不足。浏览器还覆盖 TTWO v3 买入、授权后再次审阅和到账数量。归档冷读曾返回 503，预热后通过。资格拒绝和用户拒签使用受控钱包验证 |
| LP 与事件 | 12 月库验证同秒多块、时区与夏令时、零成交和未知覆盖。10 月库验证 SEC 前后窗的 1 笔与 27 笔、分类及两种代币成交量 |

测试入口见 `scripts/verify/`；新增 `catalog-navigation.cjs` 覆盖目录交互。验收交付物为当前工作区，正式版本还需固定提交。正股参考价/Oracle 时段对照、生产负载、浏览器兼容性及真实主网回执均在本轮验证范围之外。
