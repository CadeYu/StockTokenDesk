# USDG 池成交带

市场页按 RHJ Token 地址列池。交易页和 LP 页共用同一张成交带，回答的是「这个时间窗口里，哪几个池实际发生了交易？」它不是流动性深度图，也不是收益估算。池创建证据及静态能力见[全量池清单](rhj-usdg-pool-inventory.md)。

- **口径**：逐个解析 v3 池和 v4 PoolManager 的 Swap，按 UTC 小时汇总 USDG 一侧原始数量的绝对值，不把两侧相加；按日志计数，同一笔交易可能有多次 Swap。成交不代表当前金额可以成交。
- **覆盖**：只有两种协议都读完的小时才算覆盖。完整小时内未出现的池视为该小时零成交；缺口不计入已观察总额，以斜纹表示。所有柱共用当前筛选下的 USDG 刻度。按已观察成交额排序，不因报价完成而重排。
- **窗口**：24h 和 7d 使用最近一个完整 UTC 小时作为右开边界，`startTime = endTime - duration`。页面标出实际时间边界、覆盖桶数、覆盖到的链上时间和最近一次成功同步时间；刷新直接读取 MySQL 已提交的小时聚合，不触发索引任务，不阻塞页面。Recent 常驻调度器维护共享链头时间快照，页面不再同步等待最新区块 RPC；缓存不可用时使用服务时钟并保留覆盖状态。Worker 会先收集日志涉及的不同区块，再通过 JSON-RPC batch 一次获取区块时间，并在进程内复用结果。RECENT 任务使用请求结束时间所在 UTC 小时作为稳定任务身份，但扫描仍覆盖到当前链头；新窗口会跳过更早窗口尚未领取的任务；调度器每 30 秒尝试推进一次，每个池的 Recent checkpoint 让后续调度只扫描新增链段。链头之后不存在可扫描的链上时间。
- **选择**：默认展示有成交或已审阅执行的池；其余可展开。仅对当前页支持报价的池询价，同一批次、同一块高及块哈希的成功报价才可标记同页最佳。未审核的池不能因历史活跃或报价成功而进入钱包执行。v4 可查看成交带，不表示已支持 v4 的 LP 价格区间复盘。

## 首次验收快照

2026-12-20 02:00 至 2026-12-21 02:00 UTC，24/24 个小时完整。11,272 个已发现池中，98 个 v3 池和 188 个 v4 池发生过 Swap。共 46,439 条 Swap 日志，USDG 侧累计 7,666,718.289197 USDG。7d 视图其余 144 小时没有覆盖。分段补扫按 UTC 小时和池 ID 核对，详见[采集与补扫说明](../../scripts/research/pool-activity.md)。

## 数据交付和刷新

`GET /api/chains/{chainId}/tokens/{address}/pool-activity?window=24h` 返回本次请求的精确时间边界、桶长、覆盖位图与稀疏池序列。原始成交量为十进制字符串。历史数据来自 MySQL RPC indexer 的小时聚合；缺口由后台 RECENT/BACKFILL 任务异步补齐。未覆盖区间不降级为零成交。

复现需要内部冻结创建日志归档、归档增量和可查历史的 Robinhood Chain RPC。先生成候选文件而不是覆盖服务使用的文件：

```sh
python3 scripts/research/generate_usdg_pool_inventory.py --check
python3 scripts/research/capture_pool_activity.py \
  --delta docs/project/snapshots/usdg-creation-delta.json.gz \
  --end-time 2026-12-21T02:00:00Z --hours 24 \
  --output /tmp/rhj-usdg-activity.json.gz
```

核对 `source` 的建池锚点、扫描块界、缺口和覆盖桶数。用 `POOL_ACTIVITY_SNAPSHOT` 指向通过核对的 gzip 并重启 Java，未设置时读取 classpath 的 `trading/pool-activity.json.gz`。要推进到更晚的窗口，先更新创建事件增量和池清单，再生成相同锚点的活动快照，不能只改截止时间。快照供内部研究；公开展示和再分发仍按项目发布门槛评估。
