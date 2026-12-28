# Goldsky 池活动 Subgraph

## 1. 目标与边界

`infra/goldsky/pool-activity-subgraph/` 是 StockTokenDesk 的最小历史池活动索引工程。它只为市场页提供历史 Swap 和索引进度，不替代 RPC，也不负责确认 RHJ 发行方身份。

| 数据 | 来源 | 责任 |
| --- | --- | --- |
| 当前池状态、可执行报价和交易模拟 | Robinhood Chain RPC | Spring Boot 协议适配器读取并校验 |
| 历史 Swap、成交数量和索引区块 | Goldsky Subgraph | Subgraph 索引；Spring Boot 查询并聚合 |
| RHJ 目录、证券映射和公司资料 | MySQL | Spring Boot 目录与资料模块 |
| RHJ/USDG 资格、池身份和新鲜度 | StockTokenDesk API | 过滤、适配和状态表达 |

Subgraph 的结果不能单独证明某个 Token 是 RHJ 发行资产，也不能被前端直接调用。前端始终只访问 StockTokenDesk API。Goldsky 的响应先转换为通用 `PoolActivityResult`，业务服务只依赖 `PoolActivityProvider`，不依赖 Goldsky 类型。

## 2.1 Goldsky 网络标识

Robinhood Chain 主网的链 ID 是 `4663`，但 Goldsky Subgraph manifest 使用独立的网络名称 `robinhood-mainnet`。三者不能混用：

```text
StockTokenDesk chainId  4663
Goldsky network          robinhood-mainnet
Goldsky Turbo slug       robinhood_mainnet
```

当前 manifest 的所有 data source 和 template 都使用 `robinhood-mainnet`。

## 2. 索引范围

### Uniswap V3

- 监听已核验的 V3 Factory `PoolCreated`；
- 只为包含 USDG 的池创建 V3 Pool template；
- 由 Pool template 监听池的 `Swap`；
- `Pool.id` 使用池地址，`Swap.id` 使用交易哈希和日志索引组合。

### Uniswap V4

- 监听已核验的 V4 PoolManager `Initialize`；
- 只保存包含 USDG 的 Pool；
- 监听 PoolManager 的 `Swap`；
- `Pool.id` 使用 `PoolId`，因此不会把 V4 PoolId 当作 V3 地址；
- 只有先被 `Initialize` 记录的 USDG 池才会写入 Swap。
- rolling manifest 对 `Swap` 的第一个 indexed topic 生成已核验 Pool ID 白名单，先由索引层过滤无关 V4 Swap，再由 mapping 做身份守卫；如果 Goldsky 版本不接受该过滤语法，应回退到已构建的兼容 manifest，而不是部署未验证配置。

当前 USDG 地址和 Factory/PoolManager 地址位于 `src/constants.ts` 与 `subgraph.yaml`。它们是部署配置的一部分，变更必须先与后端核验池清单对照，不能从页面 ticker 推断。

## 3. 实体与金额契约

```graphql
type Pool @entity(immutable: true) {
  id: ID!
  poolId: String!
  protocol: String!
  token0: Bytes!
  token1: Bytes!
  settlementToken: Bytes!
  createdAtBlock: BigInt!
  createdAt: BigInt!
}

type Swap @entity(immutable: true) {
  id: ID!
  poolId: String!
  protocol: String!
  timestamp: BigInt!
  blockNumber: BigInt!
  settlementAmountRaw: BigInt!
}
```

`settlementAmountRaw` 是 USDG 最小单位的绝对成交数量。它不是 token0/token1 的混合数量，也不是已经格式化成美元的浮点数。Spring Boot 在边界层继续以十进制字符串传递原始数量，使用 `BigInteger` 聚合，避免超过 JavaScript 安全整数后丢失精度。

## 4. 数据流

```text
V3 Factory / V4 PoolManager events
              |
              v
      Goldsky Subgraph indexer
              |
              v
         Pool / Swap entities
              |
              | GraphQL: swaps + _meta.block
              v
  GoldskyPoolActivityClient
              |
              v
  PoolActivityProvider
              |
              v
  PoolActivityAdapter
  - RHJ/USDG pool allow-list
  - protocol and pool identity
  - duplicate and time-window checks
  - hourly coverage
  - last indexed time
              |
              v
       PoolActivityService
              |
              v
       StockTokenDesk API
              |
              v
        Next.js market page
```

Spring Boot 自己按小时桶聚合 Swap，并根据 provider 返回的新鲜度锚点判断历史窗口是 `AVAILABLE`、`STALE` 还是 `EMPTY`。索引历史不能被当作当前池状态；当前池状态必须继续走 RPC。

## 5. GraphQL 查询

工程中的 `query.graphql` 查询标准 Subgraph 形状：

- `data.swaps` 获取 Swap 实体；
- `data._meta.block` 获取最后索引区块、索引时间；
- `poolId_in` 和时间范围由 API 请求参数控制；结果按唯一实体 `id` 升序分页，服务端再按事件时间聚合。

查询不能假设 `data.poolActivity` 这样的自定义聚合根字段。若真实 Goldsky deployment 使用不同实体名或字段名，必须先运行 schema probe，保存真实响应 fixture，再修改客户端契约；不能凭猜测开启生产开关。

## 6. 本地验证

在该目录运行：

```sh
npm ci
npm run codegen
npm run build
```

这只验证 manifest、ABI、AssemblyScript 映射和生成物能够编译，不代表已经连接 Goldsky 或已经有 Robinhood Chain 历史数据。

生产切换还需要：

1. Goldsky 项目中的真实 deployment endpoint；
2. endpoint 的访问凭据（如果是私有 deployment）；
3. schema probe 输出；
4. 一个已核验 V3 池和一个已核验 V4 池的真实 GraphQL 响应 fixture；
5. 对 `_meta.block`、历史覆盖、延迟和失败语义的浏览器验收。

没有这些证据时，保持 `GOLDSKY_POOL_ACTIVITY_ENABLED=false`，页面继续显示经过校验的静态快照及 `STALE` 状态，不把静态快照称为实时数据。

## 7. 当前限制

- deployment 已创建并返回健康状态，但仍处于历史回填，不能把回填进度当成当前实时覆盖；
- `_meta.block.timestamp` 在当前 Robinhood deployment 中为空，客户端只能在有 Swap 时用最大事件时间作为新鲜度锚点；
- 当前应用开关仍关闭，浏览器还没有完成 Goldsky 当前窗口的最终验收；
- 客户端以每页 1000 条、最多 100 页的上限分页；达到上限会返回不可用，而不是静默丢弃后续 Swap；真实部署前仍需用响应规模验证上限；
- Subgraph 只记录 USDG 池的 Swap，不提供当前流动性、报价或交易 calldata；
- 生产凭据不得进入仓库、前端或日志。
