# 刷新 RHJ/USDG 成交快照

从项目根目录运行。脚本依赖 Python 3.9+ 和 `curl`。它只读取链上日志，不访问钱包、不提交交易。

```sh
python3 scripts/research/capture_pool_activity.py --hours 24 \
  --header-rpc-url https://robinhood-rpc.publicnode.com
python3 -m unittest discover -s scripts/research -p test_capture_pool_activity.py
```

默认使用冻结目录、建池档案及 `docs/project/snapshots/usdg-creation-delta.json.gz`。目录摘要与建池清单不符、增量没有接在基础截止块后、库存锚点与链上哈希不符时，采集会中止。要替换整套基础证据，使用 `--evidence-dir DIR --catalog FILE --delta DELTA`；没有增量时显式使用 `--base-only`。`--delta` 支持 JSON 和 gzip JSON。

默认窗口结束时间是链头与库存截止时间的较早者，向下取整到 UTC 整点。`--hours 24` 扫描最后 24 小时；`--hours 168` 扫描全周。`--end-time` 可固定结束整点，但不能晚于库存截止时间或链头，`--from-block`、`--to-block` 是额外的闭区间限制。`--rpc-url` 或 `ROBINHOOD_RPC_URL` 配置日志端点；`--header-rpc-url` 可单独指定同链区块头端点。供应商限制每次返回的日志数时，减小 `--chunk-blocks`；限流时减小 `--workers`。可用 `--output FILE` 先写候选文件。

采集器按区块头时间寻找每小时第一个区块，桶为左闭右开。若多块有相同时间，边界取第一块。不依赖非标准日志字段 `blockTimestamp`：部分节点不返回它，另一些返回 `0x0`。v3 按池地址过滤；v4 按 PoolManager 和 Swap 主题读取，再用池 ID 匹配。每个互不重叠的块段按块高和日志序号去重，从建池时的币序选取 USDG 一侧，每笔先取绝对值再累加。`volumeRaw` 是精确的 USDG 最小单位十进制字符串；成交笔数不是交易哈希数。

输出是 `backend/src/main/resources/trading/pool-activity.json.gz`。`coverage` 始终从最老到最新排列，共 168 小时。一小时只有在两种协议的所有必要块段均已扫描时才为 `true`。未请求、截断、查询失败的小时为 `false`，对应的零值是占位符，不代表无成交。没有任何完整小时不会替换旧文件。输出省略所有已覆盖小时内都无成交的池；只在覆盖完整且池属于冻结清单时，缺失的行才表示零成交。

`source.inventoryEndBlock`、`source.inventoryEndBlockHash`、`source.inventoryPoolCount` 用于核对服务端库存。`source` 同时记录目录和建池档案摘要、实际块段、结束边界哈希及失败区间。**成交范围只覆盖冻结清单中的 RHJ/USDG 池，不包含截止块后的新池、其他结算资产或尚未收录的证券。** 活跃池数不是全部池数，成交量也不是可执行流动性。

若只需修复失败小时，先用较小的 `--chunk-blocks` 扫描覆盖缺口的独立窗口，再合并。合并器只填补缺口；若覆盖重叠处任一池的金额或笔数不同则拒绝合并。原窗口的结束锚点不变，修复窗口的来源与已解决的失败块段记入 `source.repairs`。

```sh
python3 scripts/research/capture_pool_activity.py --hours 3 \
  --end-time 2026-12-20T06:00:00Z --chunk-blocks 1900 --output /tmp/repair.json.gz
python3 scripts/research/merge_pool_activity.py /tmp/base.json.gz /tmp/repair.json.gz \
  --output /tmp/merged.json.gz
python3 -m unittest discover -s scripts/research -p 'test_*pool_activity.py'
```
