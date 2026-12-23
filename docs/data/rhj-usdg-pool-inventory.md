# RHJ/USDG 池清单

Robinhood Chain（4663）上，RHJ 目录内的 205 个 Token 与 USDG 配对的创建事件，截至区块 **143034890**（2026-12-21 02:49:24 UTC，哈希 `0x5296c2eb139365c57acbfd019ea5c1c9d80009af9befda4302d55531160e73b7`）。冻结清单到区块 132063868 含 10,859 池，后续区间新增 413 池。创建事件不证明当前流动性、成交覆盖或报价可用。

| 范围 | v3 | v4 | 合计 | 支持报价 | 仅观察 | 其中动态费率 | 执行已审核 |
| --- | ---: | ---: | ---: | ---: | ---: | ---: | ---: |
| 全目录 | 365 | 10,907 | 11,272 | 8,417 | 2,855 | 1,985 | 3 |
| AAPL | 4 | 140 | 144 | 51 | 93 | 59 | 0 |

AAPL 的合约地址是 `0xaf3d76f1834a1d425780943c99ea8a608f8a93f9`。`GET /api/chains/4663/tokens/{address}/quote-routes` 返回 `routes[]` 和 `metadata.{cutoffBlock,cutoffBlockHash,cutoffTime}`。`quoter` 始终是协议报价合约地址；只有 `quoteSupported` 为真才应请求报价。v4 带 hook 或动态费率的池仅观察；`feePips = 8388608` 是动态费率标志，不是可折算的百分比。`executionReviewed` 按具体池匹配服务端执行白名单，不等于当前环境已开放执行。

## 重建与核对

在项目根目录执行。生成器读取冻结 RHJ 地址、带区块覆盖清单的创建事件及已有的资产精度信息，默认合并归档增量 `docs/project/snapshots/usdg-creation-delta.json.gz`。产物为 `backend/src/main/resources/trading/rhj-usdg-pools.json.gz`。`--check` 比对解压后的完整清单和截止信息，不写文件。

```sh
python3 scripts/research/generate_usdg_pool_inventory.py --check
python3 scripts/research/generate_usdg_pool_inventory.py --frozen-only --output /tmp/rhj-usdg-base.json.gz
```

要试验新增量而不覆盖已发布清单：

```sh
python3 scripts/research/generate_usdg_pool_inventory.py --delta /tmp/stockdesk-usdg-creation-delta.json --output /tmp/rhj-usdg-candidate.json.gz
```

增量必须从同一个冻结截止块开始，不是从上一次增量末尾开始。增量扫描的区间完整性由采集器保证；生成器检查区块边界、部署与事件类型、交易对、重复身份和截止元数据，不联网重扫。
