# Robinhood Chain Uniswap 部署与池发现记录

验证日期为 2026-12-07，网络为 Robinhood Chain 主网，`chainId=4663`。本轮只读，沿用[地址对账快照](../project/snapshots/2026-12-07-rhj-uniswap-stocks-address-reconciliation.json)中的 185 个共同地址和 20 个 RHJ-only 地址。未扩大 RHJ 发行方范围。

这 205 个地址均发现 v3 和 v4 池创建事件。该结论只描述固定区块范围内的事件命中，不表示池当前有流动性或能成交。数据生产访问、持久化、展示、派生和再分发权限仍未确认，本记录仅供内部研究。

## 部署地址与身份依据

[Uniswap 官方部署表](https://developers.uniswap.org/deployments)及其[机器可读记录](https://developers.uniswap.org/deployments.json)均列出以下 Robinhood Chain 主网地址。原始 JSON 已留档。

| 组件 | 地址 | 首次有代码的取样块 | 截止块运行时代码大小 |
| --- | --- | ---: | ---: |
| Uniswap v3 Factory | `0x1f7d7550B1b028f7571E69A784071F0205FD2EfA` | 8,930 | 24,535 bytes |
| Uniswap v4 PoolManager | `0x8366a39CC670B4001A1121B8F6A443A643e40951` | 9,070 | 24,009 bytes |

两个地址在所列区块前一块的 `eth_getCode` 均返回 `0x`，在所列区块和截止块返回相同代码。对应交易 receipt 均为成功。v4 对应交易的顶层 `contractAddress` 为 `null`，因此没有以该字段直接证明 PoolManager 地址。地址依据是官方部署记录和代码出现的区块边界。未进行完整源码编译与运行时代码匹配。

| 组件 | 关联部署交易 |
| --- | --- |
| v3 Factory | `0x8add72fbcad4bf7732336de35dcd06b582c1501d0832c4710a30850a7cff8977` |
| v4 PoolManager | `0x4fb28d4935866f462582c6c931c6f2705e55f5be5eb178c7d8d9329a95c44c41` |

部署前、部署块和截止块的代码读取证明这些历史状态样本可访问，不能据此保证任意历史状态都可读取。

## 截止块与扫描方式

- 截止块为 `132063868`，即 `0x7df227c`。
- 截止块哈希为 `0x059f2343cbe56d5cd189ba0a2eda3b222c22de5c46b4fffdd3d2570a058ec73a`。
- 区块时间为 2026-12-07 14:53:42，Asia/Kuala_Lumpur，即 06:53:42 UTC。
- 主扫描端点为 `https://robinhood.rpc.pinax.network`，`eth_chainId` 返回 `0x1237`。
- v3 扫描闭区间 `[8930, 132063868]`，v4 扫描闭区间 `[9070, 132063868]`。

先按发行合约和事件签名扫描，再从返回日志中按地址匹配两组 RHJ Token。未用 ticker、名称、常见费率或固定报价币筛选池。

| 协议 | 事件 | Token 所在 topic 位置 | 池身份 |
| --- | --- | --- | --- |
| v3 | `PoolCreated(address,address,uint24,int24,address)` | `topics[1]`、`topics[2]` | Factory 与 pool address |
| v4 | `Initialize(bytes32,address,address,uint24,int24,address,uint160,int24)` | `topics[2]`、`topics[3]` | PoolManager 与 Pool ID |

事件签名依据 [v3 Factory 接口](https://github.com/Uniswap/v3-core/blob/main/contracts/interfaces/IUniswapV3Factory.sol)和 [v4 PoolManager 接口](https://github.com/Uniswap/v4-core/blob/main/src/interfaces/IPoolManager.sol)。事件去重保留链、发行合约、块哈希、交易哈希和日志序号。摘要按池身份去重，原始事件保留全部 provenance 字段。

```mermaid
flowchart TD
    A[Official deployment records] --> B[Chain ID and historical code samples]
    B --> C[Fixed cutoff block]
    C --> D[Scan PoolCreated and Initialize by block range]
    D --> E{RPC response}
    E -->|Success| F[Validate event and retain provenance]
    E -->|Failure| G[Retry or split the same range]
    G --> D
    F --> H[Match RHJ token addresses]
    H --> I[185 shared addresses]
    H --> J[20 RHJ-only addresses]
    I --> K[Discovery summary and coverage record]
    J --> K
```

## RPC 日志覆盖观察

初始块段大小为 1,000,000，失败后重试或缩小区间。完成补扫后，v3 的 179 个区间和 v4 的 168 个区间连续覆盖各自扫描范围，无客户端已知的未返回区间。

| 观察 | 本轮结果 | 能支持的结论 |
| --- | --- | --- |
| 大范围查询 | 从部署块查到 `16,777,216` 的未加 Token 过滤查询出现 HTTP 504，留档复测约 15.8 秒返回 504 | 该查询形状在本轮失败。不是供应商声明的最大块数 |
| 分段扫描 | 共 347 个最终区间，含重试和缩小后的区间 | 这些明确范围最终均返回日志数组。1,000,000 不是已验证的统一成功上限 |
| 最后一个未完成区间 | v3 `[106383930,106415179]` 曾返回 HTTP 429，补扫返回 4 条日志 | 该客户端缺口已补齐。4 条均不含本次 205 个目标地址 |
| 公共 RPC 交叉取样 | `https://rpc.mainnet.chain.robinhood.com` 本轮返回相同 chain ID、截止块哈希，以及相同的 MU v3、v4 样本回执日志 | 本轮取样一致。未使用公共 RPC 重扫全部区间 |
| 历史访问 | 部署前后代码、早期建池日志和样本回执可读取 | 证明这些样本可访问。全归档能力、限流契约和生产 SLA 仍待供应商确认 |

初始扫描程序记录 713 次日志请求尝试，不含后续补扫与交叉取样。程序没有逐次保存失败父区间的完整重试轨迹，因此不能把最后一个 HTTP 429 当作整轮唯一错误，也不能据此计算完整错误率。

覆盖状态为 `REQUESTED_RANGES_RETURNED_AFTER_RETRY`。该状态表示客户端请求的区间都有响应。未对整个历史做第二供应商全量对账，不能排除供应商遗漏、静默截断或扫描期间重组。截止块哈希已留档，尚未建立生产确认深度和自动重放策略。

## 两组资产的独立结果

| 地址分组 | Token 数 | 有 v3 池事件的 Token | 有 v4 池事件的 Token | v3 去重池 | v4 去重池 |
| --- | ---: | ---: | ---: | ---: | ---: |
| 双方都有 | 185 | 185 | 185 | 2,428 | 129,003 |
| 仅 RHJ 目录有 | 20 | 20 | 20 | 263 | 13,950 |
| 两组并集 | 205 | 205 | 205 | 2,683 | 142,772 |

两组之间有 8 个 v3 池和 181 个 v4 池同时连接两组中的 Token，因此各组池数不可直接相加。全局去重池数为 145,455。按每个 Token 分别引用池时，同一 RHJ/RHJ 池会被引用两次，共 145,914 条 Token 到池的关联。

创建事件扫描总共返回 454,366 条 v3 事件和 1,199,123 条 v4 事件。上表只统计包含本次 RHJ 地址的池。没有匹配事件的 Token 数为零。

共同地址组的 185 条逐资产计数及样本见[机器可读摘要](../project/snapshots/2026-12-07-rhj-uniswap-pool-discovery.json)。20 个 RHJ-only 地址的计数如下。

| RHJ ticker | v3 池数 | v4 池数 |
| --- | ---: | ---: |
| BND | 2 | 16 |
| EWT | 2 | 41 |
| EWY | 3 | 151 |
| GDX | 1 | 32 |
| GLD | 49 | 1,908 |
| INDA | 5 | 197 |
| MCD | 3 | 298 |
| QQQ | 30 | 2,248 |
| SCHD | 3 | 43 |
| SGOV | 9 | 1,557 |
| SHY | 3 | 53 |
| SLV | 15 | 583 |
| SMH | 2 | 61 |
| SOXX | 3 | 105 |
| SPMO | 2 | 53 |
| SPY | 113 | 5,758 |
| USO | 19 | 755 |
| VTI | 3 | 50 |
| XLK | 2 | 72 |
| ZETA | 1 | 7 |

未出现在 Uniswap Stocks 分类页不能推导为没有池。本轮没有重新核验证券映射，`MOD` 的名称冲突继续保留为待核查项。

## 池数量的解释边界

v4 结果中，99,860 个池的 `feeRaw` 等于 `0x800000`，123,027 个池的 hooks 地址非零。[Uniswap v4 费率定义](https://github.com/Uniswap/v4-core/blob/main/src/libraries/LPFeeLibrary.sol)明确将该值用于动态费率，不将其解释为固定费率百分比。创建参数和 hooks 地址已保留，但未审查 hooks 逻辑。

对 MU、VTI、ZETA 各取一个 v3 样本，通过 Factory `getPool` 读取相同 pool address。各取一个 v4 样本，按 PoolKey 编码并通过 `web3_sha3` 得到相同 Pool ID。MU、VTI 的两种协议样本也与 receipt 日志匹配。上述核验属于身份取样，没有读取或认证全部池状态。

本轮未核验池的当前流动性、活跃 tick、报价币身份、近期 Swap、Router、Quoter 或指定金额的可执行报价。池创建数不等于有效市场数，不能把 205 个 Token 标为可交易。

## 留档与复核入口

| 文件 | 内容 |
| --- | --- |
| [逐资产摘要](../project/snapshots/2026-12-07-rhj-uniswap-pool-discovery.json) | 每个地址的分组、v3/v4 数量、样本池与证据文件哈希 |
| [覆盖清单](../project/snapshots/2026-12-07-pool-evidence/coverage.json) | 347 个最终区间、响应事件数、响应摘要及补扫位置 |
| [补扫前覆盖记录](../project/snapshots/2026-12-07-pool-evidence/coverage-before-repair.json) | 最后一个客户端缺口及原始错误 |
| [目标原始事件](../project/snapshots/2026-12-07-pool-evidence/creation-events.jsonl.gz) | 205 个地址命中的 145,455 条原始事件，包含块哈希与完整 topics/data |
| [RPC 核验记录](../project/snapshots/2026-12-07-pool-evidence/rpc-checks.json) | 带时间的请求、响应、部署代码、receipt 样本、补扫和大范围失败复测 |
| [官方部署表留档](../project/snapshots/2026-12-07-pool-evidence/official-deployments.json) | 官方 URL、检索时间和原始部署记录 |
| [本次扫描程序留档](../project/snapshots/2026-12-07-pool-evidence/scanner-used.py.txt) | 生成初始扫描结果的程序。保留其原始行为供审计，不是生产 Indexer |
| [离线复算脚本](../../scripts/research/rebuild_pool_discovery.py) | 校验目录与事件哈希、区间连续性、事件去重和摘要计数 |

项目内保留了目标事件，以及所有范围的计数和响应摘要。未把不含 RHJ 目标地址的全部原始日志复制进项目，因此无法只凭项目文件重新核验那些非目标日志的逐条内容。

复算需要 Python 3.11 或更新版本，仅使用标准库，无需联网。`--check` 比较冻结证据与现有摘要，不写文件。

```sh
python3 scripts/research/rebuild_pool_discovery.py --check
```

不传 `--check` 时，从相同证据重建摘要。该脚本不查询实时链头，也不刷新池状态。

下一阶段需要核验候选报价币和当前池状态，按支持的 hooks、协议和交易方向筛选候选路径。Router、Quoter 和金额确认后，才能核验实际报价。协议实施范围仍待决定，不能仅以历史建池数量选择 v3 或 v4。
