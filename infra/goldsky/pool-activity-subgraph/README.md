# RHJ USDG pool activity subgraph

这个目录定义 StockTokenDesk 需要的最小 Goldsky Subgraph。它只索引：

- Uniswap V3 Factory 创建的 USDG 交易池，以及这些池发出的 `Swap`；
- Uniswap V4 PoolManager 初始化的 USDG 交易池，以及这些池发出的 `Swap`。

Subgraph 不负责识别 RHJ 发行方。Spring Boot 仍然使用自己的 RHJ 目录和已核验池清单过滤结果。

## 数据契约

`Swap.settlementAmountRaw` 是按 USDG 最小单位计算的绝对成交数量。API 不使用 token0/token1 的混合数量来替代 USDG 成交量。

`_meta.block` 用于计算历史覆盖和数据新鲜度。

## 本地检查

需要 Node.js、Graph CLI 和 Goldsky CLI。先安装依赖：

```sh
npm ci
npm run codegen
npm run build
```

`subgraph.yaml` 使用 `robinhood` 作为 Goldsky 网络名。第一次部署前必须用 Goldsky 项目实际支持的网络名和一个已确认的真实 endpoint 做一次 schema probe；如果平台要求不同的 network alias，只改这一份 manifest。

## 部署前检查

1. 确认 V3 Factory 和 V4 PoolManager 地址仍与后端核验记录一致。
2. 确认 `robinhood` 网络别名可用。
3. 运行 `npm run build`。
4. 在 Goldsky 项目中部署 subgraph。
5. 用 `query.graphql` 查询一个 V3 池和一个 V4 Pool ID。
6. 把查询文本压缩后设置为 `GOLDSKY_POOL_ACTIVITY_QUERY`，再运行后端 schema probe 和定向测试。

没有 endpoint、凭据和真实响应 fixture 前，不打开生产 `GOLDSKY_POOL_ACTIVITY_ENABLED`。
