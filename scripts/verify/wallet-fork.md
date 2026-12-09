# F09 历史分叉验证

样本取自 `docs/project/snapshots/2026-12-07-rblx-usdg-routes.json`。Robinhood Chain 区块为 `132063868`，哈希为 `0x059f2343cbe56d5cd189ba0a2eda3b222c22de5c46b4fffdd3d2570a058ec73a`。每条路径从同一状态开始。脚本在私有 IPC 上驱动一次性 Anvil，链 ID 为 `31337`。资金来自本地模拟的样本持有人，授权与交易使用 Anvil 测试账户。上游代理仅允许白名单内的读取方法。

## 复现

本机已有 Node 22、ethers 6.17.0 和 Anvil 1.7.1。从项目根目录执行：

```sh
export NODE_PATH=/tmp/rblx-study.dXv5pG/node_modules
export ANVIL_BIN="$NODE_PATH/@foundry-rs/anvil-darwin-arm64/bin/anvil"
node scripts/verify/wallet-fork.cjs
```

其他环境可安装相同版本，将 `NODE_PATH` 指向 ethers 所在的 `node_modules`，将 `ANVIL_BIN` 指向 Anvil。`FORK_RPC_URL` 可覆盖样本归档端点。公共 Pinax 端点曾返回 HTTP 429，脚本串行读取并有限退避。官方公共 RPC 能读取区块头，但本轮查询该高度的池账户时返回历史状态不可用。

## 2026-12-08 本地回执

| 路径 | 支出 | 交易最低接收量 | 钱包实际接收量 | 本地路由交易哈希 |
| --- | ---: | ---: | ---: | --- |
| v3 买 | 100 USDG | 1.635295730824416413 RBLX | 1.643513297310971270 RBLX | `0xd793d724784c03c34ba6f1f1dd4a8bdab4a325ece1c63e5929b8b35241107fa0` |
| v3 卖 | 1 RBLX | 59.174465 USDG | 59.471825 USDG | `0xfbe153a606f446d8351075eb1d011e1c40fa7e05250c28abdc8c16d0353c4e1a` |
| v4 买 | 无 | 无 | 无 | Quoter 返回与冻结样本相同的 `NotEnoughLiquidity(bytes32)` 及池 ID，授权前停止 |
| v4 卖 | 1 RBLX | 49.791045 USDG | 50.041252 USDG | `0x6532dc062830e6a7e4d04160a4140c79f81204f074a40c043cfd0ee27d411367` |

v4 卖出先完成 RBLX 对 Permit2 的授权 `0xfabe1eafb8e159d96172c72bf79bebd817cf35189aca46e81e9e33385f35b0db`，随后完成 Permit2 对 UniversalRouter 的授权 `0xf245949c638b00f14616f81f2d7430b688b705d8719fb47ee04bc6a4992df73a`。两层授权的可用额度在成交后均为零。

三笔成交均在授权回执成功后重新读取额度并调用 Quoter，以新报价下调 50 bps 后向下取整构造最低接收量。脚本将路由编码与冻结样本逐字节比对，再使用本地钱包构造交易，并核对已上链的发送方、目标、calldata、原生币金额、回执状态和代币余额差。

本次覆盖固定历史状态下的合约执行。页面交互、浏览器钱包拒签、授权期间行情变化和报价到期恢复均需独立验证。本地哈希仅用于标识本次分叉运行。

## 市场页验收

准备一次性 Anvil，链 ID 为 `31337`，分叉到上述固定块。按项目进度配置已导入目录的 MySQL。以下配置仅用于本地验收。

```sh
export SPRING_PROFILES_ACTIVE=local-fork
export FORK_RPC_URL=http://127.0.0.1:8545
export FORK_QUOTE_TTL_SECONDS=180
export FORK_QUOTE_MAX_BLOCK_LAG=6
mvn -f backend/pom.xml compile exec:java -Dexec.mainClass=dev.stocktokendesk.catalog.CatalogApplication
```

在另一个终端使用能加载 Playwright、Chrome 和 ethers 6.17.0 的环境。验收脚本给分叉测试账户准备代币，然后通过市场页选池、授权、重新审阅和提交，最后检查钱包余额。每条路径结束后恢复测试快照，请使用专用分叉。

```sh
FORK_RPC_URL=http://127.0.0.1:8545 STOCKDESK_URL=http://127.0.0.1:8080 node scripts/verify/fork-market.cjs
```

2026-12-08 验收中，每次卖出 1 RBLX。v3 收到 59.471825 USDG，v4 收到 50.041252 USDG。市场页使用受控 EIP-1193 钱包连接真实 Anvil RPC，记录的两次和三次计划响应分别对应 v3 一层和 v4 两层授权。浏览器 ABI 编码取自项目内随附的 ethers 6.17.0 ESM 发布文件，许可证位于同目录。

市场页四条固定样本已覆盖。100 USDG 经 v3 买入到账 1.643513297310971270 RBLX，v4 对相同输入返回 `INSUFFICIENT_LIQUIDITY`，选池及审阅按钮禁用。两条卖出路径的余额差与留档一致。首次买入询价遇到 HTTP 503，单独复查端点后重跑四条路径通过。生产报价 TTL、最大块差和用户资格放行仍待确认。

## 主网计划与资格

默认主网入口只读。后端在 `mainnet-execution` 生效且 `local-fork` 未启用时提供以下接口。`ROBINHOOD_RPC_URL`、`MAINNET_ELIGIBILITY_URL`、`MAINNET_QUOTE_TTL_SECONDS` 和 `MAINNET_QUOTE_MAX_BLOCK_LAG` 来自部署配置。上文的 `180` 秒和 `6` 块仅用于本地分叉。

| 阶段 | 服务端契约 | 钱包行为要求 |
| --- | --- | --- |
| 审阅 | `POST /api/mainnet/execution-plans` 绑定账户、所选池、方向和输入量，返回 `planId`、报价块、截止时间和未签名交易 | 展示接收账户、最低到账量、授权对象和截止时间 |
| 签名前复核 | `POST /api/mainnet/execution-plans/{planId}/recheck` 接收 `chainId` 和 `account`，重新检查资格与链状态，成功返回 `204` | 每笔授权或交换前复核。比对钱包账户和链，并核对目标、金额和 calldata。用户主动签名 |
| 授权回执成功 | 新计划重新报价 | 重读额度并重新审阅。v4 的第二层 Permit2 授权也遵循同一流程 |

资格服务通过 HTTPS 接收 `chainId` 和 `account`。响应须匹配账户和链，`eligible` 为布尔值，`expiresAt` 为 Unix 秒。`eligible=false` 返回 `403`。允许决定须覆盖计划截止时间，两者相等时满足覆盖条件。无法取得有效决定或缺少执行配置时返回 `503`。账户或链与计划不符、计划失效时返回 `409`，应重新取得计划。

计划截止时间为报价块时间加配置的 TTL。服务端时钟恰好到期即拒绝，允许块差取闭区间 `0..maxBlockLag`。服务端还核对报价块哈希及最新块时间；客户端需在签名前再次检查计划时效。资格服务的选择、用户资格判定依据、生产 TTL 和最大块差仍待确认。

## 工程证据与发布状态

| 证据 | 已覆盖的范围 |
| --- | --- |
| 上文的本地回执与市场页记录 | 链 `31337` 固定块分叉，三条路径成交，v4 买入在授权前停止 |
| `node scripts/verify/fork-plan-checks.mjs` | 冻结样本的路由编码、被改写的交易、TTL 到点、链上截止时间、最大块差及报价块哈希变化 |
| `node scripts/verify/submission-checks.mjs` | 受控钱包的 10 项提交与恢复断言通过。最后一次复核返回过期错误时，保留已有回执，钱包发送次数不增加 |
| 主网接口契约 | `MainnetExecutionControllerTest` 验证签发、资格服务响应、复核与过期。`mainnet-wallet-review.cjs` 在普通市场页注入主网格式的响应和测试钱包，复核拒绝时发送调用为零，复核通过后分别覆盖待确认和拒签 |

2026-12-08 工程验收完成。Java 全套测试（含 MySQL 集成测试）30 项通过。分叉市场页三条成交均在同一标签页刷新后，仅凭原提交记录恢复回执、Gas 与到账量。主网发布仍需配置已批准的时效参数和资格服务。

提交记录按链和钱包存放于标签页会话。主网计划保存在服务进程内，重启或计划被淘汰时需重新询价。主网 v3 索引状态由回执所在高度、块哈希和交易哈希匹配，v4 当前显示未知。
