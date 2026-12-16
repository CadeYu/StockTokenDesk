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
| `src/features/catalog` | 校验目录信封与详情身份。将当前资产传给市场功能。历史池发现使用带摘要的冻结快照，以链、地址和 RHJ UID 匹配，展示截止区块和时间 |
| `src/features/trade` | 读取当前资产的路线，按输入量和方向逐池询价，展示失败原因和用户选定的路线 |
| `src/features/wallet` | 使用浏览器注入钱包。审阅账户绑定计划、核对授权或交换参数、跟踪提交与回执 |
| `src/features/lp` | 按池、时间、时区和研究价格带读取历史成交，将 SEC 接收时间与前后窗口对齐 |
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
