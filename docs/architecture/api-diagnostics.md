# API 异常与日志排查

用户反馈报价或交易故障时，复制页面上的 Request ID，在 `CatalogApplication` 的运行控制台或应用日志中搜索该编号。服务为每个 `/api/` 请求生成 UUID，在 `X-Request-Id` 响应头中返回。异常响应使用 `application/problem+json`，正文的 `requestId` 与响应头一致。HTTP 访问日志使用同一编号。目录的 `NO_MATCH`、历史覆盖缺口和回执索引的 `UNKNOWN` 沿用各自的数据契约。

## 读一条日志

以下是示意。应用实际输出为一行。

```text
requestId=<uuid> method=GET path=/api/chains/4663/v3/pools/0x2ef5945cd5664876b6481fdacfaa2942995a4da8/quote params={direction=BUY, amountInRaw=1000000, slippageBps=50} status=503 code=QUOTE_SOURCE_UNAVAILABLE diagnostic=v3.quoter.timeout elapsedMs=10120
```

`elapsedMs` 是整次 API 请求耗时。`diagnostic` 说明发生故障的阶段与原因。`v3.factory` 对应 Factory 的池身份查询，`v3.quoter` 对应报价合约调用。`v3.quoter.response_id_mismatch` 表示 RPC 响应与发出的请求编号不符，应检查 RPC 供应商。`v3.rpc.not_configured` 应检查本次启动的 `ROBINHOOD_RPC_URL`。

| 公开错误码 | 页面操作 |
| --- | --- |
| `QUOTE_UNAVAILABLE_FOR_AMOUNT`、`INSUFFICIENT_LIQUIDITY` | 修改金额或选择其他池。v4 匹配池的流动性错误保留既有 `reason` 字段。 |
| `MINIMUM_OUTPUT_ROUNDS_TO_ZERO` | 调整输入金额或滑点后重新询价。 |
| `QUOTE_SOURCE_UNAVAILABLE` | 稍后询价，凭请求编号排查供应商。 |
| `ACCOUNT_INELIGIBLE` | 终止交易流程。 |
| `ELIGIBILITY_UNAVAILABLE` | 等待资格服务恢复，重新申请计划。 |
| `DATABASE_UNAVAILABLE`、`INTERNAL_ERROR` | 记录请求编号，根据服务端异常类型和项目代码位置定位。 |

## 入参记录范围

访问日志保留已匹配路由的路径、链 ID、经格式校验的 Token 地址或 Pool ID。查询参数可记录方向、最小单位金额、滑点、块高、时间窗口、价格区间及符合格式的 ticker。交易 POST 从已绑定的请求对象提取 `protocol`、`pool`、`direction`、`amountInRaw` 和 `slippageBps`。自由文本、计划 ID 和交易哈希使用占位符。钱包账户、签名、凭据、请求头、原始正文和供应商 URL 均排除。未匹配路径统一显示 `/api/[unmatched]`。

索引与导入 CLI 在失败时报告命令、异常类型和项目代码位置。数据库异常可报告经过校验的 SQLState 和厂商错误码。诊断使用标准错误流，命令结果使用标准输出流。

## 本地复验

设置本地 `CATALOG_DB_URL`、`CATALOG_DB_USER`、`CATALOG_DB_PASSWORD`，目录库需已导入快照。在项目根目录执行以下命令。验证脚本启动独立 MVC 进程和回环 RPC，构造超时、错误响应 ID 和 v4 流动性不足场景，并核对日志脱敏与响应编号。

```sh
mvn -f backend/pom.xml compile dependency:build-classpath -Dmdep.outputFile=/tmp/stockdesk-runtime.cp
CLASSPATH="backend/target/classes:$(cat /tmp/stockdesk-runtime.cp)" python3 scripts/verify/api-diagnostics.py
```
