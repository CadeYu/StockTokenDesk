# 前端工程与启动方式

用户从 `http://127.0.0.1:3000` 搜索 RHJ 资产，进入 `/market/[chainId]/[address]` 后，在同一页选择池、审阅报价、操作钱包或检查 LP 历史窗口。Next.js 代理同源 `/api/*` 请求。Java 持有数据库与供应商凭据。

```mermaid
flowchart LR
  Browser -->|Search or open market| Next[Next.js on port 3000]
  Next -->|Forward /api requests| Java[Spring Boot on port 8080]
  Java --> DB[(MySQL)]
  Java --> RPC[Provider RPC]
  Browser -->|Read reviewed terms and request signature| Wallet[Injected wallet]
  Wallet -->|Broadcast signed transaction| Chain[Selected chain]
```

## 代码边界

| 位置 | 职责 |
| --- | --- |
| `frontend/src/app` | App Router、目录与市场路由、QueryClient 和全局样式。搜索词保存在 URL 的 `q` 参数中 |
| `src/features/catalog` | 校验目录信封与详情身份；通过 `AssetVisual` registry 将资产上下文、主题和背景绑定到同一 ticker；历史池发现使用带摘要的冻结快照，以链、地址和 RHJ UID 匹配，展示截止区块和时间 |
| `src/features/pools` | Trade 与 LP 共用的 USDG 成交带；按资产地址与窗口共享 Query，校验池身份、时间边界与覆盖后显示。数据和刷新见[成交带口径](../data/usdg-pool-tape.md) |
| `src/features/trade` | 读取当前资产的路线，按输入量和方向逐池询价，展示失败原因和用户选定的路线 |
| `src/features/wallet` | 使用浏览器注入钱包。审阅账户绑定计划、核对授权或交换参数、跟踪提交与回执 |
| `src/features/lp` | 预留后续 LP 功能边界；当前市场页不渲染只读 LP analysis，LP 产品定义另行推进 |
| `frontend/public/historical-pools.json` | 只读研究快照。执行 `python3 scripts/research/generate_catalog_discovery.py --check` 将内容与源快照核对 |

前端使用 Next.js App Router、React、TypeScript 严格模式、TanStack Query、ethers 6（ABI 编码与交易核对）、CSS 和 npm 锁文件。Java 决定哪些资产、方向和账户可以询价或取得执行计划。历史池数量、可执行路线和 LP 数据覆盖分别显示。

## 启动与人工验收

1. 在 IDEA 启动配置了开发数据库的 `CatalogApplication`，访问 `http://127.0.0.1:8080/api/catalog` 检查快照。
2. 使用 Node.js 22.13 或以上，在仓库根目录执行以下命令。更换 API 时，先将 `frontend/.env.example` 复制为 `frontend/.env.local`，修改 `JAVA_API_ORIGIN`。生产构建在构建时读取该变量。

```sh
cd frontend
npm ci
npm run dev
```

3. 打开 `http://127.0.0.1:3000`，按 `/` 搜索 RBLX 或 TTWO，回车进入详情。核对地址，选择买卖方向并询价。选择可用池后审阅，修改金额并检查旧审阅是否失效。
4. 在同一页面打开 LP 分析，选择支持的 v3 池、时间窗和价格带。选择有 SEC 接收记录的市场，比较事件前后窗口。普通开发库只导入目录时，界面应提示覆盖未知。完整结果需要相应区间的索引记录。
5. 钱包交易使用专用的本地分叉和 `local-fork` Java 配置复验。默认 Java 配置支持只读研究。主网执行另有资格、时效与部署条件。见[分叉验收](../../scripts/verify/wallet-fork.md)。

## 自动验收

先启动含有冻结目录的 Java 服务，并准备 Chrome。在 `frontend/` 执行：

```sh
npm run typecheck
npm run build
npm run test:e2e
```

Playwright 使用生产前端。测试使用的目录、报价、钱包或历史数据来源，以对应测试是否替换网络响应为准。完整目录的路线与页面抽查可从仓库根目录执行 `node scripts/verify/catalog-coverage.cjs`。

钱包待确认记录保存在前端标签页的 `sessionStorage`。迁移前已从 `8080` 提交的交易应通过原钱包交易历史和交易哈希核对回执，浏览器按 origin 隔离旧标签页记录。


## 资产品牌主题与资产首页

市场详情页首先表达现实世界资产，再承载链上交易入口。前端通过 `GET /api/catalog/{chainId}/{address}/presentation` 获取 `AssetPresentation`，只负责校验和渲染。后端展示配置按 Token 身份提供公司显示上下文、主题颜色、背景 motif、Logo 资源和财报占位文案。它不是 Token 身份系统，也不替代 RHJ 目录、证券主数据或财报供应商。Token 的真实身份仍由 `(chainId, contractAddress)` 和目录校验决定。

```mermaid
flow LR
    Catalog[Verified RHJ catalog] -->|ticker + token identity| Market[Market page]
    Market --> API[Asset presentation API]
    API --> Theme[Theme tokens]
    API --> Backdrop[Logo and motif assets]
    API --> Context[Company context]
    Market --> Trade[Trade and pool discovery]
```

当前页面顺序是：

```text
Asset identity
    ↓
Real-world context
    ↓
Latest filing status
    ↓
Underlying ↔ RHJ token identity
    ↓
On-chain market / Trade / Pool discovery
```

设计约束：

- 主题和背景只负责识别感，不承载价格、财报或交易事实。
- 财报未接入时显示明确的 unavailable 状态，不生成演示数字。
- AAPL 目前使用本地 SVG 资源；RBLX、TTWO 使用 CSS 抽象 motif，避免把未经授权的图片当作生产素材。
- 未配置资产回退到通用市场主题；页面内容和主题始终来自当前 Token 的同一资产上下文。
- `Read-only LP analysis` 已从正式市场页移除，后续 LP 功能不复用旧价格区间表单。


## 最近财报卡片

市场页的最新财报卡片只消费已存在的市场事件接口，不在前端拼接 SEC URL，也不把公司财务数字写入资产主题配置。

```mermaid
flow LR
    Market[Market identity] --> Events[GET /api/chains/{chainId}/tokens/{address}/events]
    Events --> Parse[Parse MarketFiling at boundary]
    Parse --> Query[TanStack Query keyed by chain and address]
    Query --> Card[Latest filing card]
```

`MarketFiling` 字段为 `id`、`title`、`occurredAt` 和 `sourceUrl`。只接受 HTTPS SEC URL。页面区分 loading、ready、empty 和 unavailable。当前只展示申报标题、UTC 接收时间和原始链接，不展示没有供应商证据的收入、EPS、涨跌幅或事件解读。

## 资产首页展示数据边界（F15.2）

资产首页的公司上下文和品牌主题不再由 React 内的 ticker 注册表作为事实源。前端通过 `GET /api/catalog/{chainId}/{address}/presentation` 获取 `AssetPresentation`，在边界校验 Token 身份、主题枚举、颜色字段和质量状态后负责渲染。后端目前从 MySQL 的 `asset_presentation` 表读取受控配置，并对已核验目录中尚未配置的资产返回 `FALLBACK` 展示模型。这个表是展示配置的持久化边界，不代表已经接入证券主数据或财报供应商。

`AssetPresentation` 的身份仍是 `(chainId, contractAddress)`，不是 ticker。`qualityStatus=VERIFIED` 只表示展示配置经过项目维护者确认，不表示其中的公司资料、Logo 或品牌素材已经获得生产授权。财报指标继续走独立事件和数据供应商边界，不得写入展示配置。

## 资产首页事实与视觉上下文

资产详情页同时读取两个后端边界：

```text
AssetPresentation API
  -> theme / logo / motif / visual copy

CompanyProfile API
  -> company identity / exchange / sector / industry / source / quality
```

前端只做响应校验、异步状态管理和展示。公司资料的来源、观测时间和质量状态由后端返回；视觉主题不能替代证券事实。任一接口失败时，页面仍保留已核验的 Token 身份，并明确显示不可用状态。

## 资产首页数据边界

市场页通过一个聚合查询读取资产首页上下文：

```text
GET /api/catalog/{chainId}/{address}/homepage
```

该响应包含 Token 身份、资产主题、公司资料、财务指标，以及每个资料模块的质量状态。前端只校验响应形状、选择布局并展示状态原因。前端不根据多个接口的组合结果推断证券映射是否已核验，也不把缺失数据转换成零值。

池发现、报价和交易仍由市场模块按用户进入页面后的交互单独读取。`poolDiscoveryStatus` 只说明池发现入口可用。它不说明某个池有可执行流动性。`tradingCapabilityStatus` 只有在选定池、有效报价、用户资格和实时流动性都通过检查后才能改变。

### F16.4 通用视觉 fallback

前端将后端返回的 `AssetTheme` 作为主题变量渲染。后端没有返回首页上下文时，前端仅保留一个同语义的确定性 fallback 作为离线/降级保护：输入仍是 `(chainId, contractAddress)` 的规范化身份，使用有限的通用色板，不使用 ticker 推断公司风格。fallback 主题 ID 使用 `generic-*` 命名，不能伪装成公司官方主题。

```text
Verified or curated presentation -> exact theme and approved motif
Missing presentation            -> deterministic generic theme + GENERIC_MARKET
Invalid or unavailable context  -> verified token identity + explicit status
```

两条边界必须保持：主题不是事实来源，fallback 也不能生成 Logo、公司名称、行业或财报数据；`FALLBACK` 状态必须继续在页面状态区可见。新增公司主题时应先进入受控展示配置和审核流程，而不是扩展前端 ticker 注册表。

### F16.5 受控展示资料审核边界

资产首页不会因为数据库中存在展示资料就认为它可以公开渲染。`AssetPresentation.reviewStatus` 是后端发布门禁：只有 `APPROVED` 资料会进入公开首页；其他状态由后端转换为 `FALLBACK` presentation。前端只校验并展示返回的来源和审核状态，不提供匿名编辑或审核操作。

```text
Draft asset presentation
        ↓ review command
Approved presentation ──→ public asset homepage
        │
        └── Retired ──→ generic fallback

Rejected presentation ──→ generic fallback
```

视觉资料的审核状态和证券/财务资料的质量状态分开。`APPROVED` 只表示该展示配置通过 StockTokenDesk 的发布审核，不代表公司商标授权、证券映射或财报数据已经自动核验。公开页面仍然需要展示具体来源和数据质量状态。

### F16.6 运营审核界面边界

运营审核页面位于 `/admin/reviews`，只负责展示审核队列、展示资料详情、调用审核 API 和渲染不可变事件历史。它不实现状态机、不直接访问 MySQL，也不把审核规则复制到前端。管理员 Token 仅保存在当前浏览器 tab 的 `sessionStorage`，不写入 `localStorage` 或数据库。

页面与公开资产首页之间保持发布门禁：

```text
Draft / Rejected / Retired presentation
        ↓ admin review API
Current status + append-only review event
        ↓ only APPROVED is public
Public asset homepage
```

审核接口未授权时应显示明确的权限错误，而不是伪装成空队列；提交成功后页面重新读取服务端详情，确保展示的是事务提交后的当前状态和事件历史。网络失败、权限失败和业务冲突分别显示，不能把审核失败当成成功。

当前单 Token 方案只适合本地或受控内部环境。公开部署前必须接入正式身份认证、RBAC、CSRF/请求来源防护、密钥轮换和操作审计保留策略。

## 多页协议工作台

顶部导航是全局工作台切换，而不是把所有功能继续堆在市场详情页中：

| 页面 | 路由 | 当前职责 |
| --- | --- | --- |
| Markets | `/` | RHJ Token 目录搜索、资产首页入口 |
| Pools | `/pools` | 池发现、报价比较和成交活动的能力边界；具体池数据仍从资产市场上下文加载 |
| Perps | `/perps` | 永续合约市场情绪的研究入口；在方向拆分和来源未确认前显示 `Planned` / `Review required` |
| Portfolio | `/portfolio` | 钱包持仓、LP 收入和执行历史的入口；未连接钱包时保持只读和明确空状态 |
| Market detail | `/market/{chainId}/{address}` | 资产上下文、池发现、报价和交易审阅 |

`AppShell` 负责顶部导航、当前页面高亮和 Robinhood Chain 网络标识。各协议页面使用统一的 `ProtocolPage` 工作台外壳，但每个页面显式声明自己的模块状态；统一外壳不代表把未接入的数据伪装成实时能力。

协议页面的状态语义：

```text
READY    = 当前页面已有可验证的入口或能力
REVIEW   = 有产品方向，但数据来源或规则仍需核验
PLANNED  = 计划中的模块，当前不展示业务数据
```

协议工作台不生成池成交量、永续多空比例、钱包余额或 LP 收入等假数据。实际数据接入后，应替换对应模块状态和数据卡片，不改变顶部路由与页面布局边界。

## Landing Page 入口

根路由 `/` 现在是产品 Landing Page，负责解释 StockTokenDesk 的定位、工作流和只读边界，并通过 CTA 进入 `/markets`。资产目录不再占用根路由，避免品牌入口和交易工作台混为一页。

```text
/                  Product landing page
/markets           RHJ Token directory and search
/market/{chainId}/{address}
                   Asset context, pool discovery and quote review
/pools             Liquidity workspace
/perps             Perpetual market-sentiment workspace
/portfolio         Wallet and LP workspace
```

Landing Page 的文案和视觉只描述当前已经存在或明确标注状态的能力：`Read-only by default`、`V3 + V4 aware` 和 `User-signed execution`。它不展示虚构的交易量、持仓、收益或实时多空比例。进入 Markets 后，目录仍通过同一套 API、查询状态和资产身份校验工作。

## Landing Page 动态视觉边界

Landing Page 使用纯 CSS / SVG 的动态视觉层，不依赖外部视频 CDN，也不把演示动画当成真实行情：

- 全局 `MarketTicker` 展示资产上下文、池观察和路由审阅状态，使用无价格的 ticker 文案，避免伪造市场报价；
- Hero Orbit 使用缓慢轨道、节点漂移和状态脉冲，表达 RHJ Token 与 USDG 市场关系；
- `Market Motion Reel` 使用扫描线、路径和柱线动画，表达产品工作流的“动态预览”，不是实时价格图；
- `prefers-reduced-motion` 会关闭 marquee、漂移、扫描和路径动画；
- 动态层不改变 API、交易、报价或数据质量语义，所有实际数据仍由 Markets 和 Market detail 工作台提供。
