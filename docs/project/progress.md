# 项目进度

**更新日期：2026-12-21**
**当前阶段：F16.6 不可变审核事件历史与运营审核界面已完成。资产主题、公司资料和财务指标均由后端按 Token 身份提供，只有通过展示审核的资料才进入公开首页；财务数据供应商与生产主网交易仍按各自授权和 F09 条件独立发布。**

本文件追踪项目阶段、已确认决策、待解决事项和下一里程碑。产品行为、领域规则和组件细节仍以各自的规格文档为准。完成里程碑、确认重要决策或发现阻塞时更新本文件，不记录日常琐事。

已确认但尚未排期的产品方向见[后续功能清单](../product/feature-backlog.md)。

## 当前状态

2026-12-16，独立前端通过类型检查、生产构建和 Playwright 回归。205 个目录资产的路线已逐项读取。Chrome 在独立市场页完成 TTWO v3 买入、RBLX v3 买卖和 RBLX v4 卖出的本地分叉交易。RBLX v4 买入在无有效流动性时停在审阅前。十月 SEC 样本经 Java 和 MySQL 返回，申报前五分钟 1 笔、后五分钟 27 笔。旧 Java 静态工作台已退役。详见[前端架构与验收](../architecture/frontend.md)。

2026-12-09 完成 API 请求编号、脱敏访问日志、报价和资格错误码及 CLI 失败诊断。本地回环 API 已验证 v3 报价超时、RPC 响应编号错配及 v4 流动性错误兼容。复验步骤见[API 异常与日志排查](../architecture/api-diagnostics.md)。

| 领域 | 状态 | 说明 |
| --- | --- | --- |
| 产品范围 | 发行方边界已确认 | MVP 只收录 RHJ 发行的 Stock Tokens；目录覆盖、资产信息首页、钱包交易和池发现仍按各自规格推进 |
| 领域与数据 | 已形成规格 | 证券与 Token 身份、价格语义、数据来源、质量和降级行为已有文档 |
| 交互与视觉 | 已形成可评审稿 | 首页有深色目录交互样稿；市场页已有资产主题、交易和池发现验收场景 |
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
- 产品同时服务交易者和 Uniswap LP。交易由用户在自己的钱包中确认；平台不保管私钥或代用户签名。旧版只读 LP 区间分析已从当前市场页移除；后续 LP 功能不自动操作仓位，也不推算无仓位依据的个人收益。
- 后端采用 Java。Java API 根据用户的交易意图询价并生成待审阅的调用。前端核对调用参数与报价。用户钱包负责签名和广播，已核验的 Uniswap 合约在链上执行兑换。
- 链上事实、派生成交、扫描覆盖和交易回执分开处理。数据缺失或过期时明确显示状态，不用估算值填空。

## 已完成的定义工作

- 产品愿景和交易者、LP 用户画像与使用场景。
- RWA 股票领域模型，覆盖证券、Stock Token、价格观测、报价、池、Swap、分析区间和公司行动。
- 数据来源与质量规则，覆盖同步、新鲜度、失败降级、索引重组和功能开放条件。
- MVP 功能与交互流程，包含目录搜索、交易签名、池发现及验收场景。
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
| M5 全量市场页 | F14 全目录 USDG 池成交带 | 本地验收通过，2026-12-21 | 205 个资产共 11,272 个池；截至 02:00 UTC 的 24 小时有 286 个池发生成交；Trade / LP 共用时间轴，逐池选择；见[覆盖与操作口径](../data/usdg-pool-tape.md) |
| M5 资产首页运营验收 | F16.7A-8 财报覆盖报告接入运营审核页面 | 本地验收通过，2026-12-22 | 内部只读页面通过 `X-Asset-Review-Token` 加载 205 个资产的财报覆盖状态、指标数量和最新报告期，支持 ticker 搜索与状态筛选 |
| M5 资产首页运营验收 | F16.7A-9 覆盖报告联动资产首页 | 本地验收通过，2026-12-22 | 财报覆盖表中的 ticker 和首页链接直接打开对应 `/market/{chainId}/{contractAddress}`，不复制财报状态计算 |
| M5 资产首页运营验收 | F16.7A-10 ETF 基金身份与财报首页发布规则 | 本地验收通过，2026-12-22 | 未验证基金身份的 ETF-like 资产不会进入首页财报展示态；首页显示明确审核原因，已验证基金保持原有财报路径 |
| M5 资产首页运营验收 | F16.7A-10 ETF 15 条基金身份实际审核 | 本地验收通过，2026-12-22 | 15 条证据快照全部通过现有审核事务，基金身份和证券主数据均为 VERIFIED/APPROVED；财报状态为无观察值而不是基金待审核 |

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


### F15 资产品牌主题与资产信息首页（2026-12-21）

正式市场页已从单纯的 Token 字段页改造成资产信息首页。页面现在按目录返回的 ticker 解析受控的 `AssetVisual` 配置，同一份配置同时决定公司上下文、主题色、背景 motif 和 logo 资源，避免出现“资产内容与其他公司主题混用”。已接入 AAPL、RBLX、TTWO 三套视觉主题；没有配置的资产使用通用市场主题。

页面结构为：资产身份 → 现实公司上下文 → 最新财报占位状态 → Underlying 与 RHJ Token 身份桥接 → Uniswap 交易与池发现。财报卡片明确标注数据源尚未接入，不展示伪造的收入、涨跌幅或申报日期。此前已移除的 `Read-only LP analysis` 导航和区域不再恢复，LP 功能另行设计。

本阶段新增 `frontend/src/features/catalog/asset-theme.ts`、`asset-overview.tsx` 和 `asset-overview.css`，并将 AAPL 原型素材复制到前端公共资源目录。验证范围包括 TypeScript、生产构建、AAPL 页面视觉回归、LP analysis 缺失断言和窄屏无横向溢出。后续 F15.1 再接入经过授权的公司资料与财报数据，不能把当前前端 registry 当作供应商事实源。

### F15.1 最近财报卡片（2026-12-21）

资产首页现在消费现有市场事件接口 `/api/chains/{chainId}/tokens/{address}/events`。页面按 Token 身份查询已确认的 SEC filing 事件，显示最新申报标题、UTC 接收时间和 SEC 原始链接。事件 JSON 在前端边界解析为 `MarketFiling`，非法 URL、时间或字段会进入错误状态，不会渲染为公司事实。

四种状态分别展示：加载中、已有最新申报、没有已确认申报、接口不可用并可重试。当前阶段只接入 filing 元数据，不推导收入、EPS、涨跌幅或财报结论。AAPL、TTWO 等没有事件记录的资产会明确显示无已确认申报，而不是显示空白卡片或演示数据。

验证包括 RBLX mock filing 的标题、时间和 SEC 链接，空数组的无数据状态，TypeScript、生产构建和两个聚焦 Playwright 用例。完整 E2E 仍需要启动 Java API 和本地 MySQL；前端隔离用例可在不启动后端时通过路由 mock 验证。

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

### F15.2 后端驱动的资产首页展示上下文（2026-12-21）

资产首页新增 `GET /api/catalog/{chainId}/{address}/presentation`。后端按 `(chainId, contractAddress)` 返回公司显示上下文、主题色、背景 motif、Logo 资源、财报占位文案和 `qualityStatus`。AAPL、RBLX、TTWO 的受控配置已通过 Flyway V5 写入 MySQL 的 `asset_presentation` 表。目录中尚未配置的 Token 返回通用 `FALLBACK` 展示模型，不虚构公司事实。

React 页面删除运行时的 ticker 主题注册表，改为请求并校验 presentation API。接口失败时仍显示 Token 身份和明确的降级提示。此阶段只改变展示配置的所有权，不代表公司资料、品牌素材授权或财报财务指标已经接入。验证包括 Maven compile、前端 typecheck、生产构建和 presentation 成功/失败的 Playwright 行为测试。

### F15.3 资产首页展示配置持久化（2026-12-21）

展示配置已从后端资源文件进一步迁移到 MySQL。Flyway V5 创建 `asset_presentation` 表，并以 `(chain_id, contract_address)` 作为唯一业务身份。AAPL、RBLX、TTWO 的初始展示配置随迁移导入，后端通过 `AssetPresentationMapper` 查询，`AssetPresentationService` 负责把存储模型转换成 API 模型。没有配置的已核验 Token 继续返回通用 `FALLBACK`，不会生成公司事实。

`theme_json` 使用 JSON 列保存主题令牌，避免把视觉配置拆成多个与页面强耦合的字段。新增集成测试验证数据库迁移、按 Token 身份读取已配置主题，以及未配置 Token 的安全降级。完整 Java 测试、前端 typecheck、生产构建和四个资产首页 Playwright 行为测试通过。

剩余的资产首页工作不再是把更多 ticker 写进代码，而是接入经过授权的公司资料、Logo 素材和财务指标来源，并确定运营编辑、审核、下架与缓存策略。

## F15.4 · 公司基本信息模型与资产首页接入

**状态：已完成后端模型、持久化和页面接入。**

资产首页不再把公司事实全部混在视觉 `AssetPresentation` 中。新增 `CompanyProfileObservation` 领域模型和 `company_profile_observation` 表，按 `(chain_id, contract_address)` 识别 Token 对应的公司资料。

已交付：

- Flyway V6 创建公司资料观察表；
- 保存展示名、法定名称、ticker、交易所、行业、来源、来源链接、观测时间和质量状态；
- 提供 `GET /api/catalog/{chainId}/{address}/company-profile`；
- AAPL、RBLX、TTWO 使用 `PROJECT_CURATED` / `CURATED` 资料；
- 未配置资料返回 `UNAVAILABLE`，不生成虚构公司事实；
- 前端事实卡片消费公司资料 API，并展示来源和质量状态；
- 视觉主题仍由 `AssetPresentation` 独立提供；
- 增加 MySQL 持久化测试。

验证：

```text
mvn -q -f backend/pom.xml -DskipTests compile
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER=root CATALOG_TEST_PASSWORD='<local-password>' mvn -q -f backend/pom.xml -Dtest=CompanyProfilePersistenceTest test
cd frontend && npm run typecheck && npm run build
npx playwright test tests/catalog.spec.ts -g 'asset context|backend-provided|latest confirmed filing|explicit filing state'
```

当前限制：资料仍是项目维护的 `CURATED` 快照，不代表已经接入证券主数据供应商，也不代表外部展示和再分发许可已确认。下一步应先定义财务指标观察值，再决定是否接入真实收入、EPS、净利润和利润率。

## F15.5 · 财务指标观察值契约与明确空状态

**状态：已完成数据契约、迁移、API 和首页空状态。**

已交付：

- Flyway V7 创建 `financial_metric_observation` 表；
- 指标值以十进制字符串保存，避免 JSON number 精度丢失；
- 指标枚举为 Revenue、Net income、EPS、Operating margin；
- 每条记录要求报告期结束日、单位、来源、观测时间和质量状态；
- 提供 `GET /api/catalog/{chainId}/{address}/financial-metrics`；
- 资产首页新增 Financial metrics 卡片；
- 没有已确认来源时显示明确空状态，不展示原型中的虚构数字；
- 增加空集合持久化测试。

F15.5 阶段的限制是尚未接入证券主数据或财务数据供应商。F15.9 已增加受控的 SEC Company Facts 适配，但正式证券主数据、数据授权和全量扩展仍未完成。

### F15.5.1 资产首页真实联调与回归验收（2026-12-21）

F15.5 已完成运行时验收，不再只依赖前端路由 mock。后端配置了标准 `spring-boot-maven-plugin`，可以使用 `mvn -f backend/pom.xml spring-boot:run` 启动 Java API；API 使用本机 `stocktokendesk` schema 读取目录、展示上下文、公司资料和财务指标。

本轮实际核对：

- `GET /api/catalog?q=AAPL` 返回 AAPL 的 RHJ Token 身份；
- AAPL presentation 返回 `apple-graphite` 主题、Apple motif 和 Logo 资源；
- AAPL company profile 返回 `PROJECT_CURATED` / `CURATED` 资料；
- AAPL financial metrics 返回空集合，页面显示明确的未接入状态；
- 未知 Token 的 presentation 返回 404 和结构化错误；
- 前端生产构建、TypeScript 检查和真实 API 代理均正常。

完整验证结果：

```text
Java: 53 tests passed with MySQL 9.7.
Frontend: 21 Playwright tests passed with Java API and Next.js running.
```

旧的 `lp.spec.ts` 只覆盖已经移除的 Read-only LP analysis 表单，已删除；当前池成交 tape、池发现和 LP 相关的只读研究入口仍由 `pool-tape.spec.ts` 与目录回归覆盖。

这意味着**资产首页当前已完成 F15.5 的实现和验收**，但不意味着所有 205 个资产都已经拥有经过授权的品牌资料或真实财务指标。

### F15.6 全量资产资料覆盖统计（2026-12-21）

**状态：已完成只读统计 API、数据库聚合查询和最新快照行为测试。**

新增接口：

```text
GET /api/catalog/coverage
```

接口只统计当前最新的 RHJ 目录快照，并返回：

```text
totalTokens
themedAssets
curatedCompanyProfiles
verifiedFinancialMetricAssets
fallbackAssets
```

统计口径固定为：

- `totalTokens`：最新目录快照中的 Token 数；
- `themedAssets`：在最新快照中存在 `asset_presentation` 且 `quality_status = VERIFIED` 的 Token 数；
- `curatedCompanyProfiles`：在最新快照中存在 `company_profile_observation` 且 `quality_status = CURATED` 的 Token 数；
- `verifiedFinancialMetricAssets`：在最新快照中至少有一条 `financial_metric_observation.quality_status = VERIFIED` 的 Token 数；
- `fallbackAssets`：`totalTokens - themedAssets`。

历史快照中的资料不会污染当前覆盖率。没有目录快照时接口返回目录不可用状态，而不是返回全零。

当前开发库的统计预期为：

```text
205 total RHJ tokens
3 themed assets
3 curated company profiles
0 verified financial metric assets
202 fallback assets
```

验证：

```text
AssetCoveragePersistenceTest: passed
Java full test suite: pending final regression after this feature
```

### F15.7 资料治理模型（尚未开始）

下一步定义资料的来源、审核、发布、暂停和版本语义，再决定是否需要运营 UI。不要在没有权限和审计模型的情况下直接制作数据库编辑器。

## F15.8 · 财务数据来源调研与 SEC 适配方案（2026-12-21）

**状态：调研完成，尚未接入生产财务数据。**

本轮完成：

- 核查 SEC Submissions API 与 Company Facts API 的职责边界；
- 对 AAPL、RBLX、TTWO 做真实 Company Facts 读取，确认 Revenue、Net income、EPS、Operating income 在三个样本中均存在可用于标准化的事实；
- 确认 Operating margin 首版应由 Operating income / Revenue 派生，并标记为 `DERIVED`；
- 调研 `edgartools`、`sec-edgar-downloader`、`sec-parser` 以及 Financial Modeling Prep、Polygon/Massive、Alpha Vantage、Financial Datasets、SimFin、Tiingo、Finnhub、Intrinio 等候选；
- 明确商业供应商的缓存、公开展示、派生和再分发权限不能从“API 可调用”推断；
- 将 SEC 事实、标准化指标和派生指标分成独立边界，保持当前 `FinancialMetricObservation` 契约不被供应商响应污染。

当前结论：SEC 官方数据的离线适配原型已完成，并已验证 AAPL、RBLX、TTWO。正式生产同步仍需要失败恢复、资料治理和授权审查。

下一步 feature：补充失败恢复和受控扩展。

## F15.9 · SEC Company Facts 离线标准化原型（2026-12-21）

**状态：已完成 AAPL、RBLX、TTWO 的真实同步和资产首页展示。**

已交付：

- Flyway V8 创建 `security_master`，保存 Token、CIK、法定名称和映射证据；
- 扩展 `financial_metric_observation`，保存 `sourceType`、原始 XBRL fact 名称和 accession number；
- 通过 Spring HTTP Service Client、`ProviderHttp` 和 `WebClient` 请求 SEC Company Facts；
- 标准化 Revenue、Net income、diluted EPS；
- 由 operating income / revenue 派生 Operating margin，并标记为 `DERIVED`；
- 增加幂等写入和重复同步测试；
- `CatalogCli financial-sync` 支持受控离线同步；
- 资产首页只展示最新报告期，并保留来源和数据类型；
- 对 AAPL、RBLX、TTWO 做真实 SEC 请求，成功写入 12 条观察值；
- Java 完整测试通过，前端 TypeScript 检查通过。

验证命令：

```text
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_PASSWORD='<local-password>' mvn -q -f backend/pom.xml test
cd frontend && npm run typecheck
CATALOG_DB_URL='jdbc:mysql://127.0.0.1:3306/stocktokendesk' CATALOG_DB_USER='root' CATALOG_DB_PASSWORD='<local-password>' SEC_USER_AGENT='StockTokenDesk/0.1 (contact=<contact-email>)' mvn -f backend/pom.xml -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli -Dexec.args='financial-sync' exec:java
```

当前限制：同步仍是手动运维入口，只有三个受控证券映射，数据授权和资料审核流程尚未完成。

### F16.1 全量资产首页统一契约

状态：已完成首个实现闭环。

已完成：

- 新增 `GET /api/catalog/{chainId}/{address}/homepage`；
- 后端统一聚合 Token 身份、资产主题、公司资料、财务指标和状态摘要；
- 明确区分 `VERIFIED`、`CURATED`、`FALLBACK`、`AVAILABLE`、`UNAVAILABLE`、`REVIEW_REQUIRED` 和 `STALE`；
- 前端资产首页改为消费聚合响应，不再为主题、公司资料和财务指标分别请求接口；
- 未配置资产继续可进入市场页，但页面显示资料缺失和交易前置条件；
- 池发现状态只表示入口可用，不把池发现误报成可执行流动性；
- 交易入口在报价、池、用户资格和实时流动性检查完成前保持 `REVIEW_REQUIRED`。

验证：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
cd frontend && npm run typecheck && npm run build
BASE_URL=http://127.0.0.1:8080 node scripts/verify/asset-homepage-coverage.cjs
cd frontend && npm run test:e2e
```

2026-12-21 实测结果：205/205 个目录资产的 `homepage` 响应返回成功，Java 测试通过，前端类型检查和生产构建通过，Playwright 21 个场景通过。全量验证脚本限制并发为 8，避免一次性打开 205 个数据库连接。

后续：

- 使用最新 205 条目录快照逐个调用 `homepage`，补充全量契约回归脚本；
- 把真实证券主数据审核结果接入 `underlyingSecurity`；
- 将财报来源授权、运营审核和主题资料覆盖扩展到受控资产集合。

### F16.3 全量首页契约回归门禁

状态：已完成。

已交付：

- 扩展 `scripts/verify/asset-homepage-coverage.cjs`；
- 从当前目录快照发现资产，不维护手写地址清单；
- 校验每个首页响应的 Token 身份、主题、公司资料、财务观察值、状态块和总体质量；
- 把失败资产的 ticker、地址、HTTP 状态和具体契约错误写入 JSON 输出；
- 将并发限制为 8，避免验证过程耗尽 MySQL 连接。

实测：

```text
205 total
205 passed
0 failed
HTTP 200: 205
```

执行：

```sh
BASE_URL=http://127.0.0.1:8080 node scripts/verify/asset-homepage-coverage.cjs
```

下一步：F16.4 通用视觉 fallback。未配置品牌资料的资产需要稳定的视觉主题和明确的 `FALLBACK` 状态，但不能根据 ticker 推断官方品牌色或公司图案。

### F16.4 通用视觉 fallback（2026-12-21）

已完成。未配置公司展示资料的 RHJ Token 现在由后端根据规范化 `(chainId, contractAddress)` 的 SHA-256 稳定摘要，从六套通用深色主题中确定性选择视觉主题。前端离线降级也使用稳定的 Token 身份选择同一语义的通用色板，避免所有未配置资产都显示成同一种普通页面。

fallback 仍严格返回 `GENERIC_MARKET`、空 `logoSrc` 和 `FALLBACK` 质量状态，不根据 ticker 推断公司品牌，不生成未经审核的 Logo、公司颜色或公司 motif。资料审核完成后可由数据库中的 curated presentation 替换 fallback，而不改变 Token 身份和业务数据边界。

验证：`AssetPresentationFallbackTest` 通过；后续完整回归应继续执行 Java tests、前端 typecheck/build、Playwright 及 `asset-homepage-coverage.cjs`。

下一步：F16.6 不可变审核事件历史与运营审核界面，先定义认证、授权和审计保留策略。

### F16.5 受控资产展示资料扩展与审核流程（2026-12-21）

已完成第一阶段。`asset_presentation` 增加来源和审核治理字段：`source_name`、`source_url`、`review_status`、`reviewed_at`、`reviewed_by`。后端通过 `AssetPresentationReviewService` 维护审核状态转换，公开 presentation 查询只返回 `APPROVED` 记录；未批准资料统一回到 F16.4 fallback，不会把草稿或已下架素材暴露给用户。

当前提供受控 CLI 审核入口，不开放没有认证授权保护的 HTTP 管理接口：

```sh
mvn -q -f backend/pom.xml exec:java \
  -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli \
  -Dexec.args='presentation-review 4663 <contract-address> APPROVED <reviewer>'
```

验证：Flyway V1-V9 在独立 MySQL 测试库迁移成功；审核状态机测试通过；已批准资料可读，改为 `DRAFT` 后公开查询返回 fallback；Java 编译通过。下一阶段建立不可变审核事件历史和运营后台。


### F16.6 不可变审核事件历史与运营审核界面（2026-12-21）

已完成。当前展示状态仍由 `asset_presentation.review_status` 表达，新增 `asset_presentation_review_event` 追加式历史表记录每一次状态转换的前状态、后状态、审核人、理由和时间。状态更新与事件插入由 `AssetPresentationReviewService` 放在同一个事务中，失败时一起回滚；事件没有更新或删除业务接口。

审核状态机为：

```text
DRAFT      -> APPROVED | REJECTED
REJECTED   -> DRAFT
APPROVED   -> RETIRED
RETIRED    -> DRAFT
```

新增受控管理 API：

```text
GET  /api/admin/asset-presentations/queue
GET  /api/admin/asset-presentations/{chainId}/{address}
POST /api/admin/asset-presentations/{chainId}/{address}/review
```

新增运营页面：

```text
http://127.0.0.1:3000/admin/reviews
```

当前管理边界使用 `ASSET_REVIEW_ADMIN_TOKEN` 配置和 `X-Asset-Review-Token` 请求头。未授权请求返回 `403`，审核理由、审核人和目标状态在后端校验。公开首页仍只展示 `APPROVED` presentation，其他状态继续回退到通用 fallback。

验证结果：Flyway V1-V10 在 MySQL 9.7 独立测试库成功迁移；审核持久化测试验证当前状态和事件同时写入、理由与状态转换正确保存、非法转换被拒绝；Java 编译、完整测试、前端 typecheck 和 production build 已运行。前端 Playwright 与真实管理 API 联调仍需在启动前后端后执行。下一阶段是正式身份认证、RBAC、Token 轮换和多人审核策略，不在 F16.6 内伪装完成。

### F16.7A 公司资料候选批量发现第一纵切片（2026-12-22）

进行中，第一纵切片已实现。

已交付：

- 新增 Flyway V11，创建 `company_profile_candidate` 候选表；以 `(chain_id, contract_address)` 为主键，限制候选状态为 `VERIFIED`、`REVIEW_REQUIRED` 或 `UNAVAILABLE`；
- 通过 Spring HTTP Service Client 和 WebClient 请求 SEC `company_tickers.json`，使用配置的 `SEC_USER_AGENT`；
- 稳健解析 SEC 的数字键对象格式，规范化 ticker，并将 CIK 补齐为十位字符串；
- 通过 `CatalogService.latest()` 读取最新 RHJ 目录，逐个生成候选；
- 唯一精确 ticker 匹配标为 `VERIFIED`，但理由明确说明 sector、industry、exchange 和 website 仍需补全；
- SEC reference 中不存在的 ticker 标为 `REVIEW_REQUIRED`，保留 ETF-like 或人工映射原因，不静默跳过；
- 使用 MyBatis XML `ON DUPLICATE KEY UPDATE` 幂等写入；
- 增加 `company-profile-batch-sync` CLI，并输出各状态计数；
- 增加 SEC HTTP fixture、精确匹配、缺失 ticker 和重复同步持久化测试。

当前边界：本切片不修改 `company_profile_observation`，不修改公开首页，不把 SEC ticker reference 当成完整证券主数据。后续需要为 `REVIEW_REQUIRED` 资产补充可信证券主数据和运营审核流程，并补全 sector、industry、exchange、website 等字段。

## F16.7A-2 证券主数据候选审核与公司资料发布（2026-12-22）

已完成第一版审核发布闭环。

已交付：

- 新增 Flyway V12，创建 `security_master_review` 和追加式 `security_master_review_event`；
- 保留 `company_profile_candidate` 作为发现输入，不让候选同步直接修改公开资料；
- 新增受控审核 API：
  - `GET /api/admin/security-master-reviews/queue`
  - `GET /api/admin/security-master-reviews/{chainId}/{address}`
  - `POST /api/admin/security-master-reviews/{chainId}/{address}/review`
- 审核通过时在同一事务中发布 `security_master` 和 `company_profile_observation`；
- 审核拒绝、重新审核和退休动作有明确状态转换；
- 审核事件只追加不更新、不删除；
- 新增 `/admin/security-reviews` 运营审核页面；
- `sourceSet` 保留为审核记录字段，但 MVP 只允许使用 SEC 证据来源；
- 新增 MySQL 持久化测试，验证批准、公开资料写入、审核事件和来源集合。

验证结果：

```text
mvn -q -f backend/pom.xml -DskipTests compile       PASS
mvn -q -f backend/pom.xml -Dtest=SecurityMasterReviewPersistenceTest test  PASS
npm --prefix frontend run build                    PASS
```

完整后端测试当前有一个与本次改动无关的既有环境问题：`CatalogSearchTest` 默认连接 `jdbc:mysql://127.0.0.1:33762/`，该端口当前没有 MySQL 服务。其余使用本机 MySQL 3306 的持久化测试和本 feature 测试已通过。

当前边界：190 个 SEC 唯一 ticker 候选已经按固定规则审核并发布；15 个 ETF-like 或缺失 ticker 资产仍需人工映射。MVP 不实现 IBKR、Robinhood 或 Yahoo Finance 补充适配器。

### F16.7A-2 SEC 候选审核执行结果（2026-12-22）

已在本地 `stocktokendesk` schema 执行 Flyway V12，并运行受控批量审核命令：

```sh
mvn -q -f backend/pom.xml exec:java \
  -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli \
  -Dexec.args=security-master-review-batch
```

执行规则只批准同时满足以下条件的候选：

- `candidate_status = VERIFIED`；
- CIK 为十位数字；
- `legal_name` 非空；
- 来源为 `SEC_COMPANY_TICKERS`；
- 当前尚未发布审核结果。

实际结果：

```text
eligible=190
approved=190
skipped=15
```

数据库复核结果：

```text
company_profile_candidate
  VERIFIED          190
  REVIEW_REQUIRED    15

security_master_review
  APPROVED          190

security_master
  SEC published     190

company_profile_observation
  SEC VERIFIED      190

security_master_review_event
  events            190
```

15 条 `REVIEW_REQUIRED` 仍然保留，包含 `BND`、`EWT`、`EWY`、`GDX`、`INDA`、`QQQ`、`SCHD`、`SGOV`、`SHY`、`SMH`、`SOXX`、`SPMO`、`TTEQ`、`VTI` 和 `XLK`。它们多数是 ETF-like 资产，当前没有足够的 SEC ticker reference 证据，不能猜测 CIK 或发行主体。

本次是受控的逐条证据审核，不是把所有记录无条件改成 `APPROVED`。每一条批准记录均写入 `security_master_review_event`，理由明确写明只确认 SEC 唯一 ticker 匹配，不推断交易所、行业、网站或 ETF 分类。

### 资产首页资料覆盖推进：Step 1 已完成（2026-12-22）

190 个已审核 SEC 证券的身份资料已经真正接入资产首页响应，而不是只停留在数据库中。

当资产没有经过审核的品牌展示配置时，`AssetHomepageService` 现在会使用已审核的 `CompanyProfileObservation` 生成身份级展示上下文：

- 显示已确认的公司名；
- 保留 Token ticker 和 RHJ 身份；
- 显示 SEC 来源和观测时间；
- 使用通用视觉主题；
- 不虚构 Logo、官网、行业、背景 motif 或公司描述；
- 展示状态仍是 `FALLBACK`，与品牌资料已审核状态区分。

新增行为测试验证：已审核身份可以补充 fallback 展示，但不会改变 fallback 质量状态，也不会生成 Logo 或品牌事实。

当前真实覆盖：

```text
SEC identity published       190 / 205
SEC identity unresolved       15 / 205
Approved brand presentation   3 / 205
```

下一步是 Step 2，处理 15 个 ETF-like 资产的 SEC 证券映射。它们不能因为 ticker 缺少普通公司 ticker reference 就被猜测为某个发行主体。

### F16.7A-3 SEC mutual fund ticker reference 与 ETF 身份候选（2026-12-22）

已完成 15 个 ETF-like RHJ Token 的 SEC 基金系列身份发现。同步使用 SEC 官方 `company_tickers_mf.json`，记录 `registrant CIK`、`series ID` 和 `class ID`，并将结果写入独立的 `security_fund_identity` 表。独立建表是有意的领域边界：普通股票的 CIK 代表公司主体，而 ETF 的基金份额身份需要 `registrant CIK + series ID + class ID`，不能直接塞进普通 `security_master`。

同步只处理 `company_profile_candidate` 中已经被标记为 `REVIEW_REQUIRED` 的 ETF-like 资产，不对全部 Token 进行 ticker 猜测。这样避免 SEC 基金参考文件中的 ticker 碰巧与普通股票相同而产生错误映射；本次核验发现 `SPCX` 就存在这种碰撞，RHJ 的 `SPCX` 是 SpaceX 普通股票，因此没有写入基金身份表。

本地真实数据库同步结果：

```text
eligible ETF-like candidates  15
exact fund identity matches   15
ambiguous matches              0
unmatched                       0
security_fund_identity rows   15
quality_status REVIEW_REQUIRED 15
```

当前写入的 15 个 ticker：`BND`、`EWT`、`EWY`、`GDX`、`INDA`、`QQQ`、`SCHD`、`SGOV`、`SHY`、`SMH`、`SOXX`、`SPMO`、`TTEQ`、`VTI`、`XLK`。这些记录仍是审核候选，不会自动进入公开 `security_master` 或改变资产首页的已核验状态。

同步命令：

```sh
CATALOG_DB_URL='jdbc:mysql://127.0.0.1:3306/stocktokendesk' \\
CATALOG_DB_USER='root' \\
CATALOG_DB_PASSWORD='<local-password>' \\
SEC_USER_AGENT='StockTokenDesk/0.1 (contact=<your-email>)' \\
mvn -q -f backend/pom.xml exec:java \\
  -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli \\
  -Dexec.args=security-fund-identity-sync
```

验证覆盖 SEC mutual fund reference 的数组解析、CIK 补零、ticker 标准化、格式错误响应、MySQL V13 迁移、精确匹配、审核候选过滤、重复同步和普通股票 ticker 碰撞隔离。

下一步是对这 15 条基金身份候选定义审核所需的展示名称、基金系列语义和首页发布规则；不能因为 SEC reference 匹配成功就直接把 ETF 标为 `APPROVED`。

### F16.7A-4 ETF 基金身份候选审核与发布（2026-12-22）

已将 `security_fund_identity` 接入现有 `security_master_review` 审核链。运营审核队列现在可以看到 ETF 的 registrant CIK、series ID、class ID 和基金证据质量状态。后端没有新增第二套审核状态机。

ETF 审核批准的前置条件是：

- `securityType=ETF`；
- 运营人员明确填写十位 registrant CIK、基金 legal name 和 display name；
- 请求中的 CIK 必须与 SEC mutual fund reference 的 `registrant_cik` 一致；
- `sourceSet` 必须包含 `SEC_COMPANY_TICKERS_MF`；
- 基金身份记录必须存在且不是 `UNAVAILABLE`。

批准时，以下写入在同一个事务中完成：

```text
security_master                  -> VERIFIED
company_profile_observation      -> VERIFIED
security_fund_identity           -> VERIFIED
security_master_review           -> APPROVED
security_master_review_event     -> append immutable event
```

退休时不删除基金证据：

```text
security_master                  -> REVIEW_REQUIRED
company_profile_observation      -> UNAVAILABLE
security_fund_identity           -> REVIEW_REQUIRED
security_master_review           -> RETIRED
```

缺少基金证据或错误使用普通 SEC ticker source 时，批准请求被拒绝，数据库不会发布半成品证券身份。持久化测试已覆盖 ETF 队列展示、批准与基金身份提升、退休降级、普通股票既有审批和缺少 mutual fund evidence 的拒绝路径。

### F16.7A-11 ETF 财报语义与普通证券缺口核查（2026-12-22）

本 feature 已完成第一轮实现和真实数据验证：

- 财报覆盖报告新增 `FUND_PROFILE_READY`，15 条已核验 ETF 不再计入普通财报缺口；
- ETF 首页在没有公司财报时显示基金资料适用说明，不显示伪造的公司财报数字；
- 已核验 ETF 从 Company Facts 同步任务中跳过；
- normalizer 支持外国发行人的 `20-F` 和 `20-F/A` 年度事实；
- 15 条初始普通证券缺口中 8 条已经通过 `20-F` 支持得到财报观察值；
- 当前真实覆盖结果为：`FINANCIAL_READY=183`、`FUND_PROFILE_READY=15`、`NO_FINANCIAL_OBSERVATION=7`、`SECURITY_REVIEW_REQUIRED=0`、`FUND_REVIEW_REQUIRED=0`；
- 7 条剩余缺口及其原因保存在 `docs/project/snapshots/2026-12-22-sec-financial-gap-review.json`。

专项验证：

```text
mvn -q -f backend/pom.xml -Dtest=FinancialCoverageServiceTest,AssetHomepageFundIdentityPresentationTest,SecCompanyFactsNormalizerTest test
mvn -q -f backend/pom.xml -DskipTests compile
npm --prefix frontend run build
```

下一步不是把剩余 7 条强行填满，而是单独完成 `SPY` 的基金身份证据审核，并决定是否为没有 SEC Company Facts 的普通证券保持“暂无确认财报”状态。

### F16.7A-12 外国发行人 IFRS 财报支持（2026-12-22）

本 feature 已完成：

- 核查 `ANT`、`NU`、`POET`、`SKHY`、`TSM`、`UMC` 的 SEC Company Facts 命名空间和申报类型；
- normalizer 增加 `ifrs-full` Revenue、ProfitLoss、EPS 和 operating activities 映射；
- `NU`、`POET`、`TSM`、`UMC` 通过 `20-F`/`20-F/A` 产生真实财报观察值；
- `6-K` 和 `S-1` 仍不会被当作普通季度或年度财报直接展示；
- 当前真实覆盖结果为 `FINANCIAL_READY=187`、`FUND_PROFILE_READY=15`、`NO_FINANCIAL_OBSERVATION=3`；
- 当前剩余缺口为 `ANT`、`SKHY` 和需要基金身份核验的 `SPY`；
- 逐条证据快照已更新到 `docs/project/snapshots/2026-12-22-sec-financial-gap-review.json`。

验证结果：

```text
mvn -q -f backend/pom.xml -Dtest=SecCompanyFactsNormalizerTest test
CATALOG_DB_URL='jdbc:mysql://127.0.0.1:3306/stocktokendesk' CATALOG_DB_USER='root' CATALOG_DB_PASSWORD='<local-password>' mvn -q -f backend/pom.xml exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli -Dexec.args=financial-sync
CATALOG_DB_URL='jdbc:mysql://127.0.0.1:3306/stocktokendesk' CATALOG_DB_USER='root' CATALOG_DB_PASSWORD='<local-password>' mvn -q -f backend/pom.xml exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli -Dexec.args=financial-coverage
```

### F16.7A-13 · 资产首页财报状态语义与空状态卡片（2026-12-23）

已完成。资产首页现在区分以下财报状态：

```text
AVAILABLE
NOT_YET_AVAILABLE
SOURCE_UNSUPPORTED
FUND_PROFILE_REVIEW_REQUIRED
NOT_APPLICABLE_TO_FUND
DATA_STALE
```

`ANT` 显示“经营指标尚未可用”，`SKHY` 显示“当前来源无法映射经营事实”，`SPY` 显示“基金身份待审核”。用户可以看到原因、来源和检查时间。页面不再把三种情况混成同一个“暂无财报”。

实现文件包括：

- `backend/src/main/java/dev/stocktokendesk/catalog/AssetHomepageContext.java`
- `backend/src/main/java/dev/stocktokendesk/catalog/AssetHomepageService.java`
- `backend/src/main/java/dev/stocktokendesk/catalog/FinancialPresentationPolicy.java`
- `backend/src/main/java/dev/stocktokendesk/catalog/FinancialPresentationPolicyMapper.java`
- `backend/src/main/resources/db/migration/V14__financial_presentation_policy.sql`
- `frontend/src/features/catalog/api.ts`
- `frontend/src/features/catalog/asset-overview.tsx`

验证结果：

```text
mvn -q -f backend/pom.xml -Dtest=AssetHomepageFinancialPresentationTest,AssetHomepageFundIdentityPresentationTest test  PASS
npm --prefix frontend run build  PASS
```

## F16.7A-14 · 受控资产品牌资料批量扩展与全量首页验收（2026-12-23）

本 feature 已完成全量首页验收和受控品牌资料覆盖报告。批量扩展不通过 ticker 猜测或自动生成 Logo、主题色和背景 motif；只有存在来源证据并经过审核发布的资料才标记为 `VERIFIED`，其余资产继续使用安全的通用 `FALLBACK`。

真实 HTTP 验收结果：

```text
homepage responses       205
passed                   205
failed                     0
HTTP 200                 205
```

资产首页展示质量：

```text
VERIFIED                   3
FALLBACK                 202
company profiles         205
```

财报展示状态：

```text
AVAILABLE                       187
NOT_APPLICABLE_TO_FUND           15
NOT_YET_AVAILABLE                 1
SOURCE_UNSUPPORTED                1
FUND_PROFILE_REVIEW_REQUIRED     1
```

验收脚本校验每个资产的 Token 身份、公司资料、品牌展示上下文、财报展示状态、财务观察值、页面区块状态和数据质量，不仅检查目录数量。机器可读结果保存在：

```text
docs/project/snapshots/2026-12-23-asset-homepage-coverage.json
```

可重复运行：

```sh
BASE_URL=http://127.0.0.1:8080 node scripts/verify/asset-homepage-coverage.cjs
```

本 feature 不把 `FALLBACK` 解读为公司没有 Logo，也不宣称已完成 205 个资产的真实品牌授权覆盖。后续仍需在取得可靠证据、展示许可并完成审核后，逐批发布更多品牌资料；财报状态和品牌资料质量保持独立。

## F16.7A-15 · 品牌证据队列与首页状态可见性（2026-12-23）

本 feature 把品牌资料缺口从隐含 fallback 改成可重复检查的证据队列。验收脚本逐个读取 205 个首页响应，记录品牌展示状态、审核状态、来源、Logo 资源和公司身份来源。

2026-12-23 实测结果：

```text
homepage responses                    205
passed                                205
failed                                  0
IDENTITY_ONLY                        202
CURATED_WITHOUT_EXTERNAL_EVIDENCE      3
```

`IDENTITY_ONLY` 表示资产已经有 SEC 证券身份和公司资料，但没有经过外部品牌证据审核的 Logo、品牌主题或背景素材。`CURATED_WITHOUT_EXTERNAL_EVIDENCE` 表示已有项目维护的展示配置，但记录没有外部证据 URL，不能当作外部授权完成。

新增脚本和快照：

```text
scripts/verify/asset-brand-evidence.cjs
docs/project/snapshots/2026-12-23-asset-brand-evidence.json
```

市场页首页状态栏现在直接显示 `Brand presentation`，用户可以区分品牌资料状态和公司身份、财报、池发现状态。

本 feature 没有自动下载、猜测或批量发布公司 Logo。品牌资料要进入 `PUBLISHED_VERIFIED`，必须同时具备可追溯来源 URL、可展示 Logo 资源和已批准的展示审核记录。没有这些证据时，首页继续使用通用 fallback。

可重复运行：

```sh
BASE_URL=http://127.0.0.1:8080 node scripts/verify/asset-brand-evidence.cjs
npm --prefix frontend run build
```

## F16.7A-16 · 受控品牌资料种子扩展（2026-12-23）

本 feature 从已核验的公司身份中选择 17 个有明确品牌图标匹配的资产，使用受控的 Simple Icons 图标资源补齐 Logo 和品牌主色。每条记录都保存来源 URL、来源名称、审核人和本地资源路径。资源许可文件随前端资源一起保存。

本次新增资产：

```text
AMD  ANT  AVGO  BA  BB  COIN  F  INTC  META
NFLX NVDA PLTR SHOP TSLA UBER V  ZM
```

真实数据库和首页验收结果：

```text
asset presentation rows       20
VERIFIED presentations        20
FALLBACK presentations       185
PUBLISHED_VERIFIED            17
CURATED_WITHOUT_EXTERNAL_EVIDENCE 3
IDENTITY_ONLY                185
homepage responses           205
homepage passed              205
homepage failed                0
```

这 17 条资料的 `PUBLISHED_VERIFIED` 仅表示图标来源可追溯、资源已纳入项目、展示审核记录已批准。它不表示取得发行公司商标授权。页面仍使用公司身份、证券资料和财报来源分别提供的状态，不把品牌资源当作证券事实或财报事实。

本次新增资源位于：

```text
frontend/public/assets/brands/
backend/src/main/resources/db/migration/V15__curated_brand_presentation_seed.sql
```

全量首页快照已更新到：

```text
docs/project/snapshots/2026-12-23-asset-homepage-coverage.json
```

## F16.7A-17 · 受控品牌资料种子扩展第二批（2026-12-23）

本 feature 再补充 9 个有明确公司身份与图标匹配的资产：`CSCO`、`DELL`、`FTNT`、`INTU`、`MCD`、`PANW`、`QCOM`、`RDDT` 和 `TEAM`。每个 Logo 都保存本地资源、来源 URL、来源名称和展示审核记录。

当前实测结果：

```text
PUBLISHED_VERIFIED                26
CURATED_WITHOUT_EXTERNAL_EVIDENCE  3
IDENTITY_ONLY                    176
homepage responses               205
homepage passed                  205
homepage failed                    0
```

财报同步仍保持：

```text
FINANCIAL_READY                  187
FUND_PROFILE_READY                15
NO_FINANCIAL_OBSERVATION           3
```

SEC Company Facts 重新同步后没有新增可确认的普通证券观察值。`ANT` 和 `SKHY` 继续展示明确的财报空状态，`SPY` 继续等待基金身份证据，不把它当作普通公司财报。

## F16.7A-18 · 受控品牌资料种子扩展第三批（2026-12-23）

本 feature 再补充 11 个经过名称和图标标题双重匹配的资产：`DDOG`、`DOCN`、`FIG`、`GE`、`MDB`、`NET`、`PATH`、`PYPL`、`SNOW`、`TSEM` 和 `TTWO`。

当前实测结果：

```text
PUBLISHED_VERIFIED                36
CURATED_WITHOUT_EXTERNAL_EVIDENCE  3
IDENTITY_ONLY                    166
homepage responses               205
homepage passed                  205
homepage failed                    0
```

每个新增资源都有本地 SVG、来源 URL、来源名称和审核记录。`TTWO` 的原有项目主题被保留，不重复覆盖已经存在的展示配置。

## F16.7A-19 · 受控品牌资料种子扩展第四批（2026-12-23）

本批继续只发布能够完成“公司身份—图标名称—来源页面—本地资源”闭环的资料，不用 ticker 自动推断 Logo，也不把 ETF 发行人或产品名称混成普通证券公司身份。

新增 5 个受控品牌资料：

- `CRCL` → Circle
- `GOOGL` → Google（Alphabet 的主要产品品牌，页面仍保留证券身份为 Alphabet）
- `PL` → Planet
- `SMCI` → Supermicro
- `UPS` → UPS

所有资料均使用项目内本地 SVG，并记录 `SIMPLE_ICONS_CC0` 来源和人工审核状态。品牌资料发布不等于取得发行方商标许可，也不改变证券身份、财报和交易资格状态。

本批完成后的真实验收结果：

```text
homepage passed                  205 / 205
PUBLISHED_VERIFIED                44
CURATED_WITHOUT_EXTERNAL_EVIDENCE  0
IDENTITY_ONLY                    161
```

剩余 161 个资产没有可发布的、已完成名称匹配和来源记录的品牌资源。本批不使用模糊搜索、ticker 猜测或无许可证图片填空。下一批继续从明确的官方/许可来源中逐条补齐，ETF 仍按基金身份单独处理。

## F16.7A-20 · 受控品牌资料种子扩展第五批（2026-12-23）

本批发布 `JPM` 的 Chase 品牌 Logo。`JPM` 的证券身份仍然是 `JPMorgan Chase & Co.`，Chase 只作为其消费者品牌标识展示，不改变证券主数据，也不把 Chase 当成独立 Token 或独立证券。

本批使用项目内本地 SVG，并记录 `SIMPLE_ICONS_CC0` 来源 URL、审核人和 `APPROVED` 状态。真实验收结果：

```text
homepage passed                  205 / 205
PUBLISHED_VERIFIED                45
CURATED_WITHOUT_EXTERNAL_EVIDENCE  0
IDENTITY_ONLY                    160
```

下一批仍需逐条检查公司身份和品牌资源是否真正匹配。不能因为图标名称相似就发布，也不能把基金产品、发行方、子品牌和底层证券混为一条事实。

### F16.7A-20 evidence correction

对 `JPM` 的品牌关系补充了官方证据来源，并将批次验证脚本改为读取真实首页 HTTP 响应，而不是只检查 SQL 文本和本地文件。`https://www.jpmorganchase.com/about` 现在记录在首页品牌资料中，接口同时保留 `JPMORGAN CHASE & CO` 证券名称和 Chase Logo。

验证结果保持不变：`homepage passed=205/205`、`PUBLISHED_VERIFIED=45`、`IDENTITY_ONLY=160`。

## F16.7A-21 · 资产首页整体质量状态与财报期间一致性修正（2026-12-23）

本 feature 修正了首页“整体已验证”与 Token 映射状态不一致，以及 SEC Company Facts 指标跨报告期间拼接的问题。

### 已完成

- [x] 首页总体质量判定同时检查 `token.mappingStatus` 与底层证券映射状态；Token 映射仍为 `REVIEW_REQUIRED` 时，不再返回 `dataQuality=VERIFIED`；
- [x] 财报归一化先锁定同一报告期间，再选择 Revenue、Net income、EPS 和 Operating income；
- [x] 最新期间缺少某项指标时保持缺失，不回退到更早期间补齐；
- [x] operating margin 只使用同一报告期间的 Revenue 和 Operating income；
- [x] 增加首页总体质量和跨期间财报的行为测试；
- [x] 保持 API 字段和数据库结构不变，无需新增 Flyway migration。

### 验证

```text
mvn -q -f backend/pom.xml -Dtest=SecCompanyFactsNormalizerTest,AssetHomepageQualityTest test
```

本 feature 的验收标准是：任何首页响应都不能同时表达“Token 映射待审核”和“总体质量已验证”；任何财报指标组都不能把不同 `periodEnd`、`fiscalPeriod` 或报表类型的事实拼成同一组。

## F16.7A-22 · 目录映射状态接入已审核证券主数据（2026-12-23）

本 feature 将目录候选的 `mappingStatus` 从硬编码改为读取 `security_master.quality_status`。

### 已完成

- [x] 目录查询通过 `catalog_snapshot_entry LEFT JOIN security_master` 获取映射质量；
- [x] 已审核证券返回 `VERIFIED`；
- [x] 明确不可用映射返回 `UNAVAILABLE`；
- [x] 没有证券主数据记录时保留 `REVIEW_REQUIRED`；
- [x] 前端目录类型和首页验收脚本支持三种映射状态；
- [x] 增加已审核映射和未映射 Token 的行为测试；
- [x] 不新增数据库表或迁移，复用现有 `security_master`。

本 feature 解决的是状态数据流缺失，不代表证券主数据审核流程已经自动完成。只有运营审核服务发布到 `security_master` 的状态才会影响首页映射状态。

## F16.7A-23 · 品牌证据缺口清单与批次审核输入（2026-12-23）

本 feature 增加了 `scripts/verify/brand-evidence-gap-report.cjs`，从真实资产首页接口生成 `IDENTITY_ONLY` 品牌资料缺口清单。

### 已完成

- [x] 逐个读取 205 个资产的首页响应，不从 SQL 或本地文件推断当前状态；
- [x] 输出 Token 地址、Ticker、公司名称、公司资料质量和展示审核状态；
- [x] 明确列出缺少的 `verifiedPresentation`、`approvedReview` 和 `logoResource`；
- [x] 支持 `BASE_URL`、`CONCURRENCY` 和 `OUTPUT` 参数；
- [x] 生成 `docs/project/snapshots/2026-12-23-brand-evidence-gaps.json` 作为后续人工审核的输入。

### 当前真实结果

```text
assets                         205
IDENTITY_ONLY                 160
missing verifiedPresentation  160
missing approvedReview        160
missing logoResource          160
```

该工具不会发布品牌资料，也不会根据 ticker 猜测 Logo。后续每个品牌批次都必须先取得身份和来源证据，再新增本地资源、数据库迁移和审核记录。

## F16.7A-24 · 第一批品牌证据逐条审核与首页发布（2026-12-23）

本批发布 `IBM` 和 `MSFT` 两个资产的受控品牌资料。

### 证据与发布内容

- `IBM` 使用 Wikimedia Commons 的 IBM 公共 Logo 文件；
- `MSFT` 使用 Wikimedia Commons 的 Microsoft 公共 Logo 文件；
- 两条记录都保留 RHJ Token 地址和证券主数据身份；
- Logo 文件保存到 `frontend/public/assets/brands/`；
- 数据库通过 Flyway V22 发布，状态为 `VERIFIED` 和 `APPROVED`；
- 主题色和背景 motif 只用于页面展示，不改变证券、财报或交易状态。

本批不处理无法完成身份、来源和资源闭环的资产。

本批真实验收结果：

```text
homepage passed       205 / 205
PUBLISHED_VERIFIED     47
IDENTITY_ONLY         158
```

## F16.7A-25 · 第二批品牌证据逐条审核与首页发布（2026-12-23）

本批按资产身份逐条核对可追溯的 Wikimedia Commons 品牌资源，完成 `AMZN`、`COST`、`CRM`、`ADBE`、`ORCL`、`XOM`、`MU`、`ASML`、`PFE`、`LMT`、`SNAP`、`GME` 和 `SOFI` 的首页品牌资料发布。

- [x] 保留 Token 的 `(chainId, contractAddress)` 身份和已审核证券名称；
- [x] 为每个已发布资产保存本地 SVG 资源和来源页面；
- [x] 为每个已发布资产保存主题色、背景 motif、`VERIFIED` 质量状态和 `APPROVED` 审核状态；
- [x] 通过 Flyway V23、V24、V25、V26 发布资料；
- [x] 通过 205 个资产首页契约验收和品牌证据验收；
- [ ] 继续处理剩余 `IDENTITY_ONLY` 资产；
- [ ] ETF、基金和身份不明确资产继续单独审核，不按普通公司自动发布。

本批真实验收结果：

```text
homepage passed                  205 / 205
PUBLISHED_VERIFIED                60
IDENTITY_ONLY                    145
```

来源页面提供的是资源证据，不等于取得发行方商标授权；主题色和背景 motif 是项目展示配置，不宣称为官方品牌规范。`IDENTITY_ONLY` 仍表示没有完整品牌证据闭环，不能用自动猜测填充。

## F16.7A-26 · 第三批品牌证据逐条审核与首页发布（2026-12-23）

本批完成 `MSTR`、`NOW`、`RKLB` 和 `RIVN` 的品牌资料发布。每项资料均绑定已审核证券身份、Wikimedia Commons 来源页面、本地 SVG、主题色和展示审核状态。

- [x] 通过 Flyway V27 发布资料；
- [x] 通过 205 个资产首页契约验收和品牌证据验收；
- [ ] 继续处理剩余 `IDENTITY_ONLY` 资产；
- [ ] ETF、基金和身份不明确资产继续保持明确空状态。

本批完成后真实结果：`homepage passed=205/205`、`PUBLISHED_VERIFIED=64`、`IDENTITY_ONLY=141`。

## F16.7A-27 · 第四批品牌证据逐条审核与首页发布（2026-12-23）

本批完成 `BABA`、`COHR` 和 `CRWD` 的品牌资料发布，并保留证券身份、来源证据和展示状态的独立语义。

- [x] 通过 Flyway V28 发布资料；
- [x] 通过首页契约验收和品牌证据验收；
- [ ] 继续处理剩余 `IDENTITY_ONLY` 资产。

本批完成后真实结果：`homepage passed=205/205`、`PUBLISHED_VERIFIED=67`、`IDENTITY_ONLY=138`。

## F16.7A-28 · 第五批品牌证据逐条审核与首页发布（2026-12-23）

本批完成 `BE`、`HPE` 和 `LRCX` 的品牌资料发布。

- [x] 通过 Flyway V29 发布资料；
- [x] 通过首页契约验收和品牌证据验收；
- [ ] 继续处理剩余 `IDENTITY_ONLY` 资产。

本批完成后真实结果：`homepage passed=205/205`、`PUBLISHED_VERIFIED=70`、`IDENTITY_ONLY=135`。

## F16.7A-29 · 第六批品牌证据逐条审核与首页发布（2026-12-23）

本批完成 `WDC`、`LULU`、`UNH` 和 `WDAY` 的品牌资料发布。

- [x] 通过 Flyway V30 发布资料；
- [x] 通过首页契约验收和品牌证据验收；
- [ ] 继续处理剩余 `IDENTITY_ONLY` 资产。

本批完成后真实结果：`homepage passed=205/205`、`PUBLISHED_VERIFIED=74`、`IDENTITY_ONLY=131`。

## F16.7A-30 · 第七批品牌证据逐条审核与首页发布（2026-12-23）

本批完成 `FICO`、`HII`、`HWM`、`LHX`、`VRT` 和 `VST` 的品牌资料发布。

- [x] 通过 Flyway V31 发布资料；
- [x] 通过首页契约验收和品牌证据验收；
- [ ] 继续处理剩余 `IDENTITY_ONLY` 资产。

本批完成后真实结果：`homepage passed=205/205`、`PUBLISHED_VERIFIED=80`、`IDENTITY_ONLY=125`。

## F16.7A-31 · 第八批品牌证据逐条审核与首页发布（2026-12-23）

本批完成 `TEM` 的品牌资料发布。

- [x] 通过 Flyway V32 发布资料；
- [x] 通过首页契约验收和品牌证据验收；
- [ ] 继续处理剩余 `IDENTITY_ONLY` 资产。

本批完成后真实结果：`homepage passed=205/205`、`PUBLISHED_VERIFIED=81`、`IDENTITY_ONLY=124`。

## F16.7A-32 · AMAT 品牌证据切片（2026-12-23）

本批只发布 `AMAT`，不触碰 `ANET` 或其他资产。AMAT 的 Token 地址由最新 `catalog_snapshot_entry` 按 ticker 解析，迁移没有硬编码合约地址。

- [x] 使用 Wikimedia Commons 文件 `Applied Materials Inc. Logo.svg` 的真实 SVG 内容；
- [x] 保存本地资源 `frontend/public/assets/brands/applied-materials.svg`；
- [x] 通过 Flyway V33 以 `NOT EXISTS` 幂等写入展示资料；
- [x] 发布 `VERIFIED`、`APPROVED`、来源 URL、本地 `logoSrc`、主题色和半导体设备 motif；
- [x] 通过 205 个资产首页契约验收和品牌证据验收；
- [ ] 继续处理剩余 `IDENTITY_ONLY` 资产。

真实验收结果：

```text
homepage passed                  205 / 205
PUBLISHED_VERIFIED                82
IDENTITY_ONLY                    123
```

Wikimedia Commons 元数据同时显示 `Public domain` 和 `trademarked`。本批只记录可追溯资源证据，不把公共领域标记解释成发行方商标授权或商业法律意见。

### 品牌发布验收补充：浏览器必须能展示已审核资料

AMAT 的首页 API 已返回品牌资料，但前端此前只接受四个固定背景标识，会丢弃整份首页响应。现在前端校验标识格式而不是维护公司名单。没有专属样式的背景沿用基础图案，Logo、公司资料和财报仍按后端响应展示。新增 AMAT 浏览器回归检查，验证本地 SVG 实际加载；这项修复不增加品牌审核数量。

## F16.7A-33 · JBL 与 TER 的品牌资料

V34 按链和合约地址绑定目录项，并核对已审核的发行人 CIK。JBL 采用 Jabil 字标，TER 采用 2014 版蓝色字标而非其 2014 年前的旧版。两者使用本地 SVG、浅色主题和通用背景；不宣称背景为官方素材。来源页面的固定修订保存在迁移中，不代表取得商标授权。

本地目录的 205 个首页接口均通过验收。品牌已审核数从 82 增至 84，仅身份已核验数从 123 降至 121。浏览器另核对 AMAT、JBL、TER 三个市场页，三张本地 Logo 均实际加载。其他页面未在本批逐一做视觉验收。

## F16.7A-34 · GLW 品牌资料与全目录浏览器验收

V35 核对 GLW 的主网合约和已审核 CIK，使用 Corning 2009 年年报中的字标，不断言它是现行官方标识。来源固定修订保存在迁移中，未更改证券、财报或交易资格。

| 本地验收维度 | 结果 | 不代表 |
| --- | --- | --- |
| 品牌资料 | 85 个已审核，120 个仍只有身份资料 | 发行方商标授权 |
| 实际显示的背景 | AAPL 使用专属图像；RBLX、TTWO 使用专属 CSS 图案；其余 202 个使用共享图案 | 公司名命名的 motif 就是专属背景 |
| Chrome 桌面页头 | 205/205 通过，其中 85 张 Logo 解码成功，120 个显示身份首字母 | 全页面人工视觉评审、移动端或跨浏览器验收 |

首轮浏览器检查发现 9 个已审核 Logo 因 SVG 的 `fill` 属性重复而无法显示。仅移除重复属性，未改变图形或颜色。按资产回看[浏览器验收快照](snapshots/2026-12-23-asset-browser-coverage.json)和[品牌证据缺口](snapshots/2026-12-23-brand-evidence-gaps.json)。前后端启动后，可在项目根目录运行 `STOCKDESK_URL=http://127.0.0.1:3000 node scripts/verify/asset-browser-coverage.cjs` 重建浏览器报告。

## F16.7A-35 · CTSH、KLAC、MRNA 品牌资料与 AMAT 晶圆背景

V36 以主网合约地址、目录 ticker 和已核验发行人 CIK 匹配三项资料，不覆盖既有审核。三份 SVG 各自保留 Commons 固定修订来源和原件摘要；记录来源不表示获得公司背书。这三页仍使用共享背景。AMAT 的晶圆图案由项目自绘，不计为新增品牌证据。

| 本地验收维度 | 结果 |
| --- | --- |
| 首页接口与品牌证据 | 205 个接口通过；88 个已发布品牌，117 个仅有身份资料 |
| 实际渲染背景 | 4 个专属（AAPL、RBLX、TTWO、AMAT），201 个共享 |
| 桌面 Chrome 页头 | 205/205 通过；包括三张新增 Logo 解码，不等于全页面人工设计审核 |
| AMAT 视觉抽查 | 390px 与 1280px；窄屏晶圆独占右上装饰区，不遮挡 Logo 或面包屑 |

逐资产记录见[品牌缺口](snapshots/2026-12-23-brand-evidence-gaps.json)和[浏览器验收](snapshots/2026-12-23-asset-browser-coverage.json)。

## F16.7A-36 · ANET、JNJ、KSS 品牌资料

V37 为 Arista Networks、Johnson & Johnson 和 Kohl’s 发布本地 Logo 与页面配色，未改变背景、证券映射或财报。迁移匹配主网合约、目录 ticker 和已审核的发行人 CIK，不覆盖已有展示记录。SVG 与 Commons 原件摘要一致；JNJ 的文字强调色比原字标更深，未修改 Logo。

本地 205 个首页接口及 205 个桌面 Chrome 页头均通过，已发布品牌从 88 增至 91，[仅身份资料的资产](snapshots/2026-12-23-brand-evidence-gaps.json)从 117 降至 114。专属背景仍为 4 个。另在 390px 宽度抽查三页，Logo 均能解码，与标题无重叠且标题未超出视口。这是页头检查，不是整页移动端验收。

## F16.7A-37 · 全目录场景、品牌复查与 SATS 身份冲突

本次以本地 205 个 Token 为分母，复查此前 114 个品牌缺口。V38–V40 为其中 36 个发布本地品牌图，累计 127 个。另有 77 个仅显示身份占位，1 个（SATS）隔离待核。全部 78 项的缺失原因与查过的来源见[未发布 Logo 复核清单](snapshots/2026-12-23-unpublished-logo-reviews.json)。这不是证明全网不存在可用素材。CBRS、CEG、DJT、FIX 的来源已定位，但本轮下载受限，不能把缺少核对的字节写入已审核批次。

| 可独立验收的内容 | 本地结果 |
| --- | --- |
| 公司或基金品牌资料 | 127/205 已发布。没有把基金管理人 Logo 算作基金自身 Logo |
| 页面专属背景或业务插图 | 4 个原有专属背景，200 个新增项目自绘插图实际显示。SATS 禁用发行人场景，故为 **204/205** 而非 205/205 |
| 真实接口与浏览器页头 | 首页 API 205/205；[桌面 1280px](snapshots/2026-12-23-asset-browser-coverage.json) 和[窄屏 390px](snapshots/2026-12-23-asset-browser-mobile-coverage.json) 各 205/205。检查已发布图片解码、插图未遮住身份栏；不是全页面人工美术评审 |

RHJ 官方目录本次返回 216 项。只对账本地范围：205 项的链、地址、uid、ticker 和 Token 图片 URL 均匹配。203 个图片地址 HEAD 响应为 PNG，ANT、TTEQ 返回 403。此结果是[发行方图片候选](snapshots/2026-12-23-rhj-logo-candidates.json)，没有将 RHJ 图标镜像、热链或计入已发布公司 Logo，也没有扩充目录。

SATS 合约的 RHJ 名称为 EchoStar，本地证券记录却是 Strive。首页返回 `issuerIdentityConflict=true`，停止展示发行人财务、公告、Logo 与插图。此次没有重写证券主数据，也没有改变交易资格。解除隔离前须确认底层证券身份，并复核已缓存的财务和公告归属。

复验时先运行 `scripts/verify/asset-browser-coverage.cjs`，用 `VIEWPORT_WIDTH` 分别指定 390 和 1280，保存每次的 JSON。再将报告路径传给 `node scripts/verify/editorial-scenes.cjs`，核对实际渲染结果与后端地址表。

## F16.7A-38 · CBRS、CEG、DJT、FIX 品牌资料

V41 补齐四个上一批因下载限流而暂缓的公司 Logo。每个本地 SVG 都与 Wikimedia Commons 固定修订的 SHA-1 一致，迁移仍以主网链、完整合约地址、ticker 和已核验 CIK 联合匹配，并保持幂等写入。Commons 的公共领域字段只作为可追溯文件证据，不代表公司商标许可。

| 验收项 | 结果 |
| --- | --- |
| 首页接口 | 205/205 通过 |
| 已发布品牌资料 | 131/205，新增 4 个 |
| 身份占位 | 73 个，另有 1 个发行人冲突被隔离 |
| 桌面页头 | 205/205 通过 |
| 窄屏页头 | 205/205 通过 |
| 页面背景 | 200 个项目自绘场景、4 个原有专属背景。SATS 因发行人冲突不渲染场景 |

本批没有新增背景，因为 201 个已登记场景已经覆盖正常资产。Logo 与背景继续分开验收。逐资产报告见 [2026-12-24 品牌证据](/Users/cadeyu/dev/StockTokenDesk/docs/project/snapshots/2026-12-24-asset-brand-evidence.json) 和 [浏览器验收](/Users/cadeyu/dev/StockTokenDesk/docs/project/snapshots/2026-12-24-asset-browser-coverage.json)。

## F16.7A-39 · Simple Icons 第六批品牌资料与背景覆盖核验（2026-12-24）

本批发布 19 个已完成公司身份、Logo 名称、来源 URL、本地 SVG 和展示审核闭环的资产：`AMD`、`AVGO`、`BB`、`NET`、`DELL`、`F`、`GOOGL`、`INTC`、`INTU`、`MDB`、`PLTR`、`RDDT`、`SHOP`、`SPCX`、`TSLA`、`UPS`、`V`、`ZM`、`NVDA`。资料由 Simple Icons `16.41.0` 生成的本地 SVG 提供，迁移记录 `SIMPLE_ICONS_CC0`、来源 URL、发行人 CIK、审核状态和本地资源路径。

`CC0` 仅说明图形文件的来源许可记录，不等于取得发行方商标授权。品牌资料仍只影响首页展示质量，不改变证券身份、财报适用性、池发现或交易资格。没有达到同等证据闭环的资产继续保持 `IDENTITY_ONLY`，不使用 ticker 猜测或 RHJ Token 图片替代发行人 Logo。

| 验收项 | 结果 |
| --- | --- |
| 首页 HTTP 接口 | 205/205 通过 |
| 已发布品牌资料 | 131/205，V42 迁移已执行 |
| 身份占位 | 73 个 |
| 发行人身份冲突 | 1 个，SATS 继续隔离 |
| 自绘背景插图 | 200 个实际渲染，201 个场景登记 |
| 背景覆盖 | 正常资产 200/200；SATS 因身份冲突不渲染 |
| SVG 安全检查 | 19 个资源通过，无脚本、外部 HTTP、`foreignObject` 或实体声明 |

本批没有新增背景。背景系统已经覆盖全部可正常展示的资产；SATS 的空背景是身份冲突的保护行为，不是缺失资料。下一批只继续处理能够取得独立来源和身份证据的 Logo，不为达到数量而发布未经证明的素材。

## F16.7A-40 · ZETA 品牌资料与 CC BY-SA 来源闭环（2026-12-24）

本批发布 `ZETA` 的 Zeta Global 品牌资料。Logo 来自 Wikimedia Commons 的 `Zeta_logoPrimary.svg`，来源页面明确记录 `CC BY-SA 4.0`，项目保存本地 SVG、来源 URL、发行人 CIK `0001851003`、审核人和许可来源名称 `WIKIMEDIA_COMMONS_CC_BY_SA_4_0`。页面仍保留 Zeta Global Holdings Corp. 的证券身份，不把品牌资源当作证券或财报事实。

本批将“可追溯的自由许可素材”与“公共领域素材”分开记录。CC BY-SA 只允许在满足署名和相同方式共享条件下使用，不能解释为发行方商标授权。没有明确许可、发行人身份或本地资源的其他资产继续保持 `IDENTITY_ONLY`。

| 验收项 | 结果 |
| --- | --- |
| 首页 HTTP 接口 | 205/205 通过 |
| 已发布品牌资料 | 132/205 |
| 身份占位 | 72 个 |
| 发行人身份冲突 | 1 个，SATS 继续隔离 |
| 桌面 Chrome 页头 | 205/205 通过 |
| 窄屏 Chrome 页头 | 205/205 通过 |
| 自绘背景插图 | 200 个实际渲染，201 个场景登记 |

本批没有新增背景。所有没有身份冲突的资产仍有可渲染的自绘场景；SATS 保持空背景是身份保护状态，不作为背景缺口处理。逐资产报告已更新到 2026-12-24 快照。

## F16.7A-41 · ZS 品牌资料与 PNG 资源验收（2026-12-24）

本批发布 `ZS` 的 Zscaler 品牌资料。来源使用 Wikimedia Commons 的公共领域 PNG，迁移记录来源 URL、原始资源 SHA-256、已审核发行人 CIK `0001713683` 和本地 `logoSrc`。本批保留 PNG 原始形态，不将栅格 Logo 强行转换成 SVG。

| 验收项 | 结果 |
| --- | --- |
| 首页 HTTP 接口 | 205/205 通过 |
| 已发布品牌资料 | 133/205 |
| 身份占位 | 71 个 |
| 发行人身份冲突 | 1 个，SATS 继续隔离 |
| 桌面 Chrome 页头 | 205/205 通过 |
| 窄屏 Chrome 页头 | 205/205 通过 |
| 自绘背景插图 | 200 个实际渲染，201 个场景登记 |

本批没有新增背景。Zscaler 页面使用现有自绘业务场景，Logo 与背景仍然独立验收。

## F16.7A-42 · 剩余品牌证据闭环审计（2026-12-24）

本批没有把剩余候选强行转换成 Logo，而是重新生成当前缺口快照。快照以真实首页接口的 `IDENTITY_ONLY` 结果为分母，保留每个资产已经检查过的来源和不发布原因，避免旧批次报告继续把已经发布的资产算作缺口。

| 结果 | 数量 |
| --- | ---: |
| 总资产 | 205 |
| 已发布品牌资料 | 133 |
| 仍为 `IDENTITY_ONLY` | 71 |
| `UNAVAILABLE` 身份冲突 | 1 |
| 正常资产自绘背景 | 200/200 |

剩余 71 个资产的主要缺口已经明确记录：基金没有基金自身 Logo 证据、候选资源属于非自由使用来源、同名公司或子品牌无法证明身份、上传者没有足够授权证据，或者没有找到可追溯的发行人资源。检查来源只是审计证据，不是项目取得许可的证明。

本批结论是“证据闭环尚未完成”，不是“全网不存在 Logo”。在获得可验证的发行人身份、资源来源和展示许可之前，页面继续显示身份级标识，不伪造 Logo。背景系统不再重复扩展，因为所有没有身份冲突的资产已经拥有项目自绘场景。

当前缺口明细见 [2026-12-24 未发布 Logo 复核清单](snapshots/2026-12-24-unpublished-logo-reviews.json)。

## F16.7A-43 · Clover Health 品牌证据发布（2026-12-24）

本 feature 发布 `CLOV` 的受控品牌资料。Logo 使用 Wikimedia Commons 的 `Clover_Logo_Green_RGB.jpg`，来源记录为 `WIKIMEDIA_COMMONS_CC_BY_SA_4_0`，并保留来源页面、CC BY-SA 4.0 说明、本地 JPEG 资源和审核事件。证券身份通过已核验的 SEC CIK `0001801170` 绑定；Logo 证据不改变证券身份、财报和交易资格状态。

本批验收结果：

```text
PUBLISHED_VERIFIED  134
IDENTITY_ONLY        70
UNAVAILABLE           1
homepage             205 / 205
browser 1280px       205 / 205
browser 390px        205 / 205
```

Logo 来源仍不表示取得 Clover Health 的商标授权。没有新增可追溯来源的资产继续保持 `IDENTITY_ONLY`，不使用猜测 Logo、RHJ Token 图像或基金管理人 Logo 代替资产自身 Logo。

## F16.7A-44 · MVP 品牌资料范围收缩（2026-12-24）

本次将资产首页的品牌资料目标收缩为 MVP 可交付范围。205 个资产必须具备正确身份、可渲染首页和明确展示状态，但不再把“205 个资产全部拥有真实 Logo”作为 MVP 阻塞条件。

MVP 只保留两条展示路径：

```text
有可靠 Logo 来源  -> 使用已审核 Logo 和来源 URL
没有可靠 Logo     -> 使用 ticker 首字母、自绘背景和真实资产资料
```

本次不新增品牌证据包、许可状态机、复杂审核队列或多级发布状态。`IDENTITY_ONLY` 是合法的首页状态，不阻塞搜索、市场详情、池发现、报价和交易功能。ETF 没有基金自身 Logo 时，显示 ticker、基金名称和 sponsor 文本，不使用 sponsor Logo 冒充基金 Logo。

当前工程验收已经满足 MVP 的页面覆盖目标：

```text
首页接口       205 / 205
桌面浏览器     205 / 205
窄屏浏览器     205 / 205
正常资产背景   200 / 200
```

后续只在获得明确来源时，以单条幂等 Flyway seed 补充 Logo。品牌素材不再作为 MVP 的主阻塞项。

## F16.7A-45 · 资产视觉标识批量补全（2026-12-24）

本批为剩余 70 个 `IDENTITY_ONLY` 资产生成 ticker mark SVG，并通过 `V46__generated_asset_marks.sql` 和 `V47__generated_asset_marks.sql` 写入对应的 `logo_src`、主题色和 `GENERATED_MARK` motif。生成标识是 StockTokenDesk 的内部视觉标识，不是发行方官方 Logo。数据库仍保留 `quality_status = FALLBACK` 和空 `source_url`，因此品牌证据报告不会把它们错误统计为外部品牌资料已验证。

生成器：

```sh
node scripts/brand/generate-missing-asset-marks.cjs
```

本批结果：

```text
生成 ticker mark     70 / 70
XML 资源检查         70 / 70
Flyway migration     V46 + V47
后端测试             通过
前端 typecheck       通过
前端 production build 通过
```

正常资产的 200 个自绘背景场景继续复用。每个生成 mark 使用独立的稳定主题色，市场页不再因为缺少外部 Logo 而显示空白品牌区域。后续取得可验证的官方或开放来源时，只替换单个资产的 Logo 和来源字段，不改变生成器或其他资产。

## F16.7A-46 · MVP 品牌展示规则简化（2026-12-24）

根据 MVP 范围调整，资产首页不再要求 205 个资产全部使用官方或开放来源 Logo，也不再要求在首页改造完成前取得发行方品牌展示授权。

当前采用最小展示规则：

```text
有可用 Logo       -> 使用该 Logo 展示
没有可用 Logo     -> 使用内部 ticker mark
所有正常资产     -> 使用稳定主题和自绘背景
身份冲突资产     -> 保持 UNAVAILABLE，不强行补品牌资源
```

外部 Logo 如果有来源，继续记录来源 URL 和来源名称；没有来源时也可以作为 MVP 展示资源使用，但页面不得将其标记为“官方 Logo”或“已取得发行方授权”。内部 ticker mark 同样只表示 StockTokenDesk 的视觉资源，不代表发行方品牌。

本次调整后，资产首页的完成标准是工程和体验标准，而不是品牌授权覆盖率：

```text
首页接口                 205 / 205
桌面浏览器               205 / 205
窄屏浏览器               205 / 205
正常资产可渲染品牌区域   204 / 204
身份冲突资产明确隔离     SATS
```

后续可以按产品需要替换或优化视觉资源，但不再追踪官方品牌资料覆盖率或品牌授权覆盖率。


## F16.7A-47 · 移除官方品牌资料与授权目标（2026-12-24）

项目决定不再追踪以下两个目标：

```text
205 个资产全部使用官方或开放来源 Logo
205 个资产全部取得发行方品牌展示授权
```

它们不再属于资产首页 MVP 的未完成项、发布阻塞项或后续必做 feature。资产首页只保证稳定、清晰和不误导的视觉展示：有可用 Logo 时可以使用，没有可用 Logo 时使用内部 ticker mark 和自绘背景。

历史 feature 记录中出现的“官方 Logo 全量覆盖”“品牌授权确认”仅保留为当时的决策背景，不代表当前项目仍需完成这些事项。当前资产首页剩余工作应回到真实业务数据、池发现、报价、交易和用户体验，不再继续扩展品牌授权流程。

## F16.7A-48 · 70 个内部 ticker mark 的网页 Logo 复核（2026-12-24）

此前将 70 个资产全部归为“没有外部 Logo”是不准确的。新的批量复核脚本访问公司或基金网站，下载 Logo、wordmark、favicon 或网页候选资源，并保存候选 URL、资源哈希和结果快照。

复核结果：

```text
候选资源已找到       56
需要人工视觉复核     13
当前没有候选资源      1
```

`AAOI` 已找到 Applied Optoelectronics 网站上的 Logo 资源。其余候选中也有多个公司官网的 Logo 或 wordmark。需要人工视觉复核的记录包括：社交分享图、基金 sponsor Logo、子品牌 Logo、网页 HTML 被误识别成图片，以及与资产身份不匹配的候选资源。`P` 和 `WYFI` 当前不能直接发布，分别出现了与资产身份不一致的 Pentair 和 Supermicro 资源。

本批先完成“网页上是否存在可下载候选”的事实复核，没有直接覆盖生产中的 70 个内部 mark，避免把社交图片、基金管理人 Logo 或错误同名品牌发布到页面。报告见 [2026-12-24 Logo 网页复核](snapshots/2026-12-24-logo-web-review.json)，脚本见 `scripts/brand/review-missing-asset-logos.cjs`。

## F16.7A-49 · 网页 Logo 候选批量发布（2026-12-24）

> 历史中间状态：本节的 56/13/1 结果已由 F16.7A-50 的最终批量复核覆盖。


按照 MVP 的简化规则，本批将网页复核中 56 个没有明显身份冲突的 Logo 候选下载到本地前端资源目录，并通过 Flyway V48 更新 `asset_presentation.logo_src`、`motif`、来源 URL 和审核事件。

```text
已发布网页 Logo 候选       56
保留内部 ticker mark        13
仍无候选                     1
```

资源目录为 `frontend/public/assets/brands/web-review/`，迁移为 `backend/src/main/resources/db/migration/V48__publish_web_logo_candidates.sql`。13 个候选被明确排除，原因包括社交分享图、基金 sponsor 标识、子品牌、错误同名公司和无法确认的资产身份。它们继续使用内部 ticker mark，不把可疑图片直接写入生产展示。

后端 Flyway 已验证 48 个迁移，`mvn -q -f backend/pom.xml test` 通过。网页 Logo 来源只表示 StockTokenDesk 记录了一个可用展示资源，不表示发行方授权或官方品牌声明。

## F16.7A-50 · 剩余 70 个网页 Logo 候选全部补齐（2026-12-24）

按照 MVP 的极简规则，重新复核此前保留的 13 个候选，并为它们选择可下载且与资产身份匹配的网页资源：

- `AUR`、`GLXY`、`P`、`QUBT` 使用对应公司域名的 Google favicon 资源；
- `AXTI`、`CCL`、`CLSK`、`WYFI` 使用公司网站上的独立 Logo 或 favicon 资源；
- `BND`、`QQQ`、`SPMO`、`USO`、`VTI` 使用基金管理人或 sponsor 的视觉资源，并在产品语义上继续按基金展示，不把 sponsor Logo 解释成基金法律身份；
- `VICR` 使用 Vicor 的可下载网页搜索图片候选。

本批重新生成审计报告和 V48 迁移，保持 `(chainId, contractAddress)` 绑定，未发现 `undefined` 地址，也未把 HTML 响应写入图片资源。

真实结果：

```text
网页 Logo 候选已找到       70 / 70
需要人工复核               0
没有候选                   0
V48 UPDATE 语句            70
```

当前 70 个资产页面都可以使用本地网页 Logo 候选。该结果只表示 MVP 已记录并下载可用展示资源，不表示发行方授权、官方 Logo 认证或证券身份变更。仍保持项目既定规则：如果未来发现某资源明显不匹配，只替换对应资源和迁移，不引入复杂品牌许可流程。

## F16.7A-51 · 移除手绘 ticker mark 运行时路径（2026-12-24）

在 F16.7A-50 完成 70 个网页 Logo 候选补齐后，继续清理旧的内部手绘 Logo 运行时路径：

- 删除 `frontend/public/assets/brands/generated/` 下的 70 个生成 SVG；
- 删除 `scripts/brand/generate-missing-asset-marks.cjs` 和旧的生成资源校验器；
- 移除后端对 `STOCKTOKENDESK_GENERATED_MARK` 和 `GENERATED_MARK` 的特殊分支；
- 保留 V46/V47 作为历史 Flyway 迁移，不重写已发布历史；
- 新增 `scripts/verify/web-logo-candidates.cjs`，验证审计报告、70 个本地文件和 V48 路径一致。

当前运行时代码不再主动引用手绘 ticker mark。若没有可用 presentation，后端只返回通用 fallback，不伪造公司 Logo；已覆盖的 70 个资产统一读取 V48 发布的网页 Logo。

## F16.7A-52 · SEC 公司资料和近期申报（2026-12-24）

首页通过 `secCompany` 读取 V49 的 `sec_company_snapshot`，不再把历史事件样本当作最新申报。`/events` 保留原有历史用途。证券审核、公司名称、品牌和 Company Facts 财务指标不被本任务覆盖。先迁移，再发布后端和前端。回滚应用时可保留新表。

本地 205 个首页接口中，188 个提供交易所、SIC 和报告，15 个使用基金身份。SPY 有交易所但没有 SIC 或所选表单。SATS 的证券映射与 RHJ 冲突，首页不返回该发行人的快照。入库的 190 个 CIK 与 ticker 组合不等同于可展示数。此次没有可展示的官网字段。抽查 AEHR 的 10-Q 和 8-K；上述统计为接口覆盖，非全量浏览器验收。

沿用 `CATALOG_DB_URL`、`CATALOG_DB_USER`、`CATALOG_DB_PASSWORD`，设置含有效联系方式的 `SEC_USER_AGENT`。首次同步与手动刷新使用相同命令：

```sh
mvn -q -f backend/pom.xml compile exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli -Dexec.args=migrate
mvn -q -f backend/pom.xml exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogCli -Dexec.args=company-profile-sec-sync
```

默认读取 SEC `company_tickers_exchange.json`。本次直连目录返回 403，使用已下载的同日 SEC 文件，`SEC_EXCHANGE_FILE` 指向本地 JSON 绝对路径。文件模式不自动更新目录，Submissions 仍在线读取。未配置定时任务时仅手动更新。仅在一个实例设置 `SEC_COMPANY_REFRESH_ENABLED=true` 和 `SEC_USER_AGENT` 可启用每日 UTC 03:00 全量刷新；`SEC_COMPANY_REFRESH_CRON` 可调整。刷新任务不运行 `financial-sync`，财务指标仍独立刷新。

## F16.7A-53 · 资产主题下的市场工作台可读性修正（2026-12-24）

在 791px 浏览器验收中发现，部分浅色资产主题会把交易和池活动模块放在浅色背景上，而模块内部沿用深色主题的浅绿色文字与深色控件，导致 `Compare pool quotes`、`Pool activity tape` 和池选择状态难以阅读。

本次修正不改变资产品牌主题，只把交互性最强的 `ON-CHAIN MARKET` 区域提升为统一的深色工作台：交易表单、报价结果、池发现、活动时间带和池选择控件共享高对比度背景；资产首页上方的公司资料和财报区域继续使用各自资产主题。对 205 个资产页以 791px 视口逐页检查后，没有发现除已选中筛选按钮深色文字之外的低对比度市场内容；该按钮文字与薄荷色按钮背景是有意的状态配色。

验证：

```sh
cd frontend
npm run typecheck
node .audit/check-market-contrast.cjs
```

审计结果：205 个资产均渲染市场工作台；除 `24h`、`All` 两个选中筛选按钮的预期深色文字外，没有发现市场模块低于普通正文对比度阈值的文本。

## F16.7A-54 · 市场工作台与资产品牌主题统一（2026-12-24）

F16.7A-53 将市场区域固定为深色工作台，虽然提升了浅色背景下的可读性，却造成交易区与资产首页品牌主题割裂。本次改为让 `ON-CHAIN MARKET`、报价表单、Pool Tape、池列表和筛选按钮统一继承当前资产的 `primary/accent/background/panel/border/text/muted` 变量，只增加与当前主题混合的面板层，不再切换到固定黑色配色。

验证：

```sh
cd frontend
npm run typecheck
npm run test:e2e -- catalog.spec.ts --workers=2
cd ..
node .audit/check-market-contrast.cjs
```

结果：前端类型检查通过，10 个目录与资产首页 Playwright 用例通过，205 个资产的市场工作台均通过对比度检查。交易按钮和选中筛选状态也改为资产主题混合色，不再继承全局固定深色按钮。

## F16.7A-55 · 池活动窗口新鲜度语义修正（2026-12-24）

用户验收发现，页面把 `2026-12-20T02:00Z` 至 `2026-12-21T02:00Z` 的固定证据快照直接称为活动窗口，容易被理解为当前滚动 24 小时。实际窗口终点由已核验链上活动快照决定，而不是浏览器当前时间；当前快照已落后当前链头。

本次不伪造实时数据：页面改为显示 `Indexed window`、`Latest indexed bucket ends`，并在快照超过两小时未更新时明确提示“不是当前 rolling 24h window”。刷新按钮改为 `Reload snapshot`，避免让用户误以为会直接重新扫描链上日志。后续接入能够完成全量日志回填的生产 RPC 后，更新快照生成流程，窗口才可以恢复为真正当前的滚动 24 小时。

验证：

```sh
cd frontend
npm run typecheck
npm run test:e2e -- catalog.spec.ts --workers=2
```

10 个目录与资产首页用例通过。当前内置快照的真实窗口仍为 `2026-12-20T02:00:00Z` 至 `2026-12-21T02:00:00Z`，未将它错误标记为最新数据。

## F17 · 实时池数据架构收敛（2026-12-24）

重新审查实时池数据设计后，删除 MVP 不需要的自建基础设施：原始 Swap 事件表、小时聚合表、checkpoint、重组恢复 Worker、Kafka、Flink、ClickHouse 和预先创建的多供应商抽象。

当前目标架构只保留三个边界：

```text
当前池状态       RPC
历史成交与图表   Goldsky Subgraph
RHJ 过滤与新鲜度 StockTokenDesk API
```

MySQL 继续保存 RHJ 目录、证券映射、公司资料和审核结果，不在 MVP 阶段复制全部链上 Swap。项目已选定 Goldsky Subgraph 作为历史成交和图表来源；只有在 Goldsky 无法覆盖 Robinhood Chain，或其覆盖和延迟无法满足页面需求时，才重新设计一个只覆盖 RHJ/USDG、V3/V4 Swap 的最小索引器。

架构图和流程图已补齐：

- 总体架构图：前端只访问 StockTokenDesk API，API 分别读取 RPC、待核验的 Goldsky Subgraph 和 MySQL。
- 当前池状态流程图：RPC 读取 V3/V4 当前状态，适配器完成单位转换并返回观察区块。
- 历史活动流程图：Goldsky Subgraph 返回成交、聚合、最后索引区块和时间，API 再做 RHJ、USDG、协议和新鲜度校验。
- 市场页合并流程图：当前状态、历史活动和资产资料并行加载，页面按数据块分别展示 `AVAILABLE`、`STALE`、`UNAVAILABLE` 或明确空结果。

图中的 Goldsky Subgraph 仍是待核验依赖，不代表已经完成真实 endpoint 接入。完整设计见 [实时池数据架构](../architecture/realtime-pool-data-architecture.md)。

## F17.1 · Goldsky Subgraph 客户端边界（进行中，2026-12-28）

已完成第一小步：后端新增 Goldsky GraphQL HTTP Service Client 和明确的数据形状，但暂未接入现有 `PoolActivityService`。这一阶段不猜测 Uniswap V3/V4 的 Goldsky schema，GraphQL 查询文本由配置/构造函数传入，外部响应在边界校验后转换为应用数据。

已新增：

```text
PoolActivityQuery
GoldskyPoolActivityResult
GoldskyPoolActivityHttpClient
GoldskyPoolActivityClient
```

已覆盖：

- GraphQL `errors` 响应；
- 缺失或错误的 `data.poolActivity`；
- `lastIndexedBlock` 和 `lastIndexedAt`；
- `coverage`、`volumeRaw` 和 `swapCount`；
- `9007199254740993` 原始数量不丢精度；
- HTTP 429 等供应商错误。

验证：

```sh
mvn -q -f backend/pom.xml -Dtest=GoldskyPoolActivityClientTest test
```

本次继续完成配置边界：新增 `GoldskyActivityConfiguration`。Goldsky 只有在 `GOLDSKY_POOL_ACTIVITY_ENABLED=true` 且同时提供 endpoint 与 GraphQL 查询时才会创建客户端；API key 仅作为 `Authorization: Bearer` 请求头使用，不写入日志或响应。配置不完整时应用不会创建 Goldsky 客户端，现有快照路径保持不变。

仍未完成真实接入：真实 Goldsky endpoint、访问权限、Robinhood Chain `4663` 覆盖、V3/V4 schema、真实响应 fixture 和延迟核验。下一步仍然是拿到真实 schema 后，先补 fixture 和边界测试，再把 `PoolActivityService` 从固定快照切换到 Goldsky 数据，并为页面增加 `source`、`lastIndexedAt` 和 `STALE` 状态。

## F17.2 · 池活动状态契约（进行中，2026-12-28）

继续实时数据改造时，先把静态证据的事实边界接入 API 和页面。`pool-activity` 响应现在增加：

```text
source         数据来源，例如 STATIC_SNAPSHOT
lastIndexedAt  该活动窗口的最后索引时间
status         AVAILABLE、STALE 或 EMPTY
```

后端根据固定时钟边界计算状态，默认超过两小时的活动窗口标记为 `STALE`。前端不再自行使用浏览器时间猜测是否过期，而是展示 API 返回的来源、最后索引时间和状态。`STALE` 仍然可以查看历史数据，但页面明确说明它不是当前滚动 24 小时窗口。没有成交记录的资产返回 `EMPTY`，不把它伪装成零成交的完整实时窗口。

验证：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolActivitySnapshotTest,GoldskyPoolActivityClientTest test
cd frontend && npm run typecheck
```

Goldsky 真实数据仍未切换进 `PoolActivityService`。必须先拿到真实 endpoint、V3/V4 schema 和响应 fixture，再实现 Goldsky 结果到该状态契约的适配。

## F17.3 · Goldsky schema 探针（进行中，2026-12-28）

由于真实 Goldsky endpoint 和项目凭据尚未配置，本轮先实现一个可重复运行的 schema 探针，而不是猜测 Uniswap V3/V4 的 GraphQL 实体名。

新增：

```text
GoldskySchemaProbeHttpClient
GoldskySchemaProbeResult
GoldskySchemaProbe
GoldskySchemaProbeCli
```

探针执行两步：

1. 读取 GraphQL introspection，列出 query root fields 和所有已声明类型及字段；
2. 只有 schema 暴露 `_meta` 时，才读取最后索引区块、区块时间、区块哈希和 deployment。

它不会假设 `Swap`、`swaps`、V3 或 V4 字段存在。缺少 `_meta` 会在结果中记录为 `metaError`，不会把 endpoint 判定为可用的活动数据源。没有 `GOLDSKY_SUBGRAPH_URL` 时，CLI 会直接失败，不会输出伪造结果。

运行方式：

```sh
GOLDSKY_SUBGRAPH_URL=https://... \\
GOLDSKY_SUBGRAPH_API_KEY=... \\
mvn -q -f backend/pom.xml \\
  -Dexec.mainClass=dev.stocktokendesk.market.activity.GoldskySchemaProbeCli \\
  exec:java
```

验证：

```sh
mvn -q -f backend/pom.xml -Dtest=GoldskySchemaProbeTest,GoldskyPoolActivityClientTest,PoolActivitySnapshotTest test
mvn -q -f backend/pom.xml -DskipTests compile
```

真实 endpoint 返回的 schema 仍需要人工核对，下一步再根据探针结果编写真实 GraphQL fixture 和 Goldsky 到 `PoolActivityWindow` 的适配，不提前修改生产活动读取路径。

## F17.3-1 · Goldsky 探针真实 endpoint 验证记录（2026-12-28）

本机没有 `GOLDSKY_SUBGRAPH_URL` 或 `GOLDSKY_SUBGRAPH_API_KEY`。因此没有 Robinhood Chain 的真实项目 endpoint 可以直接核验。

我使用 Goldsky 文档示例中的公开 Uniswap endpoint 做了真实 HTTP 检查。该 URL 当前返回 HTTP `404`，响应表示示例 subgraph 已不存在。这个结果说明：文档中的示例 URL 不能作为 StockTokenDesk 的生产配置，也不能据此判断 Goldsky 数据可用。

当前结论：

```text
Goldsky 网络支持          不等于项目已有 subgraph
公开示例 URL              不等于当前可访问 endpoint
schema probe              已完成
Robinhood Chain schema    仍待真实项目 endpoint
```

探针 CLI 已增强为安全诊断，只记录 provider reason 和 HTTP status，不打印完整 endpoint、Authorization 或响应正文。

## F17.4 · Goldsky 结果适配与可选历史数据接入（2026-12-28）

本步完成了 Goldsky 结果到站内 `PoolActivitySnapshot.Window` 的适配，但没有猜测任何 V3/V4 GraphQL 实体名。

新增 `GoldskyPoolActivityAdapter`，在外部结果进入业务层前校验：

- 查询窗口与小时桶数量一致；
- 池地址属于已核验的 RHJ/USDG 池目录；
- 同一池不重复；
- 原始数量保持十进制字符串；
- `swapCount`、`volumeRaw` 和覆盖数组长度一致；
- 由供应商 `lastIndexedAt` 计算 `AVAILABLE`、`STALE` 或 `EMPTY`。

`PoolActivityService` 现在支持可选的 Goldsky client：

- 默认未启用 Goldsky 时，继续读取已校验的静态快照；
- 启用并配置 Goldsky 后，按当前完整小时窗口请求 `24h` 或 `7d` 活动；
- Goldsky 请求失败或结果不符合契约时返回 `POOL_ACTIVITY_UNAVAILABLE`，不降级成静态成功；
- API 仍只返回站内活动模型，不泄漏 GraphQL 响应结构。

前端池活动面板在收到 `source=GOLDSKY` 后，每 30 秒自动刷新，并显示这是索引源数据；静态快照仍不会被轮询或伪装成实时数据。

验证：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -f backend/pom.xml -Dtest=GoldskyPoolActivityAdapterTest,GoldskyPoolActivityClientTest,PoolActivitySnapshotTest test
cd frontend && npm run typecheck
```

仍未完成真实数据切换的前置条件：真实 Robinhood Chain Goldsky endpoint、访问凭据、V3/V4 schema 和真实响应 fixture。拿到这些证据后，下一步才是编写真实 GraphQL query fixture，并对生产页面做端到端验收。

补充验收结果：前端 `npm run typecheck` 和 `npm run test:e2e` 已通过，后端实时数据定向测试已通过。全量 Maven 测试仍有 12 个既有数据库集成测试因测试代码直接使用无密码 root 连接而失败；这与 F17.4 代码路径无关，未将其伪装为全量通过。


## F17.5 · 对齐标准 Goldsky Subgraph 响应形状（2026-12-28）

复核 F17.4 后发现，之前的 client 假设供应商返回自定义 `data.poolActivity` 聚合根字段。这不是普通 Goldsky Subgraph 生成的标准实体查询形状，不能作为真实部署契约。

本步已修正为：

- Goldsky client 读取标准 `data.swaps` 实体列表；
- 从标准 `data._meta.block.number` 和 `data._meta.block.timestamp` 获取索引锚点；
- 每条 Swap 记录包含 `id`、`poolId`、`protocol`、`timestamp`、`blockNumber` 和 `settlementAmountRaw`；
- API 适配器按小时桶聚合 USDG 原始数量和 Swap 数量；
- 根据 `_meta` 时间计算完整覆盖和缺口；
- 重复 Swap、未知池、非法协议、越界时间和未覆盖桶都会被拒绝；
- 原始金额使用 `BigInteger` 聚合，继续保留超过 JavaScript 安全整数的精度。

这一步删除了对不存在的自定义 `poolActivity` 根字段的依赖。真实 subgraph 仍需提供与该契约一致的 V3/V4 Swap 实体字段，真实 endpoint 配置后再做 fixture 和生产查询验收。

验证：

```sh
mvn -q -f backend/pom.xml -Dtest=GoldskyPoolActivityAdapterTest,GoldskyPoolActivityClientTest,PoolActivitySnapshotTest test
mvn -q -f backend/pom.xml -DskipTests compile
```

## F17.6 · Goldsky 池活动 Subgraph 工程骨架（已完成，2026-12-28）

本步新增 `infra/goldsky/pool-activity-subgraph/`，提供 Goldsky Subgraph 的最小可编译工程：

- V3 Factory 监听 `PoolCreated`，只为包含 USDG 的池创建 Pool template；
- V3 Pool template 监听 `Swap`；
- V4 PoolManager 监听 `Initialize` 和 `Swap`，只保存包含 USDG 的池；
- 统一写入 `Pool` 与 `Swap` 实体，使用 `settlementAmountRaw` 表示 USDG 最小单位绝对成交量；
- `query.graphql` 使用标准 `swaps` 与 `_meta.block` 查询形状；
- `README.md` 和架构文档记录部署前置条件、生产开关和当前限制。

验证已通过：

```sh
cd infra/goldsky/pool-activity-subgraph
npm ci
npm run codegen
npm run build
```

本步只证明 Subgraph manifest、ABI 和映射能够编译，不证明已经连接真实 Goldsky deployment。由于尚未配置真实 endpoint、凭据、schema 和响应 fixture，`GOLDSKY_POOL_ACTIVITY_ENABLED` 继续保持关闭；生产切换仍需先完成 F17.7 的真实 deployment 验证。


## F17.7 · Goldsky 历史 Swap 分页与截断保护（已完成，2026-12-28）

复核 Subgraph 查询后发现，固定 `first: 1000` 会在高交易量窗口静默截断结果，页面可能把不完整数据误当成完整覆盖。本步改为：

- Goldsky 查询声明 `$first` 和 `$skip`；
- 客户端按每页 1000 条继续读取，直到返回不足一页；
- 最多读取 100 页，超过上限直接返回不可用，不伪造完整结果；
- Subgraph 查询按唯一实体 `id` 排序，避免同一时间戳的 Swap 在分页边界不稳定；
- 新增满页分页测试和缺少分页变量的配置校验。

代码和本地验证已完成：

```sh
mvn -q -f backend/pom.xml -Dtest=GoldskyPoolActivityAdapterTest,GoldskyPoolActivityClientTest,GoldskySchemaProbeTest,PoolActivitySnapshotTest test
mvn -q -f backend/pom.xml -DskipTests compile
cd frontend && npm run typecheck && npm run test:e2e
cd infra/goldsky/pool-activity-subgraph && npm run codegen && npm run build
```

真实 Goldsky deployment 仍需确认 `skip`、`first` 和 `orderBy: id` 的实际支持情况。


## F17.8 · 修正 Goldsky Robinhood Chain 网络标识（已完成，2026-12-28）

查阅 Goldsky 官方支持网络文档后确认，Robinhood Chain 主网的 Subgraph network 名称是 `robinhood-mainnet`。此前 Subgraph manifest 使用 `robinhood`，部署时会造成网络标识不匹配。

本步已：

- 将 V3 Factory、V4 PoolManager 和 V3 Pool template 的 manifest 网络名统一改为 `robinhood-mainnet`；
- 在 Subgraph README 和架构文档中区分链 ID `4663`、Subgraph network `robinhood-mainnet` 与 Turbo slug `robinhood_mainnet`；
- 保持真实 deployment endpoint、登录凭据和 schema probe 作为生产切换前置条件。

验证：

```sh
cd infra/goldsky/pool-activity-subgraph
npm run codegen
npm run build
```


## F17.9 · Goldsky CLI 本地部署工具链（已完成，2026-12-28）

已按官方安装方式将 Goldsky CLI 安装到本机 `~/.local/bin/goldsky`，版本验证通过：

```text
13.21.2
```

同时确认了部署命令和登录命令：

```sh
goldsky login
goldsky subgraph deploy stocktokendesk-rhj-pool-activity/1.0.0 --path .
```

本步没有自动登录、没有写入 token、没有执行部署。生产切换仍需项目凭据和真实 deployment endpoint。


## F17.10 · Goldsky 真实 deployment 与响应契约验收（进行中，2026-12-28）

本步已完成 Goldsky 登录和首次部署：

- Goldsky CLI `13.21.2` 登录到 `Default Project`；
- deployment 名称为 `stocktokendesk-rhj-pool-activity/1.0.0`；
- Goldsky 返回的 GraphQL endpoint 为：

```text
https://api.goldsky.com/api/public/project_cmy6vyt6g4l3j01tnfkhgez40/subgraphs/stocktokendesk-rhj-pool-activity/1.0.0/gn
```

- deployment 的链标识为 `robinhood-mainnet`；
- 真实 schema 暴露 `pools`、`swaps` 和 `_meta`；
- 已用一个 V3 池 `0xa9188730fe85be88ad499d7d52b099e800fb0334` 和一个 V4 Pool ID `0x387bf619da4d3fb62bb276482693dba1b9b3520f573cabdfe033384a24125982` 查询到真实 Swap；
- 真实响应 fixture 保存到 `backend/src/test/resources/market/goldsky/`；
- 发现 `_meta.block.timestamp` 在该 deployment 返回 `null`，客户端已改为在非空 Swap 响应中使用最大事件时间作为新鲜度锚点；空页仍拒绝，避免伪造索引时间。

已通过：

```sh
mvn -q -f backend/pom.xml -Dtest=GoldskyPoolActivityClientTest test
```

当前仍未完成：

- deployment 正在历史回填，尚未达到当前链头；
- `GOLDSKY_POOL_ACTIVITY_ENABLED` 仍为 `false`；
- 需要等待同步后，用 Spring Boot API 和浏览器验证当前 24h、7d、V3/V4、失败和 `STALE` 状态。


## F17.11 · 抽象池活动索引供应商边界（已完成，2026-12-28）

本步把 Goldsky 从业务服务中隔离：

- 新增 `PoolActivityProvider`，作为历史池活动索引的稳定接口；
- 新增通用 `PoolActivityResult` 和 `PoolActivityResult.Swap`，不携带 GraphQL 或 Goldsky 类型；
- `GoldskyPoolActivityClient` 只负责实现 provider、请求 GraphQL 和解析供应商响应；
- `PoolActivityService` 当时只依赖 `PoolActivityProvider`；
- 该 provider 边界后来没有接入实际实现，已在 F18.90 删除，避免保留空接口；当前活动读取直接使用实际的 repository 与 index coordinator。
- `PoolActivityAdapter` 只消费通用结果；
- 新增服务级测试，证明业务服务可以使用非 Goldsky provider。

未来迁移到其他索引服务时，替换边界外的 provider adapter 即可。Controller、业务服务、页面 API 和站内活动模型不需要跟着供应商改名。

验证：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -f backend/pom.xml -Dtest=PoolActivityAdapterTest,GoldskyPoolActivityClientTest,GoldskySchemaProbeTest,PoolActivitySnapshotTest test
```

## F17.12 · Provider 配置边界与真实 API 验收（进行中，2026-12-28）

本步完成了两项不依赖供应商实现的改造：

- 修正前端活动响应校验。Goldsky `_meta.block.timestamp` 缺失时，后端会使用当前窗口内最新 Swap 的事件时间；该时间通常早于窗口 `endTime`，前端不应因此把合法的部分覆盖响应判定为无效。
- 新增 `scripts/verify-goldsky-pool-activity.mjs`，按当前完整小时窗口调用真实 endpoint，输出区块、新鲜度锚点和 `CURRENT`、`PARTIAL_WINDOW`、`STALE`、`UNPROVEN` 状态。无 Swap 且无 `_meta` 时间戳时退出失败，不把不可证明的新鲜度显示成空成功。

验证：

```sh
node --check scripts/verify-goldsky-pool-activity.mjs
cd frontend && npm run typecheck && npx playwright test tests/pool-tape.spec.ts
cd ../backend && mvn -q -f pom.xml -Dtest=PoolActivityAdapterTest,GoldskyPoolActivityClientTest,GoldskySchemaProbeTest,PoolActivitySnapshotTest test
```

2026-12-28 06:56 UTC 的真实观察：Goldsky deployment `stocktokendesk-rhj-pool-activity/1.0.0` 仍只同步到约 2.69%，`_meta.block.timestamp` 为 `null`；对当前 24h 窗口查询测试池返回 0 条 Swap，因此 freshness 为 `UNPROVEN`。这证明生产实时开关仍不能打开。下一步是等待 deployment 追平当前链头后，重复同一脚本，再启动 Spring Boot 和浏览器完成 24h、7d、V3/V4、失败与刷新验收。

## F17.13 · 新鲜度锚点语义显式化（已完成，2026-12-28）

本步把活动数据中的时间语义从隐含约定提升为明确字段：

- 新增 `PoolActivityFreshnessBasis`，区分 `INDEXED_BLOCK`、`LATEST_SWAP` 和 `STATIC_SNAPSHOT`；
- Goldsky `_meta.block.timestamp` 存在时使用 `INDEXED_BLOCK`，缺失时使用 `LATEST_SWAP`；
- 静态证据返回 `STATIC_SNAPSHOT`；
- 前端根据依据显示 `Indexed at`、`Latest observed swap` 或 `Snapshot captured at`，避免把最新成交时间误称为索引头时间；
- 保持原始数量和现有 `PoolActivityProvider` 边界不变。

验证：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolActivityAdapterTest,GoldskyPoolActivityClientTest,GoldskySchemaProbeTest,PoolActivitySnapshotTest test
cd frontend && npm run typecheck && npx playwright test tests/pool-tape.spec.ts
```

### F17.13-1 · 旧 API 响应兼容（已完成，2026-12-28）

当前 8080 进程可能仍运行旧版本，静态快照响应没有 `freshnessBasis`。前端在字段缺失时按来源保守归一化：Goldsky 归为 `LATEST_SWAP`，其他来源归为 `STATIC_SNAPSHOT`；新后端返回的显式字段优先。已用当前 8080 + 3000 实际页面确认旧静态响应仍能正常渲染，并显示 `Snapshot captured at`，没有被误判为不可用。

## F17.14 · 池活动依赖故障的 Problem Details 展示（已完成，2026-12-28）

池活动 API 失败时，前端现在读取 Spring Problem Details 中的稳定 `code` 和 `detail`，而不是只显示 `HTTP 503`。例如 Goldsky 暂不可用时，市场页会显示：

```text
Activity unavailable. Coverage and freshness unknown. POOL_ACTIVITY_UNAVAILABLE: Pool activity provider unavailable
```

这仍然把系统故障和 `EMPTY` 业务结果分开；它只改善诊断文案，不会把失败转换成成功数据。

验证：

```sh
cd frontend && npm run typecheck && npx playwright test tests/pool-tape.spec.ts
```

## F17.15 · Rolling Goldsky deployment 与多池真实验收工具（进行中，2026-12-28）

为避免原 deployment 从创世区块回填过慢，本步新增 rolling deployment：

- deployment：`stocktokendesk-rhj-pool-activity-rolling/1.0.1`；
- 起始区块：`143034890`，对应已核验 RHJ/USDG 池库存的截止区块；
- V3 生成 365 个静态已核验池数据源；
- V4 生成 10,907 个已核验 Pool ID 的 USDG 方向映射，并在 `Swap` handler 中先用 `Map.has` 守卫缺失键；
- 本地 `graph codegen` 和 `graph build` 均通过；
- Goldsky deployment 已创建并报告 `healthy`，但仍处于历史回填，尚未追平当前链头，因此没有打开 `GOLDSKY_POOL_ACTIVITY_ENABLED`。

新增脚本能力：

- `scripts/verify-goldsky-pool-activity.mjs` 仍支持 `GOLDSKY_POOL_ID` 单池模式；
- 新增 `GOLDSKY_POOL_IDS` 逗号分隔多池模式；
- 输出每个池的 `swapCount` 和 `latestSwapAt`，同时输出全局 `indexedBlock`、`freshnessBasis` 和 `freshnessStatus`；
- GraphQL errors、非法池 ID、缺少 `_meta.block` 或不可证明新鲜度都会失败，不把回填中的空结果当成实时零成交。

2026-12-28 07:49 UTC 左右的真实观察：rolling deployment `1.0.1` 已追到区块 `143039469`，状态为 `healthy`，但对 V3 样本 `0xa9188730fe85be88ad499d7d52b099e800fb0334` 和 V4 样本 `0x387bf619da4d3fb62bb276482693dba1b9b3520f573cabdfe033384a24125982` 的 24h 查询仍为 `swapCount=0`、`freshnessStatus=UNPROVEN`。这只证明 deployment 正在工作，不能证明当前窗口已覆盖。

下一步：继续轮询 deployment，达到当前链头后重新执行 24h/7d、V3/V4 多池验证，再用临时 Spring Boot 端口和浏览器完成 API/UI 验收；在此之前保持静态快照降级。

### F17.15-1 · V4 topic filter manifest 修复与部署额度阻塞（进行中，2026-12-28）

本步修复 rolling manifest 的 V4 `Swap` `topic1` 过滤生成：所有 Pool ID 现在以 YAML 字符串输出，避免十六进制值被解析成超大整数。已重新生成 10,907 个 V4 Pool ID 过滤项，并通过：

```sh
node --check scripts/goldsky/generate-rolling-manifest.mjs
node scripts/goldsky/generate-rolling-manifest.mjs
cd infra/goldsky/pool-activity-subgraph
npx graph codegen subgraph.rolling.yaml --output-dir generated-rolling-topic-filter
npx graph build subgraph.rolling.yaml
```

本地构建通过。部署 `stocktokendesk-rhj-pool-activity-rolling/1.0.2` 时，Goldsky 返回项目 Subgraph 数量上限错误，因此尚未创建新 deployment：

```text
Sorry, you've reached the subgraph limit for your project.
```

当前远端状态：

- `stocktokendesk-rhj-pool-activity/1.0.0`：旧 deployment，仍在从区块 0 回填；
- `stocktokendesk-rhj-pool-activity-rolling/1.0.0`：已失败，原因是旧 V4 mapping 缺失 Pool ID；
- `stocktokendesk-rhj-pool-activity-rolling/1.0.1`：健康，但仍在回填，不能删除。

在释放已失败 deployment 或升级 Goldsky 配额之前，不部署 `1.0.2`。`GOLDSKY_POOL_ACTIVITY_ENABLED` 继续保持关闭。

本轮代码验证：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolActivityAdapterTest,GoldskyPoolActivityClientTest,GoldskySchemaProbeTest,PoolActivitySnapshotTest test
cd frontend
npm run typecheck
npx playwright test tests/pool-tape.spec.ts
```

结果：后端通过，前端类型检查通过，Pool tape Playwright 9 个用例全部通过。远端新 deployment 尚未创建，因此不能宣称实时数据已经可用。

### F17.15-2 · 当前健康 deployment 的真实窗口验证（进行中，2026-12-28）

对 `stocktokendesk-rhj-pool-activity-rolling/1.0.1` 执行了真实 GraphQL 验证：

```sh
GOLDSKY_SUBGRAPH_URL='<rolling-1.0.1-endpoint>' \\
GOLDSKY_POOL_IDS='0xa918...,0x387b...' \\
GOLDSKY_POOL_ACTIVITY_WINDOW='24h' \\
node scripts/verify-goldsky-pool-activity.mjs

GOLDSKY_SUBGRAPH_URL='<rolling-1.0.1-endpoint>' \\
GOLDSKY_POOL_IDS='0xa918...,0x387b...' \\
GOLDSKY_POOL_ACTIVITY_WINDOW='7d' \\
node scripts/verify-goldsky-pool-activity.mjs
```

两次查询均返回合法 `_meta.block.number`，当前索引区块约为 `143131634`，但 V3 与 V4 样本均为 `swapCount=0`，`freshnessStatus=UNPROVEN`。这证明当前 deployment 的 GraphQL endpoint 可访问，但历史覆盖仍未追平，不能把空结果展示为零成交，也不能打开 `GOLDSKY_POOL_ACTIVITY_ENABLED`。

### F17.15-3 · 带 V4 topic filter 的 rolling deployment（进行中，2026-12-28）

用户已删除失败的 `stocktokendesk-rhj-pool-activity-rolling/1.0.0`，释放 Goldsky Subgraph 配额。本地构建通过的 manifest 已部署为：

```text
stocktokendesk-rhj-pool-activity-rolling/1.0.2
```

真实 endpoint：

```text
https://api.goldsky.com/api/public/project_cmy6vyt6g4l3j01tnfkhgez40/subgraphs/stocktokendesk-rhj-pool-activity-rolling/1.0.2/gn
```

部署后状态为 `healthy`，从区块 `143034889` 开始。连续观测结果：

| 观测 | 索引区块 | 区块增量 | 观测间隔 | 折算速度 |
| --- | ---: | ---: | ---: | ---: |
| 初始 | 143034889 | - | - | - |
| 第一次 | 143047641 | 12,752 | 60 秒 | 212.5 blocks/s |
| 第二次 | 143074754 | 27,113 | 60 秒 | 451.9 blocks/s |

第二次观测相较旧 `1.0.1` 的约 98 blocks/s 有明显提升，但尚不能据此承诺固定完成时间。按第二次速度和当前约 `148223394` 的链头估算，追平约需 3 至 4 小时；继续以实际索引区块为准。

`1.0.2` 尚未追平链头，因此：

- `GOLDSKY_POOL_ACTIVITY_ENABLED` 继续关闭；
- 不执行当前窗口的 `24h`、`7d` 成功验收；
- 不把空 Swap 结果展示为零成交；
- 后续必须先确认 `_meta.block` 追平链头，再运行 V3/V4、24h/7d 验证和 Spring Boot/浏览器验收。

### F17.15-4 · `1.0.2` 连续索引速度监测（进行中，2026-12-28）

对 `stocktokendesk-rhj-pool-activity-rolling/1.0.2` 连续约 4 分钟轮询 `_meta.block.number`：

| UTC | 索引区块 |
| --- | ---: |
| 08:24:46 | 143091751 |
| 08:25:47 | 143099260 |
| 08:26:48 | 143110326 |
| 08:27:48 | 143131631 |
| 08:28:49 | 143153610 |

区块增量约 `61,859`，平均约 `255 blocks/s`；最后一分钟约 `366 blocks/s`。在当前链头约 `148226601` 下，剩余约 `5.07M` 个区块，按观测区间估算约需 4 至 6 小时。该估算只用于监控，不作为完成承诺；最终以 `_meta.block` 追平链头为准。

当前仍未打开 `GOLDSKY_POOL_ACTIVITY_ENABLED`，也未执行最终窗口验收。

## F18.1 · 自建 RPC 索引基础模型（已完成，2026-12-28）

本阶段开始从 Goldsky 迁移到轻量自建索引服务。新增 `pool_swap_event`、`pool_activity_checkpoint` 和 `pool_activity_sync_job` 三张表，定义 V3/V4 协议、任务状态、任务类型、事件和 checkpoint 领域类型。池活动 API 已从 Goldsky/静态快照读取路径切换为 MySQL 索引账本读取路径，数据源标识为 `RPC_INDEXER`。

页面只读取已提交历史数据；Worker 已接入 RPC `eth_getLogs`、V3/V4 解码器和幂等事务写入。没有历史记录时仍保持明确的空状态，不伪造成交数据。

## F18.2 · RPC 日志 provider 与异步 Worker（已完成，2026-12-28）

新增 `PoolLogProvider`、V3/V4 Swap decoder、任务租约和有界线程池 Worker。Worker 领取 `PENDING`、`RETRY_WAIT` 或已过期 `RUNNING` 任务，扫描 RPC 日志，按区块读取时间，写入事件并在同一事务中更新 checkpoint 和完成任务。重复事件由唯一键幂等，失败任务最多退避重试五次。

前端池活动面板已改为 provider-neutral 的 `RPC_INDEXER` 语义，并保留 30 秒刷新、覆盖范围和同步状态展示。

## F18.3 · 页面非阻塞回填与区块进度（已完成，2026-12-28）

市场页在历史覆盖不足时通过后台协调器按 `POOL_INDEXER_MAX_BLOCK_RANGE` 切分增量任务。任务使用 `INCREMENTAL` 类型和 `(from_block, to_block)` 唯一性，重复打开页面不会重复执行同一段扫描。API 响应新增 `indexedThroughBlock`，前端在 `SYNCING` 状态下展示已索引区块，不要求用户等待整段历史完成。

## F18.4 · RPC 索引真实 E2E 验收（已完成，2026-12-28）

真实验收覆盖 `Robinhood RPC -> Spring Boot -> MySQL 9.7 -> Pool Activity API -> Next.js -> Chrome`。页面请求在历史未完成时立即返回 `RPC_INDEXER` 和 `indexedThroughBlock`，后台任务继续执行；完成任务写入 checkpoint，真实 V3 Swap 日志完成解码并写入 `pool_swap_event`。同一任务重放不会增加事件数量，事件唯一键保持幂等。

验收过程中修复了三个真实问题：Spring 环境变量与 `application.properties` 的循环占位符、Worker 领取数量超过线程池容量导致的 `RUNNING` 堆积，以及 MyBatis checkpoint 参数缺少显式名称。现在租约领取由信号量与 worker 数对齐，页面补齐 executor 与扫描 executor 分离。真实 RPC 受到限流时任务进入 `RETRY_WAIT`，不会阻塞页面或伪造历史成交。

验证结果：后端 MySQL 集成测试通过，前端池活动 Playwright 9 个场景通过，真实浏览器页面检查 API 响应均为 200，并确认 `RPC_INDEXER`、`Pool activity tape`、`indexedThroughBlock` 和同步状态可见。

## F18.5 · 最近 24 小时活动优先回填（已完成，2026-12-28）

为避免全量历史回填期间用户看不到最新池活动，新增 `RECENT` 任务类型。市场页触发同步时，Coordinator 读取当前链头并通过区块时间定位最近 24 小时的起始区块，同时创建最近窗口任务和旧历史 `BACKFILL`/`INCREMENTAL` 任务。Worker 的领取排序始终优先 `RECENT`，不需要引入 MQ。

最近窗口按整点生成稳定的 `window_start`/`window_end`，因此重复刷新不会按秒创建无穷新任务。最近窗口超过 RPC 单次日志范围时仍按区块分段；API 聚合每个池的 RECENT 成功区间，只有所有分段连续覆盖后才把 24h 标记为完整。7d 不会因为 RECENT 任务完成而被误标为完整。

RECENT 事件与任务完成在同一事务中写入，但 RECENT 不推进全局 checkpoint。旧历史任务仍负责连续 checkpoint，最近窗口完成也不等于全历史完成。checkpoint 额外保存 `last_scanned_at`，覆盖判断使用目标区块的链上时间，而不是任务写入时间，避免刚完成的短任务把 7d 误标为完整。新增测试覆盖：分段未全部成功时保持 `SYNCING`、全部成功后 24h 变为 `AVAILABLE`，以及 7d 不使用 RECENT 覆盖结论。

## F18.6 · 当前 24 小时窗口整点续接（已完成，2026-12-28）

修复整点切换后的窗口续接问题。页面每次按当前 UTC 整点生成 24 小时查询窗口；如果数据库只有上一窗口的 checkpoint，服务现在把当前窗口标记为 `SYNCING`，并异步调用 Coordinator 创建当前整点窗口的 `RECENT` 任务。接口不等待 RPC，先返回已有成交和覆盖缺口。

`PoolActivityResult` 新增 `recentWindowPending`，将“当前 24 小时窗口尚未完成索引”与旧 checkpoint 的时间分开表达。`STALE` 只会为当前 24 小时请求触发续接；7 天请求仍不会因为旧数据过期而误创建最近窗口任务。Coordinator 继续按当前时钟整点生成 `window_start`/`window_end`，数据库唯一键保证重复刷新不会产生重复任务。

新增行为测试覆盖：

- 只有旧 checkpoint 时，当前 24 小时窗口返回 `SYNCING`，不显示完整覆盖；
- 一个旧窗口请求进入 Coordinator 后，任务窗口被重新锚定到当前整点的最近 24 小时；
- 现有 RECENT 分段成功、未完成和 7 天隔离行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolActivityAdapterTest,PoolActivityServiceRecentCoverageTest,PoolSyncCoordinatorTest test
```

## F18.7 · 滚动活动窗口时间边界修正（已完成，2026-12-28）

修复池活动接口把 `endTime` 截断到上一整点的问题。24h/7d 查询现在使用请求时刻作为 `endTime`，并以相同 duration 计算 `startTime`，因此用户刷新页面看到的是从当前时刻倒推的真实窗口。

为避免滚动查询每秒产生新的索引任务，RECENT 覆盖记录仍使用当前 UTC 整点对齐的稳定窗口作为任务身份。API 查询和 SQL 成交范围保持精确到请求时刻；当前整点之后的部分小时在没有完成扫描前保持未覆盖，页面继续显示 `SYNCING`，不会把未知区间显示成零成交。

新增非整点请求测试，验证：

- API `startTime`/`endTime` 使用 `2026-12-28T12:34:56Z` 这类真实请求时刻；
- Swap 查询使用精确滚动边界；
- RECENT 覆盖查询仍使用稳定整点窗口；
- 7d 不使用 RECENT 覆盖结论。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolActivityServiceRecentCoverageTest,PoolSyncCoordinatorTest,PoolActivitySnapshotTest test
```

## F18.8 · 历史追平后的最近窗口持续索引（已完成，2026-12-28）

修复索引器在历史 checkpoint 追平当前链头后停止更新的问题。旧实现只有在 `nextBlock` 仍落在最近 24 小时起点之前时才创建 `RECENT` 任务；历史回填完成后，`nextBlock` 会大于当前链头，后续页面刷新不再触发最近窗口扫描。

现在历史任务和最近任务独立判断：

- `BACKFILL` / `INCREMENTAL` 只在 checkpoint 仍有缺口时创建；
- 每次确保同步都会为当前 UTC 整点的稳定 `RECENT` 窗口投递任务；
- MySQL 唯一键继续合并相同窗口、相同区块段的重复投递，不会按页面刷新次数创建重复任务；
- Worker 仍优先领取 `RECENT`，因此历史追平后也会持续索引新产生的 Swap。

新增回归测试验证：当 checkpoint 已经等于当前链头且没有历史缺口时，Coordinator 仍会创建 `RECENT` 任务，并且不会创建多余的历史任务。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolSyncCoordinatorTest,PoolActivityServiceRecentCoverageTest,PoolActivitySnapshotTest test
git diff --check
mvn -q -f backend/pom.xml -DskipTests compile
```

## F18.9 · 索引覆盖时间与同步完成时间分离（已完成，2026-12-29）

修复池活动响应把稳定 RECENT 任务窗口误当成 Worker 最近同步时间的问题。接口继续使用请求时刻作为 24h/7d 的滚动边界，RECENT 任务继续使用 UTC 整点窗口去重。

现在响应分别返回：

- `lastIndexedAt`：已覆盖到的链上时间。它不会因为 Worker 晚于整点提交而被改成数据库写入时间；
- `lastSyncedAt`：Worker 最近一次成功把事件或 checkpoint 写入 MySQL 的时间。

页面同时显示两个时间。用户可以区分“数据覆盖到哪里”和“索引服务最近何时成功同步”。没有覆盖证据时，页面仍保留 `SYNCING` 或 `STALE`，不会用当前时间伪装成最新数据。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolActivityAdapterTest,PoolActivityServiceRecentCoverageTest,PoolActivitySnapshotTest,PoolSyncCoordinatorTest,PoolSyncWorkerConcurrencyTest test
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
cd frontend && npm run typecheck && npm run build
```

## F18.9A · RECENT 任务时间锚点竞态修正（已完成，2026-12-29）

修复页面请求与异步索引任务跨过 UTC 整点时的时间点竞态。此前 Coordinator 在异步线程中重新读取系统时钟计算 RECENT 的 `window_start`/`window_end`；如果 API 请求发生在整点前、任务入队发生在整点后，API 正在读取的窗口与后台任务窗口会错开一小时，导致覆盖记录无法匹配，页面持续显示旧的索引时间或 `SYNCING`。

RECENT 任务使用 `PoolActivityQuery.endTime` 作为时间锚点，系统时钟只用于任务的 `created_at`、租约和重试时间。F18.64 进一步取消整点截断，让 RECENT 任务和覆盖查询都使用同一份滚动 24h 请求边界。这样页面显示的窗口、数据库覆盖查询和异步索引任务不会再混用整点时间。

新增回归测试覆盖：

- 正常整点请求仍生成对应的 RECENT 窗口；
- 异步入队时系统时钟已经进入下一小时，RECENT 仍保持请求时刻所属的窗口；
- 非整点请求保留秒级滚动边界；
- 24h/7d 的 API 滚动边界行为不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolSyncCoordinatorTest,PoolActivityServiceRecentCoverageTest test
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.10 · SEC Company Facts normalizer 规则收敛（已完成，2026-12-28）

将 SEC Company Facts normalizer 中重复的 namespace、指标标签和申报表单判断收敛为单一 `FactDefinition` 注册表。`XbrlNamespace` 统一管理 JSON 路径和优先级，`FilingForm` 统一管理支持的申报表单及季度/年度排序，百分比计算精度和倍率也使用命名常量。

采集、表单过滤、报告期比较和事实优先级现在复用同一套领域定义。未知申报表单在 SEC 响应边界直接丢弃，不进入后续业务计算。原有 US GAAP、IFRS、10-Q、10-K、20-F 和经营利润率样例保持相同结果。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=SecCompanyFactsNormalizerTest,SecCompanyFactsClientTest test
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.11 · 财报覆盖分类的闭集状态收敛（已完成，2026-12-28）

将 `FinancialCoverageMapper.Row` 的证券状态、基金身份状态和证券类型从字符串改为对应枚举。`FinancialCoverageService` 的分类规则现在只比较领域状态，不再通过 `name().equals(...)` 解析闭集值。报表 JSON 仍输出原有字符串字段，保持前端契约不变。

数据库映射仍在边界把 `UNAVAILABLE` 等默认状态转换为枚举。未知证券类型保持 `null`，不会被推断成 ETF 或普通证券。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=FinancialCoverageServiceTest test
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.12 · Company profile 状态边界类型化（已完成，2026-12-28）

将 `CompanyProfileMapper.Row.qualityStatus` 从字符串改为 `CompanyProfileObservation.QualityStatus`。数据库边界直接完成闭集状态转换，`CompanyProfileService` 不再在业务层调用 `valueOf`，公开响应结构保持不变。

验证结果：Java 编译和 `git diff --check` 通过。`CompanyProfilePersistenceTest` 未能连接本地 MySQL，因为当前 shell 没有 `CATALOG_TEST_*` 凭据，失败发生在数据库连接建立前，不是映射断言失败。

## F18.13 · Catalog 身份校验收敛（已完成，2026-12-28）

将 Catalog Controller 的五处链和地址校验收敛到一个边界方法。地址正则现在由命名 `TOKEN_ADDRESS` 常量维护，所有详情、首页、展示资料、公司资料和财报入口使用同一校验路径。

接口路径、状态码和错误文案保持不变。重复打开或新增入口时，不需要复制一套地址校验条件。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.14 · 证券审核队列状态类型化（已完成，2026-12-28）

将 `SecurityMasterReviewMapper.QueueRow` 和 `EventRow` 中的候选状态、审核状态、基金身份状态和证券类型改为枚举。审核服务不再为数据库返回的闭集状态重复调用 `valueOf`，审核流转仍由 `ReviewStatus` 状态机控制。

外部 `ReviewRequest` 继续保留字符串输入，并在 HTTP 边界解析为 `ReviewStatus` 或 `SecurityType`。`SecurityMasterReview` 的 JSON 字段也保持原有字符串契约。当前工作区中其他模块仍依赖字符串型基金 Mapper 行，因此没有扩大本次改动范围。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.15 · SEC 候选状态映射类型化（已完成，2026-12-28）

将 `CompanyProfileCandidateMapper.Row.candidateStatus` 改为 `CompanyProfileCandidate.CandidateStatus`。基金身份同步服务现在直接比较候选状态枚举，不再依赖字符串状态名。数据库列和候选发布接口保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.16 · 证券主数据质量状态类型化（已完成，2026-12-28）

将 `SecurityMasterMapper.Row.qualityStatus` 改为 `SecurityMaster.QualityStatus`。证券主数据服务和审核服务现在直接使用枚举状态，数据库字段和公开响应保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.17 · Asset Presentation 状态类型化（已完成，2026-12-29）

将 `AssetPresentationMapper.Row` 的 `qualityStatus` 和 `reviewStatus` 从字符串改为 `AssetPresentation` 对应枚举。数据库读模型在 MyBatis 边界完成闭集状态转换，`AssetPresentationService` 不再调用 `valueOf`。写入参数仍保留字符串，因为它们属于数据库写入边界；公开 JSON 契约不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=AssetPresentationReviewServiceTest test
```

## F18.18 · Financial Metric 状态类型化（已完成，2026-12-29）

将 `FinancialMetricMapper.Row` 的 `metric`、`sourceType` 和 `qualityStatus` 改为 `FinancialMetricObservation` 的闭集枚举。`FinancialMetricService` 直接消费类型化读模型，不再在业务层重复 `valueOf`；`UpsertRow` 继续保留字符串输入，避免改变持久化写入边界和数据库契约。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=FinancialCoverageServiceTest test
```

## F18.19 · Asset Presentation 审核历史状态类型化（已完成，2026-12-29）

将审核队列和不可变事件历史的数据库读模型状态改为 `AssetPresentation.ReviewStatus`。审核服务直接消费枚举，只有 HTTP 请求和数据库写入参数保留字符串边界；对外事件 JSON 仍输出原有字符串字段。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=AssetPresentationReviewServiceTest test
```

## F18.20 · Catalog CLI 命令常量化（已完成，2026-12-29）

将 `CatalogCli` 中的命令名集中到命名常量，避免同一命令字符串在条件判断和使用说明之间散落。命令名称、参数数量和执行行为保持不变，没有引入额外命令路由层。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.21 · Catalog MappingStatus 解析规则集中化（已完成，2026-12-29）

将目录映射状态的缺失值、未知值和大小写归一化规则移入 `CatalogSearch.MappingStatus.parse`。`CatalogService` 不再维护第二套解析分支，未知状态继续安全降级为 `REVIEW_REQUIRED`。

新增纯单元测试覆盖空值、未知值和已知状态；依赖 MySQL 的 `CatalogSearchTest` 在本轮因本地 MySQL 未启动而无法建立连接，未将其误报为代码测试失败。

## F18.22 · Catalog 管理接口 Header 常量化（已完成，2026-12-29）

将财报覆盖、证券审核和资产展示审核三个管理接口重复声明的 `X-Asset-Review-Token` 收敛到 `CatalogHttpHeaders.ASSET_REVIEW_TOKEN`。HTTP 路径、认证行为和公开契约保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.23 · Security Fund quality status 解析集中化（已完成，2026-12-29）

在 `SecurityFundIdentity.QualityStatus` 中集中数据库状态解析，并让财报同步与证券审核服务直接消费该规则。未知持久化值现在在数据库边界以明确的 `IllegalStateException` 暴露，不再由多个调用方分别使用 `.name().equals(...)` 或裸 `valueOf`。

本步暂不改变 `SecurityFundIdentityMapper.Row` 字段类型，因为当前未提交的资产首页代码仍直接依赖该字符串字段；待该调用方迁移后，再完成 Mapper 读模型的枚举化。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=SecurityFundIdentityQualityStatusTest test
```

## F18.24 · Asset Presentation 审核状态解析集中化（已完成，2026-12-29）

将数据库审核状态的严格解析规则放入 `AssetPresentation.ReviewStatus.fromDatabase`。审核服务不再直接对数据库值调用裸 `valueOf`；未知存量状态会明确抛出状态错误，不会被静默接受。HTTP 请求状态解析仍保留在 Controller 边界。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=AssetPresentationReviewServiceTest test
```

## F18.25 · SEC 来源 URL 默认值复用（已完成，2026-12-29）

将公司证券目录和共同基金目录同步服务中的来源 URL 改为复用 `SecHttpDefaults`。HTTP Client、同步服务和证据记录现在共享同一份 SEC URL 默认值，避免数据来源标识与实际请求地址漂移。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.26 · Catalog Token 身份校验集中化（已完成，2026-12-29）

将 Catalog Controller、Security Master 审核和 Asset Presentation 审核中重复的 20-byte Token 地址格式规则收敛到 `CatalogIdentity`。调用方继续保留各自的 HTTP 错误文案和边界行为，地址正则只维护一份。

新增单元测试覆盖大小写地址、空值和格式错误地址。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=CatalogIdentityTest test
```

## F18.27 · Security Master 审核状态解析集中化（已完成，2026-12-29）

将 `SecurityMasterReview.ReviewStatus` 的输入解析规则集中到枚举本身，审核服务只负责调用统一解析入口。未知状态仍明确失败，避免多个审核入口各自维护 `valueOf` 和大小写处理逻辑。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.28 · Asset Presentation 审核输入解析集中化（已完成，2026-12-29）

将 HTTP Controller 和 Catalog CLI 中重复的审核状态大小写归一化与非法输入处理收敛到 `AssetPresentation.ReviewStatus.fromInput`。数据库状态继续使用严格的 `fromDatabase` 路径，输入和持久化两种边界语义不混用。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.29 · SEC reference directory HTTP 限制集中化（已完成，2026-12-29）

将共同基金目录客户端有意使用的 30 秒请求超时和 32 MiB 响应上限收敛到 `SecHttpDefaults`。特殊限制仍与普通 SEC 请求分离，但不再埋在单个客户端实现中，后续目录供应商替换时只需调整配置定义。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.30 · Asset Homepage 基金状态解析复用（已完成，2026-12-29）

将资产首页中的基金身份状态解析改为复用 `SecurityFundIdentity.QualityStatus.fromDatabase`。首页仍保留当前未提交的 SEC snapshot 改造和展示逻辑，但不再单独调用裸 `valueOf` 解析基金质量状态。

本次使用精确暂存，只提交状态解析这一项，未混入首页其他未提交改动。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.31 · Asset Homepage 展示状态解析集中化（已完成，2026-12-29）

将财务展示策略从数据库读取的 `displayStatus` 改为复用 `AssetHomepageContext.DisplayStatus.fromDatabase`，避免首页 Service 直接调用 `valueOf`。未知持久化状态会明确失败，状态枚举继续作为唯一领域定义。

本次使用精确暂存，只提交展示状态解析，未混入首页其他未提交改动。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.32 · Security Fund Identity Mapper 状态枚举化（已完成，2026-12-29）

将 `SecurityFundIdentityMapper.Row.qualityStatus` 从字符串改为 `SecurityFundIdentity.QualityStatus`，并迁移财报同步、Security Master 审核、资产首页和持久化测试。数据库列仍保持原有字符串存储，由 MyBatis 边界转换为枚举；公开审核响应中的历史字符串字段不变。

本次使用精确暂存，未混入资产首页其余未提交改动。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.34 · RECENT 实际扫描时间记录（已完成，2026-12-29）

修正 RECENT 任务把整点去重窗口误当成实际链上覆盖终点的问题。任务仍以 UTC 整点窗口保持幂等，但 Worker 成功提交时会把 `toBlock` 的链上时间写入 `scanned_through_at`。24h API 在 RECENT 分段完整后使用该字段生成 `lastIndexedAt`，因此页面可以显示当前链头附近的实际覆盖时间，而不是固定停在上一整点。

已有数据兼容规则：历史任务没有 `scanned_through_at` 时回退到 `window_end`。7d 仍使用连续 checkpoint，不使用 RECENT 覆盖记录。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dmaven.compiler.testExcludes=**/AssetHomepageFundIdentityPresentationTest.java \\
  -Dtest=PoolActivityServiceRecentCoverageTest,PoolSyncCoordinatorTest,PoolSyncWorkerConcurrencyTest test
```

## F18.35 · Market Token 身份校验集中化（已完成，2026-12-29）

将 Market Event、报价路线和 V3 池索引中的重复 Token 地址正则收敛到 `MarketIdentity`。三个调用方继续保留自己的错误状态和错误文案，市场模块不依赖 Catalog 的 package-private 身份工具。

`MarketIdentity` 负责 20-byte 地址格式判断和小写规范化。新增测试覆盖 null、短地址、缺少 `0x` 前缀和混合大小写地址。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MarketIdentityTest,PoolRpcTest,QuoteRoutesControllerTest test
```

## F18.36 · JSON-RPC 数量格式化集中化（已完成，2026-12-29）

将链上区块号和 Chain ID 的 JSON-RPC quantity 编码集中到 `MarketRpc.quantity(long)`。Coordinator、Worker、日志 Provider 和链校验不再分别拼接十六进制前缀，负数会在 RPC 边界明确拒绝。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MarketRpcQuantityTest,RpcPoolLogProviderTest,PoolSyncCoordinatorTest test
```

## F18.37 · Market Pool 身份校验集中化（已完成，2026-12-29）

将 V3 20-byte Pool 地址和 V4 32-byte PoolId 的格式规则收敛到 `PoolIdentity`。`VerifiedRoute`、实时活动适配器和静态活动快照不再各自维护 Pool 正则；Token 地址校验继续复用 `MarketIdentity`。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=PoolIdentityTest,PoolActivitySnapshotTest,PoolActivityAdapterTest,VerifiedRoutesTest test
```

## F18.38 · JSON-RPC 方法名集中化（已完成，2026-12-29）

将 `eth_chainId`、`eth_blockNumber`、`eth_call`、`eth_getBlockByNumber` 和 `eth_getLogs` 收敛到 `MarketRpcMethods`。报价、执行、池索引和活动索引适配器共享同一份协议方法定义，不再在各模块重复维护字符串。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=PoolSyncCoordinatorTest,RpcPoolLogProviderTest,PoolRpcTest,V3QuoteControllerTest,V4QuoteControllerTest test
```

## F18.39 · SEC 标识格式校验集中化（已完成，2026-12-29）

将 CIK、SIC 和 accession number 的格式规则收敛到 `SecIdentifierFormat`。SEC 公司同步、公司快照和 Security Master 审核不再各自维护正则，未知或格式错误的外部标识仍在边界拒绝。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=SecIdentifierFormatTest,SecCompanySyncTest,SecurityMasterReviewServiceTest test
```

## F18.40 · Provider HTTP 失败原因类型化（已完成，2026-12-29）

将 `ProviderHttp` 的闭集失败原因从裸字符串收敛到 `ProviderHttp.Reason` 枚举。保留 `Failure.reason()` 的字符串返回值以兼容现有 API；新调用方可以使用 `reasonCode()` 进行类型安全判断。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=ProviderHttpTest,SecCompanySyncTest test
```

## F18.41 · Market RPC 内部失败状态类型化（已完成，2026-12-29）

将 `MarketRpc` 内部的 `wrong_chain`、`invalid_json`、`rpc_error`、`missing_result` 等闭集状态收敛到私有 `FailureReason` 枚举。对外的 `MarketRpc.reason(IOException)` 字符串契约保持不变，执行模块不需要迁移错误码。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=PoolSyncCoordinatorTest,RpcPoolLogProviderTest,ProviderHttpTest test
```

## F18.42 · 主网执行冲突状态类型化（已完成，2026-12-29）

将主网执行重审中的 `unknown_plan`、`wrong_chain`、`account_mismatch`、`expired`、`anchor_changed`、`block_lag`、`head_changed` 和 `head_time` 收敛到 `MainnetExecutionService.ConflictReason`。外部 diagnostic 字符串保持不变，调用方不需要迁移。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MainnetExecutionControllerTest test
```

## F18.43 · Account eligibility failure reasons type safety (已完成，2026-12-29)

将账户资格响应的 `invalid_json`、`invalid_response`、`account_mismatch`、`chain_mismatch` 和 `insufficient_validity` 收敛到 `AccountEligibility.FailureReason`。外部 diagnostic 字符串保持不变，拒绝与服务不可用状态继续分别返回。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MainnetExecutionControllerTest test
```

## F18.44 · 主网执行区块字段复用（已完成，2026-12-29）

主网执行重审统一复用 `BLOCK_HASH_FIELD` 读取锚定区块和最新区块的 hash 字段，避免同一 JSON-RPC 字段在校验逻辑中重复维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MainnetExecutionControllerTest test
```

## F18.45 · JSON-RPC 区块与日志字段集中化（已完成，2026-12-29）

新增 `MarketRpcFields` 作为 JSON-RPC 区块和日志字段的唯一协议定义。执行、报价、池索引和日志适配器不再重复维护 `number`、`timestamp`、`hash`、`blockHash`、`logIndex` 等字段名。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=PoolSyncCoordinatorTest,RpcPoolLogProviderTest,PoolRpcTest,V3QuoteControllerTest,V4QuoteControllerTest,MainnetExecutionControllerTest test
```

## F18.46 · Uniswap v3 Swap 事件 topic 复用（已完成，2026-12-29）

池扫描器直接复用 `UniswapV3SwapLogDecoder.SWAP_TOPIC`。扫描过滤和日志解码不再分别维护同一个事件签名常量。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=RpcPoolLogProviderTest,PoolRpcTest test
```

## F18.47 · JSON-RPC 特殊字段集中化（已完成，2026-12-29）

将 `latest`、`requireCanonical`、交易 `to` 和交易数据字段收敛到 `MarketRpcFields`。报价、执行和 RPC 错误解析共享同一份字段定义。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MarketRpcQuantityTest,PoolRpcTest,V3QuoteControllerTest,V4QuoteControllerTest test
```

## F18.48 · RPC quantity 解析集中化（已完成，2026-12-29）

新增 `MarketRpc.quantity(String, int)` 作为 JSON-RPC quantity 文本的统一解析入口。`PoolSyncCoordinator` 不再重复维护区块高度的十六进制校验和解析逻辑，索引任务与其他 RPC 数量读取遵循同一位宽和格式规则。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MarketRpcQuantityTest,PoolSyncCoordinatorTest test
```

## F18.49 · JSON-RPC envelope 字段集中化（已完成，2026-12-29）

将 JSON-RPC envelope 的 `jsonrpc`、`id`、`method`、`params`、`result`、`error` 以及错误对象的 `code`、`message` 收敛到 `MarketRpcFields`。`MarketRpc` 不再重复维护协议字段名。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MarketRpcQuantityTest,ProviderHttpTest,PoolRpcTest test
```

## F18.50 · Quote 金额格式与 basis-point 常量化（已完成，2026-12-29）

将报价金额的正数十进制格式和 basis-point 换算值收敛到命名常量。V3、V4 报价共用同一金额格式校验和滑点计算基准，不再在方法体内重复创建正则和 BigInteger 常量。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=V3QuoteControllerTest,V4QuoteControllerTest test
```

## F18.51 · 主网执行不可用诊断类型化（已完成，2026-12-29）

将主网执行中的 `eligibility.request.*`、`execution.chain.*`、`execution.anchor.*`、`execution.head.*` 和 `execution.policy.not_configured` 收敛到 `UnavailableReason`。诊断文本和 HTTP 响应保持不变，动态依赖原因仍由 `MarketRpc.reason` 提供。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MainnetExecutionControllerTest test
```

## F18.52 · Market RPC 格式正则预编译（已完成，2026-12-29）

将 RPC payload、quantity 和 hash 的格式规则收敛为预编译 `Pattern` 常量。`MarketRpc` 不再在请求解析路径中重复创建正则表达式，规则名称也与协议语义对应。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MarketRpcQuantityTest,PoolRpcTest,ProviderHttpTest test
```

## F18.53 · 跨模块十六进制格式规则复用（已完成，2026-12-29）

新增 `MarketRpcFormats`，集中复用十六进制 payload、value 和 topic 的格式规则。RPC、V3 Quoter、V3 Swap 解码器和池日志适配器不再各自内联同一类正则表达式。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=MarketRpcQuantityTest,PoolRpcTest,RpcPoolLogProviderTest,V3QuoteControllerTest test
```

## F18.54 · Indexed address topic 格式复用（已完成，2026-12-29）

将 Uniswap v3 indexed address topic 的 `0x`、24 位 ABI padding 和 40 位地址校验收敛到 `MarketRpcFormats.INDEXED_ADDRESS_TOPIC`。池扫描器不再拼接内联正则。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=PoolRpcTest,RpcPoolLogProviderTest test
```

## F18.55 · SEC 事件标识校验复用（已完成，2026-12-29）

将市场事件服务的 CIK 和 accession number 校验迁移到 `SecIdentifierFormat`。新增 `isCikReference` 表达 SEC 归档路径允许的非零、最多 10 位 CIK 引用，canonical CIK 和事件引用不再各自维护正则。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=SecIdentifierFormatTest,MainnetExecutionControllerTest test
```

## F18.56 · EVM Token 地址格式共享（已完成，2026-12-29）

新增无业务归属的 `EvmAddressFormat`，集中维护 20-byte EVM 地址校验和小写规范化。`CatalogIdentity` 与 `MarketIdentity` 保留各自业务命名，但不再重复维护同一套正则和大小写逻辑。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=CatalogIdentityTest,MarketIdentityTest,PoolIdentityTest test
```

## F18.57 · 32-byte hash 格式共享（已完成，2026-12-29）

将 block hash 和 transaction hash 的 32-byte hex 格式收敛到 `MarketRpcFormats.HASH`。RPC 解析和 Swap Index controller 不再分别维护同一正则，`TOPIC` 和 `HASH` 保持语义区分。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=PoolRpcTest,SwapIndexControllerTest,MarketRpcQuantityTest test
```

## F18.58 · Pool index CLI 命令类型化（已完成，2026-12-29）

将 `PoolIndexCli` 的 `scan` 和 `report` 从裸字符串收敛到 `Command` 枚举。命令只在入口解析一次，日志标签和执行分支共享同一类型，非法命令仍返回原有 usage 错误。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.59 · Pool ledger 锁更新结果常量化（已完成，2026-12-29）

将池账本获取和释放写锁时的影响行数 `1` 命名为 `EXPECTED_LOCK_UPDATE_COUNT`。锁语义不再依赖裸数字，获取和释放路径使用同一成功条件。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=PoolScannerIT,SwapIndexControllerIT test
```

## F18.60 · Hex value 长度校验复用（已完成，2026-12-29）

新增 `MarketRpcFormats.isHexValue`，统一处理十六进制值的非空、字符集和精确长度校验。V3 Quoter、V4 Quoter 和 Uniswap Swap decoder 不再重复组合相同的条件判断。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=PoolSwapLogDecoderTest,V3QuoteControllerTest,V4QuoteControllerTest test
```

## F18.61 · Pool activity raw amount 格式复用（已完成，2026-12-29）

新增 `PoolActivityFormats.RAW_AMOUNT`，统一 pool activity 适配器和静态快照对非负 raw amount 的格式校验。链上 RPC 格式与活动领域格式保持在各自模块内，避免跨域复用错误抽象。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
mvn -q -f backend/pom.xml -Dtest=PoolActivityAdapterTest,PoolActivitySnapshotTest,PoolActivityServiceRecentCoverageTest test
```

## F18.62 · CLI SQLState 格式正则预编译（已完成，2026-12-29）

将 `CliDiagnostics` 的 SQLState 五位格式校验提取为预编译 `Pattern`。CLI 错误诊断的输出语义不变，异常处理路径不再重复编译正则。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.63 · API 请求日志字段集中化（已完成，2026-12-29）

将请求日志中的 query、trade body 字段名称集中为 `RequestFields` 常量。GET 参数收集、交易请求记录和字段安全校验复用同一组名称，避免日志字段新增或改名时只修改部分路径；既有 `[missing]`、`[redacted]` 和非法值脱敏语义保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.64 · RECENT 索引使用请求时刻的滚动边界（已完成，2026-12-29）

修正 RECENT Coordinator 和覆盖查询仍将时间截到 UTC 整点的问题。现在 `PoolActivityQuery.startTime` 与 `endTime` 是 24h 请求的唯一时间边界：Coordinator 用 `endTime - 24h` 定位链上起始区块，`PoolActivityService` 用同一组边界查询 RECENT 覆盖；API 返回的活动窗口、异步任务窗口和覆盖状态不再出现整点偏移。

验证命令：

```sh
TEST_ROOT=$(mktemp -d /tmp/stocktokendesk-timefix.XXXXXX)
cp -R backend "$TEST_ROOT/backend"
cp -R docs "$TEST_ROOT/docs"
mv "$TEST_ROOT/backend/src/test/java/dev/stocktokendesk/catalog/AssetHomepageFundIdentityPresentationTest.java" "$TEST_ROOT/AssetHomepageFundIdentityPresentationTest.java.disabled"
cd "$TEST_ROOT/backend"
mvn -q -Dtest=PoolSyncCoordinatorTest,PoolActivityServiceRecentCoverageTest,PoolActivityAdapterTest,PoolActivitySnapshotTest test
```

## F18.65 · 活动窗口持续时间单一来源（已完成，2026-12-29）

将 `24h`、`7d` 和小时桶秒数的定义收敛到 `PoolActivityWindow`。静态快照和活动服务不再各自维护 `24`、`7 * 24` 和 `3600`，窗口持续时间由枚举统一提供，避免窗口标签、查询时长和快照桶数发生漂移。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.66 · Provider HTTP 状态分类枚举化（已完成，2026-12-29）

将 `ProviderHttp` 中的 401、403、429 和 5xx 判断改为 Spring `HttpStatus` 枚举与 `is5xxServerError()`。供应商访问拒绝、限流、服务端错误和普通状态错误的分类语义保持不变，后端不再依赖裸 HTTP 状态码。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.67 · 范围分析限制单一来源（已完成，2026-12-29）

新增 `RangeAnalysisLimits`，集中维护最大区块数、最大结果行数和最大时间窗口。`RangeAnalysisService` 与 `TimeRangeResolver` 复用同一组限制和动态错误文案，不再分别写死 `10000`、`20000` 和七天时长。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.68 · ABI 十六进制编码规则共享（已完成，2026-12-29）

新增 `chain.AbiHexFormat`，集中维护 EVM ABI 的 `0x` 前缀、32-byte word、64 位 word hex 长度、地址 padding 以及 word 编码。v3 quoter、v4 quoter 和 `VerifiedRoute` 复用同一套编码规则，不再各自维护 `2`、`64` 和 `24` 等协议格式值。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.69 · ABI 编码长度跨模块复用（已完成，2026-12-29）

将 `RouterCall` 和 `UniswapV3PoolRpc` 迁移到 `AbiHexFormat` 的 byte、word 和 `0x` 长度常量。执行 calldata 构造与 v3 Swap 数据校验继续保留各自的业务偏移量，但不再重复维护相同的 ABI 基础尺寸。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.70 · API 请求日志状态类型化（已完成，2026-12-29）

将 `ApiRequestLog` 的未完成请求状态和错误级别判断迁移到 Spring `HttpStatus` 与 `HttpStatusCode`。请求日志不再重复维护 `500` 常量，4xx 和 5xx 错误级别由 HTTP 状态类型统一判断。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.71 · v3 Swap 解码 ABI 尺寸复用（已完成，2026-12-29）

将 `UniswapV3SwapLogDecoder` 的 hex 前缀、byte 长度和 ABI word 尺寸迁移到 `AbiHexFormat`。v3 Swap 日志解码、池 RPC 校验和交易 calldata 构造现在共享同一套 ABI 基础尺寸。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.72 · EVM 地址宽度单一来源（已完成，2026-12-29）

将 20-byte EVM 地址的 40 位 hex 宽度收敛到 `EvmAddressFormat.ADDRESS_HEX_LENGTH`。ABI 地址 padding、执行账户校验和 v3 pool identity 复用同一宽度定义，避免地址长度在不同模块漂移；v4 pool id 仍保持 64 位规则。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.73 · 十六进制 radix 共享（已完成，2026-12-29）

将 ABI 和 JSON-RPC 解码使用的十六进制 radix `16` 收敛到 `AbiHexFormat.HEX_RADIX`。RPC quantity、v3/v4 quote 结果和 Router calldata 地址编码不再重复维护同一个解析基数。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.74 · Uniswap 协议地址前缀复用（已完成，2026-12-29）

将 `UniswapProtocol` 的 EVM 地址前缀和 v3 pool 地址宽度迁移到 `EvmAddressFormat`。协议身份校验继续区分 v3 的 20-byte 地址和 v4 的 32-byte pool id，但不再重复维护 `0x` 和 `40`。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.75 · 请求日志地址格式复用（已完成，2026-12-29）

将 `RequestFields` 的 EVM 地址和 ABI padding 校验迁移到 `EvmAddressFormat` 与 `AbiHexFormat`。请求日志仍允许 20-byte 地址及带 32-byte ABI padding 的地址，但长度规则不再重复维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.76 · v4 Pool ID 长度复用 ABI word 定义（已完成，2026-12-29）

将 `UniswapProtocol` 的 v4 pool id 长度从裸 `64` 改为 `AbiHexFormat.WORD_HEX_LENGTH`。v3 地址宽度和 v4 pool id 宽度仍然保持不同，但两者的来源现在分别对应 EVM 地址和 ABI word 语义。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.77 · RPC topic 与 v4 pool 格式复用（已完成，2026-12-29）

将 `MarketRpcFormats` 的 topic、hash 和 indexed address topic 规则迁移到 `AbiHexFormat` 与 `EvmAddressFormat`。`PoolIdentity` 的 v4 pool id 校验也复用 ABI word 长度；`TOPIC` 和 `HASH` 仍保留独立命名，便于表达不同业务字段。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.78 · 本地 Anvil 链身份常量化（已完成，2026-12-29）

新增 `AnvilChain.LOCAL_ID`，将本地分叉执行、RPC 配置和相关测试中的 `31337` 统一到明确的链身份常量。RHJ 主网 `4663` 与本地 Anvil 链不再通过裸数字区分。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.79 · Pool activity raw amount 规则完整集中（已完成，2026-12-29）

将 pool activity raw amount 的最大十进制位数和零值定义集中到 `PoolActivityFormats`。适配器正则和静态快照校验复用同一组规则，不再分别维护 `100` 位上限和字符串零值。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.80 · RPC 数值位宽集中化（已完成，2026-12-29）

将区块号与日志索引的 JSON-RPC 数值位宽分别集中到 `MarketRpcLimits.BLOCK_NUMBER_MAX_BITS` 和 `MarketRpcLimits.LOG_INDEX_MAX_BITS`。报价锚点、执行校验、池扫描与异步索引模块复用同一组边界定义，避免重复维护 `Long.SIZE - 1` 与 `Integer.SIZE - 1`。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.81 · EVM 十六进制前缀单一来源（已完成，2026-12-29）

将市场 RPC、交易 calldata、v3/v4 报价和池日志解码中的 `0x` 前缀统一复用 `EvmAddressFormat.PREFIX`。同时删除只为转发该前缀而存在的局部别名，避免格式规则在不同协议适配器中重复维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.82 · RHJ 快照格式复用链上宽度定义（已完成，2026-12-29）

将 RHJ reconciliation 快照读取器中的合约地址宽度、`uid` ABI word 宽度和十六进制前缀迁移到 `EvmAddressFormat` 与 `AbiHexFormat`，并为快照 schema 版本增加具名常量。目录文件校验不再重复维护 `40`、`64` 和 `0x` 等格式值。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=CliDiagnosticsTest test
git diff --check
```

## F18.83 · SEC 大响应上限统一（已完成，2026-12-29）

将 SEC Company Facts 与 mutual-fund reference 两类大响应接口共同使用的 `32 MiB` 响应上限收敛到 `SecHttpDefaults.LARGE_RESPONSE_BYTES`。标准 SEC 接口继续使用 `STANDARD_MAX_RESPONSE_BYTES`，不同数据规模的边界保持明确，不再在客户端内重复维护相同数值。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.84 · SEC HTTP 状态使用框架枚举（已完成，2026-12-29）

将 Company Facts 客户端的 `404` 判断改为复用 `HttpStatus.NOT_FOUND.value()`，删除本地 HTTP 状态数字常量。同时移除未使用的导入，避免供应商错误码和 Spring HTTP 状态语义重复维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.85 · Pool index CLI 参数规则集中化（已完成，2026-12-29）

将 `PoolIndexCli` 的必需参数数量、最大参数数量、可选池地址位置和 usage 文案集中为具名常量。CLI 参数校验和默认池选择不再重复维护裸的 `3`、`4` 和 `3`。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=CliDiagnosticsTest test
git diff --check
```

## F18.86 · 最近窗口复用活动窗口定义（已完成，2026-12-29）

将异步索引器的最近窗口从局部 `Duration.ofHours(24)` 改为复用 `PoolActivityWindow.DAY.duration()`。页面查询和 Worker 调度现在共享同一个 24 小时业务定义，避免 API 与索引器分别维护窗口长度。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=PoolActivityServiceRecentCoverageTest,PoolSyncCoordinatorTest,PoolActivityAdapterTest,PoolActivitySnapshotTest test
git diff --check
```

## F18.87 · JSON-RPC 错误码枚举化（已完成，2026-12-29）

将 `eth_call` 相关的 JSON-RPC 错误码收敛到 `MarketRpc.RpcErrorCode` 枚举，并提取统一的 execution-reverted 判定。RPC 错误码的协议语义不再通过散落的整数比较表达，Provider 的不同错误码与错误消息组合仍保持原有兼容行为。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=MarketRpcQuantityTest,PoolRpcTest,RpcPoolLogProviderTest,V3QuoterTest,V4QuoterTest test
git diff --check
```

## F18.88 · Swap 日志解码策略注册表（已完成，2026-12-29）

新增 `PoolSwapLogDecoder` 策略接口，让 v3 与 v4 Swap 日志解码器以不可变 `PoolProtocol` 注册表接入 Worker。Worker 不再为每条日志创建 decoder，也不再通过协议条件分支选择实现；新增协议时只需注册对应策略，现有并发处理保持无共享可变状态。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=PoolSwapLogDecoderTest,PoolSyncWorkerConcurrencyTest,RpcPoolLogProviderTest test
git diff --check
```

## F18.90 · 清理未接入的池活动空接口（已完成，2026-12-29）

删除从未被生产代码或测试引用的 `PoolActivityProvider`。当前池活动读取路径已经由 `PoolActivityService`、`PoolActivityRepository` 和 `PoolSyncCoordinator` 明确组成，保留一个没有实现类的 provider 接口只会制造错误的抽象边界。F17.11 的历史记录保留原始设计，并注明该接口后续未接入而被移除。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=PoolActivityAdapterTest,PoolActivityServiceRecentCoverageTest,PoolActivitySnapshotTest test
git diff --check
```

## F18.89 · RPC Pool 日志格式策略化（已完成，2026-12-29）

将 v3 与 v4 的 `eth_getLogs` 地址、topics 构造和返回日志校验收敛到不可变 `ProtocolLogFormat` 注册表。`RpcPoolLogProvider` 不再在多个位置重复判断协议；v3 的 pool address 过滤和 v4 的 PoolManager + pool id topic 规则仍保持独立表达。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=RpcPoolLogProviderTest,PoolSwapLogDecoderTest,PoolSyncWorkerConcurrencyTest test
git diff --check
```

## F18.91 · 报价观测时间注入 Clock（已完成，2026-12-29）

将 v3/v4 Quote Service 的报价观测时间从直接调用 `Instant.now()` 改为构造器注入 `Clock`。生产构造器继续默认使用 UTC，测试和后续时间新鲜度校验可以使用固定时钟，避免报价时间依赖系统全局时钟。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=V3QuoteControllerTest,V4QuoteControllerTest,V3QuoterTest,V4QuoterTest,MainnetExecutionControllerTest test
git diff --check
```

## F18.92 · 静态活动快照注入 Clock（已完成，2026-12-29）

将 `PoolActivitySnapshot` 的默认选择时间从方法内部直接创建系统时钟，改为由快照实例持有可注入的 `Clock`。生产构造器继续默认使用 UTC，测试和静态快照新鲜度判断可以使用固定时间，避免同一个快照对象在不同调用中依赖不可控的全局时间。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=PoolActivitySnapshotTest,PoolActivityAdapterTest,PoolActivityServiceRecentCoverageTest test
git diff --check
```

## F18.93 · 财务指标同步注入 Clock（已完成，2026-12-29）

将 `FinancialMetricSyncService` 写入观察值时的 `Instant.now()` 改为构造器注入 `Clock`。默认构造路径继续使用 UTC，批量同步的所有指标共享同一个可替换时间源，便于测试观察时间和后续数据时效判定。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

## F18.94 · v4 Pool ID 前缀解析复用（已完成，2026-12-29）

将 v4 Quoter 解析 Pool ID 时的裸 `substring(2)` 改为复用 `AbiHexFormat.HEX_PREFIX_LENGTH`。ABI 编码和解码现在共享同一套前缀边界定义。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
mvn -q -Dtest=V4QuoterTest test
git diff --check
```

## F18.95 · 索引窗口改用链头时间并稳定 RECENT 任务身份（已完成，2026-12-29）

修复池活动索引使用应用服务器时间作为窗口右边界的问题。配置了 RPC 时，池活动 API 先读取 `eth_getBlockByNumber("latest", false)` 的区块时间，再用该链上时间计算 `24h` 或 `7d` 的精确窗口。应用服务器时钟只保留给没有 RPC 的测试和离线路径，不能覆盖生产链头时间。

RECENT 任务不再把每次请求的秒级时间直接写入任务唯一键。任务身份使用请求结束时间所在 UTC 小时的稳定窗口，区块扫描范围仍以本次精确查询的 24 小时起点和当前链头为准。页面可以继续展示精确滚动窗口，重复刷新不会持续生成新的重叠时间任务。

覆盖判断增加 `scanned_through_at` 约束。即使区块段连续，索引时间没有追上本次链头时仍显示 `SYNCING`。部分 RECENT 扫描不会把未确认的桶标记为已覆盖。

新增测试覆盖：

- RPC 最新区块时间成为活动窗口的右边界；
- 非整点请求仍保留精确的 API 时间范围；
- RECENT 任务使用稳定的 UTC 小时身份；
- 区块段未全部成功或扫描时间未追上链头时保持 `SYNCING`。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

完整测试受工作区已有的资产首页测试编译错误影响。隔离 `backend` 并排除该组已有测试后，以下测试通过：

```sh
mvn -q -Dtest=MarketRpcLatestBlockTest,PoolActivityServiceChainTimeTest,PoolActivityServiceRecentCoverageTest,PoolSyncCoordinatorTest,PoolActivityAdapterTest,PoolActivitySnapshotTest test
```

## F18.96 · Range analysis price bounds 类型化（已完成，2026-12-29）

将 `RangeAnalysisService` 中的价格上下界从位置相关的 `BigDecimal[]` 改为 `PriceBounds` 记录。调用方使用 `lower()` 和 `upper()`，不再依赖 `bounds[0]` 与 `bounds[1]` 的隐含顺序。

价格文本的最大位数也收敛到命名常量。请求校验、区间比较和成交分类的结果保持不变，HTTP 参数和响应结构没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=RangeAnalysisTest,TimeRangeResolverTest test
```

## F18.97 · ABI `uint128` 位宽统一（已完成，2026-12-29）

新增 `AbiIntegerLimits.UINT128_BITS`，统一 v4 Quoter 输入、v4 交易最低输出和 v3 池流动性字段的 `uint128` 位宽定义。协议适配器和交易 calldata 校验不再各自维护裸的 `128`。

现有 v3 的 `int256` 输入限制保持独立，因为它来自 v3 核心的不同协议约束。报价和交易接口契约没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=V3QuoterTest,V4QuoterTest,V3QuoteControllerTest,V4QuoteControllerTest,PoolRpcTest,MainnetExecutionControllerTest test
```

## F18.98 · ABI 整数位宽继续统一（已完成，2026-12-29）

扩展 `AbiIntegerLimits`，集中管理 `uint160`、`int24` 和正 `int256` 的 ABI 位宽。v3 Quoter、v3 池状态解析和 v4/v3 交易边界复用同一套命名限制。

这些常量表达协议字段的编码边界，不改变现有的数值校验规则。v3 输入仍限制为正 `int256` 的 255 个有效位。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=V3QuoterTest,V4QuoterTest,PoolRpcTest test
```

## F18.99 · ERC-20 decimals ABI 上限统一（已完成，2026-12-29）

将路由资产 `decimals` 的最大值从本地裸值 `255` 改为复用 `AbiIntegerLimits.UINT8_MAX_VALUE`。路由校验现在直接表达该字段的 ABI 类型边界，资产身份和报价行为不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRouteTest,QuoteRoutesServiceTest,V3QuoterTest,V4QuoterTest test
```

## F18.100 · JSON-RPC 数量格式限制集中化（已完成，2026-12-29）

将 JSON-RPC quantity 的最大十六进制文本长度移到 `MarketRpcLimits`。区块号位宽和数量文本边界现在由同一个 RPC 限制类维护，`MarketRpc` 只负责解析和校验。

JSON-RPC 请求和响应契约没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=MarketRpcQuantityTest,MarketRpcLatestBlockTest,RpcPoolLogProviderTest,PoolSyncCoordinatorTest test
```

## F18.101 · SEC 标识格式长度命名化（已完成，2026-12-29）

将 CIK、SIC 和 accession number 的格式长度从正则字面量中提取为命名常量。CIK reference 的最大长度由 CIK 宽度派生，避免同一身份规则出现重复数字。

SEC 标识识别结果和同步输入输出没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=SecIdentifierFormatTest,SecCompanyFactsClientTest,SecCompanyFactsNormalizerTest test
```

## F18.102 · Uniswap Pool 身份规则复用（已完成，2026-12-29）

删除 `UniswapProtocol` 中重复的 v3/v4 Pool ID 正则和长度表。协议枚举现在委托 `PoolIdentity` 进行 Pool ID 校验，池身份格式只有一个维护位置。

协议解析、路由发现和报价入口的行为没有变化。新增测试验证协议与 Pool ID 类型不会交叉接受。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=UniswapProtocolTest,PoolIdentityTest,VerifiedRoutesTest,V3QuoteControllerTest,V4QuoteControllerTest test
```

## F18.103 · 索引协议映射下沉到 PoolProtocol（已完成，2026-12-29）

将 `UniswapProtocol` 到 `PoolProtocol` 的 v3/v4 映射从 `PoolSyncCoordinator` 的条件表达式下沉到 `PoolProtocol.from`。协调器现在只编排任务，不再维护协议转换规则。

映射对空值显式失败，新增测试覆盖 v3、v4 和空协议输入。索引任务中的协议字段没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -DskipTests compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolProtocolTest,PoolSyncCoordinatorTest,PoolSyncWorkerConcurrencyTest test
```

## F18.104 · 请求日志格式边界命名化（已完成，2026-12-29）

将请求日志中的 ticker、时间和整数输入格式边界从正则字面量提取为命名常量。日志脱敏规则、允许的输入范围和请求参数输出没有变化，格式契约现在可以被直接定位和复用。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=RequestFieldsTest test
```

## F18.105 · 索引任务初始状态领域工厂化（已完成，2026-12-29）

新增 `PoolSyncJob.pending(...)` 领域工厂，将未分配任务 ID、初始尝试次数、`PENDING` 状态和空租约等任务创建规则收敛到任务对象内部。`PoolSyncCoordinator` 只负责提供业务调度参数，不再直接拼装持久化生命周期字段。数据库结构、任务去重键和索引行为没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolSyncJobTest,PoolSyncCoordinatorTest,PoolSyncWorkerConcurrencyTest test
```

## F18.106 · 索引失败状态转换集中化（已完成，2026-12-29）

将线程池拒绝和任务处理失败两条路径中的重试次数、终态选择、退避时间和错误落库逻辑合并到 `PoolSyncWorker.fail(...)`。重试上限、退避时长和状态枚举仍由现有索引规则与枚举负责，避免两个异常分支日后产生不同的状态转换。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolSyncWorkerConcurrencyTest,PoolSyncCoordinatorTest,PoolSyncJobTest test
```

## F18.107 · 池 Token 顺序规则下沉到 VerifiedRoute（已完成，2026-12-29）

新增 `VerifiedRoute.settlementTokenIsToken0()`，将基于两个资产地址排序的 token0 规则放回已核验路由领域对象。`PoolSyncCoordinator` 不再复制地址比较逻辑，只消费路由计算结果。索引任务的 `settlementTokenIsToken0` 字段和解码行为没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRouteTest,PoolSyncCoordinatorTest,PoolSwapLogDecoderTest test
```

## F18.108 · 空池活动结果领域工厂化（已完成，2026-12-29）

新增 `PoolActivityResult.empty(source)`，统一封装没有可查询池时的空活动结果。`PoolActivityService` 不再直接拼装零区块、Epoch 时间、空列表和多个布尔哨兵值。正常索引结果和 API 响应结构没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolActivityResultTest,PoolActivityAdapterTest,PoolActivityServiceChainTimeTest test
```

## F18.109 · 索引执行器默认值集中化（已完成，2026-12-29）

将协调器线程数、协调器队列容量和 Worker 队列倍率从 `PoolIndexerConfiguration` 移到 `PoolIndexerDefaults`。配置类现在只负责 Bean 装配，索引模块的运行默认值集中在一个规则类中。线程池名称、容量和并发行为没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolSyncWorkerConcurrencyTest,PoolSyncCoordinatorTest,PoolSyncJobTest test
```

## F18.110 · 索引持久化单行更新契约集中化（已完成，2026-12-29）

新增 `PoolSyncPersistenceRules`，集中定义任务 claim 和 complete 必须影响一行的数据库契约。Worker 与事务持久化服务不再分别写死 `1`，避免数据库并发控制规则在不同层出现分叉。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolSyncWorkerConcurrencyTest,PoolSyncCoordinatorTest,PoolSyncJobTest test
```

## F18.111 · 活动索引状态语义化（已完成，2026-12-29）

新增 `PoolActivityResult.hasIndexedActivity()`，将“是否已经有索引活动”从 `PoolActivityAdapter` 对 `Instant.EPOCH` 的内部哨兵比较中解耦。适配层现在消费领域语义，Epoch 仍只作为空结果的内部表示。活动状态判断和 API 输出没有变化。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolActivityResultTest,PoolActivityAdapterTest,PoolActivityServiceChainTimeTest test
```

## F18.112 · RPC 默认值与协议边界分离（已完成，2026-12-29）

新增 `MarketRpcDefaults` 管理连接超时、请求超时和最大响应体大小。revert 数据长度上限归入 `MarketRpcLimits`，十六进制偶数字节校验复用 `AbiHexFormat.BYTE_HEX_LENGTH`。`MarketRpc` 现在只编排 HTTP 调用和协议解析，默认配置与协议边界分别有明确归属。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=MarketRpcTest,MarketRpcQuantityTest,MarketRpcLatestBlockTest,RpcPoolLogProviderTest test
```

## F18.113 · 链 ID 正数格式规则集中化（已完成，2026-12-29）

新增 `ChainIdFormat`，集中维护链 ID 的最小合法值和正数校验。目录、市场事件、报价路由、活动查询和池日志模型不再重复写 `chainId <= 0`。该规则只负责格式合法性，主网链 ID 的业务限定仍由各自领域规则维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=ChainIdFormatTest,PoolLogQueryTest,PoolSwapLogDecoderTest,QuoteRoutesServiceTest,PoolActivityServiceChainTimeTest test
```

## F18.114 · 小写 EVM 地址格式规则复用（已完成，2026-12-29）

新增 `EvmAddressFormat.isLowercaseAddress(...)`，复用到 `PoolIdentity` 和 `VerifiedRoute` 的池 ID、资产地址及 v4 hooks 校验。删除两个模块中重复的小写地址正则，现有地址大小写接受范围和 v3/v4 身份校验行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolIdentityTest,VerifiedRouteTest,VerifiedRoutesTest,QuoteRoutesControllerTest test
```

## F18.115 · 删除报价术语中的未使用样本资产（已完成，2026-12-29）

删除 `QuoteTerms` 中没有生产调用方的 `USDG` 和 `RBLX` 静态资产对象。它们原本让通用报价术语反向依赖 `V3Quoter` 和单一 RBLX 样本，但并未参与报价流程。报价输入、路由发现和 API 输出没有变化，通用领域模型的耦合更低。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=V3QuoteControllerTest,V4QuoteControllerTest,V3QuoterTest,V4QuoterTest,QuoteRoutesControllerTest test
```

## F18.116 · 活动窗口公开契约集中化（已完成，2026-12-29）

将池活动接口的支持窗口文案改为从 `PoolActivityWindow` 枚举动态生成，不再在 Service 中重复维护 `24h or 7d`。解析规则与错误提示现在共享同一组窗口定义；新增测试覆盖支持标签输出和非法窗口拒绝。未改变接口路径、默认窗口、时间范围或返回结构。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolActivityWindowTest,PoolActivityResultTest,PoolActivityAdapterTest,PoolActivityServiceChainTimeTest test
```

## F18.117 · Range Analysis 限制集中化（已完成，2026-12-29）

将价格输入最大位数从 `RangeAnalysisService` 私有常量移动到 `RangeAnalysisLimits`，并让最大时间窗口错误提示从同一 `Duration` 生成，不再重复写死 `seven days`。区块范围、价格格式、时间窗口和行数限制继续由同一限制类承载，现有校验边界和 API 响应保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下单元测试通过：

```sh
mvn -q -Dtest=RangeAnalysisTest,TimeRangeResolverTest test
```

`RangeAnalysisIT` 需要 `CATALOG_TEST_*` 数据库配置；本轮未将数据库连接失败误报为代码测试通过。

## F18.118 · 账户资格检查默认值解耦（已完成，2026-12-29）

新增 `AccountEligibilityDefaults`，集中维护远程资格检查的连接超时、请求超时和最大响应体大小。`AccountEligibility` 现在只保留资格检查行为和 HTTP 字段契约，不再把运行时默认值混在函数式接口中。调用路径、请求格式、错误状态和响应校验保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=MainnetExecutionControllerTest test
```

## F18.119 · HTTP 方案契约枚举化（已完成，2026-12-29）

新增 `HttpScheme` 枚举，统一 RPC endpoint、账户资格服务和本地 fork RPC 的 `http` / `https` 方案判断。删除三个模块中重复的方案字符串；HTTPS 资格服务仍只接受 HTTPS，本地 fork 仍只接受 HTTP localhost，RPC 公共 endpoint 仍接受 HTTP 或 HTTPS。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=HttpSchemeTest,MarketRpcTest,MainnetExecutionControllerTest,QuoteRoutesControllerTest test
```

## F18.120 · 报价器移除未使用池费率常量（已完成，2026-12-29）

删除 `V3Quoter.FEE` 和 `V4Quoter.FEE`。生产报价路径本来就从 `VerifiedRoute.feePips()` 读取已核验路由参数；测试也改为从同一路由注册表读取 fee，不再让 Quoter 类保留单一样本池的重复配置。未改变 calldata、报价结果或路由校验行为。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=V3QuoterTest,V4QuoterTest,V3QuoteControllerTest,V4QuoteControllerTest,QuoteRoutesControllerTest test
```

## F18.121 · 协议 wire name 复用枚举定义（已完成，2026-12-29）

`RequestFields` 不再单独维护 `v[34]` 正则，而是复用 `UniswapProtocol.isWireName(...)`。协议枚举现在是 `v3` / `v4` wire name 的唯一维护位置，新增协议时请求日志格式校验不会悄悄落后。新增测试覆盖合法 `v4` 与非法 `v5` 的日志字段处理，现有 API 请求日志边界保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=RequestFieldsTest,QuoteRoutesControllerTest,VerifiedRouteTest,VerifiedRoutesTest test
```

## F18.122 · 共享 RPC 环境键集中化（已完成，2026-12-29）

新增 `MarketRpcEnvironment.ROBINHOOD_RPC_URL`，供 Spring 交易配置和池索引 CLI 共同使用。删除两个调用方中重复的环境变量字符串；缺少配置时的错误信息也从同一键名生成，避免服务启动和 CLI 扫描对同一 RPC 配置发生漂移。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=QuoteRoutesControllerTest,MainnetExecutionControllerTest test
```

`PoolScannerIT` 需要 `CATALOG_TEST_SERVER_URL` 指向隔离 MySQL；本轮数据库集成测试因缺少该环境变量未执行成功。

## F18.123 · uint256 十进制边界归属 ABI 限制（已完成，2026-12-29）

将 API 请求日志中的 `78` 位整数输入上限归入 `AbiIntegerLimits.UINT256_MAX_DECIMAL_DIGITS`，删除 `RequestFields` 私有重复常量。该值表达的是 EVM `uint256` 的十进制表示边界，不再由日志格式模块单独解释；请求字段的脱敏行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=RequestFieldsTest,QuoteTermsTest,V3QuoteControllerTest,V4QuoteControllerTest test
```

## F18.124 · 池活动默认窗口集中化（已完成，2026-12-29）

新增 `PoolActivityDefaults.DEFAULT_WINDOW_LABEL`，让 Controller 的 Spring 注解默认值和 `PoolActivityWindow.DAY` 共享同一编译期常量。删除重复的 `24h` 默认窗口文字，接口默认仍为 24 小时，支持窗口解析和响应结构不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolActivityWindowTest,PoolActivityAdapterTest,PoolActivityServiceChainTimeTest,PoolActivityServiceRecentCoverageTest test
```

## F18.125 · 数据库环境键命名化（已完成，2026-12-29）

将 `ProjectDatabase` 中的 `CATALOG_DB_URL`、`CATALOG_DB_USER` 和 `CATALOG_DB_PASSWORD` 收敛为命名常量。环境变量名称、MySQL 数据源创建方式和 schema 选择均保持不变；本次只消除数据库连接入口的裸字符串。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.126 · SEC filing archive URL 命名化（已完成，2026-12-29）

将 `MarketEventService` 中直接拼接的 SEC filing archive URL 模板收敛为 `SEC_FILING_URL_TEMPLATE` 常量。CIK、accession 清洗规则、事件来源 URL 和事件标题均保持不变；本次只明确外部数据源 URL 的归属。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.127 · 空活动 bucket 计数命名化（已完成，2026-12-29）

将 `PoolActivityAdapter` 初始化空 bucket 时直接写入的 `0` 收敛为 `PoolActivityFormats.ZERO_SWAP_COUNT`，与同模块的 `ZERO_RAW_AMOUNT` 保持同一领域归属。空活动结果、覆盖判断和序列化输出保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolActivityAdapterTest,PoolActivitySnapshotTest,PoolActivityResultTest test
```

## F18.128 · 活动快照零交易判断复用领域常量（已完成，2026-12-29）

将 `PoolActivitySnapshot` 中的 `count >= 0`、`count > 0` 和 `count == 0` 判断统一改为使用 `PoolActivityFormats.ZERO_SWAP_COUNT`。空 bucket 的校验、覆盖缺口处理和有交易 bucket 的筛选逻辑保持不变；没有触碰静态快照时间或未索引区块语义。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolActivityAdapterTest,PoolActivitySnapshotTest,PoolActivityResultTest test
```

## F18.129 · 区块高度格式规则集中化（已完成，2026-12-29）

新增 `BlockNumberFormat`，统一非负区块高度规则，并复用到活动结果、v3 RPC 适配器、池账本、池扫描器、范围分析和 swap index Controller。区块区间大小限制、`Long.MAX_VALUE` 防护和连续区块算法仍由原模块负责，没有把不同业务规则混成一个限制类。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下单元测试通过：

```sh
mvn -q -Dtest=BlockNumberFormatTest,PoolActivityResultTest,RangeAnalysisTest test
```

`PoolScannerIT` 与 `SwapIndexControllerIT` 仍需要隔离 MySQL 环境变量，本轮未将其数据库前置失败计入代码测试通过。

## F18.130 · 报价诊断协议前缀复用枚举（已完成，2026-12-29）

`V3QuoteService` 和 `V4QuoteService` 的诊断路径不再直接写 `v3` / `v4`，统一从 `UniswapProtocol` 的 wire name 生成。两种协议各自的错误码、状态码和错误处理流程保持独立，只有重复的协议前缀来源被收敛。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=V3QuoteControllerTest,V4QuoteControllerTest,V3QuoterTest,V4QuoterTest,QuoteRoutesControllerTest test
```

## F18.131 · 池活动状态决策解耦（已完成，2026-12-29）

新增 `PoolActivityStatusResolver`，将 `PoolActivityAdapter` 中的空结果、同步中、过期和可用状态转换规则独立出来。Adapter 现在只负责校验、聚合和覆盖计算；状态决策由具体 Resolver 负责。新增测试覆盖无索引活动、最近窗口待处理/未完成、完整覆盖、覆盖缺口和过期结果，接口输出保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolActivityStatusResolverTest,PoolActivityAdapterTest,PoolActivitySnapshotTest,PoolActivityResultTest test
```

## F18.132 · SQLState 格式规则集中化（已完成，2026-12-29）

新增 `SqlStateFormat`，统一 `ApiErrors` 和 `CliDiagnostics` 对 SQLState 的五位大写字母/数字格式校验。HTTP 错误诊断和 CLI 诊断仍然对非法 SQLState 显示 `unknown`，但不再各自维护一份正则。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=SqlStateFormatTest,CliDiagnosticsTest test
```

## F18.133 · 范围分析超限探测上限命名化（已完成，2026-12-29）

新增 `RangeAnalysisLimits.MAX_ROWS_PROBE`，明确表示查询时为识别超出 `MAX_ROWS` 而额外读取的一行。`RangeAnalysisService` 不再直接写 `MAX_ROWS + 1`，行数限制和数据库读取上限的关系由限制类统一维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=RangeAnalysisTest,TimeRangeResolverTest test
```

## F18.134 · 账户资格检查实现边界清晰化（已完成，2026-12-29）

将账户资格检查从“接口静态方法 + lambda”拆为三个明确边界：`AccountEligibility` 只声明行为，`RemoteAccountEligibility` 负责 HTTP 调用、JSON 校验和异常映射，`AccountEligibilityConfiguration` 负责环境配置与实例创建。这样接口拥有清晰的生产实现，且连接默认值、HTTPS 约束和调用方行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=MainnetExecutionControllerTest,QuoteRoutesControllerTest test
```

## F18.135 · RPC 数量非负边界复用链上区块规则（已完成，2026-12-29）

`MarketRpc.quantity(long)` 不再直接维护负数判断，统一复用 `BlockNumberFormat` 的非负链上高度规则。RPC 数量编码的输出、异常类型和错误消息保持不变，避免 RPC、池扫描和活动索引对同一边界分别实现。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=MarketRpcQuantityTest,BlockNumberFormatTest test
```

直接在当前工作区运行测试仍会被既有 `AssetHomepageFundIdentityPresentationTest` 编译错误阻断；该错误与本切片无关，未修改相关文件。

## F18.136 · 池活动扫描段边界策略复用（已完成，2026-12-29）

`PoolSyncCoordinator` 的历史回填和最近窗口扫描统一复用扫描段结束点与下一段起点计算。区块分段的边界规则只保留在 `scanRangeEnd` 和 `nextScanStart`，两类任务的任务类型、时间窗口、入队顺序和扫描范围保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolSyncCoordinatorTest test
```

## F18.137 · 池账本追加入口复用区块高度规则（已完成，2026-12-29）

`PoolLedger.Session.append` 不再直接实现负区块高度判断，统一复用 `BlockNumberFormat`。账本追加、报告查询和池扫描现在共享同一条非负区块高度规则，原有异常消息和事务行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.138 · 区块时间戳格式规则集中化（已完成，2026-12-29）

新增 `UnixTimestampFormat`，统一表达链上区块时间戳必须是非负 Unix 秒。`PoolLedger.Session.append` 复用该规则，空时间戳仍按原有错误处理；区块高度和区块时间戳的领域边界不再直接散落在账本代码中。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=UnixTimestampFormatTest,BlockNumberFormatTest test
```

## F18.139 · RPC 日志查询复用区块范围规则（已完成，2026-12-29）

`PoolLogQuery` 不再直接判断 `fromBlock < 0`，统一复用 `BlockNumberFormat` 的非负区块高度规则。新增构造校验测试，确认区块 0 仍然有效、负起始区块被拒绝。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolLogQueryTest,BlockNumberFormatTest test
```

## F18.140 · 池账本锁更新不变量集中化（已完成，2026-12-29）

`PoolLedger` 获取和释放写锁时重复实现的单行更新校验已收敛到 `requireLockUpdate`。锁生命周期的数据库不变量只有一个维护点，SQL、事务边界和失败异常保持不变；没有新增无实际调用方的接口或抽象层。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.141 · 索引任务上下文解耦（已完成，2026-12-29）

`PoolSyncCoordinator` 新增私有 `ScanContext`，集中负责将已核验路线转换为待索引 `PoolSyncJob`。历史回填与最近窗口任务不再重复展开协议、池、Token 和结算币方向字段；任务内容、扫描范围、窗口和入队顺序保持不变。该抽象只存在于真实调用方内部，没有扩大公共 API。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolSyncCoordinatorTest test
```

## F18.142 · v3/v4 Swap ABI 解码共享边界（已完成，2026-12-29）

新增包内 `SwapLogEncoding`，承载 v3 和 v4 共同使用的 Swap payload 解码、ABI word 读取和绝对数量转换。`UniswapV4SwapLogDecoder` 不再依赖 `UniswapV3SwapLogDecoder` 的静态工具；两个协议解码器只保留各自的事件校验和字段解释。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolSwapLogDecoderTest,RpcPoolLogProviderTest test
```

## F18.143 · Quoter ABI word 读取统一（已完成，2026-12-29）

`AbiHexFormat` 新增 `wordAt`，统一读取无 `0x` 前缀 ABI payload 中的固定宽度 word。v3 和 v4 Quoter 都先完成各自的响应校验，再复用同一读取规则；删除两份重复的 `abiWord` 实现，保持报价结果和错误行为不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=AbiHexFormatTest,V3QuoterTest,V4QuoterTest test
```

## F18.144 · 报价诊断协议前缀完全派生化（已完成，2026-12-29）

v3/v4 报价服务的 `minimum_output.rounded_zero` 诊断不再硬编码协议前缀，统一从 `UniswapProtocol.wireName()` 派生。诊断文本保持现有输出不变，后续协议命名调整只需修改枚举来源。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=V3QuoterTest,V4QuoterTest,V3QuoteControllerTest,V4QuoteControllerTest test
```

## F18.145 · 协议部署元数据与适配器解耦（已完成，2026-12-29）

将 v3/v4 的 Quoter、v4 PoolManager 和默认 hooks 地址收敛到 `UniswapProtocol` 元数据。`VerifiedRoute`、`V4QuoteService` 和 `RpcPoolLogProvider` 不再依赖具体 Quoter 类读取部署常量；Quoter 类保留兼容别名供现有测试和固定样本使用，真实调用方依赖协议枚举。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRoutesTest,QuoteRoutesControllerTest,V3QuoterTest,V4QuoterTest test
```

## F18.146 · 执行锚点复用 RPC 数量编码（已完成，2026-12-29）

`ExecutionPlans` 删除重复的 `quantityHex`，执行锚点查询直接复用 `MarketRpc.quantity`。区块高度的编码和非负校验现在来自同一处，避免执行路径绕过 RPC 数量边界规则。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=MainnetExecutionControllerTest,QuoteRoutesControllerTest test
```

## F18.147 · 协议报价策略注册表（已完成，2026-12-29）

新增 `ProtocolQuoteService` 和 `QuoteServiceRegistry`，将 v3/v4 报价服务作为真实策略实现按 `UniswapProtocol` 注册。`ExecutionPlans`、主网执行和 Fork 执行不再通过 `v3 ? ... : v4 ...` 直接选择报价器；生产 Spring 配置注入统一 registry，旧构造器和包内工厂方法保留为兼容委托。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRoutesTest,MainnetExecutionControllerTest,QuoteRoutesControllerTest,V3QuoteControllerTest,V4QuoteControllerTest test
```

## F18.148 · 报价策略旧入口清理（已完成，2026-12-29）

完成报价策略注册表迁移后，删除 `ExecutionPlans`、主网执行、Fork 执行和 Spring 配置中旧的 v3/v4 双参数入口。现有调用方和测试统一使用 `QuoteServiceRegistry`，后端只保留一套协议报价选择路径，避免兼容委托长期形成第二套架构。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRoutesTest,MainnetExecutionControllerTest,QuoteRoutesControllerTest,V3QuoteControllerTest,V4QuoteControllerTest test
```

## F18.149 · v3/v4 交易 calldata 策略化（已完成，2026-12-29）

将 `RouterCall` 中混合的 v3/v4 ABI 分支拆为 `V3SwapCallEncoder` 和 `V4SwapCallEncoder` 两个真实策略实现；共享的动态数组、bytes、address 和 word 编码收敛到 `RouterAbi`。`RouterCall` 只负责按 `UniswapProtocol` 选择编码器并组装交易外壳，协议特有 calldata 不再堆在一个方法中。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离工作区并排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRoutesTest,MainnetExecutionControllerTest,QuoteRoutesControllerTest test
```

## F18.150 · Router 部署元数据集中化（已完成，2026-12-29）

将 Uniswap v3/v4 Router 地址收敛到 `UniswapProtocol`，交易 calldata 编码器不再各自保存协议部署地址。`V3SwapCallEncoder` 和 `V4SwapCallEncoder` 统一从协议枚举读取 Router，部署元数据只有一个来源，后续切换网络或校正部署配置时不需要同步修改多个执行类。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRoutesTest,MainnetExecutionControllerTest,QuoteRoutesControllerTest test
```

## F18.151 · 交易授权 spender 策略化（已完成，2026-12-29）

将 v3 Router 和 v4 Permit2 的授权对象从 `ExecutionPlans` 的协议条件分支移入各自的 calldata 编码策略。`ProtocolSwapCallEncoder` 现在同时表达 Router 与 spender，`RouterCall` 统一解析，Permit2 地址集中在 `UniswapProtocol`，执行计划不再直接持有协议特例。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRoutesTest,MainnetExecutionControllerTest,QuoteRoutesControllerTest test
```

## F18.152 · v3 Factory 部署元数据集中化（已完成，2026-12-29）

将 v3 Factory 地址从 `V3Quoter` 收敛到 `UniswapProtocol`，与 v3/v4 Quoter、Router、PoolManager 和 hooks 的部署元数据保持同一来源。v4 访问 Factory 时会明确报告未配置，而不是复用或猜测 v3 地址。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRoutesTest,MainnetExecutionControllerTest,QuoteRoutesControllerTest test
```

## F18.154 · 活动窗口桶约束常量化（已完成，2026-12-29）

将池活动查询中的最小桶秒数和最大桶数量提取到 `PoolActivityDefaults`，`PoolActivityQuery` 与 `PoolActivityAdapter` 复用同一组边界规则。窗口拆分的校验语义保持不变，但不再在不同层重复表达裸数字。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试后，以下测试通过：

```sh
mvn -q -Dtest=PoolActivityAdapterTest,PoolActivitySnapshotTest,PoolActivityServiceRecentCoverageTest,PoolActivityWindowTest test
```

## F18.155 · 报价执行策略统一（已完成，2026-12-29）

新增 `QuoteExecutionPolicy` 作为主网和本地 Fork 共用的报价执行策略值对象，统一校验 TTL 与最大区块差。`MainnetExecutionService` 和 `ForkExecutionService` 不再各自重复保存和校验同一组策略字段，配置层也复用统一构造路径。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=MainnetExecutionControllerTest,VerifiedRoutesTest,QuoteRoutesControllerTest test
```

## F18.156 · 执行计划复用报价策略对象（已完成，2026-12-29）

`ExecutionPlans` 不再接收彼此独立的 `ttlSeconds` 与 `maxBlockLag` 参数，而是直接接收 `QuoteExecutionPolicy`。主网、Fork 和测试调用方共享同一个已校验策略对象，避免执行计划边界在调用链中被拆散或重复传递。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=MainnetExecutionControllerTest,VerifiedRoutesTest,QuoteRoutesControllerTest test
```

## F18.157 · 最小可成交数量规则集中化（已完成，2026-12-29）

将 v3/v4 报价服务中重复的“滑点后最小输出不能舍入为零”判断收敛到 `QuoteTerms.minimumOutputOrThrow(...)`。金额计算、零输出保护和稳定 API 错误现在只有一个维护位置，两个协议服务保留各自的报价器与响应结构。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=V3QuoteControllerTest,V4QuoteControllerTest,QuoteRoutesControllerTest,V3QuoterTest,V4QuoterTest test
```

## F18.158 · 报价依赖错误映射集中化（已完成，2026-12-29）

新增 `QuoteFailures`，统一 v3/v4 报价服务对“RPC 未配置”和“报价源不可用”的 API 错误映射。协议服务仍保留各自的池不支持和流动性不足语义，只有真正共享的依赖故障规则被提取，避免错误码、HTTP 状态和诊断格式漂移。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=V3QuoteControllerTest,V4QuoteControllerTest,QuoteRoutesControllerTest,V3QuoterTest,V4QuoterTest test
```

## F18.159 · EVM 零地址规则集中化（已完成，2026-12-29）

将执行计划中重复构造的零地址哨兵收敛到 `EvmAddressFormat.ZERO_ADDRESS`，并新增 `isZeroAddress(...)`。账户校验不再直接拼接地址字符串，EVM 地址格式模块成为零地址语义的唯一维护位置。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=EvmAddressFormatTest,MainnetExecutionControllerTest,VerifiedRoutesTest test
```

## F18.160 · RPC 数量编码统一复用（已完成，2026-12-29）

清理 `UniswapV3PoolRpc` 和主网执行校验中直接拼接 `0x` + 十六进制区块高度的逻辑，统一复用 `MarketRpc.quantity(...)`。所有 RPC 区块数量参数现在共享非负校验和编码规则，避免不同调用路径产生格式漂移。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=PoolRpcTest,MainnetExecutionControllerTest,VerifiedRoutesTest test
```

## F18.161 · EVM quantity 编码值对象化（已完成，2026-12-29）

新增 `EvmQuantityFormat`，统一 EVM JSON-RPC quantity 的非负校验、十六进制编码和零 quantity 常量。`MarketRpc.quantity(...)` 与交易 calldata 外壳的 native value 现在共享同一格式边界，避免在不同层重复拼接 `0x0` 或 `Long.toHexString(...)`。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=EvmQuantityFormatTest,PoolRpcTest,MainnetExecutionControllerTest,VerifiedRoutesTest test
```

## F18.162 · Router ABI 零值与布尔编码集中化（已完成，2026-12-29）

在 `RouterAbi` 中新增 `zeroWord()` 和 `booleanWord(...)`，v3/v4 calldata 编码器不再分别定义零值与 `0/1` 布尔编码常量。ABI word 的基础编码规则集中在同一适配层，协议策略只保留真正协议特有的 selector、offset 和 command 定义。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=VerifiedRoutesTest,MainnetExecutionControllerTest,QuoteRoutesControllerTest test
```

## F18.163 · 池日志过滤布局枚举化（已完成，2026-12-29）

将 `RpcPoolLogProvider` 中 v3/v4 日志格式的两个布尔字段替换为 `AddressMode` 与 `PoolTopicMode` 枚举。现在池地址来源和 topics 布局都以明确的领域名称表达，避免 `true/false` 参数顺序成为协议配置的隐式约定；同时删除了仅转发 `MarketRpc.quantity` 的冗余方法。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

隔离副本中排除已有资产首页测试，并使用不依赖外部 MySQL 的聚焦测试：

```sh
mvn -q -Dtest=PoolRpcTest,MainnetExecutionControllerTest,VerifiedRoutesTest test
```

## F18.164 · 池协议日志适配器注册表（已完成，2026-12-29）

新增 `PoolLogRegistry`，将 v3/v4 的日志 decoder 与过滤布局放入同一个协议定义。`RpcPoolLogProvider` 和 `PoolSyncWorker` 不再各自维护协议注册表，新增协议时只需在一个适配器注册位置补齐 decoder 与日志格式，避免索引查询和异步解码的协议集合发生漂移。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=PoolRpcTest,PoolSwapLogDecoderTest,PoolSyncWorkerConcurrencyTest,MainnetExecutionControllerTest test
```

## F18.165 · 索引任务 checkpoint 策略枚举化（已完成，2026-12-29）

将 `PoolSyncPersistenceService` 中“RECENT 任务不写 checkpoint”的协议分支收敛到 `PoolSyncJobType.persistsCheckpoint()`。任务类型现在直接声明自己的持久化策略，新增任务类型时不会依赖服务层记住某个特殊枚举值。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=PoolSyncJobTest,PoolSyncWorkerConcurrencyTest,PoolRpcTest test
```

## F18.166 · 索引失败状态转换枚举化（已完成，2026-12-29）

将 `PoolSyncWorker` 中的重试状态条件收敛到 `PoolSyncJobStatus.afterFailure(...)`。失败次数到达上限时进入 `FAILED`，否则进入 `RETRY_WAIT`，这一状态机规则现在由状态枚举维护并具备边界测试，Worker 只负责执行副作用。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=PoolSyncJobTest,PoolSyncWorkerConcurrencyTest,PoolRpcTest test
```

## F18.167 · 索引持久化行数规则集中化（已完成，2026-12-29）

将 claim 和 complete 的单行更新判断统一收敛到 `PoolSyncPersistenceRules.isExpectedSingleRowUpdate(...)`。Worker 与持久化服务不再分别比较数据库返回值，数据库并发控制的行数约束只有一个维护位置。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

在隔离副本中排除已有资产首页测试，并补齐测试所需的项目快照后，以下测试通过：

```sh
mvn -q -Dtest=PoolSyncPersistenceRulesTest,PoolSyncJobTest,PoolSyncWorkerConcurrencyTest,PoolRpcTest test
```

## F18.168 · MyBatis 索引状态枚举化（已完成，2026-12-29）

将 `PoolSyncJobRepository.xml` 中的任务状态和任务类型字符串改为绑定 `PoolSyncJobStatus`、`PoolSyncJobType` 枚举值。claim、findClaimable、complete、fail 的 SQL 不再直接维护 `PENDING`、`RUNNING`、`RECENT` 等状态字面量，数据库查询规则与 Java 状态模型保持单一来源。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析 `PoolSyncJobRepository.xml`，确认全部 mapper statement 可以正常加载；隔离副本中的索引聚焦测试也通过：

```sh
mvn -q -Dtest=PoolSyncPersistenceRulesTest,PoolSyncJobTest,PoolSyncWorkerConcurrencyTest,PoolRpcTest test
```

## F18.169 · 索引任务优先级排序语义化（已完成，2026-12-29）

将 `PoolSyncJobRepository.xml` 中 `CASE ... THEN 0/1/2` 的任务排序改为 MySQL `FIELD(...)`，排序顺序直接绑定 `PoolSyncJobType.RECENT`、`INCREMENTAL`、`BACKFILL` 枚举值。SQL 不再维护匿名数字优先级，任务调度顺序由明确的任务类型列表表达。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析 mapper，确认 7 个 statement 正常加载；隔离副本中的索引测试通过：

```sh
mvn -q -Dtest=PoolSyncPersistenceRulesTest,PoolSyncJobTest,PoolSyncWorkerConcurrencyTest test
```

## F18.170 · 索引 claim 条件片段化（已完成，2026-12-29）

将 `PoolSyncJobRepository.xml` 中 `findClaimable` 和 `claim` 重复的 `next_attempt_at`、任务状态及租约过期条件提取为 `claimableCondition` SQL 片段。两个查询路径现在共享同一套 lease 可领取规则，避免并发状态边界发生漂移；查询使用 MyBatis `<where>` 自动处理片段前导 `AND`，不再依赖 `WHERE 1 = 1`。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析 `PoolSyncJobRepository.xml`，确认 7 个 mapper statement 正常加载。

## F18.171 · 索引失败重试序列封装（已完成，2026-12-29）

将 `PoolSyncWorker` 中直接维护的 `attemptCount + 1` 收敛到 `PoolSyncJob.nextAttemptCount()`。任务对象现在负责表达重试序列的推进规则，Worker 只组合失败状态和持久化副作用，避免在执行层重复解释任务状态字段。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
mvn -q -Dtest=PoolSyncJobTest,PoolSyncWorkerConcurrencyTest -Dsurefire.failIfNoSpecifiedTests=false test
```

聚焦测试在隔离副本中执行，以排除工作区已有资产首页测试编译错误。

## F18.172 · 索引失败重试决策值对象化（已完成，2026-12-29）

新增 `PoolSyncFailure` 不可变值对象，统一表达任务失败后的状态、尝试次数和下一次执行时间。`PoolSyncWorker` 不再分别计算重试状态和调度时间，只负责调用失败策略并持久化结果；重试规则集中在领域边界，便于后续替换退避策略而不扩散到 Worker。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
mvn -q -Dtest=PoolSyncJobTest,PoolSyncWorkerConcurrencyTest -Dsurefire.failIfNoSpecifiedTests=false test
```

聚焦测试在隔离副本中执行，以排除工作区已有资产首页测试编译错误。

## F18.173 · Quoter 资产参数泛化（已完成，2026-12-29）

移除 `V3Quoter`、`V4Quoter` 中只服务 RBLX/USDG 样本的生产常量和 `quote(boolean, amount)` 入口。Quoter 现在统一要求调用方传入已核验的 `VerifiedRoute`，资产、池、v4 PoolId、tick spacing 和 hooks 均来自路由或协议枚举；RBLX/USDG 仅保留在测试 fixture 中。`IndexedPool` 的历史默认池地址也迁移到 pool-index 默认配置，避免 Quoter 反向承担演示资产职责。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
mvn -q -Dtest=V3QuoterTest,V4QuoterTest,V3QuoteControllerTest,V4QuoteControllerTest,QuoteRoutesControllerTest,VerifiedRoutesTest -Dsurefire.failIfNoSpecifiedTests=false test
```

聚焦测试在隔离副本中执行，以排除工作区已有资产首页测试编译错误。

## F18.174 · 活动覆盖查询复用任务类型枚举（已完成，2026-12-29）

将 `PoolActivityRepository.xml` 中直接写入的 `job_type = 'RECENT'` 改为 MyBatis `<bind>` 引用 `PoolSyncJobType.RECENT`。活动覆盖查询不再重复维护任务类型字符串，索引任务类型的唯一来源保持在 Java 枚举中。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析 `PoolActivityRepository.xml`，确认 3 个 mapper statement 正常加载。

## F18.175 · 资产审核队列排序枚举化（已完成，2026-12-29）

将 `AssetPresentationReviewMapper.xml` 中 `DRAFT/REJECTED/APPROVED/RETIRED` 的匿名 `CASE ... THEN 1/2/3/4/5` 排序改为 `FIELD(...)`，并通过 MyBatis `<bind>` 引用 `AssetPresentation.ReviewStatus` 枚举。审核队列的状态优先级不再由 SQL 维护重复字符串和数字。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析 `AssetPresentationReviewMapper.xml`，确认 5 个 mapper statement 正常加载。

## F18.176 · 目录映射缺省状态枚举化（已完成，2026-12-29）

将 `CatalogMapper.xml` 中 security master 缺失时的 `COALESCE(..., 'REVIEW_REQUIRED')` 改为 MyBatis `<bind>` 引用 `SecurityMaster.QualityStatus.REVIEW_REQUIRED`。目录查询返回的缺省映射状态与 Java 领域枚举保持单一来源。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析 `CatalogMapper.xml`，确认 6 个 mapper statement 正常加载。

## F18.177 · 财务覆盖状态枚举化（已完成，2026-12-29）

将 `FinancialCoverageMapper.xml` 中证券、基金和财报指标的 `UNAVAILABLE`、`VERIFIED` 字符串改为 MyBatis `<bind>` 引用领域枚举。财务覆盖报告的缺省状态和已验证指标统计不再与 Java 状态模型重复维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析 `FinancialCoverageMapper.xml`，确认 1 个 mapper statement 正常加载。

## F18.178 · 资产覆盖统计状态枚举化（已完成，2026-12-29）

将 `AssetCoverageMapper.xml` 中品牌资料、公司资料和财报指标统计所使用的 `VERIFIED`、`APPROVED`、`CURATED` 条件改为 MyBatis `<bind>` 引用对应领域枚举。首页覆盖率统计不再通过 SQL 字符串重复维护状态定义。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析 `AssetCoverageMapper.xml`，确认 1 个 mapper statement 正常加载。

## F18.179 · 运营审核状态查询枚举化（已完成，2026-12-29）

将 `AssetPresentationMapper.xml` 和 `SecurityMasterReviewMapper.xml` 中的 `APPROVED`、`PENDING`、`REJECTED`、`RETIRED` 字符串及匿名排序数字改为 MyBatis `<bind>` 引用各自领域枚举，并使用 `FIELD(...)` 表达审核队列优先级。品牌资料审核和证券主数据审核不再在 SQL 中重复定义状态规则。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析两个 mapper，确认分别加载 6 个和 10 个 statement。

## F18.180 · 目录精确匹配排序简化（已完成，2026-12-29）

将 `CatalogMapper.xml` 搜索中的 `CASE WHEN ... THEN 0 ELSE 1` 精确 ticker 排序改为布尔匹配降序。搜索优先级仍保持“精确 ticker 优先”，但不再维护匿名排序数字；聚合统计中的 0/1 保留为 SQL 聚合语义，不做无收益抽象。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

额外使用 MyBatis `XMLMapperBuilder` 解析 `CatalogMapper.xml`，确认 6 个 mapper statement 正常加载。

## F18.181 · Router ABI 布尔编码常量化（已完成，2026-12-29）

将 `RouterAbi.booleanWord(...)` 中直接写入的 ABI `1/0` 改为命名的 `ABI_TRUE`、`ABI_FALSE` 常量。交易 calldata 编码保持不变，协议布尔值不再以匿名数字存在。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.182 · 交易路由编码器解析集中化（已完成，2026-12-29）

将 `RouterCall` 中 `spender` 和 `swap` 两条路径重复的协议 encoder 查找与 unsupported 分支提取为单一 `encoder(UniswapProtocol)` 方法。v3/v4 路由注册表和错误行为现在只有一个维护位置，交易构造逻辑更简洁。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.183 · ABI 零 word 编码集中化（已完成，2026-12-29）

在 `AbiHexFormat` 增加 `zeroWord()`，并迁移 Router、v3 Quoter、v4 Quoter 的 ABI 零 word 编码调用。协议层不再分别使用 `BigInteger.ZERO` 或 `word(0)` 拼接相同的 32-byte 零值，编码行为保持一致。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
mvn -q -Dtest=V3QuoterTest,V4QuoterTest,VerifiedRoutesTest,MainnetExecutionControllerTest -Dsurefire.failIfNoSpecifiedTests=false test
```

## F18.184 · 报价服务注册表协议解耦（已完成，2026-12-29）

为 `QuoteServiceRegistry` 增加基于 `Map<UniswapProtocol, ProtocolQuoteService>` 的通用注册入口，Spring 配置不再把 registry 实现绑定到具体 v3/v4 构造器。旧构造器保留并委托到通用入口，兼容现有调用方；无服务的测试场景改用空注册表表达，避免使用 null 伪造依赖。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
mvn -q -Dtest=VerifiedRoutesTest,MainnetExecutionControllerTest -Dsurefire.failIfNoSpecifiedTests=false test
```

## F18.185 · 池索引区块边界语义集中化（已完成，2026-12-29）

新增 `PoolBlockBoundaries`，集中表达池索引中的相邻区块、区块范围上界和无界结束值。`PoolScanner` 的连续扫描、重组回退和范围校验，以及 `PoolLedger` 的 tip 扩展、缺口计算不再各自维护裸的 `+ 1`、`- 1` 和 `Long.MAX_VALUE`。区块边界规则只有一个维护位置，扫描和缺口结果保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

新增 `PoolBlockBoundariesTest` 覆盖前后区块计算和无界结束值判断。完整 Maven 测试当前仍被工作区既有的 `AssetHomepageFundIdentityPresentationTest` 类型错误阻断，未将该用户改动纳入本 feature。

## F18.186 · 区块边界工具上移到链编号领域（已完成，2026-12-29）

将池索引专属的 `PoolBlockBoundaries` 收敛到已有的 `BlockNumberFormat`。新增 `after`、`before`、`isUnbounded` 和区块距离常量后，`PoolScanner`、`PoolLedger`、`TimeRangeResolver` 及区间分析缺口计算统一复用链编号规则，删除重复的池索引边界工具，避免跨模块出现多套相邻区块语义。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

`BlockNumberFormatTest` 新增相邻区块和无界结束值行为覆盖。完整测试仍受工作区既有 `AssetHomepageFundIdentityPresentationTest` 类型错误影响，未修改该用户改动。

## F18.187 · 活动索引哨兵值语义化（已完成，2026-12-29）

将池活动索引中的“未索引区块”“未观测时间”“无覆盖范围”和“未扫描时间”等哨兵值集中到 `PoolActivityDefaults`。`PoolActivityService`、`PoolActivityResult` 不再直接混用 `0L`、`Instant.EPOCH`、`Long.MAX_VALUE`、`Long.MIN_VALUE` 和 `Instant.MIN`；跨区块推进统一复用 `BlockNumberFormat.after(...)`。这些值仍保持原有 API 结果，但其业务含义现在有命名且只有一处维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

更新 `PoolActivityResultTest` 断言命名哨兵值。完整测试仍受工作区已有资产首页测试的类型错误阻断，未修改该无关问题。

## F18.188 · 同步调度复用链区块边界规则（已完成，2026-12-29）

将 `PoolSyncCoordinator` 中重复维护的 `BLOCK_INCREMENT` 和 `BLOCK_RANGE_END_OFFSET` 删除。扫描范围切分、checkpoint 后续扫描起点、最近窗口二分查找和 cutoff 后首个可扫描区块统一复用 `BlockNumberFormat.BLOCK_DISTANCE` 与 `BlockNumberFormat.after(...)`，索引调度不再拥有第二套区块递进规则。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.189 · 索引重试序列常量化（已完成，2026-12-29）

将 `PoolSyncJob.nextAttemptCount()` 中的重试次数递进值提取为 `ATTEMPT_INCREMENT`，与 `INITIAL_ATTEMPT_COUNT` 一起维护索引任务的重试序列规则。普通循环下标没有被强行抽象，避免把正常的集合遍历写成难读的常量组合。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.190 · eth_getBlockByNumber 参数封装（已完成，2026-12-29）

新增 `MarketRpc.blockByNumberParams(...)`，集中构造 `eth_getBlockByNumber` 的参数数组，并以命名的 `TRANSACTION_HASHES_ONLY` 表达第二个布尔参数。活动索引、交易执行、报价锚定、池 RPC 和最新区块读取不再重复写 `.add(false)`，RPC 协议细节只有一个维护位置。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

`MarketRpcLatestBlockTest` 新增参数构造行为断言。

## F18.191 · 静态活动快照复用未索引区块语义（已完成，2026-12-29）

将 `PoolActivitySnapshot` 输出中的 `Long.toString(0L)` 改为复用 `PoolActivityDefaults.NO_INDEXED_BLOCK`。静态快照和 RPC 索引结果现在共享同一个“没有索引区块”的领域哨兵定义，未改动静态快照的时间窗口计算和外部响应结构。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.192 · 区间交易腿符号规则命名化（已完成，2026-12-29）

将 `RangeAnalysisService` 中代表“交易两条腿必须符号相反”的 `-1` 提取为 `OPPOSITE_SIGN_PRODUCT`。区间分析的成交有效性规则现在直接表达业务含义，未改变成交分类和价格计算行为。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.193 · 报价执行策略下限命名化（已完成，2026-12-29）

将 `QuoteExecutionPolicy` 中报价 TTL 和允许块差的边界校验改为 `MIN_TTL_SECONDS`、`MIN_BLOCK_LAG` 命名常量。执行策略的配置下限不再通过匿名 `0` 表达，非法策略的判断行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.194 · Catalog CLI 持久化装配上下文集中化（已完成，2026-12-29）

新增 `CatalogCli.CliPersistence`，集中创建 CLI 命令共用的 `DataSource`、`SqlSessionFactory`、`SqlSessionTemplate` 和 `TransactionTemplate`。资产展示审核、基金身份同步、证券主数据审核、公司资料同步和财务同步不再分别重复装配同一持久化边界；每个命令仍按原有方式创建独立的短生命周期上下文，外部命令参数和业务调用保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.195 · Catalog CLI HTTP 依赖装配集中化（已完成，2026-12-29）

新增 `CatalogCli.CliHttp`，集中创建 CLI 外部同步命令共用的 `StandardEnvironment`、`ObjectMapper` 和带 SEC User-Agent 的 `WebClient.Builder`。基金身份、公司资料和 Company Facts 同步不再重复装配相同的第三方 HTTP 依赖；endpoint 仍由各自命令的配置键决定，供应商适配器和调用行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.196 · Catalog CLI 审计身份常量化（已完成，2026-12-29）

将 `CatalogCli` 中重复使用的 CLI 审计身份和审核原因提取为 `CLI_ACTOR`、`CLI_REVIEW_REASON`。资产审核、证券审核和财务覆盖记录继续使用相同的审计值，但不再在多个命令装配点重复维护字符串。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.197 · Catalog CLI 参数契约常量化（已完成，2026-12-29）

将 `CatalogCli` 命令分派中的裸参数数量 `1`、`2`、`5` 提取为 `COMMAND_ONLY_ARGUMENT_COUNT`、`COMMAND_WITH_FILE_ARGUMENT_COUNT`、`PRESENTATION_REVIEW_ARGUMENT_COUNT`。CLI 参数契约现在有明确名称，命令行为和 usage 文案保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.198 · RHJ 快照 CLI 参数契约常量化（已完成，2026-12-29）

将 `RhjSnapshot` 入口中的裸参数数量 `1` 提取为 `SNAPSHOT_FILE_ARGUMENT_COUNT`。快照文件 CLI 的参数契约现在使用命名常量表达，与 `CatalogCli` 的命令参数校验保持一致。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.199 · SEC 基金目录列契约常量化（已完成，2026-12-29）

将 `SecMutualFundReferenceApiClient` 的供应商 JSON 数组契约集中到 `MIN_REFERENCE_COLUMNS`、`REGISTRANT_CIK_COLUMN`、`SERIES_ID_COLUMN`、`CLASS_ID_COLUMN`、`TICKER_COLUMN`。SEC 基金目录字段顺序不再通过裸列下标维护，解析结果和缺失字段降级行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.200 · 基金身份匹配基数枚举化（已完成，2026-12-29）

新增 `MatchCardinality`，将基金身份候选的无匹配、唯一匹配和多匹配状态集中表达。`SecurityFundIdentitySyncService` 不再直接用 `matches.size() == 1` 或 `> 1` 驱动业务分支，唯一匹配才发布待审核身份，多匹配仍计入 ambiguous，无匹配仍计入 skipped。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.201 · 覆盖统计和活动桶缺省规则命名化（已完成，2026-12-29）

将 `AssetCoverageService` 的空计数以及 `PoolActivityAdapter` 的 Swap 计数递进、下一个桶偏移提取为命名常量。覆盖统计和活动桶聚合不再直接使用匿名 `0`、`1` 表达业务默认值，普通循环下标仍保持原样。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.202 · SEC 参考目录字段键集中化（已完成，2026-12-29）

将 SEC 公司目录和基金目录适配器中的外部 JSON 字段键提取为命名常量，包括 `cik_str`、`ticker`、`title` 和 `data`。供应商 schema 契约不再以裸字符串散落在解析逻辑中，解析结果和错误语义保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.203 · SEC submissions 字段契约集中化（待重新提交，2026-12-29）

已完成字段契约集中化的代码切片，但实现文件 `SecCompanySync.java` 是工作区原有的未跟踪文件，本次未将其纳入项目提交。待后续按精确文件范围重新提交后，才能将本项标记为已完成。

## F18.204 · 资产首页发行方冲突规则命名化（已完成，2026-12-29）

将资产首页中 SATS 发行方冲突判断使用的主网链 ID、目标 Token 地址、Strive CIK 和名称集合提取为命名常量，并复用 `RobinhoodChain.MAINNET_ID`。同时集中 CIK 与法定名称标准化逻辑，保持原有冲突识别和页面降级行为不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.205 · 活动数据新鲜度策略集中化（已完成，2026-12-29）

将活动数据的 `STALE_AFTER` 从快照解析类移动到 `PoolActivityDefaults`，由静态快照状态计算和索引结果状态计算共同复用同一新鲜度策略。没有改变 2 小时阈值、状态判定顺序或 API 输出。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.206 · SEC 刷新调度配置命名化（待重新提交，2026-12-29）

已完成调度配置命名化的代码切片，但实现文件 `SecCompanyRefresh.java` 是工作区原有的未跟踪文件，本次未将其纳入项目提交。待后续按精确文件范围重新提交后，才能将本项标记为已完成。

## F18.207 · 活动窗口刷新规则改用领域枚举（已完成，2026-12-29）

将 `PoolActivityService` 中通过小时数比较判断 24 小时窗口的逻辑改为直接接收并比较 `PoolActivityWindow.DAY`。删除 `PoolActivitySnapshot.HOURS_PER_DAY` 跨类暴露，刷新规则现在表达窗口语义而不是依赖数值相等。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.208 · SEC 候选匹配基数规则共享化（已完成，2026-12-29）

将公司证券候选同步和基金身份同步共用的匹配基数规则提取为 `MatchCardinality`，统一表达 `NONE`、`UNIQUE` 和 `MULTIPLE`。公司候选分支不再直接比较列表大小，并将唯一匹配与待审核结果构造拆成命名方法，保持原有状态和提示文案不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.209 · 运营审核单行写入契约命名化（已完成，2026-12-29）

将资产展示审核事务中“必须恰好更新一条当前状态并插入一条审核事件”的数据库写入契约提取为 `EXPECTED_SINGLE_ROW_COUNT`。事务边界、失败处理和审核事件历史行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.210 · 同步报告空结果工厂化（已完成，2026-12-29）

为公司证券候选同步报告和基金身份同步报告增加 `empty()` 工厂方法。目录快照缺失时由领域报告自身表达空结果，服务层不再依赖四个零值的构造参数顺序。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.211 · 活动窗口输入契约集中化（已完成，2026-12-29）

将活动窗口的周标签和最小正时长提取到 `PoolActivityDefaults`。`PoolActivityAdapter` 不再直接使用 `seconds <= 0` 判断窗口有效性，`PoolActivityWindow` 也不再内联周窗口公开标签，接口行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.212 · 后端重构验证边界记录（进行中，2026-12-29）

本轮后端生产代码已通过主代码编译和 `git diff --check`。完整 `mvn -q -f backend/pom.xml test` 当前不能完成测试编译，工作区原有的 `AssetHomepageFundIdentityPresentationTest.java` 在第 86 行存在 `String` 与 `SecurityFundIdentity.QualityStatus` 类型不匹配。该测试属于未提交的资产首页改动，本轮不修改、不纳入重构提交；因此不能声称完整测试通过。

## F18.213 · 活动服务依赖声明清理（已完成，2026-12-29）

统一 `PoolActivityService` 的 import 和类型引用，移除同一模块内的全限定类名写法。该切片只改善依赖可读性和代码简洁性，不改变活动查询、索引触发或状态判断行为。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.214 · SEC CIK HTTP 路径契约共享化（已完成，2026-12-29）

将 SEC submissions 与 Company Facts 客户端共用的 `/CIK` 路径前缀和 `.json` 后缀集中到 `SecHttpDefaults`。两个 HTTP 适配器现在使用同一份外部契约，URL 生成结果保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.215 · 请求日志字段契约集中化（已完成，2026-12-29）

将请求日志脱敏规则中的 `address` 和 `chainId` 字段名提取为命名常量，与其他查询和交易字段保持一致。脱敏匹配范围、日志输出和安全行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.216 · 索引启用配置值集中化（已完成，2026-12-29）

将 `POOL_INDEXER_ENABLED` 的 Spring 条件值 `true` 提取为 `PoolIndexerDefaults.ENABLED_VALUE`，由索引配置类和 Worker 共同复用。默认启用行为和环境变量覆盖行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.217 · 索引正数边界命名化（已完成，2026-12-29）

将索引模块的最小区块范围、最小 Worker 数和最小重试次数提取到 `PoolIndexerDefaults`。协调器、Worker 和重试状态机不再直接使用 `<= 0` 表达配置边界，校验语义保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.218 · 财务同步失败状态语义化（已完成，2026-12-29）

为 `FinancialMetricSyncReport` 增加 `hasFailures()`，财务同步服务改用报告状态判断失败，不再通过失败数量与零值比较驱动流程。失败数量继续用于错误诊断信息。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.219 · 财务观察值阈值规则集中化（已完成，2026-12-29）

将财务覆盖状态和解释文案共用的“至少一条已验证指标才算有财务观察值”规则提取为 `hasVerifiedMetrics`，阈值由 `MIN_VERIFIED_METRIC_COUNT` 命名。状态分类和空状态文案保持一致。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.220 · 后端魔法值审计边界记录（进行中，2026-12-29）

后端生产代码已完成一轮按业务语义的魔法值审计。已集中处理配置契约、状态阈值、时间窗口、索引边界、HTTP 路径、日志字段和报告状态等值。

以下值明确不作为魔法值继续抽象：

- ABI 字节宽度、事件 topic 位置、协议错误码和 Router selector；
- 数学比较中的零值、符号边界和排序比较结果；
- 普通循环下标、计数器初始化和集合空状态；
- SQL `LIMIT 1` 及历史 Flyway migration 的固定迁移条件；
- `asset-scenes.properties` 等数据文件中的链 ID和资产身份键。

完整测试仍受工作区原有资产首页测试编译错误影响；主代码编译和差异检查不受影响。本项保持进行中，待资产首页测试边界清理后再做最终全量验收。

## F18.221 · Catalog CLI 命令契约与分派收敛（已完成，2026-12-29）

将 `CatalogCli` 的命令名称、参数数量和 usage 语法收敛到 `Command` 枚举。入口只负责解析命令并分派到命名的命令处理方法，各命令的业务执行逻辑不再和一长串参数条件交织。命令名称、参数校验、输出和业务调用保持不变；新增命令时只需扩展命令枚举和对应处理分支。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.222 · 索引非时间窗口锚点集中化（已完成，2026-12-29）

将回填和增量任务使用的非时间窗口哨兵时间集中到 `PoolIndexerDefaults.NON_RECENT_WINDOW_ANCHOR`。协调器不再直接持有 epoch 日期字面量，最近窗口仍使用真实查询窗口，回填/增量任务的数据库匹配语义保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.223 · 索引任务窗口语义化（已完成，2026-12-29）

为 `PoolSyncCoordinator.ScanContext` 增加 `pendingWithoutActivityWindow` 和 `pendingRecent` 两个语义化构造入口。回填/增量任务不再由调用方重复传入哨兵窗口，最近窗口则明确要求传入真实起止时间，降低错误组合时间字段的可能性；数据库字段和任务状态不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.224 · Worker 容量空闲状态命名化（已完成，2026-12-29）

将 Worker 调度中“没有可用 permit 时不派发任务”的 `0` 提取为 `PoolIndexerDefaults.NO_AVAILABLE_PERMITS`。该值表达的是并发容量状态，不再以无上下文的数字直接参与调度判断；并发行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.225 · 活动窗口按 Duration 语义匹配（已完成，2026-12-29）

为 `PoolActivityQuery` 增加 `duration()`，并为 `PoolActivityWindow` 增加 `matches(Duration)`。活动服务和适配器不再通过小时数比较判断是否为 24 小时窗口，窗口匹配现在直接比较领域 `Duration`。保留 `durationHours()` 作为兼容性便捷方法，现由 `duration()` 派生。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.226 · 活动窗口 Duration 行为测试补充（已完成，2026-12-29）

为 `PoolActivityWindow.matches(Duration)` 增加行为测试，覆盖精确的 24 小时、非完整 24 小时和 7 天窗口。测试验证窗口匹配依赖领域 Duration，而不是近似小时数。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.227 · 活动查询时间单位单一化（已完成，2026-12-29）

删除 `PoolActivityQuery.durationHours()`，保留 `duration()` 作为唯一的查询时长表达。当前没有生产代码或测试调用小时数接口，删除后避免同一时间范围同时维护 `Duration` 和小时数两套领域表示。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.228 · 区间分析空结果边界命名化（已完成，2026-12-29）

将区间分析中“没有可解析区块”和“完整窗口下零笔 Swap”的两个业务边界分别命名为 `NO_RESOLVED_BLOCKS` 与 `ZERO_SWAP_COUNT`。时间范围解析和空报告构造不再直接使用无上下文的 `0`，结果语义保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.229 · 审核更新空结果边界命名化（已完成，2026-12-29）

将证券主数据审核中“更新影响行数为零”的冲突判断提取为 `NO_ROWS_UPDATED`。审核服务现在直接表达持久化更新未命中目标记录的业务状态，避免裸 `0` 隐藏更新失败原因。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.230 · 最近活动窗口引用语义化（已完成，2026-12-29）

将 `PoolActivityService` 中重复出现的 `PoolActivityWindow.DAY` 收敛为 `RECENT_ACTIVITY_WINDOW`。最近活动是否需要补齐、是否已覆盖以及最近覆盖读取现在共享同一处业务定义，避免后续调整最近窗口时遗漏调用点；查询结果和索引行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.231 · 报价来源操作枚举化（已完成，2026-12-29）

将报价链路中的 `chain`、`head`、`factory` 和 `pool_manager` 诊断操作收敛到 `SourceFailure.Operation` 枚举。`QuoteBlock`、v3 Quoter 和 v4 Quoter 不再散落传递来源字符串，诊断码格式保持兼容，来源操作的新增和修改只需维护枚举定义。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=V3QuoterTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.232 · v3 报价不可用原因枚举化（已完成，2026-12-29）

将 v3 报价中的 `unavailable`、`execution_reverted`、`partial_input` 和 `zero_output` reason code 收敛到 `UnavailableReason` 枚举。`QuoteUnavailable.reason()` 继续返回原有字符串，保持 API 兼容；新增不可用原因时只需扩展枚举，避免在报价分支中散落协议字面量。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=V3QuoterTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.233 · JSON-RPC 协议字段与诊断常量收敛（已完成，2026-12-29）

将 RPC 数量解析的默认字段名 `value` 放入 `MarketRpcFields`，并将 `execution_reverted`、`io_failure` 诊断 reason code 收敛为 `MarketRpc` 常量。解析结果和错误诊断保持兼容，协议字段与诊断契约不再直接散落在方法体中。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=MarketRpcQuantityTest,MarketRpcLatestBlockTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.234 · Flyway 活动索引迁移版本冲突修复（已完成，2026-12-29）

将重复使用版本 `V51` 的 `pool_activity_recent_scan_time` 迁移顺延为 `V52`。两个迁移的 SQL 内容和执行顺序保持不变：先创建 checkpoint 的扫描时间，再创建同步任务的实际扫描时间；Flyway 不再因重复版本拒绝启动和测试迁移。

验证命令：

```sh
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER='root' CATALOG_TEST_PASSWORD="$(cat ~/.mysql-root-3306.password)" mvn -q -f backend/pom.xml test
```

## F18.235 · RHJ 快照字段与分组枚举化（已完成，2026-12-29）

将 `RhjSnapshot` 解析器中的 JSON 字段名集中到命名常量，并将纳入目录的 `presentInBoth`、`rhjDirectoryOnly` 分组建模为 `IncludedGroup` 枚举。快照 JSON 格式和 205 条目录记录的读取结果保持不变，解析规则不再依赖散落的字段字面量。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=RhjSnapshotTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.236 · Catalog CLI 参数契约命名化（已完成，2026-12-29）

将 `CatalogCli.Command` 中代表命令参数数量的 `1`、`2`、`5` 收敛为 `COMMAND_ONLY_ARGUMENT_COUNT`、`SINGLE_PARAMETER_ARGUMENT_COUNT` 和 `PRESENTATION_REVIEW_ARGUMENT_COUNT`。CLI 的命令匹配行为和使用提示保持不变，参数契约现在直接表达其业务含义。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=CliDiagnosticsTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.237 · Catalog 失败语义工厂化（已完成，2026-12-29）

新增 `CatalogFailures`，统一目录服务对“快照不可用”和“Token 不存在”的 HTTP 状态及错误文案。资产展示、公司资料、财务指标和覆盖率服务不再各自构造相同的 `ResponseStatusException`，错误语义只有一个维护位置，外部响应保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=AssetPresentationFallbackTest,AssetHomepageQualityTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.238 · 执行检查失败文案集中化（已完成，2026-12-29）

新增 `ExecutionFailureMessages`，集中维护主网和本地 fork 的执行检查不可用文案。执行计划、主网复核服务和账户资格适配器不再各自内联相同文案；主网/fork 的环境判断由命名方法表达，错误码、诊断字段和 HTTP 状态保持兼容。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=MainnetExecutionControllerTest,VerifiedRoutesTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.239 · 池索引区块范围错误集中化（已完成，2026-12-29）

新增 `PoolIndexFailures`，统一 `PoolLedger` 报告和 `PoolScanner` 扫描窗口对无效区块范围的异常构造。两个入口继续抛出相同的 `IllegalArgumentException` 和错误文案，但池索引领域错误不再散落在不同类中。

验证命令：

```sh
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER='root' CATALOG_TEST_PASSWORD="$(cat ~/.mysql-root-3306.password)" mvn -q -f backend/pom.xml -Dtest=PoolScannerIT test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.240 · 运营审核错误语义集中化（已完成，2026-12-29）

新增 `CatalogReviewFailures`，统一资产展示审核、财务覆盖审核和证券主数据审核中的授权失败与候选缺失错误。审核入口仍返回相同的 HTTP 状态和文案，但审核领域错误不再由多个 Controller/Service 分别构造。

验证命令：

```sh
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER='root' CATALOG_TEST_PASSWORD="$(cat ~/.mysql-root-3306.password)" mvn -q -f backend/pom.xml -Dtest=SecurityMasterReviewPersistenceTest,AssetPresentationReviewPersistenceTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.241 · Token identity API 文案集中化（已完成，2026-12-29）

新增 `ApiMessages`，集中维护跨目录、市场事件和报价路由共用的 `Invalid token identity` API 文案。各调用方继续保留原有的 HTTP 状态、API error code 和 diagnostic，不改变外部错误契约；重复文案不再散落在不同模块的方法体中。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.242 · 池协议错误语义集中化（已完成，2026-12-29）

新增 `PoolProtocolFailures`，统一池协议解析和池日志注册表对不支持协议的错误构造。两个调用方继续保留原有的异常类型、错误文案和解析失败 cause，不改变池索引行为。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolProtocolTest,RpcPoolLogProviderTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.243 · 报价协议错误文案集中化（已完成，2026-12-29）

新增 `QuoteMessages`，统一协议解析和已验证路由 API 对 `Unsupported protocol` 的展示文案。路由仍返回原有 `UNSUPPORTED_PROTOCOL` 错误码和 `route.protocol.unsupported` 诊断，协议枚举解析仍抛原有异常类型。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolProtocolTest,QuoteRoutesControllerTest,VerifiedRoutesTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.244 · Catalog lookup failure reuse（已完成，2026-12-29）

复用 `CatalogFailures` 到资产首页和市场事件服务，统一目录快照不可用与未知 Token 的 HTTP 状态及文案。目录相关调用方不再重复构造相同失败；现有 API 响应保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=AssetHomepageQualityTest,MarketEventServiceTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.245 · HTTP JSON media type 常量复用（已完成，2026-12-29）

将 SEC HTTP Service Clients 中重复的 `application/json` 字面量替换为 Spring 官方 `MediaType.APPLICATION_JSON_VALUE`。HTTP 契约保持不变，媒体类型不再在多个接口声明中重复书写。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.246 · HTTP User-Agent 头常量复用（已完成，2026-12-29）

将 SEC 目录配置、CLI HTTP 适配器和 submissions 客户端中的 `User-Agent` 字面量替换为 Spring 官方 `HttpHeaders.USER_AGENT`。请求头名称和调用行为保持不变，不再重复维护协议字段字符串。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.247 · RPC 诊断码跨模块复用（已完成，2026-12-29）

新增 `MarketRpcReasons`，统一 RPC 适配器和 v3 Quoter 使用的 `execution_reverted`、`io_failure` 诊断码。原有失败分类、QuoteUnavailable reason 和 RPC reason 返回值保持不变，诊断契约不再在不同模块重复书写。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=MarketRpcQuantityTest,V3QuoterTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.248 · Token 地址格式逻辑共享化（已完成，2026-12-29）

新增 `TokenAddressFormat`，集中维护 Token 地址的 EVM 格式校验、规范化和无效地址错误语义。`CatalogIdentity` 与 `MarketIdentity` 保留原有方法名和可见性，仅委托共享格式组件，避免两个领域 façade 重复实现同一规则。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=CatalogIdentityTest,MarketIdentityTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.249 · 池活动失败语义工厂化（已完成，2026-12-29）

新增 `PoolActivityFailures`，集中维护池活动服务的身份校验、窗口参数和索引仓储失败契约。`PoolActivityService` 保留原有 HTTP 状态、API error code、diagnostic 和异常 cause，仅将错误构造从流程代码中移出。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolActivityAdapterTest,PoolActivitySnapshotTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.250 · RPC 索引校验文案集中化（已完成，2026-12-29）

新增 `MarketRpcValidationMessages`，统一池日志和区块读取适配器重复使用的 `expected log array` 与 `unexpected block number` 校验文案。更具体的 checkpoint、topic 和 ABI 校验仍保持各自语义，不改变异常边界。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=RpcPoolLogProviderTest,PoolSyncWorkerConcurrencyTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.251 · 池账本一致性失败语义集中化（已完成，2026-12-29）

新增 `PoolLedgerFailures`，集中维护池账本的 Mapper 失败、写锁、区块回放冲突、父块连续性、时间单调性和游标关闭错误。账本事务流程保留原有异常类型、cause 和提交/回滚行为，校验规则不再直接拼装错误对象。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolLedgerTest,PoolScannerIT test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.252 · PoolSync 生命周期消息集中化（已完成，2026-12-29）

新增 `PoolSyncMessages`，集中维护池同步任务的配置校验、checkpoint 校验、租约丢失和失败消息兜底文案。Coordinator、Worker 和 PersistenceService 继续保持原有异常类型和任务状态转换，仅移除跨类散落的同步生命周期文案。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolSyncJobTest,PoolSyncWorkerConcurrencyTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.253 · Catalog 哈希算法常量复用（已完成，2026-12-29）

新增 `CatalogHashAlgorithms`，统一目录快照指纹和资产 fallback 主题使用的 SHA-256 算法名称及不可用错误文案。哈希输入、摘要结果和异常边界保持不变，不再由两个目录组件分别维护算法字面量。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=CatalogPersistenceTest,AssetPresentationFallbackTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.254 · Provider HTTP 失败文案集中化（已完成，2026-12-29）

新增 `ProviderHttpMessages`，集中维护供应商 HTTP 状态、空响应、中断、超时、响应过大和传输失败文案。`ProviderHttp.Reason`、状态码映射、异常类型和重试边界保持不变，HTTP 适配器不再在多个分支直接散落错误字符串。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=ProviderHttpTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.255 · 应用诊断包前缀集中化（已完成，2026-12-29）

新增 `ApplicationIdentity`，统一 CLI 和 HTTP 异常诊断用于识别业务栈帧的应用包前缀。诊断输出格式与安全过滤行为保持不变，应用包名不再在两个错误处理入口中重复维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=CliDiagnosticsTest,ApiErrorsTest test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.256 · API 请求参数名集中化（已完成，2026-12-29）

新增 `ApiParameterNames`，统一日志参数过滤器、报价、区间分析、活动、Swap 索引和执行入口使用的请求参数名。HTTP 路由、查询参数和日志字段契约保持不变，参数重命名现在只需维护一个 API 常量来源。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dtest=RequestFieldsTest,QuoteRoutesControllerTest,RangeAnalysisTest,SwapIndexControllerIT test
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.257 · API 路由参数名集中化（已完成，2026-12-29）

复用 `ApiParameterNames`，统一 Catalog、Pool Activity、Market Event、Quote、Range Analysis、Mainnet Execution 和 Swap Index Controller 的路径参数名称。路由模板和参数契约保持不变，`chainId`、`address`、`pool`、`protocol` 与 `planId` 不再在 Controller 方法中重复硬编码。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
mvn -q -f backend/pom.xml -Dtest=ControllerBoundaryTest,MainnetExecutionControllerTest,QuoteRoutesControllerTest,V3QuoteControllerTest,V4QuoteControllerTest test
git diff --check
```

## F18.258 · 执行错误文案集中化（已完成，2026-12-29）

扩展 `ExecutionFailureMessages`，集中维护执行计划无效、报价区块变化、重新申请主网计划和账户不具备资格等用户可见文案。执行模块的错误码、诊断码、HTTP 状态和异常边界保持不变，避免不同错误来源被错误合并。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
mvn -q -f backend/pom.xml -Dtest=MainnetExecutionControllerTest,ExecutionPlansTest,RemoteAccountEligibilityTest test
git diff --check
```

## F18.259 · 报价错误文案集中化（已完成，2026-12-29）

扩展 `QuoteMessages`，统一报价 RPC 未配置、报价源不可用、金额和滑点校验、最小输出舍入、不可执行池以及池身份错误等 API detail。报价错误码、诊断码、HTTP 状态和协议适配边界保持不变，内部部署和解析异常仍由所属类维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
mvn -q -f backend/pom.xml -Dtest=QuoteRoutesControllerTest,V3QuoteControllerTest,V4QuoteControllerTest,QuoteTermsTest,VerifiedRoutesTest test
git diff --check
```

## F18.260 · 执行诊断码集中化（已完成，2026-12-29）

新增 `ExecutionDiagnostics`，集中维护执行请求、锚点校验、计划复核和资格判定的诊断命名空间。诊断码的外部字符串保持不变，错误文案、错误码和诊断码继续由不同类型分别负责。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
mvn -q -f backend/pom.xml -Dtest=MainnetExecutionControllerTest,ExecutionPlansTest,RemoteAccountEligibilityTest test
git diff --check
```

## F18.261 · 请求关联 ID 上下文集中化（已完成，2026-12-29）

新增 `RequestContextFields`，统一 API MDC、Problem Details 响应和 Swap Index 日志使用的 `requestId` 上下文字段。请求头、响应字段和日志字段名称保持不变，跨模块的请求关联语义不再重复硬编码。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER='root' CATALOG_TEST_PASSWORD='...' mvn -q -f backend/pom.xml -Dtest=ApiErrorsTest,SwapIndexControllerIT test
git diff --check
```

## F18.262 · SQLState 未知值集中化（已完成，2026-12-29）

在 `SqlStateFormat` 中定义共享的 `UNKNOWN` 哨兵值，API 异常诊断和 CLI 诊断统一复用。SQLState 格式判断和输出文本保持不变，避免两个错误处理入口各自维护同一未知状态字面量。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
mvn -q -f backend/pom.xml -Dtest=ApiErrorsTest,CliDiagnosticsTest test
git diff --check
```

## F18.263 · 池同步生命周期日志文案集中化（已完成，2026-12-29）

将池同步任务入队失败的日志模板纳入 `PoolSyncMessages`，协调器只负责记录上下文参数。日志内容和重试行为保持不变，池同步生命周期文案继续由一个模块维护。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
mvn -q -f backend/pom.xml -Dtest=PoolSyncCoordinatorTest,PoolSyncWorkerTest,PoolSyncJobTest test
git diff --check
```

## F18.264 · Swap Index 校验文案集中化（已完成，2026-12-29）

新增 `SwapIndexMessages`，集中维护无效 receipt anchor 的用户可见文案。Controller 的输入校验、HTTP 状态和响应结构保持不变，Swap Index 模块不再直接散落 API 错误文本。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER='root' CATALOG_TEST_PASSWORD='...' mvn -q -f backend/pom.xml -Dtest=SwapIndexControllerIT test
git diff --check
```

## F18.265 · 资产展示审核文案集中化（已完成，2026-12-29）

新增 `AssetPresentationReviewMessages`，集中维护资产展示审核的状态错误、必填字段、状态转换和事务一致性文案。审核 Controller/Service 的 HTTP 状态、事务边界和状态机行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER='root' CATALOG_TEST_PASSWORD='...' mvn -q -f backend/pom.xml -Dtest=AssetPresentationReviewServiceTest,AssetPresentationReviewPersistenceTest test
git diff --check
```

## F18.266 · 安全主数据审核文案集中化（已完成，2026-12-29）

新增 `SecurityMasterReviewMessages`，集中维护安全主数据审核、ETF 身份证据校验、发布前置条件和审核状态转换文案。审核状态机、ETF 证据约束、数据库事务和发布逻辑保持不变；SEC 同步模块未改动。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER='root' CATALOG_TEST_PASSWORD='...' mvn -q -f backend/pom.xml -Dtest=SecurityMasterReviewPersistenceTest test
git diff --check
```

## F18.267 · 目录查询边界文案集中化（已完成，2026-12-29）

新增 `CatalogMessages`，集中维护目录查询超长输入文案。`MAX_QUERY_LENGTH`、HTTP 400 行为和目录查询逻辑保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
git diff --check
```

## F18.268 · 财报覆盖状态文案集中化（已完成，2026-12-29）

新增 `FinancialCoverageMessages`，集中维护基金身份已核验、无 SEC Company Facts 观察值和已具备 SEC 观察值三种覆盖说明。财报覆盖分类规则、状态枚举和首页展示数据保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
mvn -q -f backend/pom.xml -Dtest=AssetHomepageFinancialPresentationTest,FinancialCoverageServiceTest test
git diff --check
```

## F18.269 · 审核数据库失败文案补全集中化（已完成，2026-12-29）

补齐 `AssetPresentationReviewMessages` 与 `SecurityMasterReviewMessages` 中的队列查询、详情查询和状态转换失败诊断文案。审核模块的异常语义现在由对应消息类完整维护，数据库事务和错误传播行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER='root' CATALOG_TEST_PASSWORD='...' mvn -q -f backend/pom.xml -Dtest=AssetPresentationReviewPersistenceTest,SecurityMasterReviewPersistenceTest test
git diff --check
```

## F18.270 · Catalog DAO 失败诊断集中化（已完成，2026-12-29）

将 Catalog DAO 的统一存储失败文案纳入 `CatalogMessages`。数据库异常提取、SQLException 转换、重放和事务行为保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' CATALOG_TEST_USER='root' CATALOG_TEST_PASSWORD='...' mvn -q -f backend/pom.xml -Dtest=CatalogSearchTest,CatalogIdentityTest test
git diff --check
```

## F18.271 · 池活动时间粒度集中化（已完成，2026-12-29）

统一池活动静态快照、实时查询和窗口校验使用的小时桶定义。新增 `PoolActivityDefaults.BUCKET_DURATION`，静态快照起点改用 `Duration` 计算，整点校验改用时间截断，移除 `PoolActivityWindow` 中重复的小时秒数常量。API 字段、快照格式和查询结果保持不变，时间单位现在只有一个维护位置。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
mvn -q -f backend/pom.xml -Dtest=PoolActivitySnapshotTest,PoolActivityWindowTest,PoolActivityServiceChainTimeTest,PoolActivityServiceRecentCoverageTest test
git diff --check
```

## F18.272 · 报价诊断码集中化（已完成，2026-12-29）

新增 `QuoteDiagnostics`，集中维护报价参数和已核验路由的稳定诊断码。`QuoteTerms`、`QuoteRoutesService` 与 `VerifiedRoutes` 不再重复硬编码 `quote.*` 和 `route.*` 诊断字符串，HTTP 错误码、状态码和响应内容保持不变。

验证命令：

```sh
mvn -q -f backend/pom.xml -Dmaven.test.skip=true compile
mvn -q -f backend/pom.xml -Dtest=QuoteTermsTest,QuoteRoutesControllerTest,VerifiedRoutesTest,V3QuoteControllerTest,V4QuoteControllerTest test
git diff --check
```

## F18.273 · 报价错误契约与协议异常工厂（已完成，2026-12-29）

`QuoteFailures.RequestError` 绑定七类请求错误的 HTTP 状态、错误码、提示及诊断码。每次请求独立创建异常。v3/v4 服务使用强类型协议和工厂方法，保留各自的不可报价原因及原始异常。`ApiFailure` 统一向异常体和 HTTP 响应写入流动性不足的 `reason`，不透传任意异常属性。

`QuoteFailureContractTest` 区分金额格式、位宽越界、滑点校验顺序、未配置 RPC、无效路由与未知池。协议测试另覆盖流动性不足和依赖故障。

```sh
mvn -q -f backend/pom.xml -Dtest=QuoteFailureContractTest,V3QuoterTest,V4QuoterTest,V3QuoteControllerTest,V4QuoteControllerTest,QuoteRoutesControllerTest test
git diff --check
```

## F18.274 · Swap 日志协议策略与金额解码（已完成，2026-12-29）

`PoolProtocol` 直接绑定协议格式和解码策略，移除独立注册表及不再需要的协议异常工具类。`PoolLogFormat` 负责索引器的事件主题布局，不再反向依赖 `RpcPoolLogProvider`。v3 按池地址过滤，v4 按 PoolManager 和 PoolId 过滤。`SwapLogEncoding` 校验完整载荷并读取两笔带符号金额，仅结算量取绝对值。旧版 v3 扫描器复用数据字数，仍单独校验价格、流动性与 tick 的 ABI 填充。

验证覆盖负数、超过 JavaScript 安全整数的金额、错误协议、事件签名、载荷长度、尾部非法字符及 v4 跨池日志拒绝。不改变时间窗口、数据库格式或 API。

```sh
mvn -q -f backend/pom.xml -Dtest=PoolSwapLogDecoderTest,RpcPoolLogProviderTest,PoolProtocolTest,PoolSyncWorkerConcurrencyTest,PoolRpcTest test
git diff --check
```

## F18.275 · 统一 v3/v4 精确输入报价预览（已完成，2026-12-29）

`ExactInputPreview` 通过 `Source` 接收协议报价，统一处理输入、买卖方向、最小输出、区块锚点和观测时间。`UniswapProtocol` 维护各协议的输入位宽和十进制长度上限，服务入口和直接调用 Quoter 共用金额边界。`QuoteFailures` 负责区分协议不可报价与 RPC 故障。v4 只观察池仍在询价前拒绝，两个协议保留原有响应结构，预览仍不可直接执行。

使用固定时钟和本地历史 RPC 样本，新增 v3 买入与 v4 卖出服务级断言，检查币种、最小单位金额、滑点向下取整、区块哈希和时间；不代表当前主网流动性。

```sh
mvn -q -f backend/pom.xml -Dtest=V3QuoterTest,V4QuoterTest,QuoteFailureContractTest,V3QuoteControllerTest,V4QuoteControllerTest,UniswapProtocolTest test
git diff --check
```

## F18.276 · Router ABI 按参数布局计算偏移（已完成，2026-12-29）

`RouterAbi` 统一编码静态参数、动态元组、字节串和字节串数组。偏移按头部宽度与已填充的尾部长度计算，字节换算不再依赖十六进制前缀长度。v3/v4 编码器移除七个固定偏移值，保留各自的选择器、命令、参数顺序及授权对象。

`RouterCallTest` 用 ethers 6.17.0 生成的四组本地样本逐字节对照 v3/v4 买卖 calldata，另覆盖多字静态参数、跨字填充、空字节串和非法长度。样本输入为 `9007199254740993`，对照 `frontend/src/features/wallet/execution.mjs` 中的 `checkedSwap`，不涉及签名或广播。

```sh
mvn -q -f backend/pom.xml -Dtest=RouterCallTest,VerifiedRoutesTest,MainnetExecutionControllerTest test
git diff --check
```

## F18.277 · 报价与执行共享 ABI 参数编码（已完成，2026-12-29）

`RouterAbi` 迁移为 `chain.AbiArgument`，由 v3/v4 Quoter、PoolKey 与交易编码器共同使用。v4 请求元组和包装错误按真实参数长度编码，不再手写偏移、错误长度或补齐字节数。错误仍须完整匹配选中池；直接错误、包装错误均有正反例。共享编码器使用标准化地址，拒绝负数和超过一个字的无符号整数。原有交易对照样本不变。

```sh
mvn -q -f backend/pom.xml -Dtest=AbiArgumentTest,V3QuoterTest,V4QuoterTest,VerifiedRoutesTest,VerifiedRouteTest,RouterCallTest test
git diff --check
```

## F18.278 · CLI 命令声明与参数解析（已完成，2026-12-29）

`CatalogCli.Command` 将命令名、参数声明与处理方法绑定，帮助文本和数量校验共用声明，移除重复的命令分发 `switch`。`PoolIndexCli` 顺序读取起止区块和可选池地址，保留默认池，命令列表由枚举生成。两个入口都不再通过数组下标读取参数。数值及审核状态转换仍在 `CliDiagnostics` 的脱敏边界内。

`CliArgumentsTest` 覆盖未知命令、缺参、多参、审核参数顺序和显式池地址下的区块解析失败；`CliDiagnosticsTest` 覆盖子进程错误输出。测试不触发实际审核或扫描。

```sh
mvn -q -f backend/pom.xml -Dtest=CliArgumentsTest,CliDiagnosticsTest test
git diff --check
```

## F18.279 · 资产首页复用目录身份（已完成，2026-12-29）

`CatalogService.requireToken` 统一处理目录未发布（503）和未知 Token（404）。正常首页路径的目录 Token 查询由四次减至一次，展示资料、公司资料和财务指标复用同一个候选，各自的资料查询仍保留。发行人冲突仍优先返回待核验状态。独立资料接口和市场事件入口自行解析身份，搜索与详情的状态契约不变。

`CatalogSearchTest` 覆盖未发布快照、同地址不同链、已核验和待审核映射。使用测试 MySQL 环境验证：

```sh
mvn -f backend/pom.xml clean test
git diff --check
```

## F18.280 · 目录快照指纹与发布一致性（已完成，2026-12-29）

`CatalogDao.publish` 只接收快照，在事务开始前从同一份快照生成指纹，调用方不再分别传入两者。`CatalogHashes` 替代仅保存名称的 `CatalogHashAlgorithms`，封装快照排序和字段编码。目录发布与兜底主题各自获取新的摘要实例，不共享可变状态。摘要算法不可用时统一抛出带原始原因的 `IllegalStateException`，不再由发布路径抛出 `AssertionError`。

`CatalogHashesTest` 用固定指纹验证跨链排序、输入顺序和 UTF-8 字节长度；`AssetPresentationFallbackTest` 固定既有地址的主题选择。无需迁移历史数据。

```sh
mvn -f backend/pom.xml clean test
git diff --check
```

## F18.281 · SEC 申报表单与财务事实筛选（已完成，2026-12-29）

`SecFilingForm` 分开定义申报记录分类与 Company Facts 的准入规则。比如 `10-Q/A` 能归入定期申报，但不参与指标计算；`20-F/A` 与 `20-F` 归入同一财报期间。`SecCompanyFactsNormalizer` 集中声明供应商字段，按期间、会计准则和申报优先级单次筛选。每次归一化使用独立的 `EnumMap`，只保留最新期间每个指标的候选；原始 JSON 仍整体读取。只有 EPS 允许缺失起始日。

`SecFilingFormTest` 覆盖修订版与非定期申报边界；`SecCompanyFactsNormalizerTest` 覆盖乱序、同日季报和年报、跨准则优先级、无效日期与金额、跨期隔离及营业利润率。

```sh
mvn -f backend/pom.xml -Dtest=SecFilingFormTest,SecCompanyFactsNormalizerTest test
git diff --check
```

## F18.282 · 证券审核读写分离与队列批量查询（已完成，2026-12-29）

`SecurityMasterReviewReader` 负责队列、详情和事件组装。非空队列从每个候选单查历史改为一次读取候选、一次批量读取关联事件，按链和合约地址分组，组内按事件时间和 ID 倒序。空队列只查候选。列表与详情共享 MyBatis 投影；仍返回完整历史，没有引入分页或缓存。

`ReviewStatus` 维护允许的状态转换。人工与批量审核共用事务内的校验、审计和发布逻辑；批量筛选不加载事件，成功写入后不再回读详情。批量仍逐条提交，ETF 批准或撤销只读取一次基金身份。`SecurityMasterReviewPersistenceTest` 以股票和 ETF 两个候选核对列表与详情、空历史和事件顺序、重复批审及查询次数。

```sh
mvn -f backend/pom.xml -Dtest=SecurityMasterReviewPersistenceTest test
git diff --check
```

## F18.283 · 展示资料审核查询与初始事件（已完成，2026-12-29）

展示资料审核的详情和事务内回读改用 `(chainId, contractAddress)` 定点查询，不再遍历全量队列。非空队列用两次查询读取资料和事件，两个审核模块共用请求内的 `ReviewHistory`，按链和地址隔离事件。状态迁移规则归入 `AssetPresentation.ReviewStatus`。V10 初始化事件没有前置状态，列表和详情均保留 `previousStatus = null`，不推断为草稿。

两组 MySQL 行为测试共用查询计数器，覆盖队列查询次数、单条详情、初始历史与审核后的事件顺序。

```sh
mvn -f backend/pom.xml -Dtest='*Review*Test' test
```

## F18.284 · 发行人冲突常量与 SEC 交易所目录解耦（2026-12-29）

补齐已提交的发行人冲突校验缺少的地址、CIK 和法定名称常量。`SecSubmissionClient` 的列声明同时用于表头校验与行读取，结果按 `(CIK, ticker)` 标识，不再引用 MyBatis 的 `SecCompanyMapper.Target`。同步调用方负责将持久化身份转换为目录查询键。`SecSubmissionClientTest` 覆盖同 ticker 不同发行人、重复与冲突交易所、缺失列和调换表头。

工作区与仅含 Git 跟踪文件的构建须分别验证。后者的 `CatalogCli` 仍需本地 SEC 同步实现，单独复制 `SecCompanyMapper`、`SecCompanySync`、`SecCompanySnapshot`、`SicSector` 四个 Java 文件可补齐编译依赖；实际运行同步还需要对应 Mapper XML 和 V49 表。未将本地 SEC 功能或数据库迁移混入客户端重构。

## F18.285 · 索引线程池装配与认领失败恢复（2026-12-29）

索引配置统一创建协调与扫描线程池，由 Spring 管理初始化和关闭。Worker 的并发许可数取自扫描线程池的核心线程数，避免重复解析配置。认领操作未更新任务或抛异常时归还许可，不把未认领任务写成失败；已认领后拒绝提交仍进入原有失败处理。未修改活动窗口、租约时长、任务优先级和重试参数。

`PoolSyncWorkerConcurrencyTest` 覆盖认领异常后恢复、认领竞争、拒绝提交、并发上限，以及 Spring 容器下的配置、调度与关闭。测试使用空任务列表验证调度装配，不请求真实 RPC。

```sh
mvn -f backend/pom.xml -Dtest=PoolSyncWorkerConcurrencyTest test
```

## F18.286 · SEC 请求与申报来源链接（2026-12-29）

`SecUrls` 集中管理 Company Facts、Submissions 与 EDGAR 申报索引的路径格式。前两者保留十位 CIK，归档路径使用去掉前导零的发行人编号。申报目录去掉 accession 的连字符，文件名保留连字符，不从 accession 推断发行人。历史事件按时间倒序返回不可变结果。工作区中的 SEC 同步及首页快照也采用同一规则；目标查询改为引用证券质量枚举。

验收显式纳入 `*IT`，涵盖目录发布、池历史回放、区间分析和成交索引。工作区与临时导出目录分别核验；后者另需 F18.284 记录的四个 Java 文件、Mapper XML 和 V49 建表脚本，不以临时补丁验证代替 Git 独立构建。

```sh
mvn -f backend/pom.xml clean test '-Dtest=*Test,*IT'
```

## F18.287 · 移除后端 Java Stream 语法并恢复静态检查（2026-12-29）

仓库已有 `scripts/verify/no-java-streams.sh`，但此前新增的审核、SEC、CLI 和市场事件代码重新引入了 Stream API，Maven 测试不会发现这一违规。已将这些路径改为显式循环、排序和去重，继续返回不可变集合；业务顺序、去重规则和 CLI usage 保持不变。

本轮验证：

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml clean test '-Dtest=*Test,*IT'
```

测试覆盖 205 项，包含目录发布、池扫描、区间分析和成交索引集成测试，失败、错误和跳过均为 0。

## F18.288 · SEC 快照模块纳入版本控制与干净检出验收（2026-12-29）

将已被 Catalog CLI、首页资料读取和定时刷新引用的 SEC 快照模块纳入 Git：Mapper、Submission 快照同步、SIC 分类、定时刷新、V49 表和 MyBatis XML。V48 资产品牌迁移仍保持工作区未跟踪，不与 SEC 快照功能混提。

`SecCompanySyncTest` 仅验证 SEC 同步和快照自身，不依赖尚未提交的首页 `filingStatus` 重载，避免测试边界跨越工作区改动。干净 Git 导出目录的完整验证结果：

```text
Tests run: 206
Failures: 0
Errors: 0
Skipped: 0
BUILD SUCCESS
```

验证包含所有普通测试和 `*IT` 集成测试。

## F18.289 · 统一 SEC ticker 与 Token 身份键规则（2026-12-29）

新增 `SecTickerFormat`，统一 SEC ticker 的空白裁剪、大小写归一化和空值处理。公司候选同步、基金身份同步以及两个 SEC reference HTTP client 不再各自实现 ticker 规范化。`CatalogIdentity` 统一生成 `(chainId, contractAddress)` 的内部索引键，避免基金同步服务私有重复实现地址大小写规则。没有合并两个同步服务的候选生成或持久化语义，它们仍由各自业务模块负责。

新增单元测试覆盖 ticker 空白与空值、地址大小写下的稳定 Token key；公司候选和基金身份持久化测试继续验证同步结果与幂等行为。

```sh
bash scripts/verify/no-java-streams.sh
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' \
CATALOG_TEST_USER='root' \
CATALOG_TEST_PASSWORD="$(cat ~/.mysql-root-3306.password)" \
mvn -f backend/pom.xml clean test '-Dtest=*Test,*IT'
```

## F18.290 · 统一最近池活动窗口定义（2026-12-29）

将池活动读取和索引入队共同使用的最近窗口定义收敛到 `PoolActivityWindow.RECENT_ACTIVITY`。`PoolActivityService` 的覆盖判断、查询和 `PoolSyncCoordinator` 的任务窗口不再分别硬编码 `DAY`，避免读取窗口与索引窗口日后发生漂移。窗口仍为 24h，未改变链上当前时间、历史回填或任务优先级行为。

新增窗口一致性测试，并回归最近覆盖、链上时间和任务入队测试。

```sh
mvn -f backend/pom.xml -Dtest=PoolActivityWindowTest,PoolActivityServiceRecentCoverageTest,PoolActivityServiceChainTimeTest,PoolSyncCoordinatorTest test
```

## F18.291 · 收敛索引任务成功状态语义（2026-12-29）

为 `PoolSyncJobStatus` 增加 `isSuccessful()` 领域行为，池活动服务不再在两个位置直接比较 `SUCCEEDED` 枚举值。重试、失败和覆盖判断的结果保持不变，调用方表达的是“任务是否成功完成”而不是依赖具体枚举实现。新增状态行为测试。

```sh
mvn -f backend/pom.xml -Dtest=PoolSyncJobTest,PoolActivityServiceRecentCoverageTest test
```

## F18.292 · 收敛索引重试校验消息（2026-12-29）

将 `PoolSyncJobStatus` 的重试次数校验消息迁移到已有的 `PoolSyncMessages`，与最大区块范围和 Worker 数量校验共用同一消息常量边界。仅调整消息维护位置，不改变异常类型或错误文本。

```sh
mvn -f backend/pom.xml -Dtest=PoolSyncJobTest test
```

## F18.293 · 收敛池活动校验消息（2026-12-29）

新增包内 `PoolActivityValidationMessages`，集中维护 `PoolActivityQuery`、`PoolActivityResult` 和 `PoolActivitySnapshot` 的校验消息。校验逻辑仍保留在各自的数据边界类型中，没有引入额外 Service 或接口；异常类型和现有文本保持不变。

```sh
mvn -f backend/pom.xml -Dtest=PoolActivityAdapterTest,PoolActivityResultTest,PoolActivitySnapshotTest,PoolActivityWindowTest test
```

## F18.294 · 收敛池日志协议校验消息（2026-12-29）

新增包内 `PoolLogValidationMessages`，集中维护池协议解析、原始日志、日志查询和 Swap payload 校验文案。协议枚举、日志格式和 ABI 位宽仍由各自类型负责，没有合并不同协议的解码实现，也没有改变异常类型或解析行为。

```sh
mvn -f backend/pom.xml -Dtest=PoolProtocolTest,PoolLogQueryTest,PoolSwapLogDecoderTest test
```

## F18.295 · 统一市场 Token 地址归一化入口（2026-12-29）

`PoolActivityService` 和 `QuoteRoutesService` 不再各自先调用 `toLowerCase` 再校验 Token 地址，而是统一复用 `MarketIdentity.normalizeTokenAddress`。两个入口继续保留原有的链校验和错误语义。Pool ID 没有套用 Token 地址规则，因为 v3 地址型 Pool ID 与 v4 bytes32 Pool ID 的身份格式不同。

```sh
mvn -f backend/pom.xml -Dtest=PoolActivityServiceRecentCoverageTest,PoolActivityServiceChainTimeTest,MarketIdentityTest test
```

## F18.296 · 将 Token 地址归一化下沉到 Catalog 边界（2026-12-29）

`CatalogService.token()` 现在统一使用 `CatalogIdentity.normalizeAddress` 后再访问 DAO，确保数据库查询使用规范化地址。`CatalogSearch.Candidate.normalizedAddress()` 保持为非校验性的展示键 lower-case 归一化，以兼容内部演示和 fallback 候选。首页、公司资料、财务指标、市场事件和目录详情等真实目录查询调用方共享 Catalog 的地址边界。新增混合大小写 Token 地址查询验收，确认同一资产仍返回同一目录记录。

```sh
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' \
CATALOG_TEST_USER='root' \
CATALOG_TEST_PASSWORD="$(cat ~/.mysql-root-3306.password)" \
mvn -f backend/pom.xml -Dtest=CatalogSearchTest,MarketIdentityTest test
```

## F18.297 · 集中 VerifiedRoute 路由校验错误语义（2026-12-29）

`VerifiedRoute` 的部署、交易对、v3/v4 PoolKey、hooks 和资产校验错误消息统一收敛到 `VerifiedRouteMessages`，领域构造器只保留校验流程。新增不支持部署的行为测试，确保调用方仍收到稳定的校验消息；没有引入额外接口或改变路由数据结构。

## F18.298 · 集中池索引失败语义（2026-12-29）

`PoolScanner`、`IndexedPool` 和 `PoolIndexCli` 的池身份、连续扫描窗口、链重组、未知池和 RPC 配置错误统一收敛到 `PoolIndexFailures`。动态区块号仍由失败工厂方法拼接，调用方不再直接维护相同业务文案；新增失败语义测试，未改变扫描边界、重组恢复或 CLI 行为。

## F18.299 · 集中 VerifiedRoutes 注册表校验语义（2026-12-29）

`VerifiedRoutes` 的执行白名单、RHJ/USDG 池清单、资源缺失、重复池、资产元数据冲突和结算资产一致性错误统一收敛到 `VerifiedRoutesMessages`。注册表仍负责加载和校验，未增加额外服务层或改变路由查询结果。

## F18.300 · 集中市场事件文案语义（2026-12-29）

`MarketEventService` 的重复 Token 绑定错误和 SEC 季度财报事件标题模板统一收敛到 `MarketEventMessages`，事件排序、Token 匹配和来源 URL 逻辑保持不变。

## F18.301 · 集中 JSON-RPC 基础校验语义（2026-12-29）

`MarketRpc` 的负数量和 `eth_call` 回滚错误消息统一收敛到 `MarketRpcValidationMessages`，RPC 解析、错误码映射和回滚数据处理逻辑保持不变。

## F18.302 · 集中 v3/v4 Quoter 输入边界语义（2026-12-29）

`V3Quoter` 与 `V4Quoter` 的协议输入数量校验文案统一收敛到 `QuoteMessages`，仍由各自 Quoter 负责协议范围校验，没有改变报价计算或错误类型。

## F18.303 · 集中 EVM/ABI 格式校验语义（2026-12-29）

`EvmAddressFormat`、`EvmQuantityFormat`、`TokenAddressFormat` 和 `AbiArgument` 的基础格式错误统一收敛到 `ChainFormatMessages`。地址归一化、数量编码和 ABI 对齐/范围校验行为保持不变。

## F18.304 · 集中交易执行校验语义（2026-12-29）

报价执行策略、路由选择和 v4 calldata 编码统一复用 `ExecutionFailureMessages`，集中管理无效报价策略、不支持协议和 uint128 输出边界错误。交易参数编码、spender 选择和执行计划行为保持不变。

## F18.305 · 集中池活动窗口与链时间错误语义（2026-12-29）

`PoolActivityWindow` 的非法窗口消息和 `PoolActivityService` 的最新链区块时间读取故障分别收敛到活动模块的消息/失败边界。窗口枚举、索引时间范围和 RPC 故障传播行为保持不变，并补充非法窗口消息验收。

## F18.306 · 集中持久化基础设施错误语义（2026-12-29）

`MapperSessions` 和 `ProjectDatabase` 的 Mapper 初始化失败、缺少数据库环境变量等错误统一收敛到 `StorageMessages`。数据库连接参数、MyBatis 配置和异常类型保持不变。

## F18.307 · 集中 HTTP 错误响应文案（2026-12-29）

`ApiErrors` 的通用请求失败、数据源不可用和未预期服务器错误文案统一收敛到 `ApiMessages`，Problem Details 的状态码、错误码、诊断信息和响应结构保持不变。

## F18.308 · 集中 SEC 数据边界错误语义（2026-12-29）

`SecUrls` 与 `SecCompanySync` 的 SEC 公司标识、文件标识和 filing 列结构错误统一收敛到 `SecMessages`。SEC URL 构造、报告解析和同步结果保持不变。

## F18.309 · 集中范围分析校验语义（2026-12-30）

`RangeAnalysisService` 与 `TimeRangeResolver` 的时间、价格、区块范围、行数上限和时间覆盖错误文案统一收敛到 `RangeAnalysisMessages`，动态阈值由消息工厂接收，不再散落拼接。范围解析和分析结果行为保持不变。

## F18.310 · 集中协议配置与报价注册错误语义（2026-12-30）

`UniswapProtocol` 和 `QuoteServiceRegistry` 的 Factory、PoolManager、hooks 配置缺失及 QuoteService 缺失错误统一复用 `QuoteMessages`，协议地址解析和服务注册行为保持不变。

## F18.311 · 集中本地 Fork RPC 配置错误语义（2026-12-30）

`MarketTradingConfiguration` 的 Fork RPC 地址校验错误统一复用 `ExecutionFailureMessages`，仍要求 HTTP 与 localhost，未改变 profile、端点解析或交易服务装配行为。

## F18.312 · 完成 QuoteServiceRegistry 依赖校验语义收敛（2026-12-30）

`QuoteServiceRegistry` 的配置 Map 缺失和单个协议服务缺失诊断统一复用 `QuoteMessages`，注册表的空值校验和服务查找行为保持不变。

## F18.313 · 集中 v3/v4 Quoter 源校验语义（2026-12-30）

v3/v4 Quoter 的 Factory 映射、PoolManager、ABI tuple、零输出、部分成交和 execution reverted 文案统一收敛到 `QuoteMessages`，报价 reason code、RPC 调用顺序和金额计算保持不变。

## F18.314 · 集中资产展示状态错误语义（2026-12-30）

`AssetPresentation` 的未知审核状态和 `AssetPresentationService` 的损坏主题 JSON 错误统一复用 `AssetPresentationReviewMessages`，展示状态解析与 fallback 主题行为保持不变。

## F18.315 · 集中池日志解析校验语义（2026-12-30）

`RpcPoolLogProvider` 与 `PoolLogFormat` 的日志地址、removed 标志、topics、事件主题和 v4 PoolId 校验错误统一收敛到 `PoolLogValidationMessages`，RPC 日志过滤与解码行为保持不变。

## F18.316 · 集中池活动适配结果校验语义（2026-12-30）

`PoolActivityAdapter` 的窗口、swap、池身份和覆盖结果校验失败统一复用 `PoolActivityValidationMessages.INVALID_RESULT`，聚合结果与 coverage 计算行为保持不变。


## F18.317 · 集中资产覆盖摘要校验语义（2026-12-29）

新增 `AssetCoverageMessages`，将 `AssetCoverageSummary` 的负数计数和超过总资产数校验文案集中到目录模块边界。摘要仍只负责校验计数关系，没有引入额外服务或改变覆盖统计结果。

由于工作区已有的资产首页测试当前与 `SecurityFundIdentity.QualityStatus` 强类型构造器不一致，本切片使用生产代码编译和静态检查验证；未修改该用户已有测试。

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml -Dmaven.test.skip=true package
git diff --check
```


## F18.318 · 统一证券主数据审核状态解析语义（2026-12-29）

`SecurityMasterReview.ReviewStatus` 的非法持久化状态解析改为复用 `SecurityMasterReviewMessages.UNKNOWN_REVIEW_STATUS`。审核状态转换、数据库映射和 API 行为保持不变，消息仍由证券主数据审核模块统一维护。

```sh
mvn -f backend/pom.xml -Dmaven.test.skip=true package
git diff --check
```


## F18.319 · 集中 SEC 快照存储错误语义（2026-12-29）

`SecCompanySnapshot` 读取损坏的历史报告 JSON 时，改为复用 `SecMessages.invalidStoredReports(cik)` 生成诊断文案。SEC 快照转换、来源 URL 和报告字段行为保持不变。

```sh
mvn -f backend/pom.xml -Dmaven.test.skip=true package
git diff --check
```


## F18.320 · 集中基金身份质量状态错误语义（2026-12-29）

新增 `SecurityFundIdentityMessages`，将基金身份质量状态从数据库读取时的非法状态文案移出枚举实现，保持 `QualityStatus` 的强类型约束和原有异常行为。

```sh
bash scripts/verify/no-java-streams.sh
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' \
CATALOG_TEST_USER='root' \
CATALOG_TEST_PASSWORD="$(cat ~/.mysql-root-3306.password)" \
mvn -f backend/pom.xml -Dtest=SecurityFundIdentityQualityStatusTest test
```


## F18.321 · 统一 SEC HTTP 响应与同步失败语义（2026-12-29）

扩展 `SecMessages`，集中维护 Company Facts、公司 ticker 目录、基金目录和公司提交快照同步的响应结构、JSON 解析、身份不匹配及不完整同步文案。各 HTTP client 仍负责响应解释，`SecCompanySync` 仍负责同步编排，没有引入跨模块共享状态或改变异常类型。

```sh
bash scripts/verify/no-java-streams.sh
CATALOG_TEST_SERVER_URL='jdbc:mysql://127.0.0.1:3306/' \
CATALOG_TEST_USER='root' \
CATALOG_TEST_PASSWORD="$(cat ~/.mysql-root-3306.password)" \
mvn -f backend/pom.xml -Dtest=SecCompanyFactsClientTest,SecCompanyTickerReferenceApiClientTest,SecMutualFundReferenceApiClientTest,SecCompanySyncTest test
```


## F18.322 · 集中资产展示 fallback 文案（2026-12-29）

新增 `AssetPresentationMessages`，将资产展示缺少公司资料时的公司名、交易所、状态和摘要文案集中维护。fallback 主题选择、质量状态和页面数据结构保持不变。

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml -Dtest=AssetPresentationFallbackTest test
git diff --check
```


## F18.323 · 集中 v3 池 RPC 日志校验语义（2026-12-29）

新增池 RPC 模块内的 `PoolRpcMessages`，将 `UniswapV3PoolRpc` 的区块、池地址、Swap topics、索引、payload 编码和 ABI padding 校验文案集中维护。RPC 解码顺序、日志过滤和异常类型保持不变；未跨包复用另一个协议模块的包内消息类。

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml -Dtest=PoolRpcTest test
git diff --check
```


## F18.324 · 集中 JSON-RPC 字段诊断语义（2026-12-29）

`MarketRpc` 的数量格式、数量溢出和哈希字段诊断改为由 `MarketRpcValidationMessages` 统一生成。字段名仍进入诊断上下文，RPC 解析、位宽校验和失败 reason code 保持不变。

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml -Dtest=MarketRpcQuantityTest,MarketRpcLatestBlockTest test
git diff --check
```


## F18.325 · 集中 RHJ 快照读取校验语义（2026-12-29）

新增 `RhjSnapshotMessages`，将 RHJ 对账快照的 schema、链、分组、地址、字段、计数和 CLI 用法文案集中维护。`IncludedGroup` 仅开放到目录包内以保持消息方法的类型安全；快照解析、地址归一化和 CLI 输出行为不变。

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml -Dtest=RhjSnapshotTest test
git diff --check
```


## F18.326 · 集中目录同步与编辑场景错误语义（2026-12-29）

新增 `FinancialMetricSyncMessages`，并扩展 `CatalogMessages` 与 `SecMessages`，集中维护 Company Facts 同步失败、编辑场景注册表读取失败和 SEC 交易所目录结构错误。同步统计、资源加载和 SEC 目录解析行为保持不变。

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml -Dtest=EditorialScenesTest,SecCompanySyncTest,SecSubmissionClientTest test
git diff --check
```


## F18.327 · 集中资产首页状态解析语义（2026-12-29）

新增 `AssetHomepageMessages`，将资产首页数据库状态解析失败文案移出 `DisplayStatus` 枚举实现。只替换该错误文案维护位置，不改变状态枚举、首页字段或用户已有资产首页数据改动。

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml -Dtest=AssetHomepageFundIdentityPresentationTest,AssetHomepageFinancialPresentationTest test
git diff --check
```


## F18.328 · 集中池索引 CLI 用法语义（2026-12-29）

新增 `PoolIndexMessages`，将池索引 CLI 的命令用法模板移出命令解析枚举。命令解析、参数顺序和错误类型保持不变。

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml -Dtest=CliArgumentsTest,CliDiagnosticsTest test
git diff --check
```


## F18.329 · 集中 CLI 与哈希基础设施诊断语义（2026-12-29）

新增 `CliMessages` 并扩展 `CatalogMessages`，将命令失败摘要和哈希算法不可用文案移出流程实现。诊断中的异常类型、SQLState、调用位置和哈希算法选择保持不变。

```sh
bash scripts/verify/no-java-streams.sh
mvn -f backend/pom.xml -Dtest=CliDiagnosticsTest,CatalogHashesTest test
git diff --check
```

## F18.8 · 常驻 Recent 索引与小时聚合读取（进行中，2026-12-30）

本阶段将池活动索引从“用户打开页面后才创建主要任务”改为后台调度：

- `PoolIndexerScheduler` 每 30 秒调度 Recent 窗口和下一段历史回填；页面请求不再触发全量索引任务。
- Recent 与 Backfill 使用独立任务车道、独立线程池和独立并发额度，历史回填不会占用 Recent 的执行槽位。
- Recent 扫描默认使用 20,000 区块分段，历史回填继续使用 2,000 区块分段；两个值均可通过环境变量覆盖。
- `BlockTimestampCache` 在并发 Worker 之间共享，同一区块的时间只允许一个 RPC 请求实际执行；任务末端区块的时间直接复用同一次区块读取，不再为时间额外请求 RPC。
- `PoolChainHeadCache` 由 Recent 常驻调度器刷新。活动 API 只读取最近链头时间快照，不再在每次页面请求中同步调用 RPC；缓存尚未建立或刷新失败时回退到服务时钟，并保留真实索引覆盖状态。
- 新 Recent 窗口建立前会将更早窗口的 `PENDING/RETRY_WAIT` 任务标记为 `SKIPPED`，保留任务历史但不让过期窗口继续占用 Recent 并发。
- `pool_activity_recent_checkpoint` 记录每个池 Recent 车道最后一次成功扫描到的区块。调度器每个周期都会尝试追到链头，同一池同时最多一个 Recent 任务；下一次调度只从该 checkpoint 的下一个区块继续到链头，不再每小时重扫整段 24h。V55 会一次性退休旧实现遗留的 Recent PENDING/RETRY_WAIT 任务，避免旧队列阻塞新 cursor。
- 新增 `pool_activity_hour` 小时聚合表。原始 `pool_swap_event` 与小时聚合在同一事务中提交，重复事件不会重复累加。
- 24h 和 7d 活动接口使用完整 UTC 小时窗口，并从小时聚合读取，避免每次 API 请求扫描完整 Swap 事件表。当前池状态仍由 RPC 单独读取。

当前验证范围：

```sh
mvn -q -f backend/pom.xml -Dtest=PoolActivityAdapterTest,PoolActivityServiceRecentCoverageTest,PoolActivityServiceChainTimeTest,PoolActivityResultTest,PoolSyncCoordinatorTest,PoolSyncWorkerConcurrencyTest test
```

尚未完成：真实 MySQL 迁移后的端到端速度对比、Recent 任务在真实 RPC 限流下的持续运行验证，以及前端活动时间窗口文案更新。
