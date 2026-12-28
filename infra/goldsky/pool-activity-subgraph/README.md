# RHJ USDG pool activity subgraph

这个目录定义 StockTokenDesk 需要的最小 Goldsky Subgraph。它只索引：

- Uniswap V3 Factory 创建的 USDG 交易池，以及这些池发出的 `Swap`；
- Uniswap V4 PoolManager 初始化的 USDG 交易池，以及这些池发出的 `Swap`。

Subgraph 不负责识别 RHJ 发行方。Spring Boot 仍然使用自己的 RHJ 目录和已核验池清单过滤结果。

## 数据契约

`Swap.settlementAmountRaw` 是按 USDG 最小单位计算的绝对成交数量。API 不使用 token0/token1 的混合数量来替代 USDG 成交量。

`_meta.block.number` 用于记录索引区块。Robinhood deployment 当前返回 `_meta.block.timestamp = null`，客户端优先使用该字段，缺失时使用本页 Swap 的最大事件时间。空页没有可证明的索引时间，客户端会拒绝该响应。

## 本地检查

需要 Node.js、Graph CLI 和 Goldsky CLI。Goldsky CLI 官方安装方式（macOS Apple Silicon）为：

```sh
mkdir -p "$HOME/.local/bin"
curl -fsSL https://cli.goldsky.com/install | GOLDSKY_INSTALL_DIR="$HOME/.local/bin" bash -s -- -f
"$HOME/.local/bin/goldsky" --version
```

然后安装项目依赖：

```sh
npm ci
npm run codegen
npm run build
```

`subgraph.yaml` 使用 Goldsky 官方的 `robinhood-mainnet` Subgraph 网络名。这个名称不同于链 ID `4663`，也不能写成 `robinhood`。第一次部署前仍必须用 Goldsky 项目的真实 endpoint 做一次 schema probe。

## 部署前检查

1. 确认 V3 Factory 和 V4 PoolManager 地址仍与后端核验记录一致。
2. 确认 Goldsky 项目支持 `robinhood-mainnet` 网络名。
3. 运行 `npm run build`。
4. 登录 Goldsky：`goldsky login`，不要把 token 写入仓库或日志。
5. 在 Goldsky 项目中部署 subgraph：`goldsky subgraph deploy stocktokendesk-rhj-pool-activity/1.0.0 --path .`。
6. 用真实 deployment endpoint 对一个 V3 池和一个 V4 Pool ID 做 schema probe。
7. 确认 `query.graphql` 的 `$first`、`$skip` 和 `orderBy: id` 在真实 deployment 中可用。
8. 把验证后的查询文本设置为 `GOLDSKY_POOL_ACTIVITY_QUERY`，再运行后端 schema probe 和定向测试。

当前已部署并验证的 endpoint：

```text
https://api.goldsky.com/api/public/project_cmy6vyt6g4l3j01tnfkhgez40/subgraphs/stocktokendesk-rhj-pool-activity/1.0.0/gn
```

真实响应 fixture 位于 `backend/src/test/resources/market/goldsky/`。deployment 仍在历史回填，完成同步和当前窗口浏览器验收前，不打开生产 `GOLDSKY_POOL_ACTIVITY_ENABLED`。

## Spring Boot local runtime verification

Goldsky is configured at the Spring Boot boundary and is disabled by default. Do not put the endpoint, API key, or query text in committed application properties. From the repository root, use environment variables for one local process:

```sh
export CATALOG_DB_URL='jdbc:mysql://127.0.0.1:3306/stocktokendesk'
export CATALOG_DB_USER='root'
export CATALOG_DB_PASSWORD='<local-password>'
export GOLDSKY_POOL_ACTIVITY_ENABLED='true'
export GOLDSKY_SUBGRAPH_URL='https://api.goldsky.com/api/public/project_<project>/subgraphs/stocktokendesk-rhj-pool-activity/1.0.0/gn'
export GOLDSKY_POOL_ACTIVITY_QUERY="$(cat infra/goldsky/pool-activity-subgraph/query.graphql)"

mvn -q -f backend/pom.xml spring-boot:run -Dspring-boot.run.arguments='--server.port=18080'
```

The query response must be checked before enabling the frontend against this process:

```sh
GOLDSKY_SUBGRAPH_URL="$GOLDSKY_SUBGRAPH_URL" \
GOLDSKY_POOL_IDS='0xa9188730fe85be88ad499d7d52b099e800fb0334,0x387bf619da4d3fb62bb276482693dba1b9b3520f573cabdfe033384a24125982' \
node scripts/verify-goldsky-pool-activity.mjs
```

`GOLDSKY_POOL_IDS` accepts a comma-separated list; `GOLDSKY_POOL_ID` remains supported for one pool. `UNPROVEN` is a failed freshness check, not an empty market. The current deployment returns a nullable `_meta.block.timestamp`; when that happens, the backend only uses the newest Swap timestamp as a conservative freshness anchor. A window with no Swap and no metadata timestamp must remain unavailable.
